package com.example.data

import android.util.Log
import com.example.util.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiSummaryRepo"
private const val SUMMARY_TIMEOUT_MS = 30_000L

sealed interface SummaryUiState {
    data object Idle : SummaryUiState
    data object Loading : SummaryUiState
    data class Streaming(val text: String) : SummaryUiState
    data class Success(val text: String) : SummaryUiState
    data class Error(val message: String) : SummaryUiState
}

/**
 * Low-latency single-page summarizer powered by Firebase AI Logic (`gemini-3.5-flash-lite`
 * with `ThinkingLevel.MINIMAL` for near-instant TTFT streaming).
 */
class GeminiSummaryRepository {
    private val fastSummaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
                temperature = 0.4f
                maxOutputTokens = 512
            },
            systemInstruction = content {
                text(
                    "Sen 'Kuş Günlüğü' uygulamasının sıcak, zarif ve gizliliğe saygılı günlük özetleme asistanısın. " +
                        "Kullanıcının yalnızca o an açık olan günlük sayfasını kısa, net ve samimi biçimde özetle. " +
                        "Maksimum 3-4 cümlelik akıcı bir özet ve en fazla 3 kısa anahtar nokta ver. " +
                        "Uydurma bilgi ekleme, sadece sayfadaki metne ve varsa konum/başlığa dayan."
                )
            }
        )
    }

    fun summarizePageStream(
        pageTitle: String,
        pageContent: String,
        locationName: String?,
        language: AppLanguage
    ): Flow<SummaryUiState> = flow {
        emit(SummaryUiState.Loading)
        val prompt = buildString {
            if (language == AppLanguage.EN) {
                appendLine("Summarize the following single journal page concisely in English (2-4 sentences + up to 3 short key highlights):")
            } else {
                appendLine("Aşağıdaki tek günlük sayfasını Türkçe olarak kısa ve sıcak bir dille özetle (2-4 cümle + en fazla 3 kısa öne çıkan nokta):")
            }
            if (pageTitle.isNotBlank()) appendLine("Başlık / Title: $pageTitle")
            if (!locationName.isNullOrBlank()) appendLine("Konum / Location: $locationName")
            appendLine("Metin / Content:")
            appendLine(pageContent.take(8000))
        }

        try {
            val accumulated = StringBuilder()
            withTimeout(SUMMARY_TIMEOUT_MS) {
                fastSummaryModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(SummaryUiState.Streaming(accumulated.toString()))
                    }
                }
            }
            val finalSummary = accumulated.toString().trim()
            if (finalSummary.isNotBlank()) {
                emit(SummaryUiState.Success(finalSummary))
            } else {
                emit(
                    SummaryUiState.Error(
                        if (language == AppLanguage.EN) "Model returned an empty summary."
                        else "Yapay zeka boş bir özet döndürdü."
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Page summary timed out", e)
            emit(
                SummaryUiState.Error(
                    if (language == AppLanguage.EN) "Summary timed out. Please try again."
                    else "Özetleme zaman aşımına uğradı. Lütfen tekrar deneyin."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Page summary failed", e)
            emit(
                SummaryUiState.Error(
                    e.localizedMessage
                        ?: if (language == AppLanguage.EN) "Summary could not be generated."
                        else "Özet oluşturulamadı."
                )
            )
        }
    }
}

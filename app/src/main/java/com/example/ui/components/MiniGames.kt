package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalJournalColors
import kotlinx.coroutines.delay

// 1. HAFIZA KARTLARI (Memory Cards)
@Composable
fun MemoryCardsGame(onWin: () -> Unit) {
    val symbols = remember {
        listOf("🐦", "🪶", "🌿", "☕", "📖", "🌙", "🐦", "🪶", "🌿", "☕", "📖", "🌙").shuffled()
    }
    var matchedIndices by remember { mutableStateOf(setOf<Int>()) }
    var flippedIndices by remember { mutableStateOf(listOf<Int>()) }
    var moves by remember { mutableIntStateOf(0) }
    var won by remember { mutableStateOf(false) }

    LaunchedEffect(flippedIndices) {
        if (flippedIndices.size == 2) {
            val (first, second) = flippedIndices
            moves++
            if (symbols[first] == symbols[second]) {
                matchedIndices = matchedIndices + first + second
                flippedIndices = emptyList()
                if (matchedIndices.size == symbols.size && !won) {
                    won = true
                    onWin()
                }
            } else {
                delay(650L)
                flippedIndices = emptyList()
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Eşleşen: ${matchedIndices.size / 2} / 6 • Hamle: $moves",
            style = MaterialTheme.typography.labelLarge
        )
        for (row in 0 until 3) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                for (col in 0 until 4) {
                    val idx = row * 4 + col
                    val isVisible = idx in matchedIndices || idx in flippedIndices
                    Surface(
                        onClick = {
                            if (!isVisible && flippedIndices.size < 2) {
                                flippedIndices = flippedIndices + idx
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (idx in matchedIndices) MaterialTheme.colorScheme.tertiaryContainer
                        else if (isVisible) MaterialTheme.colorScheme.surfaceContainerHigh
                        else MaterialTheme.colorScheme.primary,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isVisible) symbols[idx] else "?",
                                fontSize = 24.sp,
                                color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

// 2. KELİME BULMACA (Turkish Word Unscrambler)
@Composable
fun WordPuzzleGame(onWin: () -> Unit) {
    val words = remember {
        listOf(
            "DEFTER" to "Anılarını yazdığın fiziksel kitap",
            "GÜNLÜK" to "Her gün duygularını paylaştığın yer",
            "KANAT" to "Kuşların gökyüzünde süzülmesini sağlar"
        )
    }
    var round by remember { mutableIntStateOf(0) }
    val (targetWord, hint) = words[round]
    val scrambled = remember(round) {
        var chars = targetWord.toList().shuffled()
        if (chars.joinToString("") == targetWord) chars = chars.reversed()
        chars
    }
    var pickedIndices by remember { mutableStateOf(listOf<Int>()) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val currentAttempt = pickedIndices.map { scrambled[it] }.joinToString("")

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Tur ${round + 1} / ${words.size}", style = MaterialTheme.typography.labelLarge)
        Text(
            text = "İpucu: $hint",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = currentAttempt.ifEmpty { "_ ".repeat(targetWord.length).trim() },
                    style = MaterialTheme.typography.headlineSmall,
                    letterSpacing = 4.sp
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            scrambled.forEachIndexed { idx, ch ->
                val used = idx in pickedIndices
                Surface(
                    onClick = {
                        if (!used) {
                            val next = pickedIndices + idx
                            pickedIndices = next
                            feedback = null
                            val wordNow = next.map { scrambled[it] }.joinToString("")
                            if (wordNow.length == targetWord.length) {
                                if (wordNow == targetWord) {
                                    if (round + 1 >= words.size) {
                                        onWin()
                                    } else {
                                        round++
                                        pickedIndices = emptyList()
                                    }
                                } else {
                                    feedback = "Tekrar dene!"
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (used) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = ch.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (used) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        if (feedback != null) {
            Text(feedback!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
        }

        OutlinedButton(onClick = { pickedIndices = emptyList(); feedback = null }) {
            Text("Harfleri Temizle")
        }
    }
}

// 3. SAYI EŞLEŞTİRME (Pair Numbers Summing to 10)
@Composable
fun NumberMatchGame(onWin: () -> Unit) {
    val numbers = remember {
        listOf(1, 9, 2, 8, 3, 7, 4, 6, 5, 5, 2, 8).shuffled()
    }
    var cleared by remember { mutableStateOf(setOf<Int>()) }
    var selectedIdx by remember { mutableStateOf<Int?>(null) }
    var hintMsg by remember { mutableStateOf("Toplamı 10 eden sayı çiftlerini eşleştir!") }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(hintMsg, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        for (row in 0 until 3) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                for (col in 0 until 4) {
                    val idx = row * 4 + col
                    val isCleared = idx in cleared
                    val isSelected = selectedIdx == idx
                    Surface(
                        onClick = {
                            if (isCleared) return@Surface
                            val prev = selectedIdx
                            if (prev == null) {
                                selectedIdx = idx
                            } else if (prev == idx) {
                                selectedIdx = null
                            } else {
                                if (numbers[prev] + numbers[idx] == 10) {
                                    val nextCleared = cleared + prev + idx
                                    cleared = nextCleared
                                    selectedIdx = null
                                    hintMsg = "Harika! ${numbers[prev]} + ${numbers[idx]} = 10"
                                    if (nextCleared.size == numbers.size) {
                                        onWin()
                                    }
                                } else {
                                    hintMsg = "${numbers[prev]} + ${numbers[idx]} = ${numbers[prev] + numbers[idx]} (10 olmalı)"
                                    selectedIdx = null
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isCleared -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                            isSelected -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isCleared) "✓" else "${numbers[idx]}",
                                style = MaterialTheme.typography.titleLarge,
                                color = if (isSelected) MaterialTheme.colorScheme.onSecondary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

// 4. BASİT MANTIK OYUNU (Logic Sequence Puzzles)
@Composable
fun LogicPuzzleGame(onWin: () -> Unit) {
    val questions = remember {
        listOf(
            Triple("Sıradaki sayı hangisi?\n3, 6, 12, 24, ?", listOf("36", "48", "30", "42"), 1),
            Triple("Bir defterde 5 bölüm, her bölümde 4 sayfa varsa toplam kaç sayfa olur?", listOf("16", "20", "24", "25"), 1),
            Triple("Pazartesi -> Çarşamba -> Cuma -> ?", listOf("Cumartesi", "Pazar", "Salı", "Perşembe"), 1)
        )
    }
    MultipleChoiceMiniGame(questions = questions, onWin = onWin)
}

// 5. GÜNLÜK MİNİ TEST (Daily Mini Quiz)
@Composable
fun DailyQuizGame(onWin: () -> Unit) {
    val questions = remember {
        listOf(
            Triple("Her gün 5 dakika günlük yazmak en çok neye katkı sağlar?", listOf("Zihinsel berraklık ve farkındalık", "Hızlı koşma", "Matematik ezberi", "Hiçbiri"), 0),
            Triple("Aşağıdaki kâğıt türlerinden hangisi teknik çizim ve grafikler için idealdir?", listOf("Boş beyaz", "Kareli sayfa", "Sararmış parşömen", "Çizgili"), 1),
            Triple("Kuş Günlüğü'nde başlangıçta kaç ücretsiz sayfa verilir?", listOf("25 sayfa", "50 sayfa", "100 sayfa", "200 sayfa"), 2)
        )
    }
    MultipleChoiceMiniGame(questions = questions, onWin = onWin)
}

@Composable
private fun MultipleChoiceMiniGame(
    questions: List<Triple<String, List<String>, Int>>,
    onWin: () -> Unit
) {
    val journalColors = LocalJournalColors.current
    var idx by remember { mutableIntStateOf(0) }
    var wrongMsg by remember { mutableStateOf<String?>(null) }

    val (prompt, options, correctIdx) = questions[idx]
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Soru ${idx + 1} / ${questions.size}",
            style = MaterialTheme.typography.labelLarge,
            color = journalColors.gold,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = prompt,
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(4.dp))
        options.forEachIndexed { optIdx, label ->
            OutlinedButton(
                onClick = {
                    if (optIdx == correctIdx) {
                        wrongMsg = null
                        if (idx + 1 >= questions.size) {
                            onWin()
                        } else {
                            idx++
                        }
                    } else {
                        wrongMsg = "Doğru değil, tekrar dene!"
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(label)
            }
        }
        if (wrongMsg != null) {
            Text(wrongMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

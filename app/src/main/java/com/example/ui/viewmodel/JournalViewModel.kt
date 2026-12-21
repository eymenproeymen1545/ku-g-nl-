package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DailyActivityLog
import com.example.data.DateTimeUtil
import com.example.data.GeminiSummaryRepository
import com.example.data.JournalPage
import com.example.data.JournalRepository
import com.example.data.MediaAttachment
import com.example.data.MediaAttachmentType
import com.example.data.PaperType
import com.example.data.QuestIds
import com.example.data.SavedDrawing
import com.example.data.SummaryUiState
import com.example.data.UserProfile
import com.example.util.AppLanguage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "JournalVM"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

class JournalViewModel(
    private val repository: JournalRepository,
    private val summaryRepository: GeminiSummaryRepository,
    val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val todayKey = DateTimeUtil.todayKey()

    val profileState: StateFlow<DataUiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, DataUiState<UserProfile?>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing profile", root)
                emit(DataUiState.Error(root.message ?: "Profil yüklenemedi"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val pagesState: StateFlow<DataUiState<List<JournalPage>>> =
        repository.observePages(currentUserId)
            .map<List<JournalPage>, DataUiState<List<JournalPage>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing pages", root)
                emit(DataUiState.Error(root.message ?: "Sayfalar yüklenemedi"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val drawingsState: StateFlow<DataUiState<List<SavedDrawing>>> =
        repository.observeDrawings(currentUserId)
            .map<List<SavedDrawing>, DataUiState<List<SavedDrawing>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing drawings", root)
                emit(DataUiState.Error(root.message ?: "Çizimler yüklenemedi"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val dailyLogState: StateFlow<DailyActivityLog?> =
        repository.observeDailyLog(currentUserId, todayKey)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing daily log", fsError ?: error)
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _activePageId = MutableStateFlow<String?>(null)
    val activePageId: StateFlow<String?> = _activePageId.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _summaryState = MutableStateFlow<SummaryUiState>(SummaryUiState.Idle)
    val summaryState: StateFlow<SummaryUiState> = _summaryState.asStateFlow()

    private val _showQuotaDialog = MutableStateFlow(false)
    val showQuotaDialog: StateFlow<Boolean> = _showQuotaDialog.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage = _toastMessage.asSharedFlow()

    private var autoSaveJob: Job? = null
    private var summaryJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName)
        }
    }

    fun dismissQuotaDialog() {
        _showQuotaDialog.value = false
    }

    fun selectPage(pageId: String) {
        _activePageId.value = pageId
        _summaryState.value = SummaryUiState.Idle
        viewModelScope.launch {
            repository.updateLastOpenedPage(currentUserId, pageId)
        }
    }

    fun createNewPage(
        paperType: PaperType = PaperType.LINED,
        language: AppLanguage = AppLanguage.TR,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val profile = (profileState.value as? DataUiState.Success)?.data
                ?: UserProfile(userId = currentUserId, displayName = initialDisplayName)
            if (profile.remainingPages <= 0L) {
                _showQuotaDialog.value = true
                return@launch
            }
            val result = repository.createPage(currentUserId, profile, paperType)
            result.onSuccess { newId ->
                _activePageId.value = newId
                onCreated(newId)
                // Automatically evaluate Create Page daily quest (+5 pts)
                val questResult = repository.claimQuestReward(
                    currentUserId,
                    QuestIds.CREATE_PAGE,
                    5L
                )
                if (questResult.getOrNull() == true) {
                    _toastMessage.tryEmit(
                        if (language == AppLanguage.EN) "+5 pts! Daily quest: New journal page"
                        else "+5 puan! Günlük görev: Yeni sayfa oluşturuldu"
                    )
                }
                // Check 3-day streak quest (+10 pts)
                val projectedStreak = when (profile.lastJournalDate) {
                    DateTimeUtil.todayKey() -> profile.currentStreakDays.coerceAtLeast(1L)
                    DateTimeUtil.yesterdayKey() -> profile.currentStreakDays + 1L
                    else -> 1L
                }
                if (projectedStreak >= 3L) {
                    val streakReward = repository.claimQuestReward(
                        currentUserId,
                        QuestIds.STREAK_THREE_DAYS,
                        10L
                    )
                    if (streakReward.getOrNull() == true) {
                        _toastMessage.tryEmit(
                            if (language == AppLanguage.EN) "+10 pts! 3-day journaling streak achieved!"
                            else "+10 puan! 3 günlük seri görevi tamamlandı!"
                        )
                    }
                }
            }.onFailure { err ->
                if (err.message == "PAGE_QUOTA_EXHAUSTED") {
                    _showQuotaDialog.value = true
                } else {
                    _toastMessage.tryEmit(err.localizedMessage ?: "Sayfa oluşturulamadı")
                }
            }
        }
    }

    fun scheduleAutoSave(
        page: JournalPage,
        title: String,
        content: String,
        paperType: PaperType,
        tags: List<String>,
        mediaItems: List<MediaAttachment>
    ) {
        autoSaveJob?.cancel()
        _isSaving.value = true
        autoSaveJob = viewModelScope.launch {
            delay(650L)
            val result = repository.updatePageContent(
                userId = currentUserId,
                pageId = page.id,
                title = title,
                content = content,
                paperType = paperType,
                tags = tags,
                mediaItems = mediaItems
            )
            _isSaving.value = false
            result.onFailure { err ->
                _toastMessage.tryEmit(err.localizedMessage ?: "Otomatik kayıt hatası")
            }
        }
    }

    fun savePageImmediate(
        page: JournalPage,
        title: String,
        content: String,
        paperType: PaperType,
        tags: List<String>,
        mediaItems: List<MediaAttachment>,
        notifyPhotoQuest: Boolean = false,
        language: AppLanguage = AppLanguage.TR
    ) {
        autoSaveJob?.cancel()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updatePageContent(
                userId = currentUserId,
                pageId = page.id,
                title = title,
                content = content,
                paperType = paperType,
                tags = tags,
                mediaItems = mediaItems
            )
            _isSaving.value = false
            result.onSuccess {
                if (notifyPhotoQuest) {
                    val awarded = repository.claimQuestReward(
                        currentUserId,
                        QuestIds.ADD_PHOTO,
                        3L
                    ).getOrNull() == true
                    if (awarded) {
                        _toastMessage.tryEmit(
                            if (language == AppLanguage.EN) "+3 pts! Daily quest: Photo added"
                            else "+3 puan! Günlük görev: Fotoğraf eklendi"
                        )
                    }
                }
            }.onFailure { err ->
                _toastMessage.tryEmit(err.localizedMessage ?: "Kayıt başarısız")
            }
        }
    }

    fun attachDrawingToPage(
        page: JournalPage,
        drawingPath: String,
        drawingTitle: String,
        language: AppLanguage
    ) {
        val updatedMedia = page.parsedMedia + MediaAttachment(
            type = MediaAttachmentType.DRAWING.name,
            uri = drawingPath,
            name = drawingTitle,
            addedAtMillis = System.currentTimeMillis()
        )
        savePageImmediate(
            page = page,
            title = page.title,
            content = page.content,
            paperType = page.paperStyle,
            tags = page.tags,
            mediaItems = updatedMedia,
            notifyPhotoQuest = false,
            language = language
        )
    }

    fun savePageLocation(
        pageId: String,
        lat: Double,
        lng: Double,
        name: String,
        address: String,
        language: AppLanguage
    ) {
        viewModelScope.launch {
            repository.updatePageLocation(currentUserId, pageId, lat, lng, name, address)
                .onSuccess {
                    _toastMessage.tryEmit(
                        if (language == AppLanguage.EN) "Location saved to page!"
                        else "Konum ve zaman damgası sayfaya kaydedildi!"
                    )
                }
                .onFailure { err ->
                    _toastMessage.tryEmit(err.localizedMessage ?: "Konum kaydedilemedi")
                }
        }
    }

    fun deletePage(pageId: String, language: AppLanguage) {
        viewModelScope.launch {
            repository.deletePage(currentUserId, pageId)
                .onSuccess {
                    _toastMessage.tryEmit(
                        if (language == AppLanguage.EN) "Page deleted."
                        else "Sayfa silindi."
                    )
                }
                .onFailure { err ->
                    _toastMessage.tryEmit(err.localizedMessage ?: "Sayfa silinemedi")
                }
        }
    }

    fun summarizeOpenPage(page: JournalPage, currentText: String, currentTitle: String, language: AppLanguage) {
        val trimmed = currentText.trim()
        if (trimmed.isEmpty()) {
            _summaryState.value = SummaryUiState.Error(
                if (language == AppLanguage.EN) "Write a bit on this page first to generate a summary."
                else "Özet oluşturmak için önce bu sayfaya biraz metin yazın."
            )
            return
        }
        summaryJob?.cancel()
        summaryJob = viewModelScope.launch {
            summaryRepository.summarizePageStream(
                pageTitle = currentTitle,
                pageContent = trimmed,
                locationName = page.locationName,
                language = language
            ).collect { state ->
                _summaryState.value = state
                if (state is SummaryUiState.Success) {
                    repository.updatePageSummary(currentUserId, page.id, state.text)
                }
            }
        }
    }

    fun resetSummaryState() {
        summaryJob?.cancel()
        _summaryState.value = SummaryUiState.Idle
    }

    fun purchasePagePack(language: AppLanguage) {
        viewModelScope.launch {
            val profile = (profileState.value as? DataUiState.Success)?.data ?: return@launch
            repository.purchasePagePack(currentUserId, profile)
                .onSuccess { cost ->
                    _showQuotaDialog.value = false
                    _toastMessage.tryEmit(
                        if (language == AppLanguage.EN) "+100 pages unlocked for $cost pts!"
                        else "$cost puan karşılığında +100 kalıcı sayfa açıldı!"
                    )
                }
                .onFailure { err ->
                    val msg = if (err.message == "INSUFFICIENT_POINTS") {
                        if (language == AppLanguage.EN) "Not enough points yet."
                        else "Henüz yeterli puanınız yok."
                    } else {
                        err.localizedMessage ?: "Satın alma başarısız"
                    }
                    _toastMessage.tryEmit(msg)
                }
        }
    }

    fun completeMiniGame(gameId: String, rewardPoints: Long, alsoMemoryQuest: Boolean, language: AppLanguage) {
        viewModelScope.launch {
            val gameAwarded = repository.claimGameReward(currentUserId, gameId, rewardPoints).getOrNull() == true
            var totalEarned = if (gameAwarded) rewardPoints else 0L

            if (alsoMemoryQuest) {
                val questAwarded = repository.claimQuestReward(
                    currentUserId,
                    QuestIds.MEMORY_GAME,
                    5L
                ).getOrNull() == true
                if (questAwarded) totalEarned += 5L
            }

            if (totalEarned > 0L) {
                _toastMessage.tryEmit(
                    if (language == AppLanguage.EN) "Congratulations! You earned +$totalEarned points!"
                    else "Tebrikler! +$totalEarned puan kazandınız!"
                )
            } else {
                _toastMessage.tryEmit(
                    if (language == AppLanguage.EN) "Great game! Today's points for this game were already claimed."
                    else "Harika oyun! Bu oyunun bugünkü puanı zaten alındı."
                )
            }
        }
    }

    fun recordSavedDrawing(
        title: String,
        localFilePath: String,
        attachedPageId: String,
        strokeCount: Int,
        language: AppLanguage
    ) {
        viewModelScope.launch {
            repository.saveDrawingRecord(
                userId = currentUserId,
                title = title,
                localFilePath = localFilePath,
                attachedPageId = attachedPageId,
                strokeCount = strokeCount
            ).onSuccess {
                val questAwarded = repository.claimQuestReward(
                    currentUserId,
                    QuestIds.MAKE_DRAWING,
                    5L
                ).getOrNull() == true
                _toastMessage.tryEmit(
                    if (questAwarded) {
                        if (language == AppLanguage.EN) "Drawing saved! +5 pts quest completed!"
                        else "Çizim kaydedildi! +5 puan günlük görev kazanıldı!"
                    } else {
                        if (language == AppLanguage.EN) "Drawing saved!"
                        else "Çizim kaydedildi!"
                    }
                )
            }.onFailure { err ->
                _toastMessage.tryEmit(err.localizedMessage ?: "Çizim kaydedilemedi")
            }
        }
    }

    fun deleteDrawing(drawingId: String, language: AppLanguage) {
        viewModelScope.launch {
            repository.deleteDrawingRecord(currentUserId, drawingId)
                .onSuccess {
                    _toastMessage.tryEmit(
                        if (language == AppLanguage.EN) "Drawing removed."
                        else "Çizim silindi."
                    )
                }
                .onFailure { err ->
                    _toastMessage.tryEmit(err.localizedMessage ?: "Çizim silinemedi")
                }
        }
    }
}

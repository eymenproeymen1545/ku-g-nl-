package com.example.data

import androidx.annotation.Keep
import com.example.util.AppLanguage
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

enum class PaperType {
    LINED,
    GRID,
    DOTTED,
    BLANK,
    VINTAGE;

    companion object {
        fun fromRaw(raw: String?): PaperType =
            entries.firstOrNull { it.name == raw } ?: LINED
    }
}

enum class MediaAttachmentType {
    PHOTO,
    VIDEO,
    FILE,
    DRAWING;

    companion object {
        fun fromRaw(raw: String?): MediaAttachmentType =
            entries.firstOrNull { it.name == raw } ?: FILE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val totalPageQuota: Long = 100L,
    val pagesCreatedCount: Long = 0L,
    val pointsBalance: Long = 0L,
    val purchasedPackCount: Long = 0L,
    val currentStreakDays: Long = 0L,
    val lastJournalDate: String = "",
    val lastOpenedPageId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val remainingPages: Long
        get() = (totalPageQuota - pagesCreatedCount).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class MediaAttachment(
    val type: String = MediaAttachmentType.PHOTO.name,
    val uri: String = "",
    val name: String = "",
    val addedAtMillis: Long = 0L
) {
    val attachmentType: MediaAttachmentType
        get() = MediaAttachmentType.fromRaw(type)

    fun toMap(): Map<String, Any> = mapOf(
        "type" to type,
        "uri" to uri,
        "name" to name,
        "addedAtMillis" to addedAtMillis
    )
}

@Keep
@IgnoreExtraProperties
data class JournalPage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pageNumber: Long = 1L,
    val title: String = "",
    val content: String = "",
    val paperType: String = PaperType.LINED.name,
    val tags: List<String> = emptyList(),
    val mediaItems: List<Map<String, Any>> = emptyList(),
    val createdAtMillis: Long = 0L,
    val locationLat: Double? = null,
    val locationLng: Double? = null,
    val locationName: String? = null,
    val locationAddress: String? = null,
    val locationSavedAtMillis: Long? = null,
    val lastAiSummary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val paperStyle: PaperType
        get() = PaperType.fromRaw(paperType)

    val parsedMedia: List<MediaAttachment>
        get() = mediaItems.map { map ->
            MediaAttachment(
                type = map["type"] as? String ?: MediaAttachmentType.FILE.name,
                uri = map["uri"] as? String ?: "",
                name = map["name"] as? String ?: "",
                addedAtMillis = (map["addedAtMillis"] as? Number)?.toLong() ?: 0L
            )
        }

    val hasLocation: Boolean
        get() = locationLat != null && locationLng != null
}

@Keep
@IgnoreExtraProperties
data class SavedDrawing(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val localFilePath: String = "",
    val attachedPageId: String = "",
    val strokeCount: Long = 0L,
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val completedQuestIds: List<String> = emptyList(),
    val rewardedGameIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object PageEconomyCalculator {
    const val PAGES_PER_PACK = 100L

    /**
     * Exact pricing schedule:
     * Pack 1 (index 0): 100 points
     * Pack 2 (index 1): 102 points
     * Pack 3 (index 2): 104 points
     * Pack 4 (index 3): 106 points
     * Pack 5 (index 4): 108 points
     * Pack 6+ (index >= 5): previous price * 1.02 rounded UP (ceil), unlimited!
     */
    fun priceForPack(packIndex: Int): Long {
        if (packIndex <= 0) return 100L
        if (packIndex <= 4) return 100L + (packIndex * 2L)
        var price = 108L
        for (i in 5..packIndex) {
            price = ceil(price * 1.02).toLong()
        }
        return price
    }

    fun upcomingPacks(currentPurchasedCount: Int, count: Int = 6): List<Pair<Int, Long>> =
        (0 until count).map { offset ->
            val idx = currentPurchasedCount + offset
            (idx + 1) to priceForPack(idx)
        }
}

object QuestIds {
    const val CREATE_PAGE = "quest_create_page"
    const val MAKE_DRAWING = "quest_make_drawing"
    const val ADD_PHOTO = "quest_add_photo"
    const val STREAK_THREE_DAYS = "quest_streak_3_days"
    const val MEMORY_GAME = "quest_memory_game"
}

object GameIds {
    const val MEMORY_CARDS = "game_memory_cards"
    const val WORD_PUZZLE = "game_word_puzzle"
    const val NUMBER_MATCH = "game_number_match"
    const val LOGIC_PUZZLE = "game_logic_puzzle"
    const val DAILY_QUIZ = "game_daily_quiz"
}

data class QuestDefinition(
    val id: String,
    val titleTr: String,
    val titleEn: String,
    val descriptionTr: String,
    val descriptionEn: String,
    val rewardPoints: Long
) {
    fun title(lang: AppLanguage) = if (lang == AppLanguage.EN) titleEn else titleTr
    fun description(lang: AppLanguage) = if (lang == AppLanguage.EN) descriptionEn else descriptionTr
}

val ALL_DAILY_QUESTS = listOf(
    QuestDefinition(
        id = QuestIds.CREATE_PAGE,
        titleTr = "Bir günlük sayfası oluştur",
        titleEn = "Create a journal page",
        descriptionTr = "Bugün yeni bir anı sayfası aç ve düşüncelerini yaz.",
        descriptionEn = "Open a new page today and capture your thoughts.",
        rewardPoints = 5L
    ),
    QuestDefinition(
        id = QuestIds.MAKE_DRAWING,
        titleTr = "Bir çizim yap",
        titleEn = "Create a drawing",
        descriptionTr = "Çizim defterinde bir eskiz çizip kaydet.",
        descriptionEn = "Sketch something in the drawing pad and save it.",
        rewardPoints = 5L
    ),
    QuestDefinition(
        id = QuestIds.ADD_PHOTO,
        titleTr = "Bir fotoğraf ekle",
        titleEn = "Add a photo",
        descriptionTr = "Bir günlük sayfana galerinden fotoğraf ekle.",
        descriptionEn = "Attach a photo from your gallery to any page.",
        rewardPoints = 3L
    ),
    QuestDefinition(
        id = QuestIds.STREAK_THREE_DAYS,
        titleTr = "Üç gün boyunca günlük tut",
        titleEn = "Journal for 3 consecutive days",
        descriptionTr = "Üst üste 3 gün boyunca günlük tutarak serini tamamla.",
        descriptionEn = "Maintain a 3-day consecutive journaling streak.",
        rewardPoints = 10L
    ),
    QuestDefinition(
        id = QuestIds.MEMORY_GAME,
        titleTr = "Bir hafıza oyununu tamamla",
        titleEn = "Complete a memory game",
        descriptionTr = "Hafıza kartları oyununu başarıyla bitir.",
        descriptionEn = "Finish a round of the Memory Cards mini-game.",
        rewardPoints = 5L
    )
)

object DateTimeUtil {
    fun todayKey(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date(nowMillis))
    }

    fun yesterdayKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(cal.time)
    }

    fun formatFullDateTime(millis: Long, language: AppLanguage): String {
        val safeMillis = if (millis > 0L) millis else System.currentTimeMillis()
        val locale = if (language == AppLanguage.EN) Locale.US else Locale("tr", "TR")
        val dateFmt = SimpleDateFormat("dd MMMM yyyy, EEEE", locale)
        val timeFmt = SimpleDateFormat("HH:mm", locale)
        return "${dateFmt.format(Date(safeMillis))} • ${timeFmt.format(Date(safeMillis))}"
    }

    fun formatShortDate(millis: Long, language: AppLanguage): String {
        val safeMillis = if (millis > 0L) millis else System.currentTimeMillis()
        val locale = if (language == AppLanguage.EN) Locale.US else Locale("tr", "TR")
        val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", locale)
        return fmt.format(Date(safeMillis))
    }

    /**
     * Computes how many years (and months/days) have elapsed since `createdMillis`,
     * fulfilling "otomatik olarak oraya saati, günü ve tarihi atsın, kaç yıl olduğunu da söylesin".
     */
    fun formatElapsedYears(createdMillis: Long, language: AppLanguage, nowMillis: Long = System.currentTimeMillis()): String {
        val safeCreated = if (createdMillis > 0L) createdMillis else nowMillis
        val diffMillis = (nowMillis - safeCreated).coerceAtLeast(0L)
        val totalDays = diffMillis / (1000L * 60L * 60L * 24L)
        val years = totalDays / 365L
        val remainingDaysAfterYears = totalDays % 365L
        val months = remainingDaysAfterYears / 30L
        val days = remainingDaysAfterYears % 30L

        return if (language == AppLanguage.EN) {
            when {
                years > 0L && months > 0L -> "$years yr $months mo ago"
                years > 0L -> "$years year(s) ago"
                months > 0L -> "0 yr • $months mo ago"
                days > 0L -> "0 yr • $days day(s) ago"
                else -> "Today (0 yr)"
            }
        } else {
            when {
                years > 0L && months > 0L -> "$years yıl $months ay önce"
                years > 0L -> "$years yıl önce"
                months > 0L -> "0 yıl • $months ay önce"
                days > 0L -> "0 yıl • $days gün önce"
                else -> "Bugün (0 yıl)"
            }
        }
    }
}

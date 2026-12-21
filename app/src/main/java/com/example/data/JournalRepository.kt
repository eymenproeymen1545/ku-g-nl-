package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class JournalRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun pagesCol(uid: String) = userDoc(uid).collection("pages")
    private fun drawingsCol(uid: String) = userDoc(uid).collection("drawings")
    private fun dailyLogsCol(uid: String) = userDoc(uid).collection("dailyLogs")

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePages(userId: String): Flow<List<JournalPage>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/pages"
        emitAll(
            pagesCol(uid)
                .orderBy("pageNumber", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        JournalPage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDrawings(userId: String): Flow<List<SavedDrawing>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/drawings"
        emitAll(
            drawingsCol(uid)
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedDrawing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDailyLog(userId: String, dateKey: String): Flow<DailyActivityLog?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/dailyLogs/$dateKey"
        emitAll(
            dailyLogsCol(uid).document(dateKey)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DailyActivityLog::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName.trim().take(100)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "totalPageQuota" to 100L,
                    "pagesCreatedCount" to 0L,
                    "pointsBalance" to 0L,
                    "purchasedPackCount" to 0L,
                    "currentStreakDays" to 0L,
                    "lastJournalDate" to "",
                    "lastOpenedPageId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createPage(
        userId: String,
        profile: UserProfile,
        paperType: PaperType = PaperType.LINED,
        initialTitle: String = "",
        initialContent: String = ""
    ): Result<String> {
        var path = "users/$userId/pages"
        return try {
            val uid = requireUserId(userId)
            if (profile.pagesCreatedCount >= profile.totalPageQuota) {
                return Result.failure(IllegalStateException("PAGE_QUOTA_EXHAUSTED"))
            }

            val newPageNumber = profile.pagesCreatedCount + 1L
            val nowMillis = System.currentTimeMillis()
            val today = DateTimeUtil.todayKey(nowMillis)
            val yesterday = DateTimeUtil.yesterdayKey(nowMillis)

            val newStreak = when (profile.lastJournalDate) {
                today -> profile.currentStreakDays.coerceAtLeast(1L)
                yesterday -> profile.currentStreakDays + 1L
                else -> 1L
            }

            val pageRef = pagesCol(uid).document()
            path = pageRef.path
            val pagePayload = mapOf(
                "userId" to uid,
                "pageNumber" to newPageNumber,
                "title" to initialTitle.take(200),
                "content" to initialContent.take(50000),
                "paperType" to paperType.name,
                "tags" to emptyList<String>(),
                "mediaItems" to emptyList<Map<String, Any>>(),
                "createdAtMillis" to nowMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(pageRef, pagePayload)
            batch.update(
                userDoc(uid),
                mapOf(
                    "pagesCreatedCount" to newPageNumber,
                    "currentStreakDays" to newStreak,
                    "lastJournalDate" to today,
                    "lastOpenedPageId" to pageRef.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(pageRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePageContent(
        userId: String,
        pageId: String,
        title: String,
        content: String,
        paperType: PaperType,
        tags: List<String>,
        mediaItems: List<MediaAttachment>
    ): Result<Unit> {
        val path = "users/$userId/pages/$pageId"
        return try {
            val uid = requireUserId(userId)
            require(pageId.isNotBlank()) { "Page ID cannot be blank" }
            val safeTags = tags.map { it.trim().take(32) }.filter { it.isNotEmpty() }.distinct().take(20)
            val safeMedia = mediaItems.take(25).map { it.toMap() }
            pagesCol(uid).document(pageId).update(
                mapOf(
                    "title" to title.take(200),
                    "content" to content.take(50000),
                    "paperType" to paperType.name,
                    "tags" to safeTags,
                    "mediaItems" to safeMedia,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePageLocation(
        userId: String,
        pageId: String,
        lat: Double,
        lng: Double,
        name: String,
        address: String
    ): Result<Unit> {
        val path = "users/$userId/pages/$pageId"
        return try {
            val uid = requireUserId(userId)
            require(pageId.isNotBlank()) { "Page ID cannot be blank" }
            pagesCol(uid).document(pageId).update(
                mapOf(
                    "locationLat" to lat.coerceIn(-90.0, 90.0),
                    "locationLng" to lng.coerceIn(-180.0, 180.0),
                    "locationName" to name.take(200),
                    "locationAddress" to address.take(400),
                    "locationSavedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePageSummary(
        userId: String,
        pageId: String,
        summary: String
    ): Result<Unit> {
        val path = "users/$userId/pages/$pageId"
        return try {
            val uid = requireUserId(userId)
            require(pageId.isNotBlank()) { "Page ID cannot be blank" }
            pagesCol(uid).document(pageId).update(
                mapOf(
                    "lastAiSummary" to summary.take(4000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes a page WITHOUT decrementing pagesCreatedCount
     * (per requirement: deleted pages never refund page quota).
     */
    suspend fun deletePage(userId: String, pageId: String): Result<Unit> {
        val path = "users/$userId/pages/$pageId"
        return try {
            val uid = requireUserId(userId)
            require(pageId.isNotBlank()) { "Page ID cannot be blank" }
            pagesCol(uid).document(pageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLastOpenedPage(userId: String, pageId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).update(
                mapOf(
                    "lastOpenedPageId" to pageId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun purchasePagePack(userId: String, profile: UserProfile): Result<Long> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val packCost = PageEconomyCalculator.priceForPack(profile.purchasedPackCount.toInt())
            if (profile.pointsBalance < packCost) {
                return Result.failure(IllegalStateException("INSUFFICIENT_POINTS"))
            }
            userDoc(uid).update(
                mapOf(
                    "pointsBalance" to (profile.pointsBalance - packCost),
                    "totalPageQuota" to (profile.totalPageQuota + PageEconomyCalculator.PAGES_PER_PACK),
                    "purchasedPackCount" to (profile.purchasedPackCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(packCost)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Awards quest points once per calendar day (anti-abuse: checks & updates dailyLogs/{dateKey} atomically).
     * Returns true if reward was newly granted, false if already claimed today.
     */
    suspend fun claimQuestReward(
        userId: String,
        questId: String,
        rewardPoints: Long,
        dateKey: String = DateTimeUtil.todayKey()
    ): Result<Boolean> {
        val logPath = "users/$userId/dailyLogs/$dateKey"
        return try {
            val uid = requireUserId(userId)
            val logRef = dailyLogsCol(uid).document(dateKey)
            val userRef = userDoc(uid)

            val newlyAwarded = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val logSnap = tx.get(logRef)
                val currentPoints = (userSnap.getLong("pointsBalance") ?: 0L)

                if (!logSnap.exists()) {
                    tx.set(
                        logRef,
                        mapOf(
                            "userId" to uid,
                            "dateKey" to dateKey,
                            "completedQuestIds" to listOf(questId),
                            "rewardedGameIds" to emptyList<String>(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        userRef,
                        mapOf(
                            "pointsBalance" to (currentPoints + rewardPoints),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    true
                } else {
                    @Suppress("UNCHECKED_CAST")
                    val existingQuests = (logSnap.get("completedQuestIds") as? List<String>) ?: emptyList()
                    if (questId in existingQuests) {
                        false
                    } else {
                        val updated = (existingQuests + questId).distinct().take(20)
                        tx.update(
                            logRef,
                            mapOf(
                                "completedQuestIds" to updated,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.update(
                            userRef,
                            mapOf(
                                "pointsBalance" to (currentPoints + rewardPoints),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        true
                    }
                }
            }.await()
            Result.success(newlyAwarded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }

    /**
     * Awards mini-game points once per game per calendar day (anti-abuse).
     */
    suspend fun claimGameReward(
        userId: String,
        gameId: String,
        rewardPoints: Long,
        dateKey: String = DateTimeUtil.todayKey()
    ): Result<Boolean> {
        val logPath = "users/$userId/dailyLogs/$dateKey"
        return try {
            val uid = requireUserId(userId)
            val logRef = dailyLogsCol(uid).document(dateKey)
            val userRef = userDoc(uid)

            val newlyAwarded = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val logSnap = tx.get(logRef)
                val currentPoints = (userSnap.getLong("pointsBalance") ?: 0L)

                if (!logSnap.exists()) {
                    tx.set(
                        logRef,
                        mapOf(
                            "userId" to uid,
                            "dateKey" to dateKey,
                            "completedQuestIds" to emptyList<String>(),
                            "rewardedGameIds" to listOf(gameId),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        userRef,
                        mapOf(
                            "pointsBalance" to (currentPoints + rewardPoints),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    true
                } else {
                    @Suppress("UNCHECKED_CAST")
                    val existingGames = (logSnap.get("rewardedGameIds") as? List<String>) ?: emptyList()
                    if (gameId in existingGames) {
                        false
                    } else {
                        val updated = (existingGames + gameId).distinct().take(20)
                        tx.update(
                            logRef,
                            mapOf(
                                "rewardedGameIds" to updated,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.update(
                            userRef,
                            mapOf(
                                "pointsBalance" to (currentPoints + rewardPoints),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        true
                    }
                }
            }.await()
            Result.success(newlyAwarded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }

    suspend fun saveDrawingRecord(
        userId: String,
        title: String,
        localFilePath: String,
        attachedPageId: String,
        strokeCount: Int
    ): Result<String> {
        var path = "users/$userId/drawings"
        return try {
            val uid = requireUserId(userId)
            val ref = drawingsCol(uid).document()
            path = ref.path
            val safeTitle = title.trim().ifBlank { "Çizim" }.take(120)
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "localFilePath" to localFilePath.take(500),
                    "attachedPageId" to attachedPageId.take(128),
                    "strokeCount" to strokeCount.toLong().coerceAtLeast(0L),
                    "createdAtMillis" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDrawingRecord(userId: String, drawingId: String): Result<Unit> {
        val path = "users/$userId/drawings/$drawingId"
        return try {
            val uid = requireUserId(userId)
            require(drawingId.isNotBlank()) { "Drawing ID cannot be blank" }
            drawingsCol(uid).document(drawingId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

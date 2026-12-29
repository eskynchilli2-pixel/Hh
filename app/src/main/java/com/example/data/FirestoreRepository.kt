package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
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

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    suspend fun setNetworkEnabled(enabled: Boolean) {
        try {
            if (enabled) {
                db.enableNetwork().await()
            } else {
                db.disableNetwork().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "network_toggle")
        }
    }

    fun observeAccount(uid: String): Flow<UserAccount?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureAccountInitialized(uid: String, displayName: String): Result<UserAccount> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Authenticated user mismatch." }
            val snap = userDoc(uid).get().await()
            val now = System.currentTimeMillis()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifEmpty { "Creator" }.take(80)
                val nextReset = now + WEEK_DURATION_MS
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "weeklyCreditsRemaining" to WEEKLY_CREDIT_ALLOWANCE.toLong(),
                    "weeklyCreditsLimit" to WEEKLY_CREDIT_ALLOWANCE.toLong(),
                    "weekResetEpochMs" to nextReset,
                    "defaultModelId" to "nexus_general",
                    "defaultLanguage" to "Auto",
                    "darkModeEnabled" to true,
                    "humanToneEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userDoc(uid).set(payload).await()
                return Result.success(
                    UserAccount(
                        id = uid,
                        userId = uid,
                        displayName = safeName,
                        weeklyCreditsRemaining = WEEKLY_CREDIT_ALLOWANCE.toLong(),
                        weeklyCreditsLimit = WEEKLY_CREDIT_ALLOWANCE.toLong(),
                        weekResetEpochMs = nextReset,
                    )
                )
            }
            val account = snap.toObject(
                UserAccount::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: UserAccount(id = uid, userId = uid)

            // Automatic weekly 10,000 credits reset
            if (account.weekResetEpochMs <= now) {
                val nextReset = now + WEEK_DURATION_MS
                userDoc(uid).update(
                    mapOf(
                        "weeklyCreditsRemaining" to WEEKLY_CREDIT_ALLOWANCE.toLong(),
                        "weekResetEpochMs" to nextReset,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(
                    account.copy(
                        weeklyCreditsRemaining = WEEKLY_CREDIT_ALLOWANCE.toLong(),
                        weekResetEpochMs = nextReset,
                    )
                )
            } else {
                Result.success(account)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun spendCredits(uid: String, currentRemaining: Long, amount: Int): Result<Long> {
        val path = "users/$uid"
        return try {
            requireUserId()
            val next = (currentRemaining - amount.coerceAtLeast(0)).coerceIn(0L, WEEKLY_CREDIT_ALLOWANCE.toLong())
            userDoc(uid).update(
                mapOf(
                    "weeklyCreditsRemaining" to next,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        uid: String,
        defaultModelId: String? = null,
        defaultLanguage: String? = null,
        darkModeEnabled: Boolean? = null,
        humanToneEnabled: Boolean? = null,
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            defaultModelId?.let { updates["defaultModelId"] = it.take(40) }
            defaultLanguage?.let { updates["defaultLanguage"] = it.take(40) }
            darkModeEnabled?.let { updates["darkModeEnabled"] = it }
            humanToneEnabled?.let { updates["humanToneEnabled"] = it }
            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeThreads(uid: String): Flow<List<ChatThread>> = flow {
        val path = "users/$uid/threads"
        emitAll(
            userDoc(uid).collection("threads")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatThread::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createThread(
        uid: String,
        title: String,
        bot: BotPersona,
        modelId: String,
    ): Result<String> {
        val path = "users/$uid/threads"
        return try {
            requireUserId()
            val docRef = userDoc(uid).collection("threads").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifEmpty { "New Chat" }.take(120),
                "botId" to bot.id.take(80),
                "botName" to bot.name.take(60),
                "modelId" to modelId.take(40),
                "lastPreview" to "",
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateThreadSummary(
        uid: String,
        threadId: String,
        title: String? = null,
        modelId: String? = null,
        lastPreview: String,
        incrementCount: Long = 1L,
    ): Result<Unit> {
        val path = "users/$uid/threads/$threadId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "lastPreview" to lastPreview.replace("\n", " ").take(200),
                "messageCount" to FieldValue.increment(incrementCount),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            title?.let { updates["title"] = it.trim().ifEmpty { "New Chat" }.take(120) }
            modelId?.let { updates["modelId"] = it.take(40) }
            userDoc(uid).collection("threads").document(threadId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteThread(uid: String, threadId: String): Result<Unit> {
        val path = "users/$uid/threads/$threadId"
        return try {
            requireUserId()
            val threadRef = userDoc(uid).collection("threads").document(threadId)
            val msgs = threadRef.collection("messages").limit(200).get().await()
            val batch = db.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(threadRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(uid: String, threadId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$uid/threads/$threadId/messages"
        emitAll(
            userDoc(uid).collection("threads").document(threadId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(120)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addMessage(
        uid: String,
        threadId: String,
        role: String,
        text: String,
        modelLabel: String,
        thoughtSummary: String? = null,
        attachmentSummary: String? = null,
        creditsCost: Int = 0,
    ): Result<String> {
        val path = "users/$uid/threads/$threadId/messages"
        return try {
            requireUserId()
            val docRef = userDoc(uid).collection("threads").document(threadId)
                .collection("messages").document()
            val raw = mutableMapOf<String, Any?>(
                "userId" to uid,
                "role" to if (role == "assistant") "assistant" else "user",
                "text" to text.take(25000),
                "modelLabel" to modelLabel.take(60),
                "thoughtSummary" to thoughtSummary?.take(1000)?.takeIf { it.isNotBlank() },
                "attachmentSummary" to attachmentSummary?.take(300)?.takeIf { it.isNotBlank() },
                "creditsCost" to creditsCost.coerceIn(0, 2000).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            @Suppress("UNCHECKED_CAST")
            val payload = raw.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeCustomBots(uid: String): Flow<List<CustomBot>> = flow {
        val path = "users/$uid/bots"
        emitAll(
            userDoc(uid).collection("bots")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomBot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCustomBot(
        uid: String,
        botId: String?,
        name: String,
        tagline: String,
        systemPrompt: String,
        defaultModelId: String,
        tone: BotTone,
        accentKey: String,
        iconKey: String,
    ): Result<String> {
        val path = "users/$uid/bots"
        return try {
            requireUserId()
            val cleanName = name.trim().take(50)
            require(cleanName.isNotEmpty()) { "Bot name is required." }
            val cleanPrompt = systemPrompt.trim().take(4000)
            require(cleanPrompt.isNotEmpty()) { "Bot instructions are required." }
            val safeAccent = accentKey.takeIf { it in setOf("cyan", "violet", "amber", "emerald", "rose") } ?: "cyan"
            if (botId.isNullOrBlank()) {
                val docRef = userDoc(uid).collection("bots").document()
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "tagline" to tagline.trim().take(120),
                        "systemPrompt" to cleanPrompt,
                        "defaultModelId" to defaultModelId.take(40),
                        "tone" to tone.wireValue,
                        "accentKey" to safeAccent,
                        "iconKey" to iconKey.take(30).ifEmpty { "spark" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                userDoc(uid).collection("bots").document(botId).update(
                    mapOf(
                        "name" to cleanName,
                        "tagline" to tagline.trim().take(120),
                        "systemPrompt" to cleanPrompt,
                        "defaultModelId" to defaultModelId.take(40),
                        "tone" to tone.wireValue,
                        "accentKey" to safeAccent,
                        "iconKey" to iconKey.take(30).ifEmpty { "spark" },
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(botId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomBot(uid: String, botId: String): Result<Unit> {
        val path = "users/$uid/bots/$botId"
        return try {
            requireUserId()
            userDoc(uid).collection("bots").document(botId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeCreations(uid: String): Flow<List<StudioCreation>> = flow {
        val path = "users/$uid/creations"
        emitAll(
            userDoc(uid).collection("creations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudioCreation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addCreation(
        uid: String,
        kind: String,
        prompt: String,
        resultSummary: String,
        aspectRatio: String? = null,
        resolution: String? = null,
        localFilePath: String? = null,
        creditsCost: Int,
    ): Result<String> {
        val path = "users/$uid/creations"
        return try {
            requireUserId()
            val docRef = userDoc(uid).collection("creations").document()
            val raw = mutableMapOf<String, Any?>(
                "userId" to uid,
                "kind" to kind,
                "prompt" to prompt.trim().ifEmpty { "Studio creation" }.take(1500),
                "resultSummary" to resultSummary.take(12000),
                "aspectRatio" to aspectRatio?.take(16),
                "resolution" to resolution?.take(16),
                "localFilePath" to localFilePath?.take(500),
                "creditsCost" to creditsCost.coerceIn(0, 2000).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            @Suppress("UNCHECKED_CAST")
            val payload = raw.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCreation(uid: String, creationId: String): Result<Unit> {
        val path = "users/$uid/creations/$creationId"
        return try {
            requireUserId()
            userDoc(uid).collection("creations").document(creationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}

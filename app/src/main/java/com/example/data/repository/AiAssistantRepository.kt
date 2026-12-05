package com.example.data.repository

import android.util.Log
import com.example.data.firebase.AppCheckInitStatus
import com.example.data.firebase.OperationType
import com.example.data.local.LocalWorkspaceStore
import com.example.data.local.isOfflineLocalUser
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSession
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiAssistantRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeneratedRoadmapStep(
    val title: String,
    val summary: String,
    val checklist: List<String>,
)

class AiAssistantRepository(
    private val rawDb: FirebaseFirestore?,
    private val rawAuth: FirebaseAuth?,
    private val localStore: LocalWorkspaceStore,
) {
    private val db: FirebaseFirestore
        get() = checkNotNull(rawDb) { "Firebase belum dikonfigurasi pada build ini. Gunakan Mode Offline." }
    private val auth: FirebaseAuth
        get() = checkNotNull(rawAuth) { "Firebase Auth belum dikonfigurasi pada build ini. Gunakan Mode Offline." }
    private val chatSystemInstruction = content {
        text(
            "Kamu adalah Asisten Produktivitas Pribadi di aplikasi DhanPro. " +
                "Bantu pengguna merapikan catatan mentah, membuat ringkasan terstruktur dengan poin penting dan langkah aksi nyata, " +
                "serta menyusun materi belajar atau rencana kerja dalam bahasa Indonesia yang jelas, rapi, dan suportif."
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = chatSystemInstruction,
        )

    private val primaryChatModel by lazy {
        createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val roadmapSchema = Schema.obj(
        properties = mapOf(
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short topic title for the roadmap node"),
                        "summary" to Schema.string(description = "1-2 sentence learning summary"),
                        "checklist" to Schema.array(
                            items = Schema.string(),
                            description = "2 to 4 actionable sub-tasks"
                        )
                    )
                ),
                description = "Ordered 4 to 7 learning roadmap steps"
            )
        )
    )

    private fun createRoadmapModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = roadmapSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryRoadmapModel by lazy {
        createRoadmapModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackRoadmapModel by lazy {
        createRoadmapModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun ensureAiReady(): Boolean {
        if (rawDb == null) return false
        return true
    }

    private suspend fun diagnoseAndMapAiError(e: Exception): Exception {
        val raw = buildString {
            append(e.message.orEmpty())
            val causeMsg = e.cause?.message
            if (!causeMsg.isNullOrBlank() && causeMsg !in e.message.orEmpty()) {
                append(" | cause: ")
                append(causeMsg)
            }
        }.trim()
        val lower = raw.lowercase()
        val msg = when {
            rawDb == null || "default firebaseapp is not initialized" in lower ->
                "Layanan Gemini AI belum aktif pada build APK ini karena konfigurasi Firebase belum terpasang."
            "app check" in lower || "appcheck" in lower || "403" in lower || "permission_denied" in lower -> {
                val provider = AppCheckInitStatus.providerLabel
                val initErr = AppCheckInitStatus.initError
                val recordedTokenErr = AppCheckInitStatus.lastTokenError
                val tokenDiag = if (!recordedTokenErr.isNullOrBlank()) {
                    "Token awal gagal: $recordedTokenErr"
                } else {
                    try {
                        val tokenResult = withTimeout(4_000L) {
                            FirebaseAppCheck.getInstance().getAppCheckToken(false).await()
                        }
                        if (tokenResult.token.isNotBlank()) "Token App Check terbit" else "Token App Check kosong"
                    } catch (tokenEx: CancellationException) {
                        currentCoroutineContext().ensureActive()
                        "Token check dibatalkan"
                    } catch (tokenEx: Exception) {
                        val latestErr = AppCheckInitStatus.lastTokenError
                        if (!latestErr.isNullOrBlank() && "too many attempts".equals(tokenEx.message?.trim(), ignoreCase = true)) {
                            "Token awal gagal: $latestErr"
                        } else {
                            "Gagal ambil token: ${tokenEx.localizedMessage ?: tokenEx.javaClass.simpleName}"
                        }
                    }
                }
                val extra = buildList {
                    add("Provider: $provider")
                    if (!initErr.isNullOrBlank()) add("Init: $initErr")
                    add(tokenDiag)
                    if (raw.isNotBlank()) add("Detail: ${raw.take(220)}")
                }.joinToString(" • ")
                "Akses Gemini AI ditolak (403). $extra"
            }
            "timeout" in lower || e is RequestTimeoutException ->
                "Koneksi ke Gemini AI melebihi batas waktu. Periksa jaringan internet Anda lalu coba lagi."
            "quota" in lower || "429" in lower || "resource" in lower || e is QuotaExceededException ->
                "Batas kuota permintaan Gemini AI sementara tercapai. Tunggu beberapa saat lalu coba lagi."
            "network" in lower || "unable to resolve host" in lower || "unavailable" in lower ->
                "Tidak dapat terhubung ke server Gemini AI. Periksa koneksi internet Anda."
            else -> e.localizedMessage ?: "Gagal menghubungi Gemini AI. Silakan coba lagi."
        }
        return IllegalStateException(msg, e)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun observeChatSessions(userId: String): Flow<List<ChatSession>> {
        if (isOfflineLocalUser(userId)) {
            return localStore.observeChatSessions(userId)
        }
        val path = "users/$userId/chat_sessions"
        return observeUserCollection<ChatSession>(
            auth = auth,
            userId = userId,
            path = path,
            queryProvider = { db.collection("users").document(userId).collection("chat_sessions") },
            transform = { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
        ).onEach { localStore.mirrorChatSessions(userId, it) }
    }

    fun observeChatMessages(userId: String, sessionId: String): Flow<List<ChatMessage>> {
        if (isOfflineLocalUser(userId)) {
            return localStore.observeChatMessages(userId, sessionId)
        }
        val path = "users/$userId/chat_sessions/$sessionId/messages"
        return observeUserCollection<ChatMessage>(
            auth = auth,
            userId = userId,
            path = path,
            queryProvider = {
                db.collection("users").document(userId)
                    .collection("chat_sessions").document(sessionId)
                    .collection("messages")
            },
            transform = { list -> list.sortedBy { it.createdAt ?: Timestamp(0, 0) } }
        ).onEach { localStore.mirrorChatMessages(userId, sessionId, it) }
    }

    suspend fun createChatSession(userId: String, title: String = "Chat Baru"): Result<String> {
        val cleanTitle = title.trim().ifEmpty { "Chat Baru" }.take(140)
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.createChatSession(userId, cleanTitle) }
        }
        var docPath = "users/$userId/chat_sessions"
        return safeFirestoreWrite(OperationType.CREATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("chat_sessions").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "title" to cleanTitle,
                    "lastMessagePreview" to "Percakapan baru dimulai",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            docRef.id
        }
    }

    suspend fun deleteChatSession(userId: String, sessionId: String): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.deleteChatSession(userId, sessionId) }
        }
        var docPath = "users/$userId/chat_sessions/$sessionId"
        return safeFirestoreWrite(OperationType.DELETE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val sessionRef = db.collection("users").document(uid).collection("chat_sessions").document(sessionId)
            docPath = sessionRef.path
            val msgs = sessionRef.collection("messages").get().await()
            val batch = db.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(sessionRef)
            batch.commit().await()
        }
    }

    suspend fun sendChatTurn(
        userId: String,
        sessionId: String,
        userPrompt: String,
        priorMessages: List<ChatMessage>,
        isFirstTurn: Boolean,
        onStreamingText: (String) -> Unit,
    ): Result<String> {
        val cleanPrompt = userPrompt.trim().take(40000)
        if (cleanPrompt.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pesan tidak boleh kosong."))
        }
        if (!ensureAiReady()) {
            return Result.failure(
                IllegalStateException("Gemini AI memerlukan konfigurasi Firebase yang valid pada build aplikasi ini.")
            )
        }

        return try {
            val isLocal = isOfflineLocalUser(userId)
            val updatedTitle = if (isFirstTurn) {
                cleanPrompt.lines().firstOrNull().orEmpty().trim().take(60).ifEmpty { "Diskusi AI" }
            } else null

            if (isLocal) {
                localStore.appendOfflineChatMessage(
                    userId = userId,
                    sessionId = sessionId,
                    role = "USER",
                    content = cleanPrompt,
                    newTitle = updatedTitle,
                )
            } else {
                val uid = requireAuthenticatedUid(auth, userId)
                val sessionRef = db.collection("users").document(uid)
                    .collection("chat_sessions").document(sessionId)
                val messagesCol = sessionRef.collection("messages")

                messagesCol.document().set(
                    mapOf(
                        "role" to "USER",
                        "content" to cleanPrompt,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            val history = priorMessages.takeLast(12).map { msg ->
                val roleName = if (msg.role == "MODEL") "model" else "user"
                content(roleName) { text(msg.content) }
            }

            val replyText = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val chat = model.startChat(history = history)
                val accumulated = StringBuilder()
                chat.sendMessageStream(cleanPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onStreamingText(accumulated.toString())
                    }
                }
                accumulated.toString()
            }

            if (replyText.isBlank()) {
                return Result.failure(IllegalStateException("Gemini mengembalikan respons kosong."))
            }

            val finalReply = replyText.take(40000)
            if (isLocal) {
                localStore.appendOfflineChatMessage(
                    userId = userId,
                    sessionId = sessionId,
                    role = "MODEL",
                    content = finalReply,
                    newTitle = updatedTitle,
                )
            } else {
                val uid = requireAuthenticatedUid(auth, userId)
                val sessionRef = db.collection("users").document(uid)
                    .collection("chat_sessions").document(sessionId)
                val messagesCol = sessionRef.collection("messages")

                messagesCol.document().set(
                    mapOf(
                        "role" to "MODEL",
                        "content" to finalReply,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()

                val sessionUpdate = mutableMapOf<String, Any>(
                    "lastMessagePreview" to finalReply.replace("\n", " ").take(120),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (updatedTitle != null) {
                    sessionUpdate["title"] = updatedTitle
                }
                sessionRef.update(sessionUpdate).await()
            }

            Result.success(finalReply)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI chat turn failed", e)
            Result.failure(diagnoseAndMapAiError(e))
        }
    }

    suspend fun extractRoadmapFromContent(
        roadmapTitle: String,
        sourceContent: String,
    ): Result<List<GeneratedRoadmapStep>> {
        if (!ensureAiReady()) {
            return Result.failure(
                IllegalStateException("Gemini AI memerlukan konfigurasi Firebase yang valid pada build aplikasi ini.")
            )
        }
        return try {
            val prompt = "Ubah materi berikut menjadi langkah-langkah Learning Roadmap terstruktur " +
                "berjudul '$roadmapTitle' (4 sampai 7 tahap berurutan dalam Bahasa Indonesia).\n\nMateri:\n$sourceContent"
            val jsonString = runWithFallback(primaryRoadmapModel, fallbackRoadmapModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Respons struktur roadmap kosong."))
            }
            val root = JSONObject(jsonString)
            val arr = root.getJSONArray("steps")
            val parsed = (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                val checklistArr = obj.optJSONArray("checklist")
                val checklist = if (checklistArr != null) {
                    (0 until checklistArr.length()).map { cIdx -> "0|${checklistArr.getString(cIdx)}" }
                } else emptyList()
                GeneratedRoadmapStep(
                    title = obj.getString("title").take(140),
                    summary = obj.optString("summary", "").take(1000),
                    checklist = checklist.take(10),
                )
            }
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to extract structured roadmap JSON", e)
            Result.failure(diagnoseAndMapAiError(e))
        }
    }
}

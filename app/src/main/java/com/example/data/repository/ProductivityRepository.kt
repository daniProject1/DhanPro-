package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.firebase.OperationType
import com.example.data.local.LocalWorkspaceStore
import com.example.data.local.isOfflineLocalUser
import com.example.data.model.ActivityLog
import com.example.data.model.ChecklistEntry
import com.example.data.model.NoteItem
import com.example.data.model.NotePaperColor
import com.example.data.model.PersonalWish
import com.example.data.model.TodoItem
import com.example.data.model.TodoPriority
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class ProductivityRepository(
    private val rawDb: FirebaseFirestore?,
    private val rawAuth: FirebaseAuth?,
    private val localStore: LocalWorkspaceStore,
    private val isOnlineProvider: () -> Boolean = { true },
) {
    private val db: FirebaseFirestore
        get() = checkNotNull(rawDb) { "Firebase belum dikonfigurasi pada build ini. Gunakan Mode Offline." }
    private val auth: FirebaseAuth
        get() = checkNotNull(rawAuth) { "Firebase Auth belum dikonfigurasi pada build ini. Gunakan Mode Offline." }
    // region Notes
    fun observeNotes(userId: String): Flow<List<NoteItem>> {
        if (isOfflineLocalUser(userId)) {
            return localStore.observeNotes(userId)
        }
        val path = "users/$userId/notes"
        return observeUserCollection(
            auth = auth,
            userId = userId,
            path = path,
            queryProvider = { db.collection("users").document(userId).collection("notes") },
            transform = { list ->
                list.sortedWith(
                    compareByDescending<NoteItem> { it.pinned }
                        .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                )
            }
        ).onEach { localStore.mirrorNotes(userId, it) }
    }

    suspend fun createNote(
        userId: String,
        title: String,
        content: String,
        folderId: String?,
        category: String,
        paperColor: NotePaperColor,
        pinned: Boolean,
        checklist: List<String>,
        imagePaths: List<String>,
    ): Result<String> {
        val cleanTitle = title.trim().ifEmpty { "Catatan Tanpa Judul" }.take(200)
        if (isOfflineLocalUser(userId)) {
            return runCatching {
                localStore.createNote(
                    userId = userId,
                    title = cleanTitle,
                    content = content.take(50000),
                    folderId = folderId?.takeIf { it.isNotBlank() }?.take(128),
                    category = category.trim().ifEmpty { "Umum" }.take(60),
                    paperColor = paperColor,
                    pinned = pinned,
                    checklist = checklist.take(30),
                    imagePaths = imagePaths.take(8),
                )
            }
        }
        var docPath = "users/$userId/notes"
        return safeFirestoreWrite(OperationType.CREATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("notes").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "folderId" to folderId?.takeIf { it.isNotBlank() }?.take(128),
                "title" to cleanTitle,
                "content" to content.take(50000),
                "category" to category.trim().ifEmpty { "Umum" }.take(60),
                "paperColor" to paperColor.name,
                "pinned" to pinned,
                "checklist" to checklist.take(30),
                "imagePaths" to imagePaths.take(8),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).awaitWrite(isOnlineProvider(), OperationType.CREATE, docPath)
            docRef.id
        }
    }

    suspend fun updateNote(
        userId: String,
        noteId: String,
        title: String,
        content: String,
        folderId: String?,
        category: String,
        paperColor: NotePaperColor,
        pinned: Boolean,
        checklist: List<String>,
        imagePaths: List<String>,
    ): Result<Unit> {
        val cleanTitle = title.trim().ifEmpty { "Catatan Tanpa Judul" }.take(200)
        if (isOfflineLocalUser(userId)) {
            return runCatching {
                localStore.updateNote(
                    userId = userId,
                    noteId = noteId,
                    title = cleanTitle,
                    content = content.take(50000),
                    folderId = folderId?.takeIf { it.isNotBlank() }?.take(128),
                    category = category.trim().ifEmpty { "Umum" }.take(60),
                    paperColor = paperColor,
                    pinned = pinned,
                    checklist = checklist.take(30),
                    imagePaths = imagePaths.take(8),
                )
            }
        }
        var docPath = "users/$userId/notes/$noteId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "folderId" to (folderId?.takeIf { it.isNotBlank() }?.take(128) ?: FieldValue.delete()),
                    "title" to cleanTitle,
                    "content" to content.take(50000),
                    "category" to category.trim().ifEmpty { "Umum" }.take(60),
                    "paperColor" to paperColor.name,
                    "pinned" to pinned,
                    "checklist" to checklist.take(30),
                    "imagePaths" to imagePaths.take(8),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun toggleNotePin(userId: String, noteId: String, pinned: Boolean): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.toggleNotePin(userId, noteId, pinned) }
        }
        var docPath = "users/$userId/notes/$noteId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun toggleNoteChecklistItem(
        userId: String,
        note: NoteItem,
        index: Int,
    ): Result<Unit> {
        if (index !in note.checklist.indices) return Result.success(Unit)
        val updated = note.checklist.mapIndexed { i, raw ->
            if (i == index) {
                val decoded = ChecklistEntry.decode(raw)
                decoded.copy(checked = !decoded.checked).encode()
            } else raw
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.toggleNoteChecklistItem(userId, note, index) }
        }
        var docPath = "users/$userId/notes/${note.id}"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("notes").document(note.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "checklist" to updated.take(30),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun moveNoteToFolder(userId: String, noteId: String, folderId: String?): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.moveNoteToFolder(userId, noteId, folderId) }
        }
        var docPath = "users/$userId/notes/$noteId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "folderId" to (folderId?.takeIf { it.isNotBlank() }?.take(128) ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun deleteNote(userId: String, noteId: String): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.deleteNote(userId, noteId) }
        }
        var docPath = "users/$userId/notes/$noteId"
        return safeFirestoreWrite(OperationType.DELETE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = docRef.path
            docRef.delete().awaitWrite(isOnlineProvider(), OperationType.DELETE, docPath)
        }
    }

    suspend fun persistPickedPhoto(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "note_images").apply { if (!exists()) mkdirs() }
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val bitmap = input.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
            val maxDim = 1280
            val scale = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
            val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
            val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
            val resized = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, targetW, targetH, true) else bitmap
            val outFile = File(dir, "note_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                resized.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            if (resized !== bitmap) resized.recycle()
            bitmap.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }
    // endregion

    // region Todos / Schedule
    fun observeTodos(userId: String): Flow<List<TodoItem>> {
        if (isOfflineLocalUser(userId)) {
            return localStore.observeTodos(userId)
        }
        val path = "users/$userId/todos"
        return observeUserCollection(
            auth = auth,
            userId = userId,
            path = path,
            queryProvider = { db.collection("users").document(userId).collection("todos") },
            transform = { list ->
                list.sortedWith(
                    compareBy<TodoItem> { it.completed }
                        .thenBy { it.dateKey }
                        .thenBy { it.timeSlot }
                )
            }
        ).onEach { localStore.mirrorTodos(userId, it) }
    }

    suspend fun createTodo(
        userId: String,
        title: String,
        dateKey: String,
        timeSlot: String,
        category: String,
        priority: TodoPriority,
        deadlineDate: String?,
        studyMinutes: Long,
    ): Result<String> {
        val cleanTitle = title.trim().take(200)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Judul tugas tidak boleh kosong."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching {
                localStore.createTodo(
                    userId = userId,
                    title = cleanTitle,
                    dateKey = dateKey.take(10),
                    timeSlot = timeSlot.trim().ifEmpty { "09:00 - 10:00" }.take(60),
                    category = category.trim().ifEmpty { "Produktif" }.take(60),
                    priority = priority,
                    deadlineDate = deadlineDate?.takeIf { it.isNotBlank() }?.take(32),
                    studyMinutes = studyMinutes.coerceIn(0L, 1440L),
                )
            }
        }
        var docPath = "users/$userId/todos"
        return safeFirestoreWrite(OperationType.CREATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("todos").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "title" to cleanTitle,
                "dateKey" to dateKey.take(10),
                "timeSlot" to timeSlot.trim().ifEmpty { "09:00 - 10:00" }.take(60),
                "category" to category.trim().ifEmpty { "Produktif" }.take(60),
                "priority" to priority.name,
                "completed" to false,
                "deadlineDate" to deadlineDate?.takeIf { it.isNotBlank() }?.take(32),
                "studyMinutes" to studyMinutes.coerceIn(0L, 1440L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).awaitWrite(isOnlineProvider(), OperationType.CREATE, docPath)
            docRef.id
        }
    }

    suspend fun toggleTodoCompleted(userId: String, todoId: String, completed: Boolean): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.toggleTodoCompleted(userId, todoId, completed) }
        }
        var docPath = "users/$userId/todos/$todoId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("todos").document(todoId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun deleteTodo(userId: String, todoId: String): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.deleteTodo(userId, todoId) }
        }
        var docPath = "users/$userId/todos/$todoId"
        return safeFirestoreWrite(OperationType.DELETE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("todos").document(todoId)
            docPath = docRef.path
            docRef.delete().awaitWrite(isOnlineProvider(), OperationType.DELETE, docPath)
        }
    }
    // endregion

    // region Activity Logs
    fun observeActivityLogs(userId: String): Flow<List<ActivityLog>> {
        if (isOfflineLocalUser(userId)) {
            return localStore.observeActivityLogs(userId)
        }
        val path = "users/$userId/activity_logs"
        return observeUserCollection<ActivityLog>(
            auth = auth,
            userId = userId,
            path = path,
            queryProvider = { db.collection("users").document(userId).collection("activity_logs") },
            transform = { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        ).onEach { localStore.mirrorActivityLogs(userId, it) }
    }

    suspend fun addActivityLog(
        userId: String,
        title: String,
        dateKey: String,
        minutes: Long,
        category: String,
    ): Result<String> {
        val cleanTitle = title.trim().take(200)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Judul aktivitas tidak boleh kosong."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching {
                localStore.addActivityLog(
                    userId = userId,
                    title = cleanTitle,
                    dateKey = dateKey.take(10),
                    minutes = minutes.coerceIn(1L, 1440L),
                    category = category.trim().ifEmpty { "Belajar" }.take(60),
                )
            }
        }
        var docPath = "users/$userId/activity_logs"
        return safeFirestoreWrite(OperationType.CREATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("activity_logs").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "title" to cleanTitle,
                    "dateKey" to dateKey.take(10),
                    "minutes" to minutes.coerceIn(1L, 1440L),
                    "category" to category.trim().ifEmpty { "Belajar" }.take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.CREATE, docPath)
            docRef.id
        }
    }
    // endregion

    // region Personal Wish Tree
    fun observeWishes(userId: String): Flow<List<PersonalWish>> {
        if (isOfflineLocalUser(userId)) {
            return localStore.observeWishes(userId)
        }
        val path = "users/$userId/wishes"
        return observeUserCollection<PersonalWish>(
            auth = auth,
            userId = userId,
            path = path,
            queryProvider = { db.collection("users").document(userId).collection("wishes") },
            transform = { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        ).onEach { localStore.mirrorWishes(userId, it) }
    }

    suspend fun createWish(
        userId: String,
        title: String,
        description: String,
        category: String,
        targetDate: String?,
        posX: Double,
        posY: Double,
    ): Result<String> {
        val cleanTitle = title.trim().take(180)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Harapan tidak boleh kosong."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching {
                localStore.createWish(
                    userId = userId,
                    title = cleanTitle,
                    description = description.trim().take(5000),
                    category = category.trim().ifEmpty { "Impian" }.take(60),
                    targetDate = targetDate?.takeIf { it.isNotBlank() }?.take(32),
                    posX = posX,
                    posY = posY,
                )
            }
        }
        var docPath = "users/$userId/wishes"
        return safeFirestoreWrite(OperationType.CREATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("wishes").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "title" to cleanTitle,
                "description" to description.trim().take(5000),
                "category" to category.trim().ifEmpty { "Impian" }.take(60),
                "targetDate" to targetDate?.takeIf { it.isNotBlank() }?.take(32),
                "achieved" to false,
                "reflections" to emptyList<String>(),
                "posX" to posX,
                "posY" to posY,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).awaitWrite(isOnlineProvider(), OperationType.CREATE, docPath)
            docRef.id
        }
    }

    suspend fun toggleWishAchieved(
        userId: String,
        wishId: String,
        achieved: Boolean,
    ): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.toggleWishAchieved(userId, wishId, achieved) }
        }
        var docPath = "users/$userId/wishes/$wishId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("wishes").document(wishId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "achieved" to achieved,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun addWishReflection(
        userId: String,
        wish: PersonalWish,
        reflectionText: String,
    ): Result<Unit> {
        val clean = reflectionText.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Catatan refleksi tidak boleh kosong."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.addWishReflection(userId, wish, clean) }
        }
        val updated = (wish.reflections + clean).takeLast(20)
        var docPath = "users/$userId/wishes/${wish.id}"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("wishes").document(wish.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "reflections" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun deleteWish(userId: String, wishId: String): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.deleteWish(userId, wishId) }
        }
        var docPath = "users/$userId/wishes/$wishId"
        return safeFirestoreWrite(OperationType.DELETE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("wishes").document(wishId)
            docPath = docRef.path
            docRef.delete().awaitWrite(isOnlineProvider(), OperationType.DELETE, docPath)
        }
    }
    // endregion
}

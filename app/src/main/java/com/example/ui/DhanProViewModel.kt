package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.UiState
import com.example.data.model.ActivityLog
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSession
import com.example.data.model.FolderModule
import com.example.data.model.MindMapDoc
import com.example.data.model.MindMapNode
import com.example.data.model.NoteItem
import com.example.data.model.NotePaperColor
import com.example.data.model.PersonalWish
import com.example.data.model.Roadmap
import com.example.data.model.RoadmapNode
import com.example.data.model.RoadmapNodeStatus
import com.example.data.model.TodoItem
import com.example.data.model.TodoPriority
import com.example.data.model.WorkspaceFolder
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.LearningRepository
import com.example.data.repository.ProductivityRepository
import com.example.util.DateHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AiStreamUiState {
    data object Idle : AiStreamUiState
    data object Loading : AiStreamUiState
    data class Streaming(val partialText: String) : AiStreamUiState
    data class Error(val message: String) : AiStreamUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class DhanProViewModel(
    private val learningRepo: LearningRepository,
    private val productivityRepo: ProductivityRepository,
    private val aiRepo: AiAssistantRepository,
    val currentUserId: String,
    val isOnline: StateFlow<Boolean>,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private fun <T> Flow<T>.toUiStateFlow(): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing Firestore flow", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat data"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    // Folders per module (strictly isolated)
    val roadmapFolders: StateFlow<UiState<List<WorkspaceFolder>>> =
        learningRepo.observeFolders(currentUserId, FolderModule.ROADMAP).toUiStateFlow()

    val mindMapFolders: StateFlow<UiState<List<WorkspaceFolder>>> =
        learningRepo.observeFolders(currentUserId, FolderModule.MIND_MAP).toUiStateFlow()

    val noteFolders: StateFlow<UiState<List<WorkspaceFolder>>> =
        learningRepo.observeFolders(currentUserId, FolderModule.NOTE).toUiStateFlow()

    // Core data streams
    val roadmaps: StateFlow<UiState<List<Roadmap>>> =
        learningRepo.observeRoadmaps(currentUserId).toUiStateFlow()

    val mindMaps: StateFlow<UiState<List<MindMapDoc>>> =
        learningRepo.observeMindMaps(currentUserId).toUiStateFlow()

    val notes: StateFlow<UiState<List<NoteItem>>> =
        productivityRepo.observeNotes(currentUserId).toUiStateFlow()

    val todos: StateFlow<UiState<List<TodoItem>>> =
        productivityRepo.observeTodos(currentUserId).toUiStateFlow()

    val activityLogs: StateFlow<UiState<List<ActivityLog>>> =
        productivityRepo.observeActivityLogs(currentUserId).toUiStateFlow()

    val wishes: StateFlow<UiState<List<PersonalWish>>> =
        productivityRepo.observeWishes(currentUserId).toUiStateFlow()

    val chatSessions: StateFlow<UiState<List<ChatSession>>> =
        aiRepo.observeChatSessions(currentUserId).toUiStateFlow()

    // Active sub-document selections
    private val _activeRoadmapId = MutableStateFlow<String?>(null)
    val activeRoadmapId = _activeRoadmapId.asStateFlow()

    val activeRoadmapNodes: StateFlow<UiState<List<RoadmapNode>>> =
        _activeRoadmapId.flatMapLatest { roadmapId ->
            if (roadmapId.isNullOrBlank()) flowOf(emptyList())
            else learningRepo.observeRoadmapNodes(currentUserId, roadmapId)
        }.toUiStateFlow()

    private val _activeMindMapId = MutableStateFlow<String?>(null)
    val activeMindMapId = _activeMindMapId.asStateFlow()

    val activeMindMapNodes: StateFlow<UiState<List<MindMapNode>>> =
        _activeMindMapId.flatMapLatest { mindMapId ->
            if (mindMapId.isNullOrBlank()) flowOf(emptyList())
            else learningRepo.observeMindMapNodes(currentUserId, mindMapId)
        }.toUiStateFlow()

    private val _activeChatSessionId = MutableStateFlow<String?>(null)
    val activeChatSessionId = _activeChatSessionId.asStateFlow()

    val activeChatMessages: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatSessionId.flatMapLatest { sessionId ->
            if (sessionId.isNullOrBlank()) flowOf(emptyList())
            else aiRepo.observeChatMessages(currentUserId, sessionId)
        }.toUiStateFlow()

    private val _aiStreamState = MutableStateFlow<AiStreamUiState>(AiStreamUiState.Idle)
    val aiStreamState = _aiStreamState.asStateFlow()

    private val _isConvertingRoadmap = MutableStateFlow(false)
    val isConvertingRoadmap = _isConvertingRoadmap.asStateFlow()

    fun selectRoadmap(roadmapId: String?) {
        _activeRoadmapId.value = roadmapId
    }

    fun selectMindMap(mindMapId: String?) {
        _activeMindMapId.value = mindMapId
    }

    fun selectChatSession(sessionId: String?) {
        _activeChatSessionId.value = sessionId
    }

    // region Folder Operations
    fun createFolder(module: FolderModule, name: String, colorHex: String) {
        viewModelScope.launch {
            learningRepo.createFolder(currentUserId, module, name, colorHex)
                .onSuccess { _events.tryEmit("Folder '$name' dibuat") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal membuat folder") }
        }
    }

    fun renameFolder(module: FolderModule, folderId: String, newName: String) {
        viewModelScope.launch {
            learningRepo.renameFolder(currentUserId, module, folderId, newName)
                .onSuccess { _events.tryEmit("Nama folder diperbarui") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal mengubah nama folder") }
        }
    }

    fun deleteFolder(module: FolderModule, folderId: String) {
        viewModelScope.launch {
            learningRepo.deleteFolder(currentUserId, module, folderId)
                .onSuccess { _events.tryEmit("Folder dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus folder") }
        }
    }
    // endregion

    // region Roadmap Operations
    fun createRoadmap(title: String, description: String, folderId: String?, targetDate: String?, openAfter: Boolean = true) {
        viewModelScope.launch {
            learningRepo.createRoadmap(currentUserId, title, description, folderId, targetDate)
                .onSuccess { newId ->
                    _events.tryEmit("Roadmap '$title' dibuat")
                    if (openAfter) _activeRoadmapId.value = newId
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal membuat roadmap") }
        }
    }

    fun moveRoadmapToFolder(roadmapId: String, folderId: String?) {
        viewModelScope.launch {
            learningRepo.moveRoadmapToFolder(currentUserId, roadmapId, folderId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal memindahkan roadmap") }
        }
    }

    fun deleteRoadmap(roadmapId: String) {
        viewModelScope.launch {
            if (_activeRoadmapId.value == roadmapId) _activeRoadmapId.value = null
            learningRepo.deleteRoadmap(currentUserId, roadmapId)
                .onSuccess { _events.tryEmit("Roadmap dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus roadmap") }
        }
    }

    fun addRoadmapNode(
        roadmapId: String,
        title: String,
        parentId: String?,
        posX: Double,
        posY: Double,
        summary: String = "",
        targetDate: String? = null,
    ) {
        viewModelScope.launch {
            learningRepo.createRoadmapNode(
                userId = currentUserId,
                roadmapId = roadmapId,
                title = title,
                parentId = parentId,
                posX = posX,
                posY = posY,
                summary = summary,
                targetDate = targetDate,
            ).onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menambah topik") }
        }
    }

    fun updateRoadmapNode(
        roadmapId: String,
        nodeId: String,
        title: String,
        status: RoadmapNodeStatus,
        summary: String,
        notes: String,
        referenceLinks: List<String>,
        checklist: List<String>,
        targetDate: String?,
    ) {
        viewModelScope.launch {
            learningRepo.updateRoadmapNode(
                userId = currentUserId,
                roadmapId = roadmapId,
                nodeId = nodeId,
                title = title,
                status = status,
                summary = summary,
                notes = notes,
                referenceLinks = referenceLinks,
                checklist = checklist,
                targetDate = targetDate,
            ).onSuccess { _events.tryEmit("Detail topik disimpan") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menyimpan detail topik") }
        }
    }

    fun updateRoadmapNodePosition(roadmapId: String, nodeId: String, posX: Double, posY: Double) {
        viewModelScope.launch {
            learningRepo.updateRoadmapNodePosition(currentUserId, roadmapId, nodeId, posX, posY)
        }
    }

    fun deleteRoadmapNode(roadmapId: String, nodeId: String) {
        viewModelScope.launch {
            learningRepo.deleteRoadmapNode(currentUserId, roadmapId, nodeId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus topik") }
        }
    }

    fun autoLayoutRoadmap(roadmapId: String, nodes: List<RoadmapNode>) {
        viewModelScope.launch {
            val depthMap = mutableMapOf<String, Int>()
            fun depth(node: RoadmapNode, visited: Set<String> = emptySet()): Int {
                depthMap[node.id]?.let { return it }
                val pid = node.parentId
                if (pid.isNullOrBlank() || pid in visited) return 0
                val parent = nodes.firstOrNull { it.id == pid } ?: return 0
                val d = depth(parent, visited + node.id) + 1
                depthMap[node.id] = d
                return d
            }
            nodes.forEach { depth(it) }
            val grouped = nodes.groupBy { depthMap[it.id] ?: 0 }
            grouped.forEach { (level, levelNodes) ->
                val count = levelNodes.size
                levelNodes.forEachIndexed { idx, node ->
                    val x = (idx - (count - 1) / 2.0) * 230.0
                    val y = level * 180.0
                    learningRepo.updateRoadmapNodePosition(currentUserId, roadmapId, node.id, x, y)
                }
            }
            _events.tryEmit("Tata letak roadmap dirapikan")
        }
    }
    // endregion

    // region Mind Map Operations
    fun createMindMap(title: String, folderId: String?, rootTopic: String, openAfter: Boolean = true) {
        viewModelScope.launch {
            learningRepo.createMindMap(currentUserId, title, folderId, rootTopic)
                .onSuccess { id ->
                    _events.tryEmit("Mind Map '$title' dibuat")
                    if (openAfter) _activeMindMapId.value = id
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal membuat Mind Map") }
        }
    }

    fun moveMindMapToFolder(mindMapId: String, folderId: String?) {
        viewModelScope.launch {
            learningRepo.moveMindMapToFolder(currentUserId, mindMapId, folderId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal memindahkan Mind Map") }
        }
    }

    fun deleteMindMap(mindMapId: String) {
        viewModelScope.launch {
            if (_activeMindMapId.value == mindMapId) _activeMindMapId.value = null
            learningRepo.deleteMindMap(currentUserId, mindMapId)
                .onSuccess { _events.tryEmit("Mind Map dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus Mind Map") }
        }
    }

    fun addMindMapBranch(
        mindMapId: String,
        label: String,
        parentId: String?,
        colorHex: String,
        posX: Double,
        posY: Double,
    ) {
        viewModelScope.launch {
            learningRepo.addMindMapNode(currentUserId, mindMapId, label, parentId, colorHex, posX, posY)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menambah cabang") }
        }
    }

    fun updateMindMapNode(mindMapId: String, nodeId: String, label: String, colorHex: String) {
        viewModelScope.launch {
            learningRepo.updateMindMapNode(currentUserId, mindMapId, nodeId, label, colorHex)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal memperbarui cabang") }
        }
    }

    fun updateMindMapNodePosition(mindMapId: String, nodeId: String, posX: Double, posY: Double) {
        viewModelScope.launch {
            learningRepo.updateMindMapNodePosition(currentUserId, mindMapId, nodeId, posX, posY)
        }
    }

    fun deleteMindMapNode(mindMapId: String, nodeId: String) {
        viewModelScope.launch {
            learningRepo.deleteMindMapNode(currentUserId, mindMapId, nodeId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus cabang") }
        }
    }

    fun convertMindMapBranchesToTodos(nodes: List<MindMapNode>, dateKey: String = DateHelper.todayKey()) {
        val targets = nodes.filter { !it.rootNode }
        if (targets.isEmpty()) {
            _events.tryEmit("Tambahkan minimal satu cabang untuk dikonversi ke Jadwal")
            return
        }
        viewModelScope.launch {
            var createdCount = 0
            targets.forEach { node ->
                val res = productivityRepo.createTodo(
                    userId = currentUserId,
                    title = node.label,
                    dateKey = dateKey,
                    timeSlot = "Fleksibel",
                    category = "Mind Map",
                    priority = TodoPriority.MEDIUM,
                    deadlineDate = null,
                    studyMinutes = 30L,
                )
                if (res.isSuccess) createdCount++
            }
            _events.tryEmit("$createdCount cabang ditambahkan ke Jadwal hari ini")
        }
    }
    // endregion

    // region Notes Operations
    fun saveNote(
        existingNoteId: String?,
        title: String,
        content: String,
        folderId: String?,
        category: String,
        paperColor: NotePaperColor,
        pinned: Boolean,
        checklist: List<String>,
        imagePaths: List<String>,
    ) {
        viewModelScope.launch {
            val res = if (existingNoteId.isNullOrBlank()) {
                productivityRepo.createNote(
                    currentUserId, title, content, folderId, category, paperColor, pinned, checklist, imagePaths
                )
            } else {
                productivityRepo.updateNote(
                    currentUserId, existingNoteId, title, content, folderId, category, paperColor, pinned, checklist, imagePaths
                )
            }
            res.onSuccess { _events.tryEmit("Catatan disimpan") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menyimpan catatan") }
        }
    }

    fun toggleNotePin(noteId: String, pinned: Boolean) {
        viewModelScope.launch {
            productivityRepo.toggleNotePin(currentUserId, noteId, pinned)
        }
    }

    fun toggleNoteChecklist(note: NoteItem, index: Int) {
        viewModelScope.launch {
            productivityRepo.toggleNoteChecklistItem(currentUserId, note, index)
        }
    }

    fun moveNoteToFolder(noteId: String, folderId: String?) {
        viewModelScope.launch {
            productivityRepo.moveNoteToFolder(currentUserId, noteId, folderId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal memindahkan catatan") }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            productivityRepo.deleteNote(currentUserId, noteId)
                .onSuccess { _events.tryEmit("Catatan dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus catatan") }
        }
    }

    suspend fun persistPickedPhoto(context: Context, uri: Uri): String? =
        productivityRepo.persistPickedPhoto(context, uri)
    // endregion

    // region Todos & Activity Logs
    fun createTodo(
        title: String,
        dateKey: String,
        timeSlot: String,
        category: String,
        priority: TodoPriority,
        deadlineDate: String?,
        studyMinutes: Long,
        onCreated: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            productivityRepo.createTodo(
                currentUserId, title, dateKey, timeSlot, category, priority, deadlineDate, studyMinutes
            ).onSuccess { newId ->
                _events.tryEmit("Tugas ditambahkan")
                onCreated(newId)
            }.onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menambah tugas") }
        }
    }

    fun toggleTodoCompleted(todoId: String, completed: Boolean) {
        viewModelScope.launch {
            productivityRepo.toggleTodoCompleted(currentUserId, todoId, completed)
        }
    }

    fun deleteTodo(todoId: String) {
        viewModelScope.launch {
            productivityRepo.deleteTodo(currentUserId, todoId)
        }
    }

    fun logStudyActivity(title: String, dateKey: String, minutes: Long, category: String) {
        viewModelScope.launch {
            productivityRepo.addActivityLog(currentUserId, title, dateKey, minutes, category)
                .onSuccess { _events.tryEmit("Aktivitas belajar dicatat") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal mencatat aktivitas") }
        }
    }
    // endregion

    // region Wish Tree
    fun createWish(
        title: String,
        description: String,
        category: String,
        targetDate: String?,
        posX: Double,
        posY: Double,
    ) {
        viewModelScope.launch {
            productivityRepo.createWish(currentUserId, title, description, category, targetDate, posX, posY)
                .onSuccess { _events.tryEmit("Harapan digantung di pohon") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menyimpan harapan") }
        }
    }

    fun toggleWishAchieved(wishId: String, achieved: Boolean) {
        viewModelScope.launch {
            productivityRepo.toggleWishAchieved(currentUserId, wishId, achieved)
                .onSuccess {
                    _events.tryEmit(if (achieved) "Selamat! Harapan tercapai!" else "Status harapan diperbarui")
                }
        }
    }

    fun addWishReflection(wish: PersonalWish, reflectionText: String) {
        viewModelScope.launch {
            productivityRepo.addWishReflection(currentUserId, wish, reflectionText)
                .onSuccess { _events.tryEmit("Refleksi ditambahkan") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menambah refleksi") }
        }
    }

    fun deleteWish(wishId: String) {
        viewModelScope.launch {
            productivityRepo.deleteWish(currentUserId, wishId)
                .onSuccess { _events.tryEmit("Harapan dihapus") }
        }
    }
    // endregion

    // region AI Assistant
    fun startNewChatSession() {
        viewModelScope.launch {
            aiRepo.createChatSession(currentUserId, "Chat Baru")
                .onSuccess { id -> _activeChatSessionId.value = id }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal membuat sesi chat") }
        }
    }

    fun deleteChatSession(sessionId: String) {
        viewModelScope.launch {
            if (_activeChatSessionId.value == sessionId) _activeChatSessionId.value = null
            aiRepo.deleteChatSession(currentUserId, sessionId)
        }
    }

    fun sendAiMessage(userText: String, currentMessages: List<ChatMessage>) {
        val clean = userText.trim()
        if (clean.isEmpty()) return
        if (!isOnline.value) {
            _aiStreamState.value = AiStreamUiState.Error(
                "Anda sedang offline. Sambungkan internet untuk mengirim pesan baru ke Gemini AI. Semua riwayat percakapan lama dan modul workspace tetap dapat diakses offline."
            )
            return
        }
        viewModelScope.launch {
            var sessionId = _activeChatSessionId.value
            if (sessionId.isNullOrBlank()) {
                val created = aiRepo.createChatSession(
                    currentUserId,
                    clean.lines().firstOrNull().orEmpty().take(50).ifEmpty { "Chat Baru" }
                )
                sessionId = created.getOrNull()
                if (sessionId == null) {
                    _aiStreamState.value = AiStreamUiState.Error(
                        created.exceptionOrNull()?.localizedMessage ?: "Gagal membuat sesi chat"
                    )
                    return@launch
                }
                _activeChatSessionId.value = sessionId
            }

            _aiStreamState.value = AiStreamUiState.Loading
            val res = aiRepo.sendChatTurn(
                userId = currentUserId,
                sessionId = sessionId,
                userPrompt = clean,
                priorMessages = currentMessages,
                isFirstTurn = currentMessages.isEmpty(),
                onStreamingText = { partial ->
                    _aiStreamState.value = AiStreamUiState.Streaming(partial)
                }
            )
            res.onSuccess {
                _aiStreamState.value = AiStreamUiState.Idle
            }.onFailure { err ->
                _aiStreamState.value = AiStreamUiState.Error(
                    err.localizedMessage ?: "Gagal menghubungi Gemini AI. Periksa koneksi atau coba lagi."
                )
            }
        }
    }

    fun clearAiError() {
        _aiStreamState.value = AiStreamUiState.Idle
    }

    fun saveAiReplyToNotes(replyContent: String, noteTitle: String, folderId: String?) {
        saveNote(
            existingNoteId = null,
            title = noteTitle.ifBlank { "Ringkasan AI" },
            content = replyContent,
            folderId = folderId,
            category = "AI Assistant",
            paperColor = NotePaperColor.INDIGO,
            pinned = false,
            checklist = emptyList(),
            imagePaths = emptyList(),
        )
    }

    fun convertAiReplyToRoadmap(
        replyContent: String,
        roadmapTitle: String,
        folderId: String?,
        onDone: (String) -> Unit,
    ) {
        if (!isOnline.value) {
            _events.tryEmit("Anda sedang offline. Sambungkan internet untuk mengubah balasan menjadi roadmap otomatis.")
            return
        }
        val cleanTitle = roadmapTitle.trim().ifEmpty { "Roadmap dari AI" }
        viewModelScope.launch {
            _isConvertingRoadmap.value = true
            val stepsResult = aiRepo.extractRoadmapFromContent(cleanTitle, replyContent)
            stepsResult.onSuccess { steps ->
                val createRes = learningRepo.createRoadmap(
                    userId = currentUserId,
                    title = cleanTitle,
                    description = "Dibuat otomatis dari Asisten AI DhanPro",
                    folderId = folderId,
                    targetDate = null,
                )
                val newRoadmapId = createRes.getOrNull()
                if (newRoadmapId != null) {
                    var prevNodeId: String? = null
                    steps.forEachIndexed { idx, step ->
                        val colOffset = if (idx % 2 == 0) -65.0 else 65.0
                        val nodeRes = learningRepo.createRoadmapNode(
                            userId = currentUserId,
                            roadmapId = newRoadmapId,
                            title = step.title,
                            parentId = prevNodeId,
                            posX = if (idx == 0) 0.0 else colOffset,
                            posY = idx * 175.0,
                            summary = step.summary,
                            checklist = step.checklist,
                        )
                        nodeRes.getOrNull()?.let { prevNodeId = it }
                    }
                    _activeRoadmapId.value = newRoadmapId
                    _events.tryEmit("Roadmap '$cleanTitle' berhasil dibuat (${steps.size} topik)")
                    onDone(newRoadmapId)
                } else {
                    _events.tryEmit(createRes.exceptionOrNull()?.localizedMessage ?: "Gagal membuat roadmap")
                }
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal mengonversi teks menjadi roadmap")
            }
            _isConvertingRoadmap.value = false
        }
    }
    // endregion

    private companion object {
        const val TAG = "DhanProVM"
    }
}

package com.example.data.local

import android.content.Context
import com.example.data.model.ActivityLog
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSession
import com.example.data.model.ChecklistEntry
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
import com.google.firebase.Timestamp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

const val OFFLINE_LOCAL_USER_ID = "offline_local"

fun isOfflineLocalUser(userId: String): Boolean = userId == OFFLINE_LOCAL_USER_ID

private data class WorkspaceSnapshot(
    val roadmapFolders: List<WorkspaceFolder> = emptyList(),
    val mindMapFolders: List<WorkspaceFolder> = emptyList(),
    val noteFolders: List<WorkspaceFolder> = emptyList(),
    val roadmaps: List<Roadmap> = emptyList(),
    val roadmapNodes: Map<String, List<RoadmapNode>> = emptyMap(),
    val mindMaps: List<MindMapDoc> = emptyList(),
    val mindMapNodes: Map<String, List<MindMapNode>> = emptyMap(),
    val notes: List<NoteItem> = emptyList(),
    val todos: List<TodoItem> = emptyList(),
    val activityLogs: List<ActivityLog> = emptyList(),
    val wishes: List<PersonalWish> = emptyList(),
    val chatSessions: List<ChatSession> = emptyList(),
    val chatMessages: Map<String, List<ChatMessage>> = emptyMap(),
)

class LocalWorkspaceStore(private val context: Context) {
    private val mutex = Mutex()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val flows = mutableMapOf<String, MutableStateFlow<WorkspaceSnapshot>>()
    private val loadedUsers = mutableSetOf<String>()

    private fun safeFileName(userId: String): String {
        val sanitized = userId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return "dhanpro_workspace_${sanitized}.json"
    }

    private fun getOrCreateFlow(userId: String): MutableStateFlow<WorkspaceSnapshot> {
        synchronized(flows) {
            return flows.getOrPut(userId) {
                MutableStateFlow(WorkspaceSnapshot())
            }
        }
    }

    private fun getOrLoadFlow(userId: String): MutableStateFlow<WorkspaceSnapshot> {
        val flow = getOrCreateFlow(userId)
        val needsLoad = synchronized(loadedUsers) { userId !in loadedUsers }
        if (needsLoad) {
            ioScope.launch {
                mutex.withLock {
                    ensureLoadedLocked(userId)
                }
            }
        }
        return flow
    }

    private suspend fun ensureLoadedLocked(userId: String) {
        val alreadyLoaded = synchronized(loadedUsers) { userId in loadedUsers }
        if (alreadyLoaded) return
        val diskSnapshot = withContext(Dispatchers.IO) { readSnapshotFromDisk(userId) }
        val flow = getOrCreateFlow(userId)
        flow.value = diskSnapshot
        synchronized(loadedUsers) {
            loadedUsers.add(userId)
        }
    }

    private suspend fun updateSnapshot(
        userId: String,
        transform: (WorkspaceSnapshot) -> WorkspaceSnapshot,
    ) {
        mutex.withLock {
            ensureLoadedLocked(userId)
            val flow = getOrCreateFlow(userId)
            val updated = transform(flow.value)
            flow.value = updated
            writeSnapshotToDisk(userId, updated)
        }
    }

    private suspend fun updateMirrorOnly(
        userId: String,
        transform: (WorkspaceSnapshot) -> WorkspaceSnapshot,
    ) {
        mutex.withLock {
            ensureLoadedLocked(userId)
            val flow = getOrCreateFlow(userId)
            val updated = transform(flow.value)
            if (updated != flow.value) {
                flow.value = updated
                writeSnapshotToDisk(userId, updated)
            }
        }
    }

    // region Observation
    fun observeFolders(userId: String, module: FolderModule): Flow<List<WorkspaceFolder>> =
        getOrLoadFlow(userId).map { snap ->
            when (module) {
                FolderModule.ROADMAP -> snap.roadmapFolders
                FolderModule.MIND_MAP -> snap.mindMapFolders
                FolderModule.NOTE -> snap.noteFolders
            }.sortedBy { it.name.lowercase() }
        }

    fun observeRoadmaps(userId: String): Flow<List<Roadmap>> =
        getOrLoadFlow(userId).map { snap ->
            snap.roadmaps.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeRoadmapNodes(userId: String, roadmapId: String): Flow<List<RoadmapNode>> =
        getOrLoadFlow(userId).map { snap ->
            snap.roadmapNodes[roadmapId].orEmpty().sortedBy { it.posY }
        }

    fun observeMindMaps(userId: String): Flow<List<MindMapDoc>> =
        getOrLoadFlow(userId).map { snap ->
            snap.mindMaps.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeMindMapNodes(userId: String, mindMapId: String): Flow<List<MindMapNode>> =
        getOrLoadFlow(userId).map { snap ->
            snap.mindMapNodes[mindMapId].orEmpty().sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeNotes(userId: String): Flow<List<NoteItem>> =
        getOrLoadFlow(userId).map { snap ->
            snap.notes.sortedWith(
                compareByDescending<NoteItem> { it.pinned }
                    .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            )
        }

    fun observeTodos(userId: String): Flow<List<TodoItem>> =
        getOrLoadFlow(userId).map { snap ->
            snap.todos.sortedWith(
                compareBy<TodoItem> { it.completed }
                    .thenBy { it.dateKey }
                    .thenBy { it.timeSlot }
            )
        }

    fun observeActivityLogs(userId: String): Flow<List<ActivityLog>> =
        getOrLoadFlow(userId).map { snap ->
            snap.activityLogs.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeWishes(userId: String): Flow<List<PersonalWish>> =
        getOrLoadFlow(userId).map { snap ->
            snap.wishes.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeChatSessions(userId: String): Flow<List<ChatSession>> =
        getOrLoadFlow(userId).map { snap ->
            snap.chatSessions.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeChatMessages(userId: String, sessionId: String): Flow<List<ChatMessage>> =
        getOrLoadFlow(userId).map { snap ->
            snap.chatMessages[sessionId].orEmpty().sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }
    // endregion

    // region Mirroring from Firestore for Online->Offline backup
    suspend fun mirrorFolders(userId: String, module: FolderModule, items: List<WorkspaceFolder>) {
        if (isOfflineLocalUser(userId)) return
        updateMirrorOnly(userId) { snap ->
            when (module) {
                FolderModule.ROADMAP -> snap.copy(roadmapFolders = items)
                FolderModule.MIND_MAP -> snap.copy(mindMapFolders = items)
                FolderModule.NOTE -> snap.copy(noteFolders = items)
            }
        }
    }

    suspend fun mirrorRoadmaps(userId: String, items: List<Roadmap>) {
        if (isOfflineLocalUser(userId)) return
        updateMirrorOnly(userId) { it.copy(roadmaps = items) }
    }

    suspend fun mirrorRoadmapNodes(userId: String, roadmapId: String, items: List<RoadmapNode>) {
        if (isOfflineLocalUser(userId)) return
        updateMirrorOnly(userId) { it.copy(roadmapNodes = it.roadmapNodes + (roadmapId to items)) }
    }

    suspend fun mirrorMindMaps(userId: String, items: List<MindMapDoc>) {
        if (isOfflineLocalUser(userId)) return
        updateMirrorOnly(userId) { it.copy(mindMaps = items) }
    }

    suspend fun mirrorMindMapNodes(userId: String, mindMapId: String, items: List<MindMapNode>) {
        if (isOfflineLocalUser(userId)) return
        updateMirrorOnly(userId) { it.copy(mindMapNodes = it.mindMapNodes + (mindMapId to items)) }
    }

    suspend fun mirrorNotes(userId: String, items: List<NoteItem>) {
        if (isOfflineLocalUser(userId)) return
        updateMirrorOnly(userId) { it.copy(notes = items) }
    }

    suspend fun mirrorTodos(userId: String, items: List<TodoItem>) {
        if (isOfflineLocalUser(userId)) return
        updateMirrorOnly(userId) { it.copy(todos = items) }
    }

    suspend fun mirrorActivityLogs(userId: String, items: List<ActivityLog>) {
        if (isOfflineLocalUser(userId)) return
        updateMirrorOnly(userId) { it.copy(activityLogs = items) }
    }

    suspend fun mirrorWishes(userId: String, items: List<PersonalWish>) {
        if (isOfflineLocalUser(userId)) return
        updateMirrorOnly(userId) { it.copy(wishes = items) }
    }

    suspend fun mirrorChatSessions(userId: String, items: List<ChatSession>) {
        if (isOfflineLocalUser(userId)) return
        updateMirrorOnly(userId) { it.copy(chatSessions = items) }
    }

    suspend fun mirrorChatMessages(userId: String, sessionId: String, items: List<ChatMessage>) {
        if (isOfflineLocalUser(userId)) return
        updateMirrorOnly(userId) { it.copy(chatMessages = it.chatMessages + (sessionId to items)) }
    }
    // endregion

    // region Local CRUD Operations
    private fun nowTs(): Timestamp = Timestamp(Date())
    private fun newId(): String = UUID.randomUUID().toString()

    suspend fun createFolder(userId: String, module: FolderModule, name: String, colorHex: String): String {
        val id = newId()
        val now = nowTs()
        val folder = WorkspaceFolder(id = id, name = name, colorHex = colorHex, createdAt = now, updatedAt = now)
        updateSnapshot(userId) { snap ->
            when (module) {
                FolderModule.ROADMAP -> snap.copy(roadmapFolders = snap.roadmapFolders + folder)
                FolderModule.MIND_MAP -> snap.copy(mindMapFolders = snap.mindMapFolders + folder)
                FolderModule.NOTE -> snap.copy(noteFolders = snap.noteFolders + folder)
            }
        }
        return id
    }

    suspend fun renameFolder(userId: String, module: FolderModule, folderId: String, newName: String) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            fun List<WorkspaceFolder>.rename() = map { if (it.id == folderId) it.copy(name = newName, updatedAt = now) else it }
            when (module) {
                FolderModule.ROADMAP -> snap.copy(roadmapFolders = snap.roadmapFolders.rename())
                FolderModule.MIND_MAP -> snap.copy(mindMapFolders = snap.mindMapFolders.rename())
                FolderModule.NOTE -> snap.copy(noteFolders = snap.noteFolders.rename())
            }
        }
    }

    suspend fun deleteFolder(userId: String, module: FolderModule, folderId: String) {
        updateSnapshot(userId) { snap ->
            when (module) {
                FolderModule.ROADMAP -> snap.copy(roadmapFolders = snap.roadmapFolders.filterNot { it.id == folderId })
                FolderModule.MIND_MAP -> snap.copy(mindMapFolders = snap.mindMapFolders.filterNot { it.id == folderId })
                FolderModule.NOTE -> snap.copy(noteFolders = snap.noteFolders.filterNot { it.id == folderId })
            }
        }
    }

    suspend fun createRoadmap(userId: String, title: String, description: String, folderId: String?, targetDate: String?): String {
        val id = newId()
        val now = nowTs()
        val item = Roadmap(
            id = id,
            folderId = folderId?.takeIf { it.isNotBlank() },
            title = title,
            description = description,
            targetDate = targetDate?.takeIf { it.isNotBlank() },
            nodeCount = 0L,
            completedNodeCount = 0L,
            createdAt = now,
            updatedAt = now,
        )
        updateSnapshot(userId) { it.copy(roadmaps = it.roadmaps + item) }
        return id
    }

    suspend fun moveRoadmapToFolder(userId: String, roadmapId: String, folderId: String?) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            snap.copy(
                roadmaps = snap.roadmaps.map {
                    if (it.id == roadmapId) it.copy(folderId = folderId?.takeIf { f -> f.isNotBlank() }, updatedAt = now) else it
                }
            )
        }
    }

    suspend fun deleteRoadmap(userId: String, roadmapId: String) {
        updateSnapshot(userId) { snap ->
            snap.copy(
                roadmaps = snap.roadmaps.filterNot { it.id == roadmapId },
                roadmapNodes = snap.roadmapNodes - roadmapId,
            )
        }
    }

    private fun WorkspaceSnapshot.recomputeRoadmapCounters(roadmapId: String, now: Timestamp): WorkspaceSnapshot {
        val nodes = roadmapNodes[roadmapId].orEmpty()
        val total = nodes.size.toLong()
        val done = nodes.count { it.status == RoadmapNodeStatus.COMPLETED.name }.toLong()
        return copy(
            roadmaps = roadmaps.map {
                if (it.id == roadmapId) it.copy(nodeCount = total, completedNodeCount = done, updatedAt = now) else it
            }
        )
    }

    suspend fun createRoadmapNode(
        userId: String,
        roadmapId: String,
        title: String,
        parentId: String?,
        posX: Double,
        posY: Double,
        summary: String,
        notes: String,
        referenceLinks: List<String>,
        checklist: List<String>,
        status: RoadmapNodeStatus,
        targetDate: String?,
    ): String {
        val id = newId()
        val now = nowTs()
        val node = RoadmapNode(
            id = id,
            title = title,
            status = status.name,
            parentId = parentId?.takeIf { it.isNotBlank() },
            posX = posX,
            posY = posY,
            summary = summary,
            notes = notes,
            referenceLinks = referenceLinks,
            checklist = checklist,
            targetDate = targetDate?.takeIf { it.isNotBlank() },
            createdAt = now,
            updatedAt = now,
        )
        updateSnapshot(userId) { snap ->
            val current = snap.roadmapNodes[roadmapId].orEmpty()
            snap.copy(roadmapNodes = snap.roadmapNodes + (roadmapId to (current + node)))
                .recomputeRoadmapCounters(roadmapId, now)
        }
        return id
    }

    suspend fun updateRoadmapNode(
        userId: String,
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
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            val current = snap.roadmapNodes[roadmapId].orEmpty().map { node ->
                if (node.id == nodeId) {
                    node.copy(
                        title = title,
                        status = status.name,
                        summary = summary,
                        notes = notes,
                        referenceLinks = referenceLinks,
                        checklist = checklist,
                        targetDate = targetDate?.takeIf { it.isNotBlank() },
                        updatedAt = now,
                    )
                } else node
            }
            snap.copy(roadmapNodes = snap.roadmapNodes + (roadmapId to current))
                .recomputeRoadmapCounters(roadmapId, now)
        }
    }

    suspend fun updateRoadmapNodePosition(userId: String, roadmapId: String, nodeId: String, posX: Double, posY: Double) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            val current = snap.roadmapNodes[roadmapId].orEmpty().map { node ->
                if (node.id == nodeId) node.copy(posX = posX, posY = posY, updatedAt = now) else node
            }
            snap.copy(roadmapNodes = snap.roadmapNodes + (roadmapId to current))
        }
    }

    suspend fun deleteRoadmapNode(userId: String, roadmapId: String, nodeId: String) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            val current = snap.roadmapNodes[roadmapId].orEmpty().filterNot { it.id == nodeId }
            snap.copy(roadmapNodes = snap.roadmapNodes + (roadmapId to current))
                .recomputeRoadmapCounters(roadmapId, now)
        }
    }

    suspend fun createMindMap(userId: String, title: String, folderId: String?, rootTopic: String): String {
        val mapId = newId()
        val rootId = newId()
        val now = nowTs()
        val doc = MindMapDoc(id = mapId, folderId = folderId?.takeIf { it.isNotBlank() }, title = title, createdAt = now, updatedAt = now)
        val rootNode = MindMapNode(
            id = rootId,
            label = rootTopic.trim().ifEmpty { title }.take(160),
            colorHex = "#4F46E5",
            posX = 0.0,
            posY = 0.0,
            rootNode = true,
            createdAt = now,
            updatedAt = now,
        )
        updateSnapshot(userId) { snap ->
            snap.copy(
                mindMaps = snap.mindMaps + doc,
                mindMapNodes = snap.mindMapNodes + (mapId to listOf(rootNode)),
            )
        }
        return mapId
    }

    suspend fun moveMindMapToFolder(userId: String, mindMapId: String, folderId: String?) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            snap.copy(
                mindMaps = snap.mindMaps.map {
                    if (it.id == mindMapId) it.copy(folderId = folderId?.takeIf { f -> f.isNotBlank() }, updatedAt = now) else it
                }
            )
        }
    }

    suspend fun deleteMindMap(userId: String, mindMapId: String) {
        updateSnapshot(userId) { snap ->
            snap.copy(
                mindMaps = snap.mindMaps.filterNot { it.id == mindMapId },
                mindMapNodes = snap.mindMapNodes - mindMapId,
            )
        }
    }

    suspend fun addMindMapNode(
        userId: String,
        mindMapId: String,
        label: String,
        parentId: String?,
        colorHex: String,
        posX: Double,
        posY: Double,
    ): String {
        val id = newId()
        val now = nowTs()
        val node = MindMapNode(
            id = id,
            label = label,
            parentId = parentId?.takeIf { it.isNotBlank() },
            colorHex = colorHex,
            posX = posX,
            posY = posY,
            rootNode = false,
            createdAt = now,
            updatedAt = now,
        )
        updateSnapshot(userId) { snap ->
            val current = snap.mindMapNodes[mindMapId].orEmpty()
            snap.copy(mindMapNodes = snap.mindMapNodes + (mindMapId to (current + node)))
        }
        return id
    }

    suspend fun updateMindMapNode(userId: String, mindMapId: String, nodeId: String, label: String, colorHex: String) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            val current = snap.mindMapNodes[mindMapId].orEmpty().map {
                if (it.id == nodeId) it.copy(label = label, colorHex = colorHex, updatedAt = now) else it
            }
            snap.copy(mindMapNodes = snap.mindMapNodes + (mindMapId to current))
        }
    }

    suspend fun updateMindMapNodePosition(userId: String, mindMapId: String, nodeId: String, posX: Double, posY: Double) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            val current = snap.mindMapNodes[mindMapId].orEmpty().map {
                if (it.id == nodeId) it.copy(posX = posX, posY = posY, updatedAt = now) else it
            }
            snap.copy(mindMapNodes = snap.mindMapNodes + (mindMapId to current))
        }
    }

    suspend fun deleteMindMapNode(userId: String, mindMapId: String, nodeId: String) {
        updateSnapshot(userId) { snap ->
            val current = snap.mindMapNodes[mindMapId].orEmpty().filterNot { it.id == nodeId }
            snap.copy(mindMapNodes = snap.mindMapNodes + (mindMapId to current))
        }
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
    ): String {
        val id = newId()
        val now = nowTs()
        val note = NoteItem(
            id = id,
            folderId = folderId?.takeIf { it.isNotBlank() },
            title = title,
            content = content,
            category = category,
            paperColor = paperColor.name,
            pinned = pinned,
            checklist = checklist,
            imagePaths = imagePaths,
            createdAt = now,
            updatedAt = now,
        )
        updateSnapshot(userId) { it.copy(notes = it.notes + note) }
        return id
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
    ) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            snap.copy(
                notes = snap.notes.map {
                    if (it.id == noteId) {
                        it.copy(
                            folderId = folderId?.takeIf { f -> f.isNotBlank() },
                            title = title,
                            content = content,
                            category = category,
                            paperColor = paperColor.name,
                            pinned = pinned,
                            checklist = checklist,
                            imagePaths = imagePaths,
                            updatedAt = now,
                        )
                    } else it
                }
            )
        }
    }

    suspend fun toggleNotePin(userId: String, noteId: String, pinned: Boolean) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            snap.copy(notes = snap.notes.map { if (it.id == noteId) it.copy(pinned = pinned, updatedAt = now) else it })
        }
    }

    suspend fun toggleNoteChecklistItem(userId: String, note: NoteItem, index: Int) {
        if (index !in note.checklist.indices) return
        val now = nowTs()
        val updated = note.checklist.mapIndexed { i, raw ->
            if (i == index) {
                val decoded = ChecklistEntry.decode(raw)
                decoded.copy(checked = !decoded.checked).encode()
            } else raw
        }
        updateSnapshot(userId) { snap ->
            snap.copy(notes = snap.notes.map { if (it.id == note.id) it.copy(checklist = updated, updatedAt = now) else it })
        }
    }

    suspend fun moveNoteToFolder(userId: String, noteId: String, folderId: String?) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            snap.copy(notes = snap.notes.map {
                if (it.id == noteId) it.copy(folderId = folderId?.takeIf { f -> f.isNotBlank() }, updatedAt = now) else it
            })
        }
    }

    suspend fun deleteNote(userId: String, noteId: String) {
        updateSnapshot(userId) { snap -> snap.copy(notes = snap.notes.filterNot { it.id == noteId }) }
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
    ): String {
        val id = newId()
        val now = nowTs()
        val todo = TodoItem(
            id = id,
            title = title,
            dateKey = dateKey,
            timeSlot = timeSlot,
            category = category,
            priority = priority.name,
            completed = false,
            deadlineDate = deadlineDate?.takeIf { it.isNotBlank() },
            studyMinutes = studyMinutes,
            createdAt = now,
            updatedAt = now,
        )
        updateSnapshot(userId) { it.copy(todos = it.todos + todo) }
        return id
    }

    suspend fun toggleTodoCompleted(userId: String, todoId: String, completed: Boolean) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            snap.copy(todos = snap.todos.map { if (it.id == todoId) it.copy(completed = completed, updatedAt = now) else it })
        }
    }

    suspend fun deleteTodo(userId: String, todoId: String) {
        updateSnapshot(userId) { snap -> snap.copy(todos = snap.todos.filterNot { it.id == todoId }) }
    }

    suspend fun addActivityLog(userId: String, title: String, dateKey: String, minutes: Long, category: String): String {
        val id = newId()
        val now = nowTs()
        val log = ActivityLog(id = id, title = title, dateKey = dateKey, minutes = minutes, category = category, createdAt = now, updatedAt = now)
        updateSnapshot(userId) { it.copy(activityLogs = it.activityLogs + log) }
        return id
    }

    suspend fun createWish(
        userId: String,
        title: String,
        description: String,
        category: String,
        targetDate: String?,
        posX: Double,
        posY: Double,
    ): String {
        val id = newId()
        val now = nowTs()
        val wish = PersonalWish(
            id = id,
            title = title,
            description = description,
            category = category,
            targetDate = targetDate?.takeIf { it.isNotBlank() },
            achieved = false,
            reflections = emptyList(),
            posX = posX,
            posY = posY,
            createdAt = now,
            updatedAt = now,
        )
        updateSnapshot(userId) { it.copy(wishes = it.wishes + wish) }
        return id
    }

    suspend fun toggleWishAchieved(userId: String, wishId: String, achieved: Boolean) {
        val now = nowTs()
        updateSnapshot(userId) { snap ->
            snap.copy(wishes = snap.wishes.map { if (it.id == wishId) it.copy(achieved = achieved, updatedAt = now) else it })
        }
    }

    suspend fun addWishReflection(userId: String, wish: PersonalWish, reflectionText: String) {
        val now = nowTs()
        val updated = (wish.reflections + reflectionText).takeLast(20)
        updateSnapshot(userId) { snap ->
            snap.copy(wishes = snap.wishes.map { if (it.id == wish.id) it.copy(reflections = updated, updatedAt = now) else it })
        }
    }

    suspend fun deleteWish(userId: String, wishId: String) {
        updateSnapshot(userId) { snap -> snap.copy(wishes = snap.wishes.filterNot { it.id == wishId }) }
    }

    suspend fun createChatSession(userId: String, title: String): String {
        val id = newId()
        val now = nowTs()
        val session = ChatSession(
            id = id,
            title = title,
            lastMessagePreview = "Percakapan baru dimulai",
            createdAt = now,
            updatedAt = now,
        )
        updateSnapshot(userId) { it.copy(chatSessions = it.chatSessions + session) }
        return id
    }

    suspend fun deleteChatSession(userId: String, sessionId: String) {
        updateSnapshot(userId) { snap ->
            snap.copy(
                chatSessions = snap.chatSessions.filterNot { it.id == sessionId },
                chatMessages = snap.chatMessages - sessionId,
            )
        }
    }

    suspend fun appendOfflineChatMessage(
        userId: String,
        sessionId: String,
        role: String,
        content: String,
        newTitle: String? = null,
    ) {
        val now = nowTs()
        val msg = ChatMessage(id = newId(), role = role, content = content, createdAt = now)
        updateSnapshot(userId) { snap ->
            val current = snap.chatMessages[sessionId].orEmpty()
            val updatedSessions = snap.chatSessions.map { s ->
                if (s.id == sessionId) {
                    s.copy(
                        title = newTitle ?: s.title,
                        lastMessagePreview = content.replace("\n", " ").take(120),
                        updatedAt = now,
                    )
                } else s
            }
            snap.copy(
                chatSessions = updatedSessions,
                chatMessages = snap.chatMessages + (sessionId to (current + msg)),
            )
        }
    }
    // endregion

    // region JSON Disk Serialization
    private fun readSnapshotFromDisk(userId: String): WorkspaceSnapshot {
        val file = File(context.filesDir, safeFileName(userId))
        if (!file.exists()) return WorkspaceSnapshot()
        return try {
            val root = JSONObject(file.readText())
            WorkspaceSnapshot(
                roadmapFolders = root.optJSONArray("roadmapFolders").toFolders(),
                mindMapFolders = root.optJSONArray("mindMapFolders").toFolders(),
                noteFolders = root.optJSONArray("noteFolders").toFolders(),
                roadmaps = root.optJSONArray("roadmaps").toRoadmaps(),
                roadmapNodes = root.optJSONObject("roadmapNodes").toRoadmapNodesMap(),
                mindMaps = root.optJSONArray("mindMaps").toMindMaps(),
                mindMapNodes = root.optJSONObject("mindMapNodes").toMindMapNodesMap(),
                notes = root.optJSONArray("notes").toNotes(),
                todos = root.optJSONArray("todos").toTodos(),
                activityLogs = root.optJSONArray("activityLogs").toLogs(),
                wishes = root.optJSONArray("wishes").toWishes(),
                chatSessions = root.optJSONArray("chatSessions").toChatSessions(),
                chatMessages = root.optJSONObject("chatMessages").toChatMessagesMap(),
            )
        } catch (_: Exception) {
            WorkspaceSnapshot()
        }
    }

    private suspend fun writeSnapshotToDisk(userId: String, snap: WorkspaceSnapshot) {
        withContext(Dispatchers.IO) {
            try {
                val root = JSONObject().apply {
                    put("roadmapFolders", snap.roadmapFolders.toJsonFolders())
                    put("mindMapFolders", snap.mindMapFolders.toJsonFolders())
                    put("noteFolders", snap.noteFolders.toJsonFolders())
                    put("roadmaps", snap.roadmaps.toJsonRoadmaps())
                    put("roadmapNodes", JSONObject().apply {
                        snap.roadmapNodes.forEach { (k, v) -> put(k, v.toJsonRoadmapNodes()) }
                    })
                    put("mindMaps", snap.mindMaps.toJsonMindMaps())
                    put("mindMapNodes", JSONObject().apply {
                        snap.mindMapNodes.forEach { (k, v) -> put(k, v.toJsonMindMapNodes()) }
                    })
                    put("notes", snap.notes.toJsonNotes())
                    put("todos", snap.todos.toJsonTodos())
                    put("activityLogs", snap.activityLogs.toJsonLogs())
                    put("wishes", snap.wishes.toJsonWishes())
                    put("chatSessions", snap.chatSessions.toJsonChatSessions())
                    put("chatMessages", JSONObject().apply {
                        snap.chatMessages.forEach { (k, v) -> put(k, v.toJsonChatMessages()) }
                    })
                }
                val file = File(context.filesDir, safeFileName(userId))
                file.writeText(root.toString())
            } catch (_: Exception) {
            }
        }
    }
    // endregion
}

// region JSON Mapping Helpers
private fun Timestamp?.toMillis(): Long = this?.toDate()?.time ?: 0L
private fun Long.toTs(): Timestamp? = if (this <= 0L) null else Timestamp(Date(this))
private fun JSONArray?.toStringList(): List<String> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it, "").takeIf { s -> s.isNotEmpty() } }

private fun List<String>.toJsonArray(): JSONArray = JSONArray().apply { forEach { put(it) } }

private fun List<WorkspaceFolder>.toJsonFolders() = JSONArray().apply {
    forEach { f ->
        put(JSONObject().apply {
            put("id", f.id)
            put("name", f.name)
            put("colorHex", f.colorHex)
            put("createdAt", f.createdAt.toMillis())
            put("updatedAt", f.updatedAt.toMillis())
        })
    }
}

private fun JSONArray?.toFolders(): List<WorkspaceFolder> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { idx ->
        optJSONObject(idx)?.let { o ->
            WorkspaceFolder(
                id = o.optString("id"),
                name = o.optString("name"),
                colorHex = o.optString("colorHex", "#4F46E5"),
                createdAt = o.optLong("createdAt").toTs(),
                updatedAt = o.optLong("updatedAt").toTs(),
            )
        }
    }

private fun List<Roadmap>.toJsonRoadmaps() = JSONArray().apply {
    forEach { r ->
        put(JSONObject().apply {
            put("id", r.id)
            put("folderId", r.folderId ?: JSONObject.NULL)
            put("title", r.title)
            put("description", r.description)
            put("targetDate", r.targetDate ?: JSONObject.NULL)
            put("nodeCount", r.nodeCount)
            put("completedNodeCount", r.completedNodeCount)
            put("createdAt", r.createdAt.toMillis())
            put("updatedAt", r.updatedAt.toMillis())
        })
    }
}

private fun JSONArray?.toRoadmaps(): List<Roadmap> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { idx ->
        optJSONObject(idx)?.let { o ->
            Roadmap(
                id = o.optString("id"),
                folderId = o.optString("folderId", "").takeIf { it.isNotBlank() && it != "null" },
                title = o.optString("title"),
                description = o.optString("description"),
                targetDate = o.optString("targetDate", "").takeIf { it.isNotBlank() && it != "null" },
                nodeCount = o.optLong("nodeCount", 0L),
                completedNodeCount = o.optLong("completedNodeCount", 0L),
                createdAt = o.optLong("createdAt").toTs(),
                updatedAt = o.optLong("updatedAt").toTs(),
            )
        }
    }

private fun List<RoadmapNode>.toJsonRoadmapNodes() = JSONArray().apply {
    forEach { n ->
        put(JSONObject().apply {
            put("id", n.id)
            put("title", n.title)
            put("status", n.status)
            put("parentId", n.parentId ?: JSONObject.NULL)
            put("posX", n.posX)
            put("posY", n.posY)
            put("summary", n.summary)
            put("notes", n.notes)
            put("referenceLinks", n.referenceLinks.toJsonArray())
            put("checklist", n.checklist.toJsonArray())
            put("targetDate", n.targetDate ?: JSONObject.NULL)
            put("createdAt", n.createdAt.toMillis())
            put("updatedAt", n.updatedAt.toMillis())
        })
    }
}

private fun JSONObject?.toRoadmapNodesMap(): Map<String, List<RoadmapNode>> {
    if (this == null) return emptyMap()
    val out = mutableMapOf<String, List<RoadmapNode>>()
    keys().forEach { key ->
        val arr = optJSONArray(key)
        if (arr != null) {
            out[key] = (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { o ->
                    RoadmapNode(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        status = o.optString("status", RoadmapNodeStatus.NOT_STARTED.name),
                        parentId = o.optString("parentId", "").takeIf { it.isNotBlank() && it != "null" },
                        posX = o.optDouble("posX", 0.0),
                        posY = o.optDouble("posY", 0.0),
                        summary = o.optString("summary"),
                        notes = o.optString("notes"),
                        referenceLinks = o.optJSONArray("referenceLinks").toStringList(),
                        checklist = o.optJSONArray("checklist").toStringList(),
                        targetDate = o.optString("targetDate", "").takeIf { it.isNotBlank() && it != "null" },
                        createdAt = o.optLong("createdAt").toTs(),
                        updatedAt = o.optLong("updatedAt").toTs(),
                    )
                }
            }
        }
    }
    return out
}

private fun List<MindMapDoc>.toJsonMindMaps() = JSONArray().apply {
    forEach { m ->
        put(JSONObject().apply {
            put("id", m.id)
            put("folderId", m.folderId ?: JSONObject.NULL)
            put("title", m.title)
            put("createdAt", m.createdAt.toMillis())
            put("updatedAt", m.updatedAt.toMillis())
        })
    }
}

private fun JSONArray?.toMindMaps(): List<MindMapDoc> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { idx ->
        optJSONObject(idx)?.let { o ->
            MindMapDoc(
                id = o.optString("id"),
                folderId = o.optString("folderId", "").takeIf { it.isNotBlank() && it != "null" },
                title = o.optString("title"),
                createdAt = o.optLong("createdAt").toTs(),
                updatedAt = o.optLong("updatedAt").toTs(),
            )
        }
    }

private fun List<MindMapNode>.toJsonMindMapNodes() = JSONArray().apply {
    forEach { n ->
        put(JSONObject().apply {
            put("id", n.id)
            put("label", n.label)
            put("parentId", n.parentId ?: JSONObject.NULL)
            put("colorHex", n.colorHex)
            put("posX", n.posX)
            put("posY", n.posY)
            put("rootNode", n.rootNode)
            put("createdAt", n.createdAt.toMillis())
            put("updatedAt", n.updatedAt.toMillis())
        })
    }
}

private fun JSONObject?.toMindMapNodesMap(): Map<String, List<MindMapNode>> {
    if (this == null) return emptyMap()
    val out = mutableMapOf<String, List<MindMapNode>>()
    keys().forEach { key ->
        val arr = optJSONArray(key)
        if (arr != null) {
            out[key] = (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { o ->
                    MindMapNode(
                        id = o.optString("id"),
                        label = o.optString("label"),
                        parentId = o.optString("parentId", "").takeIf { it.isNotBlank() && it != "null" },
                        colorHex = o.optString("colorHex", "#4F46E5"),
                        posX = o.optDouble("posX", 0.0),
                        posY = o.optDouble("posY", 0.0),
                        rootNode = o.optBoolean("rootNode", false),
                        createdAt = o.optLong("createdAt").toTs(),
                        updatedAt = o.optLong("updatedAt").toTs(),
                    )
                }
            }
        }
    }
    return out
}

private fun List<NoteItem>.toJsonNotes() = JSONArray().apply {
    forEach { n ->
        put(JSONObject().apply {
            put("id", n.id)
            put("folderId", n.folderId ?: JSONObject.NULL)
            put("title", n.title)
            put("content", n.content)
            put("category", n.category)
            put("paperColor", n.paperColor)
            put("pinned", n.pinned)
            put("checklist", n.checklist.toJsonArray())
            put("imagePaths", n.imagePaths.toJsonArray())
            put("createdAt", n.createdAt.toMillis())
            put("updatedAt", n.updatedAt.toMillis())
        })
    }
}

private fun JSONArray?.toNotes(): List<NoteItem> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { idx ->
        optJSONObject(idx)?.let { o ->
            NoteItem(
                id = o.optString("id"),
                folderId = o.optString("folderId", "").takeIf { it.isNotBlank() && it != "null" },
                title = o.optString("title"),
                content = o.optString("content"),
                category = o.optString("category", "Umum"),
                paperColor = o.optString("paperColor", NotePaperColor.WHITE.name),
                pinned = o.optBoolean("pinned", false),
                checklist = o.optJSONArray("checklist").toStringList(),
                imagePaths = o.optJSONArray("imagePaths").toStringList(),
                createdAt = o.optLong("createdAt").toTs(),
                updatedAt = o.optLong("updatedAt").toTs(),
            )
        }
    }

private fun List<TodoItem>.toJsonTodos() = JSONArray().apply {
    forEach { t ->
        put(JSONObject().apply {
            put("id", t.id)
            put("title", t.title)
            put("dateKey", t.dateKey)
            put("timeSlot", t.timeSlot)
            put("category", t.category)
            put("priority", t.priority)
            put("completed", t.completed)
            put("deadlineDate", t.deadlineDate ?: JSONObject.NULL)
            put("studyMinutes", t.studyMinutes)
            put("createdAt", t.createdAt.toMillis())
            put("updatedAt", t.updatedAt.toMillis())
        })
    }
}

private fun JSONArray?.toTodos(): List<TodoItem> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { idx ->
        optJSONObject(idx)?.let { o ->
            TodoItem(
                id = o.optString("id"),
                title = o.optString("title"),
                dateKey = o.optString("dateKey"),
                timeSlot = o.optString("timeSlot", "09:00 - 10:00"),
                category = o.optString("category", "Produktif"),
                priority = o.optString("priority", TodoPriority.MEDIUM.name),
                completed = o.optBoolean("completed", false),
                deadlineDate = o.optString("deadlineDate", "").takeIf { it.isNotBlank() && it != "null" },
                studyMinutes = o.optLong("studyMinutes", 30L),
                createdAt = o.optLong("createdAt").toTs(),
                updatedAt = o.optLong("updatedAt").toTs(),
            )
        }
    }

private fun List<ActivityLog>.toJsonLogs() = JSONArray().apply {
    forEach { l ->
        put(JSONObject().apply {
            put("id", l.id)
            put("title", l.title)
            put("dateKey", l.dateKey)
            put("minutes", l.minutes)
            put("category", l.category)
            put("createdAt", l.createdAt.toMillis())
            put("updatedAt", l.updatedAt.toMillis())
        })
    }
}

private fun JSONArray?.toLogs(): List<ActivityLog> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { idx ->
        optJSONObject(idx)?.let { o ->
            ActivityLog(
                id = o.optString("id"),
                title = o.optString("title"),
                dateKey = o.optString("dateKey"),
                minutes = o.optLong("minutes", 30L),
                category = o.optString("category", "Belajar"),
                createdAt = o.optLong("createdAt").toTs(),
                updatedAt = o.optLong("updatedAt").toTs(),
            )
        }
    }

private fun List<PersonalWish>.toJsonWishes() = JSONArray().apply {
    forEach { w ->
        put(JSONObject().apply {
            put("id", w.id)
            put("title", w.title)
            put("description", w.description)
            put("category", w.category)
            put("targetDate", w.targetDate ?: JSONObject.NULL)
            put("achieved", w.achieved)
            put("reflections", w.reflections.toJsonArray())
            put("posX", w.posX)
            put("posY", w.posY)
            put("createdAt", w.createdAt.toMillis())
            put("updatedAt", w.updatedAt.toMillis())
        })
    }
}

private fun JSONArray?.toWishes(): List<PersonalWish> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { idx ->
        optJSONObject(idx)?.let { o ->
            PersonalWish(
                id = o.optString("id"),
                title = o.optString("title"),
                description = o.optString("description"),
                category = o.optString("category", "Impian"),
                targetDate = o.optString("targetDate", "").takeIf { it.isNotBlank() && it != "null" },
                achieved = o.optBoolean("achieved", false),
                reflections = o.optJSONArray("reflections").toStringList(),
                posX = o.optDouble("posX", 0.5),
                posY = o.optDouble("posY", 0.35),
                createdAt = o.optLong("createdAt").toTs(),
                updatedAt = o.optLong("updatedAt").toTs(),
            )
        }
    }

private fun List<ChatSession>.toJsonChatSessions() = JSONArray().apply {
    forEach { s ->
        put(JSONObject().apply {
            put("id", s.id)
            put("title", s.title)
            put("lastMessagePreview", s.lastMessagePreview)
            put("createdAt", s.createdAt.toMillis())
            put("updatedAt", s.updatedAt.toMillis())
        })
    }
}

private fun JSONArray?.toChatSessions(): List<ChatSession> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { idx ->
        optJSONObject(idx)?.let { o ->
            ChatSession(
                id = o.optString("id"),
                title = o.optString("title"),
                lastMessagePreview = o.optString("lastMessagePreview"),
                createdAt = o.optLong("createdAt").toTs(),
                updatedAt = o.optLong("updatedAt").toTs(),
            )
        }
    }

private fun List<ChatMessage>.toJsonChatMessages() = JSONArray().apply {
    forEach { m ->
        put(JSONObject().apply {
            put("id", m.id)
            put("role", m.role)
            put("content", m.content)
            put("createdAt", m.createdAt.toMillis())
        })
    }
}

private fun JSONObject?.toChatMessagesMap(): Map<String, List<ChatMessage>> {
    if (this == null) return emptyMap()
    val out = mutableMapOf<String, List<ChatMessage>>()
    keys().forEach { key ->
        val arr = optJSONArray(key)
        if (arr != null) {
            out[key] = (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { o ->
                    ChatMessage(
                        id = o.optString("id"),
                        role = o.optString("role", "USER"),
                        content = o.optString("content"),
                        createdAt = o.optLong("createdAt").toTs(),
                    )
                }
            }
        }
    }
    return out
}

package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.local.LocalWorkspaceStore
import com.example.data.local.isOfflineLocalUser
import com.example.data.model.FolderModule
import com.example.data.model.MindMapDoc
import com.example.data.model.MindMapNode
import com.example.data.model.Roadmap
import com.example.data.model.RoadmapNode
import com.example.data.model.RoadmapNodeStatus
import com.example.data.model.WorkspaceFolder
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await

class LearningRepository(
    private val rawDb: FirebaseFirestore?,
    private val rawAuth: FirebaseAuth?,
    private val localStore: LocalWorkspaceStore,
    private val isOnlineProvider: () -> Boolean = { true },
) {
    private val db: FirebaseFirestore
        get() = checkNotNull(rawDb) { "Firebase belum dikonfigurasi pada build ini. Gunakan Mode Offline." }
    private val auth: FirebaseAuth
        get() = checkNotNull(rawAuth) { "Firebase Auth belum dikonfigurasi pada build ini. Gunakan Mode Offline." }
    // region Module-Specific Folders
    fun observeFolders(userId: String, module: FolderModule): Flow<List<WorkspaceFolder>> {
        if (isOfflineLocalUser(userId)) {
            return localStore.observeFolders(userId, module)
        }
        val path = "users/$userId/${module.collectionName}"
        return observeUserCollection<WorkspaceFolder>(
            auth = auth,
            userId = userId,
            path = path,
            queryProvider = { db.collection("users").document(userId).collection(module.collectionName) },
            transform = { list -> list.sortedBy { it.name.lowercase() } }
        ).onEach { localStore.mirrorFolders(userId, module, it) }
    }

    suspend fun createFolder(
        userId: String,
        module: FolderModule,
        name: String,
        colorHex: String = "#4F46E5",
    ): Result<String> {
        val cleanName = name.trim().take(80)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nama folder tidak boleh kosong."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.createFolder(userId, module, cleanName, colorHex.take(16)) }
        }
        var docPath = "users/$userId/${module.collectionName}"
        return safeFirestoreWrite(OperationType.CREATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection(module.collectionName).document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "name" to cleanName,
                    "colorHex" to colorHex.take(16),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.CREATE, docPath)
            docRef.id
        }
    }

    suspend fun renameFolder(
        userId: String,
        module: FolderModule,
        folderId: String,
        newName: String,
    ): Result<Unit> {
        val cleanName = newName.trim().take(80)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nama folder tidak boleh kosong."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.renameFolder(userId, module, folderId, cleanName) }
        }
        var docPath = "users/$userId/${module.collectionName}/$folderId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid)
                .collection(module.collectionName).document(folderId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun deleteFolder(
        userId: String,
        module: FolderModule,
        folderId: String,
    ): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.deleteFolder(userId, module, folderId) }
        }
        var docPath = "users/$userId/${module.collectionName}/$folderId"
        return safeFirestoreWrite(OperationType.DELETE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid)
                .collection(module.collectionName).document(folderId)
            docPath = docRef.path
            docRef.delete().awaitWrite(isOnlineProvider(), OperationType.DELETE, docPath)
        }
    }
    // endregion

    // region Roadmaps & Nodes
    fun observeRoadmaps(userId: String): Flow<List<Roadmap>> {
        if (isOfflineLocalUser(userId)) {
            return localStore.observeRoadmaps(userId)
        }
        val path = "users/$userId/roadmaps"
        return observeUserCollection<Roadmap>(
            auth = auth,
            userId = userId,
            path = path,
            queryProvider = { db.collection("users").document(userId).collection("roadmaps") },
            transform = { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
        ).onEach { localStore.mirrorRoadmaps(userId, it) }
    }

    fun observeRoadmapNodes(userId: String, roadmapId: String): Flow<List<RoadmapNode>> {
        if (isOfflineLocalUser(userId)) {
            return localStore.observeRoadmapNodes(userId, roadmapId)
        }
        val path = "users/$userId/roadmaps/$roadmapId/nodes"
        return observeUserCollection<RoadmapNode>(
            auth = auth,
            userId = userId,
            path = path,
            queryProvider = {
                db.collection("users").document(userId)
                    .collection("roadmaps").document(roadmapId)
                    .collection("nodes")
            },
            transform = { list -> list.sortedBy { it.posY } }
        ).onEach { localStore.mirrorRoadmapNodes(userId, roadmapId, it) }
    }

    suspend fun createRoadmap(
        userId: String,
        title: String,
        description: String,
        folderId: String?,
        targetDate: String?,
    ): Result<String> {
        val cleanTitle = title.trim().take(140)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Judul roadmap wajib diisi."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching {
                localStore.createRoadmap(
                    userId = userId,
                    title = cleanTitle,
                    description = description.trim().take(1000),
                    folderId = folderId?.takeIf { it.isNotBlank() }?.take(128),
                    targetDate = targetDate?.takeIf { it.isNotBlank() }?.take(32),
                )
            }
        }
        var docPath = "users/$userId/roadmaps"
        return safeFirestoreWrite(OperationType.CREATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("roadmaps").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "folderId" to folderId?.takeIf { it.isNotBlank() }?.take(128),
                "title" to cleanTitle,
                "description" to description.trim().take(1000),
                "targetDate" to targetDate?.takeIf { it.isNotBlank() }?.take(32),
                "nodeCount" to 0L,
                "completedNodeCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).awaitWrite(isOnlineProvider(), OperationType.CREATE, docPath)
            docRef.id
        }
    }

    suspend fun moveRoadmapToFolder(
        userId: String,
        roadmapId: String,
        folderId: String?,
    ): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.moveRoadmapToFolder(userId, roadmapId, folderId) }
        }
        var docPath = "users/$userId/roadmaps/$roadmapId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("roadmaps").document(roadmapId)
            docPath = docRef.path
            val updateValue: Any = if (folderId.isNullOrBlank()) FieldValue.delete() else folderId.take(128)
            docRef.update(
                mapOf(
                    "folderId" to updateValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun deleteRoadmap(userId: String, roadmapId: String): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.deleteRoadmap(userId, roadmapId) }
        }
        var docPath = "users/$userId/roadmaps/$roadmapId"
        return safeFirestoreWrite(OperationType.DELETE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val roadmapRef = db.collection("users").document(uid).collection("roadmaps").document(roadmapId)
            docPath = roadmapRef.path
            val nodesSnap = roadmapRef.collection("nodes").getOfflineAware()
            val batch = db.batch()
            nodesSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(roadmapRef)
            batch.commit().awaitWrite(isOnlineProvider(), OperationType.DELETE, docPath)
        }
    }

    suspend fun createRoadmapNode(
        userId: String,
        roadmapId: String,
        title: String,
        parentId: String?,
        posX: Double,
        posY: Double,
        summary: String = "",
        notes: String = "",
        referenceLinks: List<String> = emptyList(),
        checklist: List<String> = emptyList(),
        status: RoadmapNodeStatus = RoadmapNodeStatus.NOT_STARTED,
        targetDate: String? = null,
    ): Result<String> {
        val cleanTitle = title.trim().take(160)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Judul topik tidak boleh kosong."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching {
                localStore.createRoadmapNode(
                    userId = userId,
                    roadmapId = roadmapId,
                    title = cleanTitle,
                    parentId = parentId?.takeIf { it.isNotBlank() }?.take(128),
                    posX = posX,
                    posY = posY,
                    summary = summary.trim().take(2000),
                    notes = notes.take(20000),
                    referenceLinks = referenceLinks.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
                    checklist = checklist.take(25),
                    status = status,
                    targetDate = targetDate?.takeIf { it.isNotBlank() }?.take(32),
                )
            }
        }
        var docPath = "users/$userId/roadmaps/$roadmapId/nodes"
        return safeFirestoreWrite(OperationType.CREATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val nodesCol = db.collection("users").document(uid)
                .collection("roadmaps").document(roadmapId).collection("nodes")
            val docRef = nodesCol.document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "title" to cleanTitle,
                "status" to status.name,
                "parentId" to parentId?.takeIf { it.isNotBlank() }?.take(128),
                "posX" to posX,
                "posY" to posY,
                "summary" to summary.trim().take(2000),
                "notes" to notes.take(20000),
                "referenceLinks" to referenceLinks.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
                "checklist" to checklist.take(25),
                "targetDate" to targetDate?.takeIf { it.isNotBlank() }?.take(32),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).awaitWrite(isOnlineProvider(), OperationType.CREATE, docPath)
            syncRoadmapCounters(uid, roadmapId)
            docRef.id
        }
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
    ): Result<Unit> {
        val cleanTitle = title.trim().take(160)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Judul topik tidak boleh kosong."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching {
                localStore.updateRoadmapNode(
                    userId = userId,
                    roadmapId = roadmapId,
                    nodeId = nodeId,
                    title = cleanTitle,
                    status = status,
                    summary = summary.trim().take(2000),
                    notes = notes.take(20000),
                    referenceLinks = referenceLinks.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
                    checklist = checklist.take(25),
                    targetDate = targetDate?.takeIf { it.isNotBlank() }?.take(32),
                )
            }
        }
        var docPath = "users/$userId/roadmaps/$roadmapId/nodes/$nodeId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid)
                .collection("roadmaps").document(roadmapId)
                .collection("nodes").document(nodeId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "status" to status.name,
                "summary" to summary.trim().take(2000),
                "notes" to notes.take(20000),
                "referenceLinks" to referenceLinks.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
                "checklist" to checklist.take(25),
                "targetDate" to (targetDate?.takeIf { it.isNotBlank() }?.take(32) ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(updates).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
            syncRoadmapCounters(uid, roadmapId)
        }
    }

    suspend fun updateRoadmapNodePosition(
        userId: String,
        roadmapId: String,
        nodeId: String,
        posX: Double,
        posY: Double,
    ): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.updateRoadmapNodePosition(userId, roadmapId, nodeId, posX, posY) }
        }
        var docPath = "users/$userId/roadmaps/$roadmapId/nodes/$nodeId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid)
                .collection("roadmaps").document(roadmapId)
                .collection("nodes").document(nodeId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "posX" to posX,
                    "posY" to posY,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun deleteRoadmapNode(
        userId: String,
        roadmapId: String,
        nodeId: String,
    ): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.deleteRoadmapNode(userId, roadmapId, nodeId) }
        }
        var docPath = "users/$userId/roadmaps/$roadmapId/nodes/$nodeId"
        return safeFirestoreWrite(OperationType.DELETE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid)
                .collection("roadmaps").document(roadmapId)
                .collection("nodes").document(nodeId)
            docPath = docRef.path
            docRef.delete().awaitWrite(isOnlineProvider(), OperationType.DELETE, docPath)
            syncRoadmapCounters(uid, roadmapId)
        }
    }

    private suspend fun syncRoadmapCounters(uid: String, roadmapId: String) {
        val roadmapRef = db.collection("users").document(uid).collection("roadmaps").document(roadmapId)
        val snap = roadmapRef.collection("nodes").getOfflineAware()
        val total = snap.size().toLong()
        val completed = snap.documents.count {
            it.getString("status") == RoadmapNodeStatus.COMPLETED.name
        }.toLong()
        roadmapRef.update(
            mapOf(
                "nodeCount" to total,
                "completedNodeCount" to completed,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, roadmapRef.path)
    }
    // endregion

    // region Mind Maps & Nodes
    fun observeMindMaps(userId: String): Flow<List<MindMapDoc>> {
        if (isOfflineLocalUser(userId)) {
            return localStore.observeMindMaps(userId)
        }
        val path = "users/$userId/mind_maps"
        return observeUserCollection<MindMapDoc>(
            auth = auth,
            userId = userId,
            path = path,
            queryProvider = { db.collection("users").document(userId).collection("mind_maps") },
            transform = { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
        ).onEach { localStore.mirrorMindMaps(userId, it) }
    }

    fun observeMindMapNodes(userId: String, mindMapId: String): Flow<List<MindMapNode>> {
        if (isOfflineLocalUser(userId)) {
            return localStore.observeMindMapNodes(userId, mindMapId)
        }
        val path = "users/$userId/mind_maps/$mindMapId/nodes"
        return observeUserCollection<MindMapNode>(
            auth = auth,
            userId = userId,
            path = path,
            queryProvider = {
                db.collection("users").document(userId)
                    .collection("mind_maps").document(mindMapId)
                    .collection("nodes")
            },
            transform = { list -> list.sortedBy { it.createdAt ?: Timestamp(0, 0) } }
        ).onEach { localStore.mirrorMindMapNodes(userId, mindMapId, it) }
    }

    suspend fun createMindMap(
        userId: String,
        title: String,
        folderId: String?,
        rootTopic: String,
    ): Result<String> {
        val cleanTitle = title.trim().take(140)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Judul Mind Map wajib diisi."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching {
                localStore.createMindMap(
                    userId = userId,
                    title = cleanTitle,
                    folderId = folderId?.takeIf { it.isNotBlank() }?.take(128),
                    rootTopic = rootTopic,
                )
            }
        }
        var docPath = "users/$userId/mind_maps"
        return safeFirestoreWrite(OperationType.CREATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val mapRef = db.collection("users").document(uid).collection("mind_maps").document()
            docPath = mapRef.path
            val payload = mutableMapOf<String, Any?>(
                "folderId" to folderId?.takeIf { it.isNotBlank() }?.take(128),
                "title" to cleanTitle,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
            mapRef.set(payload).awaitWrite(isOnlineProvider(), OperationType.CREATE, docPath)

            val rootLabel = rootTopic.trim().ifEmpty { cleanTitle }.take(160)
            mapRef.collection("nodes").document().set(
                mapOf(
                    "label" to rootLabel,
                    "colorHex" to "#4F46E5",
                    "posX" to 0.0,
                    "posY" to 0.0,
                    "rootNode" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.CREATE, "${mapRef.path}/nodes")
            mapRef.id
        }
    }

    suspend fun moveMindMapToFolder(
        userId: String,
        mindMapId: String,
        folderId: String?,
    ): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.moveMindMapToFolder(userId, mindMapId, folderId) }
        }
        var docPath = "users/$userId/mind_maps/$mindMapId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val docRef = db.collection("users").document(uid).collection("mind_maps").document(mindMapId)
            docPath = docRef.path
            val updateValue: Any = if (folderId.isNullOrBlank()) FieldValue.delete() else folderId.take(128)
            docRef.update(
                mapOf(
                    "folderId" to updateValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun deleteMindMap(userId: String, mindMapId: String): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.deleteMindMap(userId, mindMapId) }
        }
        var docPath = "users/$userId/mind_maps/$mindMapId"
        return safeFirestoreWrite(OperationType.DELETE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val mapRef = db.collection("users").document(uid).collection("mind_maps").document(mindMapId)
            docPath = mapRef.path
            val nodesSnap = mapRef.collection("nodes").getOfflineAware()
            val batch = db.batch()
            nodesSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(mapRef)
            batch.commit().awaitWrite(isOnlineProvider(), OperationType.DELETE, docPath)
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
    ): Result<String> {
        val cleanLabel = label.trim().take(160)
        if (cleanLabel.isEmpty()) {
            return Result.failure(IllegalArgumentException("Teks cabang tidak boleh kosong."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching {
                localStore.addMindMapNode(userId, mindMapId, cleanLabel, parentId, colorHex.take(16), posX, posY)
            }
        }
        var docPath = "users/$userId/mind_maps/$mindMapId/nodes"
        return safeFirestoreWrite(OperationType.CREATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val nodeRef = db.collection("users").document(uid)
                .collection("mind_maps").document(mindMapId)
                .collection("nodes").document()
            docPath = nodeRef.path
            val payload = mutableMapOf<String, Any?>(
                "label" to cleanLabel,
                "parentId" to parentId?.takeIf { it.isNotBlank() }?.take(128),
                "colorHex" to colorHex.take(16),
                "posX" to posX,
                "posY" to posY,
                "rootNode" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
            nodeRef.set(payload).awaitWrite(isOnlineProvider(), OperationType.CREATE, docPath)
            nodeRef.id
        }
    }

    suspend fun updateMindMapNode(
        userId: String,
        mindMapId: String,
        nodeId: String,
        label: String,
        colorHex: String,
    ): Result<Unit> {
        val cleanLabel = label.trim().take(160)
        if (cleanLabel.isEmpty()) {
            return Result.failure(IllegalArgumentException("Teks cabang tidak boleh kosong."))
        }
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.updateMindMapNode(userId, mindMapId, nodeId, cleanLabel, colorHex.take(16)) }
        }
        var docPath = "users/$userId/mind_maps/$mindMapId/nodes/$nodeId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val nodeRef = db.collection("users").document(uid)
                .collection("mind_maps").document(mindMapId)
                .collection("nodes").document(nodeId)
            docPath = nodeRef.path
            nodeRef.update(
                mapOf(
                    "label" to cleanLabel,
                    "colorHex" to colorHex.take(16),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun updateMindMapNodePosition(
        userId: String,
        mindMapId: String,
        nodeId: String,
        posX: Double,
        posY: Double,
    ): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.updateMindMapNodePosition(userId, mindMapId, nodeId, posX, posY) }
        }
        var docPath = "users/$userId/mind_maps/$mindMapId/nodes/$nodeId"
        return safeFirestoreWrite(OperationType.UPDATE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val nodeRef = db.collection("users").document(uid)
                .collection("mind_maps").document(mindMapId)
                .collection("nodes").document(nodeId)
            docPath = nodeRef.path
            nodeRef.update(
                mapOf(
                    "posX" to posX,
                    "posY" to posY,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitWrite(isOnlineProvider(), OperationType.UPDATE, docPath)
        }
    }

    suspend fun deleteMindMapNode(
        userId: String,
        mindMapId: String,
        nodeId: String,
    ): Result<Unit> {
        if (isOfflineLocalUser(userId)) {
            return runCatching { localStore.deleteMindMapNode(userId, mindMapId, nodeId) }
        }
        var docPath = "users/$userId/mind_maps/$mindMapId/nodes/$nodeId"
        return safeFirestoreWrite(OperationType.DELETE, { docPath }) {
            val uid = requireAuthenticatedUid(auth, userId)
            val nodeRef = db.collection("users").document(uid)
                .collection("mind_maps").document(mindMapId)
                .collection("nodes").document(nodeId)
            docPath = nodeRef.path
            nodeRef.delete().awaitWrite(isOnlineProvider(), OperationType.DELETE, docPath)
        }
    }
    // endregion
}

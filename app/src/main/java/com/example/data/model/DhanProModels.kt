package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FolderModule(val collectionName: String, val titleId: String) {
    ROADMAP("roadmap_folders", "Folder Roadmap"),
    MIND_MAP("mind_map_folders", "Folder Mind Map"),
    NOTE("note_folders", "Folder Catatan"),
}

@Keep
@IgnoreExtraProperties
data class WorkspaceFolder(
    @DocumentId val id: String = "",
    val name: String = "",
    val colorHex: String = "#4F46E5",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class RoadmapNodeStatus(val label: String) {
    NOT_STARTED("Belum Mulai"),
    IN_PROGRESS("Sedang Dipelajari"),
    COMPLETED("Selesai");

    companion object {
        fun fromRaw(raw: String?): RoadmapNodeStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_STARTED
    }
}

@Keep
@IgnoreExtraProperties
data class Roadmap(
    @DocumentId val id: String = "",
    val folderId: String? = null,
    val title: String = "",
    val description: String = "",
    val targetDate: String? = null,
    val nodeCount: Long = 0L,
    val completedNodeCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val progressPercent: Int
        get() = if (nodeCount <= 0L) 0 else ((completedNodeCount * 100L) / nodeCount).toInt().coerceIn(0, 100)
}

@Keep
@IgnoreExtraProperties
data class RoadmapNode(
    @DocumentId val id: String = "",
    val title: String = "",
    val status: String = RoadmapNodeStatus.NOT_STARTED.name,
    val parentId: String? = null,
    val posX: Double = 0.0,
    val posY: Double = 0.0,
    val summary: String = "",
    val notes: String = "",
    val referenceLinks: List<String> = emptyList(),
    val checklist: List<String> = emptyList(),
    val targetDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: RoadmapNodeStatus
        get() = RoadmapNodeStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class MindMapDoc(
    @DocumentId val id: String = "",
    val folderId: String? = null,
    val title: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MindMapNode(
    @DocumentId val id: String = "",
    val label: String = "",
    val parentId: String? = null,
    val colorHex: String = "#4F46E5",
    val posX: Double = 0.0,
    val posY: Double = 0.0,
    val rootNode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatSession(
    @DocumentId val id: String = "",
    val title: String = "",
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val role: String = "USER",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class NotePaperColor(val label: String) {
    WHITE("Putih"),
    CREAM("Krem"),
    MINT("Mint"),
    INDIGO("Indigo"),
    SKY("Biru Langit"),
    ROSE("Mawar");

    companion object {
        fun fromRaw(raw: String?): NotePaperColor =
            entries.firstOrNull { it.name == raw } ?: WHITE
    }
}

@Keep
@IgnoreExtraProperties
data class NoteItem(
    @DocumentId val id: String = "",
    val folderId: String? = null,
    val title: String = "",
    val content: String = "",
    val category: String = "Umum",
    val paperColor: String = NotePaperColor.WHITE.name,
    val pinned: Boolean = false,
    val checklist: List<String> = emptyList(),
    val imagePaths: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val paperColorEnum: NotePaperColor
        get() = NotePaperColor.fromRaw(paperColor)
}

enum class TodoPriority(val label: String) {
    LOW("Rendah"),
    MEDIUM("Sedang"),
    HIGH("Tinggi");

    companion object {
        fun fromRaw(raw: String?): TodoPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

@Keep
@IgnoreExtraProperties
data class TodoItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val dateKey: String = "",
    val timeSlot: String = "09:00 - 10:00",
    val category: String = "Produktif",
    val priority: String = TodoPriority.MEDIUM.name,
    val completed: Boolean = false,
    val deadlineDate: String? = null,
    val studyMinutes: Long = 30L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val priorityEnum: TodoPriority
        get() = TodoPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val title: String = "",
    val dateKey: String = "",
    val minutes: Long = 30L,
    val category: String = "Belajar",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PersonalWish(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Impian",
    val targetDate: String? = null,
    val achieved: Boolean = false,
    val reflections: List<String> = emptyList(),
    val posX: Double = 0.5,
    val posY: Double = 0.35,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class ChecklistEntry(
    val checked: Boolean,
    val text: String,
) {
    fun encode(): String = "${if (checked) "1" else "0"}|$text"

    companion object {
        fun decode(raw: String): ChecklistEntry {
            return when {
                raw.startsWith("1|") -> ChecklistEntry(true, raw.removePrefix("1|"))
                raw.startsWith("0|") -> ChecklistEntry(false, raw.removePrefix("0|"))
                else -> ChecklistEntry(false, raw)
            }
        }
    }
}

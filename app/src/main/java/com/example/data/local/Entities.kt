package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "conversations",
    indices = [Index(value = ["updatedAt"]), Index(value = ["pinned"])],
)
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val preview: String,
    val projectId: String? = null,
    val pinned: Boolean = false,
    val syncStatus: String = "LOCAL_ONLY",
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["conversationId"]), Index(value = ["createdAt"])],
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val reasoningMode: String = "BALANCED",
    val providerAdapterId: String? = null,
    val latencyMs: Long? = null,
    val isError: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "memories",
    indices = [Index(value = ["category"]), Index(value = ["updatedAt"])],
)
data class MemoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val category: String,
    val sourceConversationId: String? = null,
    val approvedForCloudSync: Boolean = false,
    val importance: Int = 3,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "projects",
    indices = [Index(value = ["updatedAt"])],
)
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val status: String = "ACTIVE",
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "visual_observations",
    indices = [Index(value = ["updatedAt"])],
)
data class VisualObservationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val observationNotes: String,
    val sourceLabel: String = "Manual Observation",
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "generated_media",
    indices = [Index(value = ["createdAt"]), Index(value = ["format"])],
)
data class GeneratedMediaEntity(
    @PrimaryKey val id: String,
    val title: String,
    val format: String,
    val filePath: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val durationMs: Long,
    val frameCount: Int,
    val fileSizeBytes: Long,
    val promptOrNotes: String,
    val createdAt: Long,
)

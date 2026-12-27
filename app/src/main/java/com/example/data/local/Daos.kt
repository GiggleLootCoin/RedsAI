package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY pinned DESC, updatedAt DESC")
    fun observeAllConversations(): Flow<List<ConversationEntity>>

    @Query(
        """
        SELECT DISTINCT c.* FROM conversations c
        LEFT JOIN messages m ON c.id = m.conversationId
        WHERE c.title LIKE '%' || :query || '%'
           OR c.preview LIKE '%' || :query || '%'
           OR m.content LIKE '%' || :query || '%'
        ORDER BY c.pinned DESC, c.updatedAt DESC
        """,
    )
    fun searchConversations(query: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations ORDER BY pinned DESC, updatedAt DESC")
    suspend fun getAllConversationsOnce(): List<ConversationEntity>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: String): ConversationEntity?

    @Upsert
    suspend fun upsertConversation(entity: ConversationEntity)

    @Query(
        """
        UPDATE conversations
        SET title = :title, preview = :preview, syncStatus = :syncStatus, updatedAt = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun updateConversationMetadata(
        id: String,
        title: String,
        preview: String,
        syncStatus: String,
        updatedAt: Long,
    )

    @Query("UPDATE conversations SET pinned = :pinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updatePinned(id: String, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateTitle(id: String, title: String, updatedAt: Long)

    @Query("UPDATE conversations SET syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateSyncStatus(id: String, syncStatus: String)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversationById(id: String)

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observeMessagesForConversation(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun getMessagesForConversationOnce(conversationId: String): List<MessageEntity>

    @Query("SELECT * FROM messages ORDER BY createdAt ASC")
    suspend fun getAllMessagesOnce(): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(entity: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(entities: List<MessageEntity>)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: String)

    @Query(
        """
        SELECT * FROM messages
        WHERE isError = 0
          AND content != ''
          AND (:excludeConversationId IS NULL OR conversationId != :excludeConversationId)
          AND content LIKE '%' || :keyword || '%'
        ORDER BY createdAt DESC
        LIMIT :limit
        """,
    )
    suspend fun searchPastMessagesByKeyword(
        keyword: String,
        excludeConversationId: String?,
        limit: Int = 12,
    ): List<MessageEntity>

    @Query(
        """
        SELECT * FROM messages
        WHERE isError = 0
          AND content != ''
          AND (:excludeConversationId IS NULL OR conversationId != :excludeConversationId)
        ORDER BY createdAt DESC
        LIMIT :limit
        """,
    )
    suspend fun getRecentCrossConversationMessages(
        excludeConversationId: String?,
        limit: Int = 24,
    ): List<MessageEntity>
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY importance DESC, updatedAt DESC")
    fun observeAllMemories(): Flow<List<MemoryEntity>>

    @Query(
        """
        SELECT * FROM memories
        WHERE title LIKE '%' || :query || '%'
           OR content LIKE '%' || :query || '%'
           OR category LIKE '%' || :query || '%'
        ORDER BY importance DESC, updatedAt DESC
        """,
    )
    fun searchMemories(query: String): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY importance DESC, updatedAt DESC")
    suspend fun getAllMemoriesOnce(): List<MemoryEntity>

    @Query("SELECT * FROM memories WHERE approvedForCloudSync = 1 ORDER BY updatedAt DESC")
    suspend fun getApprovedMemoriesOnce(): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(entity: MemoryEntity)

    @Query("UPDATE memories SET approvedForCloudSync = :approved, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSyncApproval(id: String, approved: Boolean, updatedAt: Long)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemoryById(id: String)

    @Query("SELECT * FROM memories WHERE LOWER(title) = LOWER(:title) LIMIT 1")
    suspend fun findMemoryByTitle(title: String): MemoryEntity?

    @Query("DELETE FROM memories")
    suspend fun deleteAllMemories()
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAllProjectsOnce(): List<ProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(entity: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)

    @Query("DELETE FROM projects")
    suspend fun deleteAllProjects()
}

@Dao
interface VisualObservationDao {
    @Query("SELECT * FROM visual_observations ORDER BY updatedAt DESC")
    fun observeAllVisualObservations(): Flow<List<VisualObservationEntity>>

    @Query("SELECT * FROM visual_observations ORDER BY updatedAt DESC")
    suspend fun getAllVisualObservationsOnce(): List<VisualObservationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVisualObservation(entity: VisualObservationEntity)

    @Query("DELETE FROM visual_observations WHERE id = :id")
    suspend fun deleteVisualObservationById(id: String)

    @Query("DELETE FROM visual_observations")
    suspend fun deleteAllVisualObservations()
}

@Dao
interface GeneratedMediaDao {
    @Query("SELECT * FROM generated_media ORDER BY createdAt DESC")
    fun observeAllGeneratedMedia(): Flow<List<GeneratedMediaEntity>>

    @Query("SELECT * FROM generated_media ORDER BY createdAt DESC")
    suspend fun getAllGeneratedMediaOnce(): List<GeneratedMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGeneratedMedia(entity: GeneratedMediaEntity)

    @Query("DELETE FROM generated_media WHERE id = :id")
    suspend fun deleteGeneratedMediaById(id: String)

    @Query("DELETE FROM generated_media")
    suspend fun deleteAllGeneratedMedia()
}

package com.example.data.local

import com.example.domain.model.Conversation
import com.example.domain.model.GeneratedMediaRecord
import com.example.domain.model.MediaOutputFormat
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemoryItem
import com.example.domain.model.Message
import com.example.domain.model.MessageRole
import com.example.domain.model.ProjectRecord
import com.example.domain.model.ReasoningMode
import com.example.domain.model.RecalledPastExchange
import com.example.domain.model.SyncItemStatus
import com.example.domain.model.VisualObservationRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class LocalMemoryRepository(
    private val conversationDao: ConversationDao,
    private val memoryDao: MemoryDao,
    private val projectDao: ProjectDao,
    private val visualObservationDao: VisualObservationDao,
    private val generatedMediaDao: GeneratedMediaDao? = null,
) {
    fun observeConversations(searchQuery: String = ""): Flow<List<Conversation>> {
        val source = if (searchQuery.isBlank()) {
            conversationDao.observeAllConversations()
        } else {
            conversationDao.searchConversations(searchQuery.trim())
        }
        return source.map { list -> list.map { it.toDomain() } }
    }

    fun observeMessages(conversationId: String): Flow<List<Message>> =
        conversationDao.observeMessagesForConversation(conversationId)
            .map { list -> list.map { it.toDomain() } }

    fun observeMemories(searchQuery: String = ""): Flow<List<MemoryItem>> {
        val source = if (searchQuery.isBlank()) {
            memoryDao.observeAllMemories()
        } else {
            memoryDao.searchMemories(searchQuery.trim())
        }
        return source.map { list -> list.map { it.toDomain() } }
    }

    fun observeProjects(): Flow<List<ProjectRecord>> =
        projectDao.observeAllProjects().map { list -> list.map { it.toDomain() } }

    fun observeVisualObservations(): Flow<List<VisualObservationRecord>> =
        visualObservationDao.observeAllVisualObservations().map { list -> list.map { it.toDomain() } }

    fun observeGeneratedMedia(): Flow<List<GeneratedMediaRecord>> =
        generatedMediaDao?.observeAllGeneratedMedia()?.map { list -> list.map { it.toDomain() } }
            ?: flowOf(emptyList())

    suspend fun getMessagesOnce(conversationId: String): List<Message> =
        conversationDao.getMessagesForConversationOnce(conversationId).map { it.toDomain() }

    suspend fun getAllConversationsOnce(): List<Conversation> =
        conversationDao.getAllConversationsOnce().map { it.toDomain() }

    suspend fun getAllMemoriesOnce(): List<MemoryItem> =
        memoryDao.getAllMemoriesOnce().map { it.toDomain() }

    suspend fun getApprovedMemoriesOnce(): List<MemoryItem> =
        memoryDao.getApprovedMemoriesOnce().map { it.toDomain() }

    suspend fun getAllProjectsOnce(): List<ProjectRecord> =
        projectDao.getAllProjectsOnce().map { it.toDomain() }

    suspend fun createConversation(
        title: String = "New Dialogue",
        projectId: String? = null,
    ): Conversation {
        val now = System.currentTimeMillis()
        val conversation = Conversation(
            id = UUID.randomUUID().toString(),
            title = title,
            preview = "Start a conversation with Red's AI",
            projectId = projectId,
            pinned = false,
            syncStatus = SyncItemStatus.LOCAL_ONLY,
            createdAt = now,
            updatedAt = now,
        )
        conversationDao.upsertConversation(conversation.toEntity())
        return conversation
    }

    suspend fun upsertConversation(conversation: Conversation) {
        conversationDao.upsertConversation(conversation.toEntity())
    }

    suspend fun saveMessageAndUpdateConversation(
        message: Message,
        derivedTitleIfDefault: String? = null,
    ) {
        val existing = conversationDao.getConversationById(message.conversationId)
        val now = message.updatedAt
        val cleanPreview = message.content.replace("\n", " ").trim().take(120)
        if (existing == null) {
            conversationDao.upsertConversation(
                ConversationEntity(
                    id = message.conversationId,
                    title = derivedTitleIfDefault ?: "New Dialogue",
                    preview = cleanPreview.ifBlank { "Dialogue in progress" },
                    projectId = null,
                    pinned = false,
                    syncStatus = SyncItemStatus.PENDING_SYNC.name,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        } else {
            val nextTitle = if (
                (existing.title == "New Dialogue" || existing.title.isBlank()) &&
                !derivedTitleIfDefault.isNullOrBlank()
            ) {
                derivedTitleIfDefault
            } else {
                existing.title
            }
            conversationDao.updateConversationMetadata(
                id = existing.id,
                title = nextTitle,
                preview = cleanPreview.ifBlank { existing.preview },
                syncStatus = SyncItemStatus.PENDING_SYNC.name,
                updatedAt = maxOf(existing.updatedAt, now),
            )
        }
        conversationDao.upsertMessage(message.toEntity())
    }

    suspend fun upsertMessages(messages: List<Message>) {
        conversationDao.upsertMessages(messages.map { it.toEntity() })
    }

    suspend fun togglePinConversation(conversationId: String, pinned: Boolean) {
        conversationDao.updatePinned(conversationId, pinned, System.currentTimeMillis())
    }

    suspend fun renameConversation(conversationId: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isNotEmpty()) {
            conversationDao.updateTitle(conversationId, trimmed, System.currentTimeMillis())
        }
    }

    suspend fun markConversationSyncStatus(conversationId: String, status: SyncItemStatus) {
        conversationDao.updateSyncStatus(conversationId, status.name)
    }

    suspend fun deleteConversation(conversationId: String) {
        conversationDao.deleteConversationById(conversationId)
    }

    suspend fun saveMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        sourceConversationId: String? = null,
        approvedForCloudSync: Boolean = false,
        importance: Int = 3,
        existingId: String? = null,
    ): MemoryItem {
        val now = System.currentTimeMillis()
        val item = MemoryItem(
            id = existingId ?: UUID.randomUUID().toString(),
            title = title.trim(),
            content = content.trim(),
            category = category,
            sourceConversationId = sourceConversationId,
            approvedForCloudSync = approvedForCloudSync,
            importance = importance.coerceIn(1, 5),
            createdAt = now,
            updatedAt = now,
        )
        memoryDao.upsertMemory(item.toEntity())
        return item
    }

    suspend fun upsertMemory(item: MemoryItem) {
        memoryDao.upsertMemory(item.toEntity())
    }

    suspend fun setMemoryCloudSyncApproval(memoryId: String, approved: Boolean) {
        memoryDao.updateSyncApproval(memoryId, approved, System.currentTimeMillis())
    }

    suspend fun deleteMemory(memoryId: String) {
        memoryDao.deleteMemoryById(memoryId)
    }

    /**
     * Automatically saves or updates a learned memory about the user without duplicating entries.
     */
    suspend fun saveOrUpdateLearnedMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        sourceConversationId: String? = null,
        importance: Int = 4,
    ): MemoryItem {
        val cleanTitle = title.trim().take(120)
        val cleanContent = content.trim().take(1800)
        val existing = memoryDao.findMemoryByTitle(cleanTitle)
        val now = System.currentTimeMillis()
        val item = if (existing != null) {
            val mergedContent = if (existing.content.contains(cleanContent, ignoreCase = true)) {
                existing.content
            } else if (cleanContent.contains(existing.content, ignoreCase = true)) {
                cleanContent
            } else {
                "${existing.content}\n• $cleanContent".take(1800)
            }
            MemoryItem(
                id = existing.id,
                title = existing.title,
                content = mergedContent,
                category = category,
                sourceConversationId = sourceConversationId ?: existing.sourceConversationId,
                approvedForCloudSync = existing.approvedForCloudSync,
                importance = maxOf(existing.importance, importance).coerceIn(1, 5),
                createdAt = existing.createdAt,
                updatedAt = now,
            )
        } else {
            MemoryItem(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                content = cleanContent,
                category = category,
                sourceConversationId = sourceConversationId,
                approvedForCloudSync = false,
                importance = importance.coerceIn(1, 5),
                createdAt = now,
                updatedAt = now,
            )
        }
        memoryDao.upsertMemory(item.toEntity())
        return item
    }

    /**
     * Searches ALL historical conversations regardless of age to surface relevant prior chats
     * alongside recent cross-session touchpoints so Red remembers the user continuously.
     */
    suspend fun recallCrossConversationContext(
        currentConversationId: String?,
        query: String,
        maxResults: Int = 14,
    ): List<RecalledPastExchange> {
        val convMap = conversationDao.getAllConversationsOnce().associateBy { it.id }
        if (convMap.isEmpty()) return emptyList()

        val stopWords = setOf(
            "the", "and", "that", "this", "with", "for", "from", "are", "was", "have",
            "you", "your", "what", "when", "where", "how", "about", "like", "just", "would",
            "could", "should", "there", "their", "remember", "chat", "talked", "before",
        )
        val keywords = query.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in stopWords }
            .distinct()
            .take(5)

        val matched = linkedMapOf<String, MessageEntity>()
        for (kw in keywords) {
            val hits = conversationDao.searchPastMessagesByKeyword(
                keyword = kw,
                excludeConversationId = currentConversationId,
                limit = 8,
            )
            for (hit in hits) {
                matched.putIfAbsent(hit.id, hit)
            }
        }

        // Always include recent cross-conversation messages so Red maintains immediate continuity
        val recentCross = conversationDao.getRecentCrossConversationMessages(
            excludeConversationId = currentConversationId,
            limit = 10,
        )
        for (msg in recentCross) {
            matched.putIfAbsent(msg.id, msg)
        }

        return matched.values
            .take(maxResults)
            .sortedBy { it.createdAt }
            .mapNotNull { entity ->
                val conv = convMap[entity.conversationId] ?: return@mapNotNull null
                val role = enumValues<MessageRole>().firstOrNull { it.name == entity.role } ?: MessageRole.ASSISTANT
                RecalledPastExchange(
                    conversationId = conv.id,
                    conversationTitle = conv.title,
                    role = role,
                    content = entity.content.take(420),
                    timestamp = entity.createdAt,
                )
            }
    }

    suspend fun saveProject(
        name: String,
        description: String,
        status: String = "ACTIVE",
        existingId: String? = null,
    ): ProjectRecord {
        val now = System.currentTimeMillis()
        val record = ProjectRecord(
            id = existingId ?: UUID.randomUUID().toString(),
            name = name.trim(),
            description = description.trim(),
            status = status,
            createdAt = now,
            updatedAt = now,
        )
        projectDao.upsertProject(record.toEntity())
        return record
    }

    suspend fun upsertProject(project: ProjectRecord) {
        projectDao.upsertProject(project.toEntity())
    }

    suspend fun deleteProject(projectId: String) {
        projectDao.deleteProjectById(projectId)
    }

    suspend fun saveVisualObservation(
        title: String,
        observationNotes: String,
        sourceLabel: String = "Manual Observation",
    ): VisualObservationRecord {
        val now = System.currentTimeMillis()
        val record = VisualObservationRecord(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            observationNotes = observationNotes.trim(),
            sourceLabel = sourceLabel.trim(),
            createdAt = now,
            updatedAt = now,
        )
        visualObservationDao.upsertVisualObservation(record.toEntity())
        return record
    }

    suspend fun deleteVisualObservation(id: String) {
        visualObservationDao.deleteVisualObservationById(id)
    }

    suspend fun saveGeneratedMedia(record: GeneratedMediaRecord) {
        generatedMediaDao?.upsertGeneratedMedia(record.toEntity())
    }

    suspend fun deleteGeneratedMedia(record: GeneratedMediaRecord) {
        generatedMediaDao?.deleteGeneratedMediaById(record.id)
        runCatching { File(record.filePath).delete() }
    }

    suspend fun deleteAllLocalData() {
        conversationDao.deleteAllConversations()
        memoryDao.deleteAllMemories()
        projectDao.deleteAllProjects()
        visualObservationDao.deleteAllVisualObservations()
        generatedMediaDao?.getAllGeneratedMediaOnce()?.forEach { entity ->
            runCatching { File(entity.filePath).delete() }
        }
        generatedMediaDao?.deleteAllGeneratedMedia()
    }

    suspend fun exportAllAsJson(): String {
        val conversations = conversationDao.getAllConversationsOnce()
        val messages = conversationDao.getAllMessagesOnce()
        val memories = memoryDao.getAllMemoriesOnce()
        val projects = projectDao.getAllProjectsOnce()
        val observations = visualObservationDao.getAllVisualObservationsOnce()

        val root = JSONObject().apply {
            put("app", "Red's AI")
            put("schemaVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            put(
                "conversations",
                JSONArray().apply {
                    conversations.forEach { c ->
                        put(
                            JSONObject().apply {
                                put("id", c.id)
                                put("title", c.title)
                                put("preview", c.preview)
                                put("projectId", c.projectId)
                                put("pinned", c.pinned)
                                put("syncStatus", c.syncStatus)
                                put("createdAt", c.createdAt)
                                put("updatedAt", c.updatedAt)
                            },
                        )
                    }
                },
            )
            put(
                "messages",
                JSONArray().apply {
                    messages.forEach { m ->
                        put(
                            JSONObject().apply {
                                put("id", m.id)
                                put("conversationId", m.conversationId)
                                put("role", m.role)
                                put("content", m.content)
                                put("reasoningMode", m.reasoningMode)
                                put("providerAdapterId", m.providerAdapterId)
                                put("latencyMs", m.latencyMs)
                                put("isError", m.isError)
                                put("createdAt", m.createdAt)
                                put("updatedAt", m.updatedAt)
                            },
                        )
                    }
                },
            )
            put(
                "memories",
                JSONArray().apply {
                    memories.forEach { mem ->
                        put(
                            JSONObject().apply {
                                put("id", mem.id)
                                put("title", mem.title)
                                put("content", mem.content)
                                put("category", mem.category)
                                put("approvedForCloudSync", mem.approvedForCloudSync)
                                put("importance", mem.importance)
                                put("createdAt", mem.createdAt)
                                put("updatedAt", mem.updatedAt)
                            },
                        )
                    }
                },
            )
            put(
                "projects",
                JSONArray().apply {
                    projects.forEach { p ->
                        put(
                            JSONObject().apply {
                                put("id", p.id)
                                put("name", p.name)
                                put("description", p.description)
                                put("status", p.status)
                                put("createdAt", p.createdAt)
                                put("updatedAt", p.updatedAt)
                            },
                        )
                    }
                },
            )
            put(
                "visualObservations",
                JSONArray().apply {
                    observations.forEach { o ->
                        put(
                            JSONObject().apply {
                                put("id", o.id)
                                put("title", o.title)
                                put("observationNotes", o.observationNotes)
                                put("sourceLabel", o.sourceLabel)
                                put("createdAt", o.createdAt)
                                put("updatedAt", o.updatedAt)
                            },
                        )
                    }
                },
            )
        }
        return root.toString(2)
    }
}

private fun ConversationEntity.toDomain() = Conversation(
    id = id,
    title = title,
    preview = preview,
    projectId = projectId,
    pinned = pinned,
    syncStatus = enumValues<SyncItemStatus>().firstOrNull { it.name == syncStatus }
        ?: SyncItemStatus.LOCAL_ONLY,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun Conversation.toEntity() = ConversationEntity(
    id = id,
    title = title,
    preview = preview,
    projectId = projectId,
    pinned = pinned,
    syncStatus = syncStatus.name,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun MessageEntity.toDomain() = Message(
    id = id,
    conversationId = conversationId,
    role = enumValues<MessageRole>().firstOrNull { it.name == role } ?: MessageRole.ASSISTANT,
    content = content,
    reasoningMode = enumValues<ReasoningMode>().firstOrNull { it.name == reasoningMode }
        ?: ReasoningMode.BALANCED,
    providerAdapterId = providerAdapterId,
    latencyMs = latencyMs,
    isError = isError,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun Message.toEntity() = MessageEntity(
    id = id,
    conversationId = conversationId,
    role = role.name,
    content = content,
    reasoningMode = reasoningMode.name,
    providerAdapterId = providerAdapterId,
    latencyMs = latencyMs,
    isError = isError,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun MemoryEntity.toDomain() = MemoryItem(
    id = id,
    title = title,
    content = content,
    category = enumValues<MemoryCategory>().firstOrNull { it.name == category }
        ?: MemoryCategory.FACT,
    sourceConversationId = sourceConversationId,
    approvedForCloudSync = approvedForCloudSync,
    importance = importance,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun MemoryItem.toEntity() = MemoryEntity(
    id = id,
    title = title,
    content = content,
    category = category.name,
    sourceConversationId = sourceConversationId,
    approvedForCloudSync = approvedForCloudSync,
    importance = importance,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun ProjectEntity.toDomain() = ProjectRecord(
    id = id,
    name = name,
    description = description,
    status = status,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun ProjectRecord.toEntity() = ProjectEntity(
    id = id,
    name = name,
    description = description,
    status = status,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun VisualObservationEntity.toDomain() = VisualObservationRecord(
    id = id,
    title = title,
    observationNotes = observationNotes,
    sourceLabel = sourceLabel,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun VisualObservationRecord.toEntity() = VisualObservationEntity(
    id = id,
    title = title,
    observationNotes = observationNotes,
    sourceLabel = sourceLabel,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun GeneratedMediaEntity.toDomain() = GeneratedMediaRecord(
    id = id,
    title = title,
    format = enumValues<MediaOutputFormat>().firstOrNull { it.name == format } ?: MediaOutputFormat.GIF,
    filePath = filePath,
    width = width,
    height = height,
    fps = fps,
    durationMs = durationMs,
    frameCount = frameCount,
    fileSizeBytes = fileSizeBytes,
    promptOrNotes = promptOrNotes,
    createdAt = createdAt,
)

private fun GeneratedMediaRecord.toEntity() = GeneratedMediaEntity(
    id = id,
    title = title,
    format = format.name,
    filePath = filePath,
    width = width,
    height = height,
    fps = fps,
    durationMs = durationMs,
    frameCount = frameCount,
    fileSizeBytes = fileSizeBytes,
    promptOrNotes = promptOrNotes,
    createdAt = createdAt,
)

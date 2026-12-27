package com.example.data.sync

import android.content.Context
import com.example.R
import com.example.core.security.OperationType
import com.example.core.security.handleFirestoreError
import com.example.data.local.LocalMemoryRepository
import com.example.domain.model.Conversation
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemoryItem
import com.example.domain.model.Message
import com.example.domain.model.MessageRole
import com.example.domain.model.ProjectRecord
import com.example.domain.model.ReasoningMode
import com.example.domain.model.SyncItemStatus
import com.example.domain.model.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class CloudSyncOutcome(
    val uploadedCount: Int,
    val downloadedCount: Int,
    val conflictsResolved: Int,
    val syncedAt: Long,
)

interface CloudSyncAdapter {
    suspend fun synchronize(
        localRepository: LocalMemoryRepository,
        preferences: UserPreferences,
    ): Result<CloudSyncOutcome>

    suspend fun deleteCloudData(): Result<Int>
}

class FirestoreCloudSyncAdapter(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : CloudSyncAdapter {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In is required before cloud synchronization.")
    }

    override suspend fun synchronize(
        localRepository: LocalMemoryRepository,
        preferences: UserPreferences,
    ): Result<CloudSyncOutcome> {
        if (!preferences.cloudSyncEnabled) {
            return Result.failure(IllegalStateException("Cloud synchronization is disabled in Settings."))
        }
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        var uploaded = 0
        var downloaded = 0
        var conflicts = 0

        return try {
            if (preferences.syncConversations) {
                val (up, down, conf) = syncConversationsAndMessages(uid, localRepository)
                uploaded += up
                downloaded += down
                conflicts += conf
            }
            if (preferences.syncProjects) {
                val (up, down, conf) = syncProjects(uid, localRepository)
                uploaded += up
                downloaded += down
                conflicts += conf
            }
            val (upMem, downMem, confMem) = syncMemories(
                uid = uid,
                localRepository = localRepository,
                approvedOnly = preferences.syncApprovedMemoriesOnly,
            )
            uploaded += upMem
            downloaded += downMem
            conflicts += confMem

            Result.success(
                CloudSyncOutcome(
                    uploadedCount = uploaded,
                    downloadedCount = downloaded,
                    conflictsResolved = conflicts,
                    syncedAt = System.currentTimeMillis(),
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    private suspend fun syncConversationsAndMessages(
        uid: String,
        localRepository: LocalMemoryRepository,
    ): Triple<Int, Int, Int> {
        var uploaded = 0
        var downloaded = 0
        var conflicts = 0

        val convCollectionPath = "users/$uid/conversations"
        val remoteSnapshots = try {
            db.collection("users").document(uid).collection("conversations").get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, convCollectionPath)
            throw e
        }

        val remoteMap = remoteSnapshots.documents.associateBy { it.id }
        val localConversations = localRepository.getAllConversationsOnce()
        val localMap = localConversations.associateBy { it.id }

        // Push newer local conversations to cloud
        for (local in localConversations) {
            val remoteDoc = remoteMap[local.id]
            val remoteUpdated = (remoteDoc?.get("clientUpdatedAt") as? Number)?.toLong() ?: -1L
            val docRef = db.collection("users").document(uid)
                .collection("conversations").document(local.id)

            if (remoteDoc == null) {
                val payload = buildMap<String, Any?> {
                    put("userId", uid)
                    put("title", local.title.ifBlank { "New Dialogue" }.take(200))
                    put("preview", local.preview.take(300))
                    put("projectId", local.projectId)
                    put("pinned", local.pinned)
                    put("clientUpdatedAt", local.updatedAt)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                docRef.set(payload).await()
                localRepository.markConversationSyncStatus(local.id, SyncItemStatus.SYNCED)
                uploaded++
                uploaded += pushMessagesForConversation(uid, local.id, localRepository)
            } else if (local.updatedAt > remoteUpdated) {
                if (remoteUpdated > 0L) conflicts++
                val updates = buildMap<String, Any?> {
                    put("title", local.title.ifBlank { "New Dialogue" }.take(200))
                    put("preview", local.preview.take(300))
                    put("projectId", local.projectId)
                    put("pinned", local.pinned)
                    put("clientUpdatedAt", local.updatedAt)
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                docRef.update(updates).await()
                localRepository.markConversationSyncStatus(local.id, SyncItemStatus.SYNCED)
                uploaded++
                uploaded += pushMessagesForConversation(uid, local.id, localRepository)
            } else {
                localRepository.markConversationSyncStatus(local.id, SyncItemStatus.SYNCED)
            }
        }

        // Pull newer or missing remote conversations to local Room
        for (remoteDoc in remoteSnapshots.documents) {
            val data = remoteDoc.data ?: continue
            val remoteUpdated = (data["clientUpdatedAt"] as? Number)?.toLong() ?: 0L
            val local = localMap[remoteDoc.id]
            if (local == null || remoteUpdated > local.updatedAt) {
                if (local != null) conflicts++
                val conv = Conversation(
                    id = remoteDoc.id,
                    title = (data["title"] as? String).orEmpty().ifBlank { "Synced Dialogue" },
                    preview = (data["preview"] as? String).orEmpty(),
                    projectId = data["projectId"] as? String,
                    pinned = (data["pinned"] as? Boolean) ?: false,
                    syncStatus = SyncItemStatus.SYNCED,
                    createdAt = local?.createdAt ?: remoteUpdated,
                    updatedAt = remoteUpdated,
                )
                localRepository.upsertConversation(conv)
                downloaded++
            }
            downloaded += pullMessagesForConversation(uid, remoteDoc.id, localRepository)
        }

        return Triple(uploaded, downloaded, conflicts)
    }

    private suspend fun pushMessagesForConversation(
        uid: String,
        conversationId: String,
        localRepository: LocalMemoryRepository,
    ): Int {
        val localMessages = localRepository.getMessagesOnce(conversationId)
            .filter { !it.isError && it.content.isNotBlank() }
        if (localMessages.isEmpty()) return 0

        val remoteMsgs = db.collection("users").document(uid)
            .collection("conversations").document(conversationId)
            .collection("messages").get().await()
        val remoteIds = remoteMsgs.documents.map { it.id }.toSet()

        var count = 0
        for (msg in localMessages) {
            if (msg.id !in remoteIds) {
                val payload = mapOf(
                    "userId" to uid,
                    "conversationId" to conversationId,
                    "role" to msg.role.name,
                    "content" to msg.content.take(60000),
                    "reasoningMode" to msg.reasoningMode.name,
                    "clientUpdatedAt" to msg.updatedAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                db.collection("users").document(uid)
                    .collection("conversations").document(conversationId)
                    .collection("messages").document(msg.id)
                    .set(payload).await()
                count++
            }
        }
        return count
    }

    private suspend fun pullMessagesForConversation(
        uid: String,
        conversationId: String,
        localRepository: LocalMemoryRepository,
    ): Int {
        val remoteMsgs = db.collection("users").document(uid)
            .collection("conversations").document(conversationId)
            .collection("messages").get().await()
        val localIds = localRepository.getMessagesOnce(conversationId).map { it.id }.toSet()

        val toInsert = mutableListOf<Message>()
        for (doc in remoteMsgs.documents) {
            if (doc.id in localIds) continue
            val data = doc.data ?: continue
            val ts = (data["clientUpdatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            val role = enumValues<MessageRole>().firstOrNull {
                it.name == (data["role"] as? String)
            } ?: MessageRole.ASSISTANT
            val mode = enumValues<ReasoningMode>().firstOrNull {
                it.name == (data["reasoningMode"] as? String)
            } ?: ReasoningMode.BALANCED
            toInsert.add(
                Message(
                    id = doc.id,
                    conversationId = conversationId,
                    role = role,
                    content = (data["content"] as? String).orEmpty(),
                    reasoningMode = mode,
                    createdAt = ts,
                    updatedAt = ts,
                ),
            )
        }
        if (toInsert.isNotEmpty()) {
            localRepository.upsertMessages(toInsert)
        }
        return toInsert.size
    }

    private suspend fun syncMemories(
        uid: String,
        localRepository: LocalMemoryRepository,
        approvedOnly: Boolean,
    ): Triple<Int, Int, Int> {
        var uploaded = 0
        var downloaded = 0
        var conflicts = 0

        val remoteSnaps = db.collection("users").document(uid).collection("memories").get().await()
        val remoteMap = remoteSnaps.documents.associateBy { it.id }

        val localMemories = if (approvedOnly) {
            localRepository.getApprovedMemoriesOnce()
        } else {
            localRepository.getAllMemoriesOnce()
        }
        val localMap = localRepository.getAllMemoriesOnce().associateBy { it.id }

        for (mem in localMemories) {
            val remoteDoc = remoteMap[mem.id]
            val remoteUpdated = (remoteDoc?.get("clientUpdatedAt") as? Number)?.toLong() ?: -1L
            val docRef = db.collection("users").document(uid).collection("memories").document(mem.id)

            if (remoteDoc == null) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to mem.title.take(160),
                    "content" to mem.content.take(8000),
                    "category" to mem.category.name,
                    "importance" to mem.importance.coerceIn(1, 5),
                    "clientUpdatedAt" to mem.updatedAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
                uploaded++
            } else if (mem.updatedAt > remoteUpdated) {
                if (remoteUpdated > 0L) conflicts++
                docRef.update(
                    mapOf(
                        "title" to mem.title.take(160),
                        "content" to mem.content.take(8000),
                        "category" to mem.category.name,
                        "importance" to mem.importance.coerceIn(1, 5),
                        "clientUpdatedAt" to mem.updatedAt,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
                uploaded++
            }
        }

        for (doc in remoteSnaps.documents) {
            val data = doc.data ?: continue
            val remoteUpdated = (data["clientUpdatedAt"] as? Number)?.toLong() ?: 0L
            val local = localMap[doc.id]
            if (local == null || remoteUpdated > local.updatedAt) {
                if (local != null) conflicts++
                val category = enumValues<MemoryCategory>().firstOrNull {
                    it.name == (data["category"] as? String)
                } ?: MemoryCategory.FACT
                val importance = ((data["importance"] as? Number)?.toInt() ?: 3).coerceIn(1, 5)
                localRepository.upsertMemory(
                    MemoryItem(
                        id = doc.id,
                        title = (data["title"] as? String).orEmpty().ifBlank { "Synced Memory" },
                        content = (data["content"] as? String).orEmpty(),
                        category = category,
                        approvedForCloudSync = true,
                        importance = importance,
                        createdAt = local?.createdAt ?: remoteUpdated,
                        updatedAt = remoteUpdated,
                    ),
                )
                downloaded++
            }
        }

        return Triple(uploaded, downloaded, conflicts)
    }

    private suspend fun syncProjects(
        uid: String,
        localRepository: LocalMemoryRepository,
    ): Triple<Int, Int, Int> {
        var uploaded = 0
        var downloaded = 0
        var conflicts = 0

        val remoteSnaps = db.collection("users").document(uid).collection("projects").get().await()
        val remoteMap = remoteSnaps.documents.associateBy { it.id }
        val localProjects = localRepository.getAllProjectsOnce()
        val localMap = localProjects.associateBy { it.id }

        for (proj in localProjects) {
            val remoteDoc = remoteMap[proj.id]
            val remoteUpdated = (remoteDoc?.get("clientUpdatedAt") as? Number)?.toLong() ?: -1L
            val docRef = db.collection("users").document(uid).collection("projects").document(proj.id)
            val status = if (proj.status in listOf("ACTIVE", "PAUSED", "ARCHIVED")) proj.status else "ACTIVE"

            if (remoteDoc == null) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to proj.name.take(160),
                        "description" to proj.description.take(4000),
                        "status" to status,
                        "clientUpdatedAt" to proj.updatedAt,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
                uploaded++
            } else if (proj.updatedAt > remoteUpdated) {
                if (remoteUpdated > 0L) conflicts++
                docRef.update(
                    mapOf(
                        "name" to proj.name.take(160),
                        "description" to proj.description.take(4000),
                        "status" to status,
                        "clientUpdatedAt" to proj.updatedAt,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
                uploaded++
            }
        }

        for (doc in remoteSnaps.documents) {
            val data = doc.data ?: continue
            val remoteUpdated = (data["clientUpdatedAt"] as? Number)?.toLong() ?: 0L
            val local = localMap[doc.id]
            if (local == null || remoteUpdated > local.updatedAt) {
                if (local != null) conflicts++
                localRepository.upsertProject(
                    ProjectRecord(
                        id = doc.id,
                        name = (data["name"] as? String).orEmpty().ifBlank { "Synced Project" },
                        description = (data["description"] as? String).orEmpty(),
                        status = (data["status"] as? String).orEmpty().ifBlank { "ACTIVE" },
                        createdAt = local?.createdAt ?: remoteUpdated,
                        updatedAt = remoteUpdated,
                    ),
                )
                downloaded++
            }
        }

        return Triple(uploaded, downloaded, conflicts)
    }

    override suspend fun deleteCloudData(): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        return try {
            var deleted = 0
            val convs = db.collection("users").document(uid).collection("conversations").get().await()
            for (conv in convs.documents) {
                val msgs = conv.reference.collection("messages").get().await()
                for (msg in msgs.documents) {
                    msg.reference.delete().await()
                    deleted++
                }
                conv.reference.delete().await()
                deleted++
            }
            val memories = db.collection("users").document(uid).collection("memories").get().await()
            for (mem in memories.documents) {
                mem.reference.delete().await()
                deleted++
            }
            val projects = db.collection("users").document(uid).collection("projects").get().await()
            for (proj in projects.documents) {
                proj.reference.delete().await()
                deleted++
            }
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}

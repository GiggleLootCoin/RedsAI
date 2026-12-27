package com.example.domain.model

enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM,
}

enum class ReasoningMode(val label: String, val subtitle: String) {
    BALANCED("Balanced", "Clear reasoning & natural dialogue"),
    DEEP_REASONING("Deep Reasoning", "Structured critical analysis & edge cases"),
    CONCISE("Concise", "Direct, high-signal answers"),
}

enum class ResponseTone(val label: String, val description: String) {
    DIRECT_THOUGHTFUL("Thoughtful & Direct", "Nuanced, honest, intellectually independent"),
    ANALYTICAL("Analytical", "Rigorous breakdown of assumptions & trade-offs"),
    CREATIVE_EXPLORER("Creative Explorer", "Lateral synthesis, analogies & original angles"),
}

enum class MemoryCategory(val label: String) {
    PREFERENCE("Preference"),
    FACT("Fact"),
    PROJECT_NOTE("Project"),
    VISUAL_OBSERVATION("Visual Observation"),
    PRINCIPLE("Principle"),
}

enum class SyncItemStatus {
    LOCAL_ONLY,
    PENDING_SYNC,
    SYNCED,
    SYNC_ERROR,
}

enum class ProviderSelectionMode(val label: String, val description: String) {
    AUTO_WITH_FALLBACK("Auto (Primary + Fallback)", "Uses primary engine with automatic transient failover"),
    PRIMARY_ONLY("Primary Engine Only", "Highest reasoning depth without automatic downgrade"),
    FAST_ONLY("Fast Engine Only", "Low-latency lightweight responses"),
}

enum class ProviderCapability(val label: String) {
    CONVERSATIONAL_INTELLIGENCE("Conversational Intelligence"),
    ADVANCED_REASONING("Advanced Reasoning"),
    MEMORY("Local & Cloud Memory"),
    AUTHENTICATION("Identity & Auth"),
    LIVE_AUDIO("Live Voice Chat"),
    SPEECH_SYNTHESIS("Natural Speech Synthesis"),
    VISION("Visual Understanding (Phase 2)"),
    INTERNET_RESEARCH("Internet Research (Phase 2)"),
    IMAGE_GENERATION("Image Generation (Phase 2)"),
    GIF_GENERATION("GIF Generator (Unrestricted)"),
    VIDEO_GENERATION("MP4 Video Generator (Unrestricted)"),
}

enum class ProviderHealth(val label: String) {
    READY("Ready"),
    DEGRADED("Fallback Active"),
    OFFLINE("Offline"),
    ERROR("Attention Needed"),
    PLANNED("Prepared (Phase 2)"),
}

data class Conversation(
    val id: String,
    val title: String,
    val preview: String,
    val projectId: String? = null,
    val pinned: Boolean = false,
    val syncStatus: SyncItemStatus = SyncItemStatus.LOCAL_ONLY,
    val createdAt: Long,
    val updatedAt: Long,
)

data class Message(
    val id: String,
    val conversationId: String,
    val role: MessageRole,
    val content: String,
    val reasoningMode: ReasoningMode = ReasoningMode.BALANCED,
    val providerAdapterId: String? = null,
    val latencyMs: Long? = null,
    val isError: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)

data class MemoryItem(
    val id: String,
    val title: String,
    val content: String,
    val category: MemoryCategory,
    val sourceConversationId: String? = null,
    val approvedForCloudSync: Boolean = false,
    val importance: Int = 3,
    val createdAt: Long,
    val updatedAt: Long,
)

data class ProjectRecord(
    val id: String,
    val name: String,
    val description: String,
    val status: String = "ACTIVE",
    val createdAt: Long,
    val updatedAt: Long,
)

data class VisualObservationRecord(
    val id: String,
    val title: String,
    val observationNotes: String,
    val sourceLabel: String = "Manual Observation",
    val createdAt: Long,
    val updatedAt: Long,
)

enum class LiveVoicePersona(
    val voiceId: String,
    val label: String,
    val description: String,
    val ttsPitch: Float,
    val ttsRate: Float,
) {
    AOEDE("Aoede", "Aoede · Warm", "Natural, expressive, warm companion voice", 1.02f, 1.00f),
    PUCK("Puck", "Puck · Lively", "Energetic, quick-witted, conversational cadence", 1.06f, 1.05f),
    KORE("Kore", "Kore · Calm", "Grounded, steady, deeply attentive cadence", 0.96f, 0.96f),
    CHARON("Charon", "Charon · Deep", "Rich, calm baritone studio voice", 0.88f, 0.95f),
}

data class RecalledPastExchange(
    val conversationId: String,
    val conversationTitle: String,
    val role: MessageRole,
    val content: String,
    val timestamp: Long,
)

data class UserPreferences(
    val reasoningMode: ReasoningMode = ReasoningMode.BALANCED,
    val responseTone: ResponseTone = ResponseTone.DIRECT_THOUGHTFUL,
    val allowRespectfulDisagreement: Boolean = true,
    val highlightUncertainty: Boolean = true,
    val includeMemoryContext: Boolean = true,
    val providerSelectionMode: ProviderSelectionMode = ProviderSelectionMode.AUTO_WITH_FALLBACK,
    val cloudSyncEnabled: Boolean = false,
    val syncConversations: Boolean = true,
    val syncApprovedMemoriesOnly: Boolean = true,
    val syncProjects: Boolean = true,
    val lastSyncTimestamp: Long = 0L,
    val soundEffectsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val liveVoicePersona: LiveVoicePersona = LiveVoicePersona.AOEDE,
    val autoSpeakResponses: Boolean = false,
)

data class ProviderStatus(
    val capability: ProviderCapability,
    val adapterName: String,
    val health: ProviderHealth,
    val activeTierLabel: String,
    val lastLatencyMs: Long? = null,
    val lastCheckedAt: Long = 0L,
    val statusDetail: String = "",
)

data class DeviceCapability(
    val id: String,
    val name: String,
    val hardwareAvailable: Boolean,
    val permissionOrReady: Boolean,
    val detail: String,
)

data class SyncSummary(
    val isSignedIn: Boolean = false,
    val accountEmail: String? = null,
    val accountDisplayName: String? = null,
    val syncEnabled: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncAt: Long = 0L,
    val pendingCount: Int = 0,
    val statusMessage: String = "Local-first storage active",
    val lastError: String? = null,
)

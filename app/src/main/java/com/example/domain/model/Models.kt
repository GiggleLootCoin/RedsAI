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
    VISION("Photo & Vision Analysis"),
    INTERNET_RESEARCH("Live Web Search"),
    IMAGE_GENERATION("AI Image Studio"),
    GIF_GENERATION("GIF Generator (Unrestricted)"),
    VIDEO_GENERATION("MP4 Video Generator (Unrestricted)"),
}

enum class ProviderHealth(val label: String) {
    READY("Ready"),
    DEGRADED("Fallback Active"),
    OFFLINE("Offline"),
    ERROR("Attention Needed"),
    PLANNED("Standby"),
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
    val styleDirective: String,
    val ttsPitch: Float,
    val ttsRate: Float,
    val preferFemale: Boolean,
) {
    AOEDE(
        voiceId = "Aoede",
        label = "Aoede · Warm",
        description = "Warm, breezy, effortlessly natural companion voice",
        styleDirective = "warm, natural, expressive conversational companion with relaxed human phrasing",
        ttsPitch = 1.02f,
        ttsRate = 0.99f,
        preferFemale = true,
    ),
    SULAFAT(
        voiceId = "Sulafat",
        label = "Sulafat · Silky",
        description = "Rich, comforting, lifelike storyteller voice",
        styleDirective = "warm, empathetic, silky-smooth natural human tone with gentle cadence",
        ttsPitch = 0.99f,
        ttsRate = 0.96f,
        preferFemale = true,
    ),
    VINDEMIATRIX(
        voiceId = "Vindemiatrix",
        label = "Vindemiatrix · Gentle",
        description = "Soft, calm, deeply human reassuring tone",
        styleDirective = "gentle, calm, reassuring conversational tone spoken softly and clearly",
        ttsPitch = 1.00f,
        ttsRate = 0.95f,
        preferFemale = true,
    ),
    DESPINA(
        voiceId = "Despina",
        label = "Despina · Smooth",
        description = "Polished, velvety studio-host voice",
        styleDirective = "smooth, articulate, relaxed studio-host delivery with natural pauses",
        ttsPitch = 0.98f,
        ttsRate = 0.98f,
        preferFemale = true,
    ),
    KORE(
        voiceId = "Kore",
        label = "Kore · Calm",
        description = "Grounded, steady, deeply attentive cadence",
        styleDirective = "calm, grounded, composed and thoughtful natural speaking voice",
        ttsPitch = 0.96f,
        ttsRate = 0.96f,
        preferFemale = true,
    ),
    ZEPHYR(
        voiceId = "Zephyr",
        label = "Zephyr · Bright",
        description = "Crisp, sunlit, engaging conversational energy",
        styleDirective = "bright, friendly, articulate and genuinely warm conversational voice",
        ttsPitch = 1.04f,
        ttsRate = 1.01f,
        preferFemale = true,
    ),
    ACHIRD(
        voiceId = "Achird",
        label = "Achird · Friendly",
        description = "Approachable, relaxed everyday male voice",
        styleDirective = "friendly, relaxed, warm everyday conversational male voice",
        ttsPitch = 0.92f,
        ttsRate = 0.99f,
        preferFemale = false,
    ),
    ALGIEBA(
        voiceId = "Algieba",
        label = "Algieba · Velvet",
        description = "Smooth, effortless late-night studio male voice",
        styleDirective = "smooth, composed, warm baritone studio delivery with natural breath",
        ttsPitch = 0.89f,
        ttsRate = 0.96f,
        preferFemale = false,
    ),
    PUCK(
        voiceId = "Puck",
        label = "Puck · Lively",
        description = "Energetic, quick-witted, conversational cadence",
        styleDirective = "upbeat, lively, warm and witty conversational cadence",
        ttsPitch = 1.01f,
        ttsRate = 1.02f,
        preferFemale = false,
    ),
    CHARON(
        voiceId = "Charon",
        label = "Charon · Deep",
        description = "Rich, calm baritone studio voice",
        styleDirective = "deep, calm, warm resonant baritone with clear unhurried pacing",
        ttsPitch = 0.86f,
        ttsRate = 0.95f,
        preferFemale = false,
    ),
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
    val customVoiceId: String = "",
    val autoSpeakResponses: Boolean = false,
) {
    val effectiveVoiceId: String
        get() = customVoiceId.trim().ifBlank { liveVoicePersona.voiceId }
}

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

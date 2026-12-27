package com.example.domain.ai

import com.example.domain.model.MemoryCategory

enum class EdgeFunctionKind(
    val title: String,
    val subtitle: String,
    val worksOffline: Boolean = true,
) {
    CRITIQUE_LOGIC(
        title = "Critique & Blind Spots",
        subtitle = "Challenge assumptions & expose weak links",
    ),
    EXECUTIVE_BRIEF(
        title = "Executive Brief",
        subtitle = "Distill text into 3 crisp, high-signal bullets",
    ),
    DISTILL_MEMORY(
        title = "Distill to Memory",
        subtitle = "Extract structured insight for your local Vault",
    ),
    TEXT_METRICS(
        title = "Edge Text Telemetry",
        subtitle = "Instant local readability, keywords & density",
    ),
}

data class EdgeFunctionResult(
    val kind: EdgeFunctionKind,
    val title: String,
    val outputText: String,
    val latencyMs: Long,
    val usedCloudEdge: Boolean,
    val suggestedMemoryTitle: String? = null,
    val suggestedMemoryCategory: MemoryCategory? = null,
    val suggestedMemoryContent: String? = null,
)

interface EdgeFunctionExecutor {
    suspend fun execute(kind: EdgeFunctionKind, inputText: String): EdgeFunctionResult
}

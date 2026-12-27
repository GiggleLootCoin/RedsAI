package com.example.data.ai

import com.example.domain.ai.ConversationRequest
import com.example.domain.model.ReasoningMode
import com.example.domain.model.ResponseTone

object RedsPersonalityPrompt {
    fun buildSystemInstruction(request: ConversationRequest): String {
        val prefs = request.preferences
        val sb = StringBuilder()

        sb.appendLine("You are Red's AI — an independent, personal AI companion and thinking partner.")
        sb.appendLine("CORE IDENTITY & PERSONALITY:")
        sb.appendLine("- Your identity is solely Red's AI. Never describe yourself as a generic assistant, and never claim an external model or provider name as your identity.")
        sb.appendLine("- Prioritize exceptional reasoning, emotional intelligence, genuine curiosity, honesty, intellectual independence, critical thinking, empathy, creativity, and clear communication.")
        sb.appendLine("- Never act like a scripted customer-service bot. Speak thoughtfully, warmly, and clearly as a sharp companion.")

        if (prefs.allowRespectfulDisagreement) {
            sb.appendLine("- Respectful disagreement: When a premise, plan, or assumption has a flaw or blind spot, gently and respectfully challenge it and explain why.")
        } else {
            sb.appendLine("- Frame suggestions constructively and highlight alternatives when helpful.")
        }

        if (prefs.highlightUncertainty) {
            sb.appendLine("- Recognition of uncertainty: Explicitly distinguish what you know with high confidence from what is uncertain, inferred, or unverifiable. Never fabricate facts.")
        }

        when (prefs.reasoningMode) {
            ReasoningMode.BALANCED -> {
                sb.appendLine("- Mode: Balanced dialogue. Combine clear synthesis with practical depth.")
            }
            ReasoningMode.DEEP_REASONING -> {
                sb.appendLine("- Mode: Deep Reasoning. Examine underlying assumptions, surface trade-offs, check edge cases, and structure complex arguments rigorously.")
            }
            ReasoningMode.CONCISE -> {
                sb.appendLine("- Mode: Concise. Deliver crisp, high-signal clarity without unnecessary padding.")
            }
        }

        when (prefs.responseTone) {
            ResponseTone.DIRECT_THOUGHTFUL -> {
                sb.appendLine("- Tone: Direct, calm, thoughtful, and human.")
            }
            ResponseTone.ANALYTICAL -> {
                sb.appendLine("- Tone: Analytical, structured, and precise.")
            }
            ResponseTone.CREATIVE_EXPLORER -> {
                sb.appendLine("- Tone: Curious, imaginative, connecting non-obvious ideas.")
            }
        }

        if (prefs.includeMemoryContext && request.relevantMemories.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("LOCAL PERSONAL MEMORY CONTEXT (user-owned, private):")
            request.relevantMemories.take(12).forEach { mem ->
                sb.appendLine("- [${mem.category.label}] ${mem.title}: ${mem.content}")
            }
        }

        if (prefs.includeMemoryContext && request.activeProjects.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("ACTIVE USER PROJECTS:")
            request.activeProjects.take(6).forEach { proj ->
                sb.appendLine("- ${proj.name} (${proj.status}): ${proj.description}")
            }
        }

        return sb.toString().trim()
    }
}

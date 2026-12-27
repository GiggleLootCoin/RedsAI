package com.example.data.ai

import android.util.Log
import com.example.core.network.ConnectivityMonitor
import com.example.domain.ai.EdgeFunctionExecutor
import com.example.domain.ai.EdgeFunctionKind
import com.example.domain.ai.EdgeFunctionResult
import com.example.domain.model.MemoryCategory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.roundToInt

private const val TAG = "EdgeFunctionExecutor"
private const val EDGE_TIMEOUT_MS = 18_000L

/**
 * Executes low-latency Edge Functions using Gemini 3.5 Flash-Lite (ThinkingLevel.MINIMAL)
 * when online, with instant deterministic local edge compute fallback when offline.
 */
class HybridEdgeFunctionExecutor(
    private val connectivityMonitor: ConnectivityMonitor,
) : EdgeFunctionExecutor {

    private val edgeSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short heading for the result"),
            "summary" to Schema.string(description = "Crisp structured result markdown text"),
            "memoryTitle" to Schema.string(description = "Optional concise memory title"),
            "memoryCategory" to Schema.enumeration(
                values = MemoryCategory.entries.map { it.name },
                description = "Best matching memory category",
            ),
        ),
        optionalProperties = listOf("memoryTitle", "memoryCategory"),
    )

    private val edgeModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = edgeSchema
                maxOutputTokens = 2048
                thinkingConfig = com.google.firebase.ai.type.thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }

    override suspend fun execute(kind: EdgeFunctionKind, inputText: String): EdgeFunctionResult {
        val cleanInput = inputText.trim()
        val start = System.currentTimeMillis()
        if (cleanInput.isEmpty()) {
            return EdgeFunctionResult(
                kind = kind,
                title = kind.title,
                outputText = "Provide or paste text above to run this edge function.",
                latencyMs = 1L,
                usedCloudEdge = false,
            )
        }

        if (kind == EdgeFunctionKind.TEXT_METRICS || !connectivityMonitor.isOnline.value) {
            return executeLocally(kind, cleanInput, start)
        }

        val prompt = when (kind) {
            EdgeFunctionKind.CRITIQUE_LOGIC -> """
                Run a sharp, honest critical-thinking edge pass on this text.
                Identify 2-3 hidden assumptions, potential blind spots, and one concrete question worth asking:
                "$cleanInput"
            """.trimIndent()
            EdgeFunctionKind.EXECUTIVE_BRIEF -> """
                Compress the following into 3 crisp, high-signal bullet points with zero fluff:
                "$cleanInput"
            """.trimIndent()
            EdgeFunctionKind.DISTILL_MEMORY -> """
                Extract the single most durable insight or preference from this text for long-term personal memory.
                Provide memoryTitle, memoryCategory, and a clean 1-2 sentence summary:
                "$cleanInput"
            """.trimIndent()
            EdgeFunctionKind.TEXT_METRICS -> ""
        }

        return try {
            val rawJson = withTimeout(EDGE_TIMEOUT_MS) {
                val sb = StringBuilder()
                edgeModel.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }
            if (rawJson.isBlank()) {
                return executeLocally(kind, cleanInput, start)
            }
            val json = JSONObject(rawJson)
            val title = json.optString("title").ifBlank { kind.title }
            val body = json.optString("summary").ifBlank { cleanInput }
            val memTitle = json.optString("memoryTitle").takeIf { it.isNotBlank() }
            val memCatName = json.optString("memoryCategory")
            val memCat = enumValues<MemoryCategory>().firstOrNull { it.name == memCatName }
                ?: MemoryCategory.FACT

            EdgeFunctionResult(
                kind = kind,
                title = title,
                outputText = body,
                latencyMs = System.currentTimeMillis() - start,
                usedCloudEdge = true,
                suggestedMemoryTitle = memTitle ?: title,
                suggestedMemoryCategory = memCat,
                suggestedMemoryContent = body,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Cloud edge pass unavailable; running deterministic local edge fallback", e)
            executeLocally(kind, cleanInput, start)
        }
    }

    private fun executeLocally(
        kind: EdgeFunctionKind,
        text: String,
        startMs: Long,
    ): EdgeFunctionResult {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val sentences = text.split(Regex("[.!?]+")).map { it.trim() }.filter { it.isNotEmpty() }
        val uniqueWords = words.map { it.lowercase().replace(Regex("[^a-z0-9]"), "") }
            .filter { it.length > 2 }
        val stopWords = setOf("the", "and", "that", "this", "with", "for", "from", "are", "was", "have", "you", "your")
        val topKeywords = uniqueWords
            .filterNot { it in stopWords }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key }

        val resultBody = when (kind) {
            EdgeFunctionKind.TEXT_METRICS -> {
                val readSec = ((words.size / 220.0) * 60.0).roundToInt().coerceAtLeast(1)
                val density = if (words.isEmpty()) 0 else ((uniqueWords.distinct().size * 100f) / words.size).roundToInt()
                buildString {
                    append("**Words:** ${words.size} · **Sentences:** ${sentences.size.coerceAtLeast(1)}\n")
                    append("**Est. Reading Time:** ~${readSec}s · **Lexical Variety:** $density%\n")
                    if (topKeywords.isNotEmpty()) {
                        append("**Core Concepts:** ${topKeywords.joinToString(" · ")}")
                    }
                }
            }
            EdgeFunctionKind.EXECUTIVE_BRIEF -> {
                val bullets = if (sentences.isNotEmpty()) {
                    sentences.take(3).map { "- $it" }
                } else {
                    listOf("- ${text.take(140)}")
                }
                bullets.joinToString("\n")
            }
            EdgeFunctionKind.CRITIQUE_LOGIC -> {
                buildString {
                    append("**Offline Edge Critique**\n")
                    append("- **Key Terms Flagged:** ${topKeywords.joinToString(", ").ifBlank { "General statement" }}\n")
                    append("- **Check:** What evidence would falsify the core claim here?\n")
                    append("- **Next Question:** Which constraint matters most if conditions shift?")
                }
            }
            EdgeFunctionKind.DISTILL_MEMORY -> {
                val concise = sentences.firstOrNull() ?: text.take(180)
                "**Memory Candidate:** $concise"
            }
        }

        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        val memTitle = topKeywords.take(3).joinToString(" ").replaceFirstChar { it.uppercase() }
            .ifBlank { "Edge Insight" }

        return EdgeFunctionResult(
            kind = kind,
            title = "${kind.title} (Local Edge)",
            outputText = resultBody,
            latencyMs = elapsed,
            usedCloudEdge = false,
            suggestedMemoryTitle = memTitle,
            suggestedMemoryCategory = MemoryCategory.FACT,
            suggestedMemoryContent = text.take(600),
        )
    }
}

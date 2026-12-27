package com.example.data.ai

import android.util.Log
import com.example.core.network.ConnectivityMonitor
import com.example.data.local.LocalMemoryRepository
import com.example.domain.model.MemoryCategory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "MemoryLearningEngine"
private const val LEARN_TIMEOUT_MS = 12_000L

/**
 * Continuously learns durable facts, identity clues, preferences, and goals from every
 * user interaction (both Text Dialogue and Live Voice Chat) so Red's AI remembers the user
 * naturally across all future chats regardless of how much time has passed.
 */
class MemoryLearningEngine(
    private val localRepository: LocalMemoryRepository,
    private val connectivityMonitor: ConnectivityMonitor,
) {
    private val learnSchema = Schema.obj(
        properties = mapOf(
            "memories" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short canonical title, e.g., 'User Name' or 'Preferred Work Schedule'"),
                        "content" to Schema.string(description = "Clear single-sentence durable fact or preference"),
                        "category" to Schema.enumeration(
                            values = MemoryCategory.entries.map { it.name },
                            description = "Memory category",
                        ),
                        "importance" to Schema.integer(description = "Importance 1 to 5"),
                    ),
                ),
                description = "Zero to three genuinely durable personal insights learned from this exchange",
            ),
        ),
    )

    private val learnerModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = learnSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }

    suspend fun learnFromExchange(
        conversationId: String,
        userMessage: String,
        assistantReply: String,
    ) {
        val cleanUser = userMessage.trim()
        if (cleanUser.length < 4) return

        // 1. Instant local pattern learning (works 100% offline & zero latency)
        extractDeterministicInsights(cleanUser).forEach { learned ->
            localRepository.saveOrUpdateLearnedMemory(
                title = learned.title,
                content = learned.content,
                category = learned.category,
                sourceConversationId = conversationId,
                importance = learned.importance,
            )
        }

        // 2. Background AI semantic distillation when online for deeper nuance
        if (!connectivityMonitor.isOnline.value || cleanUser.length < 18) return
        try {
            val prompt = """
                Analyze this personal conversation exchange and extract ONLY genuinely durable facts, identity details, goals, values, or ongoing preferences about the user worth remembering months from now.
                Ignore small talk or transient remarks. Return an empty array if nothing durable was shared.
                User: "$cleanUser"
                Red's AI: "${assistantReply.take(500)}"
            """.trimIndent()

            val jsonText = withTimeout(LEARN_TIMEOUT_MS) {
                val sb = StringBuilder()
                learnerModel.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }
            if (jsonText.isBlank()) return
            val root = JSONObject(jsonText)
            val arr = root.optJSONArray("memories") ?: return
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val content = obj.optString("content").trim()
                if (title.isBlank() || content.isBlank()) continue
                val catName = obj.optString("category")
                val cat = enumValues<MemoryCategory>().firstOrNull { it.name == catName }
                    ?: MemoryCategory.FACT
                val imp = obj.optInt("importance", 3).coerceIn(1, 5)
                localRepository.saveOrUpdateLearnedMemory(
                    title = title,
                    content = content,
                    category = cat,
                    sourceConversationId = conversationId,
                    importance = imp,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Background AI memory distillation skipped: ${e.message}")
        }
    }

    internal data class ExtractedInsight(
        val title: String,
        val content: String,
        val category: MemoryCategory,
        val importance: Int,
    )

    internal fun extractDeterministicInsights(userText: String): List<ExtractedInsight> {
        val insights = mutableListOf<ExtractedInsight>()

        val nameMatch = Regex(
            "(?:my name is|call me|i'm called)\\s+([A-Z][a-zA-Z'\\-]{1,28}(?:\\s+[A-Z][a-zA-Z'\\-]{1,28})?)",
            RegexOption.IGNORE_CASE,
        ).find(userText)
        if (nameMatch != null) {
            val name = nameMatch.groupValues[1].trim()
                .replaceFirstChar { it.uppercase() }
            insights.add(
                ExtractedInsight(
                    title = "User Name",
                    content = "User prefers to be called $name.",
                    category = MemoryCategory.PREFERENCE,
                    importance = 5,
                ),
            )
        }

        val explicitRemember = Regex(
            "(?:remember that|don't forget|please remember|keep in mind that)\\s+([^.!?\\n]{6,220})",
            RegexOption.IGNORE_CASE,
        ).find(userText)
        if (explicitRemember != null) {
            val fact = explicitRemember.groupValues[1].trim()
            insights.add(
                ExtractedInsight(
                    title = "Remembered Note: ${fact.split(" ").take(4).joinToString(" ")}",
                    content = fact.replaceFirstChar { it.uppercase() },
                    category = MemoryCategory.PRINCIPLE,
                    importance = 5,
                ),
            )
        }

        val preferenceMatch = Regex(
            "\\bi\\s+(?:prefer|always like|love|hate|dislike|usually)\\s+([^.!?\\n]{5,180})",
            RegexOption.IGNORE_CASE,
        ).find(userText)
        if (preferenceMatch != null) {
            val snippet = preferenceMatch.value.trim()
            insights.add(
                ExtractedInsight(
                    title = "Personal Preference",
                    content = snippet.replaceFirstChar { it.uppercase() },
                    category = MemoryCategory.PREFERENCE,
                    importance = 4,
                ),
            )
        }

        val projectOrGoalMatch = Regex(
            "(?:i'm working on|i am working on|my goal is|i live in|i work as)\\s+([^.!?\\n]{5,180})",
            RegexOption.IGNORE_CASE,
        ).find(userText)
        if (projectOrGoalMatch != null) {
            val snippet = projectOrGoalMatch.value.trim()
            insights.add(
                ExtractedInsight(
                    title = "User Background & Focus",
                    content = snippet.replaceFirstChar { it.uppercase() },
                    category = MemoryCategory.FACT,
                    importance = 4,
                ),
            )
        }

        return insights.distinctBy { it.title.lowercase() }
    }
}

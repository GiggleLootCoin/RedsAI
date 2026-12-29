package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.LiveVoicePersona
import com.example.domain.model.ProviderSelectionMode
import com.example.domain.model.ReasoningMode
import com.example.domain.model.ResponseTone
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.redsAiDataStore: DataStore<Preferences> by preferencesDataStore(name = "reds_ai_prefs")

class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.redsAiDataStore)

    private object Keys {
        val REASONING_MODE = stringPreferencesKey("reasoning_mode")
        val RESPONSE_TONE = stringPreferencesKey("response_tone")
        val ALLOW_DISAGREEMENT = booleanPreferencesKey("allow_disagreement")
        val HIGHLIGHT_UNCERTAINTY = booleanPreferencesKey("highlight_uncertainty")
        val INCLUDE_MEMORY = booleanPreferencesKey("include_memory")
        val PROVIDER_MODE = stringPreferencesKey("provider_mode")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val SYNC_CONVERSATIONS = booleanPreferencesKey("sync_conversations")
        val SYNC_APPROVED_MEMORIES_ONLY = booleanPreferencesKey("sync_approved_memories_only")
        val SYNC_PROJECTS = booleanPreferencesKey("sync_projects")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        val SOUND_EFFECTS_ENABLED = booleanPreferencesKey("sound_effects_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val LIVE_VOICE_PERSONA = stringPreferencesKey("live_voice_persona")
        val CUSTOM_VOICE_ID = stringPreferencesKey("custom_voice_id")
        val AUTO_SPEAK_RESPONSES = booleanPreferencesKey("auto_speak_responses")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            reasoningMode = enumValues<ReasoningMode>().firstOrNull {
                it.name == prefs[Keys.REASONING_MODE]
            } ?: ReasoningMode.BALANCED,
            responseTone = enumValues<ResponseTone>().firstOrNull {
                it.name == prefs[Keys.RESPONSE_TONE]
            } ?: ResponseTone.DIRECT_THOUGHTFUL,
            allowRespectfulDisagreement = prefs[Keys.ALLOW_DISAGREEMENT] ?: true,
            highlightUncertainty = prefs[Keys.HIGHLIGHT_UNCERTAINTY] ?: true,
            includeMemoryContext = prefs[Keys.INCLUDE_MEMORY] ?: true,
            providerSelectionMode = enumValues<ProviderSelectionMode>().firstOrNull {
                it.name == prefs[Keys.PROVIDER_MODE]
            } ?: ProviderSelectionMode.AUTO_WITH_FALLBACK,
            cloudSyncEnabled = prefs[Keys.CLOUD_SYNC_ENABLED] ?: false,
            syncConversations = prefs[Keys.SYNC_CONVERSATIONS] ?: true,
            syncApprovedMemoriesOnly = prefs[Keys.SYNC_APPROVED_MEMORIES_ONLY] ?: true,
            syncProjects = prefs[Keys.SYNC_PROJECTS] ?: true,
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_AT] ?: 0L,
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            liveVoicePersona = enumValues<LiveVoicePersona>().firstOrNull {
                it.name == prefs[Keys.LIVE_VOICE_PERSONA]
            } ?: LiveVoicePersona.AOEDE,
            customVoiceId = prefs[Keys.CUSTOM_VOICE_ID].orEmpty().trim(),
            autoSpeakResponses = prefs[Keys.AUTO_SPEAK_RESPONSES] ?: false,
        )
    }

    suspend fun setReasoningMode(mode: ReasoningMode) {
        dataStore.edit { it[Keys.REASONING_MODE] = mode.name }
    }

    suspend fun setResponseTone(tone: ResponseTone) {
        dataStore.edit { it[Keys.RESPONSE_TONE] = tone.name }
    }

    suspend fun setAllowRespectfulDisagreement(enabled: Boolean) {
        dataStore.edit { it[Keys.ALLOW_DISAGREEMENT] = enabled }
    }

    suspend fun setHighlightUncertainty(enabled: Boolean) {
        dataStore.edit { it[Keys.HIGHLIGHT_UNCERTAINTY] = enabled }
    }

    suspend fun setIncludeMemoryContext(enabled: Boolean) {
        dataStore.edit { it[Keys.INCLUDE_MEMORY] = enabled }
    }

    suspend fun setProviderSelectionMode(mode: ProviderSelectionMode) {
        dataStore.edit { it[Keys.PROVIDER_MODE] = mode.name }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.CLOUD_SYNC_ENABLED] = enabled }
    }

    suspend fun setSyncConversations(enabled: Boolean) {
        dataStore.edit { it[Keys.SYNC_CONVERSATIONS] = enabled }
    }

    suspend fun setSyncApprovedMemoriesOnly(enabled: Boolean) {
        dataStore.edit { it[Keys.SYNC_APPROVED_MEMORIES_ONLY] = enabled }
    }

    suspend fun setSyncProjects(enabled: Boolean) {
        dataStore.edit { it[Keys.SYNC_PROJECTS] = enabled }
    }

    suspend fun updateLastSyncTimestamp(timestamp: Long) {
        dataStore.edit { it[Keys.LAST_SYNC_AT] = timestamp }
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SOUND_EFFECTS_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setLiveVoicePersona(persona: LiveVoicePersona) {
        dataStore.edit { it[Keys.LIVE_VOICE_PERSONA] = persona.name }
    }

    suspend fun setCustomVoiceId(voiceId: String) {
        dataStore.edit { it[Keys.CUSTOM_VOICE_ID] = voiceId.trim() }
    }

    suspend fun setAutoSpeakResponses(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_SPEAK_RESPONSES] = enabled }
    }
}

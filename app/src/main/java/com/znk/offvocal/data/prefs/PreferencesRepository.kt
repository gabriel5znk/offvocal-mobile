package com.znk.offvocal.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.znk.offvocal.domain.model.AppLanguage
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.LatencyPreset
import com.znk.offvocal.domain.model.SeparationMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "offvocal_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val MODE = stringPreferencesKey("mode")
        val REDUCTION_PERCENT = intPreferencesKey("reduction_percent")
        val PITCH_SEMITONES = intPreferencesKey("pitch_semitones")
        val LATENCY_PRESET = stringPreferencesKey("latency_preset")
        val PREFER_AI_MODEL = booleanPreferencesKey("prefer_ai_model")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val SELECTED_FOLDERS = stringSetPreferencesKey("selected_folder_paths")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
        val LANGUAGE = stringPreferencesKey("app_language")
    }

    val preferences: Flow<KaraokePreferences> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.MODE]
        val mode = SeparationMode.entries.firstOrNull { it.name == modeName } ?: SeparationMode.FULL_MIX
        val reduction = (prefs[Keys.REDUCTION_PERCENT] ?: 100).coerceIn(0, 100).let { (it / 5) * 5 }
        val pitch = (prefs[Keys.PITCH_SEMITONES] ?: 0).coerceIn(-12, 12)
        val preset = LatencyPreset.fromId(prefs[Keys.LATENCY_PRESET])
        val preferAi = prefs[Keys.PREFER_AI_MODEL] ?: true
        val minDuration = (prefs[Keys.MIN_DURATION_SEC] ?: 15).coerceIn(0, 180)
        val selectedFolders = prefs[Keys.SELECTED_FOLDERS] ?: emptySet()
        val language = AppLanguage.fromId(prefs[Keys.LANGUAGE])
        KaraokePreferences(
            mode = mode,
            reductionPercent = reduction,
            pitchSemitones = pitch,
            latencyPreset = preset,
            preferAiModel = preferAi,
            minDurationSec = minDuration,
            selectedFolderPaths = selectedFolders,
            language = language
        )
    }

    suspend fun setMode(mode: SeparationMode) {
        context.dataStore.edit { it[Keys.MODE] = mode.name }
    }

    suspend fun setReductionPercent(percent: Int) {
        val snapped = (percent.coerceIn(0, 100) / 5) * 5
        context.dataStore.edit { it[Keys.REDUCTION_PERCENT] = snapped }
    }

    suspend fun setPitchSemitones(semitones: Int) {
        context.dataStore.edit { it[Keys.PITCH_SEMITONES] = semitones.coerceIn(-12, 12) }
    }

    suspend fun setLatencyPreset(preset: LatencyPreset) {
        context.dataStore.edit { it[Keys.LATENCY_PRESET] = preset.id }
    }

    suspend fun setPreferAiModel(preferAi: Boolean) {
        context.dataStore.edit { it[Keys.PREFER_AI_MODEL] = preferAi }
    }

    suspend fun setMinDurationSec(seconds: Int) {
        context.dataStore.edit { it[Keys.MIN_DURATION_SEC] = seconds.coerceIn(0, 180) }
    }

    val searchHistory: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.SEARCH_HISTORY].orEmpty()
        if (raw.isBlank()) emptyList()
        else raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    }

    suspend fun setSelectedFolders(paths: Set<String>) {
        context.dataStore.edit { it[Keys.SELECTED_FOLDERS] = paths }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.id }
    }

    suspend fun addSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SEARCH_HISTORY]
                .orEmpty()
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(clean, ignoreCase = true) }
            val updated = (listOf(clean) + current).take(15)
            prefs[Keys.SEARCH_HISTORY] = updated.joinToString("\n")
        }
    }

    suspend fun clearSearchHistory() {
        context.dataStore.edit { it.remove(Keys.SEARCH_HISTORY) }
    }
}

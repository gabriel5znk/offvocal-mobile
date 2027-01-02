package com.znk.offvocal.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.znk.offvocal.domain.model.AppLanguage
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.LatencyPreset
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.WidgetThemeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

private val Context.dataStore by preferencesDataStore(name = "offvocal_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val MODE = stringPreferencesKey("mode")
        val REDUCTION_PERCENT = intPreferencesKey("reduction_percent")
        val PITCH_SEMITONES = intPreferencesKey("pitch_semitones")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val LATENCY_PRESET = stringPreferencesKey("latency_preset")
        val PREFER_AI_MODEL = booleanPreferencesKey("prefer_ai_model")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val SELECTED_FOLDERS = stringSetPreferencesKey("selected_folder_paths")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
        val LANGUAGE = stringPreferencesKey("app_language")
        val AUTO_CREATE_QUEUES = booleanPreferencesKey("auto_create_queues")
        val SHOW_NOTIF_KARAOKE = booleanPreferencesKey("show_notif_karaoke")
        val MULTI_ARTIST_ENABLED = booleanPreferencesKey("multi_artist_enabled")
        val CROSSFADE_SEC = intPreferencesKey("crossfade_sec")
        val VOLUME_NORMALIZATION = booleanPreferencesKey("volume_normalization")
        val WIDGET_THEME_STYLE = stringPreferencesKey("widget_theme_style")
        val WIDGET_OPACITY_PERCENT = intPreferencesKey("widget_opacity_percent")
        val WIDGET_PILL_CORNERS = booleanPreferencesKey("widget_pill_corners")
        val WIDGET_SHOW_COVER = booleanPreferencesKey("widget_show_cover")
        val WIDGET_SHOW_KARAOKE = booleanPreferencesKey("widget_show_karaoke")
        val WIDGET_SHOW_FAVORITE = booleanPreferencesKey("widget_show_favorite")
    }

    val preferences: Flow<KaraokePreferences> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.MODE]
        val mode = SeparationMode.entries.firstOrNull { it.name == modeName } ?: SeparationMode.FULL_MIX
        val reduction = (prefs[Keys.REDUCTION_PERCENT] ?: 100).coerceIn(0, 100).let { (it / 5) * 5 }
        val pitch = (prefs[Keys.PITCH_SEMITONES] ?: 0).coerceIn(-12, 12)
        val speed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f)
        val preset = LatencyPreset.fromId(prefs[Keys.LATENCY_PRESET])
        val preferAi = prefs[Keys.PREFER_AI_MODEL] ?: true
        val minDuration = (prefs[Keys.MIN_DURATION_SEC] ?: 15).coerceIn(0, 180)
        val selectedFolders = prefs[Keys.SELECTED_FOLDERS] ?: emptySet()
        val language = AppLanguage.fromId(prefs[Keys.LANGUAGE])
        val autoCreateQueues = prefs[Keys.AUTO_CREATE_QUEUES] ?: true
        val showNotifKaraoke = prefs[Keys.SHOW_NOTIF_KARAOKE] ?: true
        val multiArtist = prefs[Keys.MULTI_ARTIST_ENABLED] ?: true
        val crossfadeSec = (prefs[Keys.CROSSFADE_SEC] ?: 0).coerceIn(0, 10)
        val volumeNorm = prefs[Keys.VOLUME_NORMALIZATION] ?: false
        val widgetTheme = WidgetThemeStyle.fromId(prefs[Keys.WIDGET_THEME_STYLE])
        val widgetOpacity = (prefs[Keys.WIDGET_OPACITY_PERCENT] ?: 78).coerceIn(0, 100)
        val widgetPill = prefs[Keys.WIDGET_PILL_CORNERS] ?: true
        val widgetShowCover = prefs[Keys.WIDGET_SHOW_COVER] ?: true
        val widgetShowKaraoke = prefs[Keys.WIDGET_SHOW_KARAOKE] ?: true
        val widgetShowFavorite = prefs[Keys.WIDGET_SHOW_FAVORITE] ?: false
        KaraokePreferences(
            mode = mode,
            reductionPercent = reduction,
            pitchSemitones = pitch,
            playbackSpeed = speed,
            latencyPreset = preset,
            preferAiModel = preferAi,
            minDurationSec = minDuration,
            selectedFolderPaths = selectedFolders,
            language = language,
            autoCreateQueues = autoCreateQueues,
            showNotificationKaraokeButton = showNotifKaraoke,
            multiArtistEnabled = multiArtist,
            crossfadeSec = crossfadeSec,
            volumeNormalization = volumeNorm,
            widgetThemeStyle = widgetTheme,
            widgetOpacityPercent = widgetOpacity,
            widgetPillCorners = widgetPill,
            widgetShowCover = widgetShowCover,
            widgetShowKaraoke = widgetShowKaraoke,
            widgetShowFavorite = widgetShowFavorite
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

    suspend fun setPlaybackSpeed(speed: Float) {
        val snapped = ((speed.coerceIn(0.5f, 2.0f) * 20f).roundToInt() / 20f)
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = snapped }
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

    suspend fun setAutoCreateQueues(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CREATE_QUEUES] = enabled }
    }

    suspend fun setShowNotificationKaraokeButton(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_NOTIF_KARAOKE] = enabled }
    }

    suspend fun setMultiArtistEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MULTI_ARTIST_ENABLED] = enabled }
    }

    suspend fun setCrossfadeSec(seconds: Int) {
        context.dataStore.edit { it[Keys.CROSSFADE_SEC] = seconds.coerceIn(0, 10) }
    }

    suspend fun setVolumeNormalization(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VOLUME_NORMALIZATION] = enabled }
    }

    suspend fun setWidgetThemeStyle(style: WidgetThemeStyle) {
        context.dataStore.edit { it[Keys.WIDGET_THEME_STYLE] = style.id }
    }

    suspend fun setWidgetOpacityPercent(percent: Int) {
        context.dataStore.edit { it[Keys.WIDGET_OPACITY_PERCENT] = percent.coerceIn(0, 100) }
    }

    suspend fun setWidgetPillCorners(pill: Boolean) {
        context.dataStore.edit { it[Keys.WIDGET_PILL_CORNERS] = pill }
    }

    suspend fun setWidgetShowCover(show: Boolean) {
        context.dataStore.edit { it[Keys.WIDGET_SHOW_COVER] = show }
    }

    suspend fun setWidgetShowKaraoke(show: Boolean) {
        context.dataStore.edit { it[Keys.WIDGET_SHOW_KARAOKE] = show }
    }

    suspend fun setWidgetShowFavorite(show: Boolean) {
        context.dataStore.edit { it[Keys.WIDGET_SHOW_FAVORITE] = show }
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

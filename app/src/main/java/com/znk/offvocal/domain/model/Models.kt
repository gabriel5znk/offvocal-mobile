package com.znk.offvocal.domain.model

enum class AppLanguage(val id: String) {
    SYSTEM("system"),
    ENGLISH("en"),
    SPANISH("es");

    companion object {
        fun fromId(id: String?): AppLanguage = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class RepeatMode {
    OFF,
    QUEUE,
    ONE
}

enum class TrackSortOrder {
    TITLE_ASC,
    TITLE_DESC,
    ARTIST_ASC,
    ALBUM_ASC,
    DATE_ADDED_DESC,
    DURATION_DESC
}

enum class SeparationMode {
    FULL_MIX,
    INSTRUMENTAL,
    VOCAL_FOCUS
}

enum class LatencyPreset(
    val id: String,
    val bufferMs: Int,
    val lookaheadFrames: Int,
    val inferenceHopFrames: Int
) {
    SHORT_DELAY("short_delay", 1000, 6, 32),
    BALANCED("balanced", 1800, 8, 64),
    LIGHT_CPU("light_cpu", 3000, 10, 112),
    LONG_BUFFER("long_buffer", 4500, 12, 192);

    val hopDurationSec: Float
        get() = (inferenceHopFrames * 1024f) / 44100f

    companion object {
        val ordered: List<LatencyPreset> = entries.toList()
        fun fromId(id: String?): LatencyPreset = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class AudioEngineBackend {
    BYPASS,
    SPLEETER_ONNX,
    STEREO_FALLBACK
}

enum class WidgetThemeStyle(val id: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system"),
    ADAPTIVE("adaptive");

    companion object {
        fun fromId(id: String?): WidgetThemeStyle = entries.firstOrNull { it.id == id } ?: ADAPTIVE
    }
}

/**
 * Per-track artwork key for Coil. Keyed by trackUri so Android MediaStore album_id
 * collisions (e.g., "Álbum" vs "The Album") never display another album's cover.
 */
data class TrackArtRequest(
    val trackUri: String,
    val folderPath: String = "",
    val albumId: Long = 0L
)

data class Track(
    val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val folderPath: String,
    val folderName: String,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val albumArtist: String = "",
    val trackNumber: Int = 0,
    val year: Int = 0,
    val filePath: String = ""
) {
    val albumArtUri: String
        get() = "content://media/external/audio/albumart/$albumId"

    val artRequest: TrackArtRequest
        get() = TrackArtRequest(trackUri = uri, folderPath = folderPath, albumId = albumId)
}

data class FolderGroup(
    val path: String,
    val name: String,
    val tracks: List<Track>
)

data class AlbumGroup(
    val key: String,
    val id: Long,
    val name: String,
    val artist: String,
    val tracks: List<Track>
) {
    val coverArtRequest: TrackArtRequest
        get() = tracks.firstOrNull()?.artRequest ?: TrackArtRequest(trackUri = "", albumId = id)
}

data class ArtistGroup(
    val name: String,
    val tracks: List<Track>
)

data class QueueSummary(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val currentItemId: Long?,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: RepeatMode,
    val isActive: Boolean,
    val sourceKey: String? = null,
    val currentTrackTitle: String? = null
)

data class QueueItemModel(
    val itemId: Long,
    val queueId: Long,
    val track: Track,
    val sortOrder: Int,
    val shuffleOrder: Int
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val trackCount: Int
)

data class KaraokePreferences(
    val mode: SeparationMode = SeparationMode.FULL_MIX,
    val reductionPercent: Int = 100,
    val pitchSemitones: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val latencyPreset: LatencyPreset = LatencyPreset.BALANCED,
    val preferAiModel: Boolean = true,
    val minDurationSec: Int = 15,
    val selectedFolderPaths: Set<String> = emptySet(),
    val language: AppLanguage = AppLanguage.SYSTEM,
    val autoCreateQueues: Boolean = true,
    val showNotificationKaraokeButton: Boolean = true,
    val multiArtistEnabled: Boolean = true,
    val crossfadeSec: Int = 0,
    val volumeNormalization: Boolean = false,
    val widgetThemeStyle: WidgetThemeStyle = WidgetThemeStyle.ADAPTIVE,
    val widgetOpacityPercent: Int = 78,
    val widgetPillCorners: Boolean = true,
    val widgetShowCover: Boolean = true,
    val widgetShowKaraoke: Boolean = true,
    val widgetShowFavorite: Boolean = false
)

sealed class FallbackReason {
    data object ModelNotDownloaded : FallbackReason()
    data class InsufficientCpuWarmup(val inferenceSec: Float, val rtf: Float) : FallbackReason()
    data class InsufficientCpuRuntime(val rtf: Float) : FallbackReason()
    data class OnnxInitError(val detail: String?) : FallbackReason()
}

sealed class SleepTimerState {
    data object Off : SleepTimerState()
    data object EndOfTrack : SleepTimerState()
    data class RemainingMinutes(val minutes: Int) : SleepTimerState()
    data class RemainingTracks(val count: Int) : SleepTimerState()
}

sealed class ModelStatus {
    data object NotDownloaded : ModelStatus()
    data class Downloading(val fileName: String, val progress: Float) : ModelStatus()
    data class Verifying(val fileName: String) : ModelStatus()
    data class Ready(val sizeBytes: Long) : ModelStatus()
    data class Error(val message: String) : ModelStatus()
}

data class EngineDiagnostics(
    val backend: AudioEngineBackend = AudioEngineBackend.BYPASS,
    val activePreset: LatencyPreset = LatencyPreset.BALANCED,
    val measuredRtf: Float = 0f,
    val bufferFillMs: Int = 0,
    val bufferCapacityMs: Int = 0,
    val underrunCount: Int = 0,
    val isSilent: Boolean = false,
    val fallbackReason: FallbackReason? = null
)

data class PlaybackState(
    val currentTrack: Track? = null,
    val currentItemId: Long? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val diagnostics: EngineDiagnostics = EngineDiagnostics(),
    val errorMessage: String? = null,
    val sleepTimer: SleepTimerState = SleepTimerState.Off,
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null
)

data class LyricLine(
    val timeMs: Long?,
    val text: String
)

data class TrackLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val fromFile: Boolean
)

package com.znk.offvocal.data.library

import com.znk.offvocal.data.db.PlayHistoryEntity
import com.znk.offvocal.data.db.TrackStatsEntity
import com.znk.offvocal.domain.model.AppLanguage
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.LatencyPreset
import com.znk.offvocal.domain.model.Track
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.time.Instant
import java.time.format.DateTimeFormatter

data class M3uEntry(
    val rawPath: String,
    val extInfTitle: String? = null
)

data class BackupPlaylistEntry(
    val name: String,
    val tracks: List<Track>
)

data class BackupSettingsPatch(
    val language: AppLanguage? = null,
    val autoCreateQueues: Boolean? = null,
    val showNotificationKaraokeButton: Boolean? = null,
    val multiArtistEnabled: Boolean? = null,
    val crossfadeSec: Int? = null,
    val volumeNormalization: Boolean? = null,
    val latencyPreset: LatencyPreset? = null,
    val preferAiModel: Boolean? = null,
    val minDurationSec: Int? = null
)

data class RestoredBackupData(
    val playlists: List<BackupPlaylistEntry>,
    val favoriteTrackIds: List<Long>,
    val trackStats: List<TrackStatsEntity>,
    val playHistory: List<PlayHistoryEntity>,
    val settings: BackupSettingsPatch?
)

/**
 * Standard M3U / M3U8 playlist serializer and fuzzy library matcher
 * (compatible with Musicolet exported playlists, VLC, Poweramp, PC players).
 */
object M3uCodec {
    fun exportM3u(tracks: List<Track>): String {
        val sb = StringBuilder(tracks.size * 96 + 32)
        sb.append("#EXTM3U\n")
        for (track in tracks) {
            val sec = (track.durationMs / 1000L).coerceAtLeast(0L)
            sb.append("#EXTINF:").append(sec).append(',')
                .append(track.artist).append(" - ").append(track.title).append('\n')
            val path = track.filePath.takeIf { it.isNotBlank() }
                ?: "${track.folderPath.trimEnd('/')}/${track.title}.mp3"
            sb.append(path).append('\n')
        }
        return sb.toString()
    }

    fun parseM3u(raw: String): List<M3uEntry> {
        val result = mutableListOf<M3uEntry>()
        var pendingExtInf: String? = null
        for (rawLine in raw.lines()) {
            val line = rawLine.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                pendingExtInf = line.substringAfter(',', "").trim().takeIf { it.isNotEmpty() }
                continue
            }
            if (line.startsWith("#")) continue
            val cleanPath = decodePath(line)
            result.add(M3uEntry(rawPath = cleanPath, extInfTitle = pendingExtInf))
            pendingExtInf = null
        }
        return result
    }

    fun matchTracks(entries: List<M3uEntry>, library: List<Track>): List<Track> {
        if (entries.isEmpty() || library.isEmpty()) return emptyList()
        val matcher = TrackLibraryMatcher(library)
        val matched = ArrayList<Track>(entries.size)
        for (entry in entries) {
            val hit = matcher.match(
                path = entry.rawPath,
                extInf = entry.extInfTitle
            )
            if (hit != null) matched.add(hit)
        }
        return matched
    }

    private fun decodePath(raw: String): String {
        val noScheme = if (raw.startsWith("file://", ignoreCase = true)) {
            runCatching { URLDecoder.decode(raw.removePrefix("file://"), "UTF-8") }
                .getOrDefault(raw.removePrefix("file://"))
        } else {
            raw
        }
        return noScheme.replace('\\', '/').trim()
    }
}

/**
 * Matches exported/backed-up tracks against a device's current MediaStore library
 * across path, folder+filename, filename, or artist+title.
 */
class TrackLibraryMatcher(library: List<Track>) {
    private val byExactPath = HashMap<String, Track>(library.size)
    private val byParentAndFile = HashMap<String, Track>(library.size)
    private val byFileName = HashMap<String, Track>(library.size)
    private val byArtistTitle = HashMap<String, Track>(library.size)
    private val byTitleOnly = HashMap<String, Track>(library.size)

    init {
        for (t in library) {
            val normPath = t.filePath.replace('\\', '/').trim().lowercase()
            if (normPath.isNotEmpty()) {
                byExactPath.putIfAbsent(normPath, t)
                val fileName = normPath.substringAfterLast('/')
                if (fileName.isNotEmpty()) {
                    byFileName.putIfAbsent(fileName, t)
                    val parent = normPath.substringBeforeLast('/', "").substringAfterLast('/')
                    if (parent.isNotEmpty()) {
                        byParentAndFile.putIfAbsent("$parent/$fileName", t)
                    }
                }
            }
            val artistKey = "${t.artist.trim().lowercase()}|${t.title.trim().lowercase()}"
            byArtistTitle.putIfAbsent(artistKey, t)
            byTitleOnly.putIfAbsent(t.title.trim().lowercase(), t)
        }
    }

    fun match(
        path: String? = null,
        title: String? = null,
        artist: String? = null,
        extInf: String? = null
    ): Track? {
        val normPath = path?.replace('\\', '/')?.trim()?.lowercase().orEmpty()
        if (normPath.isNotEmpty()) {
            byExactPath[normPath]?.let { return it }
            val fileName = normPath.substringAfterLast('/')
            val parent = normPath.substringBeforeLast('/', "").substringAfterLast('/')
            if (parent.isNotEmpty() && fileName.isNotEmpty()) {
                byParentAndFile["$parent/$fileName"]?.let { return it }
            }
            if (fileName.isNotEmpty()) {
                byFileName[fileName]?.let { return it }
            }
        }
        val cleanTitle = title?.trim()?.lowercase().orEmpty()
        val cleanArtist = artist?.trim()?.lowercase().orEmpty()
        if (cleanArtist.isNotEmpty() && cleanTitle.isNotEmpty()) {
            byArtistTitle["$cleanArtist|$cleanTitle"]?.let { return it }
        }
        if (cleanTitle.isNotEmpty()) {
            byTitleOnly[cleanTitle]?.let { return it }
        }
        if (!extInf.isNullOrBlank()) {
            val parts = extInf.split(" - ", limit = 2)
            if (parts.size == 2) {
                val a = parts[0].trim().lowercase()
                val t = parts[1].trim().lowercase()
                byArtistTitle["$a|$t"]?.let { return it }
                byTitleOnly[t]?.let { return it }
            } else {
                byTitleOnly[extInf.trim().lowercase()]?.let { return it }
            }
        }
        return null
    }
}

/**
 * Full open-format JSON backup & restore for playlists, favorites, play counts,
 * timestamped listening history, and app preferences.
 */
object FullBackupCodec {
    private val ISO_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_INSTANT

    fun exportBackupJson(
        appVersion: String,
        preferences: KaraokePreferences,
        playlists: List<Pair<String, List<Track>>>,
        favorites: List<Track>,
        trackStats: List<TrackStatsEntity>,
        trackById: Map<Long, Track>,
        playHistory: List<PlayHistoryEntity>,
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put("format", "offvocal_backup_v1")
        root.put("app", "OffVocal Mobile")
        root.put("appVersion", appVersion)
        root.put("exportedAt", ISO_FORMATTER.format(Instant.ofEpochMilli(exportedAtMs)))

        val settingsObj = JSONObject().apply {
            put("language", preferences.language.id)
            put("autoCreateQueues", preferences.autoCreateQueues)
            put("showNotificationKaraokeButton", preferences.showNotificationKaraokeButton)
            put("multiArtistEnabled", preferences.multiArtistEnabled)
            put("crossfadeSec", preferences.crossfadeSec)
            put("volumeNormalization", preferences.volumeNormalization)
            put("latencyPreset", preferences.latencyPreset.id)
            put("preferAiModel", preferences.preferAiModel)
            put("minDurationSec", preferences.minDurationSec)
        }
        root.put("settings", settingsObj)

        val playlistsArr = JSONArray()
        for ((name, tracks) in playlists) {
            val plObj = JSONObject()
            plObj.put("name", name)
            val tracksArr = JSONArray()
            for (t in tracks) {
                tracksArr.put(trackRefJson(t))
            }
            plObj.put("tracks", tracksArr)
            playlistsArr.put(plObj)
        }
        root.put("playlists", playlistsArr)

        val favArr = JSONArray()
        for (fav in favorites) {
            favArr.put(trackRefJson(fav))
        }
        root.put("favorites", favArr)

        val statsArr = JSONArray()
        for (st in trackStats) {
            val t = trackById[st.mediaStoreId]
            val obj = JSONObject().apply {
                put("mediaStoreId", st.mediaStoreId)
                put("playCount", st.playCount)
                put("lastPlayedAt", st.lastPlayedAt)
                if (t != null) {
                    put("path", t.filePath)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                }
            }
            statsArr.put(obj)
        }
        root.put("trackStats", statsArr)

        val histArr = JSONArray()
        for (h in playHistory) {
            val obj = JSONObject().apply {
                put("mediaStoreId", h.mediaStoreId)
                put("title", h.title)
                put("artist", h.artist)
                put("album", h.album)
                put("folderName", h.folderName)
                put("durationMs", h.durationMs)
                put("playedAt", h.playedAt)
                put("listenedMs", h.listenedMs)
                put("completed", h.completed)
                put("separationMode", h.separationMode)
            }
            histArr.put(obj)
        }
        root.put("playHistory", histArr)

        return root.toString(2)
    }

    fun parseBackupJson(raw: String, library: List<Track>): RestoredBackupData? {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val matcher = TrackLibraryMatcher(library)

        val playlists = mutableListOf<BackupPlaylistEntry>()
        root.optJSONArray("playlists")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                val matchedTracks = mutableListOf<Track>()
                obj.optJSONArray("tracks")?.let { tArr ->
                    for (j in 0 until tArr.length()) {
                        val tObj = tArr.optJSONObject(j) ?: continue
                        val match = matcher.match(
                            path = tObj.optString("path", ""),
                            title = tObj.optString("title", ""),
                            artist = tObj.optString("artist", "")
                        )
                        if (match != null) matchedTracks.add(match)
                    }
                }
                playlists.add(BackupPlaylistEntry(name = name, tracks = matchedTracks))
            }
        }

        val favIds = mutableListOf<Long>()
        root.optJSONArray("favorites")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val match = matcher.match(
                    path = obj.optString("path", ""),
                    title = obj.optString("title", ""),
                    artist = obj.optString("artist", "")
                )
                if (match != null) favIds.add(match.id)
            }
        }

        val stats = mutableListOf<TrackStatsEntity>()
        root.optJSONArray("trackStats")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val playCount = obj.optInt("playCount", 0)
                if (playCount <= 0) continue
                val lastPlayed = obj.optLong("lastPlayedAt", 0L)
                val match = matcher.match(
                    path = obj.optString("path", ""),
                    title = obj.optString("title", ""),
                    artist = obj.optString("artist", "")
                )
                val targetId = match?.id ?: obj.optLong("mediaStoreId", -1L)
                if (targetId > 0L) {
                    stats.add(TrackStatsEntity(mediaStoreId = targetId, playCount = playCount, lastPlayedAt = lastPlayed))
                }
            }
        }

        val history = mutableListOf<PlayHistoryEntity>()
        val histArray = root.optJSONArray("playHistory") ?: root.optJSONArray("history")
        histArray?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                if (title.isEmpty()) continue
                val artist = obj.optString("artist", "")
                val album = obj.optString("album", "")
                val folderName = obj.optString("folderName", obj.optString("folder", ""))
                val durationMs = obj.optLong("durationMs", 0L)
                val playedAt = obj.optLong("playedAtMs", obj.optLong("playedAt", 0L))
                val listenedMs = obj.optLong("listenedMs", durationMs)
                val completed = obj.optBoolean("completed", true)
                val mode = obj.optString("separationMode", obj.optString("mode", "FULL_MIX"))
                val match = matcher.match(title = title, artist = artist)
                val targetId = match?.id ?: obj.optLong("mediaStoreId", 0L)
                if (playedAt > 0L) {
                    history.add(
                        PlayHistoryEntity(
                            mediaStoreId = targetId,
                            title = title,
                            artist = artist,
                            album = album,
                            folderName = folderName,
                            durationMs = durationMs,
                            playedAt = playedAt,
                            listenedMs = listenedMs,
                            completed = completed,
                            separationMode = mode
                        )
                    )
                }
            }
        }

        val settings = root.optJSONObject("settings")?.let { s ->
            BackupSettingsPatch(
                language = if (s.has("language")) AppLanguage.fromId(s.optString("language")) else null,
                autoCreateQueues = if (s.has("autoCreateQueues")) s.optBoolean("autoCreateQueues") else null,
                showNotificationKaraokeButton = if (s.has("showNotificationKaraokeButton")) s.optBoolean("showNotificationKaraokeButton") else null,
                multiArtistEnabled = if (s.has("multiArtistEnabled")) s.optBoolean("multiArtistEnabled") else null,
                crossfadeSec = if (s.has("crossfadeSec")) s.optInt("crossfadeSec").coerceIn(0, 10) else null,
                volumeNormalization = if (s.has("volumeNormalization")) s.optBoolean("volumeNormalization") else null,
                latencyPreset = if (s.has("latencyPreset")) LatencyPreset.fromId(s.optString("latencyPreset")) else null,
                preferAiModel = if (s.has("preferAiModel")) s.optBoolean("preferAiModel") else null,
                minDurationSec = if (s.has("minDurationSec")) s.optInt("minDurationSec").coerceIn(0, 180) else null
            )
        }

        return RestoredBackupData(
            playlists = playlists,
            favoriteTrackIds = favIds.distinct(),
            trackStats = stats,
            playHistory = history,
            settings = settings
        )
    }

    private fun trackRefJson(t: Track): JSONObject = JSONObject().apply {
        put("path", t.filePath)
        put("title", t.title)
        put("artist", t.artist)
        put("album", t.album)
    }
}

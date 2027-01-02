package com.znk.offvocal.data.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.znk.offvocal.data.db.PlayHistoryEntity
import com.znk.offvocal.data.db.TrackStatsEntity
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.Track
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.URLDecoder
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.zip.ZipInputStream
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Pure JVM helper for Musicolet decryption and path normalization (unit-testable).
 */
object MusicoletCryptoHelper {
    private const val MUSICOLET_KEY = "JSTMUSIC_2"

    fun decryptBlowfish(encrypted: ByteArray): ByteArray? {
        if (encrypted.isEmpty() || encrypted.size % 8 != 0) return null
        return runCatching {
            val cipher = Cipher.getInstance("Blowfish/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(MUSICOLET_KEY.toByteArray(Charsets.UTF_8), "Blowfish"))
            cipher.doFinal(encrypted)
        }.getOrNull()
    }

    /**
     * Converts Musicolet SAF URIs (e.g. content://com.android.externalstorage.documents/tree/.../document/primary%3AMusic%2F...)
     * and COL_LOGPATH (Storage/primary/Music/...) into standard local paths for matching.
     */
    fun normalizeMusicoletPath(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var s = raw.trim()
        if (s.contains("/document/")) {
            s = s.substringAfterLast("/document/")
            s = runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)
        } else if (s.startsWith("content://") && s.contains("%")) {
            s = runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)
        }
        s = s.replace('\\', '/')
        if (s.startsWith("Storage/primary/", ignoreCase = true)) {
            return "/storage/emulated/0/" + s.substring("Storage/primary/".length)
        }
        if (s.startsWith("primary:", ignoreCase = true)) {
            return "/storage/emulated/0/" + s.substring("primary:".length)
        }
        if (s.contains(":")) {
            val afterColon = s.substringAfter(':')
            if (afterColon.isNotEmpty() && !s.startsWith("http")) {
                return "/storage/emulated/0/${afterColon.trimStart('/')}"
            }
        }
        return s
    }

    fun parseMplJsonPaths(decryptedMplUtf8: String): List<String> {
        val obj = runCatching { JSONObject(decryptedMplUtf8) }.getOrNull() ?: return emptyList()
        val arr = obj.optJSONArray("S_P") ?: return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val raw = arr.optString(i, "")
            val norm = normalizeMusicoletPath(raw)
            if (norm.isNotEmpty()) out.add(norm)
        }
        return out
    }
}

private data class MusicoletSongMeta(
    val colPath: String,
    val normalizedPath: String,
    val title: String,
    val artist: String,
    val album: String,
    val folderName: String,
    val durationMs: Long,
    val numPlayed: Int,
    val lastPlayed: Long,
    val matchedTrack: Track?
)

/**
 * Imports Musicolet `.zip` backups (encrypted playlists `*.mpl`, `DB_SONGS_LOG` play counts,
 * monthly `PCs_M_YYYY.m` and yearly `PCs_Y_YYYY` statistics) and standalone `.mpl` files.
 */
object MusicoletBackupImporter {
    private val MONTHLY_PC_REGEX = Regex("""^PCs_M_(\d{4})\.(\d{1,2})$""")
    private val YEARLY_PC_REGEX = Regex("""^PCs_Y_(\d{4})$""")

    fun importSingleMpl(rawBytes: ByteArray, library: List<Track>): Pair<List<Track>, Int> {
        val plain = MusicoletCryptoHelper.decryptBlowfish(rawBytes) ?: return emptyList<Track>() to 0
        val paths = MusicoletCryptoHelper.parseMplJsonPaths(String(plain, Charsets.UTF_8))
        if (paths.isEmpty()) return emptyList<Track>() to 0
        val matcher = TrackLibraryMatcher(library)
        val matched = paths.mapNotNull { matcher.match(path = it) }
        return matched to paths.size
    }

    fun importBackupZip(
        context: Context,
        zipStream: InputStream,
        library: List<Track>
    ): RestoredBackupData? {
        val matcher = TrackLibraryMatcher(library)
        val rawMpls = LinkedHashMap<String, ByteArray>()
        var dbSongsLogBytes: ByteArray? = null
        val monthlyDbBytes = LinkedHashMap<Pair<Int, Int>, ByteArray>() // (year, month1Based)
        val yearlyDbBytes = LinkedHashMap<Int, ByteArray>()

        val readOk = runCatching {
            ZipInputStream(zipStream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name.substringAfterLast('/')
                        when {
                            name.endsWith(".mpl", ignoreCase = true) -> {
                                rawMpls[name.removeSuffix(".mpl").removeSuffix(".MPL")] = zis.readBytes()
                            }
                            name == "DB_SONGS_LOG" -> {
                                dbSongsLogBytes = zis.readBytes()
                            }
                            MONTHLY_PC_REGEX.matches(name) -> {
                                val m = MONTHLY_PC_REGEX.matchEntire(name)!!
                                val yr = m.groupValues[1].toIntOrNull()
                                val moZero = m.groupValues[2].toIntOrNull()
                                val bytes = zis.readBytes()
                                if (yr != null && moZero != null && moZero in 0..11 && bytes.size > 128) {
                                    monthlyDbBytes[yr to (moZero + 1)] = bytes
                                }
                            }
                            YEARLY_PC_REGEX.matches(name) -> {
                                val yr = YEARLY_PC_REGEX.matchEntire(name)!!.groupValues[1].toIntOrNull()
                                val bytes = zis.readBytes()
                                if (yr != null && bytes.size > 128) {
                                    yearlyDbBytes[yr] = bytes
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            true
        }.getOrDefault(false)

        if (!readOk) return null
        if (rawMpls.isEmpty() && dbSongsLogBytes == null && monthlyDbBytes.isEmpty() && yearlyDbBytes.isEmpty()) {
            return null
        }

        // 1. Parse playlists (*.mpl)
        val playlists = mutableListOf<BackupPlaylistEntry>()
        for ((plName, encBytes) in rawMpls) {
            val plain = MusicoletCryptoHelper.decryptBlowfish(encBytes) ?: continue
            val paths = MusicoletCryptoHelper.parseMplJsonPaths(String(plain, Charsets.UTF_8))
            val matched = paths.mapNotNull { matcher.match(path = it) }
            if (matched.isNotEmpty()) {
                playlists.add(BackupPlaylistEntry(name = plName, tracks = matched))
            }
        }

        // 2. Parse DB_SONGS_LOG (all-time play counts + full metadata lookup for PCs_M / PCs_Y)
        val songMetaByColPath = HashMap<String, MusicoletSongMeta>()
        val trackStats = mutableListOf<TrackStatsEntity>()

        dbSongsLogBytes?.let { enc ->
            withDecryptedSqlite(context, enc, "musicolet_songs_log.db") { db ->
                runCatching {
                    db.rawQuery(
                        """
                        SELECT COL_PATH, COL_LOGPATH, COL_TITLE, COL_ARTIST, COL_ALBUM,
                               COL_DURATION, COL_NUM_PLAYED, COL_LAST_PLAYED
                        FROM TABLE_SONGS
                        """.trimIndent(),
                        null
                    ).use { c ->
                        while (c.moveToNext()) {
                            val colPath = c.getString(0).orEmpty()
                            val logPath = c.getString(1).orEmpty()
                            val title = c.getString(2).orEmpty().takeIf { it.isNotBlank() && it != "<unknown>" }
                            val artist = c.getString(3).orEmpty().takeIf { it.isNotBlank() && it != "<unknown>" }
                            val album = c.getString(4).orEmpty().takeIf { it.isNotBlank() && it != "<unknown>" }
                            val durationMs = c.getLong(5).coerceAtLeast(0L)
                            val numPlayed = c.getInt(6).coerceAtLeast(0)
                            val lastPlayed = c.getLong(7).coerceAtLeast(0L)

                            val normPath = MusicoletCryptoHelper.normalizeMusicoletPath(
                                logPath.ifBlank { colPath }
                            )
                            val matched = matcher.match(
                                path = normPath,
                                title = title,
                                artist = artist
                            )
                            val resolvedTitle = matched?.title
                                ?: title
                                ?: normPath.substringAfterLast('/').substringBeforeLast('.').ifBlank { "Untitled" }
                            val resolvedArtist = matched?.artist ?: artist ?: "Unknown artist"
                            val resolvedAlbum = matched?.album ?: album ?: "Unknown album"
                            val resolvedFolder = matched?.folderName
                                ?: normPath.substringBeforeLast('/', "").substringAfterLast('/').ifBlank { "Music" }
                            val resolvedDuration = matched?.durationMs ?: durationMs.takeIf { it > 0L } ?: 180_000L

                            val meta = MusicoletSongMeta(
                                colPath = colPath,
                                normalizedPath = normPath,
                                title = resolvedTitle,
                                artist = resolvedArtist,
                                album = resolvedAlbum,
                                folderName = resolvedFolder,
                                durationMs = resolvedDuration,
                                numPlayed = numPlayed,
                                lastPlayed = lastPlayed,
                                matchedTrack = matched
                            )
                            if (colPath.isNotEmpty()) songMetaByColPath[colPath] = meta
                            if (normPath.isNotEmpty()) songMetaByColPath.putIfAbsent(normPath.lowercase(), meta)

                            if (matched != null && numPlayed > 0) {
                                trackStats.add(
                                    TrackStatsEntity(
                                        mediaStoreId = matched.id,
                                        playCount = numPlayed,
                                        lastPlayedAt = lastPlayed
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Parse monthly play counts (PCs_M_YYYY.m) & yearly play counts (PCs_Y_YYYY) into play_history
        val history = mutableListOf<PlayHistoryEntity>()
        val zone = ZoneId.systemDefault()
        val yearsWithMonthly = monthlyDbBytes.keys.map { it.first }.toSet()

        fun resolveSongMeta(colPath: String): MusicoletSongMeta {
            songMetaByColPath[colPath]?.let { return it }
            val norm = MusicoletCryptoHelper.normalizeMusicoletPath(colPath)
            songMetaByColPath[norm.lowercase()]?.let { return it }
            val matched = matcher.match(path = norm)
            return MusicoletSongMeta(
                colPath = colPath,
                normalizedPath = norm,
                title = matched?.title ?: norm.substringAfterLast('/').substringBeforeLast('.').ifBlank { "Untitled" },
                artist = matched?.artist ?: "Unknown artist",
                album = matched?.album ?: "Unknown album",
                folderName = matched?.folderName ?: norm.substringBeforeLast('/', "").substringAfterLast('/').ifBlank { "Music" },
                durationMs = matched?.durationMs ?: 180_000L,
                numPlayed = 0,
                lastPlayed = 0L,
                matchedTrack = matched
            )
        }

        for ((yearMonthPair, encBytes) in monthlyDbBytes) {
            val (year, month) = yearMonthPair
            val baseEpochMs = YearMonth.of(year, month).atDay(15).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            withDecryptedSqlite(context, encBytes, "musicolet_m_${year}_${month}.db") { db ->
                runCatching {
                    db.rawQuery("SELECT COL_PATH, COL_NUM_PLAYED FROM TABLE_SONGS WHERE COL_NUM_PLAYED > 0", null).use { c ->
                        while (c.moveToNext()) {
                            val colPath = c.getString(0).orEmpty()
                            val count = c.getInt(1).coerceIn(0, 500)
                            if (colPath.isEmpty() || count <= 0) continue
                            val meta = resolveSongMeta(colPath)
                            val pathHashOffset = (colPath.hashCode().toLong() and 0x7FFF) * 1000L
                            for (k in 0 until count) {
                                // Deterministic timestamp inside that exact month so re-imports deduplicate cleanly
                                val ts = baseEpochMs + pathHashOffset + k * 60_000L
                                history.add(
                                    PlayHistoryEntity(
                                        mediaStoreId = meta.matchedTrack?.id ?: 0L,
                                        title = meta.title,
                                        artist = meta.artist,
                                        album = meta.album,
                                        folderName = meta.folderName,
                                        durationMs = meta.durationMs,
                                        playedAt = ts,
                                        listenedMs = meta.durationMs,
                                        completed = true,
                                        separationMode = SeparationMode.FULL_MIX.name
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        for ((year, encBytes) in yearlyDbBytes) {
            if (year in yearsWithMonthly) continue
            val baseEpochMs = ZonedDateTime.of(year, 6, 15, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
            withDecryptedSqlite(context, encBytes, "musicolet_y_$year.db") { db ->
                runCatching {
                    db.rawQuery("SELECT COL_PATH, COL_NUM_PLAYED FROM TABLE_SONGS WHERE COL_NUM_PLAYED > 0", null).use { c ->
                        while (c.moveToNext()) {
                            val colPath = c.getString(0).orEmpty()
                            val count = c.getInt(1).coerceIn(0, 500)
                            if (colPath.isEmpty() || count <= 0) continue
                            val meta = resolveSongMeta(colPath)
                            val pathHashOffset = (colPath.hashCode().toLong() and 0x7FFF) * 1000L
                            for (k in 0 until count) {
                                val ts = baseEpochMs + pathHashOffset + k * 60_000L
                                history.add(
                                    PlayHistoryEntity(
                                        mediaStoreId = meta.matchedTrack?.id ?: 0L,
                                        title = meta.title,
                                        artist = meta.artist,
                                        album = meta.album,
                                        folderName = meta.folderName,
                                        durationMs = meta.durationMs,
                                        playedAt = ts,
                                        listenedMs = meta.durationMs,
                                        completed = true,
                                        separationMode = SeparationMode.FULL_MIX.name
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fallback: if a backup had DB_SONGS_LOG play counts but no PCs_M/PCs_Y history tables
        if (history.isEmpty() && songMetaByColPath.isNotEmpty()) {
            val uniqueMetas = songMetaByColPath.values.distinctBy { it.colPath.ifBlank { it.normalizedPath } }
            val fallbackNow = System.currentTimeMillis()
            for (meta in uniqueMetas) {
                val count = meta.numPlayed.coerceIn(0, 500)
                if (count <= 0) continue
                val anchor = if (meta.lastPlayed > 0L) meta.lastPlayed else fallbackNow
                for (k in 0 until count) {
                    history.add(
                        PlayHistoryEntity(
                            mediaStoreId = meta.matchedTrack?.id ?: 0L,
                            title = meta.title,
                            artist = meta.artist,
                            album = meta.album,
                            folderName = meta.folderName,
                            durationMs = meta.durationMs,
                            playedAt = (anchor - k * 60_000L).coerceAtLeast(1L),
                            listenedMs = meta.durationMs,
                            completed = true,
                            separationMode = SeparationMode.FULL_MIX.name
                        )
                    )
                }
            }
        }

        return RestoredBackupData(
            playlists = playlists,
            favoriteTrackIds = emptyList(),
            trackStats = trackStats,
            playHistory = history,
            settings = null
        )
    }

    private fun withDecryptedSqlite(
        context: Context,
        encrypted: ByteArray,
        tempName: String,
        block: (SQLiteDatabase) -> Unit
    ) {
        val plain = MusicoletCryptoHelper.decryptBlowfish(encrypted) ?: return
        if (plain.size < 16 || String(plain, 0, 15, Charsets.US_ASCII) != "SQLite format 3") return
        val tmpFile = File(context.cacheDir, tempName)
        try {
            tmpFile.writeBytes(plain)
            val db = SQLiteDatabase.openDatabase(tmpFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            try {
                block(db)
            } finally {
                runCatching { db.close() }
            }
        } catch (_: Exception) {
            // Skip unreadable entry cleanly
        } finally {
            runCatching { tmpFile.delete() }
            runCatching { File("${tmpFile.absolutePath}-journal").delete() }
        }
    }
}

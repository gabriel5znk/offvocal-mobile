package com.znk.offvocal.data.library

import com.znk.offvocal.data.db.PlayHistoryEntity
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.Track
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

enum class StatsPeriod {
    LAST_7_DAYS,
    BY_MONTH,
    BY_YEAR,
    ALL_TIME
}

data class TopTrackStat(
    val mediaStoreId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val playCount: Int,
    val totalListenedMs: Long
)

data class TopArtistStat(
    val artist: String,
    val playCount: Int,
    val totalListenedMs: Long
)

data class TopAlbumStat(
    val album: String,
    val artist: String,
    val sampleMediaStoreId: Long,
    val playCount: Int,
    val totalListenedMs: Long
)

data class ListeningRecap(
    val totalPlays: Int,
    val totalListenedMs: Long,
    val karaokeListenedMs: Long,
    val uniqueTracks: Int,
    val uniqueArtists: Int,
    val topTracks: List<TopTrackStat>,
    val topArtists: List<TopArtistStat>,
    val topAlbums: List<TopAlbumStat>
)

/**
 * Pure JVM listening recap aggregator and JSON/CSV exporter (zero external libraries).
 */
object StatsAggregator {
    fun availableYearMonths(
        history: List<PlayHistoryEntity>,
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<YearMonth> {
        val current = YearMonth.from(Instant.ofEpochMilli(nowMs).atZone(zone))
        val set = LinkedHashSet<YearMonth>()
        set.add(current)
        for (row in history) {
            set.add(YearMonth.from(Instant.ofEpochMilli(row.playedAt).atZone(zone)))
        }
        return set.sortedDescending()
    }

    fun availableYears(
        history: List<PlayHistoryEntity>,
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<Int> {
        val current = Instant.ofEpochMilli(nowMs).atZone(zone).year
        val set = LinkedHashSet<Int>()
        set.add(current)
        for (row in history) {
            set.add(Instant.ofEpochMilli(row.playedAt).atZone(zone).year)
        }
        return set.sortedDescending()
    }

    fun filterByMonth(
        history: List<PlayHistoryEntity>,
        yearMonth: YearMonth,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<PlayHistoryEntity> {
        val startMs = yearMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return history.filter { it.playedAt in startMs until endMs }
    }

    fun filterByYear(
        history: List<PlayHistoryEntity>,
        year: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<PlayHistoryEntity> {
        val startMs = ZonedDateTime.of(year, 1, 1, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        val endMs = ZonedDateTime.of(year + 1, 1, 1, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        return history.filter { it.playedAt in startMs until endMs }
    }

    fun filterByPeriod(
        history: List<PlayHistoryEntity>,
        period: StatsPeriod,
        nowMs: Long = System.currentTimeMillis(),
        selectedMonth: YearMonth? = null,
        selectedYear: Int? = null,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<PlayHistoryEntity> {
        return when (period) {
            StatsPeriod.LAST_7_DAYS -> {
                val cutoff = nowMs - 7L * 24L * 60L * 60L * 1000L
                history.filter { it.playedAt >= cutoff }
            }
            StatsPeriod.BY_MONTH -> {
                val ym = selectedMonth ?: YearMonth.from(Instant.ofEpochMilli(nowMs).atZone(zone))
                filterByMonth(history, ym, zone)
            }
            StatsPeriod.BY_YEAR -> {
                val yr = selectedYear ?: Instant.ofEpochMilli(nowMs).atZone(zone).year
                filterByYear(history, yr, zone)
            }
            StatsPeriod.ALL_TIME -> history
        }
    }

    fun computeRecap(
        history: List<PlayHistoryEntity>,
        period: StatsPeriod = StatsPeriod.ALL_TIME,
        nowMs: Long = System.currentTimeMillis(),
        selectedMonth: YearMonth? = null,
        selectedYear: Int? = null,
        zone: ZoneId = ZoneId.systemDefault()
    ): ListeningRecap {
        val scoped = filterByPeriod(history, period, nowMs, selectedMonth, selectedYear, zone)
        if (scoped.isEmpty()) {
            return ListeningRecap(
                totalPlays = 0,
                totalListenedMs = 0L,
                karaokeListenedMs = 0L,
                uniqueTracks = 0,
                uniqueArtists = 0,
                topTracks = emptyList(),
                topArtists = emptyList(),
                topAlbums = emptyList()
            )
        }

        val totalListenedMs = scoped.sumOf { it.listenedMs.coerceAtLeast(0L) }
        val karaokeListenedMs = scoped
            .filter { it.separationMode != SeparationMode.FULL_MIX.name }
            .sumOf { it.listenedMs.coerceAtLeast(0L) }

        val trackGroups = scoped.groupBy {
            "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}"
        }
        val topTracks = trackGroups.values.map { rows ->
            val latest = rows.maxByOrNull { it.playedAt } ?: rows.first()
            TopTrackStat(
                mediaStoreId = latest.mediaStoreId,
                title = latest.title,
                artist = latest.artist,
                album = latest.album,
                playCount = rows.size,
                totalListenedMs = rows.sumOf { it.listenedMs.coerceAtLeast(0L) }
            )
        }.sortedWith(compareByDescending<TopTrackStat> { it.playCount }.thenByDescending { it.totalListenedMs })
            .take(10)

        val artistGroups = scoped.groupBy { it.artist.trim().lowercase() }
        val topArtists = artistGroups.values.map { rows ->
            TopArtistStat(
                artist = rows.first().artist,
                playCount = rows.size,
                totalListenedMs = rows.sumOf { it.listenedMs.coerceAtLeast(0L) }
            )
        }.sortedWith(compareByDescending<TopArtistStat> { it.totalListenedMs }.thenByDescending { it.playCount })
            .take(10)

        val albumGroups = scoped.groupBy {
            "${it.album.trim().lowercase()}|${it.artist.trim().lowercase()}"
        }
        val topAlbums = albumGroups.values.map { rows ->
            val latest = rows.maxByOrNull { it.playedAt } ?: rows.first()
            TopAlbumStat(
                album = latest.album,
                artist = latest.artist,
                sampleMediaStoreId = latest.mediaStoreId,
                playCount = rows.size,
                totalListenedMs = rows.sumOf { it.listenedMs.coerceAtLeast(0L) }
            )
        }.sortedWith(compareByDescending<TopAlbumStat> { it.playCount }.thenByDescending { it.totalListenedMs })
            .take(6)

        return ListeningRecap(
            totalPlays = scoped.size,
            totalListenedMs = totalListenedMs,
            karaokeListenedMs = karaokeListenedMs,
            uniqueTracks = trackGroups.size,
            uniqueArtists = artistGroups.size,
            topTracks = topTracks,
            topArtists = topArtists,
            topAlbums = topAlbums
        )
    }

    /**
     * Minimum listened duration required before counting a playback session as a real play
     * (prevents 2-second skips from inflating stats and ruining recaps).
     */
    fun qualificationThresholdMs(trackDurationMs: Long): Long {
        if (trackDurationMs <= 0L) return 20_000L
        val halfTrack = (trackDurationMs * 0.5).toLong()
        return minOf(30_000L, halfTrack.coerceAtLeast(10_000L))
    }
}

object StatsExporter {
    private val ISO_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_INSTANT

    /**
     * Produces UTF-8 CSV (with BOM so Excel/Sheets handle Spanish diacritics cleanly).
     */
    fun toCsv(history: List<PlayHistoryEntity>): String {
        val sb = StringBuilder(history.size * 96 + 128)
        sb.append('\uFEFF')
        sb.append("played_at_utc,title,artist,album,folder,duration_sec,listened_sec,completed,mode\n")
        for (row in history) {
            val iso = ISO_FORMATTER.format(Instant.ofEpochMilli(row.playedAt))
            sb.append(csvField(iso)).append(',')
            sb.append(csvField(row.title)).append(',')
            sb.append(csvField(row.artist)).append(',')
            sb.append(csvField(row.album)).append(',')
            sb.append(csvField(row.folderName)).append(',')
            sb.append(row.durationMs / 1000L).append(',')
            sb.append(row.listenedMs / 1000L).append(',')
            sb.append(row.completed).append(',')
            sb.append(csvField(row.separationMode)).append('\n')
        }
        return sb.toString()
    }

    /**
     * Produces self-contained JSON with summary, top charts, favorites, and complete chronological log.
     */
    fun toJson(
        history: List<PlayHistoryEntity>,
        recap: ListeningRecap,
        favorites: List<Track>,
        appVersion: String,
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val sb = StringBuilder(history.size * 160 + 1024)
        sb.append("{\n")
        sb.append("  \"app\": \"OffVocal Mobile\",\n")
        sb.append("  \"appVersion\": ").append(jsonStr(appVersion)).append(",\n")
        sb.append("  \"exportedAt\": ").append(jsonStr(ISO_FORMATTER.format(Instant.ofEpochMilli(exportedAtMs)))).append(",\n")
        sb.append("  \"summary\": {\n")
        sb.append("    \"totalPlays\": ").append(recap.totalPlays).append(",\n")
        sb.append("    \"totalListenedMs\": ").append(recap.totalListenedMs).append(",\n")
        sb.append("    \"karaokeListenedMs\": ").append(recap.karaokeListenedMs).append(",\n")
        sb.append("    \"uniqueTracks\": ").append(recap.uniqueTracks).append(",\n")
        sb.append("    \"uniqueArtists\": ").append(recap.uniqueArtists).append("\n")
        sb.append("  },\n")

        sb.append("  \"topTracks\": [\n")
        recap.topTracks.forEachIndexed { idx, t ->
            sb.append("    {")
            sb.append("\"title\": ").append(jsonStr(t.title)).append(", ")
            sb.append("\"artist\": ").append(jsonStr(t.artist)).append(", ")
            sb.append("\"album\": ").append(jsonStr(t.album)).append(", ")
            sb.append("\"playCount\": ").append(t.playCount).append(", ")
            sb.append("\"totalListenedMs\": ").append(t.totalListenedMs)
            sb.append("}").append(if (idx < recap.topTracks.lastIndex) ",\n" else "\n")
        }
        sb.append("  ],\n")

        sb.append("  \"topArtists\": [\n")
        recap.topArtists.forEachIndexed { idx, a ->
            sb.append("    {")
            sb.append("\"artist\": ").append(jsonStr(a.artist)).append(", ")
            sb.append("\"playCount\": ").append(a.playCount).append(", ")
            sb.append("\"totalListenedMs\": ").append(a.totalListenedMs)
            sb.append("}").append(if (idx < recap.topArtists.lastIndex) ",\n" else "\n")
        }
        sb.append("  ],\n")

        sb.append("  \"favorites\": [\n")
        favorites.forEachIndexed { idx, fav ->
            sb.append("    {")
            sb.append("\"title\": ").append(jsonStr(fav.title)).append(", ")
            sb.append("\"artist\": ").append(jsonStr(fav.artist)).append(", ")
            sb.append("\"album\": ").append(jsonStr(fav.album))
            sb.append("}").append(if (idx < favorites.lastIndex) ",\n" else "\n")
        }
        sb.append("  ],\n")

        sb.append("  \"history\": [\n")
        history.forEachIndexed { idx, row ->
            val iso = ISO_FORMATTER.format(Instant.ofEpochMilli(row.playedAt))
            sb.append("    {")
            sb.append("\"playedAt\": ").append(jsonStr(iso)).append(", ")
            sb.append("\"playedAtMs\": ").append(row.playedAt).append(", ")
            sb.append("\"title\": ").append(jsonStr(row.title)).append(", ")
            sb.append("\"artist\": ").append(jsonStr(row.artist)).append(", ")
            sb.append("\"album\": ").append(jsonStr(row.album)).append(", ")
            sb.append("\"folder\": ").append(jsonStr(row.folderName)).append(", ")
            sb.append("\"durationMs\": ").append(row.durationMs).append(", ")
            sb.append("\"listenedMs\": ").append(row.listenedMs).append(", ")
            sb.append("\"completed\": ").append(row.completed).append(", ")
            sb.append("\"mode\": ").append(jsonStr(row.separationMode))
            sb.append("}").append(if (idx < history.lastIndex) ",\n" else "\n")
        }
        sb.append("  ]\n")
        sb.append("}\n")
        return sb.toString()
    }

    private fun csvField(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    private fun jsonStr(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u%04x".format(ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }
}

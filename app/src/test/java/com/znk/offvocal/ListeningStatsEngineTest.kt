package com.znk.offvocal

import com.znk.offvocal.data.db.PlayHistoryEntity
import com.znk.offvocal.data.library.StatsAggregator
import com.znk.offvocal.data.library.StatsExporter
import com.znk.offvocal.data.library.StatsPeriod
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningStatsEngineTest {

    @Test
    fun qualificationThreshold_preventsQuickSkipsWhileAllowingShortTracks() {
        assertEquals(30_000L, StatsAggregator.qualificationThresholdMs(210_000L))
        assertEquals(20_000L, StatsAggregator.qualificationThresholdMs(40_000L))
        assertEquals(10_000L, StatsAggregator.qualificationThresholdMs(12_000L))
    }

    @Test
    fun computeRecap_filtersByPeriodAndAggregatesTopStats() {
        val now = 1_800_000_000_000L
        val twoDaysAgo = now - 2L * 24 * 60 * 60 * 1000L
        val fortyDaysAgo = now - 40L * 24 * 60 * 60 * 1000L

        val history = listOf(
            PlayHistoryEntity(1, 10L, "Sol y sombra", "Delafé", "Estonosepara", "Pop", 250_000L, twoDaysAgo, 240_000L, true, SeparationMode.FULL_MIX.name),
            PlayHistoryEntity(2, 10L, "Sol y sombra", "Delafé", "Estonosepara", "Pop", 250_000L, twoDaysAgo + 300_000L, 200_000L, true, SeparationMode.INSTRUMENTAL.name),
            PlayHistoryEntity(3, 20L, "Un actor mejicano", "La Buena Vida", "Álbum", "Indie", 204_000L, fortyDaysAgo, 190_000L, true, SeparationMode.FULL_MIX.name)
        )

        val recent = StatsAggregator.computeRecap(history, StatsPeriod.LAST_7_DAYS, now)
        assertEquals(2, recent.totalPlays)
        assertEquals(440_000L, recent.totalListenedMs)
        assertEquals(200_000L, recent.karaokeListenedMs)
        assertEquals(1, recent.uniqueTracks)
        assertEquals("Sol y sombra", recent.topTracks.first().title)

        val all = StatsAggregator.computeRecap(history, StatsPeriod.ALL_TIME, now)
        assertEquals(3, all.totalPlays)
        assertEquals(2, all.uniqueArtists)
        assertEquals(2, all.topAlbums.size)

        val months = StatsAggregator.availableYearMonths(history, now)
        assertTrue(months.size >= 2)
        val monthRecap = StatsAggregator.computeRecap(history, StatsPeriod.BY_MONTH, now, selectedMonth = months.first())
        assertEquals(2, monthRecap.totalPlays)

        val years = StatsAggregator.availableYears(history, now)
        assertTrue(years.isNotEmpty())
        val yearRecap = StatsAggregator.computeRecap(history, StatsPeriod.BY_YEAR, now, selectedYear = years.first())
        assertTrue(yearRecap.totalPlays >= 2)
    }

    @Test
    fun exporters_escapeCsvAndJsonSafely() {
        val history = listOf(
            PlayHistoryEntity(
                id = 1,
                mediaStoreId = 55L,
                title = "Song, \"Live\" Edition",
                artist = "La Buena Vida",
                album = "Álbum",
                folderName = "Pop & Indie",
                durationMs = 180_000L,
                playedAt = 1_750_000_000_000L,
                listenedMs = 175_000L,
                completed = true,
                separationMode = SeparationMode.INSTRUMENTAL.name
            )
        )
        val csv = StatsExporter.toCsv(history)
        assertTrue(csv.startsWith("\uFEFFplayed_at_utc,"))
        assertTrue(csv.contains("\"Song, \"\"Live\"\" Edition\""))
        assertTrue(csv.contains("INSTRUMENTAL"))

        val recap = StatsAggregator.computeRecap(history, StatsPeriod.ALL_TIME)
        val fav = Track(55L, "content://audio/55", "Song, \"Live\" Edition", "La Buena Vida", "Álbum", 1L, 180_000L, "/Music", "Music", 0L, 0L)
        val json = StatsExporter.toJson(history, recap, listOf(fav), appVersion = "0.2.1")
        assertTrue(json.contains("\"appVersion\": \"0.2.1\""))
        assertTrue(json.contains("\\\"Live\\\""))
        assertTrue(json.contains("\"totalPlays\": 1"))
        assertTrue(json.contains("\"favorites\": ["))
        assertTrue(json.contains("\"history\": ["))
    }
}

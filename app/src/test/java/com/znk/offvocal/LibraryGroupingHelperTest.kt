package com.znk.offvocal

import com.znk.offvocal.data.library.LibraryGroupingHelper
import com.znk.offvocal.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LibraryGroupingHelperTest {

    private fun sampleTrack(
        id: Long,
        title: String,
        artist: String,
        album: String,
        albumId: Long,
        albumArtist: String = "",
        trackNumber: Int = 0
    ) = Track(
        id = id,
        uri = "content://media/external/audio/media/$id",
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = 200_000L,
        folderPath = "/storage/emulated/0/Music/$artist",
        folderName = artist,
        dateAddedSec = 1000L,
        sizeBytes = 4_000_000L,
        albumArtist = albumArtist,
        trackNumber = trackNumber
    )

    @Test
    fun groupByAlbum_doesNotMergeCollidingMediaStoreAlbumIds() {
        // Reproduces real Android MediaStore collision: "Álbum" (La Buena Vida) vs "The Album" (ABBA)
        val laBuenaVida = sampleTrack(
            id = 101L,
            title = "Un actor mejicano",
            artist = "La Buena Vida",
            album = "Álbum",
            albumId = 999L
        )
        val abba = sampleTrack(
            id = 202L,
            title = "Take a Chance on Me",
            artist = "ABBA",
            album = "The Album",
            albumId = 999L
        )

        val albums = LibraryGroupingHelper.groupByAlbum(listOf(laBuenaVida, abba))
        assertEquals(2, albums.size)
        assertNotEquals(albums[0].key, albums[1].key)
        assertNotEquals(albums[0].coverArtRequest.trackUri, albums[1].coverArtRequest.trackUri)
    }

    @Test
    fun groupByAlbum_sortsByDiscAndTrackNumberWhenPresent() {
        val t3 = sampleTrack(id = 3, title = "C", artist = "Band", album = "LP", albumId = 1, trackNumber = 2001)
        val t1 = sampleTrack(id = 1, title = "Z", artist = "Band", album = "LP", albumId = 1, trackNumber = 1001)
        val t2 = sampleTrack(id = 2, title = "A", artist = "Band", album = "LP", albumId = 1, trackNumber = 1002)

        val albums = LibraryGroupingHelper.groupByAlbum(listOf(t3, t2, t1))
        assertEquals(1, albums.size)
        assertEquals(listOf(1L, 2L, 3L), albums.first().tracks.map { it.id })
    }

    @Test
    fun groupByAlbum_keepsCompilationTogetherViaAlbumArtist() {
        val a = sampleTrack(id = 1, title = "One", artist = "Singer A", album = "OST", albumId = 5, albumArtist = "Various Artists")
        val b = sampleTrack(id = 2, title = "Two", artist = "Singer B", album = "OST", albumId = 5, albumArtist = "Various Artists")

        val albums = LibraryGroupingHelper.groupByAlbum(listOf(a, b))
        assertEquals(1, albums.size)
        assertEquals(2, albums.first().tracks.size)
    }
}

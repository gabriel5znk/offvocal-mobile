package com.znk.offvocal

import com.znk.offvocal.data.library.ArtistSplitter
import com.znk.offvocal.data.library.LibraryGroupingHelper
import com.znk.offvocal.data.library.M3uCodec
import com.znk.offvocal.data.library.MusicoletCryptoHelper
import com.znk.offvocal.domain.model.KaraokePreferences
import com.znk.offvocal.domain.model.SeparationMode
import com.znk.offvocal.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class BackupAndMultiArtistTest {

    private fun track(
        id: Long,
        title: String,
        artist: String,
        path: String
    ) = Track(
        id = id,
        uri = "content://media/external/audio/media/$id",
        title = title,
        artist = artist,
        album = "Test Album",
        albumId = 1L,
        durationMs = 210_000L,
        folderPath = path.substringBeforeLast('/'),
        folderName = path.substringBeforeLast('/').substringAfterLast('/'),
        dateAddedSec = 1000L,
        sizeBytes = 4_000_000L,
        filePath = path
    )

    @Test
    fun artistSplitter_splitsCollaborationsWithoutBreakingBandNames() {
        // Must preserve Spanish "y" and "&" inside band names
        assertEquals(
            listOf("Delafé y las Flores Azules"),
            ArtistSplitter.splitArtists("Delafé y las Flores Azules", enabled = true)
        )
        assertEquals(
            listOf("Simon & Garfunkel"),
            ArtistSplitter.splitArtists("Simon & Garfunkel", enabled = true)
        )
        // Must cleanly split standard multi-artist separators
        assertEquals(
            listOf("Daft Punk", "Pharrell Williams"),
            ArtistSplitter.splitArtists("Daft Punk feat. Pharrell Williams", enabled = true)
        )
        assertEquals(
            listOf("Shakira", "Bizarrap"),
            ArtistSplitter.splitArtists("Shakira, Bizarrap", enabled = true)
        )
        assertEquals(
            listOf("Artist A", "Artist B", "Artist C"),
            ArtistSplitter.splitArtists("Artist A; Artist B / Artist C", enabled = true)
        )
        // Disabled mode keeps original string verbatim
        assertEquals(
            listOf("Shakira, Bizarrap"),
            ArtistSplitter.splitArtists("Shakira, Bizarrap", enabled = false)
        )
    }

    @Test
    fun groupByArtist_indexesMultiArtistTrackUnderEachArtist() {
        val collab = track(1L, "Get Lucky", "Daft Punk feat. Pharrell Williams", "/Music/Daft/get_lucky.mp3")
        val solo = track(2L, "One More Time", "Daft Punk", "/Music/Daft/one_more_time.mp3")

        val groups = LibraryGroupingHelper.groupByArtist(listOf(collab, solo), splitMultiArtists = true)
        assertEquals(2, groups.size)
        val daft = groups.first { it.name == "Daft Punk" }
        val pharrell = groups.first { it.name == "Pharrell Williams" }
        assertEquals(2, daft.tracks.size)
        assertEquals(1, pharrell.tracks.size)
    }

    @Test
    fun m3uCodec_exportsAndMatchesAcrossRelativePathsAndExtInf() {
        val t1 = track(10L, "Un actor mejicano", "La Buena Vida", "/storage/emulated/0/Music/Indie/un_actor_mejicano.mp3")
        val t2 = track(20L, "Sol y sombra", "Delafé y las Flores Azules", "/storage/emulated/0/Music/Pop/sol_y_sombra.mp3")

        val exported = M3uCodec.exportM3u(listOf(t1, t2))
        assertTrue(exported.startsWith("#EXTM3U"))
        assertTrue(exported.contains("#EXTINF:210,La Buena Vida - Un actor mejicano"))

        // Simulate M3U exported from another device/Windows path or Musicolet
        val externalM3u = """
            #EXTM3U
            #EXTINF:210,La Buena Vida - Un actor mejicano
            C:\Users\Gabriel\Music\Indie\un_actor_mejicano.mp3
            #EXTINF:210,Delafé y las Flores Azules - Sol y sombra
            /sdcard/OtherFolder/renamed_file.mp3
        """.trimIndent()

        val parsed = M3uCodec.parseM3u(externalM3u)
        assertEquals(2, parsed.size)
        val matched = M3uCodec.matchTracks(parsed, listOf(t1, t2))
        assertEquals(listOf(10L, 20L), matched.map { it.id })
    }

    @Test
    fun musicoletCryptoHelper_decryptsBlowfishAndNormalizesSafPaths() {
        val sampleJson = """{"S_P":["content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2FPop%2FSol%20y%20sombra.mp3"]}"""
        val cipher = Cipher.getInstance("Blowfish/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec("JSTMUSIC_2".toByteArray(Charsets.UTF_8), "Blowfish"))
        val encrypted = cipher.doFinal(sampleJson.toByteArray(Charsets.UTF_8))

        val decrypted = MusicoletCryptoHelper.decryptBlowfish(encrypted)
        assertNotNull(decrypted)
        assertEquals(sampleJson, String(decrypted!!, Charsets.UTF_8))

        val safPath = "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2FRock%20Espa%C3%B1ol%2Fcanci%C3%B3n.mp3"
        assertEquals(
            "/storage/emulated/0/Music/Rock Español/canción.mp3",
            MusicoletCryptoHelper.normalizeMusicoletPath(safPath)
        )
        assertEquals(
            "/storage/emulated/0/Music/Indie/un_actor_mejicano.mp3",
            MusicoletCryptoHelper.normalizeMusicoletPath("Storage/primary/Music/Indie/un_actor_mejicano.mp3")
        )
    }

    @Test
    fun defaultPreferences_startInOriginalMode() {
        assertEquals(SeparationMode.FULL_MIX, KaraokePreferences().mode)
    }
}

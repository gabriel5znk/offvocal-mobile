package com.znk.offvocal.data.library

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.znk.offvocal.R
import com.znk.offvocal.domain.model.AlbumGroup
import com.znk.offvocal.domain.model.AppLanguage
import com.znk.offvocal.domain.model.ArtistGroup
import com.znk.offvocal.domain.model.FolderGroup
import com.znk.offvocal.domain.model.Track
import com.znk.offvocal.i18n.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Splits multi-artist tags (e.g., "Artist A, Artist B", "A feat. B", "A; B", "A / B")
 * while keeping band names with "y" or "&" (e.g., "Delafé y las Flores Azules", "Simon & Garfunkel") intact.
 */
object ArtistSplitter {
    private val DELIMITER_REGEX = Regex(
        """\s*(?:;|/|,(?!\s*(?:Jr\.?|Sr\.?|Inc\.?)\b))\s*|\s+(?:feat\.?|ft\.?|featuring|vs\.?)\s+""",
        RegexOption.IGNORE_CASE
    )

    fun splitArtists(rawArtist: String, enabled: Boolean): List<String> {
        val trimmed = rawArtist.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (!enabled) return listOf(trimmed)

        val parts = trimmed.split(DELIMITER_REGEX)
            .map { it.trim().trim('(', ')', '[', ']') }
            .filter { it.isNotEmpty() }

        if (parts.isEmpty()) return listOf(trimmed)
        val seen = HashSet<String>(parts.size)
        val result = ArrayList<String>(parts.size)
        for (p in parts) {
            if (seen.add(p.lowercase())) {
                result.add(p)
            }
        }
        return result
    }
}

/**
 * Pure grouping helper kept free of Android framework calls so album collision cases
 * (like "Álbum" by La Buena Vida vs "The Album" by ABBA) and multi-artist splitting can be unit-tested on JVM.
 */
object LibraryGroupingHelper {
    fun groupByFolder(tracks: List<Track>): List<FolderGroup> {
        return tracks
            .groupBy { it.folderPath }
            .map { (path, groupTracks) ->
                FolderGroup(
                    path = path,
                    name = groupTracks.first().folderName,
                    tracks = groupTracks.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun groupByAlbum(tracks: List<Track>): List<AlbumGroup> {
        return tracks
            .groupBy { albumGroupKey(it) }
            .map { (key, groupTracks) ->
                val sortedTracks = sortAlbumTracks(groupTracks)
                val rep = sortedTracks.first()
                val displayArtist = rep.albumArtist
                    .takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: rep.artist
                AlbumGroup(
                    key = key,
                    id = rep.albumId,
                    name = rep.album,
                    artist = displayArtist,
                    tracks = sortedTracks
                )
            }
            .sortedWith(compareBy({ it.name.lowercase() }, { it.artist.lowercase() }))
    }

    fun groupByArtist(tracks: List<Track>, splitMultiArtists: Boolean = true): List<ArtistGroup> {
        val bucketDisplay = LinkedHashMap<String, String>()
        val bucketTracks = LinkedHashMap<String, MutableList<Track>>()

        for (track in tracks) {
            val names = ArtistSplitter.splitArtists(track.artist, splitMultiArtists)
            for (name in names) {
                val key = name.lowercase()
                bucketDisplay.putIfAbsent(key, name)
                bucketTracks.getOrPut(key) { mutableListOf() }.add(track)
            }
        }

        return bucketTracks.entries
            .map { (key, groupTracks) ->
                ArtistGroup(
                    name = bucketDisplay[key] ?: key,
                    tracks = groupTracks.distinctBy { it.id }.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun albumGroupKey(track: Track): String {
        val albumNorm = track.album.trim().lowercase()
        val effectiveArtist = track.albumArtist
            .takeIf { it.isNotBlank() && it != "<unknown>" }
            ?: track.artist
        val artistNorm = effectiveArtist.trim().lowercase()
        return "$albumNorm|$artistNorm"
    }

    private fun sortAlbumTracks(tracks: List<Track>): List<Track> {
        val hasTrackNumbers = tracks.any { it.trackNumber > 0 }
        if (!hasTrackNumbers) {
            return tracks.sortedBy { it.title.lowercase() }
        }
        return tracks.sortedWith(
            compareBy<Track>(
                { if (it.trackNumber <= 0) Int.MAX_VALUE else it.trackNumber / 1000 },
                { if (it.trackNumber <= 0) Int.MAX_VALUE else it.trackNumber % 1000 },
                { it.title.lowercase() }
            )
        )
    }
}

class MediaStoreRepository(private val context: Context) {

    suspend fun loadTracks(
        minDurationSec: Int = 15,
        language: AppLanguage = AppLanguage.SYSTEM
    ): List<Track> = withContext(Dispatchers.IO) {
        val localizedContext = LocaleHelper.applyLanguage(context, language)
        val untitledLabel = localizedContext.getString(R.string.metadata_untitled)
        val unknownArtistLabel = localizedContext.getString(R.string.metadata_unknown_artist)
        val unknownAlbumLabel = localizedContext.getString(R.string.metadata_unknown_album)
        val rootFolderLabel = localizedContext.getString(R.string.metadata_root_folder)
        val tracks = mutableListOf<Track>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.IS_MUSIC,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projectionList.add(MediaStore.Audio.Media.ALBUM_ARTIST)
        }

        val minDurationMs = minDurationSec * 1000L
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(minDurationMs.toString())
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        try {
            context.contentResolver.query(
                collection,
                projectionList.toTypedArray(),
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val albumArtistCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.trim()?.takeIf { it.isNotBlank() } ?: untitledLabel
                    val artist = cursor.getString(artistCol)?.trim()
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: unknownArtistLabel
                    val album = cursor.getString(albumCol)?.trim()
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: unknownAlbumLabel
                    val albumId = cursor.getLong(albumIdCol)
                    val duration = cursor.getLong(durationCol)
                    val path = cursor.getString(dataCol) ?: ""
                    val parentFile = if (path.isNotBlank()) File(path).parentFile else null
                    val folderPath = parentFile?.absolutePath ?: "/"
                    val folderName = parentFile?.name?.takeIf { it.isNotBlank() } ?: rootFolderLabel
                    val dateAdded = cursor.getLong(dateCol)
                    val size = cursor.getLong(sizeCol)
                    val trackNum = if (trackCol >= 0) cursor.getInt(trackCol) else 0
                    val year = if (yearCol >= 0) cursor.getInt(yearCol) else 0
                    val albumArtist = if (albumArtistCol >= 0) {
                        cursor.getString(albumArtistCol)?.trim()
                            ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: ""
                    } else {
                        ""
                    }
                    val uri = ContentUris.withAppendedId(collection, id).toString()

                    tracks.add(
                        Track(
                            id = id,
                            uri = uri,
                            title = title,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            durationMs = duration,
                            folderPath = folderPath,
                            folderName = folderName,
                            dateAddedSec = dateAdded,
                            sizeBytes = size,
                            albumArtist = albumArtist,
                            trackNumber = trackNum,
                            year = year,
                            filePath = path
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }

        tracks
    }

    fun groupByFolder(tracks: List<Track>): List<FolderGroup> = LibraryGroupingHelper.groupByFolder(tracks)
    fun groupByAlbum(tracks: List<Track>): List<AlbumGroup> = LibraryGroupingHelper.groupByAlbum(tracks)
    fun groupByArtist(tracks: List<Track>, splitMultiArtists: Boolean = true): List<ArtistGroup> =
        LibraryGroupingHelper.groupByArtist(tracks, splitMultiArtists)
}

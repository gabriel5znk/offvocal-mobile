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

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.IS_MUSIC
        )

        val minDurationMs = minDurationSec * 1000L
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(minDurationMs.toString())
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        try {
            context.contentResolver.query(
                collection,
                projection,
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

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: untitledLabel
                    val artist = cursor.getString(artistCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: unknownArtistLabel
                    val album = cursor.getString(albumCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: unknownAlbumLabel
                    val albumId = cursor.getLong(albumIdCol)
                    val duration = cursor.getLong(durationCol)
                    val path = cursor.getString(dataCol) ?: ""
                    val parentFile = if (path.isNotBlank()) File(path).parentFile else null
                    val folderPath = parentFile?.absolutePath ?: "/"
                    val folderName = parentFile?.name?.takeIf { it.isNotBlank() } ?: rootFolderLabel
                    val dateAdded = cursor.getLong(dateCol)
                    val size = cursor.getLong(sizeCol)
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
                            sizeBytes = size
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }

        tracks
    }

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
            .groupBy { it.albumId }
            .map { (albumId, groupTracks) ->
                AlbumGroup(
                    id = albumId,
                    name = groupTracks.first().album,
                    artist = groupTracks.first().artist,
                    tracks = groupTracks.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun groupByArtist(tracks: List<Track>): List<ArtistGroup> {
        return tracks
            .groupBy { it.artist }
            .map { (artist, groupTracks) ->
                ArtistGroup(
                    name = artist,
                    tracks = groupTracks.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }
    }
}

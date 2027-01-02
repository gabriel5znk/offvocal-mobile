package com.znk.offvocal

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.znk.offvocal.audio.pipeline.PlaybackController
import com.znk.offvocal.data.db.OffVocalDatabase
import com.znk.offvocal.data.db.PlayHistoryEntity
import com.znk.offvocal.data.library.MediaStoreRepository
import com.znk.offvocal.data.library.PlaylistRepository
import com.znk.offvocal.data.library.TrackArtKeyer
import com.znk.offvocal.data.library.TrackArtworkFetcher
import com.znk.offvocal.data.models.ModelManager
import com.znk.offvocal.data.prefs.PreferencesRepository
import com.znk.offvocal.domain.queue.QueueManager

class OffVocalApp : Application(), ImageLoaderFactory {
    lateinit var database: OffVocalDatabase
        private set
    lateinit var mediaStoreRepository: MediaStoreRepository
        private set
    lateinit var playlistRepository: PlaylistRepository
        private set
    lateinit var queueManager: QueueManager
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var modelManager: ModelManager
        private set
    lateinit var playbackController: PlaybackController
        private set

    override fun onCreate() {
        super.onCreate()
        database = OffVocalDatabase.getInstance(this)
        mediaStoreRepository = MediaStoreRepository(this)
        playlistRepository = PlaylistRepository(database.playlistDao())
        queueManager = QueueManager(database.queueDao())
        preferencesRepository = PreferencesRepository(this)
        modelManager = ModelManager(this)
        playbackController = PlaybackController(
            context = this,
            queueManager = queueManager,
            modelManager = modelManager,
            onPlayQualified = { track ->
                database.libraryMetaDao().recordTrackPlayed(track.id, System.currentTimeMillis())
            },
            onSessionCompleted = { session ->
                database.libraryMetaDao().insertPlayHistory(
                    PlayHistoryEntity(
                        mediaStoreId = session.track.id,
                        title = session.track.title,
                        artist = session.track.artist,
                        album = session.track.album,
                        folderName = session.track.folderName,
                        durationMs = session.track.durationMs,
                        playedAt = session.startedAtMs,
                        listenedMs = session.listenedMs,
                        completed = session.completed,
                        separationMode = session.dominantMode.name
                    )
                )
            }
        )
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(TrackArtKeyer())
                add(TrackArtworkFetcher.Factory(this@OffVocalApp))
            }
            .crossfade(false)
            .build()
    }
}

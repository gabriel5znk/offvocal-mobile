package com.znk.offvocal

import android.app.Application
import com.znk.offvocal.audio.pipeline.PlaybackController
import com.znk.offvocal.data.db.OffVocalDatabase
import com.znk.offvocal.data.library.MediaStoreRepository
import com.znk.offvocal.data.library.PlaylistRepository
import com.znk.offvocal.data.models.ModelManager
import com.znk.offvocal.data.prefs.PreferencesRepository
import com.znk.offvocal.domain.queue.QueueManager

class OffVocalApp : Application() {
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
        playbackController = PlaybackController(this, queueManager, modelManager)
    }
}

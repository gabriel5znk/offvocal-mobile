package com.znk.offvocal.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        QueueEntity::class,
        QueueItemEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class OffVocalDatabase : RoomDatabase() {
    abstract fun queueDao(): QueueDao
    abstract fun playlistDao(): PlaylistDao

    companion object {
        @Volatile
        private var instance: OffVocalDatabase? = null

        fun getInstance(context: Context): OffVocalDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OffVocalDatabase::class.java,
                    "offvocal.db"
                ).build().also { instance = it }
            }
        }
    }
}

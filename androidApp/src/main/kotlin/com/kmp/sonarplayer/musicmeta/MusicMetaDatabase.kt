package com.kmp.sonarplayer.musicmeta

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Android-only Room database caching musicmeta song + author records. */
@Database(
    entities = [SongEntity::class, ArtistEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class MusicMetaDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun artistDao(): ArtistDao

    companion object {
        const val DATABASE_NAME = "musicmeta_cache.db"

        fun create(context: Context, name: String = DATABASE_NAME): MusicMetaDatabase =
            Room.databaseBuilder(context.applicationContext, MusicMetaDatabase::class.java, name)
                // No migrations: on version upgrade just drop the old database and recreate it.
                .fallbackToDestructiveMigration()
                .build()
    }
}

package com.kmp.sonarplayer.musicmeta

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface SongDao {
    @Query("SELECT * FROM songs WHERE queryKey = :queryKey LIMIT 1")
    suspend fun findByQueryKey(queryKey: String): SongEntity?

    @Upsert
    suspend fun upsert(song: SongEntity)

    @Query("SELECT * FROM songs WHERE artistName = :artistName ORDER BY fetchedAtMs DESC")
    suspend fun findByArtist(artistName: String): List<SongEntity>

    @Query("DELETE FROM songs")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM songs")
    suspend fun count(): Int
}

@Dao
interface ArtistDao {
    @Query("SELECT * FROM artists WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): ArtistEntity?

    @Upsert
    suspend fun upsert(artist: ArtistEntity)

    @Query("DELETE FROM artists")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM artists")
    suspend fun count(): Int
}

package com.nothing.music.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    fun observeAllSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs")
    suspend fun getAllSongsOnce(): List<SongEntity>

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun getSongById(id: Long): SongEntity?

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    suspend fun getSongsByIds(ids: List<Long>): List<SongEntity>

    @Query("SELECT * FROM songs WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 50")
    fun observeRecentlyPlayed(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE playCount > 0 ORDER BY playCount DESC LIMIT 30")
    fun observeMostPlayed(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY dateAddedSec DESC LIMIT 30")
    fun observeRecentlyAdded(): Flow<List<SongEntity>>

    @Upsert
    suspend fun upsertAll(songs: List<SongEntity>)

    @Upsert
    suspend fun upsert(song: SongEntity)

    @Query("DELETE FROM songs WHERE id NOT IN (:validIds)")
    suspend fun deleteMissing(validIds: List<Long>)

    @Query("DELETE FROM songs")
    suspend fun deleteAll()

    @Query("UPDATE songs SET isFavorite = :favorite WHERE id = :songId")
    suspend fun setFavorite(songId: Long, favorite: Boolean)

    @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedAt = :timestamp WHERE id = :songId")
    suspend fun incrementPlayCount(songId: Long, timestamp: Long)

    @Query("UPDATE songs SET skipCount = skipCount + 1, lastPlayedAt = :timestamp WHERE id = :songId")
    suspend fun incrementSkipCount(songId: Long, timestamp: Long)

    @Query("UPDATE songs SET isFavorite = 0")
    suspend fun clearAllFavorites()

    @Query("UPDATE songs SET playCount = :playCount, skipCount = :skipCount, lastPlayedAt = :lastPlayedAt WHERE id = :songId")
    suspend fun restoreEngagement(songId: Long, playCount: Int, skipCount: Int, lastPlayedAt: Long)
}

@Dao
interface PlaylistDao {
    @Query("""
        SELECT p.*, 
               COUNT(ps.songId) AS songCount, 
               COALESCE(SUM(s.durationMs), 0) AS totalDurationMs
        FROM playlists p
        LEFT JOIN playlist_songs ps ON p.id = ps.playlistId
        LEFT JOIN songs s ON ps.songId = s.id
        GROUP BY p.id
        ORDER BY p.sortOrder ASC, p.createdAt DESC
    """)
    fun observePlaylistsWithCounts(): Flow<List<PlaylistWithCount>>

    @Query("SELECT * FROM playlists ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    fun observePlaylist(playlistId: Long): Flow<PlaylistEntity?>

    @Query("""
        SELECT s.* FROM songs s
        INNER JOIN playlist_songs ps ON s.id = ps.songId
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.position ASC
    """)
    fun observePlaylistSongs(playlistId: Long): Flow<List<SongEntity>>

    @Query("""
        SELECT s.* FROM songs s
        INNER JOIN playlist_songs ps ON s.id = ps.songId
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.position ASC
    """)
    suspend fun getPlaylistSongsOnce(playlistId: Long): List<SongEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Update
    suspend fun updatePlaylists(playlists: List<PlaylistEntity>)

    @Delete
    suspend fun deletePlaylist(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRef(ref: PlaylistSongCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCrossRefs(refs: List<PlaylistSongCrossRef>)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun clearPlaylistSongs(playlistId: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun getMaxPosition(playlistId: Long): Int

    @Query("SELECT * FROM playlist_songs")
    suspend fun getAllCrossRefsOnce(): List<PlaylistSongCrossRef>

    @Query("DELETE FROM playlists")
    suspend fun deleteAllPlaylists()
}

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(entry: PlayHistoryEntity)

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC LIMIT 500")
    suspend fun getRecentHistory(): List<PlayHistoryEntity>

    @Insert
    suspend fun insertAll(entries: List<PlayHistoryEntity>)

    @Query("DELETE FROM play_history")
    suspend fun clearAll()
}

@Dao
interface LyricsDao {
    @Query("SELECT * FROM lyrics_cache WHERE songId = :songId")
    suspend fun getLyrics(songId: Long): LyricsCacheEntity?

    @Query("SELECT * FROM lyrics_cache WHERE songId = :songId")
    fun observeLyrics(songId: Long): Flow<LyricsCacheEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(lyrics: LyricsCacheEntity)

    @Query("DELETE FROM lyrics_cache WHERE songId = :songId")
    suspend fun delete(songId: Long)

    @Query("SELECT songId FROM lyrics_cache")
    suspend fun getCachedSongIds(): List<Long>

    @Query("SELECT * FROM lyrics_cache")
    fun observeAllLyrics(): Flow<List<LyricsCacheEntity>>

    @Query("SELECT * FROM lyrics_cache")
    suspend fun getAllLyricsOnce(): List<LyricsCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<LyricsCacheEntity>)

    @Query("DELETE FROM lyrics_cache")
    suspend fun clearAll()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 15")
    fun observeHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun delete(query: String)

    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC")
    suspend fun getHistoryOnce(): List<SearchHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SearchHistoryEntity>)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface DailyMixDao {
    @Query("SELECT * FROM daily_mixes ORDER BY mixIndex ASC")
    fun observeDailyMixes(): Flow<List<DailyMixEntity>>

    @Query("SELECT * FROM daily_mixes ORDER BY mixIndex ASC")
    suspend fun getDailyMixesOnce(): List<DailyMixEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceAll(mixes: List<DailyMixEntity>)

    @Query("DELETE FROM daily_mixes")
    suspend fun clearAll()
}

data class SongListeningSummary(
    val songId: Long,
    val totalListenedMs: Long,
    val totalPlays: Int
)

@Dao
interface ListeningEventDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: ListeningEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<ListeningEventEntity>)

    @Query("SELECT * FROM listening_events WHERE monthKey = :monthKey ORDER BY startTimestamp DESC")
    fun observeEventsForMonth(monthKey: String): Flow<List<ListeningEventEntity>>

    @Query("SELECT DISTINCT monthKey FROM listening_events ORDER BY monthKey DESC")
    fun observeAvailableMonths(): Flow<List<String>>

    @Query("SELECT * FROM listening_events ORDER BY startTimestamp DESC")
    suspend fun getAllEventsOnce(): List<ListeningEventEntity>

    @Query("SELECT songId, SUM(listenedMs) AS totalListenedMs, SUM(playCounted) AS totalPlays FROM listening_events GROUP BY songId")
    suspend fun getSongListeningSummaries(): List<SongListeningSummary>

    @Query("DELETE FROM listening_events")
    suspend fun clearAll()
}

@Dao
interface PinnedItemDao {
    @Query("SELECT * FROM pinned_items ORDER BY pinnedAt ASC LIMIT 6")
    fun observePins(): Flow<List<PinnedItemEntity>>

    @Query("SELECT COUNT(*) FROM pinned_items")
    suspend fun getPinCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pin: PinnedItemEntity)

    @Query("SELECT * FROM pinned_items ORDER BY pinnedAt ASC")
    suspend fun getAllPinsOnce(): List<PinnedItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(pins: List<PinnedItemEntity>)

    @Query("DELETE FROM pinned_items")
    suspend fun clearAll()

    @Query("DELETE FROM pinned_items WHERE pinKey = :pinKey")
    suspend fun delete(pinKey: String)
}

@Dao
interface ArtistCacheDao {
    @Query("SELECT * FROM artist_cache WHERE artistNameKey = :key")
    suspend fun getArtist(key: String): ArtistCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ArtistCacheEntity)

    @Query("SELECT * FROM artist_cache")
    suspend fun getAllArtistsOnce(): List<ArtistCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ArtistCacheEntity>)

    @Query("DELETE FROM artist_cache")
    suspend fun clearAll()
}

@Dao
interface SongAnalysisDao {
    @Query("SELECT * FROM song_analysis WHERE songId = :songId")
    suspend fun getAnalysis(songId: Long): SongAnalysisEntity?

    @Query("SELECT COUNT(*) FROM song_analysis")
    fun observeAnalyzedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(analysis: SongAnalysisEntity)

    @Query("DELETE FROM song_analysis")
    suspend fun clearAll()
}

@Dao
interface CanvasMappingDao {
    @Query("SELECT * FROM canvas_mappings WHERE songId = :songId LIMIT 1")
    fun observeBySongId(songId: Long): Flow<CanvasMappingEntity?>

    @Query("SELECT * FROM canvas_mappings WHERE songId = :songId LIMIT 1")
    suspend fun getBySongId(songId: Long): CanvasMappingEntity?

    @Query("SELECT * FROM canvas_mappings")
    fun observeAll(): Flow<List<CanvasMappingEntity>>

    @Query("SELECT * FROM canvas_mappings")
    suspend fun getAllOnce(): List<CanvasMappingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(mapping: CanvasMappingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(mappings: List<CanvasMappingEntity>)

    @Query("DELETE FROM canvas_mappings WHERE songId = :songId")
    suspend fun deleteBySongId(songId: Long)

    @Query("DELETE FROM canvas_mappings WHERE source = 'folder'")
    suspend fun clearFolderMatches()

    @Query("DELETE FROM canvas_mappings")
    suspend fun clearAll()
}

package com.nothing.music.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val albumArtist: String,
    val album: String,
    val albumId: Long,
    val genre: String,
    val year: Int,
    val trackNumber: Int,
    val durationMs: Long,
    val path: String,
    val uriString: String,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val folderPath: String,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val isFavorite: Boolean = false
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val coverUri: String? = null,
    val patternSeed: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("songId")]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: Long,
    val position: Int,
    val addedAt: Long = System.currentTimeMillis()
)

data class PlaylistWithCount(
    @Embedded val playlist: PlaylistEntity,
    val songCount: Int,
    val totalDurationMs: Long
)

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val songId: Long,
    val playedAt: Long,
    val durationPlayedMs: Long,
    val completed: Boolean,
    val skipped: Boolean
)

@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val songId: Long,
    val syncedLrc: String?,
    val plainLyrics: String?,
    val source: String,
    val fetchedAt: Long
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_mixes")
data class DailyMixEntity(
    @PrimaryKey val mixIndex: Int,
    val title: String,
    val subtitle: String,
    val dateKey: String,
    val songIdsCsv: String,
    val patternSeed: Int,
    val generatedAt: Long
)

@Entity(
    tableName = "listening_events",
    indices = [Index("monthKey"), Index("songId")]
)
data class ListeningEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val songId: Long,
    val startTimestamp: Long,
    val endTimestamp: Long,
    val listenedMs: Long,
    val mediaTimeMs: Long,
    val playCounted: Int,
    val titleSnapshot: String,
    val artistSnapshot: String,
    val albumSnapshot: String,
    val genreSnapshot: String,
    val albumIdSnapshot: Long,
    val monthKey: String
)

@Entity(tableName = "pinned_items")
data class PinnedItemEntity(
    @PrimaryKey val pinKey: String, // e.g. "SONG:123", "ALBUM:Name", "ARTIST:Name", "PLAYLIST:1"
    val itemType: String, // SONG, ALBUM, ARTIST, PLAYLIST
    val itemId: Long,
    val title: String,
    val subtitle: String,
    val albumId: Long,
    val pinnedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "artist_cache")
data class ArtistCacheEntity(
    @PrimaryKey val artistNameKey: String,
    val displayName: String,
    val imageUrl: String?,
    val localPath: String?,
    val fetchedAt: Long
)

@Entity(tableName = "song_analysis")
data class SongAnalysisEntity(
    @PrimaryKey val songId: Long,
    val fileModifiedMs: Long,
    val fileSizeBytes: Long,
    val bpm: Float,
    val beatOffsetMs: Long,
    val camelotKey: String,
    val energy: Float,
    val confidence: Float,
    val leadingSilenceMs: Long,
    val trailingSilenceMs: Long,
    val introEndMs: Long,
    val outroStartMs: Long,
    val isGaplessAlbum: Boolean,
    val analyzedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "canvas_mappings")
data class CanvasMappingEntity(
    @PrimaryKey val songId: Long,
    val videoUri: String,
    val source: String, // "manual" or "folder"
    val updatedAt: Long = System.currentTimeMillis()
)

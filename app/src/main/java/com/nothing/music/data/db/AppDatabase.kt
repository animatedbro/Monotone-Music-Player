package com.nothing.music.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        PlayHistoryEntity::class,
        LyricsCacheEntity::class,
        SearchHistoryEntity::class,
        DailyMixEntity::class,
        ListeningEventEntity::class,
        PinnedItemEntity::class,
        ArtistCacheEntity::class,
        SongAnalysisEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun historyDao(): HistoryDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun dailyMixDao(): DailyMixDao
    abstract fun listeningEventDao(): ListeningEventDao
    abstract fun pinnedItemDao(): PinnedItemDao
    abstract fun artistCacheDao(): ArtistCacheDao
    abstract fun songAnalysisDao(): SongAnalysisDao

    companion object {
        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "dot_audio_db"
            ).fallbackToDestructiveMigration().build()
        }
    }
}

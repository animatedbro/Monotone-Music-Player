package com.nothing.music.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
        SongAnalysisEntity::class,
        CanvasMappingEntity::class
    ],
    version = 6,
    exportSchema = true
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
    abstract fun canvasMappingDao(): CanvasMappingDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `search_history` (`query` TEXT NOT NULL, `searchedAt` INTEGER NOT NULL, PRIMARY KEY(`query`))"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `daily_mixes` (`mixIndex` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `songIdsCsv` TEXT NOT NULL, `generatedDate` TEXT NOT NULL, PRIMARY KEY(`mixIndex`))"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pinned_items` (`pinKey` TEXT NOT NULL, `itemType` TEXT NOT NULL, `itemId` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `albumId` INTEGER NOT NULL, `pinnedAt` INTEGER NOT NULL, PRIMARY KEY(`pinKey`))"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `song_analysis` (`songId` INTEGER NOT NULL, `fileModifiedMs` INTEGER NOT NULL, `fileSizeBytes` INTEGER NOT NULL, `bpm` REAL NOT NULL, `beatOffsetMs` INTEGER NOT NULL, `camelotKey` TEXT NOT NULL, `energy` REAL NOT NULL, `confidence` REAL NOT NULL, `leadingSilenceMs` INTEGER NOT NULL, `trailingSilenceMs` INTEGER NOT NULL, `introEndMs` INTEGER NOT NULL, `outroStartMs` INTEGER NOT NULL, `isGaplessAlbum` INTEGER NOT NULL, `analyzedAt` INTEGER NOT NULL, PRIMARY KEY(`songId`))"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `canvas_mappings` (`songId` INTEGER NOT NULL, `videoUri` TEXT NOT NULL, `source` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`songId`))"
                )
            }
        }

        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "dot_audio_db"
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6
                )
                .build()
        }
    }
}

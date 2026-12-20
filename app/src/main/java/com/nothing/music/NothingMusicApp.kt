package com.nothing.music

import android.app.Application
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.nothing.music.data.artwork.ArtworkRepository
import com.nothing.music.data.artwork.DeezerApi
import com.nothing.music.data.backup.BackupManager
import com.nothing.music.data.db.AppDatabase
import com.nothing.music.data.lyrics.LrcLibApi
import com.nothing.music.data.lyrics.LyricsRepository
import com.nothing.music.data.prefs.UserPreferences
import com.nothing.music.data.scanner.MediaScanner
import com.nothing.music.data.tags.TagEditor
import com.nothing.music.data.update.AppUpdateManager
import com.nothing.music.domain.DailyMixGenerator
import com.nothing.music.playback.PlayerController
import com.nothing.music.worker.DailyMixWorker

class AppContainer(app: Application) {
    val database = AppDatabase.create(app)
    val preferences = UserPreferences(app)
    val lrcLibApi = LrcLibApi.create()
    val deezerApi = DeezerApi.create()
    val artworkRepository = ArtworkRepository(app, database.artistCacheDao(), deezerApi)
    val lyricsRepository = LyricsRepository(database.lyricsDao(), lrcLibApi)
    val mediaScanner = MediaScanner(app, database.songDao(), preferences)
    val tagEditor = TagEditor(app, database.songDao(), database.lyricsDao())
    val backupManager = BackupManager(app, database, preferences)
    val dailyMixGenerator = DailyMixGenerator(database.songDao(), database.dailyMixDao(), database.listeningEventDao())
    val playerController = PlayerController(app, database.songDao(), preferences)
    val appUpdateManager = AppUpdateManager(app)
}

class NothingMusicApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        DailyMixWorker.scheduleMidnight(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.30)
                    .strongReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowHardware(true)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }
}

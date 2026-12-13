package com.nothing.music

import android.app.Application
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

class NothingMusicApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        DailyMixWorker.scheduleMidnight(this)
    }
}

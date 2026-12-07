package com.nothing.music.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.nothing.music.NothingMusicApp
import kotlinx.coroutines.delay

class BulkLyricsWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as NothingMusicApp
        val songs = app.container.database.songDao().getAllSongsOnce()
        val cachedIds = app.container.database.lyricsDao().getCachedSongIds().toSet()
        val pending = songs.filter { it.id !in cachedIds }
        val total = pending.size

        pending.forEachIndexed { idx, song ->
            if (isStopped) return Result.success()
            app.container.lyricsRepository.loadLyrics(song, allowNetwork = true)
            setProgress(workDataOf("done" to (idx + 1), "total" to total))
            delay(180L) // Polite rate-limiting to LRCLIB
        }
        return Result.success(workDataOf("done" to total, "total" to total))
    }

    companion object {
        const val WORK_NAME = "bulk_lyrics_fetch"

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<BulkLyricsWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }
    }
}

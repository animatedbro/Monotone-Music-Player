package com.nothing.music.worker

import android.content.Context
import android.os.Process
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nothing.music.NothingMusicApp
import com.nothing.music.domain.AutoMixAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AutoMixAnalysisWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        val app = applicationContext as NothingMusicApp
        val db = app.container.database
        val songs = db.songDao().getAllSongsOnce()

        for (song in songs) {
            if (isStopped) break
            val file = song.path.takeIf { it.isNotBlank() }?.let { File(it) }
            val modMs = file?.lastModified() ?: 0L
            val sizeBytes = file?.length() ?: 0L
            val existing = db.songAnalysisDao().getAnalysis(song.id)
            if (existing == null || existing.fileModifiedMs != modMs || existing.fileSizeBytes != sizeBytes) {
                val analyzed = AutoMixAnalyzer.analyzeAndBuildEntity(applicationContext, song)
                db.songAnalysisDao().upsert(analyzed)
            }
        }
        Result.success()
    }

    companion object {
        private const val WORK_NAME = "monotone_automix_analysis"

        fun enqueue(context: Context, replace: Boolean = false) {
            val req = OneTimeWorkRequestBuilder<AutoMixAnalysisWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                req
            )
        }
    }
}

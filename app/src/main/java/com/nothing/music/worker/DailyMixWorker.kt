package com.nothing.music.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nothing.music.NothingMusicApp
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class DailyMixWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as NothingMusicApp
        app.container.dailyMixGenerator.generateIfNeeded(force = true)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "daily_mix_midnight_refresh"

        fun scheduleMidnight(context: Context) {
            val now = LocalDateTime.now()
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
            val delayMinutes = Duration.between(now, nextMidnight).toMinutes().coerceAtLeast(1L)

            val request = PeriodicWorkRequestBuilder<DailyMixWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}

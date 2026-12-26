package com.nothing.music.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import androidx.glance.action.ActionParameters
import com.nothing.music.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object WidgetActions {
    val PARAM_SONG_ID = ActionParameters.Key<Long>("song_id")
    val PARAM_MONTHLY_TAB = ActionParameters.Key<Int>("monthly_tab")
}

private fun sendPlaybackAction(context: Context, actionStr: String, songId: Long = -1L) {
    val intent = Intent(context, PlaybackService::class.java).apply {
        action = actionStr
        if (songId > 0L) putExtra(PlaybackService.EXTRA_SONG_ID, songId)
    }
    runCatching {
        ContextCompat.startForegroundService(context, intent)
    }.onFailure {
        runCatching { context.startService(intent) }
    }
}

class PlayPauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        sendPlaybackAction(context, PlaybackService.ACTION_WIDGET_PLAY_PAUSE)
    }
}

class NextTrackAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        sendPlaybackAction(context, PlaybackService.ACTION_WIDGET_NEXT)
    }
}

class PrevTrackAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        sendPlaybackAction(context, PlaybackService.ACTION_WIDGET_PREV)
    }
}

class ToggleShuffleAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        sendPlaybackAction(context, PlaybackService.ACTION_WIDGET_TOGGLE_SHUFFLE)
    }
}

class CycleRepeatAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        sendPlaybackAction(context, PlaybackService.ACTION_WIDGET_CYCLE_REPEAT)
    }
}

class PlaySongAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val songId = parameters[WidgetActions.PARAM_SONG_ID] ?: -1L
        if (songId > 0L) {
            sendPlaybackAction(context, PlaybackService.ACTION_WIDGET_PLAY_SONG, songId)
        }
    }
}

class PlayFavoritesMixAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        sendPlaybackAction(context, PlaybackService.ACTION_WIDGET_PLAY_FAVORITES)
    }
}

class SwitchMonthlyTabAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val tab = parameters[WidgetActions.PARAM_MONTHLY_TAB] ?: 0
        val widgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(-1)
        if (widgetId != -1) {
            WidgetStateStore.setMonthlyTab(context, widgetId, tab)
        }
        MonthlyTopFiveWidget().update(context, glanceId)
    }
}

object WidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var lastProgressPushMs: Long = 0L

    fun pushPlaybackState(
        context: Context,
        songId: Long,
        title: String,
        artist: String,
        albumId: Long,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        shuffleEnabled: Boolean,
        repeatMode: Int,
        nextTitle: String = "",
        nextArtist: String = ""
    ) {
        WidgetStateStore.savePlayback(
            context = context,
            songId = songId,
            title = title,
            artist = artist,
            albumId = albumId,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            nextTitle = nextTitle,
            nextArtist = nextArtist
        )
        scope.launch {
            updatePlayerWidgets(context)
            runCatching { RecentlyPlayedWidget().updateAll(context) }
        }
    }

    // Legacy compatibility helper
    fun pushAll(context: Context, title: String, artist: String, isPlaying: Boolean, albumId: Long) {
        val prev = WidgetStateStore.loadPlayback(context)
        pushPlaybackState(
            context = context,
            songId = prev.songId,
            title = title,
            artist = artist,
            albumId = albumId,
            isPlaying = isPlaying,
            positionMs = prev.positionMs,
            durationMs = prev.durationMs,
            shuffleEnabled = prev.shuffleEnabled,
            repeatMode = prev.repeatMode,
            nextTitle = prev.nextTitle,
            nextArtist = prev.nextArtist
        )
    }

    fun pushProgressIfInteractive(context: Context, positionMs: Long, durationMs: Long) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null && !pm.isInteractive) return
        val now = System.currentTimeMillis()
        val intervalMs = WidgetStateStore.getProgressMode(context).intervalMs
        if (now - lastProgressPushMs < intervalMs) return
        lastProgressPushMs = now
        WidgetStateStore.saveProgressOnly(context, positionMs, durationMs)
        scope.launch {
            updateProgressWidgets(context)
        }
    }

    fun pushStatsChanged(context: Context) {
        scope.launch {
            runCatching { MonthlyTopFiveWidget().updateAll(context) }
            runCatching { ListeningTimeWidget().updateAll(context) }
            runCatching { RecentlyPlayedWidget().updateAll(context) }
        }
    }

    fun refreshAll(context: Context) {
        WidgetBitmapRenderer.clearCache()
        scope.launch {
            updatePlayerWidgets(context)
            runCatching { RecentlyPlayedWidget().updateAll(context) }
            runCatching { DailyFiveWidget().updateAll(context) }
            runCatching { MonthlyTopFiveWidget().updateAll(context) }
            runCatching { FavoritesMixWidget().updateAll(context) }
            runCatching { ListeningTimeWidget().updateAll(context) }
            runCatching { WrappedCountdownWidget().updateAll(context) }
        }
    }

    private suspend fun updatePlayerWidgets(context: Context) {
        runCatching { NowPlayingSmallWidget().updateAll(context) }
        runCatching { NowPlayingVinylWidget().updateAll(context) }
        runCatching { NowPlayingMediumWidget().updateAll(context) }
        runCatching { NowPlayingLargeWidget().updateAll(context) }
        runCatching { QuickControlsWidget().updateAll(context) }
    }

    private suspend fun updateProgressWidgets(context: Context) {
        runCatching { NowPlayingMediumWidget().updateAll(context) }
        runCatching { NowPlayingLargeWidget().updateAll(context) }
        runCatching { QuickControlsWidget().updateAll(context) }
    }
}

class WidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            WidgetUpdater.refreshAll(context)
        }
    }
}

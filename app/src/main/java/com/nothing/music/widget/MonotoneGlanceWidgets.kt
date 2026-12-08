package com.nothing.music.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.nothing.music.MainActivity
import com.nothing.music.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object WidgetStateStore {
    private const val PREF = "monotone_widget_state"
    private const val K_TITLE = "title"
    private const val K_ARTIST = "artist"
    private const val K_PLAYING = "playing"
    private const val K_ALBUM_ID = "album_id"

    fun save(context: Context, title: String, artist: String, isPlaying: Boolean, albumId: Long) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(K_TITLE, title)
            .putString(K_ARTIST, artist)
            .putBoolean(K_PLAYING, isPlaying)
            .putLong(K_ALBUM_ID, albumId)
            .apply()
    }

    fun load(context: Context): Quad {
        val p = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return Quad(
            p.getString(K_TITLE, "MONOTONE") ?: "MONOTONE",
            p.getString(K_ARTIST, "OFFLINE AUDIO") ?: "OFFLINE AUDIO",
            p.getBoolean(K_PLAYING, false),
            p.getLong(K_ALBUM_ID, 0L)
        )
    }

    fun loadDownsampledArt(context: Context, albumId: Long): Bitmap? {
        if (albumId <= 0L) return null
        return runCatching {
            val uri = Uri.parse("content://media/external/audio/albumart/$albumId")
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

    data class Quad(val title: String, val artist: String, val isPlaying: Boolean, val albumId: Long)
}

object WidgetUpdater {
    fun pushAll(context: Context, title: String, artist: String, isPlaying: Boolean, albumId: Long) {
        WidgetStateStore.save(context, title, artist, isPlaying, albumId)
        MonotoneWidgetProvider.pushUpdate(context, title, artist, isPlaying)
        CoroutineScope(Dispatchers.Main).launch {
            runCatching { MonotoneCompactGlanceWidget().updateAll(context) }
            runCatching { MonotoneSquareGlanceWidget().updateAll(context) }
            runCatching { MonotoneExpandedGlanceWidget().updateAll(context) }
        }
    }
}

class PlayPauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.startService(Intent(context, PlaybackService::class.java).apply {
            action = MonotoneWidgetProvider.ACTION_PLAY_PAUSE
        })
    }
}

class NextTrackAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.startService(Intent(context, PlaybackService::class.java).apply {
            action = MonotoneWidgetProvider.ACTION_NEXT
        })
    }
}

class PrevTrackAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.startService(Intent(context, PlaybackService::class.java).apply {
            action = MonotoneWidgetProvider.ACTION_PREV
        })
    }
}

// 1. Compact 4x1 Pill Widget
class MonotoneCompactGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val st = WidgetStateStore.load(context)
        val bmp = WidgetStateStore.loadDownsampledArt(context, st.albumId)
        provideContent {
            CompactWidgetContent(st, bmp)
        }
    }
}

@Composable
private fun CompactWidgetContent(st: WidgetStateStore.Quad, bmp: Bitmap?) {
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(Color(0xFF0A0A0A))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (bmp != null) {
            Image(
                provider = ImageProvider(bmp),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.size(40.dp).cornerRadius(10.dp)
            )
            Spacer(GlanceModifier.width(10.dp))
        }
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = st.title,
                maxLines = 1,
                style = TextStyle(color = ColorProvider(Color.White), fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            )
            Text(
                text = st.artist,
                maxLines = 1,
                style = TextStyle(color = ColorProvider(Color(0xFF9E9E9E)), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            )
        }
        Image(
            provider = ImageProvider(android.R.drawable.ic_media_previous),
            contentDescription = "Prev",
            modifier = GlanceModifier.size(32.dp).clickable(actionRunCallback<PrevTrackAction>())
        )
        Image(
            provider = ImageProvider(if (st.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play),
            contentDescription = "Play",
            modifier = GlanceModifier.size(36.dp).clickable(actionRunCallback<PlayPauseAction>())
        )
        Image(
            provider = ImageProvider(android.R.drawable.ic_media_next),
            contentDescription = "Next",
            modifier = GlanceModifier.size(32.dp).clickable(actionRunCallback<NextTrackAction>())
        )
    }
}

// 2. Square 2x2 Dot-Matrix Card Widget
class MonotoneSquareGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val st = WidgetStateStore.load(context)
        val bmp = WidgetStateStore.loadDownsampledArt(context, st.albumId)
        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(22.dp)
                    .background(Color(0xFF000000))
                    .padding(12.dp)
                    .clickable(actionStartActivity<MainActivity>())
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (bmp != null) {
                        Image(
                            provider = ImageProvider(bmp),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.size(56.dp).cornerRadius(12.dp)
                        )
                    } else {
                        Box(
                            modifier = GlanceModifier.size(56.dp).cornerRadius(12.dp).background(Color(0xFF1A1A1A)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("DOT", style = TextStyle(color = ColorProvider(Color.White), fontSize = 12.sp, fontFamily = FontFamily.Monospace))
                        }
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    Image(
                        provider = ImageProvider(if (st.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play),
                        contentDescription = "Play",
                        modifier = GlanceModifier.size(40.dp).clickable(actionRunCallback<PlayPauseAction>())
                    )
                }
                Spacer(GlanceModifier.defaultWeight())
                Column {
                    Text(st.title, maxLines = 1, style = TextStyle(color = ColorProvider(Color.White), fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace))
                    Text(st.artist, maxLines = 1, style = TextStyle(color = ColorProvider(Color(0xFF9E9E9E)), fontSize = 10.sp, fontFamily = FontFamily.Monospace))
                }
            }
        }
    }
}

// 3. Expanded 4x2 Full Player Widget
class MonotoneExpandedGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val st = WidgetStateStore.load(context)
        val bmp = WidgetStateStore.loadDownsampledArt(context, st.albumId)
        provideContent {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(24.dp)
                    .background(Color(0xFF0A0A0A))
                    .padding(14.dp)
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (bmp != null) {
                    Image(
                        provider = ImageProvider(bmp),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier.size(88.dp).cornerRadius(16.dp)
                    )
                } else {
                    Box(
                        modifier = GlanceModifier.size(88.dp).cornerRadius(16.dp).background(Color(0xFF181818)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("MONOTONE", style = TextStyle(color = ColorProvider(Color.White), fontSize = 11.sp, fontFamily = FontFamily.Monospace))
                    }
                }
                Spacer(GlanceModifier.width(14.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text("NOW PLAYING", style = TextStyle(color = ColorProvider(Color(0xFF777777)), fontSize = 9.sp, fontFamily = FontFamily.Monospace))
                    Spacer(GlanceModifier.height(2.dp))
                    Text(st.title, maxLines = 1, style = TextStyle(color = ColorProvider(Color.White), fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace))
                    Text(st.artist, maxLines = 1, style = TextStyle(color = ColorProvider(Color(0xFF9E9E9E)), fontSize = 11.sp, fontFamily = FontFamily.Monospace))
                    Spacer(GlanceModifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            provider = ImageProvider(android.R.drawable.ic_media_previous),
                            contentDescription = "Prev",
                            modifier = GlanceModifier.size(34.dp).clickable(actionRunCallback<PrevTrackAction>())
                        )
                        Spacer(GlanceModifier.width(12.dp))
                        Image(
                            provider = ImageProvider(if (st.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play),
                            contentDescription = "Play",
                            modifier = GlanceModifier.size(40.dp).clickable(actionRunCallback<PlayPauseAction>())
                        )
                        Spacer(GlanceModifier.width(12.dp))
                        Image(
                            provider = ImageProvider(android.R.drawable.ic_media_next),
                            contentDescription = "Next",
                            modifier = GlanceModifier.size(34.dp).clickable(actionRunCallback<NextTrackAction>())
                        )
                    }
                }
            }
        }
    }
}

class MonotoneCompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonotoneCompactGlanceWidget()
}

class MonotoneSquareWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonotoneSquareGlanceWidget()
}

class MonotoneExpandedWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonotoneExpandedGlanceWidget()
}

package com.nothing.music.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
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
import com.nothing.music.MainActivity
import com.nothing.music.data.db.SongEntity
import kotlin.math.min

private fun openRouteIntent(context: Context, route: String? = null): Intent {
    return Intent(context, MainActivity::class.java).apply {
        if (route != null) putExtra(MainActivity.EXTRA_OPEN_ROUTE, route)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
}

private suspend fun resolvePalette(context: Context, glanceId: GlanceId): Pair<Int, WidgetPalette> {
    val widgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(-1)
    val opt = if (widgetId != -1) WidgetStateStore.getWidgetTheme(context, widgetId) else WidgetStateStore.getDefaultTheme(context)
    return widgetId to WidgetThemeResolver.resolve(context, opt)
}

@Composable
private fun WidgetShell(
    palette: WidgetPalette,
    cornerDp: Float = 28f,
    paddingDp: Float = 14f,
    onClickIntent: Intent,
    content: @Composable () -> Unit
) {
    val bgMod = if (palette.isTransparent) {
        GlanceModifier
    } else {
        GlanceModifier.background(Color(palette.bgColorInt))
    }
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(cornerDp.dp)
            .then(bgMod)
            .padding(paddingDp.dp)
            .clickable(actionStartActivity(onClickIntent))
    ) {
        content()
    }
}

// 1. Now Playing Small (2x2)
class NowPlayingSmallWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (_, palette) = resolvePalette(context, id)
        val snap = WidgetStateStore.loadPlayback(context)
        val hasTrack = snap.title.isNotBlank()
        val artBmp = WidgetBitmapRenderer.renderHalftoneArt(context, if (hasTrack) snap.albumId else 0L, 84f, palette, 28)
        val labelBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            if (hasTrack) snap.title.uppercase() else "NOTHING PLAYING",
            12f,
            palette.fgColorInt,
            110f
        )
        val playBmp = WidgetBitmapRenderer.renderGlyph(
            context,
            if (snap.isPlaying) WidgetGlyph.PAUSE else WidgetGlyph.PLAY,
            26f,
            palette,
            active = false
        )
        val liveDotBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.LIVE_DOT, 8f, palette, active = snap.isPlaying)
        val openIntent = openRouteIntent(context, if (hasTrack) "now_playing" else null)

        provideContent {
            WidgetShell(palette = palette, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            provider = ImageProvider(artBmp),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.size(64.dp).cornerRadius(16.dp)
                        )
                        Spacer(GlanceModifier.defaultWeight())
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(
                                provider = ImageProvider(liveDotBmp),
                                contentDescription = null,
                                modifier = GlanceModifier.size(8.dp)
                            )
                            Spacer(GlanceModifier.height(6.dp))
                            Image(
                                provider = ImageProvider(playBmp),
                                contentDescription = "Play/Pause",
                                modifier = GlanceModifier.size(34.dp).clickable(actionRunCallback<PlayPauseAction>())
                            )
                        }
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    Image(
                        provider = ImageProvider(labelBmp),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier.fillMaxWidth().height(18.dp)
                    )
                }
            }
        }
    }
}

// 2. Now Playing Medium (4x2)
class NowPlayingMediumWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (_, palette) = resolvePalette(context, id)
        val snap = WidgetStateStore.loadPlayback(context)
        val hasTrack = snap.title.isNotBlank()
        val artBmp = WidgetBitmapRenderer.renderHalftoneArt(context, if (hasTrack) snap.albumId else 0L, 96f, palette, 30)
        val titleBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            if (hasTrack) snap.title.uppercase() else "NOTHING PLAYING",
            15f,
            palette.fgColorInt,
            180f
        )
        val artistBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            if (hasTrack) snap.artist.uppercase() else "TAP TO OPEN MONOTONE",
            10f,
            palette.secondaryColorInt,
            180f
        )
        val frac = if (hasTrack && snap.durationMs > 0L) snap.positionMs.toFloat() / snap.durationMs.toFloat() else 0f
        val progBmp = WidgetBitmapRenderer.renderDottedProgress(context, frac, 22, 176f, 10f, palette)
        val prevBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.PREV, 24f, palette)
        val playBmp = WidgetBitmapRenderer.renderGlyph(context, if (snap.isPlaying) WidgetGlyph.PAUSE else WidgetGlyph.PLAY, 28f, palette)
        val nextBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.NEXT, 24f, palette)
        val liveDotBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.LIVE_DOT, 7f, palette, active = snap.isPlaying)
        val openIntent = openRouteIntent(context, if (hasTrack) "now_playing" else null)

        provideContent {
            WidgetShell(palette = palette, onClickIntent = openIntent) {
                Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        provider = ImageProvider(artBmp),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier.size(92.dp).cornerRadius(18.dp)
                    )
                    Spacer(GlanceModifier.width(14.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(provider = ImageProvider(liveDotBmp), contentDescription = null, modifier = GlanceModifier.size(7.dp))
                            Spacer(GlanceModifier.width(6.dp))
                            Image(provider = ImageProvider(titleBmp), contentDescription = null, modifier = GlanceModifier.height(20.dp))
                        }
                        Spacer(GlanceModifier.height(2.dp))
                        Image(provider = ImageProvider(artistBmp), contentDescription = null, modifier = GlanceModifier.height(14.dp))
                        Spacer(GlanceModifier.height(8.dp))
                        Image(provider = ImageProvider(progBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(10.dp))
                        Spacer(GlanceModifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(provider = ImageProvider(prevBmp), contentDescription = "Prev", modifier = GlanceModifier.size(28.dp).clickable(actionRunCallback<PrevTrackAction>()))
                            Spacer(GlanceModifier.width(14.dp))
                            Image(provider = ImageProvider(playBmp), contentDescription = "Play", modifier = GlanceModifier.size(32.dp).clickable(actionRunCallback<PlayPauseAction>()))
                            Spacer(GlanceModifier.width(14.dp))
                            Image(provider = ImageProvider(nextBmp), contentDescription = "Next", modifier = GlanceModifier.size(28.dp).clickable(actionRunCallback<NextTrackAction>()))
                        }
                    }
                }
            }
        }
    }
}

// 3. Now Playing Large (4x4)
class NowPlayingLargeWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (_, palette) = resolvePalette(context, id)
        val snap = WidgetStateStore.loadPlayback(context)
        val hasTrack = snap.title.isNotBlank()
        val lyricOrNext = if (hasTrack) WidgetDataProvider.getActiveLyricOrNext(context, snap) else ""

        val artBmp = WidgetBitmapRenderer.renderHalftoneArt(context, if (hasTrack) snap.albumId else 0L, 144f, palette, 36)
        val titleBmp = WidgetBitmapRenderer.renderDotoText(context, if (hasTrack) snap.title.uppercase() else "NOTHING PLAYING", 17f, palette.fgColorInt, 240f, centered = true)
        val artistBmp = WidgetBitmapRenderer.renderDotoText(context, if (hasTrack) snap.artist.uppercase() else "OPEN MONOTONE TO PLAY", 11f, palette.secondaryColorInt, 240f, centered = true)
        val subLineBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            lyricOrNext.ifBlank { if (hasTrack) "NO SYNCED LYRICS" else "—" }.uppercase(),
            10f,
            if (lyricOrNext.startsWith("UP NEXT:")) palette.secondaryColorInt else palette.fgColorInt,
            240f,
            centered = true
        )
        val frac = if (hasTrack && snap.durationMs > 0L) snap.positionMs.toFloat() / snap.durationMs.toFloat() else 0f
        val progBmp = WidgetBitmapRenderer.renderDottedProgress(context, frac, 30, 240f, 12f, palette)

        val shufBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.SHUFFLE, 22f, palette, active = snap.shuffleEnabled)
        val prevBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.PREV, 26f, palette)
        val playBmp = WidgetBitmapRenderer.renderGlyph(context, if (snap.isPlaying) WidgetGlyph.PAUSE else WidgetGlyph.PLAY, 34f, palette)
        val nextBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.NEXT, 26f, palette)
        val repGlyph = when (snap.repeatMode) {
            1 -> WidgetGlyph.REPEAT_ALL
            2 -> WidgetGlyph.REPEAT_ONE
            else -> WidgetGlyph.REPEAT_OFF
        }
        val repBmp = WidgetBitmapRenderer.renderGlyph(context, repGlyph, 22f, palette, active = snap.repeatMode != 0)
        val openIntent = openRouteIntent(context, if (hasTrack) "now_playing" else null)

        provideContent {
            WidgetShell(palette = palette, paddingDp = 16f, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        provider = ImageProvider(artBmp),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier.size(136.dp).cornerRadius(22.dp)
                    )
                    Spacer(GlanceModifier.height(10.dp))
                    Image(provider = ImageProvider(titleBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(22.dp))
                    Spacer(GlanceModifier.height(2.dp))
                    Image(provider = ImageProvider(artistBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(15.dp))
                    Spacer(GlanceModifier.height(6.dp))
                    Image(provider = ImageProvider(subLineBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(15.dp))
                    Spacer(GlanceModifier.defaultWeight())
                    Image(provider = ImageProvider(progBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(12.dp))
                    Spacer(GlanceModifier.height(10.dp))
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(shufBmp), contentDescription = "Shuffle", modifier = GlanceModifier.size(26.dp).clickable(actionRunCallback<ToggleShuffleAction>()))
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(prevBmp), contentDescription = "Prev", modifier = GlanceModifier.size(30.dp).clickable(actionRunCallback<PrevTrackAction>()))
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(playBmp), contentDescription = "Play", modifier = GlanceModifier.size(38.dp).clickable(actionRunCallback<PlayPauseAction>()))
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(nextBmp), contentDescription = "Next", modifier = GlanceModifier.size(30.dp).clickable(actionRunCallback<NextTrackAction>()))
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(repBmp), contentDescription = "Repeat", modifier = GlanceModifier.size(26.dp).clickable(actionRunCallback<CycleRepeatAction>()))
                        Spacer(GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    }
}

// 4. Recently Played (4x2 -> 4 tiles, 4x4 -> 8 tiles)
class RecentlyPlayedWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(250.dp, 110.dp), DpSize(250.dp, 220.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (_, palette) = resolvePalette(context, id)
        val songs = WidgetDataProvider.getRecentSongs(context, limit = 8)
        val headerBmp = WidgetBitmapRenderer.renderDotoText(context, "RECENTLY PLAYED", 12f, palette.fgColorInt, 200f)
        val emptyBmp = WidgetBitmapRenderer.renderDotoText(context, "NO RECENT TRACKS", 11f, palette.secondaryColorInt, 200f, centered = true)
        val tiles = songs.map { s ->
            s to WidgetBitmapRenderer.renderHalftoneArt(context, s.albumId, 58f, palette, 22)
        }
        val openIntent = openRouteIntent(context, null)

        provideContent {
            val isLarge = LocalSize.current.height >= 180.dp
            WidgetShell(palette = palette, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Image(provider = ImageProvider(headerBmp), contentDescription = null, modifier = GlanceModifier.height(16.dp))
                    Spacer(GlanceModifier.height(8.dp))
                    if (tiles.isEmpty()) {
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(emptyBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(18.dp))
                        Spacer(GlanceModifier.defaultWeight())
                    } else {
                        val row1 = tiles.take(4)
                        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            row1.forEachIndexed { idx, (song, bmp) ->
                                if (idx > 0) Spacer(GlanceModifier.defaultWeight())
                                Image(
                                    provider = ImageProvider(bmp),
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = GlanceModifier
                                        .size(54.dp)
                                        .cornerRadius(14.dp)
                                        .clickable(actionRunCallback<PlaySongAction>(actionParametersOf(WidgetActions.PARAM_SONG_ID to song.id)))
                                )
                            }
                        }
                        if (isLarge && tiles.size > 4) {
                            Spacer(GlanceModifier.height(10.dp))
                            val row2 = tiles.drop(4).take(4)
                            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                row2.forEachIndexed { idx, (song, bmp) ->
                                    if (idx > 0) Spacer(GlanceModifier.defaultWeight())
                                    Image(
                                        provider = ImageProvider(bmp),
                                        contentDescription = song.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = GlanceModifier
                                            .size(54.dp)
                                            .cornerRadius(14.dp)
                                            .clickable(actionRunCallback<PlaySongAction>(actionParametersOf(WidgetActions.PARAM_SONG_ID to song.id)))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// 5. Daily 5 (4x3)
class DailyFiveWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (_, palette) = resolvePalette(context, id)
        val songs: List<SongEntity> = WidgetDataProvider.getDailyFive(context)
        val headerBmp = WidgetBitmapRenderer.renderDotoText(context, "DAILY 5", 13f, palette.fgColorInt, 180f)
        val emptyBmp = WidgetBitmapRenderer.renderDotoText(context, "SCAN LIBRARY FOR DAILY 5", 11f, palette.secondaryColorInt, 220f, centered = true)
        val rows = songs.take(5).mapIndexed { idx, s ->
            val num = "%02d".format(idx + 1)
            val numBmp = WidgetBitmapRenderer.renderDotoText(context, num, 12f, palette.accentRedInt, 28f)
            val titleBmp = WidgetBitmapRenderer.renderDotoText(context, "${s.title} · ${s.artist}".uppercase(), 11f, palette.fgColorInt, 200f)
            Triple(s.id, numBmp, titleBmp)
        }
        val openIntent = openRouteIntent(context, null)

        provideContent {
            WidgetShell(palette = palette, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Image(provider = ImageProvider(headerBmp), contentDescription = null, modifier = GlanceModifier.height(18.dp))
                    Spacer(GlanceModifier.height(6.dp))
                    if (rows.isEmpty()) {
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(emptyBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(18.dp))
                        Spacer(GlanceModifier.defaultWeight())
                    } else {
                        rows.forEach { (songId, numBmp, titleBmp) ->
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clickable(actionRunCallback<PlaySongAction>(actionParametersOf(WidgetActions.PARAM_SONG_ID to songId))),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(provider = ImageProvider(numBmp), contentDescription = null, modifier = GlanceModifier.width(26.dp).height(16.dp))
                                Spacer(GlanceModifier.width(6.dp))
                                Image(provider = ImageProvider(titleBmp), contentDescription = null, modifier = GlanceModifier.defaultWeight().height(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// 6. Monthly Top 5 (4x3)
class MonthlyTopFiveWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (widgetId, palette) = resolvePalette(context, id)
        val activeTab = if (widgetId != -1) WidgetStateStore.getMonthlyTab(context, widgetId) else 0
        val items = WidgetDataProvider.getMonthlyTopFive(context, activeTab)

        val headerBmp = WidgetBitmapRenderer.renderDotoText(context, "MONTHLY TOP 5", 12f, palette.fgColorInt, 140f)
        val tabNames = listOf("SONGS", "ARTISTS", "GENRES")
        val tabBmps = tabNames.mapIndexed { idx, name ->
            WidgetBitmapRenderer.renderDotoText(
                context,
                name,
                9f,
                if (idx == activeTab) palette.accentRedInt else palette.secondaryColorInt,
                56f
            )
        }
        val emptyBmp = WidgetBitmapRenderer.renderDotoText(context, "NO LISTENING DATA THIS MONTH", 10f, palette.secondaryColorInt, 220f, centered = true)
        val rowBmps = items.map { item ->
            val rankBmp = WidgetBitmapRenderer.renderDotoText(context, "%02d".format(item.rank), 11f, palette.secondaryColorInt, 26f)
            val labelBmp = WidgetBitmapRenderer.renderDotoText(context, item.label, 11f, palette.fgColorInt, 155f)
            val minsBmp = WidgetBitmapRenderer.renderDotoText(context, "${item.minutes}M", 10f, palette.fgColorInt, 42f)
            listOf(rankBmp, labelBmp, minsBmp)
        }
        val openIntent = openRouteIntent(context, "wrapped")

        provideContent {
            WidgetShell(palette = palette, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Image(provider = ImageProvider(headerBmp), contentDescription = null, modifier = GlanceModifier.height(16.dp))
                        Spacer(GlanceModifier.defaultWeight())
                        tabBmps.forEachIndexed { idx, bmp ->
                            if (idx > 0) Spacer(GlanceModifier.width(6.dp))
                            Image(
                                provider = ImageProvider(bmp),
                                contentDescription = tabNames[idx],
                                modifier = GlanceModifier
                                    .height(14.dp)
                                    .clickable(actionRunCallback<SwitchMonthlyTabAction>(actionParametersOf(WidgetActions.PARAM_MONTHLY_TAB to idx)))
                            )
                        }
                    }
                    Spacer(GlanceModifier.height(8.dp))
                    if (rowBmps.isEmpty()) {
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(emptyBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(16.dp))
                        Spacer(GlanceModifier.defaultWeight())
                    } else {
                        rowBmps.forEach { cols ->
                            Row(
                                modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(provider = ImageProvider(cols[0]), contentDescription = null, modifier = GlanceModifier.width(24.dp).height(15.dp))
                                Spacer(GlanceModifier.width(6.dp))
                                Image(provider = ImageProvider(cols[1]), contentDescription = null, modifier = GlanceModifier.defaultWeight().height(15.dp))
                                Spacer(GlanceModifier.width(6.dp))
                                Image(provider = ImageProvider(cols[2]), contentDescription = null, modifier = GlanceModifier.width(38.dp).height(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// 7. Favorites Mix (2x2)
class FavoritesMixWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (_, palette) = resolvePalette(context, id)
        val favCount = WidgetDataProvider.getFavoritesCount(context)
        val titleBmp = WidgetBitmapRenderer.renderDotoText(context, "FAVORITES", 13f, palette.fgColorInt, 110f)
        val subBmp = WidgetBitmapRenderer.renderDotoText(context, "$favCount TRACKS", 10f, palette.secondaryColorInt, 110f)
        val shufBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.SHUFFLE, 34f, palette, active = true)
        val openIntent = openRouteIntent(context, null)

        provideContent {
            WidgetShell(palette = palette, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Image(provider = ImageProvider(titleBmp), contentDescription = null, modifier = GlanceModifier.height(18.dp))
                        Spacer(GlanceModifier.defaultWeight())
                    }
                    Image(provider = ImageProvider(subBmp), contentDescription = null, modifier = GlanceModifier.height(14.dp))
                    Spacer(GlanceModifier.defaultWeight())
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(actionRunCallback<PlayFavoritesMixAction>()),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Image(provider = ImageProvider(shufBmp), contentDescription = "Shuffle Favorites", modifier = GlanceModifier.size(40.dp))
                    }
                }
            }
        }
    }
}

// 8. Quick Controls Bar (4x1)
class QuickControlsWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (_, palette) = resolvePalette(context, id)
        val snap = WidgetStateStore.loadPlayback(context)
        val hasTrack = snap.title.isNotBlank()
        val labelText = if (hasTrack) "${snap.title} — ${snap.artist}".uppercase() else "NOTHING PLAYING"
        val titleBmp = WidgetBitmapRenderer.renderDotoText(context, labelText, 12f, palette.fgColorInt, 160f)
        val frac = if (hasTrack && snap.durationMs > 0L) snap.positionMs.toFloat() / snap.durationMs.toFloat() else 0f
        val progBmp = WidgetBitmapRenderer.renderDottedProgress(context, frac, 18, 156f, 6f, palette)
        val prevBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.PREV, 22f, palette)
        val playBmp = WidgetBitmapRenderer.renderGlyph(context, if (snap.isPlaying) WidgetGlyph.PAUSE else WidgetGlyph.PLAY, 24f, palette)
        val nextBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.NEXT, 22f, palette)
        val liveDotBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.LIVE_DOT, 7f, palette, active = snap.isPlaying)
        val openIntent = openRouteIntent(context, if (hasTrack) "now_playing" else null)

        provideContent {
            WidgetShell(palette = palette, cornerDp = 28f, paddingDp = 12f, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                        Image(provider = ImageProvider(liveDotBmp), contentDescription = null, modifier = GlanceModifier.size(7.dp))
                        Spacer(GlanceModifier.width(8.dp))
                        Image(provider = ImageProvider(titleBmp), contentDescription = null, modifier = GlanceModifier.defaultWeight().height(18.dp))
                        Spacer(GlanceModifier.width(8.dp))
                        Image(provider = ImageProvider(prevBmp), contentDescription = "Prev", modifier = GlanceModifier.size(26.dp).clickable(actionRunCallback<PrevTrackAction>()))
                        Spacer(GlanceModifier.width(6.dp))
                        Image(provider = ImageProvider(playBmp), contentDescription = "Play", modifier = GlanceModifier.size(28.dp).clickable(actionRunCallback<PlayPauseAction>()))
                        Spacer(GlanceModifier.width(6.dp))
                        Image(provider = ImageProvider(nextBmp), contentDescription = "Next", modifier = GlanceModifier.size(26.dp).clickable(actionRunCallback<NextTrackAction>()))
                    }
                    Spacer(GlanceModifier.height(4.dp))
                    Image(provider = ImageProvider(progBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(6.dp))
                }
            }
        }
    }
}

// 9. Listening Time Counter (2x2)
class ListeningTimeWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (_, palette) = resolvePalette(context, id)
        val stats = WidgetDataProvider.getListeningTimeStats(context)
        val headerBmp = WidgetBitmapRenderer.renderDotoText(context, "TODAY", 10f, palette.secondaryColorInt, 100f)
        val numBmp = WidgetBitmapRenderer.renderDotoText(context, "${stats.todayMinutes}M", 26f, palette.fgColorInt, 110f)
        val chartBmp = WidgetBitmapRenderer.renderSevenDayChart(context, stats.last7DaysMinutes, 104f, 40f, palette)
        val openIntent = openRouteIntent(context, "wrapped")

        provideContent {
            WidgetShell(palette = palette, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Image(provider = ImageProvider(headerBmp), contentDescription = null, modifier = GlanceModifier.height(14.dp))
                    Image(provider = ImageProvider(numBmp), contentDescription = null, modifier = GlanceModifier.height(34.dp))
                    Spacer(GlanceModifier.defaultWeight())
                    Image(provider = ImageProvider(chartBmp), contentDescription = "7-Day Listening Chart", modifier = GlanceModifier.fillMaxWidth().height(38.dp))
                }
            }
        }
    }
}

// 10. Wrapped Countdown (2x2)
class WrappedCountdownWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (_, palette) = resolvePalette(context, id)
        val data = WidgetDataProvider.getWrappedCountdown()
        val labelBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            if (data.isReady) "ECHO // ${data.targetYear}" else "DEC 2 UNLOCK",
            10f,
            palette.secondaryColorInt,
            110f
        )
        val bigBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            if (data.isReady) "WRAPPED" else "${data.daysLeft}",
            if (data.isReady) 18f else 30f,
            palette.fgColorInt,
            110f
        )
        val subBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            if (data.isReady) "READY" else "DAYS LEFT",
            11f,
            if (data.isReady) palette.accentRedInt else palette.secondaryColorInt,
            110f
        )
        val liveDotBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.LIVE_DOT, 8f, palette, active = data.isReady)
        val openIntent = openRouteIntent(context, "wrapped")

        provideContent {
            WidgetShell(palette = palette, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Image(provider = ImageProvider(labelBmp), contentDescription = null, modifier = GlanceModifier.height(14.dp))
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(liveDotBmp), contentDescription = null, modifier = GlanceModifier.size(8.dp))
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    Image(provider = ImageProvider(bigBmp), contentDescription = null, modifier = GlanceModifier.height(38.dp))
                    Spacer(GlanceModifier.height(2.dp))
                    Image(provider = ImageProvider(subBmp), contentDescription = null, modifier = GlanceModifier.height(15.dp))
                }
            }
        }
    }
}

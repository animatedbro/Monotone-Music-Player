package com.nothing.music.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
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

private fun openRouteIntent(context: Context, route: String? = null): Intent {
    return Intent(context, MainActivity::class.java).apply {
        if (route != null) putExtra(MainActivity.EXTRA_OPEN_ROUTE, route)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
}

private fun blendColors(baseColor: Int, tintColor: Int, ratio: Float): Int {
    val r = ((AndroidColor.red(baseColor) * (1f - ratio)) + (AndroidColor.red(tintColor) * ratio)).toInt().coerceIn(0, 255)
    val g = ((AndroidColor.green(baseColor) * (1f - ratio)) + (AndroidColor.green(tintColor) * ratio)).toInt().coerceIn(0, 255)
    val b = ((AndroidColor.blue(baseColor) * (1f - ratio)) + (AndroidColor.blue(tintColor) * ratio)).toInt().coerceIn(0, 255)
    return AndroidColor.rgb(r, g, b)
}

private suspend fun resolvePalette(
    context: Context,
    glanceId: GlanceId,
    albumId: Long = 0L
): Pair<Int, WidgetPalette> {
    val widgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(-1)
    val opt = if (widgetId != -1) WidgetStateStore.getWidgetTheme(context, widgetId) else WidgetStateStore.getDefaultTheme(context)
    val base = WidgetThemeResolver.resolve(context, opt)
    if (opt != WidgetThemeOption.ADAPTIVE) return widgetId to base

    val accent = WidgetBitmapRenderer.extractAdaptiveAccent(context, albumId, fallback = AndroidColor.parseColor("#E6E6EE"))
    val tintedBg = blendColors(AndroidColor.parseColor("#121318"), accent, 0.22f)
    val tintedTrack = blendColors(AndroidColor.parseColor("#2A2B33"), accent, 0.28f)
    return widgetId to base.copy(
        bgColorInt = tintedBg,
        mutedColorInt = tintedTrack,
        accentRedInt = accent
    )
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

// 1. Monotone Mini / Now Playing Small (2x2)
class NowPlayingSmallWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStateStore.loadPlayback(context)
        val hasTrack = snap.title.isNotBlank()
        val (_, palette) = resolvePalette(context, id, if (hasTrack) snap.albumId else 0L)
        val artBmp = WidgetBitmapRenderer.renderRoundedArtwork(
            context = context,
            albumId = if (hasTrack) snap.albumId else 0L,
            sizeDp = 112f,
            cornerDp = 22f
        )
        val labelBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            if (hasTrack) snap.title.uppercase() else "MONOTONE",
            12f,
            palette.fgColorInt,
            116f
        )
        val subBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            if (hasTrack) snap.artist.uppercase() else "TAP TO PLAY",
            9f,
            palette.secondaryColorInt,
            90f
        )
        val pillPalette = palette.copy(
            fgColorInt = if (palette.isLight) AndroidColor.WHITE else AndroidColor.BLACK
        )
        val playBmp = WidgetBitmapRenderer.renderGlyph(
            context,
            if (snap.isPlaying) WidgetGlyph.PAUSE else WidgetGlyph.PLAY,
            20f,
            pillPalette,
            active = false
        )
        val pillBg = if (palette.key == "ADAPTIVE") Color(palette.accentRedInt) else Color(palette.accentRedInt)
        val openIntent = openRouteIntent(context, if (hasTrack) "now_playing" else null)

        provideContent {
            WidgetShell(palette = palette, cornerDp = 28f, paddingDp = 12f, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            provider = ImageProvider(artBmp),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.size(72.dp).cornerRadius(18.dp)
                        )
                        Spacer(GlanceModifier.defaultWeight())
                        Box(
                            modifier = GlanceModifier
                                .size(42.dp)
                                .cornerRadius(21.dp)
                                .background(pillBg)
                                .clickable(actionRunCallback<PlayPauseAction>()),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(playBmp),
                                contentDescription = "Play/Pause",
                                modifier = GlanceModifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    Image(
                        provider = ImageProvider(labelBmp),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier.fillMaxWidth().height(16.dp)
                    )
                    Spacer(GlanceModifier.height(2.dp))
                    Image(
                        provider = ImageProvider(subBmp),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier.fillMaxWidth().height(12.dp)
                    )
                }
            }
        }
    }
}

// 2. Monotone Expressive / Now Playing Medium (4x2)
class NowPlayingMediumWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStateStore.loadPlayback(context)
        val hasTrack = snap.title.isNotBlank()
        val (_, palette) = resolvePalette(context, id, if (hasTrack) snap.albumId else 0L)
        val artBmp = WidgetBitmapRenderer.renderRoundedArtwork(
            context = context,
            albumId = if (hasTrack) snap.albumId else 0L,
            sizeDp = 104f,
            cornerDp = 20f
        )
        val titleBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            if (hasTrack) snap.title.uppercase() else "NOTHING PLAYING",
            14f,
            palette.fgColorInt,
            182f
        )
        val artistBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            if (hasTrack) snap.artist.uppercase() else "TAP TO OPEN MONOTONE",
            10f,
            palette.secondaryColorInt,
            182f
        )
        val frac = if (hasTrack && snap.durationMs > 0L) snap.positionMs.toFloat() / snap.durationMs.toFloat() else 0f
        val progBmp = WidgetBitmapRenderer.renderWavyProgressBar(
            context = context,
            progress = frac,
            widthDp = 176f,
            heightDp = 14f,
            activeColorInt = palette.accentRedInt,
            trackColorInt = palette.mutedColorInt
        )
        val prevBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.PREV, 22f, palette)
        val pillPalette = palette.copy(
            fgColorInt = if (palette.isLight) AndroidColor.WHITE else AndroidColor.BLACK
        )
        val playBmp = WidgetBitmapRenderer.renderGlyph(context, if (snap.isPlaying) WidgetGlyph.PAUSE else WidgetGlyph.PLAY, 20f, pillPalette)
        val nextBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.NEXT, 22f, palette)
        val openIntent = openRouteIntent(context, if (hasTrack) "now_playing" else null)

        provideContent {
            WidgetShell(palette = palette, cornerDp = 28f, paddingDp = 14f, onClickIntent = openIntent) {
                Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        provider = ImageProvider(artBmp),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier.size(96.dp).cornerRadius(20.dp)
                    )
                    Spacer(GlanceModifier.width(14.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Image(provider = ImageProvider(titleBmp), contentDescription = null, modifier = GlanceModifier.height(19.dp))
                        Spacer(GlanceModifier.height(2.dp))
                        Image(provider = ImageProvider(artistBmp), contentDescription = null, modifier = GlanceModifier.height(13.dp))
                        Spacer(GlanceModifier.height(8.dp))
                        Image(provider = ImageProvider(progBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(14.dp))
                        Spacer(GlanceModifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(provider = ImageProvider(prevBmp), contentDescription = "Prev", modifier = GlanceModifier.size(28.dp).clickable(actionRunCallback<PrevTrackAction>()))
                            Spacer(GlanceModifier.width(12.dp))
                            Box(
                                modifier = GlanceModifier
                                    .width(48.dp)
                                    .height(30.dp)
                                    .cornerRadius(15.dp)
                                    .background(Color(palette.accentRedInt))
                                    .clickable(actionRunCallback<PlayPauseAction>()),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(provider = ImageProvider(playBmp), contentDescription = "Play", modifier = GlanceModifier.size(18.dp))
                            }
                            Spacer(GlanceModifier.width(12.dp))
                            Image(provider = ImageProvider(nextBmp), contentDescription = "Next", modifier = GlanceModifier.size(28.dp).clickable(actionRunCallback<NextTrackAction>()))
                        }
                    }
                }
            }
        }
    }
}

// 3. Monotone Artwork Hero / Now Playing Large (4x4)
class NowPlayingLargeWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStateStore.loadPlayback(context)
        val hasTrack = snap.title.isNotBlank()
        val (_, palette) = resolvePalette(context, id, if (hasTrack) snap.albumId else 0L)
        val lyricOrNext = if (hasTrack) WidgetDataProvider.getActiveLyricOrNext(context, snap) else ""

        val artBmp = WidgetBitmapRenderer.renderRoundedArtwork(
            context = context,
            albumId = if (hasTrack) snap.albumId else 0L,
            sizeDp = 152f,
            cornerDp = 24f
        )
        val titleBmp = WidgetBitmapRenderer.renderDotoText(context, if (hasTrack) snap.title.uppercase() else "NOTHING PLAYING", 16f, palette.fgColorInt, 240f, centered = true)
        val artistBmp = WidgetBitmapRenderer.renderDotoText(context, if (hasTrack) snap.artist.uppercase() else "OPEN MONOTONE TO PLAY", 11f, palette.secondaryColorInt, 240f, centered = true)
        val subLineBmp = WidgetBitmapRenderer.renderDotoText(
            context,
            lyricOrNext.ifBlank { if (hasTrack) "NO SYNCED LYRICS" else "—" }.uppercase(),
            10f,
            if (lyricOrNext.startsWith("UP NEXT:")) palette.secondaryColorInt else palette.accentRedInt,
            240f,
            centered = true
        )
        val frac = if (hasTrack && snap.durationMs > 0L) snap.positionMs.toFloat() / snap.durationMs.toFloat() else 0f
        val progBmp = WidgetBitmapRenderer.renderWavyProgressBar(
            context = context,
            progress = frac,
            widthDp = 240f,
            heightDp = 16f,
            activeColorInt = palette.accentRedInt,
            trackColorInt = palette.mutedColorInt
        )

        val shufBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.SHUFFLE, 20f, palette, active = snap.shuffleEnabled)
        val prevBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.PREV, 24f, palette)
        val pillPalette = palette.copy(
            fgColorInt = if (palette.isLight) AndroidColor.WHITE else AndroidColor.BLACK
        )
        val playBmp = WidgetBitmapRenderer.renderGlyph(context, if (snap.isPlaying) WidgetGlyph.PAUSE else WidgetGlyph.PLAY, 24f, pillPalette)
        val nextBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.NEXT, 24f, palette)
        val repGlyph = when (snap.repeatMode) {
            1 -> WidgetGlyph.REPEAT_ALL
            2 -> WidgetGlyph.REPEAT_ONE
            else -> WidgetGlyph.REPEAT_OFF
        }
        val repBmp = WidgetBitmapRenderer.renderGlyph(context, repGlyph, 20f, palette, active = snap.repeatMode != 0)
        val openIntent = openRouteIntent(context, if (hasTrack) "now_playing" else null)

        provideContent {
            WidgetShell(palette = palette, cornerDp = 28f, paddingDp = 16f, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        provider = ImageProvider(artBmp),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier.size(144.dp).cornerRadius(24.dp)
                    )
                    Spacer(GlanceModifier.height(10.dp))
                    Image(provider = ImageProvider(titleBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(21.dp))
                    Spacer(GlanceModifier.height(2.dp))
                    Image(provider = ImageProvider(artistBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(14.dp))
                    Spacer(GlanceModifier.height(5.dp))
                    Image(provider = ImageProvider(subLineBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(14.dp))
                    Spacer(GlanceModifier.defaultWeight())
                    Image(provider = ImageProvider(progBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(16.dp))
                    Spacer(GlanceModifier.height(10.dp))
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(shufBmp), contentDescription = "Shuffle", modifier = GlanceModifier.size(26.dp).clickable(actionRunCallback<ToggleShuffleAction>()))
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(prevBmp), contentDescription = "Prev", modifier = GlanceModifier.size(28.dp).clickable(actionRunCallback<PrevTrackAction>()))
                        Spacer(GlanceModifier.defaultWeight())
                        Box(
                            modifier = GlanceModifier
                                .size(48.dp)
                                .cornerRadius(16.dp)
                                .background(Color(palette.accentRedInt))
                                .clickable(actionRunCallback<PlayPauseAction>()),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(provider = ImageProvider(playBmp), contentDescription = "Play", modifier = GlanceModifier.size(24.dp))
                        }
                        Spacer(GlanceModifier.defaultWeight())
                        Image(provider = ImageProvider(nextBmp), contentDescription = "Next", modifier = GlanceModifier.size(28.dp).clickable(actionRunCallback<NextTrackAction>()))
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
        val snap = WidgetStateStore.loadPlayback(context)
        val (_, palette) = resolvePalette(context, id, snap.albumId)
        val songs = WidgetDataProvider.getRecentSongs(context, limit = 8)
        val headerBmp = WidgetBitmapRenderer.renderDotoText(context, "RECENTLY PLAYED", 12f, palette.fgColorInt, 200f)
        val emptyBmp = WidgetBitmapRenderer.renderDotoText(context, "NO RECENT TRACKS", 11f, palette.secondaryColorInt, 200f, centered = true)
        val tiles = songs.map { s ->
            s to WidgetBitmapRenderer.renderRoundedArtwork(context, s.albumId, 58f, 14f)
        }
        val openIntent = openRouteIntent(context, null)

        provideContent {
            val isLarge = LocalSize.current.height >= 180.dp
            WidgetShell(palette = palette, cornerDp = 28f, onClickIntent = openIntent) {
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
        val snap = WidgetStateStore.loadPlayback(context)
        val (_, palette) = resolvePalette(context, id, snap.albumId)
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
            WidgetShell(palette = palette, cornerDp = 28f, onClickIntent = openIntent) {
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
        val snap = WidgetStateStore.loadPlayback(context)
        val (widgetId, palette) = resolvePalette(context, id, snap.albumId)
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
            WidgetShell(palette = palette, cornerDp = 28f, onClickIntent = openIntent) {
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
        val snap = WidgetStateStore.loadPlayback(context)
        val (_, palette) = resolvePalette(context, id, snap.albumId)
        val favCount = WidgetDataProvider.getFavoritesCount(context)
        val titleBmp = WidgetBitmapRenderer.renderDotoText(context, "FAVORITES", 13f, palette.fgColorInt, 110f)
        val subBmp = WidgetBitmapRenderer.renderDotoText(context, "$favCount TRACKS", 10f, palette.secondaryColorInt, 110f)
        val pillPalette = palette.copy(
            fgColorInt = if (palette.isLight) AndroidColor.WHITE else AndroidColor.BLACK
        )
        val shufBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.SHUFFLE, 20f, pillPalette, active = false)
        val openIntent = openRouteIntent(context, null)

        provideContent {
            WidgetShell(palette = palette, cornerDp = 28f, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Image(provider = ImageProvider(titleBmp), contentDescription = null, modifier = GlanceModifier.height(18.dp))
                    Image(provider = ImageProvider(subBmp), contentDescription = null, modifier = GlanceModifier.height(14.dp))
                    Spacer(GlanceModifier.defaultWeight())
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        Spacer(GlanceModifier.defaultWeight())
                        Box(
                            modifier = GlanceModifier
                                .size(42.dp)
                                .cornerRadius(21.dp)
                                .background(Color(palette.accentRedInt))
                                .clickable(actionRunCallback<PlayFavoritesMixAction>()),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(provider = ImageProvider(shufBmp), contentDescription = "Shuffle Favorites", modifier = GlanceModifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

// 8. Monotone Slim / Quick Controls Bar (4x1)
class QuickControlsWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStateStore.loadPlayback(context)
        val hasTrack = snap.title.isNotBlank()
        val (_, palette) = resolvePalette(context, id, if (hasTrack) snap.albumId else 0L)
        val artBmp = WidgetBitmapRenderer.renderRoundedArtwork(
            context = context,
            albumId = if (hasTrack) snap.albumId else 0L,
            sizeDp = 42f,
            cornerDp = 12f
        )
        val labelText = if (hasTrack) snap.title.uppercase() else "NOTHING PLAYING"
        val artistText = if (hasTrack) snap.artist.uppercase() else "MONOTONE"
        val titleBmp = WidgetBitmapRenderer.renderDotoText(context, labelText, 12f, palette.fgColorInt, 140f)
        val artistBmp = WidgetBitmapRenderer.renderDotoText(context, artistText, 9f, palette.secondaryColorInt, 140f)
        val frac = if (hasTrack && snap.durationMs > 0L) snap.positionMs.toFloat() / snap.durationMs.toFloat() else 0f
        val progBmp = WidgetBitmapRenderer.renderWavyProgressBar(
            context = context,
            progress = frac,
            widthDp = 180f,
            heightDp = 8f,
            activeColorInt = palette.accentRedInt,
            trackColorInt = palette.mutedColorInt
        )
        val prevBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.PREV, 18f, palette)
        val pillPalette = palette.copy(
            fgColorInt = if (palette.isLight) AndroidColor.WHITE else AndroidColor.BLACK
        )
        val playBmp = WidgetBitmapRenderer.renderGlyph(context, if (snap.isPlaying) WidgetGlyph.PAUSE else WidgetGlyph.PLAY, 18f, pillPalette)
        val nextBmp = WidgetBitmapRenderer.renderGlyph(context, WidgetGlyph.NEXT, 18f, palette)
        val openIntent = openRouteIntent(context, if (hasTrack) "now_playing" else null)

        provideContent {
            WidgetShell(palette = palette, cornerDp = 28f, paddingDp = 10f, onClickIntent = openIntent) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            provider = ImageProvider(artBmp),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.size(38.dp).cornerRadius(12.dp)
                        )
                        Spacer(GlanceModifier.width(10.dp))
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Image(provider = ImageProvider(titleBmp), contentDescription = null, modifier = GlanceModifier.height(15.dp))
                            Image(provider = ImageProvider(artistBmp), contentDescription = null, modifier = GlanceModifier.height(11.dp))
                        }
                        Spacer(GlanceModifier.width(6.dp))
                        Image(provider = ImageProvider(prevBmp), contentDescription = "Prev", modifier = GlanceModifier.size(24.dp).clickable(actionRunCallback<PrevTrackAction>()))
                        Spacer(GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .size(34.dp)
                                .cornerRadius(17.dp)
                                .background(Color(palette.accentRedInt))
                                .clickable(actionRunCallback<PlayPauseAction>()),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(provider = ImageProvider(playBmp), contentDescription = "Play", modifier = GlanceModifier.size(16.dp))
                        }
                        Spacer(GlanceModifier.width(6.dp))
                        Image(provider = ImageProvider(nextBmp), contentDescription = "Next", modifier = GlanceModifier.size(24.dp).clickable(actionRunCallback<NextTrackAction>()))
                    }
                    Spacer(GlanceModifier.height(3.dp))
                    Image(provider = ImageProvider(progBmp), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(8.dp))
                }
            }
        }
    }
}

// 9. Listening Time Counter (2x2)
class ListeningTimeWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStateStore.loadPlayback(context)
        val (_, palette) = resolvePalette(context, id, snap.albumId)
        val stats = WidgetDataProvider.getListeningTimeStats(context)
        val headerBmp = WidgetBitmapRenderer.renderDotoText(context, "TODAY", 10f, palette.secondaryColorInt, 100f)
        val numBmp = WidgetBitmapRenderer.renderDotoText(context, "${stats.todayMinutes}M", 26f, palette.fgColorInt, 110f)
        val chartBmp = WidgetBitmapRenderer.renderSevenDayChart(context, stats.last7DaysMinutes, 104f, 40f, palette)
        val openIntent = openRouteIntent(context, "wrapped")

        provideContent {
            WidgetShell(palette = palette, cornerDp = 28f, onClickIntent = openIntent) {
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
        val snap = WidgetStateStore.loadPlayback(context)
        val (_, palette) = resolvePalette(context, id, snap.albumId)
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
            WidgetShell(palette = palette, cornerDp = 28f, onClickIntent = openIntent) {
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

// 11. Monotone Vinyl / Record-Style Artwork Player (2x2)
class NowPlayingVinylWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStateStore.loadPlayback(context)
        val hasTrack = snap.title.isNotBlank()
        val (_, palette) = resolvePalette(context, id, if (hasTrack) snap.albumId else 0L)
        val accent = if (palette.key == "ADAPTIVE") {
            palette.accentRedInt
        } else if (hasTrack) {
            WidgetBitmapRenderer.extractAdaptiveAccent(
                context,
                snap.albumId,
                fallback = AndroidColor.parseColor("#FFC596")
            )
        } else {
            palette.accentRedInt
        }
        val vinylBmp = WidgetBitmapRenderer.renderVinylRecord(
            context = context,
            albumId = if (hasTrack) snap.albumId else 0L,
            sizeDp = 136f,
            ringColorInt = accent
        )
        val pillPalette = palette.copy(
            fgColorInt = AndroidColor.parseColor("#181514")
        )
        val playBmp = WidgetBitmapRenderer.renderGlyph(
            context,
            if (snap.isPlaying) WidgetGlyph.PAUSE else WidgetGlyph.PLAY,
            20f,
            pillPalette,
            active = false
        )
        val openIntent = openRouteIntent(context, if (hasTrack) "now_playing" else null)

        provideContent {
            WidgetShell(palette = palette, cornerDp = 28f, paddingDp = 10f, onClickIntent = openIntent) {
                Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Image(
                        provider = ImageProvider(vinylBmp),
                        contentDescription = if (hasTrack) "${snap.title} vinyl" else "Monotone Vinyl",
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier.fillMaxSize()
                    )
                    Box(
                        modifier = GlanceModifier.fillMaxSize(),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .size(44.dp)
                                .cornerRadius(22.dp)
                                .background(Color(accent))
                                .clickable(actionRunCallback<PlayPauseAction>()),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(playBmp),
                                contentDescription = "Play/Pause",
                                modifier = GlanceModifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

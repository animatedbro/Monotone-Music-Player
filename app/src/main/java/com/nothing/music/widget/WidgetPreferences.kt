package com.nothing.music.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color as AndroidColor

enum class WidgetThemeOption(val label: String) {
    SYSTEM("SYSTEM"),
    BLACK("BLACK"),
    WHITE("WHITE"),
    TRANSPARENT("TRANSPARENT"),
    ADAPTIVE("ADAPTIVE")
}

enum class WidgetProgressMode(val label: String, val intervalMs: Long) {
    BATTERY_SAVER("Battery saver", 15_000L),
    BALANCED("Balanced", 7_000L),
    SMOOTH("Smooth", 2_000L)
}

data class ActiveWidgetInfo(
    val appWidgetId: Int,
    val title: String,
    val sizeLabel: String,
    val receiverClass: Class<*>
)

data class WidgetCatalogItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val sizeLabel: String,
    val receiverClass: Class<*>
)

data class WidgetPalette(
    val key: String,
    val isTransparent: Boolean,
    val isLight: Boolean,
    val bgColorInt: Int,
    val fgColorInt: Int,
    val secondaryColorInt: Int,
    val mutedColorInt: Int,
    val borderColorInt: Int,
    val accentRedInt: Int = AndroidColor.parseColor("#D71921")
)

object WidgetThemeResolver {
    fun resolve(context: Context, option: WidgetThemeOption): WidgetPalette {
        val isSystemDark = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        val effective = when (option) {
            WidgetThemeOption.SYSTEM -> if (isSystemDark) WidgetThemeOption.BLACK else WidgetThemeOption.WHITE
            else -> option
        }

        return when (effective) {
            WidgetThemeOption.WHITE -> WidgetPalette(
                key = "WHITE",
                isTransparent = false,
                isLight = true,
                bgColorInt = AndroidColor.parseColor("#FFFFFF"),
                fgColorInt = AndroidColor.parseColor("#000000"),
                secondaryColorInt = AndroidColor.parseColor("#666666"),
                mutedColorInt = AndroidColor.parseColor("#D4D4D4"),
                borderColorInt = AndroidColor.parseColor("#E2E2E2")
            )
            WidgetThemeOption.ADAPTIVE -> WidgetPalette(
                key = "ADAPTIVE",
                isTransparent = false,
                isLight = false,
                bgColorInt = AndroidColor.parseColor("#18181D"),
                fgColorInt = AndroidColor.parseColor("#FFFFFF"),
                secondaryColorInt = AndroidColor.parseColor("#BDBDC6"),
                mutedColorInt = AndroidColor.parseColor("#383842"),
                borderColorInt = AndroidColor.parseColor("#2E2E36")
            )
            WidgetThemeOption.TRANSPARENT -> WidgetPalette(
                key = "TRANSPARENT",
                isTransparent = true,
                isLight = false,
                bgColorInt = AndroidColor.TRANSPARENT,
                fgColorInt = AndroidColor.parseColor("#FFFFFF"),
                secondaryColorInt = AndroidColor.parseColor("#CCCCCC"),
                mutedColorInt = AndroidColor.parseColor("#555555"),
                borderColorInt = AndroidColor.parseColor("#44FFFFFF")
            )
            else -> WidgetPalette(
                key = "BLACK",
                isTransparent = false,
                isLight = false,
                bgColorInt = AndroidColor.parseColor("#000000"),
                fgColorInt = AndroidColor.parseColor("#FFFFFF"),
                secondaryColorInt = AndroidColor.parseColor("#8A8A8A"),
                mutedColorInt = AndroidColor.parseColor("#3A3A3A"),
                borderColorInt = AndroidColor.parseColor("#242424")
            )
        }
    }
}

data class WidgetPlaybackSnapshot(
    val songId: Long,
    val title: String,
    val artist: String,
    val albumId: Long,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
    val nextTitle: String,
    val nextArtist: String
)

object WidgetStateStore {
    private const val PREF = "monotone_widget_state"
    private const val K_SONG_ID = "song_id"
    private const val K_TITLE = "title"
    private const val K_ARTIST = "artist"
    private const val K_ALBUM_ID = "album_id"
    private const val K_PLAYING = "playing"
    private const val K_POS_MS = "pos_ms"
    private const val K_DUR_MS = "dur_ms"
    private const val K_SHUFFLE = "shuffle"
    private const val K_REPEAT = "repeat"
    private const val K_NEXT_TITLE = "next_title"
    private const val K_NEXT_ARTIST = "next_artist"
    private const val K_DEFAULT_THEME = "default_widget_theme"
    private const val K_THEME_PREFIX = "widget_theme_"
    private const val K_MONTHLY_TAB_PREFIX = "monthly_tab_"
    private const val K_PROGRESS_MODE = "progress_update_mode"

    fun savePlayback(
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
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putLong(K_SONG_ID, songId)
            .putString(K_TITLE, title)
            .putString(K_ARTIST, artist)
            .putLong(K_ALBUM_ID, albumId)
            .putBoolean(K_PLAYING, isPlaying)
            .putLong(K_POS_MS, positionMs)
            .putLong(K_DUR_MS, durationMs)
            .putBoolean(K_SHUFFLE, shuffleEnabled)
            .putInt(K_REPEAT, repeatMode)
            .putString(K_NEXT_TITLE, nextTitle)
            .putString(K_NEXT_ARTIST, nextArtist)
            .apply()
    }

    fun saveProgressOnly(context: Context, positionMs: Long, durationMs: Long) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putLong(K_POS_MS, positionMs)
            .putLong(K_DUR_MS, durationMs)
            .apply()
    }

    fun loadPlayback(context: Context): WidgetPlaybackSnapshot {
        val p = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return WidgetPlaybackSnapshot(
            songId = p.getLong(K_SONG_ID, -1L),
            title = p.getString(K_TITLE, "") ?: "",
            artist = p.getString(K_ARTIST, "") ?: "",
            albumId = p.getLong(K_ALBUM_ID, 0L),
            isPlaying = p.getBoolean(K_PLAYING, false),
            positionMs = p.getLong(K_POS_MS, 0L),
            durationMs = p.getLong(K_DUR_MS, 0L),
            shuffleEnabled = p.getBoolean(K_SHUFFLE, false),
            repeatMode = p.getInt(K_REPEAT, 0),
            nextTitle = p.getString(K_NEXT_TITLE, "") ?: "",
            nextArtist = p.getString(K_NEXT_ARTIST, "") ?: ""
        )
    }

    fun setDefaultTheme(context: Context, option: WidgetThemeOption) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(K_DEFAULT_THEME, option.name)
            .apply()
    }

    fun getDefaultTheme(context: Context): WidgetThemeOption {
        val name = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(K_DEFAULT_THEME, WidgetThemeOption.SYSTEM.name)
        return runCatching { WidgetThemeOption.valueOf(name ?: "SYSTEM") }
            .getOrDefault(WidgetThemeOption.SYSTEM)
    }

    fun setWidgetTheme(context: Context, appWidgetId: Int, option: WidgetThemeOption) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("$K_THEME_PREFIX$appWidgetId", option.name)
            .apply()
    }

    fun getWidgetTheme(context: Context, appWidgetId: Int): WidgetThemeOption {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val name = prefs.getString("$K_THEME_PREFIX$appWidgetId", null)
        return if (name != null) {
            runCatching { WidgetThemeOption.valueOf(name) }.getOrDefault(getDefaultTheme(context))
        } else {
            getDefaultTheme(context)
        }
    }

    fun getMonthlyTab(context: Context, appWidgetId: Int): Int {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getInt("$K_MONTHLY_TAB_PREFIX$appWidgetId", 0)
            .coerceIn(0, 2)
    }

    fun setMonthlyTab(context: Context, appWidgetId: Int, tab: Int) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt("$K_MONTHLY_TAB_PREFIX$appWidgetId", tab.coerceIn(0, 2))
            .apply()
    }

    fun getProgressMode(context: Context): WidgetProgressMode {
        val name = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(K_PROGRESS_MODE, WidgetProgressMode.BALANCED.name)
        return runCatching { WidgetProgressMode.valueOf(name ?: "BALANCED") }
            .getOrDefault(WidgetProgressMode.BALANCED)
    }

    fun setProgressMode(context: Context, mode: WidgetProgressMode) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(K_PROGRESS_MODE, mode.name)
            .apply()
    }

    val catalog: List<WidgetCatalogItem> = listOf(
        WidgetCatalogItem("np_small", "Monotone Mini", "Compact artwork player", "2×2", NowPlayingSmallReceiver::class.java),
        WidgetCatalogItem("np_vinyl", "Monotone Vinyl", "Record-style artwork player", "2×2", NowPlayingVinylReceiver::class.java),
        WidgetCatalogItem("quick_controls", "Monotone Slim", "Slim one-row controls", "4×1", QuickControlsReceiver::class.java),
        WidgetCatalogItem("np_medium", "Monotone Expressive", "Wavy progress player", "4×2", NowPlayingMediumReceiver::class.java),
        WidgetCatalogItem("np_large", "Monotone Artwork Hero", "Large art, lyrics & controls", "4×4", NowPlayingLargeReceiver::class.java),
        WidgetCatalogItem("recent", "Recently Played", "Halftone track grid", "4×2", RecentlyPlayedReceiver::class.java),
        WidgetCatalogItem("daily_five", "Daily 5", "Numbered daily picks", "4×3", DailyFiveReceiver::class.java),
        WidgetCatalogItem("monthly_top", "Monthly Top 5", "Top songs, artists & genres", "4×3", MonthlyTopFiveReceiver::class.java),
        WidgetCatalogItem("favorites_mix", "Favorites Mix", "One-tap favorite shuffle", "2×2", FavoritesMixReceiver::class.java),
        WidgetCatalogItem("listening_time", "Listening Time", "7-day dot chart", "2×2", ListeningTimeReceiver::class.java),
        WidgetCatalogItem("wrapped", "Wrapped Countdown", "Countdown to December recap", "2×2", WrappedCountdownReceiver::class.java)
    )

    fun getActiveWidgets(context: Context): List<ActiveWidgetInfo> {
        val mgr = AppWidgetManager.getInstance(context)
        val result = mutableListOf<ActiveWidgetInfo>()
        catalog.forEach { item ->
            val ids = runCatching {
                mgr.getAppWidgetIds(ComponentName(context, item.receiverClass))
            }.getOrDefault(IntArray(0))
            ids.forEach { id ->
                result.add(
                    ActiveWidgetInfo(
                        appWidgetId = id,
                        title = item.title,
                        sizeLabel = item.sizeLabel,
                        receiverClass = item.receiverClass
                    )
                )
            }
        }
        return result
    }
}

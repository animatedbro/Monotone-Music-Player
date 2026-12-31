package com.nothing.music.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dot_audio_prefs")

enum class ThemeMode { SYSTEM, DARK, LIGHT, AMOLED }
enum class NowPlayingStyle { DEFAULT, IMMERSIVE, VINYL, PIXEL, GLASS, MOODY, MATERIAL, SPATIAL }
enum class AlbumScreenStyle { DEFAULT, IMMERSIVE, AMBIENT }
enum class LyricsStyle { DEFAULT, AMBIENT }
enum class HomeScreenStyle { DEFAULT, IMMERSIVE, MOODY, PLAYFUL }
enum class SortField { TITLE, ARTIST, YEAR, DATE_ADDED, DURATION, PLAY_COUNT }
enum class TransitionMode { STANDARD, CROSSFADE, AUTOMIX }
enum class AutoMixLength { SHORT, AUTO, LONG }
enum class PinAction { PLAY, SHUFFLE, OPEN }
enum class HapticMode { FULL_MIX, VOCALS_ONLY }
enum class HapticIntensity { LIGHT, MEDIUM, STRONG }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val nowPlayingStyle: NowPlayingStyle = NowPlayingStyle.DEFAULT,
    val albumScreenStyle: AlbumScreenStyle = AlbumScreenStyle.DEFAULT,
    val lyricsStyle: LyricsStyle = LyricsStyle.DEFAULT,
    val homeScreenStyle: HomeScreenStyle = HomeScreenStyle.DEFAULT,
    val dynamicColor: Boolean = false,
    val grayscaleArtwork: Boolean = true,
    val autoFetchArtistArt: Boolean = true,
    val artDrivenBackdrop: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val musicHapticsEnabled: Boolean = false,
    val hapticMode: HapticMode = HapticMode.FULL_MIX,
    val hapticIntensity: HapticIntensity = HapticIntensity.MEDIUM,
    val clickSoundEnabled: Boolean = false,
    val transitionMode: TransitionMode = TransitionMode.AUTOMIX,
    val autoMixEnabled: Boolean = true,
    val autoMixLength: AutoMixLength = AutoMixLength.AUTO,
    val crossfadeMs: Int = 3000,
    val autoMixEffectsEnabled: Boolean = true,
    val gaplessEnabled: Boolean = true,
    val autoPlayEnabled: Boolean = true,
    val spatialAudioEnabled: Boolean = true,
    val defaultPlaybackSpeed: Float = 1.0f,
    val autoFetchLyrics: Boolean = false,
    val lyricsFontSizeSp: Float = 24f,
    val showPronunciation: Boolean = false,
    val showTranslation: Boolean = false,
    val showCanvasVisuals: Boolean = true,
    val canvasEnabled: Boolean = false,
    val canvasFolderUri: String? = null,
    val scanFolders: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
    val multiArtistParsing: Boolean = true,
    val libraryTabsOrder: List<String> = listOf("SONGS", "ALBUMS", "ARTISTS", "GENRES", "FOLDERS"),
    val pinDefaultAction: PinAction = PinAction.OPEN,
    val sortField: SortField = SortField.TITLE,
    val sortAscending: Boolean = true,
    val smartShuffleEnabled: Boolean = false,
    val normalShuffleEnabled: Boolean = false,
    val repeatMode: Int = 0,
    val eqEnabled: Boolean = false,
    val eqBands: List<Int> = listOf(0, 0, 0, 0, 0),
    val genreCoverAlbumIds: Map<String, Long> = emptyMap()
)

data class PlaybackResumeState(
    val lastSongId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val lastQueueIds: List<Long> = emptyList()
)

class UserPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOW_PLAYING_STYLE = stringPreferencesKey("now_playing_style")
        val ALBUM_SCREEN_STYLE = stringPreferencesKey("album_screen_style")
        val LYRICS_STYLE = stringPreferencesKey("lyrics_style")
        val HOME_SCREEN_STYLE = stringPreferencesKey("home_screen_style")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val GRAYSCALE_ART = booleanPreferencesKey("grayscale_art")
        val AUTO_FETCH_ARTIST_ART = booleanPreferencesKey("auto_fetch_artist_art")
        val ART_DRIVEN_BACKDROP = booleanPreferencesKey("art_driven_backdrop")
        val HAPTICS = booleanPreferencesKey("haptics")
        val MUSIC_HAPTICS = booleanPreferencesKey("music_haptics")
        val HAPTIC_MODE = stringPreferencesKey("haptic_mode")
        val HAPTIC_INTENSITY = stringPreferencesKey("haptic_intensity")
        val CLICK_SOUND = booleanPreferencesKey("click_sound")
        val TRANSITION_MODE = stringPreferencesKey("transition_mode")
        val AUTOMIX_ENABLED = booleanPreferencesKey("automix_enabled")
        val AUTOMIX_LENGTH = stringPreferencesKey("automix_length")
        val CROSSFADE_MS = intPreferencesKey("crossfade_ms")
        val AUTOMIX_FX = booleanPreferencesKey("automix_fx")
        val GENRE_COVERS_JSON = stringPreferencesKey("genre_covers_json")
        val GAPLESS = booleanPreferencesKey("gapless")
        val AUTO_PLAY = booleanPreferencesKey("auto_play")
        val SPATIAL_AUDIO = booleanPreferencesKey("spatial_audio")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val AUTO_FETCH_LYRICS = booleanPreferencesKey("auto_fetch_lyrics")
        val LYRICS_FONT_SIZE = floatPreferencesKey("lyrics_font_size")
        val SHOW_PRONUNCIATION = booleanPreferencesKey("show_pronunciation")
        val SHOW_TRANSLATION = booleanPreferencesKey("show_translation")
        val SHOW_CANVAS_VISUALS = booleanPreferencesKey("show_canvas_visuals")
        val CANVAS_ENABLED = booleanPreferencesKey("canvas_enabled")
        val CANVAS_FOLDER_URI = stringPreferencesKey("canvas_folder_uri")
        val SCAN_FOLDERS = stringSetPreferencesKey("scan_folders")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val MULTI_ARTIST = booleanPreferencesKey("multi_artist")
        val LIBRARY_TABS = stringPreferencesKey("library_tabs")
        val PIN_ACTION = stringPreferencesKey("pin_action")
        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_ASC = booleanPreferencesKey("sort_asc")
        val SMART_SHUFFLE = booleanPreferencesKey("smart_shuffle")
        val NORMAL_SHUFFLE = booleanPreferencesKey("normal_shuffle")
        val REPEAT_MODE = intPreferencesKey("repeat_mode")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val LAST_SONG_ID = longPreferencesKey("last_song_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val LAST_QUEUE_IDS = stringPreferencesKey("last_queue_ids")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM
        val sort = prefs[Keys.SORT_FIELD]?.let { runCatching { SortField.valueOf(it) }.getOrNull() } ?: SortField.TITLE
        val trans = prefs[Keys.TRANSITION_MODE]?.let { runCatching { TransitionMode.valueOf(it) }.getOrNull() } ?: TransitionMode.AUTOMIX
        val amLen = prefs[Keys.AUTOMIX_LENGTH]?.let { runCatching { AutoMixLength.valueOf(it) }.getOrNull() } ?: AutoMixLength.AUTO
        val pinAct = prefs[Keys.PIN_ACTION]?.let { runCatching { PinAction.valueOf(it) }.getOrNull() } ?: PinAction.OPEN
        val hMode = prefs[Keys.HAPTIC_MODE]?.let { runCatching { HapticMode.valueOf(it) }.getOrNull() } ?: HapticMode.FULL_MIX
        val hInt = prefs[Keys.HAPTIC_INTENSITY]?.let { runCatching { HapticIntensity.valueOf(it) }.getOrNull() } ?: HapticIntensity.MEDIUM
        val npStyle = prefs[Keys.NOW_PLAYING_STYLE]?.let { runCatching { NowPlayingStyle.valueOf(it) }.getOrNull() } ?: NowPlayingStyle.DEFAULT
        val albumStyle = prefs[Keys.ALBUM_SCREEN_STYLE]?.let { runCatching { AlbumScreenStyle.valueOf(it) }.getOrNull() } ?: AlbumScreenStyle.DEFAULT
        val lyricsStyle = prefs[Keys.LYRICS_STYLE]?.let { runCatching { LyricsStyle.valueOf(it) }.getOrNull() } ?: LyricsStyle.DEFAULT
        val homeStyle = prefs[Keys.HOME_SCREEN_STYLE]?.let { runCatching { HomeScreenStyle.valueOf(it) }.getOrNull() } ?: HomeScreenStyle.DEFAULT
        val tabs = prefs[Keys.LIBRARY_TABS]?.split(",")?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
            ?: listOf("SONGS", "ALBUMS", "ARTISTS", "GENRES", "FOLDERS")
        val eqBands = prefs[Keys.EQ_BANDS]?.split(",")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 5 }
            ?: listOf(0, 0, 0, 0, 0)
        AppSettings(
            themeMode = theme,
            nowPlayingStyle = npStyle,
            albumScreenStyle = albumStyle,
            lyricsStyle = lyricsStyle,
            homeScreenStyle = homeStyle,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            grayscaleArtwork = prefs[Keys.GRAYSCALE_ART] ?: true,
            autoFetchArtistArt = prefs[Keys.AUTO_FETCH_ARTIST_ART] ?: true,
            artDrivenBackdrop = prefs[Keys.ART_DRIVEN_BACKDROP] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            musicHapticsEnabled = prefs[Keys.MUSIC_HAPTICS] ?: false,
            hapticMode = hMode,
            hapticIntensity = hInt,
            clickSoundEnabled = prefs[Keys.CLICK_SOUND] ?: false,
            transitionMode = trans,
            autoMixEnabled = prefs[Keys.AUTOMIX_ENABLED] ?: true,
            autoMixLength = amLen,
            crossfadeMs = prefs[Keys.CROSSFADE_MS] ?: 3000,
            autoMixEffectsEnabled = prefs[Keys.AUTOMIX_FX] ?: true,
            gaplessEnabled = prefs[Keys.GAPLESS] ?: true,
            autoPlayEnabled = prefs[Keys.AUTO_PLAY] ?: true,
            spatialAudioEnabled = prefs[Keys.SPATIAL_AUDIO] ?: true,
            defaultPlaybackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            autoFetchLyrics = prefs[Keys.AUTO_FETCH_LYRICS] ?: false,
            lyricsFontSizeSp = prefs[Keys.LYRICS_FONT_SIZE] ?: 24f,
            showPronunciation = prefs[Keys.SHOW_PRONUNCIATION] ?: false,
            showTranslation = prefs[Keys.SHOW_TRANSLATION] ?: false,
            showCanvasVisuals = prefs[Keys.SHOW_CANVAS_VISUALS] ?: true,
            canvasEnabled = prefs[Keys.CANVAS_ENABLED] ?: false,
            canvasFolderUri = prefs[Keys.CANVAS_FOLDER_URI],
            scanFolders = prefs[Keys.SCAN_FOLDERS] ?: emptySet(),
            excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
            multiArtistParsing = prefs[Keys.MULTI_ARTIST] ?: true,
            libraryTabsOrder = tabs,
            pinDefaultAction = pinAct,
            sortField = sort,
            sortAscending = prefs[Keys.SORT_ASC] ?: true,
            smartShuffleEnabled = prefs[Keys.SMART_SHUFFLE] ?: false,
            normalShuffleEnabled = prefs[Keys.NORMAL_SHUFFLE] ?: false,
            repeatMode = prefs[Keys.REPEAT_MODE] ?: 0,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqBands = eqBands,
            genreCoverAlbumIds = parseGenreCovers(prefs[Keys.GENRE_COVERS_JSON])
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun getResumeState(): PlaybackResumeState {
        val prefs = context.dataStore.data.first()
        val queue = prefs[Keys.LAST_QUEUE_IDS]?.split(",")?.mapNotNull { it.toLongOrNull() } ?: emptyList()
        return PlaybackResumeState(
            lastSongId = prefs[Keys.LAST_SONG_ID] ?: -1L,
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            lastQueueIds = queue
        )
    }

    suspend fun saveResumeState(songId: Long, positionMs: Long, queueIds: List<Long>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SONG_ID] = songId
            prefs[Keys.LAST_POSITION_MS] = positionMs
            prefs[Keys.LAST_QUEUE_IDS] = queueIds.take(500).joinToString(",")
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) { context.dataStore.edit { it[Keys.THEME_MODE] = mode.name } }
    suspend fun setNowPlayingStyle(style: NowPlayingStyle) { context.dataStore.edit { it[Keys.NOW_PLAYING_STYLE] = style.name } }
    suspend fun setAlbumScreenStyle(style: AlbumScreenStyle) { context.dataStore.edit { it[Keys.ALBUM_SCREEN_STYLE] = style.name } }
    suspend fun setLyricsStyle(style: LyricsStyle) { context.dataStore.edit { it[Keys.LYRICS_STYLE] = style.name } }
    suspend fun setHomeScreenStyle(style: HomeScreenStyle) { context.dataStore.edit { it[Keys.HOME_SCREEN_STYLE] = style.name } }
    suspend fun setDynamicColor(v: Boolean) { context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = v } }
    suspend fun setGrayscaleArtwork(v: Boolean) { context.dataStore.edit { it[Keys.GRAYSCALE_ART] = v } }
    suspend fun setAutoFetchArtistArt(v: Boolean) { context.dataStore.edit { it[Keys.AUTO_FETCH_ARTIST_ART] = v } }
    suspend fun setArtDrivenBackdrop(v: Boolean) { context.dataStore.edit { it[Keys.ART_DRIVEN_BACKDROP] = v } }
    suspend fun setHapticsEnabled(v: Boolean) { context.dataStore.edit { it[Keys.HAPTICS] = v } }
    suspend fun setMusicHapticsEnabled(v: Boolean) { context.dataStore.edit { it[Keys.MUSIC_HAPTICS] = v } }
    suspend fun setHapticMode(m: HapticMode) { context.dataStore.edit { it[Keys.HAPTIC_MODE] = m.name } }
    suspend fun setHapticIntensity(i: HapticIntensity) { context.dataStore.edit { it[Keys.HAPTIC_INTENSITY] = i.name } }
    suspend fun setClickSoundEnabled(v: Boolean) { context.dataStore.edit { it[Keys.CLICK_SOUND] = v } }
    suspend fun setTransitionMode(m: TransitionMode) { context.dataStore.edit { it[Keys.TRANSITION_MODE] = m.name } }
    suspend fun setAutoMixEnabled(v: Boolean) { context.dataStore.edit { it[Keys.AUTOMIX_ENABLED] = v } }
    suspend fun setAutoMixLength(l: AutoMixLength) { context.dataStore.edit { it[Keys.AUTOMIX_LENGTH] = l.name } }
    suspend fun setCrossfadeMs(ms: Int) { context.dataStore.edit { it[Keys.CROSSFADE_MS] = ms } }
    suspend fun setAutoMixEffects(v: Boolean) { context.dataStore.edit { it[Keys.AUTOMIX_FX] = v } }
    suspend fun setGaplessEnabled(v: Boolean) { context.dataStore.edit { it[Keys.GAPLESS] = v } }
    suspend fun setAutoPlayEnabled(v: Boolean) { context.dataStore.edit { it[Keys.AUTO_PLAY] = v } }
    suspend fun setSpatialAudioEnabled(v: Boolean) { context.dataStore.edit { it[Keys.SPATIAL_AUDIO] = v } }
    suspend fun setPlaybackSpeed(s: Float) { context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = s } }
    suspend fun setAutoFetchLyrics(v: Boolean) { context.dataStore.edit { it[Keys.AUTO_FETCH_LYRICS] = v } }
    suspend fun setLyricsFontSizeSp(s: Float) { context.dataStore.edit { it[Keys.LYRICS_FONT_SIZE] = s } }
    suspend fun setShowPronunciation(v: Boolean) { context.dataStore.edit { it[Keys.SHOW_PRONUNCIATION] = v } }
    suspend fun setShowTranslation(v: Boolean) { context.dataStore.edit { it[Keys.SHOW_TRANSLATION] = v } }
    suspend fun setShowCanvasVisuals(v: Boolean) { context.dataStore.edit { it[Keys.SHOW_CANVAS_VISUALS] = v } }
    suspend fun setCanvasEnabled(v: Boolean) { context.dataStore.edit { it[Keys.CANVAS_ENABLED] = v } }
    suspend fun setCanvasFolderUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri.isNullOrBlank()) prefs.remove(Keys.CANVAS_FOLDER_URI) else prefs[Keys.CANVAS_FOLDER_URI] = uri
        }
    }
    suspend fun setMultiArtistParsing(v: Boolean) { context.dataStore.edit { it[Keys.MULTI_ARTIST] = v } }
    suspend fun setLibraryTabsOrder(tabs: List<String>) { context.dataStore.edit { it[Keys.LIBRARY_TABS] = tabs.joinToString(",") } }
    suspend fun setPinDefaultAction(a: PinAction) { context.dataStore.edit { it[Keys.PIN_ACTION] = a.name } }
    suspend fun setSort(f: SortField, asc: Boolean) { context.dataStore.edit { it[Keys.SORT_FIELD] = f.name; it[Keys.SORT_ASC] = asc } }
    suspend fun setShuffleModes(normal: Boolean, smart: Boolean) { context.dataStore.edit { it[Keys.NORMAL_SHUFFLE] = normal; it[Keys.SMART_SHUFFLE] = smart } }
    suspend fun setRepeatMode(m: Int) { context.dataStore.edit { it[Keys.REPEAT_MODE] = m } }
    suspend fun setEq(e: Boolean, b: List<Int>) { context.dataStore.edit { it[Keys.EQ_ENABLED] = e; it[Keys.EQ_BANDS] = b.joinToString(",") } }

    suspend fun addScanFolder(u: String) { context.dataStore.edit { it[Keys.SCAN_FOLDERS] = (it[Keys.SCAN_FOLDERS] ?: emptySet()) + u } }
    suspend fun removeScanFolder(u: String) { context.dataStore.edit { it[Keys.SCAN_FOLDERS] = (it[Keys.SCAN_FOLDERS] ?: emptySet()) - u } }
    suspend fun addExcludedFolder(p: String) { context.dataStore.edit { it[Keys.EXCLUDED_FOLDERS] = (it[Keys.EXCLUDED_FOLDERS] ?: emptySet()) + p } }
    suspend fun removeExcludedFolder(p: String) { context.dataStore.edit { it[Keys.EXCLUDED_FOLDERS] = (it[Keys.EXCLUDED_FOLDERS] ?: emptySet()) - p } }
    suspend fun setScanFolders(folders: Set<String>) { context.dataStore.edit { it[Keys.SCAN_FOLDERS] = folders } }
    suspend fun setExcludedFolders(folders: Set<String>) { context.dataStore.edit { it[Keys.EXCLUDED_FOLDERS] = folders } }
    suspend fun setGenreCoverAlbumIds(covers: Map<String, Long>) {
        context.dataStore.edit { prefs ->
            val obj = org.json.JSONObject()
            covers.forEach { (k, v) ->
                val cleanKey = k.trim().lowercase()
                if (cleanKey.isNotEmpty() && v > 0L) obj.put(cleanKey, v)
            }
            prefs[Keys.GENRE_COVERS_JSON] = obj.toString()
        }
    }

    private fun parseGenreCovers(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val map = mutableMapOf<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optLong(k, 0L)
                if (v > 0L) map[k.lowercase()] = v
            }
            map
        }.getOrDefault(emptyMap())
    }

    suspend fun setGenreCoverAlbumId(genreName: String, albumId: Long?) {
        val key = genreName.trim().lowercase()
        if (key.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = parseGenreCovers(prefs[Keys.GENRE_COVERS_JSON]).toMutableMap()
            if (albumId == null || albumId <= 0L) {
                current.remove(key)
            } else {
                current[key] = albumId
            }
            val obj = org.json.JSONObject()
            current.forEach { (k, v) -> obj.put(k, v) }
            prefs[Keys.GENRE_COVERS_JSON] = obj.toString()
        }
    }
}

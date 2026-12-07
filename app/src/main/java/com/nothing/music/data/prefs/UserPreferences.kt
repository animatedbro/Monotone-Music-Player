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

enum class ThemeMode { SYSTEM, DARK, LIGHT }
enum class SortField { TITLE, ARTIST, DATE_ADDED, DURATION, PLAY_COUNT }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val grayscaleArtwork: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val clickSoundEnabled: Boolean = false,
    val crossfadeMs: Int = 0,
    val gaplessEnabled: Boolean = true,
    val defaultPlaybackSpeed: Float = 1.0f,
    val autoFetchLyrics: Boolean = false,
    val lyricsFontSizeSp: Float = 24f,
    val scanFolders: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
    val sortField: SortField = SortField.TITLE,
    val sortAscending: Boolean = true,
    val smartShuffleEnabled: Boolean = false,
    val normalShuffleEnabled: Boolean = false,
    val repeatMode: Int = 0,
    val eqEnabled: Boolean = false,
    val eqBands: List<Int> = listOf(0, 0, 0, 0, 0)
)

data class PlaybackResumeState(
    val lastSongId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val lastQueueIds: List<Long> = emptyList()
)

class UserPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GRAYSCALE_ART = booleanPreferencesKey("grayscale_art")
        val HAPTICS = booleanPreferencesKey("haptics")
        val CLICK_SOUND = booleanPreferencesKey("click_sound")
        val CROSSFADE_MS = intPreferencesKey("crossfade_ms")
        val GAPLESS = booleanPreferencesKey("gapless")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val AUTO_FETCH_LYRICS = booleanPreferencesKey("auto_fetch_lyrics")
        val LYRICS_FONT_SIZE = floatPreferencesKey("lyrics_font_size")
        val SCAN_FOLDERS = stringSetPreferencesKey("scan_folders")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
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
        val eqBands = prefs[Keys.EQ_BANDS]?.split(",")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 5 }
            ?: listOf(0, 0, 0, 0, 0)
        AppSettings(
            themeMode = theme,
            grayscaleArtwork = prefs[Keys.GRAYSCALE_ART] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            clickSoundEnabled = prefs[Keys.CLICK_SOUND] ?: false,
            crossfadeMs = prefs[Keys.CROSSFADE_MS] ?: 0,
            gaplessEnabled = prefs[Keys.GAPLESS] ?: true,
            defaultPlaybackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            autoFetchLyrics = prefs[Keys.AUTO_FETCH_LYRICS] ?: false,
            lyricsFontSizeSp = prefs[Keys.LYRICS_FONT_SIZE] ?: 24f,
            scanFolders = prefs[Keys.SCAN_FOLDERS] ?: emptySet(),
            excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
            sortField = sort,
            sortAscending = prefs[Keys.SORT_ASC] ?: true,
            smartShuffleEnabled = prefs[Keys.SMART_SHUFFLE] ?: false,
            normalShuffleEnabled = prefs[Keys.NORMAL_SHUFFLE] ?: false,
            repeatMode = prefs[Keys.REPEAT_MODE] ?: 0,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqBands = eqBands
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun getResumeState(): PlaybackResumeState {
        val prefs = context.dataStore.data.first()
        val queue = prefs[Keys.LAST_QUEUE_IDS]
            ?.split(",")
            ?.mapNotNull { it.toLongOrNull() }
            ?: emptyList()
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

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setGrayscaleArtwork(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GRAYSCALE_ART] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setClickSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CLICK_SOUND] = enabled }
    }

    suspend fun setCrossfadeMs(ms: Int) {
        context.dataStore.edit { it[Keys.CROSSFADE_MS] = ms }
    }

    suspend fun setGaplessEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GAPLESS] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }

    suspend fun setAutoFetchLyrics(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_FETCH_LYRICS] = enabled }
    }

    suspend fun setLyricsFontSizeSp(size: Float) {
        context.dataStore.edit { it[Keys.LYRICS_FONT_SIZE] = size }
    }

    suspend fun addScanFolder(uriString: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SCAN_FOLDERS] ?: emptySet()
            prefs[Keys.SCAN_FOLDERS] = current + uriString
        }
    }

    suspend fun removeScanFolder(uriString: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SCAN_FOLDERS] ?: emptySet()
            prefs[Keys.SCAN_FOLDERS] = current - uriString
        }
    }

    suspend fun addExcludedFolder(pathOrUri: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet()
            prefs[Keys.EXCLUDED_FOLDERS] = current + pathOrUri
        }
    }

    suspend fun removeExcludedFolder(pathOrUri: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet()
            prefs[Keys.EXCLUDED_FOLDERS] = current - pathOrUri
        }
    }

    suspend fun setSort(field: SortField, ascending: Boolean) {
        context.dataStore.edit {
            it[Keys.SORT_FIELD] = field.name
            it[Keys.SORT_ASC] = ascending
        }
    }

    suspend fun setShuffleModes(normal: Boolean, smart: Boolean) {
        context.dataStore.edit {
            it[Keys.NORMAL_SHUFFLE] = normal
            it[Keys.SMART_SHUFFLE] = smart
        }
    }

    suspend fun setRepeatMode(mode: Int) {
        context.dataStore.edit { it[Keys.REPEAT_MODE] = mode }
    }

    suspend fun setEq(enabled: Boolean, bands: List<Int>) {
        context.dataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_BANDS] = bands.joinToString(",")
        }
    }
}

package com.localbeat.app.data.local.datastore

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
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.localBeatDataStore: DataStore<Preferences> by preferencesDataStore(name = "localbeat_prefs")

data class UserPreferences(
    val pureBlackTheme: Boolean = true,
    val autoCategorizationEnabled: Boolean = true,
    val audioEnhancementsEnabled: Boolean = false,
    val activeEqPresetName: String = "Normal",
    val bassBoostEnabled: Boolean = false,
    val bassBoostStrength: Int = 0,
    val virtualizerEnabled: Boolean = false,
    val loudnessEnabled: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val repeatModeName: String = "OFF",
    val shuffleEnabled: Boolean = false,
    val lastTrackId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val hasCompletedInitialScan: Boolean = false,
    val persistedFolderUris: Set<String> = emptySet(),
    val recentSearches: List<String> = emptyList(),
    val permissionRequestedOnce: Boolean = false
)

@Singleton
class PreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val PURE_BLACK_THEME = booleanPreferencesKey("pure_black_theme")
        val AUTO_CATEGORIZATION = booleanPreferencesKey("auto_categorization")
        val AUDIO_ENHANCEMENTS = booleanPreferencesKey("audio_enhancements")
        val ACTIVE_EQ_PRESET = stringPreferencesKey("active_eq_preset")
        val BASS_BOOST_ENABLED = booleanPreferencesKey("bass_boost_enabled")
        val BASS_BOOST_STRENGTH = intPreferencesKey("bass_boost_strength")
        val VIRTUALIZER_ENABLED = booleanPreferencesKey("virtualizer_enabled")
        val LOUDNESS_ENABLED = booleanPreferencesKey("loudness_enabled")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val LAST_TRACK_ID = longPreferencesKey("last_track_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val HAS_SCANNED = booleanPreferencesKey("has_completed_initial_scan")
        val SAF_FOLDER_URIS = stringSetPreferencesKey("saf_folder_uris")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val PERMISSION_REQUESTED_ONCE = booleanPreferencesKey("permission_requested_once")
    }

    val preferences: Flow<UserPreferences> = context.localBeatDataStore.data.map { prefs ->
        val rawRecent = prefs[Keys.RECENT_SEARCHES].orEmpty()
        UserPreferences(
            pureBlackTheme = prefs[Keys.PURE_BLACK_THEME] ?: true,
            autoCategorizationEnabled = prefs[Keys.AUTO_CATEGORIZATION] ?: true,
            audioEnhancementsEnabled = prefs[Keys.AUDIO_ENHANCEMENTS] ?: false,
            activeEqPresetName = prefs[Keys.ACTIVE_EQ_PRESET] ?: "Normal",
            bassBoostEnabled = prefs[Keys.BASS_BOOST_ENABLED] ?: false,
            bassBoostStrength = prefs[Keys.BASS_BOOST_STRENGTH] ?: 0,
            virtualizerEnabled = prefs[Keys.VIRTUALIZER_ENABLED] ?: false,
            loudnessEnabled = prefs[Keys.LOUDNESS_ENABLED] ?: false,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SECONDS] ?: 0,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            repeatModeName = prefs[Keys.REPEAT_MODE] ?: "OFF",
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            lastTrackId = prefs[Keys.LAST_TRACK_ID] ?: -1L,
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            hasCompletedInitialScan = prefs[Keys.HAS_SCANNED] ?: false,
            persistedFolderUris = prefs[Keys.SAF_FOLDER_URIS] ?: emptySet(),
            recentSearches = rawRecent.split("||").map { it.trim() }.filter { it.isNotEmpty() },
            permissionRequestedOnce = prefs[Keys.PERMISSION_REQUESTED_ONCE] ?: false
        )
    }

    suspend fun setPureBlackTheme(enabled: Boolean) = context.localBeatDataStore.edit {
        it[Keys.PURE_BLACK_THEME] = enabled
    }

    suspend fun setAutoCategorization(enabled: Boolean) = context.localBeatDataStore.edit {
        it[Keys.AUTO_CATEGORIZATION] = enabled
    }

    suspend fun setAudioEnhancements(enabled: Boolean) = context.localBeatDataStore.edit {
        it[Keys.AUDIO_ENHANCEMENTS] = enabled
    }

    suspend fun setActiveEqPreset(name: String) = context.localBeatDataStore.edit {
        it[Keys.ACTIVE_EQ_PRESET] = name
    }

    suspend fun setBassBoost(enabled: Boolean, strength: Int) = context.localBeatDataStore.edit {
        it[Keys.BASS_BOOST_ENABLED] = enabled
        it[Keys.BASS_BOOST_STRENGTH] = strength.coerceIn(0, 1000)
    }

    suspend fun setVirtualizerEnabled(enabled: Boolean) = context.localBeatDataStore.edit {
        it[Keys.VIRTUALIZER_ENABLED] = enabled
    }

    suspend fun setLoudnessEnabled(enabled: Boolean) = context.localBeatDataStore.edit {
        it[Keys.LOUDNESS_ENABLED] = enabled
    }

    suspend fun setCrossfadeSeconds(seconds: Int) = context.localBeatDataStore.edit {
        it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12)
    }

    suspend fun setPlaybackSpeed(speed: Float) = context.localBeatDataStore.edit {
        it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f)
    }

    suspend fun setRepeatMode(modeName: String) = context.localBeatDataStore.edit {
        it[Keys.REPEAT_MODE] = modeName
    }

    suspend fun setShuffleEnabled(enabled: Boolean) = context.localBeatDataStore.edit {
        it[Keys.SHUFFLE_ENABLED] = enabled
    }

    suspend fun savePlaybackState(trackId: Long, positionMs: Long) = context.localBeatDataStore.edit {
        it[Keys.LAST_TRACK_ID] = trackId
        it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
    }

    suspend fun markInitialScanCompleted() = context.localBeatDataStore.edit {
        it[Keys.HAS_SCANNED] = true
    }

    suspend fun markPermissionRequested() = context.localBeatDataStore.edit {
        it[Keys.PERMISSION_REQUESTED_ONCE] = true
    }

    suspend fun addPersistedFolderUri(uri: String) = context.localBeatDataStore.edit {
        val existing = it[Keys.SAF_FOLDER_URIS] ?: emptySet()
        it[Keys.SAF_FOLDER_URIS] = existing + uri
    }

    suspend fun addRecentSearch(query: String) = context.localBeatDataStore.edit {
        val clean = query.trim()
        if (clean.isEmpty()) return@edit
        val current = (it[Keys.RECENT_SEARCHES].orEmpty())
            .split("||").map { s -> s.trim() }.filter { s -> s.isNotEmpty() && !s.equals(clean, ignoreCase = true) }
        it[Keys.RECENT_SEARCHES] = (listOf(clean) + current).take(8).joinToString("||")
    }

    suspend fun clearRecentSearches() = context.localBeatDataStore.edit {
        it.remove(Keys.RECENT_SEARCHES)
    }
}

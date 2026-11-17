package com.aura.music.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aura.music.data.model.AuraPresetThemes
import com.aura.music.data.model.AuraThemeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "aura_settings_datastore")

@Serializable
data class PersonalMusicDnaProfile(
    val favoriteArtists: List<String> = listOf("The Weeknd", "A.R. Rahman", "Daft Punk", "Arijit Singh", "Metro Boomin"),
    val favoriteGenres: List<String> = listOf("Synthwave", "Electronic", "Indian Indie", "Hip-Hop", "Soundtrack"),
    val favoriteSongs: List<String> = listOf("Blinding Lights", "Starboy", "Veridis Quo"),
    val dislikedArtistsOrGenres: List<String> = emptyList(),
    val onboardingCompleted: Boolean = true
)

@Serializable
data class AuraUserSettings(
    val activeTheme: AuraThemeConfig = AuraPresetThemes.MIDNIGHT_OBSIDIAN,
    val customThemes: List<AuraThemeConfig> = emptyList(),
    val dnaProfile: PersonalMusicDnaProfile = PersonalMusicDnaProfile(),
    val safRootTreeUri: String? = null,
    val vidMateFolderTreeUri: String? = null,
    val autoPhysicalOrganize: Boolean = false,
    val deleteOriginalsAfterVerify: Boolean = false,
    val autoSyncTrends: Boolean = true,
    val wifiOnlySync: Boolean = false,
    val offlineMode: Boolean = false,
    val reducedMotion: Boolean = false,
    val appLockEnabled: Boolean = false,
    val lastTrendSyncTimestamp: Long = 0L
)

class AuraPreferencesRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object Keys {
        val ACTIVE_THEME_JSON = stringPreferencesKey("active_theme_json")
        val CUSTOM_THEMES_JSON = stringPreferencesKey("custom_themes_json")
        val DNA_PROFILE_JSON = stringPreferencesKey("dna_profile_json")
        val SAF_ROOT_URI = stringPreferencesKey("saf_root_uri")
        val VIDMATE_FOLDER_URI = stringPreferencesKey("vidmate_folder_uri")
        val AUTO_ORGANIZE = booleanPreferencesKey("auto_organize")
        val DELETE_ORIGINALS = booleanPreferencesKey("delete_originals")
        val AUTO_SYNC_TRENDS = booleanPreferencesKey("auto_sync_trends")
        val WIFI_ONLY_SYNC = booleanPreferencesKey("wifi_only_sync")
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val LAST_SYNC_TS = longPreferencesKey("last_sync_ts")
    }

    val settingsFlow: Flow<AuraUserSettings> = context.dataStore.data.map { prefs ->
        val activeTheme = prefs[Keys.ACTIVE_THEME_JSON]?.let {
            runCatching { json.decodeFromString<AuraThemeConfig>(it) }.getOrNull()
        } ?: AuraPresetThemes.MIDNIGHT_OBSIDIAN

        val customThemes = prefs[Keys.CUSTOM_THEMES_JSON]?.let {
            runCatching { json.decodeFromString<List<AuraThemeConfig>>(it) }.getOrNull()
        } ?: emptyList()

        val dnaProfile = prefs[Keys.DNA_PROFILE_JSON]?.let {
            runCatching { json.decodeFromString<PersonalMusicDnaProfile>(it) }.getOrNull()
        } ?: PersonalMusicDnaProfile()

        AuraUserSettings(
            activeTheme = activeTheme,
            customThemes = customThemes,
            dnaProfile = dnaProfile,
            safRootTreeUri = prefs[Keys.SAF_ROOT_URI],
            vidMateFolderTreeUri = prefs[Keys.VIDMATE_FOLDER_URI],
            autoPhysicalOrganize = prefs[Keys.AUTO_ORGANIZE] ?: false,
            deleteOriginalsAfterVerify = prefs[Keys.DELETE_ORIGINALS] ?: false,
            autoSyncTrends = prefs[Keys.AUTO_SYNC_TRENDS] ?: true,
            wifiOnlySync = prefs[Keys.WIFI_ONLY_SYNC] ?: false,
            offlineMode = prefs[Keys.OFFLINE_MODE] ?: false,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
            lastTrendSyncTimestamp = prefs[Keys.LAST_SYNC_TS] ?: 0L
        )
    }

    suspend fun saveActiveTheme(theme: AuraThemeConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_THEME_JSON] = json.encodeToString(theme)
        }
    }

    suspend fun saveCustomThemes(themes: List<AuraThemeConfig>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_THEMES_JSON] = json.encodeToString(themes)
        }
    }

    suspend fun resetThemeToDefault() {
        saveActiveTheme(AuraPresetThemes.MIDNIGHT_OBSIDIAN)
    }

    suspend fun saveDnaProfile(profile: PersonalMusicDnaProfile) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DNA_PROFILE_JSON] = json.encodeToString(profile)
        }
    }

    suspend fun setSafRootUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri == null) prefs.remove(Keys.SAF_ROOT_URI) else prefs[Keys.SAF_ROOT_URI] = uri
        }
    }

    suspend fun setVidMateFolderUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri == null) prefs.remove(Keys.VIDMATE_FOLDER_URI) else prefs[Keys.VIDMATE_FOLDER_URI] = uri
        }
    }

    suspend fun updateBooleanSetting(
        autoOrganize: Boolean? = null,
        deleteOriginals: Boolean? = null,
        autoSync: Boolean? = null,
        wifiOnly: Boolean? = null,
        offlineMode: Boolean? = null,
        reducedMotion: Boolean? = null,
        appLock: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            autoOrganize?.let { prefs[Keys.AUTO_ORGANIZE] = it }
            deleteOriginals?.let { prefs[Keys.DELETE_ORIGINALS] = it }
            autoSync?.let { prefs[Keys.AUTO_SYNC_TRENDS] = it }
            wifiOnly?.let { prefs[Keys.WIFI_ONLY_SYNC] = it }
            offlineMode?.let { prefs[Keys.OFFLINE_MODE] = it }
            reducedMotion?.let { prefs[Keys.REDUCED_MOTION] = it }
            appLock?.let { prefs[Keys.APP_LOCK] = it }
        }
    }

    suspend fun updateLastSyncTimestamp(ts: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TS] = ts
        }
    }
}

package com.aura.music.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aura.music.AuraApplication
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.local.entity.PendingTrackEntity
import com.aura.music.data.local.entity.PlaylistEntity
import com.aura.music.data.local.entity.RecommendationEntity
import com.aura.music.data.local.entity.VideoItemEntity
import com.aura.music.data.model.AuraThemeConfig
import com.aura.music.data.preferences.AuraUserSettings
import com.aura.music.data.preferences.PersonalMusicDnaProfile
import com.aura.music.player.AuraPlayerController
import com.aura.music.worker.TrendSyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AuraMainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AuraApplication
    val repository = app.repository
    val preferences = app.preferencesRepository
    val spotifyManager = app.spotifyImportManager
    val handoffManager = app.handoffManager
    val tokenStore = app.secureTokenStore

    val settingsState: StateFlow<AuraUserSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuraUserSettings())

    val allTracks: StateFlow<List<LocalTrackEntity>> = repository.allTracksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<LocalTrackEntity>> = repository.recentlyPlayedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAdded: StateFlow<List<LocalTrackEntity>> = repository.recentlyAddedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mostPlayed: StateFlow<List<LocalTrackEntity>> = repository.mostPlayedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteTracks: StateFlow<List<LocalTrackEntity>> = repository.favoriteTracksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingTracks: StateFlow<List<PendingTrackEntity>> = repository.pendingTracksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videos: StateFlow<List<VideoItemEntity>> = repository.videosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recommendations: StateFlow<List<RecommendationEntity>> = repository.recommendationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val listeningEvents = repository.listeningEventsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val organizationLogs = repository.organizationLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playerController = AuraPlayerController(
        context = app,
        scope = viewModelScope,
        onTrackPlayed = { track ->
            viewModelScope.launch {
                repository.recordListeningEvent(track.id, track.title, track.artist, track.genre, "PLAY")
            }
        },
        onTrackSkipped = { track ->
            viewModelScope.launch {
                repository.recordListeningEvent(track.id, track.title, track.artist, track.genre, "SKIP")
            }
        }
    )

    val playbackState = playerController.state

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _sharedReelUrl = MutableStateFlow<String?>(null)
    val sharedReelUrl: StateFlow<String?> = _sharedReelUrl.asStateFlow()

    init {
        viewModelScope.launch {
            repository.scanAndSyncLocalMedia()
            repository.refreshRecommendationsAndTrends()
        }
    }

    private val _activeLyrics = MutableStateFlow<String?>(null)
    val activeLyrics: StateFlow<String?> = _activeLyrics.asStateFlow()

    fun loadLyricsForTrack(track: LocalTrackEntity) {
        viewModelScope.launch {
            _activeLyrics.value = "Fetching lyrics from LRCLIB..."
            val res = repository.fetchAndCacheLyrics(track)
            _activeLyrics.value = res ?: "No public lyrics found for '${track.title}'."
        }
    }

    fun clearActiveLyrics() {
        _activeLyrics.value = null
    }

    fun postStatus(message: String?) {
        _statusBanner.value = message
    }

    fun triggerLocalMediaScan() {
        viewModelScope.launch {
            _statusBanner.value = "Scanning MediaStore & authorized SAF folders..."
            val result = repository.scanAndSyncLocalMedia()
            _statusBanner.value = "Scan complete: ${result.verifiedTracks.size} tracks, ${result.pendingTracks.size} pending, ${result.separatedVideos.size} videos kept separate."
        }
    }

    fun triggerTrendAndDnaSync() {
        viewModelScope.launch {
            _statusBanner.value = "Synchronizing public music charts & recalculating Personal Music DNA..."
            val count = repository.refreshRecommendationsAndTrends()
            _statusBanner.value = "Updated $count personalized discovery recommendations."
        }
    }

    fun triggerPhysicalOrganization() {
        viewModelScope.launch {
            _statusBanner.value = "Organizing verified tracks into AURA/Music/<Artist>/<Album>/..."
            val (_, message) = repository.organizeAllLibraryTracks()
            _statusBanner.value = message
        }
    }

    fun confirmPendingItem(
        pending: PendingTrackEntity,
        title: String,
        artist: String,
        album: String,
        artworkUri: String?
    ) {
        viewModelScope.launch {
            val outcome = repository.confirmAndOrganizePendingTrack(
                pending = pending,
                confirmedTitle = title,
                confirmedArtist = artist,
                confirmedAlbum = album,
                confirmedArtworkUri = artworkUri
            )
            _statusBanner.value = outcome.message
        }
    }

    fun enrichPendingItem(pending: PendingTrackEntity) {
        viewModelScope.launch {
            _statusBanner.value = "Querying public music catalog for '${pending.filename}'..."
            val updated = repository.enrichPendingTrackFromWeb(pending)
            _statusBanner.value = if (updated != null) {
                "Suggested: ${updated.suggestedTitle} • ${updated.suggestedArtist} (${updated.suggestedAlbum})"
            } else {
                "No automatic catalog match found for '${pending.filename}'. Please edit fields manually."
            }
        }
    }

    fun handleIncomingSharedReel(sharedText: String, manualTitle: String? = null, manualArtist: String? = null) {
        viewModelScope.launch {
            _sharedReelUrl.value = sharedText
            val res = repository.handleSharedReelOrManualEntry(sharedText, manualTitle, manualArtist)
            _statusBanner.value = res.statusMessage
            if (!res.requiresManualEntry) {
                _sharedReelUrl.value = null
            }
        }
    }

    fun dismissSharedReelDialog() {
        _sharedReelUrl.value = null
    }

    fun handleSpotifyOAuthCallback(code: String) {
        viewModelScope.launch {
            val ok = spotifyManager.exchangeCodeForToken(code)
            _statusBanner.value = if (ok) {
                "Spotify account connected via OAuth PKCE. You can now import playlists by URL or ID."
            } else {
                "Spotify OAuth exchange did not complete. Check Client ID or use CSV/JSON import fallback."
            }
        }
    }

    fun importSpotifyByUrlOrId(playlistUrlOrId: String) {
        viewModelScope.launch {
            _statusBanner.value = "Fetching Spotify playlist metadata..."
            val imported = spotifyManager.fetchPublicPlaylistFromEmbed(playlistUrlOrId) ?: spotifyManager.fetchSpotifyPlaylistById(playlistUrlOrId)
            if (imported != null) {
                repository.saveImportedPlaylist(imported)
                _statusBanner.value = "Imported '${imported.name}' (${imported.tracks.size} tracks matched against local library)."
            } else {
                _statusBanner.value = "Spotify API requires an active OAuth session. Connect Spotify or use CSV/JSON fallback."
            }
        }
    }

    fun importPlaylistFromCsv(name: String, csvText: String) {
        viewModelScope.launch {
            val imported = spotifyManager.parseCsvPlaylist(name.ifBlank { "Imported CSV Playlist" }, csvText)
            repository.saveImportedPlaylist(imported)
            _statusBanner.value = "Imported '${imported.name}' with ${imported.tracks.size} tracks."
        }
    }

    fun importPlaylistFromJson(name: String, jsonText: String) {
        viewModelScope.launch {
            val imported = spotifyManager.parseJsonPlaylist(name.ifBlank { "Imported JSON Playlist" }, jsonText)
            repository.saveImportedPlaylist(imported)
            _statusBanner.value = "Imported '${imported.name}' with ${imported.tracks.size} tracks."
        }
    }

    fun applyTheme(theme: AuraThemeConfig) {
        viewModelScope.launch {
            preferences.saveActiveTheme(theme)
            _statusBanner.value = "Applied '${theme.name}' Liquid-Glass theme."
        }
    }

    fun saveCustomTheme(customTheme: AuraThemeConfig) {
        viewModelScope.launch {
            val existing = settingsState.value.customThemes.filterNot { it.id == customTheme.id }
            preferences.saveCustomThemes(existing + customTheme.copy(isCustom = true))
            preferences.saveActiveTheme(customTheme.copy(isCustom = true))
            _statusBanner.value = "Saved custom theme '${customTheme.name}'."
        }
    }

    fun duplicateTheme(source: AuraThemeConfig, newName: String) {
        val dup = source.copy(
            id = "custom_${System.currentTimeMillis()}",
            name = newName.trim().ifEmpty { "${source.name} Copy" },
            isCustom = true
        )
        saveCustomTheme(dup)
    }

    fun renameCustomTheme(themeId: String, newName: String) {
        viewModelScope.launch {
            val updated = settingsState.value.customThemes.map {
                if (it.id == themeId) it.copy(name = newName.trim()) else it
            }
            preferences.saveCustomThemes(updated)
            if (settingsState.value.activeTheme.id == themeId) {
                preferences.saveActiveTheme(settingsState.value.activeTheme.copy(name = newName.trim()))
            }
        }
    }

    fun resetThemeToDefault() {
        viewModelScope.launch {
            preferences.resetThemeToDefault()
            _statusBanner.value = "Reset theme to Midnight Obsidian."
        }
    }

    fun updateDnaProfile(profile: PersonalMusicDnaProfile) {
        viewModelScope.launch {
            preferences.saveDnaProfile(profile)
            repository.refreshRecommendationsAndTrends()
            _statusBanner.value = "Updated Personal Music DNA on-device profile."
        }
    }

    fun setSafRootFolder(uri: Uri) {
        viewModelScope.launch {
            preferences.setSafRootUri(uri.toString())
            app.physicalOrganizer.ensureAuraDirectoryStructure(uri)
            _statusBanner.value = "Configured AURA root folder and initialized AURA/Music, Pending, and Videos directories."
        }
    }

    fun setVidMateDownloadFolder(uri: Uri) {
        viewModelScope.launch {
            preferences.setVidMateFolderUri(uri.toString())
            repository.scanAndSyncLocalMedia()
            _statusBanner.value = "Connected VidMate download folder and scanned for new audio."
        }
    }

    fun updateSyncAndStorageFlags(
        autoOrganize: Boolean? = null,
        deleteOriginals: Boolean? = null,
        autoSync: Boolean? = null,
        wifiOnly: Boolean? = null,
        offlineMode: Boolean? = null,
        reducedMotion: Boolean? = null,
        appLock: Boolean? = null
    ) {
        viewModelScope.launch {
            preferences.updateBooleanSetting(
                autoOrganize = autoOrganize,
                deleteOriginals = deleteOriginals,
                autoSync = autoSync,
                wifiOnly = wifiOnly,
                offlineMode = offlineMode,
                reducedMotion = reducedMotion,
                appLock = appLock
            )
            wifiOnly?.let { TrendSyncWorker.schedulePeriodicSync(app, it) }
        }
    }
}

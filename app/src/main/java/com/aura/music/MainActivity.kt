package com.aura.music

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aura.music.data.model.NavigationAppearance
import com.aura.music.ui.screens.AuraStudioScreen
import com.aura.music.ui.screens.DiscoverScreen
import com.aura.music.ui.screens.HomeScreen
import com.aura.music.ui.screens.LibraryScreen
import com.aura.music.ui.screens.NowPlayingScreen
import com.aura.music.ui.screens.PlaylistsScreen
import com.aura.music.ui.screens.SettingsScreen
import com.aura.music.ui.theme.AuraAmbientGlassBackground
import com.aura.music.ui.theme.AuraLiquidGlassTheme
import com.aura.music.ui.theme.PersistentLiquidMiniPlayer
import com.aura.music.ui.viewmodel.AuraMainViewModel
import kotlinx.coroutines.launch

enum class AuraDestination(val title: String) {
    HOME("Home"),
    DISCOVER("Discover"),
    LIBRARY("My Library"),
    PLAYLISTS("Playlists"),
    NOW_PLAYING("Now Playing"),
    SETTINGS("Settings"),
    STUDIO("AURA Studio")
}

class MainActivity : ComponentActivity() {

    private val viewModel: AuraMainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        inspectIncomingIntent(intent)

        setContent {
            val settings by viewModel.settingsState.collectAsState()
            AuraLiquidGlassTheme(themeConfig = settings.activeTheme) {
                AuraRootApp(
                    viewModel = viewModel,
                    onPersistableUriPermission = { treeUri ->
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                treeUri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            )
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        inspectIncomingIntent(intent)
    }

    private fun inspectIncomingIntent(incoming: Intent?) {
        if (incoming == null) return
        // 1. Handle Share to AURA (Instagram Reels, YouTube Music, Spotify links)
        if (incoming.action == Intent.ACTION_SEND && incoming.type == "text/plain") {
            val sharedText = incoming.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                if (sharedText.contains("open.spotify.com/playlist/")) {
                    viewModel.importSpotifyByUrlOrId(sharedText)
                } else {
                    viewModel.handleIncomingSharedReel(sharedText)
                }
            }
        }
        // 2. Handle Official Spotify OAuth PKCE Redirect (`aura://spotify-callback?code=...`)
        if (incoming.action == Intent.ACTION_VIEW && incoming.data?.scheme == "aura" &&
            incoming.data?.host == "spotify-callback"
        ) {
            val code = incoming.data?.getQueryParameter("code")
            if (!code.isNullOrBlank()) {
                viewModel.handleSpotifyOAuthCallback(code)
            }
        }
    }
}

@Composable
fun AuraRootApp(
    viewModel: AuraMainViewModel,
    onPersistableUriPermission: (android.net.Uri) -> Unit
) {
    val settings by viewModel.settingsState.collectAsState()
    val allTracks by viewModel.allTracks.collectAsState()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsState()
    val recentlyAdded by viewModel.recentlyAdded.collectAsState()
    val pendingTracks by viewModel.pendingTracks.collectAsState()
    val videos by viewModel.videos.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val recommendations by viewModel.recommendations.collectAsState()
    val listeningEvents by viewModel.listeningEvents.collectAsState()
    val organizationLogs by viewModel.organizationLogs.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val sharedReelUrl by viewModel.sharedReelUrl.collectAsState()
    val activeLyrics by viewModel.activeLyrics.collectAsState()

    var currentDestination by remember { mutableStateOf(AuraDestination.HOME) }
    var libraryInitialTab by remember { mutableStateOf("Songs") }

    // Request runtime audio/video/notification permissions on first launch
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.triggerLocalMediaScan()
    }

    LaunchedEffect(Unit) {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissionLauncher.launch(perms)
    }

    // SAF Folder Pickers for AURA Root & VidMate Downloads
    val safRootPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onPersistableUriPermission(uri)
            viewModel.setSafRootFolder(uri)
        }
    }

    val vidMateFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onPersistableUriPermission(uri)
            viewModel.setVidMateDownloadFolder(uri)
        }
    }

    // Manual Title/Artist fallback dialog when an Instagram Reel hides metadata behind login
    if (sharedReelUrl != null) {
        var manualTitle by remember { mutableStateOf("") }
        var manualArtist by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.dismissSharedReelDialog() },
            title = { Text("Share to AURA • Identify Reel Audio") },
            text = {
                Column {
                    Text(
                        text = "Shared Link: $sharedReelUrl",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        text = "Enter the song title or artist from the Reel to match it against your local library and add it to Discover:",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    OutlinedTextField(
                        value = manualTitle,
                        onValueChange = { manualTitle = it },
                        label = { Text("Song Title") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = manualArtist,
                        onValueChange = { manualArtist = it },
                        label = { Text("Artist Name") },
                        singleLine = true,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.handleIncomingSharedReel(sharedReelUrl!!, manualTitle, manualArtist)
                        viewModel.dismissSharedReelDialog()
                        currentDestination = AuraDestination.DISCOVER
                    }
                ) {
                    Text("Add to Discover")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissSharedReelDialog() }) {
                    Text("Cancel")
                }
            }
        )
    }

    AuraAmbientGlassBackground(
        themeConfig = settings.activeTheme,
        reducedMotion = settings.reducedMotion
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PersistentLiquidMiniPlayer(
                        track = playbackState.currentTrack,
                        previewLabel = playbackState.previewTitle,
                        isPlaying = playbackState.isPlaying,
                        onTogglePlay = { viewModel.playerController.togglePlayPause() },
                        onNext = { viewModel.playerController.skipToNext() },
                        onExpandNowPlaying = { currentDestination = AuraDestination.NOW_PLAYING }
                    )

                    val navModifier = if (settings.activeTheme.navAppearance == NavigationAppearance.FLOATING_PILL) {
                        Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(28.dp))
                    } else {
                        Modifier.fillMaxWidth()
                    }

                    NavigationBar(
                        modifier = navModifier,
                        containerColor = Color(settings.activeTheme.surfaceHex).copy(alpha = 0.88f)
                    ) {
                        val mainTabs = listOf(
                            AuraDestination.HOME to Icons.Rounded.Home,
                            AuraDestination.DISCOVER to Icons.Rounded.Explore,
                            AuraDestination.LIBRARY to Icons.Rounded.LibraryMusic,
                            AuraDestination.PLAYLISTS to Icons.Rounded.QueueMusic,
                            AuraDestination.NOW_PLAYING to Icons.Rounded.PlayCircle,
                            AuraDestination.SETTINGS to Icons.Rounded.Settings
                        )
                        mainTabs.forEach { (dest, icon) ->
                            NavigationBarItem(
                                selected = currentDestination == dest,
                                onClick = { currentDestination = dest },
                                icon = { Icon(icon, contentDescription = dest.title) },
                                label = if (settings.activeTheme.navAppearance == NavigationAppearance.COMPACT_MINIMAL) {
                                    null
                                } else {
                                    { Text(dest.title, maxLines = 1) }
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (currentDestination) {
                    AuraDestination.HOME -> HomeScreen(
                        allTracks = allTracks,
                        recentlyPlayed = recentlyPlayed,
                        recentlyAdded = recentlyAdded,
                        pendingTracks = pendingTracks,
                        playlists = playlists,
                        recommendations = recommendations,
                        dnaProfile = settings.dnaProfile,
                        onPlayTrack = { list, idx -> viewModel.playerController.playTrackList(list, idx) },
                        onOpenDiscover = { currentDestination = AuraDestination.DISCOVER },
                        onOpenLibrary = {
                            libraryInitialTab = "Songs"
                            currentDestination = AuraDestination.LIBRARY
                        },
                        onOpenPending = {
                            libraryInitialTab = "Pending"
                            currentDestination = AuraDestination.LIBRARY
                        },
                        onOpenPlaylists = { currentDestination = AuraDestination.PLAYLISTS },
                        onOpenStudio = { currentDestination = AuraDestination.STUDIO },
                        onRescanMedia = { viewModel.triggerLocalMediaScan() }
                    )

                    AuraDestination.DISCOVER -> DiscoverScreen(
                        recommendations = recommendations,
                        onPreviewRecommendation = { rec ->
                            val preview = rec.previewAudioUrl
                            if (preview != null) {
                                viewModel.playerController.playAuthorizedPreview(rec.title, rec.artist, preview)
                            }
                        },
                        onApproveLike = { rec ->
                            viewModel. postStatus("Liked '${rec.title}'. Added positive signal to your Music DNA.")
                            viewModel.apply {
                                kotlinx.coroutines.MainScope().launch {
                                    repository.setRecommendationApproval(rec, "LIKED")
                                }
                            }
                        },
                        onRejectDislike = { rec ->
                            viewModel.apply {
                                kotlinx.coroutines.MainScope().launch {
                                    repository.setRecommendationApproval(rec, "DISLIKED")
                                }
                            }
                        },
                        onSaveForLater = { rec ->
                            viewModel.apply {
                                kotlinx.coroutines.MainScope().launch {
                                    repository.setRecommendationApproval(rec, "SAVED_FOR_LATER")
                                }
                            }
                            viewModel.postStatus("Saved '${rec.title}' for later review.")
                        },
                        onGetSongHandoff = { rec ->
                            val msg = viewModel.handoffManager.handoffGetSong(rec.title, rec.artist, rec.externalSourceUrl)
                            viewModel.postStatus(msg)
                        },
                        onOpenSource = { rec ->
                            viewModel.handoffManager.openOriginalSource(rec.externalSourceUrl)
                        },
                        onOpenInYouTubeMusic = { rec ->
                            viewModel.handoffManager.openInYouTubeMusic(rec.title, rec.artist)
                        },
                        onOpenInSpotify = { rec ->
                            viewModel.handoffManager.openInSpotify(rec.title, rec.artist, rec.externalSourceUrl)
                        },
                        onSubmitSharedReelOrHint = { url, title, artist ->
                            viewModel.handleIncomingSharedReel(url, title, artist)
                        },
                        onRefreshDiscovery = { viewModel.triggerTrendAndDnaSync() }
                    )

                    AuraDestination.LIBRARY -> LibraryScreen(
                        allTracks = allTracks,
                        pendingTracks = pendingTracks,
                        videos = videos,
                        initialTab = libraryInitialTab,
                        onPlayTrack = { list, idx -> viewModel.playerController.playTrackList(list, idx) },
                        onToggleFavorite = { track ->
                            kotlinx.coroutines.MainScope().launch {
                                viewModel.repository.toggleTrackFavorite(track)
                            }
                        },
                        onOrganizeAllPhysically = { viewModel.triggerPhysicalOrganization() },
                        onConfirmPending = { pending, title, artist, album, art ->
                            viewModel.confirmPendingItem(pending, title, artist, album, art)
                        },
                        onEnrichPending = { pending -> viewModel.enrichPendingItem(pending) },
                        onOpenVideoExternal = { video ->
                            viewModel.handoffManager.openVideoInExternalPlayer(video.contentUri)
                        }
                    )

                    AuraDestination.PLAYLISTS -> PlaylistsScreen(
                        playlists = playlists,
                        allLocalTracks = allTracks,
                        observeEntries = { id -> viewModel.repository.observePlaylistEntries(id) },
                        savedSpotifyClientId = viewModel.tokenStore.spotifyClientId,
                        onCreatePlaylist = { name, desc ->
                            kotlinx.coroutines.MainScope().launch {
                                viewModel.repository.createPersonalPlaylist(name, desc)
                            }
                        },
                        onDeletePlaylist = { id ->
                            kotlinx.coroutines.MainScope().launch {
                                viewModel.repository.deletePlaylist(id)
                            }
                        },
                        onBuildSpotifyOAuthUri = { clientId ->
                            viewModel.spotifyManager.buildPkceAuthorizationUri(clientId)
                        },
                        onImportSpotifyByUrl = { urlOrId -> viewModel.importSpotifyByUrlOrId(urlOrId) },
                        onImportCsv = { name, csv -> viewModel.importPlaylistFromCsv(name, csv) },
                        onImportJson = { name, json -> viewModel.importPlaylistFromJson(name, json) },
                        onPlayLocalTrack = { track ->
                            viewModel.playerController.playTrackList(listOf(track), 0)
                        },
                        onOpenExternalTrackUrl = { title, artist, extUrl ->
                            viewModel.handoffManager.openInSpotify(title, artist, extUrl)
                        }
                    )

                    AuraDestination.NOW_PLAYING -> NowPlayingScreen(
                        playbackState = playbackState,
                        onTogglePlay = { viewModel.playerController.togglePlayPause() },
                        onPrevious = { viewModel.playerController.skipToPrevious() },
                        onNext = { viewModel.playerController.skipToNext() },
                        onSeek = { pos -> viewModel.playerController.seekTo(pos) },
                        onToggleShuffle = { viewModel.playerController.toggleShuffle() },
                        onCycleRepeat = { viewModel.playerController.cycleRepeatMode() },
                        onSetSpeed = { spd -> viewModel.playerController.setPlaybackSpeed(spd) },
                        onSetSleepTimer = { mins -> viewModel.playerController.setSleepTimer(mins) },
                        activeLyrics = activeLyrics,
                        onFetchLyrics = { track -> viewModel.loadLyricsForTrack(track) },
                        onSelectQueueItem = { q, idx -> viewModel.playerController.playTrackList(q, idx) }
                    )

                    AuraDestination.STUDIO -> AuraStudioScreen(
                        activeTheme = settings.activeTheme,
                        customThemes = settings.customThemes,
                        onApplyTheme = { viewModel.applyTheme(it) },
                        onSaveCustomTheme = { viewModel.saveCustomTheme(it) },
                        onDuplicateTheme = { src, name -> viewModel.duplicateTheme(src, name) },
                        onResetDefault = { viewModel.resetThemeToDefault() }
                    )

                    AuraDestination.SETTINGS -> SettingsScreen(
                        settings = settings,
                        listeningEvents = listeningEvents,
                        organizationLogs = organizationLogs,
                        onOpenAuraStudio = { currentDestination = AuraDestination.STUDIO },
                        onPickSafRootFolder = { safRootPicker.launch(null) },
                        onPickVidMateFolder = { vidMateFolderPicker.launch(null) },
                        onOrganizeLibraryNow = { viewModel.triggerPhysicalOrganization() },
                        onSaveDnaProfile = { viewModel.updateDnaProfile(it) },
                        onUpdateFlags = { a, d, s, w, o, r, l ->
                            viewModel.updateSyncAndStorageFlags(a, d, s, w, o, r, l)
                        },
                        onRefreshTrendsNow = { viewModel.triggerTrendAndDnaSync() },
                        onExportBackupJson = { viewModel.repository.exportBackupJson() },
                        onRestoreBackupJson = { raw -> viewModel.repository.restoreBackupJson(raw) }
                    )
                }

                // Dismissible In-App Status Banner
                if (!statusBanner.isNullOrBlank()) {
                    Surface(
                        color = Color(settings.activeTheme.surfaceHex).copy(alpha = 0.95f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(12.dp)
                            .fillMaxWidth()
                    ) {
                         androidx.compose.foundation.layout.Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = statusBanner!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.postStatus(null) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss")
                            }
                        }
                    }
                }
            }
        }
    }
}

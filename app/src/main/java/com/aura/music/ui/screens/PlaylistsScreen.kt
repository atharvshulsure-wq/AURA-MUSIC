package com.aura.music.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.local.entity.PlaylistEntity
import com.aura.music.data.local.entity.PlaylistEntryEntity
import com.aura.music.ui.theme.LiquidGlassCard
import com.aura.music.ui.theme.SectionHeader
import kotlinx.coroutines.flow.Flow

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistEntity>,
    allLocalTracks: List<LocalTrackEntity>,
    observeEntries: (Long) -> Flow<List<PlaylistEntryEntity>>,
    savedSpotifyClientId: String?,
    onCreatePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onBuildSpotifyOAuthUri: (String) -> android.net.Uri,
    onImportSpotifyByUrl: (String) -> Unit,
    onImportCsv: (String, String) -> Unit,
    onImportJson: (String, String) -> Unit,
    onPlayLocalTrack: (LocalTrackEntity) -> Unit,
    onOpenExternalTrackUrl: (String, String, String?) -> Unit
) {
    val context = LocalContext.current
    var newPlaylistName by remember { mutableStateOf("") }
    var newPlaylistDesc by remember { mutableStateOf("") }
    var showSpotifyImportPanel by remember { mutableStateOf(false) }
    var spotifyClientId by remember { mutableStateOf(savedSpotifyClientId.orEmpty()) }
    var spotifyUrlOrId by remember { mutableStateOf("") }
    var fallbackPlaylistTitle by remember { mutableStateOf("") }
    var fallbackPayload by remember { mutableStateOf("") }
    var selectedPlaylistId by remember { mutableStateOf<Long?>(playlists.firstOrNull()?.id) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Playlists & Official Spotify Import",
                subtitle = "Local matching enabled • Unavailable tracks show external source links",
                actionLabel = if (showSpotifyImportPanel) "Close Importer" else "Spotify Import",
                onAction = { showSpotifyImportPanel = !showSpotifyImportPanel }
            )
        }

        // Create New Personal Playlist
        item {
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Create Personal Playlist",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            label = { Text("Playlist Name") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = newPlaylistDesc,
                            onValueChange = { newPlaylistDesc = it },
                            label = { Text("Description") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Button(
                        onClick = {
                            if (newPlaylistName.isNotBlank()) {
                                onCreatePlaylist(newPlaylistName, newPlaylistDesc)
                                newPlaylistName = ""
                                newPlaylistDesc = ""
                            }
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Playlist")
                    }
                }
            }
        }

        // Official Spotify OAuth PKCE & CSV/JSON Fallback Importer
        if (showSpotifyImportPanel) {
            item {
                LiquidGlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Spotify Playlist Metadata Import (OAuth PKCE + CSV/JSON Fallback)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Zero client secrets are embedded in the APK. Connect via your own Spotify Developer Client ID (PKCE) or paste CSV/JSON playlist rows below.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = spotifyClientId,
                            onValueChange = { spotifyClientId = it },
                            label = { Text("Spotify Client ID (for Official OAuth PKCE)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (spotifyClientId.isNotBlank()) {
                                        val authUri = onBuildSpotifyOAuthUri(spotifyClientId)
                                        context.startActivity(Intent(Intent.ACTION_VIEW, authUri))
                                    }
                                }
                            ) {
                                Text("Connect Spotify OAuth")
                            }
                            OutlinedTextField(
                                value = spotifyUrlOrId,
                                onValueChange = { spotifyUrlOrId = it },
                                label = { Text("Spotify Playlist URL / ID") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Button(onClick = { onImportSpotifyByUrl(spotifyUrlOrId) }) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "CSV / JSON Fallback Importer (Format: Track Name, Artist Name, Album Name, Spotify URL)",
                            style = MaterialTheme.typography.labelMedium
                        )
                        OutlinedTextField(
                            value = fallbackPlaylistTitle,
                            onValueChange = { fallbackPlaylistTitle = it },
                            label = { Text("Imported Playlist Title") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = fallbackPayload,
                            onValueChange = { fallbackPayload = it },
                            label = { Text("Paste CSV lines or JSON array here") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onImportCsv(fallbackPlaylistTitle, fallbackPayload)
                                    fallbackPayload = ""
                                }
                            ) {
                                Text("Import CSV")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onImportJson(fallbackPlaylistTitle, fallbackPayload)
                                    fallbackPayload = ""
                                }
                            ) {
                                Text("Import JSON")
                            }
                        }
                    }
                }
            }
        }

        // Playlists List
        items(playlists, key = { it.id }) { playlist ->
            val isExpanded = selectedPlaylistId == playlist.id
            LiquidGlassCard(onClick = { selectedPlaylistId = if (isExpanded) null else playlist.id }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (playlist.isSpotifyImport) "Spotify Metadata Import • ${playlist.description}" else playlist.description.ifBlank { "Personal Playlist" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete Playlist")
                        }
                    }

                    if (isExpanded) {
                        val entries by observeEntries(playlist.id).collectAsState(initial = emptyList())
                        if (entries.isEmpty()) {
                            Text(
                                text = "No tracks in this playlist yet.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            entries.forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "${entry.artist} • ${entry.album}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        )
                                    }
                                    if (entry.isAvailableLocally && entry.localTrackId != null) {
                                        val matched = allLocalTracks.firstOrNull { it.id == entry.localTrackId }
                                        AssistChip(
                                            onClick = { if (matched != null) onPlayLocalTrack(matched) },
                                            label = { Text("Play Local") },
                                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) }
                                        )
                                    } else {
                                        AssistChip(
                                            onClick = {
                                                onOpenExternalTrackUrl(entry.title, entry.artist, entry.externalSourceUrl)
                                            },
                                            label = { Text("Unavailable Locally • Open Source") },
                                            leadingIcon = { Icon(Icons.Rounded.OpenInNew, contentDescription = null) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(95.dp)) }
    }
}

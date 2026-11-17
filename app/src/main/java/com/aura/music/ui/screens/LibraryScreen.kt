package com.aura.music.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.local.entity.PendingTrackEntity
import com.aura.music.data.local.entity.VideoItemEntity
import com.aura.music.ui.theme.LiquidGlassCard
import com.aura.music.ui.theme.SectionHeader

@Composable
fun LibraryScreen(
    allTracks: List<LocalTrackEntity>,
    pendingTracks: List<PendingTrackEntity>,
    videos: List<VideoItemEntity>,
    initialTab: String = "Songs",
    onPlayTrack: (List<LocalTrackEntity>, Int) -> Unit,
    onToggleFavorite: (LocalTrackEntity) -> Unit,
    onOrganizeAllPhysically: () -> Unit,
    onConfirmPending: (PendingTrackEntity, String, String, String, String?) -> Unit,
    onEnrichPending: (PendingTrackEntity) -> Unit,
    onOpenVideoExternal: (VideoItemEntity) -> Unit
) {
    val tabs = listOf(
        "Songs (${allTracks.size})",
        "Artists",
        "Albums",
        "Pending (${pendingTracks.size})",
        "Videos (${videos.size})",
        "Duplicates"
    )
    var selectedTab by remember(initialTab) {
        mutableStateOf(
            when (initialTab) {
                "Pending" -> tabs[3]
                "Videos" -> tabs[4]
                else -> tabs[0]
            }
        )
    }
    var searchQuery by remember { mutableStateOf("") }

    val filteredTracks = remember(allTracks, searchQuery) {
        if (searchQuery.isBlank()) allTracks
        else allTracks.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true) ||
                it.album.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "My Personal Music Library",
                subtitle = "AURA/Music/<Artist>/<Album>/<Song.mp3> • Videos kept strictly separate",
                actionLabel = "Organize Files",
                onAction = onOrganizeAllPhysically
            )
        }

        // Global Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                label = { Text("Search songs, artists, albums, formats...") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        // Sub-navigation Tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs) { tab ->
                    FilterChip(
                        selected = selectedTab.startsWith(tab.substringBefore(" ")),
                        onClick = { selectedTab = tab },
                        label = { Text(tab) }
                    )
                }
            }
        }

        when {
            selectedTab.startsWith("Songs") -> {
                items(filteredTracks.size) { index ->
                    val track = filteredTracks[index]
                    LiquidGlassCard(onClick = { onPlayTrack(filteredTracks, index) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${track.artist} • ${track.album}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${track.formatLabel} • ${(track.durationMs / 1000)}s • ${track.organizedPath ?: track.relativePath}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onToggleFavorite(track) }) {
                                    Icon(
                                        imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(onClick = { onPlayTrack(filteredTracks, index) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            selectedTab.startsWith("Artists") -> {
                val groupedArtists = filteredTracks.groupBy { it.artist }
                items(groupedArtists.keys.toList()) { artist ->
                    val artistTracks = groupedArtists[artist].orEmpty()
                    LiquidGlassCard(onClick = { onPlayTrack(artistTracks, 0) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = artist,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${artistTracks.size} track(s) • Folder: AURA/Music/$artist/",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }
                            AssistChip(
                                onClick = { onPlayTrack(artistTracks, 0) },
                                label = { Text("Play Artist") }
                            )
                        }
                    }
                }
            }

            selectedTab.startsWith("Albums") -> {
                val groupedAlbums = filteredTracks.groupBy { "${it.album} — ${it.artist}" }
                items(groupedAlbums.keys.toList()) { albumKey ->
                    val albumTracks = groupedAlbums[albumKey].orEmpty()
                    LiquidGlassCard(onClick = { onPlayTrack(albumTracks, 0) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = albumKey,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${albumTracks.size} track(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }
                            AssistChip(
                                onClick = { onPlayTrack(albumTracks, 0) },
                                label = { Text("Play Album") }
                            )
                        }
                    }
                }
            }

            selectedTab.startsWith("Pending") -> {
                if (pendingTracks.isEmpty()) {
                    item {
                        LiquidGlassCard {
                            Text(
                                text = "All local audio files have verified metadata! Any future uncertain files (missing artist/album or raw download names) will appear here under Pending Identification.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    items(pendingTracks, key = { it.id }) { pending ->
                        PendingIdentificationEditorCard(
                            pending = pending,
                            onConfirm = onConfirmPending,
                            onEnrich = onEnrichPending
                        )
                    }
                }
            }

            selectedTab.startsWith("Videos") -> {
                item {
                    LiquidGlassCard {
                        Text(
                            text = "Video Separation Active: MP4/MKV/WEBM files are isolated from your audio library and never mixed into music queues.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                items(videos, key = { it.id }) { video ->
                    LiquidGlassCard(onClick = { onOpenVideoExternal(video) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.filename,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${video.category} • ${(video.durationMs / 1000)}s • ${(video.fileSize / (1024 * 1024))} MB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Location: ${video.relativePath}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                )
                            }
                            AssistChip(
                                onClick = { onOpenVideoExternal(video) },
                                label = { Text("Open Player") },
                                leadingIcon = { Icon(Icons.Rounded.VideoLibrary, contentDescription = null) }
                            )
                        }
                    }
                }
            }

            selectedTab.startsWith("Duplicates") -> {
                val duplicateGroups = allTracks
                    .groupBy { "${it.title.lowercase().trim()}|${it.artist.lowercase().trim()}" }
                    .filter { it.value.size > 1 }

                if (duplicateGroups.isEmpty()) {
                    item {
                        LiquidGlassCard {
                            Text(
                                text = "Smart Duplicate Detector: 0 duplicate tracks detected across your library.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    items(duplicateGroups.entries.toList()) { entry ->
                        LiquidGlassCard {
                            Column {
                                Text(
                                    text = "${entry.value.first().title} — ${entry.value.first().artist}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${entry.value.size} copies found across folders:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                entry.value.forEach { dup ->
                                    Text(
                                        text = "• ${dup.relativePath}/${dup.displayName} (${dup.fileSize / 1024} KB)",
                                        style = MaterialTheme.typography.labelSmall
                                    )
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

@Composable
private fun PendingIdentificationEditorCard(
    pending: PendingTrackEntity,
    onConfirm: (PendingTrackEntity, String, String, String, String?) -> Unit,
    onEnrich: (PendingTrackEntity) -> Unit
) {
    var title by remember(pending) {
        mutableStateOf(pending.suggestedTitle ?: pending.detectedTitle ?: pending.filename.substringBeforeLast('.'))
    }
    var artist by remember(pending) {
        mutableStateOf(pending.suggestedArtist ?: pending.detectedArtist ?: "")
    }
    var album by remember(pending) {
        mutableStateOf(pending.suggestedAlbum ?: pending.detectedAlbum ?: "")
    }

    LiquidGlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = pending.filename,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Status: ${pending.missingFieldsSummary} • Bucket: AURA/Pending/${pending.pendingCategory}/",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Song Title") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Artist Name") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text("Album Name") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedButton(onClick = { onEnrich(pending) }) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lookup Catalog")
                }
                Button(onClick = { onConfirm(pending, title, artist, album, pending.artworkUri) }) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save & Organize")
                }
            }
        }
    }
}

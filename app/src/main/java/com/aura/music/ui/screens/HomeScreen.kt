package com.aura.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.local.entity.PendingTrackEntity
import com.aura.music.data.local.entity.PlaylistEntity
import com.aura.music.data.local.entity.RecommendationEntity
import com.aura.music.data.preferences.PersonalMusicDnaProfile
import com.aura.music.ui.theme.LiquidGlassCard
import com.aura.music.ui.theme.SectionHeader
import java.util.Calendar

@Composable
fun HomeScreen(
    allTracks: List<LocalTrackEntity>,
    recentlyPlayed: List<LocalTrackEntity>,
    recentlyAdded: List<LocalTrackEntity>,
    pendingTracks: List<PendingTrackEntity>,
    playlists: List<PlaylistEntity>,
    recommendations: List<RecommendationEntity>,
    dnaProfile: PersonalMusicDnaProfile,
    onPlayTrack: (List<LocalTrackEntity>, Int) -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenPending: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenStudio: () -> Unit,
    onRescanMedia: () -> Unit
) {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..11 -> "Good Morning, Atharv"
        in 12..16 -> "Good Afternoon, Atharv"
        in 17..21 -> "Good Evening, Atharv"
        else -> "Late Night Sessions, Atharv"
    }

    val personalPlaylists = playlists.filter { !it.isSpotifyImport }
    val spotifyPlaylists = playlists.filter { it.isSpotifyImport }
    val trendingRecs = recommendations.filter { it.category == "Trending Now" || it.category == "Recently Popular" }
    val tasteRecs = recommendations.filter { it.category == "For Your Taste" || it.category == "Similar Artists" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. AURA Branding & Greeting Header
        item {
            LiquidGlassCard(cornerRadius = 26.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "AURA",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 3.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "• PRIVATE ECOSYSTEM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "My music, my taste, my library, my control.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.70f)
                        )
                    }
                    Row {
                        IconButton(onClick = onOpenStudio) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Open AURA Studio",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        IconButton(onClick = onRescanMedia) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Scan Local Music",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // 2. Quick Ecosystem Status Cards (Local Library & Pending Identification)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiquidGlassCard(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenLibrary
                ) {
                    Column {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${allTracks.size} Tracks",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Local Music Library",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }

                LiquidGlassCard(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPending
                ) {
                    Column {
                        Icon(
                            imageVector = Icons.Rounded.PendingActions,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${pendingTracks.size} Pending",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Pending Identification",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        // 3. Continue Listening / Recently Played
        item {
            SectionHeader(
                title = "Continue Listening & Recently Played",
                subtitle = if (recentlyPlayed.isEmpty()) "Play any local track to build your on-device history" else "Instant resume from your local library",
                actionLabel = "Library",
                onAction = onOpenLibrary
            )
            val displayList = if (recentlyPlayed.isNotEmpty()) recentlyPlayed else allTracks.take(8)
            if (displayList.isEmpty()) {
                LiquidGlassCard {
                    Text(
                        text = "No local audio files detected yet. Tap the refresh icon or grant storage permissions to scan your phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                    )
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(displayList.size) { index ->
                        val track = displayList[index]
                        TrackGlassTile(
                            track = track,
                            onClick = { onPlayTrack(displayList, index) }
                        )
                    }
                }
            }
        }

        // 4. Favourite Artists (from Personal Music DNA + Local Library)
        item {
            SectionHeader(
                title = "Favourite Artists",
                subtitle = "Anchored to your on-device Music DNA"
            )
            val artists = (dnaProfile.favoriteArtists + allTracks.map { it.artist })
                .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
                .distinct()
                .take(10)

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(artists) { artistName ->
                    LiquidGlassCard(
                        cornerRadius = 50.dp,
                        modifier = Modifier.width(155.dp),
                        onClick = onOpenLibrary
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.secondary
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = artistName.take(1).uppercase(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = artistName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 5. Recently Added Local Music
        if (recentlyAdded.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recently Added",
                    subtitle = "Newly detected audio files on your Samsung device"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recentlyAdded.size) { idx ->
                        TrackGlassTile(
                            track = recentlyAdded[idx],
                            onClick = { onPlayTrack(recentlyAdded, idx) }
                        )
                    }
                }
            }
        }

        // 6. Personal Playlists & Imported Spotify Playlists
        item {
            SectionHeader(
                title = "Personal & Imported Spotify Playlists",
                subtitle = "${personalPlaylists.size} Personal • ${spotifyPlaylists.size} Spotify Imports",
                actionLabel = "Manage",
                onAction = onOpenPlaylists
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiquidGlassCard(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPlaylists
                ) {
                    Column {
                        Icon(
                            imageVector = Icons.Rounded.FolderSpecial,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Personal Playlists (${personalPlaylists.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "100% curated by you",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
                LiquidGlassCard(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPlaylists
                ) {
                    Column {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Spotify Imports (${spotifyPlaylists.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Matched with local audio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        // 7. Discover For Me & Trending Music Preview
        item {
            SectionHeader(
                title = "Discover For Me & Trending Music",
                subtitle = "Weighted by your Personal Music DNA • Approval required before library entry",
                actionLabel = "Explore All",
                onAction = onOpenDiscover
            )
            val combinedPreview = (tasteRecs.take(3) + trendingRecs.take(3)).distinctBy { it.title }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                combinedPreview.forEach { rec ->
                    LiquidGlassCard(onClick = onOpenDiscover) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${rec.artist} • ${rec.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = rec.recommendationReason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                )
                            }
                            AssistChip(
                                onClick = onOpenDiscover,
                                label = { Text("DNA ${(rec.weightedScore * 100).toInt()}%") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.TrendingUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(90.dp)) }
    }
}

@Composable
private fun TrackGlassTile(
    track: LocalTrackEntity,
    onClick: () -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier.width(168.dp),
        cornerRadius = 20.dp,
        onClick = onClick
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
    }
}

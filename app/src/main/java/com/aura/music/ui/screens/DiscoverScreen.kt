package com.aura.music.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import com.aura.music.data.local.entity.RecommendationEntity
import com.aura.music.ui.theme.LiquidGlassCard
import com.aura.music.ui.theme.SectionHeader

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    recommendations: List<RecommendationEntity>,
    onPreviewRecommendation: (RecommendationEntity) -> Unit,
    onApproveLike: (RecommendationEntity) -> Unit,
    onRejectDislike: (RecommendationEntity) -> Unit,
    onSaveForLater: (RecommendationEntity) -> Unit,
    onGetSongHandoff: (RecommendationEntity) -> Unit,
    onOpenSource: (RecommendationEntity) -> Unit,
    onOpenInYouTubeMusic: (RecommendationEntity) -> Unit,
    onOpenInSpotify: (RecommendationEntity) -> Unit,
    onSubmitSharedReelOrHint: (String, String?, String?) -> Unit,
    onRefreshDiscovery: () -> Unit
) {
    val categories = listOf(
        "All",
        "For Your Taste",
        "Trending Now",
        "Similar Artists",
        "Emerging Artists",
        "Recently Popular",
        "Hidden Gems",
        "Instagram Discoveries"
    )
    var selectedCategory by remember { mutableStateOf("All") }
    var reelUrlInput by remember { mutableStateOf("") }
    var manualTitleInput by remember { mutableStateOf("") }
    var manualArtistInput by remember { mutableStateOf("") }
    var showReelSheet by remember { mutableStateOf(false) }

    val filtered = remember(recommendations, selectedCategory) {
        if (selectedCategory == "All") recommendations
        else recommendations.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Discover For Me",
                subtitle = "Personal Taste (72%) outweighs Raw Popularity (10%) • Zero auto-add to library",
                actionLabel = "Refresh Now",
                onAction = onRefreshDiscovery
            )
        }

        // Share Instagram Reel / Audio Link Card
        item {
            LiquidGlassCard {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Instagram Reel & Trend Audio Discovery",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Share any Instagram Reel directly from the Instagram app to 'AURA', or paste a Reel link / song hint below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            )
                        }
                        OutlinedButton(onClick = { showReelSheet = !showReelSheet }) {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (showReelSheet) "Hide" else "Identify Reel")
                        }
                    }

                    if (showReelSheet) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = reelUrlInput,
                            onValueChange = { reelUrlInput = it },
                            label = { Text("Instagram Reel URL (optional if entering song hint)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = manualTitleInput,
                                onValueChange = { manualTitleInput = it },
                                label = { Text("Song Title Hint (Fallback)") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = manualArtistInput,
                                onValueChange = { manualArtistInput = it },
                                label = { Text("Artist Hint") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                onSubmitSharedReelOrHint(
                                    reelUrlInput,
                                    manualTitleInput.takeIf { it.isNotBlank() },
                                    manualArtistInput.takeIf { it.isNotBlank() }
                                )
                                reelUrlInput = ""
                                manualTitleInput = ""
                                manualArtistInput = ""
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Identify & Add to Discovery")
                        }
                    }
                }
            }
        }

        // Category Filter Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) }
                    )
                }
            }
        }

        // Recommendations List
        items(filtered, key = { it.id }) { rec ->
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${rec.artist} • ${rec.album.ifBlank { "Single" }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        AssistChip(
                            onClick = {},
                            label = { Text("DNA ${(rec.weightedScore * 100).toInt()}%") }
                        )
                    }

                    Text(
                        text = "Why: ${rec.recommendationReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Source: ${rec.sourceName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = rec.popularityNote ?: "Popularity: Unverified / Not Fabricated",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }

                    Text(
                        text = if (rec.previewAudioUrl != null) {
                            "Preview: Authorized 30s audio stream available"
                        } else {
                            "Preview: No direct audio stream from source — external link offered below"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (rec.previewAudioUrl != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (rec.previewAudioUrl != null) {
                            AssistChip(
                                onClick = { onPreviewRecommendation(rec) },
                                label = { Text("Preview 30s") },
                                leadingIcon = { Icon(Icons.Rounded.Hearing, contentDescription = null) }
                            )
                        }
                        AssistChip(
                            onClick = { onApproveLike(rec) },
                            label = { Text(if (rec.approvalState == "LIKED") "Liked ✓" else "Like") },
                            leadingIcon = { Icon(Icons.Rounded.ThumbUp, contentDescription = null) }
                        )
                        AssistChip(
                            onClick = { onRejectDislike(rec) },
                            label = { Text("Dislike") },
                            leadingIcon = { Icon(Icons.Rounded.ThumbDown, contentDescription = null) }
                        )
                        AssistChip(
                            onClick = { onSaveForLater(rec) },
                            label = { Text(if (rec.approvalState == "SAVED_FOR_LATER") "Saved ✓" else "Save for Later") },
                            leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null) }
                        )
                        AssistChip(
                            onClick = { onGetSongHandoff(rec) },
                            label = { Text("Get Song (VidMate / Share)") },
                            leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) }
                        )
                        AssistChip(
                            onClick = { onOpenInYouTubeMusic(rec) },
                            label = { Text("YouTube Music") },
                            leadingIcon = { Icon(Icons.Rounded.OpenInNew, contentDescription = null) }
                        )
                        AssistChip(
                            onClick = { onOpenInSpotify(rec) },
                            label = { Text("Spotify") },
                            leadingIcon = { Icon(Icons.Rounded.OpenInNew, contentDescription = null) }
                        )
                        AssistChip(
                            onClick = { onOpenSource(rec) },
                            label = { Text("Open Source") }
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(95.dp)) }
    }
}

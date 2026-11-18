package com.aura.music.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.player.PlaybackUiState
import com.aura.music.ui.theme.LiquidGlassCard
import com.aura.music.ui.theme.SectionHeader

data class SyncedLyricLine(
    val timestampMs: Long,
    val text: String
)

fun parseLrcLyrics(raw: String): List<SyncedLyricLine> {
    val lineRegex = Regex("^\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})\\]\\s*(.*)$")
    return raw.lines().mapNotNull { line ->
        val m = lineRegex.find(line.trim()) ?: return@mapNotNull null
        val mins = m.groupValues[1].toLongOrNull() ?: 0L
        val secs = m.groupValues[2].toLongOrNull() ?: 0L
        val fracStr = m.groupValues[3]
        val millis = if (fracStr.length == 2) (fracStr.toLongOrNull() ?: 0L) * 10L else (fracStr.toLongOrNull() ?: 0L)
        val text = m.groupValues[4].trim()
        if (text.isEmpty()) null else SyncedLyricLine((mins * 60_000L) + (secs * 1000L) + millis, text)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    activeLyrics: String? = null,
    onFetchLyrics: (LocalTrackEntity) -> Unit = {},
    onSelectQueueItem: (List<LocalTrackEntity>, Int) -> Unit
) {
    val track = playbackState.currentTrack
    val artScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.0f else 0.94f,
        animationSpec = tween(durationMillis = 350),
        label = "artwork_breathing"
    )

    // Auto-fetch lyrics when track changes if not cached yet
    LaunchedEffect(track?.id) {
        if (track != null && track.lyrics.isNullOrBlank()) {
            onFetchLyrics(track)
        }
    }

    val rawLyrics = track?.lyrics ?: activeLyrics
    val parsedSyncedLines = remember(rawLyrics) {
        if (rawLyrics != null && rawLyrics.contains("[")) parseLrcLyrics(rawLyrics) else emptyList()
    }
    val activeLineIndex = remember(parsedSyncedLines, playbackState.currentPositionMs) {
        if (parsedSyncedLines.isEmpty()) -1
        else parsedSyncedLines.indexOfLast { it.timestampMs <= playbackState.currentPositionMs }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LiquidGlassCard(cornerRadius = 30.dp) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (playbackState.isPreviewPlaying) "DISCOVERY 30S PREVIEW" else "NOW PLAYING • MEDIA3 ENGINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .size(210.dp)
                            .scale(artScale)
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary,
                                        MaterialTheme.colorScheme.tertiary
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = "Album Artwork",
                            tint = Color.White,
                            modifier = Modifier.size(96.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = playbackState.previewTitle ?: track?.title ?: "Select a Track from Your Library",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (playbackState.isPreviewPlaying) "Authorized Preview Stream" else (track?.artist ?: "AURA"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    val duration = playbackState.durationMs.coerceAtLeast(1L)
                    Slider(
                        value = (playbackState.currentPositionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { fraction ->
                            onSeek((fraction * duration).toLong())
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = formatMillis(playbackState.currentPositionMs), style = MaterialTheme.typography.labelSmall)
                        Text(text = formatMillis(playbackState.durationMs), style = MaterialTheme.typography.labelSmall)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onToggleShuffle) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (playbackState.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                        IconButton(onClick = onPrevious) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(34.dp))
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(62.dp)
                        ) {
                            IconButton(onClick = onTogglePlay) {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        IconButton(onClick = onNext) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(34.dp))
                        }
                        IconButton(onClick = onCycleRepeat) {
                            Icon(
                                imageVector = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                contentDescription = "Repeat",
                                tint = if (playbackState.repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0.85f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                            AssistChip(
                                onClick = { onSetSpeed(spd) },
                                label = { Text("${spd}x") },
                                leadingIcon = { Icon(Icons.Rounded.Speed, contentDescription = null) }
                            )
                        }
                        listOf(15, 30, 60).forEach { mins ->
                            AssistChip(
                                onClick = { onSetSleepTimer(mins) },
                                label = { Text("Sleep ${mins}m") },
                                leadingIcon = { Icon(Icons.Rounded.Bedtime, contentDescription = null) }
                            )
                        }
                        if (playbackState.sleepTimerRemainingMinutes != null) {
                            AssistChip(
                                onClick = { onSetSleepTimer(null) },
                                label = { Text("Cancel Timer (${playbackState.sleepTimerRemainingMinutes}m)") }
                            )
                        }
                    }
                }
            }
        }

        // Synced Lyrics Panel (LRCLIB)
        if (track != null) {
            item {
                LiquidGlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (parsedSyncedLines.isNotEmpty()) "Synced Lyrics (Tap any line to seek)" else "Lyrics",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            AssistChip(
                                onClick = { onFetchLyrics(track) },
                                label = { Text("Refresh Lyrics") }
                            )
                        }
                        when {
                            parsedSyncedLines.isNotEmpty() -> {
                                parsedSyncedLines.forEachIndexed { idx, line ->
                                    val isCurrent = idx == activeLineIndex
                                    Text(
                                        text = line.text,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Normal,
                                            fontSize = if (isCurrent) 17.sp else 14.sp
                                        ),
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onSeek(line.timestampMs) }
                                            .padding(vertical = 4.dp, horizontal = 6.dp)
                                    )
                                }
                            }
                            !rawLyrics.isNullOrBlank() -> {
                                Text(
                                    text = rawLyrics,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                                )
                            }
                            else -> {
                                Text(
                                    text = "Fetching synced lyrics...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Up Next Queue
        item {
            SectionHeader(
                title = "Active Playback Queue (${playbackState.queue.size})",
                subtitle = "Gapless transition enabled via AndroidX Media3"
            )
        }

        itemsIndexed(playbackState.queue) { index, item ->
            LiquidGlassCard(onClick = { onSelectQueueItem(playbackState.queue, index) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${index + 1}. ${item.title}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (item.id == track?.id) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = if (item.id == track?.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.artist,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                    Text(
                        text = formatMillis(item.durationMs),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(95.dp)) }
    }
}

private fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}

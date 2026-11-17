package com.aura.music.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestorePage
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aura.music.data.local.entity.ListeningEventEntity
import com.aura.music.data.local.entity.OrganizationLogEntity
import com.aura.music.data.preferences.AuraUserSettings
import com.aura.music.data.preferences.PersonalMusicDnaProfile
import com.aura.music.ui.theme.LiquidGlassCard
import com.aura.music.ui.theme.SectionHeader
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: AuraUserSettings,
    listeningEvents: List<ListeningEventEntity>,
    organizationLogs: List<OrganizationLogEntity>,
    onOpenAuraStudio: () -> Unit,
    onPickSafRootFolder: () -> Unit,
    onPickVidMateFolder: () -> Unit,
    onOrganizeLibraryNow: () -> Unit,
    onSaveDnaProfile: (PersonalMusicDnaProfile) -> Unit,
    onUpdateFlags: (Boolean?, Boolean?, Boolean?, Boolean?, Boolean?, Boolean?, Boolean?) -> Unit,
    onRefreshTrendsNow: () -> Unit,
    onExportBackupJson: suspend () -> String,
    onRestoreBackupJson: suspend (String) -> Boolean
) {
    val scope = rememberCoroutineScope()
    var favArtistsText by remember(settings.dnaProfile) {
        mutableStateOf(settings.dnaProfile.favoriteArtists.joinToString(", "))
    }
    var favGenresText by remember(settings.dnaProfile) {
        mutableStateOf(settings.dnaProfile.favoriteGenres.joinToString(", "))
    }
    var dislikedText by remember(settings.dnaProfile) {
        mutableStateOf(settings.dnaProfile.dislikedArtistsOrGenres.joinToString(", "))
    }
    var backupJsonBuffer by remember { mutableStateOf("") }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    val lastSyncFormatted = remember(settings.lastTrendSyncTimestamp) {
        if (settings.lastTrendSyncTimestamp == 0L) "Never synced"
        else SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(settings.lastTrendSyncTimestamp))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Settings, Storage & Privacy",
                subtitle = "100% On-Device Personal Database • Zero Cloud Tracking",
                actionLabel = "AURA Studio",
                onAction = onOpenAuraStudio
            )
        }

        // 1. AURA Studio Quick Launch
        item {
            LiquidGlassCard(onClick = onOpenAuraStudio) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AURA Studio • Theme & Liquid Glass Engine",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Active Theme: ${settings.activeTheme.name} • 12 Presets + Live Preview",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        // 2. Physical Music Organization & SAF Folders (including VidMate Downloads)
        item {
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Physical File Organization & Storage Access Framework",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "AURA Root Folder: ${settings.safRootTreeUri ?: "Not selected yet"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "VidMate Downloads Folder: ${settings.vidMateFolderTreeUri ?: "Not selected yet"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onPickSafRootFolder, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Select AURA Folder")
                        }
                        OutlinedButton(onClick = onPickVidMateFolder, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("VidMate Folder")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-organize newly detected music", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = settings.autoPhysicalOrganize,
                            onCheckedChange = { onUpdateFlags(it, null, null, null, null, null, null) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Remove original file after byte-verification", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = settings.deleteOriginalsAfterVerify,
                            onCheckedChange = { onUpdateFlags(null, it, null, null, null, null, null) }
                        )
                    }

                    Button(onClick = onOrganizeLibraryNow, modifier = Modifier.fillMaxWidth()) {
                        Text("Organize Library into AURA/Music/<Artist>/<Album>/ Now")
                    }

                    if (organizationLogs.isNotEmpty()) {
                        Text(
                            text = "Recent Verified File Moves (${organizationLogs.size} logged):",
                            style = MaterialTheme.typography.labelMedium
                        )
                        organizationLogs.take(3).forEach { log ->
                            Text(
                                text = "• ${log.operationType}: ${log.destinationPath} (${log.verifiedChecksumOrSize / 1024} KB)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }

        // 3. Personal Music DNA Editor
        item {
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Personal Music DNA (100% On-Device Taste Profile)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Events learned on-device: ${listeningEvents.size} plays/likes/skips recorded locally.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    OutlinedTextField(
                        value = favArtistsText,
                        onValueChange = { favArtistsText = it },
                        label = { Text("Favourite Artists (comma-separated)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = favGenresText,
                        onValueChange = { favGenresText = it },
                        label = { Text("Favourite Genres (comma-separated)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dislikedText,
                        onValueChange = { dislikedText = it },
                        label = { Text("Disliked Artists or Genres (Never recommended)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveDnaProfile(
                                settings.dnaProfile.copy(
                                    favoriteArtists = favArtistsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    favoriteGenres = favGenresText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    dislikedArtistsOrGenres = dislikedText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                )
                            )
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Save Music DNA")
                    }
                }
            }
        }

        // 4. Internet & Trend Synchronization Controls
        item {
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Internet & Trend Synchronization",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Last Synced: $lastSyncFormatted",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Automatic Background Sync (WorkManager)")
                        Switch(
                            checked = settings.autoSyncTrends,
                            onCheckedChange = { onUpdateFlags(null, null, it, null, null, null, null) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Wi-Fi Only Sync")
                        Switch(
                            checked = settings.wifiOnlySync,
                            onCheckedChange = { onUpdateFlags(null, null, null, it, null, null, null) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Strict Offline Mode")
                        Switch(
                            checked = settings.offlineMode,
                            onCheckedChange = { onUpdateFlags(null, null, null, null, it, null, null) }
                        )
                    }

                    OutlinedButton(onClick = onRefreshTrendsNow, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Sync, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Refresh Trends & Recommendations Now")
                    }
                }
            }
        }

        // 5. Accessibility, Security & Local Database Backup/Restore
        item {
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Privacy, Accessibility & Local Backup",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reduced-Motion Accessibility")
                        Switch(
                            checked = settings.reducedMotion,
                            onCheckedChange = { onUpdateFlags(null, null, null, null, null, it, null) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Optional Biometric / Device Lock")
                        Switch(
                            checked = settings.appLockEnabled,
                            onCheckedChange = { onUpdateFlags(null, null, null, null, null, null, it) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    backupJsonBuffer = onExportBackupJson()
                                    backupStatus = "Exported playlists & discovery metadata to JSON below."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Backup")
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    val ok = onRestoreBackupJson(backupJsonBuffer)
                                    backupStatus = if (ok) "Backup restored successfully." else "Invalid backup JSON."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.RestorePage, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore JSON")
                        }
                    }

                    if (backupStatus != null) {
                        Text(
                            text = backupStatus!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    if (backupJsonBuffer.isNotBlank()) {
                        OutlinedTextField(
                            value = backupJsonBuffer,
                            onValueChange = { backupJsonBuffer = it },
                            label = { Text("Local Database Backup JSON") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 5
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(95.dp)) }
    }
}

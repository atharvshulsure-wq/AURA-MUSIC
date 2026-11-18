package com.aura.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aura.music.data.model.ArtworkBackgroundEffect
import com.aura.music.data.model.AuraPresetThemes
import com.aura.music.data.model.AuraThemeConfig
import com.aura.music.data.model.NavigationAppearance
import com.aura.music.data.model.UiDesignStyle
import com.aura.music.ui.theme.LiquidGlassCard
import com.aura.music.ui.theme.SectionHeader

/**
 * Dedicated AURA Studio customization suite:
 * - All 12 required luxury presets (Midnight Obsidian, Ocean Blue, Sage Serenity, Lavender Haze,
 *   Champagne Gold, Arctic Frost, Rose Quartz, Sunset Amber, Forest Emerald, Deep Ocean, Aurora Borealis, Cloud White)
 * - Dark & Light modes, custom primary/secondary/accent swatches
 * - Sliders for Gradient Intensity, Glass Transparency, Card Opacity, Ambient Lighting
 * - Artwork Background Effects & Navigation Appearance selectors
 * - Live interactive preview of Home, Player, and Playlist screens BEFORE applying
 * - Custom theme saving, renaming, duplication, and Reset to Default
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuraStudioScreen(
    activeTheme: AuraThemeConfig,
    customThemes: List<AuraThemeConfig>,
    onApplyTheme: (AuraThemeConfig) -> Unit,
    onSaveCustomTheme: (AuraThemeConfig) -> Unit,
    onDuplicateTheme: (AuraThemeConfig, String) -> Unit,
    onResetDefault: () -> Unit
) {
    var draftTheme by remember(activeTheme) { mutableStateOf(activeTheme) }
    var customNameInput by remember(activeTheme) { mutableStateOf("${activeTheme.name} Custom") }
    var previewTab by remember { mutableStateOf("Home") }

    val colorSwatches = listOf(
        0xFF8C52FFL, 0xFF00E5FFL, 0xFF448AFFL, 0xFF00B4D8L,
        0xFF74C69DL, 0xFFC77DFFL, 0xFFF4D58DL, 0xFFFF758FL,
        0xFFFF9E00L, 0xFF10B981L, 0xFF3B82F6L, 0xFF00F5D4L
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "AURA Studio • Liquid-Glass Engine",
                subtitle = "Customize presets, glass opacity, ambient lighting & preview before applying",
                actionLabel = "Reset Default",
                onAction = {
                    draftTheme = AuraPresetThemes.MIDNIGHT_OBSIDIAN
                    onResetDefault()
                }
            )
        }

        // 1. Live Interactive Preview (Home, Player, Playlist) BEFORE applying
        item {
            LiquidGlassCard(cornerRadius = 26.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Live Theme Preview: ${draftTheme.name}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Home", "Player", "Playlist").forEach { tab ->
                                FilterChip(
                                    selected = previewTab == tab,
                                    onClick = { previewTab = tab },
                                    label = { Text(tab) }
                                )
                            }
                        }
                    }

                    // Simulated Preview Canvas using draftTheme parameters
                    val pBg = Color(draftTheme.backgroundHex)
                    val pSurface = Color(draftTheme.surfaceHex)
                    val pPrimary = Color(draftTheme.primaryHex)
                    val pSecondary = Color(draftTheme.secondaryHex)
                    val pAccent = Color(draftTheme.accentHex)
                    val pText = if (draftTheme.isDark) Color.White else Color(0xFF0F172A)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        pBg,
                                        pPrimary.copy(alpha = 0.30f * draftTheme.gradientIntensity),
                                        pSecondary.copy(alpha = 0.25f * draftTheme.ambientLightingStrength)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = pPrimary.copy(alpha = draftTheme.glassTransparency.coerceIn(0.15f, 0.8f)),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .padding(14.dp)
                    ) {
                        when (previewTab) {
                            "Home" -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "AURA HOME PREVIEW • ${draftTheme.navAppearance.label}",
                                        color = pPrimary,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(pSurface.copy(alpha = draftTheme.cardOpacity.coerceIn(0.15f, 0.85f)))
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "Recently Played • Blinding Lights — The Weeknd",
                                            color = pText,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(pSurface.copy(alpha = draftTheme.cardOpacity.coerceIn(0.15f, 0.85f)))
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "Discover For Me • DNA 94% Affinity",
                                            color = pSecondary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }

                            "Player" -> {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(Brush.linearGradient(listOf(pPrimary, pSecondary, pAccent)))
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "Starboy (Lossless FLAC)",
                                            color = pText,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "The Weeknd & Daft Punk • ${draftTheme.artworkEffect.label}",
                                            color = pSecondary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = "Glass Opacity ${(draftTheme.glassTransparency * 100).toInt()}% • Card ${(draftTheme.cardOpacity * 100).toInt()}%",
                                            color = pText.copy(alpha = 0.7f),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }

                            else -> {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "PLAYLIST PREVIEW • Late Night Drive",
                                        color = pSecondary,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    listOf(
                                        "1. Midnight City — M83 (Local MP3)",
                                        "2. Veridis Quo — Daft Punk (Local FLAC)",
                                        "3. Nightcall — Kavinsky (Spotify Matched)"
                                    ).forEach { row ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(pSurface.copy(alpha = draftTheme.cardOpacity.coerceIn(0.15f, 0.85f)))
                                                .padding(8.dp)
                                        ) {
                                            Text(text = row, color = pText, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(onClick = { onApplyTheme(draftTheme) }) {
                            Text("Apply Previewed Theme Now")
                        }
                    }
                }
            }
        }

        // 1b. UI Design Style Selector (Mood-by-Mood Architecture)
        item {
            SectionHeader(
                title = "UI Design Style (8 Moods)",
                subtitle = "Switch between Glassmorphism, Neumorphism, Claymorphism, Bento Grid, Neo-Brutalism & more"
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(UiDesignStyle.entries) { style ->
                    val isSelected = draftTheme.uiStyle == style
                    LiquidGlassCard(
                        modifier = Modifier.width(185.dp),
                        onClick = { draftTheme = draftTheme.copy(uiStyle = style) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isSelected) "${style.label} ✓" else style.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = style.tagline,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            }
        }

        // 2. 12 Luxury Presets Grid
        item {
            SectionHeader(
                title = "12 Built-In Luxury Presets",
                subtitle = "Tap any preset to load into the live preview above"
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(AuraPresetThemes.ALL_PRESETS) { preset ->
                    LiquidGlassCard(
                        modifier = Modifier.width(165.dp),
                        onClick = { draftTheme = preset }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(preset.primaryHex, preset.secondaryHex, preset.accentHex).forEach { hex ->
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex))
                                    )
                                }
                            }
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (preset.isDark) "Dark Liquid Glass" else "Light Frosted Glass",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }
        }

        // 3. Saved Custom Themes
        if (customThemes.isNotEmpty()) {
            item {
                SectionHeader(title = "Your Saved Custom Themes (${customThemes.size})")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(customThemes) { custom ->
                        LiquidGlassCard(
                            modifier = Modifier.width(165.dp),
                            onClick = { draftTheme = custom }
                        ) {
                            Column {
                                Text(
                                    text = custom.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Custom Preset",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Fine-Grained Glass, Gradient & Colour Controls
        item {
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dark Mode Canvas", fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = draftTheme.isDark,
                            onCheckedChange = { isDark ->
                                draftTheme = draftTheme.copy(
                                    isDark = isDark,
                                    backgroundHex = if (isDark) 0xFF060812 else 0xFFF2F6FC,
                                    surfaceHex = if (isDark) 0xFF101528 else 0xFFFFFFFF
                                )
                            }
                        )
                    }

                    Text("Primary Accent Colour", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colorSwatches.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (draftTheme.primaryHex == hex) 2.dp else 0.dp,
                                        color = Color.White,
                                        shape = CircleShape
                                    )
                                    .clickable { draftTheme = draftTheme.copy(primaryHex = hex) }
                            )
                        }
                    }

                    Text("Secondary Glow Colour", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colorSwatches.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (draftTheme.secondaryHex == hex) 2.dp else 0.dp,
                                        color = Color.White,
                                        shape = CircleShape
                                    )
                                    .clickable { draftTheme = draftTheme.copy(secondaryHex = hex) }
                            )
                        }
                    }

                    Text("Gradient Intensity: ${(draftTheme.gradientIntensity * 100).toInt()}%")
                    Slider(
                        value = draftTheme.gradientIntensity,
                        onValueChange = { draftTheme = draftTheme.copy(gradientIntensity = it) },
                        valueRange = 0.05f..1.0f
                    )

                    Text("Glass Transparency: ${(draftTheme.glassTransparency * 100).toInt()}%")
                    Slider(
                        value = draftTheme.glassTransparency,
                        onValueChange = { draftTheme = draftTheme.copy(glassTransparency = it) },
                        valueRange = 0.08f..0.65f
                    )

                    Text("Card Opacity: ${(draftTheme.cardOpacity * 100).toInt()}%")
                    Slider(
                        value = draftTheme.cardOpacity,
                        onValueChange = { draftTheme = draftTheme.copy(cardOpacity = it) },
                        valueRange = 0.08f..0.60f
                    )

                    Text("Ambient Lighting Strength: ${(draftTheme.ambientLightingStrength * 100).toInt()}%")
                    Slider(
                        value = draftTheme.ambientLightingStrength,
                        onValueChange = { draftTheme = draftTheme.copy(ambientLightingStrength = it) },
                        valueRange = 0.0f..1.0f
                    )

                    Text("Artwork Background Effect", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArtworkBackgroundEffect.entries.forEach { effect ->
                            FilterChip(
                                selected = draftTheme.artworkEffect == effect,
                                onClick = { draftTheme = draftTheme.copy(artworkEffect = effect) },
                                label = { Text(effect.label) }
                            )
                        }
                    }

                    Text("Navigation Bar Appearance", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NavigationAppearance.entries.forEach { nav ->
                            FilterChip(
                                selected = draftTheme.navAppearance == nav,
                                onClick = { draftTheme = draftTheme.copy(navAppearance = nav) },
                                label = { Text(nav.label) }
                            )
                        }
                    }
                }
            }
        }

        // 5. Save, Rename & Duplicate Custom Theme
        item {
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Save, Rename or Duplicate Custom Theme",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    OutlinedTextField(
                        value = customNameInput,
                        onValueChange = { customNameInput = it },
                        label = { Text("Custom Theme Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveCustomTheme(
                                    draftTheme.copy(
                                        id = "custom_${customNameInput.lowercase().replace(" ", "_")}",
                                        name = customNameInput.trim().ifEmpty { "My AURA Theme" },
                                        isCustom = true
                                    )
                                )
                            }
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Custom")
                        }
                        OutlinedButton(
                            onClick = { onDuplicateTheme(draftTheme, "$customNameInput Copy") }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Duplicate")
                        }
                        OutlinedButton(onClick = onResetDefault) {
                            Icon(Icons.Rounded.Restore, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset")
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(95.dp)) }
    }
}

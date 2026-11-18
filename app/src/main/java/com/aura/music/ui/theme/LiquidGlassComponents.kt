package com.aura.music.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.model.ArtworkBackgroundEffect
import com.aura.music.data.model.AuraPresetThemes
import androidx.compose.ui.draw.shadow
import com.aura.music.data.model.AuraThemeConfig
import com.aura.music.data.model.UiDesignStyle

val LocalAuraThemeConfig = staticCompositionLocalOf { AuraPresetThemes.MIDNIGHT_OBSIDIAN }

@Composable
fun AuraLiquidGlassTheme(
    themeConfig: AuraThemeConfig,
    content: @Composable () -> Unit
) {
    val bg = Color(themeConfig.backgroundHex)
    val surface = Color(themeConfig.surfaceHex)
    val primary = Color(themeConfig.primaryHex)
    val secondary = Color(themeConfig.secondaryHex)
    val accent = Color(themeConfig.accentHex)

    val colorScheme = if (themeConfig.isDark) {
        darkColorScheme(
            primary = primary,
            secondary = secondary,
            tertiary = accent,
            background = bg,
            surface = surface,
            onBackground = Color(0xFFFFFFFF),
            onSurface = Color(0xFFF8FAFC)
        )
    } else {
        lightColorScheme(
            primary = primary,
            secondary = secondary,
            tertiary = accent,
            background = bg,
            surface = surface,
            onBackground = Color(0xFF090D16),
            onSurface = Color(0xFF0F172A)
        )
    }

    CompositionLocalProvider(LocalAuraThemeConfig provides themeConfig) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}

/**
 * Renders the deep midnight canvas with subtle purple, cyan, and blue ambient radial light blooms
 * inspired by visionOS, Apple Music, and luxury automotive infotainment displays.
 */
@Composable
fun AuraAmbientGlassBackground(
    themeConfig: AuraThemeConfig = LocalAuraThemeConfig.current,
    reducedMotion: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = Color(themeConfig.backgroundHex)
    val primaryColor = Color(themeConfig.primaryHex)
    val secondaryColor = Color(themeConfig.secondaryHex)
    val accentColor = Color(themeConfig.accentHex)

    val infiniteTransition = rememberInfiniteTransition(label = "aura_ambient")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (reducedMotion) 0f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_drift"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (themeConfig.artworkEffect != ArtworkBackgroundEffect.MINIMAL_DARK) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val intensity = (themeConfig.ambientLightingStrength * themeConfig.gradientIntensity).coerceIn(0.05f, 0.95f)
                val w = size.width
                val h = size.height

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.28f * intensity), Color.Transparent),
                        center = Offset(w * (0.18f + 0.12f * drift), h * 0.14f),
                        radius = w * 0.72f
                    ),
                    center = Offset(w * (0.18f + 0.12f * drift), h * 0.14f),
                    radius = w * 0.72f
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryColor.copy(alpha = 0.22f * intensity), Color.Transparent),
                        center = Offset(w * (0.85f - 0.10f * drift), h * 0.42f),
                        radius = w * 0.68f
                    ),
                    center = Offset(w * (0.85f - 0.10f * drift), h * 0.42f),
                    radius = w * 0.68f
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.18f * intensity), Color.Transparent),
                        center = Offset(w * 0.45f, h * (0.82f - 0.08f * drift)),
                        radius = w * 0.75f
                    ),
                    center = Offset(w * 0.45f, h * (0.82f - 0.08f * drift)),
                    radius = w * 0.75f
                )
            }
        }
        content()
    }
}

/**
 * Frosted translucent liquid-glass panel with specular top-left rim border and configurable card opacity.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val cfg = LocalAuraThemeConfig.current
    val baseSurface = Color(cfg.surfaceHex)
    val bgColor = Color(cfg.backgroundHex)
    val primary = Color(cfg.primaryHex)
    val secondary = Color(cfg.secondaryHex)
    val contrastTextBorder = if (cfg.isDark) Color.White else Color(0xFF0F172A)

    val effectiveRadius = when (cfg.uiStyle) {
        UiDesignStyle.NEO_BRUTALISM -> 6.dp
        UiDesignStyle.CLAYMORPHISM -> 28.dp
        UiDesignStyle.BENTO_GRID -> 18.dp
        UiDesignStyle.MINIMALIST_FLAT -> 14.dp
        else -> cornerRadius
    }
    val shape = RoundedCornerShape(effectiveRadius)

    val cardBrush = when (cfg.uiStyle) {
        UiDesignStyle.GLASSMORPHISM -> {
            // Higher minimum alpha (0.42f+) so text stays crisp even on tilted screens
            val alpha = cfg.cardOpacity.coerceIn(0.42f, 0.88f)
            Brush.linearGradient(
                listOf(
                    baseSurface.copy(alpha = (alpha + 0.16f).coerceAtMost(0.92f)),
                    baseSurface.copy(alpha = alpha),
                    primary.copy(alpha = 0.14f)
                )
            )
        }
        UiDesignStyle.NEUMORPHISM -> Brush.linearGradient(
            listOf(baseSurface, bgColor.copy(alpha = 0.95f))
        )
        UiDesignStyle.CLAYMORPHISM -> Brush.verticalGradient(
            listOf(
                baseSurface.copy(alpha = 0.96f),
                primary.copy(alpha = 0.22f)
            )
        )
        UiDesignStyle.BENTO_GRID -> Brush.linearGradient(
            listOf(baseSurface.copy(alpha = 0.96f), baseSurface.copy(alpha = 0.92f))
        )
        UiDesignStyle.NEO_BRUTALISM -> Brush.linearGradient(
            listOf(baseSurface, baseSurface)
        )
        UiDesignStyle.AURORA_UI -> Brush.linearGradient(
            listOf(
                baseSurface.copy(alpha = 0.88f),
                primary.copy(alpha = 0.32f),
                secondary.copy(alpha = 0.24f)
            )
        )
        UiDesignStyle.MINIMALIST_FLAT -> Brush.linearGradient(
            listOf(baseSurface, baseSurface)
        )
        UiDesignStyle.SKEUOMORPHISM -> Brush.verticalGradient(
            listOf(
                baseSurface.copy(alpha = 1.0f),
                bgColor.copy(alpha = 0.98f)
            )
        )
    }

    val borderWidth = when (cfg.uiStyle) {
        UiDesignStyle.NEO_BRUTALISM -> 2.5.dp
        UiDesignStyle.CLAYMORPHISM -> 2.dp
        UiDesignStyle.BENTO_GRID -> 1.5.dp
        UiDesignStyle.MINIMALIST_FLAT -> 0.8.dp
        else -> 1.dp
    }

    val rimBrush = when (cfg.uiStyle) {
        UiDesignStyle.NEO_BRUTALISM -> Brush.linearGradient(listOf(contrastTextBorder, contrastTextBorder))
        UiDesignStyle.CLAYMORPHISM -> Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.45f), primary.copy(alpha = 0.55f))
        )
        UiDesignStyle.NEUMORPHISM -> Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.45f))
        )
        UiDesignStyle.SKEUOMORPHISM -> Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.40f), Color.Black.copy(alpha = 0.65f))
        )
        UiDesignStyle.BENTO_GRID -> Brush.linearGradient(
            listOf(primary.copy(alpha = 0.45f), secondary.copy(alpha = 0.35f))
        )
        UiDesignStyle.MINIMALIST_FLAT -> Brush.linearGradient(
            listOf(contrastTextBorder.copy(alpha = 0.16f), contrastTextBorder.copy(alpha = 0.16f))
        )
        else -> {
            val borderAlpha = (cfg.glassTransparency + 0.18f).coerceIn(0.22f, 0.70f)
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = borderAlpha),
                    secondary.copy(alpha = borderAlpha * 0.65f),
                    Color.White.copy(alpha = borderAlpha * 0.25f)
                )
            )
        }
    }

    val elevationMod = when (cfg.uiStyle) {
        UiDesignStyle.NEUMORPHISM, UiDesignStyle.CLAYMORPHISM, UiDesignStyle.SKEUOMORPHISM ->
            Modifier.shadow(elevation = 8.dp, shape = shape, clip = false)
        UiDesignStyle.NEO_BRUTALISM ->
            Modifier.shadow(elevation = 4.dp, shape = shape, clip = false)
        else -> Modifier
    }

    Box(
        modifier = modifier
            .then(elevationMod)
            .clip(shape)
            .background(brush = cardBrush, shape = shape)
            .border(width = borderWidth, brush = rimBrush, shape = shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(16.dp),
        content = content
    )
}

/**
 * Persistent Liquid-Glass Mini-Player docked above the navigation bar.
 */
@Composable
fun PersistentLiquidMiniPlayer(
    track: LocalTrackEntity?,
    previewLabel: String?,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onExpandNowPlaying: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (track == null && previewLabel == null) return
    val cfg = LocalAuraThemeConfig.current
    val primary = Color(cfg.primaryHex)
    val secondary = Color(cfg.secondaryHex)

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        cornerRadius = 26.dp,
        onClick = onExpandNowPlaying
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(listOf(primary, secondary))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (previewLabel != null) Icons.Rounded.GraphicEq else Icons.Rounded.Album,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = previewLabel ?: track?.title ?: "AURA Audio",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (previewLabel != null) "Authorized 30s Discovery Preview" else "${track?.artist} • ${track?.formatLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = primary.copy(alpha = 0.25f),
                    modifier = Modifier.size(40.dp)
                ) {
                    IconButton(onClick = onTogglePlay) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next Track",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Audio Visualizer spectrum bar component for Now Playing and Mini-Player.
 */
@Composable
fun AuraAudioVisualizer(
    magnitudes: List<Float>,
    modifier: Modifier = Modifier
) {
    val cfg = LocalAuraThemeConfig.current
    val primary = Color(cfg.primaryHex)
    val secondary = Color(cfg.secondaryHex)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        val count = magnitudes.size.coerceAtLeast(1)
        val totalSpacing = size.width * 0.28f
        val barWidth = (size.width - totalSpacing) / count
        val gap = totalSpacing / (count + 1)

        magnitudes.forEachIndexed { index, mag ->
            val clamped = mag.coerceIn(0.10f, 1.0f)
            val barHeight = size.height * clamped
            val x = gap + index * (barWidth + gap)
            val y = (size.height - barHeight) / 2f

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(secondary, primary)
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.68f)
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onAction() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

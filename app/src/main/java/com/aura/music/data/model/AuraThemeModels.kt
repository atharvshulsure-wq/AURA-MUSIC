package com.aura.music.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class UiDesignStyle(val label: String, val tagline: String) {
    GLASSMORPHISM("Glassmorphism", "Frosted translucent glass with high-contrast text"),
    NEUMORPHISM("Neumorphism", "Soft extruded tactile surfaces"),
    CLAYMORPHISM("Claymorphism", "Puffy 3D rounded clay panels"),
    BENTO_GRID("Bento Grid UI", "Crisp modular high-contrast tiles"),
    NEO_BRUTALISM("Neo-Brutalism", "Bold outlines & hard offset shadows"),
    AURORA_UI("Aurora UI", "Vibrant multi-tone glowing gradients"),
    MINIMALIST_FLAT("Minimalist Flat", "Clean solid surfaces & sharp type"),
    SKEUOMORPHISM("Skeuomorphism", "Tactile beveled hardware feel")
}

@Serializable
enum class NavigationAppearance(val label: String) {
    FLOATING_PILL("Floating Glass Pill"),
    FULL_FROSTED_BAR("Full Frosted Dock"),
    COMPACT_MINIMAL("Minimal Icons")
}

@Serializable
enum class ArtworkBackgroundEffect(val label: String) {
    AMBIENT_MESH("Ambient Mesh Glow"),
    RADIAL_AURA("Radial Aura Bloom"),
    MINIMAL_DARK("Deep Minimal Canvas")
}

@Serializable
data class AuraThemeConfig(
    val id: String,
    val name: String,
    val isDark: Boolean = true,
    val isCustom: Boolean = false,
    val backgroundHex: Long,
    val surfaceHex: Long,
    val primaryHex: Long,
    val secondaryHex: Long,
    val accentHex: Long,
    val gradientIntensity: Float = 0.72f,    // 0.0f .. 1.0f
    val glassTransparency: Float = 0.22f,    // 0.08f .. 0.65f
    val cardOpacity: Float = 0.16f,          // 0.08f .. 0.55f
    val ambientLightingStrength: Float = 0.65f,
    val artworkEffect: ArtworkBackgroundEffect = ArtworkBackgroundEffect.AMBIENT_MESH,
    val navAppearance: NavigationAppearance = NavigationAppearance.FLOATING_PILL,
    val uiStyle: UiDesignStyle = UiDesignStyle.GLASSMORPHISM
)

object AuraPresetThemes {
    val MIDNIGHT_OBSIDIAN = AuraThemeConfig(
        id = "midnight_obsidian",
        name = "Midnight Obsidian",
        isDark = true,
        backgroundHex = 0xFF060812,
        surfaceHex = 0xFF101528,
        primaryHex = 0xFF8C52FF,
        secondaryHex = 0xFF00E5FF,
        accentHex = 0xFF448AFF,
        gradientIntensity = 0.75f,
        glassTransparency = 0.20f,
        cardOpacity = 0.15f,
        ambientLightingStrength = 0.70f
    )

    val OCEAN_BLUE = AuraThemeConfig(
        id = "ocean_blue",
        name = "Ocean Blue",
        isDark = true,
        backgroundHex = 0xFF04101E,
        surfaceHex = 0xFF0B2239,
        primaryHex = 0xFF00B4D8,
        secondaryHex = 0xFF48CAE4,
        accentHex = 0xFF90E0EF
    )

    val SAGE_SERENITY = AuraThemeConfig(
        id = "sage_serenity",
        name = "Sage Serenity",
        isDark = true,
        backgroundHex = 0xFF091410,
        surfaceHex = 0xFF13261F,
        primaryHex = 0xFF74C69D,
        secondaryHex = 0xFF52B788,
        accentHex = 0xFFB7E4C7
    )

    val LAVENDER_HAZE = AuraThemeConfig(
        id = "lavender_haze",
        name = "Lavender Haze",
        isDark = true,
        backgroundHex = 0xFF0F0A1C,
        surfaceHex = 0xFF1D1433,
        primaryHex = 0xFFC77DFF,
        secondaryHex = 0xFF9D4EDD,
        accentHex = 0xFFE0AAFF
    )

    val CHAMPAGNE_GOLD = AuraThemeConfig(
        id = "champagne_gold",
        name = "Champagne Gold",
        isDark = true,
        backgroundHex = 0xFF110E08,
        surfaceHex = 0xFF211B11,
        primaryHex = 0xFFF4D58D,
        secondaryHex = 0xFFD4AF37,
        accentHex = 0xFFFFE6A7
    )

    val ARCTIC_FROST = AuraThemeConfig(
        id = "arctic_frost",
        name = "Arctic Frost",
        isDark = false,
        backgroundHex = 0xFFEAF4F8,
        surfaceHex = 0xFFFFFFFF,
        primaryHex = 0xFF0077B6,
        secondaryHex = 0xFF0096C7,
        accentHex = 0xFF023E8A,
        glassTransparency = 0.45f,
        cardOpacity = 0.50f
    )

    val ROSE_QUARTZ = AuraThemeConfig(
        id = "rose_quartz",
        name = "Rose Quartz",
        isDark = true,
        backgroundHex = 0xFF170B12,
        surfaceHex = 0xFF2B1422,
        primaryHex = 0xFFFF758F,
        secondaryHex = 0xFFFF4D6D,
        accentHex = 0xFFFFB3C1
    )

    val SUNSET_AMBER = AuraThemeConfig(
        id = "sunset_amber",
        name = "Sunset Amber",
        isDark = true,
        backgroundHex = 0xFF160B06,
        surfaceHex = 0xFF2B160C,
        primaryHex = 0xFFFF9E00,
        secondaryHex = 0xFFFF6D00,
        accentHex = 0xFFFFB703
    )

    val FOREST_EMERALD = AuraThemeConfig(
        id = "forest_emerald",
        name = "Forest Emerald",
        isDark = true,
        backgroundHex = 0xFF05120C,
        surfaceHex = 0xFF0B261A,
        primaryHex = 0xFF10B981,
        secondaryHex = 0xFF059669,
        accentHex = 0xFF34D399
    )

    val DEEP_OCEAN = AuraThemeConfig(
        id = "deep_ocean",
        name = "Deep Ocean",
        isDark = true,
        backgroundHex = 0xFF020814,
        surfaceHex = 0xFF071630,
        primaryHex = 0xFF3B82F6,
        secondaryHex = 0xFF06B6D4,
        accentHex = 0xFF60A5FA
    )

    val AURORA_BOREALIS = AuraThemeConfig(
        id = "aurora_borealis",
        name = "Aurora Borealis",
        isDark = true,
        backgroundHex = 0xFF050D14,
        surfaceHex = 0xFF0D1F2D,
        primaryHex = 0xFF00F5D4,
        secondaryHex = 0xFF9B5DE5,
        accentHex = 0xFF00BBF9
    )

    val CLOUD_WHITE = AuraThemeConfig(
        id = "cloud_white",
        name = "Cloud White",
        isDark = false,
        backgroundHex = 0xFFF5F7FB,
        surfaceHex = 0xFFFFFFFF,
        primaryHex = 0xFF5E60CE,
        secondaryHex = 0xFF4EA8DE,
        accentHex = 0xFF6930C3,
        glassTransparency = 0.50f,
        cardOpacity = 0.55f
    )

    val ALL_PRESETS: List<AuraThemeConfig> = listOf(
        MIDNIGHT_OBSIDIAN,
        OCEAN_BLUE,
        SAGE_SERENITY,
        LAVENDER_HAZE,
        CHAMPAGNE_GOLD,
        ARCTIC_FROST,
        ROSE_QUARTZ,
        SUNSET_AMBER,
        FOREST_EMERALD,
        DEEP_OCEAN,
        AURORA_BOREALIS,
        CLOUD_WHITE
    )
}

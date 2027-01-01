package com.kroma.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Fresh distinct color palette for the Home "What would you like to create?" cards
// (Replaces Picsart's magenta/purple/cyan stack with Coral -> Tangerine -> Amber -> Mint -> Sky -> Periwinkle)
object KromaColors {
    val CardPhoto = Color(0xFFFF7A59)       // Coral Blaze
    val CardVideo = Color(0xFFFFA057)       // Warm Tangerine
    val CardCollage = Color(0xFFFFCC5C)     // Golden Amber
    val CardBackgrounds = Color(0xFF9BE587) // Fresh Mint-Lime
    val CardEffects = Color(0xFF6DD5FA)     // Crisp Sky Aqua
    val CardRetouch = Color(0xFF92A8FF)     // Soft Periwinkle

    val Ink = Color(0xFF111827)
    val BgLight = Color(0xFFFFFFFF)
    val SurfaceSoft = Color(0xFFF4F6FA)
    val EditorBg = Color(0xFF0E1117)
    val EditorBar = Color(0xFF161B24)
    val EditorCard = Color(0xFF1E2532)
    val EditorBorder = Color(0xFF2B3446)
    val Accent = Color(0xFFFF6A45)
    val AccentAlt = Color(0xFF14C9A9)
    val Muted = Color(0xFF8F9AA9)
}

private val LightPalette = lightColorScheme(
    primary = KromaColors.Accent,
    secondary = KromaColors.AccentAlt,
    background = KromaColors.BgLight,
    surface = KromaColors.SurfaceSoft,
    onPrimary = Color.White,
    onBackground = KromaColors.Ink,
    onSurface = KromaColors.Ink,
)

@Composable
fun KromaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightPalette,
        content = content
    )
}

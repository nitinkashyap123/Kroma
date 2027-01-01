package com.kroma.studio.model

import androidx.compose.ui.graphics.Color

enum class AppScreen {
    HOME,
    PHOTO_EDITOR,
    VIDEO_EDITOR,
    COLLAGE_MAKER
}

enum class EditorTab(val label: String) {
    TOOLS("Tools"),
    ADJUST("Adjust"),
    FILTERS("FX"),
    REMOVE_BG("Cutout"),
    RETOUCH("Retouch"),
    BACKGROUND("BG"),
    FRAMES("Frames"),
    TEXT("Text"),
    STICKERS("Stickers"),
    DRAW("Draw"),
    LAYERS("Layers")
}

enum class FrameStyle(val label: String) {
    NONE("None"),
    WHITE("White"),
    BLACK("Dark"),
    POLAROID("Polaroid"),
    ROUNDED("Rounded"),
    GRADIENT("Coral"),
    CIRCLE_MASK("Circle"),
    HEART_MASK("Heart"),
    STAR_MASK("Star"),
    DIAMOND_MASK("Diamond")
}

data class PhotoAdjustments(
    val brightness: Float = 0f,     // -100..100
    val contrast: Float = 0f,       // -100..100
    val saturation: Float = 0f,     // -100..100
    val exposure: Float = 0f,       // -100..100
    val highlights: Float = 0f,     // -100..100
    val shadows: Float = 0f,        // -100..100
    val hue: Float = 0f,            // -180..180
    val warmth: Float = 0f,         // -100..100
    val tint: Float = 0f,           // -100..100
    val vibrance: Float = 0f,       // -100..100
    val sharpen: Float = 0f,        // 0..100
    val blur: Float = 0f,           // 0..20
    val fade: Float = 0f,           // 0..100
    val vignette: Float = 0f,       // 0..100
    val grain: Float = 0f,          // 0..100
    val filterId: String = "none",
    val filterIntensity: Float = 100f
)

data class FilterPreset(
    val id: String,
    val name: String,
    val adjustments: PhotoAdjustments
)

val BUILT_IN_FILTERS = listOf(
    FilterPreset("none", "Original", PhotoAdjustments()),
    FilterPreset("vivid", "Vivid", PhotoAdjustments(contrast = 16f, saturation = 34f, vibrance = 24f)),
    FilterPreset("sunset", "Sunset", PhotoAdjustments(warmth = 38f, tint = 12f, saturation = 22f, brightness = 6f)),
    FilterPreset("teal", "Cine Teal", PhotoAdjustments(contrast = 22f, warmth = 18f, shadows = -14f, tint = -10f, saturation = 16f)),
    FilterPreset("noir", "Noir", PhotoAdjustments(saturation = -100f, contrast = 42f, brightness = -5f, grain = 16f)),
    FilterPreset("silver", "Silver", PhotoAdjustments(saturation = -100f, contrast = 12f, fade = 22f, brightness = 6f)),
    FilterPreset("vintage", "Vintage", PhotoAdjustments(warmth = 24f, fade = 28f, saturation = -16f, vignette = 28f, grain = 14f)),
    FilterPreset("polaroid", "Polaroid", PhotoAdjustments(brightness = 10f, fade = 18f, warmth = 15f, shadows = 16f)),
    FilterPreset("matte", "Matte", PhotoAdjustments(fade = 36f, contrast = -10f, saturation = -18f, shadows = 18f)),
    FilterPreset("cyber", "Neon", PhotoAdjustments(contrast = 28f, saturation = 52f, tint = 34f, warmth = -26f)),
    FilterPreset("glow", "Soft Glow", PhotoAdjustments(brightness = 12f, highlights = 22f, shadows = 18f, fade = 14f)),
    FilterPreset("emerald", "Emerald", PhotoAdjustments(warmth = -22f, tint = -20f, contrast = 14f, vignette = 20f)),
    FilterPreset("hdr", "HDR Pro", PhotoAdjustments(contrast = 30f, shadows = 26f, highlights = -18f, sharpen = 40f, vibrance = 22f)),
    FilterPreset("pastel", "Pastel", PhotoAdjustments(brightness = 14f, fade = 26f, contrast = -14f, tint = 14f)),
    FilterPreset("sepia", "Sepia", PhotoAdjustments(saturation = -72f, warmth = 56f, contrast = 10f, vignette = 32f)),
    FilterPreset("midnight", "Midnight", PhotoAdjustments(exposure = -18f, warmth = -36f, contrast = 24f, vignette = 45f))
)

enum class BgMode {
    NONE,
    TRANSPARENT,
    COLOR,
    GRADIENT,
    BLUR,
    IMAGE
}

data class OverlayItem(
    val id: String,
    val isText: Boolean,
    val name: String,
    val text: String = "Kroma",
    val fontId: String = "montserrat",
    val stickerKind: String = "star",
    val color: Int = android.graphics.Color.WHITE,
    val color2: Int = 0xFFFF7A59.toInt(),
    val useGradient: Boolean = false,
    val bgColor: Int = android.graphics.Color.TRANSPARENT,
    val bgRadius: Float = 24f,
    val strokeColor: Int = android.graphics.Color.BLACK,
    val strokeWidth: Float = 0f,
    val shadowBlur: Float = 10f,
    val bold: Boolean = true,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val uppercase: Boolean = false,
    val align: Int = 1, // 0=left, 1=center, 2=right
    val letterSpacing: Float = 0f,
    val lineHeight: Float = 1.15f,
    val curve: Float = 0f, // -100..100
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.5f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val visible: Boolean = true
)

data class DrawStroke(
    val points: List<Pair<Float, Float>>, // normalized 0..1 coordinates
    val color: Int,
    val widthPxNorm: Float, // relative to min(w, h)
    val alpha: Float,
    val isNeon: Boolean = false,
    val isEraser: Boolean = false
)

data class SavedProject(
    val id: String,
    val title: String,
    val filePath: String,
    val timestamp: Long
)

val PRESET_BG_COLORS = listOf(
    Color(0xFFFFFFFF),
    Color(0xFF111827),
    Color(0xFFFF7A59),
    Color(0xFFFFA057),
    Color(0xFFFFCC5C),
    Color(0xFF9BE587),
    Color(0xFF6DD5FA),
    Color(0xFF92A8FF),
    Color(0xFFF472B6),
    Color(0xFF14B8A6),
    Color(0xFFE5E7EB),
    Color(0xFF1E1B4B),
    Color(0xFFEF4444),
    Color(0xFFF59E0B),
    Color(0xFF10B981),
    Color(0xFF3B82F6),
    Color(0xFF8B5CF6),
    Color(0xFFEC4899)
)

val PRESET_GRADIENTS = listOf(
    Pair(0xFFFF7A59.toInt(), 0xFFFFCC5C.toInt()),
    Pair(0xFF6DD5FA.toInt(), 0xFF92A8FF.toInt()),
    Pair(0xFF9BE587.toInt(), 0xFF14B8A6.toInt()),
    Pair(0xFF111827.toInt(), 0xFF312E81.toInt()),
    Pair(0xFFF472B6.toInt(), 0xFFFF7A59.toInt()),
    Pair(0xFF0F2027.toInt(), 0xFF2C5364.toInt()),
    Pair(0xFFFEE140.toInt(), 0xFFFA709A.toInt()),
    Pair(0xFF30CFD0.toInt(), 0xFF330867.toInt())
)

val STICKER_KINDS = listOf(
    "star" to "Star",
    "heart" to "Heart",
    "sparkle" to "Sparkle",
    "circle" to "Circle",
    "badge" to "Badge",
    "arrow" to "Arrow",
    "crown" to "Crown",
    "diamond" to "Diamond",
    "flame" to "Fire",
    "bubble" to "Bubble",
    "rounded" to "Frame",
    "ribbon" to "LOCAL"
)

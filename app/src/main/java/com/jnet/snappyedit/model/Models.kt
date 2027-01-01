package com.jnet.snappyedit.model

import org.json.JSONObject

data class FilterSettings(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val hue: Float = 0f,
    val warmth: Float = 0f,
    val vignette: Float = 0f,
    val exposure: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val vibrance: Float = 0f,
    val tint: Float = 0f,
    val sharpness: Float = 0f,
    val structure: Float = 0f,
    val blur: Float = 0f,
    val grain: Float = 0f,
    val beautify: Float = 0f,
    val cartoon: Float = 0f,
    val preset: String = PRESET_ORIGINAL
) {
    val isIdentity: Boolean
        get() = !hasPixelAdjustments && vignette == 0f

    /** True when any adjustment that requires pixel processing is active (vignette excluded). */
    val hasPixelAdjustments: Boolean
        get() = brightness != 0f || contrast != 0f || saturation != 0f || hue != 0f ||
            warmth != 0f || exposure != 0f || highlights != 0f || shadows != 0f ||
            vibrance != 0f || tint != 0f || sharpness != 0f || structure != 0f ||
            blur != 0f || grain != 0f || beautify != 0f || cartoon != 0f

    /** True for adjustments supported by the real-time video colour matrix. */
    val hasVideoMatrixAdjustments: Boolean
        get() = brightness != 0f || contrast != 0f || saturation != 0f || hue != 0f ||
            warmth != 0f || exposure != 0f || vibrance != 0f || tint != 0f

    fun toJson(): JSONObject = JSONObject().apply {
        put("brightness", brightness.toDouble())
        put("contrast", contrast.toDouble())
        put("saturation", saturation.toDouble())
        put("hue", hue.toDouble())
        put("warmth", warmth.toDouble())
        put("vignette", vignette.toDouble())
        put("exposure", exposure.toDouble())
        put("highlights", highlights.toDouble())
        put("shadows", shadows.toDouble())
        put("vibrance", vibrance.toDouble())
        put("tint", tint.toDouble())
        put("sharpness", sharpness.toDouble())
        put("structure", structure.toDouble())
        put("blur", blur.toDouble())
        put("grain", grain.toDouble())
        put("beautify", beautify.toDouble())
        put("cartoon", cartoon.toDouble())
        put("preset", preset)
    }

    companion object {
        const val PRESET_ORIGINAL = "Original"
        const val PRESET_VIVID = "Vivid"
        const val PRESET_POP = "Pop"
        const val PRESET_BW = "B&W"
        const val PRESET_NOIR = "Noir"
        const val PRESET_WARM = "Warm"
        const val PRESET_COOL = "Cool"
        const val PRESET_FADED = "Faded"
        const val PRESET_DRAMATIC = "Dramatic"
        const val PRESET_VINTAGE = "Vintage"
        const val PRESET_SEPIA = "Sepia"
        const val PRESET_RETRO = "Retro"
        const val PRESET_GLOW = "Glow"
        const val PRESET_HDR = "HDR"
        const val PRESET_FILM = "Film"
        const val PRESET_MONO = "Mono"
        const val PRESET_BEAUTIFY = "Beautify"
        const val PRESET_CARTOON = "Cartoon"

        val presetNames = listOf(
            PRESET_ORIGINAL, PRESET_VIVID, PRESET_POP, PRESET_BW, PRESET_NOIR, PRESET_WARM,
            PRESET_COOL, PRESET_FADED, PRESET_DRAMATIC, PRESET_VINTAGE, PRESET_SEPIA, PRESET_RETRO,
            PRESET_GLOW, PRESET_HDR, PRESET_FILM, PRESET_MONO, PRESET_BEAUTIFY, PRESET_CARTOON
        )

        fun preset(name: String): FilterSettings = when (name) {
            PRESET_VIVID -> FilterSettings(
                saturation = 0.35f, contrast = 0.18f, vibrance = 0.4f, preset = name
            )
            PRESET_POP -> FilterSettings(
                saturation = 0.25f, contrast = 0.24f, brightness = 0.03f, vibrance = 0.35f,
                shadows = 0.12f, preset = name
            )
            PRESET_BW -> FilterSettings(
                saturation = -1f, contrast = 0.12f, structure = 0.2f, preset = name
            )
            PRESET_NOIR -> FilterSettings(
                saturation = -1f, contrast = 0.35f, shadows = -0.2f, highlights = 0.1f,
                grain = 0.25f, vignette = 0.45f, preset = name
            )
            PRESET_WARM -> FilterSettings(
                warmth = 0.55f, tint = 0.05f, brightness = 0.04f, preset = name
            )
            PRESET_COOL -> FilterSettings(
                warmth = -0.55f, tint = -0.05f, brightness = 0.02f, preset = name
            )
            PRESET_FADED -> FilterSettings(
                contrast = -0.28f, brightness = 0.08f, saturation = -0.35f, shadows = 0.35f,
                highlights = -0.15f, preset = name
            )
            PRESET_DRAMATIC -> FilterSettings(
                contrast = 0.32f, saturation = 0.2f, structure = 0.5f, vignette = 0.55f,
                shadows = -0.15f, preset = name
            )
            PRESET_VINTAGE -> FilterSettings(
                saturation = -0.35f, warmth = 0.35f, contrast = -0.1f, grain = 0.25f,
                vignette = 0.4f, tint = 0.15f, shadows = 0.2f, preset = name
            )
            PRESET_SEPIA -> FilterSettings(
                saturation = -0.55f, warmth = 0.65f, tint = 0.2f, contrast = 0.08f,
                vignette = 0.3f, grain = 0.12f, preset = name
            )
            PRESET_RETRO -> FilterSettings(
                saturation = -0.15f, warmth = 0.3f, contrast = 0.15f, grain = 0.35f,
                highlights = -0.2f, shadows = 0.15f, vignette = 0.35f, preset = name
            )
            PRESET_GLOW -> FilterSettings(
                brightness = 0.1f, exposure = 0.08f, contrast = -0.12f, shadows = 0.35f,
                saturation = 0.1f, blur = 0.08f, preset = name
            )
            PRESET_HDR -> FilterSettings(
                contrast = 0.15f, structure = 0.5f, shadows = 0.4f, highlights = -0.25f,
                saturation = 0.12f, vibrance = 0.25f, sharpness = 0.25f, preset = name
            )
            PRESET_FILM -> FilterSettings(
                contrast = 0.12f, grain = 0.4f, saturation = -0.1f, shadows = 0.2f,
                warmth = 0.15f, vignette = 0.25f, highlights = -0.1f, preset = name
            )
            PRESET_MONO -> FilterSettings(
                saturation = -1f, contrast = 0.2f, grain = 0.15f, structure = 0.15f, preset = name
            )
            PRESET_BEAUTIFY -> FilterSettings(
                beautify = 0.72f, warmth = 0.08f, brightness = 0.04f, shadows = 0.18f,
                saturation = 0.06f, vignette = 0.12f, preset = name
            )
            PRESET_CARTOON -> FilterSettings(
                cartoon = 0.85f, contrast = 0.08f, saturation = 0.15f, preset = name
            )
            else -> FilterSettings(preset = PRESET_ORIGINAL)
        }

        fun fromJson(obj: JSONObject?): FilterSettings {
            if (obj == null) return FilterSettings()
            return FilterSettings(
                brightness = obj.optDouble("brightness", 0.0).toFloat().coerceIn(-1f, 1f),
                contrast = obj.optDouble("contrast", 0.0).toFloat().coerceIn(-1f, 1f),
                saturation = obj.optDouble("saturation", 0.0).toFloat().coerceIn(-1f, 1f),
                hue = obj.optDouble("hue", 0.0).toFloat().coerceIn(-180f, 180f),
                warmth = obj.optDouble("warmth", 0.0).toFloat().coerceIn(-1f, 1f),
                vignette = obj.optDouble("vignette", 0.0).toFloat().coerceIn(0f, 1f),
                exposure = obj.optDouble("exposure", 0.0).toFloat().coerceIn(-1f, 1f),
                highlights = obj.optDouble("highlights", 0.0).toFloat().coerceIn(-1f, 1f),
                shadows = obj.optDouble("shadows", 0.0).toFloat().coerceIn(-1f, 1f),
                vibrance = obj.optDouble("vibrance", 0.0).toFloat().coerceIn(-1f, 1f),
                tint = obj.optDouble("tint", 0.0).toFloat().coerceIn(-1f, 1f),
                sharpness = obj.optDouble("sharpness", 0.0).toFloat().coerceIn(0f, 1f),
                structure = obj.optDouble("structure", 0.0).toFloat().coerceIn(0f, 1f),
                blur = obj.optDouble("blur", 0.0).toFloat().coerceIn(0f, 1f),
                grain = obj.optDouble("grain", 0.0).toFloat().coerceIn(0f, 1f),
                beautify = obj.optDouble("beautify", 0.0).toFloat().coerceIn(0f, 1f),
                cartoon = obj.optDouble("cartoon", 0.0).toFloat().coerceIn(0f, 1f),
                preset = obj.optString("preset", PRESET_ORIGINAL)
            )
        }
    }
}

data class RecolorSettings(
    val targetColor: Long = 0xFFD68499,
    val replaceColor: Long = 0xFF4DD0E1,
    val tolerance: Float = 0.25f,
    val strength: Float = 0.8f,
    val enabled: Boolean = false
) {
    val isActive: Boolean get() = enabled && strength > 0.001f

    fun toJson(): JSONObject = JSONObject().apply {
        put("targetColor", targetColor)
        put("replaceColor", replaceColor)
        put("tolerance", tolerance.toDouble())
        put("strength", strength.toDouble())
        put("enabled", enabled)
    }

    companion object {
        fun fromJson(obj: JSONObject?): RecolorSettings {
            if (obj == null) return RecolorSettings()
            return RecolorSettings(
                targetColor = obj.optLong("targetColor", 0xFFD68499),
                replaceColor = obj.optLong("replaceColor", 0xFF4DD0E1),
                tolerance = obj.optDouble("tolerance", 0.25).toFloat().coerceIn(0f, 1f),
                strength = obj.optDouble("strength", 0.8).toFloat().coerceIn(0f, 1f),
                enabled = obj.optBoolean("enabled", false)
            )
        }
    }
}

object OverlayKind {
    const val TEXT = "TEXT"
    const val EMOJI = "EMOJI"
    const val STICKER = "STICKER"
    const val IMAGE = "IMAGE"
}

object TextStyles {
    const val BADGE = "badge"
    const val CLASSIC = "classic"
    const val OUTLINE = "outline"
    const val NEON = "neon"
    const val HIGHLIGHT = "highlight"
    const val BLOCK = "block"

    val all = listOf(
        BADGE to "Circle Badge",
        CLASSIC to "Classic",
        OUTLINE to "Outline",
        NEON to "Neon",
        HIGHLIGHT to "Highlight",
        BLOCK to "Block"
    )
}

object Animations {
    const val NONE = "none"
    const val FADE = "fade"
    const val POP = "pop"
    const val SLIDE_LEFT = "slideLeft"
    const val SLIDE_RIGHT = "slideRight"
    const val SLIDE_UP = "slideUp"
    const val SLIDE_DOWN = "slideDown"
    const val ZOOM = "zoom"
    const val BOUNCE = "bounce"

    val all = listOf(NONE, FADE, POP, SLIDE_LEFT, SLIDE_RIGHT, SLIDE_UP, SLIDE_DOWN, ZOOM, BOUNCE)

    fun label(id: String): String = when (id) {
        FADE -> "Fade"
        POP -> "Pop"
        SLIDE_LEFT -> "Slide from left"
        SLIDE_RIGHT -> "Slide from right"
        SLIDE_UP -> "Slide up"
        SLIDE_DOWN -> "Slide down"
        ZOOM -> "Zoom"
        BOUNCE -> "Bounce"
        else -> "None"
    }
}

object Fonts {
    const val CONDENSED = "condensed"
    const val SANS = "sans"
    const val SERIF = "serif"
    const val MONO = "mono"

    val all = listOf(CONDENSED to "Condensed", SANS to "Sans", SERIF to "Serif", MONO to "Mono")
}

object StickerIds {
    const val STAR = "star"
    const val HEART = "heart"
    const val ARROW = "arrow"
    const val BUBBLE = "bubble"
    const val SPARKLE = "sparkle"
    const val BURST = "burst"
    const val RING = "ring"

    val builtins = listOf(STAR, HEART, ARROW, BUBBLE, SPARKLE, BURST, RING)

    fun label(id: String): String = when (id) {
        STAR -> "Star"
        HEART -> "Heart"
        ARROW -> "Arrow"
        BUBBLE -> "Speech bubble"
        SPARKLE -> "Sparkles"
        BURST -> "Burst badge"
        RING -> "Ring"
        else -> id
    }
}

data class OverlayItem(
    val id: String,
    val kind: String = OverlayKind.TEXT,
    val text: String = "",
    val style: String = TextStyles.BADGE,
    val font: String = Fonts.CONDENSED,
    val uppercase: Boolean = true,
    val bold: Boolean = true,
    val underline: Boolean = true,
    val shadow: Boolean = true,
    val textColor: Long = 0xFFFFFFFF,
    val accentColor: Long = 0xFFD68499,
    val ringColor: Long = 0xFF4F3A35,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val size: Float = 0.45f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val startMs: Long = 0L,
    val endMs: Long = Long.MAX_VALUE,
    val animIn: String = Animations.NONE,
    val animOut: String = Animations.NONE,
    val animDurationMs: Long = 350L,
    val builtinSticker: String = "",
    val stickerPath: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("kind", kind)
        put("text", text)
        put("style", style)
        put("font", font)
        put("uppercase", uppercase)
        put("bold", bold)
        put("underline", underline)
        put("shadow", shadow)
        put("textColor", textColor)
        put("accentColor", accentColor)
        put("ringColor", ringColor)
        put("x", x.toDouble())
        put("y", y.toDouble())
        put("size", size.toDouble())
        put("rotation", rotation.toDouble())
        put("opacity", opacity.toDouble())
        put("startMs", startMs)
        put("endMs", endMs)
        put("animIn", animIn)
        put("animOut", animOut)
        put("animDurationMs", animDurationMs)
        put("builtinSticker", builtinSticker)
        put("stickerPath", stickerPath)
    }

    companion object {
        fun fromJson(obj: JSONObject?): OverlayItem? {
            if (obj == null) return null
            return OverlayItem(
                id = obj.optString("id", "overlay"),
                kind = obj.optString("kind", OverlayKind.TEXT),
                text = obj.optString("text", ""),
                style = obj.optString("style", TextStyles.BADGE),
                font = obj.optString("font", Fonts.CONDENSED),
                uppercase = obj.optBoolean("uppercase", true),
                bold = obj.optBoolean("bold", true),
                underline = obj.optBoolean("underline", true),
                shadow = obj.optBoolean("shadow", true),
                textColor = obj.optLong("textColor", 0xFFFFFFFF),
                accentColor = obj.optLong("accentColor", 0xFFD68499),
                ringColor = obj.optLong("ringColor", 0xFF4F3A35),
                x = obj.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f),
                y = obj.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f),
                size = obj.optDouble("size", 0.45).toFloat().coerceIn(0.03f, 2f),
                rotation = obj.optDouble("rotation", 0.0).toFloat(),
                opacity = obj.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
                startMs = obj.optLong("startMs", 0L).coerceAtLeast(0L),
                endMs = obj.optLong("endMs", Long.MAX_VALUE),
                animIn = obj.optString("animIn", Animations.NONE),
                animOut = obj.optString("animOut", Animations.NONE),
                animDurationMs = obj.optLong("animDurationMs", 350L).coerceAtLeast(50L),
                builtinSticker = obj.optString("builtinSticker", ""),
                stickerPath = obj.optString("stickerPath", "")
            )
        }
    }
}

object CropRatios {
    const val FREE = "Free"
    const val SQUARE = "1:1"
    const val R4_3 = "4:3"
    const val R3_4 = "3:4"
    const val R16_9 = "16:9"
    const val R9_16 = "9:16"
    const val R3_2 = "3:2"
    const val R2_3 = "2:3"
    const val R5_4 = "5:4"
    const val R4_5 = "4:5"

    val all = listOf(
        FREE, SQUARE, R4_3, R3_4, R16_9, R9_16, R3_2, R2_3, R5_4, R4_5
    )

    fun ratio(name: String): Float? = when (name) {
        SQUARE -> 1f
        R4_3 -> 4f / 3f
        R3_4 -> 3f / 4f
        R16_9 -> 16f / 9f
        R9_16 -> 9f / 16f
        R3_2 -> 3f / 2f
        R2_3 -> 2f / 3f
        R5_4 -> 5f / 4f
        R4_5 -> 4f / 5f
        else -> null
    }
}

data class GeometrySettings(
    val rotation: Int = 0,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val straighten: Float = 0f,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val cropRatio: String = CropRatios.FREE,
    val resizeLongEdge: Int = 0
) {
    val hasCrop: Boolean
        get() = cropLeft > 0.001f || cropTop > 0.001f || cropRight < 0.999f ||
            cropBottom < 0.999f || cropRatio != CropRatios.FREE

    fun resetCrop(keepRatio: Boolean = false): GeometrySettings = copy(
        cropLeft = 0f,
        cropTop = 0f,
        cropRight = 1f,
        cropBottom = 1f,
        cropRatio = if (keepRatio) cropRatio else CropRatios.FREE
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("rotation", rotation)
        put("flipH", flipH)
        put("flipV", flipV)
        put("straighten", straighten.toDouble())
        put("cropLeft", cropLeft.toDouble())
        put("cropTop", cropTop.toDouble())
        put("cropRight", cropRight.toDouble())
        put("cropBottom", cropBottom.toDouble())
        put("cropRatio", cropRatio)
        put("resizeLongEdge", resizeLongEdge)
    }

    companion object {
        fun fromJson(obj: JSONObject?): GeometrySettings {
            if (obj == null) return GeometrySettings()
            return GeometrySettings(
                rotation = ((obj.optInt("rotation", 0) % 4) + 4) % 4,
                flipH = obj.optBoolean("flipH", false),
                flipV = obj.optBoolean("flipV", false),
                straighten = obj.optDouble("straighten", 0.0).toFloat().coerceIn(-45f, 45f),
                cropLeft = obj.optDouble("cropLeft", 0.0).toFloat().coerceIn(0f, 0.98f),
                cropTop = obj.optDouble("cropTop", 0.0).toFloat().coerceIn(0f, 0.98f),
                cropRight = obj.optDouble("cropRight", 1.0).toFloat().coerceIn(0.02f, 1f),
                cropBottom = obj.optDouble("cropBottom", 1.0).toFloat().coerceIn(0.02f, 1f),
                cropRatio = obj.optString("cropRatio", CropRatios.FREE),
                resizeLongEdge = obj.optInt("resizeLongEdge", 0).coerceIn(0, 8192)
            )
        }
    }
}

object FrameStyles {
    const val NONE = "None"
    const val SOLID = "Solid"
    const val POLAROID = "Polaroid"
    const val ROUNDED = "Rounded"
    const val DOUBLE_LINE = "Double line"
    const val THIN_LINE = "Thin line"
    const val FILM_STRIP = "Film strip"
    const val POLAROID_BLACK = "Polaroid black"
    const val DOTTED = "Dotted"
    const val STRIPES = "Stripes"
    const val NEON = "Neon"
    const val VINTAGE = "Vintage"
    const val INNER_SHADOW = "Inner shadow"
    const val DASHED = "Dashed"

    val all = listOf(
        NONE to "None",
        SOLID to "Solid",
        POLAROID to "Polaroid",
        ROUNDED to "Rounded",
        DOUBLE_LINE to "Double line",
        THIN_LINE to "Thin line",
        FILM_STRIP to "Film strip",
        POLAROID_BLACK to "Polaroid black",
        DOTTED to "Dotted",
        STRIPES to "Stripes",
        NEON to "Neon",
        VINTAGE to "Vintage",
        INNER_SHADOW to "Inner shadow",
        DASHED to "Dashed"
    )
}

object FramePlacement {
    const val INNER = "Inner"
    const val OUTER = "Outer"

    val all = listOf(
        INNER to "Inner (keep size)",
        OUTER to "Outer (grow image)"
    )
}

object WatermarkPositions {
    const val BOTTOM_RIGHT = "bottom_right"
    const val BOTTOM_LEFT = "bottom_left"
    const val BOTTOM_CENTER = "bottom_center"
    const val TOP_RIGHT = "top_right"
    const val TOP_LEFT = "top_left"
    const val CENTER = "center"

    val all = listOf(
        BOTTOM_RIGHT to "Bottom right",
        BOTTOM_LEFT to "Bottom left",
        BOTTOM_CENTER to "Bottom centre",
        TOP_RIGHT to "Top right",
        TOP_LEFT to "Top left",
        CENTER to "Centre"
    )
}

data class FrameSettings(
    val style: String = FrameStyles.NONE,
    val placement: String = FramePlacement.INNER,
    val width: Float = 0.04f,
    val color: Long = 0xFFFFFFFF,
    val accentColor: Long = 0xFF171B22,
    val opacity: Float = 1f,
    val cornerRadius: Float = 0.04f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("style", style)
        put("placement", placement)
        put("width", width.toDouble())
        put("color", color)
        put("accentColor", accentColor)
        put("opacity", opacity.toDouble())
        put("cornerRadius", cornerRadius.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?): FrameSettings {
            if (obj == null) return FrameSettings()
            return FrameSettings(
                style = obj.optString("style", FrameStyles.NONE),
                placement = obj.optString("placement", FramePlacement.INNER),
                width = obj.optDouble("width", 0.04).toFloat().coerceIn(0.002f, 0.35f),
                color = obj.optLong("color", 0xFFFFFFFF),
                accentColor = obj.optLong("accentColor", 0xFF171B22),
                opacity = obj.optDouble("opacity", 1.0).toFloat().coerceIn(0.05f, 1f),
                cornerRadius = obj.optDouble("cornerRadius", 0.04).toFloat().coerceIn(0f, 0.35f)
            )
        }
    }
}

data class WatermarkSettings(
    val enabled: Boolean = false,
    val text: String = "Snappy Edit",
    val size: Float = 0.045f,
    val color: Long = 0xFFFFFFFF,
    val opacity: Float = 0.75f,
    val position: String = WatermarkPositions.BOTTOM_RIGHT,
    val margin: Float = 0.025f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("text", text)
        put("size", size.toDouble())
        put("color", color)
        put("opacity", opacity.toDouble())
        put("position", position)
        put("margin", margin.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?): WatermarkSettings {
            if (obj == null) return WatermarkSettings()
            return WatermarkSettings(
                enabled = obj.optBoolean("enabled", false),
                text = obj.optString("text", "Snappy Edit"),
                size = obj.optDouble("size", 0.045).toFloat().coerceIn(0.01f, 0.5f),
                color = obj.optLong("color", 0xFFFFFFFF),
                opacity = obj.optDouble("opacity", 0.75).toFloat().coerceIn(0f, 1f),
                position = obj.optString("position", WatermarkPositions.BOTTOM_RIGHT),
                margin = obj.optDouble("margin", 0.025).toFloat().coerceIn(0f, 0.3f)
            )
        }
    }
}

data class HealSpot(
    val x: Float,
    val y: Float,
    val radius: Float
)

data class SlideshowSettings(
    val slideDurationMs: Long = 2000L,
    val transition: String = Transition.FADE,
    val transitionMs: Long = 400L,
    val fps: Int = 12,
    val maxSize: Int = 720,
    val fitMode: String = FitMode.FIT,
    val loop: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("slideDurationMs", slideDurationMs)
        put("transition", transition)
        put("transitionMs", transitionMs)
        put("fps", fps)
        put("maxSize", maxSize)
        put("fitMode", fitMode)
        put("loop", loop)
    }

    companion object {
        fun fromJson(obj: JSONObject?): SlideshowSettings {
            if (obj == null) return SlideshowSettings()
            return SlideshowSettings(
                slideDurationMs = obj.optLong("slideDurationMs", 2000L).coerceIn(300L, 15000L),
                transition = obj.optString("transition", Transition.FADE),
                transitionMs = obj.optLong("transitionMs", 400L).coerceIn(0L, 3000L),
                fps = obj.optInt("fps", 12).coerceIn(4, 30),
                maxSize = obj.optInt("maxSize", 720).coerceIn(240, 1920),
                fitMode = obj.optString("fitMode", FitMode.FIT),
                loop = obj.optBoolean("loop", true)
            )
        }
    }
}

object Transition {
    const val NONE = "none"
    const val FADE = "fade"
    const val CROSSFADE = "crossfade"
    const val SLIDE = "slide"
    const val ZOOM = "zoom"
    const val WIPE = "wipe"

    val all = listOf(
        NONE to "None",
        FADE to "Fade",
        CROSSFADE to "Crossfade",
        SLIDE to "Slide",
        ZOOM to "Zoom",
        WIPE to "Wipe"
    )
}

object FitMode {
    const val FIT = "fit"
    const val FILL = "fill"

    val all = listOf(FIT to "Fit (letterbox)", FILL to "Fill (crop)")
}

data class VideoSettings(
    val speed: Float = 1f,
    val mute: Boolean = false,
    val videoVolume: Float = 1f,
    val musicVolume: Float = 0.8f,
    val voiceVolume: Float = 1f,
    val videoFadeInMs: Long = 0L,
    val videoFadeOutMs: Long = 0L,
    val musicFadeInMs: Long = 300L,
    val musicFadeOutMs: Long = 500L
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("speed", speed.toDouble())
        put("mute", mute)
        put("videoVolume", videoVolume.toDouble())
        put("musicVolume", musicVolume.toDouble())
        put("voiceVolume", voiceVolume.toDouble())
        put("videoFadeInMs", videoFadeInMs)
        put("videoFadeOutMs", videoFadeOutMs)
        put("musicFadeInMs", musicFadeInMs)
        put("musicFadeOutMs", musicFadeOutMs)
    }

    companion object {
        fun fromJson(obj: JSONObject?): VideoSettings {
            if (obj == null) return VideoSettings()
            return VideoSettings(
                speed = obj.optDouble("speed", 1.0).toFloat().coerceIn(0.1f, 8f),
                mute = obj.optBoolean("mute", false),
                videoVolume = obj.optDouble("videoVolume", 1.0).toFloat().coerceIn(0f, 1f),
                musicVolume = obj.optDouble("musicVolume", 0.8).toFloat().coerceIn(0f, 1f),
                voiceVolume = obj.optDouble("voiceVolume", 1.0).toFloat().coerceIn(0f, 1f),
                videoFadeInMs = obj.optLong("videoFadeInMs", 0L).coerceIn(0L, 10_000L),
                videoFadeOutMs = obj.optLong("videoFadeOutMs", 0L).coerceIn(0L, 10_000L),
                musicFadeInMs = obj.optLong("musicFadeInMs", 300L).coerceIn(0L, 10_000L),
                musicFadeOutMs = obj.optLong("musicFadeOutMs", 500L).coerceIn(0L, 10_000L)
            )
        }
    }
}

data class VoiceOverClip(
    val id: String,
    val path: String,
    val startMs: Long,
    val durationMs: Long,
    val label: String = "Voiceover"
)

data class Profile(
    val name: String,
    val filter: FilterSettings = FilterSettings(),
    val geometry: GeometrySettings = GeometrySettings(),
    val recolor: RecolorSettings = RecolorSettings(),
    val textTemplate: OverlayItem = Defaults.textTemplate(),
    val emojiTemplate: OverlayItem = Defaults.emojiTemplate(),
    val stickerTemplate: OverlayItem = Defaults.stickerTemplate(),
    val imageTemplate: OverlayItem = Defaults.imageTemplate(),
    val slideshow: SlideshowSettings = SlideshowSettings(),
    val video: VideoSettings = VideoSettings(),
    val frame: FrameSettings = FrameSettings(),
    val watermark: WatermarkSettings = WatermarkSettings()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("filter", filter.toJson())
        put("geometry", geometry.toJson())
        put("recolor", recolor.toJson())
        put("textTemplate", textTemplate.toJson())
        put("emojiTemplate", emojiTemplate.toJson())
        put("stickerTemplate", stickerTemplate.toJson())
        put("imageTemplate", imageTemplate.toJson())
        put("slideshow", slideshow.toJson())
        put("video", video.toJson())
        put("frame", frame.toJson())
        put("watermark", watermark.toJson())
    }

    companion object {
        fun fromJson(obj: JSONObject): Profile = Profile(
            name = obj.optString("name", "Profile"),
            filter = FilterSettings.fromJson(obj.optJSONObject("filter")),
            geometry = GeometrySettings.fromJson(obj.optJSONObject("geometry")),
            recolor = RecolorSettings.fromJson(obj.optJSONObject("recolor")),
            textTemplate = OverlayItem.fromJson(obj.optJSONObject("textTemplate"))
                ?: Defaults.textTemplate(),
            emojiTemplate = OverlayItem.fromJson(obj.optJSONObject("emojiTemplate"))
                ?: Defaults.emojiTemplate(),
            stickerTemplate = OverlayItem.fromJson(obj.optJSONObject("stickerTemplate"))
                ?: Defaults.stickerTemplate(),
            imageTemplate = OverlayItem.fromJson(obj.optJSONObject("imageTemplate"))
                ?: Defaults.imageTemplate(),
            slideshow = SlideshowSettings.fromJson(obj.optJSONObject("slideshow")),
            video = VideoSettings.fromJson(obj.optJSONObject("video")),
            frame = FrameSettings.fromJson(obj.optJSONObject("frame")),
            watermark = WatermarkSettings.fromJson(obj.optJSONObject("watermark"))
        )
    }
}

object Defaults {
    fun textTemplate(): OverlayItem = OverlayItem(
        id = "template-text",
        kind = OverlayKind.TEXT,
        text = "Text Here!",
        style = TextStyles.BADGE,
        font = Fonts.CONDENSED,
        uppercase = true,
        bold = true,
        underline = true,
        shadow = false,
        textColor = 0xFFFFFFFF,
        accentColor = 0xFFD68499,
        ringColor = 0xFF4F3A35,
        x = 0.70f,
        y = 0.55f,
        size = 0.62f,
        rotation = 0f,
        opacity = 0.92f,
        startMs = 0L,
        endMs = Long.MAX_VALUE
    )

    fun emojiTemplate(): OverlayItem = OverlayItem(
        id = "template-emoji",
        kind = OverlayKind.EMOJI,
        text = "\uD83D\uDE0D",
        textColor = 0xFFFFFFFF,
        accentColor = 0xFFFFD54F,
        ringColor = 0xFF4F3A35,
        x = 0.5f,
        y = 0.5f,
        size = 0.22f,
        rotation = 0f,
        opacity = 1f,
        startMs = 0L,
        endMs = Long.MAX_VALUE
    )

    fun stickerTemplate(): OverlayItem = OverlayItem(
        id = "template-sticker",
        kind = OverlayKind.STICKER,
        text = "",
        textColor = 0xFFFFFFFF,
        accentColor = 0xFFFFD54F,
        ringColor = 0xFF4F3A35,
        x = 0.5f,
        y = 0.5f,
        size = 0.3f,
        rotation = 0f,
        opacity = 1f,
        startMs = 0L,
        endMs = Long.MAX_VALUE,
        builtinSticker = StickerIds.STAR
    )

    fun imageTemplate(): OverlayItem = OverlayItem(
        id = "template-image",
        kind = OverlayKind.IMAGE,
        text = "",
        textColor = 0xFFFFFFFF,
        accentColor = 0xFFFFFFFF,
        ringColor = 0xFF000000,
        x = 0.5f,
        y = 0.5f,
        size = 0.5f,
        rotation = 0f,
        opacity = 1f,
        startMs = 0L,
        endMs = Long.MAX_VALUE
    )
}

object ColorUtils {
    fun withAlpha(color: Long, alpha: Float): Int {
        val a = ((color ushr 24) and 0xFF) * alpha.coerceIn(0f, 1f)
        val ai = a.toInt().coerceIn(0, 255)
        return (ai shl 24) or (color and 0xFFFFFF).toInt()
    }

    fun hex(color: Long): String = String.format("#%08X", color and 0xFFFFFFFFL)

    fun parseHex(input: String): Long? {
        val cleaned = input.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        return try {
            when (cleaned.length) {
                6 -> 0xFF000000L or cleaned.toLong(16)
                8 -> cleaned.toLong(16)
                3 -> {
                    val r = cleaned[0].toString().repeat(2)
                    val g = cleaned[1].toString().repeat(2)
                    val b = cleaned[2].toString().repeat(2)
                    ("FF$r$g$b").toLong(16)
                }
                else -> null
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun hsvToArgb(hue: Float, saturation: Float, value: Float, alpha: Float = 1f): Long {
        val h = ((hue % 360f) + 360f) % 360f
        val c = value * saturation
        val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
        val m = value - c
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((r1 + m) * 255f).toInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).toInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).toInt().coerceIn(0, 255)
        val a = (alpha.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        return (a.toLong() shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    fun argbToHsv(color: Long): FloatArray {
        val a = ((color ushr 24) and 0xFF) / 255f
        val r = ((color ushr 16) and 0xFF) / 255f
        val g = ((color ushr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        var h = 0f
        if (delta > 0.00001f) {
            h = when (max) {
                r -> 60f * (((g - b) / delta) % 6f)
                g -> 60f * (((b - r) / delta) + 2f)
                else -> 60f * (((r - g) / delta) + 4f)
            }
            if (h < 0f) h += 360f
        }
        val s = if (max <= 0f) 0f else delta / max
        return floatArrayOf(h, s, max, a)
    }
}

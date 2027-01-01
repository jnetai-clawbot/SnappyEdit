package com.jnet.snappyedit.model

import org.json.JSONObject

data class FilterSettings(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val hue: Float = 0f,
    val warmth: Float = 0f,
    val vignette: Float = 0f,
    val preset: String = PRESET_ORIGINAL
) {
    val isIdentity: Boolean
        get() = brightness == 0f && contrast == 0f && saturation == 0f && hue == 0f &&
            warmth == 0f && vignette == 0f

    fun toJson(): JSONObject = JSONObject().apply {
        put("brightness", brightness.toDouble())
        put("contrast", contrast.toDouble())
        put("saturation", saturation.toDouble())
        put("hue", hue.toDouble())
        put("warmth", warmth.toDouble())
        put("vignette", vignette.toDouble())
        put("preset", preset)
    }

    companion object {
        const val PRESET_ORIGINAL = "Original"
        const val PRESET_VIVID = "Vivid"
        const val PRESET_BW = "B&W"
        const val PRESET_WARM = "Warm"
        const val PRESET_COOL = "Cool"
        const val PRESET_FADED = "Faded"
        const val PRESET_DRAMATIC = "Dramatic"
        const val PRESET_VINTAGE = "Vintage"

        val presetNames = listOf(
            PRESET_ORIGINAL, PRESET_VIVID, PRESET_BW, PRESET_WARM, PRESET_COOL,
            PRESET_FADED, PRESET_DRAMATIC, PRESET_VINTAGE
        )

        fun preset(name: String): FilterSettings = when (name) {
            PRESET_VIVID -> FilterSettings(saturation = 0.45f, contrast = 0.18f, preset = name)
            PRESET_BW -> FilterSettings(saturation = -1f, contrast = 0.12f, preset = name)
            PRESET_WARM -> FilterSettings(warmth = 0.55f, brightness = 0.04f, preset = name)
            PRESET_COOL -> FilterSettings(warmth = -0.55f, brightness = 0.02f, preset = name)
            PRESET_FADED -> FilterSettings(
                contrast = -0.28f, brightness = 0.08f, saturation = -0.35f, preset = name
            )
            PRESET_DRAMATIC -> FilterSettings(
                contrast = 0.32f, saturation = 0.2f, vignette = 0.55f, preset = name
            )
            PRESET_VINTAGE -> FilterSettings(
                saturation = -0.35f, warmth = 0.35f, contrast = -0.1f, vignette = 0.4f,
                preset = name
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
    val mute: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("speed", speed.toDouble())
        put("mute", mute)
    }

    companion object {
        fun fromJson(obj: JSONObject?): VideoSettings {
            if (obj == null) return VideoSettings()
            return VideoSettings(
                speed = obj.optDouble("speed", 1.0).toFloat().coerceIn(0.1f, 8f),
                mute = obj.optBoolean("mute", false)
            )
        }
    }
}

data class Profile(
    val name: String,
    val filter: FilterSettings = FilterSettings(),
    val recolor: RecolorSettings = RecolorSettings(),
    val textTemplate: OverlayItem = Defaults.textTemplate(),
    val emojiTemplate: OverlayItem = Defaults.emojiTemplate(),
    val stickerTemplate: OverlayItem = Defaults.stickerTemplate(),
    val slideshow: SlideshowSettings = SlideshowSettings(),
    val video: VideoSettings = VideoSettings()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("filter", filter.toJson())
        put("recolor", recolor.toJson())
        put("textTemplate", textTemplate.toJson())
        put("emojiTemplate", emojiTemplate.toJson())
        put("stickerTemplate", stickerTemplate.toJson())
        put("slideshow", slideshow.toJson())
        put("video", video.toJson())
    }

    companion object {
        fun fromJson(obj: JSONObject): Profile = Profile(
            name = obj.optString("name", "Profile"),
            filter = FilterSettings.fromJson(obj.optJSONObject("filter")),
            recolor = RecolorSettings.fromJson(obj.optJSONObject("recolor")),
            textTemplate = OverlayItem.fromJson(obj.optJSONObject("textTemplate"))
                ?: Defaults.textTemplate(),
            emojiTemplate = OverlayItem.fromJson(obj.optJSONObject("emojiTemplate"))
                ?: Defaults.emojiTemplate(),
            stickerTemplate = OverlayItem.fromJson(obj.optJSONObject("stickerTemplate"))
                ?: Defaults.stickerTemplate(),
            slideshow = SlideshowSettings.fromJson(obj.optJSONObject("slideshow")),
            video = VideoSettings.fromJson(obj.optJSONObject("video"))
        )
    }
}

object Defaults {
    fun textTemplate(): OverlayItem = OverlayItem(
        id = "template-text",
        kind = OverlayKind.TEXT,
        text = "TELEGRAM\nJAZZI999",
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

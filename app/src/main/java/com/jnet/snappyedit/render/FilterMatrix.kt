package com.jnet.snappyedit.render

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.RecolorSettings
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Builds one shared affine RGB colour matrix for video (Media3 RgbMatrix) and fast colour-matrix
 * previews. Photo filters with advanced tone/detail controls are processed per-pixel in
 * [ImageEffects.processImage].
 */
object FilterMatrix {

    private fun identity(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        0f, 0f, 0f, 1f
    )

    private fun multiply(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(16)
        for (r in 0..3) {
            for (c in 0..3) {
                var sum = 0f
                for (k in 0..3) sum += a[r * 4 + k] * b[k * 4 + c]
                out[r * 4 + c] = sum
            }
        }
        return out
    }

    private fun brightnessMatrix(value: Float): FloatArray {
        val m = identity()
        val offset = value.coerceIn(-1f, 1f) * 0.35f
        m[3] = offset
        m[7] = offset
        m[11] = offset
        return m
    }

    private fun contrastMatrix(value: Float): FloatArray {
        val c = value.coerceIn(-0.95f, 0.95f)
        val factor = (1f + c) / (1.0001f - c)
        val offset = (1f - factor) * 0.5f
        val m = identity()
        m[0] = factor
        m[5] = factor
        m[10] = factor
        m[3] = offset
        m[7] = offset
        m[11] = offset
        return m
    }

    private fun saturationMatrix(value: Float): FloatArray {
        val s = (1f + value.coerceIn(-1f, 1f)).coerceAtLeast(0f)
        val lr = 0.2126f
        val lg = 0.7152f
        val lb = 0.0722f
        val inv = 1f - s
        return floatArrayOf(
            lr * inv + s, lg * inv, lb * inv, 0f,
            lr * inv, lg * inv + s, lb * inv, 0f,
            lr * inv, lg * inv, lb * inv + s, 0f,
            0f, 0f, 0f, 1f
        )
    }

    private fun warmthMatrix(value: Float): FloatArray {
        val w = value.coerceIn(-1f, 1f)
        val m = identity()
        m[0] = 1f + w * 0.30f
        m[5] = 1f + w * 0.05f
        m[10] = 1f - w * 0.30f
        return m
    }

    private fun tintMatrix(value: Float): FloatArray {
        val t = value.coerceIn(-1f, 1f)
        val m = identity()
        m[0] = 1f + t * 0.12f
        m[5] = 1f - t * 0.12f
        m[10] = 1f + t * 0.12f
        return m
    }

    private fun hueMatrix(degrees: Float): FloatArray {
        val rad = Math.toRadians(degrees.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        return floatArrayOf(
            0.213f + c * 0.787f - s * 0.213f,
            0.715f - c * 0.715f - s * 0.715f,
            0.072f - c * 0.072f + s * 0.928f,
            0f,
            0.213f - c * 0.213f + s * 0.143f,
            0.715f + c * 0.285f + s * 0.140f,
            0.072f - c * 0.072f - s * 0.283f,
            0f,
            0.213f - c * 0.213f - s * 0.787f,
            0.715f - c * 0.715f + s * 0.715f,
            0.072f + c * 0.928f + s * 0.072f,
            0f,
            0f, 0f, 0f, 1f
        )
    }

    /** Row-major 4x4 affine matrix used by the video colour effect. */
    fun rowMajor(filter: FilterSettings): FloatArray {
        var m = brightnessMatrix(
            (filter.brightness + filter.exposure * 0.55f).coerceIn(-1f, 1f)
        )
        val sat = (filter.saturation + filter.vibrance * 0.5f).coerceIn(-1f, 1f)
        m = multiply(saturationMatrix(sat), m)
        m = multiply(contrastMatrix(filter.contrast), m)
        m = multiply(warmthMatrix(filter.warmth), m)
        m = multiply(tintMatrix(filter.tint), m)
        m = multiply(hueMatrix(filter.hue), m)
        return m
    }

    fun isIdentity(filter: FilterSettings): Boolean {
        if (!filter.hasVideoMatrixAdjustments) return true
        val m = rowMajor(filter)
        val id = identity()
        for (i in 0 until 16) {
            if (abs(m[i] - id[i]) > 0.0005f) return false
        }
        return true
    }

    fun toAndroidColorMatrix(rowMajor: FloatArray): ColorMatrix {
        val values = floatArrayOf(
            rowMajor[0], rowMajor[1], rowMajor[2], 0f, rowMajor[3] * 255f,
            rowMajor[4], rowMajor[5], rowMajor[6], 0f, rowMajor[7] * 255f,
            rowMajor[8], rowMajor[9], rowMajor[10], 0f, rowMajor[11] * 255f,
            0f, 0f, 0f, 1f, 0f
        )
        return ColorMatrix(values)
    }

    /** OpenGL column-major 4x4 matrix for Media3 RgbMatrix. */
    fun toGlColumnMajor(rowMajor: FloatArray): FloatArray = floatArrayOf(
        rowMajor[0], rowMajor[4], rowMajor[8], 0f,
        rowMajor[1], rowMajor[5], rowMajor[9], 0f,
        rowMajor[2], rowMajor[6], rowMajor[10], 0f,
        rowMajor[3], rowMajor[7], rowMajor[11], 1f
    )

    fun sRGBToLinear(r: Float, g: Float, b: Float): FloatArray {
        fun conv(v: Float): Float {
            return if (v <= 0.04045f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4)
                .toFloat()
        }
        return floatArrayOf(conv(r), conv(g), conv(b))
    }
}

object ImageEffects {

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun channel(p: Int, shift: Int): Int = (p ushr shift) and 0xFF

    /**
     * Full photo filter pipeline: exposure, brightness, contrast, highlights, shadows, warmth,
     * tint, saturation, vibrance, hue, sharpness, structure (local contrast), blur and film grain.
     * Vignette is rendered by OverlayRenderer so it sits under overlays.
     */
    fun processImage(src: Bitmap, filter: FilterSettings): Bitmap {
        if (!filter.hasPixelAdjustments) return src
        val w = src.width
        val h = src.height
        var pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val exposureGain = 2f.pow(filter.exposure.coerceIn(-1f, 1f) * 1.5f)
        val brightnessAdd = filter.brightness.coerceIn(-1f, 1f) * 0.25f
        val contrastClamped = filter.contrast.coerceIn(-0.95f, 0.95f)
        val contrastFactor = (1f + contrastClamped) / (1.0001f - contrastClamped)
        val highlights = filter.highlights.coerceIn(-1f, 1f)
        val shadows = filter.shadows.coerceIn(-1f, 1f)
        val warmth = filter.warmth.coerceIn(-1f, 1f)
        val tint = filter.tint.coerceIn(-1f, 1f)
        val satFactor = 1f + filter.saturation.coerceIn(-1f, 1f)
        val vibrance = filter.vibrance.coerceIn(-1f, 1f)
        val hasHue = abs(filter.hue) > 0.001f
        var h0 = 1f; var h1 = 0f; var h2 = 0f
        var h3 = 0f; var h4 = 1f; var h5 = 0f
        var h6 = 0f; var h7 = 0f; var h8 = 1f
        if (hasHue) {
            val hm = FilterMatrix.toAndroidColorMatrix(FilterMatrix.rowMajor(FilterSettings(hue = filter.hue)))
            val arr = hm.array
            h0 = arr[0]; h1 = arr[1]; h2 = arr[2]
            h3 = arr[5]; h4 = arr[6]; h5 = arr[7]
            h6 = arr[10]; h7 = arr[11]; h8 = arr[12]
        }
        val warmR = 1f + warmth * 0.3f
        val warmG = 1f + warmth * 0.05f
        val warmB = 1f - warmth * 0.3f
        val tintR = 1f + tint * 0.12f
        val tintG = 1f - tint * 0.12f
        val tintB = 1f + tint * 0.12f

        for (i in pixels.indices) {
            val p = pixels[i]
            val alpha = p and 0xFF000000.toInt()
            var r = channel(p, 16) / 255f
            var g = channel(p, 8) / 255f
            var b = (p and 0xFF) / 255f

            if (exposureGain != 1f) {
                r *= exposureGain
                g *= exposureGain
                b *= exposureGain
            }
            if (brightnessAdd != 0f) {
                r += brightnessAdd
                g += brightnessAdd
                b += brightnessAdd
            }
            if (contrastFactor != 1f) {
                r = (r - 0.5f) * contrastFactor + 0.5f
                g = (g - 0.5f) * contrastFactor + 0.5f
                b = (b - 0.5f) * contrastFactor + 0.5f
            }
            r = r.coerceIn(0f, 1f)
            g = g.coerceIn(0f, 1f)
            b = b.coerceIn(0f, 1f)

            if (highlights != 0f || shadows != 0f) {
                val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
                if (highlights != 0f) {
                    val hw = smoothstep(0.45f, 1.0f, lum) * highlights * 0.8f
                    if (highlights > 0f) {
                        r += hw * (1f - r)
                        g += hw * (1f - g)
                        b += hw * (1f - b)
                    } else {
                        r += hw * r
                        g += hw * g
                        b += hw * b
                    }
                }
                if (shadows != 0f) {
                    val sw = (1f - smoothstep(0.0f, 0.5f, lum)) * shadows * 0.6f
                    if (shadows > 0f) {
                        r += sw * (1f - r)
                        g += sw * (1f - g)
                        b += sw * (1f - b)
                    } else {
                        r += sw * r
                        g += sw * g
                        b += sw * b
                    }
                }
            }

            r *= warmR * tintR
            g *= warmG * tintG
            b *= warmB * tintB

            if (satFactor != 1f || vibrance != 0f) {
                val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
                if (satFactor != 1f) {
                    r = lum + (r - lum) * satFactor
                    g = lum + (g - lum) * satFactor
                    b = lum + (b - lum) * satFactor
                }
                if (vibrance != 0f) {
                    val mx = max(r, max(g, b))
                    val mn = min(r, min(g, b))
                    val sat = if (mx > 0.0001f) (mx - mn) / mx else 0f
                    val vf = 1f + vibrance * (1f - sat) * 0.8f
                    r = lum + (r - lum) * vf
                    g = lum + (g - lum) * vf
                    b = lum + (b - lum) * vf
                }
            }

            if (hasHue) {
                val nr = h0 * r + h1 * g + h2 * b
                val ng = h3 * r + h4 * g + h5 * b
                val nb = h6 * r + h7 * g + h8 * b
                r = nr
                g = ng
                b = nb
            }

            val ir = (r.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
            val ig = (g.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
            val ib = (b.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
            pixels[i] = alpha or (ir shl 16) or (ig shl 8) or ib
        }

        val minDim = min(w, h).coerceAtLeast(1)

        if (filter.blur > 0.002f) {
            val radius = (filter.blur.coerceIn(0f, 1f) * minDim * 0.035f).roundToInt()
                .coerceIn(1, (minDim / 4).coerceAtLeast(1))
            pixels = boxBlur(pixels, w, h, radius)
        }

        if (filter.beautify > 0.002f) {
            pixels = applyBeautify(pixels, w, h, filter.beautify.coerceIn(0f, 1f))
        }

        if (filter.cartoon > 0.002f) {
            pixels = applyCartoonify(pixels, w, h, filter.cartoon.coerceIn(0f, 1f))
        }

        if (filter.sharpness > 0.002f) {
            val radius = max(1, (minDim * 0.0015f).roundToInt())
            val blurred = boxBlur(pixels, w, h, radius)
            pixels = unsharpMask(pixels, blurred, filter.sharpness.coerceIn(0f, 1f) * 1.5f)
        }
        if (filter.structure > 0.002f) {
            val radius = max(2, (minDim * 0.012f).roundToInt()).coerceAtMost((minDim / 6).coerceAtLeast(2))
            val blurred = boxBlur(pixels, w, h, radius)
            pixels = unsharpMask(pixels, blurred, filter.structure.coerceIn(0f, 1f) * 1.4f)
        }

        if (filter.grain > 0.002f) {
            val amount = filter.grain.coerceIn(0f, 1f) * 26f
            for (y in 0 until h) {
                val rowBase = y * w
                for (x in 0 until w) {
                    val i = rowBase + x
                    val p = pixels[i]
                    var seed = (x * 374761393 + y * 668265263) xor 0x5BD1E995
                    seed = (seed xor (seed ushr 13)) * 1274126177
                    val noise = ((seed and 0xFFFF) / 32767.5f - 1f) * amount
                    val r = (channel(p, 16) + noise).roundToInt().coerceIn(0, 255)
                    val g = (channel(p, 8) + noise).roundToInt().coerceIn(0, 255)
                    val b = (channel(p, 0) + noise).roundToInt().coerceIn(0, 255)
                    pixels[i] = (p and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    /** Backwards-compatible alias used by older call sites. */
    fun applyFilter(src: Bitmap, filter: FilterSettings): Bitmap = processImage(src, filter)

    /**
     * Glamour-glow style skin softening: blends with a soft blurred copy, adds a gentle warm lift
     * and a low-strength screen glow (similar to Snapseed's Glamour Glow / Portrait).
     */
    private fun applyBeautify(pixels: IntArray, w: Int, h: Int, strength: Float): IntArray {
        val minDim = min(w, h).coerceAtLeast(1)
        val radius = (minDim * (0.010f + 0.012f * strength)).roundToInt()
            .coerceIn(1, 28)
        val blurred = boxBlur(pixels, w, h, radius)
        val smooth = 0.42f * strength
        val glow = 0.5f * strength
        val warmR = 1f + 0.05f * strength
        val warmB = 1f - 0.04f * strength
        val out = IntArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            val b = blurred[i]
            val r0 = channel(p, 16).toFloat()
            val g0 = channel(p, 8).toFloat()
            val b0 = channel(p, 0).toFloat()
            val br = channel(b, 16).toFloat()
            val bg = channel(b, 8).toFloat()
            val bb = channel(b, 0).toFloat()
            var r = r0 * (1f - smooth) + br * smooth
            var g = g0 * (1f - smooth) + bg * smooth
            var bl = b0 * (1f - smooth) + bb * smooth
            r = (r * warmR).coerceIn(0f, 255f)
            g = g.coerceIn(0f, 255f)
            bl = (bl * warmB).coerceIn(0f, 255f)
            // Soft screen glow using the blurred luminance
            val gr = (br * glow).coerceIn(0f, 255f)
            val gg = (bg * glow).coerceIn(0f, 255f)
            val gb = (bb * glow).coerceIn(0f, 255f)
            r = 255f - (255f - r) * (255f - gr) / 255f
            g = 255f - (255f - g) * (255f - gg) / 255f
            bl = 255f - (255f - bl) * (255f - gb) / 255f
            val ir = r.roundToInt().coerceIn(0, 255)
            val ig = g.roundToInt().coerceIn(0, 255)
            val ib = bl.roundToInt().coerceIn(0, 255)
            out[i] = (p and 0xFF000000.toInt()) or (ir shl 16) or (ig shl 8) or ib
        }
        return out
    }

    /**
     * Comic / cartoon filter: smooths flat areas, posterises colours into a small number of levels
     * and draws dark outlines from luminance edges. [strength] blends between original and result.
     */
    private fun applyCartoonify(pixels: IntArray, w: Int, h: Int, strength: Float): IntArray {
        val minDim = min(w, h).coerceAtLeast(1)
        val smoothRadius = (minDim * (0.0025f + 0.004f * strength)).roundToInt()
            .coerceIn(1, 14)
        val smooth = boxBlur(pixels, w, h, smoothRadius)
        val levels = maxOf(3, (7 - (3.2f * strength).roundToInt()))
        val denom = (levels - 1).coerceAtLeast(1)
        val edgeThreshold = 46f - 16f * strength
        val edgeRange = 52f
        val edgeStrength = 0.85f + 0.12f * strength
        val lum = IntArray(w * h)
        for (i in smooth.indices) {
            val p = smooth[i]
            lum[i] = ((channel(p, 16) * 299 + channel(p, 8) * 587 + channel(p, 0) * 114) / 1000)
        }
        val out = IntArray(pixels.size)
        for (y in 0 until h) {
            val ym = (y - 1).coerceAtLeast(0)
            val yp = (y + 1).coerceAtMost(h - 1)
            val row = y * w
            for (x in 0 until w) {
                val xm = (x - 1).coerceAtLeast(0)
                val xp = (x + 1).coerceAtMost(w - 1)
                val gx = (lum[row + xp] - lum[row + xm]).toFloat()
                val gy = (lum[yp * w + x] - lum[ym * w + x]).toFloat()
                val mag = sqrt(gx * gx + gy * gy)
                val edgeFactor = ((mag - edgeThreshold) / edgeRange).coerceIn(0f, 1f) * edgeStrength
                val p = smooth[row + x]
                val r = channel(p, 16)
                val g = channel(p, 8)
                val b = channel(p, 0)
                val qr = ((r * denom + 127) / 255) * 255 / denom
                val qg = ((g * denom + 127) / 255) * 255 / denom
                val qb = ((b * denom + 127) / 255) * 255 / denom
                val darken = 1f - edgeFactor
                val cr = (qr * darken).roundToInt().coerceIn(0, 255)
                val cg = (qg * darken).roundToInt().coerceIn(0, 255)
                val cb = (qb * darken).roundToInt().coerceIn(0, 255)
                val orig = pixels[row + x]
                val or = channel(orig, 16)
                val og = channel(orig, 8)
                val ob = channel(orig, 0)
                val nr = (or * (1f - strength) + cr * strength).roundToInt().coerceIn(0, 255)
                val ng = (og * (1f - strength) + cg * strength).roundToInt().coerceIn(0, 255)
                val nb = (ob * (1f - strength) + cb * strength).roundToInt().coerceIn(0, 255)
                out[row + x] = (orig and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        return out
    }

    private fun boxBlur(pixels: IntArray, w: Int, h: Int, radius: Int): IntArray {
        if (radius <= 0) return pixels
        val temp = IntArray(pixels.size)
        val out = IntArray(pixels.size)
        val window = radius * 2 + 1
        // horizontal
        for (y in 0 until h) {
            val row = y * w
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -radius..radius) {
                val x = i.coerceIn(0, w - 1)
                val p = pixels[row + x]
                sr += channel(p, 16)
                sg += channel(p, 8)
                sb += channel(p, 0)
            }
            for (x in 0 until w) {
                temp[row + x] = (0xFF shl 24) or ((sr / window) shl 16) or ((sg / window) shl 8) or (sb / window)
                val outX = (x - radius).coerceIn(0, w - 1)
                val inX = (x + radius + 1).coerceIn(0, w - 1)
                val pOut = pixels[row + outX]
                val pIn = pixels[row + inX]
                sr += channel(pIn, 16) - channel(pOut, 16)
                sg += channel(pIn, 8) - channel(pOut, 8)
                sb += channel(pIn, 0) - channel(pOut, 0)
            }
        }
        // vertical
        for (x in 0 until w) {
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -radius..radius) {
                val y = i.coerceIn(0, h - 1)
                val p = temp[y * w + x]
                sr += channel(p, 16)
                sg += channel(p, 8)
                sb += channel(p, 0)
            }
            for (y in 0 until h) {
                out[y * w + x] = (0xFF shl 24) or ((sr / window) shl 16) or ((sg / window) shl 8) or (sb / window)
                val outY = (y - radius).coerceIn(0, h - 1)
                val inY = (y + radius + 1).coerceIn(0, h - 1)
                val pOut = temp[outY * w + x]
                val pIn = temp[inY * w + x]
                sr += channel(pIn, 16) - channel(pOut, 16)
                sg += channel(pIn, 8) - channel(pOut, 8)
                sb += channel(pIn, 0) - channel(pOut, 0)
            }
        }
        return out
    }

    private fun unsharpMask(original: IntArray, blurred: IntArray, amount: Float): IntArray {
        val out = IntArray(original.size)
        for (i in original.indices) {
            val p = original[i]
            val bp = blurred[i]
            val alpha = p and 0xFF000000.toInt()
            val r = (channel(p, 16) + (channel(p, 16) - channel(bp, 16)) * amount)
                .roundToInt().coerceIn(0, 255)
            val g = (channel(p, 8) + (channel(p, 8) - channel(bp, 8)) * amount)
                .roundToInt().coerceIn(0, 255)
            val b = (channel(p, 0) + (channel(p, 0) - channel(bp, 0)) * amount)
                .roundToInt().coerceIn(0, 255)
            out[i] = alpha or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    fun applyRecolor(src: Bitmap, recolor: RecolorSettings): Bitmap {
        if (!recolor.isActive) return src
        val width = src.width
        val height = src.height
        val pixels = IntArray(width * height)
        src.getPixels(pixels, 0, width, 0, 0, width, height)
        val tr = ((recolor.targetColor ushr 16) and 0xFF).toFloat()
        val tg = ((recolor.targetColor ushr 8) and 0xFF).toFloat()
        val tb = (recolor.targetColor and 0xFF).toFloat()
        val rr = ((recolor.replaceColor ushr 16) and 0xFF).toFloat()
        val rg = ((recolor.replaceColor ushr 8) and 0xFF).toFloat()
        val rb = (recolor.replaceColor and 0xFF).toFloat()
        val maxDist = recolor.tolerance.coerceIn(0f, 1f) * 441.7f
        val strength = recolor.strength.coerceIn(0f, 1f)
        if (maxDist <= 0.01f || strength <= 0.001f) return src
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = ((p ushr 16) and 0xFF).toFloat()
            val g = ((p ushr 8) and 0xFF).toFloat()
            val b = (p and 0xFF).toFloat()
            val dr = r - tr
            val dg = g - tg
            val db = b - tb
            val dist = sqrt(dr * dr + dg * dg + db * db)
            if (dist < maxDist) {
                val w = (1f - dist / maxDist) * strength
                val nr = (r + (rr - r) * w).toInt().coerceIn(0, 255)
                val ng = (g + (rg - g) * w).toInt().coerceIn(0, 255)
                val nb = (b + (rb - b) * w).toInt().coerceIn(0, 255)
                pixels[i] = (p and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, width, 0, 0, width, height)
        return out
    }

    /** Bakes a radial vignette into the photo content (used before frames/watermark/export). */
    fun applyVignette(src: Bitmap, amount: Float): Bitmap {
        if (amount <= 0.001f) return src
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return src
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(src, 0f, 0f, null)
        val cx = w / 2f
        val cy = h / 2f
        val radius = hypot(w.toFloat(), h.toFloat()) * 0.62f
        val alpha = (amount.coerceIn(0f, 1f) * 0.85f * 255f).toInt().coerceIn(0, 255)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(
            cx, cy, radius.coerceAtLeast(1f),
            intArrayOf(0x00000000, alpha shl 24),
            floatArrayOf(0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        return out
    }

    /** Scales down maintaining aspect ratio and recycles [src] when a new bitmap is created. */
    fun scaleToMax(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, w, h, true)
        if (scaled !== src) src.recycle()
        return scaled
    }

    /** Like [scaleToMax] but never recycles [src]; returns [src] itself when already small enough. */
    fun scaleCopy(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    fun minDim(w: Int, h: Int): Int = min(w, h).coerceAtLeast(1)
}

package com.jnet.snappyedit.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.RecolorSettings
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Builds one shared affine RGB colour matrix for both still images (Android ColorMatrix) and video
 * (Media3 RgbMatrix) so photo and video filters behave the same way.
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

    /** Row-major 4x4 affine matrix. */
    fun rowMajor(filter: FilterSettings): FloatArray {
        var m = brightnessMatrix(filter.brightness)
        m = multiply(saturationMatrix(filter.saturation), m)
        m = multiply(contrastMatrix(filter.contrast), m)
        m = multiply(warmthMatrix(filter.warmth), m)
        m = multiply(hueMatrix(filter.hue), m)
        return m
    }

    fun isIdentity(filter: FilterSettings): Boolean {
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

    fun applyFilter(src: Bitmap, filter: FilterSettings): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val matrix = FilterMatrix.rowMajor(filter)
        if (!FilterMatrix.isIdentity(filter)) {
            paint.colorFilter = ColorMatrixColorFilter(FilterMatrix.toAndroidColorMatrix(matrix))
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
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

    fun minDim(w: Int, h: Int): Int = min(w, h).coerceAtLeast(1)
}

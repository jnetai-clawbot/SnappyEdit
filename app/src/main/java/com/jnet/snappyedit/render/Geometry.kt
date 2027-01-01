package com.jnet.snappyedit.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import com.jnet.snappyedit.model.CropRatios
import com.jnet.snappyedit.model.GeometrySettings
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Non-destructive image geometry: 90° rotations, flips, straighten (with automatic edge fill) and
 * normalised crop rectangles. Applied before colour filters, recolour and overlays.
 */
object Geometry {

    private const val MIN_CROP = 0.05f

    fun fullRect(): FloatArray = floatArrayOf(0f, 0f, 1f, 1f)

    fun rectOf(g: GeometrySettings): FloatArray = floatArrayOf(
        g.cropLeft.coerceIn(0f, 1f),
        g.cropTop.coerceIn(0f, 1f),
        g.cropRight.coerceIn(0f, 1f),
        g.cropBottom.coerceIn(0f, 1f)
    )

    fun withRect(g: GeometrySettings, rect: FloatArray): GeometrySettings = g.copy(
        cropLeft = rect[0].coerceIn(0f, 1f),
        cropTop = rect[1].coerceIn(0f, 1f),
        cropRight = rect[2].coerceIn(0f, 1f),
        cropBottom = rect[3].coerceIn(0f, 1f)
    )

    fun orientedSize(srcW: Int, srcH: Int, rotation: Int): Pair<Int, Int> {
        val rot = ((rotation % 4) + 4) % 4
        return if (rot % 2 == 0) srcW to srcH else srcH to srcW
    }

    fun outputSize(srcW: Int, srcH: Int, g: GeometrySettings): Pair<Int, Int> {
        val (ow, oh) = orientedSize(srcW, srcH, g.rotation)
        val w = (ow * (g.cropRight - g.cropLeft).coerceAtLeast(0.01f)).roundToInt().coerceAtLeast(1)
        val h = (oh * (g.cropBottom - g.cropTop).coerceAtLeast(0.01f)).roundToInt().coerceAtLeast(1)
        return w to h
    }

    fun applyOrientation(src: Bitmap, g: GeometrySettings): Bitmap {
        val rot = ((g.rotation % 4) + 4) % 4
        val straighten = g.straighten.coerceIn(-45f, 45f)
        if (rot == 0 && !g.flipH && !g.flipV && abs(straighten) < 0.001f) return src
        val (outW, outH) = orientedSize(src.width, src.height, rot)
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.BLACK)
        val rad = Math.toRadians(straighten.toDouble())
        val c = abs(cos(rad)).toFloat()
        val s = abs(sin(rad)).toFloat()
        val scale = if (abs(straighten) > 0.001f) {
            max(
                (outW * c + outH * s) / outW.toFloat(),
                (outW * s + outH * c) / outH.toFloat()
            ).coerceAtLeast(1f)
        } else {
            1f
        }
        val matrix = Matrix()
        matrix.postTranslate(-src.width / 2f, -src.height / 2f)
        matrix.postScale(
            (if (g.flipH) -1f else 1f) * scale,
            (if (g.flipV) -1f else 1f) * scale
        )
        matrix.postRotate(rot * 90f + straighten)
        matrix.postTranslate(outW / 2f, outH / 2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, matrix, paint)
        return out
    }

    fun applyCrop(src: Bitmap, g: GeometrySettings): Bitmap {
        val left = (g.cropLeft.coerceIn(0f, 0.99f) * src.width).roundToInt().coerceIn(0, src.width - 1)
        val top = (g.cropTop.coerceIn(0f, 0.99f) * src.height).roundToInt().coerceIn(0, src.height - 1)
        val right = (g.cropRight.coerceIn(0.01f, 1f) * src.width).roundToInt().coerceIn(left + 1, src.width)
        val bottom = (g.cropBottom.coerceIn(0.01f, 1f) * src.height).roundToInt().coerceIn(top + 1, src.height)
        if (left == 0 && top == 0 && right == src.width && bottom == src.height) return src
        return Bitmap.createBitmap(src, left, top, right - left, bottom - top)
    }

    /** Centred crop rectangle (normalised) for an aspect ratio preset on an oriented image. */
    fun cropRectForRatio(ratioName: String, imageW: Int, imageH: Int): FloatArray {
        val ratio = CropRatios.ratio(ratioName) ?: return fullRect()
        if (imageW <= 0 || imageH <= 0) return fullRect()
        val k = ratio * imageH.toFloat() / imageW.toFloat()
        val nw: Float
        val nh: Float
        if (k >= 1f) {
            nw = 1f
            nh = (1f / k).coerceIn(MIN_CROP, 1f)
        } else {
            nh = 1f
            nw = k.coerceIn(MIN_CROP, 1f)
        }
        val l = ((1f - nw) / 2f).coerceIn(0f, 1f)
        val t = ((1f - nh) / 2f).coerceIn(0f, 1f)
        return floatArrayOf(l, t, (l + nw).coerceAtMost(1f), (t + nh).coerceAtMost(1f))
    }

    fun moveCrop(rect: FloatArray, dx: Float, dy: Float): FloatArray {
        val w = (rect[2] - rect[0]).coerceAtLeast(MIN_CROP)
        val h = (rect[3] - rect[1]).coerceAtLeast(MIN_CROP)
        val nl = (rect[0] + dx).coerceIn(0f, (1f - w).coerceAtLeast(0f))
        val nt = (rect[1] + dy).coerceIn(0f, (1f - h).coerceAtLeast(0f))
        return floatArrayOf(nl, nt, (nl + w).coerceAtMost(1f), (nt + h).coerceAtMost(1f))
    }

    /**
     * Adjusts one crop edge (0 = left, 1 = right, 2 = top, 3 = bottom). When a pixel [ratio] is
     * supplied the crop shape stays locked to that aspect ratio, anchored on the opposite edge and
     * centred on the other axis.
     */
    fun adjustEdge(
        rect: FloatArray,
        edge: Int,
        newX: Float,
        newY: Float,
        imageAspect: Float,
        ratio: Float?
    ): FloatArray {
        val l = rect[0]
        val t = rect[1]
        val r = rect[2]
        val b = rect[3]
        if (ratio == null || ratio <= 0f || imageAspect <= 0f) {
            return when (edge) {
                0 -> {
                    val nl = newX.coerceIn(0f, (r - MIN_CROP).coerceAtLeast(0f))
                    floatArrayOf(nl, t, r, b)
                }
                1 -> {
                    val nr = newX.coerceIn((l + MIN_CROP).coerceAtMost(1f), 1f)
                    floatArrayOf(l, t, nr, b)
                }
                2 -> {
                    val nt = newY.coerceIn(0f, (b - MIN_CROP).coerceAtLeast(0f))
                    floatArrayOf(l, nt, r, b)
                }
                else -> {
                    val nb = newY.coerceIn((t + MIN_CROP).coerceAtMost(1f), 1f)
                    floatArrayOf(l, t, r, nb)
                }
            }
        }
        val k = (ratio / imageAspect).coerceAtLeast(0.001f)
        return when (edge) {
            0, 1 -> {
                val anchorX = if (edge == 0) r else l
                val desiredW = if (edge == 0) anchorX - newX else newX - anchorX
                val centerY = (t + b) / 2f
                val maxH = 2f * min(centerY, 1f - centerY)
                val boundW = if (edge == 0) anchorX else 1f - anchorX
                val maxW = min(boundW, maxH * k).coerceAtLeast(0.0001f)
                var w = desiredW.coerceIn(min(MIN_CROP, maxW), maxW)
                var h = w / k
                if (h < MIN_CROP) {
                    h = min(MIN_CROP, maxH)
                    w = h * k
                }
                val x1 = if (edge == 0) anchorX - w else anchorX
                val x2 = if (edge == 0) anchorX else anchorX + w
                floatArrayOf(
                    x1.coerceIn(0f, 1f),
                    (centerY - h / 2f).coerceIn(0f, 1f),
                    x2.coerceIn(0f, 1f),
                    (centerY + h / 2f).coerceIn(0f, 1f)
                )
            }
            else -> {
                val anchorY = if (edge == 2) b else t
                val desiredH = if (edge == 2) anchorY - newY else newY - anchorY
                val centerX = (l + r) / 2f
                val maxW = 2f * min(centerX, 1f - centerX)
                val boundH = if (edge == 2) anchorY else 1f - anchorY
                val maxH = min(boundH, maxW / k).coerceAtLeast(0.0001f)
                var h = desiredH.coerceIn(min(MIN_CROP, maxH), maxH)
                var w = h * k
                if (w < MIN_CROP) {
                    w = min(MIN_CROP, maxW)
                    h = w / k
                }
                val y1 = if (edge == 2) anchorY - h else anchorY
                val y2 = if (edge == 2) anchorY else anchorY + h
                floatArrayOf(
                    (centerX - w / 2f).coerceIn(0f, 1f),
                    y1.coerceIn(0f, 1f),
                    (centerX + w / 2f).coerceIn(0f, 1f),
                    y2.coerceIn(0f, 1f)
                )
            }
        }
    }

    /**
     * Moves one crop corner while keeping the opposite corner anchored. If [ratio] (pixel width /
     * height) is non-null the crop shape is locked to that aspect ratio.
     */
    fun adjustCorner(
        rect: FloatArray,
        corner: Int,
        newX: Float,
        newY: Float,
        imageAspect: Float,
        ratio: Float?
    ): FloatArray {
        val leftSide = corner == 0 || corner == 2
        val topSide = corner == 0 || corner == 1
        val anchorX = if (leftSide) rect[2] else rect[0]
        val anchorY = if (topSide) rect[3] else rect[1]
        val desiredX = newX.coerceIn(0f, 1f)
        val desiredY = newY.coerceIn(0f, 1f)

        if (ratio == null || ratio <= 0f || imageAspect <= 0f) {
            val x = if (leftSide) {
                desiredX.coerceIn(0f, (anchorX - MIN_CROP).coerceAtLeast(0f))
            } else {
                desiredX.coerceIn((anchorX + MIN_CROP).coerceAtMost(1f), 1f)
            }
            val y = if (topSide) {
                desiredY.coerceIn(0f, (anchorY - MIN_CROP).coerceAtLeast(0f))
            } else {
                desiredY.coerceIn((anchorY + MIN_CROP).coerceAtMost(1f), 1f)
            }
            return floatArrayOf(
                min(anchorX, x), min(anchorY, y), max(anchorX, x), max(anchorY, y)
            )
        }

        // Normalised crop width/height needed to match the requested pixel aspect ratio.
        val k = (ratio / imageAspect).coerceAtLeast(0.001f)
        val wFromX = abs(desiredX - anchorX)
        val hFromY = abs(desiredY - anchorY)
        var w: Float
        var h: Float
        if (wFromX >= hFromY * k) {
            w = wFromX
            h = w / k
        } else {
            h = hFromY
            w = h * k
        }
        val maxW = if (leftSide) anchorX else 1f - anchorX
        val maxH = if (topSide) anchorY else 1f - anchorY
        if (w < MIN_CROP) {
            w = MIN_CROP
            h = w / k
        }
        if (h < MIN_CROP) {
            h = MIN_CROP
            w = h * k
        }
        val factor = min(1f, min(maxW / w.coerceAtLeast(0.0001f), maxH / h.coerceAtLeast(0.0001f)))
        if (factor < 1f) {
            w *= factor
            h *= factor
        }
        // If still smaller than the minimum, grow only as far as the anchored bounds allow.
        if (w < MIN_CROP || h < MIN_CROP) {
            val fitW = min(maxW, maxH * k).coerceAtLeast(0.0001f)
            w = fitW
            h = w / k
        }
        w = w.coerceIn(0.0001f, maxW.coerceAtLeast(0.0001f))
        h = (w / k).coerceIn(0.0001f, maxH.coerceAtLeast(0.0001f))
        val x1 = if (leftSide) anchorX - w else anchorX
        val x2 = if (leftSide) anchorX else anchorX + w
        val y1 = if (topSide) anchorY - h else anchorY
        val y2 = if (topSide) anchorY else anchorY + h
        return floatArrayOf(
            x1.coerceIn(0f, 1f), y1.coerceIn(0f, 1f),
            x2.coerceIn(0f, 1f), y2.coerceIn(0f, 1f)
        )
    }
}

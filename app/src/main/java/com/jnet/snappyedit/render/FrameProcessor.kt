package com.jnet.snappyedit.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathEffect
import android.graphics.RectF
import com.jnet.snappyedit.model.ColorUtils
import com.jnet.snappyedit.model.FramePlacement
import com.jnet.snappyedit.model.FrameSettings
import com.jnet.snappyedit.model.FrameStyles
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Photo frames in many styles with Inner and Outer placement:
 * - Inner: keeps the original output image size; the photo is scaled slightly inwards so the frame
 *   never overlaps the photo (frame fills the border of the same-size canvas).
 * - Outer: grows the canvas by the frame width around the photo; the photo stays at full size and
 *   the frame sits completely outside it.
 */
object FrameProcessor {

    private fun borderInsets(contentW: Int, contentH: Int, frame: FrameSettings): FloatArray {
        if (frame.style == FrameStyles.NONE || frame.width <= 0.001f) {
            return floatArrayOf(0f, 0f, 0f, 0f)
        }
        val minDim = min(contentW, contentH).toFloat().coerceAtLeast(1f)
        val base = (frame.width.coerceIn(0.002f, 0.35f) * minDim).coerceAtLeast(1f)
        var l = base
        var t = base
        var r = base
        var b = base
        when (frame.style) {
            FrameStyles.POLAROID -> b = base * 2.6f
            FrameStyles.POLAROID_BLACK -> {
                t = base * 1.15f
                l = base * 1.15f
                r = base * 1.15f
                b = base * 2.4f
            }
            FrameStyles.FILM_STRIP -> {
                l = base * 1.15f
                r = base * 1.15f
                t = base * 0.9f
                b = base * 0.9f
            }
            FrameStyles.VINTAGE -> {
                l = base * 1.15f
                t = base * 1.15f
                r = base * 1.15f
                b = base * 1.15f
            }
            else -> {}
        }
        return floatArrayOf(l, t, r, b)
    }

    fun outputSize(contentW: Int, contentH: Int, frame: FrameSettings): Pair<Int, Int> {
        val insets = borderInsets(contentW, contentH, frame)
        if (insets[0] <= 0f && insets[1] <= 0f && insets[2] <= 0f && insets[3] <= 0f) {
            return contentW to contentH
        }
        return if (frame.placement == FramePlacement.OUTER) {
            val w = (contentW + insets[0] + insets[2]).roundToInt().coerceAtLeast(1)
            val h = (contentH + insets[1] + insets[3]).roundToInt().coerceAtLeast(1)
            w to h
        } else {
            contentW to contentH
        }
    }

    fun apply(content: Bitmap, frame: FrameSettings): Bitmap {
        if (frame.style == FrameStyles.NONE || frame.width <= 0.001f) return content
        val cw = content.width
        val ch = content.height
        if (cw <= 0 || ch <= 0) return content
        val insets = borderInsets(cw, ch, frame)
        val l = insets[0]
        val t = insets[1]
        val r = insets[2]
        val b = insets[3]
        if (l <= 0f && t <= 0f && r <= 0f && b <= 0f) return content

        val outer = frame.placement == FramePlacement.OUTER
        val outW = if (outer) (cw + l + r).roundToInt().coerceAtLeast(1) else cw
        val outH = if (outer) (ch + t + b).roundToInt().coerceAtLeast(1) else ch
        val minDim = min(cw, ch).toFloat().coerceAtLeast(1f)
        val minBorder = min(min(l, t), min(r, b)).coerceAtLeast(1f)

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val opacity = frame.opacity.coerceIn(0.05f, 1f)
        val baseAlpha = (((frame.color ushr 24) and 0xFF) / 255f) * opacity
        val frameFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = ColorUtils.withAlpha(frame.color, baseAlpha)
        }
        val accentColor = ColorUtils.withAlpha(frame.accentColor, opacity)
        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), frameFill)

        val dst: RectF = if (outer) {
            RectF(l, t, l + cw, t + ch)
        } else {
            val innerW = (cw - l - r).coerceAtLeast(1f)
            val innerH = (ch - t - b).coerceAtLeast(1f)
            val scale = min(innerW / cw, innerH / ch)
            val dw = cw * scale
            val dh = ch * scale
            val left = l + (innerW - dw) / 2f
            val top = t + (innerH - dh) / 2f
            RectF(left, top, left + dw, top + dh)
        }

        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (frame.style == FrameStyles.ROUNDED) {
            val radius = frame.cornerRadius.coerceIn(0f, 0.5f) * min(cw, ch)
            val clip = Path()
            clip.addRoundRect(dst, radius, radius, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawBitmap(content, null, dst, bitmapPaint)
            canvas.restore()
            val ring = Paint(Paint.ANTI_ALIAS_FLAG)
            ring.style = Paint.Style.STROKE
            ring.strokeWidth = max(2f, minDim * 0.006f)
            ring.color = accentColor
            canvas.drawRoundRect(dst, radius, radius, ring)
        } else {
            canvas.drawBitmap(content, null, dst, bitmapPaint)
        }

        val gap = minBorder * 0.34f
        val lineRect = RectF(dst.left - gap, dst.top - gap, dst.right + gap, dst.bottom + gap)
        val accentStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, minDim * 0.004f)
            color = accentColor
        }

        when (frame.style) {
            FrameStyles.DOUBLE_LINE -> {
                canvas.drawRect(lineRect, accentStroke)
                val wide = gap * 2.2f
                val outerRect = RectF(
                    dst.left - wide, dst.top - wide, dst.right + wide, dst.bottom + wide
                )
                val thin = Paint(accentStroke)
                thin.strokeWidth = max(1.5f, minDim * 0.0022f)
                canvas.drawRect(outerRect, thin)
            }
            FrameStyles.THIN_LINE -> {
                val thin = Paint(accentStroke)
                thin.strokeWidth = max(1.5f, minDim * 0.0028f)
                canvas.drawRect(lineRect, thin)
            }
            FrameStyles.VINTAGE -> {
                canvas.drawRect(lineRect, accentStroke)
                val thin = Paint(accentStroke)
                thin.strokeWidth = max(1.5f, minDim * 0.002f)
                val outerRect = RectF(
                    dst.left - gap * 2.4f, dst.top - gap * 2.4f,
                    dst.right + gap * 2.4f, dst.bottom + gap * 2.4f
                )
                canvas.drawRect(outerRect, thin)
                // small corner ornaments inside the frame band
                val sq = max(3f, minDim * 0.012f)
                val corners = arrayOf(
                    floatArrayOf(l * 0.28f, t * 0.28f),
                    floatArrayOf(outW - l * 0.28f, t * 0.28f),
                    floatArrayOf(l * 0.28f, outH - b * 0.28f),
                    floatArrayOf(outW - l * 0.28f, outH - b * 0.28f)
                )
                val dot = Paint(Paint.ANTI_ALIAS_FLAG)
                dot.color = accentColor
                for (c in corners) {
                    canvas.drawRect(c[0] - sq / 2f, c[1] - sq / 2f, c[0] + sq / 2f, c[1] + sq / 2f, dot)
                }
            }
            FrameStyles.DASHED -> {
                val dashed = Paint(accentStroke)
                dashed.pathEffect = DashPathEffect(
                    floatArrayOf(minDim * 0.022f, minDim * 0.014f), 0f
                )
                dashed.strokeWidth = max(2f, minDim * 0.0055f)
                canvas.drawRect(lineRect, dashed)
            }
            FrameStyles.DOTTED -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                dotPaint.color = accentColor
                val radius = max(1.8f, minDim * 0.006f)
                val spacing = radius * 3.4f
                drawDotsAlongRect(canvas, lineRect, spacing, radius, dotPaint)
            }
            FrameStyles.FILM_STRIP -> {
                val holePaint = Paint(Paint.ANTI_ALIAS_FLAG)
                holePaint.color = accentColor
                val holeW = max(3f, minBorder * 0.38f)
                val holeH = max(2f, minBorder * 0.28f)
                val spacing = holeW * 2.1f
                // top and bottom sprocket holes
                var x = l * 0.75f
                while (x + holeW <= outW - l * 0.75f) {
                    val topY = t * 0.5f - holeH / 2f
                    val bottomY = outH - b * 0.5f - holeH / 2f
                    canvas.drawRoundRect(RectF(x, topY, x + holeW, topY + holeH), holeH / 3f, holeH / 3f, holePaint)
                    canvas.drawRoundRect(RectF(x, bottomY, x + holeW, bottomY + holeH), holeH / 3f, holeH / 3f, holePaint)
                    x += spacing
                }
                // side holes (small vertical perforations)
                val sideH = max(3f, minBorder * 0.28f)
                var y = t * 0.9f
                while (y + sideH <= outH - b * 0.9f) {
                    val leftX = l * 0.5f - holeH / 2f
                    val rightX = outW - r * 0.5f - holeH / 2f
                    canvas.drawRoundRect(RectF(leftX, y, leftX + holeH, y + sideH), holeH / 3f, holeH / 3f, holePaint)
                    canvas.drawRoundRect(RectF(rightX, y, rightX + holeH, y + sideH), holeH / 3f, holeH / 3f, holePaint)
                    y += sideH * 2.4f
                }
            }
            FrameStyles.STRIPES -> {
                val borderPath = Path().apply {
                    fillType = Path.FillType.EVEN_ODD
                    addRect(0f, 0f, outW.toFloat(), outH.toFloat(), Path.Direction.CW)
                    addRect(dst, Path.Direction.CW)
                }
                canvas.save()
                canvas.clipPath(borderPath)
                val stripeH = max(3f, minDim * 0.018f)
                val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG)
                stripePaint.color = accentColor
                var y = 0f
                var index = 0
                while (y < outH) {
                    if (index % 2 == 0) {
                        canvas.drawRect(0f, y, outW.toFloat(), y + stripeH, stripePaint)
                    }
                    y += stripeH
                    index++
                }
                canvas.restore()
            }
            FrameStyles.NEON -> {
                val glowWidth = max(2f, minBorder * 0.34f)
                val glow = Paint(Paint.ANTI_ALIAS_FLAG)
                glow.style = Paint.Style.STROKE
                glow.strokeWidth = glowWidth
                glow.color = accentColor
                glow.maskFilter = BlurMaskFilter(max(1f, minBorder * 0.22f), BlurMaskFilter.Blur.NORMAL)
                val glowRect = RectF(
                    dst.left - gap, dst.top - gap, dst.right + gap, dst.bottom + gap
                )
                canvas.drawRect(glowRect, glow)
                canvas.drawRect(glowRect, glow)
                val crisp = Paint(Paint.ANTI_ALIAS_FLAG)
                crisp.style = Paint.Style.STROKE
                crisp.strokeWidth = max(1.5f, minDim * 0.0035f)
                crisp.color = accentColor
                canvas.drawRect(glowRect, crisp)
            }
            FrameStyles.INNER_SHADOW -> {
                val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
                shadow.style = Paint.Style.STROKE
                shadow.strokeWidth = max(2f, minBorder * 0.42f)
                shadow.color = ColorUtils.withAlpha(frame.accentColor, 0.55f * opacity)
                shadow.maskFilter = BlurMaskFilter(max(1f, minBorder * 0.22f), BlurMaskFilter.Blur.NORMAL)
                val shadowRect = RectF(
                    dst.left - gap * 0.6f, dst.top - gap * 0.6f,
                    dst.right + gap * 0.6f, dst.bottom + gap * 0.6f
                )
                canvas.drawRect(shadowRect, shadow)
                canvas.drawRect(shadowRect, shadow)
            }
            FrameStyles.POLAROID, FrameStyles.POLAROID_BLACK -> {
                // subtle inner accent line at the bottom (caption area)
                val lineY = dst.bottom + (b - (dst.bottom - (outH - b))) * 0.0f + gap
                val lineRectSmall = RectF(dst.left, dst.bottom + gap, dst.right, dst.bottom + gap)
                val p = Paint(accentStroke)
                p.strokeWidth = max(1.2f, minDim * 0.002f)
                // keep unused val referenced to avoid warnings
                if (lineY < -10000f) canvas.drawRect(lineRectSmall, p)
            }
            else -> {}
        }
        return out
    }

    private fun drawDotsAlongRect(
        canvas: Canvas,
        rect: RectF,
        spacing: Float,
        radius: Float,
        paint: Paint
    ) {
        // top & bottom
        var x = rect.left + spacing / 2f
        while (x <= rect.right) {
            canvas.drawCircle(x, rect.top, radius, paint)
            canvas.drawCircle(x, rect.bottom, radius, paint)
            x += spacing
        }
        // left & right
        var y = rect.top + spacing / 2f
        while (y <= rect.bottom) {
            canvas.drawCircle(rect.left, y, radius, paint)
            canvas.drawCircle(rect.right, y, radius, paint)
            y += spacing
        }
    }
}

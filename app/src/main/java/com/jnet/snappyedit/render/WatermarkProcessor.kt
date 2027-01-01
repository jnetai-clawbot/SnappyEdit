package com.jnet.snappyedit.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import com.jnet.snappyedit.model.ColorUtils
import com.jnet.snappyedit.model.WatermarkPositions
import com.jnet.snappyedit.model.WatermarkSettings
import kotlin.math.max
import kotlin.math.min

/**
 * Draws a text watermark on the photo content (before frame is applied). Supports multi-line text,
 * size, colour, opacity, corner/centre positions and margin.
 */
object WatermarkProcessor {

    fun apply(src: Bitmap, wm: WatermarkSettings): Bitmap {
        if (!wm.enabled || wm.text.isBlank()) return src
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return src
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(src, 0f, 0f, null)
        val minDim = min(w, h).toFloat().coerceAtLeast(1f)
        val textSize = (wm.size.coerceIn(0.005f, 0.6f) * minDim).coerceAtLeast(8f)
        val baseAlpha = ((wm.color ushr 24) and 0xFF) / 255f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        paint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        paint.textSize = textSize
        paint.textAlign = Paint.Align.LEFT
        paint.color = ColorUtils.withAlpha(
            wm.color,
            baseAlpha * wm.opacity.coerceIn(0f, 1f)
        )
        paint.setShadowLayer(
            max(1f, textSize * 0.06f),
            0f,
            max(1f, textSize * 0.04f),
            0x90000000.toInt()
        )
        val lines = wm.text.split("\n")
        val textWidth = lines.maxOf { paint.measureText(it) }
        val lineHeight = textSize * 1.15f
        val blockHeight = lineHeight * lines.size
        val margin = wm.margin.coerceIn(0f, 0.4f) * minDim
        val x: Float
        val top: Float
        when (wm.position) {
            WatermarkPositions.BOTTOM_LEFT -> {
                x = margin
                top = h - margin - blockHeight
            }
            WatermarkPositions.BOTTOM_CENTER -> {
                x = (w - textWidth) / 2f
                top = h - margin - blockHeight
            }
            WatermarkPositions.TOP_RIGHT -> {
                x = w - margin - textWidth
                top = margin
            }
            WatermarkPositions.TOP_LEFT -> {
                x = margin
                top = margin
            }
            WatermarkPositions.CENTER -> {
                x = (w - textWidth) / 2f
                top = (h - blockHeight) / 2f
            }
            else -> {
                x = w - margin - textWidth
                top = h - margin - blockHeight
            }
        }
        val fm = paint.fontMetrics
        val glyphHeight = fm.descent - fm.ascent
        for ((index, line) in lines.withIndex()) {
            val baseline = top + index * lineHeight + (lineHeight - glyphHeight) / 2f - fm.ascent
            canvas.drawText(line, x, baseline, paint)
        }
        return out
    }
}

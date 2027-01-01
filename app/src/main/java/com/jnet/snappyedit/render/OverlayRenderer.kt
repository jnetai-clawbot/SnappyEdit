package com.jnet.snappyedit.render

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.model.Animations
import com.jnet.snappyedit.model.ColorUtils
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.Fonts
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.model.OverlayKind
import com.jnet.snappyedit.model.StickerIds
import com.jnet.snappyedit.model.TextStyles
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object StickerCache {
    private val cache = HashMap<String, Bitmap?>()
    private val failed = HashSet<String>()

    fun load(path: String): Bitmap? {
        if (path.isBlank()) return null
        synchronized(cache) {
            if (cache.containsKey(path)) return cache[path]
        }
        val decoded = try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                null
            } else {
                var sample = 1
                val maxSide = max(bounds.outWidth, bounds.outHeight)
                while (maxSide / sample > 1024) sample *= 2
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeFile(path, opts)
            }
        } catch (t: Throwable) {
            Diag.error(
                ErrorCodes.STICKER_LOAD,
                "StickerCache",
                "Failed to decode custom sticker '$path'",
                t
            )
            null
        }
        synchronized(cache) {
            cache[path] = decoded
            if (decoded == null && failed.add(path)) {
                Diag.warn(
                    ErrorCodes.STICKER_LOAD,
                    "StickerCache",
                    "Custom sticker missing or unreadable: $path"
                )
            }
        }
        return decoded
    }

    fun clear() {
        synchronized(cache) {
            cache.clear()
            failed.clear()
        }
    }
}

object OverlayRenderer {

    private val typefaceCache = HashMap<String, Typeface>()
    private val textLayoutCache = HashMap<String, Pair<List<String>, Float>>()

    data class AnimState(
        val visible: Boolean,
        val alpha: Float,
        val scale: Float,
        val dx: Float,
        val dy: Float
    )

    private class MutableAnim(val alpha: Float = 1f, val scale: Float = 1f, val dx: Float = 0f, val dy: Float = 0f)
    private class AnimBuilder(var alpha: Float = 1f, var scale: Float = 1f, var dx: Float = 0f, var dy: Float = 0f)

    private fun typeface(font: String, bold: Boolean): Typeface {
        val key = "$font:$bold"
        return synchronized(typefaceCache) {
            typefaceCache.getOrPut(key) {
                val family = when (font) {
                    Fonts.SANS -> "sans-serif"
                    Fonts.SERIF -> "serif"
                    Fonts.MONO -> "monospace"
                    else -> "sans-serif-condensed"
                }
                Typeface.create(family, if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
        }
    }

    private fun easeOutCubic(p: Float): Float {
        val q = p.coerceIn(0f, 1f)
        val inv = 1f - q
        return 1f - inv * inv * inv
    }

    private fun easeOutBack(p: Float): Float {
        val q = p.coerceIn(0f, 1f)
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val x = q - 1f
        return 1f + c3 * x * x * x + c1 * x * x
    }

    private fun applyAnim(kind: String, p: Float, w: Int, h: Int, a: AnimBuilder) {
        val eased = easeOutCubic(p)
        val remaining = 1f - eased
        when (kind) {
            Animations.FADE -> a.alpha *= eased
            Animations.POP -> {
                a.scale *= 0.25f + 0.75f * easeOutBack(p)
                a.alpha *= min(1f, p * 1.6f)
            }
            Animations.SLIDE_LEFT -> a.dx -= remaining * w * 0.32f
            Animations.SLIDE_RIGHT -> a.dx += remaining * w * 0.32f
            Animations.SLIDE_UP -> a.dy += remaining * h * 0.28f
            Animations.SLIDE_DOWN -> a.dy -= remaining * h * 0.28f
            Animations.ZOOM -> {
                a.scale *= 1.5f - 0.5f * eased
                a.alpha *= eased
            }
            Animations.BOUNCE -> a.scale *= 0.4f + 0.6f * easeOutBack(p)
            else -> {}
        }
    }

    fun animationState(item: OverlayItem, timeMs: Long?, w: Int, h: Int): AnimState {
        if (timeMs == null) return AnimState(true, 1f, 1f, 0f, 0f)
        val active = timeMs >= item.startMs && (item.endMs == Long.MAX_VALUE || timeMs <= item.endMs)
        if (!active) return AnimState(false, 0f, 1f, 0f, 0f)
        val a = AnimBuilder()
        val dur = item.animDurationMs.coerceAtLeast(50L)
        val tIn = timeMs - item.startMs
        if (item.animIn != Animations.NONE && tIn < dur) {
            applyAnim(item.animIn, (tIn.toFloat() / dur).coerceIn(0f, 1f), w, h, a)
        }
        if (item.endMs != Long.MAX_VALUE && item.animOut != Animations.NONE) {
            val tOut = item.endMs - timeMs
            if (tOut < dur) {
                applyAnim(item.animOut, (tOut.toFloat() / dur).coerceIn(0f, 1f), w, h, a)
            }
        }
        return AnimState(true, a.alpha.coerceIn(0f, 1f), a.scale.coerceAtLeast(0.01f), a.dx, a.dy)
    }

    private fun colorAlpha(color: Long, item: OverlayItem, animAlpha: Float): Int {
        val base = ((color ushr 24) and 0xFF) / 255f
        return ColorUtils.withAlpha(color, base * item.opacity * animAlpha)
    }

    fun draw(
        canvas: Canvas,
        w: Int,
        h: Int,
        items: List<OverlayItem>,
        timeMs: Long?,
        filter: FilterSettings,
        drawVignette: Boolean = true,
        selectionId: String? = null,
        clearCanvas: Boolean = false
    ) {
        if (w <= 0 || h <= 0) return
        if (clearCanvas) canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
        if (drawVignette && filter.vignette > 0.001f) {
            drawVignette(canvas, w, h, filter.vignette)
        }
        for (item in items) {
            drawItem(canvas, w, h, item, timeMs)
        }
        if (selectionId != null) {
            val selected = items.firstOrNull { it.id == selectionId }
            if (selected != null) {
                val state = animationState(selected, timeMs, w, h)
                if (state.visible) drawSelection(canvas, w, h, selected)
            }
        }
    }

    private fun drawVignette(canvas: Canvas, w: Int, h: Int, amount: Float) {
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
    }

    private fun drawItem(canvas: Canvas, w: Int, h: Int, item: OverlayItem, timeMs: Long?) {
        val state = animationState(item, timeMs, w, h)
        if (!state.visible) return
        val minDim = min(w, h).toFloat()
        val cx = item.x * w + state.dx
        val cy = item.y * h + state.dy
        val alpha = state.alpha.coerceIn(0f, 1f)
        canvas.save()
        canvas.rotate(item.rotation, cx, cy)
        when (item.kind) {
            OverlayKind.TEXT -> {
                if (item.style == TextStyles.BADGE) {
                    drawBadgeText(canvas, item, cx, cy, minDim, state.scale, alpha)
                } else {
                    drawStyledText(canvas, item, cx, cy, minDim, state.scale, alpha)
                }
            }
            OverlayKind.EMOJI -> drawEmoji(canvas, item, cx, cy, minDim, state.scale, alpha)
            OverlayKind.STICKER -> drawSticker(canvas, item, cx, cy, minDim, state.scale, alpha)
            OverlayKind.IMAGE -> drawImageLayer(canvas, item, cx, cy, minDim, state.scale, alpha)
            else -> {}
        }
        canvas.restore()
    }

    private fun linesFor(item: OverlayItem): List<String> {
        val raw = if (item.text.isEmpty()) " " else item.text
        return raw.split("\n").map { line ->
            if (item.uppercase) line.uppercase() else line
        }.ifEmpty { listOf(" ") }
    }

    private fun drawBadgeText(
        canvas: Canvas,
        item: OverlayItem,
        cx: Float,
        cy: Float,
        minDim: Float,
        scale: Float,
        animAlpha: Float
    ) {
        val diameter = (item.size * minDim * scale).coerceAtLeast(8f)
        val radius = diameter / 2f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        fillPaint.style = Paint.Style.FILL
        fillPaint.color = colorAlpha(item.accentColor, item, animAlpha * 0.88f)
        canvas.drawCircle(cx, cy, radius, fillPaint)

        val ringWidth = diameter * 0.032f
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        ringPaint.style = Paint.Style.STROKE
        ringPaint.strokeWidth = ringWidth
        ringPaint.color = colorAlpha(item.ringColor, item, animAlpha * 0.94f)
        canvas.drawCircle(cx, cy, (radius - ringWidth * 0.9f).coerceAtLeast(1f), ringPaint)

        val lines = linesFor(item)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        textPaint.typeface = typeface(item.font, item.bold)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = colorAlpha(item.textColor, item, animAlpha)
        textPaint.letterSpacing = 0.02f
        if (item.shadow) {
            textPaint.setShadowLayer(max(2f, diameter * 0.012f), 0f, diameter * 0.008f, 0x99000000.toInt())
        }

        var textSize = diameter * 0.19f
        var guard = 0
        while (textSize > 7f && guard < 80) {
            textPaint.textSize = textSize
            val maxWidth = lines.maxOf { textPaint.measureText(it) }
            val lineHeight = textSize * 1.05f
            val underlineExtra = if (item.underline) textSize * 0.26f else 0f
            val totalHeight = lineHeight * lines.size + underlineExtra
            if (maxWidth <= diameter * 0.76f && totalHeight <= diameter * 0.66f) break
            textSize *= 0.94f
            guard++
        }
        textPaint.textSize = textSize
        val lineHeight = textSize * 1.05f
        val underlineGap = if (item.underline) textSize * 0.16f else 0f
        val underlineStroke = if (item.underline) max(2f, textSize * 0.055f) else 0f
        val totalHeight = lineHeight * lines.size + underlineGap + underlineStroke
        val top = cy - totalHeight / 2f
        val fm = textPaint.fontMetrics
        val glyphHeight = fm.descent - fm.ascent
        for ((index, line) in lines.withIndex()) {
            val baseline = top + index * lineHeight + (lineHeight - glyphHeight) / 2f - fm.ascent
            canvas.drawText(line, cx, baseline, textPaint)
        }
        if (item.underline) {
            val underlineY = top + lineHeight * lines.size + underlineGap + underlineStroke / 2f
            val lastWidth = textPaint.measureText(lines.last())
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
            linePaint.style = Paint.Style.STROKE
            linePaint.strokeCap = Paint.Cap.ROUND
            linePaint.strokeWidth = underlineStroke
            linePaint.color = colorAlpha(item.textColor, item, animAlpha)
            val half = max(lastWidth * 0.48f, textSize * 0.5f)
            canvas.drawLine(cx - half, underlineY, cx + half, underlineY, linePaint)
        }
    }

    private fun drawStyledText(
        canvas: Canvas,
        item: OverlayItem,
        cx: Float,
        cy: Float,
        minDim: Float,
        scale: Float,
        animAlpha: Float
    ) {
        val lines = linesFor(item)
        val textSize = (item.size * minDim * 0.52f * scale).coerceAtLeast(6f)
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        basePaint.typeface = typeface(item.font, item.bold)
        basePaint.textAlign = Paint.Align.CENTER
        basePaint.textSize = textSize
        basePaint.letterSpacing = 0.01f

        val lineHeight = textSize * 1.12f
        val totalHeight = lineHeight * lines.size
        val maxWidth = lines.maxOf { basePaint.measureText(it) }
        val pad = textSize * 0.32f

        if (item.style == TextStyles.HIGHLIGHT || item.style == TextStyles.BLOCK) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            bgPaint.style = Paint.Style.FILL
            val bgColor = if (item.style == TextStyles.BLOCK) {
                colorAlpha(item.accentColor, item, animAlpha)
            } else {
                colorAlpha(item.accentColor, item, animAlpha * 0.72f)
            }
            bgPaint.color = bgColor
            val rectW = maxWidth + pad * 2f
            val rectH = totalHeight + pad * 1.4f
            val rect = RectF(cx - rectW / 2f, cy - rectH / 2f, cx + rectW / 2f, cy + rectH / 2f)
            val corner = textSize * 0.28f
            canvas.drawRoundRect(rect, corner, corner, bgPaint)
            if (item.style == TextStyles.BLOCK) {
                val border = Paint(Paint.ANTI_ALIAS_FLAG)
                border.style = Paint.Style.STROKE
                border.strokeWidth = max(2f, textSize * 0.06f)
                border.color = colorAlpha(item.ringColor, item, animAlpha)
                canvas.drawRoundRect(rect, corner, corner, border)
            }
        }

        val top = cy - totalHeight / 2f
        val fm = basePaint.fontMetrics
        val glyphHeight = fm.descent - fm.ascent

        fun baselineFor(index: Int): Float =
            top + index * lineHeight + (lineHeight - glyphHeight) / 2f - fm.ascent

        when (item.style) {
            TextStyles.OUTLINE -> {
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG)
                strokePaint.typeface = basePaint.typeface
                strokePaint.textAlign = Paint.Align.CENTER
                strokePaint.textSize = textSize
                strokePaint.letterSpacing = 0.01f
                strokePaint.style = Paint.Style.STROKE
                strokePaint.strokeJoin = Paint.Join.ROUND
                strokePaint.strokeWidth = max(2f, textSize * 0.12f)
                strokePaint.color = colorAlpha(item.ringColor, item, animAlpha)
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                fillPaint.typeface = basePaint.typeface
                fillPaint.textAlign = Paint.Align.CENTER
                fillPaint.textSize = textSize
                fillPaint.letterSpacing = 0.01f
                fillPaint.color = colorAlpha(item.textColor, item, animAlpha)
                for ((index, line) in lines.withIndex()) {
                    val baseline = baselineFor(index)
                    canvas.drawText(line, cx, baseline, strokePaint)
                    canvas.drawText(line, cx, baseline, fillPaint)
                }
            }
            TextStyles.NEON -> {
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                glowPaint.typeface = basePaint.typeface
                glowPaint.textAlign = Paint.Align.CENTER
                glowPaint.textSize = textSize
                glowPaint.letterSpacing = 0.01f
                glowPaint.color = colorAlpha(item.accentColor, item, animAlpha)
                glowPaint.maskFilter = BlurMaskFilter(max(2f, textSize * 0.22f), BlurMaskFilter.Blur.NORMAL)
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                fillPaint.typeface = basePaint.typeface
                fillPaint.textAlign = Paint.Align.CENTER
                fillPaint.textSize = textSize
                fillPaint.letterSpacing = 0.01f
                fillPaint.color = colorAlpha(item.textColor, item, animAlpha)
                for ((index, line) in lines.withIndex()) {
                    val baseline = baselineFor(index)
                    canvas.drawText(line, cx, baseline, glowPaint)
                    canvas.drawText(line, cx, baseline, glowPaint)
                    canvas.drawText(line, cx, baseline, fillPaint)
                }
            }
            else -> {
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                fillPaint.typeface = basePaint.typeface
                fillPaint.textAlign = Paint.Align.CENTER
                fillPaint.textSize = textSize
                fillPaint.letterSpacing = 0.01f
                fillPaint.color = colorAlpha(item.textColor, item, animAlpha)
                if (item.shadow) {
                    fillPaint.setShadowLayer(
                        max(2f, textSize * 0.1f),
                        textSize * 0.04f,
                        textSize * 0.06f,
                        colorAlpha(item.ringColor, item, animAlpha * 0.85f)
                    )
                }
                for ((index, line) in lines.withIndex()) {
                    canvas.drawText(line, cx, baselineFor(index), fillPaint)
                }
            }
        }

        if (item.underline) {
            val underlineY = top + totalHeight + textSize * 0.06f
            val lastWidth = basePaint.measureText(lines.last())
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
            linePaint.style = Paint.Style.STROKE
            linePaint.strokeCap = Paint.Cap.ROUND
            linePaint.strokeWidth = max(2f, textSize * 0.07f)
            linePaint.color = colorAlpha(item.textColor, item, animAlpha)
            canvas.drawLine(cx - lastWidth / 2f, underlineY, cx + lastWidth / 2f, underlineY, linePaint)
        }
    }

    private fun drawEmoji(
        canvas: Canvas,
        item: OverlayItem,
        cx: Float,
        cy: Float,
        minDim: Float,
        scale: Float,
        animAlpha: Float
    ) {
        val text = if (item.text.isBlank()) "\uD83D\uDE00" else item.text
        val textSize = (item.size * minDim * scale).coerceAtLeast(6f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = textSize
        paint.color = colorAlpha(item.textColor, item, animAlpha)
        paint.typeface = Typeface.DEFAULT
        val fm = paint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, cx, baseline, paint)
    }

    private fun drawSticker(
        canvas: Canvas,
        item: OverlayItem,
        cx: Float,
        cy: Float,
        minDim: Float,
        scale: Float,
        animAlpha: Float
    ) {
        val s = (item.size * minDim * scale).coerceAtLeast(8f)
        if (item.stickerPath.isNotBlank()) {
            val bmp = StickerCache.load(item.stickerPath)
            if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                val baseW = s
                val baseH = s * bmp.height.toFloat() / bmp.width.toFloat()
                val dst = RectF(cx - baseW / 2f, cy - baseH / 2f, cx + baseW / 2f, cy + baseH / 2f)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                paint.alpha = (item.opacity * animAlpha * (((item.textColor ushr 24) and 0xFF) / 255f) * 255f)
                    .toInt().coerceIn(0, 255)
                canvas.drawBitmap(bmp, null, dst, paint)
                return
            }
        }
        when (item.builtinSticker.ifBlank { StickerIds.STAR }) {
            StickerIds.STAR -> drawStar(canvas, item, cx, cy, s, animAlpha)
            StickerIds.HEART -> drawHeart(canvas, item, cx, cy, s, animAlpha)
            StickerIds.ARROW -> drawArrow(canvas, item, cx, cy, s, animAlpha)
            StickerIds.BUBBLE -> drawBubble(canvas, item, cx, cy, s, animAlpha)
            StickerIds.SPARKLE -> drawSparkles(canvas, item, cx, cy, s, animAlpha)
            StickerIds.BURST -> drawBurst(canvas, item, cx, cy, s, animAlpha)
            StickerIds.RING -> drawRing(canvas, item, cx, cy, s, animAlpha)
            else -> drawStar(canvas, item, cx, cy, s, animAlpha)
        }
    }

    private fun drawImageLayer(
        canvas: Canvas,
        item: OverlayItem,
        cx: Float,
        cy: Float,
        minDim: Float,
        scale: Float,
        animAlpha: Float
    ) {
        val s = (item.size * minDim * scale).coerceAtLeast(8f)
        val bmp = StickerCache.load(item.stickerPath)
        if (bmp != null && bmp.width > 0 && bmp.height > 0) {
            val baseW = s
            val baseH = s * bmp.height.toFloat() / bmp.width.toFloat()
            val dst = RectF(cx - baseW / 2f, cy - baseH / 2f, cx + baseW / 2f, cy + baseH / 2f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val baseAlpha = (((item.textColor ushr 24) and 0xFF) / 255f)
            paint.alpha = (item.opacity * animAlpha * baseAlpha * 255f).toInt().coerceIn(0, 255)
            canvas.drawBitmap(bmp, null, dst, paint)
        } else {
            val rect = RectF(cx - s / 2f, cy - s / 2f, cx + s / 2f, cy + s / 2f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.style = Paint.Style.FILL
            paint.color = colorAlpha(item.accentColor, item, animAlpha * 0.35f)
            canvas.drawRoundRect(rect, s * 0.08f, s * 0.08f, paint)
            val border = Paint(Paint.ANTI_ALIAS_FLAG)
            border.style = Paint.Style.STROKE
            border.strokeWidth = max(2f, s * 0.03f)
            border.color = colorAlpha(item.ringColor, item, animAlpha)
            canvas.drawRoundRect(rect, s * 0.08f, s * 0.08f, border)
        }
    }

    private fun stickerFillPaint(item: OverlayItem, a: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = colorAlpha(item.accentColor, item, a)
    }

    private fun stickerStrokePaint(item: OverlayItem, a: Float, width: Float): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            strokeWidth = width
            color = colorAlpha(item.ringColor, item, a)
        }

    private fun drawStar(canvas: Canvas, item: OverlayItem, cx: Float, cy: Float, s: Float, a: Float) {
        val r = s / 2f
        val path = Path()
        for (i in 0 until 10) {
            val angle = Math.toRadians((-90 + i * 36).toDouble())
            val radius = if (i % 2 == 0) r else r * 0.45f
            val x = cx + (cos(angle) * radius).toFloat()
            val y = cy + (sin(angle) * radius).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, stickerFillPaint(item, a))
        canvas.drawPath(path, stickerStrokePaint(item, a, max(2f, s * 0.045f)))
    }

    private fun drawHeart(canvas: Canvas, item: OverlayItem, cx: Float, cy: Float, s: Float, a: Float) {
        val path = Path()
        val w = s
        val h = s
        val left = cx - w / 2f
        val top = cy - h / 2f
        path.moveTo(cx, top + h * 0.28f)
        path.cubicTo(
            cx - w * 0.05f, top + h * 0.05f,
            left + w * 0.02f, top + h * 0.12f,
            left + w * 0.08f, top + h * 0.38f
        )
        path.cubicTo(
            left + w * 0.12f, top + h * 0.58f,
            cx - w * 0.12f, top + h * 0.72f,
            cx, top + h * 0.95f
        )
        path.cubicTo(
            cx + w * 0.12f, top + h * 0.72f,
            left + w * 0.88f, top + h * 0.58f,
            left + w * 0.92f, top + h * 0.38f
        )
        path.cubicTo(
            left + w * 0.98f, top + h * 0.12f,
            cx + w * 0.05f, top + h * 0.05f,
            cx, top + h * 0.28f
        )
        path.close()
        canvas.drawPath(path, stickerFillPaint(item, a))
        canvas.drawPath(path, stickerStrokePaint(item, a, max(2f, s * 0.045f)))
    }

    private fun drawArrow(canvas: Canvas, item: OverlayItem, cx: Float, cy: Float, s: Float, a: Float) {
        val path = Path()
        val left = cx - s * 0.46f
        val right = cx + s * 0.46f
        val shaftTop = cy - s * 0.13f
        val shaftBottom = cy + s * 0.13f
        val headMid = cy
        path.moveTo(left, shaftTop)
        path.lineTo(cx + s * 0.10f, shaftTop)
        path.lineTo(cx + s * 0.10f, cy - s * 0.36f)
        path.lineTo(right, headMid)
        path.lineTo(cx + s * 0.10f, cy + s * 0.36f)
        path.lineTo(cx + s * 0.10f, shaftBottom)
        path.lineTo(left, shaftBottom)
        path.close()
        canvas.drawPath(path, stickerFillPaint(item, a))
        canvas.drawPath(path, stickerStrokePaint(item, a, max(2f, s * 0.045f)))
    }

    private fun drawBubble(canvas: Canvas, item: OverlayItem, cx: Float, cy: Float, s: Float, a: Float) {
        val rect = RectF(cx - s * 0.48f, cy - s * 0.42f, cx + s * 0.48f, cy + s * 0.24f)
        val radius = s * 0.16f
        canvas.drawRoundRect(rect, radius, radius, stickerFillPaint(item, a))
        canvas.drawRoundRect(rect, radius, radius, stickerStrokePaint(item, a, max(2f, s * 0.04f)))
        val tail = Path()
        tail.moveTo(cx - s * 0.20f, rect.bottom - s * 0.02f)
        tail.lineTo(cx - s * 0.32f, cy + s * 0.46f)
        tail.lineTo(cx + s * 0.02f, rect.bottom - s * 0.02f)
        tail.close()
        canvas.drawPath(tail, stickerFillPaint(item, a))
        canvas.drawPath(tail, stickerStrokePaint(item, a, max(2f, s * 0.04f)))
        drawCenteredLabel(canvas, item, item.text.ifBlank { "Hello!" }, cx, rect.centerY(), s * 0.19f, rect, a)
    }

    private fun drawSparkles(canvas: Canvas, item: OverlayItem, cx: Float, cy: Float, s: Float, a: Float) {
        drawSparkleShape(canvas, item, cx - s * 0.08f, cy + s * 0.04f, s * 0.46f, a)
        drawSparkleShape(canvas, item, cx + s * 0.28f, cy - s * 0.26f, s * 0.28f, a)
        drawSparkleShape(canvas, item, cx + s * 0.18f, cy + s * 0.32f, s * 0.20f, a)
    }

    private fun drawSparkleShape(canvas: Canvas, item: OverlayItem, cx: Float, cy: Float, r: Float, a: Float) {
        val path = Path()
        val inner = r * 0.22f
        path.moveTo(cx, cy - r)
        path.quadTo(cx + inner, cy - inner, cx + r, cy)
        path.quadTo(cx + inner, cy + inner, cx, cy + r)
        path.quadTo(cx - inner, cy + inner, cx - r, cy)
        path.quadTo(cx - inner, cy - inner, cx, cy - r)
        path.close()
        canvas.drawPath(path, stickerFillPaint(item, a))
        canvas.drawPath(path, stickerStrokePaint(item, a, max(1.5f, r * 0.08f)))
    }

    private fun drawBurst(canvas: Canvas, item: OverlayItem, cx: Float, cy: Float, s: Float, a: Float) {
        val path = Path()
        val points = 16
        val outer = s / 2f
        val inner = s * 0.37f
        for (i in 0 until points * 2) {
            val angle = Math.toRadians((-90 + i * (180.0 / points)).toDouble())
            val radius = if (i % 2 == 0) outer else inner
            val x = cx + (cos(angle) * radius).toFloat()
            val y = cy + (sin(angle) * radius).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, stickerFillPaint(item, a))
        canvas.drawPath(path, stickerStrokePaint(item, a, max(2f, s * 0.04f)))
        val rect = RectF(cx - s * 0.34f, cy - s * 0.3f, cx + s * 0.34f, cy + s * 0.3f)
        drawCenteredLabel(canvas, item, item.text.ifBlank { "NEW" }, cx, cy, s * 0.19f, rect, a)
    }

    private fun drawRing(canvas: Canvas, item: OverlayItem, cx: Float, cy: Float, s: Float, a: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.12f
        p.color = colorAlpha(item.accentColor, item, a)
        canvas.drawCircle(cx, cy, s * 0.39f, p)
        val inner = Paint(Paint.ANTI_ALIAS_FLAG)
        inner.style = Paint.Style.STROKE
        inner.strokeWidth = max(2f, s * 0.035f)
        inner.color = colorAlpha(item.ringColor, item, a)
        canvas.drawCircle(cx, cy, s * 0.26f, inner)
    }

    private fun drawCenteredLabel(
        canvas: Canvas,
        item: OverlayItem,
        text: String,
        cx: Float,
        cy: Float,
        size: Float,
        bounds: RectF,
        a: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.typeface = typeface(Fonts.CONDENSED, true)
        paint.textAlign = Paint.Align.CENTER
        paint.color = colorAlpha(item.textColor, item, a)
        var ts = size
        paint.textSize = ts
        val maxWidth = bounds.width() * 0.86f
        var guard = 0
        while (paint.measureText(text) > maxWidth && ts > 6f && guard < 40) {
            ts *= 0.92f
            paint.textSize = ts
            guard++
        }
        val fm = paint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, cx, baseline, paint)
    }

    // ----- bounds, hit testing, selection -----

    fun bounds(item: OverlayItem, w: Int, h: Int): RectF {
        val minDim = min(w, h).toFloat()
        val cx = item.x * w
        val cy = item.y * h
        return when (item.kind) {
            OverlayKind.TEXT -> {
                if (item.style == TextStyles.BADGE) {
                    val d = item.size * minDim
                    RectF(cx - d / 2f, cy - d / 2f, cx + d / 2f, cy + d / 2f)
                } else {
                    val lines = linesFor(item)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                    paint.typeface = typeface(item.font, item.bold)
                    val ts = item.size * minDim * 0.52f
                    paint.textSize = ts
                    paint.letterSpacing = 0.01f
                    val maxWidth = lines.maxOf { paint.measureText(it) }
                    val totalHeight = ts * 1.12f * lines.size
                    val pad = if (item.style == TextStyles.HIGHLIGHT || item.style == TextStyles.BLOCK) {
                        ts * 0.32f
                    } else {
                        ts * 0.12f
                    }
                    val halfW = maxWidth / 2f + pad
                    val halfH = totalHeight / 2f + pad
                    RectF(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
                }
            }
            OverlayKind.EMOJI -> {
                val d = item.size * minDim
                RectF(cx - d / 2f, cy - d / 2f, cx + d / 2f, cy + d / 2f)
            }
            OverlayKind.STICKER, OverlayKind.IMAGE -> {
                val s = item.size * minDim
                if (item.stickerPath.isNotBlank()) {
                    val bmp = StickerCache.load(item.stickerPath)
                    if (bmp != null && bmp.width > 0) {
                        val bh = s * bmp.height.toFloat() / bmp.width.toFloat()
                        RectF(cx - s / 2f, cy - bh / 2f, cx + s / 2f, cy + bh / 2f)
                    } else {
                        RectF(cx - s / 2f, cy - s / 2f, cx + s / 2f, cy + s / 2f)
                    }
                } else {
                    RectF(cx - s / 2f, cy - s / 2f, cx + s / 2f, cy + s / 2f)
                }
            }
            else -> RectF(cx, cy, cx, cy)
        }
    }

    fun hitTest(
        items: List<OverlayItem>,
        w: Int,
        h: Int,
        px: Float,
        py: Float,
        timeMs: Long?
    ): OverlayItem? {
        if (w <= 0 || h <= 0) return null
        val pad = max(w, h) * 0.012f
        for (item in items.asReversed()) {
            val state = animationState(item, timeMs, w, h)
            if (!state.visible) continue
            val bounds = bounds(item, w, h)
            bounds.inset(-pad, -pad)
            val cx = item.x * w + state.dx
            val cy = item.y * h + state.dy
            val rad = Math.toRadians((-item.rotation).toDouble())
            val dx = px - cx
            val dy = py - cy
            val localX = cx + (dx * cos(rad) - dy * sin(rad)).toFloat()
            val localY = cy + (dx * sin(rad) + dy * cos(rad)).toFloat()
            if (bounds.contains(localX, localY)) return item
        }
        return null
    }

    private fun drawSelection(canvas: Canvas, w: Int, h: Int, item: OverlayItem) {
        val bounds = bounds(item, w, h)
        val cx = item.x * w
        val cy = item.y * h
        val minDim = min(w, h).toFloat()
        val stroke = max(2f, minDim * 0.0035f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.color = 0xFF4DD0E1.toInt()
        paint.pathEffect = DashPathEffect(floatArrayOf(stroke * 4f, stroke * 2.5f), 0f)
        val margin = stroke * 2.5f
        val rect = RectF(bounds.left - margin, bounds.top - margin, bounds.right + margin, bounds.bottom + margin)
        val corner = max(stroke * 3f, min(rect.width(), rect.height()) * 0.08f)
        canvas.save()
        canvas.rotate(item.rotation, cx, cy)
        canvas.drawRoundRect(rect, corner, corner, paint)
        val handle = Paint(Paint.ANTI_ALIAS_FLAG)
        handle.style = Paint.Style.FILL
        handle.color = 0xFFFFFFFF.toInt()
        val handleStroke = Paint(Paint.ANTI_ALIAS_FLAG)
        handleStroke.style = Paint.Style.STROKE
        handleStroke.strokeWidth = stroke
        handleStroke.color = 0xFF4DD0E1.toInt()
        val handleRadius = max(stroke * 2.6f, minDim * 0.011f)
        val corners = floatArrayOf(
            rect.left, rect.top,
            rect.right, rect.top,
            rect.left, rect.bottom,
            rect.right, rect.bottom
        )
        for (i in 0 until 4) {
            val hx = corners[i * 2]
            val hy = corners[i * 2 + 1]
            canvas.drawCircle(hx, hy, handleRadius, handle)
            canvas.drawCircle(hx, hy, handleRadius, handleStroke)
        }
        canvas.restore()
    }

    // ----- bitmap render (export / GIF) -----

    fun renderToBitmap(
        base: Bitmap,
        filter: FilterSettings,
        items: List<OverlayItem>,
        timeMs: Long? = null
    ): Bitmap {
        val out = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(base, 0f, 0f, null)
        draw(canvas, base.width, base.height, items, timeMs, filter)
        return out
    }

    fun describe(item: OverlayItem): String {
        return when (item.kind) {
            OverlayKind.TEXT -> "Text \"${item.text.replace("\n", " ").take(18)}\" (${item.style})"
            OverlayKind.EMOJI -> "Emoji ${item.text}"
            OverlayKind.IMAGE -> "Image layer ${item.stickerPath.substringAfterLast('/').ifBlank { "(missing)" }}"
            else -> "Sticker ${item.stickerPath.ifBlank { item.builtinSticker }}"
        }
    }

    fun formatTime(ms: Long): String {
        val safe = if (ms == Long.MAX_VALUE) -1L else ms.coerceAtLeast(0L)
        if (safe < 0) return "end"
        val totalSec = safe / 1000
        val minutes = totalSec / 60
        val seconds = totalSec % 60
        val tenths = (safe % 1000) / 100
        return if (minutes > 0) String.format("%d:%02d.%d", minutes, seconds, tenths)
        else String.format("%d.%ds", seconds, tenths)
    }

    fun unusedRect(): Rect = Rect()
}

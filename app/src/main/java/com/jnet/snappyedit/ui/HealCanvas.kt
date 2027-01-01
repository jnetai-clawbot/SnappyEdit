package com.jnet.snappyedit.ui

import android.graphics.Bitmap
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.jnet.snappyedit.model.HealSpot
import kotlin.math.hypot

/**
 * Touch-up canvas: shows the photo and filled healing spot circles, and lets the user tap or drag
 * with one finger to paint blemish-removal spots. Two-finger pinch zooms/pans the view for fine
 * detail work; view zoom is only a preview aid and is reset before export.
 */
@Composable
fun HealCanvas(
    bitmap: Bitmap?,
    spots: List<HealSpot>,
    brushRadius: Float,
    viewScale: Float,
    viewOffset: Offset,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 1f,
    onViewChange: (Float, Offset) -> Unit,
    onAddSpot: (Float, Float, Float) -> Unit
) {
    var canvasPx by remember { mutableStateOf(IntSize(0, 0)) }
    val currentRadius by rememberUpdatedState(brushRadius)
    val currentBitmap by rememberUpdatedState(bitmap)
    val currentScale by rememberUpdatedState(viewScale)
    val currentOffset by rememberUpdatedState(viewOffset)
    val currentOnViewChange by rememberUpdatedState(onViewChange)
    val currentOnAdd by rememberUpdatedState(onAddSpot)

    fun toContent(pos: Offset, w: Float, h: Float): Offset {
        val cx = w / 2f
        val cy = h / 2f
        val scale = currentScale.coerceAtLeast(0.1f)
        return Offset(
            (pos.x - cx - currentOffset.x) / scale + cx,
            (pos.y - cy - currentOffset.y) / scale + cy
        )
    }

    Canvas(
        modifier = modifier
            .aspectRatio(aspectRatio.coerceIn(0.05f, 20f))
            .onSizeChanged { canvasPx = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = canvasPx.width.toFloat()
                    val h = canvasPx.height.toFloat()
                    if (w <= 0f || h <= 0f) return@awaitEachGesture
                    val touchSlop = viewConfiguration.touchSlop
                    val r = currentRadius.coerceIn(0.004f, 0.25f)
                    val minDim = minOf(w, h)
                    val stepPx = (r * minDim * 0.55f).coerceAtLeast(4f)
                    val downContent = toContent(down.position, w, h)
                    var lastContent = downContent
                    var painting = false
                    var multi = false
                    var maxMove = 0f

                    fun addContentSpot(content: Offset) {
                        if (content.x !in 0f..w || content.y !in 0f..h) return
                        currentOnAdd(
                            (content.x / w).coerceIn(0f, 1f),
                            (content.y / h).coerceIn(0f, 1f),
                            r
                        )
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) {
                            multi = true
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid()
                            val scale = currentScale
                            val offset = currentOffset
                            val newScale = (scale * zoom).coerceIn(1f, 8f)
                            if (newScale <= 1.0001f) {
                                currentOnViewChange(1f, Offset.Zero)
                            } else {
                                val factor = newScale / scale
                                val cx = w / 2f
                                val cy = h / 2f
                                val dx = centroid.x - cx
                                val dy = centroid.y - cy
                                val ox = dx - (dx - offset.x) * factor + pan.x
                                val oy = dy - (dy - offset.y) * factor + pan.y
                                val maxX = (newScale - 1f) * w / 2f
                                val maxY = (newScale - 1f) * h / 2f
                                currentOnViewChange(
                                    newScale,
                                    Offset(ox.coerceIn(-maxX, maxX), oy.coerceIn(-maxY, maxY))
                                )
                            }
                            event.changes.forEach { it.consume() }
                            maxMove = Float.MAX_VALUE
                        } else {
                            val change = pressed[0]
                            if (!multi) {
                                val content = toContent(change.position, w, h)
                                val movedFromDown = (change.position - down.position).getDistance()
                                if (!painting && movedFromDown > touchSlop) {
                                    painting = true
                                    addContentSpot(downContent)
                                    lastContent = downContent
                                }
                                if (painting) {
                                    var dist = hypot(content.x - lastContent.x, content.y - lastContent.y)
                                    var guard = 0
                                    while (dist >= stepPx && guard < 200) {
                                        val t = stepPx / dist
                                        lastContent = Offset(
                                            lastContent.x + (content.x - lastContent.x) * t,
                                            lastContent.y + (content.y - lastContent.y) * t
                                        )
                                        addContentSpot(lastContent)
                                        dist = hypot(content.x - lastContent.x, content.y - lastContent.y)
                                        guard++
                                    }
                                }
                                if (movedFromDown > maxMove) maxMove = movedFromDown
                                change.consume()
                            }
                        }
                    }

                    if (!multi && !painting && maxMove < touchSlop) {
                        // Simple tap adds one heal spot at the touched point.
                        addContentSpot(downContent)
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.save()
            native.translate(viewOffset.x, viewOffset.y)
            native.scale(viewScale.coerceAtLeast(0.1f), viewScale.coerceAtLeast(0.1f), w / 2f, h / 2f)
            val bmp = currentBitmap
            if (bmp != null && !bmp.isRecycled) {
                val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
                native.drawBitmap(bmp, null, RectF(0f, 0f, w, h), paint)
            }
            native.restore()
        }
        // Draw existing heal spots as filled circles (rotated/zoomed with the view)
        for (spot in spots) {
            val cx = spot.x.coerceIn(0f, 1f) * w
            val cy = spot.y.coerceIn(0f, 1f) * h
            val radius = (spot.radius * minDim).coerceAtLeast(2f)
            val center = viewTransform(Offset(cx, cy), w, h, viewScale, viewOffset)
            val screenRadius = radius * viewScale.coerceAtLeast(0.1f)
            drawCircle(
                color = Color(0xFFFF6B9D).copy(alpha = 0.42f),
                radius = screenRadius,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = screenRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
        // Brush size preview in the top-right corner (filled circle)
        val brushRadiusPx = (brushRadius * minDim).coerceAtLeast(3f)
        val previewCenter = Offset(
            w - (brushRadiusPx * 1.5f) - 10.dp.toPx(),
            10.dp.toPx() + brushRadiusPx * 1.5f
        )
        drawCircle(
            color = Color(0xFF4DD0E1).copy(alpha = 0.38f),
            radius = brushRadiusPx,
            center = previewCenter
        )
        drawCircle(
            color = Color(0xFF4DD0E1).copy(alpha = 0.9f),
            radius = brushRadiusPx,
            center = previewCenter,
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}

private fun viewTransform(point: Offset, w: Float, h: Float, scale: Float, offset: Offset): Offset {
    val cx = w / 2f
    val cy = h / 2f
    val s = scale.coerceAtLeast(0.1f)
    return Offset(
        cx + (point.x - cx) * s + offset.x,
        cy + (point.y - cy) * s + offset.y
    )
}

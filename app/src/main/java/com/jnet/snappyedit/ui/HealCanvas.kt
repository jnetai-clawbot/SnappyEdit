package com.jnet.snappyedit.ui

import android.graphics.Bitmap
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
 * Touch-up canvas: shows the photo and existing healing spots (circles) and lets the user tap or
 * drag to paint new blemish-removal spots. Painting adds spots spaced along the drag path so a
 * stroke heals an elongated blemish continuously.
 */
@Composable
fun HealCanvas(
    bitmap: Bitmap?,
    spots: List<HealSpot>,
    brushRadius: Float,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 1f,
    onAddSpot: (Float, Float, Float) -> Unit
) {
    var canvasPx by remember { mutableStateOf(IntSize(0, 0)) }
    val currentSpots by rememberUpdatedState(spots)
    val currentRadius by rememberUpdatedState(brushRadius)
    val currentBitmap by rememberUpdatedState(bitmap)
    val currentOnAdd by rememberUpdatedState(onAddSpot)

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
                    val minDim = minOf(w, h)
                    var lastX = (down.position.x / w).coerceIn(0f, 1f)
                    var lastY = (down.position.y / h).coerceIn(0f, 1f)
                    val r = currentRadius.coerceIn(0.004f, 0.25f)
                    currentOnAdd(lastX, lastY, r)
                    val stepPx = (r * minDim * 0.55f).coerceAtLeast(4f)
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        val change = pressed[0]
                        val nx = (change.position.x / w).coerceIn(0f, 1f)
                        val ny = (change.position.y / h).coerceIn(0f, 1f)
                        var distPx = hypot((nx - lastX) * w, (ny - lastY) * h)
                        if (distPx >= stepPx) {
                            var guard = 0
                            while (distPx >= stepPx && guard < 80) {
                                val t = stepPx / distPx
                                lastX += (nx - lastX) * t
                                lastY += (ny - lastY) * t
                                currentOnAdd(lastX, lastY, r)
                                distPx = hypot((nx - lastX) * w, (ny - lastY) * h)
                                guard++
                            }
                        }
                        change.consume()
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val bmp = currentBitmap
            if (bmp != null && !bmp.isRecycled) {
                val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
                native.drawBitmap(bmp, null, RectF(0f, 0f, w, h), paint)
            }
        }
        // Draw existing heal spots
        for (spot in spots) {
            val cx = spot.x.coerceIn(0f, 1f) * w
            val cy = spot.y.coerceIn(0f, 1f) * h
            val radius = (spot.radius * minDim).coerceAtLeast(2f)
            drawCircle(
                color = Color(0xFFFF6B9D).copy(alpha = 0.16f),
                radius = radius,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White,
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = Color(0xFFFF6B9D),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        // Brush cursor preview at centre bottom? Draw tiny hint circle top-left for size reference.
        drawCircle(
            color = Color(0xFF4DD0E1).copy(alpha = 0.7f),
            radius = (brushRadius * minDim).coerceAtLeast(2f),
            center = Offset(w - (brushRadius * minDim * 1.4f) - 8.dp.toPx(), 8.dp.toPx() + brushRadius * minDim * 1.4f),
            style = Stroke(width = 1.5.dp.toPx())
        )
        // avoid unused size warning
        @Suppress("UNUSED_VARIABLE")
        val unused = Size(w, h)
    }
}

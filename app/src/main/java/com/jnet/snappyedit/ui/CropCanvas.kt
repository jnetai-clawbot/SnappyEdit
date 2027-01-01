package com.jnet.snappyedit.ui

import android.graphics.Bitmap
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.jnet.snappyedit.model.CropRatios
import com.jnet.snappyedit.render.Geometry
import kotlin.math.hypot

/**
 * Interactive crop preview: draw the oriented image, dim the area outside the crop rectangle and
 * allow dragging four corner handles (with optional aspect-ratio lock) or dragging inside the crop
 * box to reposition it.
 */
@Composable
fun CropCanvas(
    bitmap: Bitmap?,
    crop: FloatArray,
    ratioName: String,
    modifier: Modifier = Modifier,
    onChange: (FloatArray) -> Unit
) {
    val localDensity = LocalDensity.current
    val cornerTolerance = with(localDensity) { 34.dp.toPx() }
    var canvasPx by remember { mutableStateOf(IntSize(0, 0)) }
    val currentCrop by rememberUpdatedState(crop)
    val currentRatio by rememberUpdatedState(ratioName)
    val currentBitmap by rememberUpdatedState(bitmap)
    val currentOnChange by rememberUpdatedState(onChange)

    val imageAspect = bitmap?.let {
        if (it.height > 0) it.width.toFloat() / it.height.toFloat() else 1f
    } ?: 1f

    Canvas(
        modifier = modifier
            .aspectRatio(imageAspect.coerceAtLeast(0.05f))
            .onSizeChanged { canvasPx = it }
            .pointerInput(Unit) {
                var mode = "none"
                var corner = -1
                var baseRect = FloatArray(4)
                var accumulatedX = 0f
                var accumulatedY = 0f

                detectDragGestures(
                    onDragStart = { pos ->
                        val w = canvasPx.width.toFloat()
                        val h = canvasPx.height.toFloat()
                        if (w <= 0f || h <= 0f) return@detectDragGestures
                        val rect = currentCrop
                        val corners = arrayOf(
                            Offset(rect[0] * w, rect[1] * h),
                            Offset(rect[2] * w, rect[1] * h),
                            Offset(rect[0] * w, rect[3] * h),
                            Offset(rect[2] * w, rect[3] * h)
                        )
                        var best = -1
                        var bestDist = cornerTolerance
                        for (i in corners.indices) {
                            val d = hypot(pos.x - corners[i].x, pos.y - corners[i].y)
                            if (d < bestDist) {
                                bestDist = d
                                best = i
                            }
                        }
                        accumulatedX = 0f
                        accumulatedY = 0f
                        baseRect = rect.copyOf()
                        corner = best
                        mode = when {
                            best >= 0 -> "corner"
                            pos.x in (rect[0] * w)..(rect[2] * w) &&
                                pos.y in (rect[1] * h)..(rect[3] * h) -> "move"
                            else -> "none"
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val w = canvasPx.width.toFloat()
                        val h = canvasPx.height.toFloat()
                        if (w <= 0f || h <= 0f) return@detectDragGestures
                        accumulatedX += dragAmount.x
                        accumulatedY += dragAmount.y
                        val dx = accumulatedX / w
                        val dy = accumulatedY / h
                        when (mode) {
                            "move" -> currentOnChange(Geometry.moveCrop(baseRect, dx, dy))
                            "corner" -> {
                                val bmp = currentBitmap
                                val aspect = if (bmp != null && bmp.height > 0) {
                                    bmp.width.toFloat() / bmp.height.toFloat()
                                } else {
                                    1f
                                }
                                val cx = when (corner) {
                                    0, 2 -> baseRect[0]
                                    else -> baseRect[2]
                                }
                                val cy = when (corner) {
                                    0, 1 -> baseRect[1]
                                    else -> baseRect[3]
                                }
                                val ratio = CropRatios.ratio(currentRatio)
                                currentOnChange(
                                    Geometry.adjustCorner(
                                        baseRect,
                                        corner,
                                        cx + dx,
                                        cy + dy,
                                        aspect,
                                        ratio
                                    )
                                )
                            }
                        }
                    },
                    onDragEnd = { mode = "none" },
                    onDragCancel = { mode = "none" }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val rect = crop
        val left = rect[0].coerceIn(0f, 1f) * w
        val top = rect[1].coerceIn(0f, 1f) * h
        val right = rect[2].coerceIn(0f, 1f) * w
        val bottom = rect[3].coerceIn(0f, 1f) * h
        val cropW = (right - left).coerceAtLeast(1f)
        val cropH = (bottom - top).coerceAtLeast(1f)

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            if (bitmap != null && !bitmap.isRecycled) {
                val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
                native.drawBitmap(bitmap, null, RectF(0f, 0f, w, h), paint)
            }
        }

        // Dim outside the crop rectangle
        val dim = Color.Black.copy(alpha = 0.62f)
        drawRect(color = dim, topLeft = Offset(0f, 0f), size = Size(w, top.coerceAtLeast(0f)))
        drawRect(color = dim, topLeft = Offset(0f, bottom), size = Size(w, (h - bottom).coerceAtLeast(0f)))
        drawRect(color = dim, topLeft = Offset(0f, top), size = Size(left.coerceAtLeast(0f), cropH))
        drawRect(color = dim, topLeft = Offset(right, top), size = Size((w - right).coerceAtLeast(0f), cropH))

        // Crop border
        drawRect(
            color = Color.White,
            topLeft = Offset(left, top),
            size = Size(cropW, cropH),
            style = Stroke(width = 2.dp.toPx())
        )
        // Rule-of-thirds grid
        val gridColor = Color.White.copy(alpha = 0.45f)
        val gridStroke = 1.dp.toPx()
        for (i in 1..2) {
            val gx = left + cropW * i / 3f
            val gy = top + cropH * i / 3f
            drawLine(gridColor, Offset(gx, top), Offset(gx, bottom), strokeWidth = gridStroke)
            drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = gridStroke)
        }
        // Corner handles
        val handleRadius = 7.dp.toPx()
        val handlePoints = arrayOf(
            Offset(left, top),
            Offset(right, top),
            Offset(left, bottom),
            Offset(right, bottom)
        )
        for (p in handlePoints) {
            drawCircle(color = Color.White, radius = handleRadius, center = p)
            drawCircle(
                color = Color(0xFF0F1115),
                radius = handleRadius,
                center = p,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

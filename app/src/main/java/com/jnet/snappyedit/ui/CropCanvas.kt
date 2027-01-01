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
import androidx.compose.ui.geometry.CornerRadius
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
import kotlin.math.abs
import kotlin.math.hypot

private const val CROP_NONE = 0
private const val CROP_MOVE = 1
private const val CROP_CORNER_STATE = 2
private const val CROP_EDGE_STATE = 3

/**
 * Interactive crop preview with generous touch targets:
 * - drag any of the 4 large corner handles to resize
 * - drag any of the 4 edge midpoint handles to resize one edge (respecting ratio lock)
 * - drag anywhere inside or outside the crop box to reposition the crop
 * Aspect ratio lock is applied when a preset ratio (not Free) is selected.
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
    val cornerTolerance = with(localDensity) { 56.dp.toPx() }
    val edgeTolerance = with(localDensity) { 44.dp.toPx() }
    var canvasPx by remember { mutableStateOf(IntSize(0, 0)) }
    val currentCrop by rememberUpdatedState(crop)
    val currentRatio by rememberUpdatedState(ratioName)
    val currentBitmap by rememberUpdatedState(bitmap)
    val currentOnChange by rememberUpdatedState(onChange)

    val imageAspect = bitmap?.let {
        if (it.height > 0) it.width.toFloat() / it.height.toFloat() else 1f
    } ?: 1f

    fun hitTest(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        rect: FloatArray
    ): Pair<Int, Int> {
        val left = rect[0] * w
        val top = rect[1] * h
        val right = rect[2] * w
        val bottom = rect[3] * h
        val cropMinDim = minOf((right - left).coerceAtLeast(1f), (bottom - top).coerceAtLeast(1f))
        val localCornerTol = minOf(cornerTolerance, maxOf(cornerTolerance * 0.4f, cropMinDim * 0.40f))
        val localEdgeTol = minOf(edgeTolerance, maxOf(edgeTolerance * 0.35f, cropMinDim * 0.28f))
        val corners = arrayOf(
            Offset(left, top),
            Offset(right, top),
            Offset(left, bottom),
            Offset(right, bottom)
        )
        var bestCorner = -1
        var bestCornerDist = localCornerTol
        for (i in corners.indices) {
            val d = hypot(x - corners[i].x, y - corners[i].y)
            if (d < bestCornerDist) {
                bestCornerDist = d
                bestCorner = i
            }
        }
        if (bestCorner >= 0) return CROP_CORNER_STATE to bestCorner

        // Edge midpoints and edge lines (expanded touch zone around the line)
        val midX = (left + right) / 2f
        val midY = (top + bottom) / 2f
        val edgeHits = ArrayList<Pair<Int, Float>>(4)
        if (y in (top - localEdgeTol)..(bottom + localEdgeTol)) {
            val dl = abs(x - left)
            val dr = abs(x - right)
            if (dl <= localEdgeTol) edgeHits.add(0 to dl)
            if (dr <= localEdgeTol) edgeHits.add(1 to dr)
        }
        if (x in (left - localEdgeTol)..(right + localEdgeTol)) {
            val dt = abs(y - top)
            val db = abs(y - bottom)
            if (dt <= localEdgeTol) edgeHits.add(2 to dt)
            if (db <= localEdgeTol) edgeHits.add(3 to db)
        }
        if (edgeHits.isNotEmpty()) {
            return CROP_EDGE_STATE to edgeHits.minByOrNull { it.second }!!.first
        }
        // Anywhere else moves the crop box (makes it easy to grab even when the crop is small).
        return CROP_MOVE to -1
    }

    Canvas(
        modifier = modifier
            .aspectRatio(imageAspect.coerceAtLeast(0.05f))
            .onSizeChanged { canvasPx = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = canvasPx.width.toFloat()
                    val h = canvasPx.height.toFloat()
                    if (w <= 0f || h <= 0f) return@awaitEachGesture
                    val baseRect = currentCrop.copyOf()
                    val (mode, index) = hitTest(down.position.x, down.position.y, w, h, baseRect)
                    val cornerStartX = when (index) {
                        0, 2 -> baseRect[0]
                        else -> baseRect[2]
                    }
                    val cornerStartY = when (index) {
                        0, 1 -> baseRect[1]
                        else -> baseRect[3]
                    }
                    val edgeStartX = when (index) {
                        0 -> baseRect[0]
                        1 -> baseRect[2]
                        else -> 0f
                    }
                    val edgeStartY = when (index) {
                        2 -> baseRect[1]
                        3 -> baseRect[3]
                        else -> 0f
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        val change = pressed[0]
                        val dx = (change.position.x - down.position.x) / w
                        val dy = (change.position.y - down.position.y) / h
                        val bmp = currentBitmap
                        val aspect = if (bmp != null && bmp.height > 0) {
                            bmp.width.toFloat() / bmp.height.toFloat()
                        } else {
                            imageAspect
                        }
                        val ratio = CropRatios.ratio(currentRatio)
                        val updated: FloatArray? = when (mode) {
                            CROP_MOVE -> Geometry.moveCrop(baseRect, dx, dy)
                            CROP_CORNER_STATE -> Geometry.adjustCorner(
                                baseRect,
                                index,
                                cornerStartX + dx,
                                cornerStartY + dy,
                                aspect,
                                ratio
                            )
                            CROP_EDGE_STATE -> Geometry.adjustEdge(
                                baseRect,
                                index,
                                edgeStartX + dx,
                                edgeStartY + dy,
                                aspect,
                                ratio
                            )
                            else -> null
                        }
                        if (updated != null) currentOnChange(updated)
                        change.consume()
                    }
                }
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
        val dim = Color.Black.copy(alpha = 0.64f)
        drawRect(color = dim, topLeft = Offset(0f, 0f), size = Size(w, top.coerceAtLeast(0f)))
        drawRect(color = dim, topLeft = Offset(0f, bottom), size = Size(w, (h - bottom).coerceAtLeast(0f)))
        drawRect(color = dim, topLeft = Offset(0f, top), size = Size(left.coerceAtLeast(0f), cropH))
        drawRect(color = dim, topLeft = Offset(right, top), size = Size((w - right).coerceAtLeast(0f), cropH))

        // Crop border
        drawRect(
            color = Color.White,
            topLeft = Offset(left, top),
            size = Size(cropW, cropH),
            style = Stroke(width = 2.5.dp.toPx())
        )
        // Rule-of-thirds grid
        val gridColor = Color.White.copy(alpha = 0.5f)
        val gridStroke = 1.dp.toPx()
        for (i in 1..2) {
            val gx = left + cropW * i / 3f
            val gy = top + cropH * i / 3f
            drawLine(gridColor, Offset(gx, top), Offset(gx, bottom), strokeWidth = gridStroke)
            drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = gridStroke)
        }

        val edgeHandleRadius = 8.dp.toPx()
        val edgeMidpoints = arrayOf(
            Offset(left, (top + bottom) / 2f),
            Offset(right, (top + bottom) / 2f),
            Offset((left + right) / 2f, top),
            Offset((left + right) / 2f, bottom)
        )
        for (p in edgeMidpoints) {
            drawCircle(color = Color.White, radius = edgeHandleRadius, center = p)
            drawCircle(
                color = Color(0xFF0F1115),
                radius = edgeHandleRadius,
                center = p,
                style = Stroke(width = 1.8.dp.toPx())
            )
            drawCircle(color = Color(0xFF4DD0E1), radius = edgeHandleRadius * 0.42f, center = p)
        }

        val cornerHandleRadius = 12.dp.toPx()
        val cornerPoints = arrayOf(
            Offset(left, top),
            Offset(right, top),
            Offset(left, bottom),
            Offset(right, bottom)
        )
        for (p in cornerPoints) {
            drawCircle(color = Color.White, radius = cornerHandleRadius, center = p)
            drawCircle(
                color = Color(0xFF0F1115),
                radius = cornerHandleRadius,
                center = p,
                style = Stroke(width = 2.2.dp.toPx())
            )
            drawCircle(color = Color(0xFFFF6B9D), radius = cornerHandleRadius * 0.45f, center = p)
        }
        @Suppress("UNUSED_VARIABLE")
        val unused = CornerRadius(0f, 0f)
    }
}

package com.jnet.snappyedit.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.render.FilterMatrix
import com.jnet.snappyedit.render.OverlayRenderer

/**
 * Interactive preview canvas used by the photo, slideshow and video editors. Draws the base image
 * (with live colour filtering) plus all overlays, and supports tap-to-select, drag-to-move and
 * pinch/rotate to resize and rotate the selected overlay.
 */
@Composable
fun OverlayCanvas(
    bitmap: Bitmap?,
    items: List<OverlayItem>,
    selectedId: String?,
    filter: FilterSettings,
    timeMs: Long?,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 1f,
    onSelect: (String?) -> Unit,
    onUpdate: (OverlayItem) -> Unit
) {
    val currentItems by rememberUpdatedState(items)
    val currentTime by rememberUpdatedState(timeMs)
    var canvasPx by remember { mutableStateOf(IntSize(0, 0)) }

    val basePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
    if (!FilterMatrix.isIdentity(filter)) {
        basePaint.colorFilter = ColorMatrixColorFilter(
            FilterMatrix.toAndroidColorMatrix(FilterMatrix.rowMajor(filter))
        )
    }

    Canvas(
        modifier = modifier
            .aspectRatio(aspectRatio.coerceAtLeast(0.05f))
            .onSizeChanged { canvasPx = it }
            .pointerInput(Unit) {
                detectTapGestures { position ->
                    val w = canvasPx.width
                    val h = canvasPx.height
                    if (w > 0 && h > 0) {
                        val hit = OverlayRenderer.hitTest(
                            currentItems, w, h, position.x, position.y, currentTime
                        )
                        onSelect(hit?.id)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    val w = canvasPx.width.toFloat()
                    val h = canvasPx.height.toFloat()
                    if (w <= 0f || h <= 0f) return@detectTransformGestures
                    val id = selectedId ?: return@detectTransformGestures
                    val item = currentItems.firstOrNull { it.id == id }
                        ?: return@detectTransformGestures
                    val newX = (item.x + pan.x / w).coerceIn(0f, 1f)
                    val newY = (item.y + pan.y / h).coerceIn(0f, 1f)
                    val newSize = (item.size * zoom).coerceIn(0.03f, 2f)
                    val newRotation = item.rotation + rotation
                    if (newX != item.x || newY != item.y || newSize != item.size || newRotation != item.rotation) {
                        onUpdate(item.copy(x = newX, y = newY, size = newSize, rotation = newRotation))
                    }
                }
            }
    ) {
        val w = size.width.toInt().coerceAtLeast(1)
        val h = size.height.toInt().coerceAtLeast(1)
        drawIntoCanvas { canvas ->
            val native: AndroidCanvas = canvas.nativeCanvas
            if (bitmap != null && !bitmap.isRecycled) {
                native.drawBitmap(bitmap, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), basePaint)
            }
            OverlayRenderer.draw(
                canvas = native,
                w = w,
                h = h,
                items = currentItems,
                timeMs = currentTime,
                filter = filter,
                drawVignette = true,
                selectionId = selectedId
            )
        }
    }
}



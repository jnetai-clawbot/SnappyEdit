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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.render.FilterMatrix
import com.jnet.snappyedit.render.OverlayRenderer
import kotlin.math.roundToInt

/**
 * Interactive preview canvas used by the photo, slideshow and video editors.
 *
 * - Tap an overlay to select/edit it.
 * - Drag an overlay to move it (auto-selects on drag so badges can be moved without opening options).
 * - Pinch to resize/rotate the selected overlay.
 * - When no overlay is under the fingers, pan/pinch to zoom the view (photo can be zoomed in/out).
 * - Double-tap resets the view zoom.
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
    resetViewKey: Any? = null,
    onSelect: (String?) -> Unit,
    onAutoSelect: ((OverlayItem) -> Unit)? = null,
    onUpdate: (OverlayItem) -> Unit
) {
    val currentItems by rememberUpdatedState(items)
    val currentTime by rememberUpdatedState(timeMs)
    val currentSelected by rememberUpdatedState(selectedId)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnAutoSelect by rememberUpdatedState(onAutoSelect)
    val currentOnUpdate by rememberUpdatedState(onUpdate)
    var canvasPx by remember { mutableStateOf(IntSize(0, 0)) }
    var viewScale by remember { mutableFloatStateOf(1f) }
    var viewOffset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(resetViewKey) {
        viewScale = 1f
        viewOffset = Offset.Zero
    }

    fun toContent(pos: Offset, w: Float, h: Float): Offset {
        val cx = w / 2f
        val cy = h / 2f
        return Offset(
            (pos.x - cx - viewOffset.x) / viewScale + cx,
            (pos.y - cy - viewOffset.y) / viewScale + cy
        )
    }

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
                detectTapGestures(
                    onDoubleTap = {
                        viewScale = 1f
                        viewOffset = Offset.Zero
                    },
                    onTap = { position ->
                        val w = canvasPx.width.toFloat()
                        val h = canvasPx.height.toFloat()
                        if (w > 0f && h > 0f) {
                            val cp = toContent(position, w, h)
                            if (cp.x in 0f..w && cp.y in 0f..h) {
                                val hit = OverlayRenderer.hitTest(
                                    currentItems, w.roundToInt(), h.roundToInt(), cp.x, cp.y, currentTime
                                )
                                currentOnSelect(hit?.id)
                            } else {
                                currentOnSelect(null)
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, rotation ->
                    val w = canvasPx.width.toFloat()
                    val h = canvasPx.height.toFloat()
                    if (w <= 0f || h <= 0f) return@detectTransformGestures

                    var targetId = currentSelected
                    if (targetId == null) {
                        val cp = toContent(centroid, w, h)
                        if (cp.x in 0f..w && cp.y in 0f..h) {
                            val hit = OverlayRenderer.hitTest(
                                currentItems, w.roundToInt(), h.roundToInt(), cp.x, cp.y, currentTime
                            )
                            if (hit != null) {
                                targetId = hit.id
                                val autoCb = currentOnAutoSelect
                                if (autoCb != null) autoCb(hit) else currentOnSelect(hit.id)
                            }
                        }
                    }

                    if (targetId != null) {
                        val item = currentItems.firstOrNull { it.id == targetId }
                        if (item != null) {
                            val newX = (item.x + pan.x / (w * viewScale)).coerceIn(0f, 1f)
                            val newY = (item.y + pan.y / (h * viewScale)).coerceIn(0f, 1f)
                            val newSize = (item.size * zoom).coerceIn(0.03f, 2f)
                            val newRotation = item.rotation + rotation
                            if (newX != item.x || newY != item.y || newSize != item.size || newRotation != item.rotation) {
                                currentOnUpdate(
                                    item.copy(
                                        x = newX,
                                        y = newY,
                                        size = newSize,
                                        rotation = newRotation
                                    )
                                )
                            }
                            return@detectTransformGestures
                        }
                    }

                    // No overlay target: pan and zoom the whole view.
                    val newScale = (viewScale * zoom).coerceIn(1f, 8f)
                    if (newScale <= 1.0001f) {
                        viewScale = 1f
                        viewOffset = Offset.Zero
                    } else {
                        val factor = newScale / viewScale
                        val cx = w / 2f
                        val cy = h / 2f
                        val dx = centroid.x - cx
                        val dy = centroid.y - cy
                        val ox = dx - (dx - viewOffset.x) * factor + pan.x
                        val oy = dy - (dy - viewOffset.y) * factor + pan.y
                        val maxX = (newScale - 1f) * w / 2f
                        val maxY = (newScale - 1f) * h / 2f
                        viewScale = newScale
                        viewOffset = Offset(
                            ox.coerceIn(-maxX, maxX),
                            oy.coerceIn(-maxY, maxY)
                        )
                    }
                }
            }
    ) {
        val w = size.width.toInt().coerceAtLeast(1)
        val h = size.height.toInt().coerceAtLeast(1)
        drawIntoCanvas { canvas ->
            val native: AndroidCanvas = canvas.nativeCanvas
            native.save()
            native.translate(viewOffset.x, viewOffset.y)
            native.scale(viewScale, viewScale, w / 2f, h / 2f)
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
                selectionId = currentSelected
            )
            native.restore()
        }
    }
}

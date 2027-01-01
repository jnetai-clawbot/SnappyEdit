package com.jnet.snappyedit.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.render.FilterMatrix
import com.jnet.snappyedit.render.OverlayRenderer
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val MODE_NONE = 0
private const val MODE_MOVE = 1
private const val MODE_RESIZE = 2
private const val MODE_VIEW_PAN = 3

/**
 * Interactive preview canvas used by the photo, slideshow and video editors.
 *
 * Gestures:
 * - Tap an overlay to open/edit its options.
 * - Drag an overlay anywhere to move it (auto-selects on drag without opening options).
 * - Drag any white corner handle of the selected overlay with ONE finger to resize it.
 * - Pinch with TWO fingers anywhere on the selected overlay to resize/rotate it.
 * - Pinch on empty image area to zoom the view; drag to pan when zoomed; double-tap resets zoom.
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
    interactive: Boolean = true,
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
    val currentInteractive by rememberUpdatedState(interactive)
    val density = LocalDensity.current
    val cornerTolerancePx = with(density) { 32.dp.toPx() }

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

    fun isNearCorner(
        item: OverlayItem,
        contentPoint: Offset,
        w: Float,
        h: Float,
        tolerance: Float
    ): Boolean {
        val bounds = OverlayRenderer.bounds(item, w.toInt(), h.toInt())
        val cx = item.x * w
        val cy = item.y * h
        val rad = Math.toRadians((-item.rotation).toDouble())
        val dx = contentPoint.x - cx
        val dy = contentPoint.y - cy
        val lx = cx + (dx * cos(rad) - dy * sin(rad)).toFloat()
        val ly = cy + (dx * sin(rad) + dy * cos(rad)).toFloat()
        val corners = arrayOf(
            Offset(bounds.left, bounds.top),
            Offset(bounds.right, bounds.top),
            Offset(bounds.left, bounds.bottom),
            Offset(bounds.right, bounds.bottom)
        )
        for (c in corners) {
            if (hypot(lx - c.x, ly - c.y) <= tolerance) return true
        }
        return false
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
                var lastTapTime = 0L
                var lastTapPos = Offset.Zero
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = canvasPx.width.toFloat()
                    val h = canvasPx.height.toFloat()
                    if (w <= 0f || h <= 0f) return@awaitEachGesture
                    val touchSlop = viewConfiguration.touchSlop
                    val wInt = w.toInt()
                    val hInt = h.toInt()
                    val contentDown = toContent(down.position, w, h)
                    val hitAtDown = OverlayRenderer.hitTest(
                        currentItems, wInt, hInt, contentDown.x, contentDown.y, currentTime
                    )
                    val selectedAtDown = currentItems.firstOrNull { it.id == currentSelected }

                    var mode = MODE_NONE
                    var targetId: String? = null
                    var startSize = 1f
                    var startDist = 1f
                    var maxMove = 0f
                    var multiTouch = false

                    val interactiveNow = currentInteractive
                    if (interactiveNow && selectedAtDown != null &&
                        hitAtDown?.id == selectedAtDown.id &&
                        isNearCorner(
                            selectedAtDown, contentDown, w, h,
                            cornerTolerancePx / viewScale
                        )
                    ) {
                        targetId = selectedAtDown.id
                        mode = MODE_RESIZE
                        startSize = selectedAtDown.size
                        val center = Offset(selectedAtDown.x * w, selectedAtDown.y * h)
                        startDist = hypot(contentDown.x - center.x, contentDown.y - center.y)
                            .coerceAtLeast(2f)
                    } else if (interactiveNow && hitAtDown != null) {
                        targetId = hitAtDown.id
                        mode = MODE_MOVE
                        if (hitAtDown.id != currentSelected) {
                            val autoCb = currentOnAutoSelect
                            if (autoCb != null) autoCb(hitAtDown) else currentOnSelect(hitAtDown.id)
                        }
                    } else if (viewScale > 1.0001f) {
                        mode = MODE_VIEW_PAN
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) {
                            multiTouch = true
                            val zoomChange = event.calculateZoom()
                            val rotationChange = event.calculateRotation()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid()
                            var activeTargetId = if (currentInteractive) currentSelected else null
                            if (activeTargetId == null && currentInteractive) {
                                val cp = toContent(centroid, w, h)
                                if (cp.x in 0f..w && cp.y in 0f..h) {
                                    val hit = OverlayRenderer.hitTest(
                                        currentItems, wInt, hInt, cp.x, cp.y, currentTime
                                    )
                                    if (hit != null) {
                                        activeTargetId = hit.id
                                        val autoCb = currentOnAutoSelect
                                        if (autoCb != null) autoCb(hit) else currentOnSelect(hit.id)
                                    }
                                }
                            }
                            if (activeTargetId != null) {
                                val item = currentItems.firstOrNull { it.id == activeTargetId }
                                if (item != null) {
                                    val newSize = (item.size * zoomChange).coerceIn(0.03f, 2f)
                                    val newRotation = item.rotation + rotationChange
                                    val newX = (item.x + panChange.x / (w * viewScale))
                                        .coerceIn(0f, 1f)
                                    val newY = (item.y + panChange.y / (h * viewScale))
                                        .coerceIn(0f, 1f)
                                    if (newX != item.x || newY != item.y ||
                                        newSize != item.size || newRotation != item.rotation
                                    ) {
                                        currentOnUpdate(
                                            item.copy(
                                                x = newX,
                                                y = newY,
                                                size = newSize,
                                                rotation = newRotation
                                            )
                                        )
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } else {
                                val newScale = (viewScale * zoomChange).coerceIn(1f, 8f)
                                if (newScale <= 1.0001f) {
                                    viewScale = 1f
                                    viewOffset = Offset.Zero
                                } else {
                                    val factor = newScale / viewScale
                                    val cx = w / 2f
                                    val cy = h / 2f
                                    val dx = centroid.x - cx
                                    val dy = centroid.y - cy
                                    val ox = dx - (dx - viewOffset.x) * factor + panChange.x
                                    val oy = dy - (dy - viewOffset.y) * factor + panChange.y
                                    val maxX = (newScale - 1f) * w / 2f
                                    val maxY = (newScale - 1f) * h / 2f
                                    viewScale = newScale
                                    viewOffset = Offset(
                                        ox.coerceIn(-maxX, maxX),
                                        oy.coerceIn(-maxY, maxY)
                                    )
                                }
                                event.changes.forEach { it.consume() }
                            }
                            maxMove = Float.MAX_VALUE
                        } else {
                            val change = pressed[0]
                            val delta = change.position - change.previousPosition
                            if (!multiTouch) {
                                when (mode) {
                                    MODE_MOVE -> {
                                        if (targetId != null) {
                                            val item = currentItems.firstOrNull { it.id == targetId }
                                            if (item != null) {
                                                val nx = (item.x + delta.x / (w * viewScale))
                                                    .coerceIn(0f, 1f)
                                                val ny = (item.y + delta.y / (h * viewScale))
                                                    .coerceIn(0f, 1f)
                                                if (nx != item.x || ny != item.y) {
                                                    currentOnUpdate(item.copy(x = nx, y = ny))
                                                }
                                            }
                                            change.consume()
                                        }
                                    }
                                    MODE_RESIZE -> {
                                        if (targetId != null) {
                                            val item = currentItems.firstOrNull { it.id == targetId }
                                            if (item != null) {
                                                val contentNow =
                                                    toContent(change.position, w, h)
                                                val center = Offset(item.x * w, item.y * h)
                                                val distNow = hypot(
                                                    contentNow.x - center.x,
                                                    contentNow.y - center.y
                                                )
                                                val newSize = (startSize * (distNow / startDist))
                                                    .coerceIn(0.03f, 2f)
                                                if (newSize != item.size) {
                                                    currentOnUpdate(item.copy(size = newSize))
                                                }
                                            }
                                            change.consume()
                                        }
                                    }
                                    MODE_VIEW_PAN -> {
                                        val maxX = (viewScale - 1f) * w / 2f
                                        val maxY = (viewScale - 1f) * h / 2f
                                        viewOffset = Offset(
                                            (viewOffset.x + delta.x).coerceIn(-maxX, maxX),
                                            (viewOffset.y + delta.y).coerceIn(-maxY, maxY)
                                        )
                                        change.consume()
                                    }
                                    else -> {}
                                }
                                val moved = (change.position - down.position).getDistance()
                                if (moved > maxMove) maxMove = moved
                            }
                        }
                    }

                    if (!multiTouch && maxMove < touchSlop) {
                        if (currentInteractive) {
                            if (hitAtDown != null) {
                                currentOnSelect(hitAtDown.id)
                            } else {
                                currentOnSelect(null)
                            }
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime < 320L &&
                            (down.position - lastTapPos).getDistance() < 80f
                        ) {
                            viewScale = 1f
                            viewOffset = Offset.Zero
                            lastTapTime = 0L
                        } else {
                            lastTapTime = now
                            lastTapPos = down.position
                        }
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

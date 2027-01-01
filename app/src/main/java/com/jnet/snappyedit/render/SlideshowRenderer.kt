package com.jnet.snappyedit.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.media.MediaUtils
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.FitMode
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.model.SlideshowSettings
import com.jnet.snappyedit.model.Transition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class SlideshowRenderer(
    private val images: List<Bitmap>,
    private val settings: SlideshowSettings,
    private val filter: FilterSettings,
    private val overlays: List<OverlayItem>,
    val width: Int,
    val height: Int
) {
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        if (!FilterMatrix.isIdentity(filter)) {
            colorFilter = ColorMatrixColorFilter(
                FilterMatrix.toAndroidColorMatrix(FilterMatrix.rowMajor(filter))
            )
        }
    }

    val totalDurationMs: Long = settings.slideDurationMs * images.size.coerceAtLeast(1)

    private fun drawImage(
        canvas: Canvas,
        bitmap: Bitmap,
        alpha: Float,
        offsetX: Float = 0f,
        zoom: Float = 1f
    ) {
        if (alpha <= 0.001f) return
        val scaleFit = min(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
        val scaleFill = max(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
        val baseScale = (if (settings.fitMode == FitMode.FILL) scaleFill else scaleFit) * zoom
        val dw = bitmap.width * baseScale
        val dh = bitmap.height * baseScale
        val left = (width - dw) / 2f + offsetX
        val top = (height - dh) / 2f
        imagePaint.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + dw, top + dh), imagePaint)
    }

    fun renderFrame(timeMs: Long): Bitmap {
        val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        renderFrameInto(frame, timeMs)
        return frame
    }

    /** Renders one slideshow frame into an existing mutable bitmap (used by live preview). */
    fun renderFrameInto(frame: Bitmap, timeMs: Long) {
        val canvas = Canvas(frame)
        canvas.drawColor(Color.BLACK)
        if (images.isEmpty()) return
        val slideDuration = settings.slideDurationMs.coerceAtLeast(1L)
        val slide = (timeMs / slideDuration).toInt().coerceIn(0, images.size - 1)
        val localMs = timeMs - slide * slideDuration
        val current = images[slide]
        val transition = settings.transition
        val transitionMs = settings.transitionMs
        val inTransition = slide > 0 && transition != Transition.NONE &&
            transitionMs > 0 && localMs < transitionMs
        if (!inTransition) {
            drawImage(canvas, current, 1f)
        } else {
            val p = (localMs.toFloat() / transitionMs.toFloat()).coerceIn(0f, 1f)
            val previous = images[slide - 1]
            when (transition) {
                Transition.FADE -> {
                    drawImage(canvas, current, 1f)
                    val overlay = Paint()
                    overlay.color = Color.argb(((1f - p) * 255f).toInt().coerceIn(0, 255), 0, 0, 0)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlay)
                }
                Transition.CROSSFADE -> {
                    drawImage(canvas, previous, 1f)
                    drawImage(canvas, current, p)
                }
                Transition.ZOOM -> {
                    drawImage(canvas, previous, 1f, zoom = 1f + p * 0.12f)
                    drawImage(canvas, current, p, zoom = 1.3f - 0.3f * p)
                }
                Transition.SLIDE -> {
                    drawImage(canvas, previous, 1f, offsetX = -p * width)
                    drawImage(canvas, current, 1f, offsetX = (1f - p) * width)
                }
                Transition.WIPE -> {
                    drawImage(canvas, previous, 1f)
                    canvas.save()
                    canvas.clipRect(0f, 0f, p * width, height.toFloat())
                    drawImage(canvas, current, 1f)
                    canvas.restore()
                }
                else -> drawImage(canvas, current, 1f)
            }
        }
        OverlayRenderer.draw(
            canvas = canvas,
            w = width,
            h = height,
            items = overlays,
            timeMs = timeMs,
            filter = filter,
            drawVignette = true
        )
    }

    companion object {
        fun canvasSize(images: List<Bitmap>, maxSize: Int): Pair<Int, Int> {
            if (images.isEmpty()) return maxSize to maxSize
            val first = images.first()
            val aspect = first.width.toFloat() / first.height.toFloat().coerceAtLeast(1f)
            return if (aspect >= 1f) {
                val w = maxSize
                val h = (maxSize / aspect).roundToInt().coerceAtLeast(2)
                w to h
            } else {
                val h = maxSize
                val w = (maxSize * aspect).roundToInt().coerceAtLeast(2)
                w to h
            }
        }
    }
}

object SlideshowExporter {

    suspend fun loadImages(
        context: Context,
        uris: List<Uri>,
        maxDim: Int
    ): Result<List<Bitmap>> = withContext(Dispatchers.IO) {
        val list = ArrayList<Bitmap>()
        var firstError: Throwable? = null
        for (uri in uris) {
            try {
                list.add(MediaUtils.loadBitmap(context, uri, maxDim))
            } catch (t: Throwable) {
                if (firstError == null) firstError = t
                Diag.error(
                    ErrorCodes.GIF_LOAD,
                    "SlideshowExporter",
                    "Skipping unreadable slideshow image $uri",
                    t
                )
            }
        }
        if (list.isEmpty()) {
            Result.failure(firstError ?: IOException("No readable images were selected"))
        } else {
            Result.success(list)
        }
    }

    /** Applies the full photo filter pipeline + recolour to loaded slideshow frames. */
    suspend fun processImages(
        loaded: List<Bitmap>,
        filter: FilterSettings,
        recolor: com.jnet.snappyedit.model.RecolorSettings
    ): List<Bitmap> = withContext(Dispatchers.Default) {
        val processed = ArrayList<Bitmap>(loaded.size)
        for (bmp in loaded) {
            try {
                var cur: Bitmap = bmp
                val proc = ImageEffects.processImage(cur, filter)
                if (proc !== cur) cur = proc
                val rec = ImageEffects.applyRecolor(cur, recolor)
                if (rec !== cur) {
                    if (cur !== bmp) cur.recycle()
                    cur = rec
                }
                if (cur !== bmp) bmp.recycle()
                processed.add(cur)
            } catch (t: Throwable) {
                Diag.warn(
                    ErrorCodes.GIF_LOAD,
                    "SlideshowExporter",
                    "Filter prep failed for one image; using original",
                    t
                )
                processed.add(bmp)
            }
        }
        processed
    }

    suspend fun exportGif(
        context: Context,
        images: List<Bitmap>,
        settings: SlideshowSettings,
        filter: FilterSettings,
        overlays: List<OverlayItem>,
        outputName: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val outputFile = File(context.cacheDir, "exports/$outputName")
        try {
            outputFile.parentFile?.mkdirs()
            if (images.isEmpty()) throw IOException("No images available for GIF")
            val (w, h) = SlideshowRenderer.canvasSize(images, settings.maxSize.coerceIn(160, 1920))
            val renderer = SlideshowRenderer(images, settings, filter, overlays, w, h)
            val fps = settings.fps.coerceIn(4, 30)
            val frameDelayMs = (1000f / fps).roundToInt().coerceAtLeast(20)
            val totalFrames = ((renderer.totalDurationMs * fps) / 1000L).toInt().coerceAtLeast(1)
            Diag.info(
                ErrorCodes.GIF_ENCODE,
                "SlideshowExporter",
                "Starting GIF export: ${images.size} images, ${w}x$h, fps=$fps, frames=$totalFrames, transition=${settings.transition}"
            )
            val stream = FileOutputStream(outputFile)
            try {
                val encoder = GifEncoder(stream, w, h, settings.loop)
                for (i in 0 until totalFrames) {
                    val timeMs = (i * 1000L) / fps
                    val frame = renderer.renderFrame(timeMs)
                    encoder.addFrame(frame, frameDelayMs)
                    frame.recycle()
                    if (i % 2 == 0 || i == totalFrames - 1) {
                        onProgress((i + 1).toFloat() / totalFrames.toFloat())
                    }
                }
                encoder.finish()
            } finally {
                try {
                    stream.close()
                } catch (_: Throwable) {
                }
            }
            Diag.info(
                ErrorCodes.GIF_ENCODE,
                "SlideshowExporter",
                "GIF export completed: ${outputFile.name} (${outputFile.length()} bytes)"
            )
            Result.success(outputFile)
        } catch (t: Throwable) {
            Diag.error(
                ErrorCodes.GIF_ENCODE,
                "SlideshowExporter",
                "GIF export failed for '${outputName}'",
                t
            )
            Result.failure(t)
        }
    }
}

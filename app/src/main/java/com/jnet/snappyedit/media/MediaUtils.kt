package com.jnet.snappyedit.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.core.SettingsStore
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

data class VideoInfo(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotation: Int,
    val hasAudio: Boolean = false
)

object MediaUtils {

    fun loadBitmap(context: Context, uri: Uri, maxDim: Int = 2048): Bitmap {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = resolver.openInputStream(uri)
            ?: throw IOException("Unable to open image URI: $uri")
        boundsStream.use { stream ->
            // decodeStream intentionally returns null when inJustDecodeBounds=true;
            // the dimensions are written into the Options object instead.
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("Selected file is not a readable image: $uri")
        }
        var sample = 1
        val maxOriginal = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxOriginal / sample > maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: throw IOException("Image decode failed: $uri")
        val orientation = try {
            resolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Throwable) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }
        if (orientation != ExifInterface.ORIENTATION_NORMAL) {
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()
            return rotated
        }
        return decoded
    }

    fun decodeScaledBitmap(file: File, maxDim: Int): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val maxOriginal = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxOriginal / sample > maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    fun getVideoInfo(context: Context, uri: Uri): VideoInfo {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                ?.equals("yes", ignoreCase = true) == true
            if (duration <= 0 || width <= 0 || height <= 0) {
                throw IOException("Video metadata incomplete (duration=$duration, ${width}x$height)")
            }
            val swap = rotation == 90 || rotation == 270
            return VideoInfo(
                durationMs = duration,
                width = if (swap) height else width,
                height = if (swap) width else height,
                rotation = rotation,
                hasAudio = hasAudio
            )
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun videoFrame(context: Context, uri: Uri, timeMs: Long, maxDim: Int = 640): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(
                timeMs * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: return null
            val maxSide = maxOf(frame.width, frame.height)
            if (maxSide <= maxDim) {
                frame
            } else {
                val ratio = maxDim.toFloat() / maxSide.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    frame,
                    (frame.width * ratio).toInt().coerceAtLeast(1),
                    (frame.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== frame) frame.recycle()
                scaled
            }
        } catch (t: Throwable) {
            Diag.warn(ErrorCodes.VID_META, "MediaUtils", "Unable to extract video frame", t)
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Extracts the full-resolution frame at [timeMs] (closest frame, not just sync frame) and
     * applies rotation metadata if the retriever returned an unrotated bitmap.
     */
    fun videoFrameAt(context: Context, uri: Uri, timeMs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(
                (timeMs.coerceAtLeast(0L) * 1000L),
                MediaMetadataRetriever.OPTION_CLOSEST
            ) ?: return null
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rotation == 0 || rotation == 360) return frame
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: frame.width
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: frame.height
            val swapped = rotation == 90 || rotation == 270
            val expectedW = if (swapped) rawH else rawW
            val expectedH = if (swapped) rawW else rawH
            // If dimensions already match the display (rotated) dimensions, the retriever applied it.
            if (frame.width == expectedW && frame.height == expectedH && expectedW != rawW) {
                return frame
            }
            if (frame.width != rawW || frame.height != rawH) {
                // Unknown orientation state; prefer dimensions that match the expected display size.
                if (frame.width == expectedW && frame.height == expectedH) return frame
            }
            val matrix = Matrix()
            matrix.postRotate(rotation.toFloat())
            val rotated = Bitmap.createBitmap(
                frame, 0, 0, frame.width, frame.height, matrix, true
            )
            if (rotated !== frame) frame.recycle()
            rotated
        } catch (t: Throwable) {
            Diag.error(
                ErrorCodes.VID_META,
                "MediaUtils",
                "Unable to extract full frame at ${timeMs}ms from $uri",
                t
            )
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun saveBytesToDownloads(
        context: Context,
        displayName: String,
        mimeType: String,
        bytes: ByteArray
    ): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveViaMediaStore(context, displayName, mimeType) { out ->
                    out.write(bytes)
                }
            } else {
                val file = legacyDownloadsFile(context, displayName)
                FileOutputStream(file).use { it.write(bytes) }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        } catch (t: Throwable) {
            Diag.error(
                ErrorCodes.STORE_SAVE,
                "MediaUtils",
                "Unable to save '$displayName' to Downloads",
                t
            )
            null
        }
    }

    fun saveFileToDownloads(
        context: Context,
        source: File,
        displayName: String,
        mimeType: String
    ): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveViaMediaStore(context, displayName, mimeType) { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                }
            } else {
                val file = legacyDownloadsFile(context, displayName)
                source.copyTo(file, overwrite = true)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        } catch (t: Throwable) {
            Diag.error(
                ErrorCodes.STORE_SAVE,
                "MediaUtils",
                "Unable to save '$displayName' to Downloads",
                t
            )
            null
        }
    }

    private fun saveViaMediaStore(
        context: Context,
        displayName: String,
        mimeType: String,
        writer: (java.io.OutputStream) -> Unit
    ): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SnappyEdit")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val uri = resolver.insert(collection, values)
            ?: throw IOException("MediaStore insert returned null for $displayName")
        resolver.openOutputStream(uri)?.use { out ->
            writer(out)
            out.flush()
        } ?: throw IOException("Unable to open output stream for $displayName")
        val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
        resolver.update(uri, done, null, null)
        return uri
    }

    private fun legacyDownloadsFile(context: Context, displayName: String): File {
        val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val dir = File(base, "SnappyEdit")
        try {
            if (!dir.exists()) dir.mkdirs()
            val probe = File(dir, ".probe")
            probe.createNewFile()
            probe.delete()
            return File(dir, displayName)
        } catch (t: Throwable) {
            Diag.warn(
                ErrorCodes.STORE_SAVE,
                "MediaUtils",
                "Direct Downloads write failed, using app-specific Downloads folder",
                t
            )
            val fallback = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                "SnappyEdit"
            )
            if (!fallback.exists()) fallback.mkdirs()
            return File(fallback, displayName)
        }
    }

    fun timestampName(prefix: String, extension: String): String {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(java.util.Date())
        return "${prefix}_${stamp}.$extension"
    }

    fun copyStickerToInternal(context: Context, uri: Uri): String {
        val bitmap = loadBitmap(context, uri, 1024)
        val dir = File(context.filesDir, "stickers")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, SettingsStore.newId("sticker") + ".png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        Diag.info(ErrorCodes.STICKER_LOAD, "MediaUtils", "Saved custom sticker to ${file.name}")
        return file.absolutePath
    }

    fun shareFile(context: Context, uri: Uri, mimeType: String, title: String = "Share export") {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, title))
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.UI_ACTION, "MediaUtils", "Unable to share exported file", t)
        }
    }

    fun getAudioDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (t: Throwable) {
            Diag.warn(ErrorCodes.AUDIO_LOAD, "MediaUtils", "Unable to read audio duration for $uri", t)
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun getAudioDurationMs(path: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (t: Throwable) {
            Diag.warn(ErrorCodes.AUDIO_LOAD, "MediaUtils", "Unable to read audio duration for $path", t)
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun copyAudioToInternal(context: Context, uri: Uri): File {
        val mime = try {
            context.contentResolver.getType(uri) ?: ""
        } catch (_: Throwable) {
            ""
        }
        val ext = when {
            mime.contains("mpeg", true) || mime.contains("mp3", true) -> "mp3"
            mime.contains("wav", true) || mime.contains("wave", true) -> "wav"
            mime.contains("ogg", true) -> "ogg"
            mime.contains("flac", true) -> "flac"
            mime.contains("mp4", true) || mime.contains("m4a", true) || mime.contains("aac", true) -> "m4a"
            else -> "m4a"
        }
        val dir = File(context.filesDir, "audio")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, SettingsStore.newId("music") + "." + ext)
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IOException("Unable to open selected audio URI: $uri")
        Diag.info(ErrorCodes.AUDIO_LOAD, "MediaUtils", "Copied music track to ${file.name}")
        return file
    }

    fun formatTimeMs(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSec = safe / 1000
        val minutes = totalSec / 60
        val seconds = totalSec % 60
        val tenths = (safe % 1000) / 100
        return String.format(Locale.US, "%d:%02d.%d", minutes, seconds, tenths)
    }
}

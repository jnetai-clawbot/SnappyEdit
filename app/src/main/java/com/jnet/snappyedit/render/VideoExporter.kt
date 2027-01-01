package com.jnet.snappyedit.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.opengl.GLES20
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.GainProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.CanvasOverlay
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.media.MediaUtils
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.model.RecolorSettings
import com.jnet.snappyedit.model.SlideshowSettings
import com.jnet.snappyedit.model.Transition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume

@OptIn(UnstableApi::class)
class FilterRgbMatrixEffect(
    private val glMatrix: FloatArray,
    private val noOp: Boolean
) : RgbMatrix {
    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray = glMatrix
    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = noOp
}

@OptIn(UnstableApi::class)
class RecolorEffect(
    targetColor: Long,
    replaceColor: Long,
    tolerance: Float,
    strength: Float
) : GlEffect {
    private val target = floatArrayOf(
        ((targetColor ushr 16) and 0xFF) / 255f,
        ((targetColor ushr 8) and 0xFF) / 255f,
        (targetColor and 0xFF) / 255f
    )
    private val replace = floatArrayOf(
        ((replaceColor ushr 16) and 0xFF) / 255f,
        ((replaceColor ushr 8) and 0xFF) / 255f,
        (replaceColor and 0xFF) / 255f
    )
    private val tolerance = tolerance.coerceIn(0f, 1f)
    private val strength = strength.coerceIn(0f, 1f)

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return RecolorShaderProgram(target, replace, tolerance, strength, useHdr)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = strength <= 0.001f
}

@OptIn(UnstableApi::class)
private class RecolorShaderProgram(
    targetSrgb: FloatArray,
    replaceSrgb: FloatArray,
    tolerance: Float,
    strength: Float,
    private val useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram

    init {
        if (useHdr) {
            Diag.warn(
                ErrorCodes.VID_EXPORT,
                "RecolorEffect",
                "HDR input detected; selective recolour is tuned for SDR video"
            )
        }
        glProgram = try {
            GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        glProgram.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
        )
        val identity = GlUtil.create4x4IdentityMatrix()
        glProgram.setFloatsUniform("uTransformationMatrix", identity)
        glProgram.setFloatsUniform("uTexTransformationMatrix", identity)
        val targetLinear = FilterMatrix.sRGBToLinear(targetSrgb[0], targetSrgb[1], targetSrgb[2])
        val replaceLinear = FilterMatrix.sRGBToLinear(replaceSrgb[0], replaceSrgb[1], replaceSrgb[2])
        glProgram.setFloatsUniform("uTarget", targetLinear)
        glProgram.setFloatsUniform("uReplace", replaceLinear)
        glProgram.setFloatUniform("uTolerance", tolerance)
        glProgram.setFloatUniform("uStrength", strength)
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    private companion object {
        const val VERTEX_SHADER = """#version 100
attribute vec4 aFramePosition;
uniform mat4 uTransformationMatrix;
uniform mat4 uTexTransformationMatrix;
varying vec2 vTexSamplingCoord;
void main() {
  gl_Position = uTransformationMatrix * aFramePosition;
  vec4 texturePosition = vec4(aFramePosition.x * 0.5 + 0.5,
                              aFramePosition.y * 0.5 + 0.5, 0.0, 1.0);
  vTexSamplingCoord = (uTexTransformationMatrix * texturePosition).xy;
}
"""
        const val FRAGMENT_SHADER = """#version 100
precision highp float;
uniform sampler2D uTexSampler;
uniform vec3 uTarget;
uniform vec3 uReplace;
uniform float uTolerance;
uniform float uStrength;
varying vec2 vTexSamplingCoord;
void main() {
  vec4 inputColor = texture2D(uTexSampler, vTexSamplingCoord);
  vec3 diff = inputColor.rgb - uTarget;
  float dist = sqrt(dot(diff, diff));
  float edge = max(uTolerance * 1.732, 0.001);
  float weight = 1.0 - smoothstep(0.0, edge, dist);
  vec3 result = mix(inputColor.rgb, uReplace, clamp(weight * uStrength, 0.0, 1.0));
  gl_FragColor = vec4(result, inputColor.a);
}
"""
    }
}

data class AudioTrackRequest(
    val file: File,
    /** For music: 0. For voiceovers: start time in the original (untrimmed) video timeline, ms. */
    val startMs: Long = 0L,
    val volume: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val durationMs: Long = 0L,
    val loopToTarget: Boolean = false
)

data class VideoExportRequest(
    val inputFile: File,
    val outputName: String,
    val filter: FilterSettings,
    val recolor: RecolorSettings,
    val overlays: List<OverlayItem>,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val speed: Float,
    val mute: Boolean,
    val sourceDurationMs: Long,
    val hasOriginalAudio: Boolean = false,
    val videoVolume: Float = 1f,
    val videoFadeInMs: Long = 0L,
    val videoFadeOutMs: Long = 0L,
    val music: AudioTrackRequest? = null,
    val voiceOvers: List<AudioTrackRequest> = emptyList()
)

@OptIn(UnstableApi::class)
private class VolumeFadeGainProvider(
    volume: Float,
    durationMs: Long,
    fadeInMs: Long,
    fadeOutMs: Long
) : GainProcessor.GainProvider {
    private val volume = volume.coerceIn(0f, 1f)
    private val totalUs: Long = durationMs.coerceAtLeast(0L) * 1000L
    private val fadeInUs: Long = (fadeInMs.coerceAtLeast(0L) * 1000L).coerceAtMost(totalUs)
    private val fadeOutUs: Long = (fadeOutMs.coerceAtLeast(0L) * 1000L).coerceAtMost(totalUs)
    private val active = this.volume < 0.999f || fadeInUs > 0L || fadeOutUs > 0L

    override fun getGainFactorAtSamplePosition(samplePosition: Long, sampleRate: Int): Float {
        if (!active) return 1f
        val timeUs = if (sampleRate > 0) samplePosition * 1_000_000L / sampleRate else 0L
        var gain = volume
        if (fadeInUs > 0L && timeUs < fadeInUs) {
            gain *= (timeUs.toFloat() / fadeInUs.toFloat()).coerceIn(0f, 1f)
        }
        if (fadeOutUs > 0L) {
            val fadeStart = totalUs - fadeOutUs
            if (timeUs > fadeStart) {
                val remaining = (totalUs - timeUs).coerceAtLeast(0L)
                gain *= (remaining.toFloat() / fadeOutUs.toFloat()).coerceIn(0f, 1f)
            }
        }
        return gain.coerceIn(0f, 1f)
    }

    override fun isUnityUntil(samplePosition: Long, sampleRate: Int): Long {
        return if (!active) C.TIME_END_OF_SOURCE else samplePosition + 1L
    }
}

@OptIn(UnstableApi::class)
private fun buildGainProcessor(
    volume: Float,
    durationMs: Long,
    fadeInMs: Long,
    fadeOutMs: Long
): AudioProcessor? {
    if (volume >= 0.999f && fadeInMs <= 0L && fadeOutMs <= 0L) return null
    return GainProcessor(VolumeFadeGainProvider(volume, durationMs, fadeInMs, fadeOutMs))
}

data class SlideshowExportRequest(
    val imageUris: List<android.net.Uri>,
    val outputName: String,
    val settings: SlideshowSettings,
    val filter: FilterSettings,
    val recolor: RecolorSettings,
    val overlays: List<OverlayItem>
)

object VideoExporter {

    private fun videoEffects(
        filter: FilterSettings,
        recolor: RecolorSettings,
        overlayEffect: OverlayEffect
    ): MutableList<Effect> {
        val list = ArrayList<Effect>()
        if (!FilterMatrix.isIdentity(filter)) {
            list.add(
                FilterRgbMatrixEffect(
                    FilterMatrix.toGlColumnMajor(FilterMatrix.rowMajor(filter)),
                    false
                )
            )
        }
        if (recolor.isActive) {
            list.add(
                RecolorEffect(
                    recolor.targetColor,
                    recolor.replaceColor,
                    recolor.tolerance,
                    recolor.strength
                )
            )
        }
        list.add(overlayEffect)
        return list
    }

    private fun makeProgressJob(
        transformer: Transformer,
        onProgress: (Float) -> Unit
    ): Job {
        val scope = CoroutineScope(Dispatchers.Main.immediate)
        return scope.launch {
            val holder = ProgressHolder()
            while (isActive) {
                try {
                    val state = transformer.getProgress(holder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(holder.progress.coerceIn(0, 100) / 100f)
                    }
                } catch (_: Throwable) {
                }
                delay(200)
            }
        }
    }

    @OptIn(UnstableApi::class)
    suspend fun exportVideo(
        context: Context,
        request: VideoExportRequest,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Main.immediate) {
        suspendCancellableCoroutine { continuation ->
            val outputFile = File(
                context.cacheDir,
                "exports/" + request.outputName.removeSuffix(".mp4") + ".mp4"
            )
            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            fun fail(t: Throwable, extra: String = "") {
                Diag.error(
                    ErrorCodes.VID_EXPORT,
                    "VideoExporter",
                    "Video export failed${if (extra.isNotBlank()) ": $extra" else ""}",
                    t
                )
                if (continuation.isActive) continuation.resume(Result.failure(t))
            }

            try {
                val speed = request.speed.coerceIn(0.1f, 8f)
                val clipStart = request.trimStartMs.coerceAtLeast(0L)
                val clipEnd = if (request.trimEndMs in 1 until request.sourceDurationMs) {
                    request.trimEndMs
                } else {
                    request.sourceDurationMs
                }
                val clipDurationMs = (clipEnd - clipStart).coerceAtLeast(1L)
                val targetDurationMs = (clipDurationMs / speed).toLong().coerceAtLeast(1L)
                val hasVideoAudio = request.hasOriginalAudio && !request.mute &&
                    request.videoVolume > 0.001f

                val baseUri = Uri.fromFile(request.inputFile)
                val builder = MediaItem.Builder().setUri(baseUri)
                val clipBuilder = MediaItem.ClippingConfiguration.Builder()
                var clipped = false
                if (clipStart > 0L) {
                    clipBuilder.setStartPositionMs(clipStart)
                    clipped = true
                }
                if (clipEnd in 1 until request.sourceDurationMs) {
                    clipBuilder.setEndPositionMs(clipEnd)
                    clipped = true
                }
                if (clipped) builder.setClippingConfiguration(clipBuilder.build())
                val mediaItem = builder.build()

                val overlay = object : CanvasOverlay(true) {
                    override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
                        canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
                        val outputMs = presentationTimeUs / 1000L
                        val sourceMs = clipStart + (outputMs * speed).toLong()
                        OverlayRenderer.draw(
                            canvas = canvas,
                            w = canvas.width,
                            h = canvas.height,
                            items = request.overlays,
                            timeMs = sourceMs,
                            filter = request.filter,
                            drawVignette = true
                        )
                    }
                }
                val overlayEffect = OverlayEffect(listOf<TextureOverlay>(overlay))
                val effectsList = videoEffects(request.filter, request.recolor, overlayEffect)
                val videoAudioProcessors = ArrayList<AudioProcessor>()
                val editedBuilder = EditedMediaItem.Builder(mediaItem)
                if (!hasVideoAudio) {
                    editedBuilder.setRemoveAudio(true)
                } else {
                    buildGainProcessor(
                        request.videoVolume,
                        targetDurationMs,
                        request.videoFadeInMs,
                        request.videoFadeOutMs
                    )?.let { videoAudioProcessors.add(it) }
                }
                editedBuilder.setEffects(Effects(videoAudioProcessors, effectsList))
                if (kotlin.math.abs(speed - 1f) > 0.001f) {
                    editedBuilder.setSpeed(object : SpeedProvider {
                        override fun getSpeed(timeUs: Long): Float = speed
                        override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
                    })
                }
                val edited = editedBuilder.build()

                // Extra audio: uploaded music track and recorded voiceovers are mixed with the
                // original video audio using a Media3 Composition (multiple audio sequences).
                val music = request.music?.takeIf {
                    it.file.exists() && it.file.length() > 0 && it.volume > 0.001f
                }
                val voiceTracks = request.voiceOvers.filter {
                    it.file.exists() && it.file.length() > 0 && it.volume > 0.001f
                }

                val extraSequences = ArrayList<EditedMediaItemSequence>()

                if (music != null) {
                    try {
                        val musicDurationMs = if (music.durationMs > 0L) {
                            music.durationMs
                        } else {
                            MediaUtils.getAudioDurationMs(music.file.absolutePath)
                        }
                        if (musicDurationMs > 0L) {
                            val musicSeq = EditedMediaItemSequence.Builder(
                                setOf(C.TRACK_TYPE_AUDIO)
                            )
                            var remainingMs = targetDurationMs
                            var pieceIndex = 0
                            var guard = 0
                            while (remainingMs > 0L && guard < 1000) {
                                val pieceMs = minOf(musicDurationMs, remainingMs).coerceAtLeast(1L)
                                val fadeIn = if (pieceIndex == 0) music.fadeInMs else 0L
                                val fadeOut = if (pieceMs >= remainingMs) music.fadeOutMs else 0L
                                val itemBuilder = MediaItem.Builder()
                                    .setUri(Uri.fromFile(music.file))
                                if (pieceMs < musicDurationMs) {
                                    itemBuilder.setClippingConfiguration(
                                        MediaItem.ClippingConfiguration.Builder()
                                            .setEndPositionMs(pieceMs)
                                            .build()
                                    )
                                }
                                val procs = ArrayList<AudioProcessor>()
                                buildGainProcessor(
                                    music.volume, pieceMs, fadeIn, fadeOut
                                )?.let { procs.add(it) }
                                val emi = EditedMediaItem.Builder(itemBuilder.build())
                                    .setRemoveVideo(true)
                                    .setEffects(Effects(procs, emptyList<Effect>()))
                                    .build()
                                musicSeq.addItem(emi)
                                remainingMs -= pieceMs
                                pieceIndex++
                                guard++
                            }
                            if (guard > 0) extraSequences.add(musicSeq.build())
                        } else {
                            Diag.warn(
                                ErrorCodes.AUDIO_EXPORT,
                                "VideoExporter",
                                "Music track '${music.file.name}' has unknown/zero duration; skipped"
                            )
                        }
                    } catch (t: Throwable) {
                        Diag.error(
                            ErrorCodes.AUDIO_EXPORT,
                            "VideoExporter",
                            "Failed to prepare music sequence",
                            t
                        )
                    }
                }

                for (voice in voiceTracks) {
                    try {
                        val outputStartMs = ((voice.startMs - clipStart).toDouble() / speed)
                            .toLong().coerceAtLeast(0L)
                        if (outputStartMs >= targetDurationMs) continue
                        val voiceDurationMs = if (voice.durationMs > 0L) {
                            voice.durationMs
                        } else {
                            MediaUtils.getAudioDurationMs(voice.file.absolutePath)
                        }
                        if (voiceDurationMs <= 0L) continue
                        val pieceMs = minOf(
                            voiceDurationMs,
                            (targetDurationMs - outputStartMs).coerceAtLeast(1L)
                        )
                        val seq = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
                        if (outputStartMs > 0L) seq.addGap(outputStartMs * 1000L)
                        val itemBuilder = MediaItem.Builder()
                            .setUri(Uri.fromFile(voice.file))
                        if (pieceMs < voiceDurationMs) {
                            itemBuilder.setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setEndPositionMs(pieceMs)
                                    .build()
                            )
                        }
                        val procs = ArrayList<AudioProcessor>()
                        buildGainProcessor(
                            voice.volume, pieceMs, voice.fadeInMs, voice.fadeOutMs
                        )?.let { procs.add(it) }
                        val emi = EditedMediaItem.Builder(itemBuilder.build())
                            .setRemoveVideo(true)
                            .setEffects(Effects(procs, emptyList<Effect>()))
                            .build()
                        seq.addItem(emi)
                        extraSequences.add(seq.build())
                    } catch (t: Throwable) {
                        Diag.error(
                            ErrorCodes.AUDIO_EXPORT,
                            "VideoExporter",
                            "Failed to prepare voiceover track ${voice.file.name}",
                            t
                        )
                    }
                }

                val useComposition = extraSequences.isNotEmpty()
                val compositionToStart: Composition?
                if (useComposition) {
                    val videoTracks = mutableSetOf(C.TRACK_TYPE_VIDEO)
                    if (hasVideoAudio) videoTracks.add(C.TRACK_TYPE_AUDIO)
                    val videoSequence = EditedMediaItemSequence.Builder(videoTracks)
                        .addItem(edited)
                        .build()
                    val sequences = ArrayList<EditedMediaItemSequence>(1 + extraSequences.size)
                    sequences.add(videoSequence)
                    sequences.addAll(extraSequences)
                    compositionToStart = Composition.Builder(
                        sequences[0], *sequences.drop(1).toTypedArray()
                    ).build()
                } else {
                    compositionToStart = null
                }

                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        Diag.info(
                            ErrorCodes.VID_EXPORT,
                            "VideoExporter",
                            "Video export completed: ${outputFile.name} (${outputFile.length()} bytes)"
                        )
                        if (continuation.isActive) continuation.resume(Result.success(outputFile))
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        val name = try {
                            ExportException.getErrorCodeName(exportException.errorCode)
                        } catch (_: Throwable) {
                            "unknown"
                        }
                        fail(exportException, "Transformer error $name")
                    }
                }

                val transformer = Transformer.Builder(context)
                    .setLooper(Looper.getMainLooper())
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(listener)
                    .build()
                val progressJob = makeProgressJob(transformer, onProgress)
                continuation.invokeOnCancellation {
                    try {
                        progressJob.cancel()
                        transformer.cancel()
                    } catch (_: Throwable) {
                    }
                    Diag.warn(
                        ErrorCodes.VID_EXPORT_CANCEL,
                        "VideoExporter",
                        "Video export was cancelled"
                    )
                }
                onProgress(0f)
                Diag.info(
                    ErrorCodes.VID_EXPORT,
                    "VideoExporter",
                    "Starting export: trim=$clipStart-$clipEnd ms speed=$speed mute=${request.mute} " +
                        "hasVideoAudio=${request.hasOriginalAudio} videoVol=${request.videoVolume} " +
                        "music=${music?.file?.name ?: "none"} voices=${voiceTracks.size} " +
                        "overlays=${request.overlays.size} targetDurationMs=$targetDurationMs"
                )
                if (compositionToStart != null) {
                    transformer.start(compositionToStart, outputFile.absolutePath)
                } else {
                    transformer.start(edited, outputFile.absolutePath)
                }
            } catch (t: Throwable) {
                fail(t)
            }
        }
    }

    @OptIn(UnstableApi::class)
    suspend fun exportSlideshowMp4(
        context: Context,
        request: SlideshowExportRequest,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Main.immediate) {
        suspendCancellableCoroutine { continuation ->
            val outputFile = File(
                context.cacheDir,
                "exports/" + request.outputName.removeSuffix(".mp4") + ".mp4"
            )
            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            fun fail(t: Throwable, extra: String = "") {
                Diag.error(
                    ErrorCodes.MP4_SLIDESHOW,
                    "VideoExporter",
                    "Slideshow MP4 export failed${if (extra.isNotBlank()) ": $extra" else ""}",
                    t
                )
                if (continuation.isActive) continuation.resume(Result.failure(t))
            }

            if (request.imageUris.isEmpty()) {
                fail(IOException("No images selected for slideshow"))
                return@suspendCancellableCoroutine
            }

            try {
                val settings = request.settings
                val sequence = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_VIDEO))
                val fadeMs = if (settings.transition == Transition.NONE) 0L
                else settings.transitionMs.coerceAtLeast(0L)
                request.imageUris.forEachIndexed { index, imageUri ->
                    val offsetMs = index * settings.slideDurationMs
                    val overlay = object : CanvasOverlay(true) {
                        override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
                            canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
                            val localMs = presentationTimeUs / 1000L
                            val globalMs = localMs + offsetMs
                            OverlayRenderer.draw(
                                canvas = canvas,
                                w = canvas.width,
                                h = canvas.height,
                                items = request.overlays,
                                timeMs = globalMs,
                                filter = request.filter,
                                drawVignette = true
                            )
                            if (fadeMs > 0L) {
                                val edge = fadeMs.coerceAtMost(settings.slideDurationMs / 2L)
                                    .coerceAtLeast(1L)
                                val fadeIn = (localMs.toFloat() / edge).coerceIn(0f, 1f)
                                val fadeOut =
                                    ((settings.slideDurationMs - localMs).toFloat() / edge)
                                        .coerceIn(0f, 1f)
                                val black = (1f - minOf(fadeIn, fadeOut)).coerceIn(0f, 1f)
                                if (black > 0.002f) {
                                    val p = Paint()
                                    p.color = Color.argb((black * 255f).toInt(), 0, 0, 0)
                                    canvas.drawRect(
                                        0f, 0f, canvas.width.toFloat(), canvas.height.toFloat(), p
                                    )
                                }
                            }
                        }
                    }
                    val mediaItem = MediaItem.Builder()
                        .setUri(imageUri)
                        .setImageDurationMs(settings.slideDurationMs)
                        .build()
                    val overlayEffect = OverlayEffect(listOf<TextureOverlay>(overlay))
                    val effectsList = videoEffects(request.filter, request.recolor, overlayEffect)
                    val edited = EditedMediaItem.Builder(mediaItem)
                        .setFrameRate(settings.fps.coerceIn(4, 30))
                        .setEffects(Effects(emptyList(), effectsList))
                        .build()
                    sequence.addItem(edited)
                }
                val composition = Composition.Builder(sequence.build()).build()

                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        Diag.info(
                            ErrorCodes.MP4_SLIDESHOW,
                            "VideoExporter",
                            "Slideshow MP4 completed: ${outputFile.name} (${outputFile.length()} bytes)"
                        )
                        if (continuation.isActive) continuation.resume(Result.success(outputFile))
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        val name = try {
                            ExportException.getErrorCodeName(exportException.errorCode)
                        } catch (_: Throwable) {
                            "unknown"
                        }
                        fail(exportException, "Transformer error $name")
                    }
                }
                val transformer = Transformer.Builder(context)
                    .setLooper(Looper.getMainLooper())
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .addListener(listener)
                    .build()
                val progressJob = makeProgressJob(transformer, onProgress)
                continuation.invokeOnCancellation {
                    try {
                        progressJob.cancel()
                        transformer.cancel()
                    } catch (_: Throwable) {
                    }
                    Diag.warn(
                        ErrorCodes.MP4_SLIDESHOW,
                        "VideoExporter",
                        "Slideshow MP4 export was cancelled"
                    )
                }
                onProgress(0f)
                Diag.info(
                    ErrorCodes.MP4_SLIDESHOW,
                    "VideoExporter",
                    "Starting slideshow MP4 export: images=${request.imageUris.size} slide=${settings.slideDurationMs}ms transition=${settings.transition} fps=${settings.fps}"
                )
                transformer.start(composition, outputFile.absolutePath)
            } catch (t: Throwable) {
                fail(t)
            }
        }
    }
}

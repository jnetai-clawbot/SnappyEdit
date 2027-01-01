package com.jnet.snappyedit.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.core.SettingsStore
import com.jnet.snappyedit.media.MediaUtils
import com.jnet.snappyedit.media.VideoInfo
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.model.OverlayKind
import com.jnet.snappyedit.model.RecolorSettings
import com.jnet.snappyedit.model.VideoSettings
import com.jnet.snappyedit.render.OverlayRenderer
import com.jnet.snappyedit.render.VideoExportRequest
import com.jnet.snappyedit.render.VideoExporter
import com.jnet.snappyedit.ui.theme.AccentCyan
import com.jnet.snappyedit.ui.theme.AccentGold
import com.jnet.snappyedit.ui.theme.AccentPink
import com.jnet.snappyedit.ui.theme.AppBackground
import com.jnet.snappyedit.ui.theme.AppCard
import com.jnet.snappyedit.ui.theme.AppSurface
import com.jnet.snappyedit.ui.theme.TextPrimary
import com.jnet.snappyedit.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(uri: Uri, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var inputFile by remember { mutableStateOf<File?>(null) }
    var videoInfo by remember { mutableStateOf<VideoInfo?>(null) }
    var loading by remember { mutableStateOf(true) }
    var currentMs by remember { mutableStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var trimStartMs by remember { mutableStateOf(0L) }
    var trimEndMs by remember { mutableStateOf(0L) }
    var filter by remember { mutableStateOf(SettingsStore.loadFilter()) }
    var recolor by remember { mutableStateOf(SettingsStore.loadRecolor()) }
    val savedVideo = remember { SettingsStore.loadVideo() }
    var speed by remember { mutableStateOf(savedVideo.speed) }
    var mute by remember { mutableStateOf(savedVideo.mute) }
    val overlays = remember { mutableStateListOf<OverlayItem>() }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(VID_TAB_ADD) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var busyTitle by remember { mutableStateOf<String?>(null) }
    var busyMessage by remember { mutableStateOf("") }
    var busyProgress by remember { mutableStateOf<Float?>(null) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultUri by remember { mutableStateOf<Uri?>(null) }
    var showTargetColors by remember { mutableStateOf(false) }
    var showReplaceColors by remember { mutableStateOf(false) }

    val exo = remember { ExoPlayer.Builder(context).build() }

    LaunchedEffect(filter) { SettingsStore.saveFilter(filter) }
    LaunchedEffect(recolor) { SettingsStore.saveRecolor(recolor) }
    LaunchedEffect(speed, mute) {
        SettingsStore.saveVideo(VideoSettings(speed = speed, mute = mute))
        try {
            exo.volume = if (mute) 0f else 1f
            exo.setPlaybackParameters(androidx.media3.common.PlaybackParameters(speed.coerceIn(0.1f, 8f)))
        } catch (t: Throwable) {
            Diag.warn(ErrorCodes.VID_PLAYBACK, "VideoEditor", "Unable to apply preview speed/volume", t)
        }
    }

    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    isPlaying = false
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Diag.error(
                    ErrorCodes.VID_PLAYBACK,
                    "VideoEditor",
                    "ExoPlayer playback error: ${error.errorCodeName}",
                    error
                )
                errorMessage = "Playback error (${ErrorCodes.VID_PLAYBACK}): ${error.errorCodeName} - ${error.message ?: "unknown"}"
            }
        }
        exo.addListener(listener)
        onDispose {
            try {
                exo.removeListener(listener)
                exo.release()
            } catch (_: Throwable) {
            }
        }
    }

    LaunchedEffect(uri) {
        loading = true
        try {
            val outcome = withContext(Dispatchers.IO) {
                val dest = File(context.cacheDir, "video_input.mp4")
                if (dest.exists()) dest.delete()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IOException("Unable to open selected video URI")
                val info = MediaUtils.getVideoInfo(context, Uri.fromFile(dest))
                dest to info
            }
            inputFile = outcome.first
            videoInfo = outcome.second
            trimStartMs = 0L
            trimEndMs = outcome.second.durationMs
            currentMs = 0L
            exo.setMediaItem(MediaItem.fromUri(Uri.fromFile(outcome.first)))
            exo.prepare()
            exo.playWhenReady = false
            Diag.info(
                ErrorCodes.VID_META,
                "VideoEditor",
                "Video ready: ${outcome.second.width}x${outcome.second.height}, ${outcome.second.durationMs}ms, rotation=${outcome.second.rotation}"
            )
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.VID_META, "VideoEditor", "Unable to prepare selected video $uri", t)
            errorMessage = "Could not open that video (${ErrorCodes.VID_META}). ${t.message ?: "Unsupported format."}"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            try {
                currentMs = exo.currentPosition.coerceAtLeast(0L)
            } catch (_: Throwable) {
            }
            delay(40)
        }
    }

    fun persistTemplate(item: OverlayItem) {
        val template = item.copy(startMs = 0L, endMs = Long.MAX_VALUE)
        when (item.kind) {
            OverlayKind.TEXT -> SettingsStore.saveTextTemplate(template)
            OverlayKind.EMOJI -> SettingsStore.saveEmojiTemplate(template)
            OverlayKind.STICKER -> SettingsStore.saveStickerTemplate(template)
        }
    }

    fun updateOverlay(updated: OverlayItem) {
        val index = overlays.indexOfFirst { it.id == updated.id }
        if (index >= 0) {
            overlays[index] = updated
            persistTemplate(updated)
        }
    }

    fun seekTo(ms: Long) {
        val total = videoInfo?.durationMs ?: 0L
        val target = ms.coerceIn(0L, total)
        try {
            exo.seekTo(target)
        } catch (_: Throwable) {
        }
        currentMs = target
    }

    fun selectOverlay(id: String?) {
        selectedId = id
        if (id != null) {
            tab = VID_TAB_EDIT
            val item = overlays.firstOrNull { it.id == id }
            if (item != null) {
                val end = if (item.endMs == Long.MAX_VALUE) (videoInfo?.durationMs ?: item.startMs) else item.endMs
                if (currentMs < item.startMs || currentMs > end) {
                    try {
                        exo.pause()
                    } catch (_: Throwable) {
                    }
                    seekTo(item.startMs)
                }
            }
        }
    }

    fun addOverlay(item: OverlayItem) {
        val total = (videoInfo?.durationMs ?: 0L).coerceAtLeast(500L)
        val start = currentMs.coerceIn(0L, (total - 100L).coerceAtLeast(0L))
        val end = (start + 3000L).coerceAtMost(total).coerceAtLeast(start + 100L).coerceAtMost(total)
        val created = item.copy(
            id = SettingsStore.newId("ov"),
            startMs = start,
            endMs = end.coerceAtLeast(start + 100L)
        )
        overlays.add(created)
        selectOverlay(created.id)
        persistTemplate(created)
        Diag.debug(
            ErrorCodes.UI_ACTION,
            "VideoEditor",
            "Added ${created.kind} overlay ${created.id} on ${start}..${created.endMs}ms"
        )
    }

    val stickerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { picked ->
        if (picked == null) {
            Diag.warn(ErrorCodes.STICKER_LOAD, "VideoEditor", "Custom sticker picker cancelled")
        } else {
            scope.launch {
                try {
                    val path = withContext(Dispatchers.IO) {
                        MediaUtils.copyStickerToInternal(context, picked)
                    }
                    addOverlay(
                        SettingsStore.loadStickerTemplate().copy(
                            kind = OverlayKind.STICKER,
                            stickerPath = path,
                            builtinSticker = ""
                        )
                    )
                } catch (t: Throwable) {
                    Diag.error(ErrorCodes.STICKER_LOAD, "VideoEditor", "Unable to import sticker", t)
                    errorMessage = "Could not import that sticker (${ErrorCodes.STICKER_LOAD}). ${t.message ?: ""}"
                }
            }
        }
    }

    fun exportVideo() {
        val info = videoInfo
        val file = inputFile
        if (info == null || file == null) {
            errorMessage = "No video loaded yet (${ErrorCodes.VID_EXPORT})."
            return
        }
        if (trimEndMs <= trimStartMs) {
            errorMessage = "Trim range is empty. Set the trim end after the trim start (${ErrorCodes.VID_EXPORT})."
            return
        }
        busyTitle = "Exporting video"
        busyMessage = "Applying overlays, speed ${speed}x, filters and trim, then encoding MP4…"
        busyProgress = 0f
        scope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    val name = MediaUtils.timestampName("SnappyEdit", "mp4")
                    val request = VideoExportRequest(
                        inputFile = file,
                        outputName = name,
                        filter = filter,
                        recolor = recolor,
                        overlays = overlays.toList(),
                        trimStartMs = trimStartMs,
                        trimEndMs = trimEndMs,
                        speed = speed,
                        mute = mute,
                        sourceDurationMs = info.durationMs
                    )
                    val exported = VideoExporter.exportVideo(
                        context = context,
                        request = request,
                        onProgress = { busyProgress = it }
                    ).getOrThrow()
                    val saved = MediaUtils.saveFileToDownloads(context, exported, name, "video/mp4")
                    name to saved
                }
                val (name, saved) = outcome
                if (saved == null) {
                    errorMessage = "Video encoded but could not be copied to Downloads ($name) (${ErrorCodes.VID_EXPORT})."
                } else {
                    resultUri = saved
                    resultMessage = "Video saved to Downloads/SnappyEdit/$name"
                    Diag.info(ErrorCodes.VID_EXPORT, "VideoEditor", "Exported video $name")
                }
            } catch (t: Throwable) {
                Diag.error(ErrorCodes.VID_EXPORT, "VideoEditor", "Video export failed", t)
                errorMessage = "Video export failed (${ErrorCodes.VID_EXPORT}): ${t.message ?: t.javaClass.simpleName}"
            } finally {
                busyTitle = null
                busyProgress = null
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        SnappyTopBar(
            title = "Edit Video",
            subtitle = if (videoInfo != null) "${overlays.size} overlay(s) • ${speed}x • ${MediaUtils.formatTimeMs(videoInfo!!.durationMs)}" else "Preparing video…",
            onBack = onBack
        ) {
            ActionButton(
                text = "Export",
                primary = true,
                enabled = videoInfo != null && inputFile != null && busyTitle == null,
                onClick = { exportVideo() }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val info = videoInfo
            if (loading) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = AccentPink)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "Preparing video…", color = TextSecondary, fontSize = 12.sp)
                }
            } else if (info != null) {
                val aspect = info.width.toFloat() / info.height.toFloat().coerceAtLeast(1f)
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val boxAspect = maxWidth.value / maxHeight.value.coerceAtLeast(0.01f)
                    val sizeModifier = if (aspect >= boxAspect) Modifier.fillMaxWidth() else Modifier.fillMaxHeight()
                    Box(
                        modifier = sizeModifier
                            .aspectRatio(aspect)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                            },
                            update = { view -> view.player = exo },
                            modifier = Modifier.matchParentSize()
                        )
                        OverlayCanvas(
                            bitmap = null,
                            items = overlays,
                            selectedId = selectedId,
                            filter = filter,
                            timeMs = currentMs,
                            modifier = Modifier.fillMaxSize(),
                            aspectRatio = aspect,
                            onSelect = { id -> selectOverlay(id) },
                            onUpdate = { updateOverlay(it) }
                        )
                    }
                }
            } else {
                Text(text = "No video loaded", color = TextSecondary, fontSize = 13.sp)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val total = (videoInfo?.durationMs ?: 1L).coerceAtLeast(1L)
            ActionButton(
                text = if (isPlaying) "Pause" else "Play",
                primary = true,
                enabled = videoInfo != null,
                onClick = {
                    try {
                        if (isPlaying) {
                            exo.pause()
                        } else {
                            if (exo.currentPosition >= trimEndMs - 50L || exo.currentPosition < trimStartMs) {
                                seekTo(trimStartMs)
                            }
                            exo.play()
                        }
                    } catch (t: Throwable) {
                        Diag.error(ErrorCodes.VID_PLAYBACK, "VideoEditor", "Play/pause failed", t)
                    }
                }
            )
            Spacer(modifier = Modifier.width(8.dp))
            Slider(
                value = currentMs.toFloat().coerceIn(0f, total.toFloat()),
                onValueChange = { value ->
                    seekTo(value.toLong())
                },
                valueRange = 0f..total.toFloat(),
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = AccentPink,
                    activeTrackColor = AccentPink,
                    inactiveTrackColor = AppSurface
                )
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${OverlayRendererTime(currentMs)} / ${OverlayRendererTime(total)}",
                color = TextSecondary,
                fontSize = 10.sp
            )
        }
        Spacer(modifier = Modifier.height(4.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(370.dp)
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(AppSurface)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            ChipRow(
                items = listOf(
                    VID_TAB_ADD to "Add",
                    VID_TAB_EDIT to "Edit",
                    VID_TAB_TIMELINE to "Timeline",
                    VID_TAB_FILTERS to "Filters",
                    VID_TAB_SPEED to "Speed"
                ),
                selected = tab,
                onSelect = { tab = it }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when (tab) {
                    VID_TAB_ADD -> OverlayAddPanel(
                        onAdd = { addOverlay(it) },
                        onRequestCustomSticker = { stickerPicker.launch("image/*") }
                    )
                    VID_TAB_EDIT -> {
                        val selected = overlays.firstOrNull { it.id == selectedId }
                        if (selected == null) {
                            Text(
                                text = "No overlay selected. Tap an overlay on the video, or add one in the Add tab. Use the Timeline tab to move and retime overlays precisely; the Edit tab shows start/end time sliders and animation controls.",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            )
                        } else {
                            OverlayEditPanel(
                                item = selected,
                                durationMs = videoInfo?.durationMs ?: 1L,
                                playheadMs = currentMs,
                                onUpdate = { updateOverlay(it) },
                                onDelete = {
                                    overlays.removeAll { it.id == selected.id }
                                    selectedId = null
                                    tab = VID_TAB_ADD
                                }
                            )
                        }
                    }
                    VID_TAB_TIMELINE -> {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SectionLabel("Trim video")
                            Spacer(modifier = Modifier.height(6.dp))
                            val total = (videoInfo?.durationMs ?: 1L).coerceAtLeast(1L)
                            Text(
                                text = "Keep ${OverlayRendererTime(trimStartMs)} → ${OverlayRendererTime(trimEndMs)}  (${OverlayRendererTime((trimEndMs - trimStartMs).coerceAtLeast(0L))})",
                                color = AccentCyan,
                                fontSize = 11.sp
                            )
                            LabeledSlider(
                                label = "Trim start",
                                value = trimStartMs.toFloat(),
                                valueRange = 0f..total.toFloat(),
                                onValueChange = { v ->
                                    trimStartMs = v.toLong().coerceIn(0L, (trimEndMs - 100L).coerceAtLeast(0L))
                                },
                                valueText = OverlayRendererTime(trimStartMs)
                            )
                            LabeledSlider(
                                label = "Trim end",
                                value = trimEndMs.toFloat(),
                                valueRange = 0f..total.toFloat(),
                                onValueChange = { v ->
                                    trimEndMs = v.toLong().coerceIn((trimStartMs + 100L).coerceAtMost(total), total)
                                },
                                valueText = OverlayRendererTime(trimEndMs)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActionButton(
                                    text = "Trim start = playhead",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        trimStartMs = currentMs.coerceIn(0L, (trimEndMs - 100L).coerceAtLeast(0L))
                                    }
                                )
                                ActionButton(
                                    text = "Trim end = playhead",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        trimEndMs = currentMs.coerceIn((trimStartMs + 100L).coerceAtMost(total), total)
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            SectionLabel("Overlay timeline")
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap a bar to select it, drag a bar to move it in time, or drag its left/right edges to change when it appears and disappears. Tap empty space to move the playhead. The selected overlay is outlined on the preview where you can drag, pinch to resize and rotate it.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            VideoTimeline(
                                overlays = overlays.toList(),
                                selectedId = selectedId,
                                durationMs = total,
                                currentMs = currentMs,
                                trimStartMs = trimStartMs,
                                trimEndMs = trimEndMs,
                                onSelect = { id -> selectOverlay(id) },
                                onUpdate = { updateOverlay(it) },
                                onSeek = { target -> seekTo(target) }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            val selected = overlays.firstOrNull { it.id == selectedId }
                            if (selected != null) {
                                Text(
                                    text = "Selected: ${OverlayRenderer.describe(selected)}  •  ${OverlayRendererTime(selected.startMs)} → ${OverlayRendererTime(if (selected.endMs == Long.MAX_VALUE) total else selected.endMs)}",
                                    color = TextPrimary,
                                    fontSize = 11.sp
                                )
                            } else {
                                Text(
                                    text = "No overlay selected — add one from the Add tab.",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                    VID_TAB_FILTERS -> {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SectionLabel("Filters")
                            Spacer(modifier = Modifier.height(6.dp))
                            ChipRow(
                                items = FilterSettings.presetNames.map { it to it },
                                selected = filter.preset,
                                onSelect = { filter = FilterSettings.preset(it) }
                            )
                            LabeledSlider(
                                label = "Brightness",
                                value = filter.brightness,
                                valueRange = -1f..1f,
                                onValueChange = { filter = filter.copy(brightness = it, preset = "Custom") }
                            )
                            LabeledSlider(
                                label = "Contrast",
                                value = filter.contrast,
                                valueRange = -1f..1f,
                                onValueChange = { filter = filter.copy(contrast = it, preset = "Custom") }
                            )
                            LabeledSlider(
                                label = "Saturation",
                                value = filter.saturation,
                                valueRange = -1f..1f,
                                onValueChange = { filter = filter.copy(saturation = it, preset = "Custom") }
                            )
                            LabeledSlider(
                                label = "Hue shift",
                                value = filter.hue,
                                valueRange = -180f..180f,
                                onValueChange = { filter = filter.copy(hue = it, preset = "Custom") },
                                valueText = "${filter.hue.toInt()}°"
                            )
                            LabeledSlider(
                                label = "Warmth",
                                value = filter.warmth,
                                valueRange = -1f..1f,
                                onValueChange = { filter = filter.copy(warmth = it, preset = "Custom") }
                            )
                            LabeledSlider(
                                label = "Vignette",
                                value = filter.vignette,
                                valueRange = 0f..1f,
                                onValueChange = { filter = filter.copy(vignette = it, preset = "Custom") },
                                valueText = "${(filter.vignette * 100).toInt()}%"
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            SectionLabel("Selective recolour (video shader)")
                            Spacer(modifier = Modifier.height(6.dp))
                            ToggleRow(
                                label = "Enable recolour",
                                checked = recolor.enabled,
                                onCheckedChange = { recolor = recolor.copy(enabled = it) }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            ColorSwatchRow(
                                label = "Colour to replace (target)",
                                color = recolor.targetColor,
                                onClick = { showTargetColors = true }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            ColorSwatchRow(
                                label = "Replace with",
                                color = recolor.replaceColor,
                                onClick = { showReplaceColors = true }
                            )
                            LabeledSlider(
                                label = "Tolerance",
                                value = recolor.tolerance,
                                valueRange = 0f..1f,
                                onValueChange = { recolor = recolor.copy(tolerance = it) },
                                valueText = "${(recolor.tolerance * 100).toInt()}%"
                            )
                            LabeledSlider(
                                label = "Strength",
                                value = recolor.strength,
                                valueRange = 0f..1f,
                                onValueChange = { recolor = recolor.copy(strength = it) },
                                valueText = "${(recolor.strength * 100).toInt()}%"
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Recolour for video is applied by a GPU shader on export; the preview shows filters and overlays live, while the recolour result appears in the exported file.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                    else -> {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SectionLabel("Speed")
                            Spacer(modifier = Modifier.height(6.dp))
                            val speedPresets = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f)
                            ChipRow(
                                items = speedPresets.map { v ->
                                    v.toString() to (v.toString().removeSuffix(".0") + "x")
                                },
                                selected = speedPresets.firstOrNull { abs(it - speed) < 0.001f }?.toString() ?: "",
                                onSelect = { speed = it.toFloat() }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LabeledSlider(
                                label = "Fine speed",
                                value = speed,
                                valueRange = 0.25f..4f,
                                onValueChange = { speed = it },
                                valueText = String.format("%.2fx", speed)
                            )
                            val total = (videoInfo?.durationMs ?: 0L)
                            val kept = (trimEndMs - trimStartMs).coerceAtLeast(0L)
                            Text(
                                text = "Trimmed source: ${OverlayRendererTime(kept)}  •  Exported duration at ${String.format("%.2fx", speed)}: ${OverlayRendererTime((kept / speed).toLong())}  •  ${if (mute) "audio muted" else "audio kept (speed-adjusted)"}",
                                color = AccentCyan,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            ToggleRow(
                                label = "Mute audio",
                                checked = mute,
                                onCheckedChange = { mute = it }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Speed change is applied to both video and audio in the exported MP4. Overlay timings follow the original source timeline, so stickers stay at the right moment and place at any speed. The preview plays at the selected speed too.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
    }

    if (showTargetColors) {
        ColorPickerDialog(
            initialColor = recolor.targetColor,
            title = "Target colour to replace",
            onDismiss = { showTargetColors = false },
            onPick = { color ->
                showTargetColors = false
                recolor = recolor.copy(targetColor = color, enabled = true)
            }
        )
    }
    if (showReplaceColors) {
        ColorPickerDialog(
            initialColor = recolor.replaceColor,
            title = "Replace with colour",
            onDismiss = { showReplaceColors = false },
            onPick = { color ->
                showReplaceColors = false
                recolor = recolor.copy(replaceColor = color, enabled = true)
            }
        )
    }
    if (errorMessage != null) {
        ErrorDialog(message = errorMessage!!, onDismiss = { errorMessage = null })
    }
    if (busyTitle != null) {
        BusyDialog(title = busyTitle!!, message = busyMessage, progress = busyProgress)
    }
    if (resultMessage != null) {
        val savedUri = resultUri
        ResultDialog(
            title = "Video exported",
            message = resultMessage!!,
            onShare = if (savedUri != null) {
                { MediaUtils.shareFile(context, savedUri, "video/mp4", "Share exported video") }
            } else null,
            onDismiss = {
                resultMessage = null
                resultUri = null
            }
        )
    }
}

private fun OverlayRendererTime(ms: Long): String = MediaUtils.formatTimeMs(ms)

@Composable
private fun VideoTimeline(
    overlays: List<OverlayItem>,
    selectedId: String?,
    durationMs: Long,
    currentMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    onSelect: (String?) -> Unit,
    onUpdate: (OverlayItem) -> Unit,
    onSeek: (Long) -> Unit
) {
    val localDensity = LocalDensity.current
    val rulerPx = with(localDensity) { 22.dp.toPx() }
    val hitPad = with(localDensity) { 14.dp.toPx() }
    var canvasSize by remember { mutableStateOf(IntSize(0, 0)) }
    val currentOverlays by rememberUpdatedState(overlays)
    val currentDuration by rememberUpdatedState(durationMs)
    val currentSelected by rememberUpdatedState(selectedId)

    val heightDp = 46.dp + 26.dp * overlays.size.coerceIn(1, 4).toFloat()

    fun findHit(x: Float, y: Float): Pair<OverlayItem?, String> {
        val list = currentOverlays
        val w = canvasSize.width.toFloat()
        val h = canvasSize.height.toFloat()
        val dur = currentDuration.coerceAtLeast(1L)
        if (w <= 0f || h <= 0f) return null to "seek"
        val count = list.size.coerceAtLeast(1)
        val laneH = (h - rulerPx) / count
        for ((index, item) in list.withIndex()) {
            val laneTop = rulerPx + index * laneH
            if (y in laneTop..(laneTop + laneH)) {
                val left = item.startMs.toFloat() / dur.toFloat() * w
                val endMs = if (item.endMs == Long.MAX_VALUE) dur else item.endMs
                val right = endMs.toFloat() / dur.toFloat() * w
                if (x in (left - hitPad)..(right + hitPad)) {
                    val nearLeft = abs(x - left) <= hitPad
                    val nearRight = abs(x - right) <= hitPad
                    val mode = when {
                        nearLeft && !nearRight -> "start"
                        nearRight && !nearLeft -> "end"
                        else -> "move"
                    }
                    return item to mode
                }
            }
        }
        return null to "seek"
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp)
            .clip(RoundedCornerShape(14.dp))
            .background(AppCard)
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val w = canvasSize.width.toFloat()
                    val dur = currentDuration.coerceAtLeast(1L)
                    if (w <= 0f) return@detectTapGestures
                    val (item, _) = findHit(pos.x, pos.y)
                    if (item != null) {
                        onSelect(item.id)
                    } else {
                        onSelect(null)
                        onSeek((pos.x / w * dur).toLong().coerceIn(0L, dur))
                    }
                }
            }
            .pointerInput(Unit) {
                var mode = "none"
                var dragId: String? = null
                var baseStart = 0L
                var baseEnd = 0L
                var accumulated = 0f
                detectDragGestures(
                    onDragStart = { pos ->
                        val w = canvasSize.width.toFloat()
                        val dur = currentDuration.coerceAtLeast(1L)
                        if (w <= 0f) return@detectDragGestures
                        val (item, hitMode) = findHit(pos.x, pos.y)
                        accumulated = 0f
                        if (item != null) {
                            mode = hitMode
                            dragId = item.id
                            baseStart = item.startMs
                            baseEnd = if (item.endMs == Long.MAX_VALUE) dur else item.endMs
                            onSelect(item.id)
                        } else {
                            mode = "seek"
                            dragId = null
                            onSelect(null)
                            onSeek((pos.x / w * dur).toLong().coerceIn(0L, dur))
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val w = canvasSize.width.toFloat()
                        val dur = currentDuration.coerceAtLeast(1L)
                        if (w <= 0f) return@detectDragGestures
                        when (mode) {
                            "seek" -> {
                                val x = change.position.x.coerceIn(0f, w)
                                onSeek((x / w * dur).toLong().coerceIn(0L, dur))
                            }
                            "move", "start", "end" -> {
                                accumulated += dragAmount.x
                                val delta = (accumulated / w * dur).toLong()
                                val item = currentOverlays.firstOrNull { it.id == dragId }
                                    ?: return@detectDragGestures
                                when (mode) {
                                    "move" -> {
                                        val len = (baseEnd - baseStart).coerceAtLeast(50L)
                                        val ns = (baseStart + delta).coerceIn(
                                            0L,
                                            (dur - len).coerceAtLeast(0L)
                                        )
                                        val ne = (ns + len).coerceAtMost(dur)
                                        onUpdate(item.copy(startMs = ns, endMs = ne))
                                    }
                                    "start" -> {
                                        val ns = (baseStart + delta).coerceIn(
                                            0L,
                                            (baseEnd - 100L).coerceAtLeast(0L)
                                        )
                                        onUpdate(item.copy(startMs = ns, endMs = baseEnd))
                                    }
                                    "end" -> {
                                        val ne = (baseEnd + delta).coerceIn(
                                            (baseStart + 100L).coerceAtMost(dur),
                                            dur
                                        )
                                        onUpdate(item.copy(startMs = baseStart, endMs = ne))
                                    }
                                }
                            }
                        }
                    },
                    onDragEnd = { mode = "none"; dragId = null },
                    onDragCancel = { mode = "none"; dragId = null }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val dur = durationMs.coerceAtLeast(1L)
        val list = overlays
        val count = list.size.coerceAtLeast(1)
        val laneH = (h - rulerPx) / count
        val tickPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = TextSecondary.toArgb()
            textSize = with(localDensity) { 9.dp.toPx() }
        }
        val rulerColor = TextSecondary.copy(alpha = 0.35f)

        // Trimmed-away regions
        val trimStartX = (trimStartMs.toFloat() / dur.toFloat()) * w
        val trimEndX = (trimEndMs.toFloat() / dur.toFloat()) * w
        if (trimStartX > 0f) {
            drawRect(color = Color.Black.copy(alpha = 0.5f), topLeft = Offset(0f, 0f), size = Size(trimStartX, h))
        }
        if (trimEndX < w) {
            drawRect(
                color = Color.Black.copy(alpha = 0.5f),
                topLeft = Offset(trimEndX, 0f),
                size = Size((w - trimEndX).coerceAtLeast(0f), h)
            )
        }

        // Ruler ticks
        for (i in 0..10) {
            val x = w * i / 10f
            drawLine(rulerColor, Offset(x, 0f), Offset(x, rulerPx * 0.35f), strokeWidth = 1.5f)
        }
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.drawText("0:00.0", 4.dp.toPx(), rulerPx * 0.8f, tickPaint)
            val mid = if (dur > 0) dur / 2 else 0
            val midText = MediaUtils.formatTimeMs(mid)
            native.drawText(
                midText,
                w / 2f - tickPaint.measureText(midText) / 2f,
                rulerPx * 0.8f,
                tickPaint
            )
            val endText = MediaUtils.formatTimeMs(dur)
            native.drawText(endText, w - tickPaint.measureText(endText) - 4.dp.toPx(), rulerPx * 0.8f, tickPaint)
        }

        // Overlay bars
        for ((index, item) in list.withIndex()) {
            val laneTop = rulerPx + index * laneH
            val barTop = laneTop + 3.dp.toPx()
            val barHeight = (laneH - 6.dp.toPx()).coerceAtLeast(8.dp.toPx())
            val startMs = item.startMs.coerceAtLeast(0L)
            val endMs = if (item.endMs == Long.MAX_VALUE) dur else item.endMs
            val left = (startMs.toFloat() / dur.toFloat() * w).coerceIn(0f, w)
            val right = (endMs.toFloat() / dur.toFloat() * w).coerceIn(0f, w)
            val barWidth = (right - left).coerceAtLeast(10.dp.toPx())
            val color = when (item.kind) {
                OverlayKind.TEXT -> AccentPink
                OverlayKind.EMOJI -> AccentGold
                else -> AccentCyan
            }
            drawRoundRect(
                color = color.copy(alpha = if (item.id == selectedId) 0.95f else 0.65f),
                topLeft = Offset(left, barTop),
                size = Size(barWidth.coerceAtMost(w - left), barHeight),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            if (item.id == selectedId) {
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(left, barTop),
                    size = Size(barWidth.coerceAtMost(w - left), barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
                val handleW = 4.dp.toPx()
                drawRect(
                    color = Color.White,
                    topLeft = Offset(left, barTop),
                    size = Size(handleW, barHeight)
                )
                drawRect(
                    color = Color.White,
                    topLeft = Offset((left + barWidth.coerceAtMost(w - left) - handleW), barTop),
                    size = Size(handleW, barHeight)
                )
            }
        }

        // Playhead
        val playheadX = (currentMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f) * w
        drawLine(
            color = Color.White,
            start = Offset(playheadX, 0f),
            end = Offset(playheadX, h),
            strokeWidth = 1.5.dp.toPx()
        )
        drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = Offset(playheadX, 4.dp.toPx()))
    }
}

private const val VID_TAB_ADD = "add"
private const val VID_TAB_EDIT = "edit"
private const val VID_TAB_TIMELINE = "timeline"
private const val VID_TAB_FILTERS = "filters"
private const val VID_TAB_SPEED = "speed"

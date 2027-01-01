package com.jnet.snappyedit.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.core.SettingsStore
import com.jnet.snappyedit.media.MediaUtils
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.FitMode
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.model.OverlayKind
import com.jnet.snappyedit.model.RecolorSettings
import com.jnet.snappyedit.model.SlideshowSettings
import com.jnet.snappyedit.model.Transition
import com.jnet.snappyedit.render.ImageEffects
import com.jnet.snappyedit.render.SlideshowExporter
import com.jnet.snappyedit.render.VideoExporter
import com.jnet.snappyedit.render.SlideshowExportRequest
import com.jnet.snappyedit.ui.theme.AccentCyan
import com.jnet.snappyedit.ui.theme.AccentPink
import com.jnet.snappyedit.ui.theme.AppBackground
import com.jnet.snappyedit.ui.theme.AppSurface
import com.jnet.snappyedit.ui.theme.TextPrimary
import com.jnet.snappyedit.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun SlideshowScreen(uris: List<Uri>, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf(SettingsStore.loadSlideshow()) }
    var filter by remember { mutableStateOf(SettingsStore.loadFilter()) }
    var recolor by remember { mutableStateOf(SettingsStore.loadRecolor()) }
    val overlays = remember { mutableStateListOf<OverlayItem>() }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(SS_TAB_OVERLAYS) }
    var posterBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var recoloredPoster by remember { mutableStateOf<Bitmap?>(null) }
    var loadingPoster by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var busyTitle by remember { mutableStateOf<String?>(null) }
    var busyMessage by remember { mutableStateOf("") }
    var busyProgress by remember { mutableStateOf<Float?>(null) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultUri by remember { mutableStateOf<Uri?>(null) }
    var resultMime by remember { mutableStateOf("image/gif") }
    var showTargetColors by remember { mutableStateOf(false) }
    var showReplaceColors by remember { mutableStateOf(false) }

    val totalDurationMs = (settings.slideDurationMs * uris.size).coerceAtLeast(1L)

    LaunchedEffect(settings) { SettingsStore.saveSlideshow(settings) }
    LaunchedEffect(filter) { SettingsStore.saveFilter(filter) }
    LaunchedEffect(recolor) { SettingsStore.saveRecolor(recolor) }

    LaunchedEffect(uris) {
        loadingPoster = true
        try {
            val first = uris.firstOrNull() ?: return@LaunchedEffect
            val bmp = withContext(Dispatchers.IO) { MediaUtils.loadBitmap(context, first, 1000) }
            posterBitmap = bmp
            Diag.info(
                ErrorCodes.GIF_LOAD,
                "Slideshow",
                "Slideshow ready with ${uris.size} images, poster ${bmp.width}x${bmp.height}"
            )
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.GIF_LOAD, "Slideshow", "Unable to load first slideshow image", t)
            errorMessage = "Could not load the first image (${ErrorCodes.GIF_LOAD}). ${t.message ?: ""}"
        } finally {
            loadingPoster = false
        }
    }

    LaunchedEffect(posterBitmap, filter, recolor) {
        val src = posterBitmap
        if (src == null || !recolor.isActive) {
            recoloredPoster = null
            return@LaunchedEffect
        }
        delay(120)
        val preview = withContext(Dispatchers.Default) {
            try {
                val filtered = ImageEffects.applyFilter(src, filter)
                val recolored = ImageEffects.applyRecolor(filtered, recolor)
                if (recolored !== filtered) filtered.recycle()
                ImageEffects.scaleToMax(recolored, 900)
            } catch (t: Throwable) {
                Diag.error(ErrorCodes.IMG_FILTER, "Slideshow", "Poster recolour preview failed", t)
                null
            }
        }
        if (isActive && preview != null) recoloredPoster = preview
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

    fun addOverlay(item: OverlayItem) {
        val created = item.copy(
            id = SettingsStore.newId("ov"),
            startMs = 0L,
            endMs = totalDurationMs
        )
        overlays.add(created)
        selectedId = created.id
        tab = SS_TAB_EDIT
        persistTemplate(created)
    }

    val stickerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { picked ->
        if (picked == null) {
            Diag.warn(ErrorCodes.STICKER_LOAD, "Slideshow", "Custom sticker picker cancelled")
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
                    Diag.error(ErrorCodes.STICKER_LOAD, "Slideshow", "Unable to import sticker", t)
                    errorMessage = "Could not import that sticker (${ErrorCodes.STICKER_LOAD}). ${t.message ?: ""}"
                }
            }
        }
    }

    fun exportGif() {
        busyTitle = "Creating animated GIF"
        busyMessage = "Rendering ${uris.size} photos with transitions and overlays…"
        busyProgress = 0f
        scope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    val loaded = SlideshowExporter.loadImages(context, uris, settings.maxSize)
                        .getOrThrow()
                    val processed = ArrayList<Bitmap>(loaded.size)
                    val effectiveFilter: FilterSettings
                    if (recolor.isActive) {
                        for (bmp in loaded) {
                            try {
                                val f = ImageEffects.applyFilter(bmp, filter)
                                val r = ImageEffects.applyRecolor(f, recolor)
                                if (r !== f) f.recycle()
                                processed.add(r)
                                if (r !== bmp) bmp.recycle()
                            } catch (t: Throwable) {
                                Diag.warn(ErrorCodes.GIF_LOAD, "Slideshow", "Recolour prep failed for one image", t)
                                processed.add(bmp)
                            }
                        }
                        effectiveFilter = FilterSettings(vignette = filter.vignette)
                    } else {
                        processed.addAll(loaded)
                        effectiveFilter = filter
                    }
                    val name = MediaUtils.timestampName("SnappyEdit", "gif")
                    val file = try {
                        SlideshowExporter.exportGif(
                            context = context,
                            images = processed,
                            settings = settings,
                            filter = effectiveFilter,
                            overlays = overlays.toList(),
                            outputName = name,
                            onProgress = { busyProgress = it }
                        ).getOrThrow()
                    } finally {
                        processed.forEach { if (!it.isRecycled) it.recycle() }
                    }
                    val saved = MediaUtils.saveFileToDownloads(context, file, name, "image/gif")
                    name to saved
                }
                val (name, saved) = outcome
                if (saved == null) {
                    errorMessage = "GIF created but could not be copied to Downloads ($name) (${ErrorCodes.GIF_ENCODE})."
                } else {
                    resultMime = "image/gif"
                    resultUri = saved
                    resultMessage = "Animated GIF saved to Downloads/SnappyEdit/$name"
                    Diag.info(ErrorCodes.GIF_ENCODE, "Slideshow", "Exported GIF $name")
                }
            } catch (t: Throwable) {
                Diag.error(ErrorCodes.GIF_ENCODE, "Slideshow", "GIF export failed", t)
                errorMessage = "GIF export failed (${ErrorCodes.GIF_ENCODE}): ${t.message ?: t.javaClass.simpleName}"
            } finally {
                busyTitle = null
                busyProgress = null
            }
        }
    }

    fun exportMp4() {
        busyTitle = "Creating MP4 video"
        busyMessage = "Encoding photos with transitions and overlays…"
        busyProgress = 0f
        scope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    val name = MediaUtils.timestampName("SnappyEdit", "mp4")
                    val file = VideoExporter.exportSlideshowMp4(
                        context = context,
                        request = SlideshowExportRequest(
                            imageUris = uris,
                            outputName = name,
                            settings = settings,
                            filter = filter,
                            recolor = recolor,
                            overlays = overlays.toList()
                        ),
                        onProgress = { busyProgress = it }
                    ).getOrThrow()
                    val saved = MediaUtils.saveFileToDownloads(context, file, name, "video/mp4")
                    name to saved
                }
                val (name, saved) = outcome
                if (saved == null) {
                    errorMessage = "MP4 created but could not be copied to Downloads ($name) (${ErrorCodes.MP4_SLIDESHOW})."
                } else {
                    resultMime = "video/mp4"
                    resultUri = saved
                    resultMessage = "MP4 video saved to Downloads/SnappyEdit/$name"
                    Diag.info(ErrorCodes.MP4_SLIDESHOW, "Slideshow", "Exported MP4 $name")
                }
            } catch (t: Throwable) {
                Diag.error(ErrorCodes.MP4_SLIDESHOW, "Slideshow", "MP4 export failed", t)
                errorMessage = "MP4 export failed (${ErrorCodes.MP4_SLIDESHOW}): ${t.message ?: t.javaClass.simpleName}"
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
            title = "Photos → GIF / MP4",
            subtitle = "${uris.size} photos • ${settings.fps} fps • ${settings.transition} transition",
            onBack = onBack
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = posterBitmap
            if (loadingPoster) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = AccentPink)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "Loading photos…", color = TextSecondary, fontSize = 12.sp)
                }
            } else if (bmp != null) {
                val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val boxAspect = maxWidth.value / maxHeight.value.coerceAtLeast(0.01f)
                    val displayFilter = if (recolor.isActive) FilterSettings(vignette = filter.vignette) else filter
                    val displayBitmap = if (recolor.isActive) recoloredPoster ?: bmp else bmp
                    OverlayCanvas(
                        bitmap = displayBitmap,
                        items = overlays,
                        selectedId = selectedId,
                        filter = displayFilter,
                        timeMs = null,
                        aspectRatio = aspect,
                        modifier = if (aspect >= boxAspect) Modifier.fillMaxWidth() else Modifier.fillMaxHeight(),
                        onSelect = { id ->
                            selectedId = id
                            if (id != null) tab = SS_TAB_EDIT
                        },
                        onUpdate = { updateOverlay(it) }
                    )
                }
            } else {
                Text(text = "No preview available", color = TextSecondary, fontSize = 13.sp)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(AppSurface)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            ChipRow(
                items = listOf(
                    SS_TAB_OVERLAYS to "Add",
                    SS_TAB_EDIT to "Edit",
                    SS_TAB_STYLE to "Style",
                    SS_TAB_EXPORT to "Export"
                ),
                selected = tab,
                onSelect = { tab = it }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when (tab) {
                    SS_TAB_OVERLAYS -> OverlayAddPanel(
                        onAdd = { addOverlay(it) },
                        onRequestCustomSticker = { stickerPicker.launch("image/*") }
                    )
                    SS_TAB_EDIT -> {
                        val selected = overlays.firstOrNull { it.id == selectedId }
                        if (selected == null) {
                            Text(
                                text = "No overlay selected. Add text, emoji or a sticker in the Add tab, then tap it on the preview to edit. Overlays can be timed across the whole slideshow timeline.",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            )
                        } else {
                            OverlayEditPanel(
                                item = selected,
                                durationMs = totalDurationMs,
                                playheadMs = 0L,
                                onUpdate = { updateOverlay(it) },
                                onDelete = {
                                    overlays.removeAll { it.id == selected.id }
                                    selectedId = null
                                    tab = SS_TAB_OVERLAYS
                                }
                            )
                        }
                    }
                    SS_TAB_STYLE -> {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SectionLabel("Slideshow")
                            Spacer(modifier = Modifier.height(6.dp))
                            LabeledSlider(
                                label = "Seconds per photo",
                                value = settings.slideDurationMs / 1000f,
                                valueRange = 0.5f..10f,
                                onValueChange = {
                                    settings = settings.copy(slideDurationMs = (it * 1000f).toLong())
                                },
                                valueText = String.format("%.1f s", settings.slideDurationMs / 1000f)
                            )
                            Text(text = "Transition (GIF: all types • MP4: fade)", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            ChipRow(
                                items = Transition.all,
                                selected = settings.transition,
                                onSelect = { settings = settings.copy(transition = it) }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LabeledSlider(
                                label = "Transition duration",
                                value = settings.transitionMs / 1000f,
                                valueRange = 0f..2f,
                                onValueChange = {
                                    settings = settings.copy(transitionMs = (it * 1000f).toLong())
                                },
                                valueText = String.format("%.1f s", settings.transitionMs / 1000f)
                            )
                            Text(text = "Frame rate", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            ChipRow(
                                items = listOf("8", "12", "15", "24", "30").map { it to "$it fps" },
                                selected = settings.fps.toString(),
                                onSelect = { settings = settings.copy(fps = it.toInt()) }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = "GIF size", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            ChipRow(
                                items = listOf("360", "480", "720", "960").map { it to "$it px" },
                                selected = settings.maxSize.toString(),
                                onSelect = { settings = settings.copy(maxSize = it.toInt()) }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = "Photo fit", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            ChipRow(
                                items = FitMode.all,
                                selected = settings.fitMode,
                                onSelect = { settings = settings.copy(fitMode = it) }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            ToggleRow(
                                label = "Loop GIF forever",
                                checked = settings.loop,
                                onCheckedChange = { settings = settings.copy(loop = it) }
                            )
                            Spacer(modifier = Modifier.height(12.dp))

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
                            Spacer(modifier = Modifier.height(12.dp))

                            SectionLabel("Selective recolour")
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
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                    else -> {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SectionLabel("Export animated result")
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Duration: ${MediaUtils.formatTimeMs(totalDurationMs)} • ${uris.size} photos • ${settings.fps} fps • ${settings.slideDurationMs / 1000f}s per photo • transition: ${settings.transition}",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            RowButtons(
                                leftText = "Create GIF",
                                rightText = "Create MP4",
                                enabled = busyTitle == null && uris.isNotEmpty(),
                                onLeft = { exportGif() },
                                onRight = { exportMp4() }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "GIF files use all transition types (fade, crossfade, slide, zoom, wipe) with overlays and filters applied. MP4 uses fade transitions rendered by the Media3 encoder and keeps full video quality/audio-less output.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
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
        val mime = resultMime
        ResultDialog(
            title = if (mime == "image/gif") "GIF created" else "MP4 created",
            message = resultMessage!!,
            onShare = if (savedUri != null) {
                { MediaUtils.shareFile(context, savedUri, mime, "Share slideshow") }
            } else null,
            onDismiss = {
                resultMessage = null
                resultUri = null
            }
        )
    }
}

@Composable
private fun RowButtons(
    leftText: String,
    rightText: String,
    enabled: Boolean,
    onLeft: () -> Unit,
    onRight: () -> Unit
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
    ) {
        ActionButton(
            text = leftText,
            primary = true,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            onClick = onLeft
        )
        ActionButton(
            text = rightText,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            onClick = onRight
        )
    }
}

private const val SS_TAB_OVERLAYS = "add"
private const val SS_TAB_EDIT = "edit"
private const val SS_TAB_STYLE = "style"
private const val SS_TAB_EXPORT = "export"

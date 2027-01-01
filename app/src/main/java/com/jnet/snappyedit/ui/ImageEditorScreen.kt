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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.core.SettingsStore
import com.jnet.snappyedit.media.MediaUtils
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.model.OverlayKind
import com.jnet.snappyedit.model.RecolorSettings
import com.jnet.snappyedit.render.ImageEffects
import com.jnet.snappyedit.render.OverlayRenderer
import com.jnet.snappyedit.ui.theme.AppBackground
import com.jnet.snappyedit.ui.theme.AppSurface
import com.jnet.snappyedit.ui.theme.TextPrimary
import com.jnet.snappyedit.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
fun ImageEditorScreen(uri: Uri, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var recoloredPreview by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(true) }
    var filter by remember { mutableStateOf(SettingsStore.loadFilter()) }
    var recolor by remember { mutableStateOf(SettingsStore.loadRecolor()) }
    val overlays = remember { mutableStateListOf<OverlayItem>() }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(TAB_ADD) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultUri by remember { mutableStateOf<Uri?>(null) }
    var showTargetColors by remember { mutableStateOf(false) }
    var showReplaceColors by remember { mutableStateOf(false) }

    LaunchedEffect(filter) { SettingsStore.saveFilter(filter) }
    LaunchedEffect(recolor) { SettingsStore.saveRecolor(recolor) }

    LaunchedEffect(uri) {
        loading = true
        try {
            val bmp = withContext(Dispatchers.IO) { MediaUtils.loadBitmap(context, uri, 2048) }
            baseBitmap = bmp
            Diag.info(
                ErrorCodes.IMG_LOAD,
                "ImageEditor",
                "Loaded image ${bmp.width}x${bmp.height} from $uri"
            )
        } catch (t: OutOfMemoryError) {
            Diag.error(ErrorCodes.IMG_OOM, "ImageEditor", "Out of memory decoding image $uri", t)
            errorMessage = "The selected image is too large to decode (${ErrorCodes.IMG_OOM}). Try a smaller image."
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.IMG_LOAD, "ImageEditor", "Failed to load image $uri", t)
            errorMessage = "Could not open the selected image (${ErrorCodes.IMG_LOAD}). ${t.message ?: "Unsupported file or unreadable URI."}"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(baseBitmap, filter, recolor) {
        val src = baseBitmap
        if (src == null || !recolor.isActive) {
            recoloredPreview = null
            return@LaunchedEffect
        }
        delay(120)
        val preview = withContext(Dispatchers.Default) {
            try {
                val filtered = ImageEffects.applyFilter(src, filter)
                val recolored = ImageEffects.applyRecolor(filtered, recolor)
                if (recolored !== filtered) filtered.recycle()
                ImageEffects.scaleToMax(recolored, 1200)
            } catch (t: Throwable) {
                Diag.error(ErrorCodes.IMG_FILTER, "ImageEditor", "Recolour preview failed", t)
                null
            }
        }
        if (isActive && preview != null) recoloredPreview = preview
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

    fun addOverlay(item: OverlayItem): OverlayItem {
        val created = item.copy(
            id = SettingsStore.newId("ov"),
            startMs = 0L,
            endMs = Long.MAX_VALUE
        )
        overlays.add(created)
        selectedId = created.id
        tab = TAB_EDIT
        persistTemplate(created)
        Diag.debug(ErrorCodes.UI_ACTION, "ImageEditor", "Added overlay ${created.kind} ${created.id}")
        return created
    }

    val stickerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { picked ->
        if (picked == null) {
            Diag.warn(ErrorCodes.STICKER_LOAD, "ImageEditor", "Custom sticker picker cancelled")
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
                    Diag.error(
                        ErrorCodes.STICKER_LOAD,
                        "ImageEditor",
                        "Unable to import custom sticker",
                        t
                    )
                    errorMessage = "Could not import that sticker (${ErrorCodes.STICKER_LOAD}). ${t.message ?: ""}"
                }
            }
        }
    }

    fun exportImage() {
        val src = baseBitmap
        if (src == null) {
            errorMessage = "No image loaded yet (${ErrorCodes.IMG_EXPORT})."
            return
        }
        busy = true
        scope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    val filtered = ImageEffects.applyFilter(src, filter)
                    val recolored = ImageEffects.applyRecolor(filtered, recolor)
                    if (recolored !== filtered) filtered.recycle()
                    val composed = OverlayRenderer.renderToBitmap(recolored, filter, overlays.toList(), null)
                    recolored.recycle()
                    val bytes = ByteArrayOutputStream()
                    composed.compress(Bitmap.CompressFormat.JPEG, 95, bytes)
                    composed.recycle()
                    val name = MediaUtils.timestampName("SnappyEdit", "jpg")
                    val saved = MediaUtils.saveBytesToDownloads(
                        context, name, "image/jpeg", bytes.toByteArray()
                    )
                    name to saved
                }
                val (name, saved) = outcome
                if (saved == null) {
                    errorMessage = "Export failed: could not write $name to Downloads (${ErrorCodes.IMG_EXPORT})."
                } else {
                    resultUri = saved
                    resultMessage = "Saved to Downloads/SnappyEdit/$name"
                    Diag.info(ErrorCodes.IMG_EXPORT, "ImageEditor", "Exported $name")
                }
            } catch (t: Throwable) {
                Diag.error(ErrorCodes.IMG_EXPORT, "ImageEditor", "Image export failed", t)
                errorMessage = "Export failed (${ErrorCodes.IMG_EXPORT}): ${t.message ?: t.javaClass.simpleName}"
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        SnappyTopBar(
            title = "Edit Photo",
            subtitle = "${overlays.size} overlay(s) • ${filter.preset}",
            onBack = onBack
        ) {
            ActionButton(
                text = "Export",
                primary = true,
                enabled = baseBitmap != null && !busy,
                onClick = { exportImage() }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = baseBitmap
            if (loading) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = com.jnet.snappyedit.ui.theme.AccentPink)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "Loading photo…", color = TextSecondary, fontSize = 12.sp)
                }
            } else if (bmp != null) {
                val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val boxAspect = maxWidth.value / maxHeight.value.coerceAtLeast(0.01f)
                    val displayFilter = if (recolor.isActive) FilterSettings(vignette = filter.vignette) else filter
                    val displayBitmap = if (recolor.isActive) recoloredPreview ?: bmp else bmp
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
                            if (id != null) tab = TAB_EDIT
                        },
                        onUpdate = { updateOverlay(it) }
                    )
                }
            } else {
                Text(
                    text = "No photo loaded",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(AppSurface)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            ChipRow(
                items = listOf(
                    TAB_ADD to "Add",
                    TAB_EDIT to "Edit",
                    TAB_FILTERS to "Filters",
                    TAB_RECOLOUR to "Recolour"
                ),
                selected = tab,
                onSelect = { tab = it }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when (tab) {
                    TAB_ADD -> OverlayAddPanel(
                        onAdd = { addOverlay(it) },
                        onRequestCustomSticker = { stickerPicker.launch("image/*") }
                    )
                    TAB_EDIT -> {
                        val selected = overlays.firstOrNull { it.id == selectedId }
                        if (selected == null) {
                            Text(
                                text = "No overlay selected. Tap an overlay on the photo, or add one from the Add tab. Overlays are rendered live and can be dragged, pinched to resize/rotate, restyled and recoloured.",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            )
                        } else {
                            OverlayEditPanel(
                                item = selected,
                                durationMs = null,
                                playheadMs = 0L,
                                onUpdate = { updateOverlay(it) },
                                onDelete = {
                                    overlays.removeAll { it.id == selected.id }
                                    selectedId = null
                                    tab = TAB_ADD
                                }
                            )
                        }
                    }
                    TAB_FILTERS -> {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SectionLabel("Filter presets")
                            Spacer(modifier = Modifier.height(6.dp))
                            ChipRow(
                                items = FilterSettings.presetNames.map { it to it },
                                selected = filter.preset,
                                onSelect = { name ->
                                    filter = FilterSettings.preset(name)
                                    SettingsStore.saveFilter(filter)
                                }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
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
                            Spacer(modifier = Modifier.height(4.dp))
                            ActionButton(
                                text = "Reset filters",
                                onClick = { filter = FilterSettings() }
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                    else -> {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SectionLabel("Selective recolour")
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Replace a chosen colour (or close shades) with any other colour. Tap the swatches to open the full colour picker with hue, saturation, brightness, alpha, hex and presets.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            ToggleRow(
                                label = "Enable recolour",
                                checked = recolor.enabled,
                                onCheckedChange = {
                                    recolor = recolor.copy(enabled = it)
                                    SettingsStore.saveRecolor(recolor)
                                }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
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
                            Spacer(modifier = Modifier.height(8.dp))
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
                            ActionButton(
                                text = "Reset recolour",
                                onClick = { recolor = RecolorSettings() }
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
    if (busy) {
        BusyDialog(
            title = "Exporting photo",
            message = "Applying filters, recolour and overlays, then saving to Downloads/SnappyEdit…",
            progress = null
        )
    }
    if (resultMessage != null) {
        val savedUri = resultUri
        ResultDialog(
            title = "Photo exported",
            message = resultMessage!!,
            onShare = if (savedUri != null) {
                { MediaUtils.shareFile(context, savedUri, "image/jpeg", "Share exported photo") }
            } else null,
            onDismiss = {
                resultMessage = null
                resultUri = null
            }
        )
    }
}

private const val TAB_ADD = "add"
private const val TAB_EDIT = "edit"
private const val TAB_FILTERS = "filters"
private const val TAB_RECOLOUR = "recolour"

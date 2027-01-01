package com.jnet.snappyedit.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.core.SettingsStore
import com.jnet.snappyedit.media.MediaUtils
import com.jnet.snappyedit.model.CropRatios
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.FramePlacement
import com.jnet.snappyedit.model.FrameSettings
import com.jnet.snappyedit.model.FrameStyles
import com.jnet.snappyedit.model.GeometrySettings
import com.jnet.snappyedit.model.HealSpot
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.model.OverlayKind
import com.jnet.snappyedit.model.RecolorSettings
import com.jnet.snappyedit.model.WatermarkPositions
import com.jnet.snappyedit.model.WatermarkSettings
import com.jnet.snappyedit.render.FrameProcessor
import com.jnet.snappyedit.render.Geometry
import com.jnet.snappyedit.render.HealProcessor
import com.jnet.snappyedit.render.WatermarkProcessor
import com.jnet.snappyedit.render.ImageEffects
import com.jnet.snappyedit.render.OverlayRenderer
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
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ImageEditorScreen(uri: Uri, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var orientedPreview by remember { mutableStateOf<Bitmap?>(null) }
    var contentPreview by remember { mutableStateOf<Bitmap?>(null) }
    var processedPreview by remember { mutableStateOf<Bitmap?>(null) }
    var frameSettings by remember { mutableStateOf(SettingsStore.loadFrame()) }
    var watermarkSettings by remember { mutableStateOf(SettingsStore.loadWatermark()) }
    var loading by remember { mutableStateOf(true) }
    var filter by remember { mutableStateOf(SettingsStore.loadFilter()) }
    var recolor by remember { mutableStateOf(SettingsStore.loadRecolor()) }
    var geometry by remember {
        val savedGeometry = SettingsStore.loadGeometry()
        mutableStateOf(
            GeometrySettings(
                cropRatio = savedGeometry.cropRatio,
                resizeLongEdge = savedGeometry.resizeLongEdge
            )
        )
    }
    val overlays = remember { mutableStateListOf<OverlayItem>() }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(TAB_ADD) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultUri by remember { mutableStateOf<Uri?>(null) }
    var showTargetColors by remember { mutableStateOf(false) }
    var showReplaceColors by remember { mutableStateOf(false) }
    var showFrameColor by remember { mutableStateOf(false) }
    var showFrameAccentColor by remember { mutableStateOf(false) }
    var showWatermarkColor by remember { mutableStateOf(false) }
    val healSpots = remember { mutableStateListOf<HealSpot>() }
    var healBrush by remember { mutableStateOf(0.02f) }
    var healZoom by remember { mutableStateOf(1f) }
    var healPan by remember { mutableStateOf(Offset.Zero) }
    var previewMode by remember { mutableStateOf(false) }
    val undoStack = remember { mutableStateListOf<EditorSnapshot>() }
    val redoStack = remember { mutableStateListOf<EditorSnapshot>() }
    val historyCoalescer = remember { HistoryCoalescer() }

    fun snapshotState(): EditorSnapshot = EditorSnapshot(
        filter = filter,
        recolor = recolor,
        geometry = geometry,
        overlays = overlays.toList(),
        healSpots = healSpots.toList(),
        frame = frameSettings,
        watermark = watermarkSettings
    )

    fun pushHistory(tag: String? = null) {
        val now = System.currentTimeMillis()
        if (tag != null && tag == historyCoalescer.lastTag &&
            now - historyCoalescer.lastTime < 800L
        ) {
            historyCoalescer.lastTime = now
            return
        }
        undoStack.add(snapshotState())
        redoStack.clear()
        historyCoalescer.lastTag = tag
        historyCoalescer.lastTime = now
    }

    fun applySnapshot(snapshot: EditorSnapshot) {
        filter = snapshot.filter
        recolor = snapshot.recolor
        geometry = snapshot.geometry
        overlays.clear()
        overlays.addAll(snapshot.overlays)
        healSpots.clear()
        healSpots.addAll(snapshot.healSpots)
        frameSettings = snapshot.frame
        watermarkSettings = snapshot.watermark
        if (selectedId != null && overlays.none { it.id == selectedId }) {
            selectedId = null
        }
    }

    fun undoEdit() {
        if (undoStack.isNotEmpty()) {
            historyCoalescer.lastTag = null
            redoStack.add(snapshotState())
            applySnapshot(undoStack.removeAt(undoStack.lastIndex))
        }
    }

    fun redoEdit() {
        if (redoStack.isNotEmpty()) {
            historyCoalescer.lastTag = null
            undoStack.add(snapshotState())
            applySnapshot(redoStack.removeAt(redoStack.lastIndex))
        }
    }

    fun updateFilter(newFilter: FilterSettings) {
        if (newFilter != filter) {
            pushHistory(if (newFilter.preset == "Custom") "filter" else null)
            filter = newFilter
        }
    }

    fun updateRecolor(newRecolor: RecolorSettings, tag: String? = null) {
        if (newRecolor != recolor) {
            pushHistory(tag)
            recolor = newRecolor
        }
    }

    fun updateGeometry(newGeometry: GeometrySettings, tag: String? = null) {
        if (newGeometry != geometry) {
            pushHistory(tag)
            geometry = newGeometry
        }
    }

    fun updateFrame(newFrame: FrameSettings, tag: String? = null) {
        if (newFrame != frameSettings) {
            pushHistory(tag)
            frameSettings = newFrame
        }
    }

    fun updateWatermark(newWatermark: WatermarkSettings, tag: String? = null) {
        if (newWatermark != watermarkSettings) {
            pushHistory(tag)
            watermarkSettings = newWatermark
        }
    }

    LaunchedEffect(filter) { SettingsStore.saveFilter(filter) }
    LaunchedEffect(recolor) { SettingsStore.saveRecolor(recolor) }
    LaunchedEffect(geometry) { SettingsStore.saveGeometry(geometry) }
    LaunchedEffect(frameSettings) { SettingsStore.saveFrame(frameSettings) }
    LaunchedEffect(watermarkSettings) { SettingsStore.saveWatermark(watermarkSettings) }

    LaunchedEffect(uri) {
        loading = true
        try {
            val bmp = withContext(Dispatchers.IO) { MediaUtils.loadBitmap(context, uri, 2400) }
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

    // Step 1: rotation / flip / straighten preview (geometry without crop) for crop editing + base.
    LaunchedEffect(
        baseBitmap,
        geometry.rotation,
        geometry.flipH,
        geometry.flipV,
        geometry.straighten
    ) {
        val src = baseBitmap ?: return@LaunchedEffect
        delay(60)
        val result = withContext(Dispatchers.Default) {
            try {
                val geomOnly = geometry.copy(
                    cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f
                )
                val full = Geometry.applyOrientation(src, geomOnly)
                val preview = ImageEffects.scaleCopy(full, 1400)
                if (full !== preview && full !== src) full.recycle()
                preview
            } catch (t: Throwable) {
                Diag.error(ErrorCodes.IMG_FILTER, "ImageEditor", "Orientation preview failed", t)
                null
            }
        }
        if (isActive && result != null) orientedPreview = result
    }

    // Step 2: crop + filters + recolour + heal + vignette + watermark -> content preview,
    // then frame -> final framed preview.
    LaunchedEffect(
        orientedPreview,
        geometry.cropLeft,
        geometry.cropTop,
        geometry.cropRight,
        geometry.cropBottom,
        filter,
        recolor,
        healSpots.toList(),
        watermarkSettings,
        frameSettings
    ) {
        val ori = orientedPreview ?: return@LaunchedEffect
        delay(90)
        val spotsSnapshot = healSpots.toList()
        val wmSnapshot = watermarkSettings
        val frameSnapshot = frameSettings
        val result = withContext(Dispatchers.Default) {
            try {
                val intermediates = ArrayList<Bitmap>()
                var cur: Bitmap = ori
                val cropped = Geometry.applyCrop(ori, geometry)
                if (cropped !== cur) {
                    cur = cropped
                    intermediates.add(cropped)
                }
                val proc = ImageEffects.processImage(cur, filter)
                if (proc !== cur) {
                    cur = proc
                    intermediates.add(proc)
                }
                val rec = ImageEffects.applyRecolor(cur, recolor)
                if (rec !== cur) {
                    cur = rec
                    intermediates.add(rec)
                }
                val healed = if (spotsSnapshot.isNotEmpty()) {
                    HealProcessor.apply(cur, spotsSnapshot)
                } else {
                    cur
                }
                if (healed !== cur) {
                    cur = healed
                    intermediates.add(healed)
                }
                val vig = ImageEffects.applyVignette(cur, filter.vignette)
                if (vig !== cur) {
                    cur = vig
                    intermediates.add(vig)
                }
                val wm = WatermarkProcessor.apply(cur, wmSnapshot)
                if (wm !== cur) {
                    cur = wm
                    intermediates.add(wm)
                }
                val content = ImageEffects.scaleCopy(cur, 1200)
                if (content !== cur) intermediates.add(content)
                val framed = FrameProcessor.apply(content, frameSnapshot)
                for (b in intermediates) {
                    if (b !== content && b !== framed && b !== ori && !b.isRecycled) {
                        b.recycle()
                    }
                }
                content to framed
            } catch (t: Throwable) {
                Diag.error(ErrorCodes.IMG_FILTER, "ImageEditor", "Photo preview processing failed", t)
                null
            }
        }
        if (isActive && result != null) {
            contentPreview = result.first
            processedPreview = result.second
        }
    }

    fun persistTemplate(item: OverlayItem) {
        val template = item.copy(startMs = 0L, endMs = Long.MAX_VALUE)
        when (item.kind) {
            OverlayKind.TEXT -> SettingsStore.saveTextTemplate(template)
            OverlayKind.EMOJI -> SettingsStore.saveEmojiTemplate(template)
            OverlayKind.STICKER -> SettingsStore.saveStickerTemplate(template)
            OverlayKind.IMAGE -> SettingsStore.saveImageTemplate(template)
        }
    }

    fun updateOverlay(updated: OverlayItem) {
        val index = overlays.indexOfFirst { it.id == updated.id }
        if (index >= 0 && overlays[index] != updated) {
            pushHistory("overlay-${updated.id}")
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
        pushHistory(null)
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

    val imageLayerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { picked ->
        if (picked == null) {
            Diag.warn(ErrorCodes.IMG_LOAD, "ImageEditor", "Image layer picker cancelled")
        } else {
            scope.launch {
                try {
                    val path = withContext(Dispatchers.IO) {
                        MediaUtils.copyStickerToInternal(context, picked)
                    }
                    addOverlay(
                        SettingsStore.loadImageTemplate().copy(
                            kind = OverlayKind.IMAGE,
                            stickerPath = path,
                            builtinSticker = ""
                        )
                    )
                } catch (t: Throwable) {
                    Diag.error(ErrorCodes.IMG_LOAD, "ImageEditor", "Unable to import image layer", t)
                    errorMessage = "Could not add that image layer (${ErrorCodes.IMG_LOAD}). ${t.message ?: ""}"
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
        // Auto zoom out of the preview before exporting (export uses full-resolution pixels).
        healZoom = 1f
        healPan = Offset.Zero
        busy = true
        scope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    var cur: Bitmap = src
                    try {
                        val oriented = Geometry.applyOrientation(src, geometry)
                        if (oriented !== cur) cur = oriented
                        val cropped = Geometry.applyCrop(cur, geometry)
                        if (cropped !== cur) {
                            if (cur !== src) cur.recycle()
                            cur = cropped
                        }
                        val processed = ImageEffects.processImage(cur, filter)
                        if (processed !== cur) {
                            if (cur !== src) cur.recycle()
                            cur = processed
                        }
                        val recolored = ImageEffects.applyRecolor(cur, recolor)
                        if (recolored !== cur) {
                            if (cur !== src) cur.recycle()
                            cur = recolored
                        }
                        if (healSpots.isNotEmpty()) {
                            val healed = HealProcessor.apply(cur, healSpots.toList())
                            if (healed !== cur) {
                                if (cur !== src) cur.recycle()
                                cur = healed
                            }
                        }
                        val vig = ImageEffects.applyVignette(cur, filter.vignette)
                        if (vig !== cur) {
                            if (cur !== src) cur.recycle()
                            cur = vig
                        }
                        val wm = WatermarkProcessor.apply(cur, watermarkSettings)
                        if (wm !== cur) {
                            if (cur !== src) cur.recycle()
                            cur = wm
                        }
                        val framed = FrameProcessor.apply(cur, frameSettings)
                        if (framed !== cur) {
                            if (cur !== src) cur.recycle()
                            cur = framed
                        }
                        val composed = OverlayRenderer.renderToBitmap(
                            cur, FilterSettings(), overlays.toList(), null
                        )
                        if (cur !== src) cur.recycle()
                        val targetLongEdge = geometry.resizeLongEdge
                        val finalBitmap = if (targetLongEdge > 0) {
                            val scaled = ImageEffects.scaleCopy(composed, targetLongEdge)
                            if (scaled !== composed) composed.recycle()
                            scaled
                        } else {
                            composed
                        }
                        val bytes = ByteArrayOutputStream()
                        finalBitmap.compress(Bitmap.CompressFormat.JPEG, 95, bytes)
                        finalBitmap.recycle()
                        val name = MediaUtils.timestampName("SnappyEdit", "jpg")
                        val saved = MediaUtils.saveBytesToDownloads(
                            context, name, "image/jpeg", bytes.toByteArray()
                        )
                        name to saved
                    } finally {
                        if (cur !== src && !cur.isRecycled) cur.recycle()
                    }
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

    val orientedDims: Pair<Int, Int>? = orientedPreview?.let { it.width to it.height }
        ?: baseBitmap?.let { Geometry.orientedSize(it.width, it.height, geometry.rotation) }
    val orientedAspect = orientedDims?.let {
        it.first.toFloat() / it.second.toFloat().coerceAtLeast(1f)
    } ?: 1f
    val displayAspect = orientedDims?.let {
        val cw = (geometry.cropRight - geometry.cropLeft).coerceAtLeast(0.01f)
        val ch = (geometry.cropBottom - geometry.cropTop).coerceAtLeast(0.01f)
        ((it.first * cw) / (it.second * ch).coerceAtLeast(0.01f)).coerceAtLeast(0.05f)
    } ?: 1f
    val framedAspect = processedPreview?.let {
        if (it.height > 0) it.width.toFloat() / it.height.toFloat() else displayAspect
    } ?: displayAspect
    val viewResetKey = "${geometry.rotation}-${geometry.flipH}-${geometry.flipV}-" +
        "${geometry.cropLeft}-${geometry.cropTop}-${geometry.cropRight}-${geometry.cropBottom}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        SnappyTopBar(
            title = "Edit Photo",
            subtitle = "${overlays.size} overlay(s) • ${filter.preset} • " +
                "${orientedDims?.first ?: 0}×${orientedDims?.second ?: 0}",
            onBack = onBack
        ) {
            ActionButton(
                text = "Export",
                primary = true,
                enabled = baseBitmap != null && !busy,
                onClick = { exportImage() }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionButton(
                text = "Undo",
                enabled = undoStack.isNotEmpty(),
                onClick = { undoEdit() }
            )
            ActionButton(
                text = "Redo",
                enabled = redoStack.isNotEmpty(),
                onClick = { redoEdit() }
            )
            ActionButton(
                text = if (previewMode) "Live preview: ON" else "Live preview: OFF",
                primary = previewMode,
                onClick = {
                    previewMode = !previewMode
                    if (previewMode) selectedId = null
                }
            )
            Text(
                text = "${undoStack.size} undo / ${redoStack.size} redo",
                color = TextSecondary,
                fontSize = 10.sp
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
                    CircularProgressIndicator(color = AccentPink)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "Loading photo…", color = TextSecondary, fontSize = 12.sp)
                }
            } else if (bmp != null) {
                CenteredCanvasHost(
                    aspectRatio = if (previewMode) framedAspect
                    else if (tab == TAB_CROP) orientedAspect
                    else if (tab == TAB_HEAL) displayAspect
                    else framedAspect,
                    modifier = Modifier.fillMaxSize()
                ) { canvasModifier ->
                    if (previewMode) {
                        val displayBitmap = processedPreview ?: orientedPreview ?: bmp
                        OverlayCanvas(
                            bitmap = displayBitmap,
                            items = overlays,
                            selectedId = null,
                            filter = FilterSettings(),
                            timeMs = null,
                            aspectRatio = framedAspect,
                            resetViewKey = viewResetKey,
                            interactive = false,
                            modifier = canvasModifier,
                            onSelect = {},
                            onAutoSelect = null,
                            onUpdate = {}
                        )
                    } else if (tab == TAB_CROP) {
                        val cropBitmap = orientedPreview ?: bmp
                        CropCanvas(
                            bitmap = cropBitmap,
                            crop = Geometry.rectOf(geometry),
                            ratioName = geometry.cropRatio,
                            modifier = canvasModifier,
                            onChange = { rect ->
                                updateGeometry(Geometry.withRect(geometry, rect), "crop")
                            }
                        )
                    } else if (tab == TAB_HEAL) {
                        val healBitmap = contentPreview ?: orientedPreview ?: bmp
                        HealCanvas(
                            bitmap = healBitmap,
                            spots = healSpots.toList(),
                            brushRadius = healBrush,
                            viewScale = healZoom,
                            viewOffset = healPan,
                            modifier = canvasModifier,
                            aspectRatio = displayAspect,
                            onViewChange = { scale, offset ->
                                healZoom = scale
                                healPan = offset
                            },
                            onAddSpot = { x, y, r ->
                                pushHistory("heal-stroke")
                                healSpots.add(HealSpot(x, y, r))
                            }
                        )
                    } else {
                        val displayBitmap = processedPreview ?: orientedPreview ?: bmp
                        OverlayCanvas(
                            bitmap = displayBitmap,
                            items = overlays,
                            selectedId = selectedId,
                            filter = FilterSettings(),
                            timeMs = null,
                            aspectRatio = framedAspect,
                            resetViewKey = viewResetKey,
                            modifier = canvasModifier,
                            onSelect = { id ->
                                selectedId = id
                                if (id != null) tab = TAB_EDIT
                            },
                            onAutoSelect = { item -> selectedId = item.id },
                            onUpdate = { updateOverlay(it) }
                        )
                    }
                }
            } else {
                Text(text = "No photo loaded", color = TextSecondary, fontSize = 13.sp)
            }
        }

        if (previewMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Live preview — final result before export (filters, recolour, heal and overlays applied; selection circles hidden)",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                ActionButton(
                    text = "Back to editing",
                    primary = true,
                    onClick = { previewMode = false }
                )
            }
        } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(355.dp)
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(AppSurface)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            ChipRow(
                items = listOf(
                    TAB_ADD to "Add",
                    TAB_EDIT to "Edit",
                    TAB_CROP to "Crop/Rotate",
                    TAB_HEAL to "Heal",
                    TAB_FILTERS to "Filters",
                    TAB_RECOLOUR to "Recolour",
                    TAB_FRAME to "Frame",
                    TAB_WATERMARK to "Watermark"
                ),
                selected = tab,
                onSelect = { newTab ->
                    if (newTab != TAB_ADD && newTab != TAB_EDIT) selectedId = null
                    tab = newTab
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when (tab) {
                    TAB_ADD -> OverlayAddPanel(
                        onAdd = { addOverlay(it) },
                        onRequestCustomSticker = { stickerPicker.launch("image/*") },
                        onRequestImageLayer = { imageLayerPicker.launch("image/*") }
                    )
                    TAB_EDIT -> {
                        val selected = overlays.firstOrNull { it.id == selectedId }
                        if (selected == null) {
                            Text(
                                text = "No overlay selected. Tap an overlay on the photo to open its options, or just drag it to move it (pinch to resize/rotate). Pinch with two fingers on empty image area to zoom in/out; double-tap to reset zoom.",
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
                                    pushHistory(null)
                                    overlays.removeAll { it.id == selected.id }
                                    selectedId = null
                                    tab = TAB_ADD
                                },
                                onDone = {
                                    selectedId = null
                                    tab = TAB_ADD
                                }
                            )
                        }
                    }
                    TAB_CROP -> {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SectionLabel("Rotate, flip & straighten")
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActionButton(
                                    text = "Rotate left",
                                    onClick = {
                                        updateGeometry(
                                            geometry.copy(rotation = (geometry.rotation + 3) % 4)
                                        )
                                    }
                                )
                                ActionButton(
                                    text = "Rotate right",
                                    onClick = {
                                        updateGeometry(
                                            geometry.copy(rotation = (geometry.rotation + 1) % 4)
                                        )
                                    }
                                )
                                ChipButton(
                                    text = "Flip H",
                                    selected = geometry.flipH,
                                    onClick = { updateGeometry(geometry.copy(flipH = !geometry.flipH)) }
                                )
                                ChipButton(
                                    text = "Flip V",
                                    selected = geometry.flipV,
                                    onClick = { updateGeometry(geometry.copy(flipV = !geometry.flipV)) }
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LabeledSlider(
                                label = "Straighten / rotate fine",
                                value = geometry.straighten,
                                valueRange = -45f..45f,
                                onValueChange = {
                                    updateGeometry(geometry.copy(straighten = it), "straighten")
                                },
                                valueText = String.format("%.1f°", geometry.straighten)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            SectionLabel("Crop aspect ratio")
                            Spacer(modifier = Modifier.height(6.dp))
                            ChipRow(
                                items = CropRatios.all.map { it to it },
                                selected = geometry.cropRatio,
                                onSelect = { name ->
                                    if (name == CropRatios.FREE) {
                                        updateGeometry(geometry.copy(cropRatio = CropRatios.FREE))
                                    } else {
                                        val dims = orientedDims ?: (1 to 1)
                                        val rect = Geometry.cropRectForRatio(
                                            name, dims.first, dims.second
                                        )
                                        updateGeometry(
                                            Geometry.withRect(
                                                geometry.copy(cropRatio = name), rect
                                            )
                                        )
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Drag the white corners on the preview to crop, or drag inside the crop box to reposition it. Rotation, flips, straighten, crop and output resize are applied to the uploaded photo itself and are non-destructive: you can always return to this tab to adjust them. Rotate/flip/crop also work on the uploaded image while overlays stay independently editable.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            SectionLabel("Fine adjust crop")
                            Spacer(modifier = Modifier.height(6.dp))
                            val cropW = (geometry.cropRight - geometry.cropLeft).coerceAtLeast(0.05f)
                            val cropH = (geometry.cropBottom - geometry.cropTop).coerceAtLeast(0.05f)
                            LabeledSlider(
                                label = "Crop left edge",
                                value = geometry.cropLeft,
                                valueRange = 0f..(geometry.cropRight - 0.05f).coerceAtLeast(0.001f),
                                onValueChange = { v ->
                                    updateGeometry(
                                        geometry.copy(
                                            cropLeft = v.coerceIn(0f, (geometry.cropRight - 0.05f).coerceAtLeast(0f)),
                                            cropRatio = CropRatios.FREE
                                        ),
                                        "crop-edge"
                                    )
                                },
                                valueText = "${(geometry.cropLeft * 100).roundToInt()}%"
                            )
                            LabeledSlider(
                                label = "Crop right edge",
                                value = geometry.cropRight,
                                valueRange = (geometry.cropLeft + 0.05f).coerceAtMost(1f)..1f,
                                onValueChange = { v ->
                                    updateGeometry(
                                        geometry.copy(
                                            cropRight = v.coerceIn((geometry.cropLeft + 0.05f).coerceAtMost(1f), 1f),
                                            cropRatio = CropRatios.FREE
                                        ),
                                        "crop-edge"
                                    )
                                },
                                valueText = "${(geometry.cropRight * 100).roundToInt()}%"
                            )
                            LabeledSlider(
                                label = "Crop top edge",
                                value = geometry.cropTop,
                                valueRange = 0f..(geometry.cropBottom - 0.05f).coerceAtLeast(0.001f),
                                onValueChange = { v ->
                                    updateGeometry(
                                        geometry.copy(
                                            cropTop = v.coerceIn(0f, (geometry.cropBottom - 0.05f).coerceAtLeast(0f)),
                                            cropRatio = CropRatios.FREE
                                        ),
                                        "crop-edge"
                                    )
                                },
                                valueText = "${(geometry.cropTop * 100).roundToInt()}%"
                            )
                            LabeledSlider(
                                label = "Crop bottom edge",
                                value = geometry.cropBottom,
                                valueRange = (geometry.cropTop + 0.05f).coerceAtMost(1f)..1f,
                                onValueChange = { v ->
                                    updateGeometry(
                                        geometry.copy(
                                            cropBottom = v.coerceIn((geometry.cropTop + 0.05f).coerceAtMost(1f), 1f),
                                            cropRatio = CropRatios.FREE
                                        ),
                                        "crop-edge"
                                    )
                                },
                                valueText = "${(geometry.cropBottom * 100).roundToInt()}%"
                            )
                            Text(
                                text = "Crop width ${(cropW * 100).roundToInt()}% × height ${(cropH * 100).roundToInt()}% — sliders give precise control when dragging.",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            SectionLabel("Resize uploaded image (on export)")
                            Spacer(modifier = Modifier.height(6.dp))
                            ChipRow(
                                items = listOf(
                                    "0" to "Original",
                                    "720" to "720 px",
                                    "1080" to "1080 px",
                                    "1440" to "1440 px",
                                    "2048" to "2048 px",
                                    "4096" to "4096 px"
                                ),
                                selected = geometry.resizeLongEdge.toString(),
                                onSelect = { value ->
                                    updateGeometry(geometry.copy(resizeLongEdge = value.toInt()))
                                }
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Longest edge of the exported photo. Images are only scaled down, never upscaled beyond their cropped resolution.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActionButton(
                                    text = "Reset rotation & crop",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        updateGeometry(
                                            GeometrySettings(
                                                cropRatio = geometry.cropRatio,
                                                resizeLongEdge = geometry.resizeLongEdge
                                            )
                                        )
                                    }
                                )
                                ActionButton(
                                    text = "Apply / Done",
                                    primary = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = { tab = TAB_ADD }
                                )
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                    TAB_HEAL -> {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SectionLabel("Heal / blemish remover")
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap or drag with one finger over a blemish, spot, pimple, scratch or small unwanted object to select/heal it — every selection is shown as a filled circle. Pinch with two fingers to zoom in/out and pan for finer detail. Use Live preview in the toolbar above to see the final healed result without the circle overlays. Spots are applied in the preview and in the exported photo.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LabeledSlider(
                                label = "Brush size",
                                value = healBrush,
                                valueRange = 0.005f..0.08f,
                                onValueChange = { healBrush = it },
                                valueText = "${(healBrush * 100).roundToInt()}% of short side"
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            SectionLabel("Zoom for fine detail")
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActionButton(
                                    text = "Zoom in",
                                    modifier = Modifier.weight(1f),
                                    onClick = { healZoom = (healZoom * 1.5f).coerceIn(1f, 8f) }
                                )
                                ActionButton(
                                    text = "Zoom out",
                                    enabled = healZoom > 1.001f,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val newZoom = (healZoom / 1.5f).coerceIn(1f, 8f)
                                        healZoom = newZoom
                                        if (newZoom <= 1.001f) healPan = Offset.Zero
                                    }
                                )
                                ActionButton(
                                    text = "Reset zoom",
                                    enabled = healZoom > 1.001f || healPan != Offset.Zero,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        healZoom = 1f
                                        healPan = Offset.Zero
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Zoom ${(healZoom * 100).roundToInt()}% — pinch with two fingers to zoom/pan while selecting; zoom is only a viewing aid and resets automatically before export.",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActionButton(
                                    text = "Undo last spot",
                                    enabled = healSpots.isNotEmpty(),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (healSpots.isNotEmpty()) {
                                            pushHistory(null)
                                            healSpots.removeAt(healSpots.lastIndex)
                                        }
                                    }
                                )
                                ActionButton(
                                    text = "Clear all spots",
                                    enabled = healSpots.isNotEmpty(),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (healSpots.isNotEmpty()) {
                                            pushHistory(null)
                                            healSpots.clear()
                                        }
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${healSpots.size} heal spot(s) placed. Filled circles are selection overlays only; turn on Live preview in the toolbar to see the clean healed result before export.",
                                color = AccentCyan,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                    TAB_FILTERS -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            FilterSliders(
                                filter = filter,
                                onChange = { updateFilter(it) },
                                extended = true
                            )
                            SaveToProfileSection()
                        }
                    }
                    TAB_FRAME -> {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SectionLabel("Frame style")
                            Spacer(modifier = Modifier.height(6.dp))
                            ChipRow(
                                items = FrameStyles.all,
                                selected = frameSettings.style,
                                onSelect = { style ->
                                    var newFrame = frameSettings.copy(style = style)
                                    if (style == FrameStyles.FILM_STRIP ||
                                        style == FrameStyles.NEON ||
                                        style == FrameStyles.POLAROID_BLACK
                                    ) {
                                        if (newFrame.color == 0xFFFFFFFF) {
                                            newFrame = newFrame.copy(
                                                color = 0xFF111111,
                                                accentColor = 0xFFFFFFFF
                                            )
                                        }
                                    }
                                    updateFrame(newFrame)
                                }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SectionLabel("Placement")
                            Spacer(modifier = Modifier.height(6.dp))
                            ChipRow(
                                items = FramePlacement.all,
                                selected = frameSettings.placement,
                                onSelect = { updateFrame(frameSettings.copy(placement = it)) }
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Inner keeps the exported image size the same and scales the photo slightly inwards so the frame never overlaps it. Outer grows the exported canvas by the frame width so the full photo size stays untouched.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            LabeledSlider(
                                label = "Frame width",
                                value = frameSettings.width,
                                valueRange = 0.005f..0.15f,
                                onValueChange = { updateFrame(frameSettings.copy(width = it), "frame-width") },
                                valueText = "${(frameSettings.width * 1000).roundToInt() / 10f}% of short side"
                            )
                            LabeledSlider(
                                label = "Corner radius (Rounded frame)",
                                value = frameSettings.cornerRadius,
                                valueRange = 0f..0.2f,
                                onValueChange = { updateFrame(frameSettings.copy(cornerRadius = it), "frame-radius") },
                                valueText = "${(frameSettings.cornerRadius * 100).roundToInt()}% of short side"
                            )
                            LabeledSlider(
                                label = "Frame opacity",
                                value = frameSettings.opacity,
                                valueRange = 0.05f..1f,
                                onValueChange = { updateFrame(frameSettings.copy(opacity = it), "frame-opacity") },
                                valueText = "${(frameSettings.opacity * 100).roundToInt()}%"
                            )
                            ColorSwatchRow(
                                label = "Frame colour",
                                color = frameSettings.color,
                                onClick = { showFrameColor = true }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            ColorSwatchRow(
                                label = "Accent / line / stripe colour",
                                color = frameSettings.accentColor,
                                onClick = { showFrameAccentColor = true }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            ActionButton(
                                text = "Reset frame",
                                onClick = { updateFrame(FrameSettings()) }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            SaveToProfileSection()
                        }
                    }
                    TAB_WATERMARK -> {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            SectionLabel("Watermark")
                            Spacer(modifier = Modifier.height(6.dp))
                            ToggleRow(
                                label = "Enable watermark",
                                checked = watermarkSettings.enabled,
                                onCheckedChange = { updateWatermark(watermarkSettings.copy(enabled = it)) }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = watermarkSettings.text,
                                onValueChange = { updateWatermark(watermarkSettings.copy(text = it), "wm-text") },
                                label = { Text("Watermark text (line breaks allowed)", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 3
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SectionLabel("Position")
                            Spacer(modifier = Modifier.height(6.dp))
                            ChipRow(
                                items = WatermarkPositions.all,
                                selected = watermarkSettings.position,
                                onSelect = { updateWatermark(watermarkSettings.copy(position = it)) }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LabeledSlider(
                                label = "Watermark size",
                                value = watermarkSettings.size,
                                valueRange = 0.015f..0.15f,
                                onValueChange = { updateWatermark(watermarkSettings.copy(size = it), "wm-size") },
                                valueText = "${(watermarkSettings.size * 100).roundToInt()}% of short side"
                            )
                            LabeledSlider(
                                label = "Watermark opacity",
                                value = watermarkSettings.opacity,
                                valueRange = 0.05f..1f,
                                onValueChange = { updateWatermark(watermarkSettings.copy(opacity = it), "wm-opacity") },
                                valueText = "${(watermarkSettings.opacity * 100).roundToInt()}%"
                            )
                            LabeledSlider(
                                label = "Margin",
                                value = watermarkSettings.margin,
                                valueRange = 0f..0.12f,
                                onValueChange = { updateWatermark(watermarkSettings.copy(margin = it), "wm-margin") },
                                valueText = "${(watermarkSettings.margin * 100).roundToInt()}%"
                            )
                            ColorSwatchRow(
                                label = "Watermark colour",
                                color = watermarkSettings.color,
                                onClick = { showWatermarkColor = true }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            ActionButton(
                                text = "Reset watermark",
                                onClick = { updateWatermark(WatermarkSettings()) }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            SaveToProfileSection()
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
                                    updateRecolor(recolor.copy(enabled = it))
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
                                onValueChange = { updateRecolor(recolor.copy(tolerance = it), "recolor") },
                                valueText = "${(recolor.tolerance * 100).toInt()}%"
                            )
                            LabeledSlider(
                                label = "Strength",
                                value = recolor.strength,
                                valueRange = 0f..1f,
                                onValueChange = { updateRecolor(recolor.copy(strength = it), "recolor") },
                                valueText = "${(recolor.strength * 100).toInt()}%"
                            )
                            ActionButton(
                                text = "Reset recolour",
                                onClick = { updateRecolor(RecolorSettings()) }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            SaveToProfileSection()
                            Spacer(modifier = Modifier.height(20.dp))
                        }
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
                updateRecolor(recolor.copy(targetColor = color, enabled = true))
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
                updateRecolor(recolor.copy(replaceColor = color, enabled = true))
            }
        )
    }
    if (showFrameColor) {
        ColorPickerDialog(
            initialColor = frameSettings.color,
            title = "Frame colour",
            onDismiss = { showFrameColor = false },
            onPick = { color ->
                showFrameColor = false
                updateFrame(frameSettings.copy(color = color))
            }
        )
    }
    if (showFrameAccentColor) {
        ColorPickerDialog(
            initialColor = frameSettings.accentColor,
            title = "Frame accent colour",
            onDismiss = { showFrameAccentColor = false },
            onPick = { color ->
                showFrameAccentColor = false
                updateFrame(frameSettings.copy(accentColor = color))
            }
        )
    }
    if (showWatermarkColor) {
        ColorPickerDialog(
            initialColor = watermarkSettings.color,
            title = "Watermark colour",
            onDismiss = { showWatermarkColor = false },
            onPick = { color ->
                showWatermarkColor = false
                updateWatermark(watermarkSettings.copy(color = color))
            }
        )
    }
    if (errorMessage != null) {
        ErrorDialog(message = errorMessage!!, onDismiss = { errorMessage = null })
    }
    if (busy) {
        BusyDialog(
            title = "Exporting photo",
            message = "Applying crop/rotation, filters, recolour and overlays at full resolution, then saving to Downloads/SnappyEdit…",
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
private const val TAB_CROP = "crop"
private const val TAB_HEAL = "heal"
private const val TAB_FILTERS = "filters"
private const val TAB_RECOLOUR = "recolour"
private const val TAB_FRAME = "frame"
private const val TAB_WATERMARK = "watermark"


private data class EditorSnapshot(
    val filter: FilterSettings,
    val recolor: RecolorSettings,
    val geometry: GeometrySettings,
    val overlays: List<OverlayItem>,
    val healSpots: List<HealSpot>,
    val frame: FrameSettings,
    val watermark: WatermarkSettings
)

private class HistoryCoalescer {
    var lastTime: Long = 0L
    var lastTag: String? = null
}

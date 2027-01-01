package com.jnet.snappyedit.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jnet.snappyedit.core.SettingsStore
import com.jnet.snappyedit.model.Animations
import com.jnet.snappyedit.model.Defaults
import com.jnet.snappyedit.model.Fonts
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.model.OverlayKind
import com.jnet.snappyedit.model.StickerIds
import com.jnet.snappyedit.model.TextStyles
import com.jnet.snappyedit.render.OverlayRenderer
import com.jnet.snappyedit.ui.theme.AccentCyan
import com.jnet.snappyedit.ui.theme.AccentPink
import com.jnet.snappyedit.ui.theme.TextPrimary
import com.jnet.snappyedit.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun OverlayAddPanel(
    onAdd: (OverlayItem) -> Unit,
    onRequestCustomSticker: () -> Unit,
    onRequestImageLayer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showEmoji by remember { mutableStateOf(false) }
    var showStickers by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        SectionLabel("Add overlay")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionButton(
                text = "Text",
                primary = true,
                onClick = {
                    onAdd(
                        SettingsStore.loadTextTemplate().copy(
                            id = SettingsStore.newId("text"),
                            kind = OverlayKind.TEXT
                        )
                    )
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.width(16.dp)) }
            )
            ActionButton(
                text = "Example badge",
                onClick = {
                    onAdd(
                        Defaults.textTemplate().copy(
                            id = SettingsStore.newId("badge"),
                            kind = OverlayKind.TEXT
                        )
                    )
                }
            )
            ActionButton(text = "Emoji", onClick = { showEmoji = true })
            ActionButton(text = "Sticker", onClick = { showStickers = true })
            if (onRequestImageLayer != null) {
                ActionButton(text = "Image", onClick = { onRequestImageLayer() })
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Tap an overlay to open its options, or drag it to move it. Drag a white corner handle with one finger to resize it, or pinch with two fingers to resize and rotate. Add Image overlays to layer extra photos onto the main image. Press OK in the Edit tab to close options; pinch on empty image area to zoom in/out and double-tap to reset zoom.",
            color = TextSecondary,
            fontSize = 11.sp
        )
    }

    if (showEmoji) {
        EmojiPickerDialog(
            onDismiss = { showEmoji = false },
            onPick = { emoji ->
                showEmoji = false
                onAdd(
                    SettingsStore.loadEmojiTemplate().copy(
                        id = SettingsStore.newId("emoji"),
                        kind = OverlayKind.EMOJI,
                        text = emoji
                    )
                )
            }
        )
    }

    if (showStickers) {
        StickerPickerDialog(
            onDismiss = { showStickers = false },
            onPickBuiltin = { id ->
                showStickers = false
                onAdd(
                    SettingsStore.loadStickerTemplate().copy(
                        id = SettingsStore.newId("sticker"),
                        kind = OverlayKind.STICKER,
                        builtinSticker = id,
                        stickerPath = ""
                    )
                )
            },
            onPickCustom = {
                showStickers = false
                onRequestCustomSticker()
            }
        )
    }
}

private enum class ColorTarget { TEXT, ACCENT, RING }

@Composable
fun OverlayEditPanel(
    item: OverlayItem,
    durationMs: Long? = null,
    playheadMs: Long = 0L,
    onUpdate: (OverlayItem) -> Unit,
    onDelete: () -> Unit,
    onDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var picker by remember { mutableStateOf<ColorTarget?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                SectionLabel("Edit overlay")
                Text(
                    text = OverlayRenderer.describe(item),
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            if (onDone != null) {
                ActionButton(
                    text = "OK",
                    primary = true,
                    onClick = onDone
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            ActionButton(
                text = "Delete",
                onClick = onDelete,
                icon = { Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.width(15.dp)) }
            )
        }
        if (onDone != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Press OK to close these options. You can then drag the overlay on the preview to move it and pinch to resize/rotate it without reopening this panel.",
                color = TextSecondary,
                fontSize = 10.sp
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (item.kind == OverlayKind.TEXT || item.kind == OverlayKind.EMOJI) {
            OutlinedTextField(
                value = item.text,
                onValueChange = { onUpdate(item.copy(text = it)) },
                label = {
                    Text(
                        if (item.kind == OverlayKind.TEXT) "Text (use line breaks for multiple lines)"
                        else "Emoji / symbol",
                        fontSize = 11.sp
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                maxLines = if (item.kind == OverlayKind.TEXT) 4 else 1
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (item.kind == OverlayKind.TEXT) {
            SectionLabel("Style & font")
            Spacer(modifier = Modifier.height(6.dp))
            ChipRow(
                items = TextStyles.all,
                selected = item.style,
                onSelect = { onUpdate(item.copy(style = it)) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            ChipRow(
                items = Fonts.all,
                selected = item.font,
                onSelect = { onUpdate(item.copy(font = it)) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChipButton(text = "UPPERCASE", selected = item.uppercase, onClick = {
                    onUpdate(item.copy(uppercase = !item.uppercase))
                })
                ChipButton(text = "Bold", selected = item.bold, onClick = {
                    onUpdate(item.copy(bold = !item.bold))
                })
                ChipButton(text = "Underline", selected = item.underline, onClick = {
                    onUpdate(item.copy(underline = !item.underline))
                })
                ChipButton(text = "Shadow", selected = item.shadow, onClick = {
                    onUpdate(item.copy(shadow = !item.shadow))
                })
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (item.kind == OverlayKind.STICKER && item.stickerPath.isBlank()) {
            SectionLabel("Built-in sticker")
            Spacer(modifier = Modifier.height(6.dp))
            ChipRow(
                items = StickerIds.builtins.map { it to StickerIds.label(it) },
                selected = item.builtinSticker.ifBlank { StickerIds.STAR },
                onSelect = { onUpdate(item.copy(builtinSticker = it, stickerPath = "")) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = item.text,
                onValueChange = { onUpdate(item.copy(text = it)) },
                label = { Text("Label text (speech bubble / burst)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (item.kind == OverlayKind.IMAGE) {
            Text(
                text = "Image layer: drag to move, drag any white corner handle with one finger to resize, or pinch with two fingers to resize/rotate. Opacity, rotation, animations and timeline are below.",
                color = TextSecondary,
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
        } else {
        SectionLabel("Colours")
        Spacer(modifier = Modifier.height(6.dp))
        ColorSwatchRow(
            label = if (item.kind == OverlayKind.TEXT) "Text colour" else "Tint / label colour",
            color = item.textColor,
            onClick = { picker = ColorTarget.TEXT }
        )
        Spacer(modifier = Modifier.height(6.dp))
        ColorSwatchRow(
            label = if (item.kind == OverlayKind.TEXT && item.style == TextStyles.BADGE) "Circle fill colour"
            else if (item.kind == OverlayKind.TEXT) "Accent / background colour"
            else "Accent colour",
            color = item.accentColor,
            onClick = { picker = ColorTarget.ACCENT }
        )
        Spacer(modifier = Modifier.height(6.dp))
        ColorSwatchRow(
            label = if (item.kind == OverlayKind.TEXT && item.style == TextStyles.BADGE) "Circle ring colour"
            else "Outline colour",
            color = item.ringColor,
            onClick = { picker = ColorTarget.RING }
        )
        Spacer(modifier = Modifier.height(10.dp))

        }

        LabeledSlider(
            label = "Size",
            value = item.size,
            valueRange = 0.05f..1.3f,
            onValueChange = { onUpdate(item.copy(size = it)) },
            valueText = "${(item.size * 100).roundToInt()}%"
        )
        LabeledSlider(
            label = "Opacity",
            value = item.opacity,
            valueRange = 0f..1f,
            onValueChange = { onUpdate(item.copy(opacity = it)) },
            valueText = "${(item.opacity * 100).roundToInt()}%"
        )
        LabeledSlider(
            label = "Rotation",
            value = item.rotation,
            valueRange = -180f..180f,
            onValueChange = { onUpdate(item.copy(rotation = it)) },
            valueText = "${item.rotation.roundToInt()}°"
        )
        LabeledSlider(
            label = "X position",
            value = item.x,
            valueRange = 0f..1f,
            onValueChange = { onUpdate(item.copy(x = it)) },
            valueText = "${(item.x * 100).roundToInt()}%"
        )
        LabeledSlider(
            label = "Y position",
            value = item.y,
            valueRange = 0f..1f,
            onValueChange = { onUpdate(item.copy(y = it)) },
            valueText = "${(item.y * 100).roundToInt()}%"
        )

        Spacer(modifier = Modifier.height(8.dp))
        SectionLabel("Animation")
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = "Entrance", color = TextSecondary, fontSize = 11.sp)
        Spacer(modifier = Modifier.height(4.dp))
        ChipRow(
            items = Animations.all.map { it to Animations.label(it) },
            selected = item.animIn,
            onSelect = { onUpdate(item.copy(animIn = it)) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = "Exit", color = TextSecondary, fontSize = 11.sp)
        Spacer(modifier = Modifier.height(4.dp))
        ChipRow(
            items = Animations.all.map { it to Animations.label(it) },
            selected = item.animOut,
            onSelect = { onUpdate(item.copy(animOut = it)) }
        )
        Spacer(modifier = Modifier.height(6.dp))
        LabeledSlider(
            label = "Animation duration",
            value = item.animDurationMs.toFloat(),
            valueRange = 50f..2000f,
            onValueChange = { onUpdate(item.copy(animDurationMs = it.toLong())) },
            valueText = "${item.animDurationMs} ms"
        )

        if (durationMs != null && durationMs > 0L) {
            val total = durationMs.coerceAtLeast(1L)
            val start = item.startMs.coerceIn(0L, total)
            val end = if (item.endMs == Long.MAX_VALUE) total else item.endMs.coerceIn(0L, total)
            Spacer(modifier = Modifier.height(8.dp))
            SectionLabel("Timeline")
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Start ${OverlayRenderer.formatTime(start)}  •  End ${OverlayRenderer.formatTime(end)}  •  Visible for ${OverlayRenderer.formatTime((end - start).coerceAtLeast(0L))}",
                color = AccentCyan,
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            LabeledSlider(
                label = "Start time",
                value = start.toFloat(),
                valueRange = 0f..total.toFloat(),
                onValueChange = { v ->
                    val ns = v.toLong().coerceIn(0L, (end - 50L).coerceAtLeast(0L))
                    onUpdate(item.copy(startMs = ns, endMs = end))
                },
                valueText = OverlayRenderer.formatTime(start)
            )
            LabeledSlider(
                label = "End time",
                value = end.toFloat(),
                valueRange = 0f..total.toFloat(),
                onValueChange = { v ->
                    val ne = v.toLong().coerceIn((start + 50L).coerceAtMost(total), total)
                    onUpdate(item.copy(startMs = start, endMs = ne))
                },
                valueText = OverlayRenderer.formatTime(end)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionButton(
                    text = "Start = playhead",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val ns = playheadMs.coerceIn(0L, (end - 50L).coerceAtLeast(0L))
                        onUpdate(item.copy(startMs = ns, endMs = end))
                    }
                )
                ActionButton(
                    text = "End = playhead",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val ne = playheadMs.coerceIn((start + 50L).coerceAtMost(total), total)
                        onUpdate(item.copy(startMs = start, endMs = ne))
                    }
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            ActionButton(
                text = "Show for whole timeline",
                onClick = { onUpdate(item.copy(startMs = 0L, endMs = total)) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        ActionButton(
            text = "Delete overlay",
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth(),
            icon = { Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.width(16.dp)) }
        )
        Spacer(modifier = Modifier.height(20.dp))
    }

    when (picker) {
        ColorTarget.TEXT -> ColorPickerDialog(
            initialColor = item.textColor,
            title = "Text / tint colour",
            onDismiss = { picker = null },
            onPick = { color ->
                picker = null
                onUpdate(item.copy(textColor = color))
            }
        )
        ColorTarget.ACCENT -> ColorPickerDialog(
            initialColor = item.accentColor,
            title = "Accent colour",
            onDismiss = { picker = null },
            onPick = { color ->
                picker = null
                onUpdate(item.copy(accentColor = color))
            }
        )
        ColorTarget.RING -> ColorPickerDialog(
            initialColor = item.ringColor,
            title = "Outline / ring colour",
            onDismiss = { picker = null },
            onPick = { color ->
                picker = null
                onUpdate(item.copy(ringColor = color))
            }
        )
        null -> {}
    }
}

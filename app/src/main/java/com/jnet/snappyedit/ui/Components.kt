package com.jnet.snappyedit.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jnet.snappyedit.model.ColorUtils
import com.jnet.snappyedit.model.Defaults
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.model.OverlayItem
import com.jnet.snappyedit.model.StickerIds
import com.jnet.snappyedit.render.OverlayRenderer
import com.jnet.snappyedit.ui.theme.AccentCyan
import com.jnet.snappyedit.ui.theme.AccentGold
import com.jnet.snappyedit.ui.theme.AccentPink
import com.jnet.snappyedit.ui.theme.AppBackground
import com.jnet.snappyedit.ui.theme.AppCard
import com.jnet.snappyedit.ui.theme.AppCardAlt
import com.jnet.snappyedit.ui.theme.AppSurface
import com.jnet.snappyedit.ui.theme.TextPrimary
import com.jnet.snappyedit.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun SnappyTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppBackground)
            .statusBarsPadding()
            .height(60.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
        } else {
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        actions()
    }
}

@Composable
fun DarkCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AppCard)
            .padding(14.dp),
        content = content
    )
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = AccentPink,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp
    )
}

@Composable
fun ChipButton(
    text: String,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = AccentPink
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) accent else AppCardAlt)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = if (selected) Color(0xFF15121A) else TextPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun ChipRow(
    items: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (value, label) ->
            ChipButton(
                text = label,
                selected = value == selected,
                onClick = { onSelect(value) }
            )
        }
    }
}

@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    valueText: String = String.format("%.2f", value),
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(text = valueText, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = AccentPink,
                activeTrackColor = AccentPink,
                inactiveTrackColor = AppCardAlt
            )
        )
    }
}

@Composable
fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    icon: (@Composable () -> Unit)? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) AccentPink else AppCardAlt,
            contentColor = if (primary) Color(0xFF1A0E13) else TextPrimary,
            disabledContainerColor = AppCardAlt.copy(alpha = 0.4f),
            disabledContentColor = TextSecondary
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
    ) {
        if (icon != null) {
            icon()
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun ColorSwatchRow(
    label: String,
    color: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AppCardAlt)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(color.toInt()))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = ColorUtils.hex(color), color = TextSecondary, fontSize = 11.sp)
    }
}

@Composable
fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AppCardAlt)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF1A0E13),
                checkedTrackColor = AccentPink,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = AppCard
            )
        )
    }
}

@Composable
fun ErrorDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppCard,
        title = { Text("Something went wrong", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = TextPrimary, fontSize = 13.sp) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK", color = AccentPink) }
        }
    )
}

@Composable
fun ResultDialog(
    title: String,
    message: String,
    onShare: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppCard,
        title = { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = TextPrimary, fontSize = 13.sp) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = AccentPink) }
        },
        dismissButton = if (onShare != null) {
            {
                TextButton(onClick = onShare) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share", color = AccentCyan)
                }
            }
        } else {
            null
        }
    )
}

@Composable
fun BusyDialog(title: String, message: String, progress: Float?) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = AppCard,
        title = { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = progress.coerceIn(0f, 1f),
                        modifier = Modifier.fillMaxWidth(),
                        color = AccentPink,
                        trackColor = AppCardAlt
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "${(progress.coerceIn(0f, 1f) * 100).roundToInt()}%", color = AccentPink, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = AccentPink,
                        trackColor = AppCardAlt
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Text(text = message, color = TextSecondary, fontSize = 12.sp)
            }
        },
        confirmButton = {}
    )
}

private val PRESET_COLORS: List<Long> = listOf(
    0xFFFFFFFF, 0xFFF2F4F8, 0xFFB0BEC5, 0xFF78909C, 0xFF455A64, 0xFF000000, 0xFF4F3A35, 0xFF795548,
    0xFFD32F2F, 0xFFFF5252, 0xFFFF6B6B, 0xFFFF7043, 0xFFFF9800, 0xFFFFA726, 0xFFFFC107, 0xFFFFD54F,
    0xFFFFEB3B, 0xFFCDDC39, 0xFF8BC34A, 0xFF4CAF50, 0xFF2E7D32, 0xFF009688, 0xFF4DD0E1, 0xFF26C6DA,
    0xFF00BCD4, 0xFF2196F3, 0xFF1976D2, 0xFF3F51B5, 0xFF673AB7, 0xFF9C27B0, 0xFFE040FB, 0xFFD68499,
    0xFFFF6B9D, 0xFFF48FB1, 0xFFF06292, 0xFFEC407A, 0xFFC2185B, 0xFF880E4F, 0xFF8D6E63, 0xFFA1887F
)

@Composable
fun ColorPickerDialog(
    initialColor: Long,
    title: String,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit
) {
    val start = remember(initialColor) { ColorUtils.argbToHsv(initialColor) }
    var hue by remember(initialColor) { mutableFloatStateOf(start[0]) }
    var saturation by remember(initialColor) { mutableFloatStateOf(start[1]) }
    var value by remember(initialColor) { mutableFloatStateOf(start[2]) }
    var alpha by remember(initialColor) { mutableFloatStateOf(start[3]) }
    var hexText by remember(initialColor) { mutableStateOf(ColorUtils.hex(initialColor)) }
    var error by remember { mutableStateOf<String?>(null) }

    val currentColor = ColorUtils.hsvToArgb(hue, saturation, value, alpha)

    fun applyHsv(h: Float, s: Float, v: Float, a: Float) {
        hue = h
        saturation = s
        value = v
        alpha = a
        hexText = ColorUtils.hex(ColorUtils.hsvToArgb(h, s, v, a))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppCard,
        title = { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(currentColor.toInt()))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(text = ColorUtils.hex(currentColor), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(text = "Hue/Saturation/Brightness/Alpha — every colour is available", color = TextSecondary, fontSize = 10.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                SectionLabel("Presets")
                Spacer(modifier = Modifier.height(6.dp))
                PRESET_COLORS.chunked(8).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { preset ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.toInt()))
                                    .clickable {
                                        val hsv = ColorUtils.argbToHsv(preset)
                                        applyHsv(hsv[0], hsv[1], hsv[2], hsv[3])
                                        error = null
                                    }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LabeledSlider(
                    label = "Hue",
                    value = hue,
                    valueRange = 0f..360f,
                    onValueChange = { applyHsv(it, saturation, value, alpha) },
                    valueText = "${hue.roundToInt()}°"
                )
                LabeledSlider(
                    label = "Saturation",
                    value = saturation,
                    valueRange = 0f..1f,
                    onValueChange = { applyHsv(hue, it, value, alpha) },
                    valueText = "${(saturation * 100).roundToInt()}%"
                )
                LabeledSlider(
                    label = "Brightness",
                    value = value,
                    valueRange = 0f..1f,
                    onValueChange = { applyHsv(hue, saturation, it, alpha) },
                    valueText = "${(value * 100).roundToInt()}%"
                )
                LabeledSlider(
                    label = "Opacity",
                    value = alpha,
                    valueRange = 0f..1f,
                    onValueChange = { applyHsv(hue, saturation, value, it) },
                    valueText = "${(alpha * 100).roundToInt()}%"
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { hexText = it },
                        label = { Text("Hex colour (#RRGGBB)", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    ActionButton(
                        text = "Apply",
                        onClick = {
                            val parsed = ColorUtils.parseHex(hexText)
                            if (parsed == null) {
                                error = "Invalid hex colour. Use #RRGGBB or #AARRGGBB."
                            } else {
                                val hsv = ColorUtils.argbToHsv(parsed)
                                applyHsv(hsv[0], hsv[1], hsv[2], hsv[3])
                                hexText = ColorUtils.hex(parsed)
                                error = null
                            }
                        }
                    )
                }
                if (error != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = error!!, color = Color(0xFFFF6B6B), fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(currentColor) }) {
                Text("Apply colour", color = AccentPink, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun StickerPickerDialog(
    onDismiss: () -> Unit,
    onPickBuiltin: (String) -> Unit,
    onPickCustom: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppCard,
        title = { Text("Add sticker", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                SectionLabel("Built-in stickers")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StickerIds.builtins.forEach { id ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(AppCardAlt)
                                .clickable { onPickBuiltin(id) }
                                .padding(8.dp)
                        ) {
                            val previewItem = remember(id) {
                                Defaults.stickerTemplate().copy(
                                    builtinSticker = id,
                                    size = 0.85f,
                                    x = 0.5f,
                                    y = 0.5f,
                                    opacity = 1f
                                )
                            }
                            Canvas(modifier = Modifier.size(64.dp)) {
                                drawIntoCanvas { canvas ->
                                    OverlayRenderer.draw(
                                        canvas = canvas.nativeCanvas,
                                        w = size.width.roundToInt().coerceAtLeast(1),
                                        h = size.height.roundToInt().coerceAtLeast(1),
                                        items = listOf(previewItem),
                                        timeMs = null,
                                        filter = FilterSettings(),
                                        drawVignette = false
                                    )
                                }
                            }
                            Text(text = StickerIds.label(id), color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                SectionLabel("Custom stickers")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Upload any PNG, JPG or WEBP image as a reusable sticker. It is copied into the app so it keeps working offline.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                ActionButton(
                    text = "Upload custom sticker",
                    onClick = onPickCustom,
                    primary = true,
                    icon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
        }
    )
}

private val EMOJI_LIST = listOf(
    "😀", "😁", "😂", "🤣", "😊", "😍", "🥰", "😘", "😎", "🤩", "🥳", "😜",
    "🤪", "😇", "🙂", "🙃", "😉", "😌", "😏", "😢", "😭", "😡", "🤬", "🤯",
    "😱", "🥺", "🤔", "🤨", "😴", "🤤", "😷", "🤒", "🤢", "🤮", "🥴", "😵",
    "🤠", "🥸", "🤡", "👻", "💀", "👽", "🤖", "🎃", "😺", "😻", "🙈", "🙉",
    "🔥", "💯", "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "💖", "💘",
    "✨", "⭐", "🌟", "💫", "🎉", "🎊", "🎈", "🎁", "👍", "👎", "👏", "🙏",
    "💪", "👌", "✌️", "🤞", "👀", "💋", "🌹", "🍕", "🍔", "🍻", "☕", "🎂"
)

@Composable
fun EmojiPickerDialog(
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    var customEmoji by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppCard,
        title = { Text("Add emoji", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)
                ) {
                    items(EMOJI_LIST) { emoji ->
                        Box(
                            modifier = Modifier
                                .padding(3.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AppCardAlt)
                                .clickable { onPick(emoji) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 22.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customEmoji,
                        onValueChange = { customEmoji = it },
                        label = { Text("Custom emoji / symbol", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    ActionButton(
                        text = "Add",
                        onClick = {
                            if (customEmoji.isNotBlank()) onPick(customEmoji.trim())
                        },
                        enabled = customEmoji.isNotBlank()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
        }
    )
}

@Composable
fun BottomSafeSpacer() {
    Spacer(modifier = Modifier.height(26.dp).navigationBarsPadding())
}

@Composable
fun PreviewBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(AppSurface),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun SmallIconButton(
    icon: @Composable () -> Unit,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick) { icon() }
}

@Composable
fun InfoPill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(AppSurface)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text = text, color = AccentGold, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

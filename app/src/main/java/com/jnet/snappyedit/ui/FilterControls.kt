package com.jnet.snappyedit.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jnet.snappyedit.model.FilterSettings
import com.jnet.snappyedit.ui.theme.TextSecondary
import kotlin.math.roundToInt

private fun pct(v: Float): String = "${(v * 100).roundToInt()}%"

/**
 * Shared advanced filter controls. With [extended] = true (photos/GIF) all tone, colour and
 * detail controls are shown. With [extended] = false (video preview/export) only adjustments
 * supported by the real-time video colour matrix and vignette are shown.
 */
@Composable
fun FilterSliders(
    filter: FilterSettings,
    onChange: (FilterSettings) -> Unit,
    extended: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SectionLabel("Presets / Looks")
        Spacer(modifier = Modifier.height(6.dp))
        ChipRow(
            items = FilterSettings.presetNames.map { it to it },
            selected = filter.preset,
            onSelect = { onChange(FilterSettings.preset(it)) }
        )
        Spacer(modifier = Modifier.height(10.dp))

        SectionLabel("Light")
        Spacer(modifier = Modifier.height(4.dp))
        LabeledSlider(
            label = "Exposure",
            value = filter.exposure,
            valueRange = -1f..1f,
            onValueChange = { onChange(filter.copy(exposure = it, preset = "Custom")) },
            valueText = pct(filter.exposure)
        )
        LabeledSlider(
            label = "Brightness",
            value = filter.brightness,
            valueRange = -1f..1f,
            onValueChange = { onChange(filter.copy(brightness = it, preset = "Custom")) },
            valueText = pct(filter.brightness)
        )
        LabeledSlider(
            label = "Contrast",
            value = filter.contrast,
            valueRange = -1f..1f,
            onValueChange = { onChange(filter.copy(contrast = it, preset = "Custom")) },
            valueText = pct(filter.contrast)
        )
        if (extended) {
            LabeledSlider(
                label = "Highlights",
                value = filter.highlights,
                valueRange = -1f..1f,
                onValueChange = { onChange(filter.copy(highlights = it, preset = "Custom")) },
                valueText = pct(filter.highlights)
            )
            LabeledSlider(
                label = "Shadows",
                value = filter.shadows,
                valueRange = -1f..1f,
                onValueChange = { onChange(filter.copy(shadows = it, preset = "Custom")) },
                valueText = pct(filter.shadows)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        SectionLabel("Colour")
        Spacer(modifier = Modifier.height(4.dp))
        LabeledSlider(
            label = "Saturation",
            value = filter.saturation,
            valueRange = -1f..1f,
            onValueChange = { onChange(filter.copy(saturation = it, preset = "Custom")) },
            valueText = pct(filter.saturation)
        )
        LabeledSlider(
            label = "Vibrance",
            value = filter.vibrance,
            valueRange = -1f..1f,
            onValueChange = { onChange(filter.copy(vibrance = it, preset = "Custom")) },
            valueText = pct(filter.vibrance)
        )
        LabeledSlider(
            label = "Warmth / temperature",
            value = filter.warmth,
            valueRange = -1f..1f,
            onValueChange = { onChange(filter.copy(warmth = it, preset = "Custom")) },
            valueText = pct(filter.warmth)
        )
        LabeledSlider(
            label = "Tint (green ↔ magenta)",
            value = filter.tint,
            valueRange = -1f..1f,
            onValueChange = { onChange(filter.copy(tint = it, preset = "Custom")) },
            valueText = pct(filter.tint)
        )
        LabeledSlider(
            label = "Hue shift",
            value = filter.hue,
            valueRange = -180f..180f,
            onValueChange = { onChange(filter.copy(hue = it, preset = "Custom")) },
            valueText = "${filter.hue.roundToInt()}°"
        )
        Spacer(modifier = Modifier.height(8.dp))

        SectionLabel("Detail & effects")
        Spacer(modifier = Modifier.height(4.dp))
        if (extended) {
            LabeledSlider(
                label = "Sharpness",
                value = filter.sharpness,
                valueRange = 0f..1f,
                onValueChange = { onChange(filter.copy(sharpness = it, preset = "Custom")) },
                valueText = pct(filter.sharpness)
            )
            LabeledSlider(
                label = "Structure (local contrast)",
                value = filter.structure,
                valueRange = 0f..1f,
                onValueChange = { onChange(filter.copy(structure = it, preset = "Custom")) },
                valueText = pct(filter.structure)
            )
            LabeledSlider(
                label = "Blur / soften",
                value = filter.blur,
                valueRange = 0f..1f,
                onValueChange = { onChange(filter.copy(blur = it, preset = "Custom")) },
                valueText = pct(filter.blur)
            )
            LabeledSlider(
                label = "Film grain",
                value = filter.grain,
                valueRange = 0f..1f,
                onValueChange = { onChange(filter.copy(grain = it, preset = "Custom")) },
                valueText = pct(filter.grain)
            )
            LabeledSlider(
                label = "Beautify (glamour glow)",
                value = filter.beautify,
                valueRange = 0f..1f,
                onValueChange = { onChange(filter.copy(beautify = it, preset = "Custom")) },
                valueText = pct(filter.beautify)
            )
            LabeledSlider(
                label = "Cartoonify",
                value = filter.cartoon,
                valueRange = 0f..1f,
                onValueChange = { onChange(filter.copy(cartoon = it, preset = "Custom")) },
                valueText = pct(filter.cartoon)
            )
        }
        LabeledSlider(
            label = "Vignette",
            value = filter.vignette,
            valueRange = 0f..1f,
            onValueChange = { onChange(filter.copy(vignette = it, preset = "Custom")) },
            valueText = pct(filter.vignette)
        )

        if (!extended) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Video export applies exposure, brightness, contrast, saturation, vibrance, warmth, tint, hue and vignette. Highlights, shadows, sharpness, structure, blur, grain, beautify and cartoon are photo-only tools.",
                color = TextSecondary,
                fontSize = 11.sp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        ActionButton(
            text = "Reset all adjustments",
            onClick = { onChange(FilterSettings()) }
        )
        Spacer(modifier = Modifier.height(20.dp))
    }
}

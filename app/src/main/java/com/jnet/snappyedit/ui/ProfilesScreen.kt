package com.jnet.snappyedit.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.core.SettingsStore
import com.jnet.snappyedit.media.MediaUtils
import com.jnet.snappyedit.model.ColorUtils
import com.jnet.snappyedit.model.Profile
import com.jnet.snappyedit.model.StickerIds
import com.jnet.snappyedit.model.Transition
import com.jnet.snappyedit.ui.theme.AccentCyan
import com.jnet.snappyedit.ui.theme.AppBackground
import com.jnet.snappyedit.ui.theme.AppCardAlt
import com.jnet.snappyedit.ui.theme.TextPrimary
import com.jnet.snappyedit.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
fun ProfilesScreen(onBack: () -> Unit) {
    var refresh by remember { mutableStateOf(0) }
    var profileName by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var resultTitle by remember { mutableStateOf("") }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultUri by remember { mutableStateOf<Uri?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) {
            Diag.warn(ErrorCodes.PREF_LOAD, "Profiles", "Settings import picker cancelled")
        } else {
            scope.launch {
                try {
                    val raw = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                            it.readText()
                        } ?: throw IOException("Unable to open selected JSON file")
                    }
                    val result = withContext(Dispatchers.IO) {
                        SettingsStore.importAllJson(raw)
                    }
                    if (result.success) {
                        refresh++
                        statusMessage = result.message
                        resultTitle = "Settings imported"
                        resultMessage = result.message
                        resultUri = null
                    } else {
                        errorMessage = result.message
                    }
                } catch (t: Throwable) {
                    Diag.error(ErrorCodes.PREF_LOAD, "Profiles", "Settings JSON import failed", t)
                    errorMessage = "Import failed (${ErrorCodes.PREF_LOAD}): ${t.message ?: t.javaClass.simpleName}"
                }
            }
        }
    }

    val profiles: List<Profile> = remember(refresh) { SettingsStore.getProfiles() }
    val current: Profile = remember(refresh) { SettingsStore.currentSettingsAsProfile("Last used") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            SnappyTopBar(
                title = "Profiles & Settings",
                subtitle = "Everything persists automatically between sessions",
                onBack = onBack
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 28.dp)
            ) {
                DarkCard {
                    SectionLabel("Current last-used settings (auto-saved)")
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingLine(
                        "Filter",
                        "${current.filter.preset} — brightness ${current.filter.brightness.toInt()}, contrast ${current.filter.contrast.toInt()}, saturation ${current.filter.saturation.toInt()}, hue ${current.filter.hue.toInt()}°, warmth ${current.filter.warmth.toInt()}, vignette ${(current.filter.vignette * 100).toInt()}%"
                    )
                    SettingLine(
                        "Crop / geometry preference",
                        "Crop ratio ${current.geometry.cropRatio}, rotation ${current.geometry.rotation * 90}°, flip H ${current.geometry.flipH}, flip V ${current.geometry.flipV}, straighten ${current.geometry.straighten}°"
                    )
                    SettingLine(
                        "Recolour",
                        if (current.recolor.enabled) "On — replace ${ColorUtils.hex(current.recolor.targetColor)} with ${ColorUtils.hex(current.recolor.replaceColor)}, tolerance ${(current.recolor.tolerance * 100).toInt()}%, strength ${(current.recolor.strength * 100).toInt()}%" else "Off"
                    )
                    SettingLine(
                        "Text template",
                        "Style ${current.textTemplate.style}, font ${current.textTemplate.font}, size ${(current.textTemplate.size * 100).toInt()}%, opacity ${(current.textTemplate.opacity * 100).toInt()}%, text colours ${ColorUtils.hex(current.textTemplate.textColor)} / ${ColorUtils.hex(current.textTemplate.accentColor)} / ${ColorUtils.hex(current.textTemplate.ringColor)}"
                    )
                    SettingLine(
                        "Emoji template",
                        "${current.emojiTemplate.text} — size ${(current.emojiTemplate.size * 100).toInt()}%, opacity ${(current.emojiTemplate.opacity * 100).toInt()}%, rotation ${current.emojiTemplate.rotation.toInt()}°"
                    )
                    SettingLine(
                        "Sticker template",
                        "${if (current.stickerTemplate.stickerPath.isNotBlank()) "Custom sticker: ${current.stickerTemplate.stickerPath.substringAfterLast('/')}" else "Built-in: ${StickerIds.label(current.stickerTemplate.builtinSticker)}"} — size ${(current.stickerTemplate.size * 100).toInt()}%, opacity ${(current.stickerTemplate.opacity * 100).toInt()}%"
                    )
                    SettingLine(
                        "Slideshow",
                        "${current.slideshow.slideDurationMs} ms per photo, transition ${current.slideshow.transition}, transition ${current.slideshow.transitionMs} ms, ${current.slideshow.fps} fps, ${current.slideshow.maxSize} px, fit ${current.slideshow.fitMode}, loop ${current.slideshow.loop}"
                    )
                    SettingLine(
                        "Video",
                        "Speed ${current.video.speed}x, ${if (current.video.mute) "video audio muted" else "video audio ${(current.video.videoVolume * 100).toInt()}%"} (fade in ${current.video.videoFadeInMs}ms / out ${current.video.videoFadeOutMs}ms), music ${(current.video.musicVolume * 100).toInt()}% (fade ${current.video.musicFadeInMs}/${current.video.musicFadeOutMs}ms), voiceover ${(current.video.voiceVolume * 100).toInt()}%"
                    )
                    SettingLine(
                        "Frame",
                        "Style ${current.frame.style}, placement ${current.frame.placement}, width ${(current.frame.width * 1000).toInt() / 10f}% of short side, opacity ${(current.frame.opacity * 100).toInt()}%, colour ${ColorUtils.hex(current.frame.color)}, accent ${ColorUtils.hex(current.frame.accentColor)}"
                    )
                    SettingLine(
                        "Watermark",
                        if (current.watermark.enabled) "On — \"${current.watermark.text.replace("\n", " ")}\" at ${current.watermark.position}, size ${(current.watermark.size * 100).toInt()}%, opacity ${(current.watermark.opacity * 100).toInt()}%, colour ${ColorUtils.hex(current.watermark.color)}" else "Off"
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                DarkCard {
                    SectionLabel("Save current settings as a profile")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Profiles store the filter, recolour, overlay templates, slideshow and video options. Apply a profile later to restore all of these defaults.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        label = { Text("Profile name", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ActionButton(
                        text = "Save profile",
                        primary = true,
                        onClick = {
                            if (profileName.isBlank()) {
                                errorMessage = "Please enter a profile name (${ErrorCodes.PREF_SAVE})."
                            } else {
                                val ok = SettingsStore.saveProfile(profileName)
                                if (ok) {
                                    statusMessage = "Profile '${profileName.trim()}' saved."
                                    profileName = ""
                                    refresh++
                                } else {
                                    errorMessage = "Could not save that profile (${ErrorCodes.PREF_SAVE})."
                                }
                            }
                        }
                    )
                    if (statusMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = statusMessage!!, color = AccentCyan, fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                DarkCard {
                    SectionLabel("Saved profiles (${profiles.size})")
                    Spacer(modifier = Modifier.height(8.dp))
                    if (profiles.isEmpty()) {
                        Text(
                            text = "No saved profiles yet. Configure your filters, overlays and export options in the editors, then save them here for one-tap reuse.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        profiles.forEach { profile ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .background(AppCardAlt, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = profile.name,
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "Filter: ${profile.filter.preset} • Text: ${profile.textTemplate.style} • Slideshow: ${profile.slideshow.slideDurationMs / 1000f}s, ${profile.slideshow.transition}, ${profile.slideshow.fps} fps • Video: ${profile.video.speed}x${if (profile.video.mute) ", muted" else ""}",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ActionButton(
                                        text = "Apply profile",
                                        primary = true,
                                        onClick = {
                                            val applied = SettingsStore.applyProfile(profile.name)
                                            if (applied == null) {
                                                errorMessage = "Profile '${profile.name}' could not be applied (${ErrorCodes.PREF_LOAD})."
                                            } else {
                                                statusMessage = "Applied profile '${profile.name}'. New overlays and editors will use its settings."
                                                refresh++
                                            }
                                        }
                                    )
                                    ActionButton(
                                        text = "Delete",
                                        onClick = {
                                            SettingsStore.deleteProfile(profile.name)
                                            statusMessage = "Deleted profile '${profile.name}'."
                                            refresh++
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                DarkCard {
                    SectionLabel("Backup & transfer settings (JSON)")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Export all profiles plus the current last-used settings (filters, recolour, overlay templates, frame, watermark, slideshow and video options) to a JSON file in Downloads/SnappyEdit. Import a previously exported JSON file to restore profiles and settings on any device.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ActionButton(
                            text = "Export settings JSON",
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scope.launch {
                                    try {
                                        val outcome = withContext(Dispatchers.IO) {
                                            val json = SettingsStore.exportAllJson().toString(2)
                                            val name = MediaUtils.timestampName("SnappyEdit_settings", "json")
                                            val uri = MediaUtils.saveBytesToDownloads(
                                                context, name, "application/json",
                                                json.toByteArray(Charsets.UTF_8)
                                            )
                                            name to uri
                                        }
                                        val name = outcome.first
                                        val savedUri = outcome.second
                                        if (savedUri == null) {
                                            errorMessage = "Could not write settings JSON to Downloads (${ErrorCodes.PREF_SAVE})."
                                        } else {
                                            statusMessage = "Exported settings JSON: $name"
                                            resultTitle = "Settings exported"
                                            resultMessage = "Saved to Downloads/SnappyEdit/$name\n\nProfiles: ${profiles.size} plus all current last-used settings."
                                            resultUri = savedUri
                                            Diag.info(ErrorCodes.PREF_SAVE, "Profiles", "Exported settings JSON $name")
                                        }
                                    } catch (t: Throwable) {
                                        Diag.error(ErrorCodes.PREF_SAVE, "Profiles", "Settings export failed", t)
                                        errorMessage = "Export failed (${ErrorCodes.PREF_SAVE}): ${t.message ?: t.javaClass.simpleName}"
                                    }
                                }
                            }
                        )
                        ActionButton(
                            text = "Import settings JSON",
                            modifier = Modifier.weight(1f),
                            onClick = { importSettingsLauncher.launch("*/*") }
                        )
                    }
                    if (statusMessage != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = statusMessage!!, color = AccentCyan, fontSize = 11.sp)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Settings are stored locally in SharedPreferences as JSON. Corrupt or unreadable saved data automatically falls back to defaults and logs a diagnostic code (${ErrorCodes.PREF_LOAD}).",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }

    if (errorMessage != null) {
        ErrorDialog(message = errorMessage!!, onDismiss = { errorMessage = null })
    }
    if (resultMessage != null) {
        val savedUri = resultUri
        ResultDialog(
            title = resultTitle,
            message = resultMessage!!,
            onShare = if (savedUri != null) {
                { MediaUtils.shareFile(context, savedUri, "application/json", "Share settings JSON") }
            } else null,
            onDismiss = {
                resultMessage = null
                resultUri = null
            }
        )
    }
}

@Composable
private fun SettingLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(text = label.uppercase(), color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        Text(text = value, color = TextPrimary, fontSize = 12.sp)
    }
}

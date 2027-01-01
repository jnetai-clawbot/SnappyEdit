package com.jnet.snappyedit.ui

import android.os.Build
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jnet.snappyedit.BuildConfig
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.ui.theme.AccentCyan
import com.jnet.snappyedit.ui.theme.AccentGold
import com.jnet.snappyedit.ui.theme.AccentPink
import com.jnet.snappyedit.ui.theme.AppBackground
import com.jnet.snappyedit.ui.theme.TextPrimary
import com.jnet.snappyedit.ui.theme.TextSecondary

private val ERROR_CATALOG = listOf(
    ErrorCodes.APP_START to "App start / diagnostics initialised",
    ErrorCodes.APP_CRASH to "Unhandled crash captured by global handler",
    ErrorCodes.APP_UPDATE to "App info / update helper",
    ErrorCodes.IMG_LOAD to "Photo decode or picker failure",
    ErrorCodes.IMG_FILTER to "Photo filter or recolour preview failure",
    ErrorCodes.IMG_EXPORT to "Photo export/save failure",
    ErrorCodes.IMG_OOM to "Out of memory decoding a large photo",
    ErrorCodes.STICKER_LOAD to "Built-in / custom sticker load failure",
    ErrorCodes.VID_META to "Video metadata/copy failure",
    ErrorCodes.VID_PLAYBACK to "ExoPlayer preview playback error",
    ErrorCodes.VID_EXPORT to "Media3 video export error",
    ErrorCodes.VID_EXPORT_CANCEL to "Video export cancelled",
    ErrorCodes.VID_PICK to "Video picker returned nothing",
    ErrorCodes.GIF_ENCODE to "Animated GIF render/encode failure",
    ErrorCodes.GIF_LOAD to "Slideshow image decode failure",
    ErrorCodes.MP4_SLIDESHOW to "Slideshow MP4 export failure",
    ErrorCodes.PREF_LOAD to "Settings/profile load or corrupt JSON fallback",
    ErrorCodes.PREF_SAVE to "Settings/profile save failure",
    ErrorCodes.UPDATE_CHECK to "GitHub update check failure (falls back to browser)",
    ErrorCodes.STORE_SAVE to "MediaStore / Downloads save failure",
    ErrorCodes.AUDIO_RECORD to "Voiceover recording failure (MediaRecorder / permission)",
    ErrorCodes.AUDIO_LOAD to "Music track / audio preview load failure",
    ErrorCodes.AUDIO_EXPORT to "Audio mixing / music / voiceover export preparation failure",
    ErrorCodes.UI_ACTION to "Generic UI action / share / intent failure"
)

@Composable
fun DiagnosticsScreen(onBack: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val logVersion = Diag.version.intValue
    var refresh by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf<String?>(null) }
    val memoryLogs = remember(logVersion, refresh) { Diag.recentLogs() }
    val fileLog = remember(refresh) { Diag.readLogFile(18_000) }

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
                title = "Diagnostics",
                subtitle = "Persistent error codes, logs and device info",
                onBack = onBack
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 30.dp)
            ) {
                DarkCard {
                    SectionLabel("Diagnostic system")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Snappy Edit keeps permanent error handling and diagnostics enabled. Every failure writes a stable error code, a timestamped debug line, stack trace (when available) and device context to logcat and to a rotating log file. Logs are never auto-removed so future issues can always be traced.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DiagLine("App version", "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
                    DiagLine("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    DiagLine("Device", "${Build.MANUFACTURER} ${Build.MODEL}")
                    DiagLine("Log file", Diag.logFile().absolutePath)
                    DiagLine("Memory buffer", "${memoryLogs.size} entries (max 400)")
                }
                Spacer(modifier = Modifier.height(12.dp))

                DarkCard {
                    SectionLabel("Actions")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                    ) {
                        ActionButton(
                            text = "Copy logs",
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val text = buildString {
                                    appendLine("Snappy Edit diagnostics v${BuildConfig.VERSION_NAME}")
                                    appendLine("Android ${Build.VERSION.RELEASE} API ${Build.VERSION.SDK_INT} / ${Build.MANUFACTURER} ${Build.MODEL}")
                                    appendLine("--- memory logs ---")
                                    memoryLogs.forEach { appendLine(it) }
                                    appendLine("--- persisted log ---")
                                    appendLine(Diag.readLogFile(60_000))
                                }
                                clipboard.setText(AnnotatedString(text))
                                status = "Logs copied to clipboard."
                            }
                        )
                        ActionButton(
                            text = "Refresh",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                refresh++
                                status = "Diagnostics refreshed."
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                    ) {
                        ActionButton(
                            text = "Clear memory log",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                Diag.clearMemoryLogs()
                                refresh++
                                status = "In-memory log buffer cleared (persisted file log kept)."
                            }
                        )
                        ActionButton(
                            text = "Clear persisted log",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                try {
                                    val result = Diag.logFile().delete()
                                    refresh++
                                    status = if (result) "Persisted log cleared." else "No persisted log file to clear."
                                } catch (t: Throwable) {
                                    Diag.error(ErrorCodes.UI_ACTION, "Diagnostics", "Could not clear persisted log", t)
                                    status = "Could not clear persisted log (${ErrorCodes.UI_ACTION})."
                                }
                            }
                        )
                    }
                    if (status != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = status!!, color = AccentCyan, fontSize = 11.sp)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                DarkCard {
                    SectionLabel("Error code catalog")
                    Spacer(modifier = Modifier.height(8.dp))
                    ERROR_CATALOG.forEach { (code, desc) ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(
                                text = code,
                                color = AccentGold,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(0.38f)
                            )
                            Text(
                                text = desc,
                                color = TextSecondary,
                                fontSize = 10.sp,
                                modifier = Modifier.weight(0.62f)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                DarkCard {
                    SectionLabel("Live memory log (${memoryLogs.size})")
                    Spacer(modifier = Modifier.height(8.dp))
                    if (memoryLogs.isEmpty()) {
                        Text(
                            text = "No log entries in memory yet. Use the editors and return here — every action and failure is recorded.",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    } else {
                        memoryLogs.asReversed().forEach { entry ->
                            Text(
                                text = entry,
                                color = if (entry.contains(" ERROR ")) AccentPink else TextPrimary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                DarkCard {
                    SectionLabel("Persisted log file (last 18000 chars)")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (fileLog.isBlank()) "Log file is empty or not created yet." else fileLog,
                        color = TextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(text = label.uppercase(), color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
        Text(text = value, color = TextPrimary, fontSize = 12.sp)
    }
}

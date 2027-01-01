package com.jnet.snappyedit.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jnet.snappyedit.BuildConfig
import com.jnet.snappyedit.core.AppInfo
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.ui.theme.AccentCyan
import com.jnet.snappyedit.ui.theme.AccentGold
import com.jnet.snappyedit.ui.theme.AccentPink
import com.jnet.snappyedit.ui.theme.AppBackground
import com.jnet.snappyedit.ui.theme.AppCard
import com.jnet.snappyedit.ui.theme.AppCardAlt
import com.jnet.snappyedit.ui.theme.TextPrimary
import com.jnet.snappyedit.ui.theme.TextSecondary

sealed interface AppScreen {
    data object Home : AppScreen
    data class ImageEditor(val uri: Uri) : AppScreen
    data class VideoEditor(val uri: Uri) : AppScreen
    data class Slideshow(val uris: List<Uri>) : AppScreen
    data object Profiles : AppScreen
    data object About : AppScreen
    data object Diagnostics : AppScreen
}

@Composable
fun SnappyRoot() {
    var screen by remember { mutableStateOf<AppScreen>(AppScreen.Home) }
    BackHandler(enabled = screen != AppScreen.Home) {
        screen = AppScreen.Home
    }
    when (val current = screen) {
        AppScreen.Home -> HomeScreen(onOpen = { screen = it })
        is AppScreen.ImageEditor -> ImageEditorScreen(
            uri = current.uri,
            onBack = { screen = AppScreen.Home }
        )
        is AppScreen.VideoEditor -> VideoEditorScreen(
            uri = current.uri,
            onBack = { screen = AppScreen.Home }
        )
        is AppScreen.Slideshow -> SlideshowScreen(
            uris = current.uris,
            onBack = { screen = AppScreen.Home }
        )
        AppScreen.Profiles -> ProfilesScreen(onBack = { screen = AppScreen.Home })
        AppScreen.About -> AboutScreen(onBack = { screen = AppScreen.Home })
        AppScreen.Diagnostics -> DiagnosticsScreen(onBack = { screen = AppScreen.Home })
    }
}

@Composable
fun HomeScreen(onOpen: (AppScreen) -> Unit) {
    val uriHandler = LocalUriHandler.current

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            Diag.info(ErrorCodes.IMG_LOAD, "Home", "Image selected: $uri")
            onOpen(AppScreen.ImageEditor(uri))
        } else {
            Diag.warn(ErrorCodes.IMG_LOAD, "Home", "Image picker returned no selection")
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            Diag.info(ErrorCodes.VID_META, "Home", "Video selected: $uri")
            onOpen(AppScreen.VideoEditor(uri))
        } else {
            Diag.warn(ErrorCodes.VID_PICK, "Home", "Video picker returned no selection")
        }
    }

    val slideshowPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            Diag.info(ErrorCodes.GIF_LOAD, "Home", "Slideshow images selected: ${uris.size}")
            onOpen(AppScreen.Slideshow(uris))
        } else {
            Diag.warn(ErrorCodes.GIF_LOAD, "Home", "Slideshow picker returned no images")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 18.dp, bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Snappy Edit",
                        color = TextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Photos • Videos • GIFs • Stickers • Text",
                        color = AccentPink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                InfoPill(text = "v${BuildConfig.VERSION_NAME}")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "A powerful image and video editor with timed video stickers, text and emoji overlays, recolouring, filters, speed control, animations, GIF creation and the exact Telegram-style circle badge.",
                color = TextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(16.dp))

            ToolCard(
                badge = "IMG",
                badgeColor = AccentPink,
                title = "Edit Photo",
                description = "Filters, selective recolour, unlimited text, emoji and stickers, resizing, rotation, opacity and the reference circle badge.",
                onClick = { imagePicker.launch("image/*") }
            )
            Spacer(modifier = Modifier.height(10.dp))
            ToolCard(
                badge = "VID",
                badgeColor = AccentCyan,
                title = "Edit Video",
                description = "Timeline overlays (text, emoji, stickers) with start/end times, move/resize on screen, speed change, trim, filters, recolour and animations.",
                onClick = { videoPicker.launch("video/*") }
            )
            Spacer(modifier = Modifier.height(10.dp))
            ToolCard(
                badge = "GIF",
                badgeColor = AccentGold,
                title = "Photos → GIF / MP4",
                description = "Turn JPG/PNG photos into animated GIFs or MP4 videos with fade, crossfade, slide, zoom and wipe transitions plus overlays.",
                onClick = { slideshowPicker.launch("image/*") }
            )
            Spacer(modifier = Modifier.height(10.dp))
            ToolCard(
                badge = "PRO",
                badgeColor = AccentPink,
                title = "Profiles & Settings",
                description = "All settings and options persist automatically and can be saved as named profiles to reuse later.",
                onClick = { onOpen(AppScreen.Profiles) }
            )
            Spacer(modifier = Modifier.height(10.dp))
            ToolCard(
                badge = "i",
                badgeColor = AccentCyan,
                title = "About & Updates",
                description = "Made by jnetai.com • version ${BuildConfig.VERSION_NAME} • check for updates • share this app.",
                onClick = { onOpen(AppScreen.About) }
            )
            Spacer(modifier = Modifier.height(10.dp))
            ToolCard(
                badge = "!",
                badgeColor = AccentGold,
                title = "Diagnostics",
                description = "Persistent error codes, debug logs, stack traces and device details for fast troubleshooting.",
                onClick = { onOpen(AppScreen.Diagnostics) }
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Made by jnetai.com",
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clickable { uriHandler.openUri(AppInfo.WEBSITE) }
            )
        }
    }
}

@Composable
private fun ToolCard(
    badge: String,
    badgeColor: Color,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AppCard)
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(badgeColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badge,
                color = badgeColor,
                fontSize = if (badge.length > 1) 13.sp else 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(3.dp))
            Text(text = description, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(AppCardAlt)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(text = "Open", color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

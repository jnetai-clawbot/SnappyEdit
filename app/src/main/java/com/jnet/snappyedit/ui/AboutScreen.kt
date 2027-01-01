package com.jnet.snappyedit.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jnet.snappyedit.BuildConfig
import com.jnet.snappyedit.core.AppInfo
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.ui.theme.AccentCyan
import com.jnet.snappyedit.ui.theme.AccentPink
import com.jnet.snappyedit.ui.theme.AppBackground
import com.jnet.snappyedit.ui.theme.AppCard
import com.jnet.snappyedit.ui.theme.AppCardAlt
import com.jnet.snappyedit.ui.theme.TextPrimary
import com.jnet.snappyedit.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class UpdateDialogState(
    val title: String,
    val message: String,
    val url: String?
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var updateDialog by remember { mutableStateOf<UpdateDialogState?>(null) }

    fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.UI_ACTION, "About", "Unable to open URL $url", t)
        }
    }

    fun shareApp() {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Snappy Edit")
                putExtra(
                    Intent.EXTRA_TEXT,
                    AppInfo.shareText(BuildConfig.VERSION_NAME)
                )
            }
            context.startActivity(Intent.createChooser(intent, "Share Snappy Edit"))
        } catch (t: Throwable) {
            Diag.error(ErrorCodes.UI_ACTION, "About", "Unable to share app", t)
        }
    }

    fun checkForUpdates() {
        if (checking) return
        checking = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    AppInfo.checkForUpdate(BuildConfig.VERSION_NAME)
                }
                if (!result.success) {
                    openUrl(AppInfo.LATEST_RELEASE_URL)
                    updateDialog = UpdateDialogState(
                        title = "Update check failed",
                        message = "${result.errorMessage ?: "Update check failed (${ErrorCodes.UPDATE_CHECK})"}\n\nAs a fallback, the latest GitHub release page has been opened in your browser.",
                        url = null
                    )
                } else if (AppInfo.isNewerVersion(result.latestTag, BuildConfig.VERSION_NAME)) {
                    val notes = result.notes.trim().take(600)
                    updateDialog = UpdateDialogState(
                        title = "Update available — ${result.latestTag}",
                        message = "Installed: v${BuildConfig.VERSION_NAME}\nLatest release: ${result.latestTag}${if (notes.isNotBlank()) "\n\n$notes" else ""}",
                        url = result.releaseUrl
                    )
                } else {
                    updateDialog = UpdateDialogState(
                        title = "You're up to date",
                        message = "Installed: v${BuildConfig.VERSION_NAME}\nLatest GitHub release: ${result.latestTag}",
                        url = result.releaseUrl
                    )
                }
            } catch (t: Throwable) {
                Diag.error(ErrorCodes.UPDATE_CHECK, "About", "Update check crashed", t)
                openUrl(AppInfo.LATEST_RELEASE_URL)
                updateDialog = UpdateDialogState(
                    title = "Update check failed",
                    message = "Update check failed (${ErrorCodes.UPDATE_CHECK}): ${t.message ?: t.javaClass.simpleName}\n\nThe latest release page has been opened in your browser as a fallback.",
                    url = null
                )
            } finally {
                checking = false
            }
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
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            SnappyTopBar(title = "About", subtitle = "Snappy Edit", onBack = onBack)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(AppCard),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD68499)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "SE", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(text = "Snappy Edit", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Version v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    color = AccentPink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Full version number matches the GitHub release tag (v${BuildConfig.VERSION_NAME})",
                    color = TextSecondary,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Made by jnetai.com",
                    color = AccentCyan,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { openUrl(AppInfo.WEBSITE) }
                )
                Spacer(modifier = Modifier.height(14.dp))

                DarkCard {
                    SectionLabel("App details")
                    Spacer(modifier = Modifier.height(8.dp))
                    InfoLine("Package", BuildConfig.APPLICATION_ID)
                    InfoLine("Version", "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    InfoLine("Website", "jnetai.com", onClick = { openUrl(AppInfo.WEBSITE) })
                    InfoLine("Repository", AppInfo.REPO, onClick = { openUrl(AppInfo.REPO_URL) })
                    InfoLine("Releases", AppInfo.RELEASES_URL, onClick = { openUrl(AppInfo.RELEASES_URL) })
                    InfoLine("Compatibility", "Samsung Galaxy S8 and newer, Google Pixel 6 and newer (Android 8.0+)")
                }
                Spacer(modifier = Modifier.height(12.dp))

                DarkCard {
                    SectionLabel("Updates & sharing")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Check GitHub for the newest release. If the check fails, the app automatically falls back to opening the latest releases page. Updates reuse the same signing keystore so they install over the existing app without uninstalling.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ActionButton(
                        text = if (checking) "Checking…" else "Check for update",
                        primary = true,
                        enabled = !checking,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { checkForUpdates() },
                        icon = {
                            if (checking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF1A0E13)
                                )
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ActionButton(
                        text = "Share app",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { shareApp() }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ActionButton(
                        text = "Open latest release page",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { openUrl(AppInfo.LATEST_RELEASE_URL) }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Snappy Edit combines the editing depth of Snapseed with sticker/text overlays and adds timed video overlays, selective recolouring, GIF creation and full profile persistence.",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    val dialog = updateDialog
    if (dialog != null) {
        AlertDialog(
            onDismissRequest = { updateDialog = null },
            containerColor = AppCard,
            title = { Text(dialog.title, color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text(dialog.message, color = TextPrimary, fontSize = 13.sp) },
            confirmButton = {
                if (dialog.url != null) {
                    TextButton(onClick = {
                        val url = dialog.url ?: AppInfo.LATEST_RELEASE_URL
                        updateDialog = null
                        openUrl(url)
                    }) { Text("Open release page", color = AccentPink) }
                } else {
                    TextButton(onClick = { updateDialog = null }) { Text("OK", color = AccentPink) }
                }
            },
            dismissButton = if (dialog.url != null) {
                { TextButton(onClick = { updateDialog = null }) { Text("Close", color = TextSecondary) } }
            } else null
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(92.dp))
        Text(
            text = value,
            color = if (onClick != null) AccentCyan else TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

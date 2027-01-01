package com.jnet.snappyedit.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jnet.snappyedit.core.SettingsStore
import com.jnet.snappyedit.ui.theme.AccentCyan
import com.jnet.snappyedit.ui.theme.AppCard
import com.jnet.snappyedit.ui.theme.TextPrimary
import com.jnet.snappyedit.ui.theme.TextSecondary

/**
 * Compact "save current settings to a profile" section shown at the bottom of the editor option
 * panels (frames, watermark, filters, recolour). Captures the current filter, geometry preference,
 * recolour, overlay templates, frame, watermark, slideshow and video options.
 */
@Composable
fun SaveToProfileSection(modifier: Modifier = Modifier) {
    var showDialog by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        SectionLabel("Save to profile")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Store the current settings, frame, watermark, filters and effects as a named profile for future use.",
            color = TextSecondary,
            fontSize = 11.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        ActionButton(
            text = "Save current settings to profile…",
            primary = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                profileName = ""
                showDialog = true
            }
        )
        if (status != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = status!!, color = AccentCyan, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.height(20.dp))
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = AppCard,
            title = { Text("Save profile", color = TextPrimary) },
            text = {
                Column {
                    Text(
                        text = "Enter a name for this profile. Saving with an existing name replaces that profile.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        label = { Text("Profile name", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = profileName.trim()
                        if (cleaned.isNotEmpty()) {
                            if (SettingsStore.saveProfile(cleaned)) {
                                status = "Saved profile '$cleaned'."
                            } else {
                                status = "Could not save profile."
                            }
                        }
                        showDialog = false
                    }
                ) { Text("Save", color = com.jnet.snappyedit.ui.theme.AccentPink) }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

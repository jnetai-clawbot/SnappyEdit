package com.jnet.snappyedit.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * Centres any editing canvas inside the available preview area and fits it to the largest size
 * that keeps [aspectRatio]. Used by the photo, slideshow and video editors so every canvas is
 * horizontally and vertically centred instead of sticking to the left/top edge.
 */
@Composable
fun CenteredCanvasHost(
    aspectRatio: Float,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val safeAspect = aspectRatio.coerceIn(0.05f, 20f)
            val boxAspect = maxWidth.value / maxHeight.value.coerceAtLeast(0.01f)
            val fitted = if (safeAspect >= boxAspect) {
                Modifier.fillMaxWidth()
            } else {
                Modifier.fillMaxHeight()
            }
            Box(
                modifier = fitted.aspectRatio(safeAspect),
                contentAlignment = Alignment.Center
            ) {
                content(Modifier.fillMaxSize())
            }
        }
    }
}

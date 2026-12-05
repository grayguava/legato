package com.grayguava.legato.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.grayguava.legato.library.LikedCoverArt
import com.grayguava.legato.ui.icons.SfIcons

/**
 * Liked Music's cover: the artwork the app keeps, or the drawn tile standing
 * in for it until the first fetch lands.
 */
@Composable
public fun LikedCover(modifier: Modifier = Modifier) {
    val file by LikedCoverArt.file.collectAsState()
    val art = file
    if (art == null) {
        DrawnLikedCover(modifier)
    } else {
        AsyncImage(art, null, modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** The cover drawn here, for before the real one is on the device. */
@Composable
public fun DrawnLikedCover(modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF9B8AF3), Color(0xFFC87BE2), Color(0xFFF8579E))))
            .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(SfIcons.HandThumbsUpFill, null, Modifier.size(maxWidth * 0.5f), tint = Color.White)
    }
}

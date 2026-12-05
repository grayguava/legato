package com.grayguava.legato.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.grayguava.legato.ui.icons.SfIcons

/**
 * Liked Music's cover: the purple-to-pink tile with the white thumb, sized off
 * the tile so the page's big art and the card's small one look alike.
 */
@Composable
public fun LikedCover(modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF9B8AF3), Color(0xFFC87BE2), Color(0xFFF8579E))))
            .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(SfIcons.HandThumbsUpFill, null, Modifier.size(maxWidth * 0.5f), tint = Color.White)
    }
}

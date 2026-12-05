package com.grayguava.legato.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.grayguava.legato.ui.icons.SfIcons

/** Liked Music's fallback cover: the purple-to-pink tile with the white thumb. */
@Composable
public fun LikedCover(glyphSize: Dp = 56.dp, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF8C6AF0), Color(0xFFF95AAE)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(SfIcons.ThinHandThumbsUpFill, null, Modifier.size(glyphSize), tint = Color.White)
    }
}

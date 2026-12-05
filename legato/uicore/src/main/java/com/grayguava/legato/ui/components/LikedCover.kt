package com.grayguava.legato.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.grayguava.legato.uicore.R

/**
 * Liked Music's cover: YouTube Music's own artwork for the auto playlist,
 * bundled so it is the same signed in, signed out, with songs or without.
 */
@Composable
public fun LikedCover(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.liked_music), null, modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

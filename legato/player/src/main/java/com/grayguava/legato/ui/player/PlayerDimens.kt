package com.grayguava.legato.ui.player

import androidx.compose.runtime.CompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The player's rhythm: the gap between the blocks under the cover, and where the
 * format line and the seek bar sit. One object, so a gap is one change — or one
 * number of the page height, for a different screen.
 */
public data class PlayerDimens(
    public val gap: Dp = 20.dp,
    public val tight: Dp = 18.dp,
    public val seekLift: Dp = 20.dp,
    public val statsInset: Dp = 8.dp,
    /** Room kept under the cover, so the art ends a little above the title. */
    public val coverInset: Dp = 12.dp,
) {
    /** The gap under the seek bar, measured back from [gap] so its lift doesn't widen it. */
    public val afterSeek: Dp
        get() = (gap - seekLift).coerceAtLeast(0.dp)
}

public val LocalPlayerDimens: CompositionLocal<PlayerDimens> = staticCompositionLocalOf { PlayerDimens() }

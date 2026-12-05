package com.grayguava.legato.ui.components

import androidx.compose.ui.graphics.asAndroidPath

/**
 * The mark the share cards wear: the new striped mark, two rounded slashes
 * over the music, kept from the latest icon.
 *
 * The geometry is in a 108-unit square, so it can be drawn at any size. The
 * launcher icon itself is the striped mark in [docs/icon.svg].
 */
internal object LegatoMark {
    /** The launcher's icon square. */
    const val VIEWPORT = 108f

    /** Where the mark sits in that square: its outer edges, round caps included. */
    const val LEFT = 27.845f
    const val RIGHT = 80.205f
    const val TOP = 27.945f
    const val BOTTOM = 80.055f

    /** The mark's stroke in the 108-unit square, with round ends. */
    const val STROKE = 13.63f

    /** The mark: two rounded slashes of a new design, in the square's units. */
    internal const val MARK_PATH: String = "M34.66,73.24L52.55,34.76M55.45,73.24L73.39,34.76"

    internal fun markAndroidPath(): android.graphics.Path =
        androidx.compose.ui.graphics.vector.PathParser().parsePathString(MARK_PATH)
            .toPath().asAndroidPath()
}

/** The mark, as an Android path, for drawing on a canvas. */
internal fun markAndroidPath(): android.graphics.Path =
    androidx.compose.ui.graphics.vector.PathParser().parsePathString(LegatoMark.MARK_PATH)
        .toPath().asAndroidPath()

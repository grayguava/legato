package com.grayguava.legato.ui.components

import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grayguava.sourcegato.api.browse.BrowseType
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.library.LibraryStore
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.source.isYouTubeId
import kotlin.math.roundToInt

/**
 * An album or playlist to open a long-press menu for.
 */
public data class MenuList(
    public val browseId: String,
    public val title: String,
    public val subtitle: String?,
    public val thumbnailUrl: String?,
    public val type: BrowseType
)

/**
 * Anchors a menu to an item's on-screen rectangle.
 * Used by [SongListItem] and [ItemCard] rows to place the menu.
 */
public class MenuAnchor {
    public var rect: Rect? = null
}

/**
 * An item's own drawing, recorded so its menu can lift a copy out over the dim.
 * [shape] is the shape the item is clipped to, so the copy ends where the item does.
 */
public class MenuLift(public val layer: GraphicsLayer, public val shape: Shape)

/**
 * The layer [Modifier.menuAnchor] records an item into. Held only while its menu
 * is open: the other rows in a list record nothing and keep no layer.
 */
@Composable
public fun rememberMenuLift(open: Boolean, shape: Shape): MenuLift? {
    // Only while the menu is up: a list's other rows never allocate a layer.
    if (!open) return null
    val layer = rememberGraphicsLayer()
    return remember(layer, shape) { MenuLift(layer, shape) }
}

/** Reports this element's place on the screen to [anchor], recording it for [lift]. */
public fun Modifier.menuAnchor(anchor: MenuAnchor, view: View, lift: MenuLift? = null): Modifier {
    val placed = onGloballyPositioned { c ->
        val at = IntArray(2)
        view.rootView.getLocationOnScreen(at)
        anchor.rect = c.boundsInWindow().translate(at[0].toFloat(), at[1].toFloat())
    }
    if (lift == null) return placed
    // The item's own clip sits inside this, so the copy has the item's corners
    // already and the menu only has to draw it.
    return placed.drawWithContent {
        lift.layer.record { this@drawWithContent.drawContent() }
        drawContent()
    }
}

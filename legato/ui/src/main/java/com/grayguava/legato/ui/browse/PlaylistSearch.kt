package com.grayguava.legato.ui.browse

import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/** Shared by account, imported and local playlists. Closing also clears filtering. */
@Stable
internal class PlaylistSearch {
    var open by mutableStateOf(false)
    var query by mutableStateOf("")
    var bounds by mutableStateOf(Rect.Zero)
    fun close() { open = false; query = ""; bounds = Rect.Zero }
}

internal fun Modifier.dismissPlaylistSearch(search: PlaylistSearch): Modifier = composed {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { origin = it.positionInRoot() }
        .pointerInput(search, search.open) {
            if (search.open) awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val outside = !search.bounds.contains(down.position + origin)
                var dragged = false
                var released = false
                var longPress = false
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val pointer = event.changes.firstOrNull { it.id == down.id }
                    if (event.changes.size > 1 || pointer == null ||
                        (pointer.position - down.position).getDistance() > viewConfiguration.touchSlop) dragged = true
                    released = pointer != null && !pointer.pressed
                    if (pointer != null && pointer.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) longPress = true
                } while (event.changes.any { it.pressed })
                // Observe the whole gesture without consuming it. A scroll must not close search,
                // and a real outside tap must still reach the row/button underneath it.
                if (outside && released && !dragged && !longPress) {
                    search.close()
                    focus.clearFocus()
                    keyboard?.hide()
                }
            }
        }
}

/** The search field, drawn where the page puts it: under a playlist's controls. */
@Composable
internal fun PlaylistSearchField(search: PlaylistSearch, modifier: Modifier = Modifier) {
    if (!search.open) return
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    // Opening from a page's controls can leave the field under the fold; pull it up once.
    LaunchedEffect(Unit) { runCatching { bring.bringIntoView() } }
    androidx.activity.compose.BackHandler { search.close(); focus.clearFocus(); keyboard?.hide() }
    ListSearchField(search.query, { search.query = it }, {
        search.close(); focus.clearFocus(); keyboard?.hide()
    }, modifier.bringIntoViewRequester(bring).onGloballyPositioned { search.bounds = it.boundsInRoot() }, autoFocus = true)
}

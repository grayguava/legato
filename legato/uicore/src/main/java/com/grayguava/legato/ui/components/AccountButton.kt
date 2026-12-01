package com.grayguava.legato.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.grayguava.legato.library.account.AccountStore
import com.grayguava.legato.ui.icons.SfIcons

/** The account circle, the photo in it, the cog in its place, and the ring a pill gives it. */
public val AccountButtonSize: Dp = 53.2.dp
public val AccountButtonPhoto: Dp = 41.8.dp
public val AccountButtonGlyph: Dp = 24.7.dp
public val AccountButtonInset: Dp = 5.7.dp

/**
 * The button at the top of a tab's page that opens Settings: the account's
 * photo when signed in, a cog otherwise, with the dot for an update waiting.
 */
@Composable
public fun AccountButton(
    onClick: () -> Unit,
    /** Inside a glass pill of its own (with other buttons beside it): no glass of its own. */
    plain: Boolean = false,
    /** A newer release is out: a dot on the button's top corner. */
    badge: Boolean = false,
) {
    val account by AccountStore.display.collectAsState()
    if (plain) {
        Box(Modifier.size(AccountButtonPhoto)) {
            Box(
                Modifier.matchParentSize().clip(CircleShape).clickable(onClickLabel = "Settings", role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                val photo = account?.thumbnailUrl
                if (photo != null) Artwork(photo, Modifier.size(AccountButtonPhoto), CircleShape)
                else Icon(SfIcons.Settings, "Settings", Modifier.size(AccountButtonGlyph))
            }
            if (badge) UpdateDot(Modifier.align(Alignment.TopEnd))
        }
        return
    }
    Box(Modifier.size(AccountButtonSize)) {
        GlassIconButton(SfIcons.Settings, "Settings", onClick, size = AccountButtonSize) {
            val photo = account?.thumbnailUrl
            if (photo != null) Artwork(photo, Modifier.size(AccountButtonPhoto), CircleShape)
            else Icon(SfIcons.Settings, "Settings", Modifier.size(AccountButtonGlyph))
        }
        if (badge) UpdateDot(Modifier.align(Alignment.TopEnd))
    }
}

/** The small dot that says an update is waiting, ringed in the page's own colour so it reads on glass. */
@Composable
private fun UpdateDot(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(10.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape),
    )
}

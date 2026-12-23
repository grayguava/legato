package com.grayguava.legato.ui.components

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

/** The account circle, the photo in it, the person in its place, and the ring a pill gives it. */
public val AccountButtonSize: Dp = 42.56.dp
public val AccountButtonPhoto: Dp = 33.44.dp
public val AccountButtonGlyph: Dp = 19.76.dp
public val AccountButtonInset: Dp = 4.56.dp

/**
 * The button at the top of a tab's page that opens Settings: the account's
 * photo when signed in, the person.circle glyph otherwise.
 */
@Composable
public fun AccountButton(
    onClick: () -> Unit,
    /** Inside a glass pill of its own (with other buttons beside it): no glass of its own. */
    plain: Boolean = false,
) {
    val account by AccountStore.display.collectAsState()
    if (plain) {
        val photo = account?.thumbnailUrl
        Box(Modifier.size(if (photo != null) AccountButtonPhoto else AccountButtonSize * 0.847f)) {
            Box(
                Modifier.matchParentSize().clip(CircleShape).clickable(onClickLabel = "Settings", role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                if (photo != null) Artwork(photo, Modifier.size(AccountButtonPhoto), CircleShape)
                else Icon(SfIcons.AccountCircle, "Settings", Modifier.size(AccountButtonSize * 0.847f), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }
    Box(Modifier.size(AccountButtonSize)) {
        GlassIconButton(SfIcons.AccountCircle, "Settings", onClick, size = AccountButtonSize) {
            val photo = account?.thumbnailUrl
            if (photo != null) Artwork(photo, Modifier.size(AccountButtonPhoto), CircleShape)
            else Icon(SfIcons.AccountCircle, "Settings", Modifier.size(AccountButtonSize * 0.847f), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

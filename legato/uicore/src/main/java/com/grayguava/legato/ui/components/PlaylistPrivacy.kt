package com.grayguava.legato.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.grayguava.sourcegato.api.browse.PlaylistPrivacy

/** The picker's label for this privacy. */
public val PlaylistPrivacy.uiLabel: String
    get() = when (this) {
        PlaylistPrivacy.PRIVATE -> "Private"
        PlaylistPrivacy.UNLISTED -> "Unlisted"
        PlaylistPrivacy.PUBLIC -> "Public"
    }

/** What each privacy means, in a few words. */
public val PlaylistPrivacy.meaning: String
    get() = when (this) {
        PlaylistPrivacy.PRIVATE -> "Only you can see it"
        PlaylistPrivacy.UNLISTED -> "Anyone with the link can open it"
        PlaylistPrivacy.PUBLIC -> "Anyone can find and open it"
    }

public val PlaylistPrivacy.icon: ImageVector
    get() = when (this) {
        PlaylistPrivacy.PRIVATE -> Icons.Rounded.Lock
        PlaylistPrivacy.UNLISTED -> Icons.Rounded.Link
        PlaylistPrivacy.PUBLIC -> Icons.Rounded.Public
    }

/**
 * For a new playlist while signed in: whether to save it to YouTube Music as
 * well, and who can see it there.
 */
@Composable
public fun AccountCopyOptions(
    save: Boolean,
    onSave: (Boolean) -> Unit,
    privacy: PlaylistPrivacy,
    onPrivacy: (PlaylistPrivacy) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onSave(!save) }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Also save to YouTube Music", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            AppSwitch(save, onSave)
        }
        if (save) {
            PillSegmented(PlaylistPrivacy.entries, privacy, { it.uiLabel }, onPrivacy, Modifier.padding(top = 8.dp))
            PrivacyMeaning(privacy)
        }
    }
}

/** What [privacy] means, centred and muted under the switch that picks it. */
@Composable
public fun PrivacyMeaning(privacy: PlaylistPrivacy, modifier: Modifier = Modifier) {
    Text(
        privacy.meaning,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = modifier.fillMaxWidth().padding(top = 8.dp),
    )
}

/** Picks who can see a playlist on YouTube Music: the same switch a new playlist starts with, in an alert. */
@Composable
public fun PrivacyDialog(current: PlaylistPrivacy?, onSelect: (PlaylistPrivacy) -> Unit, onDismiss: () -> Unit) {
    var choice by remember(current) { mutableStateOf(current ?: PlaylistPrivacy.PRIVATE) }
    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text("Who can see it") },
        text = {
            Column {
                PillSegmented(PlaylistPrivacy.entries, choice, { it.uiLabel }, { choice = it })
                PrivacyMeaning(choice)
            }
        },
        confirmButton = { SheetButton("Save", onClick = { onSelect(choice); onDismiss() }) },
        dismissButton = { SheetButton("Cancel", onClick = onDismiss, closes = true) },
    )
}

/** A playlist's privacy as a pill in its tools row; tapping it changes it. */
@Composable
public fun PrivacyButton(privacy: PlaylistPrivacy?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable {  onClick() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon((privacy ?: PlaylistPrivacy.PRIVATE).icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(privacy?.uiLabel ?: "Privacy", style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Before sharing a private playlist: its link only opens for its owner. Offers
 * to make it public and share it, or to share the link as it is.
 */
@Composable
public fun PrivateShareDialog(onMakePublic: () -> Unit, onShareAnyway: () -> Unit, onDismiss: () -> Unit) {
    FloatingDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, null) },
        title = { Text("This playlist is private") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Its link only opens for you. Make it public and share it, and anyone you send it to can open it and save it.")
                TextButton(onClick = onShareAnyway, modifier = Modifier.padding(top = 4.dp)) { Text("Share the link anyway") }
            }
        },
        confirmButton = { SheetButton("Make public", onClick = onMakePublic) },
        dismissButton = { SheetButton("Cancel", onClick = onDismiss, closes = true) },
    )
}

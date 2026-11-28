package com.grayguava.legato.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.grayguava.legato.library.account.AccountStore
import com.grayguava.legato.ui.components.AppSwitch
import com.grayguava.legato.ui.components.Artwork
import com.grayguava.legato.ui.components.FloatingDialog
import com.grayguava.legato.ui.components.SettingRow
import com.grayguava.legato.ui.components.SheetButton
import com.grayguava.legato.ui.components.SheetTone
import com.grayguava.legato.ui.icons.SfIcons

/**
 * The local "Your Legato account" as its own block: a photo and a name with
 * no session behind them, a switch back to the Google details, and a way to
 * clear it all. Sits at the top of the accounts page, above Google's rows.
 */
@Composable
internal fun LocalAccountSection(
    onPickPhoto: () -> Unit,
    /** Whether the name is typed in place; the page holds it so a tap anywhere can end it. */
    editing: MutableState<Boolean>,
    /** Where the block sits on screen, so a tap in it isn't taken for a tap away. */
    bounds: MutableState<Rect?>,
) {
    val local by AccountStore.local.collectAsState()
    val google by AccountStore.account.collectAsState()
    val signedIn by AccountStore.signedIn.collectAsState()
    val naming = editing.value
    var resetting by remember { mutableStateOf(false) }
    val photo = local?.photo ?: google?.thumbnailUrl

    Column(
        Modifier.fillMaxWidth()
            .onGloballyPositioned { bounds.value = it.boundsInWindow() }
            .then(
                // With the field open, a tap in the block that isn't the field
                // closes it; the switches and buttons keep their own taps.
                if (naming) Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { editing.value = false } else Modifier,
            ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(photo, Modifier.size(84.dp), CircleShape, placeholder = SfIcons.Person)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onPickPhoto, modifier = Modifier.size(43.dp)) {
                    Icon(SfIcons.Pencil, "Change photo", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(
                    onClick = { AccountStore.clearLocalPhoto() },
                    enabled = local?.photo != null,
                    modifier = Modifier.size(43.dp),
                ) {
                    Icon(SfIcons.Trash, "Remove photo", tint = Color(0xFFFF0033))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (naming) {
                BasicTextField(
                    value = local?.name.orEmpty(),
                    onValueChange = { new -> AccountStore.updateLocal { it.copy(name = new) } },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(7.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    decorationBox = { inner ->
                        Box {
                            if (local?.name.isNullOrBlank()) {
                                Text(
                                    "Your name",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                )
            } else {
                Text(
                    local?.name?.takeIf { it.isNotBlank() } ?: "Your Legato account",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            IconButton(onClick = { editing.value = !naming }, modifier = Modifier.size(43.dp)) {
                Icon(
                    if (naming) SfIcons.Check else SfIcons.Pencil,
                    if (naming) "Save name" else "Edit name",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(
            Modifier.padding(top = 10.dp),
            thickness = 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        SettingRow(
            "Don't show account name",
            summary = "Keeps the photo on the home screen and leaves the name off it",
            onClick = { AccountStore.updateLocal { it.copy(hideName = !it.hideName) } },
            trailing = {
                AppSwitch(
                    local?.hideName == true,
                    { on -> AccountStore.updateLocal { it.copy(hideName = on) } },
                )
            },
        )
        SettingRow(
            "Use Google Account details instead",
            summary = if (signedIn) "Show the photo and name from the signed-in account on the home screen instead of the local one" else "Sign in to YouTube Music first",
            enabled = signedIn,
            onClick = { AccountStore.updateLocal { it.copy(useGoogleDetails = !it.useGoogleDetails) } },
            trailing = {
                AppSwitch(
                    local?.useGoogleDetails == true,
                    { on -> AccountStore.updateLocal { it.copy(useGoogleDetails = on) } },
                    enabled = signedIn,
                )
            },
        )
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = { resetting = true }, enabled = local != null) {
                Text(
                    "Reset local account",
                    color = if (local != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                )
            }
        }
    }

    if (resetting) {
        FloatingDialog(
            onDismissRequest = { resetting = false },
            title = { Text("Reset local account?") },
            text = { Text("Your name and photo are removed, and the app shows the Google details again. Your Google accounts stay signed in.") },
            confirmButton = {
                SheetButton("Reset", tone = SheetTone.Danger, onClick = {
                    AccountStore.clearLocal()
                    resetting = false
                })
            },
            dismissButton = { SheetButton("Cancel", onClick = { resetting = false }, closes = true) },
        )
    }
}

package com.grayguava.legato.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
internal fun LocalAccountSection(onPickPhoto: () -> Unit) {
    val local by AccountStore.local.collectAsState()
    val google by AccountStore.account.collectAsState()
    val signedIn by AccountStore.signedIn.collectAsState()
    var naming by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    val photo = local?.photo ?: google?.thumbnailUrl

    Column(Modifier.fillMaxWidth()) {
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
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (naming) {
                OutlinedTextField(
                    value = local?.name.orEmpty(),
                    onValueChange = { new -> AccountStore.updateLocal { it.copy(name = new) } },
                    singleLine = true,
                    placeholder = { Text("Your name") },
                    modifier = Modifier.weight(1f),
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
            IconButton(onClick = { naming = !naming }, modifier = Modifier.size(43.dp)) {
                Icon(SfIcons.Pencil, if (naming) "Done" else "Edit name", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
        HorizontalDivider(
            Modifier.padding(top = 10.dp),
            thickness = 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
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
        SettingRow(
            "Don't show account name",
            summary = "Keeps the photo on the home screen and leaves the name off it",
            enabled = !(signedIn && local?.useGoogleDetails == true),
            onClick = { AccountStore.updateLocal { it.copy(hideName = !it.hideName) } },
            trailing = {
                AppSwitch(
                    local?.hideName == true,
                    { on -> AccountStore.updateLocal { it.copy(hideName = on) } },
                    enabled = !(signedIn && local?.useGoogleDetails == true),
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

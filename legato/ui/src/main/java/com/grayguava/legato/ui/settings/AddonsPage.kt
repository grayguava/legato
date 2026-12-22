package com.grayguava.legato.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.grayguava.legato.addonservice.AddonService
import com.grayguava.legato.settings.AddonEntry
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.components.AppSwitch
import com.grayguava.legato.ui.components.GroupCard
import com.grayguava.legato.ui.components.GroupLabel
import com.grayguava.legato.ui.components.PillSegmented
import com.grayguava.legato.ui.components.RowDivider
import com.grayguava.legato.ui.icons.SfIcons
import com.grayguava.sourcegato.addons.AddonProbeResult
import com.grayguava.sourcegato.api.addons.AddonManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The user's own audio addons: paste a server URL, it is probed before it is
 * kept, and each saved addon can be switched off, removed, or pinned to a
 * quality option it declares. Playback and downloads ask [AddonService];
 * this page only manages the list.
 */
@Composable
internal fun AddonsPage() {
    val addons by AppSettings.addons.collectAsState()
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var probing by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var manifests by remember { mutableStateOf<Map<String, AddonManifest>>(emptyMap()) }

    fun updateEntry(base: String, transform: (AddonEntry) -> AddonEntry) {
        AppSettings.updateAddons { s ->
            s.copy(sources = s.sources.map { if (AddonService.normalizeUrl(it.baseUrl) == base) transform(it) else it })
        }
    }

    LaunchedEffect(addons.sources) {
        val found = withContext(Dispatchers.IO) {
            coroutineScope {
                addons.sources.filter { it.enabled }.map { entry ->
                    async {
                        val result = AddonService.probe(entry.baseUrl, entry.pickedQuality)
                        val key = AddonService.normalizeUrl(entry.baseUrl)
                        (result as? AddonProbeResult.Healthy)?.manifest?.let { key to it }
                    }
                }.awaitAll().filterNotNull().toMap()
            }
        }
        manifests = found
    }

    Column(Modifier.fillMaxWidth()) {
        GroupCard(Modifier.padding(top = 24.dp)) {
            TextField(
                value = url,
                onValueChange = { url = it },
                singleLine = true,
                placeholder = { Text("Addon URL") },
                leadingIcon = { Icon(SfIcons.Server, null) },
                trailingIcon = {
                    if (url.isNotEmpty()) {
                        IconButton(onClick = { url = "" }) { Icon(SfIcons.Close, "Clear") }
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(56.dp),
            )
            Row(Modifier.fillMaxWidth().padding(end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = {
                        val base = AddonService.normalizeUrl(url)
                        if (addons.sources.any { AddonService.normalizeUrl(it.baseUrl) == base }) {
                            problem = "That addon is already added."
                            return@TextButton
                        }
                        probing = true
                        problem = null
                        scope.launch {
                            when (val result = AddonService.probe(base)) {
                                is AddonProbeResult.Healthy -> {
                                    AppSettings.updateAddons { s ->
                                        s.copy(sources = s.sources + AddonEntry(baseUrl = base, name = result.manifest.name))
                                    }
                                    manifests = manifests + (base to result.manifest)
                                    url = ""
                                }
                                is AddonProbeResult.Rejected -> problem = result.reason
                                is AddonProbeResult.Unavailable -> problem = result.reason
                            }
                            probing = false
                        }
                    },
                    enabled = url.isNotBlank() && !probing,
                ) {
                    Text(if (probing) "Checking…" else "Add addon")
                }
            }
            if (problem != null) {
                Text(
                    problem.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                )
            }
        }

        if (addons.sources.isEmpty()) {
            Text(
                "No add-ons yet. Paste an addon server URL above: when a song matches what an addon holds, playback and downloads can use its stream instead of YouTube's.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        } else {
            GroupLabel("Your add-ons")
            GroupCard {
                addons.sources.forEachIndexed { i, entry ->
                    if (i > 0) RowDivider()
                    val key = AddonService.normalizeUrl(entry.baseUrl)
                    val manifest = manifests[key]
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    entry.name ?: manifest?.name ?: entry.baseUrl.substringAfter("://").substringBefore('/'),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    entry.baseUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            AppSwitch(entry.enabled, { on -> updateEntry(key) { it.copy(enabled = on) } })
                            IconButton(
                                onClick = {
                                    AppSettings.updateAddons { s -> s.copy(sources = s.sources.filterNot { AddonService.normalizeUrl(it.baseUrl) == key }) }
                                },
                            ) {
                                Icon(SfIcons.Trash, "Remove addon", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        manifest?.qualitySetting?.takeIf { it.options.isNotEmpty() }?.let { setting ->
                            PillSegmented(
                                setting.options.map { option -> option.value },
                                entry.pickedQuality ?: setting.defaultValue ?: setting.options.first().value,
                                { value -> setting.options.firstOrNull { it.value == value }?.label ?: value },
                                { picked -> updateEntry(key) { it.copy(pickedQuality = picked) } },
                                Modifier.padding(top = 10.dp),
                            )
                        }
                    }
                }
            }
            Text(
                "Formats addons declare are checked against the actual stream before one is used.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp),
            )
        }
    }
}

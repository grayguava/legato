package com.grayguava.legato.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.grayguava.legato.addonservice.AddonService
import com.grayguava.legato.settings.AddonEntry
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.components.AppSwitch
import com.grayguava.legato.ui.components.FloatingDialog
import com.grayguava.legato.ui.components.GroupCard
import com.grayguava.legato.ui.components.NavRow
import com.grayguava.legato.ui.components.GroupLabel
import com.grayguava.legato.ui.components.PillSegmented
import com.grayguava.legato.ui.components.RowDivider
import com.grayguava.legato.ui.components.SheetButton
import com.grayguava.legato.ui.components.SheetTone
import com.grayguava.legato.ui.icons.SfIcons
import com.grayguava.sourcegato.addons.AddonProbeResult
import com.grayguava.sourcegato.api.addons.AddonManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** An addon row's headline height, in dp; picker rows measure taller (see heights). */
private val ADDON_ROW = 68.dp

/**
 * The user's own audio addons: paste a server URL, it is probed before it is
 * kept, and the saved addons are tried top to bottom — drag a row by its
 * handle to reorder, tap it for details, a connection test and removal.
 * Playback and downloads ask [AddonService]; this page only manages the list.
 */
@Composable
internal fun AddonsPage() {
    val addons by AppSettings.addons.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<AddonEntry?>(null) }
    var manifests by remember { mutableStateOf<Map<String, AddonManifest>>(emptyMap()) }

    fun updateEntry(base: String, transform: (AddonEntry) -> AddonEntry) {
        AppSettings.updateAddons { s ->
            s.copy(sources = s.sources.map { if (AddonService.normalizeUrl(it.baseUrl) == base) transform(it) else it })
        }
    }

    // Manifests drive the per-row quality pickers; probed once per list shape.
    LaunchedEffect(addons.sources) {
        val found = withContext(Dispatchers.IO) {
            coroutineScope {
                addons.sources.map { entry ->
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
        if (addons.sources.isEmpty()) {
            Text(
                "No add-ons yet. Tap Add addon below and paste a server URL: when a song matches what an addon holds, playback and downloads can use its stream instead of YouTube's.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        } else {
            Text(
                "Tried in this order. Drag an addon by its handle to move it; tap one for details.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
            )
            GroupLabel("Your add-ons")
            val rowPx = with(LocalDensity.current) { ADDON_ROW.toPx() }
            var dragged by remember { mutableStateOf<Int?>(null) }
            var offset by remember { mutableFloatStateOf(0f) }
            var heights by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
            val latest by rememberUpdatedState(addons.sources)
            fun heightOf(index: Int): Float = heights[AddonService.normalizeUrl(latest[index].baseUrl)] ?: rowPx
            fun prefixHeight(index: Int): Float = (0 until index).sumOf { heightOf(it).toDouble() }.toFloat()
            GroupCard {
                addons.sources.forEachIndexed { i, entry ->
                    if (i > 0) RowDivider()
                    val key = AddonService.normalizeUrl(entry.baseUrl)
                    // Keyed by URL, so a row keeps its drag as it changes place.
                    key(key) {
                        val isDragged = dragged == i
                        val lift by animateFloatAsState(if (isDragged) 1.03f else 1f, label = "lift")
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragged) 1f else 0f)
                                .graphicsLayer {
                                    translationY = if (isDragged) offset else 0f
                                    scaleX = lift
                                    scaleY = lift
                                }
                                .onSizeChanged { heights = heights + (key to it.height.toFloat()) },
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(ADDON_ROW)
                                    .clickable { selected = entry }
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    SfIcons.DragHandle,
                                    "Drag to reorder",
                                    Modifier
                                        .size(23.dp)
                                        .pointerInput(entry.baseUrl) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    dragged = latest.indexOfFirst { AddonService.normalizeUrl(it.baseUrl) == key }
                                                    offset = 0f
                                                },
                                                onDragEnd = { dragged = null; offset = 0f },
                                                onDragCancel = { dragged = null; offset = 0f },
                                            ) { change, amount ->
                                                change.consume()
                                                val at = dragged ?: return@detectDragGestures
                                                offset += amount.y
                                                // Where the dragged row's centre now sits, walked over
                                                // the measured row heights to find its new index.
                                                val centre = prefixHeight(at) + offset + heightOf(at) / 2f
                                                var acc = 0f
                                                var target = at
                                                for (j in latest.indices) {
                                                    val h = heightOf(j)
                                                    if (centre >= acc && centre < acc + h) {
                                                        target = j
                                                        break
                                                    }
                                                    acc += h
                                                }
                                                if (target != at) {
                                                    val before = prefixHeight(at) + offset
                                                    val newList = latest.toMutableList().apply { add(target, removeAt(at)) }
                                                    AppSettings.updateAddons { s -> s.copy(sources = newList) }
                                                    offset = before - (0 until target).sumOf { j ->
                                                        (heights[AddonService.normalizeUrl(newList[j].baseUrl)] ?: rowPx).toDouble()
                                                    }.toFloat()
                                                    dragged = target
                                                }
                                            }
                                        },
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    entry.name ?: manifests[key]?.name ?: entry.baseUrl.substringAfter("://").substringBefore('/'),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(horizontal = 26.dp),
                                )
                                AppSwitch(entry.enabled, { v -> updateEntry(key) { it.copy(enabled = v) } })
                            }
                            manifests[key]?.qualitySetting?.takeIf { it.options.isNotEmpty() }?.let { setting ->
                                PillSegmented(
                                    setting.options.map { option -> option.value },
                                    entry.pickedQuality ?: setting.defaultValue ?: setting.options.first().value,
                                    { value -> setting.options.firstOrNull { it.value == value }?.label ?: value },
                                    { picked -> updateEntry(key) { it.copy(pickedQuality = picked) } },
                                    Modifier.padding(start = 69.dp, end = 20.dp, bottom = 12.dp),
                                )
                            }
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
        GroupCard(Modifier.padding(top = 24.dp)) {
            NavRow(
                "Add addon",
                { adding = true },
                summary = "Paste an addon server URL to connect it",
                icon = SfIcons.Plus,
            )
        }
    }

    if (adding) {
        AddAddonDialog(
            onDismiss = { adding = false },
            alreadyAdded = { base -> addons.sources.any { AddonService.normalizeUrl(it.baseUrl) == base } },
            onSave = { base, manifest ->
                AppSettings.updateAddons { s ->
                    s.copy(sources = s.sources + AddonEntry(baseUrl = base, name = manifest.name))
                }
                manifests = manifests + (base to manifest)
            },
        )
    }

    selected?.let { entry ->
        AddonDetailsDialog(
            entry = entry,
            onDismiss = { selected = null },
            onRemove = {
                AppSettings.updateAddons { s ->
                    s.copy(sources = s.sources.filterNot { AddonService.normalizeUrl(it.baseUrl) == AddonService.normalizeUrl(entry.baseUrl) })
                }
                selected = null
            },
        )
    }
}

/**
 * Paste an addon URL and save it: the addon is probed first and only kept
 * when it answers healthy, so a dead URL never lands on the list.
 */
@Composable
private fun AddAddonDialog(
    onDismiss: () -> Unit,
    alreadyAdded: (String) -> Boolean,
    onSave: (String, AddonManifest) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var probing by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add addon") },
        text = {
            Column {
                com.grayguava.legato.ui.components.AppTextField(
                    url,
                    { url = it; problem = null },
                    placeholder = "Addon URL",
                    autoFocus = true,
                )
                if (problem != null) {
                    Text(
                        problem.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                }
            }
        },
        confirmButton = {
            SheetButton(
                "Save",
                onClick = {
                    val base = AddonService.normalizeUrl(url)
                    if (alreadyAdded(base)) {
                        problem = "That addon is already added."
                        return@SheetButton
                    }
                    probing = true
                    problem = null
                    scope.launch {
                        when (val result = AddonService.probe(base)) {
                            is AddonProbeResult.Healthy -> {
                                onSave(base, result.manifest)
                                onDismiss()
                            }
                            is AddonProbeResult.Rejected -> problem = result.reason
                            is AddonProbeResult.Unavailable -> problem = result.reason
                        }
                        probing = false
                    }
                },
                enabled = url.isNotBlank() && !probing,
                loading = probing,
            )
        },
        dismissButton = { SheetButton("Cancel", onClick = onDismiss, closes = true) },
    )
}

/**
 * One addon in full, laid out like the song-info sheet: centred label/value
 * rows (URL trimmed, then Version and Status when known). Test re-probes and
 * updates Status; Remove addon is the danger confirm.
 */
@Composable
internal fun AddonDetailsDialog(
    entry: AddonEntry,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var manifest by remember(entry.baseUrl) { mutableStateOf<AddonManifest?>(null) }
    var status by remember(entry.baseUrl) { mutableStateOf("Not tested") }
    var statusOk by remember(entry.baseUrl) { mutableStateOf<Boolean?>(null) }
    var testing by remember { mutableStateOf(false) }

    fun applyProbe(result: AddonProbeResult) {
        when (result) {
            is AddonProbeResult.Healthy -> {
                manifest = result.manifest
                status = "Reachable"
                statusOk = true
            }
            is AddonProbeResult.Rejected -> {
                status = result.reason
                statusOk = false
            }
            is AddonProbeResult.Unavailable -> {
                status = result.reason
                statusOk = false
            }
        }
    }

    LaunchedEffect(entry.baseUrl) {
        val result = withContext(Dispatchers.IO) { AddonService.probe(entry.baseUrl, entry.pickedQuality) }
        applyProbe(result)
    }
    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.name ?: manifest?.name ?: entry.baseUrl.substringAfter("://").substringBefore('/')) },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Detail("URL", trimmedUrl(entry.baseUrl))
                manifest?.version?.let { Detail("Version", it) }
                Detail(
                    "Status",
                    status,
                    valueColor = when (statusOk) {
                        true -> MaterialTheme.colorScheme.onSurfaceVariant
                        false -> MaterialTheme.colorScheme.error
                        null -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        },
        stackedButton = {
            SheetButton(
                if (testing) "Testing…" else "Test connection",
                onClick = {
                    testing = true
                    scope.launch {
                        applyProbe(AddonService.probe(entry.baseUrl, entry.pickedQuality))
                        testing = false
                    }
                },
                enabled = !testing,
                tone = SheetTone.Neutral,
            )
        },
        confirmButton = {
            SheetButton("Remove addon", tone = SheetTone.Danger, onClick = onRemove)
        },
        dismissButton = { SheetButton("Cancel", onClick = onDismiss, closes = true) },
    )
}

@Composable
private fun Detail(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor, textAlign = TextAlign.Center)
    }
}

/** The host and the first path steps of [url], ellipsised past that: long token URLs stay one short line. */
private fun trimmedUrl(url: String): String {
    val host = url.substringAfter("://").substringBefore('/')
    if (host == url) return url.take(42) + if (url.length > 42) "…" else ""
    val path = url.substringAfter(host)
    val shownPath = if (path.length > 18) path.take(18) + "…" else path
    return host + shownPath
}

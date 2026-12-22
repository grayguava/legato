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
import com.grayguava.legato.ui.components.GroupLabel
import com.grayguava.legato.ui.components.PillSegmented
import com.grayguava.legato.ui.components.RowDivider
import com.grayguava.legato.ui.components.SheetButton
import com.grayguava.legato.ui.components.SheetTone
import com.grayguava.legato.ui.icons.SfIcons
import com.grayguava.sourcegato.addons.AddonProbeResult
import com.grayguava.sourcegato.api.addons.AddonManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** An addon row's height, in dp; the drag maths moves rows by exactly this much. */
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
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var probing by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<AddonEntry?>(null) }

    fun updateEntry(base: String, transform: (AddonEntry) -> AddonEntry) {
        AppSettings.updateAddons { s ->
            s.copy(sources = s.sources.map { if (AddonService.normalizeUrl(it.baseUrl) == base) transform(it) else it })
        }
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
            val latest by rememberUpdatedState(addons.sources)
            GroupCard {
                addons.sources.forEachIndexed { i, entry ->
                    if (i > 0) RowDivider()
                    val key = AddonService.normalizeUrl(entry.baseUrl)
                    // Keyed by URL, so a row keeps its drag as it changes place.
                    key(key) {
                        val isDragged = dragged == i
                        val lift by animateFloatAsState(if (isDragged) 1.03f else 1f, label = "lift")
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(ADDON_ROW)
                                .zIndex(if (isDragged) 1f else 0f)
                                .graphicsLayer {
                                    translationY = if (isDragged) offset else 0f
                                    scaleX = lift
                                    scaleY = lift
                                }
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
                                            val target = (at + (offset / rowPx).roundToInt()).coerceIn(0, latest.lastIndex)
                                            if (target != at) {
                                                AppSettings.updateAddons { s ->
                                                    s.copy(sources = latest.toMutableList().apply { add(target, removeAt(at)) })
                                                }
                                                offset -= (target - at) * rowPx
                                                dragged = target
                                            }
                                        }
                                    },
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 26.dp)) {
                                Text(
                                    entry.name ?: entry.baseUrl.substringAfter("://").substringBefore('/'),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    entry.baseUrl,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            AppSwitch(entry.enabled, { v -> updateEntry(key) { it.copy(enabled = v) } })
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
            onQuality = { picked -> updateEntry(AddonService.normalizeUrl(entry.baseUrl)) { it.copy(pickedQuality = picked) } },
        )
    }
}

/**
 * One addon in full: its URL and manifest facts, its declared quality when
 * it has one, a connection test, and removal as the dialog's danger action.
 */
@Composable
private fun AddonDetailsDialog(
    entry: AddonEntry,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onQuality: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var manifest by remember(entry.baseUrl) { mutableStateOf<AddonManifest?>(null) }
    var test by remember(entry.baseUrl) { mutableStateOf<String?>(null) }
    var testOk by remember(entry.baseUrl) { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    LaunchedEffect(entry.baseUrl) {
        val result = withContext(Dispatchers.IO) { AddonService.probe(entry.baseUrl, entry.pickedQuality) }
        if (result is AddonProbeResult.Healthy) manifest = result.manifest
    }
    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.name ?: manifest?.name ?: entry.baseUrl.substringAfter("://").substringBefore('/')) },
        text = {
            Column {
                Text(
                    entry.baseUrl,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
                manifest?.version?.let { version ->
                    Text(
                        "Version $version",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    )
                }
                manifest?.qualitySetting?.takeIf { it.options.isNotEmpty() }?.let { setting ->
                    PillSegmented(
                        setting.options.map { option -> option.value },
                        entry.pickedQuality ?: setting.defaultValue ?: setting.options.first().value,
                        { value -> setting.options.firstOrNull { it.value == value }?.label ?: value },
                        onQuality,
                        Modifier.padding(top = 12.dp),
                    )
                }
                if (test != null) {
                    Text(
                        test.orEmpty(),
                        textAlign = TextAlign.Center,
                        color = if (testOk) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                }
                TextButton(
                    onClick = {
                        testing = true
                        scope.launch {
                            when (val result = AddonService.probe(entry.baseUrl, entry.pickedQuality)) {
                                is AddonProbeResult.Healthy -> {
                                    manifest = result.manifest
                                    test = "Reachable — ${result.manifest.name}"
                                    testOk = true
                                }
                                is AddonProbeResult.Rejected -> {
                                    test = result.reason
                                    testOk = false
                                }
                                is AddonProbeResult.Unavailable -> {
                                    test = result.reason
                                    testOk = false
                                }
                            }
                            testing = false
                        }
                    },
                    enabled = !testing,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Text(if (testing) "Testing…" else "Test connection")
                }
            }
        },
        confirmButton = {
            SheetButton("Remove addon", tone = SheetTone.Danger, onClick = onRemove)
        },
        dismissButton = { SheetButton("Cancel", onClick = onDismiss, closes = true) },
    )
}

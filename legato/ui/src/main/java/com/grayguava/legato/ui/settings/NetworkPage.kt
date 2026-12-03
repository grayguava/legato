package com.grayguava.legato.ui.settings

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grayguava.legato.base.Http
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.settings.CoverSettings
import com.grayguava.legato.settings.CoverSource
import com.grayguava.legato.settings.LyricsSettings
import com.grayguava.legato.settings.LyricsSource
import com.grayguava.legato.ui.components.SettingRow
import com.grayguava.legato.ui.icons.SfIcons
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request

/** One host the app talks to, and what it answered. */
internal data class NetworkProbe(
    val target: CheckTarget,
    val addresses: List<String> = emptyList(),
    val blocked: Boolean = false,
    val ms: Long? = null,
    val status: Int? = null,
    val error: String? = null,
) {
    /** A status means the name resolved, the connection opened and the answer came back. */
    val ok: Boolean get() = !blocked && error == null && status != null
}

/** A host to ask, under the name the app knows it by. */
internal data class CheckTarget(val label: String, val url: String) {
    val host: String get() = url.substringAfter("://").substringBefore('/')
}

/** One kind of thing the app needs, and the hosts that serve it. */
internal data class CheckGroup(val title: String, val targets: List<CheckTarget>)

/** What the check asks, grouped the way the app uses it, with switched-off sources left out. */
internal fun checkGroups(lyrics: LyricsSettings, covers: CoverSettings): List<CheckGroup> = listOf(
    CheckGroup(
        "Audio sources",
        listOf(
            CheckTarget("YouTube Music API", "https://music.youtube.com"),
            CheckTarget("Audio streams", "https://redirector.googlevideo.com"),
            CheckTarget("Thumbnails", "https://i.ytimg.com"),
            CheckTarget("Artist images", "https://yt3.ggpht.com"),
        ),
    ),
    CheckGroup(
        "Lyrics sources",
        lyrics.ordered.filter { it.enabled }
            .map { CheckTarget(it.source.label, lyricsUrl(it.source)) }
            .distinctBy { it.url },
    ),
    CheckGroup(
        "Cover art sources",
        covers.ordered.filter { it.enabled }
            .map { CheckTarget(it.source.label, coverUrl(it.source)) }
            .distinctBy { it.url },
    ),
    CheckGroup(
        "Updates",
        listOf(
            CheckTarget("Release feed", "https://api.github.com"),
            CheckTarget("Release downloads", "https://github.com"),
            CheckTarget("Release assets", "https://release-assets.githubusercontent.com"),
        ),
    ),
    CheckGroup(
        "Miscellaneous",
        listOf(
            CheckTarget("Google accounts", "https://accounts.google.com"),
            CheckTarget("Google sign-in", "https://gds.google.com"),
            CheckTarget("SponsorBlock", "https://sponsor.ajay.app"),
            CheckTarget("Lyrics translation", "https://translate.googleapis.com"),
        ),
    ),
).filter { it.targets.isNotEmpty() }

private fun lyricsUrl(source: LyricsSource): String = when (source) {
    LyricsSource.LRC_RED -> "https://lrc.red"
    LyricsSource.PAXSENIX -> "https://lyrics.paxsenix.org"
    LyricsSource.LRCLIB -> "https://lrclib.net"
    LyricsSource.LYRICSPLUS -> "https://lyricsplus.binimum.org"
    LyricsSource.BETTERLYRICS -> "https://lyrics-api.boidu.dev"
    LyricsSource.SIMPMUSIC -> "https://api-lyrics.simpmusic.org"
    // KuGou's lyrics service only answers over plain HTTP.
    LyricsSource.KUGOU -> "http://lyrics.kugou.com"
    LyricsSource.NETEASE -> "https://music.163.com"
    LyricsSource.UNISON -> "https://unison.betterlyrics.org"
    LyricsSource.YOUTUBE_CAPTIONS -> "https://music.youtube.com"
    LyricsSource.YOUTUBE_MUSIC -> "https://music.youtube.com"
}

private fun coverUrl(source: CoverSource): String = when (source) {
    CoverSource.APPLE -> "https://itunes.apple.com"
    CoverSource.YOUTUBE_MUSIC -> "https://i.ytimg.com"
    CoverSource.DEEZER -> "https://api.deezer.com"
    CoverSource.COVER_ART_ARCHIVE -> "https://musicbrainz.org"
}

/** Resolve and ask, off the UI thread; names go through the app's own DNS, so the answer is the one music will get. */
private suspend fun probe(target: CheckTarget): NetworkProbe = withTimeoutOrNull(10_000) {
    withContext(Dispatchers.IO) {
        val started = SystemClock.elapsedRealtime()
        val addrs = runCatching { Http.client.dns.lookup(target.host) }.getOrNull().orEmpty()
        val blocked = addrs.any { it.isLoopbackAddress || it.isAnyLocalAddress }
        when {
            addrs.isEmpty() -> NetworkProbe(target, error = "No address")
            blocked -> NetworkProbe(target, addrs.map { it.hostAddress.orEmpty() }, blocked = true, error = "Unreachable here")
            else -> {
                val status = runCatching {
                    Http.client.newBuilder()
                        .callTimeout(6, TimeUnit.SECONDS)
                        .build()
                        .newCall(Request.Builder().url(target.url).head().build())
                        .execute().use { it.code }
                }.getOrNull()
                NetworkProbe(
                    target,
                    addrs.map { it.hostAddress.orEmpty() },
                    ms = SystemClock.elapsedRealtime() - started,
                    status = status,
                    error = if (status == null) "No answer" else null,
                )
            }
        }
    }
} ?: NetworkProbe(target, error = "Timed out")

/** The status code on its own, blank when the request never got one. */
internal fun NetworkProbe.statusText(): String = status?.toString().orEmpty()

/** What the row says after the status: the time it took, or why there was no answer. */
internal fun NetworkProbe.detail(): String = when {
    blocked -> "blocked at ${addresses.firstOrNull() ?: "no address"}"
    status != null -> "${ms ?: "?"} ms"
    else -> error ?: "No answer"
}

/** The whole result on one line, for places without columns. */
internal fun NetworkProbe.summary(): String =
    listOfNotNull(status?.toString(), detail()).joinToString(" · ")

private data class ConnectionInfo(val transport: String, val metered: Boolean, val vpn: Boolean, val privateDns: String, val privateDnsActive: Boolean)

private fun connectionInfo(context: Context): ConnectionInfo {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val network = cm?.activeNetwork
    val caps = network?.let { cm.getNetworkCapabilities(it) }
    val transport = when {
        caps == null -> "No connection"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
        else -> "Connected"
    }
    val vpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    val metered = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true
    val pdns = if (Build.VERSION.SDK_INT >= 28) network?.let { cm.getLinkProperties(it) } else null
    val privateDnsActive = pdns?.isPrivateDnsActive ?: false
    val privateDns = pdns?.privateDnsServerName ?: "off"
    return ConnectionInfo(transport, metered, vpn, privateDns, privateDnsActive)
}

/** The app's own network: connection state, private DNS, what the resolver gave us for the hosts it talks to. */
@Composable
internal fun ConnectionRow() {
    val context = LocalContext.current
    val info = remember(context) { connectionInfo(context) }
    val transport = info.transport
    val summary = buildList {
        add(transport)
        if (info.metered) add("metered")
        if (info.vpn) add("VPN on")
    }.filterNotNull().distinct().joinToString(" · ")
    SettingRow(
        title = "Connection",
        summary = summary.ifBlank { null },
        icon = SfIcons.ConnectedApp,
        below = {
            Text(
                if (info.privateDnsActive) "Private DNS: ${info.privateDns} · names go to it" else "Private DNS: off · names go to the network's own resolver",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

@Composable
internal fun NetworkCheckRow() {
    val lyrics by AppSettings.lyrics.collectAsState()
    val covers by AppSettings.covers.collectAsState()
    var running by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<NetworkProbe>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val groups = remember(lyrics, covers) { checkGroups(lyrics, covers) }
    val total = groups.sumOf { it.targets.size }
    SettingRow(
        title = "Service check",
        summary = "Reach the services music needs, by category",
        icon = SfIcons.ServiceCheck,
        belowStart = 0.dp,
        below = {
            Column(Modifier) {
                TextButton(onClick = {
                    if (!running) {
                        running = true
                        results = emptyList()
                        scope.launch {
                            results = coroutineScope {
                                groups.flatMap { group -> group.targets.map { target -> async { probe(target) } } }.awaitAll()
                            }
                            running = false
                        }
                    }
                }, enabled = !running) {
                    Text(if (running) "Checking $total hosts" else "Run check")
                }
                if (results.isNotEmpty()) {
                    ServiceCheckTable(groups, results, Modifier.padding(top = 4.dp))
                }
            }
        },
    )
}

/** The check's answers as one table: the same columns in every group, one line per host. */
@Composable
internal fun ServiceCheckTable(groups: List<CheckGroup>, results: List<NetworkProbe>, modifier: Modifier = Modifier) {
    val reachable = results.count { it.ok }
    // A step down from body text, so four columns fit a phone without clipping the usual values.
    val cell = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, letterSpacing = 0.sp)
    Column(modifier) {
        Text(
            "$reachable of ${results.size} hosts reachable.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        groups.forEach { group ->
            val rows = results.filter { it.target in group.targets }
            if (rows.isEmpty()) return@forEach
            Column(Modifier.padding(top = 16.dp)) {
                Text(
                    group.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                // Same widths in every group, so the columns line up down the page.
                rows.forEach { r ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(
                            r.target.label,
                            style = cell,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.27f),
                        )
                        Text(
                            r.target.host,
                            style = cell,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.33f).padding(start = 6.dp),
                        )
                        Text(
                            r.statusText(),
                            style = cell,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.weight(0.08f).padding(start = 6.dp),
                        )
                        Text(
                            r.detail(),
                            style = cell,
                            color = if (r.ok) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.32f).padding(start = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

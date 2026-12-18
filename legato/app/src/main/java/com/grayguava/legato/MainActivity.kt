package com.grayguava.legato

import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.grayguava.legato.library.account.AccountStore
import androidx.compose.animation.togetherWith
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.AppRoot
import com.grayguava.legato.ui.Links
import com.grayguava.legato.ui.player.PlayerViewModel
import com.grayguava.legato.ui.theme.LegatoTheme
import com.grayguava.legato.ui.theme.rememberArtworkSeed

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase)
    }

    override fun onStop() {
        super.onStop()
        // Off the screen, the app can be closed at any moment: a like or a playlist change made
        // just before was still waiting for its save, and was lost.
        Thread { com.grayguava.legato.data.Core.flush() }.start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.grayguava.legato.source.innertube.Youtube.innertube.regionOverride = runCatching {
            getSystemService(android.telephony.TelephonyManager::class.java)?.networkCountryIso?.takeIf { it.length == 2 }
        }.getOrNull() ?: android.content.res.Resources.getSystem().configuration.locales[0].country.takeIf { it.length == 2 }
        java.util.Locale.setDefault(resources.configuration.locales[0])
        enableEdgeToEdge()
        if (savedInstanceState == null) receive(intent)
        setContent {
            val vm: PlayerViewModel = viewModel()
            val ui by AppSettings.ui.collectAsState()
            LaunchedEffect(ui.highRefreshRate, ui.refreshRateHz) { preferRefreshRate(ui.highRefreshRate, ui.refreshRateHz) }
            val song by vm.currentSong.collectAsState()
            LegatoTheme(artworkSeed = rememberArtworkSeed(song?.thumbnailUrl)) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    androidx.compose.foundation.layout.Box(Modifier) {
                    AppRoot(vm)
                }
            }
        }
    }
    }

    override fun onStart() {
        super.onStart()
        // The process may have started in the background, offline (after an update, say).
        AccountStore.ensureProfile()
        // Playlist changes that couldn't reach YouTube Music last time try again.
        if (com.grayguava.legato.library.PlaylistSync.pending.value.isNotEmpty()) com.grayguava.legato.library.PlaylistSync.flush()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent?) {
        Links.receive(intent)
    }

    /**
     * With [on] (high performance mode), asks for a fast refresh rate at the
     * screen's current resolution, so scrolling and animation run at 90 or
     * 120 Hz on phones that otherwise hold apps at 60: the mode nearest [hz],
     * or the fastest one when [hz] is 0. Without it the system decides.
     */
    private fun preferRefreshRate(on: Boolean, hz: Int) {
        // The language-wrapped context can come without a display of its own: then the window's.
        @Suppress("DEPRECATION")
        val display = runCatching { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay }.getOrNull()
            ?: runCatching { window.decorView.display ?: windowManager.defaultDisplay }.getOrNull() ?: return
        val now = display.mode
        val modes = display.supportedModes
            .filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
        // Only 60, 90 and 120 Hz are offered; "fastest" (0, from before) is the fastest of those.
        val offered = modes.filter { it.refreshRate.roundToInt() in com.grayguava.legato.ui.settings.OFFERED_RATES }.ifEmpty { modes }
        val best = when {
            !on -> null
            hz <= 0 -> offered.maxByOrNull { it.refreshRate }
            else -> offered.minByOrNull { kotlin.math.abs(it.refreshRate - hz) }
        }
        val id = best?.modeId ?: 0
        if (window.attributes.preferredDisplayModeId != id) {
            window.attributes = window.attributes.apply { preferredDisplayModeId = id }
        }
    }
}

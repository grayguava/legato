package com.grayguava.legato.ui.account

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.grayguava.legato.ui.components.GlassBackButton

/**
 * A service's own sign-in page inside the app: the usual top row (back
 * button, centred title, Done once the session can be used) and the page
 * itself below it, edge to edge with nothing framed around it. [web]
 * draws the page in the modifier it's handed.
 */
@Composable
internal fun SignInPage(
    /** The line at the top: "Sign in", or "Add account". */
    title: String = "Sign in",
    onBack: () -> Unit,
    /** Shown at the top right once the session can be used; null hides it. */
    onDone: (() -> Unit)? = null,
    /** Set when the phone can't show the page at all, to say why. */
    unavailable: String? = null,
    web: @Composable (Modifier) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // A Surface, so text takes the theme's colour on the page's background.
    Surface(Modifier.fillMaxSize(), color = scheme.background, contentColor = scheme.onBackground) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars).union(WindowInsets.ime)),
        ) {
            Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
                GlassBackButton(onBack)
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.align(Alignment.Center),
                )
                if (onDone != null) {
                    TextButton(onClick = onDone, modifier = Modifier.align(Alignment.CenterEnd)) {
                        Text("Done")
                    }
                }
            }
            if (unavailable == null) {
                web(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp))
            } else {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        unavailable,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(32.dp),
                    )
                }
            }
        }
    }
}

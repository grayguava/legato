package com.grayguava.legato.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.grayguava.legato.ui.components.GlassBackButton
import com.grayguava.legato.ui.icons.SfIcons

/**
 * A service's own sign-in page inside the app, with Legato around it: who
 * it's for and what it's used for, a line on what's kept, and the page below
 * it, full width, between two thin black strips. [web] draws the page in the
 * modifier it's handed.
 */
@Composable
internal fun SignInPage(
    service: String,
    /** The line at the top: "Sign in", or "Add account". */
    title: String = "Sign in",
    /** What signing in brings, in a sentence. */
    gives: String,
    loading: Boolean,
    onBack: () -> Unit,
    /** Shown at the top right once the session can be used; null hides it. */
    onDone: (() -> Unit)? = null,
    /** Set when the phone can't show the page at all, to say why. */
    unavailable: String? = null,
    /** A short tip under the header, e.g. which sign-in methods work here. */
    hint: String? = null,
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
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp)) {
                Text(
                    service,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    gives,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.surfaceContainerHigh)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(SfIcons.Lock, null, tint = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 1.dp).size(18.dp))
                Text(
                    "You sign in on $service's own page. Only the sign-in is kept on this phone; your password never reaches Legato.",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (hint != null) {
                Text(
                    hint,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 10.dp),
                )
            }
            // Full width, no frame: the page itself is the card, with a strip at each edge.
            Column(Modifier.weight(1f).fillMaxWidth().padding(top = 14.dp)) {
                Box(Modifier.weight(1f).fillMaxWidth().background(Color.White)) {
                    if (unavailable == null) {
                        web(Modifier.fillMaxSize().padding(vertical = 3.dp))
                    } else {
                        Text(
                            unavailable,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            color = scheme.onSurface,
                            modifier = Modifier.fillMaxSize().background(scheme.surfaceContainer).padding(32.dp).align(Alignment.Center),
                        )
                    }
                    // On the page's own white, so both edges stay visible in either theme.
                    Strip(loading && unavailable == null, Modifier.align(Alignment.TopCenter))
                    Strip(modifier = Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }
}

/** A thin black edge on the page, with a white indeterminate bar over it while it loads. */
@Composable
private fun Strip(loading: Boolean = false, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(3.dp).background(Color.Black)) {
        val shown by androidx.compose.animation.core.animateFloatAsState(if (loading) 1f else 0f, label = "signInLoading")
        if (shown > 0f) {
            LinearProgressIndicator(
                Modifier.fillMaxSize().graphicsLayer { alpha = shown },
                color = Color.White,
                trackColor = Color.Transparent,
            )
        }
    }
}

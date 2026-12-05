package com.grayguava.legato.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.grayguava.legato.base.model.LIKED_MUSIC_ID
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class LikedArtTest {
    @Test
    fun keepsTheLikedCoverOnTheDevice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LibraryCache.init(context)
        val url = "https://example.com/liked.jpg"
        LibraryCache.save(
            Collection(LIKED_MUSIC_ID, "Liked Music", "Auto playlist", url, emptyList()),
            LibraryCache.owner(),
        )
        assertEquals(url, LibraryCache.likedArt.value)
    }
}

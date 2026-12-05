package com.grayguava.legato.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.grayguava.legato.base.model.LIKED_MUSIC_ID
import com.grayguava.legato.base.model.ShelfItem
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class LikedArtTest {
    private val url = "https://example.com/liked.jpg"

    @Test
    fun keepsTheLikedCoverFromItsPage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LibraryCache.init(context)
        LibraryCache.save(
            Collection(LIKED_MUSIC_ID, "Liked Music", "Auto playlist", url, emptyList()),
            LibraryCache.owner(),
        )
        assertEquals(url, LibraryCache.likedArt.value)
    }

    @Test
    fun keepsTheLikedCoverFromTheLibraryRow() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LibraryCache.init(context)
        LibraryCache.savePlaylists(
            listOf(ShelfItem("Liked Music", "Auto playlist", "https://example.com/row.jpg", null, LIKED_MUSIC_ID)),
            LibraryCache.owner(),
        )
        assertEquals("https://example.com/row.jpg", LibraryCache.likedArt.value)
    }
}

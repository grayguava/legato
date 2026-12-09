package com.grayguava.legato.ui.share

import org.junit.Assert.assertEquals
import org.junit.Test

class ListShareTest {
    @Test fun linksOpenWhereYouTubeMusicAndLegatoUnderstandThem() {
        assertEquals("https://music.youtube.com/playlist?list=PLabc123", ListShare.linkFor("VLPLabc123"))
        assertEquals("https://music.youtube.com/playlist?list=OLAK5uy_xyz", ListShare.linkFor("OLAK5uy_xyz"))
        assertEquals("https://music.youtube.com/browse/MPREb_abc", ListShare.linkFor("MPREb_abc"))
    }

    @Test fun aPlaylistLinkTakesTheIdWithoutItsBrowsePrefix() {
        assertEquals("https://music.youtube.com/playlist?list=PLabc123", ListShare.playlistLink("PLabc123"))
        assertEquals("https://music.youtube.com/playlist?list=PLabc123", ListShare.playlistLink("VLPLabc123"))
        assertEquals("https://music.youtube.com/playlist?list=PLabc123", ListShare.linkFor("PLabc123"))
    }
}

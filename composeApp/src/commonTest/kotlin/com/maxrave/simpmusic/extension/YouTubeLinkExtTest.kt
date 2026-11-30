package com.maxrave.simpmusic.extension

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class YouTubeLinkExtTest {
    @Test
    fun watchLinkMapsToWatchDeepLink() {
        assertEquals(
            "simpmusic://watch?v=dQw4w9WgXcQ",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ".toAppDeepLinkOrNull()?.toString(),
        )
    }

    @Test
    fun shortLinkMapsToWatchDeepLink() {
        assertEquals(
            "simpmusic://watch?v=dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ".toAppDeepLinkOrNull()?.toString(),
        )
    }

    @Test
    fun musicWatchLinkMapsToWatchDeepLink() {
        assertEquals(
            "simpmusic://watch?v=dQw4w9WgXcQ",
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ".toAppDeepLinkOrNull()?.toString(),
        )
    }

    @Test
    fun shortsLinkMapsToWatchDeepLink() {
        assertEquals(
            "simpmusic://watch?v=dQw4w9WgXcQ",
            "https://www.youtube.com/shorts/dQw4w9WgXcQ".toAppDeepLinkOrNull()?.toString(),
        )
        assertEquals(
            "simpmusic://watch?v=dQw4w9WgXcQ",
            "https://m.youtube.com/shorts/dQw4w9WgXcQ".toAppDeepLinkOrNull()?.toString(),
        )
    }

    @Test
    fun playlistLinkMapsToPlaylistDeepLink() {
        assertEquals(
            "simpmusic://playlist?list=PL123",
            "https://www.youtube.com/playlist?list=PL123".toAppDeepLinkOrNull()?.toString(),
        )
    }

    @Test
    fun handleLinkReturnsNull() {
        assertNull("https://www.youtube.com/@somechannel".toAppDeepLinkOrNull())
    }

    @Test
    fun foreignDomainReturnsNull() {
        assertNull("https://example.com/watch?v=dQw4w9WgXcQ".toAppDeepLinkOrNull())
        assertNull("not a link".toAppDeepLinkOrNull())
    }
}

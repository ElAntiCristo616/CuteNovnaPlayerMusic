package com.maxrave.simpmusic.account

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CuteNovna v1.2.0: la fusión de la sincronización nunca borra ni duplica.
 * Solo las funciones puras se prueban aquí (la red y Room se prueban en el
 * teléfono): qué baja de la nube y cómo se formatea la duración.
 */
class CuteNovnaAccountTest {
    private fun playlist(syncId: String) =
        CloudPlaylist(user_id = "u1", sync_id = syncId, title = "P $syncId")

    private fun history(videoId: String, playedAt: String) =
        CloudHistory(user_id = "u1", video_id = videoId, played_at = playedAt)

    @Test
    fun playlistsToDownloadReturnsOnlyMissing() {
        val cloud = listOf(playlist("a"), playlist("b"), playlist("c"))
        assertEquals(
            listOf(playlist("b"), playlist("c")),
            playlistsToDownload(cloud, setOf("a")),
        )
    }

    @Test
    fun playlistsToDownloadEmptyLocalDownloadsAll() {
        val cloud = listOf(playlist("a"), playlist("b"))
        assertEquals(cloud, playlistsToDownload(cloud, emptySet()))
    }

    @Test
    fun playlistsToDownloadNothingWhenAllPresent() {
        val cloud = listOf(playlist("a"))
        assertTrue(playlistsToDownload(cloud, setOf("a")).isEmpty())
    }

    @Test
    fun historyToDownloadMatchesVideoAndInstant() {
        val cloud =
            listOf(
                history("v1", "2026-12-02T10:00:00Z"),
                history("v1", "2026-12-02T11:00:00Z"),
                history("v2", "2026-12-02T10:00:00Z"),
            )
        val local = setOf("v1" to "2026-12-02T10:00:00Z")
        assertEquals(
            listOf(
                history("v1", "2026-12-02T11:00:00Z"),
                history("v2", "2026-12-02T10:00:00Z"),
            ),
            historyToDownload(cloud, local),
        )
    }

    @Test
    fun historyToDownloadSameVideoDifferentInstantIsNotADuplicate() {
        val cloud = listOf(history("v1", "2026-12-02T11:00:00Z"))
        val local = setOf("v1" to "2026-12-02T10:00:00Z")
        assertEquals(cloud, historyToDownload(cloud, local))
    }

    @Test
    fun formatDurationHandlesEdgeCases() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:05", formatDuration(5))
        assertEquals("1:05", formatDuration(65))
        assertEquals("3:05", formatDuration(185))
        assertEquals("10:00", formatDuration(600))
        assertEquals("0:00", formatDuration(-30))
    }
}

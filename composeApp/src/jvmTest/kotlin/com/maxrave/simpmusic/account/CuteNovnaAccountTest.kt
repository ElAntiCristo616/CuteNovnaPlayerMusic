package com.maxrave.simpmusic.account

import com.maxrave.domain.data.entities.SongEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * CuteNovna v1.2.0: la fusión de la sincronización nunca borra ni duplica.
 * Solo las funciones puras se prueban aquí (la red y Room se prueban en el
 * teléfono): qué baja de la nube y cómo se formatea la duración.
 */
class CuteNovnaAccountTest {
    private val testJson = Json { ignoreUnknownKeys = true }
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

    // CuteNovna v1.2.2: reparar playlists que quedaron con 0 canciones al
    // bajar antes que la colección — solo se enlazan pistas que ya están en
    // local y aún no tienen par en la playlist; nunca se borra nada.
    @Test
    fun playlistTracksToRelinkReturnsOnlyMissingLocalTracks() {
        val cloud = listOf("v1", "v2", "v3", "v4")
        val existing = setOf("v1")
        val local = setOf("v1", "v2", "v3")
        assertEquals(listOf("v2", "v3"), playlistTracksToRelink(cloud, existing, local))
    }

    @Test
    fun playlistTracksToRelinkEmptyWhenAllPaired() {
        assertTrue(playlistTracksToRelink(listOf("v1"), setOf("v1"), setOf("v1")).isEmpty())
    }

    @Test
    fun playlistTracksToRelinkIgnoresCloudTracksNotLocal() {
        // v9 está en la nube pero no en la colección local: no se puede enlazar.
        assertEquals(
            listOf("v1"),
            playlistTracksToRelink(listOf("v1", "v9"), emptySet(), setOf("v1")),
        )
    }

    @Test
    fun playlistTracksToRelinkEmptyWhenNoLocalSongs() {
        assertTrue(playlistTracksToRelink(listOf("v1", "v2"), emptySet(), emptySet()).isEmpty())
    }

    // CuteNovna v1.2.2: download_state / total_play_time viajan en la nube
    // para restaurar Descargado y Más reproducidas al bajar la colección.
    @Test
    fun cloudSongRoundTripsDownloadStateAndTotalPlayTime() {
        val song =
            CloudSong(
                user_id = "u1",
                video_id = "v1",
                title = "T",
                download_state = 3,
                total_play_time = 12345L,
            )
        val encoded = testJson.encodeToString(CloudSong.serializer(), song)
        val decoded = testJson.decodeFromString(CloudSong.serializer(), encoded)
        assertEquals(3, decoded.download_state)
        assertEquals(12345L, decoded.total_play_time)
    }

    @Test
    fun cloudSongDefaultsToZeroWithoutNewColumns() {
        // Fila de antes del DDL (o nube sin las columnas): 0 = no descargada, 0 s.
        val decoded =
            testJson.decodeFromString(
                CloudSong.serializer(),
                """{"user_id":"u1","video_id":"v1","title":"T"}""",
            )
        assertEquals(0, decoded.download_state)
        assertEquals(0L, decoded.total_play_time)
    }

    // CuteNovna v1.2.3: la fila de subida NO lleva "duration" — no es columna
    // de music_library y PostgREST tumbaba TODO el upsert con 400 PGRST204
    // ("Could not find the 'duration' column of 'music_library' in the
    // schema cache"). Solo van las columnas reales de la tabla.
    private fun testSong(artistName: List<String>? = listOf("John Newman")) =
        SongEntity(
            videoId = "v1",
            artistName = artistName,
            duration = "3:54",
            durationSeconds = 234,
            isAvailable = true,
            isExplicit = false,
            likeStatus = "LIKE",
            thumbnails = null,
            title = "Love Me Again",
            videoType = "MUSIC_VIDEO_TYPE_ATV",
            category = null,
            resultType = null,
            liked = true,
            totalPlayTime = 12345,
            downloadState = 3,
        )

    @Test
    fun songUploadRowHasNoDurationColumn() {
        val row = songUploadRow("u1", testSong())
        // "duration_seconds" sí es columna; "duration" a secas, no.
        assertTrue("\"duration\":" !in row)
        val obj = testJson.parseToJsonElement(row).jsonObject
        assertEquals(234, obj["duration_seconds"]?.jsonPrimitive?.int)
    }

    @Test
    fun songUploadRowHasExactlyTheTableColumns() {
        val row = songUploadRow("u1", testSong())
        val keys = testJson.parseToJsonElement(row).jsonObject.keys
        assertEquals(
            setOf(
                "user_id",
                "video_id",
                "title",
                "artist_name",
                "thumbnails",
                "duration_seconds",
                "liked",
                "video_type",
                "like_status",
                "in_library",
                "download_state",
                "total_play_time",
            ),
            keys,
        )
    }

    @Test
    fun songUploadRowKeepsArtistsAndDownloadState() {
        val row = songUploadRow("u1", testSong())
        val obj = testJson.parseToJsonElement(row).jsonObject
        assertEquals(
            listOf("John Newman"),
            obj["artist_name"]?.jsonArray?.map { it.jsonPrimitive.content },
        )
        assertEquals(3, obj["download_state"]?.jsonPrimitive?.int)
        assertEquals(12345L, obj["total_play_time"]?.jsonPrimitive?.long)
        assertEquals("u1", obj["user_id"]?.jsonPrimitive?.content)
        assertEquals(true, obj["liked"]?.jsonPrimitive?.boolean)
    }

    @Test
    fun songUploadRowWithNullArtists() {
        val row = songUploadRow("u1", testSong(artistName = null))
        val obj = testJson.parseToJsonElement(row).jsonObject
        assertEquals("null", obj["artist_name"].toString())
    }

    // CuteNovna v1.2.3: el diálogo muestra el error real del servidor.
    @Test
    fun postgrestErrorMessageExtractsRealMessage() {
        val body =
            """{"code":"PGRST204","details":null,"hint":null,"message":"Could not find the 'duration' column of 'music_library' in the schema cache"}"""
        assertEquals(
            "Could not find the 'duration' column of 'music_library' in the schema cache",
            postgrestErrorMessage(body),
        )
    }

    @Test
    fun postgrestErrorMessageNullWithoutMessageField() {
        assertEquals(null, postgrestErrorMessage("""{"code":400,"msg":"Invalid login credentials"}"""))
    }

    @Test
    fun postgrestErrorMessageNullWhenNotJson() {
        assertEquals(null, postgrestErrorMessage("Internal Server Error"))
    }
}

package com.maxrave.simpmusic.account

import DatabaseDao
import com.maxrave.domain.data.entities.LocalPlaylistEntity
import com.maxrave.domain.data.entities.PairSongLocalPlaylist
import com.maxrave.domain.data.entities.SongEntity
import com.maxrave.domain.data.entities.analytics.PlaybackEventEntity
import com.maxrave.domain.extension.now
import com.maxrave.domain.manager.DataStoreManager
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.uuid.Uuid

/**
 * CuteNovna v1.2.0: cuentas con correo para un grupo de personas.
 *
 * Cada persona crea SU cuenta con correo y contraseña. Sus playlists, su
 * colección y su historial se guardan en la nube (Supabase, proyecto
 * Valhalla — el mismo de la plataforma) y se recuperan al entrar en otro
 * teléfono o tras reinstalar.
 *
 * Esto NO es el login de YouTube (Google): ese sigue oculto y desactivado.
 * La cuenta es propia de Remy, en su Supabase. En la UI solo se ven rótulos
 * neutros ("Cuenta", "Correo", "Contraseña"): ningún nombre de tercero.
 *
 * La anon key es la clave pública del proyecto (la misma que lleva la web
 * de Valhalla): con RLS solo deja tocar las filas propias (user_id =
 * auth.uid()). La service_role key NUNCA va en la app.
 *
 * Sin cuenta la app funciona igual que siempre; la cuenta es opcional.
 * Al entrar o salir NUNCA se borran los datos locales: primero se migra,
 * luego se sincroniza.
 */
object CuteNovnaAccountConfig {
    const val SUPABASE_URL = "https://qpjhynwsizdikmkmireg.supabase.co"
    const val SUPABASE_ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InFwamh5bndzaXpkaWtta21pcmVnIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTQzMjEzNDIsImV4cCI6MjEwOTg5NzM0Mn0.dsw059wzvgUtUIR3a1KoZ717ElpppJ5sZU50lWFS-mw"
    const val SESSION_KEY = "cutenovna_account_session"
    const val LAST_SYNC_KEY = "cutenovna_account_last_sync"
    // Escala esperada (v1.2.1): como mucho ~50 usuarios, hasta 10.000
    // canciones por usuario. PostgREST devuelve como máximo 1.000 filas por
    // consulta, así que la sincronización pagina de 1.000 en 1.000, en subida
    // y en bajada, hasta estos topes totales (no son límites por página).
    const val CLOUD_PAGE_SIZE = 1000
    const val MAX_LIBRARY_SYNC = 10000
    const val MAX_HISTORY_SYNC = 10000
}

@Serializable
private data class AuthUserJson(val id: String, val email: String? = null)

@Serializable
private data class AuthResponseJson(
    val access_token: String? = null,
    val refresh_token: String? = null,
    val expires_in: Long? = null,
    val user: AuthUserJson? = null,
)

@Serializable
data class AccountSession(
    val userId: String,
    val email: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMs: Long,
)

@Serializable
data class CloudPlaylist(
    val user_id: String,
    val sync_id: String,
    val title: String,
    val thumbnail: String? = null,
    val track_ids: List<String> = emptyList(),
    val updated_at: String? = null,
)

@Serializable
data class CloudSong(
    val user_id: String,
    val video_id: String,
    val title: String,
    val artist_name: String? = null,
    val thumbnails: String? = null,
    val duration_seconds: Int = 0,
    val duration: String? = null,
    val liked: Boolean = false,
    val video_type: String? = null,
    val like_status: String? = null,
    val in_library: String? = null,
    // CuteNovna v1.2.2: estado de descarga (3 = descargada) y tiempo total
    // reproducido, para que Favorito/Más reproducidas/Descargado/Cached se
    // restauren al bajar la colección. Requiere las columnas nuevas en
    // music_library (DDL: download_state integer, total_play_time bigint).
    val download_state: Int = 0,
    val total_play_time: Long = 0L,
)

@Serializable
data class CloudHistory(
    val user_id: String,
    val video_id: String,
    val played_at: String,
    val listened_seconds: Long = 0,
    val sync_id: String? = null,
)

data class SyncReport(
    val uploadedPlaylists: Int = 0,
    val downloadedPlaylists: Int = 0,
    val uploadedSongs: Int = 0,
    val downloadedSongs: Int = 0,
    val uploadedHistory: Int = 0,
    val downloadedHistory: Int = 0,
    val lastSyncAtEpochMs: Long = 0,
)

/** Qué playlists de la nube faltan en local (por syncId). Pura, testeable. */
fun playlistsToDownload(
    cloud: List<CloudPlaylist>,
    localSyncIds: Set<String>,
): List<CloudPlaylist> = cloud.filter { it.sync_id !in localSyncIds }

/** Qué plays de la nube faltan en local (por videoId + instante). Pura, testeable. */
fun historyToDownload(
    cloud: List<CloudHistory>,
    localKeys: Set<Pair<String, String>>,
): List<CloudHistory> = cloud.filter { (it.video_id to it.played_at) !in localKeys }

/** Qué pistas de una playlist de la nube faltan por enlazar en local: están en la
 * colección local pero no tienen par en la playlist. Pura, testeable. */
fun playlistTracksToRelink(
    cloudTrackIds: List<String>,
    existingPairSongIds: Set<String>,
    localSongIds: Set<String>,
): List<String> = cloudTrackIds.filter { it in localSongIds && it !in existingPairSongIds }

/** Segundos a "m:ss", para reconstruir la duración al bajar una canción. */
fun formatDuration(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/** Fila de subida de una canción a music_library. Pura, testeable.
 *
 * CuteNovna v1.2.3: SIN el campo "duration" — no es columna de la tabla y
 * PostgREST rechazaba TODO el upsert con 400 PGRST204 ("Could not find the
 * 'duration' column of 'music_library' in the schema cache"). Solo van las
 * columnas reales de music_library; la duración en texto vive solo en local
 * (SongEntity.duration) y en la nube basta duration_seconds. */
fun songUploadRow(userId: String, song: SongEntity): String =
    """{"user_id":${json.encodeToString(userId)},"video_id":${json.encodeToString(song.videoId)},"title":${json.encodeToString(song.title)},"artist_name":${json.encodeToString(song.artistName)},"thumbnails":${json.encodeToString(song.thumbnails)},"duration_seconds":${song.durationSeconds},"liked":${song.liked},"video_type":${json.encodeToString(song.videoType)},"like_status":${json.encodeToString(song.likeStatus)},"in_library":${json.encodeToString(song.inLibrary.toInstant(TimeZone.UTC).toString())},"download_state":${song.downloadState},"total_play_time":${song.totalPlayTime}}"""

/** Cuerpo de error de PostgREST: {"code":"PGRST204","message":"..."}. */
@Serializable
internal data class PostgrestErrorJson(
    val code: String? = null,
    val message: String? = null,
)

/** Extrae el mensaje REAL de un error de PostgREST/Supabase, si el cuerpo lo
 * trae. Pura, testeable. Null cuando el cuerpo no es un error con "message"
 * (p. ej. errores de auth, que ya tienen su propio texto, o cuerpos que no
 * son JSON). */
fun postgrestErrorMessage(body: String): String? =
    runCatching { json.decodeFromString<PostgrestErrorJson>(body) }.getOrNull()
        ?.message?.takeIf { it.isNotBlank() }?.take(300)

private val json = Json { ignoreUnknownKeys = true }

class CuteNovnaAccount(
    private val dataStoreManager: DataStoreManager,
    private val databaseDao: DatabaseDao,
) {
    private val client =
        HttpClient(CIO) {
            expectSuccess = false
        }

    private val _session = MutableStateFlow<AccountSession?>(null)
    val sessionState: StateFlow<AccountSession?> = _session.asStateFlow()

    private var loaded = false

    /** Carga la sesión guardada (si hay). Idempotente. */
    suspend fun loadSession() {
        if (loaded) return
        loaded = true
        val raw = dataStoreManager.getString(CuteNovnaAccountConfig.SESSION_KEY).first()
        if (!raw.isNullOrBlank()) {
            runCatching { json.decodeFromString<AccountSession>(raw) }.onSuccess {
                _session.value = it
            }
        }
    }

    suspend fun lastSyncAtEpochMs(): Long =
        dataStoreManager.getString(CuteNovnaAccountConfig.LAST_SYNC_KEY).first()?.toLongOrNull() ?: 0L

    // ---------- Auth ----------

    suspend fun signUp(email: String, password: String): Result<AccountSession> {
        val body = """{"email":${json.encodeToString(email)},"password":${json.encodeToString(password)}}"""
        val text =
            try {
                val response =
                    client.post("${CuteNovnaAccountConfig.SUPABASE_URL}/auth/v1/signup") {
                        header("apikey", CuteNovnaAccountConfig.SUPABASE_ANON_KEY)
                        setBody(TextContent(body, ContentType.Application.Json))
                    }
                response.bodyAsText()
            } catch (e: Exception) {
                return Result.failure(IllegalStateException(spanishError(e)))
            }
        val auth = runCatching { json.decodeFromString<AuthResponseJson>(text) }.getOrNull()
        val session = auth?.toSession(email)
        if (session == null) {
            // Confirmación de correo activa: sin sesión en la respuesta.
            val message =
                if (text.contains("confirmation", ignoreCase = true) || text.contains("confirm", ignoreCase = true)) {
                    "Revisa tu correo para confirmar la cuenta y luego inicia sesión."
                } else {
                    spanishErrorMessage(text)
                }
            return Result.failure(IllegalStateException(message))
        }
        saveSession(session)
        return Result.success(session)
    }

    suspend fun signIn(email: String, password: String): Result<AccountSession> {
        val body = """{"email":${json.encodeToString(email)},"password":${json.encodeToString(password)}}"""
        val text =
            try {
                val response =
                    client.post("${CuteNovnaAccountConfig.SUPABASE_URL}/auth/v1/token?grant_type=password") {
                        header("apikey", CuteNovnaAccountConfig.SUPABASE_ANON_KEY)
                        setBody(TextContent(body, ContentType.Application.Json))
                    }
                response.bodyAsText()
            } catch (e: Exception) {
                return Result.failure(IllegalStateException(spanishError(e)))
            }
        val auth = runCatching { json.decodeFromString<AuthResponseJson>(text) }.getOrNull()
        val session = auth?.toSession(email)
        if (session == null) {
            return Result.failure(IllegalStateException(spanishErrorMessage(text)))
        }
        saveSession(session)
        return Result.success(session)
    }

    suspend fun signOut() {
        val token = _session.value?.accessToken
        if (token != null) {
            runCatching {
                client.post("${CuteNovnaAccountConfig.SUPABASE_URL}/auth/v1/logout") {
                    header("apikey", CuteNovnaAccountConfig.SUPABASE_ANON_KEY)
                    header("Authorization", "Bearer $token")
                }
            }
        }
        dataStoreManager.putString(CuteNovnaAccountConfig.SESSION_KEY, "")
        _session.value = null
    }

    private suspend fun saveSession(session: AccountSession) {
        dataStoreManager.putString(
            CuteNovnaAccountConfig.SESSION_KEY,
            json.encodeToString(session),
        )
        _session.value = session
    }

    private fun AuthResponseJson.toSession(email: String): AccountSession? {
        val token = access_token ?: return null
        val refresh = refresh_token ?: return null
        val userId = user?.id ?: return null
        val expiresIn = expires_in ?: 3600L
        return AccountSession(
            userId = userId,
            email = email,
            accessToken = token,
            refreshToken = refresh,
            expiresAtEpochMs = Clock.System.now().toEpochMilliseconds() + expiresIn * 1000L,
        )
    }

    /** Sesión válida; refresca el token si caducó. Null si no hay sesión. */
    suspend fun validSession(): AccountSession? {
        loadSession()
        val session = _session.value ?: return null
        val now = Clock.System.now().toEpochMilliseconds()
        if (session.expiresAtEpochMs > now + 60_000L) return session
        // Refrescar.
        val body = """{"refresh_token":${json.encodeToString(session.refreshToken)}}"""
        val text =
            try {
                val response =
                    client.post("${CuteNovnaAccountConfig.SUPABASE_URL}/auth/v1/token?grant_type=refresh_token") {
                        header("apikey", CuteNovnaAccountConfig.SUPABASE_ANON_KEY)
                        setBody(TextContent(body, ContentType.Application.Json))
                    }
                response.bodyAsText()
            } catch (_: Exception) {
                return null
            }
        val auth = runCatching { json.decodeFromString<AuthResponseJson>(text) }.getOrNull()
        val refreshed = auth?.toSession(session.email) ?: return null
        saveSession(refreshed)
        return refreshed
    }

    // ---------- PostgREST ----------

    private suspend fun authedGet(path: String, session: AccountSession): String {
        val response =
            client.get("${CuteNovnaAccountConfig.SUPABASE_URL}/rest/v1/$path") {
                header("apikey", CuteNovnaAccountConfig.SUPABASE_ANON_KEY)
                header("Authorization", "Bearer ${session.accessToken}")
            }
        val text = response.bodyAsText()
        if (response.status != HttpStatusCode.OK) throw IllegalStateException(spanishErrorMessage(text))
        return text
    }

    /**
     * Baja TODAS las filas de una consulta PostgREST, de 1.000 en 1.000
     * (PostgREST corta cada respuesta en 1.000 filas aunque no se pida
     * límite). Para al llegar a [maxTotal] o cuando una página viene corta.
     * El [basePath] ya lleva sus parámetros tras '?'; aquí se añaden
     * limit/offset.
     */
    private suspend fun <T> authedGetAll(
        basePath: String,
        session: AccountSession,
        maxTotal: Int,
        decode: (String) -> List<T>,
    ): List<T> {
        val out = mutableListOf<T>()
        var offset = 0
        while (out.size < maxTotal) {
            val page =
                decode(
                    authedGet(
                        "$basePath&limit=${CuteNovnaAccountConfig.CLOUD_PAGE_SIZE}&offset=$offset",
                        session,
                    ),
                )
            if (page.isEmpty()) break
            out += page
            if (page.size < CuteNovnaAccountConfig.CLOUD_PAGE_SIZE) break
            offset += CuteNovnaAccountConfig.CLOUD_PAGE_SIZE
        }
        return out.take(maxTotal)
    }

    private suspend fun upsertRows(
        table: String,
        onConflict: String,
        rows: List<String>,
        session: AccountSession,
    ) {
        for (chunk in rows.chunked(100)) {
            val body = "[${chunk.joinToString(",")}]"
            val response =
                client.post("${CuteNovnaAccountConfig.SUPABASE_URL}/rest/v1/$table?on_conflict=$onConflict") {
                    header("apikey", CuteNovnaAccountConfig.SUPABASE_ANON_KEY)
                    header("Authorization", "Bearer ${session.accessToken}")
                    header("Prefer", "resolution=merge-duplicates")
                    setBody(TextContent(body, ContentType.Application.Json))
                }
            if (response.status != HttpStatusCode.Created && response.status != HttpStatusCode.OK && response.status != HttpStatusCode.NoContent) {
                throw IllegalStateException(spanishErrorMessage(response.bodyAsText()))
            }
        }
    }

    // ---------- Sincronización ----------

    /**
     * Sube lo local y baja lo de la nube. Nunca borra datos locales: la bajada
     * solo inserta lo que falta (por syncId / videoId / instante) y la subida
     * es upsert por las mismas claves. Al entrar en limpio restaura todo.
     */
    suspend fun syncNow(): Result<SyncReport> {
        val session = validSession() ?: return Result.failure(IllegalStateException("Inicia sesión primero."))
        return runCatching {
            var uploadedPlaylists = 0
            var downloadedPlaylists = 0
            var uploadedSongs = 0
            var downloadedSongs = 0
            var uploadedHistory = 0
            var downloadedHistory = 0

            // --- Subir playlists (con sus canciones en orden) ---
            // Todas las playlists locales, de 1.000 en 1.000 (la lista se
            // reutiliza abajo para saber qué falta por bajar).
            val localPlaylists = mutableListOf<LocalPlaylistEntity>()
            while (true) {
                val page =
                    databaseDao.getAllLocalPlaylists(
                        CuteNovnaAccountConfig.CLOUD_PAGE_SIZE,
                        localPlaylists.size,
                    )
                if (page.isEmpty()) break
                localPlaylists += page
                if (page.size < CuteNovnaAccountConfig.CLOUD_PAGE_SIZE) break
            }
            val playlistRows = mutableListOf<String>()
            // CuteNovna v1.2.2: las entidades en memoria conservan syncId null
            // aunque la fila ya lo tenga — registrar cada syncId asignado para
            // que la bajada no vuelva a bajar la playlist recién subida.
            val uploadedSyncIds = mutableSetOf<String>()
            for (playlist in localPlaylists) {
                val syncId =
                    playlist.syncId ?: Uuid.random().toString().also {
                        databaseDao.setLocalPlaylistSyncId(playlist.id, it)
                    }
                uploadedSyncIds += syncId
                // Todas las canciones de la lista, de 1.000 en 1.000 (una
                // lista puede tener más de 1.000 canciones).
                val trackIds = mutableListOf<String>()
                while (true) {
                    val page =
                        databaseDao.getPlaylistPairSong(
                            playlist.id,
                            CuteNovnaAccountConfig.CLOUD_PAGE_SIZE,
                            trackIds.size,
                        )
                    if (page.isEmpty()) break
                    trackIds += page.map { it.songId }
                    if (page.size < CuteNovnaAccountConfig.CLOUD_PAGE_SIZE) break
                }
                val row =
                    """{"user_id":${json.encodeToString(session.userId)},"sync_id":${json.encodeToString(syncId)},"title":${json.encodeToString(playlist.title)},"thumbnail":${json.encodeToString(playlist.thumbnail)},"track_ids":${json.encodeToString(trackIds)},"updated_at":${json.encodeToString(now().toInstant(TimeZone.UTC).toString())}}"""
                playlistRows.add(row)
                uploadedPlaylists++
            }
            if (playlistRows.isNotEmpty()) {
                upsertRows("music_playlists", "sync_id", playlistRows, session)
            }

            // --- Subir colección (toda la tabla de canciones) ---
            // De 1.000 en 1.000, hasta 10.000 canciones.
            val songs = mutableListOf<SongEntity>()
            while (songs.size < CuteNovnaAccountConfig.MAX_LIBRARY_SYNC) {
                val page =
                    databaseDao.getAllSongsPaged(
                        CuteNovnaAccountConfig.CLOUD_PAGE_SIZE,
                        songs.size,
                    )
                if (page.isEmpty()) break
                songs += page
                if (page.size < CuteNovnaAccountConfig.CLOUD_PAGE_SIZE) break
            }
            val songRows = songs.map { songUploadRow(session.userId, it) }
            if (songRows.isNotEmpty()) {
                upsertRows("music_library", "user_id,video_id", songRows, session)
                uploadedSongs = songRows.size
            }

            // --- Subir historial reciente ---
            // De 1.000 en 1.000, hasta 10.000 plays.
            val events = mutableListOf<PlaybackEventEntity>()
            while (events.size < CuteNovnaAccountConfig.MAX_HISTORY_SYNC) {
                val page =
                    databaseDao.getPlaybackEventsByOffset(
                        events.size,
                        CuteNovnaAccountConfig.CLOUD_PAGE_SIZE,
                    )
                if (page.isEmpty()) break
                events += page
                if (page.size < CuteNovnaAccountConfig.CLOUD_PAGE_SIZE) break
            }
            val historyRows =
                events.map { event ->
                    """{"user_id":${json.encodeToString(session.userId)},"video_id":${json.encodeToString(event.videoId)},"played_at":${json.encodeToString(event.timestamp.toInstant(TimeZone.UTC).toString())},"listened_seconds":${event.listenedSecond},"sync_id":${json.encodeToString(event.syncId)}}"""
                }
            if (historyRows.isNotEmpty()) {
                upsertRows("music_history", "user_id,video_id,played_at", historyRows, session)
                uploadedHistory = historyRows.size
            }

            // --- Bajar colección que falta ---
            val cloudSongs =
                authedGetAll<CloudSong>(
                    "music_library?select=*&user_id=eq.${session.userId}",
                    session,
                    CuteNovnaAccountConfig.MAX_LIBRARY_SYNC,
                ) { json.decodeFromString<List<CloudSong>>(it) }
            val toInsert = mutableListOf<SongEntity>()
            for (cloud in cloudSongs) {
                if (databaseDao.getSong(cloud.video_id) != null) continue
                toInsert.add(cloud.toSongEntity())
                downloadedSongs++
            }
            if (toInsert.isNotEmpty()) databaseDao.insertSongs(toInsert)

            // --- Bajar playlists que faltan ---
            val cloudPlaylists =
                authedGetAll<CloudPlaylist>(
                    "music_playlists?select=*&user_id=eq.${session.userId}&order=updated_at.desc",
                    session,
                    CuteNovnaAccountConfig.MAX_LIBRARY_SYNC,
                ) { json.decodeFromString<List<CloudPlaylist>>(it) }
            val localSyncIds = localPlaylists.mapNotNull { it.syncId }.toSet() + uploadedSyncIds
            for (cloud in playlistsToDownload(cloudPlaylists, localSyncIds)) {
                // La colección ya bajó justo antes, así que las canciones de la
                // lista ya existen en local (la tabla de pares exige que la
                // canción esté en `song`).
                val knownIds = cloud.track_ids.filter { databaseDao.getSong(it) != null }
                val entity =
                    LocalPlaylistEntity(
                        title = cloud.title,
                        thumbnail = cloud.thumbnail,
                        tracks = knownIds,
                        syncId = cloud.sync_id,
                    )
                val newId = databaseDao.insertLocalPlaylistWithTracks(entity, knownIds)
                if (newId != -1L) downloadedPlaylists++
            }

            // --- Reparar playlists que quedaron con 0 canciones ---
            // Una playlist bajada en v1.2.1 (cuando la colección bajaba
            // DESPUÉS que las playlists) quedó guardada sin pares aunque la
            // nube sí tenga sus canciones. Relinkar lo que falte, sin borrar
            // nada: solo se agregan pares que no existen.
            val localIdBySyncId = mutableMapOf<String, Long>()
            run {
                var offset = 0
                while (true) {
                    val page = databaseDao.getAllLocalPlaylists(CuteNovnaAccountConfig.CLOUD_PAGE_SIZE, offset)
                    if (page.isEmpty()) break
                    page.forEach { it.syncId?.let { syncId -> localIdBySyncId[syncId] = it.id } }
                    offset += page.size
                    if (page.size < CuteNovnaAccountConfig.CLOUD_PAGE_SIZE) break
                }
            }
            val localSongIds = mutableSetOf<String>()
            run {
                var offset = 0
                while (localSongIds.size < CuteNovnaAccountConfig.MAX_LIBRARY_SYNC) {
                    val page = databaseDao.getAllSongsPaged(CuteNovnaAccountConfig.CLOUD_PAGE_SIZE, offset)
                    if (page.isEmpty()) break
                    localSongIds += page.map { it.videoId }
                    offset += page.size
                    if (page.size < CuteNovnaAccountConfig.CLOUD_PAGE_SIZE) break
                }
            }
            for (cloud in cloudPlaylists) {
                val localId = localIdBySyncId[cloud.sync_id] ?: continue
                val existingPairs = databaseDao.getPlaylistPairSong(localId, CuteNovnaAccountConfig.MAX_LIBRARY_SYNC, 0)
                val existingIds = existingPairs.map { it.songId }.toSet()
                val missing = playlistTracksToRelink(cloud.track_ids, existingIds, localSongIds)
                if (missing.isEmpty()) continue
                val maxPosition = databaseDao.getNewestPlaylistPairSong(localId)?.position ?: -1
                missing.forEachIndexed { index, videoId ->
                    runCatching {
                        databaseDao.insertPairSongLocalPlaylist(
                            PairSongLocalPlaylist(
                                playlistId = localId,
                                songId = videoId,
                                position = maxPosition + 1 + index,
                                inPlaylist = now(),
                            ),
                        )
                    }
                }
                runCatching {
                    databaseDao.updateLocalPlaylistTracks(existingPairs.map { it.songId } + missing, localId)
                }
            }

            // --- Bajar historial que falta (como plays de este teléfono) ---
            val cloudHistory =
                authedGetAll<CloudHistory>(
                    "music_history?select=*&user_id=eq.${session.userId}&order=played_at.desc",
                    session,
                    CuteNovnaAccountConfig.MAX_HISTORY_SYNC,
                ) { json.decodeFromString<List<CloudHistory>>(it) }
            // Claves locales de todo el historial (antes solo las 1.000
            // primeras: los plays más viejos se volvían a insertar como
            // duplicados). El contador es de filas leídas, no del tamaño del
            // conjunto (dos plays pueden compartir clave).
            val localKeys = mutableSetOf<Pair<String, String>>()
            var historyRowsRead = 0
            while (historyRowsRead < CuteNovnaAccountConfig.MAX_HISTORY_SYNC) {
                val page =
                    databaseDao.getPlaybackEventsByOffset(
                        historyRowsRead,
                        CuteNovnaAccountConfig.CLOUD_PAGE_SIZE,
                    )
                if (page.isEmpty()) break
                historyRowsRead += page.size
                page.mapTo(localKeys) {
                    it.videoId to it.timestamp.toInstant(TimeZone.UTC).toString()
                }
                if (page.size < CuteNovnaAccountConfig.CLOUD_PAGE_SIZE) break
            }
            for (cloud in historyToDownload(cloudHistory, localKeys)) {
                val playedAt =
                    runCatching { Instant.parse(cloud.played_at).toLocalDateTime(TimeZone.UTC) }.getOrNull()
                        ?: continue
                databaseDao.insertPlaybackEvent(
                    PlaybackEventEntity(
                        timestamp = playedAt,
                        videoId = cloud.video_id,
                        listenedSecond = cloud.listened_seconds,
                        syncId = cloud.sync_id ?: Uuid.random().toString(),
                        deviceId = null,
                    ),
                )
                downloadedHistory++
            }

            val nowMs = Clock.System.now().toEpochMilliseconds()
            dataStoreManager.putString(CuteNovnaAccountConfig.LAST_SYNC_KEY, nowMs.toString())
            SyncReport(
                uploadedPlaylists = uploadedPlaylists,
                downloadedPlaylists = downloadedPlaylists,
                uploadedSongs = uploadedSongs,
                downloadedSongs = downloadedSongs,
                uploadedHistory = uploadedHistory,
                downloadedHistory = downloadedHistory,
                lastSyncAtEpochMs = nowMs,
            )
        }
    }

    private fun CloudSong.toSongEntity(): SongEntity {
        val artists =
            artist_name?.let {
                runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
            } ?: emptyList()
        val seconds = duration_seconds
        return SongEntity(
            videoId = video_id,
            artistName = artists.ifEmpty { null },
            duration = duration ?: formatDuration(seconds),
            durationSeconds = seconds,
            isAvailable = true,
            isExplicit = false,
            likeStatus = like_status ?: if (liked) "LIKE" else "INDIFFERENT",
            thumbnails = thumbnails,
            title = title,
            videoType = video_type ?: "MUSIC_VIDEO_TYPE_ATV",
            category = null,
            resultType = null,
            liked = liked,
            downloadState = download_state,
            totalPlayTime = total_play_time,
            inLibrary =
                in_library?.let {
                    runCatching { Instant.parse(it).toLocalDateTime(TimeZone.UTC) }.getOrNull()
                } ?: now(),
        )
    }

    /** Errores de red / Supabase en español claro. */
    fun spanishError(e: Throwable): String {
        val message = e.message ?: ""
        return when {
            message.contains("Unable to resolve host", ignoreCase = true) ||
                message.contains("Failed to connect", ignoreCase = true) ||
                message.contains("timeout", ignoreCase = true) -> "Sin conexión a internet. Inténtalo de nuevo."
            else -> spanishErrorMessage(message)
        }
    }

    private fun spanishErrorMessage(body: String): String =
        when {
            body.contains("Invalid login credentials", ignoreCase = true) -> "Correo o contraseña incorrectos."
            body.contains("User already registered", ignoreCase = true) -> "Ese correo ya tiene una cuenta. Inicia sesión."
            body.contains("Password should be at least 6 characters", ignoreCase = true) -> "La contraseña debe tener al menos 6 caracteres."
            body.contains("Email rate limit exceeded", ignoreCase = true) -> "Demasiados intentos. Espera un momento e inténtalo de nuevo."
            body.contains("Email not confirmed", ignoreCase = true) -> "Revisa tu correo para confirmar la cuenta y luego inicia sesión."
            body.contains("Invalid email", ignoreCase = true) -> "Ese correo no es válido."
            // CuteNovna v1.2.3: si el cuerpo trae el mensaje real del servidor
            // (PostgREST), mostrarlo tal cual en vez del genérico — el diálogo
            // tiene que decir QUÉ falló, no solo "algo falló".
            else -> postgrestErrorMessage(body) ?: "Algo falló. Inténtalo de nuevo."
        }
}

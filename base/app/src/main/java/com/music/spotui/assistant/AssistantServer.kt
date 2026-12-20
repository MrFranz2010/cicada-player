package com.music.spotui.assistant

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.myspoti.host.android.AppLog
import com.music.spotui.data.api.Api
import com.music.spotui.data.api.Response
import com.music.spotui.data.entity.ContextPageModel
import com.music.spotui.data.entity.LibraryEntry
import com.music.spotui.data.entity.SearchResults
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.di.Graph
import com.music.spotui.di.SongPlayer
import app.myspoti.host.android.MyspotiRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * The assistant bridge: a small HTTP server on the local network that lets an AI assistant
 * (NOKK) search songs, list and play playlists and control playback in this app.
 *
 * Off by default. When turned on (Settings > App), it listens on 0.0.0.0:8787 and every call
 * must carry the token shown in Settings (Authorization: Bearer <token> or ?token=).
 */
object AssistantServer {
    const val PORT = 8787
    private const val PREFS = "myspoti_prefs"
    private const val KEY_ENABLED = "assistant_bridge"
    private const val KEY_TOKEN = "assistant_bridge_token"
    private const val MAX_BUSY = 6
    private const val MAX_BODY = 64 * 1024

    var enabled by mutableStateOf(false)
        private set

    private var server: ServerSocket? = null
    private val busy = AtomicInteger()
    private val pool = Executors.newCachedThreadPool { Thread(it, "assistant-http").apply { isDaemon = true } }
    private val open = java.util.concurrent.ConcurrentHashMap.newKeySet<Socket>()

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun token(c: Context): String = prefs(c).getString(KEY_TOKEN, "").orEmpty()

    /** Loads the setting and starts or stops the server for it. */
    @Synchronized
    fun init(c: Context) {
        enabled = prefs(c).getBoolean(KEY_ENABLED, false)
        if (enabled && token(c).isBlank()) prefs(c).edit().putString(KEY_TOKEN, newToken()).apply()
        sync(c)
    }

    @Synchronized
    fun setEnabled(c: Context, value: Boolean) {
        val p = prefs(c)
        p.edit().putBoolean(KEY_ENABLED, value).apply()
        if (value && token(c).isBlank()) p.edit().putString(KEY_TOKEN, newToken()).apply()
        enabled = value
        sync(c)
    }

    @Synchronized
    fun sync(c: Context) {
        if (prefs(c).getBoolean(KEY_ENABLED, false)) start() else stop()
    }

    private fun newToken(): String =
        ByteArray(24).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    @Synchronized
    private fun start() {
        if (server != null) return
        val s = try {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress("0.0.0.0", PORT))
            }
        } catch (e: Exception) {
            log("cannot listen on $PORT: ${e.javaClass.simpleName}")
            return
        }
        server = s
        log("listening on $PORT")
        Thread({ acceptLoop(s) }, "assistant-http-accept").apply { isDaemon = true }.start()
    }

    @Synchronized
    private fun stop() {
        server?.let { runCatching { it.close() } }
        server = null
        open.toList().forEach { runCatching { it.close() } }
        open.clear()
        log("stopped")
    }

    /** LAN addresses the phone can be reached at (for the Settings page). */
    fun urls(): List<String> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { it.isSiteLocalAddress }
            .mapNotNull { it.hostAddress }
            .distinct()
            .map { "http://$it:$PORT" }
    }.getOrDefault(emptyList())

    private fun acceptLoop(s: ServerSocket) {
        while (!s.isClosed) {
            val c = try { s.accept() } catch (e: IOException) { break }
            if (busy.get() >= MAX_BUSY) { runCatching { c.close() }; continue }
            busy.incrementAndGet()
            pool.execute { try { serve(c) } catch (t: Throwable) { log("request failed: ${t.javaClass.simpleName}") } finally { busy.decrementAndGet() } }
        }
    }

    private class Request(val method: String, val target: Uri, val headers: Map<String, String>, val body: String)

    private fun serve(c: Socket) {
        open += c
        try {
            c.use { socket ->
                socket.soTimeout = 10_000
                val input = BufferedInputStream(socket.getInputStream())
                val out = BufferedOutputStream(socket.getOutputStream())
                val req = readRequest(input) ?: return
                val path = req.target.path.orEmpty()
                if (!authorized(req)) return respond(out, 401, "Unauthorized", error("token mancante o errato"))
                val result = try {
                    runBlocking { route(req, path) }
                } catch (e: IllegalArgumentException) {
                    return respond(out, 400, "Bad Request", error(e.message ?: "richiesta non valida"))
                } catch (e: Throwable) {
                    log("${req.method} $path: ${e.message ?: e.javaClass.simpleName}")
                    return respond(out, 500, "Internal Server Error", error(e.message ?: "errore"))
                }
                respond(out, 200, "OK", result)
            }
        } finally { open -= c }
    }

    private fun authorized(req: Request): Boolean {
        val mine = token(Graph.app)
        if (mine.isBlank()) return false
        val given = req.headers["authorization"]?.removePrefix("Bearer ")?.removePrefix("bearer ")?.trim()
            ?: req.headers["x-cicada-token"]?.trim()
            ?: req.target.getQueryParameter("token")?.trim()
            ?: return false
        return MessageDigest.isEqual(mine.toByteArray(), given.toByteArray())
    }

    private suspend fun route(req: Request, path: String): JsonElement = when (path) {
        "/", "/status" -> status()
        "/playlists" -> playlists()
        "/playlist" -> playlistDetail(req.target.getQueryParameter("id").orEmpty())
        "/search" -> search(req.target.getQueryParameter("q").orEmpty(), req.target.getQueryParameter("limit")?.toIntOrNull()?.coerceIn(1, 30) ?: 8)
        "/play" -> {
            if (req.method != "POST") throw IllegalArgumentException("usa POST /play con un corpo JSON")
            play(req.body)
        }
        "/shuffle" -> {
            if (req.method != "POST") throw IllegalArgumentException("usa POST /shuffle con un corpo JSON")
            shuffle(req.body)
        }
        "/repeat" -> {
            if (req.method != "POST") throw IllegalArgumentException("usa POST /repeat con un corpo JSON")
            repeat(req.body)
        }
        "/like" -> {
            if (req.method != "POST") throw IllegalArgumentException("usa POST /like con un corpo JSON")
            like(req.body)
        }
        "/add" -> {
            if (req.method != "POST") throw IllegalArgumentException("usa POST /add con un corpo JSON")
            addToPlaylist(req.body)
        }
        "/history" -> history(req.target.getQueryParameter("limit")?.toIntOrNull()?.coerceIn(1, 100) ?: 20)
        "/stats" -> stats(req.target.getQueryParameter("days")?.toIntOrNull()?.coerceIn(1, 3650) ?: 30)
        "/sleep" -> {
            if (req.method != "POST") throw IllegalArgumentException("usa POST /sleep con un corpo JSON")
            sleep(req.body)
        }
        "/pause" -> control { SongPlayer.pause(by = "assistant") }
        "/resume" -> control { SongPlayer.play(by = "assistant") }
        "/next" -> control { SongPlayer.next(by = "assistant") }
        "/previous" -> control { SongPlayer.previous(by = "assistant") }
        else -> throw IllegalArgumentException("rotta sconosciuta: $path")
    }

    private fun status(): JsonElement {
        val np = SongPlayer.nowPlaying.value
        val cs = Graph.currentSongState
        return buildJsonObject {
            put("ok", true)
            put("playing", SongPlayer.isPlaying())
            put("uri", np.uri)
            put("context", np.contextUri)
            put("title", cs.title.value)
            put("artist", cs.singer.value)
            put("album", cs.album.value)
            put("cover", cs.coverUri.value)
            put("liked", cs.likeState.value)
            put("contextName", SongPlayer.knownContextName(np.contextUri))
            put("positionMs", SongPlayer.getCurrentPosition())
            put("durationMs", SongPlayer.getDuration())
            put("shuffle", SongPlayer.isShuffleOn())
            put("repeat", repeatName(SongPlayer.repeatMode.value))
            put("sleep", sleepJson())
        }
    }

    private fun sleepJson(): JsonObject = buildJsonObject {
        val ends = SongPlayer.sleepEndsAt.value
        val tracks = sleepTracksLeft
        if (tracks > 0) {
            put("active", true)
            put("mode", "tracks")
            put("tracksLeft", tracks)
        } else if (ends == null) {
            put("active", false)
        } else {
            put("active", true)
            put("mode", if (ends == -1L) "track" else "time")
            if (ends > 0) put("remainingMs", (ends - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L))
        }
    }

    private suspend fun search(query: String, limit: Int): JsonElement {
        val q = query.trim()
        if (q.isEmpty()) throw IllegalArgumentException("manca il parametro q")
        val api = Graph.api
        val first = withTimeoutOrNull(25_000) { api.searchEverything(q).first { it is Response.Success || it is Response.Error } }
            ?: throw IllegalStateException("Spotify non ha risposto in tempo")
        if (first is Response.Error) throw IllegalStateException(first.error)
        val data = (first as Response.Success).data
        return buildJsonObject {
            put("ok", true)
            put("query", q)
            put("tracks", tracksJson(data.songs.filter { it.spotifyTrackId.isNotBlank() }.take(limit)))
            put("playlists", JsonArray(data.playlists.filter { it.isPlaylist }.take(limit).map { playlistJson(it) }))
        }
    }

    private suspend fun playlists(): JsonElement {
        val api = Graph.api
        val first = withTimeoutOrNull(25_000) { api.getLibraryRoot().first { it is Response.Success || it is Response.Error } }
            ?: throw IllegalStateException("Spotify non ha risposto in tempo")
        if (first is Response.Error) throw IllegalStateException(first.error)
        val entries = (first as Response.Success).data.filter { entry ->
            entry.isPlaylist && !entry.isFolder && entry.spotifyId !in LOCAL_ENTRIES
        }
        return buildJsonObject {
            put("ok", true)
            put("playlists", JsonArray(entries.map { playlistJson(it) }))
        }
    }

    private suspend fun playlistDetail(idOrName: String): JsonElement {
        val value = idOrName.trim()
        if (value.isEmpty()) throw IllegalArgumentException("manca il parametro id")
        val uri = resolvePlaylistUri(value)
        val page = loadPage(uri) ?: throw IllegalStateException("playlist non trovata o Spotify non ha risposto")
        return buildJsonObject {
            put("ok", true)
            put("id", playlistId(page))
            put("name", page.name)
            put("context", page.uri)
            put("cover", page.coverUri)
            put("tracks", tracksJson(page.tracks))
        }
    }

    private suspend fun resolvePlaylistUri(value: String): String {
        if (value.startsWith("spotify:playlist:") || value == "spotify:collection:tracks") return value
        if (value.equals("liked", true) || value.equals("liked-songs", true) || value.equals("liked songs", true) ||
            value.equals(Api.LIKED_SONGS_ID, true)) return "spotify:collection:tracks"
        if (value.equals("local-files", true) || value.equals("downloads", true)) throw IllegalArgumentException("questa raccolta non è una playlist")
        val api = Graph.api
        val first = withTimeoutOrNull(25_000) { api.getLibraryRoot().first { it is Response.Success || it is Response.Error } }
        val entries = (first as? Response.Success)?.data.orEmpty().filter { it.isPlaylist && !it.isFolder && it.spotifyId !in LOCAL_ENTRIES }
        val match: LibraryEntry? = entries.firstOrNull { it.spotifyId == value }
            ?: entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
            ?: entries.firstOrNull { it.name.contains(value, ignoreCase = true) }
        if (match != null) {
            return if (match.spotifyId == Api.LIKED_SONGS_ID) "spotify:collection:tracks" else "spotify:playlist:${match.spotifyId}"
        }
        if (value.matches(Regex("[A-Za-z0-9]{16,32}"))) return "spotify:playlist:$value"
        throw IllegalArgumentException("nessuna playlist trovata per '$value'")
    }

    private suspend fun loadPage(uri: String): ContextPageModel? {
        val api = Graph.api
        val id = uri.substringAfterLast(':')
        val flow = when {
            uri == "spotify:collection:tracks" -> api.getLikedPage()
            uri.startsWith("spotify:playlist:") -> api.getPlaylistPage(id)
            else -> return null
        }
        var read: ContextPageModel? = null
        withTimeoutOrNull(25_000) {
            flow.collect { r ->
                when (r) {
                    is Response.Success -> {
                        read = r.data
                        if (r.data.complete) return@collect
                    }
                    is Response.Error -> throw IllegalStateException(r.error)
                    else -> Unit
                }
            }
        }
        return read
    }

    private suspend fun play(body: String): JsonElement {
        val data = parseBody(body)
        fun field(name: String): String? = (data[name] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        val playlist = field("playlist")
        val query = field("query")
        val uri = field("uri")
        val index = (data["index"] as? JsonPrimitive)?.intOrNull
        val shuffle = (data["shuffle"] as? JsonPrimitive)?.booleanOrNull
        val repeat = repeatMode(field("repeat"))
        if (playlist != null) return playPlaylist(playlist, query, index, shuffle, repeat)
        val before = SongPlayer.nowPlaying.value.uri
        val result = when {
            uri != null -> playUri(uri)
            query != null -> playQuery(query, field("context"))
            else -> throw IllegalArgumentException("serve playlist, query o uri")
        }
        // Shuffle and repeat go to the page/engine once the new song plays: sent before the play
        // lands they can be lost or applied to the previous song (same as playPlaylist).
        if (shuffle != null || repeat != null) {
            val target = ((result as? JsonObject)?.get("playing") as? JsonObject)?.get("uri")?.jsonPrimitive?.contentOrNull
                ?: (result as? JsonObject)?.get("uri")?.jsonPrimitive?.contentOrNull
            waitForPlay(before, target.orEmpty())
            applyModes(shuffle, repeat)
        }
        return result
    }

    private fun parseBody(body: String): JsonObject = try { Json.parseToJsonElement(body).jsonObject } catch (_: Throwable) { throw IllegalArgumentException("corpo JSON non valido") }

    private fun shuffle(body: String): JsonElement {
        val data = parseBody(body)
        val on = (data["on"] as? JsonPrimitive)?.booleanOrNull
            ?: (data["enabled"] as? JsonPrimitive)?.booleanOrNull
            ?: throw IllegalArgumentException("manca il campo on")
        applyModes(on, null)
        return buildJsonObject { put("ok", true); put("shuffle", on) }
    }

    private fun repeat(body: String): JsonElement {
        val data = parseBody(body)
        val mode = repeatMode((data["mode"] as? JsonPrimitive)?.contentOrNull)
            ?: throw IllegalArgumentException("modalità non valida: usa off, all o one")
        applyModes(null, mode)
        return buildJsonObject { put("ok", true); put("repeat", repeatName(mode)) }
    }

    private fun repeatMode(value: String?): Int? = when (value?.trim()?.lowercase()) {
        "off", "none", "no", "0" -> 0
        "all", "playlist", "context", "1" -> 1
        "one", "track", "song", "2" -> 2
        "once", "3" -> 3
        else -> null
    }

    private suspend fun waitForContext(uri: String, timeoutMs: Long = 6_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (SongPlayer.nowPlaying.value.contextUri != uri && System.currentTimeMillis() < deadline) {
            kotlinx.coroutines.delay(120)
        }
    }

    /** Waits until the play lands on [target] (or on any different song than [before]). */
    private suspend fun waitForPlay(before: String, target: String, timeoutMs: Long = 6_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            val now = SongPlayer.nowPlaying.value.uri
            if (now == target && now.isNotBlank()) break
            if (now.isNotBlank() && now != before) break
            if (System.currentTimeMillis() >= deadline) break
            kotlinx.coroutines.delay(120)
        }
    }

    private suspend fun like(body: String): JsonElement {
        val data = parseBody(body)
        fun field(name: String): String? = (data[name] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        val on = (data["on"] as? JsonPrimitive)?.booleanOrNull
        val askedUri = field("uri")
        val current = Graph.currentSongState.likeState.value
        val wanted = on ?: !current
        val uri = when {
            askedUri != null -> {
                val id = if (askedUri.startsWith("spotify:track:")) askedUri.removePrefix("spotify:track:")
                    else if (Regex("^[A-Za-z0-9]{10,32}$").matches(askedUri)) askedUri
                    else throw IllegalArgumentException("uri non supportato: usa spotify:track:…")
                "spotify:track:$id"
            }
            else -> "spotify:track:${SongPlayer.currentTrackId}"
        }
        if (uri == "spotify:track:") throw IllegalStateException("nessun brano in riproduzione")
        runBlocking(Dispatchers.Main) {
            if (askedUri == null) SongPlayer.setLiked(wanted) else SongPlayer.setTrackSaved(uri.removePrefix("spotify:track:"), wanted)
            Graph.currentSongState.likeState.value = wanted
        }
        return buildJsonObject { put("ok", true); put("liked", wanted); put("uri", uri) }
    }

    private suspend fun addToPlaylist(body: String): JsonElement {
        val data = parseBody(body)
        fun field(name: String): String? = (data[name] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        val playlist = field("playlist") ?: throw IllegalArgumentException("manca la playlist")
        val playlistUri = resolvePlaylistUri(playlist)
        if (!playlistUri.startsWith("spotify:playlist:")) throw IllegalArgumentException("si possono aggiungere brani solo a una playlist")
        val askedUri = field("uri")
        val query = field("query")
        val trackUri = when {
            askedUri != null && askedUri.startsWith("spotify:track:") -> askedUri
            askedUri != null && Regex("^[A-Za-z0-9]{10,32}$").matches(askedUri) -> "spotify:track:$askedUri"
            query != null -> {
                val first = withTimeoutOrNull(25_000) { Graph.api.searchTracks(query).first { it is Response.Success || it is Response.Error } }
                    ?: throw IllegalStateException("Spotify non ha risposto in tempo")
                if (first is Response.Error) throw IllegalStateException(first.error)
                val song = (first as Response.Success).data.firstOrNull { it.spotifyTrackId.isNotBlank() && !it.isEpisode }
                    ?: throw IllegalArgumentException("nessun brano trovato per '$query'")
                "spotify:track:${song.spotifyTrackId}"
            }
            else -> {
                val id = SongPlayer.currentTrackId.ifBlank { SongPlayer.nowPlaying.value.uri.removePrefix("spotify:track:").substringBefore(':') }
                if (id.isBlank()) throw IllegalStateException("nessun brano in riproduzione")
                "spotify:track:$id"
            }
        }
        try {
            MyspotiRuntime.api.playlists.addTracks(playlistUri, listOf(trackUri))
        } catch (e: Throwable) {
            throw IllegalStateException("Spotify non ha aggiunto il brano: ${e.message ?: "errore"}")
        }
        return buildJsonObject { put("ok", true); put("playlist", playlist); put("uri", trackUri) }
    }

    private suspend fun history(limit: Int): JsonElement {
        val listens = com.music.spotui.data.local.ListenHistory.all().takeLast(limit).reversed()
        return buildJsonObject {
            put("ok", true)
            put("listens", JsonArray(listens.map { listenJson(it) }))
        }
    }

    private fun listenJson(l: com.music.spotui.data.local.ListenHistory.Listen) = buildJsonObject {
        put("at", l.atMs)
        put("title", l.title)
        put("artist", l.artist)
        put("album", l.album)
        put("cover", l.cover)
        put("playedMs", l.playedMs)
    }

    private suspend fun stats(days: Int): JsonElement {
        val recap = com.music.spotui.data.local.ListenHistory.recap(System.currentTimeMillis() - days * 86_400_000L)
        fun ranked(list: List<com.music.spotui.data.local.ListenHistory.Ranked>) = JsonArray(list.map { r ->
            buildJsonObject {
                put("name", r.name)
                put("subtitle", r.subtitle)
                put("count", r.count)
                put("minutes", r.minutes)
            }
        })
        return buildJsonObject {
            put("ok", true)
            put("days", days)
            put("listens", recap.listens)
            put("minutes", recap.minutes)
            put("topTracks", ranked(recap.topTracks))
            put("topArtists", ranked(recap.topArtists))
            put("topAlbums", ranked(recap.topAlbums))
        }
    }

    private suspend fun sleep(body: String): JsonElement {
        val data = parseBody(body)
        val off = (data["off"] as? JsonPrimitive)?.booleanOrNull == true
        val minutes = (data["minutes"] as? JsonPrimitive)?.intOrNull
        val tracks = (data["tracks"] as? JsonPrimitive)?.intOrNull
        runBlocking(Dispatchers.Main) {
            if (off || (minutes == null && tracks == null)) {
                SongPlayer.setSleepTimer(null)
            } else if (minutes != null) {
                SongPlayer.setSleepTimer(minutes.coerceIn(0, 12 * 60))
            } else if (tracks != null) {
                SongPlayer.setSleepTimer(null)
            }
        }
        if (off || (minutes == null && tracks == null)) {
            cancelSleepTracks()
        } else if (tracks != null) {
            startSleepTracks(tracks.coerceIn(0, 100))
        } else if (minutes != null) {
            cancelSleepTracks()
        }
        return buildJsonObject { put("ok", true); put("sleep", sleepJson()) }
    }

    @Volatile private var sleepTracksLeft = 0
    @Volatile private var sleepTrackUri = ""
    private var sleepTracksJob: Job? = null
    private val sleepTracksScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun cancelSleepTracks() {
        sleepTracksLeft = 0
        sleepTracksJob?.cancel()
        sleepTracksJob = null
    }

    private fun startSleepTracks(count: Int) {
        cancelSleepTracks()
        if (count <= 0) return
        sleepTracksLeft = count
        sleepTrackUri = SongPlayer.nowPlaying.value.uri
        sleepTracksJob = sleepTracksScope.launch {
            while (sleepTracksLeft > 0) {
                delay(600)
                val uri = SongPlayer.nowPlaying.value.uri
                if (uri.isNotBlank() && uri != sleepTrackUri) {
                    sleepTrackUri = uri
                    sleepTracksLeft -= 1
                }
            }
            withContext(Dispatchers.Main) { SongPlayer.pause(by = "assistant") }
        }
    }

    private fun repeatName(mode: Int): String = when (mode) {
        1 -> "all"
        2, 3 -> "one"
        else -> "off"
    }

    private fun applyModes(shuffle: Boolean?, repeat: Int?) {
        if (shuffle == null && repeat == null) return
        runBlocking(Dispatchers.Main) {
            if (shuffle != null) {
                SongPlayer.setShuffle(shuffle)
                Graph.currentSongState.shuffle.value = shuffle
            }
            if (repeat != null) {
                SongPlayer.setRepeatMode(repeat)
                Graph.currentSongState.repeat.value = repeat != 0
            }
        }
    }

    private suspend fun playPlaylist(
        playlist: String, query: String?, index: Int?, shuffle: Boolean?, repeat: Int?,
    ): JsonElement {
        val pageUri = resolvePlaylistUri(playlist)
        val page = loadPage(pageUri) ?: throw IllegalStateException("playlist non trovata o Spotify non ha risposto")
        val tracks = page.tracks
        if (tracks.isEmpty()) throw IllegalStateException("la playlist è vuota")
        val at = if (query != null) tracks.indexOfFirst { it.title.contains(query, ignoreCase = true) || it.singer.contains(query, ignoreCase = true) }
            .also { if (it < 0) throw IllegalArgumentException("brano '$query' non trovato nella playlist ${page.name}") }
        else (index ?: 0).coerceIn(0, tracks.size - 1)
        val song = tracks[at]
        val order = tracks.filter { it.spotifyTrackId.isNotBlank() }.map { "spotify:track:${it.spotifyTrackId}" }
        var shuffled = false
        runBlocking(Dispatchers.Main) {
            // Same path as the playlist screen's play: the saved order is the playlist's own
            // (Myspoti's shuffle deals its own order when it is asked for).
            Graph.currentSongState.updateQueue(tracks)
            SongPlayer.registerContextName(page.uri, page.name)
            if (page.type == "liked" || page.type == "liked-artist") SongPlayer.registerLikedSongs(tracks.map { it.url })
            if (shuffle == true) {
                val before = Graph.currentSongState.shuffle.value
                Graph.currentSongState.shuffle.value = true
                shuffled = com.music.spotui.di.AppShuffle.play(page, song, order.takeIf { it.isNotEmpty() })
                if (!shuffled) Graph.currentSongState.shuffle.value = before
            }
            if (!shuffled) {
                SongPlayer.playSong(song.url, contextUri = page.uri, order = order.takeIf { it.isNotEmpty() }, songs = tracks)
            }
            Graph.currentSongState.updateSongState(song.coverUri, song.title, song.singer, true, song.id, 0, song.album)
        }
        // Shuffle (Spotify's) and repeat go to the page once it plays this playlist: sent before
        // the play lands they can be lost or applied to the previous song.
        if (repeat != null || (shuffle != null && !shuffled)) {
            waitForContext(page.uri)
            runBlocking(Dispatchers.Main) {
                if (shuffle != null && !shuffled) {
                    SongPlayer.setShuffle(shuffle)
                    Graph.currentSongState.shuffle.value = shuffle
                }
                if (repeat != null) {
                    SongPlayer.setRepeatMode(repeat)
                    Graph.currentSongState.repeat.value = repeat != 0
                }
            }
        }
        return buildJsonObject {
            put("ok", true)
            put("playing", trackJson(song))
            put("context", page.uri)
            put("name", page.name)
            put("count", tracks.size)
        }
    }

    private suspend fun playUri(uri: String): JsonElement {
        if (!Regex("^spotify:(track|episode):[A-Za-z0-9]+$").matches(uri) && !Regex("^episode:[A-Za-z0-9]+$").matches(uri)) {
            throw IllegalArgumentException("uri non supportato: usa spotify:track:… o una playlist")
        }
        runBlocking(Dispatchers.Main) {
            SongPlayer.playSong(uri, alone = true)
        }
        return buildJsonObject { put("ok", true); put("uri", uri) }
    }

    private suspend fun playQuery(query: String, context: String?): JsonElement {
        val api = Graph.api
        val first = withTimeoutOrNull(25_000) { api.searchTracks(query).first { it is Response.Success || it is Response.Error } }
            ?: throw IllegalStateException("Spotify non ha risposto in tempo")
        if (first is Response.Error) throw IllegalStateException(first.error)
        val song = (first as Response.Success).data.firstOrNull { it.spotifyTrackId.isNotBlank() && !it.isEpisode }
            ?: throw IllegalArgumentException("nessun brano trovato per '$query'")
        runBlocking(Dispatchers.Main) {
            Graph.currentSongState.updateQueue(listOf(song))
            SongPlayer.registerContextName(song.url, song.title)
            SongPlayer.playSong(song.url, contextUri = context, songs = listOf(song), alone = true)
            Graph.currentSongState.updateSongState(song.coverUri, song.title, song.singer, true, song.id, 0, song.album)
        }
        return buildJsonObject { put("ok", true); put("playing", trackJson(song)) }
    }

    private fun control(action: () -> Unit): JsonElement {
        runBlocking(Dispatchers.Main) { action() }
        return JsonObject(mapOf("ok" to JsonPrimitive(true)))
    }

    private fun trackJson(s: SongsModel) = buildJsonObject {
        put("id", s.spotifyTrackId)
        put("uri", if (s.spotifyTrackId.isNotBlank()) "spotify:track:${s.spotifyTrackId}" else s.url)
        put("title", s.title)
        put("artist", s.singer)
        put("album", s.album)
        put("durationMs", s.durationMs)
        put("cover", s.coverUri)
    }

    private fun tracksJson(list: List<SongsModel>) = JsonArray(list.map { trackJson(it) })

    private fun playlistJson(e: LibraryEntry) = buildJsonObject {
        put("id", e.spotifyId)
        put("name", e.name)
        put("owner", e.subtitle)
        put("cover", e.coverUri)
    }

    private fun playlistId(page: ContextPageModel): String =
        if (page.uri == "spotify:collection:tracks") Api.LIKED_SONGS_ID else page.uri.substringAfterLast(':')

    private fun error(message: String) = buildJsonObject { put("ok", false); put("error", message) }

    private fun readRequest(input: InputStream): Request? {
        val head = ByteArrayOutputStream()
        while (head.size() < 16 * 1024) {
            val b = input.read()
            if (b < 0) return null
            head.write(b)
            val bytes = head.toByteArray()
            if (bytes.size >= 4 && bytes[bytes.size - 4] == '\r'.code.toByte() && bytes[bytes.size - 3] == '\n'.code.toByte() &&
                bytes[bytes.size - 2] == '\r'.code.toByte() && bytes[bytes.size - 1] == '\n'.code.toByte()) break
        }
        val lines = head.toString(Charsets.ISO_8859_1.name()).split("\r\n")
        val parts = lines.first().split(' ')
        if (parts.size < 3) return null
        val headers = lines.drop(1).mapNotNull { l ->
            val i = l.indexOf(':')
            if (i > 0) l.substring(0, i).trim().lowercase() to l.substring(i + 1).trim() else null
        }.toMap()
        val length = headers["content-length"]?.toIntOrNull()?.coerceIn(0, MAX_BODY) ?: 0
        val body = if (length > 0) {
            val buf = ByteArray(length)
            var got = 0
            while (got < length) {
                val n = input.read(buf, got, length - got)
                if (n < 0) break
                got += n
            }
            String(buf, 0, got, Charsets.UTF_8)
        } else ""
        return Request(parts[0].uppercase(), Uri.parse(parts[1]), headers, body)
    }

    private fun respond(out: OutputStream, code: Int, reason: String, json: JsonElement) {
        val bytes = json.toString().toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $code $reason\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(head.toByteArray(Charsets.ISO_8859_1))
        out.write(bytes)
        out.flush()
    }

    private fun log(line: String) { AppLog.d("assistant: $line") }

    private val LOCAL_ENTRIES = setOf(Api.LOCAL_FILES_ID, Api.DOWNLOADS_ID, Api.EPISODES_ID, Api.NEW_EPISODES_ID)
}

package com.music.spotui.data.preferences

import com.music.spotui.data.entity.SongsModel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

// The last session's queue (and the list it was played in, kept beside it) and the rule that decides who wins at launch, kept pure so they
// are tested without Android. The song itself lives in SongPlayer's "myspoti_last_track".

object LastSession {
    /** Where the saved session played: Spotify's own player, or the local player (an extension's stream, a download). */
    const val SOURCE_SPOTIFY = "spotify"
    const val SOURCE_LOCAL = "local"

    private const val MAX_QUEUE = 100
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** The songs of the session's queue as stored; capped so the preferences stay small. */
    fun encodeQueue(songs: List<SongsModel>): String =
        json.encodeToString(ListSerializer(SongsModel.serializer()), songs.take(MAX_QUEUE))

    /** The stored queue, empty when missing or unreadable. */
    fun decodeQueue(raw: String?): List<SongsModel> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString(ListSerializer(SongsModel.serializer()), raw) }.getOrDefault(emptyList())
    }

    /** The list a session played in, in its play order (track uris), kept to replay it at launch. */
    fun encodeOrder(uris: List<String>): String =
        json.encodeToString(ListSerializer(String.serializer()), uris)

    /** The stored play order, empty when missing or unreadable. */
    fun decodeOrder(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString(ListSerializer(String.serializer()), raw) }.getOrDefault(emptyList())
    }

    /**
     * [order] with the songs the user queued ([queued], "Play next" / "Add to queue") right after
     * the song at [at], as Spotify's queue shows them. The queued ones are taken from their old
     * place in the list, so a queued song of the list plays once.
     */
    fun withQueued(order: List<String>, at: Int, queued: List<String>): List<String> {
        if (at !in order.indices || queued.isEmpty()) return order
        val head = order.take(at + 1)
        val manual = queued.filter { it.isNotBlank() && it !in head }.distinct()
        if (manual.isEmpty()) return order
        return head + manual + order.drop(at + 1).filterNot { it in manual }
    }

    /**
     * The page's queue is the one of the list [order] from the song at [at]: the song playing is
     * that one and the songs after it are those of [order] after [at] (all of them, or the first
     * ones Spotify reports). False: the page reports another queue (another list, autoplay picks
     * in the list's place, the session restored with another order).
     */
    fun queueFollowsOrder(order: List<String>, at: Int, current: String?, nextUp: List<String>): Boolean {
        if (at !in order.indices) return true
        if (current != order[at]) return false
        val expected = order.drop(at + 1).filter { it.isNotBlank() }
        val next = nextUp.filter { it.isNotBlank() }
        if (expected.isEmpty()) return true
        if (next.isEmpty()) return false
        val shared = minOf(next.size, expected.size)
        return next.take(shared) == expected.take(shared)
    }

    /**
     * The saved queue of the song [trackId]: [songs] from that song on, once each. The page's queue
     * can still list the song before it, and a queue read just after a skip belongs to the song
     * left: that one holds no [trackId] and is not saved with it. Empty when it does not hold it.
     */
    fun queueFor(trackId: String, songs: List<SongsModel>): List<SongsModel> {
        val at = songs.indexOfFirst { it.spotifyTrackId == trackId }
        if (trackId.isBlank() || at < 0) return emptyList()
        return songs.drop(at).distinctBy { it.spotifyTrackId.ifBlank { it.url } }
    }

    /**
     * Spotify's state at launch is older than the session saved from the local player: it still
     * shows the song played before and must not replace it. A state stamped after the save
     * (another device played since) or one that plays is real and wins.
     */
    fun engineStateIsStale(savedSource: String, savedAtMs: Long, engineTimestampMs: Long, enginePaused: Boolean): Boolean =
        savedSource == SOURCE_LOCAL && enginePaused && engineTimestampMs <= savedAtMs
}

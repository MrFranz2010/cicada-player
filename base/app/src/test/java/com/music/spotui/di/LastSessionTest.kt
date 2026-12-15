package com.music.spotui.di

import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.preferences.LastSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LastSessionTest {
    private fun song(i: Int) = SongsModel(i, "t$i", "a", "s", "c", "local:u$i", spotifyTrackId = "id$i", durationMs = 1000)

    @Test fun queueRoundTrips() {
        val q = listOf(song(1), song(2))
        assertEquals(q, LastSession.decodeQueue(LastSession.encodeQueue(q)))
    }

    @Test fun queueIsCappedAndBadInputIsEmpty() {
        assertEquals(100, LastSession.decodeQueue(LastSession.encodeQueue((1..150).map(::song))).size)
        assertTrue(LastSession.decodeQueue("{broken").isEmpty())
        assertTrue(LastSession.decodeQueue(null).isEmpty())
    }

    @Test fun theSavedQueueStartsAtItsSongAndHoldsOnlyItsOwn() {
        val page = listOf(song(1), song(2), song(3), song(2))
        // The page's queue still lists the song before; once each, from the song on.
        assertEquals(listOf(song(2), song(3)), LastSession.queueFor("id2", page))
        // A queue read just after a skip belongs to the song left: not saved with the new one.
        assertTrue(LastSession.queueFor("id9", page).isEmpty())
        assertTrue(LastSession.queueFor("", page).isEmpty())
    }

    @Test fun orderRoundTripsAndBadInputIsEmpty() {
        val order = listOf("t1", "t2", "t3")
        assertEquals(order, LastSession.decodeOrder(LastSession.encodeOrder(order)))
        assertTrue(LastSession.decodeOrder("{broken").isEmpty())
        assertTrue(LastSession.decodeOrder(null).isEmpty())
    }

    @Test fun queuedSongsGoRightAfterTheSongPlayingOnce() {
        val order = listOf("t1", "t2", "t3", "t4")
        assertEquals(listOf("t1", "t2", "t4", "t3"), LastSession.withQueued(order, 1, listOf("t4")))
        assertEquals(order, LastSession.withQueued(order, 1, listOf("t3")))
        assertEquals(order, LastSession.withQueued(order, 1, emptyList()))
        assertEquals(order, LastSession.withQueued(order, 1, listOf("t1")))
    }

    @Test fun pageQueueFollowsTheSavedOrder() {
        val order = listOf("t1", "t2", "t3", "t4")
        // The same list from the song at 1: all of it, or the first songs Spotify reports.
        assertTrue(LastSession.queueFollowsOrder(order, 1, "t2", listOf("t3", "t4")))
        assertTrue(LastSession.queueFollowsOrder(order, 1, "t2", listOf("t3")))
        // Autoplay picks after the list's end are allowed; other songs in its place are not.
        assertTrue(LastSession.queueFollowsOrder(order, 1, "t2", listOf("t3", "t4", "other")))
        assertTrue(LastSession.queueFollowsOrder(order, 3, "t4", listOf("other")))
        assertFalse(LastSession.queueFollowsOrder(order, 1, "t2", listOf("t3", "other")))
        assertFalse(LastSession.queueFollowsOrder(order, 1, "t2", listOf("other", "t3")))
        // Another song, or no queue at all, is not the saved list.
        assertFalse(LastSession.queueFollowsOrder(order, 1, "t9", listOf("t3", "t4")))
        assertFalse(LastSession.queueFollowsOrder(order, 1, "t2", emptyList()))
    }

    @Test fun olderPausedEngineStateDoesNotReplaceLocalSession() {
        assertTrue(LastSession.engineStateIsStale(LastSession.SOURCE_LOCAL, 2000, 1000, true))
        assertFalse(LastSession.engineStateIsStale(LastSession.SOURCE_LOCAL, 2000, 3000, true))
        assertFalse(LastSession.engineStateIsStale(LastSession.SOURCE_LOCAL, 2000, 1000, false))
        assertFalse(LastSession.engineStateIsStale(LastSession.SOURCE_SPOTIFY, 2000, 1000, true))
    }
}

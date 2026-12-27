package com.music.spotui.di

import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.preferences.LastSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessDeathRestoreTest {
    private fun song(i: Int) = SongsModel(i, "t$i", "a", "s", "c", "local:u$i", spotifyTrackId = "id$i", durationMs = 1000)

    @Test fun aLocalSessionSavedAfterTheEngineStateIsNotReplacedByIt() {
        // The phone was killed while the local player played; on restart Spotify's page still shows
        // the previous song, paused, with an older timestamp: the saved local session wins.
        assertTrue(LastSession.engineStateIsStale(LastSession.SOURCE_LOCAL, 2000, 1000, true))
    }

    @Test fun aSavedQueueStartsAtTheCurrentTrackAndKeepsUpcomingSongs() {
        val page = listOf(song(1), song(2), song(3))
        assertEquals(listOf(song(2), song(3)), LastSession.queueFor("id2", page))
    }

    @Test fun aRestoredShuffledQueueKeepsTheQueuedSongsRightAfterTheCurrentOne() {
        val order = listOf("t1", "t2", "t3", "t4")
        // The queued song stays right after the one playing, even after a process death and restore.
        assertEquals(listOf("t1", "t2", "t4", "t3"), LastSession.withQueued(order, 1, listOf("t4")))
    }

    @Test fun aPartialPageReportStillMatchesTheSavedOrder() {
        val order = listOf("t1", "t2", "t3", "t4")
        // Spotify may report only the first songs after a restart; that still counts as the saved list.
        assertTrue(LastSession.queueFollowsOrder(order, 1, "t2", listOf("t3")))
        assertFalse(LastSession.queueFollowsOrder(order, 1, "t2", listOf("other")))
    }

    @Test fun aSavedQueueRoundTripsThroughProcessDeath() {
        val q = listOf(song(1), song(2), song(3))
        assertEquals(q, LastSession.decodeQueue(LastSession.encodeQueue(q)))
    }
}

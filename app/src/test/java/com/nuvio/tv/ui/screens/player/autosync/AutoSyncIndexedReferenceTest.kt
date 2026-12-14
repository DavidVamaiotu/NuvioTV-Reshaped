package com.nuvio.tv.ui.screens.player.autosync

import com.nuvio.tv.ui.screens.player.SubtitleSyncCue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoSyncIndexedReferenceTest {
    private fun index(): IndexedEmbeddedTimeline {
        val cues = List(600) { SubtitleSyncCue(it * 4000L, it * 4000L + 1500L, "Dialogue") }
        val track = ReferenceTrack("en", "en", cues, generation = -1)
        return IndexedEmbeddedTimeline(listOf(track), "test", 0, 0, 0)
    }

    @Test
    fun prefetchPreparesSingleTrackAndReusesActivityOnlyForSameIndex() = runBlocking {
        val original = index()
        var reads = 0
        val tracks = object : AbstractList<ReferenceTrack>() {
            override val size = original.tracks.size
            override fun get(index: Int): ReferenceTrack {
                reads++
                return original.tracks[index]
            }
        }
        val index = original.copy(tracks = tracks)
        AutomaticSubtitleSync.warmIndexedReferences(index)
        assertTrue(reads > 0)
        val readsAfterWarmup = reads
        val prepared = index.references.get()
        assertTrue(prepared.activities["en"] != null)
        assertSame(prepared, index.references.get())
        assertEquals(readsAfterWarmup, reads)
        assertNotSame(prepared, index.copy().references.get())
    }

    @Test
    fun concurrentRequestsSharePreparation() = runBlocking {
        val index = index()
        val results = List(8) { async { index.references.get() } }.awaitAll()
        results.forEach { assertSame(results.first(), it) }
    }
}

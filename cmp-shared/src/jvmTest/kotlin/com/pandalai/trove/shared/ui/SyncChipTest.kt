package com.pandalai.trove.shared.ui

import com.pandalai.trove.shared.data.SavedOps
import com.pandalai.trove.shared.data.saved
import com.siddharth.kmp.offlinesync.Op
import com.siddharth.kmp.offlinesync.OutboxEntry
import com.siddharth.kmp.offlinesync.OutboxStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncChipTest {
    private val repo = saved("a/alpha")

    private fun entry(
        name: String,
        kind: String,
        status: OutboxStatus = OutboxStatus.PENDING,
    ) = OutboxEntry(Op("op-$name-$kind", name, kind, 1, "", 0), status, null)

    @Test
    fun `no operations means on this device`() {
        assertEquals(SyncChipState.ON_DEVICE, syncChipFor(repo, emptyList()))
    }

    @Test
    fun `device only operations never make a repository wait`() {
        val entries = listOf(SavedOps.SAVE, SavedOps.SHELVE, SavedOps.NOTE, SavedOps.SNAPSHOT).map { entry("a/alpha", it) }
        assertEquals(SyncChipState.ON_DEVICE, syncChipFor(repo, entries))
    }

    @Test
    fun `a star in the queue waits for GitHub`() {
        assertEquals(SyncChipState.WAITING, syncChipFor(repo, listOf(entry("a/alpha", SavedOps.STAR))))
        assertEquals(SyncChipState.WAITING, syncChipFor(repo, listOf(entry("a/alpha", SavedOps.UNSTAR))))
    }

    @Test
    fun `a star the engine gave up on is set aside, and wins over a waiting one`() {
        val entries = listOf(entry("a/alpha", SavedOps.STAR), entry("a/alpha", SavedOps.UNSTAR, OutboxStatus.DEAD))
        assertEquals(SyncChipState.SET_ASIDE, syncChipFor(repo, entries))
    }

    @Test
    fun `another repositorys star is not this ones`() {
        assertEquals(SyncChipState.ON_DEVICE, syncChipFor(repo, listOf(entry("b/beta", SavedOps.STAR))))
    }
}

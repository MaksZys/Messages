package org.fossify.messages.helpers

import org.fossify.messages.models.SIMCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SimSelectorTest {
    // subscription ids intentionally differ from slot numbers and list positions
    private val sim1 = SIMCard(id = 1, subscriptionId = 11, label = "SIM 1 · Orange")
    private val sim2 = SIMCard(id = 2, subscriptionId = 22, label = "SIM 2 · Play")
    private val sim3 = SIMCard(id = 3, subscriptionId = 33, label = "SIM 3 · Plus")
    private val bothSims = listOf(sim1, sim2)

    private val store = FakeSimStore().apply { defaultSimId = sim1.subscriptionId }
    private val selector = SimSelector(store)

    // region default SIM

    @Test
    fun `thread uses the default SIM from settings, not the phone default`() {
        store.defaultSimId = sim2.subscriptionId

        assertEquals(sim2, resolve(MOM, phoneDefault = sim1.subscriptionId))
    }

    @Test
    fun `phone default is used until a default is picked in settings`() {
        store.defaultSimId = null

        assertEquals(sim2, resolve(MOM, phoneDefault = sim2.subscriptionId))
    }

    @Test
    fun `first SIM is used when neither the app nor the phone has a default`() {
        store.defaultSimId = null

        assertEquals(sim1, resolve(MOM))
    }

    @Test
    fun `new default is used in every thread not switched by hand`() {
        assertEquals(sim1, resolve(MOM))
        assertEquals(sim1, resolve(BOB))

        store.defaultSimId = sim2.subscriptionId

        assertEquals(sim2, resolve(MOM))
        assertEquals(sim2, resolve(BOB))
    }

    // endregion

    // region switching by hand in a thread

    @Test
    fun `thread remembers the SIM picked by hand after it is reopened`() {
        switch(MOM, sim2)

        val reopened = SimSelector(store).resolve(MOM, bothSims, NO_SIM)

        assertEquals(SimSelection(sim2), reopened)
    }

    @Test
    fun `switching SIM in one thread does not change other threads or the default`() {
        switch(MOM, sim2)

        assertEquals(sim1, resolve(BOB))
        assertEquals(sim1.subscriptionId, store.defaultSimId)
    }

    @Test
    fun `changing the default does not affect a thread switched by hand`() {
        switch(MOM, sim2)

        store.defaultSimId = sim3.subscriptionId

        assertEquals(sim2, resolve(MOM, cards = listOf(sim1, sim2, sim3)))
    }

    @Test
    fun `thread switched by hand keeps its SIM when the default moves to it and back`() {
        switch(MOM, sim2)

        store.defaultSimId = sim2.subscriptionId
        assertEquals(sim2, resolve(MOM))
        store.defaultSimId = sim1.subscriptionId

        assertEquals(sim2, resolve(MOM))
    }

    @Test
    fun `switching back to the default SIM makes the thread follow the default again`() {
        switch(MOM, sim2)
        switch(MOM, sim1)
        assertEquals(sim1, resolve(MOM))

        store.defaultSimId = sim2.subscriptionId

        assertEquals(sim2, resolve(MOM))
    }

    @Test
    fun `switched SIM survives when a temporary scheduled thread gets its real id`() {
        switch(TEMPORARY, sim2)

        selector.onThreadIdChanged(oldThreadId = TEMPORARY, newThreadId = MOM)

        assertEquals(sim2, resolve(MOM))
    }

    @Test
    fun `old thread id does not bring back a SIM that was moved to the new id`() {
        switch(TEMPORARY, sim2)
        selector.onThreadIdChanged(oldThreadId = TEMPORARY, newThreadId = MOM)
        switch(MOM, sim1)

        selector.onThreadIdChanged(oldThreadId = TEMPORARY, newThreadId = MOM)

        assertEquals(sim1, resolve(MOM))
    }

    @Test
    fun `thread id change to the same id keeps the switched SIM`() {
        switch(MOM, sim2)

        selector.onThreadIdChanged(oldThreadId = MOM, newThreadId = MOM)

        assertEquals(sim2, resolve(MOM))
    }

    @Test
    fun `thread id change without a switched SIM keeps the choice of the new thread`() {
        switch(MOM, sim2)

        selector.onThreadIdChanged(oldThreadId = TEMPORARY, newThreadId = MOM)

        assertEquals(sim2, resolve(MOM))
    }

    // endregion

    // region missing SIM

    @Test
    fun `missing SIM of a thread falls back to the default with a notice`() {
        switch(MOM, sim2)

        val selection = selector.resolve(MOM, listOf(sim1, sim3), NO_SIM)

        assertEquals(SimSelection(sim1, isThreadSimMissing = true), selection)
    }

    @Test
    fun `SIM of a thread is used again when it comes back`() {
        switch(MOM, sim2)
        resolve(MOM, cards = listOf(sim1, sim3))

        assertEquals(SimSelection(sim2), selector.resolve(MOM, bothSims, NO_SIM))
    }

    @Test
    fun `missing default SIM falls back to the phone default and is used again when it comes back`() {
        store.defaultSimId = sim2.subscriptionId

        assertEquals(sim3, resolve(MOM, cards = listOf(sim1, sim3), phoneDefault = sim3.subscriptionId))
        assertEquals(sim2, resolve(MOM, phoneDefault = sim1.subscriptionId))
    }

    // endregion

    // region phones without two active SIMs

    @Test
    fun `SIM options are shown only with two or more active SIMs`() {
        assertFalse(selector.shouldShowSimOptions(emptyList()))
        assertFalse(selector.shouldShowSimOptions(listOf(sim1)))
        assertTrue(selector.shouldShowSimOptions(bothSims))
        assertTrue(selector.shouldShowSimOptions(listOf(sim1, sim2, sim3)))
    }

    @Test
    fun `nothing is selected without an active SIM`() {
        assertNull(selector.resolve(MOM, emptyList(), NO_SIM))
    }

    @Test
    fun `the only active SIM is used without a notice`() {
        switch(MOM, sim2)

        assertEquals(SimSelection(sim1), selector.resolve(MOM, listOf(sim1), NO_SIM))
    }

    // endregion

    private fun resolve(threadId: Long, cards: List<SIMCard> = bothSims, phoneDefault: Int = NO_SIM) =
        selector.resolve(threadId, cards, phoneDefault)?.card

    private fun switch(threadId: Long, sim: SIMCard) =
        selector.onManualSwitch(threadId, sim.subscriptionId, bothSims, NO_SIM)

    private class FakeSimStore : SimStore {
        private val threadSims = HashMap<Long, Int>()

        override var defaultSimId: Int? = null
        override fun getThreadSimId(threadId: Long) = threadSims[threadId]
        override fun saveThreadSimId(threadId: Long, simId: Int?) {
            if (simId == null) threadSims.remove(threadId) else threadSims[threadId] = simId
        }
    }

    private companion object {
        const val NO_SIM = -1
        const val MOM = 1L
        const val BOB = 2L
        const val TEMPORARY = 999L
    }
}

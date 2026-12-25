package org.fossify.messages.helpers

import org.fossify.messages.models.SIMCard
import org.junit.Assert.assertEquals
import org.junit.Test

class BuildSimCardsTest {

    @Test
    fun `SIM number comes from the phone slot, not from the list order`() {
        val cards = buildSimCards(
            listOf(
                SimInfo(subscriptionId = 7, slotIndex = 1, displayName = "Play", carrierName = "Play"),
                SimInfo(subscriptionId = 9, slotIndex = 0, displayName = "Orange", carrierName = "Orange"),
            )
        )

        assertEquals(
            listOf(
                SIMCard(id = 1, subscriptionId = 9, label = "SIM 1 · Orange"),
                SIMCard(id = 2, subscriptionId = 7, label = "SIM 2 · Play"),
            ),
            cards
        )
    }

    @Test
    fun `label shows both the custom SIM name and the provider`() {
        assertEquals("SIM 1 · Work (Orange)", label(displayName = "Work", carrierName = "Orange"))
    }

    @Test
    fun `label does not repeat the SIM number or the provider`() {
        assertEquals("SIM 1 · Orange", label(displayName = "SIM 1", carrierName = "Orange"))
        assertEquals("SIM 1 · Orange", label(displayName = "SIM1", carrierName = "Orange"))
        assertEquals("SIM 1 · Orange", label(displayName = "orange", carrierName = "Orange"))
    }

    @Test
    fun `label works when the name or the provider is missing`() {
        assertEquals("SIM 1 · Orange", label(displayName = null, carrierName = "Orange"))
        assertEquals("SIM 1 · Work", label(displayName = "Work", carrierName = " "))
        assertEquals("SIM 1", label(displayName = "", carrierName = null))
    }

    @Test
    fun `two SIMs from the same provider have different labels`() {
        val labels = buildSimCards(
            listOf(
                SimInfo(subscriptionId = 1, slotIndex = 0, displayName = "Orange", carrierName = "Orange"),
                SimInfo(subscriptionId = 2, slotIndex = 1, displayName = "Orange", carrierName = "Orange"),
            )
        ).map { it.label }

        assertEquals(listOf("SIM 1 · Orange", "SIM 2 · Orange"), labels)
    }

    private fun label(displayName: String?, carrierName: String?) =
        buildSimCards(listOf(SimInfo(1, 0, displayName, carrierName))).single().label
}

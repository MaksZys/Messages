package org.fossify.messages.helpers

import org.fossify.messages.models.SIMCard

/** Persistent SIM choices. Implemented by [Config] in the app and by an in-memory fake in tests. */
interface SimStore {
    /** The default SIM picked in the app settings, null to follow the default SIM of the phone. */
    var defaultSimId: Int?

    /** The SIM picked by hand in a thread, null when the thread follows the default. */
    fun getThreadSimId(threadId: Long): Int?

    /** Pass null to make the thread follow the default again. */
    fun saveThreadSimId(threadId: Long, simId: Int?)
}

data class SimSelection(
    val card: SIMCard,
    val isThreadSimMissing: Boolean = false,
)

data class SimInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String?,
    val carrierName: String?,
)

/** A thread uses the default SIM unless another one was picked in it by hand. */
class SimSelector(private val store: SimStore) {

    fun shouldShowSimOptions(cards: List<SIMCard>): Boolean = cards.size > 1

    fun resolve(threadId: Long, cards: List<SIMCard>, phoneDefaultSimId: Int): SimSelection? {
        if (!shouldShowSimOptions(cards)) {
            return cards.firstOrNull()?.let { SimSelection(it) }
        }

        val threadSimId = store.getThreadSimId(threadId)
        val threadCard = cards.findBySimId(threadSimId)
        return SimSelection(
            card = threadCard ?: getDefaultCard(cards, phoneDefaultSimId),
            isThreadSimMissing = threadSimId != null && threadCard == null
        )
    }

    /** Switching back to the default SIM makes the thread follow the default again. */
    fun onManualSwitch(threadId: Long, simId: Int, cards: List<SIMCard>, phoneDefaultSimId: Int) {
        val isDefault = simId == getDefaultCard(cards, phoneDefaultSimId).subscriptionId
        store.saveThreadSimId(threadId, simId.takeUnless { isDefault })
    }

    /** A thread with only scheduled messages has a temporary id until the first message is sent. */
    fun onThreadIdChanged(oldThreadId: Long, newThreadId: Long) {
        if (oldThreadId == newThreadId) return
        val simId = store.getThreadSimId(oldThreadId) ?: return
        store.saveThreadSimId(newThreadId, simId)
        store.saveThreadSimId(oldThreadId, null)
    }

    private fun getDefaultCard(cards: List<SIMCard>, phoneDefaultSimId: Int): SIMCard {
        return cards.findBySimId(store.defaultSimId)
            ?: cards.findBySimId(phoneDefaultSimId)
            ?: cards.first()
    }

    private fun List<SIMCard>.findBySimId(simId: Int?) = firstOrNull { it.subscriptionId == simId }
}

/** SIM numbers match the slots of the phone. Android does not guarantee the order of its SIM list. */
fun buildSimCards(sims: List<SimInfo>): List<SIMCard> {
    return sims.sortedBy { it.slotIndex }.map { sim ->
        val number = sim.slotIndex + 1
        SIMCard(id = number, subscriptionId = sim.subscriptionId, label = buildSimLabel(number, sim))
    }
}

private fun buildSimLabel(number: Int, sim: SimInfo): String {
    val carrier = sim.carrierName?.trim().orEmpty()
    val name = sim.displayName?.trim().orEmpty()
    val isNameRedundant = name.equals(carrier, ignoreCase = true) ||
            name.replace(" ", "").equals("SIM$number", ignoreCase = true)

    val details = when {
        name.isEmpty() || isNameRedundant -> carrier
        carrier.isEmpty() -> name
        else -> "$name ($carrier)"
    }

    return if (details.isEmpty()) "SIM $number" else "SIM $number · $details"
}

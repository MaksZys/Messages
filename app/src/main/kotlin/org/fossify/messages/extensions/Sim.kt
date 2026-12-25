package org.fossify.messages.extensions

import android.annotation.SuppressLint
import android.content.Context
import android.telephony.SmsManager
import org.fossify.messages.helpers.SimInfo
import org.fossify.messages.helpers.SimSelection
import org.fossify.messages.helpers.SimSelector
import org.fossify.messages.helpers.buildSimCards
import org.fossify.messages.models.SIMCard

val Context.simSelector: SimSelector
    get() = SimSelector(config)

@SuppressLint("MissingPermission")
fun Context.getActiveSimCards(): List<SIMCard> {
    val subscriptions = try {
        subscriptionManagerCompat().activeSubscriptionInfoList.orEmpty()
    } catch (_: SecurityException) {
        emptyList()
    }

    return buildSimCards(
        subscriptions.map {
            SimInfo(
                subscriptionId = it.subscriptionId,
                slotIndex = it.simSlotIndex,
                displayName = it.displayName?.toString(),
                carrierName = it.carrierName?.toString()
            )
        }
    )
}

/** The SIM used for sending messages in the given thread, null when there is no active SIM. */
fun Context.getThreadSim(threadId: Long, cards: List<SIMCard> = getActiveSimCards()): SimSelection? {
    return simSelector.resolve(threadId, cards, SmsManager.getDefaultSmsSubscriptionId())
}

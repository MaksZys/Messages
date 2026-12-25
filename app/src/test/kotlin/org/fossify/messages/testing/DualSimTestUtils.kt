package org.fossify.messages.testing

import android.app.Application
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Looper
import android.telephony.SmsManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSubscriptionManager.SubscriptionInfoBuilder

// subscription ids intentionally differ from slot numbers and list positions
const val ORANGE_SIM_ID = 11
const val PLAY_SIM_ID = 22
const val ORANGE_LABEL = "SIM 1 · Orange"
const val PLAY_LABEL = "SIM 2 · Play"

private const val WAIT_TIMEOUT_MS = 10_000L
private const val WAIT_STEP_MS = 20L

val orangeSim: SubscriptionInfo = buildSubscription(ORANGE_SIM_ID, slot = 0, name = "Orange")
val playSim: SubscriptionInfo = buildSubscription(PLAY_SIM_ID, slot = 1, name = "Play")

private fun buildSubscription(id: Int, slot: Int, name: String): SubscriptionInfo {
    return SubscriptionInfoBuilder.newBuilder()
        .setId(id)
        .setSimSlotIndex(slot)
        .setDisplayName(name)
        .setCarrierName(name)
        .buildSubscriptionInfo()
}

fun Context.insertSims(vararg sims: SubscriptionInfo) {
    val manager = getSystemService(SubscriptionManager::class.java)
    shadowOf(manager).setActiveSubscriptionInfoList(sims.toList())
}

/** The app caches the last used SmsManager in a static field, which would leak between tests. */
fun resetSmsManagerCache() {
    Class.forName("org.fossify.messages.messaging.SmsManagerKt")
        .getDeclaredField("smsManagerInstance")
        .apply { isAccessible = true }
        .set(null, null)
}

/** The text of the last SMS sent without choosing a SIM, null when there was none. */
@Suppress("DEPRECATION")
fun getLastSmsSentWithoutSim(): String? {
    return shadowOf(SmsManager.getDefault()).lastSentMultipartTextMessageParams?.parts?.joinToString("")
}

/** The text of the last SMS handed over to the given SIM, null when there was none. */
@Suppress("DEPRECATION")
fun getLastSmsSentFrom(simId: Int): String? {
    val manager = SmsManager.getSmsManagerForSubscriptionId(simId)
    return shadowOf(manager).lastSentMultipartTextMessageParams?.parts?.joinToString("")
}

/** True when an MMS was handed over to the given SIM. */
@Suppress("DEPRECATION")
fun wasMmsSentFrom(simId: Int): Boolean {
    return shadowOf(SmsManager.getSmsManagerForSubscriptionId(simId)).lastSentMultimediaMessageParams != null
}

/** Runs the main thread until [condition] is met, the app does most of its work on plain background threads. */
fun waitUntil(what: String, condition: () -> Boolean) {
    val deadline = System.currentTimeMillis() + WAIT_TIMEOUT_MS
    while (true) {
        shadowOf(Looper.getMainLooper()).idle()
        if (condition()) return
        check(System.currentTimeMillis() < deadline) { "Timed out waiting for: $what" }
        Thread.sleep(WAIT_STEP_MS)
    }
}

/** Accepts messages like the telephony storage of a real phone, but only knows about one thread. */
class FakeTelephonyProvider : ContentProvider() {
    private var lastId = 0L

    override fun onCreate() = true
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri = ContentUris.withAppendedId(uri, ++lastId)
    override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<String>?) = 1
    override fun delete(uri: Uri, where: String?, args: Array<String>?) = 0
    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?,
    ): Cursor? {
        if (uri.lastPathSegment != "threadID") return null
        return MatrixCursor(arrayOf("_id")).apply { addRow(arrayOf(THREAD_ID)) }
    }

    companion object {
        const val THREAD_ID = 1L

        fun register() {
            listOf("sms", "mms", "mms-sms").forEach {
                Robolectric.buildContentProvider(FakeTelephonyProvider::class.java).create(it)
            }
        }
    }
}

fun Application.grantPhonePermissions() {
    shadowOf(this).grantPermissions(
        android.Manifest.permission.READ_PHONE_STATE,
        android.Manifest.permission.READ_SMS,
        android.Manifest.permission.SEND_SMS,
    )
}

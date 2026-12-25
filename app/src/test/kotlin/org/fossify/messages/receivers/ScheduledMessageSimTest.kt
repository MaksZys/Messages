package org.fossify.messages.receivers

import android.app.Application
import android.content.Intent
import android.provider.Telephony.Sms
import androidx.test.core.app.ApplicationProvider
import org.fossify.commons.models.PhoneNumber
import org.fossify.commons.models.SimpleContact
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.messagesDB
import org.fossify.messages.helpers.SCHEDULED_MESSAGE_ID
import org.fossify.messages.helpers.THREAD_ID
import org.fossify.messages.models.Message
import org.fossify.messages.models.MessageAttachment
import org.fossify.messages.testing.FakeTelephonyProvider
import org.fossify.messages.testing.ORANGE_SIM_ID
import org.fossify.messages.testing.PLAY_SIM_ID
import org.fossify.messages.testing.getLastSmsSentFrom
import org.fossify.messages.testing.grantPhonePermissions
import org.fossify.messages.testing.insertSims
import org.fossify.messages.testing.orangeSim
import org.fossify.messages.testing.playSim
import org.fossify.messages.testing.resetSmsManagerCache
import org.fossify.messages.testing.waitUntil
import org.fossify.messages.testing.wasMmsSentFrom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.concurrent.thread

/** Scheduled messages have to use the SIM that a normal message in the same thread would use at that moment. */
@RunWith(RobolectricTestRunner::class)
class ScheduledMessageSimTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun setUp() {
        resetSmsManagerCache()
        app.grantPhonePermissions()
        FakeTelephonyProvider.register()
        app.insertSims(orangeSim, playSim)
        app.config.defaultSimId = ORANGE_SIM_ID
    }

    @Test
    fun `scheduled message follows a default changed after scheduling`() {
        schedule(MOM_THREAD, simId = ORANGE_SIM_ID)
        app.config.defaultSimId = PLAY_SIM_ID

        sendScheduled(MOM_THREAD)

        assertSmsSentOnlyFrom(PLAY_SIM_ID)
    }

    @Test
    fun `scheduled message uses the SIM picked in the thread`() {
        schedule(MOM_THREAD, simId = ORANGE_SIM_ID)
        app.config.saveThreadSimId(MOM_THREAD, PLAY_SIM_ID)

        sendScheduled(MOM_THREAD)

        assertSmsSentOnlyFrom(PLAY_SIM_ID)
    }

    @Test
    fun `scheduled message uses the default SIM when the picked one is missing`() {
        schedule(MOM_THREAD, simId = MISSING_SIM_ID)
        app.config.saveThreadSimId(MOM_THREAD, MISSING_SIM_ID)

        sendScheduled(MOM_THREAD)

        assertSmsSentOnlyFrom(ORANGE_SIM_ID)
    }

    @Test
    fun `SIM picked in a temporary thread is used and kept in the real thread`() {
        schedule(TEMPORARY_THREAD, simId = PLAY_SIM_ID)
        app.config.saveThreadSimId(TEMPORARY_THREAD, PLAY_SIM_ID)

        sendScheduled(TEMPORARY_THREAD)

        assertSmsSentOnlyFrom(PLAY_SIM_ID)
        assertEquals(PLAY_SIM_ID, app.config.getThreadSimId(MOM_THREAD))
    }

    @Test
    fun `message is sent even if its thread got a real id after scheduling`() {
        schedule(MOM_THREAD, simId = ORANGE_SIM_ID)

        sendScheduled(threadIdFromAlarm = TEMPORARY_THREAD)

        assertSmsSentOnlyFrom(ORANGE_SIM_ID)
    }

    @Test
    fun `scheduled MMS follows the same rules`() {
        app.config.sendLongMessageMMS = true
        schedule(MOM_THREAD, simId = ORANGE_SIM_ID, text = "Long message ".repeat(50))
        app.config.defaultSimId = PLAY_SIM_ID

        sendScheduled(MOM_THREAD)

        waitUntil("MMS to be sent") { wasMmsSentFrom(PLAY_SIM_ID) || wasMmsSentFrom(ORANGE_SIM_ID) }
        assertFalse("sent from the wrong SIM", wasMmsSentFrom(ORANGE_SIM_ID))
    }

    private fun schedule(threadId: Long, simId: Int, text: String = TEXT) {
        val number = PhoneNumber(MOM_NUMBER, 0, "", MOM_NUMBER)
        val mom = SimpleContact(1, 1, "Mom", "", arrayListOf(number), ArrayList(), ArrayList())
        val message = Message(
            id = MESSAGE_ID,
            body = text,
            type = Sms.MESSAGE_TYPE_QUEUED,
            status = Sms.STATUS_NONE,
            participants = arrayListOf(mom),
            date = (System.currentTimeMillis() / 1000).toInt(),
            read = false,
            threadId = threadId,
            isMMS = false,
            attachment = MessageAttachment(MESSAGE_ID, text, arrayListOf()),
            senderPhoneNumber = "",
            senderName = "",
            senderPhotoUri = "",
            subscriptionId = simId,
            isScheduled = true
        )
        thread { app.messagesDB.insertOrUpdate(message) }.join()
    }

    private fun sendScheduled(threadIdFromAlarm: Long) {
        app.sendBroadcast(
            Intent(app, ScheduledMessageReceiver::class.java)
                .putExtra(THREAD_ID, threadIdFromAlarm)
                .putExtra(SCHEDULED_MESSAGE_ID, MESSAGE_ID)
        )
    }

    private fun assertSmsSentOnlyFrom(simId: Int) {
        val otherSimIds = listOf(ORANGE_SIM_ID, PLAY_SIM_ID, MISSING_SIM_ID) - simId
        waitUntil("SMS to be sent") { (otherSimIds + simId).any { getLastSmsSentFrom(it) != null } }
        otherSimIds.forEach { assertNull("sent from the wrong SIM", getLastSmsSentFrom(it)) }
        assertEquals(TEXT, getLastSmsSentFrom(simId))
    }

    private companion object {
        const val MOM_THREAD = FakeTelephonyProvider.THREAD_ID
        const val TEMPORARY_THREAD = 999L
        const val MISSING_SIM_ID = 99
        const val MESSAGE_ID = 500L
        const val MOM_NUMBER = "+48600000001"
        const val TEXT = "Hello"
    }
}

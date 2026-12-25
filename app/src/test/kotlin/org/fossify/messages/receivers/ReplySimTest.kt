package org.fossify.messages.receivers

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.core.app.RemoteInput
import androidx.test.core.app.ApplicationProvider
import org.fossify.messages.extensions.config
import org.fossify.messages.helpers.REPLY
import org.fossify.messages.helpers.THREAD_ID
import org.fossify.messages.helpers.THREAD_NUMBER
import org.fossify.messages.services.HeadlessSmsSendService
import org.fossify.messages.testing.FakeTelephonyProvider
import org.fossify.messages.testing.ORANGE_SIM_ID
import org.fossify.messages.testing.PLAY_SIM_ID
import org.fossify.messages.testing.getLastSmsSentFrom
import org.fossify.messages.testing.getLastSmsSentWithoutSim
import org.fossify.messages.testing.grantPhonePermissions
import org.fossify.messages.testing.insertSims
import org.fossify.messages.testing.orangeSim
import org.fossify.messages.testing.playSim
import org.fossify.messages.testing.resetSmsManagerCache
import org.fossify.messages.testing.waitUntil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** Replies sent without opening the thread have to use the same SIM as the thread. */
@RunWith(RobolectricTestRunner::class)
class ReplySimTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun setUp() {
        resetSmsManagerCache()
        app.grantPhonePermissions()
        FakeTelephonyProvider.register()
        app.insertSims(orangeSim, playSim)
    }

    @Test
    fun `notification reply uses the default SIM`() {
        app.config.defaultSimId = PLAY_SIM_ID

        replyFromNotification()

        assertSentOnlyFrom(PLAY_SIM_ID)
    }

    @Test
    fun `notification reply uses the SIM picked in the thread`() {
        app.config.defaultSimId = ORANGE_SIM_ID
        app.config.saveThreadSimId(MOM_THREAD, PLAY_SIM_ID)

        replyFromNotification()

        assertSentOnlyFrom(PLAY_SIM_ID)
    }

    @Test
    fun `SMS reply to a call uses the default SIM`() {
        app.config.defaultSimId = PLAY_SIM_ID

        val intent = Intent("android.intent.action.RESPOND_VIA_MESSAGE", Uri.parse("smsto:$MOM_NUMBER"))
            .putExtra(Intent.EXTRA_TEXT, TEXT)
        Robolectric.buildService(HeadlessSmsSendService::class.java, intent).create().startCommand(0, 1)

        assertSentOnlyFrom(PLAY_SIM_ID)
    }

    private fun replyFromNotification() {
        val intent = Intent(app, DirectReplyReceiver::class.java)
            .putExtra(THREAD_ID, MOM_THREAD)
            .putExtra(THREAD_NUMBER, MOM_NUMBER)
        val results = Bundle().apply { putCharSequence(REPLY, TEXT) }
        RemoteInput.addResultsToIntent(arrayOf(RemoteInput.Builder(REPLY).build()), intent, results)
        DirectReplyReceiver().onReceive(app, intent)
    }

    private fun assertSentOnlyFrom(simId: Int) {
        val otherSimId = if (simId == PLAY_SIM_ID) ORANGE_SIM_ID else PLAY_SIM_ID
        waitUntil("SMS to be sent") {
            getLastSmsSentFrom(simId) != null || getLastSmsSentFrom(otherSimId) != null ||
                    getLastSmsSentWithoutSim() != null
        }
        assertNull("sent without choosing a SIM", getLastSmsSentWithoutSim())
        assertNull("sent from the wrong SIM", getLastSmsSentFrom(otherSimId))
        assertEquals(TEXT, getLastSmsSentFrom(simId))
    }

    private companion object {
        const val MOM_THREAD = 1L
        const val MOM_NUMBER = "+48600000001"
        const val TEXT = "Hello"
    }
}

package org.fossify.messages.activities

import android.app.Application
import android.content.Intent
import android.graphics.Color
import android.os.Looper
import android.telephony.SubscriptionInfo
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.RadioButton
import android.widget.TextView
import androidx.core.view.descendants
import androidx.core.view.isVisible
import androidx.test.core.app.ApplicationProvider
import org.fossify.messages.R
import org.fossify.messages.extensions.config
import org.fossify.messages.helpers.THREAD_ID
import org.fossify.messages.helpers.THREAD_NUMBER
import org.fossify.messages.testing.FakeTelephonyProvider
import org.fossify.messages.testing.ORANGE_LABEL
import org.fossify.messages.testing.ORANGE_SIM_ID
import org.fossify.messages.testing.PLAY_LABEL
import org.fossify.messages.testing.PLAY_SIM_ID
import org.fossify.messages.testing.getLastSmsSentFrom
import org.fossify.messages.testing.grantPhonePermissions
import org.fossify.messages.testing.insertSims
import org.fossify.messages.testing.orangeSim
import org.fossify.messages.testing.playSim
import org.fossify.messages.testing.resetSmsManagerCache
import org.fossify.messages.testing.waitUntil
import org.fossify.messages.testing.wasMmsSentFrom
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
class ThreadSimBarTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var controller: ActivityController<ThreadActivity>
    private val activity get() = controller.get()

    private val bar get() = activity.findViewById<View>(R.id.thread_sim_bar)
    private val label get() = activity.findViewById<TextView>(R.id.thread_sim_bar_label).text.toString()
    private val notice get() = activity.findViewById<View>(R.id.thread_sim_bar_notice)

    @Before
    fun setUp() {
        resetSmsManagerCache()
        app.grantPhonePermissions()
        FakeTelephonyProvider.register()
        app.config.defaultSimId = ORANGE_SIM_ID
    }

    @After
    fun tearDown() {
        controller.pause().stop().destroy()
    }

    @Test
    fun `bar is hidden with one SIM`() {
        openThread(orangeSim)

        assertFalse(bar.isVisible)
    }

    @Test
    fun `bar is hidden without a SIM`() {
        openThread()

        assertFalse(bar.isVisible)
    }

    @Test
    fun `bar shows the number and the provider of the default SIM`() {
        openThread(orangeSim, playSim)

        assertTrue(bar.isVisible)
        assertEquals(ORANGE_LABEL, label)
        assertFalse(notice.isVisible)
        assertEquals("Sending from $ORANGE_LABEL", bar.contentDescription)
    }

    @Test
    fun `bar text stays readable after the app applies its text colors`() {
        app.config.textColor = Color.BLACK
        openThread(orangeSim, playSim)

        assertEquals(Color.WHITE, activity.findViewById<TextView>(R.id.thread_sim_bar_label).currentTextColor)
        assertEquals(Color.WHITE, activity.findViewById<TextView>(R.id.thread_sim_bar_change).currentTextColor)
    }

    @Test
    @Config(qualifiers = "pl")
    fun `bar is translated to Polish`() {
        openThread(orangeSim, playSim)

        assertEquals("Zmień", activity.findViewById<TextView>(R.id.thread_sim_bar_change).text.toString())
        assertEquals("Wysyłasz z karty $ORANGE_LABEL", bar.contentDescription)
    }

    @Test
    fun `tapping the bar does not switch the SIM by itself`() {
        openThread(orangeSim, playSim)

        bar.performClick()

        assertEquals(ORANGE_LABEL, label)
        assertNull(app.config.getThreadSimId(MOM_THREAD))
        assertEquals(listOf(ORANGE_LABEL, PLAY_LABEL), getDialogOptions().map { it.text.toString() })
        assertEquals(listOf(true, false), getDialogOptions().map { it.isChecked })
    }

    @Test
    fun `switching SIM gives feedback and is remembered only for this thread`() {
        openThread(orangeSim, playSim)
        val oldColor = bar.backgroundTintList

        switchTo(PLAY_LABEL)

        assertEquals(PLAY_LABEL, label)
        assertNotEquals(oldColor, bar.backgroundTintList)
        assertEquals("Now sending from $PLAY_LABEL", ShadowToast.getTextOfLatestToast())
        assertNotEquals("no vibration", -1, shadowOf(bar).lastHapticFeedbackPerformed())
        assertEquals(PLAY_SIM_ID, app.config.getThreadSimId(MOM_THREAD))
        assertEquals(ORANGE_SIM_ID, app.config.defaultSimId)
    }

    @Test
    fun `message is sent from the SIM shown in the bar`() {
        openThread(orangeSim, playSim)
        switchTo(PLAY_LABEL)

        sendMessage()

        waitUntil("SMS to be sent") { getLastSmsSentFrom(PLAY_SIM_ID) != null }
        assertNull(getLastSmsSentFrom(ORANGE_SIM_ID))
    }

    @Test
    fun `message is sent from the default SIM without any action`() {
        app.config.defaultSimId = PLAY_SIM_ID
        openThread(orangeSim, playSim)

        sendMessage()

        waitUntil("SMS to be sent") { getLastSmsSentFrom(PLAY_SIM_ID) != null }
        assertNull(getLastSmsSentFrom(ORANGE_SIM_ID))
    }

    @Test
    fun `MMS is sent from the default SIM without any action`() {
        app.config.sendLongMessageMMS = true
        openThread(orangeSim, playSim)

        sendMessage(LONG_TEXT)

        waitUntil("MMS to be sent") { wasMmsSentFrom(ORANGE_SIM_ID) }
        assertFalse(wasMmsSentFrom(PLAY_SIM_ID))
    }

    @Test
    fun `MMS is sent from the SIM shown in the bar`() {
        app.config.sendLongMessageMMS = true
        openThread(orangeSim, playSim)
        switchTo(PLAY_LABEL)

        sendMessage(LONG_TEXT)

        waitUntil("MMS to be sent") { wasMmsSentFrom(PLAY_SIM_ID) }
        assertFalse(wasMmsSentFrom(ORANGE_SIM_ID))
    }

    @Test
    fun `bar shows a notice when the SIM of the thread is missing`() {
        app.config.saveThreadSimId(MOM_THREAD, simId = 99)
        openThread(orangeSim, playSim)

        assertEquals(ORANGE_LABEL, label)
        assertTrue(notice.isVisible)

        switchTo(ORANGE_LABEL)
        assertFalse(notice.isVisible)
    }

    @Test
    fun `bar follows the new default after coming back from settings`() {
        openThread(orangeSim, playSim)
        controller.pause()

        app.config.defaultSimId = PLAY_SIM_ID
        controller.resume()

        assertEquals(PLAY_LABEL, label)
    }

    @Test
    fun `bar reacts when a SIM is removed and added in an open thread`() {
        openThread(orangeSim, playSim)
        switchTo(PLAY_LABEL)

        app.insertSims(orangeSim)
        waitUntil("bar to hide") { !bar.isVisible }

        app.insertSims(orangeSim, playSim)
        waitUntil("bar to show") { bar.isVisible }
        assertEquals(PLAY_LABEL, label)
    }

    private fun openThread(vararg sims: SubscriptionInfo) {
        app.insertSims(*sims)
        val intent = Intent(app, ThreadActivity::class.java)
            .putExtra(THREAD_ID, MOM_THREAD)
            .putExtra(THREAD_NUMBER, MOM_NUMBER)
        controller = Robolectric.buildActivity(ThreadActivity::class.java, intent).setup()
        waitUntil("thread to load") { activity.findViewById<TextView>(R.id.thread_send_message).hasOnClickListeners() }
    }

    private fun switchTo(simLabel: String) {
        bar.performClick()
        getDialogOptions().single { it.text.toString() == simLabel }.performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun getDialogOptions(): List<RadioButton> {
        val root = ShadowDialog.getLatestDialog().window!!.decorView as ViewGroup
        return root.descendants.filterIsInstance<RadioButton>().toList()
    }

    private fun sendMessage(text: String = "Hello") {
        activity.findViewById<EditText>(R.id.thread_type_message).setText(text)
        activity.findViewById<View>(R.id.thread_send_message).performClick()
    }

    private companion object {
        const val MOM_THREAD = FakeTelephonyProvider.THREAD_ID
        const val MOM_NUMBER = "+48600000001"
        val LONG_TEXT = "Long message ".repeat(50)
    }
}

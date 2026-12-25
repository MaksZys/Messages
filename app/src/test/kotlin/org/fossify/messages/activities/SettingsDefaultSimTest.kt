package org.fossify.messages.activities

import android.app.Application
import android.telephony.SubscriptionInfo
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.TextView
import androidx.core.view.descendants
import androidx.core.view.isVisible
import androidx.test.core.app.ApplicationProvider
import org.fossify.messages.R
import org.fossify.messages.extensions.config
import org.fossify.messages.testing.FakeTelephonyProvider
import org.fossify.messages.testing.ORANGE_LABEL
import org.fossify.messages.testing.PLAY_LABEL
import org.fossify.messages.testing.PLAY_SIM_ID
import org.fossify.messages.testing.grantPhonePermissions
import org.fossify.messages.testing.insertSims
import org.fossify.messages.testing.orangeSim
import org.fossify.messages.testing.playSim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
class SettingsDefaultSimTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var activity: SettingsActivity

    private val holder get() = activity.findViewById<View>(R.id.settings_default_sim_holder)
    private val value get() = activity.findViewById<TextView>(R.id.settings_default_sim).text.toString()

    @Before
    fun setUp() {
        app.grantPhonePermissions()
        FakeTelephonyProvider.register()
    }

    @Test
    fun `default SIM setting is hidden with one SIM`() {
        openSettings(orangeSim)

        assertFalse(holder.isVisible)
    }

    @Test
    fun `phone default is used until the user picks a SIM`() {
        openSettings(orangeSim, playSim)

        assertTrue(holder.isVisible)
        assertEquals("Same as phone", value)
    }

    @Test
    fun `default SIM can be picked and set back to the phone default`() {
        openSettings(orangeSim, playSim)

        holder.performClick()
        assertEquals(listOf("Same as phone", ORANGE_LABEL, PLAY_LABEL), getDialogOptions().map { it.text.toString() })
        pick(PLAY_LABEL)
        assertEquals(PLAY_SIM_ID, app.config.defaultSimId)
        assertEquals(PLAY_LABEL, value)

        holder.performClick()
        pick("Same as phone")
        assertNull(app.config.defaultSimId)
        assertEquals("Same as phone", value)
    }

    @Test
    fun `missing default SIM is reported and kept`() {
        app.config.defaultSimId = 99

        openSettings(orangeSim, playSim)

        assertEquals("Selected SIM is unavailable", value)
        assertEquals(99, app.config.defaultSimId)
    }

    private fun openSettings(vararg sims: SubscriptionInfo) {
        app.insertSims(*sims)
        activity = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
    }

    private fun pick(label: String) {
        getDialogOptions().single { it.text.toString() == label }.performClick()
    }

    private fun getDialogOptions(): List<RadioButton> {
        val root = ShadowDialog.getLatestDialog().window!!.decorView as ViewGroup
        return root.descendants.filterIsInstance<RadioButton>().toList()
    }
}

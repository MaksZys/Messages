package org.fossify.messages.activities

import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.RadioButton
import android.widget.TextView
import androidx.core.view.descendants
import androidx.test.core.app.ApplicationProvider
import org.fossify.messages.R
import org.fossify.messages.extensions.config
import org.fossify.messages.helpers.SIZE_EXTRA_LARGE
import org.fossify.messages.helpers.SIZE_LARGE
import org.fossify.messages.helpers.SIZE_NORMAL
import org.fossify.messages.helpers.THREAD_ID
import org.fossify.messages.helpers.THREAD_NUMBER
import org.fossify.messages.testing.FakeTelephonyProvider
import org.fossify.messages.testing.grantPhonePermissions
import org.fossify.messages.testing.insertSims
import org.fossify.messages.testing.orangeSim
import org.fossify.messages.testing.playSim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
class SizeSettingsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val phoneDensity = app.resources.displayMetrics.density

    @Before
    fun setUp() {
        app.grantPhonePermissions()
        FakeTelephonyProvider.register()
        app.insertSims(orangeSim, playSim)
    }

    @Test
    fun `nothing changes until the user picks another size`() {
        val thread = openThread().get()

        assertEquals(phoneDensity, thread.resources.displayMetrics.density, DELTA)
        assertEquals((48 * phoneDensity).toInt(), thread.messageField.height)
    }

    @Test
    fun `interface size makes texts and buttons bigger`() {
        val normal = openThread().get()
        app.config.interfaceSize = SIZE_LARGE
        val large = openThread().get()
        app.config.interfaceSize = SIZE_EXTRA_LARGE
        val extraLarge = openThread().get()

        val textSizes = listOf(normal, large, extraLarge).map { it.messageField.textSize }
        val buttonSizes = listOf(normal, large, extraLarge).map {
            it.findViewById<View>(R.id.thread_send_message).layoutParams.height
        }
        assertEquals(textSizes.distinct().sorted(), textSizes)
        assertEquals(buttonSizes.distinct().sorted(), buttonSizes)
        assertEquals(phoneDensity * 1.3f, extraLarge.resources.displayMetrics.density, DELTA)
    }

    @Test
    fun `interface size does not change the language or the font size of the phone`() {
        app.config.interfaceSize = SIZE_EXTRA_LARGE

        val configuration = openThread().get().resources.configuration

        assertEquals(app.resources.configuration.locales, configuration.locales)
        assertEquals(app.resources.configuration.fontScale, configuration.fontScale, DELTA)
        assertEquals(app.resources.configuration.orientation, configuration.orientation)
    }

    @Test
    fun `screens that are already open are recreated with the new size`() {
        val controller = openThread().pause().stop()
        val oldThread = controller.get()

        app.config.interfaceSize = SIZE_LARGE
        controller.start().resume()
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue("not recreated", oldThread.isDestroyed)
    }

    @Test
    fun `message field size makes the empty field taller`() {
        val heights = listOf(SIZE_NORMAL, SIZE_LARGE, SIZE_EXTRA_LARGE).map { size ->
            app.config.messageFieldSize = size
            openThread().get().messageField.height
        }

        assertEquals(heights.distinct().sorted(), heights)
    }

    @Test
    fun `both sizes can be picked in settings`() {
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()

        controller.get().pick(R.id.settings_message_field_size_holder, "Large")
        assertEquals(SIZE_LARGE, app.config.messageFieldSize)
        assertEquals("Large", controller.get().textOf(R.id.settings_message_field_size))

        controller.get().pick(R.id.settings_interface_size_holder, "Extra large")
        assertEquals(SIZE_EXTRA_LARGE, app.config.interfaceSize)
        val reopened = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        assertEquals("Extra large", reopened.textOf(R.id.settings_interface_size))
    }

    private val ThreadActivity.messageField get() = findViewById<EditText>(R.id.thread_type_message)

    private fun SettingsActivity.textOf(id: Int) = findViewById<TextView>(id).text.toString()

    private fun SettingsActivity.pick(holderId: Int, label: String) {
        findViewById<View>(holderId).performClick()
        val root = ShadowDialog.getLatestDialog().window!!.decorView as ViewGroup
        root.descendants.filterIsInstance<RadioButton>().single { it.text.toString() == label }.performClick()
    }

    private fun openThread(): ActivityController<ThreadActivity> {
        val intent = Intent(app, ThreadActivity::class.java)
            .putExtra(THREAD_ID, FakeTelephonyProvider.THREAD_ID)
            .putExtra(THREAD_NUMBER, "+48600000001")
        return Robolectric.buildActivity(ThreadActivity::class.java, intent).setup()
    }

    private companion object {
        const val DELTA = 0.02f
    }
}

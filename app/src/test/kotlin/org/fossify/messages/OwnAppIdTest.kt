package org.fossify.messages

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.TextView
import androidx.core.view.descendants
import android.view.ViewGroup
import androidx.test.core.app.ApplicationProvider
import org.fossify.commons.activities.CustomizationActivity
import org.fossify.messages.activities.SettingsActivity
import org.fossify.messages.extensions.config
import org.fossify.messages.testing.FakeTelephonyProvider
import org.fossify.messages.testing.grantPhonePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

/**
 * The shared Fossify library only trusts Fossify app ids and expects the launcher icons to be named after the app id.
 * Run with `-PAPP_ID=pl.example.messages` to check these with another app id.
 */
@RunWith(RobolectricTestRunner::class)
class OwnAppIdTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun setUp() {
        app.grantPhonePermissions()
        FakeTelephonyProvider.register()
    }

    @Test
    fun `app is not reported as fake`() {
        // the library shows the warning on every 100th launch
        app.config.appRunCount = 100

        Robolectric.buildActivity(SettingsActivity::class.java).setup()

        assertEquals(emptyList<String>(), getDialogTexts().filter { it.contains("fake", ignoreCase = true) })
    }

    @Test
    fun `colors can still be changed after many launches`() {
        app.config.appRunCount = 101
        val settings = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()

        settings.startCustomizationActivity()

        val opened = shadowOf(settings).nextStartedActivity
        assertEquals(CustomizationActivity::class.java.name, opened?.component?.className)

        val customization = Robolectric.buildActivity(CustomizationActivity::class.java, Intent(opened)).setup().get()
        customization.findViewById<android.view.View>(
            org.fossify.commons.R.id.customization_primary_color_holder
        ).performClick()
        assertTrue("color picker closed the screen", !customization.isFinishing)
    }

    @Test
    fun `every launcher icon color exists`() {
        val prefix = "${app.packageName.removeSuffix(".debug")}.activities.SplashActivity."
        val flags = PackageManager.GET_ACTIVITIES or PackageManager.MATCH_DISABLED_COMPONENTS
        val names = app.packageManager.getPackageInfo(app.packageName, flags).activities!!.map { it.name }

        assertEquals(ICON_COLORS_COUNT, names.count { it.startsWith(prefix) })
    }

    private fun getDialogTexts(): List<String> {
        return ShadowDialog.getShownDialogs().flatMap { dialog ->
            val root = dialog.window!!.decorView as ViewGroup
            root.descendants.filterIsInstance<TextView>().map { it.text.toString() }.toList()
        }
    }

    private companion object {
        const val ICON_COLORS_COUNT = 19
    }
}

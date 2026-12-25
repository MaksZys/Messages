package org.fossify.messages.activities

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.descendants
import androidx.test.core.app.ApplicationProvider
import org.fossify.commons.activities.FAQActivity
import org.fossify.commons.activities.LicenseActivity
import org.fossify.commons.extensions.appLaunched
import org.fossify.messages.R
import org.fossify.messages.extensions.config
import org.fossify.messages.testing.FakeTelephonyProvider
import org.fossify.messages.testing.grantPhonePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class AboutActivityTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun setUp() {
        app.grantPhonePermissions()
        FakeTelephonyProvider.register()
        ShadowDialog.reset()
    }

    @Test
    fun `about in the menu opens the screen of this app`() {
        val main = Robolectric.buildActivity(MainActivity::class.java).create().get()

        main.launchAbout()

        assertEquals(AboutActivity::class.java.name, main.lastStarted()?.component?.className)
    }

    @Test
    @Config(qualifiers = "en-rGB")
    fun `says it is an unofficial fork made for the default SIM`() {
        val text = openAbout().allText()

        assertContains(text, "unofficial, modified version of Fossify Messages")
        assertContains(text, "default SIM")
        assertContains(text, "not affiliated with")
        assertContains(text, "GNU General Public License")
    }

    @Test
    @Config(qualifiers = "pl")
    fun `says it is an unofficial fork in Polish`() {
        val text = openAbout().allText()

        assertContains(text, "nieoficjalna, zmodyfikowana wersja aplikacji Fossify Messages")
        assertContains(text, "domyślną kartą SIM")
        assertContains(text, "nie jest powiązana")
    }

    @Test
    fun `links lead to this app and credit the original one`() {
        val about = openAbout()

        assertEquals("https://github.com/MaksZys/Messages", about.clickAndGetUrl(R.id.about_source_code))
        assertEquals("https://github.com/MaksZys/Messages/issues", about.clickAndGetUrl(R.id.about_report_problem))
        assertEquals("https://github.com/FossifyOrg/Messages", about.clickAndGetUrl(R.id.about_original_app))
    }

    @Test
    fun `opens questions and library licenses`() {
        val about = openAbout()

        about.findViewById<View>(R.id.about_faq).performClick()
        assertEquals(FAQActivity::class.java.name, about.lastStarted()?.component?.className)

        about.findViewById<View>(R.id.about_libraries).performClick()
        assertEquals(LicenseActivity::class.java.name, about.lastStarted()?.component?.className)
    }

    @Test
    @Config(qualifiers = "en-rGB")
    fun `shows the privacy policy without internet`() {
        assertContains(openText(R.id.about_privacy_policy).allText(), "does not have access to the internet")
    }

    @Test
    @Config(qualifiers = "pl")
    fun `shows the privacy policy in Polish`() {
        assertContains(openText(R.id.about_privacy_policy).allText(), "nie ma dostępu do internetu")
    }

    @Test
    fun `shows the whole license of the app`() {
        val text = openText(R.id.about_license).allText()

        assertContains(text, File("../LICENSE").readText().trim())
    }

    @Test
    fun `published privacy policy is the same as the one in the app`() {
        val published = File("../PRIVACY.md").readLines().joinToString("\n") { it.trimStart('#', ' ') }

        listOf("src/main/res/raw/privacy_policy.txt", "src/main/res/raw-pl/privacy_policy.txt").forEach {
            assertContains(published, File(it).readText().trim())
        }
    }

    @Test
    fun `never asks to rate or donate to Fossify`() {
        val settings = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        app.config.supportPromptFirstLaunchTimestamp = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(DAYS_USED)

        repeat(2) { settings.appLaunched(app.packageName) }
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(ShadowDialog.getLatestDialog())
    }

    @Test
    fun `does not sell Fossify Thank You`() {
        assertFalse(app.resources.getBoolean(org.fossify.commons.R.bool.is_google_play_build))
        val text = Robolectric.buildActivity(SettingsActivity::class.java).setup().get().allText()
        assertFalse(text, text.contains("Thank You"))
    }

    private fun openAbout() = Robolectric.buildActivity(AboutActivity::class.java).setup().get()

    private fun openText(rowId: Int): Activity {
        val about = openAbout()
        about.findViewById<View>(rowId).performClick()
        val opened = about.lastStarted()
        assertEquals(TextActivity::class.java.name, opened?.component?.className)
        return Robolectric.buildActivity(TextActivity::class.java, opened).setup().get()
    }

    private fun Activity.clickAndGetUrl(rowId: Int): String? {
        findViewById<View>(rowId).performClick()
        // links are opened from a background thread
        val opened = generateSequence { lastStarted() ?: Thread.sleep(LINK_POLL_MS) }.take(LINK_POLLS)
            .filterIsInstance<Intent>()
            .firstOrNull()
        return opened?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString
    }

    private fun Activity.lastStarted(): Intent? = shadowOf(this).nextStartedActivity

    private fun Activity.allText(): String {
        return (window.decorView as ViewGroup).descendants.filterIsInstance<TextView>()
            .filter { it.isShown }
            .joinToString("\n") { it.text }
    }

    private fun assertContains(text: String, expected: String) {
        assertTrue("\"${expected.take(100)}\" not found in:\n${text.take(1000)}", text.contains(expected))
    }

    private companion object {
        const val DAYS_USED = 11L
        const val LINK_POLL_MS = 20L
        const val LINK_POLLS = 200
    }
}

package org.fossify.messages

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class AppNameTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    @Config(qualifiers = "pl")
    fun `app name on a Polish phone`() = assertAppName()

    @Test
    @Config(qualifiers = "en-rGB")
    fun `app name on a phone in another language`() = assertAppName()

    private fun assertAppName() {
        val launcherActivity = app.packageManager.getLaunchIntentForPackage(app.packageName)!!
            .resolveActivityInfo(app.packageManager, 0)

        assertEquals("Moje Wiadomości", app.applicationInfo.loadLabel(app.packageManager).toString())
        assertEquals("Moje Wiadomości", launcherActivity.loadLabel(app.packageManager).toString())
        assertEquals("Moje Wiadomości", app.getString(R.string.app_name))
    }
}

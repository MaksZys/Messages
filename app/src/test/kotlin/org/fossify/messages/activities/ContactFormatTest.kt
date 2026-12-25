package org.fossify.messages.activities

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.RadioButton
import android.widget.TextView
import androidx.core.view.descendants
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import org.fossify.messages.R
import org.fossify.messages.adapters.AttachmentsAdapter
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.deleteSmsDraft
import org.fossify.messages.extensions.getSmsDraft
import org.fossify.messages.extensions.saveSmsDraft
import org.fossify.messages.helpers.CONTACT_FORMAT_ASK
import org.fossify.messages.helpers.CONTACT_FORMAT_CARD
import org.fossify.messages.helpers.CONTACT_FORMAT_TEXT
import org.fossify.messages.helpers.PICK_CONTACT_INTENT
import org.fossify.messages.helpers.THREAD_ATTACHMENT_URI
import org.fossify.messages.helpers.THREAD_ATTACHMENT_URIS
import org.fossify.messages.helpers.THREAD_ID
import org.fossify.messages.helpers.THREAD_NUMBER
import org.fossify.messages.helpers.THREAD_TEXT
import org.fossify.messages.testing.FakeContactsProvider
import org.fossify.messages.testing.FakeSharedFilesProvider
import org.fossify.messages.testing.FakeTelephonyProvider
import org.fossify.messages.testing.ORANGE_SIM_ID
import org.fossify.messages.testing.getLastSmsSentFrom
import org.fossify.messages.testing.grantPhonePermissions
import org.fossify.messages.testing.insertSims
import org.fossify.messages.testing.orangeSim
import org.fossify.messages.testing.resetFileProviderCache
import org.fossify.messages.testing.resetSmsManagerCache
import org.fossify.messages.testing.waitUntil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
class ContactFormatTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun setUp() {
        resetSmsManagerCache()
        resetFileProviderCache()
        app.grantPhonePermissions()
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        FakeTelephonyProvider.register()
        FakeContactsProvider.register()
        FakeSharedFilesProvider.register()
        app.insertSims(orangeSim)
        // the database outlives a single test
        thread { app.deleteSmsDraft(THREAD) }.join()
    }

    @Test
    fun `contacts are sent as cards until the user picks text`() {
        val settings = openSettings()

        assertEquals(CONTACT_FORMAT_CARD, app.config.contactFormat)
        assertEquals("Contact card", settings.formatText)
    }

    @Test
    fun `format can be picked in settings and is remembered`() {
        val settings = openSettings()

        settings.pick("Text")
        assertEquals(CONTACT_FORMAT_TEXT, app.config.contactFormat)
        assertEquals("Text", settings.formatText)
        assertEquals("Text", openSettings().formatText)

        settings.pick("Ask every time")
        assertEquals(CONTACT_FORMAT_ASK, app.config.contactFormat)
        assertEquals("Ask every time", settings.formatText)

        settings.pick("Contact card")
        assertEquals(CONTACT_FORMAT_CARD, app.config.contactFormat)
        assertEquals("Contact card", settings.formatText)
    }

    @Test
    @Config(qualifiers = "pl")
    fun `setting is translated to Polish`() {
        val settings = openSettings()

        assertEquals("Wysyłaj kontakty jako", settings.textOf(R.id.settings_contact_format_label))
        settings.pick("Tekst")
        assertEquals("Tekst", settings.formatText)
        settings.pick("Pytaj za każdym razem")
        assertEquals("Pytaj za każdym razem", settings.formatText)
    }

    @Test
    fun `picked contact is attached as a card by default`() {
        val thread = openThread()

        thread.get().pickContact()

        waitUntil("card to be attached") { thread.get().attachments == listOf("text/x-vcard") }
        assertEquals("", thread.get().message)
    }

    @Test
    fun `picked contact is written as text and sent as SMS`() {
        app.config.contactFormat = CONTACT_FORMAT_TEXT
        val thread = openThread()

        thread.get().pickContact()
        waitUntil("contact to be written") { thread.get().message == JAN_TEXT }
        assertEquals(emptyList<String>(), thread.get().attachments)

        thread.get().findViewById<View>(R.id.thread_send_message).performClick()
        waitUntil("SMS to be sent") { getLastSmsSentFrom(ORANGE_SIM_ID) == JAN_TEXT }
    }

    @Test
    fun `picked contact is added below the message that is being written`() {
        app.config.contactFormat = CONTACT_FORMAT_TEXT
        val thread = openThread()
        thread.get().messageField.setText("Call him:")

        // the draft is saved when the contact picker opens and loaded back after the contact is delivered
        thread.pause().stop()
        waitUntil("draft to be saved") { getDraft() == "Call him:" }
        thread.get().pickContact()
        Thread.sleep(CONTACT_LOADING_MS)
        waitUntil("main thread") { true }
        thread.start().resume()

        waitUntil("contact to be written") { thread.get().message == "Call him:\n$JAN_TEXT" }
        assertStays("Call him:\n$JAN_TEXT", thread.get())
    }

    @Test
    fun `contact stays written once after leaving and opening the app again`() {
        app.config.contactFormat = CONTACT_FORMAT_TEXT
        val thread = openThread()
        thread.get().pickContact()
        waitUntil("contact to be written") { thread.get().message == JAN_TEXT }

        thread.pause().stop()
        waitUntil("draft to be saved") { getDraft() == JAN_TEXT }
        thread.start().resume()

        assertStays(JAN_TEXT, thread.get())
    }

    @Test
    fun `shared contact is attached as a card by default`() {
        val thread = openThread { putExtra(THREAD_ATTACHMENT_URI, sharedContact.toString()) }

        waitUntil("card to be attached") { thread.get().attachments == listOf("text/x-vcard") }
        assertEquals("", thread.get().message)
    }

    @Test
    fun `shared contact is written as text`() {
        app.config.contactFormat = CONTACT_FORMAT_TEXT

        val thread = openThread {
            putExtra(THREAD_TEXT, "Hi")
            putExtra(THREAD_ATTACHMENT_URI, sharedContact.toString())
        }

        waitUntil("contact to be written") { thread.get().message == "Hi\nEwa\n600000002" }
        assertEquals(emptyList<String>(), thread.get().attachments)
    }

    @Test
    fun `shared contact is not written twice when the screen is recreated`() {
        app.config.contactFormat = CONTACT_FORMAT_TEXT
        val thread = openThread { putExtra(THREAD_ATTACHMENT_URI, sharedContact.toString()) }
        waitUntil("contact to be written") { thread.get().message == "Ewa\n600000002" }

        thread.recreate()

        waitUntil("contact to be written") { thread.get().message == "Ewa\n600000002" }
        assertStays("Ewa\n600000002", thread.get())
    }

    @Test
    fun `shared contact does not replace a saved draft`() {
        app.config.contactFormat = CONTACT_FORMAT_TEXT
        thread { app.saveSmsDraft("My draft", THREAD) }.join()

        val thread = openThread { putExtra(THREAD_ATTACHMENT_URI, sharedContact.toString()) }

        waitUntil("contact to be written") { thread.get().message == "My draft\nEwa\n600000002" }
        assertStays("My draft\nEwa\n600000002", thread.get())
    }

    @Test
    fun `only contacts are turned into text when many files are shared`() {
        app.config.contactFormat = CONTACT_FORMAT_TEXT
        val document = FakeSharedFilesProvider.buildUri("Notes", type = "text/plain")

        val thread = openThread { putExtra(THREAD_ATTACHMENT_URIS, arrayListOf(sharedContact, document)) }

        waitUntil("contact to be written") { thread.get().message == "Ewa\n600000002" }
        assertEquals(listOf("text/plain"), thread.get().attachments)
    }

    @Test
    fun `contact that cannot be written as text is attached as a card`() {
        app.config.contactFormat = CONTACT_FORMAT_TEXT
        val address = FakeSharedFilesProvider.buildUri(buildCard("FN:Office", "ADR:;;Long 1;Warsaw;;;Poland"))

        val thread = openThread { putExtra(THREAD_ATTACHMENT_URI, address.toString()) }

        waitUntil("card to be attached") { thread.get().attachments == listOf("text/x-vcard") }
        assertEquals("", thread.get().message)
    }

    @Test
    fun `format of every picked contact can be chosen`() {
        app.config.contactFormat = CONTACT_FORMAT_ASK
        val thread = openThread()

        thread.get().pickContact()
        answer("Text")
        waitUntil("contact to be written") { thread.get().message == JAN_TEXT }
        assertEquals(emptyList<String>(), thread.get().attachments)

        thread.get().pickContact()
        answer("Contact card")
        waitUntil("card to be attached") { thread.get().attachments == listOf("text/x-vcard") }
        assertEquals(CONTACT_FORMAT_ASK, app.config.contactFormat)
    }

    @Test
    fun `nothing is added when the question is cancelled`() {
        app.config.contactFormat = CONTACT_FORMAT_ASK
        val thread = openThread()

        thread.get().pickContact()
        waitUntil("format question") { openQuestion != null }
        openQuestion!!.cancel()

        assertStays("", thread.get())
        assertEquals(emptyList<String>(), thread.get().attachments)
    }

    @Test
    fun `format is asked once when many contacts are shared`() {
        app.config.contactFormat = CONTACT_FORMAT_ASK
        val otherContact = FakeSharedFilesProvider.buildUri(buildCard("FN:Ola", "TEL:600000003"))

        val thread = openThread { putExtra(THREAD_ATTACHMENT_URIS, arrayListOf(sharedContact, otherContact)) }
        answer("Text")

        waitUntil("contacts to be written") {
            thread.get().message.split("\n").toSet() == setOf("Ewa", "600000002", "Ola", "600000003")
        }
        assertNull(openQuestion)
    }

    @Test
    fun `other shared files are attached even when the question is cancelled`() {
        app.config.contactFormat = CONTACT_FORMAT_ASK
        val document = FakeSharedFilesProvider.buildUri("Notes", type = "text/plain")

        val thread = openThread { putExtra(THREAD_ATTACHMENT_URIS, arrayListOf(sharedContact, document)) }
        waitUntil("format question") { openQuestion != null }
        openQuestion!!.cancel()

        waitUntil("document to be attached") { thread.get().attachments == listOf("text/plain") }
        assertStays("", thread.get())
    }

    @Test
    fun `format is not asked for files that are not contacts`() {
        app.config.contactFormat = CONTACT_FORMAT_ASK
        val document = FakeSharedFilesProvider.buildUri("Notes", type = "text/plain")

        val thread = openThread { putExtra(THREAD_ATTACHMENT_URI, document.toString()) }

        waitUntil("document to be attached") { thread.get().attachments == listOf("text/plain") }
        assertNull(openQuestion)
    }

    @Test
    fun `format is not asked again when the screen is recreated`() {
        app.config.contactFormat = CONTACT_FORMAT_ASK
        val thread = openThread { putExtra(THREAD_ATTACHMENT_URI, sharedContact.toString()) }
        answer("Text")
        waitUntil("contact to be written") { thread.get().message == "Ewa\n600000002" }

        thread.recreate()

        waitUntil("contact to be written") { thread.get().message == "Ewa\n600000002" }
        assertStays("Ewa\n600000002", thread.get())
        assertNull(openQuestion)
    }

    @Test
    fun `shared files keep their order`() {
        val document = FakeSharedFilesProvider.buildUri("Notes", type = "text/plain")

        val thread = openThread { putExtra(THREAD_ATTACHMENT_URIS, arrayListOf(sharedContact, document)) }

        waitUntil("files to be attached") { thread.get().attachments == listOf("text/x-vcard", "text/plain") }
    }

    private val sharedContact: Uri
        get() = FakeSharedFilesProvider.buildUri(buildCard("FN:Ewa", "TEL:600000002"))

    private fun buildCard(vararg lines: String): String {
        return listOf("BEGIN:VCARD", "VERSION:3.0", *lines, "END:VCARD").joinToString("\r\n")
    }

    private val ThreadActivity.messageField get() = findViewById<EditText>(R.id.thread_type_message)
    private val ThreadActivity.message get() = messageField.text.toString()
    private val ThreadActivity.attachments: List<String>
        get() {
            val adapter = findViewById<RecyclerView>(R.id.thread_attachments_recyclerview).adapter
            return (adapter as? AttachmentsAdapter)?.attachments.orEmpty().map { it.mimetype.lowercase() }
        }

    private fun ThreadActivity.pickContact() {
        val result = Intent().setData(FakeContactsProvider.CONTACT_URI)
        shadowOf(this).callOnActivityResult(PICK_CONTACT_INTENT, Activity.RESULT_OK, result)
    }

    private fun assertStays(text: String, activity: ThreadActivity) {
        Thread.sleep(CONTACT_LOADING_MS)
        waitUntil("main thread") { true }
        assertEquals(text, activity.message)
    }

    private fun getDraft(): String {
        var draft = ""
        thread { draft = app.getSmsDraft(THREAD) }.join()
        return draft
    }

    private fun openThread(extras: Intent.() -> Unit = {}): ActivityController<ThreadActivity> {
        val intent = Intent(app, ThreadActivity::class.java)
            .putExtra(THREAD_ID, THREAD)
            .putExtra(THREAD_NUMBER, "+48600000001")
            .apply(extras)
        return Robolectric.buildActivity(ThreadActivity::class.java, intent).setup()
    }

    private fun openSettings() = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()

    private val SettingsActivity.formatText get() = textOf(R.id.settings_contact_format)

    private fun SettingsActivity.textOf(id: Int) = findViewById<TextView>(id).text.toString()

    private fun SettingsActivity.pick(label: String) {
        findViewById<View>(R.id.settings_contact_format_holder).performClick()
        val root = ShadowDialog.getLatestDialog().window!!.decorView as ViewGroup
        root.descendants.filterIsInstance<RadioButton>().single { it.text.toString() == label }.performClick()
    }

    private val openQuestion get() = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }

    private fun answer(label: String) {
        waitUntil("format question") { openQuestion != null }
        val root = openQuestion!!.window!!.decorView as ViewGroup
        val options = root.descendants.filterIsInstance<RadioButton>().toList()
        assertEquals(listOf("Contact card", "Text"), options.map { it.text.toString() })
        assertEquals("nothing is preselected", 0, options.count { it.isChecked })
        options.single { it.text.toString() == label }.performClick()
        assertNull("question is still open", openQuestion)
    }

    private companion object {
        const val THREAD = FakeTelephonyProvider.THREAD_ID
        const val JAN_TEXT = "Jan Kowalski\n+48 600 000 007"
        const val CONTACT_LOADING_MS = 700L
    }
}

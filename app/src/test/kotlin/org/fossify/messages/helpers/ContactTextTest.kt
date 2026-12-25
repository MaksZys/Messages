package org.fossify.messages.helpers

import ezvcard.Ezvcard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ContactTextTest {
    @Test
    fun `text has the name, all numbers and all emails`() {
        val text = textOf(
            card("FN:Żaneta Kowalska", "TEL;CELL:+48 600 000 001", "TEL;WORK:22 123 45 67", "EMAIL:z@example.com")
        )

        assertEquals("Żaneta Kowalska\n+48 600 000 001\n22 123 45 67\nz@example.com", text)
    }

    @Test
    fun `private details are left out`() {
        val text = textOf(card("FN:Jan", "TEL:600000001", "NOTE:Alarm code 1234", "BDAY:1960-01-01"))

        assertEquals("Jan\n600000001", text)
    }

    @Test
    fun `the same number saved twice is sent once`() {
        val text = textOf(card("FN:Jan", "TEL;CELL:+48 600 000 001", "TEL;HOME:+48600000001"))

        assertEquals("Jan\n+48 600 000 001", text)
    }

    @Test
    fun `contact without a name is sent as a number only`() {
        assertEquals("600000001", textOf(card("TEL:600000001")))
        assertEquals("600000001", textOf(card("FN:600000001", "TEL:600000001")))
    }

    @Test
    fun `number saved as a link is supported`() {
        val text = textOf(card("FN:Jan", "TEL;VALUE=uri:tel:+48600000001", version = "4.0"))

        assertEquals("Jan\n+48600000001", text)
    }

    @Test
    fun `contacts are separated with an empty line`() {
        val text = textOf(card("FN:Jan", "TEL:600000001"), card("FN:Ewa", "TEL:600000002"))

        assertEquals("Jan\n600000001\n\nEwa\n600000002", text)
    }

    @Test
    fun `there is no text when it would lose a contact`() {
        assertNull(textOf())
        assertNull(textOf(card("FN:Jan")))
        assertNull(textOf(card("FN:Jan", "TEL:600000001"), card("FN:Ewa", "NOTE:No number")))
    }

    private fun textOf(vararg cards: String) = Ezvcard.parse(cards.joinToString("\r\n")).all().toContactText()

    private fun card(vararg lines: String, version: String = "3.0"): String {
        return listOf("BEGIN:VCARD", "VERSION:$version", *lines, "END:VCARD").joinToString("\r\n")
    }
}

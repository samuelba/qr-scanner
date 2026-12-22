package dev.samuelba.apps.core.domain.usecase

import dev.samuelba.apps.core.model.CodeContent
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.WifiSecurity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class ParseCodeContentUseCaseTest {

    private val parse = ParseCodeContentUseCase { ZoneId.of("Europe/Zurich") }

    @Test
    fun `plain text stays text`() {
        assertEquals(CodeContent.Text("Hello there"), parse("Hello there", CodeFormat.QR_CODE))
    }

    @Test
    fun `links are recognised and www gets a scheme`() {
        assertEquals(CodeContent.Url("https://example.com/a?b=1"), parse("https://example.com/a?b=1", CodeFormat.QR_CODE))
        assertEquals(CodeContent.Url("https://www.example.com"), parse("www.example.com", CodeFormat.QR_CODE))
    }

    @Test
    fun `wifi with escaped characters`() {
        val content = parse("WIFI:T:WPA;S:My\\;Net;P:p\\:ss;H:true;;", CodeFormat.QR_CODE)
        assertEquals(CodeContent.Wifi("My;Net", "p:ss", WifiSecurity.WPA, hidden = true), content)
    }

    @Test
    fun `open wifi network`() {
        val content = parse("WIFI:T:nopass;S:Cafe;;", CodeFormat.QR_CODE) as CodeContent.Wifi
        assertEquals(WifiSecurity.NONE, content.security)
        assertEquals("Cafe", content.ssid)
    }

    @Test
    fun `mailto with subject and body`() {
        val content = parse("mailto:hi@example.com?subject=Hello%20you&body=See+you", CodeFormat.QR_CODE)
        assertEquals(CodeContent.Email("hi@example.com", "Hello you", "See you"), content)
    }

    @Test
    fun `matmsg email`() {
        val content = parse("MATMSG:TO:a@b.c;SUB:Hi;BODY:Text;;", CodeFormat.QR_CODE)
        assertEquals(CodeContent.Email("a@b.c", "Hi", "Text"), content)
    }

    @Test
    fun `phone and sms`() {
        assertEquals(CodeContent.Phone("+41 79 123"), parse("tel:+41 79 123", CodeFormat.QR_CODE))
        assertEquals(CodeContent.Sms("+4179", "On my way"), parse("SMSTO:+4179:On my way", CodeFormat.QR_CODE))
        assertEquals(CodeContent.Sms("123", "Hi there"), parse("sms:123?body=Hi%20there", CodeFormat.QR_CODE))
    }

    @Test
    fun `geo location with query`() {
        assertEquals(
            CodeContent.Geo(47.3769, 8.5417, "Zurich"),
            parse("geo:47.3769,8.5417?q=Zurich", CodeFormat.QR_CODE),
        )
    }

    @Test
    fun `broken geo falls back to text`() {
        assertEquals(CodeContent.Text("geo:abc"), parse("geo:abc", CodeFormat.QR_CODE))
    }

    @Test
    fun `vcard contact`() {
        val vcard = """
            BEGIN:VCARD
            VERSION:3.0
            N:Doe;Jane;;;
            ORG:Acme Labs
            TEL;TYPE=CELL:+41 79 000
            TEL;TYPE=WORK:+41 44 000
            EMAIL:jane@example.com
            ADR;TYPE=WORK:;;Main St 1;Zurich;;8000;Switzerland
            URL:https://example.com
            END:VCARD
        """.trimIndent()
        val contact = parse(vcard, CodeFormat.QR_CODE) as CodeContent.Contact
        assertEquals("Jane Doe", contact.name)
        assertEquals("Acme Labs", contact.organization)
        assertEquals(listOf("+41 79 000", "+41 44 000"), contact.phones)
        assertEquals(listOf("jane@example.com"), contact.emails)
        assertEquals("Main St 1, Zurich, 8000, Switzerland", contact.address)
        assertEquals("https://example.com", contact.url)
    }

    @Test
    fun `mecard contact`() {
        val contact = parse("MECARD:N:Doe,John;TEL:123;EMAIL:j@d.com;;", CodeFormat.QR_CODE) as CodeContent.Contact
        assertEquals("John Doe", contact.name)
        assertEquals(listOf("123"), contact.phones)
        assertEquals(listOf("j@d.com"), contact.emails)
    }

    @Test
    fun `calendar event with dates`() {
        val event = parse(
            "BEGIN:VEVENT\nSUMMARY:Launch\nDTSTART:20270115T093000Z\nDTEND:20270115\nLOCATION:Studio\nEND:VEVENT",
            CodeFormat.QR_CODE,
        )
        assertEquals(CodeContent.Event("Launch", "2027-01-15 10:30", "2027-01-15", "Studio", ""), event)
    }

    @Test
    fun `event times follow their time zone`() {
        val event = parse(
            "BEGIN:VEVENT\nDTSTART;TZID=America/New_York:20270701T090000\nDTEND:20270701T183000\nEND:VEVENT",
            CodeFormat.QR_CODE,
        ) as CodeContent.Event
        assertEquals("2027-07-01 15:00", event.start)
        assertEquals("2027-07-01 18:30", event.end)
    }

    @Test
    fun `only the event's own fields are read, not its time zone block`() {
        val event = parse(
            listOf(
                "BEGIN:VCALENDAR",
                "BEGIN:VTIMEZONE",
                "TZID:Europe/Zurich",
                "BEGIN:DAYLIGHT",
                "DTSTART:19700329T020000",
                "END:DAYLIGHT",
                "END:VTIMEZONE",
                "BEGIN:VEVENT",
                "SUMMARY:Launch",
                "DTSTART;TZID=Europe/Zurich:20270115T093000",
                "END:VEVENT",
                "END:VCALENDAR",
            ).joinToString("\n"),
            CodeFormat.QR_CODE,
        ) as CodeContent.Event
        assertEquals("Launch", event.summary)
        assertEquals("2027-01-15 09:30", event.start)
    }

    @Test
    fun `an impossible event time is shown as written`() {
        val event = parse("BEGIN:VEVENT\nDTSTART:20271345T250000Z\nEND:VEVENT", CodeFormat.QR_CODE) as CodeContent.Event
        assertEquals("20271345T250000Z", event.start)
    }

    @Test
    fun `wpa3 networks are recognised`() {
        val content = parse("WIFI:T:SAE;S:Home;P:secret123;;", CodeFormat.QR_CODE) as CodeContent.Wifi
        assertEquals(WifiSecurity.WPA3, content.security)
    }

    @Test
    fun `numeric product codes become products`() {
        assertEquals(CodeContent.Product("4006381333931"), parse("4006381333931", CodeFormat.EAN_13))
        assertEquals(CodeContent.Text("4006381333931"), parse("4006381333931", CodeFormat.CODE_128))
    }
}

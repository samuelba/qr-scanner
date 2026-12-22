package dev.samuelba.apps.core.domain.usecase

import dev.samuelba.apps.core.model.CodeContent
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.WifiSecurity
import org.junit.Assert.assertEquals
import org.junit.Test

class BuildQrPayloadUseCaseTest {

    private val build = BuildQrPayloadUseCase()
    private val parse = ParseCodeContentUseCase()

    @Test
    fun `text is kept exactly`() {
        assertEquals("Hello\nworld", build(QrDraft.Text("Hello\nworld")))
    }

    @Test
    fun `links get https when no scheme is given`() {
        assertEquals("https://example.com", build(QrDraft.Link("example.com")))
        assertEquals("http://x.y", build(QrDraft.Link("http://x.y")))
        assertEquals("", build(QrDraft.Link("   ")))
    }

    @Test
    fun `wifi payload escapes and round trips`() {
        val draft = QrDraft.Wifi(ssid = "Home;Net", password = "a:b,c", security = WifiSecurity.WPA, hidden = true)
        val payload = build(draft)
        assertEquals("WIFI:T:WPA;S:Home\\;Net;P:a\\:b\\,c;H:true;;", payload)
        assertEquals(
            CodeContent.Wifi("Home;Net", "a:b,c", WifiSecurity.WPA, hidden = true),
            parse(payload, CodeFormat.QR_CODE),
        )
    }

    @Test
    fun `wpa3 wifi round trips as SAE`() {
        val payload = build(QrDraft.Wifi("Home", "secret123", WifiSecurity.WPA3))
        assertEquals("WIFI:T:SAE;S:Home;P:secret123;;", payload)
        assertEquals(CodeContent.Wifi("Home", "secret123", WifiSecurity.WPA3, hidden = false), parse(payload, CodeFormat.QR_CODE))
    }

    @Test
    fun `open wifi leaves out the password`() {
        assertEquals("WIFI:T:nopass;S:Cafe;;", build(QrDraft.Wifi("Cafe", "ignored", WifiSecurity.NONE)))
    }

    @Test
    fun `email round trips through mailto`() {
        val payload = build(QrDraft.Email("hi@example.com", "Hello you", "A+B"))
        assertEquals("mailto:hi@example.com?subject=Hello%20you&body=A%2BB", payload)
        assertEquals(CodeContent.Email("hi@example.com", "Hello you", "A+B"), parse(payload, CodeFormat.QR_CODE))
    }

    @Test
    fun `phone and sms`() {
        assertEquals("tel:+4179123", build(QrDraft.Phone("+41 79 123")))
        assertEquals("SMSTO:+4179:Hi", build(QrDraft.Sms("+41 79", "Hi")))
        assertEquals("", build(QrDraft.Phone("  ")))
    }

    @Test
    fun `contact becomes a vcard that parses back`() {
        val payload = build(QrDraft.Contact(name = "Jane Doe", phone = "+41 79", email = "j@g.app"))
        val contact = parse(payload, CodeFormat.QR_CODE) as CodeContent.Contact
        assertEquals("Jane Doe", contact.name)
        assertEquals(listOf("+41 79"), contact.phones)
        assertEquals(listOf("j@g.app"), contact.emails)
        assertEquals("", build(QrDraft.Contact()))
    }
}

package dev.samuelba.apps.core.domain.usecase

import dev.samuelba.apps.core.model.WifiSecurity
import java.net.URLEncoder
import javax.inject.Inject

sealed interface QrDraft {
    data class Text(val text: String = "") : QrDraft

    data class Link(val url: String = "") : QrDraft

    data class Wifi(
        val ssid: String = "",
        val password: String = "",
        val security: WifiSecurity = WifiSecurity.WPA,
        val hidden: Boolean = false,
    ) : QrDraft

    data class Email(val address: String = "", val subject: String = "", val body: String = "") : QrDraft

    data class Phone(val number: String = "") : QrDraft

    data class Sms(val number: String = "", val message: String = "") : QrDraft

    data class Contact(
        val name: String = "",
        val phone: String = "",
        val email: String = "",
        val organization: String = "",
        val url: String = "",
    ) : QrDraft
}

class BuildQrPayloadUseCase @Inject constructor() {

    operator fun invoke(draft: QrDraft): String = when (draft) {
        is QrDraft.Text -> draft.text
        is QrDraft.Link -> link(draft.url.trim())
        is QrDraft.Wifi -> wifi(draft)
        is QrDraft.Email -> email(draft)
        is QrDraft.Phone -> draft.number.filterNot(Char::isWhitespace).let { if (it.isEmpty()) "" else "tel:$it" }
        is QrDraft.Sms -> sms(draft)
        is QrDraft.Contact -> contact(draft)
    }

    private fun link(url: String): String = when {
        url.isEmpty() -> ""
        SCHEME.containsMatchIn(url) -> url
        else -> "https://$url"
    }

    private fun wifi(draft: QrDraft.Wifi): String {
        if (draft.ssid.isEmpty()) return ""
        val type = when (draft.security) {
            WifiSecurity.WPA -> "WPA"
            WifiSecurity.WPA3 -> "SAE"
            WifiSecurity.WEP -> "WEP"
            WifiSecurity.NONE -> "nopass"
        }
        return buildString {
            append("WIFI:T:").append(type).append(';')
            append("S:").append(escape(draft.ssid)).append(';')
            if (draft.security != WifiSecurity.NONE && draft.password.isNotEmpty()) {
                append("P:").append(escape(draft.password)).append(';')
            }
            if (draft.hidden) append("H:true;")
            append(';')
        }
    }

    private fun email(draft: QrDraft.Email): String {
        val address = draft.address.trim()
        if (address.isEmpty()) return ""
        val params = listOfNotNull(
            draft.subject.takeIf(String::isNotEmpty)?.let { "subject=${encode(it)}" },
            draft.body.takeIf(String::isNotEmpty)?.let { "body=${encode(it)}" },
        )
        return if (params.isEmpty()) "mailto:$address" else "mailto:$address?${params.joinToString("&")}"
    }

    private fun sms(draft: QrDraft.Sms): String {
        val number = draft.number.filterNot(Char::isWhitespace)
        if (number.isEmpty()) return ""
        return "SMSTO:$number:${draft.message}"
    }

    private fun contact(draft: QrDraft.Contact): String {
        val fields = listOf(
            "FN" to draft.name,
            "ORG" to draft.organization,
            "TEL" to draft.phone,
            "EMAIL" to draft.email,
            "URL" to draft.url,
        ).filter { it.second.isNotBlank() }
        if (fields.isEmpty()) return ""
        return buildList {
            add("BEGIN:VCARD")
            add("VERSION:3.0")
            fields.forEach { (key, value) -> add("$key:${value.trim()}") }
            add("END:VCARD")
        }.joinToString("\n")
    }

    private fun escape(value: String): String = value.replace(Regex("""([\\;,:"])"""), """\\$1""")

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private companion object {
        val SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
    }
}

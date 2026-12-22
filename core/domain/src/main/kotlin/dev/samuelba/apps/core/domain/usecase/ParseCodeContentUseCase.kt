package dev.samuelba.apps.core.domain.usecase

import dev.samuelba.apps.core.model.CodeContent
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.WifiSecurity
import java.net.URLDecoder
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

class ParseCodeContentUseCase internal constructor(private val zone: () -> ZoneId) {

    @Inject
    constructor() : this(ZoneId::systemDefault)

    operator fun invoke(raw: String, format: CodeFormat): CodeContent {
        val value = raw.trim()
        if (format.isProductCode && value.isNotEmpty() && value.all(Char::isDigit)) {
            return CodeContent.Product(value)
        }
        val upper = value.uppercase()
        return when {
            upper.startsWith("WIFI:") -> parseWifi(value.substring(5))
            upper.startsWith("MAILTO:") -> parseMailto(value.substring(7))
            upper.startsWith("MATMSG:") -> parseMatmsg(value.substring(7))
            upper.startsWith("TEL:") -> CodeContent.Phone(value.substring(4).trim())
            upper.startsWith("SMSTO:") -> parseSms(value.substring(6))
            upper.startsWith("SMS:") -> parseSms(value.substring(4))
            upper.startsWith("GEO:") -> parseGeo(value.substring(4)) ?: CodeContent.Text(raw)
            upper.startsWith("BEGIN:VCARD") -> parseVCard(value)
            upper.startsWith("MECARD:") -> parseMeCard(value.substring(7))
            upper.contains("BEGIN:VEVENT") -> parseEvent(value)
            upper.startsWith("URLTO:") -> CodeContent.Url(normalizeUrl(value.substring(6)))
            URL_PATTERN.matches(value) -> CodeContent.Url(normalizeUrl(value))
            else -> CodeContent.Text(raw)
        }
    }

    private fun parseWifi(body: String): CodeContent {
        val fields = splitEscapedEntries(body).toMap()
        val security = when (fields["T"]?.uppercase()) {
            "WEP" -> WifiSecurity.WEP
            "SAE", "WPA3" -> WifiSecurity.WPA3
            null, "", "NOPASS", "NONE" -> WifiSecurity.NONE
            else -> WifiSecurity.WPA
        }
        return CodeContent.Wifi(
            ssid = fields["S"].orEmpty(),
            password = fields["P"].orEmpty(),
            security = security,
            hidden = fields["H"].equals("true", ignoreCase = true),
        )
    }

    private fun parseMailto(body: String): CodeContent {
        val params = queryParams(body.substringAfter('?', ""))
        return CodeContent.Email(
            address = decode(body.substringBefore('?')),
            subject = params["subject"].orEmpty(),
            body = params["body"].orEmpty(),
        )
    }

    private fun parseMatmsg(body: String): CodeContent {
        val fields = splitEscapedEntries(body).toMap()
        return CodeContent.Email(
            address = fields["TO"].orEmpty(),
            subject = fields["SUB"].orEmpty(),
            body = fields["BODY"].orEmpty(),
        )
    }

    private fun parseSms(body: String): CodeContent {
        if (body.contains('?')) {
            val params = queryParams(body.substringAfter('?'))
            return CodeContent.Sms(body.substringBefore('?'), params["body"].orEmpty())
        }
        return CodeContent.Sms(body.substringBefore(':'), body.substringAfter(':', ""))
    }

    private fun parseGeo(body: String): CodeContent? {
        val coordinates = body.substringBefore('?').split(',')
        val latitude = coordinates.getOrNull(0)?.trim()?.toDoubleOrNull() ?: return null
        val longitude = coordinates.getOrNull(1)?.trim()?.toDoubleOrNull() ?: return null
        val query = queryParams(body.substringAfter('?', ""))["q"].orEmpty()
        return CodeContent.Geo(latitude, longitude, query)
    }

    private fun parseMeCard(body: String): CodeContent {
        val entries = splitEscapedEntries(body)
        val rawName = entries.valueOf("N")
        val name = rawName.split(',').map(String::trim).filter(String::isNotEmpty).reversed().joinToString(" ")
        return CodeContent.Contact(
            name = name,
            organization = entries.valueOf("ORG"),
            phones = entries.filter { it.first == "TEL" }.map { it.second },
            emails = entries.filter { it.first == "EMAIL" }.map { it.second },
            address = entries.valueOf("ADR"),
            url = entries.valueOf("URL"),
        )
    }

    private fun parseVCard(value: String): CodeContent {
        val lines = icsLines(value)
        val structuredName = lines.text("N").split(';').let { parts ->
            listOfNotNull(parts.getOrNull(1), parts.getOrNull(0)).filter(String::isNotBlank).joinToString(" ")
        }
        return CodeContent.Contact(
            name = lines.text("FN").ifBlank { structuredName },
            organization = lines.text("ORG").replace(';', ' ').trim(),
            phones = lines.filter { it.name == "TEL" }.map { it.value },
            emails = lines.filter { it.name == "EMAIL" }.map { it.value },
            address = lines.text("ADR").split(';').map(String::trim).filter(String::isNotEmpty).joinToString(", "),
            url = lines.text("URL"),
        )
    }

    private fun parseEvent(value: String): CodeContent {
        val lines = icsLines(value)
            .dropWhile { !(it.name == "BEGIN" && it.value.equals("VEVENT", ignoreCase = true)) }
            .takeWhile { !(it.name == "END" && it.value.equals("VEVENT", ignoreCase = true)) }
        return CodeContent.Event(
            summary = lines.text("SUMMARY"),
            start = formatIcsDate(lines.property("DTSTART")),
            end = formatIcsDate(lines.property("DTEND")),
            location = lines.text("LOCATION"),
            description = lines.text("DESCRIPTION").replace("\\n", "\n").replace("\\,", ","),
        )
    }

    private data class IcsProperty(val name: String, val params: Map<String, String>, val value: String)

    private fun icsLines(value: String): List<IcsProperty> =
        value.replace("\r\n", "\n")
            .replace(Regex("\n[ \t]"), "")
            .lines()
            .filter { it.contains(':') }
            .map { line ->
                val head = line.substringBefore(':').split(';')
                IcsProperty(
                    name = head.first().uppercase().trim(),
                    params = head.drop(1)
                        .filter { it.contains('=') }
                        .associate { it.substringBefore('=').uppercase().trim() to it.substringAfter('=').trim('"', ' ') },
                    value = line.substringAfter(':').trim(),
                )
            }

    /** Formats an iCalendar date as `yyyy-MM-dd` or, with a time, as local `yyyy-MM-dd HH:mm`. */
    private fun formatIcsDate(property: IcsProperty?): String {
        val value = property?.value ?: return ""
        val match = ICS_DATE.matchEntire(value) ?: return value
        val (year, month, day, hour, minute, second, utc) = match.destructured
        if (hour.isEmpty()) return "$year-$month-$day"
        val time = runCatching {
            LocalDateTime.of(year.toInt(), month.toInt(), day.toInt(), hour.toInt(), minute.toInt(), second.ifEmpty { "0" }.toInt())
        }.getOrNull() ?: return value
        val sourceZone = if (utc.isNotEmpty()) ZoneOffset.UTC else property.params["TZID"]?.let(::zoneOrNull)
        val local = sourceZone?.let { time.atZone(it).withZoneSameInstant(zone()).toLocalDateTime() } ?: time
        return local.format(ICS_OUTPUT)
    }

    private fun zoneOrNull(id: String): ZoneId? = runCatching { ZoneId.of(id) }.getOrNull()

    private fun normalizeUrl(value: String): String {
        val trimmed = value.trim()
        return if (trimmed.startsWith("www.", ignoreCase = true)) "https://$trimmed" else trimmed
    }

    private fun splitEscapedEntries(body: String): List<Pair<String, String>> {
        val entries = mutableListOf<Pair<String, String>>()
        val key = StringBuilder()
        val value = StringBuilder()
        var inValue = false
        var escaped = false
        for (char in body) {
            val target = if (inValue) value else key
            when {
                escaped -> {
                    target.append(char)
                    escaped = false
                }
                char == '\\' -> escaped = true
                char == ';' -> {
                    if (inValue) entries += key.toString().trim().uppercase() to value.toString()
                    key.clear()
                    value.clear()
                    inValue = false
                }
                char == ':' && !inValue -> inValue = true
                else -> target.append(char)
            }
        }
        if (inValue) entries += key.toString().trim().uppercase() to value.toString()
        return entries
    }

    private fun queryParams(query: String): Map<String, String> =
        query.split('&')
            .filter { it.contains('=') }
            .associate { it.substringBefore('=').lowercase() to decode(it.substringAfter('=')) }

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrDefault(value)

    private fun List<Pair<String, String>>.valueOf(key: String): String =
        firstOrNull { it.first == key }?.second.orEmpty()

    private fun List<IcsProperty>.property(name: String): IcsProperty? = firstOrNull { it.name == name }

    private fun List<IcsProperty>.text(name: String): String = property(name)?.value.orEmpty()

    private companion object {
        val URL_PATTERN = Regex("^(https?://|www\\.)\\S+$", RegexOption.IGNORE_CASE)
        val ICS_DATE = Regex("^(\\d{4})(\\d{2})(\\d{2})(?:T(\\d{2})(\\d{2})(\\d{2})?([Zz]?))?$")
        val ICS_OUTPUT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)
    }
}

package dev.samuelba.apps.core.model

enum class WifiSecurity { WPA, WPA3, WEP, NONE }

sealed interface CodeContent {
    data class Text(val text: String) : CodeContent

    data class Url(val url: String) : CodeContent

    data class Wifi(
        val ssid: String,
        val password: String,
        val security: WifiSecurity,
        val hidden: Boolean,
    ) : CodeContent

    data class Email(val address: String, val subject: String, val body: String) : CodeContent

    data class Phone(val number: String) : CodeContent

    data class Sms(val number: String, val message: String) : CodeContent

    data class Geo(val latitude: Double, val longitude: Double, val query: String) : CodeContent

    data class Contact(
        val name: String,
        val organization: String,
        val phones: List<String>,
        val emails: List<String>,
        val address: String,
        val url: String,
    ) : CodeContent

    data class Event(
        val summary: String,
        val start: String,
        val end: String,
        val location: String,
        val description: String,
    ) : CodeContent

    data class Product(val code: String) : CodeContent
}

package dev.samuelba.apps.feature.result

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.net.toUri
import dev.samuelba.apps.core.designsystem.component.copyToClipboard
import dev.samuelba.apps.core.designsystem.component.launchSafely
import dev.samuelba.apps.core.model.CodeContent
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale

internal val QuickAction.icon: ImageVector
    get() = when (this) {
        QuickAction.OPEN_LINK -> Icons.AutoMirrored.Rounded.OpenInNew
        QuickAction.CONNECT_WIFI -> Icons.Rounded.Wifi
        QuickAction.COPY_PASSWORD -> Icons.Rounded.Key
        QuickAction.SEND_EMAIL -> Icons.Rounded.Mail
        QuickAction.CALL -> Icons.Rounded.Call
        QuickAction.SEND_SMS -> Icons.AutoMirrored.Rounded.Message
        QuickAction.OPEN_MAP -> Icons.Rounded.Map
        QuickAction.ADD_CONTACT -> Icons.Rounded.PersonAdd
        QuickAction.ADD_EVENT -> Icons.Rounded.EventAvailable
        QuickAction.SEARCH_PRODUCT -> Icons.Rounded.ShoppingCart
        QuickAction.SEARCH_WEB -> Icons.Rounded.Search
    }

internal val QuickAction.label: Int
    get() = when (this) {
        QuickAction.OPEN_LINK -> R.string.result_action_open
        QuickAction.CONNECT_WIFI -> R.string.result_action_wifi
        QuickAction.COPY_PASSWORD -> R.string.result_action_password
        QuickAction.SEND_EMAIL -> R.string.result_action_email
        QuickAction.CALL -> R.string.result_action_call
        QuickAction.SEND_SMS -> R.string.result_action_sms
        QuickAction.OPEN_MAP -> R.string.result_action_map
        QuickAction.ADD_CONTACT -> R.string.result_action_contact
        QuickAction.ADD_EVENT -> R.string.result_action_event
        QuickAction.SEARCH_PRODUCT -> R.string.result_action_product
        QuickAction.SEARCH_WEB -> R.string.result_action_search
    }

/** Runs a quick action; returns false when no app on the phone can handle it. */
internal fun Context.perform(action: QuickAction, content: CodeContent, rawValue: String): Boolean = when (action) {
    QuickAction.OPEN_LINK -> openLink(content)
    QuickAction.CONNECT_WIFI -> (content as? CodeContent.Wifi)?.let { openWifiSettings(it) != WifiJoinOutcome.NO_APP } ?: false
    QuickAction.COPY_PASSWORD -> {
        (content as? CodeContent.Wifi)?.let { copyToClipboard(it.password, sensitive = true) }
        true
    }
    QuickAction.SEND_EMAIL -> sendEmail(content)
    QuickAction.CALL -> phoneOf(content)?.let { launchSafely(Intent(Intent.ACTION_DIAL, "tel:${Uri.encode(it)}".toUri())) } ?: false
    QuickAction.SEND_SMS -> {
        val number = phoneOf(content).orEmpty()
        val body = (content as? CodeContent.Sms)?.message.orEmpty()
        launchSafely(Intent(Intent.ACTION_SENDTO, "smsto:${Uri.encode(number)}".toUri()).putExtra("sms_body", body))
    }
    QuickAction.OPEN_MAP -> (content as? CodeContent.Geo)?.let { geo ->
        val label = geo.query.ifBlank { "${geo.latitude},${geo.longitude}" }
        launchSafely(Intent(Intent.ACTION_VIEW, "geo:${geo.latitude},${geo.longitude}?q=${Uri.encode(label)}".toUri()))
    } ?: false
    QuickAction.ADD_CONTACT -> addContact(content)
    QuickAction.ADD_EVENT -> (content as? CodeContent.Event)?.let(::addEvent) ?: false
    QuickAction.SEARCH_PRODUCT, QuickAction.SEARCH_WEB -> webSearch(if (content is CodeContent.Product) content.code else rawValue)
}

private fun Context.openLink(content: CodeContent): Boolean {
    val url = when (content) {
        is CodeContent.Url -> content.url
        is CodeContent.Contact -> content.url
        else -> return false
    }
    val withScheme = if (url.contains("://")) url else "https://$url"
    return launchSafely(Intent(Intent.ACTION_VIEW, withScheme.toUri()))
}

private fun Context.sendEmail(content: CodeContent): Boolean {
    val (address, subject, body) = when (content) {
        is CodeContent.Email -> Triple(content.address, content.subject, content.body)
        is CodeContent.Contact -> Triple(content.emails.firstOrNull().orEmpty(), "", "")
        else -> return false
    }
    val intent = Intent(Intent.ACTION_SENDTO, "mailto:".toUri())
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(address))
        .putExtra(Intent.EXTRA_SUBJECT, subject)
        .putExtra(Intent.EXTRA_TEXT, body)
    return launchSafely(intent)
}

private fun phoneOf(content: CodeContent): String? = when (content) {
    is CodeContent.Phone -> content.number
    is CodeContent.Sms -> content.number
    is CodeContent.Contact -> content.phones.firstOrNull()
    else -> null
}

private fun Context.addContact(content: CodeContent): Boolean {
    val intent = Intent(ContactsContract.Intents.Insert.ACTION).setType(ContactsContract.RawContacts.CONTENT_TYPE)
    when (content) {
        is CodeContent.Contact -> {
            intent.putExtra(ContactsContract.Intents.Insert.NAME, content.name)
                .putExtra(ContactsContract.Intents.Insert.COMPANY, content.organization)
                .putExtra(ContactsContract.Intents.Insert.POSTAL, content.address)
            content.phones.firstOrNull()?.let { intent.putExtra(ContactsContract.Intents.Insert.PHONE, it) }
            content.phones.getOrNull(1)?.let { intent.putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE, it) }
            content.emails.firstOrNull()?.let { intent.putExtra(ContactsContract.Intents.Insert.EMAIL, it) }
        }
        is CodeContent.Phone -> intent.putExtra(ContactsContract.Intents.Insert.PHONE, content.number)
        else -> return false
    }
    return launchSafely(intent)
}

private fun Context.addEvent(event: CodeContent.Event): Boolean {
    val intent = Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, event.summary)
        .putExtra(CalendarContract.Events.EVENT_LOCATION, event.location)
        .putExtra(CalendarContract.Events.DESCRIPTION, event.description)
    parseEventTime(event.start)?.let { intent.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, it) }
    parseEventTime(event.end)?.let { intent.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, it) }
    if (!event.start.contains(':')) intent.putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
    return launchSafely(intent)
}

private fun parseEventTime(value: String): Long? = listOf("yyyy-MM-dd HH:mm", "yyyy-MM-dd")
    .firstNotNullOfOrNull { pattern ->
        runCatching { SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(value)?.time }.getOrNull()
    }

private fun Context.webSearch(query: String): Boolean {
    if (launchSafely(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query))) return true
    val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
    return launchSafely(Intent(Intent.ACTION_VIEW, "https://duckduckgo.com/?q=$encoded".toUri()))
}

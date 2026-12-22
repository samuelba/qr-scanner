package dev.samuelba.apps.core.designsystem.component

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalMall
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.samuelba.apps.core.designsystem.R
import dev.samuelba.apps.core.model.CodeContent

enum class ContentKind(@StringRes val label: Int, val icon: ImageVector, val accent: Color) {
    TEXT(R.string.kind_text, Icons.AutoMirrored.Rounded.Notes, Color(0xFF7B61FF)),
    URL(R.string.kind_url, Icons.Rounded.Language, Color(0xFF2F80ED)),
    WIFI(R.string.kind_wifi, Icons.Rounded.Wifi, Color(0xFF0FB5A6)),
    EMAIL(R.string.kind_email, Icons.Rounded.Mail, Color(0xFFF2853A)),
    PHONE(R.string.kind_phone, Icons.Rounded.Call, Color(0xFF22A861)),
    SMS(R.string.kind_sms, Icons.AutoMirrored.Rounded.Message, Color(0xFFE0569B)),
    GEO(R.string.kind_geo, Icons.Rounded.Place, Color(0xFFE5484D)),
    CONTACT(R.string.kind_contact, Icons.Rounded.Person, Color(0xFFE6A020)),
    EVENT(R.string.kind_event, Icons.Rounded.Event, Color(0xFF9B51E0)),
    PRODUCT(R.string.kind_product, Icons.Rounded.LocalMall, Color(0xFF00A3C4)),
}

val CodeContent.kind: ContentKind
    get() = when (this) {
        is CodeContent.Text -> ContentKind.TEXT
        is CodeContent.Url -> ContentKind.URL
        is CodeContent.Wifi -> ContentKind.WIFI
        is CodeContent.Email -> ContentKind.EMAIL
        is CodeContent.Phone -> ContentKind.PHONE
        is CodeContent.Sms -> ContentKind.SMS
        is CodeContent.Geo -> ContentKind.GEO
        is CodeContent.Contact -> ContentKind.CONTACT
        is CodeContent.Event -> ContentKind.EVENT
        is CodeContent.Product -> ContentKind.PRODUCT
    }

/** The single most telling line of a code's content, for lists and headers. */
val CodeContent.headline: String
    get() = when (this) {
        is CodeContent.Text -> text.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        is CodeContent.Url -> url.removePrefix("https://").removePrefix("http://").removeSuffix("/")
        is CodeContent.Wifi -> ssid
        is CodeContent.Email -> address
        is CodeContent.Phone -> number
        is CodeContent.Sms -> number
        is CodeContent.Geo -> "%.5f, %.5f".format(latitude, longitude)
        is CodeContent.Contact -> name.ifBlank { phones.firstOrNull() ?: emails.firstOrNull().orEmpty() }
        is CodeContent.Event -> summary
        is CodeContent.Product -> code
    }

@Composable
fun ContentBadge(kind: ContentKind, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier = modifier
            .size(size)
            .background(kind.accent.copy(alpha = 0.16f), RoundedCornerShape(size * 0.32f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = kind.icon,
            contentDescription = null,
            tint = kind.accent,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

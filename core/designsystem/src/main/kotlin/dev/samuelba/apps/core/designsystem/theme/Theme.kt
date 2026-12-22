package dev.samuelba.apps.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.samuelba.apps.core.designsystem.R

object AppBrand {
    val Violet = Color(0xFF8A4DFF)
    val Indigo = Color(0xFF5A4BF5)
    val Cyan = Color(0xFF17C3EE)
    val Ink = Color(0xFF15112E)

    val gradient: Brush get() = Brush.linearGradient(listOf(Violet, Indigo, Cyan))
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF5A3DF0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5DEFF),
    onPrimaryContainer = Color(0xFF1A0B63),
    secondary = Color(0xFF5E5C74),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E0FA),
    onSecondaryContainer = Color(0xFF1B1A2D),
    tertiary = Color(0xFF00809C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC6F0FF),
    onTertiaryContainer = Color(0xFF001F28),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFBF8FF),
    onBackground = Color(0xFF1B1A22),
    surface = Color(0xFFFBF8FF),
    onSurface = Color(0xFF1B1A22),
    surfaceVariant = Color(0xFFE5E0EF),
    onSurfaceVariant = Color(0xFF48455A),
    outline = Color(0xFF79768A),
    outlineVariant = Color(0xFFCAC5D8),
    inverseSurface = Color(0xFF302F38),
    inverseOnSurface = Color(0xFFF3EFFA),
    inversePrimary = Color(0xFFC9BEFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F2FD),
    surfaceContainer = Color(0xFFEFEBF8),
    surfaceContainerHigh = Color(0xFFE9E5F2),
    surfaceContainerHighest = Color(0xFFE3E0EC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC9BEFF),
    onPrimary = Color(0xFF2D1696),
    primaryContainer = Color(0xFF4428D6),
    onPrimaryContainer = Color(0xFFE5DEFF),
    secondary = Color(0xFFC7C3DD),
    onSecondary = Color(0xFF302F43),
    secondaryContainer = Color(0xFF46455B),
    onSecondaryContainer = Color(0xFFE3E0FA),
    tertiary = Color(0xFF5ED5F4),
    onTertiary = Color(0xFF003543),
    tertiaryContainer = Color(0xFF004E60),
    onTertiaryContainer = Color(0xFFC6F0FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111018),
    onBackground = Color(0xFFE5E1EC),
    surface = Color(0xFF111018),
    onSurface = Color(0xFFE5E1EC),
    surfaceVariant = Color(0xFF48455A),
    onSurfaceVariant = Color(0xFFCAC5D8),
    outline = Color(0xFF938FA3),
    outlineVariant = Color(0xFF48455A),
    inverseSurface = Color(0xFFE5E1EC),
    inverseOnSurface = Color(0xFF302F38),
    inversePrimary = Color(0xFF5A3DF0),
    surfaceContainerLowest = Color(0xFF0C0B12),
    surfaceContainerLow = Color(0xFF1A1922),
    surfaceContainer = Color(0xFF1E1D26),
    surfaceContainerHigh = Color(0xFF292731),
    surfaceContainerHighest = Color(0xFF34323C),
)

@OptIn(ExperimentalTextApi::class)
private fun manrope(weight: FontWeight) = Font(
    resId = R.font.manrope,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Manrope = FontFamily(
    manrope(FontWeight.Normal),
    manrope(FontWeight.Medium),
    manrope(FontWeight.SemiBold),
    manrope(FontWeight.Bold),
    manrope(FontWeight.ExtraBold),
)

private fun TextStyle.manrope(weight: FontWeight, letterSpacing: Float? = null) = copy(
    fontFamily = Manrope,
    fontWeight = weight,
    letterSpacing = letterSpacing?.sp ?: this.letterSpacing,
)

private val AppTypography = Typography().run {
    Typography(
        displayLarge = displayLarge.manrope(FontWeight.ExtraBold, -1f),
        displayMedium = displayMedium.manrope(FontWeight.ExtraBold, -0.8f),
        displaySmall = displaySmall.manrope(FontWeight.ExtraBold, -0.6f),
        headlineLarge = headlineLarge.manrope(FontWeight.ExtraBold, -0.6f),
        headlineMedium = headlineMedium.manrope(FontWeight.ExtraBold, -0.4f),
        headlineSmall = headlineSmall.manrope(FontWeight.Bold, -0.2f),
        titleLarge = titleLarge.manrope(FontWeight.Bold, -0.1f),
        titleMedium = titleMedium.manrope(FontWeight.Bold),
        titleSmall = titleSmall.manrope(FontWeight.SemiBold),
        bodyLarge = bodyLarge.manrope(FontWeight.Medium),
        bodyMedium = bodyMedium.manrope(FontWeight.Medium),
        bodySmall = bodySmall.manrope(FontWeight.Medium),
        labelLarge = labelLarge.manrope(FontWeight.Bold),
        labelMedium = labelMedium.manrope(FontWeight.Bold),
        labelSmall = labelSmall.manrope(FontWeight.SemiBold),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

package dev.samuelba.apps.feature.history

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import dev.samuelba.apps.core.designsystem.theme.AppTheme
import dev.samuelba.apps.core.domain.usecase.ParseCodeContentUseCase
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeRecord
import dev.samuelba.apps.core.model.CodeSource
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class HistoryScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val parse = ParseCodeContentUseCase()
    private val now = System.currentTimeMillis()

    private fun item(id: Long, raw: String, format: CodeFormat, source: CodeSource, ageHours: Long, favorite: Boolean = false) =
        CodeRecord(id, raw, format, source, now - ageHours * 3_600_000, favorite).let { HistoryItem(it, parse(it.rawValue, it.format)) }

    private val items = listOf(
        item(1, "https://example.com/launch", CodeFormat.QR_CODE, CodeSource.SCANNED, 0, favorite = true),
        item(2, "WIFI:T:WPA;S:Home Wi-Fi;P:sparkle;;", CodeFormat.QR_CODE, CodeSource.CREATED, 1),
        item(3, "4006381333931", CodeFormat.EAN_13, CodeSource.SCANNED, 2),
        item(4, "BEGIN:VCARD\nVERSION:3.0\nFN:Ada Lovelace\nTEL:+44 20 0000\nEND:VCARD", CodeFormat.QR_CODE, CodeSource.SCANNED, 26),
        item(5, "mailto:hello@example.com?subject=Hi", CodeFormat.QR_CODE, CodeSource.CREATED, 30),
        item(6, "geo:47.3769,8.5417?q=Zurich", CodeFormat.QR_CODE, CodeSource.SCANNED, 80),
        item(7, "Remember to water the plants", CodeFormat.QR_CODE, CodeSource.CREATED, 90),
    )

    @Test
    fun list() = shoot("history-list", HistoryUiState(items = items, totalCount = items.size, isLoading = false), dark = false)

    @Test
    fun listDark() = shoot("history-list-dark", HistoryUiState(items = items, totalCount = items.size, isLoading = false), dark = true)

    @Test
    fun empty() = shoot("history-empty", HistoryUiState(isLoading = false), dark = false)

    private fun shoot(name: String, state: HistoryUiState, dark: Boolean) {
        compose.setContent {
            AppTheme(darkTheme = dark) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    HistoryScreen(state = state, snackbar = SnackbarHostState(), onEvent = {}, onOpen = {}, onScan = {})
                }
            }
        }
        val directory = File(System.getProperty("user.dir"), "../../build/screenshots").apply { mkdirs() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

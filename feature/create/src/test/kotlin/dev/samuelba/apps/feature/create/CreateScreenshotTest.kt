package dev.samuelba.apps.feature.create

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import dev.samuelba.apps.core.designsystem.theme.AppTheme
import dev.samuelba.apps.core.domain.usecase.InputError
import dev.samuelba.apps.core.domain.usecase.QrDraft
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeMatrix
import dev.samuelba.apps.core.model.ModuleShape
import dev.samuelba.apps.core.model.WifiSecurity
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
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
class CreateScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun qrFromText() = shoot("create-qr-text", dark = false) {
        val text = "Hello from QR Scanner ✨"
        CreateUiState(
            drafts = CreateUiState().drafts + (QrType.TEXT to QrDraft.Text(text)),
            preview = CodePreview(text, CodeFormat.QR_CODE, matrix(text, BarcodeFormat.QR_CODE)),
        )
    }

    @Test
    fun qrWifiDotsDark() = shoot("create-qr-wifi-dark", dark = true) {
        val payload = "WIFI:T:WPA;S:Home Wi-Fi;P:sparkle2027;;"
        CreateUiState(
            qrType = QrType.WIFI,
            drafts = CreateUiState().drafts + (QrType.WIFI to QrDraft.Wifi("Home Wi-Fi", "sparkle2027", WifiSecurity.WPA)),
            moduleShape = ModuleShape.ROUNDED,
            color = ColorPreset.VIOLET,
            preview = CodePreview(payload, CodeFormat.QR_CODE, matrix(payload, BarcodeFormat.QR_CODE)),
        )
    }

    @Test
    fun barcode() = shoot("create-barcode", dark = false) {
        CreateUiState(
            mode = CreateMode.BARCODE,
            barcodeFormat = CodeFormat.EAN_13,
            barcodeValue = "4006381333931",
            color = ColorPreset.OCEAN,
            preview = CodePreview("4006381333931", CodeFormat.EAN_13, matrix("4006381333931", BarcodeFormat.EAN_13)),
        )
    }

    @Test
    fun barcodeError() = shoot("create-barcode-error", dark = false) {
        CreateUiState(
            mode = CreateMode.BARCODE,
            barcodeFormat = CodeFormat.EAN_13,
            barcodeValue = "40063",
            inputError = InputError.WRONG_LENGTH,
        )
    }

    private fun shoot(name: String, dark: Boolean, state: () -> CreateUiState) {
        val value = state()
        compose.setContent {
            AppTheme(darkTheme = dark) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    CreateScreen(state = value, snackbar = SnackbarHostState(), onEvent = {}, onSave = {})
                }
            }
        }
        compose.capture(name)
    }

    private fun matrix(value: String, format: BarcodeFormat): CodeMatrix {
        val bits = MultiFormatWriter().encode(value, format, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
        return CodeMatrix.of(bits.width, bits.height) { x, y -> bits[x, y] }
    }
}

internal fun ComposeContentTestRule.capture(name: String) {
    val directory = File(System.getProperty("user.dir"), "../../build/screenshots").apply { mkdirs() }
    val bitmap = onRoot().captureToImage().asAndroidBitmap()
    File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

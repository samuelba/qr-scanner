package dev.samuelba.apps.feature.result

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
import dev.samuelba.apps.core.model.CodeMatrix
import dev.samuelba.apps.core.model.CodeSource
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
class ResultScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun link() = shoot("result-link", "https://example.com/launch", CodeFormat.QR_CODE, BarcodeFormat.QR_CODE, dark = false)

    @Test
    fun wifiDark() = shoot(
        "result-wifi-dark",
        "WIFI:T:WPA;S:Home Wi-Fi;P:sparkle2027;;",
        CodeFormat.QR_CODE,
        BarcodeFormat.QR_CODE,
        dark = true,
    )

    @Test
    fun product() = shoot("result-product", "4006381333931", CodeFormat.EAN_13, BarcodeFormat.EAN_13, dark = false)

    private fun shoot(name: String, raw: String, format: CodeFormat, zxing: BarcodeFormat, dark: Boolean) {
        val content = ParseCodeContentUseCase()(raw, format)
        val bits = MultiFormatWriter().encode(raw, zxing, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
        val state = ResultUiState(
            rawValue = raw,
            format = format,
            content = content,
            actions = quickActionsFor(content),
            picture = CodePicture(CodeMatrix.of(bits.width, bits.height) { x, y -> bits[x, y] }, format),
            historyId = 1,
            isFavorite = true,
            source = CodeSource.SCANNED,
            createdAtMillis = 1_797_890_000_000,
        )
        compose.setContent {
            AppTheme(darkTheme = dark) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    ResultScreen(state, SnackbarHostState(), onBack = {}, onEvent = {}, onSavePicture = {})
                }
            }
        }
        val directory = File(System.getProperty("user.dir"), "../../build/screenshots").apply { mkdirs() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

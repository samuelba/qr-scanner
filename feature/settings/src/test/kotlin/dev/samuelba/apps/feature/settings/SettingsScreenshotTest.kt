package dev.samuelba.apps.feature.settings

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import dev.samuelba.apps.core.designsystem.theme.AppTheme
import dev.samuelba.apps.core.model.UserSettings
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
class SettingsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun settings() {
        compose.setContent {
            AppTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsScreen(SettingsUiState(UserSettings(beepOnScan = true), isLoaded = true), onEvent = {})
                }
            }
        }
        val directory = File(System.getProperty("user.dir"), "../../build/screenshots").apply { mkdirs() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(directory, "settings.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

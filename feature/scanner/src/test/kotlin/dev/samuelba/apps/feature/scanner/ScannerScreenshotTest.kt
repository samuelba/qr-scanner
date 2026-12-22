package dev.samuelba.apps.feature.scanner

import android.Manifest
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.google.mlkit.common.sdkinternal.MlKitContext
import dev.samuelba.apps.core.designsystem.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class ScannerScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun permissionPane() {
        compose.setContent {
            AppTheme { ScannerScreen(state = ScannerUiState(), snackbar = SnackbarHostState(), onEvent = {}) }
        }
        save("scanner-permission")
    }

    @Test
    fun liveScanner() {
        val application = RuntimeEnvironment.getApplication()
        MlKitContext.initializeIfNeeded(application)
        shadowOf(application).grantPermissions(Manifest.permission.CAMERA)
        compose.setContent {
            AppTheme {
                ScannerScreen(
                    state = ScannerUiState(canFlipCamera = true),
                    snackbar = SnackbarHostState(),
                    onEvent = {},
                )
            }
        }
        compose.mainClock.advanceTimeBy(900)
        save("scanner-live")
    }

    @Test
    fun viewfinder() {
        compose.setContent {
            AppTheme {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF6B5B4B), Color(0xFF2E2A26), Color(0xFF8C7A66)))),
                ) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        ScanOverlay(scanFrame(maxWidth, maxHeight), active = true, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(900)
        save("scanner-viewfinder")
    }

    private fun save(name: String) {
        val directory = File(System.getProperty("user.dir"), "../../build/screenshots").apply { mkdirs() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

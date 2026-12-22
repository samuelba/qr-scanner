package dev.samuelba.apps.feature.scanner

import app.cash.turbine.test
import dev.samuelba.apps.core.domain.usecase.SaveCodeUseCase
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeSource
import dev.samuelba.apps.core.model.DetectedCode
import dev.samuelba.apps.core.model.UserSettings
import dev.samuelba.apps.core.testing.FakeCodeImageReader
import dev.samuelba.apps.core.testing.FakeHistoryRepository
import dev.samuelba.apps.core.testing.FakeSettingsRepository
import dev.samuelba.apps.core.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ScannerViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val qr = DetectedCode("https://example.com", CodeFormat.QR_CODE)
    private val ean = DetectedCode("4006381333931", CodeFormat.EAN_13)
    private val history = FakeHistoryRepository()
    private val reader = FakeCodeImageReader()

    private fun viewModel(settings: UserSettings = UserSettings()): ScannerViewModel {
        val repository = FakeSettingsRepository(settings)
        return ScannerViewModel(reader, SaveCodeUseCase(history, repository), repository)
    }

    @Test
    fun `a live scan is saved, gives feedback and opens the result once`() = runTest {
        val vm = viewModel(UserSettings(vibrateOnScan = true, beepOnScan = true, autoCopy = true))
        vm.effects.test {
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 0L))
            vm.onEvent(ScannerEvent.CodesDetected(listOf(ean), 0L))
            assertEquals(ScannerEffect.Feedback(vibrate = true, beep = true, copyText = qr.rawValue), awaitItem())
            val open = awaitItem() as ScannerEffect.OpenResult
            assertEquals(qr, open.code)
            assertEquals(history.records.value.single().id, open.historyId)
            expectNoEvents()
        }
        assertEquals(CodeSource.SCANNED, history.records.value.single().source)
        assertTrue(vm.state.value.isPaused)
    }

    @Test
    fun `an automatically copied Wi-Fi code is marked sensitive`() = runTest {
        val wifi = DetectedCode("WIFI:S:Home;T:WPA;P:sparkle2027;;", CodeFormat.QR_CODE)
        val vm = viewModel(UserSettings(autoCopy = true))
        vm.effects.test {
            vm.onEvent(ScannerEvent.CodesDetected(listOf(wifi), 0L))
            val feedback = awaitItem() as ScannerEffect.Feedback
            assertEquals(wifi.rawValue, feedback.copyText)
            assertTrue(feedback.copySensitive)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `with history off nothing is stored`() = runTest {
        val vm = viewModel(UserSettings(saveHistory = false))
        vm.effects.test {
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 0L))
            awaitItem()
            assertEquals(null, (awaitItem() as ScannerEffect.OpenResult).historyId)
        }
        assertTrue(history.records.value.isEmpty())
    }

    @Test
    fun `resuming the screen allows the next scan`() {
        val vm = viewModel()
        vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 0L))
        vm.onEvent(ScannerEvent.Resumed)
        assertFalse(vm.state.value.isPaused)
    }

    @Test
    fun `a picture without codes says so`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onEvent(ScannerEvent.ImagePicked("content://photo"))
            assertEquals(ScannerEffect.NoCodeInImage, awaitItem())
        }
        assertFalse(vm.state.value.isReadingImage)
        assertFalse(vm.state.value.isPaused)
    }

    @Test
    fun `an unreadable picture is reported`() = runTest {
        reader.result = Result.failure(IllegalStateException())
        val vm = viewModel()
        vm.effects.test {
            vm.onEvent(ScannerEvent.ImagePicked("content://photo"))
            assertEquals(ScannerEffect.ImageUnreadable, awaitItem())
        }
    }

    @Test
    fun `a picture with several codes asks which one`() = runTest {
        reader.result = Result.success(listOf(qr, ean))
        val vm = viewModel()
        vm.onEvent(ScannerEvent.ImagePicked("content://photo"))
        assertEquals(listOf(qr, ean), vm.state.value.choices)

        vm.onEvent(ScannerEvent.Resumed)
        assertTrue(vm.state.value.isPaused)

        vm.effects.test {
            vm.onEvent(ScannerEvent.ChoiceSelected(ean))
            awaitItem()
            assertEquals(ean, (awaitItem() as ScannerEffect.OpenResult).code)
        }
        assertTrue(vm.state.value.choices.isEmpty())
    }

    @Test
    fun `camera controls update the state`() {
        val vm = viewModel()
        vm.onEvent(ScannerEvent.TorchToggled)
        vm.onEvent(ScannerEvent.ZoomChanged(1.7f))
        assertTrue(vm.state.value.torchOn)
        assertEquals(1f, vm.state.value.zoom)

        vm.onEvent(ScannerEvent.CameraFlipped)
        assertFalse(vm.state.value.useBackCamera)
        assertFalse(vm.state.value.torchOn)
        assertEquals(0f, vm.state.value.zoom)
    }

    @Test
    fun `going back with the same code in view does not reopen it`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 0L))
            awaitItem()
            awaitItem()
            vm.onEvent(ScannerEvent.Resumed)
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 100L))
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 5_000L))
            expectNoEvents()
        }
        assertFalse(vm.state.value.isPaused)
    }

    @Test
    fun `the same code opens again once it has left the view`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 0L))
            awaitItem()
            awaitItem()
            vm.onEvent(ScannerEvent.Resumed)
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 100L))
            vm.onEvent(ScannerEvent.CodesDetected(emptyList(), 600L))
            vm.onEvent(ScannerEvent.CodesDetected(emptyList(), 1_200L))
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 1_300L))
            awaitItem()
            assertEquals(qr, (awaitItem() as ScannerEffect.OpenResult).code)
        }
    }

    @Test
    fun `another code opens right away after going back`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 0L))
            awaitItem()
            awaitItem()
            vm.onEvent(ScannerEvent.Resumed)
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr, ean), 100L))
            awaitItem()
            assertEquals(ean, (awaitItem() as ScannerEffect.OpenResult).code)
        }
    }

    @Test
    fun `a forgotten code opens again after the app comes back`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 0L))
            awaitItem()
            awaitItem()
            vm.onEvent(ScannerEvent.Resumed)
            vm.onEvent(ScannerEvent.CodesDetected(emptyList(), 100L))
            vm.onEvent(ScannerEvent.CodesDetected(emptyList(), 1_200L))
            vm.onEvent(ScannerEvent.Resumed)
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr), 9_000L))
            awaitItem()
            assertEquals(qr, (awaitItem() as ScannerEffect.OpenResult).code)
        }
    }

    @Test
    fun `two codes in view do not reopen each other`() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr, ean), 0L))
            awaitItem()
            assertEquals(qr, (awaitItem() as ScannerEffect.OpenResult).code)
            vm.onEvent(ScannerEvent.Resumed)
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr, ean), 100L))
            awaitItem()
            assertEquals(ean, (awaitItem() as ScannerEffect.OpenResult).code)
            vm.onEvent(ScannerEvent.Resumed)
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr, ean), 200L))
            vm.onEvent(ScannerEvent.CodesDetected(listOf(qr, ean), 5_000L))
            expectNoEvents()
        }
    }

    @Test
    fun `flipping is offered only with two cameras`() {
        val vm = viewModel()
        vm.onEvent(ScannerEvent.LensesFound(hasBack = true, hasFront = true))
        assertTrue(vm.state.value.canFlipCamera)

        vm.onEvent(ScannerEvent.LensesFound(hasBack = true, hasFront = false))
        assertFalse(vm.state.value.canFlipCamera)
        assertTrue(vm.state.value.useBackCamera)
    }

    @Test
    fun `a missing lens falls back to the other one`() {
        val vm = viewModel()
        vm.onEvent(ScannerEvent.LensesFound(hasBack = false, hasFront = true))
        assertFalse(vm.state.value.useBackCamera)
        assertFalse(vm.state.value.cameraUnavailable)
    }

    @Test
    fun `no camera at all is reported as unavailable`() {
        val vm = viewModel()
        vm.onEvent(ScannerEvent.LensesFound(hasBack = false, hasFront = false))
        assertTrue(vm.state.value.cameraUnavailable)
    }

    @Test
    fun `retrying after a failure restarts the back camera`() {
        val vm = viewModel()
        vm.onEvent(ScannerEvent.CameraFlipped)
        vm.onEvent(ScannerEvent.CameraFailed)
        assertTrue(vm.state.value.cameraUnavailable)

        vm.onEvent(ScannerEvent.CameraRetried)
        assertFalse(vm.state.value.cameraUnavailable)
        assertTrue(vm.state.value.useBackCamera)
        assertEquals(1, vm.state.value.cameraSession)
    }

    @Test
    fun `a camera that opens clears the failure`() {
        val vm = viewModel()
        vm.onEvent(ScannerEvent.CameraFailed)
        vm.onEvent(ScannerEvent.CameraReady(hasFlash = true))
        assertFalse(vm.state.value.cameraUnavailable)
    }

    @Test
    fun `the light stays off on a camera without flash`() {
        val vm = viewModel()
        vm.onEvent(ScannerEvent.TorchToggled)
        vm.onEvent(ScannerEvent.CameraReady(hasFlash = false))
        assertFalse(vm.state.value.torchOn)

        vm.onEvent(ScannerEvent.TorchToggled)
        assertFalse(vm.state.value.torchOn)
    }
}

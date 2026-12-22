package dev.samuelba.apps.feature.create

import app.cash.turbine.test
import dev.samuelba.apps.core.domain.usecase.BuildQrPayloadUseCase
import dev.samuelba.apps.core.domain.usecase.GenerateCodeUseCase
import dev.samuelba.apps.core.domain.usecase.InputError
import dev.samuelba.apps.core.domain.usecase.QrDraft
import dev.samuelba.apps.core.domain.usecase.SaveCodeUseCase
import dev.samuelba.apps.core.domain.usecase.ValidateCodeInputUseCase
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeSource
import dev.samuelba.apps.core.model.ModuleShape
import dev.samuelba.apps.core.testing.FakeCodeEncoder
import dev.samuelba.apps.core.testing.FakeCodeImageExporter
import dev.samuelba.apps.core.testing.FakeHistoryRepository
import dev.samuelba.apps.core.testing.FakeSettingsRepository
import dev.samuelba.apps.core.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CreateViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val history = FakeHistoryRepository()
    private val exporter = FakeCodeImageExporter()
    private val viewModel by lazy {
        CreateViewModel(
            buildPayload = BuildQrPayloadUseCase(),
            generate = GenerateCodeUseCase(ValidateCodeInputUseCase(), FakeCodeEncoder()),
            exporter = exporter,
            saveCode = SaveCodeUseCase(history, FakeSettingsRepository()),
        )
    }

    @Test
    fun `starts empty without a preview`() {
        val state = viewModel.state.value
        assertEquals(CreateMode.QR, state.mode)
        assertNull(state.preview)
        assertNull(state.inputError)
    }

    @Test
    fun `typing text renders a qr preview`() {
        viewModel.onEvent(CreateEvent.DraftChanged(QrDraft.Text("Hello world")))
        val preview = requirePreview()
        assertEquals("Hello world", preview.payload)
        assertEquals(CodeFormat.QR_CODE, preview.format)
    }

    @Test
    fun `each qr type keeps its own draft`() {
        viewModel.onEvent(CreateEvent.DraftChanged(QrDraft.Text("note")))
        viewModel.onEvent(CreateEvent.QrTypeSelected(QrType.LINK))
        viewModel.onEvent(CreateEvent.DraftChanged(QrDraft.Link("example.com")))
        assertEquals("https://example.com", requirePreview().payload)

        viewModel.onEvent(CreateEvent.QrTypeSelected(QrType.TEXT))
        assertEquals("note", requirePreview().payload)
    }

    @Test
    fun `invalid barcode input shows an error and no preview`() {
        viewModel.onEvent(CreateEvent.ModeSelected(CreateMode.BARCODE))
        viewModel.onEvent(CreateEvent.BarcodeFormatSelected(CodeFormat.EAN_13))
        viewModel.onEvent(CreateEvent.BarcodeValueChanged("12AB"))
        assertEquals(InputError.DIGITS_ONLY, viewModel.state.value.inputError)
        assertNull(viewModel.state.value.preview)

        viewModel.onEvent(CreateEvent.BarcodeValueChanged("400638133393"))
        assertNull(viewModel.state.value.inputError)
        assertEquals(CodeFormat.EAN_13, requirePreview().format)
    }

    @Test
    fun `dots only apply to qr codes`() {
        viewModel.onEvent(CreateEvent.ShapeSelected(ModuleShape.ROUNDED))
        assertEquals(ModuleShape.ROUNDED, viewModel.state.value.style.moduleShape)
        viewModel.onEvent(CreateEvent.ModeSelected(CreateMode.BARCODE))
        assertEquals(ModuleShape.SQUARE, viewModel.state.value.style.moduleShape)
    }

    @Test
    fun `saving exports a picture with a caption for barcodes and records it`() = runTest {
        viewModel.onEvent(CreateEvent.ModeSelected(CreateMode.BARCODE))
        viewModel.onEvent(CreateEvent.BarcodeValueChanged("SCAN-1"))
        viewModel.onEvent(CreateEvent.ColorSelected(ColorPreset.OCEAN))

        viewModel.effects.test {
            viewModel.onEvent(CreateEvent.SaveClicked)
            assertEquals(CreateEffect.Saved, awaitItem())
        }
        val request = exporter.requests.single()
        assertEquals("SCAN-1", request.caption)
        assertEquals(ColorPreset.OCEAN.darkArgb, request.style.darkArgb)
        assertEquals(CodeSource.CREATED, history.records.value.single().source)
        assertNull(viewModel.state.value.busy)
    }

    @Test
    fun `sharing hands over the exported picture`() = runTest {
        viewModel.onEvent(CreateEvent.DraftChanged(QrDraft.Text("share me")))
        viewModel.effects.test {
            viewModel.onEvent(CreateEvent.ShareClicked)
            assertEquals(CreateEffect.Share("content://qrscanner/code.png"), awaitItem())
        }
        assertNull(exporter.requests.single().caption)
    }

    @Test
    fun `failed export reports it and keeps history clean`() = runTest {
        exporter.result = Result.failure(IllegalStateException("disk full"))
        viewModel.onEvent(CreateEvent.DraftChanged(QrDraft.Text("x")))
        viewModel.effects.test {
            viewModel.onEvent(CreateEvent.SaveClicked)
            assertEquals(CreateEffect.ExportFailed, awaitItem())
        }
        assertTrue(history.records.value.isEmpty())
    }

    @Test
    fun `nothing is exported without a preview`() {
        viewModel.onEvent(CreateEvent.SaveClicked)
        assertTrue(exporter.requests.isEmpty())
    }

    private fun requirePreview(): CodePreview {
        val preview = viewModel.state.value.preview
        assertNotNull(preview)
        return preview!!
    }
}

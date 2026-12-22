package dev.samuelba.apps.feature.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.samuelba.apps.core.domain.codec.CodeImageExporter
import dev.samuelba.apps.core.domain.codec.ExportRequest
import dev.samuelba.apps.core.domain.usecase.BuildQrPayloadUseCase
import dev.samuelba.apps.core.domain.usecase.GenerateCodeUseCase
import dev.samuelba.apps.core.domain.usecase.Generation
import dev.samuelba.apps.core.domain.usecase.InputError
import dev.samuelba.apps.core.domain.usecase.QrDraft
import dev.samuelba.apps.core.domain.usecase.SaveCodeUseCase
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeMatrix
import dev.samuelba.apps.core.model.CodeSource
import dev.samuelba.apps.core.model.CodeStyle
import dev.samuelba.apps.core.model.ModuleShape
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class CreateMode { QR, BARCODE }

enum class QrType { TEXT, LINK, WIFI, EMAIL, PHONE, SMS, CONTACT }

enum class ColorPreset(val darkArgb: Long, val lightArgb: Long) {
    INK(0xFF15112E, 0xFFFFFFFF),
    VIOLET(0xFF4B2FD6, 0xFFFFFFFF),
    OCEAN(0xFF00657F, 0xFFFFFFFF),
    FOREST(0xFF1E6B3C, 0xFFFFFFFF),
    BERRY(0xFFB0245E, 0xFFFFFFFF),
    SUNSET(0xFFB8430A, 0xFFFFFFFF),
}

enum class ExportAction { SAVE, SHARE }

data class CodePreview(val payload: String, val format: CodeFormat, val matrix: CodeMatrix)

data class CreateUiState(
    val mode: CreateMode = CreateMode.QR,
    val qrType: QrType = QrType.TEXT,
    val drafts: Map<QrType, QrDraft> = defaultDrafts(),
    val barcodeFormat: CodeFormat = CodeFormat.CODE_128,
    val barcodeValue: String = "",
    val color: ColorPreset = ColorPreset.INK,
    val moduleShape: ModuleShape = ModuleShape.SQUARE,
    val preview: CodePreview? = null,
    val inputError: InputError? = null,
    val generationFailed: Boolean = false,
    val busy: ExportAction? = null,
) {
    val draft: QrDraft get() = drafts.getValue(qrType)

    val format: CodeFormat get() = if (mode == CreateMode.QR) CodeFormat.QR_CODE else barcodeFormat

    val style: CodeStyle
        get() = CodeStyle(
            darkArgb = color.darkArgb,
            lightArgb = color.lightArgb,
            moduleShape = if (format == CodeFormat.QR_CODE) moduleShape else ModuleShape.SQUARE,
        )
}

sealed interface CreateEvent {
    data class ModeSelected(val mode: CreateMode) : CreateEvent
    data class QrTypeSelected(val type: QrType) : CreateEvent
    data class DraftChanged(val draft: QrDraft) : CreateEvent
    data class BarcodeFormatSelected(val format: CodeFormat) : CreateEvent
    data class BarcodeValueChanged(val value: String) : CreateEvent
    data class ColorSelected(val color: ColorPreset) : CreateEvent
    data class ShapeSelected(val shape: ModuleShape) : CreateEvent
    data object SaveClicked : CreateEvent
    data object ShareClicked : CreateEvent
}

sealed interface CreateEffect {
    data object Saved : CreateEffect
    data class Share(val uri: String) : CreateEffect
    data object ExportFailed : CreateEffect
}

@HiltViewModel
class CreateViewModel @Inject constructor(
    private val buildPayload: BuildQrPayloadUseCase,
    private val generate: GenerateCodeUseCase,
    private val exporter: CodeImageExporter,
    private val saveCode: SaveCodeUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(CreateUiState())
    val state: StateFlow<CreateUiState> = _state.asStateFlow()

    private val _effects = Channel<CreateEffect>(Channel.BUFFERED)
    val effects: Flow<CreateEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            _state
                .map { it.payload() to it.format }
                .distinctUntilChanged()
                .collect { (payload, format) -> render(payload, format) }
        }
    }

    fun onEvent(event: CreateEvent) {
        when (event) {
            is CreateEvent.ModeSelected -> _state.update { it.copy(mode = event.mode) }
            is CreateEvent.QrTypeSelected -> _state.update { it.copy(qrType = event.type) }
            is CreateEvent.DraftChanged ->
                _state.update { it.copy(drafts = it.drafts + (event.draft.type to event.draft)) }
            is CreateEvent.BarcodeFormatSelected -> _state.update { it.copy(barcodeFormat = event.format) }
            is CreateEvent.BarcodeValueChanged -> _state.update { it.copy(barcodeValue = event.value) }
            is CreateEvent.ColorSelected -> _state.update { it.copy(color = event.color) }
            is CreateEvent.ShapeSelected -> _state.update { it.copy(moduleShape = event.shape) }
            CreateEvent.SaveClicked -> export(ExportAction.SAVE)
            CreateEvent.ShareClicked -> export(ExportAction.SHARE)
        }
    }

    private fun CreateUiState.payload(): String =
        if (mode == CreateMode.QR) buildPayload(draft) else barcodeValue.trim()

    private fun render(payload: String, format: CodeFormat) {
        if (payload.isEmpty()) {
            _state.update { it.copy(preview = null, inputError = null, generationFailed = false) }
            return
        }
        val generation = generate(payload, format)
        _state.update {
            it.copy(
                preview = (generation as? Generation.Success)?.let { success ->
                    CodePreview(payload, format, success.matrix)
                },
                inputError = (generation as? Generation.Invalid)?.error,
                generationFailed = generation is Generation.Failed,
            )
        }
    }

    private fun export(action: ExportAction) {
        val current = _state.value
        val preview = current.preview ?: return
        if (current.busy != null) return
        _state.update { it.copy(busy = action) }
        viewModelScope.launch {
            val request = ExportRequest(
                matrix = preview.matrix,
                format = preview.format,
                style = current.style,
                caption = preview.payload.takeUnless { preview.format.isTwoDimensional },
                fileName = "qr-${preview.format.name.lowercase()}-${System.currentTimeMillis()}",
            )
            val result = when (action) {
                ExportAction.SAVE -> exporter.saveToGallery(request)
                ExportAction.SHARE -> exporter.exportForSharing(request)
            }
            _state.update { it.copy(busy = null) }
            result.fold(
                onSuccess = { uri ->
                    saveCode(preview.payload, preview.format, CodeSource.CREATED)
                    _effects.send(if (action == ExportAction.SAVE) CreateEffect.Saved else CreateEffect.Share(uri))
                },
                onFailure = { _effects.send(CreateEffect.ExportFailed) },
            )
        }
    }
}

private fun defaultDrafts(): Map<QrType, QrDraft> = mapOf(
    QrType.TEXT to QrDraft.Text(),
    QrType.LINK to QrDraft.Link(),
    QrType.WIFI to QrDraft.Wifi(),
    QrType.EMAIL to QrDraft.Email(),
    QrType.PHONE to QrDraft.Phone(),
    QrType.SMS to QrDraft.Sms(),
    QrType.CONTACT to QrDraft.Contact(),
)

internal val QrDraft.type: QrType
    get() = when (this) {
        is QrDraft.Text -> QrType.TEXT
        is QrDraft.Link -> QrType.LINK
        is QrDraft.Wifi -> QrType.WIFI
        is QrDraft.Email -> QrType.EMAIL
        is QrDraft.Phone -> QrType.PHONE
        is QrDraft.Sms -> QrType.SMS
        is QrDraft.Contact -> QrType.CONTACT
    }

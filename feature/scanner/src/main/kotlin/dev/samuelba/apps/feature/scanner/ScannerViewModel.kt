package dev.samuelba.apps.feature.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.samuelba.apps.core.domain.codec.CodeImageReader
import dev.samuelba.apps.core.domain.repository.SettingsRepository
import dev.samuelba.apps.core.domain.usecase.SaveCodeUseCase
import dev.samuelba.apps.core.model.CodeSource
import dev.samuelba.apps.core.model.DetectedCode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ScannerUiState(
    val torchOn: Boolean = false,
    val zoom: Float = 0f,
    val useBackCamera: Boolean = true,
    val canFlipCamera: Boolean = false,
    val hasFlash: Boolean = true,
    val cameraUnavailable: Boolean = false,
    val cameraSession: Int = 0,
    val isReadingImage: Boolean = false,
    val isPaused: Boolean = false,
    val choices: List<DetectedCode> = emptyList(),
)

sealed interface ScannerEvent {
    data object TorchToggled : ScannerEvent
    data class ZoomChanged(val zoom: Float) : ScannerEvent
    data object CameraFlipped : ScannerEvent
    data class CodesDetected(val codes: List<DetectedCode>, val frameTimeMillis: Long) : ScannerEvent
    data class LensesFound(val hasBack: Boolean, val hasFront: Boolean) : ScannerEvent
    data class CameraReady(val hasFlash: Boolean) : ScannerEvent
    data object CameraFailed : ScannerEvent
    data object CameraRetried : ScannerEvent
    data class ImagePicked(val uri: String) : ScannerEvent
    data class ChoiceSelected(val code: DetectedCode) : ScannerEvent
    data object ChoicesDismissed : ScannerEvent
    data object Resumed : ScannerEvent
}

sealed interface ScannerEffect {
    data class OpenResult(val code: DetectedCode, val historyId: Long?) : ScannerEffect
    data class Feedback(
        val vibrate: Boolean,
        val beep: Boolean,
        val copyText: String?,
        val copySensitive: Boolean = false,
    ) : ScannerEffect
    data object NoCodeInImage : ScannerEffect
    data object ImageUnreadable : ScannerEffect
}

@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val imageReader: CodeImageReader,
    private val saveCode: SaveCodeUseCase,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ScannerUiState())
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    private val _effects = Channel<ScannerEffect>(Channel.BUFFERED)
    val effects: Flow<ScannerEffect> = _effects.receiveAsFlow()

    /** Codes that were just opened, with the frame time they were last seen (null until the next frame). */
    private val dismissed = mutableMapOf<String, Long?>()

    fun onEvent(event: ScannerEvent) {
        when (event) {
            ScannerEvent.TorchToggled -> _state.update { it.copy(torchOn = !it.torchOn && it.hasFlash) }
            is ScannerEvent.ZoomChanged -> _state.update { it.copy(zoom = event.zoom.coerceIn(0f, 1f)) }
            ScannerEvent.CameraFlipped ->
                _state.update { it.copy(useBackCamera = !it.useBackCamera, torchOn = false, zoom = 0f) }
            is ScannerEvent.CodesDetected -> onLiveCodes(event.codes, event.frameTimeMillis)
            is ScannerEvent.LensesFound -> onLensesFound(event.hasBack, event.hasFront)
            is ScannerEvent.CameraReady -> _state.update {
                it.copy(cameraUnavailable = false, hasFlash = event.hasFlash, torchOn = it.torchOn && event.hasFlash)
            }
            ScannerEvent.CameraFailed -> _state.update { it.copy(cameraUnavailable = true, torchOn = false) }
            ScannerEvent.CameraRetried -> _state.update {
                it.copy(
                    cameraUnavailable = false,
                    cameraSession = it.cameraSession + 1,
                    useBackCamera = true,
                    torchOn = false,
                    zoom = 0f,
                )
            }
            is ScannerEvent.ImagePicked -> readImage(event.uri)
            is ScannerEvent.ChoiceSelected -> {
                _state.update { it.copy(choices = emptyList(), isPaused = true) }
                deliver(event.code)
            }
            ScannerEvent.ChoicesDismissed -> _state.update { it.copy(choices = emptyList(), isPaused = false) }
            ScannerEvent.Resumed -> {
                dismissed.replaceAll { _, _ -> null }
                _state.update {
                    if (it.isReadingImage || it.choices.isNotEmpty()) it else it.copy(isPaused = false)
                }
            }
        }
    }

    private fun onLensesFound(hasBack: Boolean, hasFront: Boolean) = _state.update {
        val useBack = when {
            it.useBackCamera && !hasBack -> !hasFront
            !it.useBackCamera && !hasFront -> hasBack
            else -> it.useBackCamera
        }
        it.copy(
            canFlipCamera = hasBack && hasFront,
            useBackCamera = useBack,
            cameraUnavailable = it.cameraUnavailable || (!hasBack && !hasFront),
        )
    }

    private fun onLiveCodes(codes: List<DetectedCode>, frameTimeMillis: Long) {
        val current = _state.value
        if (current.isPaused || current.isReadingImage || current.choices.isNotEmpty()) return
        forgetDismissedCodesOnceGone(codes, frameTimeMillis)
        val code = codes.firstOrNull { it.rawValue !in dismissed } ?: return
        _state.update { it.copy(isPaused = true) }
        deliver(code)
    }

    /** A code that was opened stays ignored until it has been out of view for a moment. */
    private fun forgetDismissedCodesOnceGone(codes: List<DetectedCode>, frameTimeMillis: Long) {
        val inView = codes.mapTo(HashSet()) { it.rawValue }
        val iterator = dismissed.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val lastSeen = entry.value
            when {
                lastSeen == null || frameTimeMillis < lastSeen || entry.key in inView -> entry.setValue(frameTimeMillis)
                frameTimeMillis - lastSeen >= DISMISSED_UNTIL_GONE_MILLIS -> iterator.remove()
            }
        }
    }

    private fun readImage(uri: String) {
        _state.update { it.copy(isReadingImage = true, isPaused = true) }
        viewModelScope.launch {
            imageReader.read(uri).fold(
                onSuccess = { codes ->
                    when (codes.size) {
                        0 -> {
                            _state.update { it.copy(isReadingImage = false, isPaused = false) }
                            _effects.send(ScannerEffect.NoCodeInImage)
                        }
                        1 -> {
                            _state.update { it.copy(isReadingImage = false) }
                            deliver(codes.single())
                        }
                        else -> _state.update { it.copy(isReadingImage = false, choices = codes) }
                    }
                },
                onFailure = {
                    _state.update { it.copy(isReadingImage = false, isPaused = false) }
                    _effects.send(ScannerEffect.ImageUnreadable)
                },
            )
        }
    }

    private fun deliver(code: DetectedCode) {
        dismissed[code.rawValue] = null
        viewModelScope.launch {
            val preferences = settings.settings.first()
            val historyId = saveCode(code.rawValue, code.format, CodeSource.SCANNED)
            _effects.send(
                ScannerEffect.Feedback(
                    vibrate = preferences.vibrateOnScan,
                    beep = preferences.beepOnScan,
                    copyText = code.rawValue.takeIf { preferences.autoCopy },
                    copySensitive = code.rawValue.startsWith("WIFI:", ignoreCase = true),
                ),
            )
            _effects.send(ScannerEffect.OpenResult(code, historyId))
        }
    }

    private companion object {
        const val DISMISSED_UNTIL_GONE_MILLIS = 1_000L
    }
}

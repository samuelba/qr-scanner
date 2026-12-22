package dev.samuelba.apps.feature.result

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dev.samuelba.apps.core.domain.codec.CodeImageExporter
import dev.samuelba.apps.core.domain.codec.ExportRequest
import dev.samuelba.apps.core.domain.repository.HistoryRepository
import dev.samuelba.apps.core.domain.usecase.GenerateCodeUseCase
import dev.samuelba.apps.core.domain.usecase.Generation
import dev.samuelba.apps.core.domain.usecase.ParseCodeContentUseCase
import dev.samuelba.apps.core.model.CodeContent
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeMatrix
import dev.samuelba.apps.core.model.CodeSource
import dev.samuelba.apps.core.model.CodeStyle
import dev.samuelba.apps.core.model.WifiSecurity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class QuickAction {
    OPEN_LINK, CONNECT_WIFI, COPY_PASSWORD, SEND_EMAIL, CALL, SEND_SMS,
    OPEN_MAP, ADD_CONTACT, ADD_EVENT, SEARCH_PRODUCT, SEARCH_WEB,
}

enum class PictureAction { SAVE, SHARE }

data class CodePicture(val matrix: CodeMatrix, val format: CodeFormat)

data class ResultUiState(
    val rawValue: String,
    val format: CodeFormat,
    val content: CodeContent,
    val actions: List<QuickAction>,
    val picture: CodePicture?,
    val historyId: Long?,
    val isFavorite: Boolean = false,
    val source: CodeSource? = null,
    val createdAtMillis: Long? = null,
    val busy: PictureAction? = null,
)

sealed interface ResultEvent {
    data object FavoriteToggled : ResultEvent
    data object DeleteClicked : ResultEvent
    data object SavePicture : ResultEvent
    data object SharePicture : ResultEvent
}

sealed interface ResultEffect {
    data object PictureSaved : ResultEffect
    data class SharePicture(val uri: String) : ResultEffect
    data object PictureFailed : ResultEffect
    data object Deleted : ResultEffect
}

@HiltViewModel
class ResultViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    parseContent: ParseCodeContentUseCase,
    generate: GenerateCodeUseCase,
    private val history: HistoryRepository,
    private val exporter: CodeImageExporter,
) : ViewModel() {

    private val destination = savedStateHandle.toRoute<ResultDestination>()
    private val format = CodeFormat.fromName(destination.format)
    private val content = parseContent(destination.rawValue, format)
    private val initial = ResultUiState(
        rawValue = destination.rawValue,
        format = format,
        content = content,
        actions = quickActionsFor(content),
        picture = picture(generate, destination.rawValue, format),
        historyId = destination.historyId.takeIf { it > 0 },
    )
    private val busy = MutableStateFlow<PictureAction?>(null)

    val state: StateFlow<ResultUiState> = combine(
        initial.historyId?.let(history::observe) ?: flowOf(null),
        busy,
    ) { record, action ->
        initial.copy(
            isFavorite = record?.isFavorite ?: false,
            source = record?.source,
            createdAtMillis = record?.createdAtMillis,
            busy = action,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    private val _effects = Channel<ResultEffect>(Channel.BUFFERED)
    val effects: Flow<ResultEffect> = _effects.receiveAsFlow()

    fun onEvent(event: ResultEvent) {
        when (event) {
            ResultEvent.FavoriteToggled -> initial.historyId?.let { id ->
                viewModelScope.launch { history.setFavorite(id, !state.value.isFavorite) }
            }
            ResultEvent.DeleteClicked -> initial.historyId?.let { id ->
                viewModelScope.launch {
                    history.delete(id)
                    _effects.send(ResultEffect.Deleted)
                }
            }
            ResultEvent.SavePicture -> export(PictureAction.SAVE)
            ResultEvent.SharePicture -> export(PictureAction.SHARE)
        }
    }

    private fun export(action: PictureAction) {
        val picture = initial.picture ?: return
        if (busy.value != null) return
        busy.update { action }
        viewModelScope.launch {
            val request = ExportRequest(
                matrix = picture.matrix,
                format = picture.format,
                style = CodeStyle(),
                caption = initial.rawValue.takeUnless { picture.format.isTwoDimensional },
                fileName = "qr-${picture.format.name.lowercase()}-${System.currentTimeMillis()}",
            )
            val result = when (action) {
                PictureAction.SAVE -> exporter.saveToGallery(request)
                PictureAction.SHARE -> exporter.exportForSharing(request)
            }
            busy.update { null }
            _effects.send(
                result.fold(
                    onSuccess = { uri ->
                        if (action == PictureAction.SAVE) ResultEffect.PictureSaved else ResultEffect.SharePicture(uri)
                    },
                    onFailure = { ResultEffect.PictureFailed },
                ),
            )
        }
    }

    private companion object {
        fun picture(generate: GenerateCodeUseCase, raw: String, format: CodeFormat): CodePicture? {
            val preferred = format.takeIf { it != CodeFormat.UNKNOWN } ?: CodeFormat.QR_CODE
            return sequenceOf(preferred, CodeFormat.QR_CODE)
                .distinct()
                .firstNotNullOfOrNull { candidate ->
                    (generate(raw, candidate) as? Generation.Success)?.let { CodePicture(it.matrix, candidate) }
                }
        }
    }
}

internal fun quickActionsFor(content: CodeContent): List<QuickAction> = when (content) {
    is CodeContent.Url -> listOf(QuickAction.OPEN_LINK)
    is CodeContent.Wifi -> listOfNotNull(
        QuickAction.CONNECT_WIFI,
        QuickAction.COPY_PASSWORD.takeIf { content.password.isNotEmpty() && content.security != WifiSecurity.NONE },
    )
    is CodeContent.Email -> listOf(QuickAction.SEND_EMAIL)
    is CodeContent.Phone -> listOf(QuickAction.CALL, QuickAction.SEND_SMS, QuickAction.ADD_CONTACT)
    is CodeContent.Sms -> listOf(QuickAction.SEND_SMS, QuickAction.CALL)
    is CodeContent.Geo -> listOf(QuickAction.OPEN_MAP)
    is CodeContent.Contact -> listOfNotNull(
        QuickAction.ADD_CONTACT,
        QuickAction.CALL.takeIf { content.phones.isNotEmpty() },
        QuickAction.SEND_EMAIL.takeIf { content.emails.isNotEmpty() },
        QuickAction.OPEN_LINK.takeIf { content.url.isNotBlank() },
    )
    is CodeContent.Event -> listOf(QuickAction.ADD_EVENT)
    is CodeContent.Product -> listOf(QuickAction.SEARCH_PRODUCT)
    is CodeContent.Text -> listOf(QuickAction.SEARCH_WEB)
}

package dev.samuelba.apps.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.samuelba.apps.core.domain.repository.HistoryRepository
import dev.samuelba.apps.core.domain.usecase.ParseCodeContentUseCase
import dev.samuelba.apps.core.model.CodeContent
import dev.samuelba.apps.core.model.CodeRecord
import dev.samuelba.apps.core.model.CodeSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class HistoryFilter { ALL, SCANNED, CREATED, FAVORITES }

data class HistoryItem(val record: CodeRecord, val content: CodeContent)

data class HistoryUiState(
    val items: List<HistoryItem> = emptyList(),
    val query: String = "",
    val filter: HistoryFilter = HistoryFilter.ALL,
    val totalCount: Int = 0,
    val isLoading: Boolean = true,
)

sealed interface HistoryEvent {
    data class QueryChanged(val query: String) : HistoryEvent
    data class FilterSelected(val filter: HistoryFilter) : HistoryEvent
    data class FavoriteToggled(val item: HistoryItem) : HistoryEvent
    data class DeleteRequested(val item: HistoryItem) : HistoryEvent
    data object UndoDelete : HistoryEvent
    data object ClearAll : HistoryEvent
}

sealed interface HistoryEffect {
    data object ItemDeleted : HistoryEffect
}

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val history: HistoryRepository,
    private val parseContent: ParseCodeContentUseCase,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(HistoryFilter.ALL)
    private var lastDeleted: CodeRecord? = null

    private val items = history.observeAll().map { records ->
        records.map { HistoryItem(it, parseContent(it.rawValue, it.format)) }
    }

    val state: StateFlow<HistoryUiState> = combine(items, query, filter) { all, text, selected ->
        HistoryUiState(
            items = all.filter { it.matches(selected) && it.matches(text) },
            query = text,
            filter = selected,
            totalCount = all.size,
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    private val _effects = Channel<HistoryEffect>(Channel.BUFFERED)
    val effects: Flow<HistoryEffect> = _effects.receiveAsFlow()

    fun onEvent(event: HistoryEvent) {
        when (event) {
            is HistoryEvent.QueryChanged -> query.value = event.query
            is HistoryEvent.FilterSelected -> filter.value = event.filter
            is HistoryEvent.FavoriteToggled -> viewModelScope.launch {
                history.setFavorite(event.item.record.id, !event.item.record.isFavorite)
            }
            is HistoryEvent.DeleteRequested -> viewModelScope.launch {
                lastDeleted = event.item.record
                history.delete(event.item.record.id)
                _effects.send(HistoryEffect.ItemDeleted)
            }
            HistoryEvent.UndoDelete -> lastDeleted?.let { record ->
                lastDeleted = null
                viewModelScope.launch { history.restore(record) }
            }
            HistoryEvent.ClearAll -> viewModelScope.launch { history.clear() }
        }
    }

    private fun HistoryItem.matches(filter: HistoryFilter): Boolean = when (filter) {
        HistoryFilter.ALL -> true
        HistoryFilter.SCANNED -> record.source == CodeSource.SCANNED
        HistoryFilter.CREATED -> record.source == CodeSource.CREATED
        HistoryFilter.FAVORITES -> record.isFavorite
    }

    private fun HistoryItem.matches(query: String): Boolean {
        val needle = query.trim()
        return needle.isEmpty() ||
            record.rawValue.contains(needle, ignoreCase = true) ||
            record.format.displayName.contains(needle, ignoreCase = true)
    }
}

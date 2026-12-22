package dev.samuelba.apps.feature.history

import app.cash.turbine.test
import dev.samuelba.apps.core.domain.usecase.ParseCodeContentUseCase
import dev.samuelba.apps.core.model.CodeContent
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeRecord
import dev.samuelba.apps.core.model.CodeSource
import dev.samuelba.apps.core.testing.FakeHistoryRepository
import dev.samuelba.apps.core.testing.MainDispatcherRule
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HistoryViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val records = listOf(
        CodeRecord(1, "https://example.com", CodeFormat.QR_CODE, CodeSource.SCANNED, 300, isFavorite = true),
        CodeRecord(2, "4006381333931", CodeFormat.EAN_13, CodeSource.SCANNED, 200, isFavorite = false),
        CodeRecord(3, "Hello world", CodeFormat.QR_CODE, CodeSource.CREATED, 100, isFavorite = false),
    )
    private val repository = FakeHistoryRepository(records)
    private val viewModel by lazy { HistoryViewModel(repository, ParseCodeContentUseCase()) }

    private fun TestScope.observe() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect() }
    }

    private fun ids() = viewModel.state.value.items.map { it.record.id }

    @Test
    fun `lists newest first with parsed content`() = runTest {
        observe()
        assertEquals(listOf(1L, 2L, 3L), ids())
        assertEquals(3, viewModel.state.value.totalCount)
        assertTrue(viewModel.state.value.items[1].content is CodeContent.Product)
    }

    @Test
    fun `filters by source and favourites`() = runTest {
        observe()
        viewModel.onEvent(HistoryEvent.FilterSelected(HistoryFilter.CREATED))
        assertEquals(listOf(3L), ids())
        viewModel.onEvent(HistoryEvent.FilterSelected(HistoryFilter.FAVORITES))
        assertEquals(listOf(1L), ids())
        viewModel.onEvent(HistoryEvent.FilterSelected(HistoryFilter.SCANNED))
        assertEquals(listOf(1L, 2L), ids())
    }

    @Test
    fun `search matches content and format names`() = runTest {
        observe()
        viewModel.onEvent(HistoryEvent.QueryChanged("hello"))
        assertEquals(listOf(3L), ids())
        viewModel.onEvent(HistoryEvent.QueryChanged("ean"))
        assertEquals(listOf(2L), ids())
        viewModel.onEvent(HistoryEvent.QueryChanged("nothing like this"))
        assertTrue(viewModel.state.value.items.isEmpty())
        assertEquals(3, viewModel.state.value.totalCount)
    }

    @Test
    fun `delete can be undone`() = runTest {
        observe()
        val item = viewModel.state.value.items.first { it.record.id == 2L }
        viewModel.effects.test {
            viewModel.onEvent(HistoryEvent.DeleteRequested(item))
            assertEquals(HistoryEffect.ItemDeleted, awaitItem())
        }
        assertEquals(listOf(1L, 3L), ids())
        viewModel.onEvent(HistoryEvent.UndoDelete)
        assertEquals(listOf(1L, 2L, 3L), ids())
    }

    @Test
    fun `favourite toggles and clear empties`() = runTest {
        observe()
        viewModel.onEvent(HistoryEvent.FavoriteToggled(viewModel.state.value.items.last()))
        assertTrue(repository.records.value.first { it.id == 3L }.isFavorite)
        viewModel.onEvent(HistoryEvent.ClearAll)
        assertEquals(0, viewModel.state.value.totalCount)
    }
}

package dev.samuelba.apps.core.testing

import dev.samuelba.apps.core.domain.codec.CodeEncoder
import dev.samuelba.apps.core.domain.codec.CodeImageExporter
import dev.samuelba.apps.core.domain.codec.CodeImageReader
import dev.samuelba.apps.core.domain.codec.ExportRequest
import dev.samuelba.apps.core.domain.repository.HistoryRepository
import dev.samuelba.apps.core.domain.repository.SettingsRepository
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeMatrix
import dev.samuelba.apps.core.model.CodeRecord
import dev.samuelba.apps.core.model.CodeSource
import dev.samuelba.apps.core.model.DetectedCode
import dev.samuelba.apps.core.model.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)

    override fun finished(description: Description) = Dispatchers.resetMain()
}

class FakeHistoryRepository(initial: List<CodeRecord> = emptyList()) : HistoryRepository {
    val records = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeAll(): Flow<List<CodeRecord>> =
        records.map { list -> list.sortedByDescending { it.createdAtMillis } }

    override fun observe(id: Long): Flow<CodeRecord?> = records.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun add(rawValue: String, format: CodeFormat, source: CodeSource): Long {
        val id = nextId++
        records.update { it + CodeRecord(id, rawValue, format, source, id, false) }
        return id
    }

    override suspend fun restore(record: CodeRecord) = records.update { it + record }

    override suspend fun setFavorite(id: Long, favorite: Boolean) =
        records.update { list -> list.map { if (it.id == id) it.copy(isFavorite = favorite) else it } }

    override suspend fun delete(id: Long) = records.update { list -> list.filterNot { it.id == id } }

    override suspend fun clear() = records.update { emptyList() }
}

class FakeSettingsRepository(initial: UserSettings = UserSettings()) : SettingsRepository {
    private val state = MutableStateFlow(initial)

    override val settings: Flow<UserSettings> = state

    override suspend fun update(transform: (UserSettings) -> UserSettings) = state.update(transform)
}

class FakeCodeEncoder : CodeEncoder {
    override fun encode(value: String, format: CodeFormat): Result<CodeMatrix> =
        if (format == CodeFormat.UNKNOWN) {
            Result.failure(IllegalArgumentException("unsupported"))
        } else {
            Result.success(CodeMatrix.of(21, if (format.isTwoDimensional) 21 else 1) { x, y -> (x + y) % 2 == 0 })
        }
}

class FakeCodeImageReader(var result: Result<List<DetectedCode>> = Result.success(emptyList())) : CodeImageReader {
    override suspend fun read(imageUri: String): Result<List<DetectedCode>> = result
}

class FakeCodeImageExporter(var result: Result<String> = Result.success("content://qrscanner/code.png")) : CodeImageExporter {
    val requests = mutableListOf<ExportRequest>()

    override suspend fun saveToGallery(request: ExportRequest): Result<String> = result.also { requests += request }

    override suspend fun exportForSharing(request: ExportRequest): Result<String> = result.also { requests += request }
}

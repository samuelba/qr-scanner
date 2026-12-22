package dev.samuelba.apps.core.data

import dev.samuelba.apps.core.data.local.CodeRecordDao
import dev.samuelba.apps.core.data.local.CodeRecordEntity
import dev.samuelba.apps.core.domain.repository.HistoryRepository
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeRecord
import dev.samuelba.apps.core.model.CodeSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class OfflineHistoryRepository @Inject constructor(
    private val dao: CodeRecordDao,
    private val clock: Clock,
) : HistoryRepository {

    override fun observeAll(): Flow<List<CodeRecord>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    override fun observe(id: Long): Flow<CodeRecord?> = dao.observe(id).map { it?.toModel() }

    override suspend fun add(rawValue: String, format: CodeFormat, source: CodeSource): Long {
        val now = clock.now()
        val existing = dao.find(rawValue, format.name, source.name)
        if (existing != null) {
            dao.touch(existing.id, now)
            return existing.id
        }
        return dao.upsert(
            CodeRecordEntity(
                rawValue = rawValue,
                format = format.name,
                source = source.name,
                createdAt = now,
                isFavorite = false,
            ),
        )
    }

    override suspend fun restore(record: CodeRecord) {
        dao.upsert(record.toEntity())
    }

    override suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun clear() = dao.clear()
}

fun interface Clock {
    fun now(): Long
}

private fun CodeRecordEntity.toModel() = CodeRecord(
    id = id,
    rawValue = rawValue,
    format = CodeFormat.fromName(format),
    source = CodeSource.entries.firstOrNull { it.name == source } ?: CodeSource.SCANNED,
    createdAtMillis = createdAt,
    isFavorite = isFavorite,
)

private fun CodeRecord.toEntity() = CodeRecordEntity(
    id = id,
    rawValue = rawValue,
    format = format.name,
    source = source.name,
    createdAt = createdAtMillis,
    isFavorite = isFavorite,
)

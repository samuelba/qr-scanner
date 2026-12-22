package dev.samuelba.apps.core.domain.repository

import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeRecord
import dev.samuelba.apps.core.model.CodeSource
import dev.samuelba.apps.core.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    fun observeAll(): Flow<List<CodeRecord>>

    fun observe(id: Long): Flow<CodeRecord?>

    /** Adds a record, or refreshes the timestamp of an identical one, and returns its id. */
    suspend fun add(rawValue: String, format: CodeFormat, source: CodeSource): Long

    suspend fun restore(record: CodeRecord)

    suspend fun setFavorite(id: Long, favorite: Boolean)

    suspend fun delete(id: Long)

    suspend fun clear()
}

interface SettingsRepository {
    val settings: Flow<UserSettings>

    suspend fun update(transform: (UserSettings) -> UserSettings)
}

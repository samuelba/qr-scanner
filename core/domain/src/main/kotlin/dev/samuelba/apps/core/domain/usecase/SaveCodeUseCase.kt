package dev.samuelba.apps.core.domain.usecase

import dev.samuelba.apps.core.domain.repository.HistoryRepository
import dev.samuelba.apps.core.domain.repository.SettingsRepository
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeSource
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class SaveCodeUseCase @Inject constructor(
    private val history: HistoryRepository,
    private val settings: SettingsRepository,
) {
    /** Returns the history id, or null when the person turned history off. */
    suspend operator fun invoke(rawValue: String, format: CodeFormat, source: CodeSource): Long? =
        if (settings.settings.first().saveHistory) history.add(rawValue, format, source) else null
}

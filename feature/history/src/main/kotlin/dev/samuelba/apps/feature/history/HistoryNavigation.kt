package dev.samuelba.apps.feature.history

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.samuelba.apps.core.model.CodeFormat
import kotlinx.serialization.Serializable

@Serializable
data object HistoryDestination

fun NavGraphBuilder.historyScreen(
    onOpen: (rawValue: String, format: CodeFormat, historyId: Long) -> Unit,
    onScan: () -> Unit,
) {
    composable<HistoryDestination> { HistoryEntry(onOpen = onOpen, onScan = onScan) }
}

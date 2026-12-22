package dev.samuelba.apps.feature.result

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data class ResultDestination(
    val rawValue: String,
    val format: String,
    val historyId: Long = -1L,
)

fun NavGraphBuilder.resultScreen(onBack: () -> Unit) {
    composable<ResultDestination> { ResultEntry(onBack = onBack) }
}

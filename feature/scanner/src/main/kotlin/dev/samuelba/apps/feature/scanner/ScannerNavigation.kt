package dev.samuelba.apps.feature.scanner

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.samuelba.apps.core.model.CodeFormat
import kotlinx.serialization.Serializable

@Serializable
data object ScanDestination

fun NavGraphBuilder.scannerScreen(onOpenResult: (rawValue: String, format: CodeFormat, historyId: Long?) -> Unit) {
    composable<ScanDestination> {
        ScannerEntry(onOpenResult = { code, historyId -> onOpenResult(code.rawValue, code.format, historyId) })
    }
}

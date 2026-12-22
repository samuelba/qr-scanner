package dev.samuelba.apps.feature.settings

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data object SettingsDestination

fun NavGraphBuilder.settingsScreen(onOpenLicenses: () -> Unit) {
    composable<SettingsDestination> { SettingsEntry(onOpenLicenses) }
}

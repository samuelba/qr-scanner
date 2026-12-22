package dev.samuelba.apps.feature.create

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data object CreateDestination

fun NavGraphBuilder.createScreen() {
    composable<CreateDestination> { CreateEntry() }
}

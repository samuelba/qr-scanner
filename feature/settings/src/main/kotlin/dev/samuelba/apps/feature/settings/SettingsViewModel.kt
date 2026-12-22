package dev.samuelba.apps.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.samuelba.apps.core.domain.repository.SettingsRepository
import dev.samuelba.apps.core.model.ThemeMode
import dev.samuelba.apps.core.model.UserSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(val settings: UserSettings = UserSettings(), val isLoaded: Boolean = false)

sealed interface SettingsEvent {
    data class ThemeSelected(val mode: ThemeMode) : SettingsEvent
    data class DynamicColorChanged(val enabled: Boolean) : SettingsEvent
    data class VibrateChanged(val enabled: Boolean) : SettingsEvent
    data class BeepChanged(val enabled: Boolean) : SettingsEvent
    data class SaveHistoryChanged(val enabled: Boolean) : SettingsEvent
    data class AutoCopyChanged(val enabled: Boolean) : SettingsEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<SettingsUiState> = repository.settings
        .map { SettingsUiState(it, isLoaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun onEvent(event: SettingsEvent) {
        viewModelScope.launch {
            repository.update { current ->
                when (event) {
                    is SettingsEvent.ThemeSelected -> current.copy(themeMode = event.mode)
                    is SettingsEvent.DynamicColorChanged -> current.copy(dynamicColor = event.enabled)
                    is SettingsEvent.VibrateChanged -> current.copy(vibrateOnScan = event.enabled)
                    is SettingsEvent.BeepChanged -> current.copy(beepOnScan = event.enabled)
                    is SettingsEvent.SaveHistoryChanged -> current.copy(saveHistory = event.enabled)
                    is SettingsEvent.AutoCopyChanged -> current.copy(autoCopy = event.enabled)
                }
            }
        }
    }
}

package dev.samuelba.apps.core.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val vibrateOnScan: Boolean = true,
    val beepOnScan: Boolean = false,
    val saveHistory: Boolean = true,
    val autoCopy: Boolean = false,
)

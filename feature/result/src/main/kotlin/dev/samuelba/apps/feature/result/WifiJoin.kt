package dev.samuelba.apps.feature.result

import android.content.Context
import android.content.Intent
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import dev.samuelba.apps.core.designsystem.component.copyToClipboard
import dev.samuelba.apps.core.designsystem.component.launchSafely
import dev.samuelba.apps.core.model.CodeContent
import dev.samuelba.apps.core.model.WifiSecurity

internal enum class WifiJoinOutcome { SAVED, ALREADY_SAVED, PASSWORD_COPIED, SETTINGS_OPENED, NO_APP }

/**
 * Returns an action that offers [network] to the system "Save network" dialog (Android 11+).
 * Where that is not possible it opens Wi-Fi settings and copies the password instead.
 */
@Composable
internal fun rememberWifiJoiner(network: CodeContent.Wifi?, onOutcome: (WifiJoinOutcome) -> Unit): () -> Unit {
    val context = LocalContext.current
    val latestNetwork by rememberUpdatedState(network)
    val latestOnOutcome by rememberUpdatedState(onOutcome)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val codes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) result.data?.addNetworkResults() else null
        when (addNetworkOutcome(codes)) {
            AddNetworkResult.SAVED -> latestOnOutcome(WifiJoinOutcome.SAVED)
            AddNetworkResult.ALREADY_SAVED -> latestOnOutcome(WifiJoinOutcome.ALREADY_SAVED)
            AddNetworkResult.FAILED -> latestNetwork?.let { latestOnOutcome(context.openWifiSettings(it)) }
            null -> Unit
        }
    }
    return join@{
        val wifi = latestNetwork ?: return@join
        val request = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) wifi.toSuggestion()?.let(::addNetworkIntent) else null
        val launched = request != null && runCatching { launcher.launch(request) }.isSuccess
        if (!launched) latestOnOutcome(context.openWifiSettings(wifi))
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun addNetworkIntent(suggestion: WifiNetworkSuggestion): Intent =
    Intent(Settings.ACTION_WIFI_ADD_NETWORKS)
        .putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(suggestion))

@RequiresApi(Build.VERSION_CODES.R)
private fun Intent.addNetworkResults(): List<Int>? = getIntegerArrayListExtra(Settings.EXTRA_WIFI_NETWORK_RESULT_LIST)

internal enum class AddNetworkResult { SAVED, ALREADY_SAVED, FAILED }

/** Reads the per-network results of the "Save network" dialog; null means the person declined. */
internal fun addNetworkOutcome(codes: List<Int>?): AddNetworkResult? = when {
    codes.isNullOrEmpty() -> null
    Settings.ADD_WIFI_RESULT_SUCCESS in codes -> AddNetworkResult.SAVED
    Settings.ADD_WIFI_RESULT_ALREADY_EXISTS in codes -> AddNetworkResult.ALREADY_SAVED
    else -> AddNetworkResult.FAILED
}

/** The system dialog cannot add WEP networks or invalid passphrases; those return null. */
@RequiresApi(Build.VERSION_CODES.R)
internal fun CodeContent.Wifi.toSuggestion(): WifiNetworkSuggestion? {
    if (ssid.isEmpty() || security == WifiSecurity.WEP) return null
    if (security != WifiSecurity.NONE && !password.isValidWpaPassphrase()) return null
    return runCatching {
        WifiNetworkSuggestion.Builder()
            .setSsid(ssid)
            .setIsHiddenSsid(hidden)
            .apply {
                when (security) {
                    WifiSecurity.WPA -> setWpa2Passphrase(password)
                    WifiSecurity.WPA3 -> setWpa3Passphrase(password)
                    WifiSecurity.NONE, WifiSecurity.WEP -> Unit
                }
            }
            .build()
    }.getOrNull()
}

private fun String.isValidWpaPassphrase(): Boolean = length in 8..63 && all { it.code in 0x20..0x7E }

internal fun Context.openWifiSettings(network: CodeContent.Wifi): WifiJoinOutcome {
    val password = network.password.takeIf { it.isNotEmpty() && network.security != WifiSecurity.NONE }
    password?.let { copyToClipboard(it, sensitive = true) }
    return when {
        !launchSafely(Intent(Settings.ACTION_WIFI_SETTINGS)) -> WifiJoinOutcome.NO_APP
        password != null -> WifiJoinOutcome.PASSWORD_COPIED
        else -> WifiJoinOutcome.SETTINGS_OPENED
    }
}

package dev.samuelba.apps.feature.result

import android.provider.Settings
import dev.samuelba.apps.core.model.CodeContent
import dev.samuelba.apps.core.model.WifiSecurity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WifiJoinTest {

    @Test
    fun `wpa2 networks become suggestions`() {
        val suggestion = CodeContent.Wifi("Home", "sparkle2027", WifiSecurity.WPA, hidden = true).toSuggestion()
        assertNotNull(suggestion)
        assertEquals("Home", suggestion!!.ssid)
        assertTrue(suggestion.isHiddenSsid)
    }

    @Test
    fun `wpa3 and open networks become suggestions`() {
        assertNotNull(CodeContent.Wifi("Home", "sparkle2027", WifiSecurity.WPA3, hidden = false).toSuggestion())
        assertNotNull(CodeContent.Wifi("Cafe", "", WifiSecurity.NONE, hidden = false).toSuggestion())
    }

    @Test
    fun `networks the dialog cannot add fall back`() {
        assertNull(CodeContent.Wifi("Old", "abcde", WifiSecurity.WEP, hidden = false).toSuggestion())
        assertNull(CodeContent.Wifi("Home", "short", WifiSecurity.WPA, hidden = false).toSuggestion())
        assertNull(CodeContent.Wifi("Home", "a".repeat(64), WifiSecurity.WPA, hidden = false).toSuggestion())
        assertNull(CodeContent.Wifi("Home", "", WifiSecurity.WPA3, hidden = false).toSuggestion())
        assertNull(CodeContent.Wifi("", "sparkle2027", WifiSecurity.WPA, hidden = false).toSuggestion())
    }

    @Test
    fun `dialog results are read`() {
        assertEquals(AddNetworkResult.SAVED, addNetworkOutcome(listOf(Settings.ADD_WIFI_RESULT_SUCCESS)))
        assertEquals(AddNetworkResult.ALREADY_SAVED, addNetworkOutcome(listOf(Settings.ADD_WIFI_RESULT_ALREADY_EXISTS)))
        assertEquals(AddNetworkResult.FAILED, addNetworkOutcome(listOf(Settings.ADD_WIFI_RESULT_ADD_OR_UPDATE_FAILED)))
        assertNull(addNetworkOutcome(null))
        assertNull(addNetworkOutcome(emptyList()))
    }
}

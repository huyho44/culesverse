package vn.hcmut.culesverse.domain.repository

import kotlinx.coroutines.flow.StateFlow

/** The backend address (Profile → Server settings): emulator default or the laptop's LAN IP. */
interface SettingsRepository {
    val serverUrl: StateFlow<String>

    fun setServerUrl(url: String)
}

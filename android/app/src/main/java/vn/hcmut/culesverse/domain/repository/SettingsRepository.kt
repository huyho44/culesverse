package vn.hcmut.culesverse.domain.repository

import kotlinx.coroutines.flow.StateFlow

/** The backend address: emulator default or the laptop's LAN IP. Debug builds only (Profile → Server settings). */
interface SettingsRepository {
    val serverUrl: StateFlow<String>

    fun setServerUrl(url: String)
}

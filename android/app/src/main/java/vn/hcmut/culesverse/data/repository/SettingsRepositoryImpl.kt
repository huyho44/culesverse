package vn.hcmut.culesverse.data.repository

import kotlinx.coroutines.flow.StateFlow
import vn.hcmut.culesverse.data.SessionStore
import vn.hcmut.culesverse.domain.repository.SettingsRepository

/** The address is stored next to the session (DataStore); ApiClient rebuilds Retrofit when it changes. */
class SettingsRepositoryImpl(private val store: SessionStore) : SettingsRepository {

    override val serverUrl: StateFlow<String> = store.baseUrl

    override fun setServerUrl(url: String) = store.setBaseUrl(url)
}

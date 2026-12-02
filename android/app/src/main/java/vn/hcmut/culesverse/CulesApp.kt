package vn.hcmut.culesverse

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.SessionStore

/** Manual dependency injection: one place that creates the long-lived objects. */
class AppContainer(app: Application) {
    val appScope = CoroutineScope(SupervisorJob())
    val session = SessionStore(app, appScope)
    val client = ApiClient(session)
}

class CulesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    companion object {
        lateinit var container: AppContainer
            private set
    }
}

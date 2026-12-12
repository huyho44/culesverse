package vn.hcmut.culesverse

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.PhotoReader
import vn.hcmut.culesverse.data.ServerImageMapper
import vn.hcmut.culesverse.data.SessionStore
import vn.hcmut.culesverse.data.local.CacheDatabase
import vn.hcmut.culesverse.data.repository.AdminRepositoryImpl
import vn.hcmut.culesverse.data.repository.AuthRepositoryImpl
import vn.hcmut.culesverse.data.repository.CommunityRepositoryImpl
import vn.hcmut.culesverse.data.repository.ContentRepositoryImpl
import vn.hcmut.culesverse.data.repository.MatchRepositoryImpl
import vn.hcmut.culesverse.data.repository.ModerationRepositoryImpl
import vn.hcmut.culesverse.data.repository.PlaceRepositoryImpl
import vn.hcmut.culesverse.data.repository.ProfileRepositoryImpl
import vn.hcmut.culesverse.data.repository.SettingsRepositoryImpl
import vn.hcmut.culesverse.data.repository.VenueRepositoryImpl
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.domain.repository.AuthRepository
import vn.hcmut.culesverse.domain.repository.CommunityRepository
import vn.hcmut.culesverse.domain.repository.ContentRepository
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.domain.repository.ModerationRepository
import vn.hcmut.culesverse.domain.repository.PlaceRepository
import vn.hcmut.culesverse.domain.repository.ProfileRepository
import vn.hcmut.culesverse.domain.repository.SettingsRepository
import vn.hcmut.culesverse.domain.repository.VenueRepository

/**
 * Manual dependency injection: the one place that creates the long-lived objects.
 * The data-layer objects are private, so screens can only reach the repository interfaces.
 */
class AppContainer(app: Application) {
    private val appScope = CoroutineScope(SupervisorJob())
    private val store = SessionStore(app, appScope)
    private val client = ApiClient(store)
    private val photos = PhotoReader(app)
    private val cache = CacheDatabase.create(app).cacheDao() // offline copies of news, fixtures, venues

    val auth: AuthRepository = AuthRepositoryImpl(client, store)
    val profile: ProfileRepository = ProfileRepositoryImpl(client, photos)
    val settings: SettingsRepository = SettingsRepositoryImpl(store)
    val content: ContentRepository = ContentRepositoryImpl(client, cache)
    val matches: MatchRepository = MatchRepositoryImpl(client, cache)
    val venues: VenueRepository = VenueRepositoryImpl(client, cache)
    val community: CommunityRepository = CommunityRepositoryImpl(client)
    val moderation: ModerationRepository = ModerationRepositoryImpl(client)
    val admin: AdminRepository = AdminRepositoryImpl(client, photos)
    val places: PlaceRepository = PlaceRepositoryImpl(app)

    /** Coil with its default settings, plus support for photos stored on our own server. */
    fun imageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(ServerImageMapper { store.baseUrl.value }) }
            .build()
}

class CulesApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /** Called once by Coil, the first time a screen shows an image. */
    override fun newImageLoader(context: PlatformContext): ImageLoader = container.imageLoader(context)

    companion object {
        lateinit var container: AppContainer
            private set
    }
}

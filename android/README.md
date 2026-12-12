# CulesVerse – Android app

Jetpack Compose client of the CulesVerse API. The UI follows the Figma file "CulesVerse"
(11 main screens + loading / empty / error states).

| | |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Build | AGP 9.4.1, Gradle 9.9.3, compileSdk 37.1, minSdk 26 |
| Network | Retrofit 3 + kotlinx.serialization, OkHttp 5 |
| Storage | DataStore (server address; session encrypted with an Android Keystore key, NFR-05), Room (offline cache, NFR-02) |

## Run it

1. Start the backend (see [../backend/README.md](../backend/README.md)): `docker compose up -d`, then `npm run start:dev`.
2. Open this `android/` folder in Android Studio and wait for the Gradle sync.
3. Optional, for one-tap demo sign-in: add to `android/local.properties`
   ```properties
   demo.password=<SEED_ADMIN_PASSWORD from backend/.env>
   ```
4. Create an emulator (Device Manager), then press **Run**.

The emulator reaches the computer at `http://10.0.2.2:3000/api/v1/` (the default).
On a real phone (same Wi-Fi), open **Profile → Server settings** (debug builds only) and enter `http://<laptop IP>:3000/api/v1/`.
Debug builds allow plain HTTP for this; release builds do not.

Android 17 blocks apps that target API 37 from the local network (10.0.2.2 or a LAN IP), so debug builds
target API 36 (`androidComponents` block in `app/build.gradle.kts`); release builds target API 37.

## Release build (deployed server)

| Build | Server | Notes |
|---|---|---|
| debug | local backend (`api.baseUrl`, default `http://10.0.2.2:3000/api/v1/`) | plain HTTP allowed, demo sign-in buttons if `demo.password` is set |
| release | `https://culesverse-api.icystone-0cd24900.eastasia.azurecontainerapps.io/api/v1/` (set in `app/build.gradle.kts`) | HTTPS only, no demo password inside the APK (NFR-05) |

Signed APK, either way:
- **Android Studio:** Build → Generate Signed App Bundle / APK → APK → choose or create a keystore → `release`.
  The APK is written to `app/release/app-release.apk`.
- **Command line:** put the keystore in `local.properties`, then run `.\gradlew.bat assembleRelease`
  (APK in `app/build/outputs/apk/release/`):
  ```properties
  release.storeFile=C:/Users/<you>/keys/culesverse-release.jks
  release.storePassword=...
  release.keyAlias=culesverse
  release.keyPassword=...
  ```

Raise `versionCode` and `versionName` in `app/build.gradle.kts` before each release.

If a build fails with `jlink executable ...redhat.java...jlink.exe does not exist`, Gradle is running on the Java of
a VS Code extension. `gradle/gradle-daemon-jvm.properties` prevents this by accepting only Android Studio's Java
(JetBrains 25). On a computer without it, the first build downloads it (about 600 MB).

Keep the keystore and its passwords outside Git; the same keystore must sign every later version,
otherwise phones refuse the update. The release and debug builds are signed differently, so uninstall one
before installing the other. Installers are shared through GitHub Releases, not committed.

The deployed server (Azure Container Apps) keeps one instance running, so it answers at once, also after
a long pause. Up to version 1.2 the release build used a Render server that slept after 15 minutes idle;
install 1.3 or later.

## Code structure

```
domain/                pure Kotlin: no Android, Retrofit or OkHttp types
  model/Models.kt      what the app shows (same field names as the backend JSON)
  model/ApiError.kt    the only failure type the UI sees (backend error code, NETWORK...)
  model/Session.kt     the signed-in user
  model/Cached.kt      a list saved on the device + the time of the refresh that saved it
  repository/          one interface per backend module (Auth, Content, Match, Venue,
                       Community, Moderation, Admin) + Settings; every call returns Result<T>
data/                  how the repositories are implemented
  remote/CulesApi.kt   all endpoints (Retrofit)
  remote/Dtos.kt       request bodies and error envelope (never leave the data layer)
  local/               Room offline cache: tables (CacheEntities.kt), queries (CacheDao.kt), database
  repository/          *RepositoryImpl: build requests, call CulesApi, map errors (ApiCall.kt),
                       save/read the offline copies (CacheSupport.kt)
  ApiClient.kt         Retrofit setup, token refresh, error parsing
  Photos.kt            shrinks a picked photo before the upload (venue photo, square profile picture)
  SessionStore.kt      session (encrypted) + server address, debug builds only (DataStore)
  KeystoreCipher.kt    AES-GCM with a key that stays in the Android Keystore (NFR-05)
CulesApp.kt            AppContainer: creates the data objects (private) and exposes the repositories
ui/
  Navigation.kt        routes, bottom bar, "sign in to continue" helper
  theme/Theme.kt       colour tokens from Figma
  common/              UiState + ViewModel helpers, shared components, date formatting
  news/
  matches/             Matches tab, match page (7 tabs), highlights player, lineup pitch, standings
  venues/  
  community/  
  profile/     
  admin/               Manage news, history, highlights, venues and watch parties; shared form (AdminCommon.kt)
```

Every screen follows the same pattern: a small ViewModel (`LoadViewModel` / `PagedViewModel`)
exposes a `UiState` (Loading / Success / Error), and the composable renders it with `StateContent`.
ViewModels receive the repository interfaces they need through their constructor
(`viewModel { MatchViewModel(id, CulesApp.container.matches) }`), so a test can pass a fake repository.

## Offline and slow network (NFR-02, NFR-03)

News, each Matches tab and Venues are **cache-first**: the screen shows the copy saved by the last
successful refresh at once (Room tables `cached_news`, `cached_matches`, `cached_venues`), then asks the
server. A successful answer replaces the copy and stamps `sync_state.last_success_at`; a failed one only
stamps `last_attempt_at`. Every request gives up after 8 seconds (`REQUEST_TIMEOUT_S` in `ApiClient.kt`).
When a reload fails, any screen keeps what it shows and adds a banner "You're offline / The server is not
responding · Showing data from … · Retry". With nothing saved yet the screen says "You're offline" with Retry.
The cache holds public content only (no tokens, votes or attendance).

To try it on the emulator: open the three tabs once, then stop the backend and restart the app;
start the backend again + Retry brings it back online.

## Unit tests

`.\gradlew.bat testDebugUnitTest` runs the JVM tests in `app/src/test` (time zones for NFR-04,
comment retry ids for FR-18).

Dependency rule: `ui` → `domain` ← `data`. The UI never imports `data`; only `AppContainer` knows the
implementations. The domain models keep `@Serializable` (a pure-Kotlin annotation) so Retrofit can decode
into them directly instead of duplicating every class as a DTO plus a mapper.

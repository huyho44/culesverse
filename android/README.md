# CulesVerse – Android app

Jetpack Compose client of the CulesVerse API. The UI follows the Figma file "CulesVerse"
(11 main screens + loading / empty / error states).

| | |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Build | AGP 9.4.1, Gradle 9.9.3, compileSdk 37.1, minSdk 26 |
| Network | Retrofit 3 + kotlinx.serialization, OkHttp 5 |
| Storage | DataStore (session and server address) |

## Run it

1. Start the backend (see [../backend/README.md](../backend/README.md)): `docker compose up -d`, then `npm run start:dev`.
2. Open this `android/` folder in Android Studio and wait for the Gradle sync.
3. Optional, for one-tap demo sign-in: add to `android/local.properties`
   ```properties
   demo.password=<SEED_ADMIN_PASSWORD from backend/.env>
   ```
4. Create an emulator (Device Manager), then press **Run**.

The emulator reaches the computer at `http://10.0.2.2:3000/api/v1/` (the default).
On a real phone (same Wi-Fi), open **Profile → Server settings** and enter `http://<laptop IP>:3000/api/v1/`.
Debug builds allow plain HTTP for this; release builds do not.

## Code structure

```
data/
  remote/Models.kt     JSON models, same field names as the backend
  remote/CulesApi.kt   all endpoints (Retrofit)
  ApiClient.kt         Retrofit setup, token refresh, error parsing (ApiError)
  SessionStore.kt      signed-in user + server address (DataStore)
ui/
  Navigation.kt        routes, bottom bar, "sign in to continue" helper
  theme/Theme.kt       colour tokens from Figma
  common/              UiState + ViewModel helpers, shared components, date formatting
  news/
  fixtures/
  venues/  
  community/  
  profile/     
  admin/
```

Every screen follows the same pattern: a small ViewModel (`LoadViewModel` / `PagedViewModel`)
exposes a `UiState` (Loading / Success / Error), and the composable renders it with `StateContent`.

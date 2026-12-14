package vn.hcmut.culesverse.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.BuildConfig
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.ProfileSummary
import vn.hcmut.culesverse.domain.model.UserProfile
import vn.hcmut.culesverse.domain.repository.ProfileRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.Avatar
import vn.hcmut.culesverse.ui.common.BorderButton
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.NavRow
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.TopBar
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.combineResults
import vn.hcmut.culesverse.ui.common.formatMonth
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.currentSession
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Muted

/** [summary] is null when only the numbers could not be loaded: the profile is still shown. */
data class ProfileData(val profile: UserProfile, val summary: ProfileSummary?)

/** FR-16: the signed-in user's profile, picture and numbers. */
class ProfileViewModel(private val repo: ProfileRepository) : LoadViewModel<ProfileData>({
    combineResults {
        val summary = async { repo.summary().getOrNull() }
        ProfileData(repo.profile().getOrThrow(), summary.await())
    }
}) {
    var savingPhoto by mutableStateOf(false)
        private set

    fun uploadAvatar(uri: String, onResult: (String) -> Unit) = changePhoto(onResult, "Photo updated") {
        repo.uploadAvatar(uri).map { it.avatarUrl }
    }

    fun removeAvatar(onResult: (String) -> Unit) = changePhoto(onResult, "Photo removed") {
        repo.removeAvatar().map { null }
    }

    private fun changePhoto(onResult: (String) -> Unit, done: String, change: suspend () -> Result<String?>) {
        if (savingPhoto) return
        savingPhoto = true
        viewModelScope.launch {
            change()
                .onSuccess { url ->
                    update { it.copy(profile = it.profile.copy(avatarUrl = url)) }
                    onResult(done)
                }
                .onFailure { onResult(it.asApiError().message) }
            savingPhoto = false
        }
    }

    /** [onDone] gets null when the change was saved, otherwise the error to show in the dialog. */
    fun save(displayName: String, city: String, onDone: (error: String?) -> Unit) {
        viewModelScope.launch {
            repo.update(displayName, city)
                .onSuccess { saved ->
                    update { it.copy(profile = saved) }
                    onDone(null)
                }
                .onFailure { onDone(it.asApiError().message) }
        }
    }
}

/**
 * The Profile tab (change log M-13): the same frame for every role, with the work of a moderator or
 * an administrator first. Guests see the sign-in form instead (FR-16).
 * Only the profile itself needs a connection, so the user can always sign out.
 */
@Composable
fun ProfileScreen() {
    val session = currentSession()
    if (session == null) {
        SignInScreen(showBack = false)
        return
    }
    val nav = LocalNav.current
    val message = rememberMessage()
    val scope = rememberCoroutineScope()
    // The key contains the user: after signing in with another account, nothing of the first one is shown.
    val vm: ProfileViewModel = viewModel(key = "profile-${session.userId}") { ProfileViewModel(CulesApp.container.profile) }
    val state by vm.state.collectAsState()
    val data = (state as? UiState.Success)?.data
    val summary = data?.summary
    var editing by remember { mutableStateOf(false) }
    var showServer by remember { mutableStateOf(false) }
    // The numbers change on other screens (attend, review, decide a report): reload when coming back.
    LaunchedEffect(session.userId) { vm.load(showSpinner = false) }

    Column(Modifier.verticalScroll(rememberScrollState())) {
        TopBar("Profile")
        ProfileHeader(data?.profile, session.displayName, session.role, vm, message)
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            (state as? UiState.Error)?.let { LoadError(it.error.message) { vm.load() } }

            if (session.role == "MODERATOR") {
                SectionTitle("Moderation")
                ReportsCard(summary?.pendingReports) { nav.navigate(Routes.MODERATION) }
                NavRow(Icons.Filled.History, "Moderation log", "Decisions of every moderator") { nav.navigate(Routes.MODERATION_LOG) }
            }
            if (session.role == "ADMIN") {
                SectionTitle("Manage content")
                NavRow(Icons.Filled.Dashboard, "Administration", "What is waiting, users, activity log") { nav.navigate(Routes.ADMIN_DASHBOARD) }
                NavRow(Icons.AutoMirrored.Filled.Article, "News", draftsLabel(summary?.newsDrafts)) { nav.navigate(Routes.ADMIN_NEWS) }
                NavRow(Icons.Filled.EmojiEvents, "Club history") { nav.navigate(Routes.ADMIN_HISTORY) }
                NavRow(Icons.Filled.SmartDisplay, "Match highlights") { nav.navigate(Routes.ADMIN_HIGHLIGHTS) }
                NavRow(Icons.Filled.Place, "Venues and watch parties") { nav.navigate(Routes.ADMIN_VENUES) }
                NavRow(Icons.AutoMirrored.Filled.MenuBook, "Daily stories") { nav.navigate(Routes.ADMIN_STORIES) }
                NavRow(Icons.Filled.HowToVote, "Polls") { nav.navigate(Routes.ADMIN_POLLS) }
                NavRow(Icons.Filled.Quiz, "Quiz questions") { nav.navigate(Routes.ADMIN_QUIZ) }
                NavRow(Icons.Filled.Sync, "Data sync", "Matches, standings, club, highlights") { nav.navigate(Routes.ADMIN_SYNC) }
            }

            SectionTitle("Your activity")
            if (session.role == "USER" && summary != null) ActivityTiles(summary)
            NavRow(Icons.Filled.CalendarMonth, "Your watch parties") { nav.navigate(Routes.MY_WATCH_PARTIES) }
            NavRow(Icons.Filled.Star, "Your venue reviews") { nav.navigate(Routes.MY_REVIEWS) }

            SectionTitle("Account")
            if (data != null) NavRow(Icons.Filled.Person, "Edit profile") { editing = true }
            if (BuildConfig.DEBUG) NavRow(Icons.Filled.Dns, "Server settings", "Debug build only") { showServer = true }
            Spacer(Modifier.height(16.dp))
            BorderButton("Sign out", color = Garnet, onClick = {
                scope.launch { CulesApp.container.auth.signOut() }
            })
            Text(
                "Version ${BuildConfig.VERSION_NAME}",
                color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        }
    }

    if (editing && data != null) {
        EditProfileDialog(data.profile, vm, onDismiss = { editing = false }, onSaved = { editing = false; message("Profile updated") })
    }
    if (showServer) ServerDialog { showServer = false }
}

/** "4 reports waiting"; without a number (offline) the card still opens the queue. */
internal fun reportsLabel(pending: Int?): String = when (pending) {
    null -> "Report queue"
    0 -> "No reports waiting"
    1 -> "1 report waiting"
    else -> "$pending reports waiting"
}

/** Second line of "News"; nothing when there is no draft or the number is unknown. */
internal fun draftsLabel(drafts: Int?): String? = when (drafts) {
    null, 0 -> null
    1 -> "1 draft to review"
    else -> "$drafts drafts to review"
}

private fun roleLabel(role: String): String? = when (role) {
    "ADMIN" -> "Administrator"
    "MODERATOR" -> "Moderator"
    else -> null
}

/** Picture, name, role, city and month of joining. [profile] is null until it is loaded. */
@Composable
private fun ProfileHeader(profile: UserProfile?, sessionName: String, role: String, vm: ProfileViewModel, message: (String) -> Unit) {
    val name = profile?.displayName ?: sessionName
    Row(
        Modifier.fillMaxWidth().background(Blue).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfilePhoto(profile, name, vm, message)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(name, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            roleLabel(role)?.let { Pill(it, Gold, Ink) }
            profile?.city?.let { Text(it, color = Color.White, fontSize = 13.sp) }
            formatMonth(profile?.createdAt)?.let { Text("Member since $it", color = Color.White, fontSize = 13.sp) }
        }
    }
}

/** Tapping the picture opens Android's photo picker, or first a menu when there is a picture to remove. */
@Composable
private fun ProfilePhoto(profile: UserProfile?, name: String, vm: ProfileViewModel, message: (String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    // The picker needs no storage permission: the app only gets the chosen picture.
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) vm.uploadAvatar(uri.toString(), message) // null: closed without choosing
    }
    val choose = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }

    Box(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = profile != null && !vm.savingPhoto) {
            if (profile?.avatarUrl == null) choose() else menu = true
        },
    ) {
        Avatar(name, size = 72.dp, background = Gold, color = Ink, url = profile?.avatarUrl)
        if (vm.savingPhoto) {
            CircularProgressIndicator(Modifier.size(72.dp), color = Color.White)
        } else if (profile != null) {
            Box(
                Modifier.align(Alignment.BottomEnd).size(26.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.PhotoCamera, "Change profile photo", tint = Blue, modifier = Modifier.size(16.dp)) }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Choose photo") }, onClick = { menu = false; choose() })
            DropdownMenuItem(text = { Text("Remove photo", color = Garnet) }, onClick = { menu = false; vm.removeAvatar(message) })
        }
    }
}

@Composable
private fun LoadError(text: String, onRetry: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Could not load your profile. $text", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onRetry) { Text("Retry") }
    }
}

@Composable
private fun ReportsCard(pending: Int?, onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Flag, null, tint = if (pending == 0) Muted else Garnet)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(reportsLabel(pending), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Open the report queue", color = Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ActivityTiles(s: ProfileSummary) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Watch parties" to s.watchPartyCount, "Reviews" to s.reviewCount, "Quizzes" to s.quizCount).forEach { (label, count) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Card).padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("$count", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(label, color = Muted, fontSize = 12.sp)
            }
        }
    }
}

/** PATCH /me, filled in with what is stored. An error is shown in the dialog, which stays open. */
@Composable
private fun EditProfileDialog(profile: UserProfile, vm: ProfileViewModel, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(profile.displayName) }
    var city by remember { mutableStateOf(profile.city.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val nameOk = name.trim().length >= 2 // the server's rule
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit profile") },
        text = {
            Column {
                OutlinedTextField(
                    name, { if (it.length <= 50) name = it },
                    label = { Text("Display name") }, singleLine = true, isError = !nameOk,
                    supportingText = { if (!nameOk) Text("Enter at least 2 characters.") },
                )
                OutlinedTextField(city, { if (it.length <= 100) city = it }, label = { Text("City (optional)") }, singleLine = true)
                error?.let { Text(it, color = Garnet, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            Button(enabled = nameOk && !saving, onClick = {
                saving = true
                vm.save(name.trim(), city.trim()) { failed ->
                    saving = false
                    error = failed
                    if (failed == null) onSaved()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * Backend address, only in debug builds: emulator http://10.0.2.2:3000/api/v1/ (or
 * http://127.0.0.1:3000/api/v1/ with adb reverse), real phone http://<laptop LAN IP>:3000/api/v1/
 * (same Wi-Fi). A release build always uses the deployed server (see startBaseUrl).
 */
@Composable
fun ServerDialog(onDismiss: () -> Unit) {
    val settings = CulesApp.container.settings
    var url by remember { mutableStateOf(settings.serverUrl.value) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Server address") },
        text = { OutlinedTextField(url, { url = it }, label = { Text("Base URL") }, singleLine = true) },
        confirmButton = { Button(onClick = { settings.setServerUrl(url); onDismiss() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

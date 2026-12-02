package vn.hcmut.culesverse.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.data.remote.RefreshRequest
import vn.hcmut.culesverse.data.remote.UpdateProfileRequest
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.Avatar
import vn.hcmut.culesverse.ui.common.BorderButton
import vn.hcmut.culesverse.ui.common.NavRow
import vn.hcmut.culesverse.ui.common.TopBar
import vn.hcmut.culesverse.ui.common.call
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.currentSession
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink

/** Figma 11: Profile. Guests see the sign-in form instead (FR-16). */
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
    var editing by remember { mutableStateOf(false) }
    var showServer by remember { mutableStateOf(false) }

    Column(Modifier.verticalScroll(rememberScrollState())) {
        TopBar("Profile")
        Column(
            Modifier.fillMaxWidth().background(Blue).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Avatar(session.displayName, size = 64.dp, background = Gold, color = Ink)
            Spacer(Modifier.height(10.dp))
            Text(session.displayName, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(roleLabel(session.role), color = Color.White, fontSize = 13.sp)
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            NavRow(Icons.Filled.Person, "Edit profile") { editing = true }
            if (session.role == "MODERATOR") NavRow(Icons.Filled.Flag, "Report queue (moderators)") { nav.navigate(Routes.MODERATION) }
            if (session.role == "ADMIN") NavRow(Icons.AutoMirrored.Filled.Article, "Manage news (admins)") { nav.navigate(Routes.ADMIN_NEWS) }
            NavRow(Icons.Filled.Dns, "Server settings") { showServer = true }
            Spacer(Modifier.height(16.dp))
            BorderButton("Sign out", color = Garnet, onClick = {
                scope.launch {
                    // Revoke the refresh token on the server; sign out locally even if offline.
                    call { logout(RefreshRequest(session.refreshToken)) }
                    CulesApp.container.session.clear()
                }
            })
        }
    }

    if (editing) EditProfileDialog(onDismiss = { editing = false }, onSaved = { editing = false; message("Profile updated") })
    if (showServer) ServerDialog { showServer = false }
}

private fun roleLabel(role: String) = when (role) {
    "ADMIN" -> "Administrator"
    "MODERATOR" -> "Moderator"
    else -> "Member"
}

/** PATCH /me: only the fields that were filled in are sent. */
@Composable
private fun EditProfileDialog(onDismiss: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val message = rememberMessage()
    var name by remember { mutableStateOf(CulesApp.container.session.current?.displayName.orEmpty()) }
    var city by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit profile") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Display name") }, singleLine = true)
                OutlinedTextField(city, { city = it }, label = { Text("City (optional)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                scope.launch {
                    call { updateMe(UpdateProfileRequest(name.trim().ifEmpty { null }, city.trim().ifEmpty { null })) }
                        .onSuccess { onSaved() }
                        .onFailure { message(it.message ?: "Could not save") }
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * Backend address. Emulator: http://10.0.2.2:3000/api/v1/ ;
 * real phone: http://<laptop LAN IP>:3000/api/v1/ (same Wi-Fi).
 */
@Composable
fun ServerDialog(onDismiss: () -> Unit) {
    val store = CulesApp.container.session
    var url by remember { mutableStateOf(store.baseUrl.value) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Server address") },
        text = { OutlinedTextField(url, { url = it }, label = { Text("Base URL") }, singleLine = true) },
        confirmButton = { Button(onClick = { store.setBaseUrl(url); onDismiss() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

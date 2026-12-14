package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.ManagedUser
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.Avatar
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.formatMonth
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.currentSession
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Muted

/** The filter chips: (role, status) to ask for; null = any. */
private val USER_FILTERS: List<Triple<String, String?, String?>> = listOf(
    Triple("Everyone", null, null),
    Triple("Administrators", "ADMIN", null),
    Triple("Moderators", "MODERATOR", null),
    Triple("Suspended", null, "SUSPENDED"),
)

internal val ROLES = listOf("USER" to "Member", "MODERATOR" to "Moderator", "ADMIN" to "Administrator")

internal fun roleLabel(role: String): String = ROLES.firstOrNull { it.first == role }?.second ?: role

/** The search of the Users screen; read by the loader at every (re)load. */
class UserFilter(var query: String = "", var role: String? = null, var status: String? = null)

/**
 * A-21: user accounts (Table 2.1.1, "manage user accounts"). One ViewModel for the screen: a new
 * search or filter replaces the list.
 */
class AdminUsersViewModel(private val repo: AdminRepository, private val filter: UserFilter = UserFilter()) :
    PagedViewModel<ManagedUser>({ cursor -> repo.users(filter.query, filter.role, filter.status, cursor) }) {

    /** Loads the first page for a new search; nothing happens when it did not change. */
    fun search(query: String, role: String?, status: String?) {
        if (query == filter.query && role == filter.role && status == filter.status) return
        filter.query = query
        filter.role = role
        filter.status = status
        refresh()
    }

    private fun apply(call: suspend () -> Result<ManagedUser>, done: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            call()
                .onSuccess { user -> replaceItem({ it.id == user.id }) { user }; onResult(done) }
                .onFailure { onResult(it.asApiError().message) }
        }
    }

    fun setRole(user: ManagedUser, role: String, onResult: (String) -> Unit) =
        apply({ repo.setUserRole(user.id, role) }, "${user.displayName} is now ${roleLabel(role).lowercase()}", onResult)

    fun setSuspended(user: ManagedUser, suspended: Boolean, onResult: (String) -> Unit) = apply(
        { repo.setUserStatus(user.id, if (suspended) "SUSPENDED" else "ACTIVE") },
        if (suspended) "${user.displayName} is suspended" else "${user.displayName} can sign in again",
        onResult,
    )
}

/** Opened from the administrator's dashboard. */
@Composable
fun AdminUsersScreen() {
    val nav = LocalNav.current
    val me = currentSession()?.userId
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var typed by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var managing by remember { mutableStateOf<ManagedUser?>(null) }
    // Ask the server once typing pauses, not at every letter.
    LaunchedEffect(typed) { delay(400); query = typed.trim() }
    val vm: AdminUsersViewModel = viewModel { AdminUsersViewModel(CulesApp.container.admin) }
    LaunchedEffect(filter, query) {
        val (_, role, status) = USER_FILTERS[filter]
        vm.search(query, role, status)
    }
    val message = rememberMessage()
    val state by vm.state.collectAsState()

    Screen("Users", onBack = nav::popBackStack) {
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            placeholder = { Text("Search by name or e-mail") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
        )
        ChipRow(USER_FILTERS.map { it.first }, filter, { filter = it })
        StateContent(state, { vm.refresh() }, errorTitle = "Could not load accounts") { list ->
            if (list.items.isEmpty()) {
                EmptyState(Icons.Filled.Group, "No account found", "Try another name or filter.")
                return@StateContent
            }
            LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list.items, key = { it.id }) { u ->
                    UserCard(u, isMe = u.id == me) { managing = u }
                }
                loadMoreItem(list, vm::loadMore)
            }
        }
    }

    managing?.let { u ->
        ManageUserDialog(
            u,
            onDismiss = { managing = null },
            onRole = { vm.setRole(u, it, message) },
            onSuspend = { vm.setSuspended(u, it, message) },
        )
    }
}

@Composable
private fun UserCard(u: ManagedUser, isMe: Boolean, onClick: () -> Unit) {
    CardBox(onClick = if (isMe) null else onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(u.displayName, url = u.avatarUrl)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(u.displayName + if (isMe) " (you)" else "", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(u.email, color = Muted, fontSize = 12.sp)
                Text("Joined ${formatMonth(u.createdAt) ?: "–"}", color = Muted, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (u.role != "USER") Pill(roleLabel(u.role).uppercase(), if (u.role == "ADMIN") Blue else Gold, if (u.role == "ADMIN") Color.White else Ink)
                if (u.status == "SUSPENDED") Pill("SUSPENDED", Garnet)
            }
        }
    }
}

/** Role and suspension of one account; suspending asks first, because it signs the user out at once. */
@Composable
private fun ManageUserDialog(u: ManagedUser, onDismiss: () -> Unit, onRole: (String) -> Unit, onSuspend: (Boolean) -> Unit) {
    var role by remember { mutableStateOf(u.role) }
    var confirmSuspend by remember { mutableStateOf(false) }
    val suspended = u.status == "SUSPENDED"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(u.displayName) },
        text = {
            Column {
                Text(u.email, color = Muted, fontSize = 13.sp)
                Spacer(Modifier.padding(4.dp))
                Text("Role", fontWeight = FontWeight.Bold)
                ROLES.forEach { (code, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = role == code, onClick = { role = code })
                        Text(label)
                    }
                }
                Text(
                    "Moderators handle reports. Administrators manage content, data and accounts.",
                    color = Muted, fontSize = 12.sp,
                )
                Spacer(Modifier.padding(4.dp))
                TextButton(onClick = { if (suspended) { onSuspend(false); onDismiss() } else confirmSuspend = true }) {
                    Text(if (suspended) "Reactivate the account" else "Suspend the account", color = if (suspended) Blue else Garnet)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (role != u.role) onRole(role); onDismiss() }, enabled = role != u.role) { Text("Save role") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )

    if (confirmSuspend) {
        ConfirmDialog(
            "Suspend ${u.displayName}?",
            "They are signed out on every device at once and cannot sign in until you reactivate the account. Their comments and reviews stay.",
            "Suspend",
            onDismiss = { confirmSuspend = false },
        ) { onSuspend(true); onDismiss() }
    }
}

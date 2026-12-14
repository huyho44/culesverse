package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.AuditEntry
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Muted

/** What was changed, in words: "news" -> "article". */
internal fun auditTargetLabel(targetType: String): String = when (targetType) {
    "news" -> "article"
    "history" -> "history entry"
    "stories" -> "story"
    "highlights" -> "highlight"
    "venues" -> "venue"
    "watch-parties" -> "watch party"
    "polls" -> "poll"
    "quiz-questions" -> "quiz question"
    "users" -> "account"
    "reports" -> "report"
    else -> targetType.replace('-', ' ')
}

/** One entry as a sentence without its subject: "published an article", "ran the standings sync". */
internal fun auditActionText(e: AuditEntry): String {
    val target = auditTargetLabel(e.targetType)
    val a = e.action
    return when {
        a.startsWith("SYNC_") -> "ran the ${a.removePrefix("SYNC_").lowercase()} sync"
        a.startsWith("ROLE_") -> "made an account ${a.removePrefix("ROLE_").lowercase()}"
        else -> when (a) {
            "CREATE" -> "created a $target"
            "UPDATE" -> "edited a $target"
            "PUBLISHED" -> "published a $target"
            "WITHDRAWN" -> "withdrew a $target"
            "OPEN" -> "opened a $target"
            "CLOSED" -> "closed a $target"
            "ACTIVATED" -> "turned on a $target"
            "DEACTIVATED" -> "turned off a $target"
            "HIDE" -> "hid reported content"
            "DISMISS" -> "dismissed a report"
            "SUSPENDED" -> "suspended an account"
            "ACTIVE" -> "reactivated an account"
            "REMOVE_AVATAR" -> "removed a profile picture"
            "UPLOAD_PHOTO" -> "changed the photo of a $target"
            "REMOVE_PHOTO" -> "removed the photo of a $target"
            "IMPORT_NEWS" -> "imported news"
            "IMPORT_HIGHLIGHTS" -> "imported highlights"
            "AUTO_POLLS" -> "opened the match polls"
            else -> "${a.lowercase().replace('_', ' ')} $target"
        }
    }.replace(" a article", " an article").replace(" a account", " an account")
}

/** The log, one page at a time; the loader reads the whole log or only its moderation part. */
class AuditLogViewModel(loader: suspend (String?) -> Result<Page<AuditEntry>>) : PagedViewModel<AuditEntry>(loader)

/** Who did what, newest first (A-21). Opened from the dashboard (administrators) or the Profile tab (moderators). */
@Composable
fun AuditLogScreen(moderation: Boolean) {
    val nav = LocalNav.current
    val vm: AuditLogViewModel = viewModel(key = "audit-$moderation") {
        val container = CulesApp.container
        AuditLogViewModel { cursor ->
            if (moderation) container.moderation.moderationLog(cursor) else container.admin.auditLog(cursor)
        }
    }
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { if (vm.state.value !is UiState.Loading) vm.refresh(showProgress = false) }

    Screen(if (moderation) "Moderation log" else "Activity log", onBack = nav::popBackStack) {
        StateContent(state, { vm.refresh() }, errorTitle = "Could not load the log") { list ->
            if (list.items.isEmpty()) {
                EmptyState(Icons.Filled.History, "Nothing yet", "Changes appear here as soon as they are made.")
                return@StateContent
            }
            LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list.items, key = { it.id }) { AuditRow(it) }
                loadMoreItem(list, vm::loadMore)
            }
        }
    }
}

@Composable
internal fun AuditRow(e: AuditEntry) {
    CardBox {
        Text("${e.actor.displayName} ${auditActionText(e)}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        e.summary?.let { Text(it, color = Blue, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        Text(formatRelative(e.createdAt), color = Muted, fontSize = 12.sp)
    }
}

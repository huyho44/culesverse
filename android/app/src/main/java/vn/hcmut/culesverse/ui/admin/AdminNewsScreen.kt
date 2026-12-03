package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.NewsDraft
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.theme.Muted

/** FR-25: create news (always a DRAFT first), then publish or withdraw it. */
class AdminNewsViewModel(
    status: String,
    private val repo: AdminRepository,
) : LoadViewModel<List<NewsItem>>({ repo.news(status) }) {
    fun create(draft: NewsDraft, onResult: (String) -> Unit) {
        viewModelScope.launch {
            repo.createNews(draft)
                .onSuccess { onResult("Draft created"); load(showSpinner = false) }
                .onFailure { onResult(it.message ?: "Could not create") }
        }
    }

    fun setStatus(id: String, status: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            repo.setNewsStatus(id, status)
                .onSuccess { onResult("Status: ${status.lowercase()}"); load(showSpinner = false) }
                .onFailure { onResult(it.message ?: "Could not update") }
        }
    }
}

private val STATUSES = listOf("DRAFT" to "Drafts", "PUBLISHED" to "Published", "WITHDRAWN" to "Withdrawn")

@Composable
fun AdminNewsScreen() {
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    val status = STATUSES[tab].first
    val vm: AdminNewsViewModel = viewModel(key = "admin-news-$status") { AdminNewsViewModel(status, CulesApp.container.admin) }
    val message = rememberMessage()
    val state by vm.state.collectAsState()

    Screen("Manage news", onBack = nav::popBackStack, actions = {
        IconButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, "New article", tint = Color.White) }
    }) {
        ChipRow(STATUSES.map { it.second }, tab, { tab = it })
        StateContent(state, { vm.load() }, errorTitle = "Could not load news") { items ->
            if (items.isEmpty()) {
                EmptyState(Icons.AutoMirrored.Filled.Article, "Nothing here", "No articles with this status.", "New article") { creating = true }
                return@StateContent
            }
            LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(items, key = { it.id }) { n ->
                    CardBox {
                        Text(n.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("${n.publisher ?: "No source"} · ${formatRelative(n.publishedAt)}", color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        if (n.status == "PUBLISHED") LightButton("Withdraw", { vm.setStatus(n.id, "WITHDRAWN", message) }, Modifier.fillMaxWidth())
                        else BlueButton("Publish", { vm.setStatus(n.id, "PUBLISHED", message) }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    if (creating) CreateNewsDialog(onDismiss = { creating = false }) { request ->
        creating = false
        vm.create(request, message)
    }
}

@Composable
private fun CreateNewsDialog(onDismiss: () -> Unit, onCreate: (NewsDraft) -> Unit) {
    var title by remember { mutableStateOf("") }
    var publisher by remember { mutableStateOf("FC Barcelona") }
    var summary by remember { mutableStateOf("") }
    var official by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New article") },
        text = {
            Column {
                OutlinedTextField(title, { title = it }, label = { Text("Title") })
                OutlinedTextField(publisher, { publisher = it }, label = { Text("Source / publisher") }, singleLine = true)
                OutlinedTextField(summary, { summary = it }, label = { Text("Summary") }, minLines = 3)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Checkbox(official, { official = it })
                    Text("Official club news")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(NewsDraft(title.trim(), publisher.trim(), summary.trim().ifEmpty { null }, isOfficial = official)) },
                enabled = title.isNotBlank() && publisher.isNotBlank(),
            ) { Text("Create draft") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

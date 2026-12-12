package vn.hcmut.culesverse.ui.club

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.HistoryEntry
import vn.hcmut.culesverse.domain.repository.ContentRepository
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Muted

/** FR-02 milestones, trophies and legends (moved here from NewsScreen.kt unchanged). */
class HistoryViewModel(repo: ContentRepository) : LoadViewModel<List<HistoryEntry>>({ repo.history() })

internal val CATEGORIES = listOf("MILESTONE" to "Milestones", "TROPHY" to "Trophies", "LEGEND" to "Legends")

/** The "History" section of the Club tab (was the "Club History" tab of News). */
@Composable
fun ClubHistory(vm: HistoryViewModel = viewModel { HistoryViewModel(CulesApp.container.content) }) {
    var category by rememberSaveable { mutableIntStateOf(0) }
    val state by vm.state.collectAsState()
    Column {
        ChipRow(CATEGORIES.map { it.second }, category, { category = it })
        StateContent(state, { vm.load() }, errorTitle = "Could not load club history") { entries ->
            val shown = entries.filter { it.category == CATEGORIES[category].first }
            if (shown.isEmpty()) {
                EmptyState(Icons.Filled.EmojiEvents, "Nothing here yet", "No entries in this category.")
                return@StateContent
            }
            // One scroll position per category: a newly opened category starts at its first entry.
            LazyColumn(
                state = key(category) { rememberLazyListState() },
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(shown, key = { _, e -> e.id }) { i, e -> HistoryRow(e, if (i % 2 == 0) Blue else Garnet) }
            }
        }
    }
}

/** One entry of the timeline; also the preview in the administrator's form (FR-25). */
@Composable
internal fun HistoryRow(e: HistoryEntry, yearColor: Color) {
    Row {
        Text(
            historyYear(e.eventDate, e.periodLabel),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(64.dp).clip(CircleShape).background(yearColor).padding(vertical = 6.dp),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.width(12.dp))
        CardBox(Modifier.weight(1f)) {
            Text(e.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            historyWhen(e.eventDate, e.periodLabel)?.let { Text(it, color = yearColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            e.description?.let { Spacer(Modifier.height(4.dp)); Text(it, color = Muted, fontSize = 13.sp) }
            e.source?.let { Spacer(Modifier.height(4.dp)); Text("Source: $it", color = Muted, fontSize = 11.sp) }
        }
    }
}

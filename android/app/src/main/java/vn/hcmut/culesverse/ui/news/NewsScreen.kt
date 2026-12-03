package vn.hcmut.culesverse.ui.news

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.HistoryEntry
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.repository.ContentRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.Logo
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.Stripes
import vn.hcmut.culesverse.ui.common.TextTabs
import vn.hcmut.culesverse.ui.common.TopBar
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Muted

/** FR-01 + NFR-02: the saved first page shows at once, then it is refreshed from the server. */
class NewsViewModel(repo: ContentRepository) :
    PagedViewModel<NewsItem>(loader = { cursor -> repo.news(cursor) }, saved = { repo.savedNews() })
class HistoryViewModel(repo: ContentRepository) : LoadViewModel<List<HistoryEntry>>({ repo.history() })
class NewsDetailViewModel(id: String, repo: ContentRepository) : LoadViewModel<NewsItem>({ repo.newsItem(id) })

/** Figma 01 + 02: News tab with "Updates" and "Club History". */
@Composable
fun NewsScreen() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TopBar("") { Logo(onBlue = true); Spacer(Modifier.width(16.dp)) }
        TextTabs(listOf("Updates", "Club History"), tab) { tab = it }
        if (tab == 0) UpdatesTab() else HistoryTab()
    }
}

// ---------- Updates (FR-01) ----------

@Composable
private fun UpdatesTab(vm: NewsViewModel = viewModel { NewsViewModel(CulesApp.container.content) }) {
    val nav = LocalNav.current
    val state by vm.state.collectAsState()
    StateContent(state, vm::refresh, errorTitle = "Could not load news") { list ->
        if (list.items.isEmpty()) {
            EmptyState(Icons.AutoMirrored.Filled.Article, "No news yet", "Published club news will appear here.")
            return@StateContent
        }
        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(list.items, key = { _, n -> n.id }) { i, n ->
                val open = { nav.navigate(Routes.news(n.id)) }
                if (i == 0) FeaturedNews(n, open) else NewsRow(n, open)
            }
            loadMoreItem(list, vm::loadMore)
        }
    }
}

/** "FC Barcelona | 5 Nov 2026" — missing values say so instead of disappearing (NFR-04). */
private fun sourceLine(n: NewsItem) = "${n.publisher ?: "Unknown source"}  |  ${formatDate(n.publishedAt)}"

@Composable
private fun FeaturedNews(n: NewsItem, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).background(Card).clickable(onClick = onClick)) {
        Stripes(Modifier.fillMaxWidth().height(120.dp))
        Column(Modifier.padding(14.dp)) {
            Row {
                if (n.isOfficial) { Pill("OFFICIAL", Blue); Spacer(Modifier.width(8.dp)) }
                Text(sourceLine(n), color = Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(n.title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun NewsRow(n: NewsItem, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Stripes(Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)), count = 2)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(n.title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Row {
                if (n.isOfficial) { Pill("OFFICIAL", Card, Blue); Spacer(Modifier.width(8.dp)) }
                Text(sourceLine(n), color = Muted, fontSize = 12.sp)
            }
        }
    }
}

// ---------- Club History (FR-02, FR-03) ----------

private val CATEGORIES = listOf("MILESTONE" to "Milestones", "TROPHY" to "Trophies", "LEGEND" to "Legends")

@Composable
private fun HistoryTab(vm: HistoryViewModel = viewModel { HistoryViewModel(CulesApp.container.content) }) {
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
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(shown, key = { _, e -> e.id }) { i, e -> HistoryRow(e, if (i % 2 == 0) Blue else Garnet) }
            }
        }
    }
}

@Composable
private fun HistoryRow(e: HistoryEntry, yearColor: Color) {
    Row {
        val year = e.eventDate?.take(4) ?: e.periodLabel ?: "—"
        Text(
            year,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(64.dp).clip(CircleShape).background(yearColor).padding(vertical = 6.dp),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.width(12.dp))
        CardBox(Modifier.weight(1f)) {
            Text(e.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            e.description?.let { Spacer(Modifier.height(4.dp)); Text(it, color = Muted, fontSize = 13.sp) }
            e.source?.let { Spacer(Modifier.height(4.dp)); Text("Source: $it", color = Muted, fontSize = 11.sp) }
        }
    }
}

// ---------- News detail ----------

@Composable
fun NewsDetailScreen(id: String) {
    val vm: NewsDetailViewModel = viewModel(key = "news-$id") { NewsDetailViewModel(id, CulesApp.container.content) }
    val nav = LocalNav.current
    val uri = LocalUriHandler.current
    val state by vm.state.collectAsState()
    Screen("News", onBack = nav::popBackStack) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load this article") { n ->
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Stripes(Modifier.fillMaxWidth().height(160.dp))
                Column(Modifier.padding(16.dp)) {
                    if (n.isOfficial) Pill("OFFICIAL", Blue)
                    Spacer(Modifier.height(8.dp))
                    Text(n.title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("${n.publisher ?: "Unknown source"}  |  ${formatDateTime(n.publishedAt)}", color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(16.dp))
                    Text(n.body ?: n.summary ?: "No text available.", fontSize = 15.sp, lineHeight = 22.sp)
                    n.sourceUrl?.let { url ->
                        Spacer(Modifier.height(20.dp))
                        LightButton(
                            "Open original source",
                            { runCatching { uri.openUri(url) } },
                            Modifier.fillMaxWidth(),
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                        )
                    }
                }
            }
        }
    }
}

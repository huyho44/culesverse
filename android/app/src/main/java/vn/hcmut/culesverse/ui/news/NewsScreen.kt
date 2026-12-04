package vn.hcmut.culesverse.ui.news

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.HistoryEntry
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.repository.ContentRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.NewsImage
import vn.hcmut.culesverse.ui.common.Logo
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.TextTabs
import vn.hcmut.culesverse.ui.common.TopBar
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Line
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

/**
 * "[OFFICIAL] FC Barcelona · 2 h ago": where the article comes from and when it was published.
 * Missing values say so instead of disappearing (NFR-04).
 */
@Composable
private fun SourceLine(n: NewsItem) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (n.isOfficial) { Pill("OFFICIAL", Blue); Spacer(Modifier.width(8.dp)) }
        Text(
            "${n.publisher ?: "Unknown source"}  ·  ${formatRelative(n.publishedAt)}",
            color = Muted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The newest article: a big 16:9 picture, then source, title and a 3-line summary. */
@Composable
internal fun FeaturedNews(n: NewsItem, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).background(Card).clickable(onClick = onClick)) {
        NewsImage(n.thumbnailUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        Column(Modifier.padding(14.dp)) {
            SourceLine(n)
            Spacer(Modifier.height(8.dp))
            Text(n.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 23.sp)
            n.summary?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = Muted, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Every other article: text on the left, a square picture on the right (like most news apps). */
@Composable
internal fun NewsRow(n: NewsItem, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row {
            Column(Modifier.weight(1f)) {
                SourceLine(n)
                Spacer(Modifier.height(4.dp))
                Text(n.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                n.summary?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, color = Muted, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(12.dp))
            NewsImage(n.thumbnailUrl, Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)), stripes = 2)
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = Line)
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

/**
 * FR-01: picture, source, publish time, title, summary (and body when the club wrote one),
 * then a button to the original article. Imported items have no body: the summary is shown
 * and the full text stays on the publisher's site.
 */
@Composable
fun NewsDetailScreen(id: String) {
    val vm: NewsDetailViewModel = viewModel(key = "news-$id") { NewsDetailViewModel(id, CulesApp.container.content) }
    val nav = LocalNav.current
    val uri = LocalUriHandler.current
    val state by vm.state.collectAsState()
    Screen("News", onBack = nav::popBackStack) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load this article") { n ->
            Column(Modifier.verticalScroll(rememberScrollState())) {
                NewsImage(n.thumbnailUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (n.isOfficial) { Pill("OFFICIAL", Blue); Spacer(Modifier.width(8.dp)) }
                        Text(n.publisher ?: "Unknown source", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(n.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Published ${formatDateTime(n.publishedAt)}", color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(16.dp))
                    n.summary?.let {
                        Text(it, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(12.dp))
                    }
                    when {
                        n.body != null -> Text(n.body, fontSize = 15.sp, lineHeight = 22.sp)
                        n.summary == null -> Text("No text available.", color = Muted, fontSize = 15.sp)
                    }
                    n.sourceUrl?.let { url ->
                        Spacer(Modifier.height(20.dp))
                        BlueButton(
                            "Read full article" + (n.publisher?.let { " on $it" } ?: ""),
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

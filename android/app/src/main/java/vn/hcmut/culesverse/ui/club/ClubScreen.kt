package vn.hcmut.culesverse.ui.club

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.ClubProfile
import vn.hcmut.culesverse.domain.model.Coach
import vn.hcmut.culesverse.domain.model.Squad
import vn.hcmut.culesverse.domain.model.SquadPlayer
import vn.hcmut.culesverse.domain.model.Transfer
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.domain.repository.ContentRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.NewsImage
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.combineResults
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.currentSession
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Green
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Muted

/** Profile and squad together: the overview draws from both, the squad grid from the second. */
data class ClubInfo(val club: ClubProfile, val squad: Squad)

/** FR-03 + A-11: club profile, coach, squad and leaders, loaded in parallel. */
class ClubViewModel(repo: ContentRepository, private val admin: AdminRepository) : LoadViewModel<ClubInfo>({
    combineResults {
        val club = async { repo.club().getOrThrow() }
        val squad = async { repo.squad().getOrThrow() }
        ClubInfo(club.await(), squad.await())
    }
}) {
    /** Administrators: import the club data from the provider now instead of waiting for the night run. */
    fun syncNow(onResult: (String) -> Unit) {
        viewModelScope.launch {
            admin.syncClub()
                .onSuccess {
                    onResult("Club data updated: ${it.inSquad} players, ${it.newTransfers} new transfer(s)")
                    load(showSpinner = false)
                }
                .onFailure { onResult(it.asApiError().message) }
        }
    }
}

/** Transfers in one direction ("IN", "OUT" or null = both), newest first, page by page. */
class TransfersViewModel(direction: String?, repo: ContentRepository) :
    PagedViewModel<Transfer>(loader = { cursor -> repo.transfers(direction, cursor) })

private val SECTIONS = listOf("Overview", "Squad", "Transfers", "History")

/** News > Club: the club information tab (replaces "Club History", which is now its last section). */
@Composable
fun ClubTab() {
    var section by rememberSaveable { mutableIntStateOf(0) }
    val vm: ClubViewModel = viewModel { ClubViewModel(CulesApp.container.content, CulesApp.container.admin) }
    Column {
        ChipRow(SECTIONS, section) { section = it }
        when (section) {
            0, 1 -> {
                val state by vm.state.collectAsState()
                StateContent(state, { vm.load() }, errorTitle = "Could not load club information") { info ->
                    if (section == 0) Overview(info, vm) else SquadGrid(info.squad)
                }
            }
            2 -> TransfersSection()
            else -> ClubHistory()
        }
    }
}

// ---------- Overview ----------

@Composable
private fun Overview(info: ClubInfo, vm: ClubViewModel) {
    val nav = LocalNav.current
    val club = info.club
    var metric by rememberSaveable { mutableStateOf("goals") }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        item { ClubHero(club) }
        item {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(club.foundedYear?.toString() ?: MISSING, "Founded", Modifier.weight(1f))
                StatTile(formatCount(club.stadiumCapacity), "Seats", Modifier.weight(1f))
                StatTile(if (info.squad.players.isEmpty()) MISSING else "${info.squad.players.size}", "Players", Modifier.weight(1f))
            }
        }
        club.coach?.let { coach -> item { SectionTitle("Head coach"); CoachCard(coach) } }
        item {
            SectionTitle("Squad by position")
            CardBox { PositionBar(info.squad.positions) }
        }
        item {
            SectionTitle("Season leaders · ${seasonLabel(info.squad.season)}")
            CardBox {
                LeadersChart(info.squad.leaders, metric, { metric = it }) { nav.navigate(Routes.player(it)) }
            }
        }
        club.summary?.let { item { SectionTitle("About the club"); Text(it, fontSize = 14.sp, lineHeight = 20.sp) } }
        item { DataFooter(club.syncedAt, vm) }
    }
}

/** Stadium picture with the crest, name and founding year over a dark gradient. */
@Composable
private fun ClubHero(club: ClubProfile) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))) {
        NewsImage(club.stadiumImageUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color(0xE60B1B3A)),
            ),
        )
        Row(Modifier.align(Alignment.BottomStart).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(Color.White).padding(6.dp)) {
                RemoteLogo(club.logoUrl, 44.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(club.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                val stadium = listOfNotNull(club.stadium, club.stadiumCity).joinToString(" · ")
                if (stadium.isNotEmpty()) Text(stadium, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun CoachCard(coach: Coach) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayerPhoto(coach.photoUrl, coach.name, 64.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(coach.name, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                val facts = listOfNotNull(coach.nationality, ageOn(coach.birthDate)?.let { "$it years old" })
                if (facts.isNotEmpty()) Text(facts.joinToString(" · "), color = Muted, fontSize = 13.sp)
                coach.since?.let { since ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "In charge since ${formatDate(since)}" + (spellLength(since)?.let { " ($it)" } ?: ""),
                        fontSize = 13.sp,
                        color = Ink,
                    )
                }
            }
        }
    }
}

/** Where the numbers come from and how fresh they are; administrators can refresh them. */
@Composable
private fun DataFooter(syncedAt: String?, vm: ClubViewModel) {
    val message = rememberMessage()
    Spacer(Modifier.height(20.dp))
    Text(
        "Squad, numbers and transfers: API-Football · " +
            (syncedAt?.let { "updated ${formatRelative(it)}" } ?: "not imported yet"),
        color = Muted,
        fontSize = 11.sp,
    )
    if (currentSession()?.role == "ADMIN") {
        Spacer(Modifier.height(8.dp))
        LightButton("Update club data now", { message("Updating club data…"); vm.syncNow(message) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Sync)
    }
}

// ---------- Squad ----------

/** The squad in position groups, three photos per row; tapping a player opens their page. */
@Composable
private fun SquadGrid(squad: Squad) {
    val nav = LocalNav.current
    if (squad.players.isEmpty()) {
        EmptyState(Icons.Filled.Groups, "No squad yet", "The squad is imported from the football data provider once a day.")
        return
    }
    val groups = squad.players.groupBy { it.position }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        (POSITIONS.map { it.first } + listOf<String?>(null)).forEach { position ->
            val players = groups[position].orEmpty()
            if (players.isEmpty()) return@forEach
            item(key = "header-$position", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "${positionLabel(position, plural = true)} · ${players.size}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            items(players, key = { it.id }) { p -> PlayerCard(p) { nav.navigate(Routes.player(p.id)) } }
        }
    }
}

@Composable
private fun PlayerCard(p: SquadPlayer, onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        Box(Modifier.align(Alignment.CenterHorizontally)) {
            PlayerPhoto(p.photoUrl, p.name, 64.dp)
            p.shirtNumber?.let {
                Text(
                    "$it",
                    color = Ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 2.dp)
                        .size(24.dp).clip(CircleShape).background(Gold).padding(top = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            p.name,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            squadLine(p.appearances, p.goals, p.assists),
            color = Muted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        if (p.injured) {
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Pill("INJURED", Garnet) }
        }
    }
}

// ---------- Transfers ----------

private val DIRECTIONS = listOf(null to "All", "IN" to "Arrivals", "OUT" to "Departures")

@Composable
private fun TransfersSection() {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val direction = DIRECTIONS[selected].first
    val vm: TransfersViewModel = viewModel(key = "transfers-$direction") { TransfersViewModel(direction, CulesApp.container.content) }
    val state by vm.state.collectAsState()
    Column {
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            DIRECTIONS.forEachIndexed { i, (_, label) ->
                Text(
                    label,
                    color = if (i == selected) Blue else Muted,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable { selected = i }.padding(vertical = 6.dp),
                )
            }
        }
        StateContent(state, vm::refresh, errorTitle = "Could not load transfers") { list ->
            if (list.items.isEmpty()) {
                EmptyState(Icons.Filled.SwapHoriz, "No transfers yet", "Transfers are imported once a day.")
                return@StateContent
            }
            LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list.items, key = { it.id }) { TransferRow(it) }
                loadMoreItem(list, vm::loadMore)
            }
        }
    }
}

/** Photo, name, type and date; on the right the other club ("from Arsenal" / "to Venezia"). */
@Composable
private fun TransferRow(t: Transfer) {
    val arrival = t.direction == "IN"
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayerPhoto(t.playerPhotoUrl, t.playerName, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.playerName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The word carries the meaning; the colour only repeats it.
                    Pill(if (arrival) "IN" else "OUT", if (arrival) Green else Garnet)
                    Spacer(Modifier.width(8.dp))
                    Text(transferType(t.type), fontSize = 12.sp, color = Ink)
                }
                Spacer(Modifier.height(2.dp))
                Text(formatDate(t.date), fontSize = 12.sp, color = Muted)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                RemoteLogo(t.otherTeamLogoUrl, 32.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    (if (arrival) "from " else "to ") + (t.otherTeamName ?: "unknown club"),
                    fontSize = 11.sp,
                    color = Muted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

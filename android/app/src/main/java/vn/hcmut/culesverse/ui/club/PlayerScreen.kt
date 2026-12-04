package vn.hcmut.culesverse.ui.club

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.CompetitionNumbers
import vn.hcmut.culesverse.domain.model.PlayerDetail
import vn.hcmut.culesverse.domain.repository.ContentRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

class PlayerViewModel(id: String, repo: ContentRepository) : LoadViewModel<PlayerDetail>({ repo.player(id) })

/**
 * A player of the squad (A-11): photo and bio, this season's headline numbers, the rating as a
 * meter, goals/assists and minutes per competition as bars, then every number in a table.
 */
@Composable
fun PlayerScreen(id: String) {
    val vm: PlayerViewModel = viewModel(key = "player-$id") { PlayerViewModel(id, CulesApp.container.content) }
    val nav = LocalNav.current
    val state by vm.state.collectAsState()
    Screen("Player", onBack = nav::popBackStack) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load this player") { p ->
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PlayerHeader(p)
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
                    Bio(p)
                    SectionTitle("Season ${seasonLabel(p.season)} · all competitions")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile(formatCount(p.totals.appearances), "Matches", Modifier.weight(1f))
                        StatTile(formatCount(p.totals.goals), "Goals", Modifier.weight(1f))
                        StatTile(formatCount(p.totals.assists), "Assists", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile(formatCount(p.totals.minutes), "Minutes", Modifier.weight(1f))
                        StatTile(formatCount(p.totals.starts), "Starts", Modifier.weight(1f))
                        StatTile(cards(p.totals.yellowCards, p.totals.redCards), "Yellow / red", Modifier.weight(1f))
                    }
                    SectionTitle("Average rating")
                    CardBox { RatingMeter(p.totals.rating) }
                    if (p.competitions.isEmpty() || (p.totals.appearances ?: 0) == 0) {
                        Spacer(Modifier.height(12.dp))
                        Text("No matches this season yet.", color = Muted, fontSize = 14.sp)
                    } else {
                        SectionTitle("Goals and assists by competition")
                        CardBox { GoalsAndAssists(p.competitions) }
                        SectionTitle("Minutes by competition")
                        CardBox { MinutesBars(p.competitions) }
                        SectionTitle("All numbers")
                        p.competitions.forEach { CompetitionTable(it); Spacer(Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerHeader(p: PlayerDetail) {
    Column(
        Modifier.fillMaxWidth().background(Blue).padding(top = 8.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlayerPhoto(p.photoUrl, p.name, 104.dp)
        Spacer(Modifier.height(10.dp))
        Text(
            (p.shirtNumber?.let { "$it  " } ?: "") + p.name,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        p.fullName?.takeIf { it != p.name }?.let {
            Text(it, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(positionLabel(p.position).uppercase(), Gold, Ink)
            if (p.injured) Pill("INJURED", Garnet)
            if (!p.inSquad) Pill("LEFT THE CLUB", Muted)
        }
    }
}

@Composable
private fun Bio(p: PlayerDetail) {
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(p.age?.toString() ?: MISSING, "Age", Modifier.weight(1f))
        StatTile(p.heightCm?.let { "$it cm" } ?: MISSING, "Height", Modifier.weight(1f))
        StatTile(p.weightKg?.let { "$it kg" } ?: MISSING, "Weight", Modifier.weight(1f))
    }
    val born = listOfNotNull(
        p.birthDate?.let { formatDate(it) },
        p.birthPlace?.let { "in $it" },
    ).joinToString(" ")
    val line = listOfNotNull(born.ifEmpty { null }?.let { "Born $it" }, p.nationality).joinToString(" · ")
    if (line.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text(line, color = Muted, fontSize = 13.sp)
    }
}

private fun cards(yellow: Int?, red: Int?) =
    if (yellow == null && red == null) MISSING else "${yellow ?: MISSING} / ${red ?: MISSING}"

/** Competition logo and name above its bars. */
@Composable
private fun CompetitionLabel(c: CompetitionNumbers) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RemoteLogo(c.competitionLogoUrl, 18.dp)
        Spacer(Modifier.width(8.dp))
        Text(c.competitionName, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Two series on one scale, so a legend names them; each bar also prints its number. */
@Composable
private fun GoalsAndAssists(rows: List<CompetitionNumbers>) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LegendItem(GoalsColor, "Goals")
        LegendItem(AssistsColor, "Assists")
    }
    val max = rows.maxOf { maxOf(it.goals ?: 0, it.assists ?: 0) }.coerceAtLeast(1)
    rows.forEach { c ->
        Spacer(Modifier.height(12.dp))
        CompetitionLabel(c)
        Spacer(Modifier.height(6.dp))
        ValueBar(c.goals?.let { it.toFloat() / max }, formatCount(c.goals), GoalsColor, thickness = 10.dp)
        Spacer(Modifier.height(2.dp))
        ValueBar(c.assists?.let { it.toFloat() / max }, formatCount(c.assists), AssistsColor, thickness = 10.dp)
    }
}

/** One series: every bar in the club blue, longest = most minutes. */
@Composable
private fun MinutesBars(rows: List<CompetitionNumbers>) {
    val max = rows.maxOf { it.minutes ?: 0 }.coerceAtLeast(1)
    rows.forEachIndexed { i, c ->
        if (i > 0) Spacer(Modifier.height(12.dp))
        CompetitionLabel(c)
        Spacer(Modifier.height(6.dp))
        ValueBar(c.minutes?.let { it.toFloat() / max }, formatCount(c.minutes))
    }
}

/** The table view: every number of one competition, so nothing is only in a chart. */
@Composable
private fun CompetitionTable(c: CompetitionNumbers) {
    CardBox {
        CompetitionLabel(c)
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = Line)
        val cells = listOf(
            "Matches" to formatCount(c.appearances),
            "Starts" to formatCount(c.starts),
            "Minutes" to formatCount(c.minutes),
            "Rating" to formatRating(c.rating),
            "Goals" to formatCount(c.goals),
            "Assists" to formatCount(c.assists),
            "Yellow" to formatCount(c.yellowCards),
            "Red" to formatCount(c.redCards),
        )
        cells.chunked(4).forEach { row ->
            Row(Modifier.padding(top = 8.dp)) {
                row.forEach { (label, value) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                        Text(label, fontSize = 11.sp, color = Muted)
                    }
                }
            }
        }
    }
}

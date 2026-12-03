package vn.hcmut.culesverse.ui.fixtures

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.Standings
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.Crest
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.common.isBarca
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

class StandingsViewModel(competitionId: String, repo: MatchRepository) :
    LoadViewModel<Standings>({ repo.standings(competitionId) })

/** FR-09: league table, Barça's row highlighted. Not in Figma; uses the same building blocks. */
@Composable
fun StandingsScreen(competitionId: String) {
    val vm: StandingsViewModel = viewModel(key = "standings-$competitionId") { StandingsViewModel(competitionId, CulesApp.container.matches) }
    val nav = LocalNav.current
    val state by vm.state.collectAsState()
    Screen("League table", onBack = nav::popBackStack) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load the table") { s ->
            if (!s.available) {
                EmptyState(Icons.Filled.EmojiEvents, "No table", "${s.competition.name} has no league table, or it is not available yet.")
                return@StateContent
            }
            LazyColumn {
                item {
                    Text(
                        "${s.competition.name} ${s.competition.season ?: ""} · updated ${formatRelative(s.updatedAt)}",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp),
                    )
                    TableLine("#", "Team", listOf("P", "W", "D", "L", "GD", "Pts"), bold = true)
                }
                items(s.rows, key = { it.team.id }) { r ->
                    val gd = (if (r.goalDifference > 0) "+" else "") + r.goalDifference
                    TableLine(
                        r.position.toString(), r.team.name,
                        listOf(r.played, r.won, r.drawn, r.lost).map { it.toString() } + gd + r.points.toString(),
                        bold = isBarca(r.team),
                        highlight = isBarca(r.team),
                        crest = { Crest(r.team, 24.dp, light = true); Spacer(Modifier.width(8.dp)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TableLine(
    position: String, team: String, values: List<String>,
    bold: Boolean = false, highlight: Boolean = false, crest: @Composable () -> Unit = {},
) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(
        Modifier.fillMaxWidth().background(if (highlight) Card else androidx.compose.ui.graphics.Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(position, fontWeight = weight, modifier = Modifier.width(24.dp))
        crest()
        Text(team, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        values.forEach { Text(it, fontWeight = weight, fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.width(34.dp)) }
    }
    HorizontalDivider(color = Line)
}

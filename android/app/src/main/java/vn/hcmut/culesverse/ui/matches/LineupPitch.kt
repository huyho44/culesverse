package vn.hcmut.culesverse.ui.matches

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.hcmut.culesverse.domain.model.Lineup
import vn.hcmut.culesverse.domain.model.LineupPlayer
import vn.hcmut.culesverse.ui.club.PlayerPhoto
import vn.hcmut.culesverse.ui.club.positionLabel
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Muted

private val Grass = Color(0xFF2F8A55)
private val GrassStripe = Color(0xFF2A7D4D)
private val Chalk = Color.White.copy(alpha = 0.75f)

/**
 * FR-08 + M-07: both starting elevens on one vertical pitch (home team in the top half,
 * attacking down; away team in the bottom half, attacking up), each player with photo, shirt
 * number and short name; the substitutes below. A team whose places are unknown is listed
 * instead of drawn. Sizes follow the screen width, so it stays readable on small phones.
 */
@Composable
fun LineupTab(home: Lineup?, away: Lineup?) {
    val homeRows = home?.let { pitchRows(it.starters) }
    val awayRows = away?.let { pitchRows(it.starters) }
    Column(Modifier.padding(16.dp)) {
        home?.let { TeamBar(it, HomeColor) }
        Spacer(Modifier.height(8.dp))
        if (homeRows != null || awayRows != null) Pitch(homeRows, awayRows)
        Spacer(Modifier.height(8.dp))
        away?.let { TeamBar(it, AwayColor) }
        // A lineup the provider sent without places: list its starters.
        listOfNotNull(home.takeIf { homeRows == null }, away.takeIf { awayRows == null }).forEach {
            SectionTitle("${it.team.name} · starting XI")
            StarterList(it)
        }
        if ((home?.substitutes.orEmpty() + away?.substitutes.orEmpty()).isNotEmpty()) {
            SectionTitle("Substitutes")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SubstituteColumn(home, HomeColor, Modifier.weight(1f))
                SubstituteColumn(away, AwayColor, Modifier.weight(1f))
            }
        }
    }
}

/** Logo, name and formation; the coloured dot is the colour of the team's number badges (legend). */
@Composable
private fun TeamBar(l: Lineup, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        TeamLogo(l.team, 24.dp)
        Spacer(Modifier.width(8.dp))
        Text(l.team.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(l.formation ?: "Formation n/a", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Pitch(homeRows: List<List<LineupPlayer>>?, awayRows: List<List<LineupPlayer>>?) {
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))) {
        val width = maxWidth
        // Photo size from the width: 30 dp on a 320 dp phone, up to 44 dp on wide screens.
        val photo = (width / 10f).coerceIn(30.dp, 44.dp)
        val slotHeight = photo + 22.dp // photo + one line of name
        val rows = maxOf(homeRows?.size ?: 4, awayRows?.size ?: 4)
        val half = maxOf(width * 0.75f, slotHeight * rows + 24.dp)
        Box(Modifier.size(width, half * 2)) {
            Canvas(Modifier.size(width, half * 2)) { drawPitch() }
            homeRows?.let { TeamHalf(it, top = true, width, half, photo, slotHeight, HomeColor) }
            awayRows?.let { TeamHalf(it, top = false, width, half, photo, slotHeight, AwayColor) }
        }
    }
}

/**
 * Places one team's rows on its half. Row 1 (goalkeeper) sits by the goal line, the last row near
 * halfway. Column 1 is the team's left: on the left of the screen for the team attacking up,
 * on the right for the team attacking down (it faces the viewer).
 */
@Composable
private fun TeamHalf(
    rows: List<List<LineupPlayer>>,
    top: Boolean,
    width: Dp,
    half: Dp,
    photo: Dp,
    slotHeight: Dp,
    color: Color,
) {
    val margin = 10.dp
    val span = half - margin * 2 - slotHeight // distance from the first row's centre to the last's
    rows.forEachIndexed { r, row ->
        val fromGoal = margin + slotHeight / 2 + if (rows.size > 1) span * (r.toFloat() / (rows.size - 1)) else 0.dp
        val centreY = if (top) fromGoal else half * 2 - fromGoal
        val slotWidth = minOf(width / row.size, 92.dp)
        row.forEachIndexed { c, p ->
            val share = (c + 0.5f) / row.size
            val centreX = width * (if (top) 1f - share else share)
            PlayerMarker(
                p, photo, color,
                Modifier.width(slotWidth).offset(x = centreX - slotWidth / 2, y = centreY - slotHeight / 2),
            )
        }
    }
}

private val NameStyle = TextStyle(
    color = Color.White,
    fontSize = 11.sp,
    fontWeight = FontWeight.SemiBold,
    textAlign = TextAlign.Center,
    shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1f), 3f),
)

/** Photo (initials when there is none) with a white ring, the shirt number badge, the short name. */
@Composable
private fun PlayerMarker(p: LineupPlayer, photo: Dp, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            PlayerPhoto(p.photoUrl, p.playerName, photo, Modifier.border(2.dp, Color.White, CircleShape))
            p.shirtNumber?.let { NumberBadge(it, color, Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 2.dp)) }
        }
        Spacer(Modifier.height(2.dp))
        Text(pitchName(p.playerName), style = NameStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp))
    }
}

/** The number in the team's colour; a white ring keeps it apart from the photo (2 dp gap rule). */
@Composable
private fun NumberBadge(number: Int, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.size(18.dp).clip(CircleShape).background(Color.White).padding(1.5.dp).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(number.toString(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Mowing stripes and the chalk lines of a full pitch (both boxes, centre circle and spot). */
private fun DrawScope.drawPitch() {
    val stripes = 12
    val band = size.height / stripes
    for (i in 0 until stripes) {
        drawRect(if (i % 2 == 0) Grass else GrassStripe, topLeft = Offset(0f, i * band), size = Size(size.width, band))
    }
    val line = Stroke(width = 1.5.dp.toPx())
    val inset = 6.dp.toPx()
    val w = size.width - inset * 2
    val h = size.height - inset * 2
    drawRect(Chalk, topLeft = Offset(inset, inset), size = Size(w, h), style = line)
    drawLine(Chalk, Offset(inset, size.height / 2), Offset(size.width - inset, size.height / 2), strokeWidth = line.width)
    drawCircle(Chalk, radius = w * 0.14f, center = center, style = line)
    drawCircle(Chalk, radius = 2.5.dp.toPx(), center = center)
    // penalty and goal areas, top and bottom
    for (top in listOf(true, false)) {
        val boxW = w * 0.58f
        val boxH = h * 0.13f
        val goalW = w * 0.28f
        val goalH = h * 0.045f
        val y = if (top) inset else size.height - inset
        val dir = if (top) 1f else -1f
        drawRect(Chalk, Offset((size.width - boxW) / 2, if (top) y else y - boxH), Size(boxW, boxH), style = line)
        drawRect(Chalk, Offset((size.width - goalW) / 2, if (top) y else y - goalH), Size(goalW, goalH), style = line)
        drawCircle(Chalk, radius = 2.dp.toPx(), center = Offset(size.width / 2, y + dir * h * 0.09f))
    }
}

/** Starters of a team without places, by line: goalkeeper, defenders, midfielders, forwards. */
@Composable
private fun StarterList(l: Lineup) {
    val byLine = l.starters.groupBy { it.position }
    listOf("G" to "GOALKEEPER", "D" to "DEFENDER", "M" to "MIDFIELDER", "F" to "ATTACKER").forEach { (code, label) ->
        val players = byLine[code].orEmpty()
        if (players.isNotEmpty()) {
            Text(positionLabel(label, plural = players.size > 1), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            players.forEach { Text("${it.shirtNumber ?: MISSING}  ${it.playerName}", fontSize = 14.sp, color = Ink) }
        }
    }
    byLine.filterKeys { it !in setOf("G", "D", "M", "F") }.values.flatten().forEach {
        Text("${it.shirtNumber ?: MISSING}  ${it.playerName}", fontSize = 14.sp, color = Ink)
    }
}

@Composable
private fun SubstituteColumn(l: Lineup?, color: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        l?.substitutes?.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    PlayerPhoto(p.photoUrl, p.playerName, 30.dp)
                    p.shirtNumber?.let { NumberBadge(it, color, Modifier.align(Alignment.BottomEnd).offset(x = 5.dp, y = 2.dp)) }
                }
                Spacer(Modifier.width(10.dp))
                Text(p.playerName, fontSize = 13.sp, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

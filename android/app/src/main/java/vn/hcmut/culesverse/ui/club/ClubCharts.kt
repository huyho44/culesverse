package vn.hcmut.culesverse.ui.club

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import vn.hcmut.culesverse.domain.model.Leader
import vn.hcmut.culesverse.domain.model.PositionCount
import vn.hcmut.culesverse.ui.common.Avatar
import vn.hcmut.culesverse.ui.common.FilterPill
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

/*
 * Charts of the Club tab, drawn with plain Compose layouts (no chart library).
 * Rules followed (dataviz method): one hue for a single series, bars at most 24 dp thick with a
 * 4 dp rounded end and a square base, 2 dp gaps between touching blocks, the values printed as
 * text (text is never in the series colour), a legend whenever there are 2+ series, and every
 * number also readable without the chart (squad list, competition table).
 */

/**
 * Squad-by-position colours: slots 1-4 of the dataviz reference palette, in that fixed order.
 * Checked with the palette validator on a white surface: lightness, chroma, colour-blind (CVD)
 * separation and normal-vision separation all pass; three are below 3:1 contrast, so every
 * block also has its count printed and a named legend.
 */
private val POSITION_COLORS = mapOf(
    "GOALKEEPER" to Color(0xFF257DE0),
    "DEFENDER" to Color(0xFFF47230),
    "MIDFIELDER" to Color(0xFF00B894),
    "ATTACKER" to Color(0xFFF2A600),
)

/** Text inside a coloured block: white, except near-black on the yellow slot. */
private fun inkOn(position: String) = if (position == "ATTACKER") Color(0xFF0B0B0B) else Color.White

/** Two-series charts (goals vs assists): slots 1 and 2 of the same validated palette. */
val GoalsColor = Color(0xFF257DE0)
val AssistsColor = Color(0xFFF47230)

/** Single-series bars use the club blue (one hue; contrast 8.9:1 on white). */
private val BarColor = Blue

private val BarEnd = RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp) // square at the baseline

// ---------- pictures ----------

/**
 * A round player (or coach) photo. The initial sits underneath, so it shows while the photo
 * loads and when there is none or it cannot be loaded (offline).
 */
@Composable
fun PlayerPhoto(url: String?, name: String, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(Card), contentAlignment = Alignment.Center) {
        Avatar(name, size)
        if (url != null) {
            AsyncImage(url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** A club or competition logo (transparent PNG); an empty light circle when there is none. */
@Composable
fun RemoteLogo(url: String?, size: Dp, modifier: Modifier = Modifier) {
    if (url == null) {
        Box(modifier.size(size).clip(CircleShape).background(Line))
    } else {
        AsyncImage(url, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier.size(size))
    }
}

// ---------- figures ----------

/** One headline number with its label (stat tile): "36 / Players". */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Card).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1)
        Text(label, fontSize = 12.sp, color = Muted, maxLines = 1)
    }
}

/**
 * Season rating as a meter out of 10: the fill in the club blue on a light track of the same
 * hue, the number printed beside it.
 */
@Composable
fun RatingMeter(rating: Double?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics {
        contentDescription = "Average rating ${formatRating(rating)} out of 10"
    }) {
        Text(formatRating(rating), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        Text(" / 10", fontSize = 14.sp, color = Muted, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.width(16.dp))
        Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(Color(0xFFCCE3FD))) {
            if (rating != null) {
                Box(Modifier.fillMaxWidth((rating / 10).toFloat().coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(BarColor))
            }
        }
    }
}

// ---------- bars ----------

/**
 * One horizontal bar with its value printed at the tip. [fraction] of the width available
 * after the label space; null draws no bar and prints "–" (no number is not the same as 0).
 */
@Composable
fun ValueBar(fraction: Float?, label: String, color: Color = BarColor, thickness: Dp = 12.dp) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val labelSpace = 52.dp
        val barMax = (maxWidth - labelSpace).coerceAtLeast(0.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (fraction != null && fraction > 0f) {
                Box(Modifier.width(barMax * fraction.coerceIn(0f, 1f)).height(thickness).clip(BarEnd).background(color))
                Spacer(Modifier.width(6.dp))
            }
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1)
        }
    }
}

/**
 * Season leaders: a metric picker, then the top 5 as ranked bars (one hue, longest first),
 * each with photo, name and value. Tapping a row opens the player.
 */
@Composable
fun LeadersChart(
    leaders: Map<String, List<Leader>>,
    metric: String,
    onMetric: (String) -> Unit,
    onPlayer: (String) -> Unit,
) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LEADER_METRICS.forEach { (key, label) -> FilterPill(label, key == metric) { onMetric(key) } }
    }
    Spacer(Modifier.height(8.dp))
    val rows = leaders[metric].orEmpty()
    if (rows.isEmpty()) {
        Text("No numbers for this season yet.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        return
    }
    val max = rows.maxOf { it.value }
    rows.forEachIndexed { i, l ->
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onPlayer(l.playerId) }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${i + 1}", color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.width(20.dp))
            PlayerPhoto(l.photoUrl, l.name, 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(l.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                ValueBar((l.value / max).toFloat(), formatLeaderValue(metric, l.value))
            }
        }
    }
    if (metric == "rating") {
        Text("Players with at least 5 matches.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

/**
 * Squad by position: one 28 dp bar split into blocks as wide as each position's share, the
 * count printed inside when it fits, then a legend naming the blocks in the same order
 * (a block too narrow for its number gets it in the legend instead).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PositionBar(counts: List<PositionCount>) {
    val parts = counts.filter { it.count > 0 }
    if (parts.isEmpty()) {
        Text("The squad list is not available yet.", color = Muted, fontSize = 13.sp)
        return
    }
    val share = shares(parts.map { it.count })
    val description = parts.joinToString { "${it.count} ${positionLabel(it.position, plural = true).lowercase()}" }
    val gap = 2.dp
    // The bar and its legend are measured together: the legend must know which blocks were too narrow.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val usable = maxWidth - gap * (parts.size - 1)
        val narrow = parts.filterIndexed { i, _ -> usable * share[i] < 28.dp }.map { it.position }.toSet()
        Column {
            Row(
                Modifier.fillMaxWidth().height(28.dp).semantics { contentDescription = "Squad: $description" },
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                parts.forEachIndexed { i, p ->
                    Box(
                        Modifier.weight(share[i]).fillMaxHeight().clip(RoundedCornerShape(4.dp))
                            .background(POSITION_COLORS[p.position] ?: Muted),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (p.position !in narrow) {
                            Text("${p.count}", color = inkOn(p.position), fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                parts.forEach { p ->
                    val name = positionLabel(p.position, plural = true)
                    LegendItem(POSITION_COLORS[p.position] ?: Muted, if (p.position in narrow) "$name ${p.count}" else name)
                }
            }
        }
    }
}

/** Legend entry for a two-series chart: a swatch beside the series name (the name is in text ink). */
@Composable
fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 12.sp, color = Muted)
    }
}

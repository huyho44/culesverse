package vn.hcmut.culesverse.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import coil3.compose.AsyncImage
import vn.hcmut.culesverse.domain.model.ApiError
import vn.hcmut.culesverse.domain.model.Team
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

// =====================================================================
// Snackbar
// =====================================================================

/** App-wide snackbar, provided by the root Scaffold. */
val LocalSnackbar = staticCompositionLocalOf<SnackbarHostState> { error("No SnackbarHostState") }

/** Returns a function that shows a short message. */
@Composable
fun rememberMessage(): (String) -> Unit {
    val host = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    return { text ->
        scope.launch {
            host.currentSnackbarData?.dismiss()
            host.showSnackbar(text)
        }
    }
}

// =====================================================================
// Screen frame: blue top bar + content
// =====================================================================

/** Blue top bar of every screen. Shows a back arrow when [onBack] is given. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(Blue).statusBarsPadding().height(64.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
        actions()
    }
}

/** "Cules" + "Verse" wordmark. On the blue bar Verse is gold, on white it is garnet. */
@Composable
fun Logo(onBlue: Boolean, size: TextUnit = 26.sp) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = if (onBlue) Color.White else Blue)) { append("Cules") }
            withStyle(SpanStyle(color = if (onBlue) Gold else Garnet)) { append("Verse") }
        },
        fontSize = size,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.SansSerif, // close to Roboto Condensed Bold in the design
    )
}

/** Screen layout: top bar on top, content below. */
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopBar(title, onBack, actions)
        content()
    }
}

// =====================================================================
// Loading / empty / error states (Figma "Screen states" S1–S3)
// =====================================================================

/**
 * Shows a skeleton while loading, an error with Retry, or the content.
 * NFR-02/03: while the content reloads a thin progress bar runs above it; if the reload failed the
 * content stays and a banner says since when it is shown, with Retry.
 */
@Composable
fun <T> StateContent(state: UiState<T>, onRetry: () -> Unit, errorTitle: String = "Could not load data", content: @Composable (T) -> Unit) {
    when (state) {
        is UiState.Loading -> LoadingSkeleton()
        is UiState.Error -> when (state.error.code) {
            // NFR-02: nothing saved on the device and no connection
            "NETWORK" -> ErrorState("You're offline", "Nothing saved on this device yet.\n${state.error.message}", onRetry)
            "TIMEOUT" -> ErrorState("The server is not responding", state.error.message, onRetry)
            else -> ErrorState(errorTitle, state.error.message, onRetry)
        }
        // Always the same Column, so the list keeps its scroll position when the banner appears.
        is UiState.Success -> Column {
            if (state.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.refreshError?.let { RefreshBanner(it, state.updatedAt, onRetry) }
            content(state.data)
        }
    }
}

/** NFR-03: "You're offline · Showing data from 12 min ago · Retry" above content that could not be refreshed. */
@Composable
fun RefreshBanner(error: ApiError, updatedAt: Long, onRetry: () -> Unit) {
    val title = when (error.code) {
        "NETWORK" -> "You're offline"
        "TIMEOUT" -> "The server is not responding"
        else -> "Could not refresh"
    }
    Row(
        Modifier.fillMaxWidth().background(Color(0xFFFFF4E5)).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.CloudOff, null, tint = Garnet, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("Showing data from ${formatRelative(updatedAt)}", color = Muted, fontSize = 12.sp)
        }
        TextButton(onClick = onRetry) { Text("Retry") }
    }
}

/** S1: grey placeholder blocks instead of a spinner. */
@Composable
fun LoadingSkeleton() {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp)).background(Card))
        repeat(4) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Card).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(Line))
                Spacer(Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Line))
                    Box(Modifier.width(100.dp).height(8.dp).clip(CircleShape).background(Line))
                }
            }
        }
    }
}

/** S2: icon in a circle, title, explanation and an optional action. */
@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
    StateMessage(icon, Blue, Card, title, text, actionLabel, null, onAction)
}

/** S3: error with a Retry button. */
@Composable
fun ErrorState(title: String, text: String, onRetry: () -> Unit) {
    StateMessage(Icons.Filled.Refresh, Garnet, Color(0xFFFCE4EC), title, text, "Retry", Icons.Filled.Refresh, onRetry)
}

@Composable
private fun StateMessage(
    icon: ImageVector, tint: Color, circle: Color,
    title: String, text: String,
    actionLabel: String?, actionIcon: ImageVector?, onAction: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(circle), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(text, color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Spacer(Modifier.height(12.dp))
            Button(onClick = onAction) {
                if (actionIcon != null) {
                    Icon(actionIcon, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(actionLabel)
            }
        }
    }
}

/** "Load more" row at the end of a paginated list. */
fun LazyListScope.loadMoreItem(list: PagedList<*>, onLoadMore: () -> Unit) {
    if (list.nextCursor == null) return
    item {
        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            if (list.loadingMore) CircularProgressIndicator(Modifier.size(24.dp))
            else TextButton(onClick = onLoadMore) { Text("Load more") }
        }
    }
}

val ListPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)

// =====================================================================
// Building blocks
// =====================================================================

/** Light rounded card (#EEF3FA) used for almost every list item. */
@Composable
fun CardBox(
    modifier: Modifier = Modifier,
    color: Color = Card,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null, // admin lists: select the card for a bulk action
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(color)
            .then(
                when {
                    onLongClick != null -> Modifier.combinedClickable(onClick = onClick ?: {}, onLongClick = onLongClick)
                    onClick != null -> Modifier.clickable(onClick = onClick)
                    else -> Modifier
                },
            )
            .padding(14.dp),
        content = content,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = modifier.padding(top = 16.dp, bottom = 8.dp))
}

/** Small rounded label: OFFICIAL, FAN POLL, 32 GOING... */
@Composable
fun Pill(text: String, background: Color, color: Color = Color.White) {
    Text(
        text,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(background).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** One pill-shaped filter chip: blue when selected, white with a border otherwise. */
@Composable
fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) Blue else Color.White,
        contentColor = if (selected) Color.White else Ink,
        border = if (selected) null else BorderStroke(1.dp, Line),
    ) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

/** Single-choice row of filter chips (Upcoming / Live / Completed...). */
@Composable
fun ChipRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { i, label -> FilterPill(label, i == selected) { onSelect(i) } }
    }
}

/** Text tabs with a blue label for the selected one (News: Updates / Club History). */
@Composable
fun TextTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, label ->
                Text(
                    label,
                    color = if (i == selected) Blue else Muted,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clickable { onSelect(i) }.padding(vertical = 14.dp),
                )
            }
        }
        HorizontalDivider(color = Line)
    }
}

/** Full-width pill buttons in the three styles of the design. */
@Composable
fun BlueButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) =
    PillButton(text, onClick, modifier, enabled, icon, Blue, Color.White)

@Composable
fun LightButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) =
    PillButton(text, onClick, modifier, true, icon, Card, Blue)

@Composable
fun GoldButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) =
    PillButton(text, onClick, modifier, enabled, icon, Gold, Ink)

@Composable
private fun PillButton(
    text: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean,
    icon: ImageVector?, container: Color, content: Color,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/** White button with a coloured border (Create an account, Sign out). */
@Composable
fun BorderButton(text: String, onClick: () -> Unit, color: Color = Blue, modifier: Modifier = Modifier.fillMaxWidth()) {
    OutlinedButton(onClick = onClick, modifier = modifier.height(48.dp), border = BorderStroke(1.dp, color)) {
        Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/** List row with a leading icon, title, optional subtitle and a chevron. */
@Composable
fun NavRow(icon: ImageVector, title: String, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Blue)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
    }
}

/** Two-colour bar: [fraction] in [color], the rest in the light track. Used by stats and polls. */
@Composable
fun ProgressBar(fraction: Float, color: Color = Blue, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Line)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
    }
}

/** Blue/garnet vertical stripes: the placeholder image of the design. */
@Composable
fun Stripes(modifier: Modifier, count: Int = 8) {
    Row(modifier) {
        repeat(count) { i -> Box(Modifier.weight(1f).fillMaxHeight().background(if (i % 2 == 0) Blue else Garnet)) }
    }
}

/**
 * A user's picture in a circle (comments, reviews, profile). The first letter of the name sits
 * underneath: it shows when there is no picture, while it loads, and when it cannot be loaded.
 * Decorative, because the name is always next to it.
 */
@Composable
fun Avatar(name: String, size: Dp = 36.dp, background: Color = Card, color: Color = Blue, url: String? = null) {
    Box(Modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), color = color, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
        if (url != null) AsyncImage(url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

// =====================================================================
// Teams
// =====================================================================

fun isBarca(team: Team) = team.name.contains("Barcelona", ignoreCase = true)

/** Three-letter code shown in the crest circle: FCB, RMA, GIR, BAY... */
fun teamCode(team: Team): String {
    if (isBarca(team)) return "FCB"
    team.shortName?.takeIf { it.length in 2..4 }?.let { return it.uppercase() }
    val words = team.name.split(" ").filter { it.isNotBlank() }
    val code = if (words.size >= 2 && words[0].length <= 4) words[0].take(1) + words[1].take(2) else words.firstOrNull().orEmpty().take(3)
    return code.uppercase()
}

/** Team crest as in the design: gold circle for Barça, white circle for opponents. */
@Composable
fun Crest(team: Team, size: Dp = 40.dp, light: Boolean = false) {
    val barca = isBarca(team)
    Box(
        Modifier.size(size).clip(CircleShape).background(if (barca) Gold else if (light) Card else Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Text(teamCode(team), color = Ink, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.3f).sp)
    }
}

// =====================================================================
// Ratings & dialogs
// =====================================================================

/** "★ 4.6 (128)" */
@Composable
fun Rating(avg: Double?, count: Int, showCount: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Star, null, tint = Gold, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        if (avg == null) Text("No reviews", color = Muted, fontSize = 13.sp)
        else {
            Text("%.1f".format(avg), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (showCount) Text(" ($count)", color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun StarPicker(value: Int, onChange: (Int) -> Unit) {
    Row {
        (1..5).forEach { i ->
            Icon(
                Icons.Filled.Star,
                contentDescription = "$i stars",
                tint = if (i <= value) Gold else Line,
                modifier = Modifier.size(36.dp).clickable { onChange(i) },
            )
        }
    }
}

private val REPORT_REASONS = listOf("ABUSE", "SPAM", "OFF_TOPIC", "MISINFORMATION", "OTHER")

/** FR-23: choose a reason (and an optional note) before reporting a comment or review. */
@Composable
fun ReportDialog(onDismiss: () -> Unit, onSubmit: (reason: String, note: String?) -> Unit) {
    var reason by remember { mutableStateOf(REPORT_REASONS.first()) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report content") },
        text = {
            Column {
                REPORT_REASONS.forEach { r ->
                    Row(Modifier.fillMaxWidth().clickable { reason = r }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = reason == r, onClick = { reason = r })
                        Text(humanize(r))
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 500) note = it },
                    label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "If the problem is this person's photo, say so in the note.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
                )
            }
        },
        confirmButton = { Button(onClick = { onSubmit(reason, note.trim().ifEmpty { null }) }) { Text("Report") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

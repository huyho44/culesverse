package vn.hcmut.culesverse.ui.matches

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.SubcomposeAsyncImage
import kotlinx.coroutines.delay
import vn.hcmut.culesverse.domain.model.Team
import vn.hcmut.culesverse.ui.club.AssistsColor
import vn.hcmut.culesverse.ui.club.GoalsColor
import vn.hcmut.culesverse.ui.common.Crest
import vn.hcmut.culesverse.ui.theme.Gold

/**
 * The two teams' colours in charts (stat bars, number badges, H2H bar): slots 1 and 2 of the
 * validated reference palette, the same as the Club tab. The legend (logo + name) always names them.
 */
val HomeColor = GoalsColor
val AwayColor = AssistsColor

/** Red of the live dot (the broadcast "on air" red; never used for a team). */
val LiveRed = Color(0xFFE5243B)

/** The club's logo; the three-letter crest while it loads, when there is none, or offline. */
@Composable
fun TeamLogo(team: Team, size: Dp, modifier: Modifier = Modifier) {
    val url = team.crestUrl
    if (url == null) {
        Crest(team, size)
        return
    }
    SubcomposeAsyncImage(
        model = url,
        contentDescription = team.name,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size),
        loading = { Crest(team, size) },
        error = { Crest(team, size) },
    )
}

/** The red live dot; it pulses gently while the clock runs. */
@Composable
fun LiveDot(pulse: Boolean = true, size: Dp = 8.dp) {
    val alpha = if (pulse) {
        val transition = rememberInfiniteTransition(label = "live")
        val a by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "live-alpha",
        )
        a
    } else 1f
    Box(Modifier.size(size).graphicsLayer { this.alpha = alpha }.clip(CircleShape).background(LiveRed))
}

/** "● 67′": the dot (pulsing while the clock runs) followed by the minute or the state. */
@Composable
fun LiveStatus(text: String, running: Boolean, color: Color, fontSize: TextUnit = 13.sp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (running) {
            LiveDot()
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = color, fontSize = fontSize, fontWeight = FontWeight.Bold)
    }
}

/**
 * The score, which glows gold for a moment when it changes (a goal while the page is open).
 * The first value shown does not glow, so opening a finished match is calm.
 */
@Composable
fun FlashingScore(text: String, color: Color, fontSize: TextUnit, modifier: Modifier = Modifier) {
    val glow = remember { Animatable(0f) }
    val previous = remember { mutableRef<String?>(null) }
    LaunchedEffect(text) {
        val before = previous.value
        previous.value = text
        if (before != null && before != text) {
            repeat(2) {
                glow.animateTo(1f, tween(250))
                glow.animateTo(0f, tween(450))
            }
        }
    }
    Text(
        text,
        color = color,
        fontSize = fontSize,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .drawBehind { drawRect(Gold.copy(alpha = 0.55f * glow.value)) }
            .graphicsLayer { scaleX = 1f + 0.08f * glow.value; scaleY = scaleX }
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** A plain holder that survives recomposition without triggering it (used to remember the last score). */
private class Ref<T>(var value: T)

private fun <T> mutableRef(initial: T) = Ref(initial)

/**
 * Runs [action] every [intervalMs] while [active] and the screen is visible (started): leaving the
 * screen or putting the app in the background stops it. The quiet live refresh uses it.
 */
@Composable
fun PollEffect(active: Boolean, intervalMs: Long = 30_000, action: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentAction by rememberUpdatedState(action)
    LaunchedEffect(active, lifecycle) {
        if (!active) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(intervalMs)
                currentAction()
            }
        }
    }
}

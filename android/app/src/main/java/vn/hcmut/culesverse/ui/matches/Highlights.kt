package vn.hcmut.culesverse.ui.matches

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import vn.hcmut.culesverse.domain.model.Highlight
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Muted

/**
 * The videos of a match (FR-07, M-11). The first one is a large 16:9 picture; a tap plays it right
 * there. Other videos are listed below and take its place when tapped. A video that is not on
 * YouTube, or that an administrator marked as not playable in the app, opens at its source.
 */
@Composable
fun HighlightVideos(highlights: List<Highlight>) {
    val uri = LocalUriHandler.current
    // Not saved on purpose: coming back to the tab shows the picture, it does not start the sound again.
    var shown by remember(highlights) { mutableStateOf(highlights.first()) }
    var playing by remember(highlights) { mutableStateOf(false) }
    val open: (Highlight) -> Unit = { h ->
        if (inAppVideoId(h) != null) {
            shown = h
            playing = true
        } else {
            runCatching { uri.openUri(h.videoUrl) }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        VideoFrame(shown, playing, onPlay = { open(shown) }, onOpenSource = { runCatching { uri.openUri(shown.videoUrl) } })
        Spacer(Modifier.height(8.dp))
        VideoText(shown)
        highlights.filter { it.id != shown.id }.forEach { h -> HighlightRow(h) { open(h) } }
    }
}

/** 16:9: the thumbnail with a play mark, then the player, or a message when it cannot play. */
@Composable
private fun VideoFrame(h: Highlight, playing: Boolean, onPlay: () -> Unit, onOpenSource: () -> Unit) {
    var failed by remember(h.id) { mutableStateOf(false) }
    val videoId = inAppVideoId(h)
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
        when {
            playing && failed -> PlaybackError(onRetry = { failed = false }, onOpenSource = onOpenSource)
            // key: another video gets its own player; AndroidView would keep showing the old one.
            playing && videoId != null -> key(videoId) { YouTubePlayer(videoId, Modifier.fillMaxSize()) { failed = true } }
            else -> {
                Thumbnail(h, markSize = 56.dp, Modifier.fillMaxSize().clickable(onClickLabel = "Play highlights", onClick = onPlay))
                durationLabel(h.durationSec)?.let { DurationBadge(it) }
            }
        }
    }
}

/** FR-07 exception: say that the video is unavailable; the rest of the match page stays usable. */
@Composable
private fun PlaybackError(onRetry: () -> Unit, onOpenSource: () -> Unit) {
    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("This video can't be played here.", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("Check your connection, or watch it on YouTube.", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onRetry) { Text("Try again", color = Gold) }
            TextButton(onOpenSource) { Text("Open YouTube", color = Gold) }
        }
    }
}

@Composable
private fun Thumbnail(h: Highlight, markSize: Dp, modifier: Modifier) {
    Box(modifier.background(Garnet), contentAlignment = Alignment.Center) {
        h.thumbnailUrl?.let { AsyncImage(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        Box(Modifier.size(markSize).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(markSize * 0.7f))
        }
    }
}

@Composable
private fun BoxScope.DurationBadge(text: String) {
    Text(
        text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.75f)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun VideoText(h: Highlight, duration: String? = null) {
    Text(h.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(listOfNotNull(h.sourceName, duration).joinToString("  |  "), color = Muted, fontSize = 12.sp)
}

/** Small thumbnail, title, "source | 3:42". */
@Composable
private fun HighlightRow(h: Highlight, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Thumbnail(h, markSize = 32.dp, Modifier.size(width = 112.dp, height = 63.dp).clip(RoundedCornerShape(8.dp)))
        Spacer(Modifier.width(12.dp))
        Column { VideoText(h, durationLabel(h.durationSec)) }
    }
}

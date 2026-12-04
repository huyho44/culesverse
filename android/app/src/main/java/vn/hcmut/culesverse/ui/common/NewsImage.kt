package vn.hcmut.culesverse.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage

/**
 * A news picture loaded from its https link (Coil, cached in memory and on disk).
 * The club-colour stripes sit underneath: they show while the picture loads, when the
 * item has no picture, and when it cannot be loaded (offline, broken link), so a card
 * never has an empty hole (NFR-04). The image is decorative (the title is next to it),
 * so it has no content description for screen readers.
 */
@Composable
fun NewsImage(url: String?, modifier: Modifier = Modifier, stripes: Int = 8) {
    Box(modifier.clipToBounds()) {
        Stripes(Modifier.fillMaxSize(), count = stripes)
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop, // fill the frame, cut the edges
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

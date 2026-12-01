package vn.hcmut.culesverse.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Colour tokens from the Figma file "CulesVerse".
val Blue = Color(0xFF004D98)    // top bars, primary buttons, home team
val Garnet = Color(0xFFA50044)  // accents, "FAN POLL", sign out
val Gold = Color(0xFFEDBB00)    // selected tab, "Attend", next-match label
val Ink = Color(0xFF0B1B3A)     // main text
val Muted = Color(0xFF566579)   // secondary text, icons
val Card = Color(0xFFEEF3FA)    // cards and secondary buttons
val Line = Color(0xFFD5DFEC)    // borders, dividers, empty bar track
val Green = Color(0xFF1E7B4F)   // "fans going"

private val Colors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    secondary = Garnet,
    onSecondary = Color.White,
    tertiary = Gold,
    onTertiary = Ink,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    onSurfaceVariant = Muted,
    surfaceVariant = Card,
    outline = Line,
    outlineVariant = Line,
    error = Garnet,
)

/** The design is light-only; Roboto is the Android default font. */
@Composable
fun CulesTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}

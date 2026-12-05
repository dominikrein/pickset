package app.pickset.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Accent and photo overlay colors, the same in light and dark mode. */
val Coral = Color(0xFFF07B63)
val Amber = Color(0xFFF5C26B)

/** Marks rejected photos. */
val Reject = Color(0xFFE5484D)
val OverlayDark = Color(0xD11E1A18)

/** Theme-dependent surface and text colors. */
data class PicksetColors(
    val background: Color,
    val panel: Color,
    val track: Color,
    val outline: Color,
    val segmentSelected: Color,
    val text: Color,
    val muted: Color,
)

private val DarkColors = PicksetColors(
    background = Color(0xFF1E1A18),
    panel = Color(0xFF26211E),
    track = Color(0xFF332C28),
    outline = Color(0xFF3D3531),
    segmentSelected = Color(0xFF4A413C),
    text = Color(0xFFF3ECE7),
    muted = Color(0xFFB8ADA6),
)

private val LightColors = PicksetColors(
    background = Color(0xFFFBF6F1),
    panel = Color(0xFFFFFFFF),
    track = Color(0xFFF1E6DC),
    outline = Color(0xFFEADBCB),
    segmentSelected = Color(0xFFFFFFFF),
    text = Color(0xFF2B2420),
    muted = Color(0xFF85766B),
)

private val LocalPicksetColors = staticCompositionLocalOf { DarkColors }

val Background: Color @Composable @ReadOnlyComposable get() = LocalPicksetColors.current.background
val Panel: Color @Composable @ReadOnlyComposable get() = LocalPicksetColors.current.panel
val Track: Color @Composable @ReadOnlyComposable get() = LocalPicksetColors.current.track
val Outline: Color @Composable @ReadOnlyComposable get() = LocalPicksetColors.current.outline
val SegmentSelected: Color @Composable @ReadOnlyComposable get() = LocalPicksetColors.current.segmentSelected
val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalPicksetColors.current.text
val Muted: Color @Composable @ReadOnlyComposable get() = LocalPicksetColors.current.muted

/** Follows the system light/dark setting. */
@Composable
fun PicksetTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = Coral,
            onPrimary = Color.White,
            background = colors.background,
            onBackground = colors.text,
            surface = colors.panel,
            onSurface = colors.text,
            surfaceVariant = colors.track,
            onSurfaceVariant = colors.muted,
            outline = colors.outline,
        )
    } else {
        lightColorScheme(
            primary = Coral,
            onPrimary = Color.White,
            background = colors.background,
            onBackground = colors.text,
            surface = colors.panel,
            onSurface = colors.text,
            surfaceVariant = colors.track,
            onSurfaceVariant = colors.muted,
            outline = colors.outline,
        )
    }
    CompositionLocalProvider(LocalPicksetColors provides colors) {
        MaterialTheme(colorScheme = scheme) {
            // Text without an explicit color follows the theme everywhere, not only inside Surface/Scaffold.
            CompositionLocalProvider(LocalContentColor provides colors.text, content = content)
        }
    }
}

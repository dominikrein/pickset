package app.pickset.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Coral = Color(0xFFF07B63)
val Background = Color(0xFF1E1A18)
val Panel = Color(0xFF26211E)
val Track = Color(0xFF332C28)
val Outline = Color(0xFF3D3531)
val TextPrimary = Color(0xFFF3ECE7)
val Muted = Color(0xFFB8ADA6)
val Amber = Color(0xFFF5C26B)

@Composable
fun PicksetTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Coral,
            onPrimary = Color.White,
            background = Background,
            onBackground = TextPrimary,
            surface = Panel,
            onSurface = TextPrimary,
            surfaceVariant = Track,
            onSurfaceVariant = Muted,
            outline = Outline,
        ),
        content = content,
    )
}

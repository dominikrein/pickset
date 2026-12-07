package app.twinpic.ui

import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.twinpic.Celebration
import app.twinpic.R
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val DURATION_MS = 1800

private class Burst(val x: Float, val y: Float, val start: Float, val color: Color, val sparks: List<Pair<Float, Float>>)

/**
 * Reward after cleaning up: a short firework with the freed storage. Tap to close; it also
 * closes by itself. With animations turned off in the system settings only the card is shown.
 */
@Composable
fun FireworksOverlay(celebration: Celebration, onDone: () -> Unit) {
    val context = LocalContext.current
    val animate = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val progress = remember { Animatable(0f) }
    val bursts = remember {
        val colors = listOf(Coral, Amber, Reject, Color.White, Color(0xFF8FB996))
        val random = Random(celebration.hashCode())
        List(7) { i ->
            Burst(
                x = 0.15f + random.nextFloat() * 0.7f,
                y = 0.12f + random.nextFloat() * 0.4f,
                start = i * 0.09f,
                color = colors[i % colors.size],
                sparks = List(36) {
                    val angle = random.nextFloat() * 2f * Math.PI.toFloat()
                    val speed = 0.5f + random.nextFloat() * 0.5f
                    angle to speed
                },
            )
        }
    }
    LaunchedEffect(celebration) {
        if (animate) {
            progress.animateTo(1f, tween(DURATION_MS, easing = LinearEasing))
        } else {
            delay(DURATION_MS.toLong())
        }
        onDone()
    }

    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone),
        contentAlignment = Alignment.Center,
    ) {
        if (animate) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = size.minDimension * 0.28f
                for (burst in bursts) {
                    // Each burst lives for 45 % of the animation.
                    val t = ((progress.value - burst.start) / 0.45f)
                    if (t <= 0f || t >= 1f) continue
                    val center = Offset(burst.x * size.width, burst.y * size.height)
                    val alpha = (1f - t) * (1f - t)
                    for ((angle, speed) in burst.sparks) {
                        val distance = radius * speed * (1f - (1f - t) * (1f - t))
                        val gravity = size.height * 0.08f * t * t
                        val p = center + Offset(cos(angle) * distance, sin(angle) * distance + gravity)
                        drawCircle(burst.color.copy(alpha = alpha), radius = 3.dp.toPx() * (1f - t * 0.5f), center = p)
                    }
                }
            }
        }
        Column(
            Modifier.clip(RoundedCornerShape(24.dp)).background(Panel).padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.celebrate_title),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
            )
            Text(
                stringResource(R.string.celebrate_freed, Formatter.formatShortFileSize(context, celebration.freedBytes)),
                color = Coral,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                pluralStringResource(R.plurals.trashed_message, celebration.photos, celebration.photos),
                color = Muted,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

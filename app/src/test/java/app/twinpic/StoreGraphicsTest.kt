package app.twinpic

import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.twinpic.ui.Amber
import app.twinpic.ui.Coral
import app.twinpic.ui.TwinpicIcons
import app.twinpic.ui.TwinpicTheme
import app.twinpic.ui.Reject
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Store icon (512x512) and feature graphic (1024x500) for Google Play, written to docs/store. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoreGraphicsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(sdk = [35], qualifiers = "w512dp-h512dp-mdpi")
    fun icon() = capture("icon") {
        Box(Modifier.fillMaxSize().background(Coral)) {
            Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1024dp-h500dp-mdpi")
    fun featureGraphic() = capture("feature_graphic") {
        FeatureGraphic("Dubletten aufräumen.\nNur die besten Fotos behalten.")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1024dp-h500dp-mdpi")
    fun featureGraphicEn() = capture("feature_graphic_en") {
        FeatureGraphic("Clean up duplicates.\nKeep only your best photos.")
    }

    @Composable
    private fun FeatureGraphic(tagline: String) {
        Row(
            Modifier.fillMaxSize().background(Color(0xFF1E1A18)).padding(horizontal = 72.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(200.dp).clip(RoundedCornerShape(48.dp)).background(Coral)) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(56.dp))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Twinpic", color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                Text(tagline, color = Color(0xFFCFC6C0), fontSize = 30.sp, lineHeight = 40.sp)
                Spacer(Modifier.size(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Badge(TwinpicIcons.Cross, Reject)
                    Badge(TwinpicIcons.Face, Coral)
                    Badge(TwinpicIcons.Tip, Amber)
                    Badge(TwinpicIcons.Lock, Color(0xFF8FB996))
                }
            }
        }
    }

    @Composable
    private fun Badge(icon: ImageVector, color: Color) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), Alignment.Center) {
            Icon(icon, null, tint = color, modifier = Modifier.size(28.dp))
        }
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        compose.setContent { TwinpicTheme(dark = true) { content() } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/store/$name.png")
    }
}

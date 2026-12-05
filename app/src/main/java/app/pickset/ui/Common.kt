package app.pickset.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pickset.data.Photo
import app.pickset.image.BitmapLoader
import java.time.format.DateTimeFormatter
import java.util.Locale

val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d. MMMM yyyy", Locale.GERMAN)

@Composable
fun TopBar(title: String, subtitle: String?, trailing: String?, onBack: () -> Unit, onUndo: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(PicksetIcons.Back, contentDescription = "Zurück")
        }
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        if (subtitle != null) {
            Spacer(Modifier.width(10.dp))
            Text(subtitle, color = Muted, fontSize = 16.sp)
        }
        Spacer(Modifier.weight(1f))
        if (trailing != null) Text(trailing, color = Muted, fontSize = 14.sp)
        if (onUndo != null) {
            IconButton(onClick = onUndo, modifier = Modifier.padding(start = 4.dp)) {
                Icon(PicksetIcons.Undo, contentDescription = "Letzte Kollektion rückgängig", tint = Coral)
            }
        }
    }
}

@Composable
fun Thumbnail(photo: Photo, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, photo.id) {
        value = BitmapLoader.thumbnail(context, photo.uri)?.asImageBitmap()
    }
    Box(modifier.background(Track)) {
        bitmap?.let {
            Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Segment with a text label, or an icon (the label is then its content description). */
data class Segment(val label: String, val icon: ImageVector? = null)

@Composable
fun Segmented(items: List<Segment>, selected: Int, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(Track)
            .padding(4.dp),
    ) {
        items.forEachIndexed { i, item ->
            val isSelected = i == selected && enabled
            val color = when {
                !enabled -> Muted.copy(alpha = 0.4f)
                isSelected -> TextPrimary
                else -> Muted
            }
            Box(
                Modifier.weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) SegmentSelected else Color.Transparent)
                    .clickable(enabled = enabled) { onSelect(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (item.icon != null) {
                    Icon(item.icon, contentDescription = item.label, tint = color, modifier = Modifier.size(22.dp))
                } else {
                    Text(
                        item.label,
                        color = color,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 15.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

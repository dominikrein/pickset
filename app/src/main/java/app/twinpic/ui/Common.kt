package app.twinpic.ui

import androidx.compose.ui.text.style.TextOverflow
import app.twinpic.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.BoxWithConstraints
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
import app.twinpic.data.Photo
import app.twinpic.image.BitmapLoader
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Long date in the user's language, e.g. "Sat, 5 December 2026" or "Sa., 5. Dezember 2026". */
fun dayFormat(): DateTimeFormatter = localizedFormat("EEEdMMMMyyyy")

/** Date pattern from Android's best-fit skeletons, so order and punctuation follow the locale. */
fun localizedFormat(skeleton: String): DateTimeFormatter {
    val locale = Locale.getDefault()
    return DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale)
}

@Composable
fun TopBar(title: String, subtitle: String?, trailing: String?, onBack: () -> Unit, onUndo: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(TwinpicIcons.Back, contentDescription = stringResource(R.string.back))
        }
        // Title and subtitle take the free space; only the title is shortened when it does not fit.
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (subtitle != null) {
                Spacer(Modifier.width(10.dp))
                Text(subtitle, color = Muted, fontSize = 16.sp, maxLines = 1)
            }
        }
        if (trailing != null) Text(trailing, color = Muted, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
        if (onUndo != null) {
            IconButton(onClick = onUndo, modifier = Modifier.padding(start = 4.dp)) {
                Icon(TwinpicIcons.Undo, contentDescription = stringResource(R.string.undo_last), tint = Coral)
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

/** Single-line text that shrinks its font until it fits the available width (buttons on narrow screens). */
@Composable
fun FitText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    minFontSize: TextUnit = 11.sp,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        var size by remember(text, fontSize, maxWidth) { mutableStateOf(fontSize) }
        var ready by remember(text, fontSize, maxWidth) { mutableStateOf(false) }
        Text(
            text,
            modifier = Modifier.drawWithContent { if (ready) drawContent() },
            color = color,
            fontSize = size,
            fontWeight = fontWeight,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { result ->
                if (result.didOverflowWidth && size.value > minFontSize.value) {
                    size = (size.value * 0.92f).sp
                } else {
                    ready = true
                }
            },
        )
    }
}

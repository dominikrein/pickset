package app.twinpic.ui

import app.twinpic.R
import androidx.compose.ui.res.stringResource
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.twinpic.AppViewModel
import app.twinpic.PickMode
import app.twinpic.analysis.Warning
import app.twinpic.data.Photo
import app.twinpic.image.BitmapLoader
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_SCALE = 8f
private const val DOUBLE_TAP_SCALE = 3f

/**
 * Full screen view of the photos of a set: swipe between them, pinch or double tap to zoom,
 * and mark the current photo with the big button at the bottom.
 */
@Composable
fun FullscreenViewer(
    vm: AppViewModel,
    set: List<Photo>,
    startIndex: Int,
    warnings: (Photo) -> List<Warning>,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val pager = rememberPagerState(initialPage = startIndex) { set.size }
    val photo = set[pager.currentPage.coerceIn(set.indices)]
    val marked = photo.id in vm.selection
    val rejectMode = vm.pickMode == PickMode.REJECT

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { set[it].id }, beyondViewportPageCount = 1) { page ->
            ZoomableImage(set[page])
        }
        if (marked && rejectMode) {
            Box(Modifier.fillMaxSize().border(4.dp, Reject))
        } else if (marked) {
            Box(Modifier.fillMaxSize().border(4.dp, Coral))
        }

        Row(
            Modifier.fillMaxWidth().background(OverlayDark).padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(TwinpicIcons.Back, contentDescription = stringResource(R.string.close), tint = Color.White)
            }
            Text(stringResource(R.string.position, pager.currentPage + 1, set.size), color = Color.White, fontSize = 16.sp)
            Spacer(Modifier.weight(1f))
            if (photo.id == vm.bestId) {
                Row(
                    Modifier.padding(end = 8.dp).clip(RoundedCornerShape(50)).background(Amber.copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(TwinpicIcons.Tip, contentDescription = null, tint = Amber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.tip), color = Amber, fontSize = 14.sp)
                }
            }
            Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                warnings(photo).forEach { WarningBadge(it) }
            }
        }

        val (label, color, icon) = when {
            rejectMode && marked -> Triple(stringResource(R.string.rejected), Reject, TwinpicIcons.Cross)
            rejectMode -> Triple(stringResource(R.string.reject), Reject, TwinpicIcons.Cross)
            else -> Triple(stringResource(R.string.keep), Coral, TwinpicIcons.Check)
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(OverlayDark).padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(50))
                    .then(if (marked) Modifier.background(color) else Modifier.border(2.dp, color, RoundedCornerShape(50)))
                    .clickable { vm.toggle(photo.id) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = if (marked) Color.White else color, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(label, color = if (marked) Color.White else color, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** One photo, fitted to the screen, with its own pinch and double tap zoom. Sharp regions are decoded when zoomed. */
@Composable
private fun ZoomableImage(photo: Photo) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, photo.id) {
        value = BitmapLoader.load(context, photo.uri)?.asImageBitmap()
    }
    var box by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(photo.id) { mutableFloatStateOf(1f) }
    var offset by remember(photo.id) { mutableStateOf(Offset.Zero) }

    val img = image
    val container = Size(box.width.toFloat(), box.height.toFloat())
    val fit = if (img != null && box.width > 0) fitRect(container, img.width, img.height) else null

    fun displayed(s: Float, o: Offset): Rect? {
        val f = fit ?: return null
        val c = Offset(container.width / 2f, container.height / 2f)
        return Rect(Offset(c.x - f.width * s / 2f + o.x, c.y - f.height * s / 2f + o.y), Size(f.width * s, f.height * s))
    }

    fun clampOffset(s: Float, o: Offset): Offset {
        val f = fit ?: return Offset.Zero
        val bx = max(0f, (f.width * s - container.width) / 2f)
        val by = max(0f, (f.height * s - container.height) / 2f)
        return Offset(o.x.coerceIn(-bx, bx), o.y.coerceIn(-by, by))
    }

    fun zoomAround(point: Offset, newScale: Float, pan: Offset = Offset.Zero) {
        val s = newScale.coerceIn(1f, MAX_SCALE)
        val c = Offset(container.width / 2f, container.height / 2f)
        val o = point + pan - c - (point - c - offset) * (s / scale)
        offset = clampOffset(s, o)
        scale = s
    }

    // Visible part of the photo, normalized; decoded sharp from the original once a gesture settles.
    val visible = displayed(scale, offset)?.let { d ->
        if (scale < 1.3f) null
        else RectF(
            floor3((0f - d.left) / d.width), floor3((0f - d.top) / d.height),
            ceil3((container.width - d.left) / d.width), ceil3((container.height - d.top) / d.height),
        )
    }
    val region by produceState<Pair<RectF, ImageBitmap>?>(null, visible) {
        val rect = visible ?: return@produceState
        delay(200)
        BitmapLoader.region(context, photo.uri, rect, box.width)?.let { value = rect to it.asImageBitmap() }
    }

    Box(
        Modifier.fillMaxSize()
            .onSizeChanged { box = it }
            .pointerInput(photo.id) {
                detectTapGestures(
                    onDoubleTap = { pos -> zoomAround(pos, if (scale > 1.05f) 1f else DOUBLE_TAP_SCALE) },
                )
            }
            .pointerInput(photo.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        // One finger only pans a zoomed photo; otherwise the pager gets the swipe.
                        if (fingers >= 2 || (fingers == 1 && scale > 1.01f)) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val before = offset
                            zoomAround(centroid, scale * zoom, pan)
                            // At the edge of a zoomed photo, let the swipe through to the pager.
                            val stuck = fingers == 1 && abs(pan.x) > abs(pan.y) && offset.x == before.x
                            if (!stuck) event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        if (img == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Muted)
        } else {
            Canvas(Modifier.fillMaxSize()) {
                val d = displayed(scale, offset) ?: return@Canvas
                drawImage(
                    image = img,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(img.width, img.height),
                    dstOffset = IntOffset(d.left.roundToInt(), d.top.roundToInt()),
                    dstSize = IntSize(d.width.roundToInt(), d.height.roundToInt()),
                    filterQuality = FilterQuality.High,
                )
                val sharp = region
                if (sharp != null && sharp.first == visible) {
                    val r = sharp.first
                    drawImage(
                        image = sharp.second,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(sharp.second.width, sharp.second.height),
                        dstOffset = IntOffset((d.left + r.left * d.width).roundToInt(), (d.top + r.top * d.height).roundToInt()),
                        dstSize = IntSize(
                            (r.width() * d.width).roundToInt().coerceAtLeast(1),
                            (r.height() * d.height).roundToInt().coerceAtLeast(1),
                        ),
                        filterQuality = FilterQuality.High,
                    )
                }
            }
        }
    }
}

private fun floor3(v: Float) = (floor(v * 1000f) / 1000f).coerceIn(0f, 1f)

private fun ceil3(v: Float) = (ceil(v * 1000f) / 1000f).coerceIn(0f, 1f)

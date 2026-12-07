package app.twinpic.ui

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import app.twinpic.AppViewModel
import app.twinpic.analysis.FaceBox
import app.twinpic.data.Photo
import app.twinpic.image.BitmapLoader
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Minimap: touch or drag picks the area (or a face in face mode), shown with the visible area plus mode (face/full/area) and zoom level (2x/3x/5x). */
@Composable
fun ZoomPanel(vm: AppViewModel, set: List<Photo>) {
    val reference = set.firstOrNull { it.id in vm.selection }
        ?: set.firstOrNull { it.id == vm.bestId }
        ?: set.first()
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Panel,
        border = BorderStroke(1.dp, Outline),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val controls: @Composable () -> Unit = {
                Column(Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Segmented(
                        items = ZoomMode.entries.map { Segment(stringResource(it.label), it.icon) },
                        selected = vm.zoomMode.ordinal,
                    ) { vm.zoomMode = ZoomMode.entries[it] }
                    Segmented(
                        items = ZOOM_LEVELS.map { Segment("${it.roundToInt()}×") },
                        // Whole photo has no zoom; tapping a step there switches to area mode.
                        selected = if (vm.zoomMode == ZoomMode.FULL) -1 else ZOOM_LEVELS.indexOfFirst { abs(it - vm.zoom) < 0.05f },
                    ) { vm.chooseZoom(ZOOM_LEVELS[it]) }
                }
            }
            if (vm.minimapRight) {
                controls()
                Spacer(Modifier.width(12.dp))
            }
            MiniMap(
                photo = reference,
                faces = vm.analyses[reference.id]?.faces,
                mode = vm.zoomMode,
                zoom = vm.zoom,
                center = vm.center,
                faceTarget = vm.faceTarget,
                onTouch = vm::minimapTouch,
                onDrag = vm::minimapDrag,
                onPinch = vm::minimapPinch,
                modifier = Modifier.weight(1f).aspectRatio(4f / 3f),
            )
            if (!vm.minimapRight) {
                Spacer(Modifier.width(12.dp))
                controls()
            }
        }
    }
}

@Composable
private fun MiniMap(
    photo: Photo,
    faces: List<FaceBox>?,
    mode: ZoomMode,
    zoom: Float,
    center: Offset,
    faceTarget: Offset?,
    onTouch: (Offset, List<FaceBox>?) -> Unit,
    onDrag: (Offset) -> Unit,
    onPinch: (Offset, Float) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, photo.id) {
        value = BitmapLoader.load(context, photo.uri)?.asImageBitmap()
    }
    val currentOnTouch by rememberUpdatedState(onTouch)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnPinch by rememberUpdatedState(onPinch)
    val currentFaces by rememberUpdatedState(faces)
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black)) {
        val img = image ?: return@Box
        Canvas(
            Modifier.fillMaxSize().pointerInput(img) {
                fun toImage(p: Offset): Offset {
                    val fit = fitRect(size.toSize(), img.width, img.height)
                    return Offset(
                        ((p.x - fit.left) / fit.width).coerceIn(0f, 1f),
                        ((p.y - fit.top) / fit.height).coerceIn(0f, 1f),
                    )
                }
                // One finger picks and drags the area, two fingers resize the frame.
                awaitEachGesture {
                    val down = awaitFirstDown()
                    currentOnTouch(toImage(down.position), currentFaces)
                    down.consume()
                    var pinched = false
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            pinched = true
                            val zoomChange = event.calculateZoom()
                            if (zoomChange != 1f) currentOnPinch(toImage(event.calculateCentroid()), zoomChange)
                        } else if (!pinched && pressed.size == 1) {
                            currentOnDrag(toImage(pressed[0].position))
                        }
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
        ) {
            val fit = fitRect(size, img.width, img.height)
            drawImage(
                image = img,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(img.width, img.height),
                dstOffset = IntOffset(fit.left.roundToInt(), fit.top.roundToInt()),
                dstSize = IntSize(fit.width.roundToInt(), fit.height.roundToInt()),
                filterQuality = FilterQuality.Medium,
            )
            // Tiles are square, so the window is computed for aspect 1.
            val win = computeWindow(img.width, img.height, 1f, mode, zoom, center, faces, faceTarget) ?: return@Canvas
            val s = fit.width / img.width
            drawBrackets(
                Rect(
                    fit.left + win.left * s,
                    fit.top + win.top * s,
                    fit.left + (win.left + win.width) * s,
                    fit.top + (win.top + win.height) * s,
                ),
                Amber,
            )
        }
    }
}

private fun DrawScope.drawBrackets(r: Rect, color: Color) {
    val len = min(r.width, r.height) * 0.3f
    val stroke = 2.dp.toPx()
    val corners = listOf(
        r.topLeft to Offset(1f, 1f),
        r.topRight to Offset(-1f, 1f),
        r.bottomLeft to Offset(1f, -1f),
        r.bottomRight to Offset(-1f, -1f),
    )
    for ((p, d) in corners) {
        drawLine(color, p, p + Offset(len * d.x, 0f), stroke, StrokeCap.Round)
        drawLine(color, p, p + Offset(0f, len * d.y), stroke, StrokeCap.Round)
    }
}

package app.twinpic.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import app.twinpic.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.twinpic.PickMode
import androidx.compose.material3.AlertDialog
import android.graphics.RectF
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.twinpic.AppViewModel
import app.twinpic.analysis.FaceBox
import app.twinpic.analysis.PhotoAnalysis
import app.twinpic.analysis.Warning
import app.twinpic.analysis.warningsFor
import app.twinpic.data.Photo
import app.twinpic.image.BitmapLoader

@Composable
fun SetScreen(vm: AppViewModel) {
    BackHandler { vm.backToDays() }
    val set = vm.sets.getOrNull(vm.setIndex)
    val preparing = vm.preparing
    if (preparing != null || set == null) {
        PreparingView(preparing ?: 0f, vm::backToDays)
        return
    }
    var confirmAll by remember(vm.setIndex) { mutableStateOf(false) }
    var fullscreen by remember(vm.setIndex) { mutableStateOf<Int?>(null) }
    val maxSharpness = set.maxOf { vm.analyses[it.id]?.sharpness ?: 0f }
    val warningsOf = { photo: Photo -> vm.analyses[photo.id]?.let { warningsFor(it, maxSharpness) }.orEmpty() }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        TopBar(
            // The day gives context; the position on the right already tells which collection this is.
            title = vm.currentDate?.let { dayLabel(it) }.orEmpty(),
            subtitle = pluralStringResource(R.plurals.photos_count, set.size, set.size),
            trailing = stringResource(R.string.position, vm.setIndex + 1, vm.sets.size),
            onBack = vm::backToDays,
            onUndo = if (vm.canUndo) vm::undo else null,
        )
        LinearProgressIndicator(
            progress = { (vm.setIndex + 1f) / vm.sets.size },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = Coral,
            trackColor = Track,
            strokeCap = StrokeCap.Round,
        )
        val grid: @Composable (Modifier, Int) -> Unit = { modifier, columns ->
            // New grid state per set, so every collection starts scrolled to the top.
            key(vm.setIndex) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = modifier,
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(set, key = { _, it -> it.id }) { index, photo ->
                        val analysis = vm.analyses[photo.id]
                        PhotoTile(
                            photo = photo,
                            analysis = analysis,
                            warnings = warningsOf(photo),
                            marked = photo.id in vm.selection,
                            rejectMode = vm.pickMode == PickMode.REJECT,
                            best = photo.id == vm.bestId,
                            mode = vm.zoomMode,
                            zoom = vm.zoom,
                            center = vm.center,
                            faceTarget = vm.faceTarget,
                            onToggle = { vm.toggle(photo.id) },
                            onOpen = { fullscreen = index },
                            onTransform = vm::transform,
                            onFocus = vm::focusAt,
                        )
                    }
                }
            }
        }
        val controls: @Composable () -> Unit = {
            ZoomPanel(vm, set)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = vm::skipSet, contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.weight(1f).height(56.dp)) {
                    FitText(stringResource(R.string.skip), 16.sp, color = TextPrimary)
                }
                val save = { if (vm.rejectsWholeSet) confirmAll = true else vm.nextSet() }
                val label = when {
                    vm.rejectsWholeSet -> stringResource(R.string.keep_none)
                    vm.pickMode == PickMode.REJECT && vm.selection.isEmpty() -> stringResource(R.string.keep_all)
                    vm.pickMode == PickMode.REJECT -> pluralStringResource(R.plurals.reject_n, vm.selection.size, vm.selection.size)
                    else -> pluralStringResource(R.plurals.keep_n, vm.selection.size, vm.selection.size)
                }
                if (vm.rejectsWholeSet) {
                    OutlinedButton(onClick = save, contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.weight(1.4f).height(56.dp)) {
                        FitText(label, 16.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Button(onClick = save, contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.weight(1.4f).height(56.dp)) {
                        FitText(label, 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        // Tablets and landscape: photos on the left, zoom panel and buttons on the right.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = (maxWidth >= 600.dp && maxWidth > maxHeight) || maxWidth >= 840.dp
            val gridWidth = maxWidth - 400.dp
            val gridHeight = maxHeight
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    grid(Modifier.weight(1f).fillMaxHeight(), fittingColumns(set.size, gridWidth, gridHeight))
                    Column(Modifier.width(400.dp).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) { controls() }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    grid(Modifier.weight(1f).fillMaxWidth(), phoneColumns(set.size))
                    controls()
                }
            }
        }
    }
    fullscreen?.let { start ->
        FullscreenViewer(vm, set, start, warningsOf, onClose = { fullscreen = null })
    }
    }
    if (confirmAll) {
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text(pluralStringResource(R.plurals.reject_all_title, set.size, set.size)) },
            text = { Text(stringResource(R.string.reject_all_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmAll = false
                    vm.nextSet()
                }) { Text(stringResource(R.string.reject), color = Reject) }
            },
            dismissButton = {
                TextButton(onClick = { confirmAll = false }) { Text(stringResource(R.string.cancel)) }
            },
            containerColor = Panel,
        )
    }
}

private fun phoneColumns(count: Int) = when {
    count == 1 -> 1
    count <= 4 -> 2
    else -> 3
}

/** Fewest columns that show all tiles without scrolling (16 dp padding, 12 dp gaps), at least the phone layout. */
private fun fittingColumns(count: Int, width: Dp, height: Dp): Int {
    for (c in phoneColumns(count)..count) {
        val tile = (width - 32.dp - 12.dp * (c - 1)) / c
        val rows = (count + c - 1) / c
        if (tile * rows + 12.dp * (rows - 1) + 32.dp <= height) return c
    }
    return count.coerceAtMost(6)
}

@Composable
private fun PreparingView(progress: Float, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = Coral)
        Text(stringResource(R.string.searching_similar), textAlign = TextAlign.Center)
        LinearProgressIndicator(progress = { progress }, color = Coral, trackColor = Track)
        TextButton(onClick = onBack) { Text(stringResource(R.string.cancel)) }
    }
}

private class TileState(
    val image: ImageBitmap?,
    val mode: ZoomMode,
    val zoom: Float,
    val center: Offset,
    val faces: List<FaceBox>?,
    val faceTarget: Offset?,
    val onToggle: () -> Unit,
    val onOpen: () -> Unit,
    val onTransform: (Offset, Offset, Float) -> Unit,
    val onFocus: (Offset) -> Unit,
)

/**
 * One photo of a set. Tap anywhere toggles the mark (reject or keep, depending on the mode),
 * long press opens it full screen, double tap focuses all tiles on that spot,
 * two fingers pan and pinch all tiles together. One-finger drags scroll the grid.
 */
@Composable
private fun PhotoTile(
    photo: Photo,
    analysis: PhotoAnalysis?,
    warnings: List<Warning>,
    marked: Boolean,
    rejectMode: Boolean,
    best: Boolean,
    mode: ZoomMode,
    zoom: Float,
    center: Offset,
    faceTarget: Offset?,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onTransform: (Offset, Offset, Float) -> Unit,
    onFocus: (Offset) -> Unit,
) {
    val context = LocalContext.current
    var failed by remember(photo.id) { mutableStateOf(false) }
    val image by produceState<ImageBitmap?>(null, photo.id) {
        val bitmap = BitmapLoader.load(context, photo.uri)
        failed = bitmap == null
        value = bitmap?.asImageBitmap()
    }
    val faces = analysis?.faces
    var tileSize by remember { mutableStateOf(IntSize.Zero) }
    val base = image
    val window = if (base != null && tileSize.width > 0 && tileSize.height > 0) {
        computeWindow(base.width, base.height, tileSize.width.toFloat() / tileSize.height, mode, zoom, center, faces, faceTarget)
    } else {
        null
    }
    // When zoomed beyond the base bitmap, decode the visible part from the original file.
    val regionRect = if (base != null && window != null && window.width < tileSize.width) {
        RectF(
            floor3(window.left / base.width),
            floor3(window.top / base.height),
            ceil3((window.left + window.width) / base.width),
            ceil3((window.top + window.height) / base.height),
        )
    } else {
        null
    }
    val region by produceState<Pair<RectF, ImageBitmap>?>(null, regionRect, tileSize.width) {
        val rect = regionRect ?: return@produceState
        delay(150) // wait until a gesture settles
        BitmapLoader.region(context, photo.uri, rect, tileSize.width)?.let { value = rect to it.asImageBitmap() }
    }
    val state by rememberUpdatedState(TileState(image, mode, zoom, center, faces, faceTarget, onToggle, onOpen, onTransform, onFocus))
    val shape = RoundedCornerShape(18.dp)

    Box(
        Modifier.aspectRatio(1f)
            .onSizeChanged { tileSize = it }
            .clip(shape)
            .background(Track)
            .then(
                when {
                    marked -> Modifier.border(3.dp, if (rejectMode) Reject else Coral, shape)
                    best -> Modifier.border(2.dp, Amber, shape)
                    else -> Modifier
                },
            )
            .pointerInput(photo.id) {
                detectTapGestures(
                    onTap = { state.onToggle() },
                    onLongPress = { state.onOpen() },
                    onDoubleTap = { pos ->
                        val s = state
                        val img = s.image ?: return@detectTapGestures
                        val tw = size.width.toFloat()
                        val th = size.height.toFloat()
                        val win = computeWindow(img.width, img.height, tw / th, s.mode, s.zoom, s.center, s.faces, s.faceTarget)
                        s.onFocus(tileToImage(win, pos, img.width, img.height, tw, th))
                    },
                )
            }
            .pointerInput(photo.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } >= 2) {
                            val zoomChange = event.calculateZoom()
                            val pan = event.calculatePan()
                            val s = state
                            val img = s.image
                            if (img != null && (zoomChange != 1f || pan != Offset.Zero)) {
                                val tw = size.width.toFloat()
                                val th = size.height.toFloat()
                                val win = computeWindow(img.width, img.height, tw / th, s.mode, s.zoom, s.center, s.faces, s.faceTarget)
                                val spp = srcPerPx(win, img.width, img.height, tw, th)
                                val winCenter = win?.let { Offset(it.center.x / img.width, it.center.y / img.height) }
                                    ?: Offset(0.5f, 0.5f)
                                s.onTransform(
                                    winCenter,
                                    Offset(-pan.x * spp / img.width, -pan.y * spp / img.height),
                                    zoomChange,
                                )
                            }
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        when {
            base != null -> Canvas(Modifier.fillMaxSize()) {
                drawPhoto(base, window)
                val sharp = region
                if (window != null && sharp != null && sharp.first == regionRect) {
                    drawRegion(sharp.second, sharp.first, window, base.width, base.height)
                }
            }
            failed -> Text(
                stringResource(R.string.photo_load_failed),
                color = Muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center),
            )
            else -> CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp), strokeWidth = 2.dp, color = Muted)
        }
        if (marked && rejectMode) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
        SelectionMark(marked, rejectMode, Modifier.align(Alignment.TopEnd).padding(10.dp))
        if (warnings.isNotEmpty()) {
            Row(
                Modifier.align(Alignment.BottomStart).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                warnings.forEach { WarningBadge(it) }
            }
        }
    }
}

private fun floor3(v: Float) = (floor(v * 1000f) / 1000f).coerceIn(0f, 1f)

private fun ceil3(v: Float) = (ceil(v * 1000f) / 1000f).coerceIn(0f, 1f)

/** Draws a sharp region decode over the tile, placed exactly where the window shows it. */
private fun DrawScope.drawRegion(img: ImageBitmap, rect: RectF, win: Window, bw: Int, bh: Int) {
    val wl = win.left / bw
    val wt = win.top / bh
    val ww = win.width / bw
    val wh = win.height / bh
    val left = (rect.left - wl) / ww * size.width
    val top = (rect.top - wt) / wh * size.height
    val width = rect.width() / ww * size.width
    val height = rect.height() / wh * size.height
    drawImage(
        image = img,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(img.width, img.height),
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.High,
    )
}

val Warning.icon: ImageVector
    get() = when (this) {
        Warning.BLURRY -> TwinpicIcons.Blurry
        Warning.SHAKY -> TwinpicIcons.Shaky
        Warning.EYES_CLOSED -> TwinpicIcons.EyesClosed
    }

@Composable
fun WarningBadge(warning: Warning) {
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(OverlayDark),
        contentAlignment = Alignment.Center,
    ) {
        Icon(warning.icon, contentDescription = stringResource(warning.label), tint = Amber, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun SelectionMark(selected: Boolean, rejectMode: Boolean, modifier: Modifier) {
    Box(
        modifier.size(30.dp)
            .clip(CircleShape)
            .then(
                if (selected) Modifier.background(if (rejectMode) Reject else Coral)
                else Modifier.background(Color.Black.copy(alpha = 0.2f)).border(2.dp, Color.White, CircleShape),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected && rejectMode) {
            Icon(TwinpicIcons.Cross, contentDescription = stringResource(R.string.rejected), tint = Color.White, modifier = Modifier.size(20.dp))
        } else if (selected) {
            Icon(TwinpicIcons.Check, contentDescription = stringResource(R.string.keep), tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

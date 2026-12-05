package app.pickset.ui

import app.pickset.PickMode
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
import app.pickset.AppViewModel
import app.pickset.analysis.FaceBox
import app.pickset.analysis.PhotoAnalysis
import app.pickset.analysis.Warning
import app.pickset.analysis.warningsFor
import app.pickset.data.Photo
import app.pickset.image.BitmapLoader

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
            title = "Kollektion ${vm.setIndex + 1}",
            subtitle = if (set.size == 1) "1 Foto" else "${set.size} Fotos",
            trailing = "${vm.setIndex + 1} / ${vm.sets.size}",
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
        // New grid state per set, so every collection starts scrolled to the top.
        key(vm.setIndex) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(
                    when {
                        set.size == 1 -> 1
                        set.size <= 4 -> 2
                        else -> 3
                    },
                ),
                modifier = Modifier.weight(1f).fillMaxWidth(),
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
        ZoomPanel(vm, set)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(onClick = vm::skipSet, modifier = Modifier.weight(1f).height(56.dp)) {
                Text("Überspringen", fontSize = 16.sp, color = TextPrimary)
            }
            val save = { if (vm.rejectsWholeSet) confirmAll = true else vm.nextSet() }
            val label = when {
                vm.rejectsWholeSet -> "Keine behalten"
                vm.pickMode == PickMode.REJECT && vm.selection.isEmpty() -> "Alle behalten"
                vm.pickMode == PickMode.REJECT -> "${vm.selection.size} aussortieren"
                else -> "${vm.selection.size} behalten"
            }
            if (vm.rejectsWholeSet) {
                OutlinedButton(onClick = save, modifier = Modifier.weight(1.4f).height(56.dp)) {
                    Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                }
            } else {
                Button(onClick = save, modifier = Modifier.weight(1.4f).height(56.dp)) {
                    Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
            title = { Text("Alle ${set.size} Fotos aussortieren?") },
            text = { Text("Aus dieser Kollektion bleibt dann kein Foto übrig.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmAll = false
                    vm.nextSet()
                }) { Text("Aussortieren", color = Reject) }
            },
            dismissButton = {
                TextButton(onClick = { confirmAll = false }) { Text("Abbrechen") }
            },
            containerColor = Panel,
        )
    }
}

@Composable
private fun PreparingView(progress: Float, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = Coral)
        Text("Suche ähnliche Fotos …", textAlign = TextAlign.Center)
        LinearProgressIndicator(progress = { progress }, color = Coral, trackColor = Track)
        TextButton(onClick = onBack) { Text("Abbrechen") }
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
                "Foto kann nicht\ngeladen werden",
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
        Warning.BLURRY -> PicksetIcons.Blurry
        Warning.SHAKY -> PicksetIcons.Shaky
        Warning.EYES_CLOSED -> PicksetIcons.EyesClosed
    }

@Composable
fun WarningBadge(warning: Warning) {
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(OverlayDark),
        contentAlignment = Alignment.Center,
    ) {
        Icon(warning.icon, contentDescription = warning.label, tint = Amber, modifier = Modifier.size(16.dp))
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
            Icon(PicksetIcons.Cross, contentDescription = "Aussortiert", tint = Color.White, modifier = Modifier.size(20.dp))
        } else if (selected) {
            Icon(PicksetIcons.Check, contentDescription = "Behalten", tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

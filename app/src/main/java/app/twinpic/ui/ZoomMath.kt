package app.twinpic.ui

import app.twinpic.R
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.twinpic.analysis.FaceBox
import app.twinpic.analysis.focusBox
import app.twinpic.analysis.nearestTo
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ZoomMode(@StringRes val label: Int, val icon: ImageVector) {
    FACE(R.string.zoom_face, TwinpicIcons.Face),
    FULL(R.string.zoom_full, TwinpicIcons.Full),
    AREA(R.string.zoom_area, TwinpicIcons.Area),
}

val ZOOM_LEVELS = listOf(2f, 3f, 5f)

/** Visible part of a bitmap, in bitmap pixels. */
data class Window(val left: Float, val top: Float, val width: Float, val height: Float) {
    val center get() = Offset(left + width / 2f, top + height / 2f)
}

/**
 * Crop window for a tile with the given aspect ratio. Returns null for [ZoomMode.FULL]
 * (whole image, fitted). The window size depends only on the zoom level, so every photo
 * of a set is shown at the same scale. Face mode centers it on the photo's own faces
 * (or on the face nearest to [faceTarget] if one was picked), area mode on the shared
 * normalized [center].
 */
fun computeWindow(
    bw: Int,
    bh: Int,
    tileAspect: Float,
    mode: ZoomMode,
    zoom: Float,
    center: Offset,
    faces: List<FaceBox>?,
    faceTarget: Offset? = null,
): Window? {
    if (mode == ZoomMode.FULL || bw <= 0 || bh <= 0 || tileAspect <= 0f) return null
    val focus = when {
        mode != ZoomMode.FACE -> null
        faceTarget != null -> faces?.nearestTo(faceTarget)
        else -> faces?.focusBox()
    }
    val base = min(bw, bh) / zoom.coerceAtLeast(1f)
    var w: Float
    var h: Float
    if (tileAspect >= 1f) {
        w = base
        h = base / tileAspect
    } else {
        h = base
        w = base * tileAspect
    }
    val cx = (focus?.centerX ?: center.x) * bw
    val cy = (focus?.centerY ?: center.y) * bh
    if (w > bw) {
        h *= bw / w
        w = bw.toFloat()
    }
    if (h > bh) {
        w *= bh / h
        h = bh.toFloat()
    }
    val left = (cx - w / 2f).coerceIn(0f, bw - w)
    val top = (cy - h / 2f).coerceIn(0f, bh - h)
    return Window(left, top, w, h)
}

fun fitRect(container: Size, bw: Int, bh: Int): Rect {
    val s = min(container.width / bw, container.height / bh)
    val w = bw * s
    val h = bh * s
    val l = (container.width - w) / 2f
    val t = (container.height - h) / 2f
    return Rect(l, t, l + w, t + h)
}

/** Bitmap pixels per screen pixel for the given window. */
fun srcPerPx(win: Window?, bw: Int, bh: Int, tw: Float, th: Float): Float =
    win?.let { it.width / tw } ?: max(bw / tw, bh / th)

/** Maps a touch point in a tile to normalized image coordinates. */
fun tileToImage(win: Window?, pos: Offset, bw: Int, bh: Int, tw: Float, th: Float): Offset {
    val p = if (win != null) {
        Offset((win.left + pos.x * win.width / tw) / bw, (win.top + pos.y * win.height / th) / bh)
    } else {
        val fit = fitRect(Size(tw, th), bw, bh)
        Offset((pos.x - fit.left) / fit.width, (pos.y - fit.top) / fit.height)
    }
    return Offset(p.x.coerceIn(0f, 1f), p.y.coerceIn(0f, 1f))
}

fun DrawScope.drawPhoto(img: ImageBitmap, win: Window?) {
    if (win == null) {
        val r = fitRect(size, img.width, img.height)
        drawImage(
            image = img,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(img.width, img.height),
            dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()),
            dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt()),
            filterQuality = FilterQuality.High,
        )
        return
    }
    val l = win.left.toInt().coerceIn(0, img.width - 1)
    val t = win.top.toInt().coerceIn(0, img.height - 1)
    val w = win.width.roundToInt().coerceIn(1, img.width - l)
    val h = win.height.roundToInt().coerceIn(1, img.height - t)
    drawImage(
        image = img,
        srcOffset = IntOffset(l, t),
        srcSize = IntSize(w, h),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        filterQuality = FilterQuality.High,
    )
}

package com.a4sizepaper.typing.texttopdf.scannerpdf.screens

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Corners of the paper as parts of the photo, 0..1: top left, top right, bottom right, bottom left. */
internal fun insetCorners(inset: Float) =
    listOf(Offset(inset, inset), Offset(1f - inset, inset), Offset(1f - inset, 1f - inset), Offset(inset, 1f - inset))

internal val WHOLE_PHOTO = insetCorners(0f)

/** The corners after the photo is turned a quarter to the right. */
internal fun turnCorners(corners: List<Offset>): List<Offset> =
    listOf(3, 0, 1, 2).map { corners[it] }.map { Offset(1f - it.y, it.x) }

/** True while the four corners still form a proper sheet: not crossed, not folded in, not tiny. */
internal fun isSheet(c: List<Offset>) = c.indices.all { i ->
    val a = c[i]
    val b = c[(i + 1) % 4]
    val d = c[(i + 2) % 4]
    (b - a).getDistance() > .06f && (b.x - a.x) * (d.y - b.y) - (b.y - a.y) * (d.x - b.x) > .002f
}

private fun flat(c: List<Offset>, w: Float, h: Float) = FloatArray(8) { if (it % 2 == 0) c[it / 2].x * w else c[it / 2].y * h }

/** Cuts the sheet out of the photo and lays it flat, so a page photographed at an angle becomes a rectangle. */
internal fun cutSheet(photo: Bitmap, corners: List<Offset>): Bitmap {
    if (corners == WHOLE_PHOTO) return photo
    val from = flat(corners, photo.width.toFloat(), photo.height.toFloat())
    fun side(a: Int, b: Int) = hypot(from[a * 2] - from[b * 2], from[a * 2 + 1] - from[b * 2 + 1])
    val w = maxOf(side(0, 1), side(3, 2)).roundToInt().coerceAtLeast(10)
    val h = maxOf(side(0, 3), side(1, 2)).roundToInt().coerceAtLeast(10)
    val lay = Matrix()
    if (!lay.setPolyToPoly(from, 0, flat(WHOLE_PHOTO, w.toFloat(), h.toFloat()), 0, 4)) return photo
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
        android.graphics.Canvas(it).drawBitmap(photo, lay, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }
}

/** Keeps a signature on the same spot of the paper when the corners change after signing. */
internal fun keepStrokes(strokes: List<List<Pair<Float, Float>>>, before: List<Offset>, after: List<Offset>): List<List<Pair<Float, Float>>> {
    if (strokes.isEmpty() || before == after) return strokes
    val unit = flat(WHOLE_PHOTO, 1f, 1f)
    val out = Matrix()
    val back = Matrix()
    if (!out.setPolyToPoly(unit, 0, flat(before, 1f, 1f), 0, 4) || !back.setPolyToPoly(flat(after, 1f, 1f), 0, unit, 0, 4)) return strokes
    out.postConcat(back)
    return strokes.map { line -> line.map { (x, y) -> floatArrayOf(x, y).also(out::mapPoints).let { it[0] to it[1] } } }
}

/** The photo with four corners to drag; the middle of a side moves that whole side. */
@Composable
internal fun CropCorners(photo: Bitmap, corners: List<Offset>, modifier: Modifier = Modifier, onChange: (List<Offset>) -> Unit) {
    var shape by remember(corners) { mutableStateOf(corners) }
    var held by remember { mutableStateOf<List<Int>>(emptyList()) }
    val image = remember(photo) { photo.asImageBitmap() }
    val changed by rememberUpdatedState(onChange)
    val current by rememberUpdatedState(corners)
    val label = tx("Drag the corners to the edges of the paper", "कोनों को कागज़ के किनारों तक खींचें")
    val accent = Color(0xFFFF6B70)

    fun place(area: Size, margin: Float): Rect {
        val scale = minOf((area.width - 2 * margin) / photo.width, (area.height - 2 * margin) / photo.height).coerceAtLeast(.001f)
        val size = Size(photo.width * scale, photo.height * scale)
        return Rect(Offset((area.width - size.width) / 2, (area.height - size.height) / 2), size)
    }

    Canvas(modifier.systemGestureExclusion().semantics { contentDescription = label }.pointerInput(photo) {
        val margin = 26.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown()
            val rect = place(Size(size.width.toFloat(), size.height.toFloat()), margin)
            fun screen(p: Offset) = Offset(rect.left + p.x * rect.width, rect.top + p.y * rect.height)
            val start = shape
            val grips = (0..3).map { listOf(it) to screen(start[it]) } +
                (0..3).map { listOf(it, (it + 1) % 4) to screen((start[it] + start[(it + 1) % 4]) / 2f) }
            // Corners win over sides when both are near.
            val grip = grips.minBy { (points, at) -> (at - down.position).getDistance() + if (points.size == 2) 12.dp.toPx() else 0f }
            if ((grip.second - down.position).getDistance() > 56.dp.toPx()) return@awaitEachGesture
            down.consume()
            held = grip.first
            var moved = Offset.Zero
            drag(down.id) { change ->
                moved += change.position - change.previousPosition
                change.consume()
                val by = Offset(moved.x / rect.width, moved.y / rect.height)
                val next = start.mapIndexed { i, p ->
                    if (i in grip.first) Offset((p.x + by.x).coerceIn(0f, 1f), (p.y + by.y).coerceIn(0f, 1f)) else p
                }
                if (isSheet(next)) shape = next
            }
            held = emptyList()
            if (shape != current) changed(shape)
        }
    }) {
        val rect = place(size, 26.dp.toPx())
        fun screen(p: Offset) = Offset(rect.left + p.x * rect.width, rect.top + p.y * rect.height)
        drawImage(
            image, dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
            dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt()),
        )
        val points = shape.map(::screen)
        fun sheet() = Path().apply { moveTo(points[0].x, points[0].y); points.drop(1).forEach { lineTo(it.x, it.y) }; close() }
        // What falls away is dimmed.
        drawPath(sheet().apply { addRect(rect); fillType = PathFillType.EvenOdd }, Color.Black.copy(alpha = .55f))
        drawPath(sheet(), accent, style = Stroke(2.dp.toPx()))
        for (i in 0..3) {
            val middle = (points[i] + points[(i + 1) % 4]) / 2f
            val way = (points[(i + 1) % 4] - points[i]).let { it / it.getDistance().coerceAtLeast(1f) } * 11.dp.toPx()
            drawLine(Color.White, middle - way, middle + way, 5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
        points.forEachIndexed { i, p ->
            drawCircle(Color.White, (if (held == listOf(i)) 13 else 10).dp.toPx(), p)
            drawCircle(accent, (if (held == listOf(i)) 10 else 7).dp.toPx(), p)
        }
        // The finger hides the corner, so it is shown enlarged on the other side.
        held.singleOrNull()?.let { i ->
            val radius = 52.dp.toPx()
            val centre = Offset(if (points[i].x < size.width / 2) size.width - radius - 12.dp.toPx() else radius + 12.dp.toPx(), radius + 12.dp.toPx())
            clipPath(Path().apply { addOval(Rect(centre, radius)) }) {
                drawRect(Color.Black)
                val zoom = 2.5f
                val origin = centre - (points[i] - rect.topLeft) * zoom
                drawImage(
                    image, dstOffset = IntOffset(origin.x.roundToInt(), origin.y.roundToInt()),
                    dstSize = IntSize((rect.width * zoom).roundToInt(), (rect.height * zoom).roundToInt()),
                )
                for (other in listOf(points[(i + 1) % 4], points[(i + 3) % 4])) drawLine(accent, centre, centre + (other - points[i]) * zoom, 2.dp.toPx())
            }
            drawCircle(Color.White, radius, centre, style = Stroke(2.dp.toPx()))
        }
    }
}

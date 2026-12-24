package com.a4sizepaper.typing.texttopdf.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a4sizepaper.typing.texttopdf.data.sheetColumn
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Sheets are green from top to bottom; red stays with PDF. */
internal object SheetLook {
    val green = Color(0xFF17703F)
    val brush = Brush.linearGradient(listOf(Color(0xFF1E8A50), Color(0xFF12603A)))

    @OptIn(ExperimentalMaterial3Api::class)
    val bar: TopAppBarColors @Composable get() = TopAppBarDefaults.topAppBarColors(
        containerColor = green, scrolledContainerColor = green, titleContentColor = Color.White,
        navigationIconContentColor = Color.White, actionIconContentColor = Color.White,
    )
}

/** Cell name, fx and the full text of the chosen cell, as above every spreadsheet. */
@Composable
internal fun SheetFormulaBar(row: Int, column: Int, value: String, onEdit: (() -> Unit)? = null) {
    val c = AppTheme.colors
    Surface(color = c.surface, contentColor = c.ink) {
        Column {
            Row(
                Modifier.fillMaxWidth().then(if (onEdit != null) Modifier.clickable(onClick = onEdit) else Modifier).heightIn(min = 46.dp).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(sheetColumn(column) + (row + 1), Modifier.width(52.dp), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Box(Modifier.width(1.dp).height(24.dp).background(c.line))
                Text("fx", Modifier.padding(horizontal = 12.dp), color = Tone.GREEN.ink, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold)
                Text(value, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                if (onEdit != null) IconButton(onEdit) { Icon(Icons.Rounded.Edit, tr("Edit cell", "सेल बदलें"), tint = Tone.GREEN.ink) }
            }
            HorizontalDivider(color = c.line)
        }
    }
}

/** Sheet names along the bottom, the open one underlined in green. */
@Composable
internal fun SheetTabs(names: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxWidth().background(c.cardFooter)) {
        HorizontalDivider(color = c.line)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            names.forEachIndexed { index, name ->
                val open = index == selected
                Surface(selected = open, onClick = { onSelect(index) }, color = if (open) c.surface else Color.Transparent) {
                    Column(Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max)) {
                        Text(
                            name, Modifier.padding(horizontal = 18.dp, vertical = 11.dp), maxLines = 1,
                            color = if (open) Tone.GREEN.ink else c.muted, fontWeight = if (open) FontWeight.Bold else FontWeight.Medium,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Box(Modifier.fillMaxWidth().height(3.dp).background(if (open) Tone.GREEN.ink else Color.Transparent))
                    }
                }
            }
        }
    }
}

/**
 * The sheet itself. It is drawn, not built from a view per cell, so only what is on screen costs anything and large
 * sheets move freely in every direction. Column letters and row numbers stay in place; two fingers zoom.
 */
@Composable
internal fun SheetGrid(
    cells: Map<Pair<Int, Int>, String>, rows: Int, columns: Int, row: Int, column: Int,
    modifier: Modifier = Modifier, onOpen: (() -> Unit)? = null, onSelect: (Int, Int) -> Unit,
) {
    val c = AppTheme.colors
    val density = LocalDensity.current
    val green = Tone.GREEN.ink
    val headFill = c.cardFooter
    val chosenHead = green.copy(alpha = .18f)
    val line = c.line
    var x by rememberSaveable { mutableFloatStateOf(0f) }
    var y by rememberSaveable { mutableFloatStateOf(0f) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    val unit = density.density
    // Widths follow the content, like a sheet whose columns were fitted, within sensible limits.
    val edges = remember(cells, columns) {
        val longest = IntArray(columns)
        for ((at, text) in cells) if (at.second < columns) longest[at.second] = maxOf(longest[at.second], text.length)
        FloatArray(columns + 1).also { for (i in 0 until columns) it[i + 1] = it[i] + (longest[i] * 7.6f + 20f).coerceIn(72f, 230f) }
    }
    val text = remember { TextPaint(Paint.ANTI_ALIAS_FLAG) }
    val head = remember { TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD } }
    val select by rememberUpdatedState(onSelect)
    val open by rememberUpdatedState(onOpen)
    val chosen by rememberUpdatedState(row to column)
    val motion = rememberCoroutineScope()
    val label = tr("Sheet", "शीट") + ", " + sheetColumn(column) + (row + 1) + " " + cells[row to column].orEmpty()

    Box(modifier.clipToBounds()) {
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = label }.pointerInput(edges, rows) {
            fun maxX() = (edges.last() * unit * zoom - (size.width - HEAD_WIDTH * unit * zoom)).coerceAtLeast(0f)
            fun maxY() = (rows * ROW * unit * zoom - (size.height - ROW * unit * zoom)).coerceAtLeast(0f)
            fun move(dx: Float, dy: Float) { x = (x - dx).coerceIn(0f, maxX()); y = (y - dy).coerceIn(0f, maxY()) }
            var fling: Job? = null
            awaitEachGesture {
                val down = awaitFirstDown()
                val wasMoving = fling?.isActive == true
                fling?.cancel()
                val speed = VelocityTracker()
                speed.addPosition(down.uptimeMillis, down.position)
                var travelled = Offset.Zero
                var dragging = wasMoving
                var pinched = false
                do {
                    val event = awaitPointerEvent()
                    val fingers = event.changes.count { it.pressed }
                    val pan = event.calculatePan()
                    travelled += pan
                    if (fingers > 1) {
                        pinched = true
                        val next = (zoom * event.calculateZoom()).coerceIn(.5f, 3f)
                        val ratio = next / zoom
                        val centre = event.calculateCentroid()
                        val edgeX = HEAD_WIDTH * unit * zoom
                        val edgeY = ROW * unit * zoom
                        // The cell between the fingers stays between them.
                        val keepX = x + centre.x - edgeX
                        val keepY = y + centre.y - edgeY
                        zoom = next
                        x = (keepX * ratio - (centre.x - edgeX * ratio) - pan.x).coerceIn(0f, maxX())
                        y = (keepY * ratio - (centre.y - edgeY * ratio) - pan.y).coerceIn(0f, maxY())
                    } else if (fingers == 1) {
                        if (!dragging && travelled.getDistance() > viewConfiguration.touchSlop) dragging = true
                        if (dragging) move(pan.x, pan.y)
                        event.changes.firstOrNull { it.pressed }?.let { speed.addPosition(it.uptimeMillis, it.position) }
                    }
                    if (dragging || pinched) event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
                if (pinched) return@awaitEachGesture
                if (dragging) {
                    val velocity = speed.calculateVelocity()
                    val decay = splineBasedDecay<Float>(density)
                    fling = motion.launch {
                        coroutineScope {
                            launch { AnimationState(x, -velocity.x).animateDecay(decay) { x = value.coerceIn(0f, maxX()); if (x != value) cancelAnimation() } }
                            launch { AnimationState(y, -velocity.y).animateDecay(decay) { y = value.coerceIn(0f, maxY()); if (y != value) cancelAnimation() } }
                        }
                    }
                } else {
                    val at = down.position
                    if (at.x > HEAD_WIDTH * unit * zoom && at.y > ROW * unit * zoom) {
                        val wide = (at.x - HEAD_WIDTH * unit * zoom + x) / (unit * zoom)
                        val r = ((at.y - ROW * unit * zoom + y) / (ROW * unit * zoom)).toInt()
                        val col = edges.indexOfLast { it <= wide }
                        if (r in 0 until rows && col in 0 until edges.lastIndex) {
                            if (chosen == r to col) open?.invoke() else select(r, col)
                        }
                    }
                }
            }
        }) {
            val scale = unit * zoom
            val rowHeight = ROW * scale
            val left = HEAD_WIDTH * scale
            val thin = 1.dp.toPx().coerceAtLeast(1f) * .75f
            drawRect(c.surface)
            val firstRow = (y / rowHeight).toInt().coerceIn(0, rows - 1)
            val lastRow = ((y + size.height - rowHeight) / rowHeight).toInt().coerceIn(firstRow, rows - 1)
            fun edge(i: Int) = left + edges[i] * scale - x
            fun top(i: Int) = rowHeight + i * rowHeight - y
            val firstCol = (0 until columns).firstOrNull { edge(it + 1) > left } ?: 0
            val lastCol = (firstCol until columns).lastOrNull { edge(it) < size.width } ?: firstCol
            text.textSize = 13f * scale * density.fontScale.coerceAtMost(1.3f)
            text.color = c.ink.toArgb()
            head.textSize = 12f * scale
            val lift = (text.descent() + text.ascent()) / 2
            val headLift = (head.descent() + head.ascent()) / 2
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                native.save()
                native.clipRect(left, rowHeight, size.width, size.height)
                for (r in firstRow..lastRow) for (col in firstCol..lastCol) {
                    val value = cells[r to col] ?: continue
                    val pad = 6f * scale
                    val start = edge(col) + pad
                    val room = edge(col + 1) - edge(col) - 2 * pad
                    val shown = TextUtils.ellipsize(value.take(200).replace('\n', ' '), text, room, TextUtils.TruncateAt.END).toString()
                    // Numbers line up on the right, as in any sheet.
                    val from = if (isNumber(value)) start + room - text.measureText(shown) else start
                    native.drawText(shown, from, top(r) + rowHeight / 2 - lift, text)
                }
                native.restore()
            }
            for (r in firstRow..lastRow) drawLine(line, Offset(0f, top(r + 1)), Offset(minOf(size.width, edge(columns)), top(r + 1)), thin)
            for (col in firstCol..lastCol) drawLine(line, Offset(edge(col + 1), 0f), Offset(edge(col + 1), minOf(size.height, top(rows))), thin)
            if (row in firstRow..lastRow && column in firstCol..lastCol) {
                val stroke = 2.dp.toPx()
                val a = maxOf(edge(column), left)
                val b = maxOf(top(row), rowHeight)
                val box = androidx.compose.ui.geometry.Size(edge(column + 1) - a, top(row + 1) - b)
                if (box.width > 0 && box.height > 0) {
                    drawRect(green.copy(alpha = .07f), Offset(a, b), box)
                    drawRect(green, Offset(a, b), box, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                    drawRect(green, Offset(a + box.width - stroke * 1.5f, b + box.height - stroke * 1.5f), androidx.compose.ui.geometry.Size(stroke * 3, stroke * 3))
                }
            }
            // Headers last, over anything that scrolled beneath them.
            fun heading(value: String, l: Float, t: Float, w: Float, active: Boolean) {
                drawRect(headFill, Offset(l, t), androidx.compose.ui.geometry.Size(w, rowHeight))
                if (active) drawRect(chosenHead, Offset(l, t), androidx.compose.ui.geometry.Size(w, rowHeight))
                drawRect(line, Offset(l, t), androidx.compose.ui.geometry.Size(w, rowHeight), style = androidx.compose.ui.graphics.drawscope.Stroke(thin))
                head.color = (if (active) green else c.muted).toArgb()
                drawIntoCanvas { it.nativeCanvas.drawText(value, l + w / 2, t + rowHeight / 2 - headLift, head) }
            }
            for (r in firstRow..lastRow) heading("${r + 1}", 0f, top(r), left, r == row)
            for (col in firstCol..lastCol) heading(sheetColumn(col), edge(col), 0f, edge(col + 1) - edge(col), col == column)
            drawRect(headFill, Offset.Zero, androidx.compose.ui.geometry.Size(left, rowHeight))
            drawLine(line, Offset(left, 0f), Offset(left, rowHeight), thin)
            drawLine(line, Offset(0f, rowHeight), Offset(left, rowHeight), thin)
        }
        val percent = (zoom * 100).roundToInt()
        if (percent != 100) Surface(
            onClick = { x /= zoom; y /= zoom; zoom = 1f }, shape = CircleShape, shadowElevation = 3.dp, color = c.ink, contentColor = c.bg,
            modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp),
        ) { Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.Center) { Text("$percent%", style = MaterialTheme.typography.labelLarge) } }
    }
}

private const val ROW = 30f
private const val HEAD_WIDTH = 44f
private val number = Regex("[-+(]?[₹$€£]?\\s?[0-9][0-9,]*(\\.[0-9]+)?\\s?[%)]?")

internal fun isNumber(value: String) = number.matches(value.trim())

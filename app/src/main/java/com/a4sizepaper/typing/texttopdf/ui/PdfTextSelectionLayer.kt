package com.a4sizepaper.typing.texttopdf.ui

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.Popup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.a4sizepaper.typing.texttopdf.pdf.PdfGlyph
import com.a4sizepaper.typing.texttopdf.pdf.PdfSelectableText
import kotlin.math.roundToInt

@Composable
internal fun PdfTextSelectionLayer(data: PdfSelectableText, aspectRatio: Float, modifier: Modifier = Modifier) {
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current
    val handleColor = MaterialTheme.colorScheme.primary
    var start by remember(data) { mutableIntStateOf(-1) }
    var end by remember(data) { mutableIntStateOf(-1) }
    var dragging by remember(data) { mutableStateOf(false) }

    BoxWithConstraints(modifier) {
        val pageSize = with(density) { Size(maxWidth.toPx(), maxHeight.toPx()) }
        val width = minOf(pageSize.width, pageSize.height * aspectRatio)
        if (width <= 0f) return@BoxWithConstraints
        val height = width / aspectRatio
        val left = (pageSize.width - width) / 2f
        val top = (pageSize.height - height) / 2f
        val hitPadding = with(density) { 12.dp.toPx() }
        fun bounds(glyph: PdfGlyph) = Rect(
            left + glyph.left * width, top + glyph.top * height,
            left + glyph.right * width, top + glyph.bottom * height,
        )
        fun nearest(point: Offset, closeOnly: Boolean = false): PdfGlyph? {
            val glyph = data.glyphs.minByOrNull {
                val rect = bounds(it)
                val dx = maxOf(rect.left - point.x, 0f, point.x - rect.right)
                val dy = maxOf(rect.top - point.y, 0f, point.y - rect.bottom)
                dx * dx + dy * dy
            } ?: return null
            return glyph.takeIf { !closeOnly || bounds(it).inflate(hitPadding).contains(point) }
        }
        val selectedGlyphs = remember(data, start, end) {
            if (start < 0 || end <= start) emptyList()
            else data.glyphs.filter { it.end > start && it.start < end }
        }
        Canvas(Modifier.fillMaxSize().pointerInput(data, pageSize, aspectRatio) {
            var wordStart = -1
            var wordEnd = -1
            var finger = Offset.Zero
            detectDragGesturesAfterLongPress(
                onDragStart = { point ->
                    wordStart = -1
                    finger = point
                    nearest(point, closeOnly = true)?.let { glyph ->
                        wordStart = glyph.start
                        wordEnd = glyph.end
                        while (wordStart > 0 && !data.text[wordStart - 1].isWhitespace()) wordStart--
                        while (wordEnd < data.text.length && !data.text[wordEnd].isWhitespace()) wordEnd++
                        start = wordStart
                        end = wordEnd
                        dragging = true
                    }
                },
                onDragEnd = { dragging = false },
                onDragCancel = { dragging = false },
            ) { change, delta ->
                if (wordStart >= 0) {
                    change.consume()
                    finger += delta
                    nearest(finger)?.let { glyph ->
                        start = minOf(wordStart, glyph.start)
                        end = maxOf(wordEnd, glyph.end)
                    }
                }
            }
        }) {
            selectedGlyphs.forEach {
                val rect = bounds(it)
                drawRect(handleColor.copy(alpha = 0.32f), rect.topLeft, rect.size)
            }
        }

        if (selectedGlyphs.isNotEmpty()) {
            val first = selectedGlyphs.first()
            val last = selectedGlyphs.last()
            for (leading in listOf(true, false)) {
                val glyph = if (leading) first else last
                val rect = bounds(glyph)
                val edge = Offset(if (leading) rect.left else rect.right, rect.bottom)
                val targetSize = 44.dp
                val targetPx = with(density) { targetSize.toPx() }
                val label = if (leading) tr("Selection start", "चयन की शुरुआत") else tr("Selection end", "चयन का अंत")
                val currentGlyph by rememberUpdatedState(glyph)
                Canvas(Modifier
                    .absoluteOffset {
                        IntOffset(
                            (edge.x - if (leading) targetPx else 0f).roundToInt(),
                            (edge.y - targetPx * 0.25f).roundToInt(),
                        )
                    }
                    .size(targetSize)
                    .semantics { contentDescription = label }
                    .pointerInput(data, leading, pageSize, aspectRatio) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            var destination = bounds(currentGlyph).center
                            dragging = true
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed || event.changes.count { it.pressed } > 1) break
                                    destination += change.position - change.previousPosition
                                    change.consume()
                                    nearest(destination)?.let { next ->
                                        if (leading && next.end <= end) start = next.start
                                        if (!leading && next.start >= start) end = next.end
                                    }
                                } while (true)
                            } finally {
                                dragging = false
                            }
                        }
                    }
                ) {
                    val radius = 6.dp.toPx()
                    val x = if (leading) size.width else 0f
                    val y = size.height * 0.25f
                    drawLine(handleColor, Offset(x, y - 3.dp.toPx()), Offset(x, y + radius), 2.dp.toPx())
                    drawCircle(handleColor, radius, Offset(x + if (leading) -radius else radius, y + radius))
                }
            }
            var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
            Spacer(Modifier.fillMaxSize().onGloballyPositioned { place = it })
            val area = selectedGlyphs.map(::bounds).let { all ->
                Rect(all.minOf { it.left }, all.minOf { it.top }, all.maxOf { it.right }, all.maxOf { it.bottom })
            }
            val margin = with(density) { 8.dp.roundToPx() }
            val handles = with(density) { 40.dp.roundToPx() }
            // Its own window, held inside the screen however far the page is zoomed or scrolled.
            if (!dragging) Popup(remember(area, margin, handles) { BesideSelection(area, margin, handles) { place } }) { Surface(
                shadowElevation = 4.dp,
                shape = MaterialTheme.shapes.large,
            ) {
                Row {
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(data.text.substring(start, end)))
                        start = -1
                        end = -1
                    }) { Text(tr("Copy", "कॉपी")) }
                    TextButton(onClick = { start = 0; end = data.text.length }) {
                        Text(tr("Select page", "पेज चुनें"))
                    }
                    TextButton(onClick = { start = -1; end = -1 }) { Text(tr("Close", "बंद करें")) }
                }
            } }
        }
    }
}

/** Above the selected words, below them when there is no room, and always inside the window. */
internal class BesideSelection(
    private val area: Rect, private val margin: Int, private val handles: Int, private val page: () -> LayoutCoordinates?,
) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val shown = page()?.takeIf { it.isAttached }?.let { Rect(it.localToWindow(area.topLeft), it.localToWindow(area.bottomRight)) }
            ?: area.translate(anchorBounds.left.toFloat(), anchorBounds.top.toFloat())
        fun inside(value: Int, content: Int, window: Int) = value.coerceIn(margin, maxOf(margin, window - content - margin))
        // Centre on the part of the selection that can be seen.
        val left = shown.left.coerceIn(0f, windowSize.width.toFloat())
        val right = shown.right.coerceIn(0f, windowSize.width.toFloat())
        val above = shown.top.roundToInt() - popupContentSize.height - margin
        val y = if (above >= margin * 8) above else shown.bottom.roundToInt() + handles
        return IntOffset(
            inside(((left + right) / 2).roundToInt() - popupContentSize.width / 2, popupContentSize.width, windowSize.width),
            inside(y, popupContentSize.height, windowSize.height - margin * 10),
        )
    }
}

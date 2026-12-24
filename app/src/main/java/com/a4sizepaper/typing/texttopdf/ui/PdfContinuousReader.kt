package com.a4sizepaper.typing.texttopdf.ui

import com.a4sizepaper.typing.texttopdf.pdf.PdfTextSession
import com.a4sizepaper.typing.texttopdf.pdf.PdfSelectableText
import android.graphics.Bitmap
import com.a4sizepaper.typing.texttopdf.pdf.PdfRenderSession
import com.a4sizepaper.typing.texttopdf.pdf.RenderedPdfPage
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.a4sizepaper.typing.texttopdf.pdf.PdfMatchWriter
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt

@Composable
internal fun PdfContinuousPages(
    file: File,
    pageCount: Int,
    state: LazyListState,
    marks: List<PdfMark>,
    modifier: Modifier,
    textSession: PdfTextSession,
    searchHits: List<PdfSearchHit>,
    activeHit: PdfSearchHit?,
    controlsVisible: Boolean,
    onPageTap: () -> Unit,
    onPageScroll: () -> Unit,
) {
    val tapPage by rememberUpdatedState(onPageTap)
    val scrollPage by rememberUpdatedState(onPageScroll)
    var session by remember(file) { mutableStateOf<PdfRenderSession?>(null) }
    var openError by remember(file) { mutableStateOf(false) }
    var reopen by remember(file) { mutableIntStateOf(0) }
    LaunchedEffect(file, reopen) {
        var opened: PdfRenderSession? = null
        try {
            // Install the handle even if the opening coroutine is cancelled during native work.
            withContext(Dispatchers.IO + NonCancellable) { opened = PdfRenderSession(file) }
            ensureActive()
            session = opened
            awaitCancellation()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            openError = true
        } finally {
            session = null
            withContext(NonCancellable) { opened?.close() }
        }
    }
    val density = LocalDensity.current
    val hitsByPage = remember(searchHits) { searchHits.groupBy { it.page } }
    var zoom by rememberSaveable(file.path) { mutableFloatStateOf(1f) }
    var horizontalPan by rememberSaveable(file.path) { mutableFloatStateOf(0f) }
    val motion = rememberCoroutineScope()
    val knownAspects = remember(file) { mutableStateMapOf<Int, Float>() }
    BoxWithConstraints(modifier) {
        val pageWidth = (maxWidth - 12.dp).coerceAtLeast(1.dp)
        val pageWidthPx = with(density) { pageWidth.toPx() }
        val viewportCenter = with(density) { Offset(maxWidth.toPx() / 2f, maxHeight.toPx() / 2f) }
        val gutterPx = with(density) { 6.dp.toPx() }
        fun clampPan(pan: Float, scale: Float): Float =
            pan.coerceIn(-pageWidthPx * (scale - 1f).coerceAtLeast(0f), 0f)

        fun zoomAt(target: Float, point: Offset, movement: Offset = Offset.Zero) {
            val next = target.coerceIn(PDF_MIN_ZOOM, PDF_MAX_ZOOM)
            val ratio = next / zoom
            val x = point.x - gutterPx
            horizontalPan = clampPan(x + movement.x - (x - horizontalPan) * ratio, next)
            val layout = state.layoutInfo
            val y = point.y + layout.viewportStartOffset
            val anchor = layout.visibleItemsInfo.lastOrNull { it.offset <= y }
                ?: layout.visibleItemsInfo.firstOrNull()
            zoom = next
            if (anchor != null && (ratio != 1f || movement.y != 0f)) {
                val offset = (y - anchor.offset) * ratio - y - movement.y
                state.requestScrollToItem(anchor.index, offset.roundToInt())
            }
        }

        val baseRenderWidth = pageWidthPx.roundToInt().coerceIn(320, 1600)
        var renderWidth by remember(baseRenderWidth) { mutableIntStateOf(baseRenderWidth) }
        LaunchedEffect(baseRenderWidth) {
            snapshotFlow { zoom }.collectLatest { scale ->
                delay(180)
                val bucket = kotlin.math.ceil(scale).toInt()
                renderWidth = (baseRenderWidth * bucket).coerceAtMost(2400)
            }
        }
        val zoomIn = tr("Zoom in", "ज़ूम बढ़ाएँ")
        val zoomOut = tr("Zoom out", "ज़ूम घटाएँ")
        val resetZoom = tr("Fit width", "चौड़ाई में फ़िट करें")
        val toggleControls = if (controlsVisible) tr("Hide reading controls", "रीडर के बटन छिपाएँ")
            else tr("Show reading controls", "रीडर के बटन दिखाएँ")
        val pillText by remember(state, pageCount) {
            derivedStateOf {
                val visible = state.layoutInfo.visibleItemsInfo
                val first = (visible.firstOrNull()?.index ?: 0) + 1
                val last = (visible.lastOrNull()?.index ?: 0) + 1
                if (first == last) "$first/$pageCount" else "$first–$last/$pageCount"
            }
        }
        LaunchedEffect(state.isScrollInProgress) {
            if (state.isScrollInProgress) scrollPage()
        }
        if (openError) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("Could not open this PDF", "यह PDF नहीं खुल सकी"))
                TextButton(onClick = { openError = false; reopen++ }) { Text(tr("Retry", "फिर कोशिश करें")) }
            }
            return@BoxWithConstraints
        }
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize().clipToBounds()
                .semantics {
                    stateDescription = "${(zoom * 100).roundToInt()}%"
                    customActions = listOf(
                        CustomAccessibilityAction(toggleControls) { tapPage(); true },
                        CustomAccessibilityAction(zoomIn) { zoomAt(zoom + 0.5f, viewportCenter); true },
                        CustomAccessibilityAction(zoomOut) { zoomAt(zoom - 0.5f, viewportCenter); true },
                        CustomAccessibilityAction(resetZoom) { zoomAt(1f, viewportCenter); true },
                    )
                }
                .pointerInput(file, pageWidthPx) {
                    detectTapGestures(onTap = { tapPage() }, onDoubleTap = { point ->
                        motion.launch {
                            androidx.compose.animation.core.animate(
                                zoom, if (abs(zoom - 1f) > 0.01f) 1f else 2.5f,
                                animationSpec = androidx.compose.animation.core.tween(260),
                            ) { value, _ -> zoomAt(value, point) }
                        }
                    })
                }
                .pointerInput(file, pageWidthPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var horizontalDrag = false
                        var pinching = false
                        var verticalDrag = false
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                pinching = true
                                val centroid = event.calculateCentroid(useCurrent = false)
                                if (centroid != Offset.Unspecified) {
                                    zoomAt(zoom * event.calculateZoom(), centroid, event.calculatePan())
                                }
                                event.changes.forEach { it.consume() }
                            } else if (pinching) {
                                event.changes.forEach { it.consume() }
                            } else if (zoom > 1f && !verticalDrag) {
                                val finalEvent = awaitPointerEvent(PointerEventPass.Final)
                                val change = finalEvent.changes.firstOrNull { it.pressed } ?: break
                                if (change.isConsumed) {
                                    verticalDrag = true
                                    continue
                                }
                                val distance = change.position - down.position
                                if (!horizontalDrag) {
                                    if (change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) {
                                        // Keep the long-press text selection gesture in control.
                                        verticalDrag = true
                                    } else if (maxOf(abs(distance.x), abs(distance.y)) > viewConfiguration.touchSlop) {
                                        horizontalDrag = abs(distance.x) > abs(distance.y)
                                        verticalDrag = !horizontalDrag
                                    }
                                }
                                if (horizontalDrag) {
                                    scrollPage()
                                    horizontalPan = clampPan(horizontalPan + change.position.x - change.previousPosition.x, zoom)
                                    change.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
            contentPadding = PaddingValues(start = 6.dp, end = 6.dp, bottom = 88.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(pageCount) { index ->
                var rendered by remember(file, index) { mutableStateOf<RenderedPdfPage?>(null) }
                var failed by remember(file, index) { mutableStateOf(false) }
                var retry by remember(file, index) { mutableIntStateOf(0) }
                LaunchedEffect(session, index, renderWidth, retry) {
                    val reader = session ?: return@LaunchedEffect
                    failed = false
                    try {
                        rendered = reader.render(index, renderWidth).also { knownAspects[index] = it.aspectRatio }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        failed = true
                    }
                }
                var selectable by remember(file, index) { mutableStateOf<PdfSelectableText?>(null) }
                LaunchedEffect(textSession, index) {
                    try { selectable = textSession.page(index) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { /* A protected/unsupported page remains readable. */ }
                }
                val image = rendered?.bitmap
                val pageHeight = (pageWidth.value / (rendered?.aspectRatio ?: knownAspects[index] ?: knownAspects.values.firstOrNull() ?: 0.707f))
                    .coerceIn(1f, minOf(20_000f, 20_000f / zoom)).dp
                Box(Modifier.fillMaxWidth().height(pageHeight * zoom).clipToBounds()) {
                    Box(
                        Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true)
                            .height(pageHeight).graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = zoom
                            scaleY = zoom
                            translationX = if (zoom < 1f) pageWidthPx * (1f - zoom) / 2f
                                else clampPan(horizontalPan, zoom)
                        }.background(AppTheme.colors.paper),
                        contentAlignment = Alignment.Center,
                    ) {
                    if (image != null) {
                        Image(image.asImageBitmap(), tr("Page ${index + 1}", "पेज ${index + 1}"), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        val pageHits = hitsByPage[index].orEmpty()
                        val textData = selectable
                        if (textData != null && pageHits.isNotEmpty()) {
                            PdfSearchHighlights(textData, pageHits, activeHit, image.width.toFloat() / image.height)
                        }
                        selectable?.takeIf { it.glyphs.isNotEmpty() }?.let {
                            PdfTextSelectionLayer(it, rendered!!.aspectRatio, Modifier.fillMaxSize())
                        }
                        val pageMarks = marks.filter { it.page == index }
                        if (pageMarks.isNotEmpty()) Canvas(Modifier.fillMaxSize()) {
                            val fit = minOf(size.width / image.width, size.height / image.height)
                            val drawWidth = image.width * fit
                            val drawHeight = image.height * fit
                            val left = (size.width - drawWidth) / 2f
                            val top = (size.height - drawHeight) / 2f
                            for (mark in pageMarks) {
                                val path = Path()
                                mark.points.forEachIndexed { i, point ->
                                    if (i == 0) path.moveTo(left + point.x * drawWidth, top + point.y * drawHeight)
                                    else path.lineTo(left + point.x * drawWidth, top + point.y * drawHeight)
                                }
                                drawPath(path, if (mark.highlight) Color(0x60FFC107) else Color(0xFFEF4444),
                                    style = Stroke(drawWidth * if (mark.highlight) 0.017f else 0.004f, cap = StrokeCap.Round))
                            }
                        }
                    } else if (failed) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("Could not display this page", "यह पेज नहीं खुल सका"), color = LightColors.ink)
                        TextButton(onClick = { retry++ }) { Text(tr("Retry", "फिर कोशिश करें"), color = LightColors.accentText) }
                    }
                    else {
                        var slow by remember(index) { mutableStateOf(false) }
                        LaunchedEffect(index) { delay(600); slow = true }
                        if (slow) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                    }
                }
            }
        }
        if (pageCount > 1 && (state.canScrollForward || state.canScrollBackward)) {
            val progress by remember(state, pageCount) {
                derivedStateOf {
                    val layout = state.layoutInfo
                    val visible = layout.visibleItemsInfo
                    val first = visible.firstOrNull() ?: return@derivedStateOf 0f
                    val last = visible.last()
                    val start = first.index + ((layout.viewportStartOffset - first.offset).toFloat() / first.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val end = last.index + ((layout.viewportEndOffset - last.offset).toFloat() / last.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val scrollable = (pageCount - (end - start)).coerceAtLeast(0.001f)
                    when {
                        !state.canScrollBackward -> 0f
                        !state.canScrollForward -> 1f
                        else -> (start / scrollable).coerceIn(0f, 1f)
                    }
                }
            }
            var dragFraction by remember(file) { mutableStateOf<Float?>(null) }
            // Leave room for the reader's floating edit buttons at the lower edge.
            val travel = with(density) {
                (maxHeight - 64.dp - minOf(132.dp, maxHeight * 0.25f)).toPx().coerceAtLeast(1f)
            }
            fun seek(fraction: Float) {
                val layout = state.layoutInfo
                val visibleInfo = layout.visibleItemsInfo
                val first = visibleInfo.firstOrNull() ?: return
                val last = visibleInfo.last()
                val start = first.index + ((layout.viewportStartOffset - first.offset).toFloat() / first.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                val end = last.index + ((layout.viewportEndOffset - last.offset).toFloat() / last.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                val location = fraction * (pageCount - (end - start)).coerceAtLeast(0.001f)
                val index = if (fraction >= 1f) pageCount - 1 else location.toInt().coerceIn(0, pageCount - 1)
                val item = visibleInfo.firstOrNull { it.index == index } ?: first
                val offset = when {
                    fraction >= 1f -> with(density) { 20_000.dp.roundToPx() }
                    else -> ((location - index) * item.size).roundToInt()
                }
                state.requestScrollToItem(index, offset)
            }
            val drag = rememberDraggableState { dy ->
                val target = ((dragFraction ?: progress) + dy / travel).coerceIn(0f, 1f)
                dragFraction = target
                seek(target)
            }
            val scrollLabel = tr("Scroll through PDF pages", "PDF के पन्नों में स्क्रॉल करें")
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 8.dp, top = 8.dp)
                    .offset { IntOffset(0, ((dragFraction ?: progress) * travel).roundToInt()) }
                    .heightIn(min = 48.dp)
                    .semantics {
                        contentDescription = scrollLabel
                        stateDescription = pillText
                        progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                        setProgress { seek(it.coerceIn(0f, 1f)); true }
                    }
                    .draggable(drag, Orientation.Vertical,
                        onDragStarted = { dragFraction = progress; scrollPage() },
                        onDragStopped = { dragFraction = null }),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Text(
                        text = pillText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 1.dp,
                ) {
                    Icon(
                        Icons.Rounded.UnfoldMore,
                        contentDescription = null,
                        modifier = Modifier.size(width = 30.dp, height = 46.dp).padding(6.dp),
                    )
                }
            }
        }
    }
}


package com.a4sizepaper.typing.texttopdf.scannerpdf.screens

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.gestures.scrollBy
import com.a4sizepaper.typing.texttopdf.pdf.PdfPhraseSearch
import com.a4sizepaper.typing.texttopdf.billing.ProFeature
import com.a4sizepaper.typing.texttopdf.scannerpdf.data.deliverPageImages
import com.a4sizepaper.typing.texttopdf.scannerpdf.problem
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import com.a4sizepaper.typing.texttopdf.pdf.PageBitmapCache
import com.a4sizepaper.typing.texttopdf.pdf.pageRenderWidth
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.runtime.snapshotFlow
import com.a4sizepaper.typing.texttopdf.scannerpdf.label
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.BackHandler
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.geometry.Offset
import com.a4sizepaper.typing.texttopdf.pdf.PdfSelectableText
import com.a4sizepaper.typing.texttopdf.pdf.PdfTextSession
import com.a4sizepaper.typing.texttopdf.ui.PdfTextSelectionLayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.tts.TextToSpeech
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.CompressPdfDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.MergeWithPdfDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PdfLockedPlaceholder
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PdfPasswordPromptDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumInputField
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumModalDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.SplitPdfDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.rememberPdfUnlockController
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocumentItem
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.NormalizedStroke
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.PdfRed
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.Brand
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.BrandFill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

private enum class ReaderTheme(private val labelEn: String, val bgColor: Color, val textColor: Color, val paper: Color) {
    LIGHT("Light", Color(0xFFECEFF4), Color(0xFF1A1C1E), Color(0xFFFFFFFF)),
    SEPIA("Sepia", Color(0xFFE9DFC8), Color(0xFF3E3222), Color(0xFFFCEBC7)),
    NIGHT("Night", Color(0xFF1B1E24), Color(0xFFE5E7EB), Color(0xFF000000)),
    CONTRAST("Dark Ink", Color(0xFF0B0D10), Color(0xFFFFFFFF), Color(0xFF000000));

    val label: String get() = label(labelEn)
}

private enum class ViewerAnnotateMode { NONE, PEN, HIGHLIGHT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuitePdfViewerScreen(
    filePath: String,
    displayTitle: String? = null,
    allPdfs: List<DocumentItem> = emptyList(),
    isBookmarked: Boolean,
    startInEditMode: Boolean = false,
    onProAction: (ProFeature, () -> Unit) -> Unit,
    adBanner: @Composable () -> Unit = {},
    onToggleBookmark: () -> Unit,
    onBack: () -> Unit,
    onOpenTextEditor: (String) -> Unit,
    onOpenPageManager: (String) -> Unit,
    onSavedNewFile: (String) -> Unit,
    onOperationComplete: (title: String, path: String, origBytes: Long) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    val file = remember(filePath) { File(filePath) }
    val unlock = rememberPdfUnlockController(filePath)
    val activeFile = remember(unlock.activePath) { File(unlock.activePath) }

    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var extractedPages by remember { mutableStateOf<List<String>>(emptyList()) }

    var barsVisible by remember { mutableStateOf(true) }
    var isReflowMode by remember { mutableStateOf(false) }
    var isHorizontal by remember { mutableStateOf(false) }
    var readerTheme by remember { mutableStateOf(ReaderTheme.LIGHT) }
    var reflowTextSize by remember { mutableFloatStateOf(16f) }
    var pageRotationDeg by remember { mutableIntStateOf(0) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var isLandscapeLocked by remember { mutableStateOf(false) }

    DisposableEffect(isLandscapeLocked) {
        if (isLandscapeLocked) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val selection = remember(activeFile) { PdfTextSession(context.applicationContext, activeFile) }
    LaunchedEffect(selection) {
        try {
            awaitCancellation()
        } finally {
            withContext(NonCancellable) { selection.close() }
        }
    }
    var searchMatches by remember(activeFile) { mutableStateOf<List<Pair<Int, IntRange>>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    val matchesByPage = remember(searchMatches) { searchMatches.groupBy({ it.first }, { it.second }) }
    var currentMatchIdx by remember { mutableIntStateOf(0) }

    var annotateMode by remember(filePath, startInEditMode) {
        mutableStateOf(if (startInEditMode) ViewerAnnotateMode.PEN else ViewerAnnotateMode.NONE)
    }
    var penColor by remember { mutableStateOf(PdfRed) }
    val strokesByPage = remember { mutableStateMapOf<Int, List<NormalizedStroke>>() }
    var isSaving by remember { mutableStateOf(false) }

    var secondaryPdfPath by remember { mutableStateOf<String?>(null) }
    var showSplitPicker by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showMoreToolsSheet by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf(false) }
    var showSplitDialog by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var showWatermarkDialog by remember { mutableStateOf(false) }
    var showCropDialog by remember { mutableStateOf(false) }

    var ttsReady by remember { mutableStateOf(false) }
    var ttsActive by remember { mutableStateOf(false) }
    var ttsPlaying by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    val listState = rememberLazyListState()
    // The bars lie over the pages, so the list leaves exactly their height free. It stays free when they
    // hide: showing or hiding the bars never moves the page. Until measured, a close guess is used.
    val density = LocalDensity.current
    var topBarPx by remember { mutableIntStateOf(0) }
    var bottomBarPx by remember { mutableIntStateOf(0) }
    val topBarSpace = if (topBarPx > 0) with(density) { topBarPx.toDp() }
        else WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp
    val bottomBarSpace = if (bottomBarPx > 0) with(density) { bottomBarPx.toDp() }
        else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 136.dp
    val pageCache = remember(renderer) { renderer?.let { PageBitmapCache(it) } }
    val sideScroll = rememberScrollState()
    // The scroll range only grows after layout, so the wanted position is kept until it can be reached.
    var wantedSide by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(sideScroll) {
        snapshotFlow { sideScroll.maxValue }.collect {
            wantedSide?.let { wanted -> sideScroll.dispatchRawDelta(wanted - sideScroll.value) }
        }
    }
    LaunchedEffect(sideScroll.isScrollInProgress) { if (sideScroll.isScrollInProgress) wantedSide = null }

    /** Zooms around a point of the given page, so what is under the finger stays there. */
    fun zoomAround(page: Int, point: Offset, target: Float) {
        val next = target.coerceIn(1f, 3.2f)
        val ratio = next / zoomScale
        if (ratio == 1f) return
        val base = wantedSide ?: sideScroll.value.toFloat()
        val screenX = point.x - base
        val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == page }
        zoomScale = next
        val side = (point.x * ratio - screenX).coerceAtLeast(0f)
        wantedSide = side
        sideScroll.dispatchRawDelta(side - sideScroll.value)
        if (item != null) {
            listState.requestScrollToItem(page, (point.y * (ratio - 1f) - item.offset).roundToInt())
        }
    }

    fun toggleZoom(page: Int, point: Offset) {
        val from = zoomScale
        val to = if (from > 1.2f) 1f else 2.2f
        scope.launch {
            var at = point
            animate(from, to, animationSpec = tween(260, easing = FastOutSlowInEasing)) { value, _ ->
                val step = value / zoomScale
                zoomAround(page, at, value)
                at = Offset(at.x * step, at.y * step)
            }
        }
    }
    var isWorking by remember { mutableStateOf(false) }
    fun runTool(label: String, work: suspend () -> Unit) {
        if (isWorking) return
        isWorking = true
        scope.launch {
            try {
                work()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Toast.makeText(context, "$label: ${problem(error)}", Toast.LENGTH_LONG).show()
            } finally {
                isWorking = false
            }
        }
    }
    var confirmDiscardMarks by remember { mutableStateOf(false) }
    val hasMarks = strokesByPage.values.any { it.isNotEmpty() }
    val leaveViewer = { if (hasMarks) confirmDiscardMarks = true else onBack() }
    BackHandler(enabled = hasMarks || searchActive || annotateMode != ViewerAnnotateMode.NONE) {
        when {
            hasMarks -> confirmDiscardMarks = true
            searchActive -> { searchActive = false; searchQuery = "" }
            else -> annotateMode = ViewerAnnotateMode.NONE
        }
    }
    var viewerHeightPx by remember { mutableIntStateOf(0) }
    var shownPageWidth by remember { mutableIntStateOf(0) }

    val currentPageIndex by remember(pageCount) {
        derivedStateOf {
            if (pageCount <= 0) 0
            else listState.firstVisibleItemIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(pageCache, currentPageIndex, shownPageWidth) {
        val cache = pageCache ?: return@LaunchedEffect
        if (shownPageWidth <= 0) return@LaunchedEffect
        delay(220)
        for (near in listOf(currentPageIndex + 1, currentPageIndex + 2, currentPageIndex - 1)) {
            if (near in 0 until pageCount) cache.page(near, pageRenderWidth(shownPageWidth))
        }
    }

    LaunchedEffect(unlock.activePath) {
        closeRendererLater(renderer, pfd)
        renderer = null
        pfd = null
        pageCount = 0
        try {
            val (fd, r, count) = withContext(Dispatchers.IO) {
                val desc = ParcelFileDescriptor.open(activeFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val rend = try { PdfRenderer(desc) } catch (error: Throwable) { desc.close(); throw error }
                Triple(desc, rend, rend.pageCount)
            }
            pfd = fd
            renderer = r
            pageCount = count
            unlock.isLocked = false
            unlock.errorMsg = null
            extractedPages = withContext(Dispatchers.IO) {
                runCatching { PdfToolkitEngine.extractAllText(activeFile) }.getOrDefault(emptyList())
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            unlock.handleOpenFailure(t)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            closeRendererLater(renderer, pfd)
            runCatching { ttsEngine?.stop(); ttsEngine?.shutdown() }
        }
    }

    var pdfHasText by remember(activeFile) { mutableStateOf(true) }
    suspend fun showMatch(match: Pair<Int, IntRange>) {
        val (page, range) = match
        listState.scrollToItem(page)
        if (isHorizontal || isReflowMode || pageRotationDeg % 360 != 0) return
        // The page may be taller or, zoomed in, wider than the screen: bring the words themselves into view.
        val glyph = runCatching { selection.page(page) }.getOrNull()?.glyphs?.firstOrNull { it.end > range.first } ?: return
        val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == page } ?: return
        listState.scrollBy((glyph.top * item.size - viewerHeightPx * .25f).coerceAtLeast(0f))
        if (zoomScale > 1f) sideScroll.scrollTo((glyph.left * (sideScroll.maxValue + sideScroll.viewportSize) - sideScroll.viewportSize * .3f).toInt())
    }
    LaunchedEffect(searchActive, searchQuery, selection, pageCount) {
        searchMatches = emptyList()
        currentMatchIdx = 0
        isSearching = searchActive && searchQuery.isNotBlank() && pageCount > 0
        if (!isSearching) return@LaunchedEffect
        kotlinx.coroutines.delay(200)
        val search = PdfPhraseSearch(searchQuery)
        val exact = mutableListOf<Pair<Int, IntRange>>()
        val loose = mutableListOf<Pair<Int, IntRange>>()
        var hasText = false
        for (page in 0 until pageCount) {
            val pageText = try {
                selection.page(page).text
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                continue
            }
            if (pageText.isNotBlank()) hasText = true
            val first = exact.isEmpty()
            withContext(Dispatchers.Default) {
                search.exact(pageText).mapTo(exact) { page to it }
                if (exact.isEmpty()) search.loose(pageText).mapTo(loose) { page to it }
            }
            if (first && exact.isNotEmpty()) {
                searchMatches = exact.toList()
                showMatch(exact.first())
            }
        }
        pdfHasText = hasText
        searchMatches = exact.ifEmpty { loose }
        isSearching = false
        if (exact.isEmpty()) loose.firstOrNull()?.let { showMatch(it) }
    }

    /** Android rejects long utterances outright, so a page is queued as sentence-sized pieces. */
    fun speakPage(engine: TextToSpeech, pageIdx: Int) {
        val pageText = extractedPages.getOrNull(pageIdx).orEmpty()
            .ifBlank { tx("No selectable text on page ${pageIdx + 1}.", "पेज ${pageIdx + 1} पर पढ़ने योग्य टेक्स्ट नहीं है।") }
        val language = if (pageText.any { it in '\u0900'..'\u097F' }) "hi" else "en"
        val localVoices = runCatching { engine.voices }.getOrNull().orEmpty().filter { !it.isNetworkConnectionRequired }
        val voice = localVoices.firstOrNull { it.locale.language == language }
        if (voice == null || engine.setVoice(voice) != TextToSpeech.SUCCESS) {
            ttsPlaying = false
            Toast.makeText(
                context,
                tx(
                    "Download an offline voice in Android settings to use Read Aloud.",
                    "ज़ोर से पढ़ने के लिए Android सेटिंग्स में इस भाषा की ऑफ़लाइन आवाज़ डाउनलोड करें।",
                ),
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        val pieces = speechPieces(pageText)
        ttsPlaying = true
        pieces.forEachIndexed { index, piece ->
            val id = if (index == pieces.lastIndex) "last_$pageIdx" else "part_${pageIdx}_$index"
            engine.speak(piece, if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
        }
    }

    fun onPageSpoken(pageIdx: Int) {
        val engine = ttsEngine ?: return
        if (!ttsActive || !ttsPlaying) return
        val next = pageIdx + 1
        if (next < pageCount) {
            scope.launch { listState.scrollToItem(next) }
            speakPage(engine, next)
        } else ttsPlaying = false
    }

    fun ensureTtsAndSpeak(pageIdx: Int) {
        val engine = ttsEngine
        if (engine != null) {
            if (ttsReady) speakPage(engine, pageIdx)
            return
        }
        ttsEngine = TextToSpeech(context) { status ->
            scope.launch {
                val created = ttsEngine ?: return@launch
                if (status != TextToSpeech.SUCCESS) {
                    ttsPlaying = false
                    created.shutdown()
                    ttsEngine = null
                    Toast.makeText(context, tx("Text-to-Speech unavailable", "ज़ोर से पढ़ने की सुविधा उपलब्ध नहीं है"), Toast.LENGTH_SHORT).show()
                    return@launch
                }
                created.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) = Unit
                    override fun onDone(id: String?) {
                        val page = id?.takeIf { it.startsWith("last_") }?.substringAfter('_')?.toIntOrNull() ?: return
                        scope.launch { onPageSpoken(page) }
                    }
                    @Deprecated("Required by the platform API")
                    override fun onError(id: String?) {
                        scope.launch { ttsPlaying = false }
                    }
                })
                ttsReady = true
                if (ttsActive) speakPage(created, pageIdx)
            }
        }
    }

    val colorMatrixFilter = remember(readerTheme) {
        when (readerTheme) {
            ReaderTheme.NIGHT, ReaderTheme.CONTRAST -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            ReaderTheme.SEPIA -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.95f, 0f, 0f, 0f, 10f,
                        0f, 0.90f, 0f, 0f, 6f,
                        0f, 0f, 0.78f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            ReaderTheme.LIGHT -> null
        }
    }

    PdfPasswordPromptDialog(
        file = file,
        controller = unlock,
        onUnlockedPermanentCopy = { unlockedCopy -> onSavedNewFile(unlockedCopy.absolutePath) }
    )

    Surface(modifier = Modifier.fillMaxSize(), color = readerTheme.bgColor) {
        when {
            unlock.isLocked -> {
                PdfLockedPlaceholder(
                    fileName = file.name,
                    onEnterPassword = { unlock.showPrompt = true },
                    onBack = onBack
                )
            }
            unlock.errorMsg != null -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = PdfRed, modifier = Modifier.size(48.dp))
                        Text(tx("Unable to open PDF", "PDF नहीं खुल सकी"), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = readerTheme.textColor)
                        Text(unlock.errorMsg.orEmpty(), fontSize = 13.sp, color = readerTheme.textColor.copy(alpha = 0.7f))
                        Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = BrandFill)) {
                            Text(tx("Go Back", "वापस जाएँ"), color = Color.White)
                        }
                    }
                }
            }
            else -> {
                val secondaryPath = secondaryPdfPath
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { viewerHeightPx = it.height }
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when {
                                isReflowMode -> {
                                    LazyColumn(
                                        state = listState,
                                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topBarSpace + 12.dp, bottom = bottomBarSpace + 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .pointerInput(Unit) {
                                                detectTapGestures(onTap = { barsVisible = !barsVisible })
                                            }
                                    ) {
                                        val pagesText = extractedPages.ifEmpty { listOf(tx("Extracting text for Reflow view...", "टेक्स्ट निकाला जा रहा है…")) }
                                        items(pagesText.size) { idx ->
                                            Surface(
                                                color = if (readerTheme == ReaderTheme.LIGHT) Color.White else readerTheme.bgColor.copy(alpha = 0.9f),
                                                shape = RoundedCornerShape(12.dp),
                                                shadowElevation = 2.dp,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(16.dp)) {
                                                    Text(
                                                        tx("Page ${idx + 1}", "पेज ${idx + 1}"),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Brand
                                                    )
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(
                                                        text = highlightQuery(
                                                            pagesText[idx].ifBlank { tx("(Image / Scanned page — no selectable text)", "(स्कैन पेज — चुनने योग्य टेक्स्ट नहीं है)") },
                                                            searchQuery
                                                        ),
                                                        fontSize = reflowTextSize.sp,
                                                        lineHeight = (reflowTextSize * 1.45f).sp,
                                                        color = readerTheme.textColor
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                isHorizontal -> {
                                    BoxWithConstraints(Modifier.fillMaxSize()) {
                                        val pageWidth = (maxWidth - 28.dp) * zoomScale
                                        LazyRow(
                                            state = listState,
                                            contentPadding = PaddingValues(horizontal = 14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(pageCount, key = { it }) { pageIdx ->
                                                Box(
                                                    modifier = Modifier
                                                        .width(pageWidth)
                                                        .fillMaxHeight()
                                                        .verticalScroll(rememberScrollState())
                                                        .padding(top = topBarSpace + 8.dp, bottom = bottomBarSpace + 8.dp)
                                                ) {
                                                    PdfPageCard(
                                                        cache = pageCache,
                                                        pageIndex = pageIdx,
                                                        activeFile = activeFile,
                                                        rotationDeg = pageRotationDeg,
                                                        colorFilter = colorMatrixFilter,
                                                        paperColor = readerTheme.paper,
                                                        textSession = selection,
                                                        searchRanges = matchesByPage[pageIdx].orEmpty(),
                                                        activeRange = searchMatches.getOrNull(currentMatchIdx)?.takeIf { it.first == pageIdx }?.second,
                                                        annotateMode = annotateMode,
                                                        penColor = penColor,
                                                        existingStrokes = strokesByPage[pageIdx].orEmpty(),
                                                        onStrokeAdded = { st -> strokesByPage[pageIdx] = strokesByPage[pageIdx].orEmpty() + st },
                                                        onTapPage = { barsVisible = !barsVisible },
                                                        onPinchZoom = { mult, _ -> zoomScale = (zoomScale * mult).coerceIn(1f, 3.2f) },
                                                        onDoubleTapZoom = { zoomScale = if (zoomScale > 1.2f) 1f else 2f }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    // Zoom widens the pages themselves, so every corner can be scrolled to.
                                    BoxWithConstraints(Modifier.fillMaxSize()) {
                                        LazyColumn(
                                            state = listState,
                                            contentPadding = PaddingValues(
                                                start = 10.dp,
                                                end = 10.dp,
                                                top = topBarSpace + 10.dp,
                                                bottom = bottomBarSpace + 10.dp
                                            ),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier
                                                .horizontalScroll(sideScroll, enabled = zoomScale > 1f)
                                                .width(maxWidth * zoomScale)
                                                .height(maxHeight)
                                        ) {
                                            items(pageCount, key = { it }) { pageIdx ->
                                                PdfPageCard(
                                                    cache = pageCache,
                                                    onPageWidth = { shownPageWidth = it },
                                                    pageIndex = pageIdx,
                                                    activeFile = activeFile,
                                                    rotationDeg = pageRotationDeg,
                                                    colorFilter = colorMatrixFilter,
                                                        paperColor = readerTheme.paper,
                                                    textSession = selection,
                                                    searchRanges = matchesByPage[pageIdx].orEmpty(),
                                                    activeRange = searchMatches.getOrNull(currentMatchIdx)?.takeIf { it.first == pageIdx }?.second,
                                                    annotateMode = annotateMode,
                                                    penColor = penColor,
                                                    existingStrokes = strokesByPage[pageIdx].orEmpty(),
                                                    onStrokeAdded = { st -> strokesByPage[pageIdx] = strokesByPage[pageIdx].orEmpty() + st },
                                                    onTapPage = { barsVisible = !barsVisible },
                                                    onPinchZoom = { mult, point -> zoomAround(pageIdx, point, zoomScale * mult) },
                                                    onDoubleTapZoom = { point -> toggleZoom(pageIdx, point) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (!isHorizontal) {
                                PdfFastScrollHandle(
                                    listState = listState,
                                    itemCount = if (isReflowMode) extractedPages.size.coerceAtLeast(1) else pageCount,
                                    viewerHeightPx = viewerHeightPx,
                                    barsVisible = barsVisible,
                                    topBar = topBarSpace,
                                    bottomBar = bottomBarSpace,
                                    topSafeBaseDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                                    bottomSafeBaseDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                                )
                            }
                        }

                        if (secondaryPath != null) {
                            HorizontalDivider(thickness = 2.dp, color = Brand)
                            Box(modifier = Modifier.weight(0.95f).fillMaxWidth()) {
                                SecondarySplitPane(
                                    filePath = secondaryPath,
                                    onClose = { secondaryPdfPath = null },
                                    onSwitchFile = { showSplitPicker = true }
                                )
                            }
                        }
                    }

                    var pillVisible by remember { mutableStateOf(false) }
                    LaunchedEffect(listState.isScrollInProgress) {
                        if (listState.isScrollInProgress) pillVisible = true
                        else { delay(900); pillVisible = false }
                    }
                    AnimatedVisibility(
                        visible = pillVisible && !barsVisible && pageCount > 1,
                        enter = fadeIn(tween(140)),
                        exit = fadeOut(tween(260)),
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp)
                    ) {
                        Surface(color = Color(0xE61B1E24), shape = CircleShape) {
                            Text(
                                "${currentPageIndex + 1} / $pageCount",
                                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Overlay Top Bar + Search Bar (hides smoothly on tap for true full-screen reading)
                    AnimatedVisibility(
                        visible = barsVisible,
                        enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { -it },
                        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it },
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().onSizeChanged { if (!searchActive || topBarPx == 0) topBarPx = it.height }) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 4.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .statusBarsPadding()
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = leaveViewer) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tx("Back", "वापस"))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                displayTitle?.takeIf { it.isNotBlank() } ?: file.name,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            val pageInfo = if (pageCount > 0) tx("Page ${currentPageIndex + 1} / $pageCount", "पेज ${currentPageIndex + 1} / $pageCount") else tx("Loading...", "खुल रही है…")
                                            val sizeStr = Formatter.formatShortFileSize(context, activeFile.length())
                                            Text(
                                                "$pageInfo • $sizeStr",
                                                fontSize = 11.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { searchActive = !searchActive }) {
                                            Icon(Icons.Default.Search, contentDescription = tx("Search", "खोजें"), tint = if (searchActive) Brand else LocalContentColor.current)
                                        }
                                        IconButton(onClick = onToggleBookmark) {
                                            Icon(
                                                if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = tx("Bookmark", "बुकमार्क"),
                                                tint = if (isBookmarked) Brand else LocalContentColor.current
                                            )
                                        }
                                        IconButton(onClick = { com.a4sizepaper.typing.texttopdf.pdf.printExistingPdf(context, activeFile, pageCount) }) {
                                            Icon(Icons.Default.Print, contentDescription = tx("Print", "प्रिंट"))
                                        }
                                        IconButton(onClick = { sharePdfFile(context, file) }) {
                                            Icon(Icons.Default.Share, contentDescription = tx("Share", "शेयर करें"))
                                        }
                                    }

                                    AnimatedVisibility(visible = searchActive) {
                                        val searchFocus = remember { FocusRequester() }
                                        val keyboard = LocalSoftwareKeyboardController.current
                                        LaunchedEffect(Unit) { runCatching { searchFocus.requestFocus(); keyboard?.show() } }
                                        Column {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 14.dp, end = 8.dp, bottom = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f).height(40.dp)
                                            ) {
                                                BasicTextField(
                                                    value = searchQuery,
                                                    onValueChange = { searchQuery = it.take(128) },
                                                    singleLine = true,
                                                    cursorBrush = SolidColor(Brand),
                                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                                                    textStyle = TextStyle(fontSize = 13.5.sp, color = MaterialTheme.colorScheme.onSurface),
                                                    modifier = Modifier.fillMaxSize().focusRequester(searchFocus),
                                                ) { field ->
                                                    Box(Modifier.fillMaxSize().padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                                                        if (searchQuery.isEmpty()) {
                                                            Text(tx("Find text in PDF...", "PDF में खोजें…"), fontSize = 13.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                        field()
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                if (isSearching) "…" else if (searchMatches.isEmpty()) "0 / 0" else "${currentMatchIdx + 1} / ${searchMatches.size}",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            IconButton(
                                                enabled = searchMatches.isNotEmpty(),
                                                onClick = {
                                                    if (searchMatches.isNotEmpty()) {
                                                        currentMatchIdx = (currentMatchIdx - 1 + searchMatches.size) % searchMatches.size
                                                        scope.launch { showMatch(searchMatches[currentMatchIdx]) }
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = tx("Previous", "पिछला"))
                                            }
                                            IconButton(
                                                enabled = searchMatches.isNotEmpty(),
                                                onClick = {
                                                    if (searchMatches.isNotEmpty()) {
                                                        currentMatchIdx = (currentMatchIdx + 1) % searchMatches.size
                                                        scope.launch { showMatch(searchMatches[currentMatchIdx]) }
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = tx("Next", "अगला"))
                                            }
                                        }
                                        if (searchQuery.isNotBlank() && !isSearching && searchMatches.isEmpty()) Text(
                                            if (pdfHasText) tx("Not found in this PDF", "इस PDF में यह नहीं मिला")
                                            else tx("This PDF is only pictures, so its words cannot be searched", "इस PDF में सिर्फ़ फ़ोटो है, इसलिए शब्द नहीं खोजे जा सकते"),
                                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                                            fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Overlay Bottom Toolbar (hides cleanly on tap)
                    AnimatedVisibility(
                        visible = barsVisible,
                        enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it },
                        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 8.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.onSizeChanged { if (annotateMode == ViewerAnnotateMode.NONE || bottomBarPx == 0) bottomBarPx = it.height }.navigationBarsPadding()) {
                                when {
                                    annotateMode != ViewerAnnotateMode.NONE -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FilterChip(
                                                selected = annotateMode == ViewerAnnotateMode.PEN,
                                                onClick = { annotateMode = ViewerAnnotateMode.PEN },
                                                label = { Text(tx("Pen", "पेन")) }
                                            )
                                            FilterChip(
                                                selected = annotateMode == ViewerAnnotateMode.HIGHLIGHT,
                                                onClick = { annotateMode = ViewerAnnotateMode.HIGHLIGHT },
                                                label = { Text(tx("Highlight", "हाइलाइट")) }
                                            )
                                            listOf(PdfRed, Color(0xFF1E88E5), Color(0xFF2E7D32), Color(0xFFFFB300)).forEach { col ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .clip(CircleShape)
                                                        .background(col)
                                                        .border(
                                                            width = if (penColor == col) 2.5.dp else 1.dp,
                                                            color = if (penColor == col) MaterialTheme.colorScheme.onSurface else Color.Gray.copy(alpha = 0.4f),
                                                            shape = CircleShape
                                                        )
                                                        .clickable { penColor = col }
                                                )
                                            }
                                            TextButton(onClick = {
                                                val list = strokesByPage[currentPageIndex].orEmpty()
                                                if (list.isNotEmpty()) strokesByPage[currentPageIndex] = list.dropLast(1)
                                            }) {
                                                Text(tx("Undo", "वापस लें"))
                                            }
                                            TextButton(
                                                enabled = !isSaving,
                                                onClick = {
                                                    if (strokesByPage.values.all { it.isEmpty() }) {
                                                        annotateMode = ViewerAnnotateMode.NONE
                                                        return@TextButton
                                                    }
                                                    isSaving = true
                                                    scope.launch {
                                                        val out = File(file.parentFile, "${file.nameWithoutExtension}_annotated_${System.currentTimeMillis()}.pdf")
                                                        com.a4sizepaper.typing.texttopdf.scannerpdf.runTask {
                                                            PdfToolkitEngine.saveAnnotationsToPdf(activeFile, out, strokesByPage.toMap())
                                                        }.onSuccess { saved ->
                                                            annotateMode = ViewerAnnotateMode.NONE
                                                            strokesByPage.clear()
                                                            onSavedNewFile(saved.absolutePath)
                                                            Toast.makeText(context, tx("Saved ${saved.name}", "सेव हुई: ${saved.name}"), Toast.LENGTH_SHORT).show()
                                                        }.onFailure {
                                                            Toast.makeText(context, problem(it), Toast.LENGTH_SHORT).show()
                                                        }
                                                        isSaving = false
                                                    }
                                                }
                                            ) {
                                                Text(if (isSaving) tx("Saving...", "सेव हो रही है…") else tx("Save", "सेव करें"), fontWeight = FontWeight.Bold, color = Brand)
                                            }
                                            TextButton(onClick = {
                                                strokesByPage.clear()
                                                annotateMode = ViewerAnnotateMode.NONE
                                            }) {
                                                Text(tx("Cancel", "रद्द करें"))
                                            }
                                        }
                                    }
                                    ttsActive -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = Brand)
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(tx("Reading Aloud", "पढ़कर सुनाया जा रहा है"), fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                                                Text(tx("Page ${currentPageIndex + 1} of ${pageCount.coerceAtLeast(1)}", "पेज ${currentPageIndex + 1} / ${pageCount.coerceAtLeast(1)}"), fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            IconButton(onClick = {
                                                if (ttsPlaying) {
                                                    ttsEngine?.stop()
                                                    ttsPlaying = false
                                                } else {
                                                    ensureTtsAndSpeak(currentPageIndex)
                                                }
                                            }) {
                                                Icon(if (ttsPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = tx("Toggle Speech", "चलाएँ या रोकें"))
                                            }
                                            IconButton(onClick = {
                                                ttsEngine?.stop()
                                                ttsPlaying = false
                                                ttsActive = false
                                            }) {
                                                Icon(Icons.Default.Close, contentDescription = tx("Close TTS", "बंद करें"))
                                            }
                                        }
                                    }
                                    else -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            ViewerBottomAction(
                                                icon = if (isReflowMode) Icons.Default.Description else Icons.AutoMirrored.Filled.Article,
                                                label = if (isReflowMode) tx("Pages", "पेज") else tx("Reflow", "सिर्फ़ टेक्स्ट"),
                                                active = isReflowMode,
                                                onClick = { isReflowMode = !isReflowMode }
                                            )
                                            ViewerBottomAction(
                                                icon = Icons.Default.Edit,
                                                label = tx("Edit Text", "टेक्स्ट एडिट"),
                                                onClick = { onOpenTextEditor(activeFile.absolutePath) }
                                            )
                                            ViewerBottomAction(
                                                icon = Icons.Default.Draw,
                                                label = tx("Annotate", "लिखें / साइन"),
                                                onClick = { onProAction(ProFeature.ANNOTATE_PDF) { annotateMode = ViewerAnnotateMode.PEN } }
                                            )
                                            ViewerBottomAction(
                                                icon = Icons.Default.Crop,
                                                label = tx("Crop", "क्रॉप"),
                                                onClick = { onProAction(ProFeature.PDF_TOOLS) { showCropDialog = true } }
                                            )
                                            ViewerBottomAction(
                                                icon = Icons.AutoMirrored.Filled.RotateRight,
                                                label = tx("Rotate", "घुमाएँ"),
                                                onClick = { pageRotationDeg = Math.floorMod(pageRotationDeg + 90, 360) }
                                            )
                                            ViewerBottomAction(
                                                icon = Icons.Default.Splitscreen,
                                                label = tx("Split View", "दो PDF साथ"),
                                                active = secondaryPdfPath != null,
                                                onClick = {
                                                    if (secondaryPdfPath != null) secondaryPdfPath = null else showSplitPicker = true
                                                }
                                            )
                                            ViewerBottomAction(
                                                icon = Icons.Default.RecordVoiceOver,
                                                label = tx("Read Aloud", "पढ़कर सुनाएँ"),
                                                onClick = {
                                                    ttsActive = true
                                                    ensureTtsAndSpeak(currentPageIndex)
                                                }
                                            )
                                            ViewerBottomAction(
                                                icon = Icons.Default.Tune,
                                                label = tx("Reading", "रीडिंग"),
                                                onClick = { showSettingsSheet = true }
                                            )
                                            ViewerBottomAction(
                                                icon = Icons.Default.MoreHoriz,
                                                label = tx("More", "और"),
                                                onClick = { showMoreToolsSheet = true }
                                            )
                                        }
                                    }
                                }
                                adBanner()
                            }
                        }
                    }
                }
            }
        }
    }

    if (isWorking) {
        androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(26.dp), color = Brand, strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(tx("Working on your PDF…", "PDF पर काम चल रहा है…"))
                }
            }
        }
    }

    if (confirmDiscardMarks) {
        PremiumModalDialog(
            title = tx("Discard your markings?", "निशान हटा दें?"),
            icon = Icons.Default.Draw,
            onDismiss = { confirmDiscardMarks = false },
            confirmText = tx("Discard", "हटाएँ"),
            onConfirm = {
                confirmDiscardMarks = false
                strokesByPage.clear()
                annotateMode = ViewerAnnotateMode.NONE
                onBack()
            }
        ) {
            Text(tx("They are not saved yet. Use Save to keep a marked copy.", "ये अभी सेव नहीं हैं। रखने के लिए पहले Save दबाएँ।"), fontSize = 13.sp)
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(tx("Reading Settings", "रीडिंग सेटिंग्स"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(tx("Page Background Theme", "पेज का रंग"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReaderTheme.entries.forEach { t ->
                        FilterChip(
                            selected = readerTheme == t,
                            onClick = { readerTheme = t },
                            label = { Text(t.label, fontSize = 12.sp) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tx("Horizontal Swipe Pages", "पेज दाएँ-बाएँ पलटें"))
                    Switch(checked = isHorizontal, onCheckedChange = { isHorizontal = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tx("Lock Landscape Orientation", "स्क्रीन आड़ी रखें"))
                    Switch(checked = isLandscapeLocked, onCheckedChange = { isLandscapeLocked = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tx("Zoom (${(zoomScale * 100).roundToInt()}%)", "ज़ूम (${(zoomScale * 100).roundToInt()}%)"))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { zoomScale = (zoomScale - 0.25f).coerceAtLeast(1f) }) {
                            Icon(Icons.Default.ZoomOut, contentDescription = tx("Zoom out", "ज़ूम घटाएँ"))
                        }
                        TextButton(onClick = { zoomScale = 1f }) { Text(tx("Reset", "रीसेट")) }
                        IconButton(onClick = { zoomScale = (zoomScale + 0.25f).coerceAtMost(3f) }) {
                            Icon(Icons.Default.ZoomIn, contentDescription = tx("Zoom in", "ज़ूम बढ़ाएँ"))
                        }
                    }
                }
                if (isReflowMode) {
                    Text(tx("Reflow Text Size: ${reflowTextSize.roundToInt()}sp", "टेक्स्ट का साइज़: ${reflowTextSize.roundToInt()}sp"), fontSize = 13.sp)
                    Slider(value = reflowTextSize, onValueChange = { reflowTextSize = it }, valueRange = 12f..24f)
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    if (showMoreToolsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreToolsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            val tools = listOf<Triple<ImageVector, String, () -> Unit>>(
                Triple(Icons.Default.ViewModule, tx("Pages & Reorder", "पेज और क्रम")) {
                    showMoreToolsSheet = false
                    onOpenPageManager(file.absolutePath)
                },
                Triple(Icons.Default.Compress, tx("Compress PDF", "PDF कंप्रेस करें")) {
                    showMoreToolsSheet = false
                    onProAction(ProFeature.PDF_TOOLS) { showCompressDialog = true }
                },
                Triple(Icons.Default.CallSplit, tx("Split Pages", "पेज बाँटें")) {
                    showMoreToolsSheet = false
                    onProAction(ProFeature.PDF_TOOLS) { showSplitDialog = true }
                },
                Triple(Icons.AutoMirrored.Filled.MergeType, tx("Merge PDF", "PDF जोड़ें")) {
                    showMoreToolsSheet = false
                    onProAction(ProFeature.PDF_TOOLS) { showMergeDialog = true }
                },
                Triple(Icons.Default.WaterDrop, tx("Watermark", "वॉटरमार्क")) {
                    showMoreToolsSheet = false
                    onProAction(ProFeature.PDF_TOOLS) { showWatermarkDialog = true }
                },
                Triple(Icons.Default.Description, tx("PDF to Word", "PDF से Word")) {
                    showMoreToolsSheet = false
                    runTool(tx("PDF to Word", "PDF से Word")) {
                        val orig = activeFile.length()
                        val out = File(file.parentFile, "${file.nameWithoutExtension}.docx")
                        onOperationComplete(tx("PDF to Word", "PDF से Word"), PdfToolkitEngine.pdfToDocx(activeFile, out).absolutePath, orig)
                    }
                },
                Triple(Icons.Default.Image, tx("Export PNGs", "पेज को फ़ोटो बनाएँ")) {
                    showMoreToolsSheet = false
                    runTool(tx("PDF to PNG", "PDF से फ़ोटो")) {
                        val dir = File(file.parentFile, "${file.nameWithoutExtension}_images")
                        val message = deliverPageImages(context, PdfToolkitEngine.pdfToImages(activeFile, dir))
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(tx("PDF Tools", "PDF टूल्स"), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 2.dp))
                tools.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (icon, label, action) ->
                            MoreToolGridTile(icon, label, Modifier.weight(1f), action)
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    if (showSplitPicker) {
        ModalBottomSheet(
            onDismissRequest = { showSplitPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tx("Select Second PDF for Split Screen", "साथ में देखने के लिए दूसरी PDF चुनें"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                val others = remember(filePath, allPdfs) { allPdfs.filter { it.path != filePath } }
                if (others.isEmpty()) {
                    Text(tx("No other PDFs found.", "कोई दूसरी PDF नहीं मिली।"), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(others) { doc ->
                            ListItem(
                                headlineContent = { Text(doc.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingContent = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = PdfRed) },
                                modifier = Modifier.clickable {
                                    secondaryPdfPath = doc.path
                                    showSplitPicker = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCompressDialog) {
        CompressPdfDialog(
            file = activeFile,
            onDismiss = { showCompressDialog = false },
            onConfirm = { preset ->
                showCompressDialog = false
                runTool(tx("Compress PDF", "PDF कंप्रेस करें")) {
                    val orig = activeFile.length()
                    val out = File(file.parentFile, "${file.nameWithoutExtension}_compressed.pdf")
                    onOperationComplete(tx("Compress PDF", "PDF कंप्रेस करें"), PdfToolkitEngine.compressPdf(activeFile, out, preset.jpegQuality).absolutePath, orig)
                }
            }
        )
    }

    if (showSplitDialog) {
        SplitPdfDialog(
            fileName = file.name,
            pageCount = pageCount,
            onDismiss = { showSplitDialog = false },
            onConfirm = { f, t ->
                showSplitDialog = false
                runTool(tx("Split PDF", "PDF बाँटें")) {
                    val out = File(file.parentFile, "${file.nameWithoutExtension}_p$f-$t.pdf")
                    onOperationComplete(tx("Split PDF", "PDF बाँटें"), PdfToolkitEngine.splitPdf(activeFile, f, t, out).absolutePath, -1L)
                }
            }
        )
    }

    if (showMergeDialog) {
        MergeWithPdfDialog(
            currentPath = activeFile.absolutePath,
            allPdfs = allPdfs,
            onDismiss = { showMergeDialog = false },
            onConfirm = { inputs ->
                showMergeDialog = false
                runTool(tx("Merge PDF", "PDF जोड़ें")) {
                    val out = File(file.parentFile, "Merged_${System.currentTimeMillis()}.pdf")
                    onOperationComplete(tx("Merge PDF", "PDF जोड़ें"), PdfToolkitEngine.mergePdfs(inputs, out).absolutePath, -1L)
                }
            }
        )
    }

    if (showWatermarkDialog) {
        var wmText by remember { mutableStateOf("CONFIDENTIAL") }
        var allPages by remember { mutableStateOf(true) }
        PremiumModalDialog(
            title = tx("Add Watermark", "वॉटरमार्क लगाएँ"),
            subtitle = file.name,
            icon = Icons.Default.WaterDrop,
            onDismiss = { showWatermarkDialog = false },
            confirmText = tx("Apply", "लागू करें"),
            confirmEnabled = wmText.isNotBlank() && wmText.length <= 256,
            onConfirm = {
                showWatermarkDialog = false
                val page = currentPageIndex
                runTool(tx("Watermark", "वॉटरमार्क")) {
                    val out = File(file.parentFile, "${file.nameWithoutExtension}_watermarked.pdf")
                    val saved =
                        PdfToolkitEngine.addTextAndWatermark(
                            input = activeFile,
                            output = out,
                            pageIndex0 = if (allPages) null else page,
                            text = wmText.trim(),
                            normX = 0.25f,
                            normY = 0.5f,
                            colorArgb = AndroidColor.GRAY,
                            isWatermarkAllPages = allPages,
                            watermark = true
                        )
                    onOperationComplete(tx("Watermark", "वॉटरमार्क"), saved.absolutePath, -1L)
                }
            }
        ) {
            PremiumInputField(value = wmText, onValueChange = { wmText = it }, label = tx("Watermark text", "वॉटरमार्क टेक्स्ट"))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { allPages = !allPages }) {
                Checkbox(checked = allPages, onCheckedChange = { allPages = it })
                Text(tx("Apply to all pages", "सभी पेजों पर लगाएँ"), fontSize = 13.sp)
            }
        }
    }

    if (showCropDialog) {
        var marginPct by remember { mutableFloatStateOf(0.08f) }
        var applyAll by remember { mutableStateOf(true) }
        PremiumModalDialog(
            title = tx("Crop Page Margins", "पेज का किनारा काटें"),
            subtitle = tx("Trim outer whitespace cleanly", "बाहर की खाली जगह हटाएँ"),
            icon = Icons.Default.Crop,
            onDismiss = { showCropDialog = false },
            confirmText = tx("Crop PDF", "PDF क्रॉप करें"),
            onConfirm = {
                showCropDialog = false
                val page = currentPageIndex
                runTool(tx("Crop PDF", "PDF क्रॉप करें")) {
                    val out = File(file.parentFile, "${file.nameWithoutExtension}_cropped.pdf")
                    val saved =
                        PdfToolkitEngine.cropPdfPages(
                            input = activeFile,
                            output = out,
                            pageIndex0 = if (applyAll) null else page,
                            leftPct = marginPct,
                            topPct = marginPct,
                            rightPct = marginPct,
                            bottomPct = marginPct
                        )
                    onOperationComplete(tx("Crop PDF", "PDF क्रॉप करें"), saved.absolutePath, -1L)
                }
            }
        ) {
            Text(tx("Margin trim: ${(marginPct * 100).roundToInt()}% on each edge", "हर किनारे से ${(marginPct * 100).roundToInt()}%"), fontSize = 13.sp)
            Slider(value = marginPct, onValueChange = { marginPct = it }, valueRange = 0.02f..0.25f)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { applyAll = !applyAll }) {
                Checkbox(checked = applyAll, onCheckedChange = { applyAll = it })
                Text(tx("Apply to all pages", "सभी पेजों पर लगाएँ"), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ViewerBottomAction(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val fill by androidx.compose.animation.animateColorAsState(
        if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0f),
        tween(160), label = "actionFill",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = label) { onClick() }
            .widthIn(min = 64.dp)
            .heightIn(min = 52.dp)
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        Box(
            Modifier.background(fill, CircleShape).padding(horizontal = 14.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) Brand else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (active) Brand else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun MoreToolGridTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = Brand, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PdfPageCard(
    cache: PageBitmapCache?,
    pageIndex: Int,
    activeFile: File,
    rotationDeg: Int,
    colorFilter: ColorFilter?,
    annotateMode: ViewerAnnotateMode,
    paperColor: Color = Color.White,
    penColor: Color,
    existingStrokes: List<NormalizedStroke>,
    onStrokeAdded: (NormalizedStroke) -> Unit,
    onTapPage: () -> Unit,
    onPinchZoom: (Float, Offset) -> Unit,
    onDoubleTapZoom: (Offset) -> Unit,
    onPageWidth: (Int) -> Unit = {},
    textSession: PdfTextSession? = null,
    searchRanges: List<IntRange> = emptyList(),
    activeRange: IntRange? = null,
) {
    var bitmap by remember(cache, pageIndex, activeFile.absolutePath) { mutableStateOf<Bitmap?>(null) }
    var aspect by remember(cache, pageIndex) { mutableFloatStateOf(cache?.aspect(pageIndex) ?: 0.707f) }
    var selectableText by remember(pageIndex, textSession) { mutableStateOf<PdfSelectableText?>(null) }
    LaunchedEffect(pageIndex, textSession) {
        try {
            selectableText = textSession?.page(pageIndex)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            selectableText = null
        }
    }
    val activePoints = remember { mutableStateListOf<Pair<Float, Float>>() }
    var boxW by remember { mutableIntStateOf(1) }
    var boxH by remember { mutableIntStateOf(1) }

    val renderWidth = pageRenderWidth(boxW)
    val reveal = remember(cache, pageIndex) { Animatable(0f) }
    var slow by remember(cache, pageIndex) { mutableStateOf(false) }
    LaunchedEffect(cache, pageIndex, activeFile.absolutePath, renderWidth, boxW > 1) {
        val pages = cache ?: return@LaunchedEffect
        if (boxW <= 1) return@LaunchedEffect
        onPageWidth(boxW)
        pages.peek(pageIndex, renderWidth)?.let { ready ->
            bitmap = ready
            aspect = pages.aspect(pageIndex)
            reveal.snapTo(1f)
            return@LaunchedEffect
        }
        // While zooming the current drawing is stretched; the sharp one follows when the fingers rest.
        delay(if (bitmap == null) 30 else 140)
        val drawn = pages.page(pageIndex, renderWidth)
        if (drawn != null) {
            aspect = pages.aspect(pageIndex)
            bitmap = drawn
        }
        reveal.animateTo(1f, tween(160))
    }
    LaunchedEffect(cache, pageIndex) {
        delay(600)
        slow = true
    }

    val sideways = Math.floorMod(rotationDeg, 180) != 0
    val pageAspect = aspect.coerceIn(0.35f, 2.2f)
    Surface(
        color = paperColor,
        shape = RoundedCornerShape(3.dp),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(if (sideways) 1f / pageAspect else pageAspect)
    ) {
        Box(
            modifier = Modifier
                .layout { measurable, constraints ->
                    // A quarter turn swaps the sides, otherwise the rotated page is cut off.
                    val width = constraints.maxWidth
                    val height = constraints.maxHeight
                    val child = measurable.measure(
                        if (sideways) Constraints.fixed(height, width) else Constraints.fixed(width, height)
                    )
                    layout(width, height) {
                        child.place((width - child.width) / 2, (height - child.height) / 2)
                    }
                }
                .onSizeChanged {
                    boxW = it.width.coerceAtLeast(1)
                    boxH = it.height.coerceAtLeast(1)
                }
                .pointerInput(annotateMode) {
                    if (annotateMode == ViewerAnnotateMode.NONE) {
                        detectTapGestures(
                            onTap = { onTapPage() },
                            onDoubleTap = { onDoubleTapZoom(it) }
                        )
                    }
                }
                .pointerInput(annotateMode) {
                    if (annotateMode == ViewerAnnotateMode.NONE) {
                        awaitEachGesture {
                            do {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } >= 2) {
                                    val z = event.calculateZoom()
                                    if (z != 1f) {
                                        onPinchZoom(z, event.calculateCentroid(useCurrent = false))
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                }
                .graphicsLayer(rotationZ = rotationDeg.toFloat())
        ) {
            bitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = tx("Page ${pageIndex + 1}", "पेज ${pageIndex + 1}"),
                    contentScale = ContentScale.FillBounds,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = reveal.value }
                )
            } ?: Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (slow) CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Brand, strokeWidth = 2.dp)
            }

            val text = selectableText
            if (bitmap != null && text != null && searchRanges.isNotEmpty()) {
                Canvas(Modifier.fillMaxSize()) {
                    for (glyph in text.glyphs) {
                        val hit = searchRanges.binarySearch { range ->
                            when {
                                range.last < glyph.start -> -1
                                range.first >= glyph.end -> 1
                                else -> 0
                            }
                        }
                        if (hit >= 0) {
                            val color = if (searchRanges[hit] == activeRange) Color(0x99FF9800) else Color(0x70FFEB3B)
                            drawRect(
                                color = color,
                                topLeft = Offset(glyph.left * size.width, glyph.top * size.height),
                                size = androidx.compose.ui.geometry.Size(
                                    (glyph.right - glyph.left) * size.width,
                                    (glyph.bottom - glyph.top) * size.height,
                                ),
                            )
                        }
                    }
                }
            }
            if (bitmap != null && annotateMode == ViewerAnnotateMode.NONE && text != null && text.glyphs.isNotEmpty()) {
                PdfTextSelectionLayer(text, aspect.coerceIn(0.35f, 2.2f), Modifier.fillMaxSize())
            }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (annotateMode != ViewerAnnotateMode.NONE) {
                            Modifier.pointerInput(annotateMode, penColor) {
                                val effectiveColor = if (annotateMode == ViewerAnnotateMode.HIGHLIGHT) penColor.copy(alpha = 0.35f) else penColor
                                val widthRatio = if (annotateMode == ViewerAnnotateMode.HIGHLIGHT) 0.025f else 0.005f
                                detectDragGestures(
                                    onDragStart = { off ->
                                        activePoints.clear()
                                        activePoints.add((off.x / boxW).coerceIn(0f, 1f) to (off.y / boxH).coerceIn(0f, 1f))
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        activePoints.add((change.position.x / boxW).coerceIn(0f, 1f) to (change.position.y / boxH).coerceIn(0f, 1f))
                                    },
                                    onDragEnd = {
                                        if (activePoints.size >= 2) {
                                            onStrokeAdded(
                                                NormalizedStroke(
                                                    points = activePoints.toList(),
                                                    colorArgb = effectiveColor.toArgb(),
                                                    strokeWidthRatio = widthRatio,
                                                    isHighlight = annotateMode == ViewerAnnotateMode.HIGHLIGHT
                                                )
                                            )
                                        }
                                        activePoints.clear()
                                    },
                                    onDragCancel = { activePoints.clear() }
                                )
                            }
                        } else Modifier
                    )
            ) {
                fun drawStroke(pts: List<Pair<Float, Float>>, color: Color, widthRatio: Float) {
                    if (pts.size < 2) return
                    val path = Path().apply {
                        moveTo(pts.first().first * size.width, pts.first().second * size.height)
                        for (p in pts.drop(1)) lineTo(p.first * size.width, p.second * size.height)
                    }
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = (widthRatio * size.width).coerceAtLeast(3f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                for (s in existingStrokes) drawStroke(s.points, Color(s.colorArgb), s.strokeWidthRatio)
                if (activePoints.size >= 2) {
                    val c = if (annotateMode == ViewerAnnotateMode.HIGHLIGHT) penColor.copy(alpha = 0.35f) else penColor
                    val w = if (annotateMode == ViewerAnnotateMode.HIGHLIGHT) 0.025f else 0.005f
                    drawStroke(activePoints, c, w)
                }
            }
        }
    }
}

@Composable
private fun SecondarySplitPane(
    filePath: String,
    onClose: () -> Unit,
    onSwitchFile: () -> Unit
) {
    val file = remember(filePath) { File(filePath) }
    val unlock = rememberPdfUnlockController(filePath)
    val activeFile = remember(unlock.activePath) { File(unlock.activePath) }
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    val pageCache = remember(renderer) { renderer?.let { PageBitmapCache(it) } }

    LaunchedEffect(unlock.activePath) {
        closeRendererLater(renderer, pfd)
        renderer = null
        pfd = null
        try {
            val (fd, r, count) = withContext(Dispatchers.IO) {
                val desc = ParcelFileDescriptor.open(activeFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val rend = try { PdfRenderer(desc) } catch (error: Throwable) { desc.close(); throw error }
                Triple(desc, rend, rend.pageCount)
            }
            pfd = fd
            renderer = r
            pageCount = count
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            unlock.handleOpenFailure(t)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            closeRendererLater(renderer, pfd)
        }
    }

    PdfPasswordPromptDialog(file = file, controller = unlock)

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = PdfRed, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onSwitchFile) { Text(tx("Switch", "बदलें"), fontSize = 12.sp) }
                IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, contentDescription = tx("Close Split", "बंद करें"), modifier = Modifier.size(18.dp))
                }
            }
        }
        if (unlock.isLocked) {
            PdfLockedPlaceholder(fileName = file.name, onEnterPassword = { unlock.showPrompt = true })
        } else {
            LazyColumn(
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(pageCount, key = { "sec_$it" }) { idx ->
                    PdfPageCard(
                        cache = pageCache,
                        pageIndex = idx,
                        activeFile = activeFile,
                        rotationDeg = 0,
                        colorFilter = null,
                        annotateMode = ViewerAnnotateMode.NONE,
                        penColor = PdfRed,
                        existingStrokes = emptyList(),
                        onStrokeAdded = {},
                        onTapPage = {},
                        onPinchZoom = { _, _ -> },
                        onDoubleTapZoom = {}
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.PdfFastScrollHandle(
    listState: LazyListState,
    itemCount: Int,
    viewerHeightPx: Int,
    barsVisible: Boolean,
    topBar: Dp,
    bottomBar: Dp,
    topSafeBaseDp: Dp,
    bottomSafeBaseDp: Dp
) {
    if (itemCount <= 1 || viewerHeightPx <= 0) return

    val density = LocalDensity.current
    val thumbHeightDp = 44.dp
    val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
    val topTrackDp by animateDpAsState(
        targetValue = if (barsVisible) topBar + 8.dp else topSafeBaseDp + 16.dp,
        animationSpec = tween(220),
        label = "fastScrollTop"
    )
    val bottomTrackDp by animateDpAsState(
        targetValue = if (barsVisible) bottomBar + 8.dp else bottomSafeBaseDp + 24.dp,
        animationSpec = tween(220),
        label = "fastScrollBottom"
    )
    val topTrackPx = with(density) { topTrackDp.toPx() }
    val bottomTrackPx = with(density) { bottomTrackDp.toPx() }
    val trackRangePx = (viewerHeightPx - topTrackPx - bottomTrackPx - thumbHeightPx).coerceAtLeast(1f)
    val currentTrackRange by rememberUpdatedState(trackRangePx)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var recentlyScrolling by remember { mutableStateOf(false) }

    LaunchedEffect(listState.isScrollInProgress, isDragging) {
        if (listState.isScrollInProgress || isDragging) {
            recentlyScrolling = true
        } else if (recentlyScrolling) {
            delay(1500L)
            recentlyScrolling = false
        }
    }

    val liveFraction by remember(itemCount) {
        derivedStateOf {
            if (itemCount <= 1) 0f
            else if (!listState.canScrollBackward) 0f
            else if (!listState.canScrollForward) 1f
            else {
                val info = listState.layoutInfo
                val first = info.visibleItemsInfo.firstOrNull()
                if (first == null || first.size <= 0) {
                    (listState.firstVisibleItemIndex.toFloat() / (itemCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
                } else {
                    val itemFrac = (-first.offset.toFloat() / first.size.toFloat()).coerceIn(0f, 1f)
                    ((first.index + itemFrac) / (itemCount - 1).toFloat()).coerceIn(0f, 1f)
                }
            }
        }
    }
    val currentLiveFraction by rememberUpdatedState(liveFraction)

    LaunchedEffect(isDragging, dragFraction, itemCount) {
        if (isDragging && itemCount > 1) {
            val exactPage = dragFraction * (itemCount - 1)
            val targetIndex = exactPage.toInt().coerceIn(0, itemCount - 1)
            val avgItemPx = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 1000
            val targetOffset = ((exactPage - targetIndex) * avgItemPx).toInt().coerceAtLeast(0)
            listState.scrollToItem(targetIndex, targetOffset)
        }
    }

    val activeFraction = if (isDragging) dragFraction else liveFraction
    val thumbOffsetY = (topTrackPx + activeFraction * trackRangePx).roundToInt()
    val visible = barsVisible || recentlyScrolling || isDragging

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)) + slideInHorizontally(tween(180)) { it },
        exit = fadeOut(tween(240)) + slideOutHorizontally(tween(240)) { it },
        modifier = Modifier
            .align(Alignment.TopEnd)
            .offset { IntOffset(0, thumbOffsetY) }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(
                visible = isDragging,
                enter = fadeIn(tween(100)) + slideInHorizontally(tween(120)) { it / 2 },
                exit = fadeOut(tween(150))
            ) {
                Surface(
                    color = Color(0xDD1E2024),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Text(
                        text = "${listState.firstVisibleItemIndex + 1} / $itemCount",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Surface(
                color = if (isDragging) BrandFill else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp),
                shadowElevation = if (isDragging) 8.dp else 4.dp,
                modifier = Modifier
                    .height(thumbHeightDp)
                    .width(36.dp)
                    .border(
                        width = 0.75.dp,
                        color = if (isDragging) BrandFill else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { /* consume */ })
                    }
                    .pointerInput(itemCount) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragFraction = currentLiveFraction
                                isDragging = true
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val range = currentTrackRange
                                val newOffset = (dragFraction * range + dragAmount).coerceIn(0f, range)
                                dragFraction = newOffset / range
                            },
                            onDragEnd = { isDragging = false },
                            onDragCancel = { isDragging = false }
                        )
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.UnfoldMore,
                        contentDescription = tx("Drag to scroll pages", "पेज स्क्रॉल करने के लिए खींचें"),
                        tint = if (isDragging) Color.White else Brand,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private val rendererCleanup = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

/** Waits for a page that is still being drawn; closing underneath it can crash native code. */
private fun closeRendererLater(renderer: PdfRenderer?, descriptor: ParcelFileDescriptor?) {
    if (renderer == null && descriptor == null) return
    rendererCleanup.launch {
        if (renderer != null) synchronized(renderer) { runCatching { renderer.close() } }
        runCatching { descriptor?.close() }
    }
}

internal fun speechPieces(text: String, limit: Int = 900): List<String> {
    val pieces = mutableListOf<String>()
    var rest = text.trim()
    while (rest.length > limit) {
        val window = rest.substring(0, limit)
        val sentence = window.indexOfLast { it == '.' || it == '।' || it == '?' || it == '!' || it == '\n' }
        val cut = when {
            sentence > limit / 3 -> sentence + 1
            window.lastIndexOf(' ') > 0 -> window.lastIndexOf(' ') + 1
            else -> limit
        }
        rest.substring(0, cut).trim().takeIf { it.isNotEmpty() }?.let(pieces::add)
        rest = rest.substring(cut).trim()
    }
    if (rest.isNotEmpty()) pieces.add(rest)
    return pieces
}

private fun highlightQuery(text: String, query: String): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    val search = PdfPhraseSearch(query)
    return buildAnnotatedString {
        append(text)
        for (range in search.exact(text).ifEmpty { search.loose(text) }) {
            addStyle(SpanStyle(background = Color(0xFFFFF176), color = Color.Black, fontWeight = FontWeight.Bold), range.first, range.last + 1)
        }
    }
}

private fun sharePdfFile(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, tx("Share PDF", "PDF शेयर करें")))
    }.onFailure {
        Toast.makeText(context, problem(it), Toast.LENGTH_SHORT).show()
    }
}

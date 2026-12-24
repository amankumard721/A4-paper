package com.a4sizepaper.typing.texttopdf.scannerpdf.screens

import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import com.a4sizepaper.typing.texttopdf.ui.showWhenChosen
import com.a4sizepaper.typing.texttopdf.ui.rememberSwipeSteps
import com.a4sizepaper.typing.texttopdf.ui.shineOnce
import com.a4sizepaper.typing.texttopdf.ui.Gold
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import com.a4sizepaper.typing.texttopdf.ui.easeInOn
import com.a4sizepaper.typing.texttopdf.ui.riseIn
import com.a4sizepaper.typing.texttopdf.ui.brandBrush
import com.a4sizepaper.typing.texttopdf.ui.pressable
import com.a4sizepaper.typing.texttopdf.ui.ToneTile
import com.a4sizepaper.typing.texttopdf.ui.Tone
import com.a4sizepaper.typing.texttopdf.billing.ProFeature
import com.a4sizepaper.typing.texttopdf.scannerpdf.problem
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import com.a4sizepaper.typing.texttopdf.scannerpdf.label

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.a4sizepaper.typing.texttopdf.data.DocumentEntry
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.SelectPhotos
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumInputField
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumModalDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocType
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocumentItem
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.SortOrder
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.SuiteNavTab
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.ExcelGreen
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.PdfRed
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.Brand
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.BrandFill
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.PptOrange
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.TxtGray
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.WordBlue
import com.a4sizepaper.typing.texttopdf.ui.NewDocumentHero
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CategoryFilter(private val titleEn: String, val docType: DocType?) {
    ALL("All", null),
    PDF("PDF", DocType.PDF),
    WORD("WORD", DocType.DOCX),
    EXCEL("EXCEL", DocType.XLSX),
    PPT("PPT", DocType.PPTX),
    TXT("TXT", DocType.TXT);

    val title: String get() = label(titleEn)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SuiteHomeScreen(
    allDocuments: List<DocumentItem>,
    navTab: SuiteNavTab,
    onNavTab: (SuiteNavTab) -> Unit,
    onOpenIdCardScanner: () -> Unit,
    onEditText: (String) -> Unit,
    onPathMoved: (old: String, new: String?) -> Unit,
    recentPaths: List<String>,
    bookmarks: Set<String>,
    isLoading: Boolean,
    latestA4Doc: DocumentEntry?,
    a4Drafts: List<DocumentEntry>,
    outputDir: File,
    isPro: Boolean,
    isHindi: Boolean,
    adBanner: @Composable () -> Unit,
    onRefreshDocs: () -> Unit,
    onImportUris: (List<Uri>) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onOpenDocument: (DocumentItem) -> Unit,
    onEditInA4: (DocumentItem) -> Unit,
    onOpenPdfTextEditor: (String) -> Unit,
    onAddPdfText: (String) -> Unit,
    onOpenPdfMarkup: (String) -> Unit,
    onProAction: (ProFeature, () -> Unit) -> Unit,
    onOpenPdfPageManager: (String) -> Unit,
    onOpenScanner: () -> Unit,
    onNewA4Doc: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenA4Doc: (DocumentEntry) -> Unit,
    onRenameA4Doc: (DocumentEntry, String) -> Unit,
    onDeleteA4Doc: (DocumentEntry) -> Unit,
    onOpenPro: () -> Unit,
    onOpenSettings: () -> Unit,
    onOperationComplete: (title: String, path: String, origBytes: Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedNavTab = navTab
    var isWorking by remember { mutableStateOf(false) }
    var deleteDraftTarget by remember { mutableStateOf<DocumentEntry?>(null) }
    var sortOrder by remember { mutableStateOf(SortOrder.DATE_DESC) }
    var showSortMenu by remember { mutableStateOf(false) }

    var searchOverlayOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var multiSelectMode by remember { mutableStateOf(false) }
    val selectedPaths = remember { mutableStateListOf<String>() }

    BackHandler(enabled = !searchOverlayOpen && !multiSelectMode && navTab != SuiteNavTab.ALL) {
        onNavTab(SuiteNavTab.ALL)
    }
    BackHandler(enabled = searchOverlayOpen) {
        searchOverlayOpen = false
    }
    BackHandler(enabled = !searchOverlayOpen && multiSelectMode) {
        multiSelectMode = false
        selectedPaths.clear()
    }

    var actionSheetDoc by remember { mutableStateOf<DocumentItem?>(null) }
    var renameDocTarget by remember { mutableStateOf<DocumentItem?>(null) }
    var renameDocInput by remember { mutableStateOf("") }
    var deleteDocTarget by remember { mutableStateOf<DocumentItem?>(null) }
    var deleteBatch by remember { mutableStateOf<List<String>>(emptyList()) }

    var showCreateSheet by remember { mutableStateOf(false) }
    var showGalleryPicker by remember { mutableStateOf(false) }
    var composerOpen by rememberSaveable { mutableStateOf(false) }
    var showDraftsSheet by remember { mutableStateOf(false) }
    var renameDraftTarget by remember { mutableStateOf<DocumentEntry?>(null) }
    var renameDraftInput by remember { mutableStateOf("") }

    val documentMimeTypes = remember {
        arrayOf(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/msword",
            "application/vnd.ms-excel",
            "text/plain",
            "text/csv",
        )
    }
    val openDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) onImportUris(uris)
    }

    val categories = CategoryFilter.entries
    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
    val swipe = rememberSwipeSteps(categoryIndex, categories.size) { categoryIndex = it }
    val listState = rememberLazyListState()

    fun sortDocs(list: List<DocumentItem>): List<DocumentItem> = when (sortOrder) {
        SortOrder.DATE_DESC -> list.sortedByDescending { it.lastModified }
        SortOrder.NAME_ASC -> list.sortedBy { it.name.lowercase() }
        SortOrder.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
    }

    val docsByRecent = remember(allDocuments, recentPaths) {
        val byPath = allDocuments.associateBy { it.path }
        val ordered = recentPaths.mapNotNull { byPath[it] }
        ordered.ifEmpty { allDocuments.sortedByDescending { it.lastModified }.take(20) }
    }
    val docsBookmarked = remember(allDocuments, bookmarks, sortOrder) {
        sortDocs(allDocuments.filter { bookmarks.contains(it.path) || it.isBookmarked })
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            // At the top of Home the writing card and shortcuts already do this job.
            val pastShortcuts by remember { derivedStateOf { listState.firstVisibleItemIndex >= 3 } }
            AnimatedVisibility(
                visible = !multiSelectMode && selectedNavTab != SuiteNavTab.TOOLS && (selectedNavTab != SuiteNavTab.ALL || pastShortcuts),
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(120))
            ) {
                FloatingActionButton(
                    onClick = { showCreateSheet = true },
                    containerColor = BrandFill,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = tx("Create", "नया बनाएँ"))
                }
            }
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding()) {
                if (multiSelectMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tx("${selectedPaths.size} selected", "${selectedPaths.size} चुनी गईं"), fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    enabled = selectedPaths.isNotEmpty(),
                                    onClick = { shareMultipleFiles(context, selectedPaths.map { File(it) }) }
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(tx("Share", "शेयर करें"))
                                }
                                Button(
                                    enabled = selectedPaths.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandFill),
                                    onClick = {
                                        deleteBatch = selectedPaths.toList()
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                                    Spacer(Modifier.width(4.dp))
                                    Text(tx("Delete", "हटाएँ"), color = Color.White)
                                }
                            }
                        }
                    }
                } else {
                    HomeDock(
                        selected = selectedNavTab,
                        onSelect = { tab ->
                            if (tab == selectedNavTab && tab == SuiteNavTab.ALL) scope.launch { listState.animateScrollToItem(0) }
                            else onNavTab(tab)
                        },
                        onScan = onOpenScanner,
                    )
                }
                if (!isPro) adBanner()
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Fixed Top App Bar (single statusBarsPadding — no extra vertical gap)
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .heightIn(min = 60.dp)
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (multiSelectMode) {
                        IconButton(onClick = {
                            multiSelectMode = false
                            selectedPaths.clear()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = tx("Close Select", "चुनाव बंद करें"))
                        }
                        Text(tx("Select Files", "फ़ाइलें चुनें"), fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            val currentList = when (selectedNavTab) {
                                SuiteNavTab.RECENT -> docsByRecent
                                SuiteNavTab.BOOKMARKS -> docsBookmarked
                                else -> {
                                    val filterType = categories[categoryIndex].docType
                                    if (filterType == null) allDocuments else allDocuments.filter { it.type == filterType }
                                }
                            }
                            if (selectedPaths.size == currentList.size) {
                                selectedPaths.clear()
                            } else {
                                selectedPaths.clear()
                                selectedPaths.addAll(currentList.map { it.path })
                            }
                        }) {
                            Text(tx("Select All", "सभी चुनें"), color = Brand, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Text(
                            when (selectedNavTab) {
                                SuiteNavTab.ALL -> if (isHindi) "A4 पेपर टाइपिंग" else "A4 Paper Typing"
                                SuiteNavTab.RECENT -> tx("Recent", "हाल की फ़ाइलें")
                                SuiteNavTab.BOOKMARKS -> tx("Bookmarks", "बुकमार्क")
                                SuiteNavTab.TOOLS -> tx("Tools", "टूल्स")
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isPro) {
                            GetProButton(onOpenPro)
                        }
                        if (selectedNavTab != SuiteNavTab.ALL) IconButton(onClick = { searchOverlayOpen = true }) {
                            Icon(Icons.Default.Search, contentDescription = tx("Search", "खोजें"))
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, contentDescription = tx("Settings", "सेटिंग्स"))
                        }
                    }
                }
            }

            Column(Modifier.weight(1f).fillMaxWidth().easeInOn(selectedNavTab)) { when (selectedNavTab) {
                SuiteNavTab.TOOLS -> {
                    SuiteToolsScreen(
                        allDocuments = allDocuments,
                        outputDir = outputDir,
                        onOpenScanner = onOpenScanner,
                        onOpenIdCardScanner = onOpenIdCardScanner,
                        onOpenTextToPdf = { composerOpen = true },
                        onBlankPdf = onNewA4Doc,
                        onEditText = onEditText,
                        onEditPdf = onOpenPdfTextEditor,
                        onAddText = onAddPdfText,
                        onAnnotatePdf = onOpenPdfMarkup,
                        onProAction = onProAction,
                        onOpenPageManager = onOpenPdfPageManager,
                        onOperationComplete = onOperationComplete
                    )
                }
                SuiteNavTab.RECENT -> {
                    DocumentListPane(
                        docs = docsByRecent,
                        emptyTitle = tx("No recent files", "हाल की कोई फ़ाइल नहीं"),
                        emptySubtitle = tx("Documents you view or create will appear here.", "आपकी खोली या बनाई हुई फ़ाइलें यहाँ दिखेंगी।"),
                        isLoading = isLoading,
                        multiSelectMode = multiSelectMode,
                        selectedPaths = selectedPaths,
                        bookmarks = bookmarks,
                        onToggleSelect = { path ->
                            if (selectedPaths.contains(path)) selectedPaths.remove(path) else selectedPaths.add(path)
                        },
                        onLongPress = { path ->
                            multiSelectMode = true
                            if (!selectedPaths.contains(path)) selectedPaths.add(path)
                        },
                        onOpenDoc = onOpenDocument,
                        onMoreDoc = { actionSheetDoc = it },
                        onToggleBookmark = onToggleBookmark
                    )
                }
                SuiteNavTab.BOOKMARKS -> {
                    DocumentListPane(
                        docs = docsBookmarked,
                        emptyTitle = tx("No bookmarks", "कोई बुकमार्क नहीं"),
                        emptySubtitle = tx("Tap the bookmark icon on any document to pin it here.", "फ़ाइल के बुकमार्क निशान पर दबाएँ, वह यहाँ दिखेगी।"),
                        isLoading = isLoading,
                        multiSelectMode = multiSelectMode,
                        selectedPaths = selectedPaths,
                        bookmarks = bookmarks,
                        onToggleSelect = { path ->
                            if (selectedPaths.contains(path)) selectedPaths.remove(path) else selectedPaths.add(path)
                        },
                        onLongPress = { path ->
                            multiSelectMode = true
                            if (!selectedPaths.contains(path)) selectedPaths.add(path)
                        },
                        onOpenDoc = onOpenDocument,
                        onMoreDoc = { actionSheetDoc = it },
                        onToggleBookmark = onToggleBookmark
                    )
                }
                SuiteNavTab.ALL -> {
                    val filterType = categories[categoryIndex].docType
                    val shownDocs = remember(allDocuments, filterType, sortOrder) {
                        sortDocs(if (filterType == null) allDocuments else allDocuments.filter { it.type == filterType })
                    }
                    PullToRefreshBox(
                        isRefreshing = isLoading,
                        onRefresh = onRefreshDocs,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = 96.dp),
                            modifier = Modifier.fillMaxSize().then(swipe.area)
                        ) {
                            if (!multiSelectMode) {
                                item(key = "search", contentType = "search") {
                                    HomeSearchPill(Modifier.riseIn().padding(horizontal = 16.dp)) { searchOverlayOpen = true }
                                }
                                item(key = "write", contentType = "write") {
                                    Box(Modifier.riseIn(1).padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
                                        NewDocumentHero(
                                            onCreate = onNewA4Doc,
                                            latestDocument = latestA4Doc,
                                            onResumeDocument = onOpenA4Doc
                                        )
                                    }
                                }
                                item(key = "quick", contentType = "quick") {
                                    Row(
                                        modifier = Modifier.riseIn(2).fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        QuickAction(tx("Text to PDF", "टेक्स्ट से PDF"), Icons.Default.TextFields, Tone.BLUE, Modifier.weight(1f)) { composerOpen = true }
                                        QuickAction(tx("Photos to PDF", "फ़ोटो से PDF"), Icons.Default.PhotoLibrary, Tone.GREEN, Modifier.weight(1f)) { showGalleryPicker = true }
                                        QuickAction(tx("Open file", "फ़ाइल खोलें"), Icons.Default.FileOpen, Tone.ORANGE, Modifier.weight(1f)) { openDocLauncher.launch(documentMimeTypes) }
                                        QuickAction(tx("Templates", "टेम्पलेट"), Icons.Default.Dashboard, Tone.VIOLET, Modifier.weight(1f), onOpenTemplates)
                                    }
                                }
                                if (a4Drafts.isNotEmpty()) item(key = "drafts", contentType = "drafts") {
                                    Surface(
                                        onClick = { showDraftsSheet = true },
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.heightIn(min = 52.dp).padding(horizontal = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.EditNote, contentDescription = null, tint = Brand, modifier = Modifier.size(22.dp))
                                            Spacer(Modifier.width(12.dp))
                                            Text(
                                                tx("My typed documents", "मेरे लिखे दस्तावेज़"),
                                                style = MaterialTheme.typography.titleSmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text("${a4Drafts.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            stickyHeader(key = "filters", contentType = "filters") {
                                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.padding(top = 12.dp, bottom = 8.dp, end = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .horizontalScroll(rememberScrollState())
                                                .padding(start = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            categories.forEachIndexed { idx, cat ->
                                                val count = remember(allDocuments, cat) {
                                                    if (cat.docType == null) allDocuments.size
                                                    else allDocuments.count { it.type == cat.docType }
                                                }
                                                CategoryChip(cat.title, count, categoryIndex == idx) { categoryIndex = idx }
                                            }
                                        }
                                        Box {
                                            IconButton(onClick = { showSortMenu = true }) {
                                                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = tx("Sort", "क्रम"), modifier = Modifier.size(21.dp))
                                            }
                                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                                SortOrder.entries.forEach { order ->
                                                    DropdownMenuItem(
                                                        text = { Text(order.label) },
                                                        trailingIcon = {
                                                            if (sortOrder == order) Icon(Icons.Default.Check, contentDescription = null, tint = Brand)
                                                        },
                                                        onClick = {
                                                            sortOrder = order
                                                            showSortMenu = false
                                                        }
                                                    )
                                                }
                                                HorizontalDivider()
                                                DropdownMenuItem(
                                                    text = { Text(tx("Refresh", "ताज़ा करें")) },
                                                    trailingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                                    onClick = {
                                                        showSortMenu = false
                                                        onRefreshDocs()
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (shownDocs.isEmpty()) {
                                if (!isLoading) item(key = "empty", contentType = "empty") {
                                    EmptyFiles(
                                        title = if (filterType == null) tx("No files yet", "अभी कोई फ़ाइल नहीं") else tx("No ${filterType.label} files", "कोई ${filterType.label} फ़ाइल नहीं"),
                                        detail = tx("Write a page, scan a paper or open a file. It will be kept here.", "पेज लिखें, कागज़ स्कैन करें या फ़ाइल खोलें। वह यहाँ मिलेगी।"),
                                        modifier = swipe.content.fillMaxWidth().padding(horizontal = 32.dp, vertical = 36.dp)
                                    )
                                }
                            } else items(shownDocs, key = { it.path }, contentType = { "file" }) { doc ->
                                DocumentRowCard(
                                    doc = doc,
                                    isBookmarked = bookmarks.contains(doc.path) || doc.isBookmarked,
                                    multiSelectMode = multiSelectMode,
                                    isSelected = selectedPaths.contains(doc.path),
                                    onClick = {
                                        if (!multiSelectMode) onOpenDocument(doc)
                                        else if (!selectedPaths.remove(doc.path)) selectedPaths.add(doc.path)
                                    },
                                    onLongClick = {
                                        multiSelectMode = true
                                        if (!selectedPaths.contains(doc.path)) selectedPaths.add(doc.path)
                                    },
                                    onToggleBookmark = { onToggleBookmark(doc.path) },
                                    onMoreClick = { actionSheetDoc = doc },
                                    modifier = Modifier.animateItem().then(swipe.content).padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            } }
        }
    }

    // Full-screen Search Overlay (searches Device Docs + Saved A4 Drafts)
    AnimatedVisibility(
        visible = searchOverlayOpen,
        enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 4 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { -it / 4 }
    ) {
        val searchFocus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) { searchQuery = ""; runCatching { searchFocus.requestFocus(); keyboard?.show() } }
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                Surface(tonalElevation = 2.dp, color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { searchOverlayOpen = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tx("Close Search", "खोज बंद करें"))
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                cursorBrush = SolidColor(Brand),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                                textStyle = TextStyle(fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface),
                                modifier = Modifier.fillMaxSize().focusRequester(searchFocus)
                            ) { field ->
                                Box(Modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                                    if (searchQuery.isEmpty()) {
                                        Text(tx("Search your files", "अपनी फ़ाइलें खोजें"), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    field()
                                }
                            }
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = tx("Clear", "साफ़ करें"))
                            }
                        }
                    }
                }

                val q = searchQuery.trim()
                val matchedDrafts = remember(q, a4Drafts) {
                    if (q.isEmpty()) a4Drafts.take(5) else a4Drafts.filter { nameMatches(it.title, q) }
                }
                val matchedFiles = remember(q, allDocuments) {
                    if (q.isEmpty()) allDocuments.take(25) else allDocuments.filter { nameMatches(it.name, q) }
                }

                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (matchedDrafts.isNotEmpty()) {
                        item {
                            Text(tx("A4 Writing Drafts", "A4 ड्राफ़्ट"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Brand)
                        }
                        items(matchedDrafts, key = { "draft_${it.id}" }) { draft ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    searchOverlayOpen = false
                                    onOpenA4Doc(draft)
                                }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.EditNote, contentDescription = null, tint = Brand)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(draft.title.ifBlank { tx("Untitled Document", "नया दस्तावेज़") }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(tx("A4 Document • ${formatRelativeTime(draft.modifiedAt)}", "A4 दस्तावेज़ • ${formatRelativeTime(draft.modifiedAt)}"), fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(tx("Open", "खोलें"), color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    if (matchedFiles.isNotEmpty()) {
                        item {
                            Text(tx("Documents on Device", "फ़ोन की फ़ाइलें"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        items(matchedFiles, key = { it.path }) { doc ->
                            DocumentRowCard(
                                doc = doc,
                                isBookmarked = bookmarks.contains(doc.path) || doc.isBookmarked,
                                multiSelectMode = false,
                                isSelected = false,
                                onClick = {
                                    searchOverlayOpen = false
                                    onOpenDocument(doc)
                                },
                                onLongClick = {},
                                onToggleBookmark = { onToggleBookmark(doc.path) },
                                onMoreClick = { actionSheetDoc = doc }
                            )
                        }
                    }
                    if (matchedDrafts.isEmpty() && matchedFiles.isEmpty()) {
                        item {
                            Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(tx("Not in this app yet. It may be on your phone.", "इस ऐप में नहीं मिली। शायद फ़ोन में हो।"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedButton(onClick = { searchOverlayOpen = false; openDocLauncher.launch(documentMimeTypes) }) { Text(tx("Look on the phone", "फ़ोन में देखें")) }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create (+) Bottom Sheet — compact 2-column grid so every option fits without scrolling
    if (showCreateSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(tx("Create or Import", "नया बनाएँ या जोड़ें"), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CreateGridTile(Icons.Default.EditNote, tx("Write A4 Page", "A4 पेज लिखें"), tx("Type & format A4", "टाइप और फ़ॉर्मैट करें"), Tone.RED, Modifier.weight(1f)) {
                        showCreateSheet = false
                        onNewA4Doc()
                    }
                    CreateGridTile(Icons.Default.PhotoCamera, tx("Scan Document", "दस्तावेज़ स्कैन"), tx("Camera / OCR / QR", "कैमरा / OCR / QR"), Tone.TEAL, Modifier.weight(1f)) {
                        showCreateSheet = false
                        onOpenScanner()
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CreateGridTile(Icons.Default.PhotoLibrary, tx("Image to PDF", "फ़ोटो से PDF"), tx("Custom gallery", "गैलरी से चुनें"), Tone.GREEN, Modifier.weight(1f)) {
                        showCreateSheet = false
                        showGalleryPicker = true
                    }
                    CreateGridTile(Icons.Default.Description, tx("Text to PDF", "टेक्स्ट से PDF"), tx("Quick plain text", "सादा टेक्स्ट"), Tone.BLUE, Modifier.weight(1f)) {
                        showCreateSheet = false
                        composerOpen = true
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CreateGridTile(Icons.Default.Dashboard, tx("Templates", "टेम्पलेट"), tx("Letters, bills, resume", "पत्र, बिल, रेज़्यूमे"), Tone.VIOLET, Modifier.weight(1f)) {
                        showCreateSheet = false
                        onOpenTemplates()
                    }
                    CreateGridTile(Icons.Default.FileOpen, tx("Import files", "फ़ाइलें जोड़ें"), tx("PDF, Word, Excel, PowerPoint", "PDF, Word, Excel, PowerPoint"), Tone.ORANGE, Modifier.weight(1f)) {
                        showCreateSheet = false
                        openDocLauncher.launch(documentMimeTypes)
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    // Document 3-Dot Action Sheet — compact 2-column grid showing all actions at once
    actionSheetDoc?.let { doc ->
        ModalBottomSheet(
            onDismissRequest = { actionSheetDoc = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            val isBm = bookmarks.contains(doc.path) || doc.isBookmarked
            val actions = buildList {
                add(Triple(Icons.Default.Visibility, tx("Open", "खोलें"), {
                    actionSheetDoc = null
                    onOpenDocument(doc)
                }))
                if (doc.type == DocType.DOCX || doc.type == DocType.XLSX) {
                    add(Triple(Icons.Default.EditNote, tx("Edit in A4", "A4 में एडिट"), {
                        actionSheetDoc = null
                        onEditInA4(doc)
                    }))
                }
                if (doc.type == DocType.PDF) {
                    add(Triple(Icons.Default.Edit, tx("Edit Text", "टेक्स्ट एडिट"), {
                        actionSheetDoc = null
                        onOpenPdfTextEditor(doc.path)
                    }))
                    add(Triple(Icons.Default.ViewModule, tx("Pages", "पेज"), {
                        actionSheetDoc = null
                        onOpenPdfPageManager(doc.path)
                    }))
                }
                add(Triple(if (isBm) Icons.Default.BookmarkRemove else Icons.Default.BookmarkAdd, if (isBm) tx("Unbookmark", "बुकमार्क हटाएँ") else tx("Bookmark", "बुकमार्क"), {
                    actionSheetDoc = null
                    onToggleBookmark(doc.path)
                }))
                add(Triple(Icons.Default.Share, tx("Share", "शेयर करें"), {
                    actionSheetDoc = null
                    shareMultipleFiles(context, listOf(File(doc.path)))
                }))
                add(Triple(Icons.Default.DriveFileRenameOutline, tx("Rename", "नाम बदलें"), {
                    renameDocTarget = doc
                    renameDocInput = doc.name.substringBeforeLast('.', doc.name)
                    actionSheetDoc = null
                }))
                add(Triple(Icons.Default.DeleteOutline, tx("Delete", "हटाएँ"), {
                    deleteDocTarget = doc
                    actionSheetDoc = null
                }))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                    DocTypeBadge(doc.type)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(doc.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Formatter.formatShortFileSize(context, doc.sizeBytes), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                actions.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (ic, lbl, act) ->
                            val isDanger = lbl == tx("Delete", "हटाएँ")
                            CompactSheetActionButton(
                                icon = ic,
                                label = lbl,
                                tint = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                bgColor = if (isDanger) PdfRed.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.weight(1f),
                                onClick = act
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    // A4 Drafts Sheet
    if (showDraftsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDraftsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(tx("Saved A4 Writing Drafts (${a4Drafts.size})", "सहेजे गए A4 ड्राफ़्ट (${a4Drafts.size})"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(a4Drafts, key = { it.id }) { draft ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().clickable {
                                showDraftsSheet = false
                                onOpenA4Doc(draft)
                            }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = Brand)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(draft.title.ifBlank { tx("Untitled Document", "नया दस्तावेज़") }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(formatRelativeTime(draft.modifiedAt), fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = {
                                    renameDraftTarget = draft
                                    renameDraftInput = draft.title
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = tx("Rename Draft", "ड्राफ़्ट का नाम बदलें"), modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deleteDraftTarget = draft }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = tx("Delete Draft", "ड्राफ़्ट हटाएँ"), tint = PdfRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    deleteDraftTarget?.let { draft ->
        PremiumModalDialog(
            title = tx("Delete this document?", "यह दस्तावेज़ हटाएँ?"),
            subtitle = draft.title,
            icon = Icons.Default.DeleteForever,
            onDismiss = { deleteDraftTarget = null },
            confirmText = tx("Delete", "हटाएँ"),
            onConfirm = {
                onDeleteA4Doc(draft)
                deleteDraftTarget = null
            }
        ) {
            Text(tx("Your typed document will be removed. PDFs you already made are kept.", "टाइप किया हुआ दस्तावेज़ हट जाएगा। पहले बनाए गए PDF बने रहेंगे।"), fontSize = 13.sp)
        }
    }

    if (isWorking) {
        androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(26.dp), color = Brand, strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(tx("Creating your PDF…", "आपका PDF बन रहा है…"))
                }
            }
        }
    }

    renameDraftTarget?.let { draft ->
        PremiumModalDialog(
            title = tx("Rename A4 Draft", "ड्राफ़्ट का नाम बदलें"),
            icon = Icons.Default.Edit,
            onDismiss = { renameDraftTarget = null },
            confirmText = tx("Rename", "नाम बदलें"),
            confirmEnabled = renameDraftInput.isNotBlank(),
            onConfirm = {
                onRenameA4Doc(draft, renameDraftInput.trim())
                renameDraftTarget = null
            }
        ) {
            PremiumInputField(value = renameDraftInput, onValueChange = { renameDraftInput = it }, label = tx("Document title", "दस्तावेज़ का नाम"))
        }
    }

    renameDocTarget?.let { doc ->
        PremiumModalDialog(
            title = tx("Rename File", "फ़ाइल का नाम बदलें"),
            subtitle = doc.name,
            icon = Icons.Default.DriveFileRenameOutline,
            onDismiss = { renameDocTarget = null },
            confirmText = tx("Rename", "नाम बदलें"),
            confirmEnabled = renameDocInput.isNotBlank(),
            onConfirm = {
                val src = File(doc.path)
                val cleanInput = renameDocInput.trim().replace(Regex("[\\p{Cntrl}\\\\/:*?\"<>|]+"), "_")
                val meta = if (src.parentFile?.name == "imported-pdfs") {
                    File(src.parentFile, "${src.nameWithoutExtension}.json").takeIf { it.exists() }
                } else null
                if (meta != null) {
                    val updated = runCatching {
                        val json = org.json.JSONObject(meta.readText())
                        json.put("title", cleanInput)
                        val atomic = android.util.AtomicFile(meta)
                        val stream = atomic.startWrite()
                        try {
                            stream.write(json.toString().toByteArray(Charsets.UTF_8))
                            atomic.finishWrite(stream)
                        } catch (error: Exception) {
                            atomic.failWrite(stream)
                            throw error
                        }
                        true
                    }.getOrDefault(false)
                    if (updated) {
                        onRefreshDocs()
                        Toast.makeText(context, tx("Renamed to $cleanInput.${src.extension}", "नया नाम: $cleanInput.${src.extension}"), Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, tx("Unable to rename this document", "नाम नहीं बदल सका"), Toast.LENGTH_SHORT).show()
                    }
                } else {
                    val dst = File(src.parentFile, "$cleanInput.${src.extension}")
                    if (src != dst) {
                        scope.launch {
                            val message = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                try {
                                    if (dst.parentFile != src.parentFile) throw java.io.IOException("Invalid file name")
                                    java.nio.file.Files.move(src.toPath(), dst.toPath())
                                    null
                                } catch (_: java.nio.file.FileAlreadyExistsException) {
                                    tx("A file with that name already exists.", "इस नाम की फ़ाइल पहले से है।")
                                } catch (_: java.io.IOException) {
                                    tx("Could not rename this file.", "नाम नहीं बदल सका।")
                                }
                            }
                            if (message == null) {
                                onPathMoved(src.absolutePath, dst.absolutePath)
                                onRefreshDocs()
                            }
                            Toast.makeText(context, message ?: tx("Renamed to ${dst.name}", "नया नाम: ${dst.name}"), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                renameDocTarget = null
            }
        ) {
            PremiumInputField(value = renameDocInput, onValueChange = { renameDocInput = it }, label = tx("New file name", "नया नाम"))
        }
    }

    if (deleteBatch.isNotEmpty()) {
        val paths = deleteBatch
        PremiumModalDialog(
            title = tx("Delete selected files?", "चुनी हुई फ़ाइलें हटाएँ?"),
            subtitle = tx("${paths.size} selected", "${paths.size} चुनी गईं"),
            icon = Icons.Default.DeleteForever,
            onDismiss = { deleteBatch = emptyList() },
            confirmText = tx("Delete", "हटाएँ"),
            onConfirm = {
                deleteBatch = emptyList()
                scope.launch {
                    val deleted = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        paths.count { deleteDocumentFile(File(it)) }
                    }
                    paths.filter { !File(it).exists() }.forEach { onPathMoved(it, null) }
                    selectedPaths.clear()
                    multiSelectMode = false
                    onRefreshDocs()
                    Toast.makeText(context, tx("Deleted $deleted of ${paths.size} files", "${paths.size} में से $deleted फ़ाइलें हटाई गईं"), Toast.LENGTH_SHORT).show()
                }
            }
        ) {
            Text(tx("The selected copies will be permanently removed from this library.", "चुनी हुई फ़ाइलें इस ऐप से हमेशा के लिए हट जाएँगी।"), fontSize = 13.sp)
        }
    }
    deleteDocTarget?.let { doc ->
        PremiumModalDialog(
            title = tx("Delete File?", "फ़ाइल हटाएँ?"),
            subtitle = doc.name,
            icon = Icons.Default.DeleteForever,
            onDismiss = { deleteDocTarget = null },
            confirmText = tx("Delete", "हटाएँ"),
            onConfirm = {
                if (deleteDocumentFile(File(doc.path))) {
                    onPathMoved(doc.path, null)
                    onRefreshDocs()
                    Toast.makeText(context, tx("Deleted ${doc.name}", "${doc.name} हटाई गई"), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, tx("Unable to delete this file", "फ़ाइल नहीं हट सकी"), Toast.LENGTH_SHORT).show()
                }
                deleteDocTarget = null
            }
        ) {
            Text(tx("This permanently removes the selected copy from the app library.", "यह फ़ाइल इस ऐप से हमेशा के लिए हट जाएगी।"), fontSize = 13.sp)
        }
    }

    if (showGalleryPicker) {
        SelectPhotos(
            multiSelect = true,
            onDismiss = { showGalleryPicker = false },
            onConfirmFiles = { files ->
                showGalleryPicker = false
                if (files.isNotEmpty()) {
                    scope.launch {
                        isWorking = true
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                        val out = File(outputDir, "Images_$stamp.pdf")
                        val totalOrig = files.sumOf { it.length() }
                        com.a4sizepaper.typing.texttopdf.scannerpdf.runTask {
                            try { PdfToolkitEngine.imagesToPdf(files, out) }
                            finally { files.forEach { it.delete() }; isWorking = false }
                        }
                            .onSuccess { res ->
                                onRefreshDocs()
                                onOperationComplete(tx("Images to PDF", "फ़ोटो से PDF"), res.absolutePath, totalOrig)
                            }
                            .onFailure { Toast.makeText(context, problem(it), Toast.LENGTH_SHORT).show() }
                    }
                }
            }
        )
    }

    TextToPdfComposer(
        visible = composerOpen,
        onDismiss = { composerOpen = false },
        onOpenEditor = { text ->
            composerOpen = false
            onEditText(text)
        },
        onCreated = { file ->
            composerOpen = false
            onRefreshDocs()
            onOperationComplete(tx("Text to PDF", "टेक्स्ट से PDF"), file.absolutePath, -1L)
        },
    )
}

@Composable
private fun EmptyFiles(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(64.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Brand, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun HomeSearchPill(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.heightIn(min = 50.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                tx("Search your files", "अपनी फ़ाइलें खोजें"),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Gold, says what it does, and catches the light once when the home screen opens. */
@Composable
private fun GetProButton(onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).pressable(onClick).semantics { role = Role.Button }, contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .clip(CircleShape)
                .background(Gold.brush)
                .shineOnce(every = 6_000)
                .padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = Gold.onGold, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(5.dp))
            Text(tx("Get Pro", "Pro लें"), color = Gold.onGold, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun QuickAction(title: String, icon: ImageVector, tone: Tone, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.pressable(onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ToneTile(icon, tone, 56.dp)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CategoryChip(title: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (selected) scheme.onBackground else scheme.surface, tween(160), label = "chipFill")
    val ink by animateColorAsState(if (selected) scheme.background else scheme.onSurface, tween(160), label = "chipInk")
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.showWhenChosen(selected),
        color = fill,
        contentColor = ink,
        shape = CircleShape,
        border = if (selected) null else BorderStroke(1.dp, scheme.outlineVariant)
    ) {
        Text(
            if (count > 0) "$title  $count" else title,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun HomeDock(selected: SuiteNavTab, onSelect: (SuiteNavTab) -> Unit, onScan: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().height(66.dp), verticalAlignment = Alignment.CenterVertically) {
                BottomDockTabItem(SuiteNavTab.ALL, Icons.Default.Home, selected == SuiteNavTab.ALL) { onSelect(SuiteNavTab.ALL) }
                BottomDockTabItem(SuiteNavTab.RECENT, Icons.Default.History, selected == SuiteNavTab.RECENT) { onSelect(SuiteNavTab.RECENT) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.pressable(onScan).size(width = 58.dp, height = 48.dp).background(brandBrush, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = tx("Scan", "स्कैन"), tint = Color.White, modifier = Modifier.size(25.dp))
                    }
                }
                BottomDockTabItem(SuiteNavTab.BOOKMARKS, Icons.Default.Bookmark, selected == SuiteNavTab.BOOKMARKS) { onSelect(SuiteNavTab.BOOKMARKS) }
                BottomDockTabItem(SuiteNavTab.TOOLS, Icons.Default.GridView, selected == SuiteNavTab.TOOLS) { onSelect(SuiteNavTab.TOOLS) }
            }
        }
    }
}

@Composable
private fun DocumentListPane(
    docs: List<DocumentItem>,
    emptyTitle: String,
    emptySubtitle: String,
    isLoading: Boolean,
    multiSelectMode: Boolean,
    selectedPaths: List<String>,
    bookmarks: Set<String>,
    onToggleSelect: (String) -> Unit,
    onLongPress: (String) -> Unit,
    onOpenDoc: (DocumentItem) -> Unit,
    onMoreDoc: (DocumentItem) -> Unit,
    onToggleBookmark: (String) -> Unit
) {
    when {
        isLoading && docs.isEmpty() -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Brand)
            }
        }
        docs.isEmpty() -> {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                EmptyFiles(emptyTitle, emptySubtitle)
            }
        }
        else -> {
            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 90.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(docs, key = { it.path }) { doc ->
                    DocumentRowCard(
                        doc = doc,
                        isBookmarked = bookmarks.contains(doc.path) || doc.isBookmarked,
                        multiSelectMode = multiSelectMode,
                        isSelected = selectedPaths.contains(doc.path),
                        onClick = {
                            if (multiSelectMode) onToggleSelect(doc.path) else onOpenDoc(doc)
                        },
                        onLongClick = { onLongPress(doc.path) },
                        onToggleBookmark = { onToggleBookmark(doc.path) },
                        onMoreClick = { onMoreDoc(doc) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DocumentRowCard(
    doc: DocumentItem,
    isBookmarked: Boolean,
    multiSelectMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Surface(
        color = if (isSelected) Brand.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) Brand else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (multiSelectMode) {
                Checkbox(checked = isSelected, onCheckedChange = { onClick() })
                Spacer(Modifier.width(4.dp))
            } else {
                DocTypeBadge(doc.type)
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(doc.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                val sizeStr = Formatter.formatShortFileSize(context, doc.sizeBytes)
                val dateStr = remember(doc.lastModified, isHindiDates()) {
                    SimpleDateFormat("dd MMM yyyy", shownLocale()).format(Date(doc.lastModified))
                }
                Text(
                    "$dateStr • $sizeStr",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!multiSelectMode) {
                val pop by animateFloatAsState(if (isBookmarked) 1.2f else 1f, spring(0.35f, 600f), label = "bookmark")
                IconButton(onClick = onToggleBookmark, modifier = Modifier.size(42.dp)) {
                    Icon(
                        if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = tx("Bookmark", "बुकमार्क"),
                        tint = if (isBookmarked) Brand else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp).graphicsLayer { scaleX = pop; scaleY = pop }
                    )
                }
                IconButton(onClick = onMoreClick, modifier = Modifier.size(42.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = tx("More", "और"), modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

@Composable
private fun DocTypeBadge(type: DocType) {
    val tone = when (type) {
        DocType.PDF -> Tone.RED
        DocType.DOCX -> Tone.BLUE
        DocType.XLSX -> Tone.GREEN
        DocType.PPTX -> Tone.ORANGE
        DocType.TXT -> Tone.SLATE
    }
    val icon = when (type) {
        DocType.PDF -> Icons.Default.PictureAsPdf
        DocType.DOCX -> Icons.Default.Description
        DocType.XLSX -> Icons.Default.TableChart
        DocType.PPTX -> Icons.Default.Slideshow
        DocType.TXT -> Icons.Default.TextSnippet
    }
    ToneTile(icon, tone, 42.dp, type.label)
}

@Composable
private fun RowScope.BottomDockTabItem(
    tab: SuiteNavTab,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ink by animateColorAsState(if (selected) Brand else MaterialTheme.colorScheme.onSurfaceVariant, tween(200), label = "dockInk")
    val pill by animateFloatAsState(if (selected) 1f else 0f, spring(0.65f, 500f), label = "dockPill")
    val pillColor = MaterialTheme.colorScheme.primaryContainer
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .selectable(selected, role = Role.Tab, onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = tab.title,
            tint = ink,
            modifier = Modifier
                .drawBehind {
                    // The highlight grows from the middle of the icon.
                    val wide = 52.dp.toPx() * pill
                    drawRoundRect(
                        pillColor.copy(alpha = pill.coerceIn(0f, 1f)),
                        Offset((size.width - wide) / 2, -4.dp.toPx()), Size(wide.coerceAtLeast(0f), size.height + 8.dp.toPx()),
                        CornerRadius(15.dp.toPx())
                    )
                }
                .size(22.dp)
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = tab.title,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = ink,
            maxLines = 1
        )
    }
}

@Composable
private fun CreateGridTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Tone,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            ToneTile(icon, tint, 36.dp)
            Spacer(Modifier.width(9.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun CompactSheetActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    bgColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(9.dp))
            Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun deleteDocumentFile(target: File): Boolean {
    if (!target.delete()) return false
    if (target.parentFile?.name == "imported-pdfs") {
        File(target.parentFile, "${target.nameWithoutExtension}.json").delete()
    }
    return true
}

private fun formatRelativeTime(ts: Long): String {
    return SimpleDateFormat("dd MMM, hh:mm a", shownLocale()).format(Date(ts))
}

private fun isHindiDates() = com.a4sizepaper.typing.texttopdf.scannerpdf.SuiteLanguage.hindi

/** Dates people read follow the app language; file name stamps stay in Locale.US. */
private fun shownLocale(): Locale = if (isHindiDates()) Locale("hi", "IN") else Locale.US

private fun shareMultipleFiles(context: Context, files: List<File>) {
    val valid = files.filter { it.exists() }
    if (valid.isEmpty()) return
    runCatching {
        val uris = valid.map { FileProvider.getUriForFile(context, "${context.packageName}.files", it) }
        val single = when (valid.first().extension.lowercase()) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "csv" -> "text/csv"
            "txt" -> "text/plain"
            else -> "*/*"
        }
        val sharedType = if (valid.all { it.extension.equals(valid.first().extension, true) }) single else "*/*"
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = sharedType
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = sharedType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, tx("Share", "शेयर करें")))
    }.onFailure {
        Toast.makeText(context, problem(it), Toast.LENGTH_SHORT).show()
    }
}

/** Every word typed must be in the name, in any order; "rent agreement" finds "Rent_Agreement-2.pdf". */
internal fun nameMatches(name: String, query: String): Boolean {
    fun plain(text: String) = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKC).lowercase().replace(Regex("[_\\-.()\\s]+"), " ").trim()
    val target = plain(name)
    return plain(query).split(' ').all { it in target }
}

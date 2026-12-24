package com.a4sizepaper.typing.texttopdf.ui

import com.a4sizepaper.typing.texttopdf.scannerpdf.data.DeviceDocRepository
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocType
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocumentItem
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.SuiteNavTab
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuiteHomeScreen
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuiteOfficeViewerScreen
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuitePdfPageManagerScreen
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuitePdfViewerScreen
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuiteScannerOcrScreen
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuiteToolResultScreen
import java.io.File

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.a4sizepaper.typing.texttopdf.BuildConfig
import com.a4sizepaper.typing.texttopdf.ads.AdBanner
import com.a4sizepaper.typing.texttopdf.ads.AdsController
import com.a4sizepaper.typing.texttopdf.billing.BillingController
import com.a4sizepaper.typing.texttopdf.billing.ProFeature
import com.a4sizepaper.typing.texttopdf.data.*
import com.a4sizepaper.typing.texttopdf.domain.*
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LekhakApp(model: MainViewModel, ads: AdsController, billing: BillingController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val adsState by ads.state.collectAsStateWithLifecycle()
    val billingState by billing.state.collectAsStateWithLifecycle()
    val isPro = billingState.isPro
    val prefs by model.prefs.collectAsStateWithLifecycle()
    val ready by model.recovered.collectAsStateWithLifecycle()
    val p = prefs
    if (p == null || !ready) {
        LekhakTheme("light", "en") {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }
        return
    }
    LaunchedEffect(billing, lifecycle) {
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        billing.start()
    }
    LaunchedEffect(ads, billingState.isPro, lifecycle) {
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        val activity = context as? android.app.Activity
        ads.setProActive(billingState.isPro, activity)
        if (!billingState.isPro && activity != null) {
            ads.start(activity)
        }
    }
    SideEffect { com.a4sizepaper.typing.texttopdf.scannerpdf.SuiteLanguage.hindi = p.language == "hi" }
    CompositionLocalProvider(LocalDocumentPreview provides model::previewParagraphs) {
        LekhakTheme(p.theme, p.language) {
            val docs by model.documents.collectAsStateWithLifecycle()
            val current by model.current.collectAsStateWithLifecycle()
            val error by model.error.collectAsStateWithLifecycle()
            val pdf by model.pdf.collectAsStateWithLifecycle()
            val exporting by model.exporting.collectAsStateWithLifecycle()
            val importing by model.importing.collectAsStateWithLifecycle()
            val importNotice by model.importNotice.collectAsStateWithLifecycle()
            val pendingImport by model.pendingImport.collectAsStateWithLifecycle()
            val sharedPhotos by model.pendingSharedPhotos.collectAsStateWithLifecycle()
            val importLabel by model.importLabel.collectAsStateWithLifecycle()
            val importedPdfs by model.importedPdfs.collectAsStateWithLifecycle()
            val viewingImportedPdf by model.viewingImportedPdf.collectAsStateWithLifecycle()
            var tab by rememberSaveable { mutableStateOf("home") }
            var screen by rememberSaveable { mutableStateOf("main") }
            val suiteRepo = remember(context) { DeviceDocRepository(context) }
            var suiteDocs by remember { mutableStateOf<List<DocumentItem>>(emptyList()) }
            var suiteLoading by remember { mutableStateOf(false) }
            val suiteBookmarks by suiteRepo.bookmarksFlow.collectAsStateWithLifecycle(initialValue = emptySet())
            val suiteRecents by suiteRepo.recentPathsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
            val suiteScope = rememberCoroutineScope()
            fun refreshSuiteDocs() {
                suiteScope.launch {
                    suiteLoading = true
                    suiteDocs = suiteRepo.scanDocuments()
                    suiteLoading = false
                }
            }
            LaunchedEffect(p.onboarded, screen) {
                if (p.onboarded && screen == "main") refreshSuiteDocs()
            }
            var suiteViewerPath by rememberSaveable { mutableStateOf<String?>(null) }
            var suiteViewerTitle by rememberSaveable { mutableStateOf<String?>(null) }
            var suiteViewerEditMode by rememberSaveable { mutableStateOf(false) }
            var suiteOfficePath by rememberSaveable { mutableStateOf<String?>(null) }
            var suiteTextPath by rememberSaveable { mutableStateOf<String?>(null) }
            var suitePageMgrPath by rememberSaveable { mutableStateOf<String?>(null) }
            var suitePageMgrReturn by rememberSaveable { mutableStateOf("main") }
            var suiteNavTab by rememberSaveable { mutableStateOf(SuiteNavTab.ALL) }
            var suiteScanIdCard by rememberSaveable { mutableStateOf(false) }
            var suiteResultTitle by rememberSaveable { mutableStateOf("") }
            var suiteResultPath by rememberSaveable { mutableStateOf<String?>(null) }
            var suiteResultOrigBytes by rememberSaveable { mutableStateOf(-1L) }
            var suiteScannerInitialFiles by remember { mutableStateOf<List<File>>(emptyList()) }
            val externalDocReq by model.externalDocRequest.collectAsStateWithLifecycle()
            val sharedScannerFiles by model.sharedScannerImages.collectAsStateWithLifecycle()
            var approvedExternal by remember { mutableStateOf<Long?>(null) }
            var suiteViewerSession by remember { mutableIntStateOf(0) }
            val externalRequest = externalDocReq?.id ?: pendingImport?.takeIf { it.external }?.id
            // The scanner and page manager hold unsaved pages too, and nothing keeps those for later.
            val leavesUnsavedPages = screen == "suite_scanner" || screen == "suite_page_manager" || screen == "suite_text"
            val confirmExternal = p.onboarded && ((screen == "editor" && current != null) || leavesUnsavedPages) &&
                externalRequest != null && externalRequest != approvedExternal
            fun dismissExternal() {
                externalDocReq?.let { model.clearExternalDocRequest(it.id) }
                    ?: pendingImport?.takeIf { it.external }?.let { model.pendingImport.compareAndSet(it, null) }
            }
            if (confirmExternal) {
                SoftDialog(
                    onDismissRequest = ::dismissExternal,
                    title = { Text(tr("Open another document?", "दूसरा दस्तावेज़ खोलें?")) },
                    text = {
                        Text(
                            if (leavesUnsavedPages) tr("Pages you have not saved here will be lost.", "यहाँ जो पेज सेव नहीं हुए हैं, वे हट जाएँगे।")
                            else tr("Save your current edits before opening the file.", "नई फ़ाइल खोलने से पहले मौजूदा बदलाव सेव करें।")
                        )
                    },
                    confirmButton = {
                        DialogConfirm(onClick = { approvedExternal = externalRequest }) {
                            Text(if (leavesUnsavedPages) tr("Open", "खोलें") else tr("Save and open", "सेव करके खोलें"))
                        }
                    },
                    dismissButton = {
                        DialogCancel(onClick = ::dismissExternal) { Text(if (leavesUnsavedPages) tr("Stay here", "यहीं रहें") else tr("Keep editing", "लिखना जारी रखें")) }
                    },
                )
            }
            val externalSaveError = tr(
                "Your current changes could not be saved. Try saving again before opening another file.",
                "मौजूदा बदलाव सेव नहीं हुए। दूसरी फ़ाइल खोलने से पहले फिर से सेव करें।",
            )
            suspend fun flushBeforeExternalOpen(): Boolean {
                try {
                    model.flush()
                    return true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    model.error.value = externalSaveError
                    return false
                }
            }
            var openingFile by remember { mutableStateOf(false) }
            suspend fun openingAd() {
                val activity = context as? android.app.Activity
                if (isPro || activity == null) return
                openingFile = true
                try {
                    ads.showWhileOpening(activity)
                } finally {
                    openingFile = false
                }
            }
            if (openingFile) androidx.compose.ui.window.Dialog({}, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxSize(), color = AppTheme.colors.bg) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = AppTheme.colors.accent)
                        Spacer(Modifier.height(16.dp))
                        Text(tr("Opening your file…", "आपकी फ़ाइल खुल रही है…"), color = AppTheme.colors.ink)
                    }
                }
            }
            val atHome = androidx.compose.runtime.rememberUpdatedState(p.onboarded && !isPro && screen == "main" && externalDocReq == null && pendingImport == null)
            androidx.compose.runtime.DisposableEffect(ads, lifecycle, context) {
                var leftAt = 0L
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP) leftAt = android.os.SystemClock.elapsedRealtime()
                    // A trip to the file picker, share sheet or Google Play is not "coming back to the app".
                    if (event == Lifecycle.Event.ON_RESUME && leftAt > 0L) {
                        val away = android.os.SystemClock.elapsedRealtime() - leftAt
                        leftAt = 0L
                        if (away > 60_000L && atHome.value) (context as? android.app.Activity)?.let { ads.showOnReturn(it) }
                    }
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }
            LaunchedEffect(externalDocReq, p.onboarded, approvedExternal) {
                val req = externalDocReq ?: return@LaunchedEffect
                if (!p.onboarded || confirmExternal) return@LaunchedEffect
                if (screen == "editor" && !flushBeforeExternalOpen()) {
                    model.clearExternalDocRequest(req.id)
                    return@LaunchedEffect
                }
                openingAd()
                val result = suiteRepo.importUriDetailed(req.uri)
                result.onSuccess { item ->
                    refreshSuiteDocs()
                    suiteRepo.recordRecent(item.path)
                    if (item.type == DocType.PDF) {
                        suiteViewerPath = item.path
                        suiteViewerTitle = item.name
                        suiteViewerEditMode = false
                        // Marks, search and position belong to the file that was open before.
                        suiteViewerSession++
                        screen = "suite_viewer"
                    } else {
                        suiteOfficePath = item.path
                        screen = "suite_office"
                    }
                }.onFailure { err ->
                    model.error.value =
                        if (p.language == "hi") "यह फ़ाइल नहीं खुल सकी। फ़ाइल खराब है या इस तरह की फ़ाइल समर्थित नहीं है।"
                        else "Could not open this file: ${err.message ?: "unsupported format"}"
                }
                model.clearExternalDocRequest(req.id)
            }
            LaunchedEffect(sharedScannerFiles, p.onboarded) {
                if (p.onboarded && sharedScannerFiles.isNotEmpty()) {
                    suiteScannerInitialFiles = sharedScannerFiles
                    model.clearSharedScannerImages()
                    screen = "suite_scanner"
                }
            }
            var proPaywallFeature by remember { mutableStateOf<ProFeature?>(null) }
            var pendingProAction by remember { mutableStateOf<(() -> Unit)?>(null) }
            // One rewarded ad opens one Pro feature for a while; Pro removes both the limit and the ads.
            val rewardPasses = remember { mutableStateMapOf<ProFeature, Long>() }
            fun hasAccess(feature: ProFeature): Boolean =
                billing.state.value.isPro ||
                    (rewardPasses[feature] ?: 0L) > android.os.SystemClock.elapsedRealtime()
            fun openProPaywall(feature: ProFeature, onUnlocked: (() -> Unit)? = null) {
                billing.clearStatus()
                if (feature != ProFeature.AD_FREE) ads.preloadRewarded()
                pendingProAction = onUnlocked
                proPaywallFeature = feature
            }
            fun requirePro(feature: ProFeature, action: () -> Unit) {
                if (hasAccess(feature)) action() else openProPaywall(feature, action)
            }
            fun editPdfTextCopy(path: String) = requirePro(ProFeature.EDIT_PDF) {
                model.editPdfText(File(path)) { screen = "editor" }
            }
            fun openSuitePageManager(path: String) = requirePro(ProFeature.PDF_TOOLS) {
                suitePageMgrPath = path
                if (screen != "suite_page_manager") suitePageMgrReturn = screen
                screen = "suite_page_manager"
            }
            fun openSuiteMarkup(path: String) = requirePro(ProFeature.ANNOTATE_PDF) {
                suiteViewerPath = path
                suiteViewerTitle = suiteDocs.firstOrNull { it.path == path }?.name ?: File(path).name
                suiteViewerEditMode = true
                screen = "suite_viewer"
            }
            LaunchedEffect(isPro) {
                if (isPro && proPaywallFeature != null) {
                    proPaywallFeature = null
                    val pending = pendingProAction
                    pendingProAction = null
                    pending?.invoke()
                }
            }
            val currentMainScreen = rememberUpdatedState(p.onboarded && screen == "main")
            androidx.compose.runtime.DisposableEffect(lifecycle, context) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME && currentMainScreen.value) refreshSuiteDocs()
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }
            var selectedTemplate by rememberSaveable { mutableStateOf<String?>(null) }
            var search by rememberSaveable { mutableStateOf("") }
            var templateCategory by rememberSaveable { mutableStateOf<String?>(null) }
            val homeListState = rememberLazyListState()
            var homeSearchVisible by rememberSaveable { mutableStateOf(false) }
            val homeSearchFocus = remember { FocusRequester() }
            val homeKeyboard = LocalSoftwareKeyboardController.current
            val homeFocusManager = LocalFocusManager.current
            val pullThreshold = with(LocalDensity.current) { 72.dp.toPx() }
            val searchPull = remember { floatArrayOf(0f) }
            fun closeHomeSearch() {
                homeSearchVisible = false
                search = ""
                searchPull[0] = 0f
                homeFocusManager.clearFocus()
                homeKeyboard?.hide()
            }
            val homeSearchPull = remember(homeListState, pullThreshold) {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (source != NestedScrollSource.UserInput) return Offset.Zero
                        if (tab != "home") {
                            searchPull[0] = 0f
                            return Offset.Zero
                        }
                        if (homeSearchVisible) {
                            if (available.y < 0f) {
                                searchPull[0] += available.y
                                if (searchPull[0] <= -pullThreshold * .65f) closeHomeSearch()
                            } else {
                                searchPull[0] = 0f
                            }
                            return Offset.Zero
                        }
                        if (available.y <= 0f || homeListState.canScrollBackward) {
                            searchPull[0] = 0f
                            return Offset.Zero
                        }
                        // Observe the finger before LazyColumn's edge stretch consumes the pull.
                        // Consume only downward movement at the top; ordinary scrolling is untouched.
                        searchPull[0] += available.y
                        if (searchPull[0] >= pullThreshold) {
                            homeSearchVisible = true
                            searchPull[0] = 0f
                        }
                        return Offset(0f, available.y)
                    }

                    override suspend fun onPreFling(available: Velocity): Velocity {
                        searchPull[0] = 0f
                        return Velocity.Zero
                    }

                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                        searchPull[0] = 0f
                        return Velocity.Zero
                    }
                }
            }
            LaunchedEffect(homeSearchVisible, tab) {
                if (homeSearchVisible && tab == "home") {
                    // Finish the header transition before the IME changes the viewport.
                    kotlinx.coroutines.delay(220)
                    homeSearchFocus.requestFocus()
                    homeKeyboard?.show()
                }
                if (tab != "home") homeSearchVisible = false
            }
            var confirmHomeExit by rememberSaveable { mutableStateOf(false) }
            val homeActivity = context as? android.app.Activity
            BackHandler(enabled = p.onboarded && screen == "main" && tab == "home" && homeActivity != null) {
                if (homeSearchVisible) closeHomeSearch()
                else confirmHomeExit = true
            }
            if (confirmHomeExit && p.onboarded && screen == "main" && tab == "home") {
                SoftDialog(
                    onDismissRequest = { confirmHomeExit = false },
                    title = { Text(tr("Exit A4 Paper Typing?", "A4 Paper Typing से बाहर निकलें?")) },
                    text = if (isPro) null else {
                        { com.a4sizepaper.typing.texttopdf.ads.ExitNativeAd(ads) }
                    },
                    confirmButton = {
                        DialogConfirm(onClick = {
                            confirmHomeExit = false
                            homeActivity?.finish()
                        }) { Text(tr("Exit", "बाहर निकलें")) }
                    },
                    dismissButton = {
                        DialogCancel(onClick = { confirmHomeExit = false }) {
                            Text(tr("Stay", "यहीं रहें"))
                        }
                    },
                )
            }

            val settingsListState = rememberLazyListState()
            val librarySnackbar = remember { SnackbarHostState() }
            val pendingLibraryDeletes = remember { mutableStateListOf<String>() }
            val libraryScope = rememberCoroutineScope()
            val removedMessage = tr("Document removed", "दस्तावेज़ हटाया गया")
            val undoLabel = tr("Undo", "पूर्ववत करें")
            val homeScope = rememberCoroutineScope()
            var searchPopup by rememberSaveable { mutableStateOf(false) }
            var homeUpdates by rememberSaveable { mutableStateOf(false) }
            var homeUnread by rememberSaveable { mutableStateOf(true) }
            var rename by remember { mutableStateOf<DocumentEntry?>(null) }
            var delete by remember { mutableStateOf<DocumentEntry?>(null) }
            var pageSetup by remember { mutableStateOf(false) }
            var defaultsSetup by remember { mutableStateOf(false) }
            var defaultViewerPrompt by rememberSaveable { mutableStateOf(false) }
            val viewerPromptPrefs = remember(context) {
                context.getSharedPreferences("viewer_prompt", android.content.Context.MODE_PRIVATE)
            }
            fun offerDefaultViewerPrompt(external: Boolean) {
                if (external && !viewerPromptPrefs.getBoolean("shown", false)) {
                    viewerPromptPrefs.edit().putBoolean("shown", true).apply()
                    defaultViewerPrompt = true
                }
            }
            var defaultViewerHelp by rememberSaveable { mutableStateOf(false) }
            var info by remember { mutableStateOf<String?>(null) }
            var importedEditorId by rememberSaveable { mutableStateOf<String?>(null) }
            var editorReview by
                rememberSaveable(current?.id) { mutableStateOf(model.importNotice.value != null) }
            var pdfAction by rememberSaveable { mutableStateOf<String?>(null) }
            var awaitingPdf by rememberSaveable { mutableStateOf(false) }
            var completedPdfPath by rememberSaveable { mutableStateOf<String?>(null) }
            var externalPdfPath by rememberSaveable { mutableStateOf<String?>(null) }
            var pdfReturnScreen by rememberSaveable { mutableStateOf("main") }
            var pdfPagesDialog by remember { mutableStateOf<ImportedPdfEntry?>(null) }
            var scanPageLimit by rememberSaveable { mutableIntStateOf(50) }
            var scanCleanup by rememberSaveable { mutableStateOf(true) }
            var scanGallery by rememberSaveable { mutableStateOf(true) }
            var photoPdfId by rememberSaveable { mutableStateOf<String?>(null) }
            var addPhotoPages by rememberSaveable { mutableStateOf(false) }
            var appendCamera by rememberSaveable { mutableStateOf(false) }
            var appendGallery by rememberSaveable { mutableStateOf(false) }
            val photoPdf = viewingImportedPdf?.takeIf { screen == "pdf" && it.id == photoPdfId }
            val photoPageLimitMessage = tr("This PDF already has 50 pages.", "इस PDF में पहले से 50 पेज हैं।")
            val showPhotoPdf: (ImportedPdfEntry) -> Unit = { entry ->
                if (screen != "pdf") pdfReturnScreen = screen
                photoPdfId = entry.id
                externalPdfPath = null
                awaitingPdf = false
                completedPdfPath = model.pdf.value?.file?.path
                pdfAction = null
                screen = "pdf"
            }
            LaunchedEffect(sharedPhotos, p.onboarded, importing, exporting) {
                if (p.onboarded && sharedPhotos.isNotEmpty() && !importing && !exporting) {
                    val photos = sharedPhotos
                    model.pendingSharedPhotos.value = emptyList()
                    model.buildPhotoPdf(photos, onReady = showPhotoPdf)
                }
            }
            val startIdCardScanner: () -> Unit = {
                appendCamera = false
                suiteScannerInitialFiles = emptyList()
                suiteScanIdCard = true
                screen = "suite_scanner"
            }
            val startScanner: () -> Unit = {
                appendCamera = false
                suiteScanIdCard = false
                suiteScannerInitialFiles = emptyList()
                screen = "suite_scanner"
            }
            val wordPicker =
                rememberLauncherForActivityResult(FilteredDocumentContract()) { uri ->
                    uri?.let { model.offerImport(it, ImportFormat.WORD) }
                }
            val excelPicker =
                rememberLauncherForActivityResult(FilteredDocumentContract()) { uri ->
                    uri?.let { model.offerImport(it, ImportFormat.EXCEL) }
                }
            var requestedPageTool by rememberSaveable { mutableStateOf(PdfPageTool.Manage) }
            var activePageTool by remember { mutableStateOf(PdfPageTool.Manage) }
            val pdfPicker =
                rememberLauncherForActivityResult(FilteredDocumentContract()) { uri ->
                    if (uri == null) { requestedPageTool = PdfPageTool.Manage }
                    else model.offerImport(uri, ImportFormat.PDF)
                }
            val compressPicker = rememberLauncherForActivityResult(FilteredDocumentContract()) { uri ->
                uri?.let {
                    model.compressPdf(it) {
                        pdfAction = null
                        pdfReturnScreen = "pdfTools"
                        completedPdfPath = model.pdf.value?.file?.path
                        screen = "pdf"
                    }
                }
            }
            var mergeFiles by rememberSaveable { mutableStateOf(arrayListOf<android.net.Uri>()) }
            val mergePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
                if (uris.isNotEmpty()) {
                    if (uris.size in 2..12) mergeFiles = ArrayList(uris)
                    else model.error.value =
                        if (p.language == "hi") "2 से 12 PDF फ़ाइलें चुनें।" else "Choose 2–12 PDF files."
                }
            }
            val anyPicker =
                rememberLauncherForActivityResult(FilteredDocumentContract()) { uri ->
                    uri?.let { model.offerImport(it) }
                }
            val photoPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.PickMultipleVisualMedia(50)
            ) { photos ->
                val previous = if (appendGallery) photoPdf else null
                val canAdd = !appendGallery || previous != null
                appendGallery = false
                if (canAdd && photos.isNotEmpty()) model.buildPhotoPdf(photos, previous, onReady = showPhotoPdf)
            }
            val pickPhotos = {
                photoPicker.launch(
                    androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
            val openImage = { appendGallery = false; pickPhotos() }
            if (addPhotoPages && photoPdf != null) {
                SoftDialog(
                    onDismissRequest = { addPhotoPages = false },
                    title = { Text(tr("Add pages", "पेज जोड़ें")) },
                    text = {
                        Column {
                            TextButton(onClick = {
                                addPhotoPages = false
                                appendGallery = true
                                pickPhotos()
                            }) { Text(tr("From gallery", "गैलरी से")) }
                            TextButton(onClick = {
                                addPhotoPages = false
                                startScanner()
                                appendCamera = true
                            }) { Text(tr("Scan with camera", "कैमरे से स्कैन करें")) }
                        }
                    },
                    confirmButton = { DialogConfirm(onClick = { addPhotoPages = false }) { Text(tr("Cancel", "रद्द करें")) } },
                )
            }
            val openExcel = { excelPicker.launch(ImportFormat.EXCEL.mimeTypes) }
            val openPdf = { pdfPicker.launch(ImportFormat.PDF.mimeTypes) }
            val openWord = { wordPicker.launch(ImportFormat.WORD.mimeTypes) }
            val openAnyImport = { anyPicker.launch(ImportFormat.allMimeTypes) }
            val openMerge = { mergePicker.launch(ImportFormat.PDF.mimeTypes) }
            val openCompress = { compressPicker.launch(ImportFormat.PDF.mimeTypes) }
            val spreadsheet by model.spreadsheet.collectAsStateWithLifecycle()
            var spreadsheetReturn by rememberSaveable { mutableStateOf("main") }
            LaunchedEffect(pendingImport, p.onboarded, approvedExternal, externalDocReq) {
                if (p.onboarded)
                    pendingImport?.let { request ->
                        if (request.external && (externalDocReq != null || confirmExternal)) return@let
                        if (request.external && screen == "editor" && !flushBeforeExternalOpen()) {
                            model.pendingImport.compareAndSet(request, null)
                            return@let
                        }
                        if (request.external) openingAd()
                        if (request.format == ImportFormat.EXCEL) {
                            val origin = if (screen == "pdfTools") "pdfTools" else "main"
                            model.openSpreadsheet(request) {
                                offerDefaultViewerPrompt(request.external)
                                spreadsheetReturn = origin
                                screen = "spreadsheet"
                            }
                            return@let
                        }
                        val pageTool = requestedPageTool
                        requestedPageTool = PdfPageTool.Manage
                        model.importFile(request) { isPdf ->
                            offerDefaultViewerPrompt(request.external)
                            selectedTemplate = null
                            searchPopup = false
                            if (isPdf) {
                                externalPdfPath = if (request.external) model.pdf.value?.file?.path else null
                                awaitingPdf = false
                                pdfAction = null
                                pdfReturnScreen = if (screen == "pdfTools") "pdfTools" else "main"
                                screen = "pdf"
                                if (pageTool != PdfPageTool.Manage) {
                                    activePageTool = pageTool
                                    pdfPagesDialog = model.viewingImportedPdf.value
                                }
                            } else {
                                importedEditorId = model.current.value?.id
                                editorReview = true
                                screen = "editor"
                            }
                        }
                    }
            }

            BackHandler(enabled = screen == "main" && tab != "home") {
                tab = "home"
                search = ""
            }

            LaunchedEffect(pdf, exporting) {
                if (awaitingPdf && pdf != null && !exporting) {
                    completedPdfPath = pdf?.file?.path
                    screen = "pdf"
                    awaitingPdf = false
                }
            }
            // After process death the saved screen name can outlive its content.
            LaunchedEffect(current, pdf, spreadsheet, exporting, importing) {
                val lost = when (screen) {
                    "editor" -> current == null
                    "pdf" -> pdf == null && !exporting && !awaitingPdf
                    "spreadsheet" -> spreadsheet == null && !importing
                    else -> false
                }
                if (lost) screen = "main"
            }
            LaunchedEffect(screen, suiteViewerPath, suiteOfficePath, suitePageMgrPath, suiteTextPath, suiteResultPath) {
                val path = when (screen) {
                    "suite_viewer" -> suiteViewerPath
                    "suite_office" -> suiteOfficePath
                    "suite_page_manager" -> suitePageMgrPath
                    "suite_text" -> suiteTextPath
                    "suite_result" -> suiteResultPath
                    else -> return@LaunchedEffect
                }
                val exists = path != null && kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { File(path).isFile }
                if (!exists) {
                    model.error.value =
                        if (p.language == "hi") "यह फ़ाइल अब उपलब्ध नहीं है।" else "This file is no longer available."
                    screen = "main"
                }
            }
            val sharedText by model.sharedText.collectAsStateWithLifecycle()
            LaunchedEffect(sharedText, p.onboarded) {
                val text = sharedText ?: return@LaunchedEffect
                if (!p.onboarded) return@LaunchedEffect
                model.sharedText.value = null
                if (screen == "editor" && !flushBeforeExternalOpen()) return@LaunchedEffect
                model.createFromText(text) { screen = "editor" }
            }
            /** Leaving a finished result is a natural pause, so it is where a full-screen ad belongs. */
            fun leaveResult(next: () -> Unit) {
                val activity = context as? android.app.Activity
                if (!isPro && activity != null) ads.afterSavedPdf(activity, next) else next()
            }
            // Closing a file after really using it is a pause too; a quick look is not.
            var openedAt by remember { mutableLongStateOf(0L) }
            LaunchedEffect(screen) { openedAt = android.os.SystemClock.elapsedRealtime() }
            fun closeFile() {
                val home = { screen = "main" }
                if (android.os.SystemClock.elapsedRealtime() - openedAt < 20_000L) home() else leaveResult(home)
            }
            val adsReady = ads.state.collectAsStateWithLifecycle().value.requestReady
            LaunchedEffect(screen, adsReady) {
                if (!isPro && screen in setOf("suite_viewer", "suite_office", "spreadsheet", "suite_result", "suite_scanner", "suite_page_manager", "suite_text", "editor", "pdf")) {
                    ads.prepareInterstitial()
                }
            }
            var keepOcrText by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(keepOcrText) {
                keepOcrText?.let { text ->
                    keepOcrText = null
                    suiteScannerInitialFiles = emptyList()
                    model.createFromText(text) { screen = "editor" }
                }
            }
            if (!p.onboarded) {
                LaunchedEffect(adsReady) { if (adsReady && !isPro) ads.prepareWelcome() }
                Onboarding(p.language) { language ->
                    val start = { model.preferences(p.copy(language = language, onboarded = true)) }
                    val activity = context as? android.app.Activity
                    if (activity != null && !isPro) ads.afterWelcome(activity, start) else start()
                }
                return@LekhakTheme
            }
            // Camera, editor and page views draw their own content and must not be faded.
            Box(Modifier.fillMaxSize().easeInOn(screen, still = screen == "suite_scanner" || screen == "editor" || screen == "pdf")) {
            if (screen == "suite_scanner") {
                val leaveScanner = {
                    val addingToPdf = appendCamera && pdf != null
                    appendCamera = false
                    suiteScannerInitialFiles = emptyList()
                    screen = if (addingToPdf) "pdf" else "main"
                }
                BackHandler(onBack = leaveScanner)
                SuiteScannerOcrScreen(
                    outputDir = suiteRepo.getAppOutputDir(),
                    initialFiles = suiteScannerInitialFiles,
                    startWithIdCard = suiteScanIdCard && suiteScannerInitialFiles.isEmpty(),
                    onEditText = { keepOcrText = it },
                    onBack = leaveScanner,
                    onOperationComplete = scanned@{ title, path, origBytes ->
                        suiteScannerInitialFiles = emptyList()
                        val target = viewingImportedPdf?.takeIf { appendCamera && it.id == photoPdfId }
                        appendCamera = false
                        if (target != null) {
                            screen = "pdf"
                            suiteScope.launch {
                                val scan = File(path)
                                try {
                                    val (copy, pages) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        val staged = File.createTempFile("append-scan-", ".pdf", context.cacheDir)
                                        scan.copyTo(staged, overwrite = true)
                                        staged to com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine.getPageCount(staged)
                                    }
                                    // The separate scan stays in the library unless its pages really were added.
                                    model.buildPhotoPdf(emptyList(), target, android.net.Uri.fromFile(copy) to pages) { entry ->
                                        scan.delete()
                                        showPhotoPdf(entry)
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    model.error.value =
                                        if (p.language == "hi") "पेज नहीं जुड़ सके। स्कैन आपकी फ़ाइलों में सेव है।"
                                        else "The pages could not be added. The scan is saved in your files."
                                }
                            }
                            return@scanned
                        }
                        refreshSuiteDocs()
                        suiteResultTitle = title
                        suiteResultPath = path
                        suiteResultOrigBytes = origBytes
                        screen = "suite_result"
                    },
                )
            } else if (screen == "suite_viewer" && suiteViewerPath != null) {
                BackHandler { closeFile() }
                val markupAllowed = remember(suiteViewerEditMode, isPro) { hasAccess(ProFeature.ANNOTATE_PDF) }
                LaunchedEffect(suiteViewerEditMode, isPro) {
                    if (suiteViewerEditMode && !markupAllowed) {
                        suiteViewerEditMode = false
                        openProPaywall(ProFeature.ANNOTATE_PDF) { suiteViewerEditMode = true }
                    }
                }
                androidx.compose.runtime.key(suiteViewerSession) { SuitePdfViewerScreen(
                    filePath = suiteViewerPath!!,
                    displayTitle = suiteViewerTitle,
                    allPdfs = remember(suiteDocs) { suiteDocs.filter { it.type == DocType.PDF } },
                    isBookmarked = suiteBookmarks.contains(suiteViewerPath),
                    startInEditMode = suiteViewerEditMode && markupAllowed,
                    onProAction = ::requirePro,
                    adBanner = {
                        if (!isPro) AdBanner(ads, Modifier.fillMaxWidth(), p.language, visible = true)
                    },
                    onToggleBookmark = {
                        val path = suiteViewerPath ?: return@SuitePdfViewerScreen
                        suiteScope.launch { suiteRepo.toggleBookmark(path) }
                    },
                    onBack = { closeFile() },
                    onOpenTextEditor = ::editPdfTextCopy,
                    onOpenPageManager = ::openSuitePageManager,
                    onSavedNewFile = { newPath ->
                        refreshSuiteDocs()
                        suiteViewerPath = newPath
                        suiteViewerTitle = File(newPath).name
                        suiteScope.launch { suiteRepo.recordRecent(newPath) }
                    },
                    onOperationComplete = { title, path, origBytes ->
                        refreshSuiteDocs()
                        suiteResultTitle = title
                        suiteResultPath = path
                        suiteResultOrigBytes = origBytes
                        screen = "suite_result"
                    },
                ) }
            } else if (screen == "suite_office" && suiteOfficePath != null) {
                BackHandler { closeFile() }
                val officePath = suiteOfficePath!!
                val officeType = remember(officePath) { DocType.fromFileName(File(officePath).name) ?: DocType.TXT }
                SuiteOfficeViewerScreen(
                    filePath = officePath,
                    isBookmarked = suiteBookmarks.contains(officePath),
                    onToggleBookmark = { suiteScope.launch { suiteRepo.toggleBookmark(officePath) } },
                    onEditInA4 = if (officeType == DocType.DOCX || officeType == DocType.XLSX) {
                        {
                            model.openLocalOfficeInA4(File(officePath), officeType == DocType.XLSX) {
                                if (officeType == DocType.XLSX) {
                                    spreadsheetReturn = "main"
                                    screen = "spreadsheet"
                                } else {
                                    importedEditorId = model.current.value?.id
                                    editorReview = true
                                    screen = "editor"
                                }
                            }
                        }
                    } else null,
                    adBanner = { if (!isPro) AdBanner(ads, Modifier.fillMaxWidth(), p.language) },
                    onMakePdf = if (officeType in listOf(DocType.DOCX, DocType.XLSX, DocType.PPTX)) {
                        {
                            val made = com.a4sizepaper.typing.texttopdf.scannerpdf.office.officeFileToPdf(context, File(officePath), officeType)
                            refreshSuiteDocs()
                            suiteResultTitle = if (p.language == "hi") "PDF बन गई" else "Converted to PDF"
                            suiteResultPath = made.absolutePath
                            suiteResultOrigBytes = -1L
                            screen = "suite_result"
                        }
                    } else null,
                    onBack = { closeFile() },
                )
            } else if (screen == "suite_page_manager" && suitePageMgrPath != null) {
                // Go back to where it was opened from, not to whichever PDF was read earlier.
                val leavePageManager = { screen = suitePageMgrReturn }
                BackHandler(onBack = leavePageManager)
                SuitePdfPageManagerScreen(
                    filePath = suitePageMgrPath!!,
                    onBack = leavePageManager,
                    onSavedNewFile = { newPath ->
                        refreshSuiteDocs()
                        suiteViewerPath = newPath
                        suiteViewerTitle = File(newPath).name
                        suiteViewerEditMode = false
                        suiteScope.launch { suiteRepo.recordRecent(newPath) }
                        screen = "suite_viewer"
                    },
                )
            } else if (screen == "suite_text" && suiteTextPath != null) {
                com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuitePdfTextEditorScreen(
                    filePath = suiteTextPath!!,
                    outputDir = suiteRepo.getAppOutputDir(),
                    onBack = { screen = "main" },
                    onSavedNewFile = { newPath ->
                        refreshSuiteDocs()
                        suiteViewerPath = newPath
                        suiteViewerTitle = File(newPath).name
                        suiteViewerEditMode = false
                        suiteScope.launch { suiteRepo.recordRecent(newPath) }
                        screen = "suite_viewer"
                    },
                )
            } else if (screen == "suite_result" && suiteResultPath != null) {
                val leaveResultScreen = { leaveResult { screen = "main" } }
                BackHandler(onBack = leaveResultScreen)
                SuiteToolResultScreen(
                    title = suiteResultTitle,
                    outputFilePath = suiteResultPath!!,
                    originalBytes = suiteResultOrigBytes,
                    adBanner = {
                        if (!isPro) AdBanner(ads, Modifier.fillMaxWidth(), p.language, visible = true)
                    },
                    onBack = leaveResultScreen,
                    onRenamed = { old, new ->
                        suiteResultPath = new
                        suiteScope.launch { suiteRepo.pathMoved(old, new) }
                    },
                    onOpenFile = { path ->
                        suiteScope.launch { suiteRepo.recordRecent(path) }
                        if (DocType.fromFileName(File(path).name) == DocType.PDF) {
                            suiteViewerPath = path
                            suiteViewerTitle = File(path).name
                            suiteViewerEditMode = false
                            screen = "suite_viewer"
                        } else {
                            suiteOfficePath = path
                            screen = "suite_office"
                        }
                    },
                    onProAction = ::requirePro,
                    onEditPdf = ::editPdfTextCopy,
                    onManagePages = ::openSuitePageManager,
                    onSplitCreated = { newPath ->
                        refreshSuiteDocs()
                        suiteViewerPath = newPath
                        suiteViewerTitle = File(newPath).name
                        suiteViewerEditMode = false
                        suiteScope.launch { suiteRepo.recordRecent(newPath) }
                        screen = "suite_viewer"
                    },
                )
            } else if (screen == "spreadsheet" && spreadsheet != null) {
                val leaveSpreadsheet = {
                    val back = { screen = spreadsheetReturn; model.spreadsheet.value = null }
                    if (android.os.SystemClock.elapsedRealtime() - openedAt < 20_000L) back() else leaveResult(back)
                }
                SpreadsheetScreen(
                    book = checkNotNull(spreadsheet),
                    onChange = { model.spreadsheet.value = it },
                    onBack = leaveSpreadsheet,
                    onExport = { action ->
                        spreadsheet?.let { book ->
                            if (model.exportSpreadsheet(book)) {
                                pdfAction = action
                                pdfReturnScreen = "spreadsheet"
                                awaitingPdf = true
                            }
                        }
                    },
                )
            } else if (screen == "pdfTools") {
                val leavePdfTools = { screen = "main" }
                PdfToolsScreen(
                    busy = importing || exporting,
                    isPro = isPro,
                    onBack = leavePdfTools,
                    onOpenPdf = { requirePro(ProFeature.PDF_TOOLS) { openPdf() } },
                    onSplit = { requirePro(ProFeature.PDF_TOOLS) { requestedPageTool = PdfPageTool.Split; openPdf() } },
                    onRemove = { requirePro(ProFeature.PDF_TOOLS) { requestedPageTool = PdfPageTool.Remove; openPdf() } },
                    banner = { if (!isPro) AdBanner(ads, language = p.language) },
                    onMerge = { requirePro(ProFeature.PDF_TOOLS) { openMerge() } },
                    onCompress = { requirePro(ProFeature.PDF_TOOLS) { openCompress() } },
                    onScan = startScanner,
                    onWord = openWord,
                    onExcel = openExcel,
                    onImage = openImage,
                )
            } else if (screen == "editor" && current != null) {
                val leaveEditor = { closeFile() }
                EditorScreen(
                    model,
                    current!!,
                    p,
                    onBack = leaveEditor,
                    onSetup = { pageSetup = true },
                    onDelete = {
                        current?.let { doc ->
                            delete = DocumentEntry(doc.id, doc.title, doc.createdAt, doc.modifiedAt, doc.isDraft)
                        }
                    },
                    review = editorReview,
                    importedDocument = current?.id == importedEditorId,
                    onReview = { editorReview = it },
                    onExport = { action ->
                        if (model.export()) {
                            pdfAction = action
                            pdfReturnScreen = "editor"
                            awaitingPdf = true
                        }
                    },
                    exportAdSlot = {
                        if (!isPro) AdBanner(ads, Modifier.padding(vertical = 4.dp), p.language, inline = true)
                    },
                )
            } else if (screen == "pdf" && pdf != null) {
                PdfScreen(
                    pdf!!,
                    onEditText =
                        viewingImportedPdf?.let { entry ->
                            {
                                requirePro(ProFeature.EDIT_PDF) {
                                    model.editPdfText(entry) {
                                        importedEditorId = null
                                        editorReview = false
                                        screen = "editor"
                                    }
                                }
                            }
                        },
                    onManagePages =
                        viewingImportedPdf?.let { entry ->
                            {
                                requirePro(ProFeature.PDF_TOOLS) {
                                    activePageTool = PdfPageTool.Manage
                                    pdfPagesDialog = entry
                                }
                            }
                        },
                    externalReader = photoPdf == null && (viewingImportedPdf != null || pdf!!.file.path == externalPdfPath),
                    onAddPages = photoPdf?.let { entry ->
                        { if (entry.pages < 50) addPhotoPages = true else model.error.value = photoPageLimitMessage }
                    },
                    addingPages = importing || exporting,
                    isPro = isPro,
                    canAnnotate = { hasAccess(ProFeature.ANNOTATE_PDF) },
                    onRequirePro = { feature -> openProPaywall(feature) },
                    completedResult = pdf?.file?.path == completedPdfPath && completedPdfPath != null,
                    readerBanner = { visible ->
                        if (!isPro) AdBanner(ads, Modifier.fillMaxWidth(), p.language, visible = visible)
                    },
                    onSavedExit = { resume ->
                        val activity = context as? android.app.Activity
                        val savedPath = pdf?.file?.path
                        if (!isPro && activity != null && savedPath != null &&
                            (savedPath == completedPdfPath || savedPath != externalPdfPath)
                        ) {
                            ads.afterSavedPdf(activity, resume)
                        } else {
                            resume()
                        }
                    },
                    initialAction = pdfAction,
                    onActionConsumed = { pdfAction = null },
                    onBack = {
                        completedPdfPath = null
                        screen =
                            if (pdfReturnScreen == "pdfTools") "pdfTools"
                            else if (pdfReturnScreen == "spreadsheet" && spreadsheet != null) "spreadsheet"
                            else if (pdfReturnScreen == "editor" && current != null) "editor"
                            else "main"
                    },
                )
            } else if (selectedTemplate != null) {
                TemplatePreview(
                    Templates.all.first { it.id == selectedTemplate },
                    onBack = {
                        selectedTemplate = null
                        searchPopup = true
                    },
                    banner = { if (!isPro) AdBanner(ads, Modifier.padding(vertical = 16.dp), p.language, inline = true, inlineMaxHeight = 120) },
                ) { template, fields, hindi ->
                    model.create(template, fields, hindi) {
                        selectedTemplate = null
                        screen = "editor"
                    }
                }
            } else if (searchPopup) {
                TemplateGallery(
                    onBack = { searchPopup = false },
                    onSelect = { template ->
                        searchPopup = false
                        selectedTemplate = template.id
                    },
                )
            } else if (tab != "settings") {
                SuiteHomeScreen(
                    allDocuments = suiteDocs,
                    navTab = suiteNavTab,
                    onNavTab = { suiteNavTab = it },
                    onOpenIdCardScanner = startIdCardScanner,
                    onEditText = { keepOcrText = it },
                    onPathMoved = { old, new -> suiteScope.launch { suiteRepo.pathMoved(old, new) } },
                    recentPaths = suiteRecents,
                    bookmarks = suiteBookmarks,
                    isLoading = suiteLoading,
                    latestA4Doc = docs.firstOrNull(),
                    a4Drafts = docs,
                    outputDir = suiteRepo.getAppOutputDir(),
                    isPro = isPro,
                    isHindi = p.language == "hi",
                    adBanner = {
                        if (!isPro) AdBanner(ads, Modifier.fillMaxWidth(), p.language, visible = true)
                    },
                    onRefreshDocs = { refreshSuiteDocs() },
                    onImportUris = { uris ->
                        // Old .doc/.xls files have no viewer; they open straight in the A4 editors.
                        val legacy = uris.singleOrNull()?.takeIf { suiteRepo.isLegacyOffice(it) }
                        if (legacy != null) model.offerImport(legacy)
                        else suiteScope.launch {
                            val results = uris.distinct().map { suiteRepo.importUriDetailed(it) }
                            val imported = results.mapNotNull { it.getOrNull() }
                            if (imported.isNotEmpty()) refreshSuiteDocs()
                            val item = imported.singleOrNull()
                            if (item != null && uris.size == 1) {
                                suiteRepo.recordRecent(item.path)
                                if (item.type == DocType.PDF) {
                                    suiteViewerPath = item.path
                                    suiteViewerTitle = item.name
                                    suiteViewerEditMode = false
                                    screen = "suite_viewer"
                                } else {
                                    suiteOfficePath = item.path
                                    screen = "suite_office"
                                }
                            }
                            if (results.any { it.isFailure }) {
                                model.error.value = if (imported.isEmpty()) {
                                    if (p.language == "hi") "चुनी हुई फ़ाइलें इम्पोर्ट नहीं हो सकीं।" else "Could not import the selected files."
                                } else {
                                    if (p.language == "hi") "कुछ फ़ाइलें इम्पोर्ट नहीं हो सकीं।" else "Some files could not be imported."
                                }
                            }
                        }
                    },
                    onToggleBookmark = { path ->
                        suiteScope.launch { suiteRepo.toggleBookmark(path) }
                    },
                    onOpenDocument = { item ->
                        suiteScope.launch { suiteRepo.recordRecent(item.path) }
                        if (item.type == DocType.PDF) {
                            suiteViewerPath = item.path
                            suiteViewerTitle = item.name
                            suiteViewerEditMode = false
                            screen = "suite_viewer"
                        } else {
                            suiteOfficePath = item.path
                            screen = "suite_office"
                        }
                    },
                    onEditInA4 = { item ->
                        model.openLocalOfficeInA4(File(item.path), item.type == DocType.XLSX) {
                            if (item.type == DocType.XLSX) {
                                spreadsheetReturn = "main"
                                screen = "spreadsheet"
                            } else {
                                importedEditorId = model.current.value?.id
                                editorReview = true
                                screen = "editor"
                            }
                        }
                    },
                    onOpenPdfTextEditor = ::editPdfTextCopy,
                    onAddPdfText = { path -> requirePro(ProFeature.EDIT_PDF) { suiteTextPath = path; screen = "suite_text" } },
                    onOpenPdfMarkup = ::openSuiteMarkup,
                    onProAction = ::requirePro,
                    onOpenPdfPageManager = ::openSuitePageManager,
                    onOpenScanner = startScanner,
                    onNewA4Doc = { model.create { screen = "editor" } },
                    onOpenTemplates = { searchPopup = true },
                    onOpenA4Doc = { doc -> model.open(doc.id) { screen = "editor" } },
                    onRenameA4Doc = { doc, newTitle -> model.rename(doc, newTitle) },
                    onDeleteA4Doc = { doc -> model.delete(doc) },
                    onOpenPro = { openProPaywall(ProFeature.AD_FREE) },
                    onOpenSettings = { tab = "settings" },
                    onOperationComplete = { title, path, origBytes ->
                        refreshSuiteDocs()
                        suiteResultTitle = title
                        suiteResultPath = path
                        suiteResultOrigBytes = origBytes
                        screen = "suite_result"
                    },
                )
            } else {
                HomeColorTheme(
                    enabled = true,
                    darkTheme = AppTheme.colors == DarkColors,
                ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize().background(homeBackdrop()),
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        @OptIn(ExperimentalMaterial3Api::class)
                        AppTopBar(
                            title = { Text(tr("Settings", "सेटिंग्स")) },
                            navigationIcon = {
                                IconButton(onClick = { tab = "home" }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back", "वापस"))
                                }
                            },
                        )
                    },
                ) { padding ->
                    LazyColumn(
                        state = settingsListState,
                        modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()).clipToBounds(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (tab == "settings") {
                            item {
                                SettingsCard(tr("A4 Paper Typing Pro", "A4 Paper Typing प्रो")) {
                                    if (!isPro) {
                                        CompactSettingsRow(
                                            Icons.Rounded.WorkspacePremium,
                                            tr("Upgrade to Pro", "प्रो में अपग्रेड करें"),
                                            tr("Edit PDF text, Annotate/Sign, Merge/Split & Ad-Free", "PDF एडिट, साइन, मर्ज/स्प्लिट और विज्ञापन-मुक्त"),
                                            onClick = { openProPaywall(ProFeature.AD_FREE) },
                                            trailing = { ProBadge(compact = true) },
                                        )
                                    } else {
                                        val planStatus =
                                            when {
                                                !billingState.hasPlayEntitlement && BuildConfig.DEBUG ->
                                                    tr("Debug Pro preview active", "डेवलपर प्रो प्रीव्यू चालू है")
                                                billingState.activeProductId == com.a4sizepaper.typing.texttopdf.billing.ProProducts.LIFETIME_PRODUCT_ID ->
                                                    tr("Lifetime Pro unlocked", "लाइफ़टाइम प्रो सक्रिय है")
                                                billingState.autoRenewing ->
                                                    tr("Active subscription · Auto-renewing", "सक्रिय सदस्यता · ऑटो-रिन्यू चालू")
                                                else ->
                                                    tr("Active Pro pass", "सक्रिय प्रो पास")
                                            }
                                        CompactSettingsRow(
                                            Icons.Rounded.WorkspacePremium,
                                            tr("Pro membership active", "प्रो सदस्यता सक्रिय है"),
                                            planStatus,
                                            trailing = { ProBadge(compact = true) },
                                        )
                                        if (billingState.hasPlayEntitlement &&
                                            billingState.activeProductId == com.a4sizepaper.typing.texttopdf.billing.ProProducts.SUBSCRIPTION_ID
                                        ) {
                                            HorizontalDivider(color = AppTheme.colors.line)
                                            CompactSettingsRow(
                                                Icons.Outlined.ManageAccounts,
                                                tr("Manage subscription", "सदस्यता प्रबंधित करें"),
                                                tr("Change or cancel anytime in Google Play", "Google Play में कभी भी बदलें या रद्द करें"),
                                                onClick = { billing.openManageSubscriptions(context) },
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = AppTheme.colors.line)
                                    CompactSettingsRow(
                                        Icons.Rounded.Refresh,
                                        tr("Restore purchase", "खरीद बहाल करें"),
                                        if (billingState.restoring) tr("Checking Google Play…", "Google Play जाँच रहे हैं…")
                                        else tr("Sync active plans from Google Play", "Google Play से सक्रिय प्लान सिंक करें"),
                                        onClick = { billing.restorePurchases() },
                                    )
                                    billingState.statusMessage?.let { code ->
                                        val msg =
                                            when (code) {
                                                BillingController.MSG_RESTORED -> tr("Pro membership restored!", "प्रो सदस्यता वापस चालू हो गई!")
                                                BillingController.MSG_NO_PURCHASES -> tr("No active Pro plan found for this Google account.", "इस Google खाते पर कोई सक्रिय प्रो प्लान नहीं मिला।")
                                                BillingController.MSG_RESTORE_FAILED -> tr("Could not reach Google Play. Try again later.", "Google Play से संपर्क नहीं हो सका। बाद में प्रयास करें।")
                                                BillingController.MSG_UNVERIFIED -> tr("This purchase could not be verified. Contact support with your order number.", "इस खरीद की पुष्टि नहीं हो सकी। ऑर्डर नंबर के साथ सपोर्ट से संपर्क करें।")
                                                BillingController.MSG_BILLING_UNAVAILABLE -> tr("Google Play Billing is unavailable.", "Google Play Billing उपलब्ध नहीं है।")
                                                else -> null
                                            }
                                        if (msg != null) {
                                            HorizontalDivider(color = AppTheme.colors.line)
                                            Text(
                                                msg,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (billingState.statusIsError) AppTheme.colors.danger else AppTheme.colors.accentText,
                                            )
                                        }
                                    }
                                    if (BuildConfig.DEBUG) {
                                        HorizontalDivider(color = AppTheme.colors.line)
                                        CompactSettingsRow(
                                            Icons.Outlined.BugReport,
                                            tr("Debug: Simulate Pro mode", "डेवलपर: प्रो मोड टेस्ट करें"),
                                            tr("Test builds only — toggles Pro unlock", "केवल टेस्ट बिल्ड में काम करता है"),
                                        ) {
                                            Switch(
                                                checked = billingState.debugOverride,
                                                onCheckedChange = billing::setDebugOverride,
                                                colors = SwitchDefaults.colors(
                                                    checkedTrackColor = AppTheme.colors.accent,
                                                    checkedThumbColor = AppTheme.colors.onAccent,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                            if (!isPro) {
                                item(key = "settings-ad") {
                                    AdBanner(ads, Modifier.padding(vertical = 8.dp), p.language, inline = true, inlineMaxHeight = 120)
                                }
                            }
                            item {
                                SettingsCard(tr("Preferences", "पसंद")) {
                                    CompactSettingsRow(Icons.Outlined.Language, tr("App language", "ऐप की भाषा")) {
                                        SettingsChoices(
                                            listOf("en" to "English", "hi" to "हिंदी"),
                                            p.language,
                                            onSelect = { model.preferences(p.copy(language = it)) },
                                        )
                                    }
                                    HorizontalDivider(color = AppTheme.colors.line)
                                    CompactSettingsRow(Icons.Outlined.Palette, tr("Appearance", "थीम")) {
                                        SettingsChoices(
                                            listOf(
                                                "light" to tr("Light", "लाइट"),
                                                "dark" to tr("Dark", "डार्क"),
                                            ),
                                            if (p.theme == "dark") "dark" else "light",
                                            icons = listOf(Icons.Outlined.LightMode, Icons.Outlined.DarkMode),
                                            onSelect = { model.preferences(p.copy(theme = it)) },
                                        )
                                    }
                                }
                            }
                            item {
                                SettingsCard(tr("Documents", "दस्तावेज़")) {
                                    CompactSettingsRow(
                                        Icons.Outlined.Straighten,
                                        tr("Page setup", "पेज सेटअप"),
                                        "A4 · ${p.defaults.fontFamily} · ${p.defaults.fontSize} pt · ${p.defaults.lineHeight}×",
                                        onClick = { defaultsSetup = true },
                                    )
                                    HorizontalDivider(color = AppTheme.colors.line)
                                    CompactSettingsRow(
                                        Icons.Outlined.Save,
                                        tr("Autosave", "अपने आप सहेजें"),
                                        tr("Draft recovery is always on", "ड्राफ़्ट रिकवरी हमेशा चालू रहती है"),
                                    ) {
                                        Switch(
                                            checked = p.autosave,
                                            onCheckedChange = { model.preferences(p.copy(autosave = it)) },
                                            colors = SwitchDefaults.colors(
                                                checkedTrackColor = AppTheme.colors.accent,
                                                checkedThumbColor = AppTheme.colors.onAccent,
                                            ),
                                        )
                                    }
                                    HorizontalDivider(color = AppTheme.colors.line)
                                    CompactSettingsRow(
                                        Icons.Outlined.OpenInNew,
                                        tr("Make default app", "डिफ़ॉल्ट ऐप बनाएँ"),
                                        tr("Open PDFs and Office files with this app", "इस ऐप में PDF और Office फ़ाइलें खोलें"),
                                        onClick = { defaultViewerHelp = true },
                                    )
                                    HorizontalDivider(color = AppTheme.colors.line)
                                    CompactSettingsRow(
                                        Icons.Outlined.FolderOpen,
                                        tr("Manage documents", "दस्तावेज़ प्रबंधन"),
                                        onClick = { search = ""; tab = "home" },
                                    )
                                    if (pdf != null) {
                                        HorizontalDivider(color = AppTheme.colors.line)
                                        CompactSettingsRow(
                                            Icons.Outlined.PictureAsPdf,
                                            tr("Open latest exported PDF", "आखिरी निर्यात किया PDF खोलें"),
                                            onClick = { screen = "pdf" },
                                        )
                                    }
                                }
                            }
                            item {
                                SettingsCard(tr("About", "ऐप के बारे में")) {
                                    PushNotificationSettings()
                                    HorizontalDivider(color = AppTheme.colors.line)
                                    CompactSettingsRow(
                                        Icons.Outlined.Shield,
                                        tr("Privacy policy", "गोपनीयता नीति"),
                                        onClick = { info = "privacy" },
                                    )
                                    HorizontalDivider(color = AppTheme.colors.line)
                                    CompactSettingsRow(
                                        Icons.Outlined.Support,
                                        tr("Contact support", "सहायता से संपर्क करें"),
                                        onClick = {
                                            val intent = android.content.Intent(
                                                android.content.Intent.ACTION_SENDTO,
                                                android.net.Uri.fromParts("mailto", "AMAKUNAR.IN@GMAIL.COM", null),
                                            ).putExtra(android.content.Intent.EXTRA_SUBJECT, "A4 Paper Typing support")
                                            try {
                                                context.startActivity(intent)
                                            } catch (_: android.content.ActivityNotFoundException) {
                                                model.error.value = "Email: AMAKUNAR.IN@GMAIL.COM"
                                            }
                                        },
                                    )
                                    HorizontalDivider(color = AppTheme.colors.line)
                                    CompactSettingsRow(
                                        Icons.Outlined.Article,
                                        tr("App info and licenses", "ऐप जानकारी और लाइसेंस"),
                                        tr("Version ${BuildConfig.VERSION_NAME}", "वर्शन ${BuildConfig.VERSION_NAME}"),
                                        onClick = { info = "about" },
                                    )
                                }
                            }
                            if (BuildConfig.ADS_ENABLED && (!isPro || adsState.privacyOptionsRequired)) item {
                                SettingsCard(tr("Advertising", "विज्ञापन")) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(
                                            if (isPro)
                                                tr(
                                                    "Ads removed with A4 Paper Typing Pro",
                                                    "A4 Paper Typing प्रो के साथ विज्ञापन हटाए गए हैं",
                                                )
                                            else if (BuildConfig.ADS_DEMO_MODE)
                                                tr(
                                                    "Test ads only · no earnings",
                                                    "केवल टेस्ट विज्ञापन · कमाई नहीं",
                                                )
                                            else
                                                tr(
                                                    "Supported by advertising",
                                                    "विज्ञापनों से समर्थित",
                                                ),
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        if (adsState.privacyOptionsRequired) {
                                            TextButton(
                                                enabled = !adsState.busy,
                                                onClick = {
                                                    (context as? android.app.Activity)?.let(
                                                        ads::showPrivacyOptions
                                                    )
                                                },
                                            ) {
                                                Text(
                                                    tr(
                                                        "Ad privacy choices",
                                                        "विज्ञापन गोपनीयता विकल्प",
                                                    )
                                                )
                                            }
                                        }
                                        if (adsState.error != null) {
                                            Text(
                                                tr(
                                                    "Ads are unavailable. You can keep using all document tools.",
                                                    "विज्ञापन उपलब्ध नहीं हैं। दस्तावेज़ के सभी टूल इस्तेमाल कर सकते हैं।",
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                            TextButton(
                                                enabled = !adsState.busy,
                                                onClick = {
                                                    (context as? android.app.Activity)?.let(
                                                        ads::start
                                                    )
                                                },
                                            ) {
                                                Text(
                                                    tr("Retry ad setup", "विज्ञापन सेटअप फिर करें")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
            }
            if (homeUpdates)
                SoftDialog(
                    onDismissRequest = { homeUpdates = false },
                    title = { Text(tr("App updates", "ऐप अपडेट")) },
                    text = {
                        Text(
                            tr(
                                "A4 Paper Typing brings writing, Word/Excel/PDF import & editing, CameraX OCR scanning, PDF tools and Pro features together.",
                                "A4 Paper Typing में लिखना, Word/Excel/PDF खोलना व संपादित करना, CameraX OCR स्कैनर, PDF टूल्स और प्रो सुविधाएँ एक साथ उपलब्ध हैं।",
                            )
                        )
                    },
                    confirmButton = {
                        DialogConfirm(onClick = { homeUpdates = false }) {
                            Text(tr("Got it", "ठीक है"))
                        }
                    },
                )
            if (pageSetup || defaultsSetup) {
                A4Theme(darkTheme = AppTheme.colors == DarkColors) {
                    if (pageSetup && current != null)
                        PageSetupDialog(current!!.page, onDismiss = { pageSetup = false }) {
                            model.page(it)
                            pageSetup = false
                        }
                    if (defaultsSetup)
                        PageSetupDialog(p.defaults, onDismiss = { defaultsSetup = false }) {
                            model.preferences(p.copy(defaults = it))
                            defaultsSetup = false
                        }
                }
            }
            rename?.let { doc ->
                var value by remember(doc.id) { mutableStateOf(doc.title) }
                SoftDialog(
                    onDismissRequest = { rename = null },
                    title = { Text(tr("Rename document", "नाम बदलें")) },
                    text = {
                        OutlinedTextField(
                            value,
                            { value = it },
                            label = { Text(tr("Title", "शीर्षक")) },
                            singleLine = true,
                        )
                    },
                    confirmButton = {
                        DialogConfirm(
                            onClick = {
                                model.rename(doc, value)
                                rename = null
                            }
                        ) {
                            Text(tr("Save", "सहेजें"))
                        }
                    },
                    dismissButton = {
                        DialogCancel(onClick = { rename = null }) { Text(tr("Cancel", "रद्द करें")) }
                    },
                )
            }
            delete?.let { doc ->
                SoftDialog(
                    onDismissRequest = { delete = null },
                    title = { Text(tr("Delete document?", "दस्तावेज़ हटाएँ?")) },
                    text = {
                        Text(
                            tr(
                                "“${doc.title}” will be removed from this device. Previously exported PDFs are kept.",
                                "“${doc.title}” इस डिवाइस से हट जाएगा। निर्यात किए गए PDF बने रहेंगे।",
                            )
                        )
                    },
                    confirmButton = {
                        DialogConfirm(
                            onClick = {
                                if (screen == "editor" && current?.id == doc.id) {
                                    screen = "main"
                                    editorReview = false
                                }
                                if (tab == "documents" && screen == "main" && doc.id !in pendingLibraryDeletes) {
                                    pendingLibraryDeletes.add(doc.id)
                                    libraryScope.launch {
                                        val result = librarySnackbar.showSnackbar(
                                            removedMessage, undoLabel, duration = SnackbarDuration.Long,
                                        )
                                        if (result != SnackbarResult.ActionPerformed) model.delete(doc)
                                        pendingLibraryDeletes.remove(doc.id)
                                    }
                                } else {
                                    model.delete(doc)
                                }
                                delete = null
                            }
                        ) {
                            Text(tr("Delete", "हटाएँ"), color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        DialogCancel(onClick = { delete = null }) { Text(tr("Cancel", "रद्द करें")) }
                    },
                )
            }
            if (exporting)
                SoftDialog(
                    onDismissRequest = {},
                    title = { Text(tr("Preparing your PDF", "आपका PDF बन रहा है")) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(
                                tr(
                                    "Laying out pages and checking the actual PDF. This continues in the background.",
                                    "पेज तैयार हो रहे हैं और PDF जाँचा जा रहा है। यह पृष्ठभूमि में जारी रहेगा।",
                                )
                            )
                        }
                    },
                    confirmButton = {
                        DialogConfirm(
                            onClick = {
                                awaitingPdf = false
                                model.cancelExport()
                            }
                        ) {
                            Text(tr("Cancel export", "निर्यात रद्द करें"))
                        }
                    },
                )
            if (mergeFiles.isNotEmpty()) {
                PdfMergeDialog(
                    files = mergeFiles,
                    onOrder = { mergeFiles = ArrayList(it) },
                    onDismiss = { mergeFiles = arrayListOf() },
                    onMerge = {
                        val files = mergeFiles.toList()
                        mergeFiles = arrayListOf()
                        model.mergePdfs(files) {
                            pdfAction = null
                            pdfReturnScreen = "pdfTools"
                    completedPdfPath = model.pdf.value?.file?.path
                            screen = "pdf"
                        }
                    },
                )
            }
            pdfPagesDialog?.let { entry ->
                PdfPagesDialog(entry, tool = activePageTool, onDismiss = { pdfPagesDialog = null }) { ranges, rotation ->
                    pdfPagesDialog = null
                    model.copyPdfPages(entry, ranges, rotation) {
                        pdfAction = null
                        if (pdfReturnScreen != "pdfTools") pdfReturnScreen = "main"
                        completedPdfPath = model.pdf.value?.file?.path
                        screen = "pdf"
                    }
                }
            }
            if (importing)
                SoftDialog(
                    onDismissRequest = {},
                    title = { Text(tr("Opening $importLabel", "$importLabel खुल रहा है")) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(
                                tr(
                                    "Processing the selected file on your device…",
                                    "चुनी हुई फ़ाइल आपके फोन पर पढ़ी जा रही है…",
                                )
                            )
                        }
                    },
                    confirmButton = {
                        DialogConfirm(onClick = model::cancelImport) {
                            Text(tr("Cancel", "रद्द करें"))
                        }
                    },
                    properties =
                        androidx.compose.ui.window.DialogProperties(
                            dismissOnBackPress = false,
                            dismissOnClickOutside = false,
                        ),
                )
            importNotice?.let { notices ->
                SoftDialog(
                    onDismissRequest = { model.importNotice.value = null },
                    title = { Text(tr("Editable copy ready", "संपादन के लिए कॉपी तैयार है")) },
                    text = {
                        Column(
                            Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                tr(
                                    "Your original file is unchanged. You can edit this copy, then save or share it as PDF.",
                                    "मूल फ़ाइल नहीं बदली है। इस कॉपी को संपादित करके PDF में सेव या शेयर कर सकते हैं।",
                                )
                            )
                            Text(
                                tr(
                                    "Check the page preview before exporting. Imported fonts, spacing and page breaks can differ from the original.",
                                    "PDF बनाने से पहले पेज का पूर्वावलोकन देखें। फ़ॉन्ट, दूरी और पेज मूल फ़ाइल से अलग हो सकते हैं।",
                                )
                            )
                            notices.forEach {
                                Text("• $it", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    },
                    confirmButton = {
                        DialogConfirm(onClick = { model.importNotice.value = null }) {
                            Text(tr("Continue", "आगे बढ़ें"))
                        }
                    },
                )
            }
            error?.let { message ->
                SoftDialog(
                    onDismissRequest = { model.error.value = null },
                    title = { Text(tr("Something needs attention", "ध्यान दें")) },
                    text = { Text(shownError(message, p.language == "hi")) },
                    confirmButton = {
                        DialogConfirm(
                            onClick = {
                                model.error.value = null
                                awaitingPdf = false
                            }
                        ) {
                            Text(tr("OK", "ठीक है"))
                        }
                    },
                )
            }
            if (defaultViewerPrompt && !importing && importNotice == null) {
                SoftDialog(
                    onDismissRequest = { defaultViewerPrompt = false },
                    title = { Text(tr("Open files here by default?", "फ़ाइलें हमेशा इस ऐप में खोलें?")) },
                    text = { Text(tr(
                        "You can choose A4 Paper Typing in Android for supported file types.",
                        "समर्थित फ़ाइलों के लिए Android में A4 Paper Typing चुन सकते हैं।",
                    )) },
                    confirmButton = {
                        DialogConfirm(onClick = {
                            defaultViewerPrompt = false
                            defaultViewerHelp = true
                        }) { Text(tr("How to set it", "सेट करने का तरीका")) }
                    },
                    dismissButton = {
                        DialogCancel(onClick = { defaultViewerPrompt = false }) {
                            Text(tr("Not now", "अभी नहीं"))
                        }
                    },
                )
            }
            if (defaultViewerHelp) {
                SoftDialog(
                    onDismissRequest = { defaultViewerHelp = false },
                    title = { Text(tr("Make default app", "डिफ़ॉल्ट ऐप बनाएँ")) },
                    text = {
                        Text(tr(
                            "In Files, open a PDF, DOCX, XLSX, XLS or CSV. In Open with, choose A4 Paper Typing and tap Always if Android offers it. Repeat for each file type. If another app opens directly, clear its defaults in Android Settings first.",
                            "Files में PDF, DOCX, XLSX, XLS या CSV खोलें। Open with में A4 Paper Typing चुनें और अगर Always दिखे तो उसे दबाएँ। हर फ़ाइल प्रकार के लिए यही करें। अगर कोई दूसरा ऐप सीधे खुलता है, तो Android Settings में पहले उसके defaults हटाएँ।",
                        ))
                    },
                    confirmButton = {
                        DialogConfirm(onClick = {
                            val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_SETTINGS)
                            runCatching { context.startActivity(intent) }.onFailure {
                                model.error.value =
                                    if (p.language == "hi") "Android Settings खोलकर Apps चुनें।" else "Open Android Settings and choose Apps."
                            }
                            defaultViewerHelp = false
                        }) { Text(tr("Open app settings", "ऐप सेटिंग्स खोलें")) }
                    },
                    dismissButton = {
                        DialogCancel(onClick = { defaultViewerHelp = false }) { Text(tr("Close", "बंद करें")) }
                    },
                )
            }
            info?.let { kind ->
                SoftDialog(
                    onDismissRequest = { info = null },
                    title = {
                        Text(
                            if (kind == "privacy") tr("Privacy policy", "गोपनीयता नीति")
                            else
                                "A4 Paper Typing ${com.a4sizepaper.typing.texttopdf.BuildConfig.VERSION_NAME}"
                        )
                    },
                    text = {
                        Text(
                            modifier =
                                Modifier.heightIn(max = 420.dp)
                                    .verticalScroll(rememberScrollState()),
                            text =
                                if (kind == "privacy")
                                    tr(
                                        "A4 Paper Typing — AMAN KUMAR\nUpdated 23 December 2026\nContact: AMAKUNAR.IN@GMAIL.COM\n\nDocuments, scans, selected photos, PDFs and Office files (Word, Excel, PowerPoint, TXT) are processed on your device. No account is required and we do not upload your documents to our servers. Document editing, PDF viewing/unlocking, PDF tools and PDF export work offline. Ads and privacy messages use the Internet. Google AdMob serves ads, with Meta Audience Network available through mediation when configured. Ad SDKs may collect IP-derived approximate location, device/advertising identifiers, app/ad interactions and diagnostics for advertising, measurement and fraud prevention. Document text, filenames, photos and PDF content are not attached to ad requests. Ad privacy choices are available in Settings where required. Provider policies: https://policies.google.com/privacy and https://www.facebook.com/privacy/policy/.\n\nDocument scanning uses CameraX on your device and Google ML Kit (on-device text recognition including English & Hindi/Devanagari and barcode/QR scanning). Initial model components may be managed by Google Play services under Google terms, while scan images and recognized text stay on your device. The Android photo picker grants access to the photos you choose. Sharing photos from another app grants access to the shared images. The Android file picker grants access to the documents you choose. Imported copies and app-created files appear in the app library.\n\nWhen you open password-protected PDFs with your password, decryption happens locally on your device. Read Aloud uses an installed offline Android voice. Files leave the app only when you choose Save as, Share or Print. Page images you export are saved to your phone Gallery. You can choose to watch a rewarded ad to use one Pro tool for a limited time.\n\nNotification permission is optional and is used for PDF export progress and app updates. Firebase Cloud Messaging uses an app installation identifier and registration token to deliver push notifications. If you email support, your email address and message are handled to answer your request. Optional Pro upgrades and subscriptions are processed securely through Google Play Billing.",
                                        "A4 Paper Typing — AMAN KUMAR\nअपडेट: 23 दिसंबर 2026\nसंपर्क: AMAKUNAR.IN@GMAIL.COM\n\nदस्तावेज़, स्कैन, चुनी हुई तस्वीरें, PDF और Office फ़ाइलें (Word, Excel, PowerPoint, TXT) आपके ही डिवाइस पर प्रोसेस होती हैं। लॉगिन की ज़रूरत नहीं है और आपके दस्तावेज़ हमारे सर्वर पर अपलोड नहीं होते। लिखना, PDF पढ़ना/अनलॉक करना, PDF टूल्स और एक्सपोर्ट ऑफ़लाइन काम करते हैं। विज्ञापन और गोपनीयता संदेश इंटरनेट का उपयोग करते हैं। Google AdMob और (कॉन्फ़िगर होने पर) Meta Audience Network विज्ञापन दिखाते हैं; विज्ञापन सेटिंग्स Settings में उपलब्ध हैं। दस्तावेज़ का टेक्स्ट, फ़ाइल नाम या फ़ोटो विज्ञापन अनुरोधों में नहीं भेजे जाते।\n\nडॉक्यूमेंट स्कैनर ऑन-डिवाइस CameraX और Google ML Kit (अंग्रेज़ी और हिंदी/देवनागरी OCR व QR/बारकोड स्कैन) का उपयोग करता है। स्कैन की तस्वीरें और पहचाना गया टेक्स्ट फोन से बाहर नहीं भेजे जाते। Android Photo Picker केवल आपके द्वारा चुनी गई फ़ोटो की अनुमति देता है और Android File Picker केवल आपकी चुनी हुई फ़ाइलों की पहुँच देता है। पासवर्ड वाली PDF केवल आपके द्वारा पासवर्ड डालने पर डिवाइस पर ही खुलती हैं।\n\nसूचना अनुमति (Notification) वैकल्पिक है और केवल PDF एक्सपोर्ट प्रगति व ऐप अपडेट के लिए है; पुश नोटिफ़िकेशन के लिए Firebase Cloud Messaging ऐप इंस्टॉलेशन टोकन का उपयोग करता है। Save as, Share या Print करने पर ही फ़ाइल दूसरे ऐप तक जाती है। पेज को फ़ोटो बनाने पर तस्वीरें फ़ोन की गैलरी में सेव होती हैं। आप चाहें तो विज्ञापन देखकर एक Pro टूल कुछ समय इस्तेमाल कर सकते हैं। Pro अपग्रेड और सदस्यताएँ Google Play Billing के माध्यम से सुरक्षित होती हैं।",
                                    )
                                else
                                    tr(
                                        "Offline document tools • Ad-supported • No watermark\n\nBuilt with Android Jetpack, Tiptap / ProseMirror (MIT), Noto fonts (SIL OFL), PDFBox, JExcelAPI, Google ML Kit text recognition and CameraX, Google Mobile Ads / UMP and Meta Audience Network. Third-party license texts and provider notices are bundled in assets/licenses.\n\nPDF fidelity depends on the installed Android System WebView. Inspect the actual PDF preview before printing. Templates are editable drafts, not certifications.",
                                        "ऑफ़लाइन दस्तावेज़ टूल • विज्ञापन समर्थित • कोई वॉटरमार्क नहीं\n\nAndroid Jetpack, Tiptap / ProseMirror (MIT) और Noto (SIL OFL) का उपयोग करता है।\n\nप्रिंट करने से पहले असली PDF प्रीव्यू जाँचें। टेम्पलेट संपादन योग्य ड्राफ़्ट हैं, प्रमाणपत्र नहीं।",
                                    ),
                        )
                    },
                    confirmButton = {
                        DialogConfirm(onClick = { info = null }) { Text(tr("Close", "बंद करें")) }
                    },
                )
            }
            proPaywallFeature?.let { feature ->
                ProPaywallSheet(
                    feature = feature,
                    billingState = billingState,
                    rewardAvailable = feature != ProFeature.AD_FREE && adsState.rewardedReady,
                    rewardMinutes = REWARD_PASS_MINUTES,
                    onWatchAd = {
                        (context as? android.app.Activity)?.let { activity ->
                            ads.showRewarded(activity) { earned ->
                                if (earned) {
                                    rewardPasses[feature] =
                                        android.os.SystemClock.elapsedRealtime() + REWARD_PASS_MINUTES * 60_000L
                                    val pending = pendingProAction
                                    proPaywallFeature = null
                                    pendingProAction = null
                                    pending?.invoke()
                                }
                            }
                        }
                    },
                    onDismiss = {
                        proPaywallFeature = null
                        pendingProAction = null
                        billing.clearStatus()
                    },
                    onSelectAndBuy = { option ->
                        val activity = context as? android.app.Activity
                        if (activity != null) {
                            billing.launchPurchase(activity, option)
                        }
                    },
                    onRestore = billing::restorePurchases,
                    onRetryLoadPlans = billing::reloadPlans,
                    onOpenPrivacy = { info = "privacy" },
                )
            }
        }
    }
}

private const val REWARD_PASS_MINUTES = 15

@Composable
private fun WordImportButton(busy: Boolean, onClick: () -> Unit) {
    FluentOutlinedButton(onClick = onClick, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.FileOpen, null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(tr("Import a document", "दस्तावेज़ खोलें"), fontWeight = FontWeight.SemiBold)
            Text(
                tr("Word • Excel • PDF", "Word • Excel • PDF"),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** One page: pick a language, see what the app does, start. */
@Composable
internal fun Onboarding(initialLanguage: String, onStart: (String) -> Unit) {
    val colors = AppTheme.colors
    var language by rememberSaveable { mutableStateOf(initialLanguage) }
    fun label(en: String, hi: String) = if (language == "hi") hi else en
    val features = listOf(
        Triple(Icons.Rounded.Edit, label("Write on an A4 page", "A4 पेज पर लिखें"), label("Hindi or English, with tables and photos", "हिंदी या English, टेबल और फ़ोटो के साथ")),
        Triple(Icons.Outlined.PhotoCamera, label("Scan with the camera", "कैमरे से स्कैन करें"), label("Many pages in one clean PDF", "कई पेज, एक साफ़ PDF")),
        Triple(Icons.Rounded.PictureAsPdf, label("Do more with PDFs", "PDF के सारे काम"), label("Join, split, compress, sign and lock", "जोड़ें, बाँटें, छोटा करें, साइन और लॉक करें")),
    )
    Surface(Modifier.fillMaxSize(), color = colors.bg, contentColor = colors.ink) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp)) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
            ) {
                Column {
                    androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(com.a4sizepaper.typing.texttopdf.R.drawable.ic_a4_splash),
                        null, Modifier.offset(x = (-16).dp).size(84.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        label("Write it. Make it a PDF.", "लिखिए और PDF बनाइए।"),
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        label("Your documents stay on this phone.", "आपके दस्तावेज़ इसी फ़ोन में रहते हैं।"),
                        style = MaterialTheme.typography.bodyLarge, color = colors.muted,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    features.forEach { (icon, title, detail) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(48.dp).background(colors.accentSoft, RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center,
                            ) { Icon(icon, null, Modifier.size(23.dp), tint = colors.accentText) }
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.titleMedium)
                                Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("hi" to "हिंदी", "en" to "English").forEach { (code, name) ->
                    val chosen = language == code
                    Surface(
                        selected = chosen,
                        onClick = { language = code },
                        modifier = Modifier.weight(1f).semantics { role = androidx.compose.ui.semantics.Role.RadioButton },
                        shape = RoundedCornerShape(16.dp),
                        color = if (chosen) colors.accentSoft else colors.surface,
                        contentColor = if (chosen) colors.accentText else colors.ink,
                        border = androidx.compose.foundation.BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) colors.accentText else colors.line),
                    ) {
                        Box(Modifier.heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
                            Text(name, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            Button(
                onClick = { onStart(language) },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).heightIn(min = 56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            ) { Text(label("Get started", "शुरू करें"), style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@Composable
internal fun HomeNavigation(tab: String, onScan: () -> Unit, onPdf: () -> Unit, onSelect: (String) -> Unit) {
    Surface(color = AppTheme.colors.surface) {
        Column(Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = AppTheme.colors.line)
            Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("home", "documents", "scan", "templates", "pdf").forEach { key ->
                    if (key == "scan") {
                        Column(Modifier.weight(1.1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledIconButton(
                                onClick = onScan,
                                modifier = Modifier.size(56.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = AppTheme.colors.accent,
                                    contentColor = AppTheme.colors.onAccent,
                                ),
                            ) {
                                Icon(androidx.compose.material.icons.Icons.Outlined.PhotoCamera, tr("Scan", "स्कैन"))
                            }
                            Text(tr("Scan", "स्कैन"), color = AppTheme.colors.accentText, fontSize = 11.sp)
                        }
                    } else {
                        val label = when(key) { "home" -> tr("Home", "होम"); "documents" -> tr("Documents", "दस्तावेज़"); "templates" -> tr("Templates", "टेम्पलेट"); else -> tr("PDF Tools", "PDF टूल्स") }
                        val icon = when(key) { "home" -> Icons.Outlined.Home; "documents" -> Icons.Outlined.Description; "templates" -> Icons.Outlined.GridView; else -> Icons.Outlined.PictureAsPdf }
                        val selected = tab == key
                        val tint by animateColorAsState(
                            if (selected) AppTheme.colors.accentText else AppTheme.colors.muted,
                            tween(180),
                            label = "Navigation icon color",
                        )
                        val tileColor by animateColorAsState(
                            if (selected) AppTheme.colors.accentSoft else Color.Transparent,
                            tween(180),
                            label = "Navigation selection",
                        )
                        val iconScale by animateFloatAsState(
                            if (selected) 1.08f else 1f,
                            tween(180),
                            label = "Navigation icon scale",
                        )
                        Column(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(tileColor).clickable { when (key) { "pdf" -> onPdf(); else -> onSelect(key) } }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(icon, null, Modifier.size(22.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale }, tint = tint)
                            Spacer(Modifier.height(4.dp))
                            Text(label, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = tint, fontWeight = if(tab == key) FontWeight.SemiBold else FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PreviewCursor() {
    val lifecycle = LocalLifecycleOwner.current
    val state by lifecycle.lifecycle.currentStateFlow.collectAsState()
    val alpha =
        if (state.isAtLeast(Lifecycle.State.RESUMED)) {
            val transition = rememberInfiniteTransition(label = "Writing cursor")
            val opacity by
                transition.animateFloat(
                    initialValue = 1f,
                    targetValue = 0f,
                    animationSpec =
                        infiniteRepeatable(
                            animation =
                                keyframes {
                                    durationMillis = 1100
                                    1f at 0
                                    1f at 500
                                    0f at 550
                                    0f at 1050
                                },
                            repeatMode = RepeatMode.Restart,
                        ),
                    label = "Cursor blink",
                )
            opacity
        } else 1f
    Box(Modifier.width(2.dp).height(22.dp).graphicsLayer { this.alpha = alpha }.background(Blue))
}

@Composable
private fun SearchBox(
    value: String,
    onChange: (String) -> Unit,
    isTemplates: Boolean = false,
    modifier: Modifier = Modifier,
) {
    BouncySearchBar(
        query = value,
        onQuery = onChange,
        placeholder =
            if (isTemplates) tr("Find templates…", "टेम्पलेट खोजें…")
            else tr("Find your documents…", "दस्तावेज़ खोजें…"),
        accentColor = MaterialTheme.colorScheme.primary,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    )
}

@Composable
private fun SectionHeading(title: String, action: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        TextButton(onClick) { Text(action) }
    }
}

@Composable
private fun DocumentCard(
    doc: DocumentEntry,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loadPreview = LocalDocumentPreview.current
    val preview by
        produceState<List<String>>(emptyList(), doc.id, doc.modifiedAt) {
            value = loadPreview(doc.id)
        }
    var menu by remember { mutableStateOf(false) }
    val locale =
        if (LocalHindi.current) java.util.Locale.forLanguageTag("hi-IN")
        else java.util.Locale.ENGLISH
    Card(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = RoundedCornerShape(14.dp), color = HomeBlue.copy(alpha = .08f)) {
                Box(Modifier.padding(8.dp)) {
                    MiniPaper(preview, Modifier.width(38.dp).height(54.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    doc.title.ifBlank { tr("Untitled document", "नया दस्तावेज़") },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Text(
                    DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
                        .format(Date(doc.modifiedAt)) +
                        (if (doc.isDraft) tr(" · Draft", " · ड्राफ़्ट") else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, tr("Share", "शेयर करें"), tint = HomeBlue, modifier = Modifier.size(20.dp)) }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Rounded.MoreVert, tr("Document actions", "दस्तावेज़ विकल्प"))
                }
                DropdownMenu(menu, { menu = false }) {
                    listOf(
                            Triple(tr("Rename", "नाम बदलें"), onRename, Icons.Rounded.Edit),
                            Triple(
                                tr("Duplicate", "कॉपी बनाएँ"),
                                onDuplicate,
                                Icons.Rounded.ContentCopy,
                            ),
                            Triple(tr("Delete", "हटाएँ"), onDelete, Icons.Rounded.Delete),
                        )
                        .forEach { (label, action, icon) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                leadingIcon = { Icon(icon, contentDescription = null) },
                                colors =
                                    MenuDefaults.itemColors(
                                        textColor =
                                            if (icon == Icons.Rounded.Delete)
                                                MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.onSurface,
                                        leadingIconColor =
                                            if (icon == Icons.Rounded.Delete)
                                                MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                onClick = {
                                    menu = false
                                    action()
                                },
                            )
                        }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(searching: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Rounded.FolderOpen,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            if (searching) tr("No matching documents", "कोई दस्तावेज़ नहीं मिला")
            else tr("Your first page is waiting", "आपके पहले पेज का इंतज़ार है"),
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            if (searching) tr("Try a different title.", "दूसरा नाम खोजें।")
            else tr("Tap New document to begin.", "शुरू करने के लिए नया दस्तावेज़ चुनें।"),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title.uppercase(java.util.Locale.getDefault()),
            modifier = Modifier.padding(start = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = colors.muted,
            fontWeight = FontWeight.Bold,
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
        ) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun CompactSettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val colors = AppTheme.colors
    val action = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    Row(
        Modifier.fillMaxWidth().then(action).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(21.dp), tint = colors.accentText)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = colors.ink)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        Spacer(Modifier.width(8.dp))
        trailing()
        if (onClick != null) {
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Outlined.ChevronRight, null, Modifier.size(19.dp), tint = colors.muted)
        }
    }
}

@Composable
private fun SettingsChoices(
    options: List<Pair<String, String>>,
    selected: String,
    icons: List<androidx.compose.ui.graphics.vector.ImageVector>? = null,
    onSelect: (String) -> Unit,
) {
    val colors = AppTheme.colors
    Surface(shape = RoundedCornerShape(12.dp), color = colors.bg, border = BorderStroke(1.dp, colors.line)) {
        Row(Modifier.padding(2.dp)) {
            options.forEachIndexed { index, (key, label) ->
                val active = key == selected
                Surface(
                    onClick = { onSelect(key) },
                    shape = RoundedCornerShape(10.dp),
                    color = androidx.compose.animation.animateColorAsState(if (active) colors.accent else colors.accent.copy(alpha = 0f), label = "choice").value,
                    contentColor = if (active) colors.onAccent else colors.muted,
                ) {
                    Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp), contentAlignment = Alignment.Center) {
                        if (icons != null) Icon(icons[index], label, Modifier.size(19.dp))
                        else Text(if (key == "en") "EN" else "हिं", fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics { contentDescription = label })
                    }
                }
            }
        }
    }
}

@Composable
fun ChoiceRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (key, label) ->
            FilterChip(selected == key, { onSelect(key) }, label = { Text(label) })
        }
    }
}

private fun LazyListScope.insetItem(
    key: String? = null,
    contentType: String? = null,
    content: @Composable () -> Unit,
) {
    item(key = key, contentType = contentType) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) { content() }
    }
}


@Composable
private fun PushNotificationSettings() {
    val context = androidx.compose.ui.platform.LocalContext.current
    CompactSettingsRow(
        Icons.Outlined.Notifications,
        tr("App notifications", "ऐप की सूचनाएँ"),
        tr("Manage notifications in Android settings", "Android सेटिंग में सूचनाएँ बदलें"),
        onClick = {
            context.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        },
    )
}

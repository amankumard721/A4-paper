package com.a4sizepaper.typing.texttopdf.scannerpdf.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PdfLockedPlaceholder
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PdfPasswordPromptDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.rememberPdfUnlockController
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumModalDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.problem
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import com.a4sizepaper.typing.texttopdf.ui.AppTopBar
import androidx.activity.compose.BackHandler
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PageOrientationOption
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PageSaveSpec
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PageSetupConfig
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PageSizeOption
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.Brand
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.BrandFill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class PageEntry(
    val uid: String,
    val originalIndex: Int,
    val rotationDeg: Int = 0,
    val externalFile: File? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuitePdfPageManagerScreen(
    filePath: String,
    onBack: () -> Unit,
    onSavedNewFile: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(filePath) { File(filePath) }
    val unlock = rememberPdfUnlockController(filePath)
    val activeFile = remember(unlock.activePath) { File(unlock.activePath) }

    val pages = remember { mutableStateListOf<PageEntry>() }
    var originalPages by remember { mutableStateOf<List<PageEntry>>(emptyList()) }
    val selectedUids = remember { mutableStateListOf<String>() }
    var isSaving by remember { mutableStateOf(false) }

    var showInsertDialog by remember { mutableStateOf(false) }
    var showPageSetupDialog by remember { mutableStateOf(false) }
    var pageSetup by remember { mutableStateOf(PageSetupConfig()) }

    val insertSources = remember { mutableListOf<File>() }
    DisposableEffect(Unit) {
        onDispose { insertSources.forEach { it.delete() } }
    }
    val externalPdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            var temp: File? = null
            var inserted = false
            try {
                val selectedFile = withContext(Dispatchers.IO) {
                    File.createTempFile("insert-", ".pdf", context.cacheDir).also { copy ->
                        temp = copy
                        val stream = requireNotNull(context.contentResolver.openInputStream(uri))
                        stream.use { input -> copy.outputStream().use { input.copyTo(it) } }
                    }
                }
                val count = PdfToolkitEngine.getPageCount(selectedFile)
                require(count > 0)
                val prefix = selectedFile.name
                pages.addAll(List(count) { i -> PageEntry("$prefix-$i", i, externalFile = selectedFile) })
                insertSources.add(selectedFile)
                inserted = true
                Toast.makeText(context, tx("Inserted $count page(s)", "$count पेज जोड़े गए"), Toast.LENGTH_SHORT).show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Toast.makeText(context, tx("Could not read selected PDF", "चुनी हुई PDF पढ़ी नहीं जा सकी"), Toast.LENGTH_SHORT).show()
            } finally {
                if (!inserted) temp?.delete()
            }
        }
    }

    val (renderer, loading) = rememberSuitePdfRenderer(activeFile, unlock) { opened ->
        pages.clear()
        selectedUids.clear()
        originalPages = List(opened.pageCount) { PageEntry("orig_$it", it) }
        pages.addAll(originalPages)
    }
    val changed = originalPages.isNotEmpty() && (pages.toList() != originalPages || pageSetup != PageSetupConfig())
    var confirmDiscard by remember { mutableStateOf(false) }
    val leave = { if (changed && !isSaving) confirmDiscard = true else if (!isSaving) onBack() }
    BackHandler(onBack = leave)
    if (confirmDiscard) {
        PremiumModalDialog(
            title = tx("Leave without saving?", "बिना सेव किए बाहर जाएँ?"),
            icon = Icons.Default.Delete,
            onDismiss = { confirmDiscard = false },
            confirmText = tx("Leave", "बाहर जाएँ"),
            onConfirm = { confirmDiscard = false; onBack() }
        ) { Text(tx("Your page changes are not saved yet.", "पेजों के बदलाव अभी सेव नहीं हुए हैं।"), fontSize = 13.sp) }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = {
                    val selTxt = if (selectedUids.isNotEmpty()) tx(" • ${selectedUids.size} selected", " • ${selectedUids.size} चुने गए") else ""
                    Text(tx("Page Manager (${pages.size})$selTxt", "पेज (${pages.size})$selTxt"), style = MaterialTheme.typography.titleMedium)
                },
                navigationIcon = {
                    IconButton(onClick = leave) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tx("Back", "वापस"))
                    }
                },
                actions = {
                    IconButton(onClick = {
                        if (selectedUids.size == pages.size) selectedUids.clear()
                        else {
                            selectedUids.clear()
                            selectedUids.addAll(pages.map { it.uid })
                        }
                    }) {
                        Icon(Icons.Default.SelectAll, contentDescription = tx("Select All", "सभी चुनें"))
                    }
                    FilledTonalButton(
                        enabled = !isSaving && pages.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                isSaving = true
                                val out = File(file.parentFile, "${file.nameWithoutExtension}_edited_${System.currentTimeMillis()}.pdf")
                                com.a4sizepaper.typing.texttopdf.scannerpdf.runTask {
                                    PdfToolkitEngine.savePageSpecs(
                                        activeFile,
                                        out,
                                        pages.map { PageSaveSpec(it.originalIndex, it.rotationDeg, it.externalFile) },
                                        pageSetup
                                    )
                                }.onSuccess { saved ->
                                    isSaving = false
                                    Toast.makeText(context, tx("Saved: ${saved.name}", "सेव हुई: ${saved.name}"), Toast.LENGTH_LONG).show()
                                    onSavedNewFile(saved.absolutePath)
                                }.onFailure { e ->
                                    isSaving = false
                                    Toast.makeText(context, problem(e), Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(if (isSaving) tx("Saving...", "सेव हो रही है…") else tx("Save", "सेव करें"))
                    }
                }
            )
        },
        bottomBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface).navigationBarsPadding()) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PmBottomAction(tx("Insert", "जोड़ें"), Icons.Default.NoteAdd) { if (!isSaving) showInsertDialog = true }
                    PmBottomAction(tx("Rotate", "घुमाएँ"), Icons.AutoMirrored.Filled.RotateRight) {
                        val targets = if (selectedUids.isEmpty()) pages.map { it.uid }.toSet() else selectedUids.toSet()
                        for (idx in pages.indices) {
                            if (pages[idx].uid in targets) {
                                pages[idx] = pages[idx].copy(rotationDeg = (pages[idx].rotationDeg + 90) % 360)
                            }
                        }
                    }
                    PmBottomAction(tx("Extract", "अलग निकालें"), Icons.Default.Output) {
                        val targets = pages.filter { it.uid in selectedUids }
                        if (isSaving) {
                            // One save at a time.
                        } else if (targets.isEmpty()) {
                            Toast.makeText(context, tx("Select pages to extract first", "पहले पेज चुनें"), Toast.LENGTH_SHORT).show()
                        } else {
                            scope.launch {
                                isSaving = true
                                val out = File(file.parentFile, "${file.nameWithoutExtension}_extracted_${System.currentTimeMillis()}.pdf")
                                com.a4sizepaper.typing.texttopdf.scannerpdf.runTask {
                                    PdfToolkitEngine.savePageSpecs(
                                        activeFile,
                                        out,
                                        targets.map { PageSaveSpec(it.originalIndex, it.rotationDeg, it.externalFile) },
                                        pageSetup
                                    )
                                }.onSuccess { saved ->
                                    isSaving = false
                                    Toast.makeText(context, tx("Extracted ${targets.size} page(s): ${saved.name}", "${targets.size} पेज निकाले गए: ${saved.name}"), Toast.LENGTH_LONG).show()
                                    onSavedNewFile(saved.absolutePath)
                                }.onFailure { e ->
                                    isSaving = false
                                    Toast.makeText(context, problem(e), Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                    PmBottomAction(tx("Delete", "हटाएँ"), Icons.Default.Delete) {
                        if (isSaving) {
                            // The page list is being written.
                        } else if (selectedUids.isEmpty()) {
                            Toast.makeText(context, tx("Select pages to delete", "हटाने के लिए पेज चुनें"), Toast.LENGTH_SHORT).show()
                        } else if (selectedUids.size >= pages.size) {
                            Toast.makeText(context, tx("Cannot delete all pages", "सारे पेज नहीं हटा सकते"), Toast.LENGTH_SHORT).show()
                        } else {
                            pages.removeAll { it.uid in selectedUids }
                            selectedUids.clear()
                        }
                    }
                    PmBottomAction(tx("Page Setup", "पेज सेटअप"), Icons.Default.Tune) { showPageSetupDialog = true }
                }
            }
        }
    ) { padding ->
        if (loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (unlock.isLocked && renderer == null) {
            PdfLockedPlaceholder(
                fileName = file.name,
                onEnterPassword = { unlock.showPrompt = true },
                onBack = onBack,
                modifier = Modifier.padding(padding)
            )
        } else if (renderer == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(unlock.errorMsg ?: tx("Could not open PDF for page editing.", "यह PDF नहीं खुल सकी।"))
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(pages, key = { _, item -> item.uid }) { index, entry ->
                    val isSelected = entry.uid in selectedUids
                    PageThumbCard(
                        renderer = renderer,
                        displayNumber = index + 1,
                        entry = entry,
                        isSelected = isSelected,
                        canMoveLeft = index > 0,
                        canMoveRight = index < pages.lastIndex,
                        onToggleSelect = {
                            if (isSelected) selectedUids.remove(entry.uid) else selectedUids.add(entry.uid)
                        },
                        onMoveLeft = {
                            val item = pages.removeAt(index)
                            pages.add(index - 1, item)
                        },
                        onMoveRight = {
                            val item = pages.removeAt(index)
                            pages.add(index + 1, item)
                        }
                    )
                }
            }
        }
    }

    if (showInsertDialog) {
        ModalBottomSheet(
            onDismissRequest = { showInsertDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(tx("Insert Pages", "पेज जोड़ें"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Button(
                    onClick = {
                        pages.add(PageEntry("blank_${System.currentTimeMillis()}", -1, 0))
                        showInsertDialog = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandFill),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text(tx("Insert Blank Page", "खाली पेज जोड़ें"), color = Color.White, fontWeight = FontWeight.SemiBold) }
                OutlinedButton(
                    onClick = {
                        showInsertDialog = false
                        externalPdfPicker.launch(arrayOf("application/pdf"))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text(tx("Insert Pages from Another PDF", "दूसरी PDF से पेज जोड़ें"), fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    if (showPageSetupDialog) {
        ModalBottomSheet(
            onDismissRequest = { showPageSetupDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(tx("Page Setup", "पेज सेटअप"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(tx("Page Size", "पेज का साइज़"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageSizeOption.entries.forEach { sz ->
                        FilterChip(selected = pageSetup.size == sz, onClick = { pageSetup = pageSetup.copy(size = sz) }, label = { Text(sz.label, fontSize = 12.sp) })
                    }
                }
                Text(tx("Orientation", "दिशा"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageOrientationOption.entries.forEach { ori ->
                        FilterChip(selected = pageSetup.orientation == ori, onClick = { pageSetup = pageSetup.copy(orientation = ori) }, label = { Text(ori.label, fontSize = 12.sp) })
                    }
                }
                Button(
                    onClick = { showPageSetupDialog = false },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandFill),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text(tx("Apply Page Setup", "लागू करें"), color = Color.White, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    PdfPasswordPromptDialog(file = file, controller = unlock)
}

@Composable
private fun PmBottomAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable { onClick() }.padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp)
    }
}

@Composable
private fun PageThumbCard(
    renderer: PdfRenderer,
    displayNumber: Int,
    entry: PageEntry,
    isSelected: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onToggleSelect: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit
) {
    var bmp by remember(renderer, entry.uid) { mutableStateOf<Bitmap?>(null) }

    DisposableEffect(bmp) {
        val rendered = bmp
        onDispose { rendered?.recycle() }
    }
    LaunchedEffect(renderer, entry.uid) {
        if (entry.originalIndex < 0) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            if (entry.externalFile != null) {
                runCatching {
                    ParcelFileDescriptor.open(entry.externalFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { extRenderer ->
                            extRenderer.openPage(entry.originalIndex).use { page ->
                                val b = Bitmap.createBitmap(320, (320f * page.height / page.width).toInt().coerceIn(1, 600), Bitmap.Config.ARGB_8888)
                                b.eraseColor(AndroidColor.WHITE)
                                page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp = b
                            }
                        }
                    }
                }
            } else {
                synchronized(renderer) {
                    renderer.openPage(entry.originalIndex).use { page ->
                        val b = Bitmap.createBitmap(320, (320f * page.height / page.width).toInt().coerceIn(1, 600), Bitmap.Config.ARGB_8888)
                        b.eraseColor(AndroidColor.WHITE)
                        page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp = b
                    }
                }
            }
        }
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isSelected) Modifier.border(2.dp, Brand, RoundedCornerShape(12.dp)) else Modifier)
            .clickable { onToggleSelect() }
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.fillMaxWidth().height(165.dp).background(Color(0xFFF5F5F5)),
                contentAlignment = Alignment.Center
            ) {
                val image = bmp
                if (entry.originalIndex < 0) {
                    Text(tx("Blank A4 Page", "खाली A4 पेज"), fontSize = 12.sp, color = Color.Gray)
                } else if (image != null) {
                    Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = tx("Page $displayNumber", "पेज $displayNumber"),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().graphicsLayer(rotationZ = entry.rotationDeg.toFloat())
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    modifier = Modifier.align(Alignment.TopEnd)
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onMoveLeft, enabled = canMoveLeft, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = tx("Move Left", "बाएँ ले जाएँ"))
                }
                Text(tx("Page $displayNumber", "पेज $displayNumber"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = onMoveRight, enabled = canMoveRight, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = tx("Move Right", "दाएँ ले जाएँ"))
                }
            }
        }
    }
}

@Composable
internal fun rememberSuitePdfRenderer(
    file: File,
    unlock: com.a4sizepaper.typing.texttopdf.scannerpdf.components.PdfUnlockController,
    onOpened: (PdfRenderer) -> Unit,
): Pair<PdfRenderer?, Boolean> {
    var renderer by remember(file) { mutableStateOf<PdfRenderer?>(null) }
    var loading by remember(file) { mutableStateOf(true) }
    val reportOpened by rememberUpdatedState(onOpened)
    LaunchedEffect(file) {
        var opened: PdfRenderer? = null
        unlock.errorMsg = null
        try {
            val ready = withContext(Dispatchers.IO) {
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                try {
                    PdfRenderer(descriptor).also { opened = it }
                } catch (error: Throwable) {
                    descriptor.close()
                    throw error
                }
            }
            reportOpened(ready)
            unlock.isLocked = false
            renderer = ready
            loading = false
            awaitCancellation()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            unlock.handleOpenFailure(error)
            loading = false
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                opened?.let { synchronized(it) { runCatching { it.close() } } }
            }
        }
    }
    return renderer to loading
}

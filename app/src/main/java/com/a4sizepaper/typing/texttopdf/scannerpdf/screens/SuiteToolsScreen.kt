package com.a4sizepaper.typing.texttopdf.scannerpdf.screens

import com.a4sizepaper.typing.texttopdf.ui.pressable
import com.a4sizepaper.typing.texttopdf.ui.ToneTile
import com.a4sizepaper.typing.texttopdf.ui.Tone
import com.a4sizepaper.typing.texttopdf.billing.ProFeature
import com.a4sizepaper.typing.texttopdf.scannerpdf.data.deliverPageImages
import com.a4sizepaper.typing.texttopdf.scannerpdf.office.officeFileToPdf
import com.a4sizepaper.typing.texttopdf.scannerpdf.problem
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.CompressPreset
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.SelectPhotos
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumInputField
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumModalDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocType
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocumentItem
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.PdfRed
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.Brand
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.BrandFill
import com.a4sizepaper.typing.texttopdf.data.recognizeDocumentImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import kotlinx.coroutines.launch
import java.io.File

private enum class ActiveSuiteTool {
    NONE, EDIT_PDF, ANNOTATE_PDF, SIGN_PDF, ADD_TEXT,
    MERGE, SPLIT, COMPRESS, LOCK, UNLOCK,
    PDF_TO_IMAGE, PAGE_MANAGER, PDF_TO_WORD, WORD_TO_PDF, EXCEL_TO_PDF, PPT_TO_PDF, WATERMARK
}

private fun toolTitle(tool: ActiveSuiteTool): String = when (tool) {
    ActiveSuiteTool.NONE -> ""
    ActiveSuiteTool.EDIT_PDF -> tx("Edit PDF text", "PDF का टेक्स्ट एडिट करें")
    ActiveSuiteTool.ANNOTATE_PDF -> tx("Annotate PDF", "PDF पर लिखें")
    ActiveSuiteTool.SIGN_PDF -> tx("Sign PDF", "PDF पर साइन करें")
    ActiveSuiteTool.ADD_TEXT -> tx("Add text to PDF", "PDF में टेक्स्ट जोड़ें")
    ActiveSuiteTool.MERGE -> tx("Merge PDF", "PDF जोड़ें")
    ActiveSuiteTool.SPLIT -> tx("Split PDF", "PDF बाँटें")
    ActiveSuiteTool.COMPRESS -> tx("Compress PDF", "PDF कंप्रेस करें")
    ActiveSuiteTool.LOCK -> tx("Lock PDF", "PDF लॉक करें")
    ActiveSuiteTool.UNLOCK -> tx("Unlock PDF", "PDF अनलॉक करें")
    ActiveSuiteTool.PDF_TO_IMAGE -> tx("PDF to PNG", "PDF से फ़ोटो")
    ActiveSuiteTool.PAGE_MANAGER -> tx("Manage pages", "पेज व्यवस्थित करें")
    ActiveSuiteTool.PDF_TO_WORD -> tx("PDF to Word", "PDF से Word")
    ActiveSuiteTool.WORD_TO_PDF -> tx("Word to PDF", "Word से PDF")
    ActiveSuiteTool.EXCEL_TO_PDF -> tx("Excel to PDF", "Excel से PDF")
    ActiveSuiteTool.PPT_TO_PDF -> tx("PPT to PDF", "PPT से PDF")
    ActiveSuiteTool.WATERMARK -> tx("Add watermark", "वॉटरमार्क लगाएँ")
}

private data class SuiteToolGridItem(
    val title: String,
    val icon: ImageVector,
    val tone: Tone,
    val onClick: () -> Unit
)

@Composable
fun SuiteToolsScreen(
    allDocuments: List<DocumentItem>,
    outputDir: File,
    onOpenScanner: () -> Unit,
    onOpenIdCardScanner: () -> Unit,
    onOpenTextToPdf: () -> Unit,
    onBlankPdf: () -> Unit,
    onEditText: (String) -> Unit,
    onEditPdf: (String) -> Unit,
    onAddText: (String) -> Unit,
    onAnnotatePdf: (String) -> Unit,
    onProAction: (ProFeature, () -> Unit) -> Unit,
    onOpenPageManager: (String) -> Unit,
    onOperationComplete: (title: String, path: String, origBytes: Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pdfs = remember(allDocuments) { allDocuments.filter { it.type == DocType.PDF } }
    val wordOrTxt = remember(allDocuments) { allDocuments.filter { it.type == DocType.DOCX || it.type == DocType.TXT } }
    val sheets = remember(allDocuments) { allDocuments.filter { it.type == DocType.XLSX } }
    val ppts = remember(allDocuments) { allDocuments.filter { it.type == DocType.PPTX } }

    var activeTool by remember { mutableStateOf(ActiveSuiteTool.NONE) }
    var isWorking by remember { mutableStateOf(false) }
    var ocrFound by remember { mutableStateOf(false) }
    var ocrResultText by remember { mutableStateOf<String?>(null) }
    // The Devanagari model reads Latin letters too, so mixed Hindi and English pages work.
    val recognizer = remember { lazy { TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()) } }
    DisposableEffect(recognizer) {
        onDispose { if (recognizer.isInitialized()) recognizer.value.close() }
    }
    var showGalleryForImg2Pdf by remember { mutableStateOf(false) }
    var showGalleryForOcr by remember { mutableStateOf(false) }

    val convertTools = listOf(
        SuiteToolGridItem(tx("Image to PDF", "फ़ोटो से PDF"), Icons.Default.Image, Tone.GREEN) { showGalleryForImg2Pdf = true },
        SuiteToolGridItem(tx("Scan to PDF", "स्कैन से PDF"), Icons.Default.DocumentScanner, Tone.TEAL) { onOpenScanner() },
        SuiteToolGridItem(tx("Text to PDF", "टेक्स्ट से PDF"), Icons.Default.TextFields, Tone.BLUE) { onOpenTextToPdf() },
        SuiteToolGridItem(tx("ID card", "ID कार्ड"), Icons.Default.Badge, Tone.ORANGE) { onOpenIdCardScanner() },
        SuiteToolGridItem(tx("Word to PDF", "Word से PDF"), Icons.Default.Description, Tone.BLUE) { activeTool = ActiveSuiteTool.WORD_TO_PDF },
        SuiteToolGridItem(tx("PDF to Word", "PDF से Word"), Icons.Default.FilePresent, Tone.VIOLET) { activeTool = ActiveSuiteTool.PDF_TO_WORD },
        SuiteToolGridItem(tx("Excel to PDF", "Excel से PDF"), Icons.Default.TableChart, Tone.GREEN) { activeTool = ActiveSuiteTool.EXCEL_TO_PDF },
        SuiteToolGridItem(tx("PPT to PDF", "PPT से PDF"), Icons.Default.Slideshow, Tone.ORANGE) { activeTool = ActiveSuiteTool.PPT_TO_PDF },
        SuiteToolGridItem(tx("PDF to PNG", "PDF से फ़ोटो"), Icons.Default.Collections, Tone.RED) { activeTool = ActiveSuiteTool.PDF_TO_IMAGE },
        SuiteToolGridItem(tx("Image to Text", "फ़ोटो से टेक्स्ट"), Icons.Default.CenterFocusStrong, Tone.TEAL) { showGalleryForOcr = true },
        SuiteToolGridItem(tx("Blank PDF", "खाली PDF"), Icons.Default.NoteAdd, Tone.SLATE) { onBlankPdf() }
    )

    val editTools = listOf(
        SuiteToolGridItem(tx("Edit Text", "टेक्स्ट एडिट"), Icons.Default.EditNote, Tone.BLUE) { onProAction(ProFeature.EDIT_PDF) { activeTool = ActiveSuiteTool.EDIT_PDF } },
        SuiteToolGridItem(tx("Annotate", "लिखें / साइन"), Icons.Default.Edit, Tone.VIOLET) { onProAction(ProFeature.ANNOTATE_PDF) { activeTool = ActiveSuiteTool.ANNOTATE_PDF } },
        SuiteToolGridItem(tx("Sign", "साइन"), Icons.Default.Draw, Tone.GREEN) { onProAction(ProFeature.ANNOTATE_PDF) { activeTool = ActiveSuiteTool.SIGN_PDF } },
        SuiteToolGridItem(tx("Merge PDF", "PDF जोड़ें"), Icons.AutoMirrored.Filled.MergeType, Tone.ORANGE) { onProAction(ProFeature.PDF_TOOLS) { activeTool = ActiveSuiteTool.MERGE } },
        SuiteToolGridItem(tx("Split PDF", "PDF बाँटें"), Icons.Default.CallSplit, Tone.RED) { onProAction(ProFeature.PDF_TOOLS) { activeTool = ActiveSuiteTool.SPLIT } },
        SuiteToolGridItem(tx("Compress\nPDF", "PDF\nकंप्रेस"), Icons.Default.Compress, Tone.GREEN) { onProAction(ProFeature.PDF_TOOLS) { activeTool = ActiveSuiteTool.COMPRESS } },
        SuiteToolGridItem(tx("Add Text", "टेक्स्ट जोड़ें"), Icons.Default.Title, Tone.BLUE) { onProAction(ProFeature.EDIT_PDF) { activeTool = ActiveSuiteTool.ADD_TEXT } },
        SuiteToolGridItem(tx("Add\nWatermark", "वॉटरमार्क\nलगाएँ"), Icons.Default.BrandingWatermark, Tone.VIOLET) { onProAction(ProFeature.PDF_TOOLS) { activeTool = ActiveSuiteTool.WATERMARK } }
    )

    val manageTools = listOf(
        SuiteToolGridItem(tx("Manage\nPages", "पेज\nव्यवस्थित"), Icons.Default.ViewModule, Tone.VIOLET) { onProAction(ProFeature.PDF_TOOLS) { activeTool = ActiveSuiteTool.PAGE_MANAGER } },
        SuiteToolGridItem(tx("Lock PDF", "PDF लॉक"), Icons.Default.Lock, Tone.ROSE) { activeTool = ActiveSuiteTool.LOCK },
        SuiteToolGridItem(tx("Unlock PDF", "PDF अनलॉक"), Icons.Default.LockOpen, Tone.SLATE) { activeTool = ActiveSuiteTool.UNLOCK }
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ToolCategorySection(tx("Convert", "बदलें"), convertTools)
            ToolCategorySection(tx("Edit", "एडिट"), editTools)
            ToolCategorySection(tx("Manage", "व्यवस्थित करें"), manageTools)
            Spacer(Modifier.height(12.dp))
        }

        if (isWorking) {
            Surface(color = Color.Black.copy(alpha = 0.35f), modifier = Modifier.fillMaxSize()) {
                Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
    }

    if (showGalleryForImg2Pdf) {
        SelectPhotos(
            multiSelect = true,
            onDismiss = { showGalleryForImg2Pdf = false },
            onConfirmFiles = { files ->
                showGalleryForImg2Pdf = false
                if (files.isNotEmpty()) {
                    scope.launch {
                        isWorking = true
                        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
                        val out = File(outputDir, "Images_$stamp.pdf")
                        com.a4sizepaper.typing.texttopdf.scannerpdf.runTask {
                            try { PdfToolkitEngine.imagesToPdf(files, out) }
                            finally { files.forEach { it.delete() } }
                        }
                            .onSuccess { isWorking = false; onOperationComplete(tx("Image to PDF Complete", "फ़ोटो से PDF बन गई"), it.absolutePath, -1L) }
                            .onFailure { isWorking = false; Toast.makeText(context, problem(it), Toast.LENGTH_LONG).show() }
                    }
                }
            }
        )
    }

    if (showGalleryForOcr) {
        SelectPhotos(
            multiSelect = false,
            onDismiss = { showGalleryForOcr = false },
            onConfirmFiles = { files ->
                showGalleryForOcr = false
                val f = files.firstOrNull() ?: return@SelectPhotos
                isWorking = true
                scope.launch {
                    try {
                        val text = recognizeDocumentImage(recognizer.value, f)
                        ocrFound = text.isNotBlank()
                        ocrResultText = text.ifBlank { tx("No text detected.", "कोई टेक्स्ट नहीं मिला।") }
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        val waiting = com.a4sizepaper.typing.texttopdf.data.readerIsDownloading(error)
                        if (waiting) com.a4sizepaper.typing.texttopdf.data.requestReader(context, recognizer.value)
                        Toast.makeText(
                            context,
                            if (waiting) tx("The reader is being downloaded once. Stay online and try again in a minute.", "रीडर एक बार डाउनलोड हो रहा है। इंटरनेट चालू रखें और एक मिनट बाद फिर कोशिश करें।")
                            else tx("Could not recognize text in this image.", "इस फ़ोटो का टेक्स्ट नहीं पढ़ा जा सका।"),
                            Toast.LENGTH_LONG,
                        ).show()
                    } finally {
                        f.delete()
                        isWorking = false
                    }
                }
            }
        )
    }

    if (ocrResultText != null) {
        PremiumModalDialog(
            title = tx("Image to Text (OCR)", "फ़ोटो से टेक्स्ट (OCR)"),
            icon = Icons.Default.CenterFocusStrong,
            iconTint = Tone.GREEN.ink,
            onDismiss = { ocrResultText = null },
            confirmText = tx("Edit & make PDF", "एडिट करें / PDF"),
            confirmEnabled = ocrFound,
            onConfirm = {
                val text = ocrResultText.orEmpty()
                ocrResultText = null
                onEditText(text)
            }
        ) {
            if (ocrFound) OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("OCR", ocrResultText.orEmpty()))
                    Toast.makeText(context, tx("Text copied", "टेक्स्ट कॉपी हुआ"), Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) { Text(tx("Copy text", "टेक्स्ट कॉपी करें")) }
            Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    ocrResultText!!,
                    fontSize = 13.sp,
                    modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()).padding(12.dp)
                )
            }
        }
    }

    if (activeTool != ActiveSuiteTool.NONE) {
        val candidateDocs = when (activeTool) {
            ActiveSuiteTool.WORD_TO_PDF -> wordOrTxt
            ActiveSuiteTool.EXCEL_TO_PDF -> sheets
            ActiveSuiteTool.PPT_TO_PDF -> ppts
            else -> pdfs
        }
        ToolActionDialog(
            tool = activeTool,
            pdfs = candidateDocs,
            onDismiss = { activeTool = ActiveSuiteTool.NONE },
            onRun = { toolSnapshot, selected, p1, p2 ->
                activeTool = ActiveSuiteTool.NONE
                if (toolSnapshot == ActiveSuiteTool.EDIT_PDF) {
                    onEditPdf(selected.first().path)
                    return@ToolActionDialog
                }
                if (toolSnapshot == ActiveSuiteTool.ADD_TEXT) {
                    onAddText(selected.first().path)
                    return@ToolActionDialog
                }
                if (toolSnapshot in listOf(ActiveSuiteTool.ANNOTATE_PDF, ActiveSuiteTool.SIGN_PDF)) {
                    onAnnotatePdf(selected.first().path)
                    return@ToolActionDialog
                }
                if (toolSnapshot == ActiveSuiteTool.PAGE_MANAGER) {
                    onOpenPageManager(selected.first().path)
                    return@ToolActionDialog
                }
                scope.launch {
                    isWorking = true
                    com.a4sizepaper.typing.texttopdf.scannerpdf.runTask {
                        when (toolSnapshot) {
                            ActiveSuiteTool.MERGE -> {
                                val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
                                val out = File(outputDir, "Merged_$stamp.pdf")
                                val resultFile = PdfToolkitEngine.mergePdfs(selected.map { File(it.path) }, out)
                                onOperationComplete(tx("PDFs Merged", "PDF जुड़ गईं"), resultFile.absolutePath, -1L)
                                ""
                            }
                            ActiveSuiteTool.SPLIT -> {
                                val src = File(selected.first().path)
                                val from = p1.toIntOrNull() ?: 1
                                val to = p2.toIntOrNull() ?: from
                                val out = File(outputDir, "${src.nameWithoutExtension}_p$from-$to.pdf")
                                val resultFile = PdfToolkitEngine.splitPdf(src, from, to, out)
                                onOperationComplete(tx("PDF Split", "PDF बँट गई"), resultFile.absolutePath, -1L)
                                ""
                            }
                            ActiveSuiteTool.COMPRESS -> {
                                val src = File(selected.first().path)
                                val preset = CompressPreset.entries.firstOrNull { it.name == p1 } ?: CompressPreset.MEDIUM
                                val out = File(outputDir, "${src.nameWithoutExtension}_compressed.pdf")
                                val compressed = PdfToolkitEngine.compressPdf(src, out, preset.jpegQuality)
                                onOperationComplete(tx("PDF Compressed", "PDF कंप्रेस हुई"), compressed.absolutePath, src.length())
                                ""
                            }
                            ActiveSuiteTool.LOCK -> {
                                val src = File(selected.first().path)
                                val out = File(outputDir, "${src.nameWithoutExtension}_locked.pdf")
                                val resultFile = PdfToolkitEngine.lockPdf(src, out, p1)
                                onOperationComplete(tx("PDF Locked", "PDF लॉक हुई"), resultFile.absolutePath, -1L)
                                ""
                            }
                            ActiveSuiteTool.UNLOCK -> {
                                val src = File(selected.first().path)
                                val out = File(outputDir, "${src.nameWithoutExtension}_unlocked.pdf")
                                val resultFile = PdfToolkitEngine.unlockPdf(src, out, p1)
                                onOperationComplete(tx("PDF Unlocked", "PDF अनलॉक हुई"), resultFile.absolutePath, -1L)
                                ""
                            }
                            ActiveSuiteTool.PDF_TO_IMAGE -> {
                                val src = File(selected.first().path)
                                val imgDir = File(outputDir, "${src.nameWithoutExtension}_images")
                                val imgs = PdfToolkitEngine.pdfToImages(src, imgDir)
                                deliverPageImages(context, imgs)
                            }
                            ActiveSuiteTool.PDF_TO_WORD -> {
                                val src = File(selected.first().path)
                                val out = File(outputDir, "${src.nameWithoutExtension}.docx")
                                val resultFile = PdfToolkitEngine.pdfToDocx(src, out)
                                onOperationComplete(tx("PDF to Word Complete", "Word फ़ाइल बन गई"), resultFile.absolutePath, src.length())
                                ""
                            }
                            ActiveSuiteTool.WORD_TO_PDF, ActiveSuiteTool.EXCEL_TO_PDF, ActiveSuiteTool.PPT_TO_PDF -> {
                                val doc = selected.first()
                                val out = officeFileToPdf(context, File(doc.path), doc.type)
                                onOperationComplete(tx("Converted to PDF", "PDF बन गई"), out.absolutePath, -1L)
                                ""
                            }
                            ActiveSuiteTool.WATERMARK -> {
                                val src = File(selected.first().path)
                                val out = File(outputDir, "${src.nameWithoutExtension}_watermarked.pdf")
                                val resultFile = PdfToolkitEngine.addTextAndWatermark(
                                    input = src,
                                    output = out,
                                    pageIndex0 = null,
                                    text = p1,
                                    normX = 0.25f,
                                    normY = 0.5f,
                                    fontSize = 28f,
                                    colorArgb = android.graphics.Color.GRAY,
                                    isWatermarkAllPages = true
                                )
                                onOperationComplete(tx("Watermark Added", "वॉटरमार्क लग गया"), resultFile.absolutePath, -1L)
                                ""
                            }
                            else -> ""
                        }
                    }.onSuccess { msg ->
                        isWorking = false
                        if (msg.isNotEmpty()) Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }.onFailure { e ->
                        isWorking = false
                        Toast.makeText(context, problem(e), Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun ToolCategorySection(title: String, items: List<SuiteToolGridItem>) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) { Column(Modifier.padding(horizontal = 10.dp, vertical = 16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)
        )
        val rows = items.chunked(4)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { item ->
                        Column(
                            modifier = Modifier.weight(1f).pressable(item.onClick).padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ToneTile(item.icon, item.tone)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    repeat(4 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolActionDialog(
    tool: ActiveSuiteTool,
    pdfs: List<DocumentItem>,
    onDismiss: () -> Unit,
    onRun: (ActiveSuiteTool, List<DocumentItem>, String, String) -> Unit
) {
    val multiSelect = tool == ActiveSuiteTool.MERGE
    val selected = remember { mutableStateListOf<DocumentItem>() }
    var param1 by remember {
        mutableStateOf(
            when (tool) {
                ActiveSuiteTool.SPLIT -> "1"
                ActiveSuiteTool.COMPRESS -> CompressPreset.MEDIUM.name
                else -> ""
            }
        )
    }
    var param2 by remember { mutableStateOf(when (tool) { ActiveSuiteTool.SPLIT -> "2"; else -> "" }) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(toolTitle(tool), fontSize = 18.sp, fontWeight = FontWeight.Bold)

            if (pdfs.isEmpty()) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(tx("No compatible files found in storage yet.", "इस टूल के लिए ऐप में कोई फ़ाइल नहीं है। पहले होम से फ़ाइल जोड़ें।"), modifier = Modifier.padding(16.dp), fontSize = 13.sp)
                }
            } else {
                Text(
                    if (multiSelect) tx("Select 2 or more files (${selected.size} selected):", "2 या ज़्यादा फ़ाइलें चुनें (${selected.size} चुनी गईं):") else tx("Select a file:", "फ़ाइल चुनें:"),
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(modifier = Modifier.heightIn(max = 175.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(pdfs) { doc ->
                        val isSel = selected.contains(doc)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) Brand.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (multiSelect) {
                                    if (isSel) selected.remove(doc) else selected.add(doc)
                                } else {
                                    selected.clear()
                                    selected.add(doc)
                                }
                            }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = PdfRed, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(doc.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), fontSize = 13.5.sp)
                                if (isSel) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Brand, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            if (tool == ActiveSuiteTool.SPLIT) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PremiumInputField(value = param1, onValueChange = { param1 = it }, label = tx("From page", "पेज से"), modifier = Modifier.weight(1f))
                    PremiumInputField(value = param2, onValueChange = { param2 = it }, label = tx("To page", "पेज तक"), modifier = Modifier.weight(1f))
                }
            } else if (tool == ActiveSuiteTool.COMPRESS) {
                Text(tx("Compression Level:", "कंप्रेशन:"), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompressPreset.entries.forEach { preset ->
                        val isSel = param1 == preset.name
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) Brand.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = androidx.compose.foundation.BorderStroke(
                                if (isSel) 1.5.dp else 0.5.dp,
                                if (isSel) Brand else Color.Transparent
                            ),
                            modifier = Modifier.weight(1f).clickable { param1 = preset.name }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(preset.tag, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (isSel) Brand else MaterialTheme.colorScheme.onSurface)
                                Text(preset.title.substringBefore(' '), fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
            } else if (tool == ActiveSuiteTool.LOCK || tool == ActiveSuiteTool.UNLOCK) {
                PremiumInputField(value = param1, onValueChange = { param1 = it }, label = if (tool == ActiveSuiteTool.LOCK) tx("Password (4+ characters)", "पासवर्ड (4 या ज़्यादा अक्षर)") else tx("PDF password", "PDF का पासवर्ड"))
            } else if (tool == ActiveSuiteTool.WATERMARK) {
                PremiumInputField(value = param1, onValueChange = { param1 = it }, label = tx("Watermark text", "वॉटरमार्क टेक्स्ट"))
            }

            val valid = when {
                tool == ActiveSuiteTool.LOCK -> selected.isNotEmpty() && param1.trim().length >= 4
                tool == ActiveSuiteTool.UNLOCK -> selected.isNotEmpty() && param1.isNotEmpty()
                tool == ActiveSuiteTool.WATERMARK -> selected.isNotEmpty() && param1.isNotBlank() && param1.length <= 256
                tool == ActiveSuiteTool.SPLIT -> selected.isNotEmpty() &&
                    (param1.toIntOrNull() ?: 0) >= 1 && (param2.toIntOrNull() ?: 0) >= (param1.toIntOrNull() ?: 1)
                multiSelect -> selected.size >= 2
                else -> selected.isNotEmpty()
            }
            Button(
                enabled = valid,
                onClick = { onRun(tool, selected.toList(), param1, param2) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandFill),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(tx("Continue", "आगे बढ़ें"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

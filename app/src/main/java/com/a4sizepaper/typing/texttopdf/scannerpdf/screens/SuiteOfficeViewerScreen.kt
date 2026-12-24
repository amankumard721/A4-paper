package com.a4sizepaper.typing.texttopdf.scannerpdf.screens

import com.a4sizepaper.typing.texttopdf.ui.brandBrush
import com.a4sizepaper.typing.texttopdf.ui.SheetLook
import com.a4sizepaper.typing.texttopdf.ui.SheetTabs
import com.a4sizepaper.typing.texttopdf.ui.SheetGrid
import com.a4sizepaper.typing.texttopdf.ui.SheetFormulaBar
import kotlinx.coroutines.launch
import com.a4sizepaper.typing.texttopdf.ui.MakePdfButton
import com.a4sizepaper.typing.texttopdf.ui.PinchZoom
import com.a4sizepaper.typing.texttopdf.scannerpdf.problem
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import com.a4sizepaper.typing.texttopdf.ui.AppTopBar
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocType
import com.a4sizepaper.typing.texttopdf.scannerpdf.office.OfficeContent
import com.a4sizepaper.typing.texttopdf.scannerpdf.office.OfficeDocParser
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuiteOfficeViewerScreen(
    filePath: String,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onEditInA4: (() -> Unit)? = null,
    onMakePdf: (suspend () -> Unit)? = null,
    adBanner: @Composable () -> Unit = {},
    onBack: () -> Unit
) {
    val file = remember(filePath) { File(filePath) }
    val docType = remember(filePath) { DocType.fromFileName(file.name) ?: DocType.TXT }
    var content by remember { mutableStateOf<OfficeContent?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var selectedSheet by remember { mutableIntStateOf(0) }
    var converting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(filePath) {
        com.a4sizepaper.typing.texttopdf.scannerpdf.runTask { OfficeDocParser.parse(file, docType) }
            .onSuccess { content = it }
            .onFailure { errorMsg = problem(it) }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                colors = if (docType == DocType.XLSX) SheetLook.bar else TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, titleContentColor = MaterialTheme.colorScheme.onBackground),
                title = {
                    Column {
                        Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        Text(tx("${docType.label} Viewer", "${docType.label} रीडर"), style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tx("Back", "वापस"))
                    }
                },
                actions = {
                    if (onEditInA4 != null && (docType == DocType.DOCX || docType == DocType.XLSX)) {
                        TextButton(onClick = onEditInA4, colors = ButtonDefaults.textButtonColors(contentColor = if (docType == DocType.XLSX) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.primary)) {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tx("Edit", "एडिट"), fontWeight = FontWeight.SemiBold)
                        }
                    }
                    IconButton(onClick = onToggleBookmark) {
                        Icon(
                            if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = tx("Bookmark", "बुकमार्क"),
                            tint = if (isBookmarked && docType != DocType.XLSX) MaterialTheme.colorScheme.primary else LocalContentColor.current
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.navigationBarsPadding()) {
                    if (converting) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (onMakePdf != null && content != null) MakePdfButton(enabled = !converting, brush = if (docType == DocType.XLSX) SheetLook.brush else brandBrush) {
                        scope.launch {
                            converting = true
                            com.a4sizepaper.typing.texttopdf.scannerpdf.runTask { onMakePdf() }
                                .onFailure { android.widget.Toast.makeText(context, problem(it), android.widget.Toast.LENGTH_LONG).show() }
                            converting = false
                        }
                    }
                    adBanner()
                }
            }
        },
    ) { padding ->
        val workbook = content as? OfficeContent.ExcelWorkbook
        if (workbook != null) {
            val rows = workbook.sheets.getOrNull(selectedSheet)?.second.orEmpty()
            val cells = remember(rows) {
                buildMap { rows.forEachIndexed { r, line -> line.forEachIndexed { col, value -> if (value.isNotEmpty()) put(r to col, value) } } }
            }
            var cell by remember(selectedSheet) { mutableStateOf(0 to 0) }
            Column(Modifier.fillMaxSize().padding(padding)) {
                SheetFormulaBar(cell.first, cell.second, cells[cell].orEmpty())
                key(selectedSheet) {
                    SheetGrid(
                        cells, maxOf(rows.size + 5, 40), maxOf((rows.maxOfOrNull { it.size } ?: 0) + 2, 12), cell.first, cell.second,
                        Modifier.weight(1f).fillMaxWidth(),
                    ) { r, col -> cell = r to col }
                }
                SheetTabs(workbook.sheets.map { it.first }, selectedSheet) { selectedSheet = it }
            }
        } else PinchZoom(Modifier.fillMaxSize().padding(padding)) { Box(Modifier.fillMaxSize()) {
            when {
                errorMsg != null -> {
                    Text(
                        errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center).padding(24.dp)
                    )
                }
                content == null -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                content is OfficeContent.PlainText -> {
                    // One item per line keeps long files quick to open and scroll.
                    val lines = remember(content) {
                        (content as OfficeContent.PlainText).text.removePrefix("\uFEFF").lines()
                            .flatMap { if (it.length > 4000) it.chunked(4000) else listOf(it) }
                    }
                    LazyColumn(contentPadding = PaddingValues(16.dp)) {
                        items(lines) { line ->
                            Text(
                                line,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
                content is OfficeContent.WordDocument -> {
                    val paragraphs = (content as OfficeContent.WordDocument).paragraphs
                    if (paragraphs.isEmpty()) {
                        Text(tx("Empty document", "खाली दस्तावेज़"), modifier = Modifier.align(Alignment.Center))
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(paragraphs) { para ->
                                Text(para, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                content is OfficeContent.PowerPointDeck -> {
                    val slides = (content as OfficeContent.PowerPointDeck).slides
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(slides) { (num, texts) ->
                            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(tx("Slide $num", "स्लाइड $num"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.height(8.dp))
                                    if (texts.isEmpty()) {
                                        Text(tx("(No text content)", "(कोई टेक्स्ट नहीं)"), style = MaterialTheme.typography.bodySmall)
                                    } else {
                                        texts.forEach { t ->
                                            Text("• $t", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } }
    }
}

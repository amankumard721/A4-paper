package com.a4sizepaper.typing.texttopdf.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a4sizepaper.typing.texttopdf.data.SheetBook
import com.a4sizepaper.typing.texttopdf.data.sheetColumn
import com.a4sizepaper.typing.texttopdf.data.writeGridWorkbook
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpreadsheetScreen(
    book: SheetBook,
    onChange: (SheetBook) -> Unit,
    onBack: () -> Unit,
    onExport: (String) -> Unit,
) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var sheetIndex by rememberSaveable { mutableIntStateOf(0) }
    var row by rememberSaveable { mutableIntStateOf(0) }
    var column by rememberSaveable { mutableIntStateOf(0) }
    var edit by rememberSaveable { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    val sheet = book.sheets[sheetIndex.coerceIn(book.sheets.indices)]
    val rowCount = ((sheet.cells.keys.maxOfOrNull { it.first } ?: 0) + 6).coerceIn(20, 2000)
    val columnCount = ((sheet.cells.keys.maxOfOrNull { it.second } ?: 0) + 3).coerceIn(8, 64)
    val cell = row to column
    val value = sheet.cells[cell].orEmpty()
    val savedLabel = tr("Excel copy saved", "Excel कॉपी सहेजी गई")
    val failedLabel = tr("Could not save the Excel copy.", "Excel कॉपी सहेजी नहीं जा सकी।")
    val save =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            )
        ) { uri ->
            if (uri != null && !saving) {
                val snapshot = book
                saving = true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val target =
                                checkNotNull(context.contentResolver.openOutputStream(uri, "w"))
                            target.use { writeGridWorkbook(snapshot, it) }
                        }
                        onChange(snapshot.copy(dirty = false))
                        launch { snackbar.showSnackbar(savedLabel) }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        failure = failedLabel
                    } finally {
                        saving = false
                    }
                }
            }
        }
    val back = {
        if (!saving) {
            if (book.dirty) confirmExit = true else onBack()
        }
    }
    BackHandler(onBack = back)
    Scaffold(
        containerColor = c.bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            AppTopBar(
                colors = SheetLook.bar,
                title = {
                    Column {
                        Text(book.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (book.dirty) tr("Unsaved changes", "बदलाव सहेजे नहीं गए")
                            else tr("Spreadsheet", "स्प्रेडशीट"),
                            style = MaterialTheme.typography.labelSmall,
                            color = androidx.compose.ui.graphics.Color.White.copy(alpha = .8f),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(back, enabled = !saving) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back", "वापस"))
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            save.launch(book.title.replace(Regex("[/\\\\:*?\"<>|]"), "_") + ".xlsx")
                        },
                        enabled = !saving,
                    ) {
                        Icon(Icons.Rounded.SaveAlt, tr("Save Excel copy", "Excel कॉपी सहेजें"))
                    }
                    Box {
                        IconButton(onClick = { menu = true }, enabled = !saving) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                tr("Spreadsheet options", "स्प्रेडशीट विकल्प"),
                            )
                        }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(tr("Export PDF", "PDF बनाएँ")) },
                                onClick = {
                                    menu = false
                                    onExport("save")
                                },
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("Print", "प्रिंट")) },
                                onClick = {
                                    menu = false
                                    onExport("print")
                                },
                                leadingIcon = { Icon(Icons.Rounded.Print, null) },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("Workbook details", "वर्कबुक की जानकारी")) },
                                onClick = {
                                    menu = false
                                    showInfo = true
                                },
                                leadingIcon = { Icon(Icons.Rounded.Info, null) },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            SheetFormulaBar(row, column, value, onEdit = { if (!saving) edit = value })
            key(sheetIndex) {
                SheetGrid(
                    sheet.cells, rowCount, columnCount, row, column, Modifier.weight(1f).fillMaxWidth(),
                    onOpen = { if (!saving) edit = value },
                ) { r, col ->
                    if (!saving) {
                        row = r
                        column = col
                    }
                }
            }
            SheetTabs(book.sheets.map { it.name }, sheetIndex) {
                sheetIndex = it
                row = 0
                column = 0
            }
            Surface(color = c.surface) { Column {
                MakePdfButton(enabled = !saving, brush = SheetLook.brush) { onExport("save") }
            } }
        }
    }

    edit?.let { input ->
        SoftDialog(
            onDismissRequest = { edit = null },
            title = { Text(sheetColumn(column) + (row + 1)) },
            text = {
                OutlinedTextField(
                    input,
                    { edit = it.take(32767) },
                    label = { Text(tr("Cell value", "सेल का मान")) },
                    maxLines = 5,
                )
            },
            confirmButton = {
                DialogConfirm(
                    onClick = {
                        val cells = sheet.cells.toMutableMap()
                        if (input.isEmpty()) cells.remove(cell) else cells[cell] = input
                        val updated = book.sheets.toMutableList()
                        updated[sheetIndex] = sheet.copy(cells = cells)
                        if (input != value) onChange(book.copy(sheets = updated, dirty = true))
                        edit = null
                    }
                ) {
                    Text(tr("Apply", "लागू करें"))
                }
            },
            dismissButton = {
                DialogCancel(onClick = { edit = null }) { Text(tr("Cancel", "रद्द करें")) }
            },
        )
    }
    if (showInfo)
        SoftDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(tr("Workbook details", "वर्कबुक की जानकारी")) },
            text = {
                Column(
                    Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        tr(
                            "Excel export saves a new XLSX with visible cell values. Formulas, charts and original formatting are not included.",
                            "नई XLSX में दिखाई देने वाले सेल मान सहेजे जाते हैं। फ़ॉर्मूले, चार्ट और मूल फ़ॉर्मैटिंग इसमें शामिल नहीं हैं।",
                        )
                    )
                    book.warnings.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                DialogConfirm(onClick = { showInfo = false }) { Text(tr("Close", "बंद करें")) }
            },
        )
    if (confirmExit)
        SoftDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(tr("Discard unsaved changes?", "बिना सहेजे बदलाव हटाएँ?")) },
            confirmButton = { DialogConfirm(onClick = onBack) { Text(tr("Discard", "हटाएँ")) } },
            dismissButton = {
                DialogCancel(onClick = { confirmExit = false }) {
                    Text(tr("Keep editing", "संपादन जारी रखें"))
                }
            },
        )
    failure?.let { message ->
        SoftDialog(
            onDismissRequest = { failure = null },
            text = { Text(message) },
            confirmButton = {
                DialogConfirm(onClick = { failure = null }) { Text(tr("OK", "ठीक है")) }
            },
        )
    }
}

/** The next thing most people want from a sheet, so it is not left inside a menu. */
@Composable
internal fun MakePdfButton(enabled: Boolean = true, brush: androidx.compose.ui.graphics.Brush = brandBrush, onClick: () -> Unit) {
    Surface(
        onClick = onClick, enabled = enabled, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        color = androidx.compose.ui.graphics.Color.Transparent, contentColor = AppTheme.colors.onAccent,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            Modifier.background(brush).heightIn(min = 52.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(tr("Make PDF", "PDF बनाएँ"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

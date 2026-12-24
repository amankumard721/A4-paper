package com.a4sizepaper.typing.texttopdf.scannerpdf.screens

import androidx.activity.compose.BackHandler
import com.a4sizepaper.typing.texttopdf.ui.Tone
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PdfLockedPlaceholder
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PdfPasswordPromptDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumInputField
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumModalDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.rememberPdfUnlockController
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.EditableTextBlock
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.a4sizepaper.typing.texttopdf.ui.AppTopBar
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuitePdfTextEditorScreen(
    filePath: String,
    outputDir: File,
    adBanner: @Composable () -> Unit = {},
    onBack: () -> Unit,
    onSavedNewFile: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(filePath) { File(filePath) }
    val unlock = rememberPdfUnlockController(filePath)
    val activeFile = remember(unlock.activePath) { File(unlock.activePath) }

    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val blocksByPage = remember { mutableStateMapOf<Int, List<EditableTextBlock>>() }
    val undoStack = remember { mutableStateListOf<Pair<Int, List<EditableTextBlock>>>() }
    val redoStack = remember { mutableStateListOf<Pair<Int, List<EditableTextBlock>>>() }

    var selectedBlockId by remember { mutableStateOf<String?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editInputText by remember { mutableStateOf("") }
    var showColorDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val (rendererHolder, rendererLoading) = rememberSuitePdfRenderer(activeFile, unlock) { renderer ->
        pageCount = renderer.pageCount
        currentPage = currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    }
    DisposableEffect(pageBitmap) {
        val rendered = pageBitmap
        onDispose { rendered?.recycle() }
    }

    LaunchedEffect(currentPage, rendererHolder) {
        val renderer = rendererHolder ?: return@LaunchedEffect
        selectedBlockId = null
        val bmp = withContext(Dispatchers.IO) {
            synchronized(renderer) {
                renderer.openPage(currentPage).use { page ->
                    val w = (page.width * 2).coerceAtMost(1800)
                    val h = (page.height * 2).coerceAtMost(2500)
                    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    b.eraseColor(AndroidColor.WHITE)
                    page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    b
                }
            }
        }
        pageBitmap = bmp

        val page = currentPage
        if (!blocksByPage.containsKey(page)) {
            var extracted = runCatching { PdfToolkitEngine.extractTextBlocks(activeFile, currentPage) }.getOrDefault(emptyList())
            if (extracted.isEmpty()) {
                extracted = runCatching {
                    val img = InputImage.fromBitmap(bmp, 0)
                    val res = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { it.process(img).await() }
                    res.textBlocks.mapIndexedNotNull { idx, tb ->
                        val box = tb.boundingBox ?: return@mapIndexedNotNull null
                        val nx = (box.left.toFloat() / bmp.width).coerceIn(0f, 0.95f)
                        val ny = (box.top.toFloat() / bmp.height).coerceIn(0f, 0.95f)
                        val nw = (box.width().toFloat() / bmp.width).coerceIn(0.05f, 1f - nx)
                        val nh = (box.height().toFloat() / bmp.height).coerceIn(0.02f, 0.35f)
                        EditableTextBlock(
                            id = "ocr_${currentPage}_$idx",
                            pageIndex = currentPage,
                            originalText = tb.text,
                            currentText = tb.text,
                            normX = nx, normY = ny, normW = nw, normH = nh,
                            origNormX = nx, origNormY = ny, origNormW = nw, origNormH = nh,
                            fontSizePt = 14f
                        )
                    }
                }.getOrDefault(emptyList())
            }
            // Reading the page can take a while: skip it if the page was changed, keep what was written meanwhile.
            ensureActive()
            blocksByPage[page] = extracted + blocksByPage[page].orEmpty()
        }
    }

    val currentBlocks = blocksByPage[currentPage] ?: emptyList()
    val visibleBlocks = currentBlocks.filter { !it.isDeleted }
    val selectedBlock = visibleBlocks.firstOrNull { it.id == selectedBlockId }
    val hasChanges = blocksByPage.values.flatten().any { it.isModified }

    fun updateCurrentBlocks(newList: List<EditableTextBlock>) {
        undoStack.add(currentPage to currentBlocks)
        redoStack.clear()
        blocksByPage[currentPage] = newList
    }

    fun addText(x: Float, y: Float) {
        val left = x.coerceIn(0f, 0.85f)
        val top = y.coerceIn(0f, 0.95f)
        val block = EditableTextBlock(
            id = "new_${System.currentTimeMillis()}",
            pageIndex = currentPage,
            originalText = "",
            currentText = "",
            normX = left, normY = top, normW = (0.95f - left).coerceAtMost(0.5f), normH = 0.04f,
            origNormX = left, origNormY = top, origNormW = 0.4f, origNormH = 0.04f,
            fontSizePt = 16f,
            isNew = true
        )
        updateCurrentBlocks(currentBlocks + block)
        selectedBlockId = block.id
        editInputText = ""
        showEditDialog = true
    }

    /** A box that was opened but never written in is not left behind on the page. */
    fun closeTextDialog() {
        showEditDialog = false
        val block = selectedBlock ?: return
        if (block.isNew && block.currentText.isBlank()) {
            blocksByPage[currentPage] = currentBlocks.filter { it.id != block.id }
            undoStack.removeLastOrNull()
            selectedBlockId = null
        }
    }

    fun updateSelected(transform: (EditableTextBlock) -> EditableTextBlock) {
        val sel = selectedBlock ?: return
        updateCurrentBlocks(currentBlocks.map { if (it.id == sel.id) transform(it) else it })
    }

    val selectedNow by rememberUpdatedState(selectedBlockId)
    val addTextNow by rememberUpdatedState<(Float, Float) -> Unit>({ x, y -> addText(x, y) })

    var confirmDiscard by remember { mutableStateOf(false) }
    val leave = { if (hasChanges && !isSaving) confirmDiscard = true else if (!isSaving) onBack() }
    BackHandler(onBack = leave)
    if (confirmDiscard) {
        PremiumModalDialog(
            title = tx("Leave without saving?", "बिना सेव किए बाहर जाएँ?"),
            icon = Icons.Default.Delete,
            onDismiss = { confirmDiscard = false },
            confirmText = tx("Leave", "बाहर जाएँ"),
            onConfirm = { confirmDiscard = false; onBack() }
        ) { Text(tx("What you wrote on this PDF is not saved yet.", "इस PDF पर लिखा हुआ अभी सेव नहीं हुआ है।"), fontSize = 13.sp) }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = {},
                navigationIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = leave) {
                            Icon(Icons.Default.Close, contentDescription = tx("Close", "बंद करें"))
                        }
                        IconButton(onClick = { showHelpDialog = true }) {
                            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = tx("Help", "मदद"))
                        }
                    }
                },
                actions = {
                    IconButton(
                        enabled = undoStack.isNotEmpty(),
                        onClick = {
                            val (pg, prev) = undoStack.removeAt(undoStack.lastIndex)
                            redoStack.add(pg to (blocksByPage[pg] ?: emptyList()))
                            blocksByPage[pg] = prev
                            currentPage = pg
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = tx("Undo", "पहले जैसा"))
                    }
                    IconButton(
                        enabled = redoStack.isNotEmpty(),
                        onClick = {
                            val (pg, next) = redoStack.removeAt(redoStack.lastIndex)
                            undoStack.add(pg to (blocksByPage[pg] ?: emptyList()))
                            blocksByPage[pg] = next
                            currentPage = pg
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = tx("Redo", "फिर से"))
                    }
                    Spacer(Modifier.width(4.dp))
                    FilledTonalButton(
                        enabled = hasChanges && !isSaving,
                        onClick = {
                            scope.launch {
                                isSaving = true
                                val out = File(outputDir, "${file.nameWithoutExtension}_text_${System.currentTimeMillis()}.pdf")
                                runCatching { PdfToolkitEngine.applyTextEdits(activeFile, out, blocksByPage) }
                                    .onSuccess { saved ->
                                        isSaving = false
                                        onSavedNewFile(saved.absolutePath)
                                    }
                                    .onFailure {
                                        isSaving = false
                                        Toast.makeText(context, tx("Could not save. Please try again.", "सहेजा नहीं जा सका। दोबारा कोशिश करें।"), Toast.LENGTH_LONG).show()
                                    }
                            }
                        },
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(if (isSaving) tx("Saving…", "सहेज रहे हैं…") else tx("Save", "सहेजें"))
                    }
                }
            )
        },
        bottomBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface).navigationBarsPadding()) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        enabled = selectedBlock != null,
                        onClick = { updateSelected { it.copy(isBold = !it.isBold) } }
                    ) {
                        Text("B", fontSize = 18.sp, fontWeight = if (selectedBlock?.isBold == true) FontWeight.ExtraBold else FontWeight.Medium)
                    }
                    IconButton(
                        enabled = selectedBlock != null,
                        onClick = { updateSelected { it.copy(fontSizePt = (it.fontSizePt - 2f).coerceAtLeast(6f)) } }
                    ) {
                        Text("A⁻", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                    IconButton(
                        enabled = selectedBlock != null,
                        onClick = { updateSelected { it.copy(fontSizePt = (it.fontSizePt + 2f).coerceAtMost(72f)) } }
                    ) {
                        Text("A⁺", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                    IconButton(onClick = {
                        addText(0.1f, 0.1f)
                    }) {
                        Icon(Icons.Default.PostAdd, contentDescription = tx("Add text", "टेक्स्ट जोड़ें"))
                    }
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(selectedBlock?.colorArgb ?: AndroidColor.BLACK))
                            .border(1.dp, Color.Gray, RoundedCornerShape(4.dp))
                            .clickable(enabled = selectedBlock != null) { showColorDialog = true }
                    )
                    TextButton(
                        enabled = pageCount > 1,
                        onClick = { currentPage = (currentPage + 1) % pageCount.coerceAtLeast(1) }
                    ) {
                        Text("${currentPage + 1}/$pageCount", fontSize = 12.sp)
                    }
                    IconButton(
                        enabled = selectedBlock != null,
                        onClick = {
                            editInputText = selectedBlock?.currentText.orEmpty()
                            showEditDialog = true
                        }
                    ) {
                        Icon(Icons.Default.Keyboard, contentDescription = tx("Edit Text", "टेक्स्ट बदलें"))
                    }
                }
                adBanner()
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            val bmp = pageBitmap
            if (rendererLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (unlock.isLocked && rendererHolder == null) {
                PdfLockedPlaceholder(
                    fileName = file.name,
                    onEnterPassword = { unlock.showPrompt = true },
                    onBack = onBack
                )
            } else if (unlock.errorMsg != null) {
                Text(unlock.errorMsg!!, color = MaterialTheme.colorScheme.error)
            } else if (bmp == null) {
                CircularProgressIndicator()
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                        .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                        .background(Color.White)
                ) {
                    val boxW = constraints.maxWidth.toFloat()
                    val boxH = constraints.maxHeight.toFloat()
                    val density = LocalDensity.current.density

                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = tx("Editable PDF Page", "बदलने योग्य PDF पेज"),
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize().pointerInput(currentPage) {
                            detectTapGestures { tap ->
                                if (selectedNow != null) selectedBlockId = null
                                else addTextNow(tap.x / size.width, tap.y / size.height)
                            }
                        }
                    )

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                        for (blk in visibleBlocks) {
                            val isSel = blk.id == selectedBlockId
                            val left = blk.normX * size.width
                            val top = blk.normY * size.height
                            val w = blk.normW * size.width
                            val h = blk.normH * size.height

                            if (blk.isModified && !blk.isNew) {
                                drawRect(
                                    color = Color.White,
                                    topLeft = Offset(blk.origNormX * size.width, blk.origNormY * size.height),
                                    size = Size(blk.origNormW * size.width, blk.origNormH * size.height)
                                )
                            }
                            drawRect(
                                color = if (isSel) Color(0xFFD32F2F) else Color(0x99666666),
                                topLeft = Offset(left, top),
                                size = Size(w, h),
                                style = Stroke(width = if (isSel) 3.5f else 2f, pathEffect = dash)
                            )
                        }
                    }

                    for (blk in visibleBlocks) {
                        val isSel = blk.id == selectedBlockId
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset((blk.normX * boxW).roundToInt(), (blk.normY * boxH).roundToInt())
                                }
                                .size(
                                    width = (blk.normW * boxW / density).dp.coerceAtLeast(24.dp),
                                    height = (blk.normH * boxH / density).dp.coerceAtLeast(20.dp)
                                )
                                .then(
                                    if (isSel) {
                                        Modifier.pointerInput(blk.id) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                val dx = dragAmount.x / boxW
                                                val dy = dragAmount.y / boxH
                                                updateSelected {
                                                    it.copy(
                                                        normX = (it.normX + dx).coerceIn(0f, 0.95f),
                                                        normY = (it.normY + dy).coerceIn(0f, 0.95f)
                                                    )
                                                }
                                            }
                                        }
                                    } else Modifier
                                )
                                .clickable {
                                    if (isSel) {
                                        editInputText = blk.currentText
                                        showEditDialog = true
                                    } else {
                                        selectedBlockId = blk.id
                                    }
                                }
                        ) {
                            if (blk.isModified && !blk.isDeleted) {
                                Text(
                                    text = blk.currentText,
                                    color = Color(blk.colorArgb),
                                    fontSize = (blk.fontSizePt * 0.65f).sp,
                                    fontWeight = if (blk.isBold) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (selectedBlock != null) {
                        Surface(
                            shadowElevation = 8.dp,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp, start = 8.dp, end = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FloatingToolBtn(tx("Edit", "बदलें"), Icons.Default.Edit) {
                                    editInputText = selectedBlock.currentText
                                    showEditDialog = true
                                }
                                Column(
                                    modifier = Modifier.clickable {
                                        updateSelected { it.copy(fontSizePt = if (it.fontSizePt >= 28f) 12f else it.fontSizePt + 2f) }
                                    },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("${selectedBlock.fontSizePt.toInt()}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(tx("Size", "आकार"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FloatingToolBtn(tx("Bold", "बोल्ड"), Icons.Default.FormatBold) {
                                    updateSelected { it.copy(isBold = !it.isBold) }
                                }
                                FloatingToolBtn(tx("Color", "रंग"), Icons.Default.FormatColorText) {
                                    showColorDialog = true
                                }
                                FloatingToolBtn(tx("Duplicate", "दूसरी कॉपी"), Icons.Default.ContentCopy) {
                                    val dup = selectedBlock.copy(
                                        id = "dup_${System.currentTimeMillis()}",
                                        normY = (selectedBlock.normY + 0.04f).coerceAtMost(0.92f),
                                        origNormY = (selectedBlock.normY + 0.04f).coerceAtMost(0.92f),
                                        isNew = true
                                    )
                                    updateCurrentBlocks(currentBlocks + dup)
                                    selectedBlockId = dup.id
                                }
                                FloatingToolBtn(tx("Delete", "हटाएँ"), Icons.Default.Delete) {
                                    updateSelected { it.copy(isDeleted = true) }
                                    selectedBlockId = null
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog && selectedBlock != null) {
        PremiumModalDialog(
            title = if (selectedBlock.isNew) tx("Write text", "टेक्स्ट लिखें") else tx("Edit text", "टेक्स्ट बदलें"),
            subtitle = tx("Size ${selectedBlock.fontSizePt.toInt()} pt", "आकार ${selectedBlock.fontSizePt.toInt()} pt"),
            icon = Icons.Default.Edit,
            iconTint = Tone.BLUE.ink,
            onDismiss = { closeTextDialog() },
            confirmText = tx("Done", "हो गया"),
            onConfirm = {
                val updated = editInputText
                if (updated.isBlank() && selectedBlock.isNew) closeTextDialog()
                else {
                    showEditDialog = false
                    updateSelected { it.copy(currentText = updated) }
                }
            }
        ) {
            PremiumInputField(
                value = editInputText,
                onValueChange = { editInputText = it },
                label = tx("Your text", "अपना टेक्स्ट"),
                singleLine = false,
                minLines = 2,
                maxLines = 6
            )
        }
    }

    if (showColorDialog && selectedBlock != null) {
        val colors = listOf(
            "Black" to AndroidColor.BLACK,
            "Red" to AndroidColor.rgb(221, 32, 42),
            "Blue" to AndroidColor.rgb(21, 101, 192),
            "Green" to AndroidColor.rgb(27, 163, 99),
            "Gray" to AndroidColor.DKGRAY
        )
        PremiumModalDialog(
            title = tx("Text colour", "टेक्स्ट का रंग"),
            icon = Icons.Default.FormatColorText,
            iconTint = Tone.VIOLET.ink,
            onDismiss = { showColorDialog = false }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                colors.forEach { (_, cInt) ->
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(cInt))
                            .border(
                                width = if (selectedBlock.colorArgb == cInt) 3.dp else 1.dp,
                                color = if (selectedBlock.colorArgb == cInt) Color(0xFFDD202A) else Color.LightGray,
                                shape = CircleShape
                            )
                            .clickable {
                                updateSelected { it.copy(colorArgb = cInt) }
                                showColorDialog = false
                            }
                    )
                }
            }
        }
    }

    if (showHelpDialog) {
        PremiumModalDialog(
            title = tx("Writing on a PDF", "PDF पर कैसे लिखें"),
            icon = Icons.AutoMirrored.Filled.HelpOutline,
            iconTint = Tone.BLUE.ink,
            onDismiss = { showHelpDialog = false }
        ) {
            Text(
                tx(
                    "Tap an empty place to write there. Tap a dashed box to choose it, then drag it or change its text, size and colour. Tap Save when finished.",
                    "खाली जगह पर टैप करके वहीं लिखें। पुराने टेक्स्ट के डिब्बे पर टैप करके उसे चुनें, फिर खिसकाएँ या उसका टेक्स्ट, आकार और रंग बदलें। अंत में सहेजें दबाएँ।",
                ),
                fontSize = 13.5.sp
            )
        }
    }

    PdfPasswordPromptDialog(file = file, controller = unlock)
}

@Composable
private fun FloatingToolBtn(label: String, icon: ImageVector, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable { onClick() }.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

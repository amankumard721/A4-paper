package com.a4sizepaper.typing.texttopdf.scannerpdf.screens

import androidx.compose.foundation.selection.selectable
import com.a4sizepaper.typing.texttopdf.ui.Tone
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import com.a4sizepaper.typing.texttopdf.data.decodeDocumentBitmap
import com.a4sizepaper.typing.texttopdf.scannerpdf.SuiteLanguage
import com.a4sizepaper.typing.texttopdf.scannerpdf.problem
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import com.a4sizepaper.typing.texttopdf.ui.AppTopBar
import com.a4sizepaper.typing.texttopdf.scannerpdf.label
import androidx.activity.compose.BackHandler
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.MediaActionSound
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.SelectPhotos
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumModalDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.ExcelGreen
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.Brand
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.BrandFill
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.BrandOnDark
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.a4sizepaper.typing.texttopdf.data.recognizeDocumentImage
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private enum class ScanMode(private val labelEn: String) {
    DOCUMENT("Document"),
    BOOK("Book"),
    ID_CARD("ID Card"),
    SIGNATURE("Signature"),
    QR_CODE("QR Code"),
    OCR("OCR");

    val label: String get() = label(labelEn)
}

private enum class IdCardSideMode { SINGLE, TWO_SIDE }

private enum class ScanProcessMode(private val titleEn: String) {
    AUTO_EDGE_COLOR("Auto trim edges + color filter"),
    COLOR_ONLY("Apply document color filter only"),
    NONE("Do not apply any auto processing");

    val title: String get() = label(titleEn)
}

private enum class FlashOption(private val labelEn: String, val mode: Int) {
    OFF("Off", ImageCapture.FLASH_MODE_OFF),
    ON("On", ImageCapture.FLASH_MODE_ON),
    AUTO("Auto", ImageCapture.FLASH_MODE_AUTO);

    val label: String get() = label(labelEn)
}

private enum class ScanQuality(private val labelEn: String, val jpegQuality: Int) {
    LOW("Low", 65),
    MEDIUM("Medium", 80),
    HIGH("High", 90),
    HD("HD", 98);

    val label: String get() = label(labelEn)
}

private enum class OcrLanguage(private val labelEn: String) {
    ENGLISH("English (Latin)"),
    HINDI("Hindi / Devanagari");

    val label: String get() = label(labelEn)
}

private enum class ScanFilter(private val labelEn: String) {
    ORIGINAL("Original"),
    MAGIC("Magic Color"),
    LIGHTEN("Lighten"),
    GRAY("Grayscale"),
    BW("Black & White");

    val label: String get() = label(labelEn)
}

private enum class ReviewTool { FILTERS, ADJUST, CROP, SIGN }

private data class ScannedPage(
    val file: File,
    val filter: ScanFilter = ScanFilter.MAGIC,
    val rotationDeg: Int = 0,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val corners: List<Offset> = WHOLE_PHOTO,
    val signStrokes: List<List<Pair<Float, Float>>> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuiteScannerOcrScreen(
    outputDir: File,
    initialFiles: List<File> = emptyList(),
    startWithIdCard: Boolean = false,
    onEditText: (String) -> Unit = {},
    onBack: () -> Unit,
    onOperationComplete: (title: String, path: String, origBytes: Long) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var cameraBlocked by remember { mutableStateOf(false) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
        // After "Don't allow" twice Android stops asking, and only its settings page can help.
        cameraBlocked = !granted && (context as? android.app.Activity)
            ?.let { !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA) } == true
    }
    LaunchedEffect(Unit) { if (!hasCameraPerm && initialFiles.isEmpty()) permLauncher.launch(Manifest.permission.CAMERA) }

    val scannedPages = remember {
        mutableStateListOf<ScannedPage>().apply {
            initialFiles.forEach { add(ScannedPage(it, filter = ScanFilter.MAGIC)) }
        }
    }
    var inReviewMode by remember { mutableStateOf(initialFiles.isNotEmpty()) }
    val scanCache = remember(context) {
        java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "scan-session-").toFile()
    }
    val pickerCopies = remember {
        initialFiles.filter { it.parentFile == context.cacheDir && it.name.startsWith("selected_photo_") }.toMutableList()
    }
    DisposableEffect(scanCache) {
        onDispose {
            scanCache.deleteRecursively()
            pickerCopies.forEach { it.delete() }
        }
    }
    var reviewIdx by remember { mutableIntStateOf(0) }
    // Photos shared into the app during a scan join it; they must not replace the pages already taken.
    LaunchedEffect(initialFiles) {
        val added = initialFiles.filter { file -> file !in pickerCopies && scannedPages.none { it.file == file } }
        if (added.isNotEmpty()) {
            pickerCopies.addAll(added)
            added.forEach { scannedPages.add(ScannedPage(it, filter = ScanFilter.MAGIC)) }
            reviewIdx = scannedPages.lastIndex
            inReviewMode = true
        }
    }
    var activeTool by remember { mutableStateOf(ReviewTool.FILTERS) }

    var scanMode by remember { mutableStateOf(if (startWithIdCard) ScanMode.ID_CARD else ScanMode.DOCUMENT) }
    var idCardSide by remember { mutableStateOf(IdCardSideMode.TWO_SIDE) }
    var processMode by remember { mutableStateOf(ScanProcessMode.AUTO_EDGE_COLOR) }
    var ocrLanguage by remember { mutableStateOf(if (SuiteLanguage.hindi) OcrLanguage.HINDI else OcrLanguage.ENGLISH) }
    var flashOption by remember { mutableStateOf(FlashOption.OFF) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }
    var captureSound by remember { mutableStateOf(true) }
    var autoFocus by remember { mutableStateOf(true) }
    var autoCrop by remember { mutableStateOf(true) }
    var defaultRotation by remember { mutableIntStateOf(0) }
    var spiralGuide by remember { mutableStateOf(false) }
    var spiritLevel by remember { mutableStateOf(true) }
    var scanQuality by remember { mutableStateOf(ScanQuality.HIGH) }
    var timerSeconds by remember { mutableIntStateOf(0) }
    var countdownRemaining by remember { mutableIntStateOf(0) }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showCustomGallery by remember { mutableStateOf(false) }
    var qrResultValue by remember { mutableStateOf<String?>(null) }

    var ocrText by remember { mutableStateOf("") }
    val recognizers = remember { mutableMapOf<OcrLanguage, TextRecognizer>() }
    DisposableEffect(Unit) { onDispose { recognizers.values.forEach { it.close() } } }
    var isProcessing by remember { mutableStateOf(false) }
    var idFrontPending by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val exitScanner = {
        if (inReviewMode) inReviewMode = false
        else if (scannedPages.isNotEmpty()) confirmDiscard = true
        else onBack()
    }
    BackHandler { if (!isProcessing) exitScanner() }
    if (confirmDiscard) {
        PremiumModalDialog(
            title = tx("Discard this scan?", "यह स्कैन हटाएँ?"),
            subtitle = tx("${scannedPages.size} unsaved page(s)", "${scannedPages.size} पेज सेव नहीं हैं"),
            icon = Icons.Default.Delete,
            onDismiss = { confirmDiscard = false },
            confirmText = tx("Discard", "हटाएँ"),
            onConfirm = onBack,
        ) { Text(tx("You can return to the scan and save it as a PDF.", "आप वापस जाकर इसे PDF में सेव कर सकते हैं।")) }
    }

    fun recognizePages(files: List<File>) {
        val language = ocrLanguage
        isProcessing = true
        scope.launch {
            try {
                val recognizer = recognizers.getOrPut(language) {
                    if (language == OcrLanguage.HINDI) {
                        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
                    } else {
                        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    }
                }
                for (file in files) {
                    val text = recognizeDocumentImage(recognizer, file).trim()
                    if (text.isNotBlank()) ocrText = listOf(ocrText, text).filter { it.isNotBlank() }.joinToString("\n\n")
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val waiting = com.a4sizepaper.typing.texttopdf.data.readerIsDownloading(error)
                if (waiting) recognizers[language]?.let { com.a4sizepaper.typing.texttopdf.data.requestReader(context, it) }
                Toast.makeText(
                    context,
                    if (waiting) tx("The reader is being downloaded once. Stay online and try again in a minute.", "रीडर एक बार डाउनलोड हो रहा है। इंटरनेट चालू रखें और एक मिनट बाद फिर कोशिश करें।")
                    else tx("Could not recognize text in this image.", "इस फ़ोटो का टेक्स्ट नहीं पढ़ा जा सका।"),
                    Toast.LENGTH_LONG,
                ).show()
            } finally {
                isProcessing = false
                if (scannedPages.isNotEmpty()) {
                    reviewIdx = scannedPages.lastIndex
                    inReviewMode = true
                }
            }
        }
    }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    var lastThumbBmp by remember { mutableStateOf<Bitmap?>(null) }
    val lastFile = scannedPages.lastOrNull()?.file
    LaunchedEffect(lastFile?.absolutePath) {
        if (lastFile != null) {
            lastThumbBmp = withContext(Dispatchers.IO) { decodeDocumentBitmap(lastFile, 160) }
        } else {
            lastThumbBmp = null
        }
    }

    var tiltX by remember { mutableFloatStateOf(0f) }
    DisposableEffect(spiritLevel) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                tiltX = event.values[0].coerceIn(-5f, 5f)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (spiritLevel && accel != null) sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    val shutterSound = remember { runCatching { MediaActionSound() }.getOrNull() }
    DisposableEffect(Unit) {
        onDispose { runCatching { shutterSound?.release() } }
    }

    /** Puts two pages on one A4 sheet and leaves every other scanned page alone. */
    fun combinePages(first: Int, second: Int) {
        if (first !in scannedPages.indices || second !in scannedPages.indices || first == second) return
        val front = scannedPages[first]
        val back = scannedPages[second]
        isProcessing = true
        scope.launch {
            try {
                val combined = withContext(Dispatchers.IO) { combineIdFrontBack(scanCache, front, back) }
                if (combined == null) {
                    Toast.makeText(context, tx("Could not combine these pages.", "ये पेज जुड़ नहीं सके।"), Toast.LENGTH_SHORT).show()
                } else {
                    scannedPages.remove(back)
                    val index = scannedPages.indexOf(front).coerceAtLeast(0)
                    scannedPages[index] = ScannedPage(combined, filter = ScanFilter.ORIGINAL)
                    idFrontPending = false
                    reviewIdx = index
                    inReviewMode = true
                    Toast.makeText(context, tx("Front and back are on one page.", "आगे और पीछे का हिस्सा एक पेज पर आ गया।"), Toast.LENGTH_SHORT).show()
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                Toast.makeText(context, tx("Could not combine these pages.", "ये पेज जुड़ नहीं सके।"), Toast.LENGTH_SHORT).show()
            } finally {
                isProcessing = false
            }
        }
    }

    fun executeCapture() {
        val cap = imageCapture ?: return
        cap.flashMode = flashOption.mode
        cap.targetRotation = previewViewRef?.display?.rotation ?: android.view.Surface.ROTATION_0
        val captureMode = scanMode
        val captureProcess = processMode
        val captureRotation = defaultRotation
        val jpegQuality = scanQuality.jpegQuality
        val trimEdges = autoCrop && captureProcess == ScanProcessMode.AUTO_EDGE_COLOR
        isProcessing = true
        if (captureSound) runCatching { shutterSound?.play(MediaActionSound.SHUTTER_CLICK) }
        val photoFile = File(scanCache, "scan_${System.currentTimeMillis()}.jpg")
        cap.takePicture(
            ImageCapture.OutputFileOptions.Builder(photoFile)
                .setMetadata(ImageCapture.Metadata().apply { isReversedHorizontal = false })
                .build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    if (!scanCache.exists()) {
                        photoFile.delete()
                        return
                    }
                    if (captureMode == ScanMode.QR_CODE) {
                        scope.launch {
                            val recognizer = BarcodeScanning.getClient()
                            try {
                                val image = withContext(Dispatchers.IO) {
                                    InputImage.fromFilePath(context, Uri.fromFile(photoFile))
                                }
                                val result = recognizer.process(image).await()
                                val value = result.firstNotNullOfOrNull { it.rawValue?.takeIf(String::isNotBlank) }
                                if (value != null) qrResultValue = value
                                else Toast.makeText(context, tx("No QR code detected.", "कोई QR कोड नहीं मिला।"), Toast.LENGTH_SHORT).show()
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                val waiting = com.a4sizepaper.typing.texttopdf.data.readerIsDownloading(error)
                                if (waiting) com.a4sizepaper.typing.texttopdf.data.requestReader(context, recognizer)
                                Toast.makeText(
                                    context,
                                    if (waiting) tx("The reader is being downloaded once. Stay online and try again in a minute.", "रीडर एक बार डाउनलोड हो रहा है। इंटरनेट चालू रखें और एक मिनट बाद फिर कोशिश करें।")
                                    else tx("Could not scan this QR code.", "यह QR कोड स्कैन नहीं हो सका।"),
                                    Toast.LENGTH_LONG,
                                ).show()
                            } finally {
                                recognizer.close()
                                photoFile.delete()
                                isProcessing = false
                            }
                        }
                        return
                    }

                    val filter = when {
                        captureMode == ScanMode.SIGNATURE -> ScanFilter.BW
                        captureProcess == ScanProcessMode.NONE -> ScanFilter.ORIGINAL
                        else -> ScanFilter.MAGIC
                    }
                    val crop = if (trimEdges) 0.03f else 0f
                    fun addPage(file: File) {
                        scannedPages.add(ScannedPage(file, filter, captureRotation, corners = insetCorners(crop)))
                    }

                    if (captureMode == ScanMode.BOOK) {
                        scope.launch {
                            try {
                                val split = withContext(Dispatchers.IO) {
                                    val source = decodeDocumentBitmap(photoFile, 2000) ?: return@withContext emptyList()
                                    try {
                                        val midpoint = source.width / 2
                                        if (midpoint < 1) return@withContext emptyList()
                                        val sides = listOf(0 to midpoint, midpoint to source.width - midpoint)
                                        val files = mutableListOf<File>()
                                        try {
                                            for ((left, width) in sides) {
                                                val half = Bitmap.createBitmap(source, left, 0, width, source.height)
                                                try {
                                                    val output = File.createTempFile("book-", ".jpg", scanCache)
                                                    files.add(output)
                                                    output.outputStream().use {
                                                        check(half.compress(Bitmap.CompressFormat.JPEG, jpegQuality, it))
                                                    }
                                                } finally {
                                                    half.recycle()
                                                }
                                            }
                                            files
                                        } catch (error: Exception) {
                                            files.forEach { it.delete() }
                                            throw error
                                        }
                                    } finally {
                                        source.recycle()
                                    }
                                }
                                if (split.size == 2) {
                                    split.forEach(::addPage)
                                    photoFile.delete()
                                } else addPage(photoFile)
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                addPage(photoFile)
                            } finally {
                                isProcessing = false
                            }
                        }
                        return
                    }

                    addPage(photoFile)
                    if (captureMode == ScanMode.ID_CARD && idCardSide == IdCardSideMode.TWO_SIDE) {
                        if (idFrontPending && scannedPages.size >= 2) {
                            combinePages(scannedPages.lastIndex - 1, scannedPages.lastIndex)
                        } else {
                            idFrontPending = true
                            isProcessing = false
                            Toast.makeText(context, tx("Front saved. Now scan the back side.", "आगे का हिस्सा सेव हुआ। अब पीछे का स्कैन करें।"), Toast.LENGTH_LONG).show()
                        }
                        return
                    }
                    idFrontPending = false
                    if (captureMode == ScanMode.OCR) recognizePages(listOf(photoFile))
                    else isProcessing = false
                }

                override fun onError(exc: ImageCaptureException) {
                    isProcessing = false
                    Toast.makeText(context, tx("The photo could not be taken. Please try again.", "फ़ोटो नहीं ली जा सकी। फिर कोशिश करें।"), Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (inReviewMode && scannedPages.isNotEmpty()) {
        val safeIdx = reviewIdx.coerceIn(0, scannedPages.lastIndex)
        val cur = scannedPages[safeIdx]
        // Never recycled by hand: the previous picture is still being drawn while it fades out.
        var previewBmp by remember(cur.file, safeIdx) { mutableStateOf<Bitmap?>(null) }
        var filterThumbs by remember(cur.file.absolutePath, cur.rotationDeg) { mutableStateOf<Map<ScanFilter, Bitmap>>(emptyMap()) }
        var activeSignPts by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

        LaunchedEffect(cur) {
            kotlinx.coroutines.delay(100)
            previewBmp = withContext(Dispatchers.IO) { applyDocScannerTransform(cur, maxDim = 1600) }
        }

        // Cropping needs the whole photo, however much of it is cut away at the moment.
        val cropping = activeTool == ReviewTool.CROP
        val uncut = cur.copy(corners = WHOLE_PHOTO, signStrokes = emptyList())
        var cropPhoto by remember(cur.file, safeIdx, cur.rotationDeg) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(uncut, cropping) {
            cropPhoto = if (cropping) withContext(Dispatchers.IO) { applyDocScannerTransform(uncut, maxDim = 1600) } else null
        }

        LaunchedEffect(cur.file.absolutePath, cur.rotationDeg) {
            filterThumbs = withContext(Dispatchers.IO) {
                ScanFilter.entries.associateWithNotNull { f ->
                    applyDocScannerTransform(cur.copy(filter = f, brightness = 0f, contrast = 1f, corners = WHOLE_PHOTO, signStrokes = emptyList()), maxDim = 180)
                }
            }
        }

        Scaffold(
            topBar = {
                AppTopBar(
                    title = { Text(tx("Adjust Scan (${safeIdx + 1}/${scannedPages.size})", "स्कैन ठीक करें (${safeIdx + 1}/${scannedPages.size})"), fontWeight = FontWeight.SemiBold) },
                    navigationIcon = {
                        IconButton(onClick = { inReviewMode = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tx("Back to Camera", "कैमरे पर वापस"))
                        }
                    },
                    actions = {
                        TextButton(onClick = { inReviewMode = false }) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp), tint = Brand)
                            Spacer(Modifier.width(4.dp))
                            Text(tx("Add", "जोड़ें"), color = Brand, fontWeight = FontWeight.Bold)
                        }
                        IconButton(enabled = !isProcessing, onClick = {
                            // The signature turns with the paper.
                            scannedPages[safeIdx] = cur.copy(
                                rotationDeg = (cur.rotationDeg + 90) % 360,
                                corners = turnCorners(cur.corners),
                                signStrokes = cur.signStrokes.map { line -> line.map { (x, y) -> (1f - y) to x } }
                            )
                        }) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = tx("Rotate", "घुमाएँ"))
                        }
                        if (scannedPages.size >= 2) {
                            IconButton(onClick = {
                                if (!isProcessing) {
                                    if (safeIdx < scannedPages.lastIndex) combinePages(safeIdx, safeIdx + 1)
                                    else combinePages(safeIdx - 1, safeIdx)
                                }
                            }) {
                                Icon(Icons.Default.Badge, contentDescription = tx("Combine ID Front & Back", "आगे-पीछे एक पेज पर लाएँ"))
                            }
                        }
                        IconButton(enabled = !isProcessing, onClick = {
                            idFrontPending = false
                            scannedPages.removeAt(safeIdx)
                            if (scannedPages.isEmpty()) inReviewMode = false
                            else reviewIdx = safeIdx.coerceAtMost(scannedPages.lastIndex)
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = tx("Delete", "हटाएँ"))
                        }
                    }
                )
            }
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding()) {
                if (scannedPages.size > 1) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().background(Color(0xFF141515)).padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemsIndexed(scannedPages) { idx, _ ->
                            val isCur = idx == safeIdx
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isCur) BrandFill else Color(0xFF2B2E32),
                                modifier = Modifier.clickable { reviewIdx = idx }
                            ) {
                                Text(
                                    tx("Page ${idx + 1}", "पेज ${idx + 1}"),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f).background(Color(0xFF1A1A1A)),
                    contentAlignment = Alignment.Center
                ) {
                    val photo = cropPhoto
                    if (cropping) {
                        if (photo == null) CircularProgressIndicator(color = Color.White)
                        else CropCorners(photo, cur.corners, Modifier.fillMaxSize()) { corners ->
                            scannedPages[safeIdx] = cur.copy(corners = corners, signStrokes = keepStrokes(cur.signStrokes, cur.corners, corners))
                        }
                    } else AnimatedContent(targetState = previewBmp, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "scanPreview") { bmp ->
                        if (bmp != null) {
                            Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) { Box(
                                Modifier.aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                            ) {
                                Image(bitmap = bmp.asImageBitmap(), contentDescription = tx("Preview", "प्रीव्यू"), contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                                if (activeTool == ReviewTool.SIGN) {
                                    Canvas(
                                        modifier = Modifier.fillMaxSize().pointerInput(safeIdx) {
                                            detectDragGestures(
                                                onDragStart = { off -> activeSignPts = listOf((off.x / size.width).coerceIn(0f, 1f) to (off.y / size.height).coerceIn(0f, 1f)) },
                                                onDrag = { ch, _ ->
                                                    ch.consume()
                                                    activeSignPts = activeSignPts + ((ch.position.x / size.width).coerceIn(0f, 1f) to (ch.position.y / size.height).coerceIn(0f, 1f))
                                                },
                                                onDragEnd = {
                                                    if (activeSignPts.size >= 2) scannedPages[safeIdx] = scannedPages[safeIdx].let { page -> page.copy(signStrokes = page.signStrokes + listOf(activeSignPts)) }
                                                    activeSignPts = emptyList()
                                                }
                                            )
                                        }
                                    ) {
                                        if (activeSignPts.size >= 2) {
                                            val path = Path().apply {
                                                moveTo(activeSignPts.first().first * size.width, activeSignPts.first().second * size.height)
                                                for (p in activeSignPts.drop(1)) lineTo(p.first * size.width, p.second * size.height)
                                            }
                                            drawPath(path, Color(0xFF1565C0), style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                        }
                                    }
                                }
                            }
                        } } else {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ReviewTool.entries.forEach { t ->
                        TextButton(onClick = { activeTool = t }) {
                            Text(
                                when (t) {
                                    ReviewTool.FILTERS -> tx("Filters", "फ़िल्टर")
                                    ReviewTool.ADJUST -> tx("Adjust", "रोशनी")
                                    ReviewTool.CROP -> tx("Crop", "क्रॉप")
                                    ReviewTool.SIGN -> tx("Sign", "साइन")
                                },
                                fontWeight = if (activeTool == t) FontWeight.Bold else FontWeight.Normal,
                                color = if (activeTool == t) Brand else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                when (activeTool) {
                    ReviewTool.FILTERS -> {
                        Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ScanFilter.entries.forEach { f ->
                                    val isSel = cur.filter == f
                                    val thumb = filterThumbs[f]
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable { scannedPages[safeIdx] = cur.copy(filter = f) }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 58.dp, height = 72.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFFE0E0E0))
                                                .border(if (isSel) 2.5.dp else 1.dp, if (isSel) Brand else Color.LightGray, RoundedCornerShape(8.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (thumb != null) {
                                                Image(bitmap = thumb.asImageBitmap(), contentDescription = f.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            f.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSel) Brand else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            if (scannedPages.size > 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = {
                                        for (i in scannedPages.indices) {
                                            scannedPages[i] = scannedPages[i].copy(
                                                filter = cur.filter,
                                                brightness = cur.brightness,
                                                contrast = cur.contrast
                                            )
                                        }
                                        Toast.makeText(context, tx("Applied ${cur.filter.label} to all ${scannedPages.size} pages", "${cur.filter.label} सभी ${scannedPages.size} पेजों पर लगाया गया"), Toast.LENGTH_SHORT).show()
                                    }) {
                                        Text(tx("Apply Filter to All Pages", "फ़िल्टर सभी पेजों पर लगाएँ"), fontSize = 12.sp, color = Brand)
                                    }
                                }
                            }
                        }
                    }
                    ReviewTool.ADJUST -> {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tx("Brightness (${cur.brightness.toInt()})", "रोशनी (${cur.brightness.toInt()})"), fontSize = 11.5.sp, modifier = Modifier.width(96.dp))
                                Slider(value = cur.brightness, onValueChange = { scannedPages[safeIdx] = cur.copy(brightness = it) }, valueRange = -60f..60f, modifier = Modifier.weight(1f))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tx("Contrast", "कंट्रास्ट") + " (${String.format(Locale.US, "%.1f", cur.contrast)}x)", fontSize = 11.5.sp, modifier = Modifier.width(96.dp))
                                Slider(value = cur.contrast, onValueChange = { scannedPages[safeIdx] = cur.copy(contrast = it) }, valueRange = 0.6f..1.8f, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    ReviewTool.CROP -> {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(tx("Drag the corners to the paper", "कोने खींचकर कागज़ चुनें"), fontSize = 12.sp, modifier = Modifier.weight(1f))
                            TextButton(enabled = cur.corners != WHOLE_PHOTO, onClick = {
                                scannedPages[safeIdx] = cur.copy(corners = WHOLE_PHOTO, signStrokes = keepStrokes(cur.signStrokes, cur.corners, WHOLE_PHOTO))
                            }) { Text(tx("Whole photo", "पूरी फ़ोटो")) }
                        }
                    }
                    ReviewTool.SIGN -> {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tx("Draw your signature directly on the page", "पेज पर सीधे साइन करें"), fontSize = 12.sp)
                            TextButton(onClick = { scannedPages[safeIdx] = cur.copy(signStrokes = emptyList()) }) { Text(tx("Clear Sign", "साइन हटाएँ")) }
                        }
                    }
                }

                if (ocrText.isNotBlank()) {
                    Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().heightIn(max = 65.dp).padding(horizontal = 12.dp)) {
                        Text(ocrText, fontSize = 11.5.sp, modifier = Modifier.verticalScroll(rememberScrollState()).padding(6.dp))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { inReviewMode = false }, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tx("More", "और"))
                    }
                    OutlinedButton(
                        enabled = ocrText.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("OCR Text", ocrText))
                            Toast.makeText(context, tx("OCR text copied", "टेक्स्ट कॉपी हुआ"), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(tx("Copy OCR", "टेक्स्ट कॉपी")) }
                    if (ocrText.isNotBlank()) OutlinedButton(
                        shape = RoundedCornerShape(12.dp),
                        enabled = !isProcessing,
                        onClick = { onEditText(ocrText) },
                        modifier = Modifier.weight(1f)
                    ) { Text(tx("Edit text", "टेक्स्ट एडिट")) }
                    Button(
                        enabled = !isProcessing,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandFill),
                        onClick = {
                            scope.launch {
                                isProcessing = true
                                val toSave = scannedPages.toList()
                                val quality = scanQuality.jpegQuality
                                val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(java.util.Date())
                                val outPdf = File(outputDir, "Scan_$stamp.pdf")
                                com.a4sizepaper.typing.texttopdf.scannerpdf.runTask {
                                    val finalFiles = withContext(Dispatchers.IO) {
                                        toSave.mapIndexed { idx, pg ->
                                            val bmp = requireNotNull(applyDocScannerTransform(pg, maxDim = 2200)) {
                                                tx("Page ${idx + 1} could not be read.", "पेज ${idx + 1} पढ़ा नहीं जा सका।")
                                            }
                                            try {
                                                File(scanCache, "final_scan_${System.currentTimeMillis()}_$idx.jpg").also { outImg ->
                                                    outImg.outputStream().use { check(bmp.compress(Bitmap.CompressFormat.JPEG, quality, it)) }
                                                }
                                            } finally {
                                                bmp.recycle()
                                            }
                                        }
                                    }
                                    try { PdfToolkitEngine.imagesToPdf(finalFiles, outPdf) }
                                    finally { finalFiles.forEach { it.delete() } }
                                }
                                    .onSuccess {
                                        isProcessing = false
                                        onOperationComplete(tx("Document Scanned", "स्कैन तैयार है"), it.absolutePath, -1L)
                                    }
                                    .onFailure {
                                        isProcessing = false
                                        Toast.makeText(context, problem(it), Toast.LENGTH_LONG).show()
                                    }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(if (isProcessing) tx("Saving...", "सेव हो रही है…") else tx("Save PDF", "PDF सेव करें"), color = Color.White) }
                }
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black).navigationBarsPadding()) {
        if (!hasCameraPerm) {
            Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tx("Camera permission is required to scan documents.", "स्कैन करने के लिए कैमरे की अनुमति चाहिए।"), color = Color.White)
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    if (cameraBlocked) runCatching {
                        context.startActivity(
                            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        )
                    } else permLauncher.launch(Manifest.permission.CAMERA)
                }, colors = ButtonDefaults.buttonColors(containerColor = BrandFill)) {
                    Text(tx("Grant Camera Permission", "कैमरे की अनुमति दें"), color = Color.White)
                }
            }
        } else {
            key(useFrontCamera) {
                val previewView = remember(context) { PreviewView(context) }
                DisposableEffect(previewView, lifecycleOwner, useFrontCamera) {
                    val future = ProcessCameraProvider.getInstance(context)
                    val executor = ContextCompat.getMainExecutor(context)
                    val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    var disposed = false
                    var provider: ProcessCameraProvider? = null
                    future.addListener({
                        if (!disposed) {
                            runCatching {
                                val available = future.get()
                                val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                                cameraRef = available.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                                provider = available
                                previewViewRef = previewView
                                imageCapture = capture
                            }.onFailure {
                                Toast.makeText(context, tx("This camera is unavailable.", "यह कैमरा उपलब्ध नहीं है।"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }, executor)
                    onDispose {
                        disposed = true
                        provider?.unbind(preview, capture)
                        imageCapture = null
                        cameraRef = null
                        previewViewRef = null
                    }
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize().pointerInput(autoFocus) {
                        detectTapGestures { offset ->
                            if (!autoFocus) return@detectTapGestures
                            val point = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
                            cameraRef?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
                        }
                    },
                    factory = { previewView },
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                if (showGrid) {
                    val c = Color.White.copy(alpha = 0.25f)
                    drawLine(c, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1.5f)
                    drawLine(c, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1.5f)
                    drawLine(c, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1.5f)
                    drawLine(c, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), 1.5f)
                }
                if (spiralGuide) {
                    for (yStep in 1..14) {
                        val cy = size.height * (yStep / 15f)
                        drawCircle(Color.White.copy(alpha = 0.45f), radius = 10f, center = Offset(26f, cy), style = Stroke(2f))
                    }
                }
                if (scanMode == ScanMode.BOOK) {
                    drawLine(BrandOnDark, Offset(size.width / 2f, size.height * 0.12f), Offset(size.width / 2f, size.height * 0.80f), 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), 0f))
                }
                if (scanMode == ScanMode.ID_CARD) {
                    val cardW = size.width * 0.84f
                    val cardH = cardW * 0.63f
                    drawRect(BrandOnDark, Offset((size.width - cardW) / 2f, (size.height - cardH) / 2f), androidx.compose.ui.geometry.Size(cardW, cardH), style = Stroke(4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)))
                }
                if (scanMode == ScanMode.SIGNATURE) {
                    val w = size.width * 0.82f; val h = size.height * 0.22f
                    drawRect(Color(0xFF43A047), Offset((size.width - w) / 2f, (size.height - h) / 2f), androidx.compose.ui.geometry.Size(w, h), style = Stroke(4f))
                }
                if (scanMode == ScanMode.QR_CODE) {
                    val s = size.width * 0.62f
                    drawRect(Color(0xFFFFB300), Offset((size.width - s) / 2f, (size.height - s) / 2f), androidx.compose.ui.geometry.Size(s, s), style = Stroke(5f))
                }
                if (spiritLevel) {
                    val barW = 140f; val cx = size.width / 2f; val cy = size.height * 0.14f
                    drawLine(Color.White.copy(alpha = 0.6f), Offset(cx - barW / 2f, cy), Offset(cx + barW / 2f, cy), 4f)
                    val bubbleX = cx + (tiltX / 5f) * (barW / 2f - 10f)
                    drawCircle(if (kotlin.math.abs(tiltX) < 0.7f) ExcelGreen else Color(0xFFFFB300), radius = 10f, center = Offset(bubbleX, cy))
                }
            }

            if (countdownRemaining > 0) {
                Box(modifier = Modifier.align(Alignment.Center)) {
                    Text("$countdownRemaining", color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = exitScanner) { Icon(Icons.Default.Close, contentDescription = tx("Close", "बंद करें"), tint = Color.White) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        val next = FlashOption.entries[(flashOption.ordinal + 1) % FlashOption.entries.size]
                        flashOption = next
                        cameraRef?.cameraControl?.enableTorch(next == FlashOption.ON)
                        Toast.makeText(context, tx("Flash: ${next.label}", "फ़्लैश: ${next.label}"), Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(
                            when (flashOption) {
                                FlashOption.ON -> Icons.Default.FlashOn
                                FlashOption.AUTO -> Icons.Default.FlashAuto
                                FlashOption.OFF -> Icons.Default.FlashOff
                            },
                            contentDescription = tx("Flash", "फ़्लैश"), tint = Color.White
                        )
                    }
                    IconButton(onClick = { useFrontCamera = !useFrontCamera }) {
                        Icon(Icons.Default.Cameraswitch, contentDescription = tx("Switch Camera", "कैमरा बदलें"), tint = Color.White)
                    }
                    IconButton(onClick = { showGrid = !showGrid }) {
                        Icon(if (showGrid) Icons.Default.GridOn else Icons.Default.GridOff, contentDescription = tx("Grid", "ग्रिड"), tint = Color.White)
                    }
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(Icons.Default.Settings, contentDescription = tx("Scanner Settings", "स्कैनर सेटिंग्स"), tint = Color.White)
                    }
                }
            }

            if (scanMode == ScanMode.ID_CARD && idCardSide == IdCardSideMode.TWO_SIDE) {
                Text(
                    if (idFrontPending) tx("2 of 2 · Back side", "2/2 · पीछे की तरफ़") else tx("1 of 2 · Front side", "1/2 · आगे की तरफ़"),
                    color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 62.dp)
                        .background(Color(0x99000000), CircleShape).padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            if (isProcessing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter))
            }

            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xBB000000)).padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // The choices of a mode sit right here, one tap away, and never cover the camera.
                AnimatedContent(targetState = scanMode, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "scanChoices") { mode ->
                    when (mode) {
                        ScanMode.ID_CARD -> ScanChoices(
                            listOf(tx("One side", "एक तरफ़"), tx("Both sides", "दोनों तरफ़")), idCardSide.ordinal
                        ) {
                            idCardSide = IdCardSideMode.entries[it]
                            idFrontPending = false
                        }
                        ScanMode.DOCUMENT, ScanMode.BOOK -> ScanChoices(
                            listOf(tx("Auto", "ऑटो"), tx("Colour only", "सिर्फ़ रंग"), tx("Original", "असली")), processMode.ordinal
                        ) { processMode = ScanProcessMode.entries[it] }
                        ScanMode.OCR -> ScanChoices(listOf("English", "हिन्दी"), ocrLanguage.ordinal) { ocrLanguage = OcrLanguage.entries[it] }
                        else -> Spacer(Modifier.height(36.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ScanMode.entries.forEach { mode ->
                        Text(
                            mode.label,
                            color = if (scanMode == mode) BrandOnDark else Color.White.copy(alpha = 0.78f),
                            fontWeight = if (scanMode == mode) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp,
                            modifier = Modifier.clickable {
                                if (scanMode != mode) idFrontPending = false
                                scanMode = mode
                            }.padding(4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showCustomGallery = true }) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = tx("In-App Gallery", "गैलरी"), tint = Color.White, modifier = Modifier.size(30.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .border(4.dp, Color.White, CircleShape)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(BrandFill)
                            .clickable(enabled = countdownRemaining == 0 && !isProcessing) {
                                if (timerSeconds > 0) {
                                    scope.launch {
                                        for (s in timerSeconds downTo 1) {
                                            countdownRemaining = s
                                            delay(1000)
                                        }
                                        countdownRemaining = 0
                                        executeCapture()
                                    }
                                } else {
                                    executeCapture()
                                }
                            }
                    )

                    if (scannedPages.isNotEmpty()) {
                        Surface(
                            color = Brand,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable {
                                reviewIdx = scannedPages.lastIndex
                                inReviewMode = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val tb = lastThumbBmp
                                if (tb != null) {
                                    Image(
                                        bitmap = tb.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp))
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text("${scannedPages.size}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = tx("Next", "अगला"), tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("0", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(tx("Scanner Settings", "स्कैनर सेटिंग्स"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                SettingSwitchRow(tx("Capture Sound", "कैमरे की आवाज़"), captureSound) { captureSound = it }
                SettingSwitchRow(tx("Tap / Auto Focus", "ऑटो फ़ोकस"), autoFocus) { autoFocus = it }
                SettingSwitchRow(tx("Auto Crop", "किनारा अपने आप काटें"), autoCrop) { autoCrop = it }
                SettingSwitchRow(tx("Spiral Guide", "स्पाइरल गाइड"), spiralGuide) { spiralGuide = it }
                SettingSwitchRow(tx("Spirit Level", "लेवल दिखाएँ"), spiritLevel) { spiritLevel = it }
                SettingSwitchRow(tx("Grid View", "ग्रिड दिखाएँ"), showGrid) { showGrid = it }
                HorizontalDivider()
                Text(tx("Crop & Processing Filter", "क्रॉप और फ़िल्टर"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                ScanProcessMode.entries.forEach { pm ->
                    Row(modifier = Modifier.fillMaxWidth().clickable { processMode = pm }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = processMode == pm, onClick = { processMode = pm }, colors = RadioButtonDefaults.colors(selectedColor = Brand))
                        Text(pm.title, fontSize = 13.sp)
                    }
                }
                HorizontalDivider()
                Text(tx("Image Rotation Setting", "फ़ोटो घुमाने की सेटिंग"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to tx("Auto", "ऑटो"), 90 to "90°", 180 to "180°", 270 to "270°").forEach { (deg, lbl) ->
                        FilterChip(selected = defaultRotation == deg, onClick = { defaultRotation = deg }, label = { Text(lbl, fontSize = 12.sp) })
                    }
                }
                Text(tx("Scan Quality", "स्कैन क्वालिटी"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScanQuality.entries.forEach { q ->
                        FilterChip(selected = scanQuality == q, onClick = { scanQuality = q }, label = { Text(q.label, fontSize = 12.sp) })
                    }
                }
                Text(tx("Auto Timer", "टाइमर"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to tx("Off", "बंद"), 3 to "3s", 5 to "5s", 10 to "10s").forEach { (sec, lbl) ->
                        FilterChip(selected = timerSeconds == sec, onClick = { timerSeconds = sec }, label = { Text(lbl, fontSize = 12.sp) })
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (qrResultValue != null) {
        val qrVal = qrResultValue!!
        PremiumModalDialog(
            title = tx("QR / Barcode Result", "QR / बारकोड"), icon = Icons.Default.QrCodeScanner,
            iconTint = Tone.ORANGE.ink,
            onDismiss = { qrResultValue = null }, confirmText = tx("Copy Text", "टेक्स्ट कॉपी"),
            onConfirm = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("QR Result", qrVal))
                Toast.makeText(context, tx("Copied to clipboard", "कॉपी हुआ"), Toast.LENGTH_SHORT).show()
                qrResultValue = null
            }
        ) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(qrVal, modifier = Modifier.padding(12.dp), fontSize = 13.5.sp)
            }
            if (qrVal.startsWith("http://") || qrVal.startsWith("https://")) {
                OutlinedButton(
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(qrVal))) } },
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
                ) { Text(tx("Open URL in Browser", "ब्राउज़र में खोलें")) }
            }
        }
    }

    if (showCustomGallery) {
        SelectPhotos(
            multiSelect = true,
            onDismiss = { showCustomGallery = false },
            onConfirmFiles = { files ->
                showCustomGallery = false
                if (files.isNotEmpty()) {
                    pickerCopies.addAll(files)
                    idFrontPending = false
                    files.forEach { f -> scannedPages.add(ScannedPage(f, ScanFilter.MAGIC, defaultRotation)) }
                    reviewIdx = scannedPages.lastIndex
                    inReviewMode = true
                    if (scanMode == ScanMode.OCR) recognizePages(files)
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onToggle(!checked) }.padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

private inline fun <K, V : Any> Iterable<K>.associateWithNotNull(transform: (K) -> V?): Map<K, V> {
    val map = LinkedHashMap<K, V>()
    for (k in this) {
        transform(k)?.let { map[k] = it }
    }
    return map
}

private fun combineIdFrontBack(directory: File, front: ScannedPage, back: ScannedPage): File? {
    val bmp1 = applyDocScannerTransform(front, maxDim = 1600) ?: return null
    val bmp2 = applyDocScannerTransform(back, maxDim = 1600)
    if (bmp2 == null) {
        bmp1.recycle()
        return null
    }
    val a4W = 1240; val a4H = 1754
    val out = Bitmap.createBitmap(a4W, a4H, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(AndroidColor.WHITE)
    val margin = 90f; val slotW = a4W - margin * 2; val slotH = (a4H - margin * 3) / 2f

    fun drawFit(b: Bitmap, topY: Float) {
        val scale = minOf(slotW / b.width, slotH / b.height)
        val dw = b.width * scale; val dh = b.height * scale
        val dx = (a4W - dw) / 2f; val dy = topY + (slotH - dh) / 2f
        canvas.drawBitmap(b, null, android.graphics.RectF(dx, dy, dx + dw, dy + dh), null)
    }
    drawFit(bmp1, margin)
    drawFit(bmp2, margin * 2 + slotH)
    bmp1.recycle(); bmp2.recycle()
    val outFile = File(directory, "id_combined_${System.currentTimeMillis()}.jpg")
    outFile.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    out.recycle()
    return outFile
}

/** Small pills, the chosen one filled. */
@Composable
internal fun ScanChoices(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.background(Color.White.copy(alpha = .14f), CircleShape).padding(3.dp)) {
        labels.forEachIndexed { index, label ->
            val chosen = index == selected
            val fill by androidx.compose.animation.animateColorAsState(if (chosen) Color.White else Color.Transparent, label = "choice")
            Text(
                label, fontSize = 13.sp, maxLines = 1, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                color = if (chosen) Color(0xFF16181C) else Color.White,
                modifier = Modifier.clip(CircleShape).background(fill)
                    .selectable(chosen, role = androidx.compose.ui.semantics.Role.RadioButton) { onSelect(index) }
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            )
        }
    }
}

private fun applyDocScannerTransform(page: ScannedPage, maxDim: Int = 1800): Bitmap? {
    val raw = decodeDocumentBitmap(page.file, maxDim) ?: return null
    val rotated = if (page.rotationDeg != 0) {
        val m = Matrix().apply { postRotate(page.rotationDeg.toFloat()) }
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also { if (it != raw) raw.recycle() }
    } else raw

    val cropped = cutSheet(rotated, page.corners).also { if (it != rotated) rotated.recycle() }

    val out = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
    val cm = when (page.filter) {
        ScanFilter.GRAY -> ColorMatrix().apply { setSaturation(0f) }
        ScanFilter.LIGHTEN -> ColorMatrix(floatArrayOf(1.15f, 0f, 0f, 0f, 28f, 0f, 1.15f, 0f, 0f, 28f, 0f, 0f, 1.15f, 0f, 28f, 0f, 0f, 0f, 1f, 0f))
        ScanFilter.MAGIC -> ColorMatrix(floatArrayOf(1.35f, 0f, 0f, 0f, -20f, 0f, 1.35f, 0f, 0f, -20f, 0f, 0f, 1.35f, 0f, -20f, 0f, 0f, 0f, 1f, 0f))
        ScanFilter.BW -> ColorMatrix().apply {
            setSaturation(0f)
            postConcat(ColorMatrix(floatArrayOf(2.1f, 0f, 0f, 0f, -135f, 0f, 2.1f, 0f, 0f, -135f, 0f, 0f, 2.1f, 0f, -135f, 0f, 0f, 0f, 1f, 0f)))
        }
        ScanFilter.ORIGINAL -> ColorMatrix()
    }
    val c = page.contrast
    val t = page.brightness + (1f - c) * 128f
    cm.postConcat(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f)))

    val canvas = Canvas(out)
    canvas.drawBitmap(cropped, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
    cropped.recycle()

    if (page.signStrokes.isNotEmpty()) {
        val signPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(21, 101, 192)
            style = Paint.Style.STROKE
            strokeWidth = (out.width * 0.006f).coerceAtLeast(4f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (stroke in page.signStrokes) {
            if (stroke.size < 2) continue
            val path = AndroidPath().apply {
                moveTo(stroke.first().first * out.width, stroke.first().second * out.height)
                for (pt in stroke.drop(1)) lineTo(pt.first * out.width, pt.second * out.height)
            }
            canvas.drawPath(path, signPaint)
        }
    }
    return out
}

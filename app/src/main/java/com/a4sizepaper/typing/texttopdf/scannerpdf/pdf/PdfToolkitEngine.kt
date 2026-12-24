package com.a4sizepaper.typing.texttopdf.scannerpdf.pdf

import android.content.Context
import android.graphics.Bitmap
import com.a4sizepaper.typing.texttopdf.domain.Document
import com.a4sizepaper.typing.texttopdf.pdf.PdfEngine
import com.a4sizepaper.typing.texttopdf.pdf.compressPdfImages
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.nio.file.Files
import com.a4sizepaper.typing.texttopdf.data.decodeDocumentBitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.util.Matrix
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import com.a4sizepaper.typing.texttopdf.scannerpdf.label
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class PageSizeOption(private val labelEn: String) {
    ORIGINAL("Original"), A4("A4"), LETTER("Letter"), LEGAL("Legal");

    val label: String get() = label(labelEn)
}
enum class PageOrientationOption(private val labelEn: String) {
    ORIGINAL("Original"), PORTRAIT("Portrait"), LANDSCAPE("Landscape");

    val label: String get() = label(labelEn)
}

data class PageSetupConfig(
    val size: PageSizeOption = PageSizeOption.ORIGINAL,
    val orientation: PageOrientationOption = PageOrientationOption.ORIGINAL
)

data class PageSaveSpec(
    val originalIndex: Int, // -1 for blank page
    val extraRotation: Int = 0,
    val externalFile: File? = null
)

data class NormalizedStroke(
    val points: List<Pair<Float, Float>>,
    val colorArgb: Int,
    val strokeWidthRatio: Float,
    val isHighlight: Boolean
)

data class EditableTextBlock(
    val id: String,
    val pageIndex: Int,
    val originalText: String,
    val currentText: String,
    val normX: Float,
    val normY: Float,
    val normW: Float,
    val normH: Float,
    val origNormX: Float,
    val origNormY: Float,
    val origNormW: Float,
    val origNormH: Float,
    val fontSizePt: Float,
    val isBold: Boolean = false,
    val colorArgb: Int = AndroidColor.BLACK,
    val isNew: Boolean = false,
    val isDeleted: Boolean = false
) {
    val isModified: Boolean
        get() = isNew || isDeleted || currentText != originalText ||
            normX != origNormX || normY != origNormY || isBold || colorArgb != AndroidColor.BLACK
}

/**
 * A page as the reader shows it: crop box applied, rotation applied, origin at the bottom left.
 * PDF drawing commands use unrotated page space, so everything the user places on screen has to go
 * through [toPage] or it lands in the wrong spot on scanned (rotated) or cropped pages.
 */
internal class VisiblePage(page: PDPage) {
    private val box: PDRectangle = page.cropBox
    private val rotation = Math.floorMod(page.rotation, 360)
    val width = if (rotation == 90 || rotation == 270) box.height else box.width
    val height = if (rotation == 90 || rotation == 270) box.width else box.height

    fun toPage(): Matrix {
        val x = box.lowerLeftX
        val y = box.lowerLeftY
        return when (rotation) {
            90 -> Matrix(0f, 1f, -1f, 0f, x + box.width, y)
            180 -> Matrix(-1f, 0f, 0f, -1f, x + box.width, y + box.height)
            270 -> Matrix(0f, -1f, 1f, 0f, x, y + box.height)
            else -> Matrix(1f, 0f, 0f, 1f, x, y)
        }
    }

    /** Unrotated page space to a new page of the visible orientation, scaled and offset. */
    fun fromPage(scale: Float, dx: Float, dy: Float): Matrix {
        val x = box.lowerLeftX
        val y = box.lowerLeftY
        return when (rotation) {
            90 -> Matrix(0f, -scale, scale, 0f, dx - y * scale, dy + (x + box.width) * scale)
            180 -> Matrix(-scale, 0f, 0f, -scale, dx + (x + box.width) * scale, dy + (y + box.height) * scale)
            270 -> Matrix(0f, scale, -scale, 0f, dx + (y + box.height) * scale, dy - x * scale)
            else -> Matrix(scale, 0f, 0f, scale, dx - x * scale, dy - y * scale)
        }
    }

    val clip: PDRectangle get() = box
}

object PdfToolkitEngine {

    private fun open(file: File): PDDocument =
        try {
            PDDocument.load(file, MemoryUsageSetting.setupMixed(48L * 1024 * 1024))
        } catch (error: InvalidPasswordException) {
            throw IllegalArgumentException(
                tx("This PDF has a password. Unlock it first.", "इस PDF में पासवर्ड है। पहले इसे अनलॉक करें।"),
                error,
            )
        }

    suspend fun getPageCount(file: File): Int = withContext(Dispatchers.IO) {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { it.pageCount }
        }
    }

    /** Page count that also reports a password-protected file in plain words. */
    suspend fun pageTotal(file: File): Int = withContext(Dispatchers.IO) { open(file).use { it.numberOfPages } }

    suspend fun extractAllText(file: File): List<String> = withContext(Dispatchers.IO) {
        open(file).use { doc ->
            val stripper = PDFTextStripper()
            (1..doc.numberOfPages).map { page ->
                stripper.startPage = page
                stripper.endPage = page
                stripper.getText(doc).trim()
            }
        }
    }

    private val publishLock = Any()

    private fun requireSeparateOutput(output: File, inputs: List<File>) {
        require(inputs.none {
            it.canonicalFile == output.canonicalFile ||
                (output.exists() && Files.isSameFile(it.toPath(), output.toPath()))
        }) { tx("Choose a separate file for the result.", "नतीजे के लिए अलग फ़ाइल चुनें।") }
    }

    private inline fun writeResult(output: File, inputs: List<File>, write: (File) -> Unit): File {
        requireSeparateOutput(output, inputs)
        val parent = requireNotNull(output.absoluteFile.parentFile)
        val staged = File.createTempFile(".pdf-tool-", ".tmp", parent)
        try {
            write(staged)
            check(staged.length() > 0L) { tx("The output was empty.", "नई फ़ाइल खाली निकली।") }
            java.io.RandomAccessFile(staged, "rw").use { it.fd.sync() }
            return synchronized(publishLock) {
                var destination = output
                var suffix = 2
                while (destination.exists()) {
                    destination = File(parent, "${output.nameWithoutExtension} ($suffix).${output.extension}")
                    suffix++
                }
                Files.move(staged.toPath(), destination.toPath())
                destination
            }
        } finally {
            staged.delete()
        }
    }

    suspend fun mergePdfs(inputs: List<File>, output: File): File = withContext(Dispatchers.IO) {
        writeResult(output, inputs) { staged ->
            inputs.forEach { file -> open(file).close() }
            val merger = PDFMergerUtility()
            inputs.forEach { merger.addSource(it) }
            merger.destinationFileName = staged.absolutePath
            merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly().setTempDir(output.absoluteFile.parentFile))
            ensureActive()
        }
    }

    suspend fun splitPdf(input: File, fromPage1: Int, toPage1: Int, output: File): File = withContext(Dispatchers.IO) {
        writeResult(output, listOf(input)) { staged ->
            open(input).use { src ->
                val total = src.numberOfPages
                val start = fromPage1.coerceIn(1, total)
                val end = toPage1.coerceIn(start, total)
                PDDocument().use { dst ->
                    for (i in (start - 1) until end) {
                        dst.importPage(src.getPage(i))
                    }
                    dst.save(staged)
                }
            }
            ensureActive()
        }
    }

    suspend fun compressPdf(input: File, output: File, jpegQuality: Float = 0.55f): File = withContext(Dispatchers.IO) {
        requireSeparateOutput(output, listOf(input))
        val staging = File.createTempFile(".compressed_", ".tmp", output.parentFile)
        try {
            val memory = MemoryUsageSetting.setupTempFileOnly().setTempDir(output.parentFile)
            val source = try {
                PDDocument.load(input, memory)
            } catch (error: InvalidPasswordException) {
                throw IllegalArgumentException(
                    tx("Unlock the PDF before compressing it.", "कंप्रेस करने से पहले PDF अनलॉक करें।"), error,
                )
            }
            source.use { pdf ->
                require(!pdf.isEncrypted) { tx("Unlock the PDF before compressing it.", "कंप्रेस करने से पहले PDF अनलॉक करें।") }
                require(pdf.currentAccessPermission.canModify()) { tx("This PDF does not allow changes.", "इस PDF में बदलाव की अनुमति नहीं है।") }
                require(pdf.signatureDictionaries.isEmpty()) { tx("Compressing this PDF would invalidate its signatures.", "कंप्रेस करने से इस PDF के डिजिटल हस्ताक्षर अमान्य हो जाएँगे।") }
                compressPdfImages(pdf, jpegQuality) { ensureActive() }
                ensureActive()
                pdf.save(staging)
            }
            require(staging.length() < input.length()) { tx("This PDF is already compact. No smaller copy was created.", "यह PDF पहले से छोटी है। इससे छोटी कॉपी नहीं बनी।") }
            ensureActive()
            val target = if (output.exists()) {
                File(output.parentFile, "${output.nameWithoutExtension}_${java.util.UUID.randomUUID().toString().take(8)}.pdf")
            } else output
            Files.move(staging.toPath(), target.toPath())
            target
        } finally {
            staging.delete()
        }
    }

    suspend fun lockPdf(input: File, output: File, password: String): File = withContext(Dispatchers.IO) {
        writeResult(output, listOf(input)) { staged ->
            require(password.trim().length >= 4) { tx("Use a password of at least four characters.", "कम से कम 4 अक्षर का पासवर्ड रखें।") }
            open(input).use { doc ->
                val ap = AccessPermission()
                val policy = StandardProtectionPolicy(password, password, ap).apply {
                    encryptionKeyLength = 128
                }
                doc.protect(policy)
                doc.save(staged)
            }
            ensureActive()
        }
    }

    suspend fun unlockPdf(input: File, output: File, password: String): File = withContext(Dispatchers.IO) {
        writeResult(output, listOf(input)) { staged ->
            require(password.isNotEmpty()) { tx("Enter the PDF password.", "PDF का पासवर्ड डालें।") }
            val source = try {
                PDDocument.load(input, password)
            } catch (error: InvalidPasswordException) {
                throw IllegalArgumentException(
                    tx("Incorrect password. Please try again.", "पासवर्ड गलत है। फिर कोशिश करें।"), error,
                )
            }
            source.use { doc ->
                doc.isAllSecurityToBeRemoved = true
                doc.save(staged)
            }
            ensureActive()
        }
    }

    suspend fun imagesToPdf(images: List<File>, output: File): File = withContext(Dispatchers.IO) {
        writeResult(output, images) { staged ->
            require(images.isNotEmpty()) { tx("Choose at least one photo.", "कम से कम एक फ़ोटो चुनें।") }
            PDDocument(MemoryUsageSetting.setupTempFileOnly().setTempDir(output.absoluteFile.parentFile)).use { doc ->
                for (image in images) {
                    ensureActive()
                    val bitmap = requireNotNull(decodeDocumentBitmap(image, 2200)) { tx("One of the selected photos could not be read.", "चुनी हुई एक फ़ोटो पढ़ी नहीं जा सकी।") }
                    try {
                        val a4 = PDRectangle.A4
                        val size = if (bitmap.width > bitmap.height) PDRectangle(a4.height, a4.width) else a4
                        val page = PDPage(size)
                        doc.addPage(page)
                        val scale = minOf(size.width / bitmap.width, size.height / bitmap.height)
                        val width = bitmap.width * scale
                        val height = bitmap.height * scale
                        val jpeg = JPEGFactory.createFromImage(doc, bitmap, 0.85f)
                        PDPageContentStream(doc, page).use { content ->
                            content.drawImage(jpeg, (size.width - width) / 2, (size.height - height) / 2, width, height)
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }
                ensureActive()
                doc.save(staged)
            }
            ensureActive()
        }
    }

    suspend fun pdfToImages(input: File, outputDir: File): List<File> = withContext(Dispatchers.IO) {
        require(outputDir.isDirectory || outputDir.mkdirs()) { tx("Could not create the image output folder.", "फ़ोटो का फ़ोल्डर नहीं बन सका।") }
        val images = mutableListOf<File>()
        val base = input.nameWithoutExtension
        try {
            ParcelFileDescriptor.open(input, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    for (index in 0 until renderer.pageCount) {
                        ensureActive()
                        renderer.openPage(index).use { page ->
                            val raster = com.a4sizepaper.typing.texttopdf.pdf.pdfRasterSize(page.width, page.height, 2400)
                            val bitmap = Bitmap.createBitmap(raster.width, raster.height, Bitmap.Config.ARGB_8888)
                            try {
                                bitmap.eraseColor(AndroidColor.WHITE)
                                val matrix = android.graphics.Matrix().apply { setScale(raster.scale, raster.scale) }
                                page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val pageNumber = index + 1
                                val output = File(outputDir, "${base}_page_$pageNumber.png")
                                images.add(writeResult(output, listOf(input)) { staged ->
                                    staged.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                                    ensureActive()
                                })
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                }
            }
            images
        } catch (error: Exception) {
            images.forEach { it.delete() }
            throw error
        }
    }

    suspend fun saveAnnotationsToPdf(
        input: File,
        output: File,
        strokesByPage: Map<Int, List<NormalizedStroke>>
    ): File = withContext(Dispatchers.IO) {
        writeResult(output, listOf(input)) { staged ->
            open(input).use { doc ->
                for ((pageIndex, strokes) in strokesByPage) {
                    if (pageIndex !in 0 until doc.numberOfPages || strokes.isEmpty()) continue
                    val page = doc.getPage(pageIndex)
                    val view = VisiblePage(page)
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        cs.transform(view.toPage())
                        cs.setLineCapStyle(1)
                        cs.setLineJoinStyle(1)
                        for (stroke in strokes) {
                            if (stroke.points.size < 2) continue
                            cs.saveGraphicsState()
                            // The highlighter must stay see-through, otherwise it hides the text.
                            val alpha = AndroidColor.alpha(stroke.colorArgb) / 255f
                            if (alpha < 1f) {
                                cs.setGraphicsStateParameters(
                                    PDExtendedGraphicsState().apply { strokingAlphaConstant = alpha }
                                )
                            }
                            cs.setStrokingColor(
                                AndroidColor.red(stroke.colorArgb) / 255f,
                                AndroidColor.green(stroke.colorArgb) / 255f,
                                AndroidColor.blue(stroke.colorArgb) / 255f,
                            )
                            cs.setLineWidth((stroke.strokeWidthRatio * view.width).coerceAtLeast(1.5f))
                            stroke.points.forEachIndexed { index, (nx, ny) ->
                                val x = nx * view.width
                                val y = (1f - ny) * view.height
                                if (index == 0) cs.moveTo(x, y) else cs.lineTo(x, y)
                            }
                            cs.stroke()
                            cs.restoreGraphicsState()
                        }
                    }
                }
                doc.save(staged)
            }
            ensureActive()
        }
    }

    suspend fun savePageSpecs(
        input: File,
        output: File,
        pageSpecs: List<PageSaveSpec>,
        setup: PageSetupConfig = PageSetupConfig()
    ): File = withContext(Dispatchers.IO) {
        writeResult(output, listOf(input) + pageSpecs.mapNotNull { it.externalFile }) { staged ->
            val openedExternal = mutableMapOf<String, PDDocument>()
            try {
                open(input).use { src ->
                    PDDocument().use { dst ->
                        for (spec in pageSpecs) {
                            val imported: PDPage = when {
                                spec.originalIndex < 0 -> {
                                    val p = PDPage(PDRectangle.A4)
                                    dst.addPage(p)
                                    p
                                }
                                spec.externalFile != null -> {
                                    val extDoc = openedExternal.getOrPut(spec.externalFile.absolutePath) {
                                        open(spec.externalFile)
                                    }
                                    if (spec.originalIndex !in 0 until extDoc.numberOfPages) continue
                                    dst.importPage(extDoc.getPage(spec.originalIndex))
                                }
                                else -> {
                                    if (spec.originalIndex !in 0 until src.numberOfPages) continue
                                    dst.importPage(src.getPage(spec.originalIndex))
                                }
                            }
                            imported.rotation = Math.floorMod(imported.rotation + spec.extraRotation, 360)

                            fitPage(dst, imported, setup)
                        }
                        dst.save(staged)
                    }
                }
            } finally {
                openedExternal.values.forEach { runCatching { it.close() } }
            }
            ensureActive()
        }
    }

    /** Scales the visible page onto the chosen paper instead of cutting it off at the new edge. */
    private fun fitPage(doc: PDDocument, page: PDPage, setup: PageSetupConfig) {
        if (setup == PageSetupConfig()) return
        val view = VisiblePage(page)
        val paper = when (setup.size) {
            PageSizeOption.ORIGINAL -> PDRectangle(minOf(view.width, view.height), maxOf(view.width, view.height))
            PageSizeOption.A4 -> PDRectangle.A4
            PageSizeOption.LETTER -> PDRectangle.LETTER
            PageSizeOption.LEGAL -> PDRectangle.LEGAL
        }
        val landscape = when (setup.orientation) {
            PageOrientationOption.LANDSCAPE -> true
            PageOrientationOption.PORTRAIT -> false
            PageOrientationOption.ORIGINAL -> view.width > view.height
        }
        val target = if (landscape) PDRectangle(paper.height, paper.width) else PDRectangle(paper.width, paper.height)
        val scale = minOf(target.width / view.width, target.height / view.height)
        val transform = view.fromPage(
            scale,
            (target.width - view.width * scale) / 2f,
            (target.height - view.height * scale) / 2f,
        )
        val clip = view.clip
        if (page.hasContents()) {
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.PREPEND, true, false).use { cs ->
                cs.saveGraphicsState()
                cs.transform(transform)
                cs.addRect(clip.lowerLeftX, clip.lowerLeftY, clip.width, clip.height)
                cs.clip()
            }
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, false).use { cs ->
                cs.restoreGraphicsState()
            }
        }
        for (annotation in page.annotations) {
            val old = annotation.rectangle ?: continue
            val a = transform.transformPoint(old.lowerLeftX, old.lowerLeftY)
            val b = transform.transformPoint(old.upperRightX, old.upperRightY)
            annotation.rectangle = PDRectangle(
                minOf(a.x, b.x), minOf(a.y, b.y), kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.y - b.y),
            )
        }
        page.rotation = 0
        page.mediaBox = target
        page.cropBox = target
    }

    suspend fun addTextAndWatermark(
        input: File,
        output: File,
        pageIndex0: Int?,
        text: String,
        normX: Float,
        normY: Float,
        fontSize: Float = 18f,
        colorArgb: Int = AndroidColor.RED,
        isWatermarkAllPages: Boolean = false,
        watermark: Boolean = isWatermarkAllPages,
    ): File = withContext(Dispatchers.IO) {
        writeResult(output, listOf(input)) { staged ->
            val label = text.replace('\n', ' ').trim()
            require(label.isNotEmpty() && label.length <= 256) { tx("Enter up to 256 characters.", "256 अक्षर तक लिखें।") }
            open(input).use { doc ->
                val targets = if (isWatermarkAllPages || pageIndex0 == null) 0 until doc.numberOfPages else pageIndex0..pageIndex0
                val ascii = label.all { it.code in 32..126 }
                val images = mutableMapOf<Int, TextImage>()
                for (idx in targets) {
                    if (idx !in 0 until doc.numberOfPages) continue
                    ensureActive()
                    val page = doc.getPage(idx)
                    val view = VisiblePage(page)
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        cs.transform(view.toPage())
                        val size: Float
                        if (watermark) {
                            // Diagonal through the page centre, sized to the page, faint enough to read through.
                            val diagonal = kotlin.math.hypot(view.width, view.height)
                            size = (diagonal * 0.62f / textWidthPerPoint(label, ascii))
                                .coerceIn(10f, minOf(view.width, view.height) * 0.16f)
                            cs.setGraphicsStateParameters(
                                PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.28f }
                            )
                            val angle = kotlin.math.atan2(view.height.toDouble(), view.width.toDouble())
                            cs.transform(Matrix.getRotateInstance(angle, view.width / 2f, view.height / 2f))
                        } else {
                            size = fontSize
                            cs.transform(Matrix.getTranslateInstance(normX * view.width, (1f - normY) * view.height))
                        }
                        val offset = if (watermark) -textWidthPerPoint(label, ascii) * size / 2f else 0f
                        if (ascii) {
                            cs.beginText()
                            cs.setFont(PDType1Font.HELVETICA_BOLD, size)
                            cs.setNonStrokingColor(
                                AndroidColor.red(colorArgb) / 255f,
                                AndroidColor.green(colorArgb) / 255f,
                                AndroidColor.blue(colorArgb) / 255f,
                            )
                            cs.newLineAtOffset(offset, if (watermark) -size * 0.36f else 0f)
                            cs.showText(label)
                            cs.endText()
                        } else {
                            val image = images.getOrPut(size.toInt()) { textImage(doc, label, size, true, colorArgb) }
                            cs.drawImage(image.image, offset, if (watermark) -image.height / 2f else 0f, image.width, image.height)
                        }
                    }
                }
                doc.save(staged)
            }
            ensureActive()
        }
    }

    suspend fun textToPdf(context: Context, text: String, title: String): File {
        require(text.isNotBlank()) { tx("There is no text to export.", "PDF बनाने के लिए कोई टेक्स्ट नहीं है।") }
        val content = JSONArray()
        for (line in text.lineSequence()) {
            val paragraph = JSONObject().put("type", "paragraph")
            if (line.isNotEmpty()) {
                paragraph.put("content", JSONArray().put(JSONObject().put("type", "text").put("text", line)))
            }
            content.put(paragraph)
        }
        val document = Document(title = title, content = JSONObject().put("type", "doc").put("content", content).toString())
        return PdfEngine.render(context, document).file
    }

    /** Word refuses a whole document over one control character, so drop what XML 1.0 forbids. */
    internal fun xmlText(value: String): String = buildString(value.length) {
        var index = 0
        while (index < value.length) {
            val code = value.codePointAt(index)
            index += Character.charCount(code)
            when {
                code == '&'.code -> append("&amp;")
                code == '<'.code -> append("&lt;")
                code == '>'.code -> append("&gt;")
                code == 0x9 || code in 0x20..0xD7FF || code in 0xE000..0xFFFD || code in 0x10000..0x10FFFF ->
                    appendCodePoint(code)
                code == 0xA || code == 0xD -> append(' ')
            }
        }
    }

    suspend fun pdfToDocx(input: File, output: File): File = withContext(Dispatchers.IO) {
        writeResult(output, listOf(input)) { staged ->
            val pages = extractAllText(input)
            require(pages.any { it.isNotBlank() }) {
                tx(
                    "This PDF has no selectable text (it may be a scan). Use Image to Text instead.",
                    "इस PDF में चुनने योग्य टेक्स्ट नहीं है (शायद स्कैन है)। इसके लिए Image to Text इस्तेमाल करें।",
                )
            }
            val escapedParas = pages.withIndex().joinToString("") { (index, text) ->
                val lines = text.split("\n").map { xmlText(it).trim() }.filter { it.isNotEmpty() }
                val body = lines.joinToString("") { line ->
                    "<w:p><w:r><w:t xml:space=\"preserve\">$line</w:t></w:r></w:p>"
                }
                if (index == pages.lastIndex) body else "$body<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>"
            }
            val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
    <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
      <w:body>$escapedParas</w:body>
    </w:document>"""
            val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
      <Default Extension="xml" ContentType="application/xml"/>
      <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
    </Types>"""
            val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
    </Relationships>"""
            ZipOutputStream(staged.outputStream().buffered()).use { zos ->
                fun put(name: String, content: String) {
                    zos.putNextEntry(ZipEntry(name))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
                put("[Content_Types].xml", contentTypes)
                put("_rels/.rels", rels)
                put("word/document.xml", documentXml)
            }
            ensureActive()
        }
    }

    suspend fun extractTextBlocks(file: File, pageIndex0: Int): List<EditableTextBlock> = withContext(Dispatchers.IO) {
        open(file).use { doc ->
            if (pageIndex0 !in 0 until doc.numberOfPages) return@withContext emptyList()
            val page = doc.getPage(pageIndex0)
            val pw = page.mediaBox.width.coerceAtLeast(1f)
            val ph = page.mediaBox.height.coerceAtLeast(1f)
            val rawLines = mutableListOf<EditableTextBlock>()
            var counter = 0

            val stripper = object : PDFTextStripper() {
                override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
                    val clean = text?.trim().orEmpty()
                    if (clean.isEmpty() || textPositions.isNullOrEmpty()) return
                    val minX = textPositions.minOf { it.xDirAdj }
                    val maxX = textPositions.maxOf { it.xDirAdj + it.widthDirAdj }
                    val maxY = textPositions.maxOf { it.yDirAdj }
                    val maxH = textPositions.maxOf { it.heightDir }.coerceAtLeast(8f)
                    val minY = (maxY - maxH * 1.15f).coerceAtLeast(0f)
                    val fontSize = textPositions.first().fontSizeInPt.takeIf { it in 6f..72f } ?: 12f

                    val nx = (minX / pw).coerceIn(0f, 0.95f)
                    val ny = (minY / ph).coerceIn(0f, 0.95f)
                    val nw = ((maxX - minX) / pw).coerceIn(0.04f, 1f - nx)
                    val nh = ((maxH * 1.4f) / ph).coerceIn(0.02f, 0.3f)

                    val prev = rawLines.lastOrNull()
                    if (prev != null && kotlin.math.abs(prev.normY - ny) < 0.015f && nx >= prev.normX && (nx - (prev.normX + prev.normW)) < 0.08f) {
                        val mergedRight = maxOf(prev.normX + prev.normW, nx + nw)
                        val mergedBottom = maxOf(prev.normY + prev.normH, ny + nh)
                        val mergedText = "${prev.originalText} $clean"
                        rawLines[rawLines.lastIndex] = prev.copy(
                            originalText = mergedText,
                            currentText = mergedText,
                            normW = (mergedRight - prev.normX).coerceAtMost(1f - prev.normX),
                            normH = (mergedBottom - prev.normY).coerceAtMost(0.3f),
                            origNormW = (mergedRight - prev.normX).coerceAtMost(1f - prev.normX),
                            origNormH = (mergedBottom - prev.normY).coerceAtMost(0.3f)
                        )
                    } else {
                        rawLines.add(
                            EditableTextBlock(
                                id = "blk_${pageIndex0}_${counter++}",
                                pageIndex = pageIndex0,
                                originalText = clean,
                                currentText = clean,
                                normX = nx,
                                normY = ny,
                                normW = nw,
                                normH = nh,
                                origNormX = nx,
                                origNormY = ny,
                                origNormW = nw,
                                origNormH = nh,
                                fontSizePt = fontSize
                            )
                        )
                    }
                }
            }
            stripper.startPage = pageIndex0 + 1
            stripper.endPage = pageIndex0 + 1
            stripper.getText(doc)
            rawLines
        }
    }

    private class TextImage(val image: PDImageXObject, val width: Float, val height: Float)

    private fun textPaint(sizePx: Float, bold: Boolean, colorArgb: Int) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            textSize = sizePx
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    private fun textWidthPerPoint(text: String, ascii: Boolean): Float =
        (if (ascii) PDType1Font.HELVETICA_BOLD.getStringWidth(text) / 1000f
        else textPaint(100f, true, AndroidColor.BLACK).measureText(text) / 100f).coerceAtLeast(0.1f)

    /** The standard PDF fonts have no Devanagari, so shaped text is placed as a transparent image. */
    private fun textImage(doc: PDDocument, text: String, sizePt: Float, bold: Boolean, colorArgb: Int): TextImage {
        // Keep long labels inside a bounded bitmap.
        val natural = textPaint(sizePt * 3f, bold, colorArgb).measureText(text)
        val scale = if (natural > 3000f) 3f * 3000f / natural else 3f
        val paint = textPaint(sizePt * scale, bold, colorArgb)
        val metrics = paint.fontMetrics
        val width = (paint.measureText(text) + 8f).toInt().coerceAtLeast(8)
        val height = (metrics.descent - metrics.ascent + 8f).toInt().coerceAtLeast(8)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            Canvas(bitmap).drawText(text, 4f, 4f - metrics.ascent, paint)
            return TextImage(LosslessFactory.createFromImage(doc, bitmap), width / scale, height / scale)
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawUnicodeTextAsImage(
        doc: PDDocument,
        cs: PDPageContentStream,
        text: String,
        x: Float,
        yTopFromBottom: Float,
        fontSizePt: Float,
        isBold: Boolean,
        colorArgb: Int
    ) {
        val label = textImage(doc, text, fontSizePt, isBold, colorArgb)
        cs.drawImage(label.image, x, yTopFromBottom - label.height, label.width, label.height)
    }

    suspend fun applyTextEdits(
        input: File,
        output: File,
        blocksByPage: Map<Int, List<EditableTextBlock>>
    ): File = withContext(Dispatchers.IO) {
        writeResult(output, listOf(input)) { staged ->
            open(input).use { doc ->
                for ((pageIndex, blocks) in blocksByPage) {
                    if (pageIndex !in 0 until doc.numberOfPages) continue
                    val modified = blocks.filter { it.isModified }
                    if (modified.isEmpty()) continue
                    val page = doc.getPage(pageIndex)
                    val pw = page.mediaBox.width
                    val ph = page.mediaBox.height
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        for (blk in modified) {
                            if (!blk.isNew) {
                                cs.setNonStrokingColor(1f, 1f, 1f)
                                val rx = (blk.origNormX * pw - 2f).coerceAtLeast(0f)
                                val ry = ((1f - (blk.origNormY + blk.origNormH)) * ph - 2f).coerceAtLeast(0f)
                                val rw = blk.origNormW * pw + 4f
                                val rh = blk.origNormH * ph + 4f
                                cs.addRect(rx, ry, rw, rh)
                                cs.fill()
                            }
                            if (!blk.isDeleted && blk.currentText.isNotBlank()) {
                                val singleLine = blk.currentText.replace("\n", " ")
                                val isAscii = singleLine.all { it.code in 32..126 }
                                val tx = blk.normX * pw
                                if (isAscii) {
                                    val r = AndroidColor.red(blk.colorArgb) / 255f
                                    val g = AndroidColor.green(blk.colorArgb) / 255f
                                    val b = AndroidColor.blue(blk.colorArgb) / 255f
                                    cs.beginText()
                                    cs.setFont(if (blk.isBold) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA, blk.fontSizePt)
                                    cs.setNonStrokingColor(r, g, b)
                                    val ty = (1f - blk.normY) * ph - blk.fontSizePt
                                    cs.newLineAtOffset(tx, ty)
                                    cs.showText(singleLine)
                                    cs.endText()
                                } else {
                                    val yTop = (1f - blk.normY) * ph
                                    drawUnicodeTextAsImage(doc, cs, singleLine, tx, yTop, blk.fontSizePt, blk.isBold, blk.colorArgb)
                                }
                            }
                        }
                    }
                }
                doc.save(staged)
            }
            ensureActive()
        }
    }

    suspend fun cropPdfPages(
        input: File,
        output: File,
        pageIndex0: Int?,
        leftPct: Float,
        topPct: Float,
        rightPct: Float,
        bottomPct: Float
    ): File = withContext(Dispatchers.IO) {
        writeResult(output, listOf(input)) { staged ->
            open(input).use { doc ->
                val targets = if (pageIndex0 == null) (0 until doc.numberOfPages) else (pageIndex0..pageIndex0)
                for (idx in targets) {
                    if (idx !in 0 until doc.numberOfPages) continue
                    val page = doc.getPage(idx)
                    val box = page.cropBox ?: page.mediaBox
                    // Margins are given as seen on screen; map them to the unrotated page edges.
                    val (left, top, right, bottom) = when (Math.floorMod(page.rotation, 360)) {
                        90 -> listOf(topPct, rightPct, bottomPct, leftPct)
                        180 -> listOf(rightPct, bottomPct, leftPct, topPct)
                        270 -> listOf(bottomPct, leftPct, topPct, rightPct)
                        else -> listOf(leftPct, topPct, rightPct, bottomPct)
                    }.map { it.coerceIn(0f, 0.4f) }
                    val x = box.lowerLeftX + box.width * left
                    val y = box.lowerLeftY + box.height * bottom
                    val w = box.width * (1f - left - right)
                    val h = box.height * (1f - top - bottom)
                    page.cropBox = PDRectangle(x, y, w, h)
                }
                doc.save(staged)
            }
            ensureActive()
        }
    }
}

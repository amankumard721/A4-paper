package com.a4sizepaper.typing.texttopdf.data

import android.app.Application
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.a4sizepaper.typing.texttopdf.scannerpdf.office.OfficeDocParser
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.*
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.speechPieces
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.util.zip.ZipFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class PdfGeometryTest {
    @get:Rule val temporary = TemporaryFolder()

    @Before fun setUp() {
        PDFBoxResourceLoader.init(ApplicationProvider.getApplicationContext<Application>())
    }

    /** One page per rotation, on a page whose crop box does not start at the origin. */
    private fun fixture(name: String = "source.pdf"): File = temporary.newFile(name).also { file ->
        PDDocument().use { doc ->
            for (turn in listOf(0, 90, 180, 270)) {
                val page = PDPage(PDRectangle(500f, 700f))
                page.cropBox = PDRectangle(50f, 60f, 400f, 600f)
                page.rotation = turn
                doc.addPage(page)
                PDPageContentStream(doc, page).use {
                    it.beginText()
                    it.setFont(PDType1Font.HELVETICA, 20f)
                    it.newLineAtOffset(120f, 300f)
                    it.showText("Body $turn")
                    it.endText()
                }
            }
            doc.save(file)
        }
    }

    private fun keep(file: File) {
        System.getProperty("a4.keep")?.let { file.copyTo(File(it, file.name), overwrite = true) }
    }

    @Test fun visibleCornersMapInsideTheCropBoxForEveryRotation() {
        PDDocument.load(fixture()).use { doc ->
            for (page in doc.pages) {
                val view = VisiblePage(page)
                val box = page.cropBox
                for ((x, y) in listOf(0f to 0f, view.width to 0f, 0f to view.height, view.width to view.height)) {
                    val point = view.toPage().transformPoint(x, y)
                    assertTrue(point.x in box.lowerLeftX - .01f..box.upperRightX + .01f)
                    assertTrue(point.y in box.lowerLeftY - .01f..box.upperRightY + .01f)
                    val back = view.fromPage(1f, 0f, 0f).transformPoint(point.x, point.y)
                    assertEquals(x, back.x, .01f)
                    assertEquals(y, back.y, .01f)
                }
            }
        }
    }

    @Test fun highlighterIsSavedTransparent() = runBlocking {
        val stroke = NormalizedStroke(listOf(.1f to .1f, .5f to .1f), Color.argb(89, 255, 179, 0), .025f, true)
        val pen = NormalizedStroke(listOf(.1f to .1f, .1f to .4f), Color.RED, .005f, false)
        val saved = PdfToolkitEngine.saveAnnotationsToPdf(
            fixture(), File(temporary.root, "marked.pdf"), (0..3).associateWith { listOf(stroke, pen) },
        )
        keep(saved)
        PDDocument.load(saved).use { doc ->
            for (page in doc.pages) {
                val alphas = page.resources.extGStateNames.map { page.resources.getExtGState(it).strokingAlphaConstant }
                assertTrue(alphas.any { it != null && it in 0.3f..0.4f })
            }
        }
    }

    @Test fun pageSetupProducesTheChosenPaperAndKeepsText() = runBlocking {
        val specs = (0..3).map { PageSaveSpec(it) }
        val a4 = PdfToolkitEngine.savePageSpecs(
            fixture(), File(temporary.root, "a4.pdf"), specs,
            PageSetupConfig(PageSizeOption.A4, PageOrientationOption.PORTRAIT),
        )
        keep(a4)
        PDDocument.load(a4).use { doc ->
            for (page in doc.pages) {
                assertEquals(0, page.rotation)
                assertEquals(PDRectangle.A4.width, page.cropBox.width, .01f)
                assertEquals(PDRectangle.A4.height, page.cropBox.height, .01f)
            }
            val text = PDFTextStripper().getText(doc)
            assertTrue(text.contains("Body 0"))
        }
    }

    @Test fun watermarkAndCropWorkOnRotatedPages() = runBlocking {
        val input = fixture()
        val marked = PdfToolkitEngine.addTextAndWatermark(
            input, File(temporary.root, "watermark.pdf"), null, "CONFIDENTIAL", 0f, 0f,
            colorArgb = Color.GRAY, isWatermarkAllPages = true,
        )
        keep(marked)
        PDDocument.load(marked).use { doc ->
            assertTrue(doc.pages.all { page -> page.resources.extGStateNames.any() })
        }
        val cropped = PdfToolkitEngine.cropPdfPages(input, File(temporary.root, "crop.pdf"), null, .1f, .2f, 0f, 0f)
        PDDocument.load(cropped).use { doc ->
            val sideways = doc.getPage(1).cropBox
            // Left/top as seen on a page turned 90° are the bottom and left edges underneath.
            assertEquals(50f + 400f * .2f, sideways.lowerLeftX, .01f)
            assertEquals(60f + 600f * .1f, sideways.lowerLeftY, .01f)
        }
    }

    @Test fun lockedPdfGivesAReadableReason() = runBlocking {
        val locked = PdfToolkitEngine.lockPdf(fixture(), File(temporary.root, "locked.pdf"), "1234")
        val error = assertThrows(IllegalArgumentException::class.java) {
            runBlocking { PdfToolkitEngine.splitPdf(locked, 1, 1, File(temporary.root, "part.pdf")) }
        }
        assertTrue(error.message!!.contains("password"))
    }

    @Test fun wordExportIsValidXmlAndRejectsScans() = runBlocking {
        assertEquals("a&amp;b&lt;c&gt;", PdfToolkitEngine.xmlText("a&b<c>\u0000\u000B"))
        assertEquals("हिंदी 😀", PdfToolkitEngine.xmlText("हिंदी 😀"))
        val docx = PdfToolkitEngine.pdfToDocx(fixture(), File(temporary.root, "out.docx"))
        ZipFile(docx).use { zip ->
            val xml = zip.getInputStream(zip.getEntry("word/document.xml")).readBytes()
            javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.inputStream())
        }
        val scan = temporary.newFile("scan.pdf")
        PDDocument().use { it.addPage(PDPage()); it.save(scan) }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { PdfToolkitEngine.pdfToDocx(scan, File(temporary.root, "scan.docx")) }
        }
        Unit
    }

    @Test fun csvAndSheetColumnsStayAligned() {
        assertEquals(
            listOf(listOf("name", "address"), listOf("Ram", "Delhi, India"), listOf("a \"b\"", "two\nlines")),
            OfficeDocParser.csvRows("\uFEFFname,address\r\nRam,\"Delhi, India\"\r\n\"a \"\"b\"\"\",\"two\nlines\"\r\n"),
        )
        assertEquals(0, OfficeDocParser.columnIndex("A1"))
        assertEquals(27, OfficeDocParser.columnIndex("AB12"))
        assertNull(OfficeDocParser.columnIndex(null))
    }

    @Test fun readAloudSplitsLongPagesWithoutLosingWords() {
        val text = (1..900).joinToString(" ") { if (it % 11 == 0) "शब्द$it।" else "शब्द$it" }
        val pieces = speechPieces(text)
        assertTrue(pieces.size > 1 && pieces.all { it.length <= 900 })
        assertEquals(text, pieces.joinToString(" "))
    }
}

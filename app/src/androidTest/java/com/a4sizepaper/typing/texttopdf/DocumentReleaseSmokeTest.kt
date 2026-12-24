package com.a4sizepaper.typing.texttopdf

import android.graphics.Bitmap
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.a4sizepaper.typing.texttopdf.data.decodeDocumentBitmap
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.a4sizepaper.typing.texttopdf.scannerpdf.data.DeviceDocRepository
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class DocumentReleaseSmokeTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun sameNamedImportsKeepBothCopiesAndOriginals() = runBlocking {
        val repository = DeviceDocRepository(context)
        val shareDirectory = File(context.cacheDir, "shared-files").apply { mkdirs() }
        val firstDir = kotlin.io.path.createTempDirectory(shareDirectory.toPath()).toFile()
        val secondDir = kotlin.io.path.createTempDirectory(shareDirectory.toPath()).toFile()
        val first = File(firstDir, "report.txt").apply { writeText("original one") }
        val second = File(secondDir, "report.txt").apply { writeText("original two") }
        val copies = mutableListOf<File>()
        try {
            for (source in listOf(first, second)) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", source)
                val copy = File(repository.importUriDetailed(uri).getOrThrow().path)
                copies.add(copy)
                assertEquals(source.readText(), copy.readText())
            }
            assertTrue(copies[0].name != copies[1].name)
            assertEquals("original one", copies[0].readText())
            assertEquals("original two", copies[1].readText())
            assertEquals("original one", first.readText())
            assertEquals("original two", second.readText())
        } finally {
            copies.forEach { it.delete() }
            first.delete()
            second.delete()
            firstDir.delete()
            secondDir.delete()
        }
    }

    @Test
    fun keepsHindiFileNamesAndRejectsUnsupportedFiles() = runBlocking {
        val repository = DeviceDocRepository(context)
        val shareDirectory = File(context.cacheDir, "shared-files").apply { mkdirs() }
        val folder = kotlin.io.path.createTempDirectory(shareDirectory.toPath()).toFile()
        val name = "मेरा दस्तावेज़ - " + java.util.UUID.randomUUID().toString().take(8) + ".txt"
        val hindi = File(folder, name).apply { writeText("Sample") }
        val unknown = File(folder, "sample.unsupported").apply { writeText("Sample") }
        var copy: File? = null
        try {
            fun uri(file: File) = FileProvider.getUriForFile(context, context.packageName + ".files", file)
            copy = File(repository.importUriDetailed(uri(hindi)).getOrThrow().path)
            assertEquals(name, copy.name)
            assertTrue(repository.importUriDetailed(uri(unknown)).isFailure)
        } finally {
            copy?.delete()
            hindi.delete()
            unknown.delete()
            folder.delete()
        }
    }

    @Test
    fun exifRotationAndHindiWatermarkSurvivePdfExport() = runBlocking {
        PDFBoxResourceLoader.init(context)
        val directory = kotlin.io.path.createTempDirectory(context.cacheDir.toPath()).toFile()
        val image = File(directory, "landscape.jpg")
        val a4 = File(directory, "a4.pdf")
        val watermarked = File(directory, "watermarked.pdf")
        val bitmap = Bitmap.createBitmap(60, 30, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(android.graphics.Color.BLUE)
            image.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
            ExifInterface(image).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }
            val oriented = checkNotNull(decodeDocumentBitmap(image, 120))
            try {
                assertEquals(30, oriented.width)
                assertEquals(60, oriented.height)
            } finally {
                oriented.recycle()
            }
            PdfToolkitEngine.imagesToPdf(listOf(image), a4)
            PdfToolkitEngine.addTextAndWatermark(a4, watermarked, null, "मेरा दस्तावेज़", 0.2f, 0.5f)
            PDDocument.load(watermarked).use {
                assertEquals(1, it.numberOfPages)
                assertEquals(PDRectangle.A4.width, it.getPage(0).mediaBox.width, 0.01f)
                assertEquals(PDRectangle.A4.height, it.getPage(0).mediaBox.height, 0.01f)
                assertEquals(2, it.getPage(0).resources.xObjectNames.count())
            }
        } finally {
            bitmap.recycle()
            image.delete()
            a4.delete()
            watermarked.delete()
            directory.delete()
        }
    }

    @Test
    fun compressionKeepsSearchableTextAndPageCount() = runBlocking {
        PDFBoxResourceLoader.init(context)
        val directory = kotlin.io.path.createTempDirectory(context.cacheDir.toPath()).toFile()
        val input = File(directory, "original.pdf")
        val output = File(directory, "compressed.pdf")
        val bitmap = Bitmap.createBitmap(1800, 1650, Bitmap.Config.ARGB_8888)
        try {
            val colors = IntArray(bitmap.width * bitmap.height) { Random.nextInt() or 0xFF000000.toInt() }
            bitmap.setPixels(colors, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            PDDocument().use { pdf ->
                val page = PDPage()
                pdf.addPage(page)
                val image = JPEGFactory.createFromImage(pdf, bitmap, 0.98f)
                PDPageContentStream(pdf, page).use { content ->
                    content.drawImage(image, 36f, 250f, 500f, 460f)
                    content.beginText()
                    content.setFont(PDType1Font.HELVETICA, 14f)
                    content.newLineAtOffset(36f, 210f)
                    content.showText("This text remains searchable")
                    content.endText()
                }
                pdf.save(input)
            }
            val compressed = PdfToolkitEngine.compressPdf(input, output)
            assertTrue(compressed.length() < input.length())
            PDDocument.load(compressed).use { pdf ->
                assertEquals(1, pdf.numberOfPages)
                assertEquals("This text remains searchable", PDFTextStripper().getText(pdf).trim())
            }
        } finally {
            bitmap.recycle()
            input.delete()
            output.delete()
            directory.delete()
        }
    }
}


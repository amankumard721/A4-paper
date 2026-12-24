package com.a4sizepaper.typing.texttopdf.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PageSaveSpec
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import java.io.File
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
class PdfToolkitEngineTest {
    @get:Rule val temporary = TemporaryFolder()

    @Before fun setUp() {
        PDFBoxResourceLoader.init(ApplicationProvider.getApplicationContext<Application>())
    }

    private fun fixture(): File = temporary.newFile("source.pdf").also { input ->
        PDDocument().use {
            repeat(3) { _ -> it.addPage(PDPage()) }
            it.save(input)
        }
    }

    @Test fun splitAndPageEditsPreserveOriginalAndExistingOutput() = runBlocking {
        val input = fixture()
        val original = input.readBytes()
        val requested = temporary.newFile("result.pdf").apply { writeText("keep this") }
        val split = PdfToolkitEngine.splitPdf(input, 2, 3, requested)
        assertNotEquals(requested, split)
        assertEquals("keep this", requested.readText())
        PDDocument.load(split).use { assertEquals(2, it.numberOfPages) }
        val edited = PdfToolkitEngine.savePageSpecs(
            input, File(temporary.root, "edited.pdf"), listOf(PageSaveSpec(2, -90), PageSaveSpec(0)),
        )
        PDDocument.load(edited).use {
            assertEquals(2, it.numberOfPages)
            assertEquals(270, it.getPage(0).rotation)
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { PdfToolkitEngine.splitPdf(input, 1, 2, input) }
        }
        assertArrayEquals(original, input.readBytes())
    }

    @Test fun passwordsRequireFourCharactersForNewLocks() = runBlocking {
        val input = fixture()
        val locked = File(temporary.root, "locked.pdf")
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { PdfToolkitEngine.lockPdf(input, locked, "12") }
        }
        assertFalse(locked.exists())
        PdfToolkitEngine.lockPdf(input, locked, "1234")
        assertThrows(InvalidPasswordException::class.java) { PDDocument.load(locked).close() }
        val unlocked = PdfToolkitEngine.unlockPdf(input = locked, output = File(temporary.root, "unlocked.pdf"), password = "1234")
        PDDocument.load(unlocked).use { assertEquals(3, it.numberOfPages) }
    }
}

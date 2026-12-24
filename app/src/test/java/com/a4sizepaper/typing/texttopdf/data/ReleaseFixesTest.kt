package com.a4sizepaper.typing.texttopdf.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.a4sizepaper.typing.texttopdf.scannerpdf.SuiteLanguage
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.a4sizepaper.typing.texttopdf.scannerpdf.runTask
import com.a4sizepaper.typing.texttopdf.ui.shownError
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import java.io.File
import kotlinx.coroutines.CancellationException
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
class ReleaseFixesTest {
    @get:Rule val temporary = TemporaryFolder()
    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    @Before fun setUp() {
        PDFBoxResourceLoader.init(context)
        SuiteLanguage.hindi = false
    }

    private fun pdf(name: String, pages: Int) = temporary.newFile(name).also { file ->
        PDDocument().use { doc -> repeat(pages) { doc.addPage(PDPage()) }; doc.save(file) }
    }

    @Test fun wrongPasswordIsReportedAsAWrongPasswordAndLeavesNoFile() = runBlocking {
        val locked = PdfToolkitEngine.lockPdf(pdf("a.pdf", 2), File(temporary.root, "locked.pdf"), "right-one")
        val target = File(temporary.root, "open.pdf")
        val failure = runTask { PdfToolkitEngine.unlockPdf(locked, target, "wrong-one") }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertEquals("Incorrect password. Please try again.", failure!!.message)
        assertFalse(target.exists())
        assertEquals(2, PdfToolkitEngine.pageTotal(PdfToolkitEngine.unlockPdf(locked, target, "right-one")))
    }

    @Test fun compressingALockedPdfAsksToUnlockIt() = runBlocking {
        val locked = PdfToolkitEngine.lockPdf(pdf("b.pdf", 1), File(temporary.root, "locked.pdf"), "right-one")
        val failure = runTask { PdfToolkitEngine.compressPdf(locked, File(temporary.root, "small.pdf")) }.exceptionOrNull()
        assertEquals("Unlock the PDF before compressing it.", failure?.message)
    }

    @Test fun leavingAScreenIsNotReportedAsAFailure() {
        assertThrows(CancellationException::class.java) { runTask { throw CancellationException("left") } }
        assertEquals("x", runTask { error("x") }.exceptionOrNull()?.message)
    }

    @Test fun hindiErrorsAlwaysStartInHindi() {
        assertEquals("PDF नहीं खुल सकी।", shownError("Cannot open PDF.", true))
        assertEquals("Cannot open PDF.", shownError("Cannot open PDF.", false))
        val unknown = shownError("Something odd happened", true)
        assertTrue(unknown.first() in '\u0900'..'\u097F' && "Something odd happened" in unknown)
        assertTrue("पासवर्ड" in shownError("Password-protected or encrypted PDFs are not supported.", true))
    }
}

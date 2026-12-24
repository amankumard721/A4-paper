package com.a4sizepaper.typing.texttopdf.pdf

import android.app.Application
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.nameMatches
import com.a4sizepaper.typing.texttopdf.ui.BesideSelection
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class PdfPhraseSearchTest {
    /** The sample was printed by a browser from English and Hindi text. */
    @Test fun findsWordsInARealPdf() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val file = File(app.cacheDir, "sample.pdf")
        javaClass.getResourceAsStream("/search-sample.pdf")!!.use { input -> file.outputStream().use { input.copyTo(it) } }
        val session = PdfTextSession(app, file)
        val text = session.page(0).text
        session.close()
        fun found(query: String) = PdfPhraseSearch(query).let { search -> search.exact(text).ifEmpty { search.loose(text) } }
        for (query in listOf("Rent agreement", "first tenant", "office", "SPACED HEADING", "किराया", "दस्तावेज़", "हिंदी", "किरायेदार", "मंज़ूर", "समझौता")) {
            assertTrue("$query should be found", found(query).isNotEmpty())
        }
        assertEquals(2, found("किराया").count { text.substring(it) == "कराया" })
        for (query in listOf("passport", "बिजली", "नमस्कार", "zz")) assertEquals(query, emptyList<IntRange>(), found(query))
    }

    @Test fun fileNamesMatchWhateverJoinsTheWords() {
        assertTrue(nameMatches("Rent_Agreement-2.pdf", "agreement rent"))
        assertTrue(nameMatches("किराया_रसीद.pdf", "किराया रसीद"))
        assertFalse(nameMatches("Rent_Agreement.pdf", "rent bill"))
    }

    /** A zoomed page reaches far outside the window on every side; the copy menu must not follow it. */
    @Test fun copyMenuStaysOnTheScreen() {
        val window = IntSize(1080, 2000)
        val menu = IntSize(700, 130)
        for (x in listOf(-2500f, -300f, 200f, 900f, 2600f)) for (y in listOf(-3000f, 0f, 60f, 900f, 1950f, 5000f)) {
            val at = BesideSelection(Rect(x, y, x + 400f, y + 60f), 21, 105) { null }
                .calculatePosition(IntRect(0, 0, 3400, 4800), window, LayoutDirection.Ltr, menu)
            assertTrue("$x,$y gives $at", at.x >= 0 && at.x + menu.width <= window.width && at.y >= 0 && at.y + menu.height <= window.height)
        }
    }
}

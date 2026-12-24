package com.a4sizepaper.typing.texttopdf

import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuitePdfTextEditorScreen
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import com.a4sizepaper.typing.texttopdf.scannerpdf.SuiteLanguage
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuitePdfViewerScreen
import com.a4sizepaper.typing.texttopdf.ui.LekhakTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.File

/** The PDF drawing library is not on the test machine; only the number of pages matters for the layout. */
@Implements(PdfRenderer::class)
class TwoBlankPages {
    @Implementation fun __constructor__(@Suppress("UNUSED_PARAMETER") input: ParcelFileDescriptor) = Unit
    @Implementation fun getPageCount() = 2
    @Implementation fun openPage(@Suppress("UNUSED_PARAMETER") index: Int): PdfRenderer.Page = org.robolectric.shadow.api.Shadow.newInstanceOf(PdfRenderer.Page::class.java)
    @Implementation fun close() = Unit
    @Implementation fun finalize() = Unit
}

@Implements(PdfRenderer.Page::class)
class BlankPage {
    @Implementation fun getWidth() = 595
    @Implementation fun getHeight() = 842
    @Implementation fun render(b: Bitmap, r: android.graphics.Rect?, m: android.graphics.Matrix?, mode: Int) = Unit
    @Implementation fun close() = Unit
    @Implementation fun finalize() = Unit
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [28], shadows = [TwoBlankPages::class, BlankPage::class], qualifiers = "w390dp-h844dp-xhdpi")
class PdfViewerLayoutTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun firstPageStartsBelowTheTopBar() = check("normal")

    // The old fixed gap was already too small for large letters.
    @Test @Config(fontScale = 1.5f) fun firstPageStartsBelowATallTopBar() = check("large")

    private fun check(name: String) {
        PDFBoxResourceLoader.init(rule.activity)
        SuiteLanguage.hindi = true
        val file = File(rule.activity.cacheDir, "page.pdf")
        PDDocument().use { it.addPage(PDPage(PDRectangle.A4)); it.addPage(PDPage(PDRectangle.A4)); it.save(file) }
        rule.runOnUiThread { rule.activity.actionBar?.hide() }
        rule.setContent {
            LekhakTheme("light", "hi") {
                SuitePdfViewerScreen(
                    file.path, isBookmarked = false, onProAction = { _, run -> run() },
                    adBanner = { Box(Modifier.fillMaxWidth().height(90.dp)) }, onToggleBookmark = {}, onBack = {},
                    onOpenTextEditor = {}, onOpenPageManager = {}, onSavedNewFile = {}, onOperationComplete = { _, _, _ -> },
                )
            }
        }
        rule.waitUntil(15_000) { runCatching { rule.onNodeWithContentDescription("वापस").assertExists() }.isSuccess }
        repeat(20) { rule.waitForIdle(); Thread.sleep(50) }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(picture)) }
        File("build/screens/pdf-viewer-$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }

        // Down the middle of the screen: white bar, then the grey desk, then the white page.
        val back = rule.onNodeWithContentDescription("वापस").getUnclippedBoundsInRoot()
        val density = rule.activity.resources.displayMetrics.density
        val x = picture.width / 2
        var y = (back.bottom.value * density).toInt()
        fun white() = picture.getPixel(x, y) == Color.WHITE
        while (white()) y++
        val barEnd = y
        while (!white()) y++
        assertEquals("gap between bar and page, in dp", 10f, (y - barEnd) / density, 2f)
    }

    @Test fun tapOnAnEmptyPlaceWritesThereAndSaves() {
        PDFBoxResourceLoader.init(rule.activity)
        SuiteLanguage.hindi = false
        val file = File(rule.activity.cacheDir, "form.pdf")
        PDDocument().use { it.addPage(PDPage(PDRectangle.A4)); it.save(file) }
        var saved: String? = null
        var left = false
        rule.runOnUiThread { rule.activity.actionBar?.hide() }
        rule.setContent {
            LekhakTheme("light", "en") {
                SuitePdfTextEditorScreen(file.path, rule.activity.cacheDir, onBack = { left = true }, onSavedNewFile = { saved = it })
            }
        }
        fun until(check: () -> Unit) = rule.waitUntil(15_000) { runCatching(check).isSuccess }
        until { rule.onNodeWithContentDescription("Editable PDF Page").assertExists() }
        rule.onNodeWithContentDescription("Editable PDF Page").performTouchInput { click(androidx.compose.ui.geometry.Offset(width * .3f, height * .4f)) }
        until { rule.onNodeWithText("Write text").assertExists() }
        rule.onNode(hasSetTextAction()).performTextInput("Received with thanks")
        rule.onNodeWithText("Done").performClick()
        rule.waitForIdle()
        // Unsaved writing is never dropped silently.
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        until { rule.onNodeWithText("Leave without saving?").assertExists() }
        assertEquals(false, left)
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(picture)) }
        File("build/screens/pdf-write.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        rule.onNodeWithText("Save").performClick()
        rule.waitUntil(15_000) { saved != null }
        PDDocument.load(File(saved!!)).use { assertEquals("Received with thanks", com.tom_roush.pdfbox.text.PDFTextStripper().getText(it).trim()) }
    }
}

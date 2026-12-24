package com.a4sizepaper.typing.texttopdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.a4sizepaper.typing.texttopdf.data.DocumentEntry
import com.a4sizepaper.typing.texttopdf.data.GridSheet
import com.a4sizepaper.typing.texttopdf.data.SheetBook
import com.a4sizepaper.typing.texttopdf.domain.Document
import com.a4sizepaper.typing.texttopdf.domain.Templates
import com.a4sizepaper.typing.texttopdf.scannerpdf.SuiteLanguage
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocType
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocumentItem
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.SuiteNavTab
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuiteHomeScreen
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuiteScannerOcrScreen
import com.a4sizepaper.typing.texttopdf.ui.AppTheme
import com.a4sizepaper.typing.texttopdf.ui.EditorExportOptions
import com.a4sizepaper.typing.texttopdf.ui.LekhakTheme
import com.a4sizepaper.typing.texttopdf.ui.SpreadsheetScreen
import com.a4sizepaper.typing.texttopdf.ui.TemplateGallery
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Raw app screens for the Play listing, in both languages. Skipped unless build/store/page.jpg is there; run one test per Gradle call. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h780dp-xxhdpi")
class StoreShotsTest {
    private val page = File("build/store/page.jpg")

    @get:Rule(order = 0) val startup = object : org.junit.rules.ExternalResource() {
        override fun before() {
            // Before the app starts: a skipped run must leave nothing behind for the other tests.
            assumeTrue(page.exists())
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
            runCatching { androidx.work.WorkManager.initialize(app, androidx.work.Configuration.Builder().build()) }
        }
    }
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    private fun picture(name: String) {
        rule.mainClock.advanceTimeBy(1_500)
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bitmap)) }
        File("build/store/$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun show(hindi: Boolean, content: @Composable () -> Unit) {
        SuiteLanguage.hindi = hindi
        rule.runOnUiThread {
            rule.activity.setContentView(androidx.compose.ui.platform.ComposeView(rule.activity).apply {
                setContent {
                    LekhakTheme("light", if (hindi) "hi" else "en") {
                        Box(Modifier.fillMaxSize().background(AppTheme.colors.bg)) { content() }
                    }
                }
            })
        }
        rule.waitForIdle()
    }

    private fun code(hindi: Boolean) = if (hindi) "hi" else "en"

    private fun home(hindi: Boolean) {
        val names = if (hindi) listOf("किराया समझौता.pdf", "बायोडाटा.docx", "स्कूल फ़ीस.xlsx", "नोट्स.txt")
        else listOf("Rent agreement.pdf", "My resume.docx", "School fees.xlsx", "Class notes.txt")
        val types = listOf(DocType.PDF, DocType.DOCX, DocType.XLSX, DocType.TXT)
        val files = names.mapIndexed { i, name -> DocumentItem("/x/$name", name, listOf(245_000L, 88_000L, 31_000L, 12_000L)[i], 1_798_000_000_000 - i * 90_000_000L, types[i]) }
        val draft = DocumentEntry("store", if (hindi) "छुट्टी के लिए आवेदन" else "Leave application", 1_798_000_000_000, 1_798_000_000_000, false)
        show(hindi) {
            var tab by remember { mutableStateOf(SuiteNavTab.ALL) }
            SuiteHomeScreen(
                allDocuments = files, navTab = tab, onNavTab = { tab = it }, onOpenIdCardScanner = {},
                onEditText = {}, onPathMoved = { _, _ -> }, recentPaths = emptyList(), bookmarks = emptySet(),
                isLoading = false, latestA4Doc = draft, a4Drafts = listOf(draft), outputDir = File("build"),
                isPro = false, isHindi = hindi, adBanner = {}, onRefreshDocs = {}, onImportUris = {}, onToggleBookmark = {},
                onOpenDocument = {}, onEditInA4 = {}, onOpenPdfTextEditor = {}, onAddPdfText = {}, onOpenPdfMarkup = {},
                onProAction = { _, action -> action() }, onOpenPdfPageManager = {}, onOpenScanner = {}, onNewA4Doc = {},
                onOpenTemplates = {}, onOpenA4Doc = {}, onRenameA4Doc = { _, _ -> }, onDeleteA4Doc = {}, onOpenPro = {},
                onOpenSettings = {}, onOperationComplete = { _, _, _ -> },
            )
        }
        picture("home-${code(hindi)}")
        rule.onNodeWithText(if (hindi) "टूल्स" else "Tools").performClick()
        picture("tools-${code(hindi)}")
    }

    @Test fun homeEnglish() = home(false)
    @Test fun homeHindi() = home(true)

    private fun simple(hindi: Boolean) {
        show(hindi) { TemplateGallery({}, {}) }
        picture("templates-${code(hindi)}")
        val rows = if (hindi) listOf(
            listOf("नाम", "कक्षा", "फ़ीस", "जमा"), listOf("आशा वर्मा", "8", "1200", "हाँ"), listOf("रवि कुमार", "7", "1100", "हाँ"),
            listOf("नेहा सिंह", "9", "1350", "नहीं"), listOf("इमरान अली", "8", "1200", "हाँ"), listOf("पूजा यादव", "10", "1500", "हाँ"),
            listOf("सोनू दास", "6", "1000", "नहीं"), listOf("मीना गुप्ता", "9", "1350", "हाँ"), listOf("राहुल राज", "10", "1500", "हाँ"),
            listOf("कुल", "", "10200", ""),
        ) else listOf(
            listOf("Name", "Class", "Fees", "Paid"), listOf("Asha V.", "8", "1200", "Yes"), listOf("Ravi K.", "7", "1100", "Yes"),
            listOf("Neha S.", "9", "1350", "No"), listOf("Imran A.", "8", "1200", "Yes"), listOf("Pooja Y.", "10", "1500", "Yes"),
            listOf("Sonu D.", "6", "1000", "No"), listOf("Meena G.", "9", "1350", "Yes"), listOf("Rahul R.", "10", "1500", "Yes"),
            listOf("Total", "", "10200", ""),
        )
        val cells = rows.flatMapIndexed { r, row -> row.mapIndexed { c, text -> (r to c) to text } }.filter { it.second.isNotEmpty() }.toMap()
        show(hindi) { SpreadsheetScreen(SheetBook(if (hindi) "स्कूल फ़ीस" else "School fees", listOf(GridSheet(if (hindi) "अप्रैल" else "April", cells)), emptyList()), {}, {}, {}) }
        picture("sheet-${code(hindi)}")
        show(hindi) { EditorExportOptions(if (hindi) "छुट्टी के लिए आवेदन" else "Leave application", false, {}, {}) }
        picture("export-${code(hindi)}")
        // The letter itself is drawn by the real editor in a browser.
        val values = if (hindi) mapOf("name" to "आशा वर्मा", "school" to "राजकीय उच्च विद्यालय", "schoolAddress" to "पटना, बिहार", "class" to "8 (क)", "roll" to "14", "days" to "2", "from" to "11/01/2027", "to" to "12/01/2027", "date" to "09/01/2027", "reason" to "मेरे परिवार में विवाह है।")
        else mapOf("name" to "Asha Verma", "school" to "Government High School", "schoolAddress" to "Patna, Bihar", "class" to "8 (A)", "roll" to "14", "days" to "2", "from" to "11/01/2027", "to" to "12/01/2027", "date" to "09/01/2027", "reason" to "There is a wedding in my family.")
        val letter = Document(title = "Letter", content = Templates.all.first { it.id == "school" }.content(hindi, values))
        File("build/store/letter-${code(hindi)}.json").writeText(letter.toJson().put("language", code(hindi)).put("dark", false).put("renderOnly", false).toString())
    }

    @Test fun simpleEnglish() = simple(false)
    @Test fun simpleHindi() = simple(true)

    private fun scan(hindi: Boolean) {
        val copy = File.createTempFile("scan", ".jpg").also { page.copyTo(it, true) }
        show(hindi) { SuiteScannerOcrScreen(outputDir = copy.parentFile!!, initialFiles = listOf(copy), onBack = {}, onOperationComplete = { _, _, _ -> }) }
        rule.waitUntil(20_000) { runCatching { rule.onNodeWithContentDescription(if (hindi) "पूर्वावलोकन" else "Preview").assertExists() }.isSuccess || runCatching { rule.onNodeWithText(if (hindi) "क्रॉप" else "Crop").assertExists() }.isSuccess }
        Thread.sleep(1_500)
        rule.waitForIdle()
        rule.onNodeWithText(if (hindi) "क्रॉप" else "Crop").performClick()
        rule.waitForIdle()
        val crop = rule.onNodeWithContentDescription(if (hindi) "कोनों को कागज़ के किनारों तक खींचें" else "Drag the corners to the edges of the paper")
        rule.waitUntil(20_000) { Thread.sleep(50); runCatching { crop.assertExists() }.isSuccess }
        val area = crop.fetchSemanticsNode().size
        val density = rule.activity.resources.displayMetrics.density
        val margin = 26 * density
        val scale = minOf((area.width - 2 * margin) / 900f, (area.height - 2 * margin) / 1200f)
        val origin = Offset((area.width - 900 * scale) / 2, (area.height - 1200 * scale) / 2)
        // The paper's corners in page.jpg, clockwise from the top left.
        val from = listOf(Offset(0f, 0f), Offset(900f, 0f), Offset(900f, 1200f), Offset(0f, 1200f))
        val to = listOf(Offset(150f, 130f), Offset(790f, 190f), Offset(830f, 1090f), Offset(70f, 1040f))
        for (i in listOf(0, 1, 3, 2)) crop.performTouchInput {
            down(origin + from[i] * scale)
            val step = (to[i] - from[i]) * scale / 10f
            repeat(10) { moveBy(step) }
            up()
        }
        picture("scan-${code(hindi)}")
    }

    @Test fun scanEnglish() = scan(false)
    @Test fun scanHindi() = scan(true)

    private fun host(view: View): View? = if (view is com.a4sizepaper.typing.texttopdf.editor.EditorHost) view
    else (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { host(group.getChildAt(it)) } }

    private fun editor(hindi: Boolean) {
        rule.waitUntil(20_000) { runCatching { rule.onNodeWithText("Get started").assertExists() }.isSuccess }
        if (hindi) rule.onNodeWithText("हिंदी").performClick()
        rule.onNodeWithText(if (hindi) "शुरू करें" else "Get started").performClick()
        val first = if (hindi) "अपनी पहली पंक्ति लिखें" else "Write your first line"
        rule.waitUntil(20_000) { runCatching { rule.onNodeWithText(first).assertExists() }.isSuccess }
        rule.onNodeWithText(first).performClick()
        rule.waitUntil(20_000) { rule.runOnIdle { host(rule.activity.window.decorView) != null } }
        val editor = rule.runOnIdle { host(rule.activity.window.decorView)!! }
        val send = editor.javaClass.getDeclaredField("onMessage").apply { isAccessible = true }.get(editor) as (JSONObject) -> Unit
        rule.runOnUiThread {
            send(JSONObject().put("type", "ready"))
            send(JSONObject().put("type", "selection").put("canUndo", true).put("align", "justify").put("fontSize", 12))
        }
        picture("editor-${code(hindi)}")
        val place = IntArray(2).also(editor::getLocationInWindow)
        File("build/store/editor-${code(hindi)}.txt").writeText("${place[0]} ${place[1]} ${editor.width} ${editor.height}")
    }

    @Test fun editorEnglish() = editor(false)
    @Test fun editorHindi() = editor(true)
}

package com.a4sizepaper.typing.texttopdf

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.a4sizepaper.typing.texttopdf.data.DocumentEntry
import com.a4sizepaper.typing.texttopdf.scannerpdf.SuiteLanguage
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocType
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocumentItem
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.SuiteNavTab
import com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuiteHomeScreen
import com.a4sizepaper.typing.texttopdf.ui.AppTheme
import com.a4sizepaper.typing.texttopdf.ui.EditorExportOptions
import com.a4sizepaper.typing.texttopdf.ui.EditorFormatState
import com.a4sizepaper.typing.texttopdf.ui.EditorToolbar
import com.a4sizepaper.typing.texttopdf.ui.LekhakTheme
import com.a4sizepaper.typing.texttopdf.ui.Onboarding
import org.junit.Assert.assertEquals
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performScrollTo
import com.a4sizepaper.typing.texttopdf.domain.PageSettings
import com.a4sizepaper.typing.texttopdf.domain.Template
import com.a4sizepaper.typing.texttopdf.domain.Templates
import com.a4sizepaper.typing.texttopdf.ui.MediaSelection
import com.a4sizepaper.typing.texttopdf.ui.PageSetupDialog
import com.a4sizepaper.typing.texttopdf.ui.TemplateGallery
import com.a4sizepaper.typing.texttopdf.ui.TemplatePreview
import org.junit.Assert.assertTrue
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import com.a4sizepaper.typing.texttopdf.billing.BillingUiState
import com.a4sizepaper.typing.texttopdf.billing.PlanKind
import com.a4sizepaper.typing.texttopdf.billing.PricingPhaseSnapshot
import com.a4sizepaper.typing.texttopdf.billing.ProFeature
import com.a4sizepaper.typing.texttopdf.billing.ProPlanOption
import com.a4sizepaper.typing.texttopdf.ui.ProPaywallContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.pinch
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.material.icons.filled.Edit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Opens the redesigned screens for real, taps through them and leaves pictures in build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class ScreenShotsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun picture(name: String) {
        rule.mainClock.advanceTimeBy(1_500)
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bitmap)) }
        val out = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun show(hindi: Boolean, dark: Boolean, content: @Composable () -> Unit) {
        SuiteLanguage.hindi = hindi
        rule.runOnUiThread { rule.activity.actionBar?.hide() }
        rule.setContent {
            LekhakTheme(if (dark) "dark" else "light", if (hindi) "hi" else "en") {
                Box(Modifier.fillMaxSize().background(AppTheme.colors.bg)) { content() }
            }
        }
    }

    private val files = listOf(
        DocumentItem("/x/Rent agreement.pdf", "Rent agreement.pdf", 245_000, 1_790_000_000_000, DocType.PDF),
        DocumentItem("/x/Resume.docx", "Resume.docx", 88_000, 1_789_000_000_000, DocType.DOCX),
        DocumentItem("/x/School fees.xlsx", "School fees.xlsx", 31_000, 1_788_000_000_000, DocType.XLSX),
        DocumentItem("/x/Notes.txt", "Notes.txt", 2_000, 1_787_000_000_000, DocType.TXT),
    )
    private val draft = DocumentEntry("1", "छुट्टी के लिए आवेदन", 1_790_000_000_000, 1_790_000_000_000, false)
    private var openedText: String? = null

    @Composable
    private fun Home(docs: List<DocumentItem>, drafts: List<DocumentEntry>, hindi: Boolean) {
        var tab by remember { mutableStateOf(SuiteNavTab.ALL) }
        SuiteHomeScreen(
            allDocuments = docs, navTab = tab, onNavTab = { tab = it }, onOpenIdCardScanner = {},
            onEditText = { openedText = it }, onPathMoved = { _, _ -> }, recentPaths = emptyList(), bookmarks = emptySet(),
            isLoading = false, latestA4Doc = drafts.firstOrNull(), a4Drafts = drafts, outputDir = File("build"),
            isPro = false, isHindi = hindi, adBanner = { Box(Modifier.fillMaxWidth().height(50.dp).background(Color(0xFFCFD8DC))) }, onRefreshDocs = {}, onImportUris = {}, onToggleBookmark = {},
            onOpenDocument = {}, onEditInA4 = {}, onOpenPdfTextEditor = {}, onAddPdfText = {}, onOpenPdfMarkup = {},
            onProAction = { _, action -> action() }, onOpenPdfPageManager = {}, onOpenScanner = {}, onNewA4Doc = {},
            onOpenTemplates = {}, onOpenA4Doc = {}, onRenameA4Doc = { _, _ -> }, onDeleteA4Doc = {}, onOpenPro = {},
            onOpenSettings = {}, onOperationComplete = { _, _, _ -> },
        )
    }

    @Test fun homeInHindi() {
        show(hindi = true, dark = false) { Home(files, listOf(draft), true) }
        picture("home-hi-light")
        rule.onNodeWithText("टूल्स").performClick()
        picture("tools-hi-light")
        rule.onNodeWithText("हाल की").performClick()
        picture("recent-hi-light")
    }

    @Test fun swipingTheFilesWalksThroughTheKinds() {
        show(hindi = false, dark = false) { Home(files, emptyList(), false) }
        rule.onNodeWithText("Rent agreement.pdf").performTouchInput { swipeLeft() }
        rule.onNodeWithText("Resume.docx").assertDoesNotExist()
        rule.onNodeWithText("Rent agreement.pdf").performTouchInput { swipeLeft() }
        rule.onNodeWithText("Resume.docx").assertIsDisplayed()
        rule.onNodeWithText("Rent agreement.pdf").assertDoesNotExist()
        picture("home-word")
        rule.onNodeWithText("Resume.docx").performTouchInput { swipeLeft() }
        rule.onNodeWithText("School fees.xlsx").assertIsDisplayed().performTouchInput { swipeRight() }
        rule.onNodeWithText("Resume.docx").performTouchInput { swipeRight() }
        rule.onNodeWithText("Rent agreement.pdf").performTouchInput { swipeRight() }
        // Already at the first one: nothing left to go back to.
        rule.onNodeWithText("Rent agreement.pdf").performTouchInput { swipeRight() }
        rule.onNodeWithText("Resume.docx").assertExists()
    }

    @Test fun continueRowLeavesAfterAWhile() {
        show(hindi = false, dark = false) { Home(files, listOf(draft.copy(id = "resume-test")), false) }
        rule.onNodeWithText("Continue where you left").assertIsDisplayed()
        rule.mainClock.advanceTimeBy(9_500)
        rule.onNodeWithText("Continue where you left").assertDoesNotExist()
        rule.onNodeWithText("My typed documents").assertExists()
    }

    @Test fun homeSearchForgivesWordOrder() {
        show(hindi = false, dark = false) { Home(files, emptyList(), false) }
        rule.onNodeWithText("Search your files").performClick()
        rule.waitForIdle()
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("agreement rent")
        rule.onAllNodesWithText("Rent agreement.pdf").onLast().assertIsDisplayed()
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("zzz")
        rule.onNodeWithText("Look on the phone").assertIsDisplayed()
    }

    @Test fun sheetZoomsWithTwoFingers() {
        val sheet = com.a4sizepaper.typing.texttopdf.data.GridSheet("April", mapOf((0 to 0) to "Name", (0 to 1) to "Fees", (1 to 0) to "Asha", (1 to 1) to "1200"))
        var asked = ""
        show(hindi = false, dark = false) {
            com.a4sizepaper.typing.texttopdf.ui.SpreadsheetScreen(com.a4sizepaper.typing.texttopdf.data.SheetBook("Fees", listOf(sheet), emptyList()), {}, {}, { asked = it })
        }
        picture("sheet")
        val grid = rule.onNodeWithContentDescription("Sheet, A1 Name")
        // Second row, second column: 44 + 72 dp across, two rows of 30 dp down.
        grid.performTouchInput { click(Offset(130.dp.toPx(), 75.dp.toPx())) }
        rule.onNodeWithContentDescription("Sheet, B2 1200").assertExists()
        rule.onNodeWithText("1200").assertIsDisplayed()
        rule.onNodeWithContentDescription("Sheet, B2 1200").performTouchInput {
            pinch(center - Offset(100f, 0f), center - Offset(200f, 0f), center + Offset(100f, 0f), center + Offset(200f, 0f))
        }
        rule.onNodeWithText("%", substring = true).assertIsDisplayed()
        picture("sheet-zoomed")
        rule.onNodeWithText("Make PDF").performClick()
        assertEquals("save", asked)
    }

    @Test fun homeInDark() {
        show(hindi = false, dark = true) { Home(files, listOf(draft), false) }
        picture("home-en-dark")
        rule.onNodeWithText("Tools").performClick()
        picture("tools-en-dark")
    }

    @Test fun emptyHome() {
        show(hindi = false, dark = false) { Home(emptyList(), emptyList(), false) }
        rule.onNodeWithText("No files yet").assertExists()
        picture("home-empty")
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi", fontScale = 1.3f)
    fun homeOnSmallPhoneWithLargeText() {
        show(hindi = true, dark = false) { Home(files, listOf(draft), true) }
        picture("home-small")
        rule.onNodeWithText("टूल्स").performClick()
        picture("tools-small")
    }

    @Test fun textToPdfKeepsTextAndHandsItToTheEditor() {
        show(hindi = false, dark = false) { Home(files, emptyList(), false) }
        rule.onNodeWithText("Text to PDF").performClick()
        rule.onNodeWithText("Make PDF").assertIsNotEnabled()
        picture("composer-empty")
        rule.onNodeWithText("Type or paste your text here").performTextInput("Dear Sir,\nI need two days of leave.")
        rule.onNodeWithText("Make PDF").assertIsEnabled()
        picture("composer-text")
        rule.onNodeWithContentDescription("Close").performClick()
        rule.onNodeWithText("Keep writing").performClick()
        rule.onNodeWithText("Style it").performClick()
        rule.waitForIdle()
        assertEquals("Dear Sir,\nI need two days of leave.", openedText)
    }

    @Test fun onboarding() {
        var chosen: String? = null
        show(hindi = false, dark = false) { Onboarding("en") { chosen = it } }
        picture("onboarding-en")
        rule.onNodeWithText("हिंदी").performClick()
        picture("onboarding-hi")
        rule.onNodeWithText("शुरू करें").assertIsDisplayed().performClick()
        assertEquals("hi", chosen)
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi", fontScale = 1.3f)
    fun onboardingOnSmallPhone() {
        show(hindi = true, dark = true) { Onboarding("hi") {} }
        rule.onNodeWithText("शुरू करें").assertIsDisplayed()
        picture("onboarding-small-dark")
    }

    @Test fun exportChoices() {
        show(hindi = true, dark = false) { EditorExportOptions("छुट्टी के लिए आवेदन", false, {}, {}) }
        picture("export-sheet")
    }

    private val plain = EditorFormatState(true, false, false, false, "#111827", "", "left", 0, false, false, 12, "Noto Sans", 1.5, 8)

    @Test fun ribbonOpensThePictureTabByItself() {
        var media by mutableStateOf(MediaSelection())
        val sent = mutableListOf<String>()
        show(hindi = true, dark = false) {
            Column {
                EditorToolbar(plain, media, true, false, true, { name, value -> sent += "$name:$value" }, {}, {}, {}, {}, {}, {}, {})
            }
        }
        for ((tab, tool) in listOf("होम" to null, "जोड़ें" to "लाइन", "पैराग्राफ" to "शीर्षक 1", "पेज" to "सब चुनें")) {
            rule.onNodeWithText(tab).performClick()
            tool?.let { rule.onNodeWithText(it).performScrollTo().performClick() }
            picture("ribbon-$tab")
        }
        media = MediaSelection(image = true, imageWidth = 60)
        rule.onNodeWithText("नीचे लिखें").assertIsDisplayed().performClick()
        rule.onNodeWithText("छोटा").performClick()
        picture("ribbon-image")
        media = MediaSelection(table = true)
        rule.onNodeWithText("टेबल").performClick()
        rule.onNodeWithText("नीचे पंक्ति").performClick()
        picture("ribbon-table")
        assertEquals(listOf("divider:null", "heading:1", "selectAll:null", "writeBelow:null", "imageWidth:50", "addRowAfter:null"), sent)
    }

    @Test fun templatesFromListToLetter() {
        var chosen by mutableStateOf<Template?>(null)
        var used: Map<String, String>? = null
        show(hindi = true, dark = false) {
            val template = chosen
            if (template == null) TemplateGallery({}, { chosen = it })
            else TemplatePreview(template, { chosen = null }, {}) { _, values, _ -> used = values }
        }
        picture("templates-gallery")
        rule.onNode(hasSetTextAction()).performTextInput("छुट्टी")
        picture("templates-search")
        rule.runOnUiThread { chosen = Templates.all.first { it.id == "school" } }
        rule.onNodeWithText("परिवार में शादी").performClick()
        picture("templates-letter")
        rule.onNodeWithText("एडिटर में खोलें").performClick()
        assertTrue(used!!.getValue("reason").contains("विवाह"))
        assertTrue(used!!.getValue("date").isNotBlank())
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi", fontScale = 1.3f)
    fun templatesOnSmallPhoneInTheDark() {
        show(hindi = false, dark = true) { TemplateGallery({}, {}) }
        picture("templates-small-dark")
    }

    @Test fun headerAndPageNumbers() {
        var saved: PageSettings? = null
        show(hindi = true, dark = false) { PageSetupDialog(PageSettings(), {}) { saved = it } }
        rule.onNodeWithText("हेडर और नंबर").performClick()
        rule.onNodeWithText("पेज नंबर").performClick()
        rule.onNodeWithText("हेडर, पेज के ऊपर").performTextInput("मेरा दस्तावेज़")
        rule.onNodeWithText("लागू करें").performClick()
        assertEquals(PageSettings(header = "मेरा दस्तावेज़", pageNumbers = true), PageSettings.fromJson(saved!!.toJson()))
    }

    private fun plan(kind: PlanKind, price: String, iso: String?, savings: Int? = null, intro: List<PricingPhaseSnapshot> = emptyList()) = ProPlanOption(
        id = kind.name, productId = "test", isSubscription = iso != null, basePlanId = null, offerToken = null, kind = kind,
        formattedPrice = price, priceMicros = 1, billingPeriodIso = iso, recurrenceMode = 1, savingsPercent = savings,
        hasFreeTrial = intro.any { it.priceMicros == 0L }, introductoryPhases = intro,
    )
    private val plans = listOf(
        plan(PlanKind.YEARLY, "₹499", "P1Y", 58), plan(PlanKind.MONTHLY, "₹99", "P1M"), plan(PlanKind.LIFETIME, "₹999", null),
    )

    private fun paywall(name: String, state: BillingUiState, hindi: Boolean = true, dark: Boolean = false, onBuy: (ProPlanOption) -> Unit = {}, check: () -> Unit = {}) {
        show(hindi, dark) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Surface { ProPaywallContent(ProFeature.EDIT_PDF, state, {}, onBuy, {}, {}, {}, true, 15, {}) }
            }
        }
        check()
        picture(name)
    }

    @Test fun paywallBuysTheChosenPlan() {
        var bought: PlanKind? = null
        paywall("paywall", BillingUiState(plans = plans), onBuy = { bought = it.kind }) {
            rule.onNodeWithText("₹499 / साल", substring = true).assertIsDisplayed()
            rule.onNodeWithText("मासिक").performClick()
            rule.onNodeWithText("₹99 / महीना", substring = true).assertIsDisplayed()
            rule.onNodeWithText("Pro लें").performClick()
            assertEquals(PlanKind.MONTHLY, bought)
        }
    }

    @Test fun paywallTellsWhatFollowsTheTrial() {
        val trial = PricingPhaseSnapshot("Free", 0, "P7D", 1, 2)
        paywall("paywall-trial-dark", BillingUiState(plans = listOf(plan(PlanKind.YEARLY, "₹499", "P1Y", null, listOf(trial)), plans[1])), hindi = false, dark = true) {
            rule.onNodeWithText("7 days free, then ₹499 / year", substring = true).assertIsDisplayed()
        }
    }

    /** The old preview fades out while the new one fades in, so it must stay usable until it is gone. */
    @Test fun scanFilterCropAndSignWork() {
        val photo = File.createTempFile("scan", ".jpg")
        var saved: String? = null
        Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888).run {
            eraseColor(android.graphics.Color.LTGRAY)
            photo.outputStream().use { compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        show(hindi = false, dark = false) {
            com.a4sizepaper.typing.texttopdf.scannerpdf.screens.SuiteScannerOcrScreen(
                outputDir = photo.parentFile!!, initialFiles = listOf(photo), onBack = {}, onOperationComplete = { _, path, _ -> saved = path },
            )
        }
        val screen = Canvas(Bitmap.createBitmap(780, 1688, Bitmap.Config.ARGB_8888))
        fun drawFrames() = repeat(40) {
            rule.mainClock.advanceTimeBy(32)
            Thread.sleep(25)
            rule.runOnUiThread { rule.activity.window.decorView.draw(screen) }
        }
        rule.waitUntil(20_000) { runCatching { rule.onNodeWithContentDescription("Preview").assertExists() }.isSuccess }
        rule.mainClock.autoAdvance = false
        for (filter in listOf("Lighten", "Grayscale", "Black & White", "Original", "Magic Color")) {
            rule.onNodeWithText(filter).performScrollTo().performClick()
            drawFrames()
        }
        val slider = androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress)
        fun slide(index: Int, value: Float) {
            rule.onAllNodes(slider)[index].fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.SetProgress].action!!
                .let { move -> rule.runOnUiThread { move(value) } }
            drawFrames()
        }
        rule.onNodeWithText("Adjust").performClick()
        drawFrames()
        slide(0, 40f)
        slide(1, 1.5f)
        rule.onNodeWithText("Brightness (40)").assertExists()
        rule.onNodeWithText("Crop").performClick()
        drawFrames()
        val crop = rule.onNodeWithContentDescription("Drag the corners to the edges of the paper")
        rule.onNodeWithText("Whole photo").assertIsNotEnabled()
        val area = crop.fetchSemanticsNode().size
        val margin = 52f
        val scale = minOf((area.width - 2 * margin) / 600f, (area.height - 2 * margin) / 800f)
        val corner = Offset((area.width - 600 * scale) / 2, (area.height - 800 * scale) / 2)
        crop.performTouchInput { down(corner); repeat(10) { moveBy(Offset(12f, 16f)) } }
        drawFrames()
        picture("scan-crop")
        crop.performTouchInput { up() }
        drawFrames()
        rule.onNodeWithText("Whole photo").assertIsEnabled()
        rule.onNodeWithText("Sign").performClick()
        drawFrames()
        rule.onNodeWithContentDescription("Preview").performTouchInput {
            down(center)
            repeat(8) { moveBy(Offset(12f, if (it % 2 == 0) 20f else -20f)) }
            up()
        }
        drawFrames()
        rule.onNodeWithContentDescription("Rotate").performClick()
        drawFrames()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithContentDescription("Preview").assertIsDisplayed()
        picture("scan-review")
        rule.onNodeWithText("Save PDF").performClick()
        rule.waitUntil(30_000) { saved != null }
        assertTrue(File(saved!!).length() > 0)
        photo.delete()
    }

    @Test fun idCardSidesAreChosenOnTheCameraItself() {
        var side by androidx.compose.runtime.mutableIntStateOf(1)
        show(hindi = true, dark = false) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                com.a4sizepaper.typing.texttopdf.scannerpdf.screens.ScanChoices(listOf("एक तरफ़", "दोनों तरफ़"), side) { side = it }
            }
        }
        rule.onNodeWithText("एक तरफ़").performClick()
        rule.runOnIdle { assertEquals(0, side) }
        picture("scan-choices")
    }

    private fun dialogPicture(name: String) {
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { Canvas(bitmap).run { drawColor(android.graphics.Color.GRAY); view.draw(this) } }
        File("build/screens/$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun dialogAsksLightly() {
        var answer = ""
        show(hindi = true, dark = false) {
            com.a4sizepaper.typing.texttopdf.ui.SoftDialog(
                onDismissRequest = { answer = "closed" },
                title = { androidx.compose.material3.Text("दस्तावेज़ हटाएँ?") },
                text = { androidx.compose.material3.Text("यह दस्तावेज़ फ़ोन से हट जाएगा।") },
                confirmButton = { com.a4sizepaper.typing.texttopdf.ui.DialogConfirm({ answer = "yes" }) { androidx.compose.material3.Text("हटाएँ") } },
                dismissButton = { com.a4sizepaper.typing.texttopdf.ui.DialogCancel({ answer = "no" }) { androidx.compose.material3.Text("रद्द करें") } },
            )
        }
        dialogPicture("dialog")
        rule.onNodeWithText("रद्द करें").performClick()
        rule.runOnIdle { assertEquals("no", answer) }
        rule.onNodeWithText("हटाएँ").performClick()
        rule.runOnIdle { assertEquals("yes", answer) }
    }

    @Test fun namingDialogKeepsItsFieldAndButtons() {
        var saved = false
        show(hindi = true, dark = true) {
            com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumModalDialog(
                title = "नाम बदलें", subtitle = "Rent agreement.pdf", icon = androidx.compose.material.icons.Icons.Default.Edit,
                onDismiss = {}, confirmText = "सेव करें", onConfirm = { saved = true },
            ) { androidx.compose.material3.OutlinedTextField("Rent agreement", {}, Modifier.fillMaxWidth()) }
        }
        dialogPicture("dialog-field-dark")
        rule.onNodeWithText("सेव करें").performClick()
        rule.runOnIdle { assertTrue(saved) }
    }

    @Test fun paywallWithoutPlans() = paywall("paywall-empty", BillingUiState())

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi", fontScale = 1.3f)
    fun paywallButtonStaysVisibleOnSmallPhone() = paywall("paywall-small", BillingUiState(plans = plans)) {
        rule.onNodeWithText("Pro लें").assertIsDisplayed()
    }
}

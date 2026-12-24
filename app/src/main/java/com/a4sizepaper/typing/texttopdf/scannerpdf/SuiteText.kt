package com.a4sizepaper.typing.texttopdf.scannerpdf

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Language of the scanner, library and PDF-tool screens. It is snapshot state, so composables update
 * when the user switches language, and it can also be read from callbacks that show a Toast.
 */
internal object SuiteLanguage {
    var hindi by mutableStateOf(false)
}

/** Like runCatching, but leaving the screen stays a cancellation and is not reported as an error. */
internal inline fun <T> runTask(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        Result.failure(error)
    }

/**
 * What went wrong, in words a person can act on. Messages written for this app are kept; anything from Android or
 * the PDF library is technical English and becomes a plain sentence.
 */
internal fun problem(error: Throwable): String {
    val own = error.message?.takeIf {
        (error is IllegalArgumentException || error is IllegalStateException) && it.isNotBlank() &&
            (!SuiteLanguage.hindi || it.any { letter -> letter in '\u0900'..'\u097F' })
    }
    return own ?: when {
        error is OutOfMemoryError -> tx("This file is too big for this phone.", "यह फ़ाइल इस फ़ोन के लिए बहुत बड़ी है।")
        error.message?.contains("ENOSPC") == true -> tx("The phone storage is full.", "फ़ोन में जगह नहीं बची है।")
        error is java.io.FileNotFoundException -> tx("The file was not found.", "फ़ाइल नहीं मिली।")
        else -> tx("It did not work. Please try again.", "यह नहीं हो सका। फिर कोशिश करें।")
    }
}

internal fun tx(en: String, hi: String): String = if (SuiteLanguage.hindi) hi else en

/** Enum labels are created once, so they are looked up on every read instead of being translated early. */
internal fun label(en: String): String = if (SuiteLanguage.hindi) hindiLabels[en] ?: en else en

private val hindiLabels = mapOf(
    "Home" to "होम",
    "Recent" to "हाल की",
    "Bookmarks" to "बुकमार्क",
    "Tools" to "टूल्स",
    "Newest first" to "नई पहले",
    "Name (A-Z)" to "नाम (A-Z)",
    "Largest first" to "बड़ी पहले",
    "All" to "सभी",
    "Small Size" to "छोटा साइज़",
    "High compression • ~35% quality" to "ज़्यादा कंप्रेशन • कम क्वालिटी",
    "Smallest" to "सबसे छोटा",
    "Medium Size" to "मध्यम साइज़",
    "Balanced clarity • ~55% quality" to "संतुलित क्वालिटी",
    "Recommended" to "सुझाया गया",
    "Large Size" to "बड़ा साइज़",
    "High clarity • ~78% quality" to "साफ़ क्वालिटी • कम कंप्रेशन",
    "Best Quality" to "सबसे साफ़",
    "Original" to "मूल",
    "Letter" to "Letter",
    "Legal" to "Legal",
    "Portrait" to "खड़ा",
    "Landscape" to "आड़ा",
    "Light" to "हल्का",
    "Sepia" to "सेपिया",
    "Night" to "रात",
    "Dark Ink" to "गहरा",
    "Document" to "दस्तावेज़",
    "Book" to "किताब",
    "ID Card" to "ID कार्ड",
    "Signature" to "हस्ताक्षर",
    "QR Code" to "QR कोड",
    "Auto trim edges + color filter" to "किनारा काटें + रंग साफ़ करें",
    "Apply document color filter only" to "सिर्फ़ रंग साफ़ करें",
    "Do not apply any auto processing" to "कोई बदलाव न करें",
    "Off" to "बंद",
    "On" to "चालू",
    "Auto" to "ऑटो",
    "Low" to "कम",
    "Medium" to "मध्यम",
    "High" to "ज़्यादा",
    "English (Latin)" to "अंग्रेज़ी",
    "Hindi / Devanagari" to "हिंदी / देवनागरी",
    "Magic Color" to "मैजिक कलर",
    "Lighten" to "हल्का करें",
    "Grayscale" to "ग्रेस्केल",
    "Black & White" to "ब्लैक एंड व्हाइट",
)

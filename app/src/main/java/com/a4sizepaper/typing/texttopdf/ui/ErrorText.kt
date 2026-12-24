package com.a4sizepaper.typing.texttopdf.ui

/**
 * Importers report problems in English. In Hindi the common ones are translated here; anything else gets
 * a Hindi sentence with the original detail below it, so no message is only in English.
 */
internal fun shownError(message: String, hindi: Boolean): String {
    if (!hindi || message.startsWith("Email:") || message.any { it in '\u0900'..'\u097F' }) return message
    hindiErrors[message.trim()]?.let { return it }
    val text = message.lowercase()
    val reason = when {
        "password" in text || "encrypted" in text || "unprotected" in text ->
            "इस फ़ाइल पर पासवर्ड या सुरक्षा लगी है। बिना पासवर्ड वाली कॉपी चुनें।"
        "enospc" in text || "no space" in text || "free storage" in text ->
            "फ़ोन में जगह कम है। कुछ जगह खाली करके फिर कोशिश करें।"
        "smaller than" in text || "supports up to" in text || "too large" in text || "too many" in text ||
            "too much text" in text || "exceeds" in text ->
            "यह फ़ाइल या इसका टेक्स्ट ऐप की सीमा से बड़ा है।"
        "damaged" in text || "invalid" in text || "malformed" in text || "unsupported" in text ||
            "not a supported" in text || "not an excel" in text || "not a word" in text ->
            "यह फ़ाइल खराब है या इस तरह की फ़ाइल समर्थित नहीं है।"
        "unavailable" in text || "no longer available" in text -> "यह फ़ाइल अब उपलब्ध नहीं है।"
        else -> "यह काम पूरा नहीं हो सका।"
    }
    return "$reason\n\n($message)"
}

private val hindiErrors = mapOf(
    "Cannot open PDF." to "PDF नहीं खुल सकी।",
    "Cannot open this file." to "यह फ़ाइल नहीं खुल सकी।",
    "Choose an unprotected supported file." to "बिना पासवर्ड वाली, समर्थित फ़ाइल चुनें।",
    "Could not add these pages." to "ये पेज नहीं जुड़ सके।",
    "Could not compress this PDF." to "यह PDF कंप्रेस नहीं हो सकी।",
    "Could not create PDF copy." to "PDF की कॉपी नहीं बन सकी।",
    "Could not export the spreadsheet." to "स्प्रेडशीट से PDF नहीं बन सकी।",
    "Could not extract PDF text." to "PDF का टेक्स्ट नहीं निकल सका।",
    "Could not import image" to "फ़ोटो नहीं जुड़ सकी।",
    "Could not import the image." to "फ़ोटो नहीं जुड़ सकी।",
    "Could not load imported PDFs." to "आपकी PDF सूची नहीं खुल सकी।",
    "Could not merge these PDFs." to "ये PDF नहीं जुड़ सकीं।",
    "Could not open the spreadsheet." to "स्प्रेडशीट नहीं खुल सकी।",
    "Could not read shared images." to "शेयर की गई फ़ोटो नहीं पढ़ी जा सकीं।",
    "Could not save the document" to "दस्तावेज़ सेव नहीं हो सका।",
    "Could not update the PDF." to "PDF में बदलाव नहीं हो सका।",
    "PDF export failed" to "PDF नहीं बन सकी। फिर कोशिश करें।",
    "The document is too large" to "दस्तावेज़ बहुत बड़ा है।",
    "Share 1 to 50 photos from your gallery." to "गैलरी से 1 से 50 फ़ोटो शेयर करें।",
    "A photo PDF can contain up to 50 pages." to "फ़ोटो वाली PDF में 50 पेज तक हो सकते हैं।",
    "Choose 2–12 PDF files." to "2 से 12 PDF फ़ाइलें चुनें।",
    "Wait for the current import or export to finish." to "अभी चल रहा काम पूरा होने दें।",
    "Wait for the current import or export before saving a scan." to "अभी चल रहा काम पूरा होने दें, फिर स्कैन सेव करें।",
    "This PDF is already compact. No smaller copy was created." to "यह PDF पहले से छोटी है। इससे छोटी कॉपी नहीं बनी।",
    "Choose a Word (.doc/.docx), Excel (.xlsx/.xls/.csv) or PDF file." to
        "Word (.doc/.docx), Excel (.xlsx/.xls/.csv) या PDF फ़ाइल चुनें।",
    "Page editing supports PDFs up to 30 MB. You can still read, save, share and print this PDF." to
        "पेज एडिट 30 MB तक की PDF में होता है। इसे पढ़, सेव, शेयर और प्रिंट कर सकते हैं।",
    "Text editing supports up to 100 PDF pages." to "टेक्स्ट एडिट 100 पेज तक की PDF में होता है।",
    "No selectable text was found. This may be a scanned PDF; OCR is not available. You can still view, save, share and print the original PDF." to
        "इस PDF में चुनने योग्य टेक्स्ट नहीं मिला। शायद यह स्कैन है। इसे पढ़, सेव, शेयर और प्रिंट कर सकते हैं।",
)

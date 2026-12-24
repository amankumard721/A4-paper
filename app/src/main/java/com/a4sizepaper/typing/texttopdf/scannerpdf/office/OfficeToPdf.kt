package com.a4sizepaper.typing.texttopdf.scannerpdf.office

import android.content.Context
import androidx.core.content.FileProvider
import com.a4sizepaper.typing.texttopdf.data.ExcelImporter
import com.a4sizepaper.typing.texttopdf.data.WordImporter
import com.a4sizepaper.typing.texttopdf.pdf.PdfEngine
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocType
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import java.io.File
import kotlinx.coroutines.CancellationException

/**
 * Word and Excel go through the same importers as the A4 editor, so headings, bold text, tables and
 * pictures reach the PDF. Plain text extraction stays as the fallback for files they reject.
 */
internal suspend fun officeFileToPdf(context: Context, file: File, type: DocType): File {
    if (type == DocType.DOCX || type == DocType.XLSX) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val document =
                if (type == DocType.DOCX) WordImporter(context).import(uri).document
                else ExcelImporter(context).import(uri).document
            return PdfEngine.render(context, document).file
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (type == DocType.XLSX) throw error
        }
    }
    val text = when (val parsed = OfficeDocParser.parse(file, type)) {
        is OfficeContent.WordDocument -> parsed.paragraphs.joinToString("\n\n")
        is OfficeContent.PowerPointDeck -> parsed.slides.joinToString("\n\n") { (number, lines) ->
            tx("Slide $number", "स्लाइड $number") + "\n" + lines.joinToString("\n")
        }
        is OfficeContent.PlainText -> parsed.text
        is OfficeContent.ExcelWorkbook -> ""
    }
    return PdfToolkitEngine.textToPdf(context, text, file.nameWithoutExtension)
}

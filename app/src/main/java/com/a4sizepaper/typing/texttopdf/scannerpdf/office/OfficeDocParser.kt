package com.a4sizepaper.typing.texttopdf.scannerpdf.office

import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import android.util.Xml
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream

sealed class OfficeContent {
    data class WordDocument(val paragraphs: List<String>) : OfficeContent()
    data class ExcelWorkbook(val sheets: List<Pair<String, List<List<String>>>>) : OfficeContent()
    data class PowerPointDeck(val slides: List<Pair<Int, List<String>>>) : OfficeContent()
    data class PlainText(val text: String) : OfficeContent()
}

object OfficeDocParser {

    suspend fun parse(file: File, type: DocType): OfficeContent = withContext(Dispatchers.IO) {
        when (type) {
            DocType.TXT -> OfficeContent.PlainText(file.readText(Charsets.UTF_8))
            DocType.DOCX -> parseDocx(file)
            DocType.XLSX -> if (file.extension.equals("csv", true)) parseCsv(file) else parseXlsx(file)
            DocType.PPTX -> parsePptx(file)
            DocType.PDF -> OfficeContent.PlainText("Use PDF Viewer for PDF files.")
        }
    }

    private fun parseCsv(file: File): OfficeContent.ExcelWorkbook {
        return OfficeContent.ExcelWorkbook(
            listOf(file.nameWithoutExtension to csvRows(file.readText(Charsets.UTF_8)))
        )
    }

    /** Commas, quotes and line breaks inside quoted cells belong to the cell. */
    internal fun csvRows(source: String): List<List<String>> {
        val text = source.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var index = 0
        fun endRow() {
            row.add(cell.toString().trim())
            cell.clear()
            if (row.any { it.isNotEmpty() }) rows.add(row)
            row = mutableListOf()
        }
        while (index < text.length) {
            val char = text[index]
            when {
                quoted && char == '"' && text.getOrNull(index + 1) == '"' -> { cell.append('"'); index++ }
                char == '"' && (quoted || cell.isBlank()) -> quoted = !quoted
                !quoted && char == ',' -> { row.add(cell.toString().trim()); cell.clear() }
                !quoted && char == '\n' -> endRow()
                !quoted && char == '\r' -> Unit
                else -> cell.append(char)
            }
            index++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }

    /** "C7" -> 2. Spreadsheets omit empty cells, so position comes from the reference. */
    internal fun columnIndex(reference: String?): Int? {
        val letters = reference?.takeWhile { it in 'A'..'Z' }.orEmpty()
        if (letters.isEmpty() || letters.length > 3) return null
        return letters.fold(0) { total, letter -> total * 26 + (letter - 'A' + 1) } - 1
    }

    private fun readZipEntries(file: File, prefix: String? = null): Map<String, ByteArray> {
        val map = LinkedHashMap<String, ByteArray>()
        ZipInputStream(file.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && (prefix == null || entry.name.startsWith(prefix))) {
                    map[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }

    private fun parseDocx(file: File): OfficeContent.WordDocument {
        val entries = readZipEntries(file, "word/document.xml")
        val xmlBytes = entries["word/document.xml"] ?: return OfficeContent.WordDocument(emptyList())
        val paragraphs = mutableListOf<String>()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        }
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "p") current.clear()
                    else if (parser.name == "t") current.append(parser.nextText())
                    else if (parser.name == "br") current.append("\n")
                    else if (parser.name == "tab") current.append("\t")
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "p") {
                        val line = current.toString().trim()
                        if (line.isNotEmpty()) paragraphs.add(line)
                    }
                }
            }
            event = parser.next()
        }
        return OfficeContent.WordDocument(paragraphs)
    }

    private fun parsePptx(file: File): OfficeContent.PowerPointDeck {
        val entries = readZipEntries(file, "ppt/slides/slide")
        val slideEntries = entries.entries
            .filter { it.key.endsWith(".xml") }
            .sortedBy { it.key.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: 0 }

        val slides = slideEntries.mapIndexed { idx, (_, bytes) ->
            val texts = mutableListOf<String>()
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(bytes), "UTF-8")
            }
            // One bullet per paragraph; a paragraph is often split into several formatted runs.
            val paragraph = StringBuilder()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "t") paragraph.append(parser.nextText())
                else if (event == XmlPullParser.START_TAG && parser.name == "br") paragraph.append(' ')
                else if (event == XmlPullParser.END_TAG && parser.name == "p") {
                    paragraph.toString().trim().takeIf { it.isNotEmpty() }?.let(texts::add)
                    paragraph.clear()
                }
                event = parser.next()
            }
            (idx + 1) to texts
        }
        return OfficeContent.PowerPointDeck(slides)
    }

    private fun parseXlsx(file: File): OfficeContent.ExcelWorkbook {
        val entries = readZipEntries(file, "xl/")
        val sharedStrings = mutableListOf<String>()
        entries["xl/sharedStrings.xml"]?.let { ssBytes ->
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(ssBytes), "UTF-8")
            }
            val sb = StringBuilder()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name == "si") sb.clear()
                        else if (parser.name == "t") sb.append(parser.nextText())
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "si") sharedStrings.add(sb.toString())
                    }
                }
                event = parser.next()
            }
        }

        val sheetEntries = entries.entries
            .filter { it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml") }
            .sortedBy { it.key.removePrefix("xl/worksheets/sheet").removeSuffix(".xml").toIntOrNull() ?: Int.MAX_VALUE }

        val sheets = sheetEntries.mapIndexed { idx, (_, bytes) ->
            val rows = mutableListOf<List<String>>()
            var currentRow = mutableListOf<String>()
            var cellType = ""
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(ByteArrayInputStream(bytes), "UTF-8")
            }
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "row" -> currentRow = mutableListOf()
                            "c" -> {
                                cellType = parser.getAttributeValue(null, "t") ?: ""
                                val column = columnIndex(parser.getAttributeValue(null, "r")) ?: currentRow.size
                                while (currentRow.size < column && currentRow.size < 256) currentRow.add("")
                                currentRow.add("")
                            }
                            "v", "t" -> {
                                val raw = parser.nextText()
                                val value = when (cellType) {
                                    "s" -> sharedStrings.getOrNull(raw.toIntOrNull() ?: -1) ?: raw
                                    "b" -> if (raw == "1") "TRUE" else "FALSE"
                                    else -> raw
                                }
                                if (currentRow.isEmpty()) currentRow.add(value)
                                else currentRow[currentRow.lastIndex] += value
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "row" && currentRow.any { it.isNotEmpty() }) {
                            rows.add(currentRow)
                        }
                    }
                }
                event = parser.next()
            }
            tx("Sheet ${idx + 1}", "शीट ${idx + 1}") to rows
        }
        return OfficeContent.ExcelWorkbook(sheets)
    }
}

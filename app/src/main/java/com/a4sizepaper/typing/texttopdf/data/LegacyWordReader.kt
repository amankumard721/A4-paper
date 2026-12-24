package com.a4sizepaper.typing.texttopdf.data

import com.a4sizepaper.typing.texttopdf.domain.PageSettings
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import jxl.WorkbookSettings
import jxl.read.biff.CompoundFile
import org.json.JSONArray
import org.json.JSONObject

/** Extract the main text story from a Word 97–2003 binary document's piece table. */
internal object LegacyWordReader {
    fun read(file: File): DocxReader.Result {
        require(file.length() in 512..20L * 1024 * 1024)
        val compound = CompoundFile(file.readBytes(), WorkbookSettings())
        val word = compound.getStream("WordDocument")
        val fib = ByteBuffer.wrap(word).order(ByteOrder.LITTLE_ENDIAN)
        require(word.size >= 426 && fib.getShort(0).toInt() and 0xffff == 0xa5ec) { "Unsupported Word document." }
        val flags = fib.getShort(10).toInt()
        require(flags and 0x8100 == 0) { "Open an unprotected copy of this Word document." }
        val length = fib.getInt(76)
        require(length in 0..1_000_000) { "Word text is too large or unsupported." }
        val table = ByteBuffer.wrap(compound.getStream(if (flags and 512 == 0) "0Table" else "1Table"))
            .order(ByteOrder.LITTLE_ENDIAN)
        val start = fib.getInt(418)
        val size = fib.getInt(422)
        require(size > 0 && start in 0..table.limit() - size) { "Invalid Word piece table." }
        table.limit(start + size)
        table.position(start)
        while (table.get().toInt() == 1) {
            val skip = table.short.toInt() and 0xffff
            table.position(table.position() + skip)
        }
        require(table.get(table.position() - 1).toInt() == 2)
        val bytes = table.int
        require(bytes in 4..table.remaining() && (bytes - 4) % 12 == 0)
        val pieces = (bytes - 4) / 12
        val cps = table.position()
        val descriptors = cps + 4 * (pieces + 1)
        val text = StringBuilder(length)
        for (i in 0 until pieces) {
            if (text.length >= length) break
            val cp = table.getInt(cps + i * 4)
            require(cp == text.length)
            val count = minOf(table.getInt(cps + (i + 1) * 4), length) - cp
            require(count >= 0)
            val fc = table.getInt(descriptors + i * 8 + 2)
            val compressed = fc and 0x40000000 != 0
            val offset = (fc and 0x3fffffff) / if (compressed) 2 else 1
            val byteCount = count * if (compressed) 1 else 2
            require(offset in 0..word.size - byteCount)
            text.append(String(word, offset, byteCount, if (compressed) charset("windows-1252") else Charsets.UTF_16LE))
        }
        require(text.length == length)
        val paragraphs = JSONArray()
        val lines = text.toString().trimEnd('\r').splitToSequence('\r', '\u000b', '\u000c').iterator()
        while (lines.hasNext() && paragraphs.length() < 20_000) {
            val line = lines.next()
            val value = line.replace('\u0007', '\t').filter { it == '\t' || it >= ' ' }
            val paragraph = JSONObject().put("type", "paragraph")
            if (value.isNotEmpty()) paragraph.put("content", JSONArray().put(JSONObject().put("type", "text").put("text", value)))
            paragraphs.put(paragraph)
        }
        val warnings = buildList {
            add("Imported the main text of this legacy Word document. Formatting and images are omitted.")
            if (lines.hasNext()) add("Imported the first 20,000 paragraphs.")
        }
        return DocxReader.Result(JSONObject().put("type", "doc").put("content", paragraphs), PageSettings(),
            emptyMap(), warnings)
    }
}

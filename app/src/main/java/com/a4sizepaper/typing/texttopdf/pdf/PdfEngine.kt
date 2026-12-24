package com.a4sizepaper.typing.texttopdf.pdf

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.*
import android.print.*
import android.util.Base64
import com.a4sizepaper.typing.texttopdf.domain.Document
import com.a4sizepaper.typing.texttopdf.editor.EditorHost
import java.io.File
import java.io.FileOutputStream
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import org.json.JSONObject

data class ExportedPdf(val file: File, val pages: Int, val landscape: Boolean, val title: String)

/** Direct offline vector PDF export. No Android print callback constructors are invoked. */
object PdfEngine {
    fun attributes(landscape: Boolean): PrintAttributes =
        PrintAttributes.Builder()
            .setMediaSize(
                if (landscape) PrintAttributes.MediaSize.ISO_A4.asLandscape()
                else PrintAttributes.MediaSize.ISO_A4
            )
            .setResolution(PrintAttributes.Resolution("pdf", "PDF", 300, 300))
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()

    suspend fun render(context: Context, document: Document): ExportedPdf =
        withContext(Dispatchers.Main) {
            val directory =
                withContext(Dispatchers.IO) { File(context.filesDir, "exports").apply { mkdirs() } }
            val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
            val readableBase = readableExportBaseName(document)
            val temporary = File(directory, ".tmp_${java.util.UUID.randomUUID()}.partial")
            var destination = File(directory, "${readableBase}_$stamp.pdf")
            if (destination.exists()) {
                destination = File(directory, "${readableBase}_${stamp}_${System.currentTimeMillis() % 1000}.pdf")
            }
            val messages = Channel<JSONObject>(4)
            val host =
                EditorHost(context) { message ->
                    if (
                        message.optString("type") in
                            setOf("pdfBegin", "pdfChunk", "pdfEnd", "error")
                    )
                        if (messages.trySend(message).isFailure)
                            messages.close(IllegalStateException("PDF stream overflow"))
                }
            host.layout(
                0,
                0,
                if (document.page.landscape) 1123 else 794,
                if (document.page.landscape) 794 else 1123,
            )
            try {
                host.load(document, renderOnly = true)
                val expected =
                    withTimeout(300_000) {
                        withContext(Dispatchers.IO) {
                            FileOutputStream(temporary).use { output ->
                                var expectedLength = -1
                                var pages = 0
                                var received = 0
                                var nextChunk = 0
                                while (true) {
                                    val message = messages.receive()
                                    when (message.getString("type")) {
                                        "pdfBegin" -> {
                                            check(expectedLength < 0)
                                            expectedLength = message.getInt("length")
                                            pages = message.getInt("pages")
                                            require(
                                                expectedLength in 1..100_000_000 && pages in 1..1000
                                            ) {
                                                "PDF exceeds safe export limits"
                                            }
                                        }
                                        "pdfChunk" -> {
                                            check(expectedLength > 0)
                                            val index = message.getInt("index")
                                            check(index == nextChunk)
                                            val encoded = message.getString("data")
                                            require(encoded.length <= 131072)
                                            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
                                            received += bytes.size
                                            check(received <= expectedLength)
                                            output.write(bytes)
                                            nextChunk++
                                            withContext(Dispatchers.Main) {
                                                host.evaluateJavascript(
                                                    "window.Lekhak.ack($index)",
                                                    null,
                                                )
                                            }
                                        }
                                        "pdfEnd" -> {
                                            check(
                                                received == expectedLength &&
                                                    message.getInt("chunks") == nextChunk
                                            )
                                            output.flush()
                                            output.fd.sync()
                                            break
                                        }
                                        "error" ->
                                            throw IllegalStateException(
                                                message.optString("message", "PDF export failed")
                                            )
                                    }
                                }
                                pages
                            }
                        }
                    }
                withContext(Dispatchers.IO) {
                    ParcelFileDescriptor.open(temporary, ParcelFileDescriptor.MODE_READ_ONLY).use {
                        descriptor ->
                        PdfRenderer(descriptor).use { renderer ->
                            require(renderer.pageCount == expected) {
                                "PDF page count differs from preview"
                            }
                            repeat(renderer.pageCount) { index ->
                                renderer.openPage(index).use { page ->
                                    val width = if (document.page.landscape) 842 else 595
                                    val height = if (document.page.landscape) 595 else 842
                                    require(
                                        kotlin.math.abs(page.width - width) <= 2 &&
                                            kotlin.math.abs(page.height - height) <= 2
                                    ) {
                                        "PDF is not A4"
                                    }
                                }
                            }
                        }
                    }
                    check(temporary.renameTo(destination)) { "Could not finalize PDF" }
                }
                ExportedPdf(destination, expected, document.page.landscape, document.title)
            } finally {
                messages.close()
                host.dispose()
                withContext(NonCancellable + Dispatchers.IO) { temporary.delete() }
            }
        }

    private fun readableExportBaseName(document: Document): String {
        val rawCandidate = if (!document.hasDefaultTitle() && document.title.isNotBlank()) {
            document.title
        } else {
            extractFirstReadableWords(document.content)
        }
        val cleaned = rawCandidate
            .replace(Regex("[\\p{Cntrl}\\\\/:*?\"<>|]+"), " ")
            .trim()
            .replace(Regex("\\s+"), "_")
            .trim('_')
            .take(40)
        return cleaned.ifBlank { "A4_Document" }
    }

    private fun extractFirstReadableWords(contentJson: String): String {
        return runCatching {
            val sb = StringBuilder()
            fun walk(node: org.json.JSONObject, depth: Int) {
                if (depth > 40 || sb.length >= 48) return
                if (node.optString("type") == "text") {
                    val t = node.optString("text")
                    if (t.isNotBlank()) {
                        if (sb.isNotEmpty()) sb.append(' ')
                        sb.append(t.trim())
                    }
                }
                val children = node.optJSONArray("content") ?: return
                for (i in 0 until children.length()) {
                    children.optJSONObject(i)?.let { walk(it, depth + 1) }
                    if (sb.length >= 48) break
                }
            }
            walk(org.json.JSONObject(contentJson), 0)
            sb.toString().trim()
        }.getOrDefault("")
    }
}


internal fun printExistingPdf(context: Context, file: File, pageCount: Int? = null) {
    val manager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    manager.print(file.name, ExistingPdfPrintAdapter(file, file.name, pageCount), null)
}

internal fun normalizePrintRanges(ranges: List<IntRange>, count: Int): List<IntRange> {
    if (count <= 0) return emptyList()
    val result = mutableListOf<IntRange>()
    for (range in ranges.sortedBy { it.first }) {
        val first = range.first.coerceAtLeast(0)
        val last = range.last.coerceAtMost(count - 1)
        if (first > last) continue
        val previous = result.lastOrNull()
        if (previous != null && first <= previous.last + 1) {
            result[result.lastIndex] = previous.first..maxOf(previous.last, last)
        } else {
            result.add(first..last)
        }
    }
    return result
}

class ExistingPdfPrintAdapter internal constructor(
    private val file: File,
    private val title: String,
    private var pageCount: Int?,
) : PrintDocumentAdapter() {
    constructor(pdf: ExportedPdf) : this(pdf.file, pdf.title, pdf.pages)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onLayout(
        old: PrintAttributes?,
        new: PrintAttributes,
        signal: CancellationSignal,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        scope.launch {
            try {
                signal.throwIfCanceled()
                val count = pageCount?.takeIf { it > 0 } ?: withContext(Dispatchers.IO) {
                    val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = try {
                        PdfRenderer(descriptor)
                    } catch (error: Throwable) {
                        descriptor.close()
                        throw error
                    }
                    renderer.use { it.pageCount }
                }.also { pageCount = it }
                signal.throwIfCanceled()
                callback.onLayoutFinished(
                    PrintDocumentInfo.Builder(title)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(count)
                        .build(),
                    old != new,
                )
            } catch (_: OperationCanceledException) {
                callback.onLayoutCancelled()
            } catch (_: CancellationException) {
                callback.onLayoutCancelled()
            } catch (_: Exception) {
                callback.onLayoutFailed("Could not read the PDF for printing")
            }
        }
    }

    override fun onWrite(
        ranges: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        signal: CancellationSignal,
        callback: WriteResultCallback,
    ) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val count = checkNotNull(pageCount)
                val selected = normalizePrintRanges(ranges.map { it.start..it.end }, count)
                require(selected.isNotEmpty())
                ParcelFileDescriptor.AutoCloseOutputStream(destination).use { output ->
                    withContext(Dispatchers.IO) {
                        signal.throwIfCanceled()
                        if (selected.singleOrNull() == (0 until count)) {
                            file.inputStream().use { input ->
                                val buffer = ByteArray(65536)
                                while (true) {
                                    ensureActive()
                                    signal.throwIfCanceled()
                                    val size = input.read(buffer)
                                    if (size < 0) break
                                    output.write(buffer, 0, size)
                                }
                            }
                        } else {
                            PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { document ->
                                var lastKept = selected.lastIndex
                                for (index in document.numberOfPages - 1 downTo 0) {
                                    ensureActive()
                                    signal.throwIfCanceled()
                                    while (lastKept >= 0 && index < selected[lastKept].first) lastKept--
                                    if (lastKept < 0 || index > selected[lastKept].last) document.removePage(index)
                                }
                                document.save(output)
                            }
                        }
                        signal.throwIfCanceled()
                    }
                }
                callback.onWriteFinished(selected.map { PageRange(it.first, it.last) }.toTypedArray())
            } catch (_: OperationCanceledException) {
                callback.onWriteCancelled()
            } catch (_: CancellationException) {
                callback.onWriteCancelled()
            } catch (_: Exception) {
                runCatching { destination.close() }
                callback.onWriteFailed("Could not read the PDF for printing")
            }
        }
    }

    override fun onFinish() {
        scope.cancel()
    }
}

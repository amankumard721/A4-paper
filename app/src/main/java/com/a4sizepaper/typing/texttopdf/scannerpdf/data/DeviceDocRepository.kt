package com.a4sizepaper.typing.texttopdf.scannerpdf.data

import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocType
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocumentItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

private val Context.suiteDocStore by preferencesDataStore(name = "lekhak_doc_suite_prefs")

class DeviceDocRepository(private val context: Context) {

    companion object {
        private val KEY_BOOKMARKS = stringSetPreferencesKey("bookmarks")
        private val KEY_RECENT = stringPreferencesKey("recent_ordered")
        private val importCommit = Mutex()
    }

    val bookmarksFlow: Flow<Set<String>> = context.suiteDocStore.data.map { it[KEY_BOOKMARKS] ?: emptySet() }

    val recentPathsFlow: Flow<List<String>> = context.suiteDocStore.data.map { prefs ->
        prefs[KEY_RECENT]?.split("|")?.filter { it.isNotBlank() } ?: emptyList()
    }

    suspend fun toggleBookmark(path: String) {
        context.suiteDocStore.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(path)) current.remove(path)
            prefs[KEY_BOOKMARKS] = current
        }
    }

    suspend fun recordRecent(path: String) {
        context.suiteDocStore.edit { prefs ->
            val current = prefs[KEY_RECENT]?.split("|")?.filter { it.isNotBlank() }?.toMutableList() ?: mutableListOf()
            current.remove(path)
            current.add(0, path)
            prefs[KEY_RECENT] = current.take(40).joinToString("|")
        }
    }

    /** Keeps bookmarks and recents pointing at a renamed file, or drops them when [new] is null. */
    suspend fun pathMoved(old: String, new: String?) {
        context.suiteDocStore.edit { prefs ->
            prefs[KEY_BOOKMARKS]?.takeIf { old in it }?.let { prefs[KEY_BOOKMARKS] = it - old + listOfNotNull(new) }
            prefs[KEY_RECENT]?.split("|")?.takeIf { old in it }?.let { paths ->
                prefs[KEY_RECENT] =
                    paths.mapNotNull { if (it == old) new else it }.filter { it.isNotBlank() }.distinct().joinToString("|")
            }
        }
    }

    fun isLegacyOffice(uri: Uri): Boolean {
        val name = runCatching { queryFileName(uri) }.getOrNull().orEmpty().lowercase()
        if (name.endsWith(".doc") || name.endsWith(".xls")) return true
        if (name.substringAfterLast('.', "").length in 3..4) return false
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        return mime == "application/msword" || mime == "application/vnd.ms-excel"
    }

    fun getAppOutputDir(): File {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir, "A4PaperTyping")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun scanDocuments(): List<DocumentItem> = withContext(Dispatchers.IO) {
        val bookmarks = bookmarksFlow.first()
        val found = LinkedHashMap<String, DocumentItem>()

        val exportsDir = File(context.filesDir, "exports")
        migrateLegacyUuidExports(exportsDir)

        val roots = buildList {
            add(getAppOutputDir())
            add(exportsDir)
            add(File(context.filesDir, "A4PaperTyping"))
        }

        val visited = HashSet<String>()
        for (root in roots) {
            if (root.exists() && root.canRead()) {
                collectFiles(root, depth = 0, maxDepth = 4, visited = visited, bookmarks = bookmarks, out = found)
            }
        }
        val importedDir = File(context.filesDir, "imported-pdfs")
        collectImportedPdfEntries(importedDir, bookmarks, found)
        if (importedDir.exists() && importedDir.canRead()) {
            for (file in importedDir.listFiles().orEmpty()) {
                if (!file.isFile || file.extension.equals("json", ignoreCase = true) || found.containsKey(file.absolutePath)) continue
                val type = DocType.fromFileName(file.name) ?: continue
                found[file.absolutePath] = DocumentItem(
                    path = file.absolutePath,
                    name = file.name,
                    sizeBytes = file.length(),
                    lastModified = file.lastModified(),
                    type = type,
                    isBookmarked = bookmarks.contains(file.absolutePath)
                )
            }
        }
        found.values.sortedByDescending { it.lastModified }
    }

    private fun migrateLegacyUuidExports(exportsDir: File) {
        if (!exportsDir.exists() || !exportsDir.isDirectory) return
        val uuidExportRegex = Regex("^([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})-[0-9a-fA-F-]+\\.pdf$")
        val docsDir = File(context.filesDir, "documents")
        val stampFmt = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
        for (f in exportsDir.listFiles().orEmpty()) {
            if (!f.isFile) continue
            val m = uuidExportRegex.matchEntire(f.name) ?: continue
            val docId = m.groupValues[1]
            val title = runCatching {
                val jf = File(docsDir, "$docId.json")
                if (jf.exists()) {
                    val obj = org.json.JSONObject(jf.readText())
                    val t = obj.optString("title", "")
                    if (t.isNotBlank() && t != "Untitled document" && t != "नया दस्तावेज़") {
                        t
                    } else {
                        val sb = StringBuilder()
                        fun walk(node: org.json.JSONObject, depth: Int) {
                            if (depth > 40 || sb.length >= 48) return
                            if (node.optString("type") == "text") {
                                val tx = node.optString("text")
                                if (tx.isNotBlank()) {
                                    if (sb.isNotEmpty()) sb.append(' ')
                                    sb.append(tx.trim())
                                }
                            }
                            val ch = node.optJSONArray("content") ?: return
                            for (i in 0 until ch.length()) {
                                ch.optJSONObject(i)?.let { walk(it, depth + 1) }
                                if (sb.length >= 48) break
                            }
                        }
                        obj.optJSONObject("content")?.let { walk(it, 0) }
                        sb.toString().trim()
                    }
                } else ""
            }.getOrDefault("")
            val safeBase = title
                .replace(Regex("[\\p{Cntrl}\\\\/:*?\"<>|]+"), " ")
                .trim()
                .replace(Regex("\\s+"), "_")
                .trim('_')
                .take(36)
                .ifBlank { "A4_Document" }
            val stamp = stampFmt.format(java.util.Date(f.lastModified()))
            var target = File(exportsDir, "${safeBase}_$stamp.pdf")
            var idx = 1
            while (target.exists() && target.absolutePath != f.absolutePath) {
                target = File(exportsDir, "${safeBase}_${stamp}_$idx.pdf")
                idx++
            }
            runCatching { f.renameTo(target) }
        }
    }

    private fun collectImportedPdfEntries(
        importedDir: File,
        bookmarks: Set<String>,
        out: MutableMap<String, DocumentItem>
    ) {
        if (!importedDir.exists() || !importedDir.canRead()) return
        for (meta in importedDir.listFiles().orEmpty()) {
            if (!meta.isFile || meta.extension != "json") continue
            val id = meta.nameWithoutExtension
            val pdfFile = File(importedDir, "$id.pdf")
            if (!pdfFile.exists() || !pdfFile.isFile) continue
            val rawTitle = runCatching {
                org.json.JSONObject(meta.readText()).optString("title", "").trim()
            }.getOrDefault("")
            val cleanName = rawTitle
                .takeIf { it.isNotBlank() && !isUuidLikeName(it) }
                ?.let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }
                ?: "Imported_${java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US).format(java.util.Date(pdfFile.lastModified()))}.pdf"
            out[pdfFile.absolutePath] = DocumentItem(
                path = pdfFile.absolutePath,
                name = cleanName,
                sizeBytes = pdfFile.length(),
                lastModified = pdfFile.lastModified(),
                type = DocType.PDF,
                isBookmarked = bookmarks.contains(pdfFile.absolutePath)
            )
        }
    }

    private fun isUuidLikeName(name: String): Boolean {
        val stem = name.substringBeforeLast('.')
        return Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F-]{10,}$").matches(stem)
    }

    private fun collectFiles(
        dir: File,
        depth: Int,
        maxDepth: Int,
        visited: MutableSet<String>,
        bookmarks: Set<String>,
        out: MutableMap<String, DocumentItem>
    ) {
        val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
        if (!visited.add(canonical) || depth > maxDepth) return
        val children = dir.listFiles() ?: return
        for (file in children) {
            if (file.name.startsWith(".")) continue
            if (file.isDirectory) {
                if (file.name.equals("Android", ignoreCase = true)) continue
                collectFiles(file, depth + 1, maxDepth, visited, bookmarks, out)
            } else if (file.isFile) {
                val type = DocType.fromFileName(file.name) ?: continue
                out[file.absolutePath] = DocumentItem(
                    path = file.absolutePath,
                    name = file.name,
                    sizeBytes = file.length(),
                    lastModified = file.lastModified(),
                    type = type,
                    isBookmarked = bookmarks.contains(file.absolutePath)
                )
            }
        }
    }

    suspend fun importUriToWorkspace(uri: Uri): DocumentItem? =
        importUriDetailed(uri).getOrNull()

    suspend fun importUriDetailed(uri: Uri): Result<DocumentItem> = withContext(Dispatchers.IO) {
        runCatching {
            require(uri.scheme == "content") { "Choose a file from a document provider." }
            val rawName = runCatching { queryFileName(uri) }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: "document_${System.currentTimeMillis()}"
            var safeName = rawName.substringAfterLast('/')
                .substringAfterLast('\\')
                .replace(Regex("[^\\p{L}\\p{M}\\p{N}._ -]"), "_")
                .trim()
                .trimStart('.')
            if (safeName.isBlank() || isUuidLikeName(safeName)) {
                val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
                safeName = "Document_$stamp"
            }
            if (DocType.fromFileName(safeName) == null) {
                val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
                val ext = when {
                    mime.contains("wordprocessingml") -> "docx"
                    mime.contains("spreadsheetml") -> "xlsx"
                    mime.contains("csv") -> "csv"
                    mime.contains("presentationml") -> "pptx"
                    mime.contains("text/plain") -> "txt"
                    mime == "application/pdf" -> "pdf"
                    else -> throw IllegalArgumentException(tx("This file type is not supported.", "इस तरह की फ़ाइल समर्थित नहीं है।"))
                }
                safeName = "${safeName.take(90)}.$ext"
            } else if (safeName.length > 110) {
                val ext = safeName.substringAfterLast('.', "pdf")
                val stem = safeName.substringBeforeLast('.', safeName).take(90)
                safeName = "$stem.$ext"
            }

            val outDir = runCatching { getAppOutputDir() }.getOrElse {
                File(context.filesDir, "A4PaperTyping").apply { mkdirs() }
            }
            val staged = File.createTempFile(".import_", ".tmp", outDir)
            val dest = try {
                val copied = requireNotNull(openUriInputStream(uri)) { tx("The file could not be opened.", "फ़ाइल नहीं खुल सकी।") }.use { input ->
                    staged.outputStream().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var total = 0L
                        while (true) {
                            ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            total += count
                        }
                        output.fd.sync()
                        total
                    }
                }
                check(copied > 0) { tx("The selected file is empty.", "चुनी हुई फ़ाइल खाली है।") }
                ensureActive()
                importCommit.withLock {
                    val stem = safeName.substringBeforeLast('.')
                    val ext = safeName.substringAfterLast('.')
                    var candidate = File(outDir, safeName)
                    var suffix = 2
                    while (candidate.exists()) {
                        candidate = File(outDir, "$stem ($suffix).$ext")
                        suffix++
                    }
                    Files.move(staged.toPath(), candidate.toPath())
                    candidate
                }
            } finally {
                staged.delete()
            }
            val type = DocType.fromFileName(dest.name) ?: DocType.PDF
            DocumentItem(
                path = dest.absolutePath,
                name = dest.name,
                sizeBytes = dest.length(),
                lastModified = dest.lastModified(),
                type = type,
                isBookmarked = false
            )
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    private fun openUriInputStream(uri: Uri) =
        runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            ?: runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.createInputStream() }.getOrNull()
            ?: runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.let {
                    ParcelFileDescriptor.AutoCloseInputStream(it)
                }
            }.getOrNull()

    private fun queryFileName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val candidateCols = listOf(OpenableColumns.DISPLAY_NAME, "_display_name", "title")
                    for (col in candidateCols) {
                        val idx = cursor.getColumnIndex(col)
                        if (idx >= 0) {
                            val valStr = runCatching { cursor.getString(idx) }.getOrNull()
                            if (!valStr.isNullOrBlank()) return valStr
                        }
                    }
                }
            }
        }
        return uri.lastPathSegment
    }
}

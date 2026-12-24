package com.a4sizepaper.typing.texttopdf.scannerpdf.model

import com.a4sizepaper.typing.texttopdf.scannerpdf.label

enum class DocType(val label: String, val extension: String) {
    PDF("PDF", "pdf"),
    DOCX("WORD", "docx"),
    XLSX("EXCEL", "xlsx"),
    PPTX("PPT", "pptx"),
    TXT("TXT", "txt");

    companion object {
        fun fromFileName(name: String): DocType? {
            val ext = name.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "pdf" -> PDF
                "docx" -> DOCX
                "xlsx", "csv" -> XLSX
                "pptx" -> PPTX
                "txt" -> TXT
                else -> null
            }
        }
    }
}

data class DocumentItem(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val type: DocType,
    val isBookmarked: Boolean = false
)

enum class SuiteNavTab(private val titleEn: String) {
    ALL("Home"),
    RECENT("Recent"),
    BOOKMARKS("Bookmarks"),
    TOOLS("Tools");

    val title: String get() = label(titleEn)
}

enum class SortOrder(private val labelEn: String) {
    DATE_DESC("Newest first"),
    NAME_ASC("Name (A-Z)"),
    SIZE_DESC("Largest first");

    val label: String get() = label(labelEn)
}

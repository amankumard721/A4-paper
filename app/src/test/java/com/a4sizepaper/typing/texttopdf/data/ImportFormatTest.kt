package com.a4sizepaper.typing.texttopdf.data

import org.junit.Assert.*
import org.junit.Test

class ImportFormatTest {
    @Test fun namedExcelWorksWithGenericProviderMime() {
        assertEquals(ImportFormat.EXCEL, ImportFormat.resolve("REPORT.XLSX", "application/octet-stream", ImportFormat.EXCEL))
        assertEquals(ImportFormat.EXCEL, ImportFormat.resolve("report.xls", null, ImportFormat.EXCEL))
        assertEquals(ImportFormat.EXCEL, ImportFormat.resolve("report.csv", "text/plain", ImportFormat.EXCEL))
    }
    @Test fun wrongPickerCannotAcceptAnotherSupportedFormat() {
        assertThrows(IllegalArgumentException::class.java) { ImportFormat.resolve("report.pdf", "application/pdf", ImportFormat.WORD) }
        assertThrows(IllegalArgumentException::class.java) { ImportFormat.resolve("report.docx", null, ImportFormat.EXCEL) }
    }
    @Test fun wrongExtensionCannotBypassValidationWithProviderMime() {
        assertThrows(IllegalStateException::class.java) { ImportFormat.resolve("photo.jpg", ImportFormat.EXCEL.mimeTypes.first(), ImportFormat.EXCEL) }
    }
    @Test fun legacyWordAndExcelResolveWithFileManagerTypes() {
        assertEquals(ImportFormat.WORD, ImportFormat.resolve("letter.DOC", "application/octet-stream"))
        assertEquals(ImportFormat.WORD, ImportFormat.resolve("", "application/msword"))
        assertEquals(ImportFormat.EXCEL, ImportFormat.resolve("", "application/x-msexcel"))
    }
    @Test fun namelessProviderUsesSpecificMime() {
        assertEquals(ImportFormat.WORD, ImportFormat.resolve("", ImportFormat.WORD.mimeTypes.first(), ImportFormat.WORD))
        assertEquals(ImportFormat.WORD, ImportFormat.resolve("Document", "application/octet-stream", fallbackMime = "application/x-msword"))
        assertThrows(IllegalStateException::class.java) { ImportFormat.resolve("photo.jpg", null, fallbackMime = "application/docx") }
    }
}

package com.a4sizepaper.typing.texttopdf.scannerpdf

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ProblemTextTest {
    @After fun reset() { SuiteLanguage.hindi = false }

    @Test fun technicalMessagesAreNeverShown() {
        for (hindi in listOf(true, false)) {
            SuiteLanguage.hindi = hindi
            assertFalse(problem(java.io.IOException("Missing root object specification in trailer.")).contains("trailer"))
        }
    }

    @Test fun ownMessagesAreKept() {
        SuiteLanguage.hindi = true
        assertEquals("PDF का पासवर्ड डालें।", problem(IllegalArgumentException("PDF का पासवर्ड डालें।")))
        assertEquals("फ़ोन में जगह नहीं बची है।", problem(java.io.IOException("write failed: ENOSPC")))
    }
}

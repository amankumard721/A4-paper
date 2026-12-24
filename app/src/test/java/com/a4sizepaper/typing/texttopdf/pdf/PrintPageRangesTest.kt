package com.a4sizepaper.typing.texttopdf.pdf

import org.junit.Assert.assertEquals
import org.junit.Test

class PrintPageRangesTest {
    @Test fun clipsAndMergesSelectedPages() {
        assertEquals(listOf(0..2, 5..6), normalizePrintRanges(listOf(6..15, 1..2, -4..0, 5..5), 7))
    }

    @Test fun recognizesAllPagesAndRejectsInvalidRanges() {
        assertEquals(listOf(0..3), normalizePrintRanges(listOf(0..Int.MAX_VALUE), 4))
        assertEquals(emptyList<IntRange>(), normalizePrintRanges(listOf(4..8), 4))
    }
}

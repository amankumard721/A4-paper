package com.a4sizepaper.typing.texttopdf.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageBitmapCacheTest {
    @Test fun renderWidthMovesInStepsWithinSafeLimits() {
        assertEquals(720, pageRenderWidth(1))
        assertEquals(1200, pageRenderWidth(1060))
        assertEquals(pageRenderWidth(1081), pageRenderWidth(1199))
        assertEquals(2400, pageRenderWidth(9_000))
        for (width in 1..2400) assertTrue(pageRenderWidth(width) >= width)
    }

    @Test fun cacheStaysBoundedOnSmallAndLargePhones() {
        val mb = 1024L * 1024
        assertEquals((24 * mb).toInt(), pageCacheBytes(96 * mb))
        assertEquals((96 * mb).toInt(), pageCacheBytes(4096 * mb))
    }
}

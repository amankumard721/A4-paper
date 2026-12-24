package com.a4sizepaper.typing.texttopdf.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** A sixth of the app's heap, so small phones stay safe and larger ones keep several pages ready. */
internal fun pageCacheBytes(maxHeap: Long = Runtime.getRuntime().maxMemory()): Int =
    (maxHeap / 6).coerceIn(24L * 1024 * 1024, 96L * 1024 * 1024).toInt()

/** Page widths move in steps, so a pinch reuses drawings instead of asking for a new one per pixel. */
internal fun pageRenderWidth(shownWidth: Int): Int =
    ((shownWidth.coerceAtLeast(1) + 239) / 240 * 240).coerceIn(720, 2400)

/** Drawn pages of one open PDF. Evicted bitmaps are left to the collector: Compose may still show them. */
internal class PageBitmapCache(private val renderer: PdfRenderer) {
    private val pages = object : LruCache<Long, Bitmap>(pageCacheBytes()) {
        override fun sizeOf(key: Long, value: Bitmap) = value.allocationByteCount
    }
    private val aspects = java.util.concurrent.ConcurrentHashMap<Int, Float>()

    fun aspect(page: Int): Float = aspects[page] ?: aspects.values.firstOrNull() ?: 0.707f

    fun peek(page: Int, width: Int): Bitmap? = pages.get(key(page, width))

    suspend fun page(page: Int, width: Int): Bitmap? = peek(page, width) ?: withContext(Dispatchers.IO) {
        val job = currentCoroutineContext()
        val drawn = synchronized(renderer) {
            // Pages flung past while waiting for the renderer are skipped.
            if (!job.isActive) return@synchronized null
            pages.get(key(page, width)) ?: runCatching {
                renderer.openPage(page).use { source ->
                    val w = source.width.coerceAtLeast(1)
                    val h = source.height.coerceAtLeast(1)
                    aspects[page] = w.toFloat() / h
                    val size = pdfRasterSize(w, h, width)
                    Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888).also { target ->
                        target.eraseColor(Color.WHITE)
                        source.render(
                            target, null, Matrix().apply { setScale(size.scale, size.scale) },
                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                        )
                        pages.put(key(page, width), target)
                    }
                }
            }.getOrNull()
        }
        job.ensureActive()
        drawn
    }

    private fun key(page: Int, width: Int) = (page.toLong() shl 32) or width.toLong()
}

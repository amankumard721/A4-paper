package com.a4sizepaper.typing.texttopdf.pdf

import android.graphics.Bitmap
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.util.Collections
import java.util.IdentityHashMap

/** Compress embedded images while leaving page text, links, and drawing commands intact. */
internal fun compressPdfImages(pdf: PDDocument, quality: Float, check: () -> Unit) {
    val visited = Collections.newSetFromMap(IdentityHashMap<COSDictionary, Boolean>())
    for (page in pdf.pages) {
        check()
        compressImages(pdf, page.resources, visited, 0, quality, check)
    }
}

private fun compressImages(
    pdf: PDDocument,
    resources: PDResources?,
    visited: MutableSet<COSDictionary>,
    depth: Int,
    quality: Float,
    check: () -> Unit,
) {
    // Stronger compression also lowers the pixel limit, so the three levels really differ.
    val limit = when {
        quality <= 0.4f -> 1200f
        quality <= 0.6f -> 1600f
        else -> 2000f
    }
    if (depth >= 32 || resources == null || !visited.add(resources.cosObject)) return
    for (name in resources.xObjectNames.toList()) {
        check()
        when (val image = resources.getXObject(name)) {
            is PDFormXObject -> compressImages(pdf, image.resources, visited, depth + 1, quality, check)
            is PDImageXObject -> {
                val raw = image.cosObject
                val filters = raw.filters
                // Photos below the size limit are still worth re-encoding at the chosen quality.
                // Anything with transparency, unusual colour or a tiny size is left untouched.
                if ((filters != COSName.DCT_DECODE && filters != COSName.FLATE_DECODE) ||
                    raw.containsKey(COSName.MASK) || raw.containsKey(COSName.SMASK) ||
                    raw.containsKey(COSName.DECODE) || image.isStencil || !isPlainRgb(image) ||
                    image.width.toLong() * image.height > 12_000_000L ||
                    maxOf(image.width, image.height) < 400
                ) continue

                val bitmap = image.image ?: continue
                val scale = minOf(1f, limit / maxOf(bitmap.width, bitmap.height))
                val smaller = Bitmap.createScaledBitmap(
                    bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1), true,
                )
                try {
                    val jpeg = JPEGFactory.createFromImage(pdf, smaller, quality)
                    if (jpeg.cosObject.length < raw.length) resources.put(name, jpeg)
                } finally {
                    if (smaller !== bitmap) smaller.recycle()
                }
            }
        }
    }
}

private fun isPlainRgb(image: PDImageXObject): Boolean {
    if (image.bitsPerComponent != 8) return false
    return runCatching { image.colorSpace }.getOrNull() is PDDeviceRGB
}

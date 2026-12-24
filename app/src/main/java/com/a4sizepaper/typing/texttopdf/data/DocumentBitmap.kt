package com.a4sizepaper.typing.texttopdf.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File

/** Decode a bounded preview or export bitmap, applying the image provider's rotation and flip. */
internal fun decodeDocumentBitmap(file: File, maxDimension: Int): Bitmap? {
    require(maxDimension > 0)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDimension) {
        sample *= 2
    }
    val decoded = BitmapFactory.decodeFile(
        file.path,
        BitmapFactory.Options().apply { inSampleSize = sample },
    ) ?: return null
    val exif = runCatching { ExifInterface(file) }.getOrNull() ?: return decoded
    val rotation = exif.rotationDegrees
    if (rotation == 0 && !exif.isFlipped) return decoded
    val matrix = Matrix().apply {
        if (exif.isFlipped) postScale(-1f, 1f)
        if (rotation != 0) postRotate(rotation.toFloat())
    }
    return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
        if (it !== decoded) decoded.recycle()
    }
}

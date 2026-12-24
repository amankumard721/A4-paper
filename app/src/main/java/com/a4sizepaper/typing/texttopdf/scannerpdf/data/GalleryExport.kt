package com.a4sizepaper.typing.texttopdf.scannerpdf.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Page images used to stay in the app's private folder, which Android hides from the user. Android 10
 * and later now get them in the gallery (no permission needed); older versions get a share sheet.
 * Returns the message to show.
 */
internal suspend fun deliverPageImages(context: Context, images: List<File>): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        val uris = images.map { FileProvider.getUriForFile(context, "${context.packageName}.files", it) }
        val share = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/png"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, tx("Save or share images", "इमेज सेव या शेयर करें")))
        return tx("${images.size} image(s) ready", "${images.size} इमेज तैयार हैं")
    }
    withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        for (image in images) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, image.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/A4 Paper Typing")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)) {
                tx("The gallery is unavailable.", "गैलरी उपलब्ध नहीं है।")
            }
            try {
                requireNotNull(resolver.openOutputStream(uri)).use { output ->
                    image.inputStream().use { it.copyTo(output) }
                }
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            } catch (error: Exception) {
                resolver.delete(uri, null, null)
                throw error
            }
        }
        images.forEach { it.delete() }
        images.firstOrNull()?.parentFile?.takeIf { it.list()?.isEmpty() == true }?.delete()
    }
    return tx(
        "${images.size} image(s) saved in Gallery › A4 Paper Typing",
        "${images.size} इमेज गैलरी › A4 Paper Typing में सेव हुईं",
    )
}

package com.a4sizepaper.typing.texttopdf.data

import android.graphics.Bitmap
import android.content.Context
import com.google.android.gms.common.api.OptionalModuleApi
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognizer
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

internal suspend fun recognizeDocumentImage(recognizer: TextRecognizer, file: File): String {
    var unprocessed: Bitmap? = null
    try {
        val image = withContext(Dispatchers.IO) {
            requireNotNull(decodeDocumentBitmap(file, 2400)) { "Could not read the image." }
                .also { unprocessed = it }
        }
        val task = recognizer.process(InputImage.fromBitmap(image, 0))
        task.addOnCompleteListener { image.recycle() }
        unprocessed = null
        return task.await().text
    } finally {
        unprocessed?.recycle()
    }
}

/** The text and QR readers live in Google Play services and can still be on their way on first use. */
internal fun readerIsDownloading(error: Throwable): Boolean =
    generateSequence(error) { it.cause }.any { it is MlKitException && it.errorCode == MlKitException.UNAVAILABLE }

/** Asks Play services for a reader now, so the first real use does not have to wait. */
internal fun requestReader(context: Context, reader: OptionalModuleApi) {
    runCatching {
        ModuleInstall.getClient(context)
            .installModules(ModuleInstallRequest.newBuilder().addApi(reader).build())
    }
}

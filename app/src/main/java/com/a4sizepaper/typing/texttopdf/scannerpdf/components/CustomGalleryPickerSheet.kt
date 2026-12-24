package com.a4sizepaper.typing.texttopdf.scannerpdf.components

import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun SelectPhotos(
    multiSelect: Boolean,
    onDismiss: () -> Unit,
    onConfirmFiles: (List<File>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dismiss by rememberUpdatedState(onDismiss)
    val confirm by rememberUpdatedState(onConfirmFiles)
    val handleSelection: (List<Uri>) -> Unit = { uris ->
        if (uris.isEmpty()) {
            dismiss()
        } else {
            scope.launch {
                val files = copySelectedPhotos(context, uris)
                if (files.size != uris.size) {
                    Toast.makeText(context, tx("Some selected photos could not be opened.", "कुछ चुनी हुई फ़ोटो नहीं खुल सकीं।"), Toast.LENGTH_SHORT).show()
                }
                if (files.isEmpty()) dismiss() else confirm(files)
            }
        }
    }
    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        handleSelection(listOfNotNull(uri))
    }
    val multiple = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(40), handleSelection)
    LaunchedEffect(Unit) {
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (multiSelect) multiple.launch(request) else single.launch(request)
    }
}

internal suspend fun copySelectedPhotos(context: Context, uris: List<Uri>): List<File> {
    val staged = mutableListOf<File>()
    try {
        return withContext(Dispatchers.IO) {
            for (uri in uris.distinct()) {
                ensureActive()
                if (uri.scheme != "content") continue
                val file = File.createTempFile("selected_photo_", ".jpg", context.cacheDir)
                try {
                    val size = context.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    }
                    ensureActive()
                    if (size != null && size > 0L) staged.add(file) else file.delete()
                } catch (cancelled: CancellationException) {
                    file.delete()
                    throw cancelled
                } catch (_: Exception) {
                    file.delete()
                }
            }
            staged.toList()
        }
    } catch (cancelled: CancellationException) {
        staged.forEach { it.delete() }
        throw cancelled
    }
}

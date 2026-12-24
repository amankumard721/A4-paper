package com.a4sizepaper.typing.texttopdf.scannerpdf.screens

import com.a4sizepaper.typing.texttopdf.ui.DialogCancel
import com.a4sizepaper.typing.texttopdf.ui.DialogConfirm
import com.a4sizepaper.typing.texttopdf.ui.SoftDialog
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.a4sizepaper.typing.texttopdf.scannerpdf.runTask
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import com.a4sizepaper.typing.texttopdf.ui.AppTheme
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Very long pasted text stays in memory only: Android limits how much a screen may save. */
private val TextSaver = Saver<String, String>(save = { it.takeIf { text -> text.length < 100_000 } }, restore = { it })

/** Paste or type, press one button, get a PDF. The full editor stays one tap away. */
@Composable
internal fun TextToPdfComposer(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenEditor: (String) -> Unit,
    onCreated: (File) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically(tween(240)) { it / 8 },
        exit = fadeOut(tween(140)) + slideOutVertically(tween(180)) { it / 8 },
    ) {
        ComposerPage(onDismiss, onOpenEditor, onCreated)
    }
}

@Composable
private fun ComposerPage(onDismiss: () -> Unit, onOpenEditor: (String) -> Unit, onCreated: (File) -> Unit) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val bodyFocus = remember { FocusRequester() }
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable(stateSaver = TextSaver) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    val leave = { if (busy) Unit else if (body.isBlank() && title.isBlank()) onDismiss() else confirmLeave = true }
    val words = remember(body) { Regex("\\S+").findAll(body).count() }

    BackHandler { leave() }
    LaunchedEffect(Unit) { runCatching { bodyFocus.requestFocus() } }

    fun create() {
        focus.clearFocus()
        busy = true
        scope.launch {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val name = title.trim().replace(Regex("[^\\p{L}\\p{M}\\p{N}._ -]"), "_").take(80).ifBlank { "Note_$stamp" }
            val text = if (title.isBlank()) body.trim() else "${title.trim()}\n\n${body.trim()}"
            val result = runTask { PdfToolkitEngine.textToPdf(context, text, name) }
            busy = false
            result.onSuccess(onCreated).onFailure {
                Toast.makeText(context, tx("The PDF could not be made. Your text is still here.", "PDF नहीं बन सका। आपका टेक्स्ट यहीं है।"), Toast.LENGTH_LONG).show()
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = colors.bg, contentColor = colors.ink) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = leave, enabled = !busy) { Icon(Icons.Rounded.Close, tx("Close", "बंद करें")) }
                Text(
                    tx("Text to PDF", "टेक्स्ट से PDF"),
                    Modifier.weight(1f).padding(start = 4.dp),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                )
                Button(
                    onClick = ::create,
                    enabled = body.isNotBlank() && !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = colors.muted, strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (busy) tx("Making…", "बन रहा है…") else tx("Make PDF", "PDF बनाएँ"))
                }
            }
            Surface(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                color = colors.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, colors.line),
            ) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    val plain = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        focusedPlaceholderColor = colors.hint,
                        unfocusedPlaceholderColor = colors.hint,
                    )
                    TextField(
                        title, { title = it.take(120) },
                        Modifier.fillMaxWidth(),
                        enabled = !busy,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        placeholder = { Text(tx("Title (optional)", "शीर्षक (ज़रूरी नहीं)"), style = MaterialTheme.typography.titleLarge) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                        colors = plain,
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.line)
                    TextField(
                        body, { body = it },
                        Modifier.weight(1f).fillMaxWidth().focusRequester(bodyFocus),
                        enabled = !busy,
                        textStyle = MaterialTheme.typography.bodyLarge,
                        placeholder = { Text(tx("Type or paste your text here", "यहाँ टेक्स्ट लिखें या पेस्ट करें")) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        colors = plain,
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isBlank()) Toast.makeText(context, tx("Nothing to paste", "पेस्ट करने के लिए कुछ नहीं है"), Toast.LENGTH_SHORT).show()
                        else body = if (body.isBlank()) pasted else body.trimEnd() + "\n" + pasted
                    },
                    enabled = !busy,
                ) {
                    Icon(Icons.Rounded.ContentPaste, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tx("Paste", "पेस्ट"))
                }
                TextButton(
                    onClick = { onOpenEditor(if (title.isBlank()) body else "${title.trim()}\n\n$body") },
                    enabled = !busy && body.isNotBlank(),
                ) {
                    Icon(Icons.Rounded.EditNote, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tx("Style it", "सजाएँ"))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    tx("$words words", "$words शब्द"),
                    Modifier.padding(end = 10.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted,
                )
            }
        }
    }

    if (confirmLeave) SoftDialog(
        onDismissRequest = { confirmLeave = false },
        title = { Text(tx("Discard this text?", "यह टेक्स्ट हटा दें?")) },
        text = { Text(tx("It has not been made into a PDF yet.", "अभी इसका PDF नहीं बना है।")) },
        confirmButton = {
            DialogConfirm(onClick = { confirmLeave = false; onDismiss() }) { Text(tx("Discard", "हटाएँ"), color = colors.danger) }
        },
        dismissButton = {
            DialogCancel(onClick = { confirmLeave = false }) { Text(tx("Keep writing", "लिखते रहें")) }
        },
    )
}

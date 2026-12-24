package com.a4sizepaper.typing.texttopdf.scannerpdf.components

import com.a4sizepaper.typing.texttopdf.ui.DialogCancel
import com.a4sizepaper.typing.texttopdf.ui.DialogConfirm
import com.a4sizepaper.typing.texttopdf.ui.SoftDialogButtons
import com.a4sizepaper.typing.texttopdf.ui.SoftDialogCard
import androidx.compose.animation.core.tween
import com.a4sizepaper.typing.texttopdf.ui.Tone
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import com.a4sizepaper.typing.texttopdf.scannerpdf.label
import android.os.Environment
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a4sizepaper.typing.texttopdf.scannerpdf.model.DocumentItem
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.ExcelGreen
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.PdfRed
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.Brand
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.BrandFill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun PremiumModalDialog(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    iconTint: Color = Brand,
    onDismiss: () -> Unit,
    confirmText: String? = null,
    confirmEnabled: Boolean = true,
    onConfirm: (() -> Unit)? = null,
    cancelText: String = tx("Cancel", "रद्द करें"),
    content: @Composable ColumnScope.() -> Unit
) {
    SoftDialogCard(onDismiss) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (!subtitle.isNullOrBlank()) Text(
                    subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (onConfirm == null || confirmText == null) IconButton(onClick = onDismiss, modifier = Modifier.offset(x = 10.dp)) {
                Icon(Icons.Default.Close, contentDescription = tx("Close", "बंद करें"), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
        if (onConfirm != null && confirmText != null) SoftDialogButtons {
            DialogCancel(onDismiss) { Text(cancelText) }
            DialogConfirm(onConfirm, enabled = confirmEnabled) { Text(confirmText) }
        } else Spacer(Modifier.height(6.dp))
    }
}

@Composable
fun PremiumInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    )
}

enum class CompressPreset(private val titleEn: String, private val descEn: String, val jpegQuality: Float, val estRatio: Float, private val tagEn: String) {
    HIGH_COMP("Small Size", "High compression • ~35% quality", 0.35f, 0.35f, "Smallest"),
    MEDIUM("Medium Size", "Balanced clarity • ~55% quality", 0.55f, 0.55f, "Recommended"),
    LOW_COMP("Large Size", "High clarity • ~78% quality", 0.78f, 0.78f, "Best Quality");

    val title: String get() = label(titleEn)
    val desc: String get() = label(descEn)
    val tag: String get() = label(tagEn)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompressPdfDialog(
    file: File,
    onDismiss: () -> Unit,
    onConfirm: (CompressPreset) -> Unit
) {
    val context = LocalContext.current
    val origBytes = file.length()
    var selected by remember { mutableStateOf(CompressPreset.MEDIUM) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(ExcelGreen.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Compress, contentDescription = null, tint = ExcelGreen, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(tx("Compress PDF", "PDF कंप्रेस करें"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        tx("${file.name} • Original ${Formatter.formatShortFileSize(context, origBytes)}", "${file.name} • मूल ${Formatter.formatShortFileSize(context, origBytes)}"),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            CompressPreset.entries.forEach { preset ->
                val isSel = selected == preset
                val estBytes = (origBytes * preset.estRatio).toLong().coerceAtLeast(1024L)
                val estStr = Formatter.formatShortFileSize(context, estBytes)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSel) Brand.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isSel) 1.5.dp else 0.5.dp,
                            color = if (isSel) Brand else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { selected = preset }
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = isSel, onClick = { selected = preset }, colors = RadioButtonDefaults.colors(selectedColor = Brand))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(preset.title, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                Surface(
                                    color = if (preset == CompressPreset.MEDIUM) ExcelGreen.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        preset.tag,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (preset == CompressPreset.MEDIUM) ExcelGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(preset.desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("~$estStr", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Brand)
                    }
                }
            }

            Button(
                onClick = { onConfirm(selected) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandFill),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(tx("Compress Now", "कंप्रेस करें"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
fun SplitPdfDialog(
    fileName: String,
    pageCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var fromStr by remember(pageCount) { mutableStateOf("1") }
    var toStr by remember(pageCount) { mutableStateOf(pageCount.coerceAtLeast(1).toString()) }

    PremiumModalDialog(
        title = tx("Split PDF", "PDF बाँटें"),
        subtitle = tx("$fileName • $pageCount page(s)", "$fileName • $pageCount पेज"),
        icon = Icons.Default.CallSplit,
        iconTint = Tone.BLUE.ink,
        onDismiss = onDismiss,
        confirmText = tx("Split PDF", "PDF बाँटें"),
        confirmEnabled = (fromStr.toIntOrNull() ?: 0) >= 1 && (toStr.toIntOrNull() ?: 0) >= (fromStr.toIntOrNull() ?: 1),
        onConfirm = {
            val f = (fromStr.toIntOrNull() ?: 1).coerceIn(1, pageCount.coerceAtLeast(1))
            val t = (toStr.toIntOrNull() ?: pageCount).coerceIn(f, pageCount.coerceAtLeast(1))
            onConfirm(f, t)
        }
    ) {
        Text(tx("Select page range to extract into a new PDF:", "नई PDF के लिए पेज चुनें:"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PremiumInputField(value = fromStr, onValueChange = { fromStr = it }, label = tx("From page", "पेज से"), modifier = Modifier.weight(1f))
            PremiumInputField(value = toStr, onValueChange = { toStr = it }, label = tx("To page", "पेज तक"), modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MergeWithPdfDialog(
    currentPath: String,
    allPdfs: List<DocumentItem>,
    onDismiss: () -> Unit,
    onConfirm: (List<File>) -> Unit
) {
    val others = remember(currentPath, allPdfs) { allPdfs.filter { it.path != currentPath } }
    val selected = remember { mutableStateListOf<DocumentItem>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Tone.VIOLET.ink.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.MergeType, contentDescription = null, tint = Tone.VIOLET.ink, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(tx("Merge PDF", "PDF जोड़ें"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(tx("Base: ${File(currentPath).name}", "पहली फ़ाइल: ${File(currentPath).name}"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (others.isEmpty()) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(tx("No other PDFs found in your library to merge.", "जोड़ने के लिए कोई दूसरी PDF नहीं मिली।"), modifier = Modifier.padding(16.dp), fontSize = 13.sp)
                }
            } else {
                Text(tx("Select PDF(s) to combine (${selected.size} selected):", "जोड़ने के लिए PDF चुनें (${selected.size} चुनी गईं):"), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(others) { doc ->
                        val isSel = doc in selected
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) Brand.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(if (isSel) 1.dp else 0.dp, if (isSel) Brand else Color.Transparent, RoundedCornerShape(12.dp))
                                .clickable { if (isSel) selected.remove(doc) else selected.add(doc) }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = PdfRed, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(doc.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), fontSize = 13.5.sp)
                                if (isSel) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Brand, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            Button(
                enabled = selected.isNotEmpty(),
                onClick = { onConfirm(listOf(File(currentPath)) + selected.map { File(it.path) }) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandFill),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(tx("Merge ${selected.size + 1} PDFs", "${selected.size + 1} PDF जोड़ें"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

fun isPdfPasswordError(t: Throwable): Boolean =
    t is SecurityException ||
        t.cause is SecurityException ||
        t.message?.contains("password", ignoreCase = true) == true

@Stable
class PdfUnlockController(val originalPath: String) {
    val originalFile: File = File(originalPath)
    var activePath by mutableStateOf(originalPath)
    var tempUnlockedFile by mutableStateOf<File?>(null)
    var isLocked by mutableStateOf(false)
    var showPrompt by mutableStateOf(false)
    var errorMsg by mutableStateOf<String?>(null)

    fun handleOpenFailure(t: Throwable) {
        if (isPdfPasswordError(t)) {
            isLocked = true
            showPrompt = true
            errorMsg = null
        } else {
            errorMsg = t.localizedMessage ?: tx("Failed to open PDF", "PDF नहीं खुल सकी")
        }
    }
}

@Composable
fun rememberPdfUnlockController(filePath: String): PdfUnlockController {
    val controller = remember(filePath) { PdfUnlockController(filePath) }
    DisposableEffect(filePath) {
        onDispose {
            runCatching { controller.tempUnlockedFile?.delete() }
        }
    }
    return controller
}

@Composable
fun PdfPasswordPromptDialog(
    file: File,
    controller: PdfUnlockController,
    onUnlockedPermanentCopy: ((File) -> Unit)? = null
) {
    if (!controller.showPrompt) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember(controller.originalPath) { mutableStateOf("") }
    var showPassword by remember(controller.originalPath) { mutableStateOf(false) }
    var saveUnlockedCopy by remember(controller.originalPath) { mutableStateOf(false) }
    var inlineError by remember(controller.originalPath) { mutableStateOf<String?>(null) }
    var isUnlocking by remember { mutableStateOf(false) }

    fun submitUnlock() {
        if (password.isEmpty() || isUnlocking) return
        isUnlocking = true
        inlineError = null
        scope.launch {
            val outTarget = if (saveUnlockedCopy) {
                val preferredDir = controller.originalFile.parentFile?.takeIf { it.canWrite() }
                    ?: File(
                        context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir,
                        "A4PaperTyping"
                    ).apply { mkdirs() }
                File(preferredDir, "${controller.originalFile.nameWithoutExtension}_unlocked.pdf")
            } else {
                File(context.cacheDir, "unlocked_${System.currentTimeMillis()}.pdf")
            }
            val result = try {
                Result.success(PdfToolkitEngine.unlockPdf(controller.originalFile, outTarget, password))
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                runCatching { outTarget.delete() }
                Result.failure(t)
            }
            isUnlocking = false
            result.onSuccess { unlockedFile ->
                if (!saveUnlockedCopy) {
                    runCatching { controller.tempUnlockedFile?.delete() }
                    controller.tempUnlockedFile = unlockedFile
                } else {
                    Toast.makeText(context, tx("Saved unlocked copy: ${unlockedFile.name}", "अनलॉक कॉपी सेव हुई: ${unlockedFile.name}"), Toast.LENGTH_LONG).show()
                    onUnlockedPermanentCopy?.invoke(unlockedFile)
                }
                controller.isLocked = false
                controller.showPrompt = false
                controller.errorMsg = null
                controller.activePath = unlockedFile.absolutePath
            }.onFailure {
                // A full disk or a damaged file is not a wrong password.
                inlineError = if (it is IllegalArgumentException && it.message != null) it.message
                else tx("Could not unlock this PDF.", "यह PDF अनलॉक नहीं हो सकी।")
            }
        }
    }

    PremiumModalDialog(
        title = tx("Password Required", "पासवर्ड ज़रूरी है"),
        subtitle = file.name,
        icon = Icons.Default.Lock,
        iconTint = Brand,
        onDismiss = { if (!isUnlocking) controller.showPrompt = false },
        confirmText = if (isUnlocking) tx("Opening...", "खुल रही है…") else tx("Open", "खोलें"),
        confirmEnabled = password.isNotEmpty() && !isUnlocking,
        onConfirm = { submitUnlock() }
    ) {
        Text(
            tx("This PDF is password protected. Enter the password to view and work with it.", "यह PDF पासवर्ड से सुरक्षित है। देखने के लिए पासवर्ड डालें।"),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                inlineError = null
            },
            label = { Text(tx("Enter password", "पासवर्ड डालें")) },
            singleLine = true,
            isError = inlineError != null,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (showPassword) tx("Hide password", "पासवर्ड छिपाएँ") else tx("Show password", "पासवर्ड दिखाएँ")
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { submitUnlock() }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (inlineError != null) {
            Text(
                inlineError!!,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isUnlocking) { saveUnlockedCopy = !saveUnlockedCopy }
        ) {
            Checkbox(
                checked = saveUnlockedCopy,
                onCheckedChange = { if (!isUnlocking) saveUnlockedCopy = it }
            )
            Text(tx("Also save unlocked copy", "अनलॉक कॉपी भी सेव करें"), fontSize = 13.sp)
        }
    }
}

@Composable
fun PdfLockedPlaceholder(
    fileName: String,
    onEnterPassword: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(28.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Brand.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Brand,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(tx("Password Protected PDF", "पासवर्ड वाली PDF"), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                fileName,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                tx("Enter the document password to unlock and read this file.", "यह फ़ाइल पढ़ने के लिए पासवर्ड डालें।"),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onEnterPassword,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandFill),
                modifier = Modifier.height(48.dp)
            ) {
                Text(tx("Enter Password", "पासवर्ड डालें"), color = Color.White, fontWeight = FontWeight.SemiBold)
            }
            if (onBack != null) {
                TextButton(onClick = onBack) { Text(tx("Go Back", "वापस जाएँ")) }
            }
        }
    }
}

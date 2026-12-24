package com.a4sizepaper.typing.texttopdf.scannerpdf.screens

import com.a4sizepaper.typing.texttopdf.billing.ProFeature
import com.a4sizepaper.typing.texttopdf.scannerpdf.problem
import com.a4sizepaper.typing.texttopdf.scannerpdf.tx
import com.a4sizepaper.typing.texttopdf.ui.AppTopBar

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Intent
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumInputField
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.PremiumModalDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.components.SplitPdfDialog
import com.a4sizepaper.typing.texttopdf.scannerpdf.pdf.PdfToolkitEngine
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.ExcelGreen
import com.a4sizepaper.typing.texttopdf.scannerpdf.theme.BrandFill
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuiteToolResultScreen(
    title: String,
    outputFilePath: String,
    originalBytes: Long = -1L,
    adBanner: @Composable () -> Unit = {},
    onBack: () -> Unit,
    onOpenFile: (String) -> Unit,
    onProAction: (ProFeature, () -> Unit) -> Unit,
    onEditPdf: (String) -> Unit,
    onManagePages: (String) -> Unit,
    onSplitCreated: (String) -> Unit,
    onRenamed: (old: String, new: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var file by remember(outputFilePath) { mutableStateOf(File(outputFilePath)) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember(outputFilePath) { mutableStateOf(file.nameWithoutExtension) }
    var showSplitDialog by remember { mutableStateOf(false) }
    var pageCount by remember { mutableIntStateOf(0) }

    val isPdf = file.extension.equals("pdf", true)
    val mime = when (file.extension.lowercase()) {
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "txt" -> "text/plain"
        else -> "application/octet-stream"
    }
    var savingCopy by remember { mutableStateOf(false) }
    val saveCopy = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
        if (uri != null) {
            val source = file
            scope.launch {
                savingCopy = true
                try {
                    withContext(Dispatchers.IO) {
                        requireNotNull(context.contentResolver.openOutputStream(uri, "wt")) {
                            tx("The destination is unavailable.", "वह जगह उपलब्ध नहीं है।")
                        }.use { output ->
                            source.inputStream().use { input -> input.copyTo(output) }
                        }
                    }
                    Toast.makeText(context, tx("Copy saved", "कॉपी सेव हुई"), Toast.LENGTH_SHORT).show()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    Toast.makeText(context, tx("Could not save the copy.", "कॉपी सेव नहीं हो सकी।"), Toast.LENGTH_SHORT).show()
                } finally {
                    savingCopy = false
                }
            }
        }
    }
    LaunchedEffect(file.absolutePath) {
        if (isPdf) {
            // A locked result cannot be counted without its password.
            pageCount = com.a4sizepaper.typing.texttopdf.scannerpdf.runTask { PdfToolkitEngine.getPageCount(file) }.getOrDefault(0)
        }
    }

    val newBytes = file.length()
    val savedPct = if (originalBytes > 0 && newBytes < originalBytes) {
        (((originalBytes - newBytes).toFloat() / originalBytes) * 100f).toInt()
    } else null

    Scaffold(
        topBar = {
            AppTopBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tx("Done", "हो गया"))
                    }
                }
            )
        },
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                adBanner()
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Surface(
                color = ExcelGreen.copy(alpha = 0.14f),
                shape = CircleShape,
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.CheckCircle, contentDescription = tx("Success", "सफल"), tint = ExcelGreen, modifier = Modifier.size(40.dp))
                }
            }

            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(file.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val newStr = Formatter.formatShortFileSize(context, newBytes)
                    if (originalBytes > 0) {
                        val origStr = Formatter.formatShortFileSize(context, originalBytes)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("$origStr → $newStr", style = MaterialTheme.typography.bodyMedium)
                            if (savedPct != null && savedPct > 0) {
                                Surface(color = ExcelGreen.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        tx("-$savedPct% saved", "-$savedPct% कम"),
                                        color = ExcelGreen,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Text(if (isPdf && pageCount > 0) tx("$newStr • $pageCount page(s)", "$newStr • $pageCount पेज") else newStr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Button(
                onClick = { onOpenFile(file.absolutePath) },
                colors = ButtonDefaults.buttonColors(containerColor = BrandFill),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.Visibility, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(tx("Open File", "फ़ाइल खोलें"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ResultActionTile(if (savingCopy) tx("Saving…", "सेव हो रही है…") else tx("Save copy", "कॉपी सेव"), Icons.Default.Save, Modifier.weight(1f)) {
                    if (!savingCopy) saveCopy.launch(file.name)
                }
                ResultActionTile(tx("Share", "शेयर करें"), Icons.Default.Share, Modifier.weight(1f)) {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = mime
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, tx("Share ${file.name}", "${file.name} शेयर करें")))
                }
                if (isPdf) ResultActionTile(tx("Split", "बाँटें"), Icons.Default.CallSplit, Modifier.weight(1f)) {
                    if (pageCount > 0) onProAction(ProFeature.PDF_TOOLS) { showSplitDialog = true }
                    else Toast.makeText(context, tx("Unlock this PDF first.", "पहले यह PDF अनलॉक करें।"), Toast.LENGTH_SHORT).show()
                }
                if (isPdf) ResultActionTile(tx("Delete Pages", "पेज हटाएँ"), Icons.Default.DeleteSweep, Modifier.weight(1f)) {
                    onManagePages(file.absolutePath)
                }
                if (isPdf) ResultActionTile(tx("Edit PDF", "PDF एडिट"), Icons.Default.EditNote, Modifier.weight(1f)) {
                    onEditPdf(file.absolutePath)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ResultActionTile(tx("Rename", "नाम बदलें"), Icons.Default.Title, Modifier.weight(1f)) {
                    renameText = file.nameWithoutExtension
                    showRenameDialog = true
                }
                if (isPdf) ResultActionTile(tx("Print", "प्रिंट"), Icons.Default.Print, Modifier.weight(1f)) {
                    com.a4sizepaper.typing.texttopdf.pdf.printExistingPdf(context, file)
                }
                ResultActionTile(tx("Home", "होम"), Icons.Default.Home, Modifier.weight(1f)) { onBack() }
                Spacer(Modifier.weight(1f))
            }
        }
    }

    if (showRenameDialog) {
        PremiumModalDialog(
            title = tx("Rename File", "फ़ाइल का नाम बदलें"),
            subtitle = file.name,
            icon = Icons.Default.Title,
            iconTint = Color(0xFF1E88E5),
            onDismiss = { showRenameDialog = false },
            confirmText = tx("Rename", "नाम बदलें"),
            confirmEnabled = renameText.isNotBlank(),
            onConfirm = {
                val safe = renameText.trim().replace(Regex("[\\p{Cntrl}\\\\/:*?\"<>|]+"), "_").trimStart('.').ifBlank { "PDF" }
                val dst = File(file.parentFile, "$safe.${file.extension}")
                if (dst.parentFile != file.parentFile || dst.exists()) {
                    Toast.makeText(context, tx("Choose a new file name.", "कोई दूसरा नाम चुनें।"), Toast.LENGTH_SHORT).show()
                } else if (runCatching { java.nio.file.Files.move(file.toPath(), dst.toPath()) }.isSuccess) {
                    val old = file.absolutePath
                    file = dst
                    onRenamed(old, dst.absolutePath)
                    Toast.makeText(context, tx("Renamed to ${dst.name}", "नया नाम: ${dst.name}"), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, tx("Could not rename this file.", "नाम नहीं बदल सका।"), Toast.LENGTH_SHORT).show()
                }
                showRenameDialog = false
            }
        ) {
            PremiumInputField(value = renameText, onValueChange = { renameText = it }, label = tx("New file name", "नया नाम"))
        }
    }

    if (showSplitDialog) {
        SplitPdfDialog(
            fileName = file.name,
            pageCount = pageCount,
            onDismiss = { showSplitDialog = false },
            onConfirm = { f, t ->
                showSplitDialog = false
                scope.launch {
                    val out = File(file.parentFile, "${file.nameWithoutExtension}_p$f-$t.pdf")
                    com.a4sizepaper.typing.texttopdf.scannerpdf.runTask { PdfToolkitEngine.splitPdf(file, f, t, out) }
                        .onSuccess { onSplitCreated(it.absolutePath) }
                        .onFailure { Toast.makeText(context, problem(it), Toast.LENGTH_SHORT).show() }
                }
            }
        )
    }
}

@Composable
private fun ResultActionTile(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp).clickable { onClick() }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, maxLines = 1)
    }
}

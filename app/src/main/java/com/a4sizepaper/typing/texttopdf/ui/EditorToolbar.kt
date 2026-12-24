package com.a4sizepaper.typing.texttopdf.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private enum class RibbonTab(val en: String, val hi: String) {
    Home("Home", "होम"),
    Insert("Insert", "जोड़ें"),
    Paragraph("Paragraph", "पैराग्राफ"),
    Page("Page", "पेज"),
    Image("Picture", "फ़ोटो"),
    Table("Table", "टेबल"),
}

internal const val MORE_TEXT = 0
internal const val MORE_PARAGRAPH = 1

/**
 * Word-style ribbon above the keyboard: tabs on top, the tools of one tab below. A selected picture or table adds
 * its own tab; the picture's opens by itself because nothing can be typed until the caret leaves it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditorToolbar(
    state: EditorFormatState,
    media: MediaSelection,
    canUndo: Boolean,
    canRedo: Boolean,
    enabled: Boolean,
    command: (String, String?) -> Unit,
    onMore: (Int) -> Unit,
    onColor: () -> Unit,
    onPickImage: (signature: Boolean) -> Unit,
    onMedia: () -> Unit,
    onPage: () -> Unit,
    onFind: () -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    var chosen by rememberSaveable { mutableStateOf(RibbonTab.Home) }
    var symbols by remember { mutableStateOf(false) }
    LaunchedEffect(media.image) { if (media.image) chosen = RibbonTab.Image }
    val tabs = RibbonTab.entries.filter {
        when (it) {
            RibbonTab.Image -> media.image
            RibbonTab.Table -> media.table
            else -> true
        }
    }
    val tab = if (chosen in tabs) chosen else RibbonTab.Home
    val tool: (String) -> () -> Unit = { name -> { command(name, null) } }
    Surface(modifier = Modifier.fillMaxWidth(), color = colors.surface) {
        Column(modifier) {
            HorizontalDivider(color = colors.line)
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                ToolButton(Icons.AutoMirrored.Rounded.Undo, tr("Undo", "पहले जैसा"), enabled && canUndo, onClick = tool("undo"))
                ToolButton(Icons.AutoMirrored.Rounded.Redo, tr("Redo", "फिर से"), enabled && canRedo, onClick = tool("redo"))
                ToolDivider()
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    // The tab of the selected thing comes first, where it is noticed.
                    tabs.sortedByDescending { it.ordinal >= RibbonTab.Image.ordinal }.forEach { item ->
                        RibbonTabButton(tr(item.en, item.hi), item == tab, item.ordinal >= RibbonTab.Image.ordinal) { chosen = item }
                    }
                }
            }
            AnimatedContent(
                tab,
                transitionSpec = {
                    val side = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (fadeIn(tween(160)) + slideInHorizontally(tween(200)) { side * it / 10 }) togetherWith fadeOut(tween(90))
                },
                label = "ribbon",
            ) { tab ->
                Row(
                    Modifier.fillMaxWidth().height(60.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (tab) {
                        RibbonTab.Home -> {
                            ToolButton(Icons.Rounded.FormatBold, tr("Bold", "बोल्ड"), enabled, state.bold, tool("bold"))
                            ToolButton(Icons.Rounded.FormatItalic, tr("Italic", "इटैलिक"), enabled, state.italic, tool("italic"))
                            ToolButton(Icons.Rounded.FormatUnderlined, tr("Underline", "रेखांकित"), enabled, state.underline, tool("underline"))
                            ColorButton(state.color, enabled, onColor)
                            ToolButton(Icons.Rounded.BorderColor, tr("Highlight", "हाइलाइट"), enabled, state.highlight.isNotEmpty()) {
                                command("highlight", if (state.highlight.isEmpty()) "#fff59d" else "none")
                            }
                            ToolDivider()
                            FontSizeStepper(state.fontSize, enabled) { command("fontSize", it.toString()) }
                            ToolButton(Icons.Rounded.TextFormat, tr("Font and style", "फ़ॉन्ट और स्टाइल"), enabled) { onMore(MORE_TEXT) }
                            ToolDivider()
                            ToolButton(Icons.Rounded.FormatPaint, tr("Copy style, then select text and tap again", "स्टाइल कॉपी करें, फिर टेक्स्ट चुनकर दोबारा दबाएँ"), enabled, state.painting, tool("formatPainter"))
                            ToolButton(Icons.Rounded.FormatStrikethrough, tr("Strikethrough", "काटा हुआ"), enabled, state.strike, tool("strike"))
                            ToolButton(Icons.Rounded.Superscript, tr("Superscript", "ऊपर छोटा अक्षर"), enabled, state.superscript, tool("superscript"))
                            ToolButton(Icons.Rounded.Subscript, tr("Subscript", "नीचे छोटा अक्षर"), enabled, state.subscript, tool("subscript"))
                            CaseButton(enabled) { command("case", it) }
                            ToolButton(Icons.Rounded.FormatClear, tr("Clear formatting", "फ़ॉर्मैटिंग हटाएँ"), enabled, onClick = tool("clear"))
                        }
                        RibbonTab.Insert -> {
                            LabelTool(Icons.Rounded.AddPhotoAlternate, tr("Photo", "फ़ोटो"), enabled) { onPickImage(false) }
                            LabelTool(Icons.Rounded.GridOn, tr("Table", "टेबल"), enabled, onMedia)
                            LabelTool(Icons.Rounded.Draw, tr("Signature", "हस्ताक्षर"), enabled) { onPickImage(true) }
                            LabelTool(Icons.Rounded.HorizontalRule, tr("Line", "लाइन"), enabled, tool("divider"))
                            LabelTool(Icons.Rounded.EmojiSymbols, tr("Symbol", "चिह्न"), enabled) { symbols = true }
                            LabelTool(Icons.Rounded.CalendarToday, tr("Date", "तारीख"), enabled, tool("date"))
                            LabelTool(Icons.Rounded.InsertPageBreak, tr("New page", "नया पेज"), enabled, tool("pageBreak"))
                        }
                        RibbonTab.Paragraph -> {
                            listOf(tr("Normal", "सामान्य"), tr("Title 1", "शीर्षक 1"), tr("Title 2", "शीर्षक 2"), tr("Title 3", "शीर्षक 3"))
                                .forEachIndexed { level, label ->
                                    StyleChip(label, state.heading == level, enabled) { command("heading", "$level") }
                                }
                            ToolDivider()
                            ToolButton(Icons.AutoMirrored.Rounded.FormatAlignLeft, tr("Left", "बाएँ"), enabled, state.alignment == "left") { command("align", "left") }
                            ToolButton(Icons.Rounded.FormatAlignCenter, tr("Center", "बीच"), enabled, state.alignment == "center") { command("align", "center") }
                            ToolButton(Icons.AutoMirrored.Rounded.FormatAlignRight, tr("Right", "दाएँ"), enabled, state.alignment == "right") { command("align", "right") }
                            ToolButton(Icons.Rounded.FormatAlignJustify, tr("Justify", "दोनों ओर"), enabled, state.alignment == "justify") { command("align", "justify") }
                            ToolDivider()
                            ToolButton(Icons.AutoMirrored.Rounded.FormatListBulleted, tr("Bulleted list", "बुलेट सूची"), enabled, state.bullets, tool("bulletList"))
                            ToolButton(Icons.Rounded.FormatListNumbered, tr("Numbered list", "नंबर वाली सूची"), enabled, state.numbers, tool("orderedList"))
                            ToolButton(Icons.AutoMirrored.Rounded.FormatIndentDecrease, tr("Move left", "बाईं ओर खिसकाएँ"), enabled && state.canOutdent, onClick = tool("outdent"))
                            ToolButton(Icons.AutoMirrored.Rounded.FormatIndentIncrease, tr("Move right", "दाईं ओर खिसकाएँ"), enabled && state.canIndent, onClick = tool("indent"))
                            ToolButton(Icons.Rounded.FormatLineSpacing, tr("Line spacing", "पंक्ति अंतर"), enabled) { onMore(MORE_PARAGRAPH) }
                        }
                        RibbonTab.Page -> {
                            LabelTool(Icons.Rounded.Description, tr("Page setup", "पेज सेटअप"), enabled, onPage)
                            LabelTool(Icons.Rounded.FindReplace, tr("Find", "खोजें"), enabled, onFind)
                            LabelTool(Icons.Rounded.Visibility, tr("Preview", "तैयार पेज"), enabled, onPreview)
                            LabelTool(Icons.Rounded.SelectAll, tr("Select all", "सब चुनें"), enabled, tool("selectAll"))
                        }
                        RibbonTab.Image -> {
                            WriteButton(enabled, tool("writeBelow"))
                            LabelTool(Icons.Rounded.VerticalAlignTop, tr("Write above", "ऊपर लिखें"), enabled, tool("writeAbove"))
                            LabelTool(Icons.Rounded.PhotoSizeSelectSmall, tr("Smaller", "छोटा"), enabled && media.imageWidth > 10) { command("imageWidth", "${(media.imageWidth - 10).coerceAtLeast(10)}") }
                            LabelTool(Icons.Rounded.PhotoSizeSelectLarge, tr("Larger", "बड़ा"), enabled && media.imageWidth < 100) { command("imageWidth", "${(media.imageWidth + 10).coerceAtMost(100)}") }
                            LabelTool(Icons.AutoMirrored.Rounded.RotateRight, tr("Rotate", "घुमाएँ"), enabled) { command("imageRotation", "${(media.imageRotation + 90) % 360}") }
                            ToolButton(Icons.AutoMirrored.Rounded.FormatAlignLeft, tr("Left", "बाएँ"), enabled, media.imageAlign == "left") { command("imageAlign", "left") }
                            ToolButton(Icons.Rounded.FormatAlignCenter, tr("Center", "बीच"), enabled, media.imageAlign == "center") { command("imageAlign", "center") }
                            ToolButton(Icons.AutoMirrored.Rounded.FormatAlignRight, tr("Right", "दाएँ"), enabled, media.imageAlign == "right") { command("imageAlign", "right") }
                            LabelTool(Icons.Rounded.Tune, tr("More", "और"), enabled, onMedia)
                            LabelTool(Icons.Rounded.DeleteOutline, tr("Delete", "हटाएँ"), enabled, tool("deleteImage"))
                        }
                        RibbonTab.Table -> {
                            LabelTool(Icons.Rounded.KeyboardArrowDown, tr("Row below", "नीचे पंक्ति"), enabled, tool("addRowAfter"))
                            LabelTool(Icons.Rounded.KeyboardArrowUp, tr("Row above", "ऊपर पंक्ति"), enabled, tool("addRowBefore"))
                            LabelTool(Icons.AutoMirrored.Rounded.KeyboardArrowRight, tr("Column right", "दाएँ कॉलम"), enabled, tool("addColumnAfter"))
                            LabelTool(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, tr("Column left", "बाएँ कॉलम"), enabled, tool("addColumnBefore"))
                            ToolDivider()
                            listOf("", "#fff59d", "#dbeafe", "#dcfce7", "#fee2e2", "#e5e7eb").forEach { hex ->
                                FillDot(hex, media.cellFill.equals(hex, true), enabled) { command("cellFill", hex) }
                            }
                            ToolDivider()
                            LabelTool(Icons.Rounded.TableRows, tr("Remove row", "पंक्ति हटाएँ"), enabled, tool("deleteRow"))
                            LabelTool(Icons.Rounded.ViewColumn, tr("Remove column", "कॉलम हटाएँ"), enabled, tool("deleteColumn"))
                            LabelTool(Icons.Rounded.Tune, tr("More", "और"), enabled, onMedia)
                            WriteButton(enabled, tool("writeBelow"))
                            LabelTool(Icons.Rounded.DeleteOutline, tr("Delete table", "टेबल हटाएँ"), enabled, tool("deleteTable"))
                        }
                    }
                }
            }
        }
    }
    if (symbols) SymbolSheet({ symbols = false }) { command("text", it) }
}

@Composable
private fun RibbonTabButton(text: String, selected: Boolean, special: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Surface(
        selected = selected, onClick = onClick, shape = CircleShape,
        color = animateColorAsState(if (selected) colors.accentSoft else colors.accentSoft.copy(alpha = 0f), tween(180), label = "ribbonTab").value,
        contentColor = if (selected || special) colors.accentText else colors.muted,
    ) {
        Text(
            text, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), maxLines = 1,
            style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun LabelTool(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val ink = if (enabled) colors.ink else colors.muted.copy(alpha = .38f)
    Surface(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(12.dp), color = Color.Transparent) {
        Column(
            Modifier.heightIn(min = 52.dp).widthIn(min = 60.dp).padding(horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, null, Modifier.size(22.dp), tint = ink)
            Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall, color = ink)
        }
    }
}

@Composable
private fun WriteButton(enabled: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Button(
        onClick, Modifier.padding(horizontal = 4.dp).heightIn(min = 44.dp), enabled,
        shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
    ) {
        Icon(Icons.Rounded.Keyboard, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(tr("Write below", "नीचे लिखें"), maxLines = 1)
    }
}

@Composable
private fun StyleChip(text: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    FilterChip(selected, onClick, { Text(text, maxLines = 1) }, Modifier.padding(horizontal = 3.dp), enabled)
}

@Composable
private fun CaseButton(enabled: Boolean, onCase: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ToolButton(Icons.Rounded.TextFields, tr("Capital or small letters", "बड़े-छोटे अंग्रेज़ी अक्षर"), enabled) { open = true }
        DropdownMenu(open, { open = false }) {
            listOf(
                "sentence" to "Sentence case", "title" to "Each Word Capital",
                "upper" to "ALL CAPITAL", "lower" to "all small",
            ).forEach { (kind, label) ->
                DropdownMenuItem({ Text(label) }, { open = false; onCase(kind) })
            }
        }
    }
}

@Composable
private fun FillDot(hex: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val label = if (hex.isEmpty()) tr("No cell colour", "सेल का रंग हटाएँ") else tr("Cell colour", "सेल का रंग") + " $hex"
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(enabled, onClick = onClick)
            .semantics { contentDescription = label; this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(26.dp).background(if (hex.isEmpty()) Color.White else Color(android.graphics.Color.parseColor(hex)), CircleShape)
                .border(if (selected) 2.5.dp else 1.dp, if (selected) colors.accentText else colors.muted, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (hex.isEmpty()) Icon(Icons.Rounded.Close, null, Modifier.size(14.dp), tint = Color.DarkGray) }
    }
}

/** Only characters the bundled fonts can print, so none turns into an empty box in the PDF. */
private const val SYMBOLS = "₹ $ € £ ¥ % ° № • ◦ ▪ ■ □ → ← ↑ ↓ ⇒ × ÷ ± = ≠ ≈ ≤ ≥ ∞ √ π ² ³ ½ ¼ ¾ © ® ™ § ¶ † … – — “ ” ‘ ’ । ॥ ॐ"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SymbolSheet(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val colors = AppTheme.colors
    ModalBottomSheet(onDismiss, containerColor = colors.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState())) {
            Text(tr("Add a symbol", "चिह्न जोड़ें"), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SYMBOLS.split(' ').forEach { symbol ->
                    Surface(onClick = { onPick(symbol) }, shape = RoundedCornerShape(12.dp), color = colors.iconSoft, modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text(symbol, style = MaterialTheme.typography.titleLarge) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolDivider() =
    VerticalDivider(Modifier.height(22.dp).padding(horizontal = 4.dp), color = AppTheme.colors.line)

@Composable
private fun ToolButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    val fill by animateColorAsState(if (active) colors.accentSoft else colors.accentSoft.copy(alpha = 0f), tween(140), label = "toolFill")
    val ink by animateColorAsState(
        when {
            !enabled -> colors.muted.copy(alpha = .38f)
            active -> colors.accentText
            else -> colors.ink
        },
        tween(140), label = "toolInk",
    )
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = Modifier.size(48.dp).semantics { selected = active },
    ) {
        Box(Modifier.padding(3.dp).background(fill, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, description, Modifier.size(21.dp), tint = ink)
        }
    }
}

@Composable
private fun ColorButton(hex: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val label = tr("Text color", "टेक्स्ट का रंग")
    val current = remember(hex) {
        runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFF111827))
    }
    IconButton(onClick, enabled = enabled, modifier = Modifier.size(48.dp).semantics { contentDescription = label }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("A", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Box(
                Modifier.size(width = 20.dp, height = 5.dp).background(current, CircleShape)
                    .border(0.5.dp, colors.adBorder, CircleShape)
            )
        }
    }
}

@Composable
private fun FontSizeStepper(size: Int, enabled: Boolean, onSize: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ToolButton(Icons.Rounded.Remove, tr("Smaller text", "अक्षर छोटे करें"), enabled && size > 8) { onSize((size - 1).coerceAtLeast(8)) }
        Text(
            "$size",
            Modifier.widthIn(min = 24.dp),
            style = MaterialTheme.typography.labelLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        ToolButton(Icons.Rounded.Add, tr("Larger text", "अक्षर बड़े करें"), enabled && size < 72) { onSize((size + 1).coerceAtMost(72)) }
    }
}

/** Outline of a page while the editor opens, so the paper does not flash in from nothing. */
@Composable
internal fun PaperSkeleton(modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val pulse = rememberInfiniteTransition(label = "paper")
    val glow by pulse.animateFloat(
        .45f, 1f, infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "paperGlow",
    )
    Surface(
        modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, top = 12.dp),
        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
        color = colors.paper,
        shadowElevation = 2.dp,
    ) {
        Column(
            Modifier.padding(22.dp).graphicsLayer { alpha = glow },
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            listOf(.55f, 1f, .92f, .97f, .64f).forEachIndexed { index, width ->
                Box(
                    Modifier.fillMaxWidth(width).height(if (index == 0) 20.dp else 11.dp)
                        .background(if (index == 0) colors.paperTitle else colors.paperLine, CircleShape)
                )
            }
        }
    }
}

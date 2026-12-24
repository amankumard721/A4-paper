package com.a4sizepaper.typing.texttopdf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a4sizepaper.typing.texttopdf.domain.Template
import com.a4sizepaper.typing.texttopdf.domain.TemplateBlock
import com.a4sizepaper.typing.texttopdf.domain.TemplateCategory
import com.a4sizepaper.typing.texttopdf.domain.TemplateRule
import com.a4sizepaper.typing.texttopdf.domain.TemplateTable
import com.a4sizepaper.typing.texttopdf.domain.TemplateText
import com.a4sizepaper.typing.texttopdf.domain.Templates
import com.a4sizepaper.typing.texttopdf.domain.runs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** CSS pixels, the unit the editor and the PDF use, so the picture matches the finished page. */
private const val PAGE_WIDTH = 794f
private const val PAGE_HEIGHT = 1123f
private const val PAGE_MARGIN = 57

private fun ink(hex: String?) = hex?.let { Color(android.graphics.Color.parseColor(it)) } ?: Color(0xFF111827)

/** The first page of a template, drawn at A4 proportions and scaled to the width it is given. */
@Composable
internal fun TemplatePaper(blocks: List<TemplateBlock>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.aspectRatio(PAGE_WIDTH / PAGE_HEIGHT).background(Color.White).clipToBounds()) {
        val scaled = Density(constraints.maxWidth / PAGE_WIDTH, 1f)
        CompositionLocalProvider(LocalDensity provides scaled) {
            Column(
                Modifier
                    .layout { measurable, constraints ->
                        // Text past the first page is cut off, not squeezed.
                        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
                        layout(placeable.width, constraints.maxHeight) { placeable.place(0, 0) }
                    }
                    .fillMaxWidth()
                    .padding(PAGE_MARGIN.dp)
            ) {
                blocks.forEach { block ->
                    when (block) {
                        is TemplateText -> PaperText(block, Modifier.fillMaxWidth().padding(bottom = (block.after * 4 / 3f).dp))
                        is TemplateTable -> PaperTable(block)
                        is TemplateRule -> Box(Modifier.padding(bottom = 11.dp).fillMaxWidth().height(2.dp).background(ink(block.color)))
                    }
                }
            }
        }
    }
}

@Composable
private fun PaperText(text: TemplateText, modifier: Modifier = Modifier) {
    val size = text.size * 4 / 3f
    Text(
        buildAnnotatedString {
            text.runs().forEach { (run, bold) ->
                if (bold || text.bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(run) } else append(run)
            }
        },
        modifier,
        color = ink(text.color),
        textAlign = when (text.align) {
            "center" -> TextAlign.Center
            "right" -> TextAlign.End
            "justify" -> TextAlign.Justify
            else -> TextAlign.Start
        },
        style = TextStyle(fontSize = size.sp, lineHeight = (size * 1.5f).sp),
    )
}

@Composable
private fun PaperTable(table: TemplateTable) {
    val line = if (table.thick) 2.dp else 1.dp
    val border = table.border?.let { Modifier.border(line, ink(it)) } ?: Modifier
    Column(Modifier.fillMaxWidth().padding(bottom = 11.dp)) {
        table.rows.forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                row.forEachIndexed { index, cell ->
                    val width = table.widths[index]
                    Box(
                        (if (width == null) Modifier.weight(1f) else Modifier.width(width.dp))
                            .fillMaxHeight()
                            .then(cell.fill?.let { Modifier.background(ink(it)) } ?: Modifier)
                            .then(border)
                            .padding(5.dp)
                    ) { PaperText(cell.text, Modifier.fillMaxWidth()) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TemplateGallery(onBack: () -> Unit, onSelect: (Template) -> Unit) {
    val colors = AppTheme.colors
    val hindi = LocalHindi.current
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<TemplateCategory?>(null) }
    val shown = remember(query, category) {
        Templates.all.filter { (category == null || it.category == category) && it.matches(query) }
    }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(colors.bg).imePadding()) {
        AppTopBar(
            title = { Text(tr("Templates", "टेम्पलेट")) },
            navigationIcon = {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back", "वापस")) }
            },
        )
        OutlinedTextField(
            query, { query = it },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            singleLine = true,
            shape = CircleShape,
            placeholder = { Text(tr("Search: leave, bill, resume…", "खोजें: छुट्टी, बिल, रेज़्यूमे…"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Rounded.Close, tr("Clear", "साफ़ करें")) }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surface, unfocusedContainerColor = colors.surface,
                unfocusedBorderColor = colors.line, focusedBorderColor = colors.accentText,
            ),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GalleryChip(tr("All", "सभी"), category == null) { category = null }
            TemplateCategory.entries.forEach { item -> GalleryChip(item.label(hindi), category == item) { category = item } }
        }
        val steps = listOf<TemplateCategory?>(null) + TemplateCategory.entries
        val swipe = rememberSwipeSteps(steps.indexOf(category), steps.size) { category = steps[it] }
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp),
            Modifier.weight(1f).then(swipe.area).then(swipe.content),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (shown.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    tr("No template found. Try another word.", "कोई टेम्पलेट नहीं मिला। दूसरा शब्द लिखकर देखें।"),
                    Modifier.padding(32.dp), color = colors.muted, textAlign = TextAlign.Center,
                )
            }
            items(shown, key = { it.id }) { template -> Box(Modifier.animateItem().riseIn(shown.indexOf(template))) { TemplateCard(template, hindi) { onSelect(template) } } }
        }
    }
}

@Composable
private fun GalleryChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Surface(
        selected = selected, onClick = onClick, modifier = Modifier.showWhenChosen(selected), shape = CircleShape,
        color = if (selected) colors.ink else colors.surface,
        contentColor = if (selected) colors.bg else colors.ink,
        border = if (selected) null else BorderStroke(1.dp, colors.line),
    ) { Text(text, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge) }
}

@Composable
private fun TemplateCard(template: Template, hindi: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val blocks = remember(template.id, hindi) { template.blocks(hindi, template.situations.firstOrNull()?.values(hindi).orEmpty()) }
    Surface(
        onClick = onClick, shape = RoundedCornerShape(18.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Column {
            Box(
                Modifier.fillMaxWidth().height(168.dp).background(colors.iconSoft).clipToBounds().clearAndSetSemantics {},
                contentAlignment = Alignment.TopCenter,
            ) {
                // The top of the page is what tells templates apart, so the paper runs off the bottom.
                TemplatePaper(
                    blocks,
                    Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp).fillMaxWidth()
                        .wrapContentHeight(Alignment.Top, unbounded = true),
                )
            }
            Column(Modifier.padding(12.dp)) {
                Text(template.name(hindi), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(template.detail(hindi), style = MaterialTheme.typography.bodySmall, color = colors.muted, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun TemplatePreview(
    template: Template,
    onBack: () -> Unit,
    banner: @Composable () -> Unit,
    onUse: (Template, Map<String, String>, Boolean) -> Unit,
) {
    val colors = AppTheme.colors
    val appHindi = LocalHindi.current
    // The letter can be in the other language than the app.
    var hindi by rememberSaveable(template.id) { mutableStateOf(appHindi) }
    val values = rememberSaveable(template.id, saver = mapSaver({ it.toMap() }, { saved -> mutableStateMapOf<String, String>().apply { saved.forEach { (key, value) -> put(key, value as String) } } })) {
        mutableStateMapOf("date" to SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date()))
    }
    val fields = remember(template.id, hindi) { template.fields(hindi) }
    var chosen by rememberSaveable(template.id) { mutableIntStateOf(0) }
    val ready = template.situations.getOrNull(chosen)?.values(hindi).orEmpty()
    // What the person typed always wins over the ready-made text.
    val filled = ready + values
    val blocks = template.blocks(hindi, filled)
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(colors.bg).imePadding()) {
        AppTopBar(
            title = { Text(template.name(appHindi), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back", "वापस")) }
            },
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "language") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Page language", "पेज की भाषा"), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                    GalleryChip("हिंदी", hindi) { hindi = true }
                    GalleryChip("English", !hindi) { hindi = false }
                }
            }
            if (template.situations.size > 1) item(key = "situation") {
                Column(Modifier.fillMaxWidth()) {
                    Text(tr("What is it for?", "किस लिए चाहिए?"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        template.situations.forEachIndexed { index, situation ->
                            GalleryChip(situation.label(appHindi), index == chosen) {
                                if (index != chosen) {
                                    (template.situations[chosen].keys + situation.keys).forEach(values::remove)
                                    chosen = index
                                }
                            }
                        }
                    }
                }
            }
            item(key = "paper") {
                Surface(Modifier.widthIn(max = 460.dp).fillMaxWidth(), shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, colors.line), color = Color.White) {
                    TemplatePaper(blocks, Modifier.fillMaxWidth())
                }
            }
            item(key = "template-preview-banner") { banner() }
            item(key = "form-title") {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(tr("Fill in your details", "अपनी जानकारी भरें"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        tr("Leave anything blank and change it later on the page.", "जो न पता हो खाली छोड़ दें, बाद में पेज पर बदल सकते हैं।"),
                        style = MaterialTheme.typography.bodyMedium, color = colors.muted,
                    )
                }
            }
            items(fields, key = { "field-${it.key}" }) { field ->
                OutlinedTextField(
                    filled[field.key].orEmpty(),
                    { values[field.key] = it.take(if (field.long) 2_000 else 200) },
                    Modifier.fillMaxWidth(),
                    label = { Text(field.label(appHindi)) },
                    singleLine = !field.long,
                    minLines = if (field.long) 2 else 1,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        keyboardType = when (field.key) {
                            "email" -> KeyboardType.Email
                            "contact" -> KeyboardType.Phone
                            else -> KeyboardType.Text
                        },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surface, unfocusedContainerColor = colors.surface,
                        unfocusedBorderColor = colors.line, focusedBorderColor = colors.accentText,
                    ),
                )
            }
        }
        Surface(color = colors.surface) {
            Column {
                HorizontalDivider(color = colors.line)
                Button(
                    onClick = { onUse(template, filled, hindi) },
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp).heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                ) { Text(tr("Open in editor", "एडिटर में खोलें"), style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

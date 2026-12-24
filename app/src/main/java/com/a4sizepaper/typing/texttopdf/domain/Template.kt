package com.a4sizepaper.typing.texttopdf.domain

import org.json.JSONArray
import org.json.JSONObject

/** What a template page is made of. The editor document and the on-screen picture are both built from it. */
sealed interface TemplateBlock

data class TemplateText(
    val text: String,
    val align: String = "left",
    val size: Int = BASE_SIZE,
    val bold: Boolean = false,
    val color: String? = null,
    val after: Int = 8,
) : TemplateBlock {
    companion object { const val BASE_SIZE = 12 }
}

data class TemplateCell(val text: TemplateText, val fill: String? = null)

/** A null width shares the room that is left, so tables fit both a phone and A4. A null border is an invisible table. */
data class TemplateTable(
    val widths: List<Int?>,
    val rows: List<List<TemplateCell>>,
    val border: String?,
    val thick: Boolean = false,
) : TemplateBlock

/** A coloured line across the page. */
data class TemplateRule(val color: String) : TemplateBlock

class TemplateBody(private val hindi: Boolean) {
    internal val blocks = mutableListOf<TemplateBlock>()

    fun t(en: String, hi: String) = if (hindi) hi else en

    fun p(
        en: String, hi: String, align: String = "left", size: Int = TemplateText.BASE_SIZE, bold: Boolean = false,
        color: String? = null, before: Boolean = false, after: Int = 8,
    ) {
        if (before) blocks += TemplateText("", after = 4)
        blocks += TemplateText(t(en, hi), align, size, bold, color, after)
    }

    fun cell(
        text: String, align: String = "left", bold: Boolean = false, size: Int = TemplateText.BASE_SIZE,
        color: String? = null, fill: String? = null,
    ) = TemplateCell(TemplateText(text, align, size, bold, color, 0), fill)

    class Rows { internal val rows = mutableListOf<List<TemplateCell>>(); fun row(vararg cells: TemplateCell) { rows += cells.toList() } }

    fun table(widths: List<Int?>, border: String?, thick: Boolean = false, build: Rows.() -> Unit) {
        val rows = Rows().apply(build).rows
        require(widths.any { it == null } && rows.all { it.size == widths.size })
        blocks += TemplateTable(widths, rows, border, thick)
    }

    fun plainTable(build: Rows.() -> Unit) = table(listOf(null, null), null, build = build)

    fun rule(color: String) { blocks += TemplateRule(color) }
}

class Template(
    val id: String,
    val category: TemplateCategory,
    private val nameEn: String,
    private val nameHi: String,
    private val detailEn: String,
    private val detailHi: String,
    private val body: TemplateBody.() -> Unit,
) {
    val situations: List<TemplateSituation> get() = templateSituations[id].orEmpty()

    fun name(hindi: Boolean) = if (hindi) nameHi else nameEn

    fun detail(hindi: Boolean) = if (hindi) detailHi else detailEn

    fun matches(query: String) =
        query.isBlank() || listOf(nameEn, nameHi, detailEn, detailHi, category.en, category.hi).any { it.contains(query.trim(), ignoreCase = true) }

    /** In the order they appear on the page. */
    fun fields(hindi: Boolean): List<TemplateField> =
        placeholder.findAll(texts(rawBlocks(hindi)).joinToString("\n") { it.text })
            .map { Templates.fields.getValue(it.groupValues[1]) }.distinct().toList()

    fun blocks(hindi: Boolean, values: Map<String, String> = emptyMap()): List<TemplateBlock> {
        fun fill(text: TemplateText) = text.copy(
            text = placeholder.replace(text.text) { match ->
                // Asterisks mark bold in the templates; typed ones must stay as typed.
                values[match.groupValues[1]]?.trim()?.takeIf { it.isNotEmpty() }?.replace("**", "*\u2060*")
                    ?: "[${Templates.fields.getValue(match.groupValues[1]).label(hindi)}]"
            }
        )
        return rawBlocks(hindi).map { block ->
            when (block) {
                is TemplateText -> fill(block)
                is TemplateRule -> block
                is TemplateTable -> block.copy(rows = block.rows.map { row -> row.map { it.copy(text = fill(it.text)) } })
            }
        }
    }

    fun content(hindi: Boolean, values: Map<String, String> = emptyMap()): String =
        node("doc").put("content", JSONArray(blocks(hindi, values).map { block ->
            when (block) {
                is TemplateText -> paragraph(block)
                is TemplateRule -> node("divider").put("attrs", JSONObject().put("color", block.color).put("weight", 2))
                is TemplateTable -> table(block)
            }
        })).toString()

    private fun rawBlocks(hindi: Boolean) = TemplateBody(hindi).apply(body).blocks

    private fun texts(blocks: List<TemplateBlock>): List<TemplateText> = blocks.flatMap { block ->
        when (block) {
            is TemplateText -> listOf(block)
            is TemplateRule -> emptyList()
            is TemplateTable -> block.rows.flatten().map { it.text }
        }
    }

    private fun paragraph(text: TemplateText): JSONObject {
        val attrs = JSONObject().put("textAlign", text.align).put("paragraphSpacing", "${text.after}pt")
        val nodes = JSONArray()
        text.runs().forEach { (run, bold) ->
            run.split('\n').forEachIndexed { index, line ->
                if (index > 0) nodes.put(node("hardBreak"))
                if (line.isNotEmpty()) nodes.put(styled(line, bold || text.bold, text))
            }
        }
        return node("paragraph").put("attrs", attrs).apply { if (nodes.length() > 0) put("content", nodes) }
    }

    private fun styled(line: String, bold: Boolean, text: TemplateText): JSONObject {
        val marks = JSONArray()
        if (bold) marks.put(node("bold"))
        if (text.color != null || text.size != TemplateText.BASE_SIZE) marks.put(
            node("textStyle").put("attrs", JSONObject().apply {
                text.color?.let { put("color", it) }
                if (text.size != TemplateText.BASE_SIZE) put("fontSize", "${text.size}pt")
            })
        )
        return node("text").put("text", line).apply { if (marks.length() > 0) put("marks", marks) }
    }

    private fun table(table: TemplateTable): JSONObject =
        node("table").put("content", JSONArray(table.rows.map { row ->
            node("tableRow").put("content", JSONArray(row.mapIndexed { index, cell ->
                node("tableCell")
                    .put("attrs", JSONObject().apply {
                        put("colspan", 1)
                        put("rowspan", 1)
                        table.widths[index]?.let { put("colwidth", JSONArray().put(it)) }
                        put("borderWidth", if (table.border == null) 0 else if (table.thick) 2 else 1)
                        table.border?.let { put("borderColor", it) }
                        cell.fill?.let { put("backgroundColor", it) }
                    })
                    .put("content", JSONArray().put(paragraph(cell.text)))
            }))
        }))

    private fun node(type: String) = JSONObject().put("type", type)

    companion object {
        // Android's ICU regex parser rejects bare closing braces accepted by desktop Java.
        private val placeholder = Regex("\\{\\{([^}]+)\\}\\}")
    }
}

/** Splits `**bold**` out of a line. */
internal fun TemplateText.runs(): List<Pair<String, Boolean>> =
    text.split("**").mapIndexed { index, part -> part to (index % 2 == 1) }.filter { it.first.isNotEmpty() }

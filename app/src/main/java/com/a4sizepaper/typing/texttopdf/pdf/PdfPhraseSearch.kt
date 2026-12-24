package com.a4sizepaper.typing.texttopdf.pdf

import java.text.Normalizer

/**
 * Finds a phrase in text taken out of a PDF. Such text is often damaged: Hindi vowel signs come out in another
 * place, joined letters go missing and leave a gap, and spaced headings fall apart into single letters. [exact] is
 * tried first; [loose] forgives that damage and is meant for documents where nothing matched exactly.
 */
internal class PdfPhraseSearch(query: String) {
    private val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    private val pattern = words.takeIf { it.isNotEmpty() }
        ?.joinToString("\\s+") { Regex.escape(it) }?.toRegex(RegexOption.IGNORE_CASE)
    private val letters = fold(query).first.replace(" ", "")
    private val hindi = letters.any { it in '\u0900'..'\u097F' }

    fun exact(text: String): List<IntRange> = pattern?.findAll(text)?.map { it.range }?.toList().orEmpty()

    fun loose(text: String): List<IntRange> {
        if (letters.length < 2) return emptyList()
        val (folded, origin) = fold(text)
        val found = mutableListOf<IntRange>()
        var at = 0
        while (at < folded.length) {
            val end = if (folded[at] == letters[0]) match(folded, at + 1, 1, if (hindi) letters.length * 2 / 5 else 0) else -1
            if (end > at) {
                var last = origin[end - 1]
                while (last + 1 < text.length && text[last + 1].category in ignored) last++ // its vowel signs
                found += origin[at]..last
                at = end
            } else at++
        }
        return found
    }

    /** Index after the match, or -1. A gap may stand for up to [missing] lost letters; a lost र leaves no gap at all. */
    private fun match(text: String, from: Int, letter: Int, missing: Int): Int {
        if (letter == letters.length) return from
        if (from >= text.length) return -1
        if (text[from] == letters[letter]) match(text, from + 1, letter + 1, missing).let { if (it >= 0) return it }
        if (text[from] == ' ') for (lost in 0..minOf(missing, letters.length - letter - 1)) {
            match(text, from + 1, letter + lost, missing - lost).let { if (it >= 0) return it }
        }
        if (missing > 0 && letters[letter] == 'र' && letter + 1 < letters.length) return match(text, from, letter + 1, missing - 1)
        return -1
    }

    private companion object {
        /** Lower-case base letters with single spaces between, and where each one came from. */
        fun fold(text: String): Pair<String, IntArray> {
            val out = StringBuilder(text.length)
            val origin = ArrayList<Int>(text.length)
            text.forEachIndexed { index, char ->
                // Letters the file gives no meaning for arrive as control characters.
                if (char.isWhitespace() || char == '\u00A0' || char == '\uFFFD' || char.category in unreadable) {
                    if (out.isNotEmpty() && out.last() != ' ') { out.append(' '); origin += index }
                } else {
                    val parts = if (char.code < 128) char.toString() else Normalizer.normalize(char.toString(), Normalizer.Form.NFKD)
                    for (part in parts) if (part.isLetterOrDigit() || part.category !in ignored && !part.isWhitespace()) {
                        out.append(part.lowercaseChar()); origin += index
                    }
                }
            }
            return out.toString() to origin.toIntArray()
        }

        val unreadable = setOf(CharCategory.CONTROL, CharCategory.PRIVATE_USE, CharCategory.UNASSIGNED)
        val ignored = setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.FORMAT)
    }
}

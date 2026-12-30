package com.theloop.regassist.feature.extraction.domain

/**
 * A value printed after [label], whose label is on [line]: [value] runs from [valueStart] on
 * [valueLine], the same line or the next, up to the next label. It's blank when another label
 * comes straight after, though a [LabelFinder.block] may still start there.
 */
internal data class LabelHit(val label: String, val value: String, val line: Int, val valueLine: Int, val valueStart: Int)

/**
 * Finds the values printed after labels in a document's [lines], ignoring case. [labels] are every
 * label the document's rules have: a value ends where another label starts, as in
 * "Chassis No: ME4… Engine No: JF5…".
 */
internal class LabelFinder(private val lines: List<String>, labels: Collection<String>) {

    private val allLabels = labels.distinct().map(::labelPattern)

    /** Where each of [labels] is found, in the order of [labels], then of the lines. */
    fun find(labels: List<String>): List<LabelHit> = labels.flatMap { label ->
        val pattern = labelPattern(label)
        lines.indices.flatMap { i -> labelEnds(pattern, i).map { end -> hit(label, i, end) } }
    }

    /**
     * The text from [hit]'s value on, across lines until one has [isEnd] or starts with a label,
     * at most [maxLines] lines. Labels within a line don't end it: an address may hold "S/O".
     */
    fun block(hit: LabelHit, maxLines: Int, isEnd: (String) -> Boolean): List<String> {
        val block = mutableListOf(lines[hit.valueLine].substring(hit.valueStart))
        var next = hit.valueLine + 1
        while (!isEnd(block.joinToString(" ")) && block.size < maxLines && next < lines.size && !startsWithLabel(next)) {
            block += lines[next++]
        }
        return block
    }

    private fun hit(label: String, line: Int, labelEnd: Int): LabelHit {
        val start = valueStart(lines[line], labelEnd)
        if (lines[line].substring(start).any(Char::isLetterOrDigit)) return LabelHit(label, valueOn(line, start), line, line, start)
        // Nothing after the label: the value is on the next line, unless that starts with another label.
        val next = line + 1
        if (next >= lines.size) return LabelHit(label, "", line, line, start)
        return LabelHit(label, if (startsWithLabel(next)) "" else valueOn(next, 0), line, next, 0)
    }

    private fun valueOn(line: Int, start: Int): String {
        val text = lines[line]
        val end = allLabels.flatMap { labelStarts(it, line) }.filter { it >= start }.minOrNull() ?: text.length
        return text.substring(start, end).trim().trimEnd(',', ';', '|').trim()
    }

    // Separators between a label and its value, as in "Chassis No.: " or "S/O - ".
    private fun valueStart(text: String, labelEnd: Int): Int {
        var i = labelEnd
        while (i < text.length && (text[i].isWhitespace() || text[i] in SEPARATORS)) i++
        return i
    }

    private fun startsWithLabel(line: Int): Boolean =
        allLabels.any { pattern -> labelStarts(pattern, line).any { lines[line].substring(0, it).none(Char::isLetterOrDigit) } }

    private fun labelStarts(pattern: Regex, line: Int) = accepted(pattern, line).map { it.range.first }

    private fun labelEnds(pattern: Regex, line: Int) = accepted(pattern, line).map { it.range.last + 1 }

    /**
     * Matches that start the line, or follow a value rather than a word: "Name" in "Elector's Name"
     * or "Customer Name" is part of a longer label, but "Engine No" after a chassis number isn't.
     */
    private fun accepted(pattern: Regex, line: Int): List<MatchResult> {
        val text = lines[line]
        return pattern.findAll(text).filter { match ->
            val before = text.substring(0, match.range.first).trimEnd()
            val previousWord = before.substringAfterLast(' ')
            before.none(Char::isLetterOrDigit) || previousWord.any { !it.isLetter() && it !in APOSTROPHES }
        }.toList()
    }

    private companion object {
        const val SEPARATORS = ":.-#=)>|"
        const val APOSTROPHES = "'’"

        /** [label] as a whole phrase, whatever the spacing, and around a slash as in "S / O". */
        fun labelPattern(label: String): Regex {
            val body = label.trim().lowercase().map { c ->
                when {
                    c.isWhitespace() -> "\\s*"
                    c == '/' -> "\\s*/\\s*"
                    c.isLetterOrDigit() -> c.toString()
                    else -> "\\$c"
                }
            }.joinToString("")
            return Regex("(?<![\\p{L}\\p{N}])$body(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
        }
    }
}

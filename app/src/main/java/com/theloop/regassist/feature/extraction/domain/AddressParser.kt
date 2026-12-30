package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.feature.form.domain.Address

/** An address read from a document, and whether a PIN code ended it, which makes its end certain. */
internal data class ParsedAddress(val address: Address, val hasPinCode: Boolean)

/** Splits an address as printed into the form's parts, finding the state among [states]. */
internal class AddressParser(private val states: List<String>, private val parsers: ValueParsers) {

    /**
     * [lines] split into parts at commas, or at line breaks when there are no commas. The PIN code
     * ends the address. Parts labelled as on Aadhaar ("VTC:", "District:") go where they say; the
     * rest fill, from the end, the state, district (only with four or more parts left), city, then
     * the first line and second. A relation such as "S/O Suresh Kumar" is left out.
     */
    fun parse(lines: List<String>): ParsedAddress? {
        val joined = if (lines.any { ',' in it }) lines.joinToString(" ") else lines.joinToString(", ")
        val pin = parsers.pinCode(joined)
        val text = if (pin == null) joined else joined.substring(0, pin.second)
        val labelled = mutableMapOf<String, String>()
        val parts = text.split(',').map { it.trim(' ', '-', '.', ':') }.filter { part ->
            when {
                part.none(Char::isLetterOrDigit) || pinLabel.matches(part) || fuzzyKey(part) == "india" ||
                    relation.containsMatchIn(part) -> false
                else -> {
                    val match = partLabel.matchEntire(part)
                    if (match == null) true else {
                        labelled.putIfAbsent(match.groupValues[1].lowercase(), match.groupValues[2].trim())
                        false
                    }
                }
            }
        }.toMutableList()
        // Post office and landmark lines are still part of the street address.
        listOf("po", "post office", "landmark").forEach { key -> labelled.remove(key)?.let { parts += it } }

        val state = labelled["state"]?.let { canonicalState(it) ?: it } ?: takeState(parts)
        val district = labelled["district"] ?: labelled["dist"] ?: parts.takeLastIf(parts.size >= DISTRICT_MIN_PARTS)
        val city = CITY_LABELS.firstNotNullOfOrNull { labelled[it] } ?: parts.takeLastIf(parts.size >= 2)
        val address = Address(
            line1 = parts.firstOrNull().orEmpty(),
            line2 = parts.drop(1).joinToString(", "),
            city = city.orEmpty(),
            district = district.orEmpty(),
            state = state.orEmpty(),
            pinCode = pin?.first.orEmpty(),
        )
        return if (address.isBlank()) null else ParsedAddress(address, pin != null)
    }

    /** Removes the state from the last part that names one, keeping whatever else that part says. */
    private fun takeState(parts: MutableList<String>): String? {
        for (i in parts.indices.reversed()) {
            val words = words(parts[i])
            val (state, range) = states.firstNotNullOfOrNull { s -> findPhrase(words, fuzzyKey(s))?.let { s to it } } ?: continue
            when {
                range.count() == words.size -> parts.removeAt(i)
                range.last == words.lastIndex -> parts[i] = stripWords(parts[i], range.count())
            }
            return state
        }
        return null
    }

    // A state that ends its part, as in "Pune Maharashtra": that many words go from the end.
    private fun stripWords(part: String, count: Int): String =
        part.trim().split(Regex("\\s+")).dropLast(count).joinToString(" ").trim(' ', '-')

    private fun canonicalState(printed: String): String? = states.firstOrNull { findPhrase(words(printed), fuzzyKey(it)) != null }

    private fun MutableList<String>.takeLastIf(condition: Boolean): String? = if (condition) removeAt(lastIndex) else null

    private companion object {
        const val DISTRICT_MIN_PARTS = 4
        val CITY_LABELS = listOf("vtc", "city", "town", "village")
        val partLabel = Regex(
            "(?i)(vtc|city|town|village|district|dist|state|po|post office|landmark|sub district)\\s*[:.-]\\s*(.+)",
        )
        val pinLabel = Regex("(?i)pin\\s*(?:code)?|pincode")
        val relation = Regex("(?i)^(?:[swdc]\\s*/\\s*o|son of|wife of|daughter of|care of)(?![a-z])")
    }
}

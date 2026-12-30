package com.theloop.regassist.feature.extraction.domain

private val nonAlphanumeric = Regex("[^a-z0-9]+")

/** Lowercase letters and digits in single-spaced words: what's compared when matching text. */
internal fun fuzzyKey(text: String): String = text.lowercase().replace(nonAlphanumeric, " ").trim()

/** How alike [a] and [b] are, from 0 to 1: one less their edit distance over the longer one's length. */
internal fun similarity(a: String, b: String): Double {
    val longer = maxOf(a.length, b.length)
    return if (longer == 0) 1.0 else 1.0 - editDistance(a, b).toDouble() / longer
}

/**
 * Where [name]'s words appear in a row in [words], both from [fuzzyKey], as the range of [words]
 * they take; null if they don't. A long word may have one OCR slip, as in "Maharastra".
 */
internal fun findPhrase(words: List<String>, name: String): IntRange? {
    val wanted = name.split(' ').filter(String::isNotEmpty)
    if (wanted.isEmpty()) return null
    return (0..words.size - wanted.size).firstOrNull { start ->
        wanted.indices.all { i -> sameWord(words[start + i], wanted[i]) }
    }?.let { it until it + wanted.size }
}

internal fun words(text: String): List<String> = fuzzyKey(text).split(' ').filter(String::isNotEmpty)

private fun sameWord(a: String, b: String) =
    a == b || (b.length >= SLIP_MIN_LENGTH && similarity(a, b) >= SLIP_SIMILARITY)

private const val SLIP_MIN_LENGTH = 6
private const val SLIP_SIMILARITY = 0.8

private fun editDistance(a: String, b: String): Int {
    var previous = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val current = IntArray(b.length + 1)
        current[0] = i
        for (j in 1..b.length) {
            val substitution = previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
            current[j] = minOf(previous[j] + 1, current[j - 1] + 1, substitution)
        }
        previous = current
    }
    return previous[b.length]
}

package com.theloop.regassist.feature.documents.domain

import com.theloop.regassist.core.config.DetectionRule
import com.theloop.regassist.core.config.DocumentRule

/** How sure a detection is: high when it found more clues than it needed. */
enum class DetectionConfidence { High, Medium }

/** A stored type (see [DocumentTypes]) and how sure it is; no confidence for [DocumentTypes.OTHER]. */
data class Classification(val type: String, val confidence: DetectionConfidence?)

/**
 * Recognises a document from its text using the config's [detection] rules. Each keyword found and
 * each pattern that matches counts once; the type with the most, among those reaching their
 * minMatches, wins. A tie, or nothing reaching minMatches, is [DocumentTypes.OTHER].
 *
 * A rule for a subtype (Aadhaar) gives its document's type with the subtype ("AddressProof:Aadhaar").
 */
class DocumentClassifier(detection: Map<String, DetectionRule>, documents: List<DocumentRule>) {

    private val clues: List<Clues> = detection.map { (key, rule) ->
        val parent = documents.firstOrNull { key in it.subtypes }
        Clues(
            type = parent?.let { DocumentTypes.subtype(it.type, key) } ?: key,
            keywords = rule.keywords.map(::normalise),
            // The text is lowercased, and patterns are written for upper case.
            patterns = rule.patterns.map { Regex(it, RegexOption.IGNORE_CASE) },
            minMatches = rule.minMatches,
        )
    }

    fun classify(text: String): Classification {
        val normalised = normalise(text)
        val matched = clues.map { it to it.score(normalised) }.filter { (clues, score) -> score >= clues.minMatches }
        val best = matched.maxOfOrNull { it.second } ?: return UNRECOGNISED
        val (winner, score) = matched.singleOrNull { it.second == best } ?: return UNRECOGNISED
        val confidence = if (score >= winner.minMatches + 1) DetectionConfidence.High else DetectionConfidence.Medium
        return Classification(winner.type, confidence)
    }

    private class Clues(val type: String, val keywords: List<String>, val patterns: List<Regex>, val minMatches: Int) {
        fun score(text: String): Int = keywords.count { it in text } + patterns.count { it.containsMatchIn(text) }
    }

    private companion object {
        val UNRECOGNISED = Classification(DocumentTypes.OTHER, null)
        val whitespace = Regex("\\s+")

        fun normalise(text: String) = text.lowercase().replace(whitespace, " ").trim()
    }
}

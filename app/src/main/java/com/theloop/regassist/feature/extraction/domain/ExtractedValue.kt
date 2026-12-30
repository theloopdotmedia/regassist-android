package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.feature.form.domain.Form20Field

/** How sure an extracted value is; best first. */
enum class ExtractionConfidence {
    /** Found after a label and read as a valid value of the field's kind: a VIN, a date, a catalog model. */
    High,

    /** Only one of those: free text after a label, or a valid value found without one. */
    Medium,

    /** Found, but it fails the form's validation. Kept to show, never filled in or compared. */
    Low,
}

/**
 * A value for [field] read from the document [documentId], written as
 * [com.theloop.regassist.feature.form.domain.value] writes it.
 */
data class ExtractedValue(
    val field: Form20Field,
    val value: String,
    val documentId: Long,
    val confidence: ExtractionConfidence,
)

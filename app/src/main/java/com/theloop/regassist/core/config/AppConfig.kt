package com.theloop.regassist.core.config

import com.theloop.regassist.feature.extraction.domain.ExtractionRules
import com.theloop.regassist.feature.form.data.VehicleCatalog
import com.theloop.regassist.feature.form.domain.Form20Layout
import java.time.LocalDate
import kotlinx.serialization.Serializable

/**
 * Form and document rules that can change without a new APK: bundled as assets/config.json and
 * updated from [com.theloop.regassist.BuildConfig.CONFIG_URL]. Read it through [ConfigRepository].
 */
data class AppConfig(
    /** The config release, such as 2027.01.1; a download is only used when this is newer. */
    val version: String,
    val publishedAt: LocalDate,
    val form20: Form20Layout,
    /** The documents an application needs. */
    val documents: List<DocumentRule>,
    /** How to recognise each document type and address-proof subtype from its scanned text. */
    val detection: Map<String, DetectionRule>,
    /** How to read Form 20 values from each document type; none when the config has no rules. */
    val extraction: ExtractionRules,
    val catalog: VehicleCatalog,
)

@Serializable
data class DocumentRule(
    val type: String,
    val label: String,
    val required: Boolean,
    /** The kinds of document accepted for this one, such as Aadhaar for proof of address. */
    val subtypes: List<String> = emptyList(),
    /** How each subtype is shown, such as "Voter ID"; a subtype left out is shown as written. */
    val subtypeLabels: Map<String, String> = emptyMap(),
) {
    fun subtypeLabel(subtype: String): String = subtypeLabels[subtype] ?: subtype
}

/** A document matches when at least [minMatches] of its [keywords] and regex [patterns] are found. */
@Serializable
data class DetectionRule(
    val keywords: List<String> = emptyList(),
    val patterns: List<String> = emptyList(),
    val minMatches: Int = 1,
)

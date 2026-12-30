package com.theloop.regassist.feature.documents.domain

import com.theloop.regassist.core.config.DocumentRule

/** A required document and whether one of its type has been added. */
data class ChecklistItem(val type: String, val label: String, val isPresent: Boolean)

/**
 * The required documents from [rules], each ticked once a document detected as that type, or as
 * one of its subtypes ("AddressProof:Aadhaar" for proof of address), is among [detectedTypes].
 */
fun documentChecklist(rules: List<DocumentRule>, detectedTypes: Collection<String?>): List<ChecklistItem> {
    val present = detectedTypes.filterNotNull().map(DocumentTypes::ruleType).toSet()
    return rules.filter { it.required }.map { rule ->
        ChecklistItem(type = rule.type, label = rule.label, isPresent = rule.type in present)
    }
}

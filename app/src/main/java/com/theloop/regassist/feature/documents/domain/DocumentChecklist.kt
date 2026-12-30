package com.theloop.regassist.feature.documents.domain

import com.theloop.regassist.core.config.DocumentRule

/** A required document and whether one of its type has been added. */
data class ChecklistItem(val type: String, val label: String, val isPresent: Boolean)

/**
 * The required documents from [rules], each ticked once a document detected as that type, or as
 * one of its subtypes (Aadhaar for proof of address), is among [detectedTypes].
 */
fun documentChecklist(rules: List<DocumentRule>, detectedTypes: Collection<String?>): List<ChecklistItem> =
    rules.filter { it.required }.map { rule ->
        ChecklistItem(
            type = rule.type,
            label = rule.label,
            isPresent = detectedTypes.any { it == rule.type || it in rule.subtypes },
        )
    }

package com.theloop.regassist.feature.documents.domain

import com.theloop.regassist.core.config.DocumentRule

/**
 * How a document's type is stored: a [DocumentRule.type] such as "Invoice", "Type:Subtype" for a
 * subtype such as "AddressProof:Aadhaar", or [OTHER] when it's none of them.
 */
object DocumentTypes {
    const val OTHER = "Other"

    private const val SEPARATOR = ':'

    fun subtype(type: String, subtype: String): String = "$type$SEPARATOR$subtype"

    /** The [DocumentRule.type] a stored [value] counts towards. */
    fun ruleType(value: String): String = value.substringBefore(SEPARATOR)

    /** The subtype in a stored [value], such as "Aadhaar"; null when it has none. */
    fun subtypeOf(value: String): String? = value.substringAfter(SEPARATOR, "").ifEmpty { null }
}

/** A type the user can choose for a document, with its label from the config. */
data class TypeOption(val value: String, val label: String)

/** Every type and subtype in [rules], in config order: "Proof of address · Aadhaar" for a subtype. */
fun typeOptions(rules: List<DocumentRule>): List<TypeOption> = rules.flatMap { rule ->
    if (rule.subtypes.isEmpty()) {
        listOf(TypeOption(rule.type, rule.label))
    } else {
        rule.subtypes.map { TypeOption(DocumentTypes.subtype(rule.type, it), "${rule.label} · ${rule.subtypeLabel(it)}") }
    }
}

/**
 * The label of a stored type [value]; null for none or [DocumentTypes.OTHER]. A type the config no
 * longer has is shown as stored.
 */
fun typeLabel(rules: List<DocumentRule>, value: String?): String? {
    if (value == null || value == DocumentTypes.OTHER) return null
    return typeOptions(rules).firstOrNull { it.value == value }?.label ?: value
}

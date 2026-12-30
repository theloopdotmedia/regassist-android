package com.theloop.regassist.core.config

import com.theloop.regassist.feature.form.data.VehicleCatalog
import com.theloop.regassist.feature.form.domain.FieldSpec
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.Form20Layout
import com.theloop.regassist.feature.form.domain.FormSection
import com.theloop.regassist.feature.form.domain.FormStep
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.regex.PatternSyntaxException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A config the app can't use; the reason is in the message. */
open class InvalidConfigException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** A config written for a schema this version of the app doesn't understand. */
class UnsupportedSchemaException(schemaVersion: Int?) :
    InvalidConfigException("Unsupported schemaVersion $schemaVersion; this app reads ${ConfigParser.SCHEMA_VERSION}")

/** [config], plus the field keys it ignored because this version of the app doesn't know them. */
data class ParsedConfig(val config: AppConfig, val ignoredKeys: List<String>)

object ConfigParser {

    const val SCHEMA_VERSION = 1

    // A newer config of the same schema may add properties; older apps skip them.
    private val json = Json { ignoreUnknownKeys = true }

    private val fieldsByKey = Form20Field.entries.associateBy { it.key }

    private val versionPattern = Regex("[0-9]{1,9}(\\.[0-9]{1,9})*")

    /**
     * Parses and checks a whole config. Unknown field keys are skipped and reported; anything else
     * wrong, including a field this app collects that the config leaves out, throws
     * [InvalidConfigException], so a bad config is never half used.
     */
    fun parse(text: String): ParsedConfig {
        val root = try {
            json.parseToJsonElement(text).jsonObject
        } catch (e: IllegalArgumentException) {
            // SerializationException is one of these, as is a top level that isn't an object.
            throw InvalidConfigException("Not a JSON object", e)
        }
        // Checked first: a config for another schema may not decode at all.
        val schemaVersion = root["schemaVersion"]?.jsonPrimitive?.intOrNull
        if (schemaVersion != SCHEMA_VERSION) throw UnsupportedSchemaException(schemaVersion)

        val raw = try {
            json.decodeFromJsonElement(RawConfig.serializer(), root)
        } catch (e: SerializationException) {
            throw InvalidConfigException("Doesn't match schema $SCHEMA_VERSION: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            throw InvalidConfigException("Doesn't match schema $SCHEMA_VERSION: ${e.message}", e)
        }
        ensure(versionPattern.matches(raw.version)) { "version \"${raw.version}\" isn't numbers separated by dots" }
        val publishedAt = try {
            LocalDate.parse(raw.publishedAt)
        } catch (e: DateTimeParseException) {
            throw InvalidConfigException("publishedAt \"${raw.publishedAt}\" isn't a YYYY-MM-DD date", e)
        }
        raw.detection.forEach { (type, rule) -> checkDetection(type, rule) }

        val ignoredKeys = mutableListOf<String>()
        val layout = Form20Layout(raw.form20.title, raw.form20.sections.mapNotNull { it.toSection(ignoredKeys) })
        checkLayout(layout)

        val config = AppConfig(raw.version, publishedAt, layout, raw.documents, raw.detection, raw.catalog)
        return ParsedConfig(config, ignoredKeys)
    }

    private fun RawSection.toSection(ignoredKeys: MutableList<String>): FormSection? {
        val specs = fields.mapNotNull { raw ->
            val field = fieldsByKey[raw.key] ?: return@mapNotNull null.also { ignoredKeys += raw.key }
            ensure(raw.label.isNotBlank()) { "Field ${raw.key} has no label" }
            FieldSpec(field, raw.item?.takeIf(String::isNotBlank), raw.label, raw.required)
        }
        // A section of only unknown fields would be an empty step.
        return if (specs.isEmpty()) null else FormSection(key, label, specs)
    }

    private fun checkLayout(layout: Form20Layout) {
        val keys = layout.sections.map { it.key }
        ensure(keys.size == keys.toSet().size) { "Section keys repeat: $keys" }
        ensure(FormStep.Review.key !in keys) { "\"${FormStep.Review.key}\" is reserved for the last step" }
        layout.sections.forEach { ensure(it.label.isNotBlank()) { "Section ${it.key} has no label" } }
        val fields = layout.fields.map { it.field }
        val repeated = fields.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        ensure(repeated.isEmpty()) { "Fields listed more than once: ${repeated.map { it.key }}" }
        // Every field must be somewhere, or the user couldn't fill it in.
        val missing = Form20Field.entries - fields.toSet()
        ensure(missing.isEmpty()) { "Fields missing: ${missing.map { it.key }}" }
    }

    private fun checkDetection(type: String, rule: DetectionRule) {
        rule.patterns.forEach { pattern ->
            try {
                Regex(pattern)
            } catch (e: PatternSyntaxException) {
                throw InvalidConfigException("Detection pattern for $type isn't a valid regex: $pattern", e)
            }
        }
        val clues = rule.keywords.size + rule.patterns.size
        ensure(rule.minMatches in 1..clues) { "Detection for $type needs minMatches between 1 and $clues" }
    }

    private inline fun ensure(condition: Boolean, message: () -> String) {
        if (!condition) throw InvalidConfigException(message())
    }
}

/** Compares config versions such as 2027.01.1 number by number, so 2027.10.1 is after 2027.9.1. */
fun compareVersions(a: String, b: String): Int {
    val x = a.split('.').map(String::toLong)
    val y = b.split('.').map(String::toLong)
    for (i in 0 until maxOf(x.size, y.size)) {
        val order = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
        if (order != 0) return order
    }
    return 0
}

// The file as written; field keys are resolved to Form20Field after decoding.
@Serializable
private class RawConfig(
    val version: String,
    val publishedAt: String,
    val form20: RawForm,
    val documents: List<DocumentRule>,
    val detection: Map<String, DetectionRule>,
    val catalog: VehicleCatalog,
)

@Serializable
private class RawForm(val title: String, val sections: List<RawSection>)

@Serializable
private class RawSection(val key: String, val label: String, val fields: List<RawField>)

@Serializable
private class RawField(val key: String, val item: String? = null, val label: String, val required: Boolean)

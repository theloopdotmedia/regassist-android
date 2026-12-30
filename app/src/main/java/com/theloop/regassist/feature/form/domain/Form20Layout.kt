package com.theloop.regassist.feature.form.domain

/**
 * How Form 20 is laid out, from the config: its sections in order, each a wizard step and a
 * Review card, with every [Form20Field] in exactly one of them.
 */
data class Form20Layout(val title: String, val sections: List<FormSection>) {

    val fields: List<FieldSpec> = sections.flatMap { it.fields }

    /** Fields the config marks required: they must be filled in whenever they apply. */
    val requiredFields: Set<Form20Field> = fields.filter { it.required }.mapTo(mutableSetOf()) { it.field }

    /** Every section in order, then Review. */
    val steps: List<FormStep> = sections.map { FormStep(it.key) } + FormStep.Review

    private val specs = fields.associateBy { it.field }

    fun spec(field: Form20Field): FieldSpec = specs.getValue(field)

    fun section(step: FormStep): FormSection? = sections.firstOrNull { it.key == step.key }

    /** The fields [step] collects, in order; none for Review. */
    fun fields(step: FormStep): List<Form20Field> = section(step)?.fields.orEmpty().map { it.field }

    fun stepOf(field: Form20Field): FormStep = FormStep(sections.first { section -> section.fields.any { it.field == field } }.key)

    /**
     * The step stored as [key], ignoring case so drafts saved under the old step names
     * ("FinanceInsurance") still match. A step the config no longer has opens the first one.
     */
    fun stepFor(key: String): FormStep = steps.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: steps.first()
}

data class FormSection(val key: String, val label: String, val fields: List<FieldSpec>)

/** One field as the config describes it. [item] is the official item number, null for values the form doesn't number. */
data class FieldSpec(val field: Form20Field, val item: String?, val label: String, val required: Boolean)

/**
 * The form's yes/no questions, each shown just before the first of the fields it [gates] in a
 * section, wherever the config puts them.
 */
enum class FormSwitch(val gates: Set<Form20Field>) {
    TemporarySameAsPermanent(AddressKind.Temporary.fields.values.toSet()),
    BornOutsideIndia(setOf(Form20Field.MigratedOn)),
    InsuranceExempted(InsuranceCoverFields + Form20Field.ExemptionOrderReference),
    ;

    companion object {
        /** The switch to show just before [field] in a list of [fields], if any. */
        fun before(field: Form20Field, fields: List<Form20Field>): FormSwitch? =
            entries.firstOrNull { switch -> fields.firstOrNull { it in switch.gates } == field }
    }
}

fun Form20.isOn(switch: FormSwitch): Boolean = when (switch) {
    FormSwitch.TemporarySameAsPermanent -> owner.temporarySameAsPermanent
    FormSwitch.BornOutsideIndia -> owner.bornOutsideIndia
    FormSwitch.InsuranceExempted -> insurance.exempted
}

/** Orders official item numbers as on the printed form: 4, 4A, 5, 5(A), 10. */
val ItemOrder: Comparator<String> =
    compareBy<String> { it.takeWhile(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE }
        .thenBy { it.dropWhile(Char::isDigit).filter(Char::isLetterOrDigit) }

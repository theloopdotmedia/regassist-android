package com.theloop.regassist.feature.form.domain

import java.time.LocalDate
import java.time.format.DateTimeParseException

private val Blank = Form20()

/**
 * [field]'s value as one string, to compare forms field by field and to store values read from
 * documents: text as typed, dates as yyyy-MM-dd, options by name. Null when empty.
 */
fun Form20.value(field: Form20Field): String? {
    val value = when (field) {
        in DateFields -> date(field)?.toString()
        Form20Field.RelationType -> owner.relationType?.name
        Form20Field.OwnershipType -> owner.ownershipType.name
        Form20Field.VehicleClass -> vehicle.vehicleClass?.name
        Form20Field.VehicleStatus -> vehicle.vehicleStatus.name
        Form20Field.BodyType -> vehicle.bodyType?.name
        Form20Field.FuelType -> vehicle.fuelType?.name
        Form20Field.FinanceType -> finance.type.name
        else -> text(field)
    }
    return value?.ifEmpty { null }
}

/**
 * [this] with [field] set to [value], written as [Form20.value] gives it, or to a blank form's
 * value when [value] is null. Null if [value] isn't a valid date or option for [field].
 */
fun Form20.withValue(field: Form20Field, value: String?): Form20? = when (field) {
    in DateFields -> if (value == null) withDate(field, null) else value.toDate()?.let { withDate(field, it) }
    Form20Field.RelationType -> option<RelationType>(value) { copy(owner = owner.copy(relationType = it)) }
    Form20Field.OwnershipType -> option<OwnershipType>(value) {
        copy(owner = owner.copy(ownershipType = it ?: Blank.owner.ownershipType))
    }
    Form20Field.VehicleClass -> option<VehicleClass>(value) { copy(vehicle = vehicle.copy(vehicleClass = it)) }
    Form20Field.VehicleStatus -> option<VehicleStatus>(value) {
        copy(vehicle = vehicle.copy(vehicleStatus = it ?: Blank.vehicle.vehicleStatus))
    }
    Form20Field.BodyType -> option<BodyType>(value) { copy(vehicle = vehicle.copy(bodyType = it)) }
    Form20Field.FuelType -> option<FuelType>(value) { copy(vehicle = vehicle.copy(fuelType = it)) }
    Form20Field.FinanceType -> option<FinanceType>(value) { copy(finance = finance.copy(type = it ?: Blank.finance.type)) }
    else -> withText(field, value ?: Blank.text(field))
}

/** The fields whose values differ between [this] and [other]. */
fun Form20.changedFields(other: Form20): Set<Form20Field> =
    Form20Field.entries.filterTo(mutableSetOf()) { value(it) != other.value(it) }

/** [this] with [source]'s values for [fields]. */
fun Form20.withValuesFrom(source: Form20, fields: Iterable<Form20Field>): Form20 =
    fields.fold(this) { form, field -> checkNotNull(form.withValue(field, source.value(field))) }

private inline fun <reified E : Enum<E>> option(value: String?, set: (E?) -> Form20): Form20? {
    if (value == null) return set(null)
    return enumValues<E>().firstOrNull { it.name == value }?.let(set)
}

private fun String.toDate(): LocalDate? = try {
    LocalDate.parse(this)
} catch (_: DateTimeParseException) {
    null
}

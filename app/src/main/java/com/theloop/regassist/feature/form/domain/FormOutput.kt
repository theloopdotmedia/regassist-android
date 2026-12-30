package com.theloop.regassist.feature.form.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * The order fields are entered in Vahan 4.0 at the dealer point: chassis and engine numbers first,
 * since they fetch the vehicle's homologation details, then everything else in the config's order.
 * Adjust here if the portal changes.
 */
fun Form20Layout.vahanEntryOrder(): List<Form20Field> {
    val first = listOf(Form20Field.ChassisNumber, Form20Field.EngineOrMotorNumber)
    return first + (fields.map { it.field } - first.toSet())
}

// Day first, as on Indian forms and in Vahan.
val OutputDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * [field]'s value as plain text for printing or pasting into Vahan, normalized as it's saved.
 * Options use the form's own wording. Null when the field is empty or doesn't apply, such as
 * cubic capacity for an electric vehicle. The age is worked out from the date of birth on [today].
 */
fun Form20.outputValue(field: Form20Field, today: LocalDate = LocalDate.now()): String? {
    val f = normalized()
    return if (f.applies(field)) f.printedValue(field, today) else null
}

/** [outputValue] for a form that's already normalized, whether or not [field] applies. */
internal fun Form20.printedValue(field: Form20Field, today: LocalDate): String? {
    val value = when (field) {
        in DateFields -> date(field)?.format(OutputDateFormat)
        Form20Field.Age -> owner.ageOn(today)?.toString()
        Form20Field.RelationType -> owner.relationType?.printed
        Form20Field.OwnershipType -> owner.ownershipType.let { "${it.code}. ${it.printed}" }
        Form20Field.VehicleClass -> vehicle.vehicleClass?.printed
        Form20Field.VehicleStatus -> vehicle.vehicleStatus.printed
        Form20Field.BodyType -> vehicle.bodyType?.name
        Form20Field.FuelType -> vehicle.fuelType?.name
        Form20Field.FinanceType -> finance.type.printed
        else -> text(field)
    }
    return value?.ifBlank { null }
}

/** The text typed into [field], as it is; maker, model and variant are picked but stored as text. */
fun Form20.text(field: Form20Field): String {
    field.addressPart()?.let { (kind, part) -> return address(kind)[part] }
    return when (field) {
        Form20Field.FullName -> owner.fullName
        Form20Field.RelationName -> owner.relationName
        Form20Field.Age -> owner.age
        Form20Field.DurationOfStay -> owner.durationOfStay
        Form20Field.Mobile -> owner.mobile
        Form20Field.Pan -> owner.pan
        Form20Field.PlaceOfBirth -> owner.placeOfBirth
        Form20Field.NomineeName -> owner.nomineeName
        Form20Field.NomineeRelationship -> owner.nomineeRelationship
        Form20Field.InvoiceNumber -> purchase.invoiceNumber
        Form20Field.VehicleType -> vehicle.vehicleType
        Form20Field.Maker -> vehicle.maker
        Form20Field.Model -> vehicle.model
        Form20Field.Variant -> vehicle.variant
        Form20Field.MonthYearOfManufacture -> vehicle.monthYearOfManufacture
        Form20Field.Cylinders -> vehicle.cylinders
        Form20Field.Horsepower -> vehicle.horsepower
        Form20Field.CubicCapacity -> vehicle.cubicCapacity
        Form20Field.MakersClassificationOrWheelbase -> vehicle.makersClassificationOrWheelbase
        Form20Field.ChassisNumber -> vehicle.chassisNumber
        Form20Field.EngineOrMotorNumber -> vehicle.engineOrMotorNumber
        Form20Field.SeatingCapacity -> vehicle.seatingCapacity
        Form20Field.UnladenWeight -> vehicle.unladenWeight
        Form20Field.PreviousRegistration -> vehicle.previousRegistration
        Form20Field.Colour -> vehicle.colour
        Form20Field.InsuranceNumber -> insurance.certificateOrCoverNoteNumber
        Form20Field.InsuranceCompany -> insurance.companyName
        Form20Field.ExemptionOrderReference -> insurance.exemptionOrderReference
        Form20Field.FeePaid -> fee.feePaid
        Form20Field.FinancierName -> finance.financierName
        else -> error("$field is picked, not typed")
    }
}

fun Form20.withText(field: Form20Field, value: String): Form20 {
    field.addressPart()?.let { (kind, part) -> return withAddress(kind, address(kind).with(part, value)) }
    return when (field) {
        Form20Field.FullName -> copy(owner = owner.copy(fullName = value))
        Form20Field.RelationName -> copy(owner = owner.copy(relationName = value))
        Form20Field.Age -> copy(owner = owner.copy(age = value))
        Form20Field.DurationOfStay -> copy(owner = owner.copy(durationOfStay = value))
        Form20Field.Mobile -> copy(owner = owner.copy(mobile = value))
        Form20Field.Pan -> copy(owner = owner.copy(pan = value))
        Form20Field.PlaceOfBirth -> copy(owner = owner.copy(placeOfBirth = value))
        Form20Field.NomineeName -> copy(owner = owner.copy(nomineeName = value))
        Form20Field.NomineeRelationship -> copy(owner = owner.copy(nomineeRelationship = value))
        Form20Field.InvoiceNumber -> copy(purchase = purchase.copy(invoiceNumber = value))
        Form20Field.VehicleType -> copy(vehicle = vehicle.copy(vehicleType = value))
        Form20Field.Maker -> copy(vehicle = vehicle.copy(maker = value))
        Form20Field.Model -> copy(vehicle = vehicle.copy(model = value))
        Form20Field.Variant -> copy(vehicle = vehicle.copy(variant = value))
        Form20Field.MonthYearOfManufacture -> copy(vehicle = vehicle.copy(monthYearOfManufacture = value))
        Form20Field.Cylinders -> copy(vehicle = vehicle.copy(cylinders = value))
        Form20Field.Horsepower -> copy(vehicle = vehicle.copy(horsepower = value))
        Form20Field.CubicCapacity -> copy(vehicle = vehicle.copy(cubicCapacity = value))
        Form20Field.MakersClassificationOrWheelbase -> copy(vehicle = vehicle.copy(makersClassificationOrWheelbase = value))
        Form20Field.ChassisNumber -> copy(vehicle = vehicle.copy(chassisNumber = value))
        Form20Field.EngineOrMotorNumber -> copy(vehicle = vehicle.copy(engineOrMotorNumber = value))
        Form20Field.SeatingCapacity -> copy(vehicle = vehicle.copy(seatingCapacity = value))
        Form20Field.UnladenWeight -> copy(vehicle = vehicle.copy(unladenWeight = value))
        Form20Field.PreviousRegistration -> copy(vehicle = vehicle.copy(previousRegistration = value))
        Form20Field.Colour -> copy(vehicle = vehicle.copy(colour = value))
        Form20Field.InsuranceNumber -> copy(insurance = insurance.copy(certificateOrCoverNoteNumber = value))
        Form20Field.InsuranceCompany -> copy(insurance = insurance.copy(companyName = value))
        Form20Field.ExemptionOrderReference -> copy(insurance = insurance.copy(exemptionOrderReference = value))
        Form20Field.FeePaid -> copy(fee = fee.copy(feePaid = value))
        Form20Field.FinancierName -> copy(finance = finance.copy(financierName = value))
        else -> error("$field is picked, not typed")
    }
}

fun Form20.date(field: Form20Field): LocalDate? = when (field) {
    Form20Field.DateOfBirth -> owner.dateOfBirth
    Form20Field.MigratedOn -> owner.migratedOn
    Form20Field.InvoiceDate -> purchase.invoiceDate
    Form20Field.InsuranceDate -> insurance.date
    Form20Field.InsuranceValidFrom -> insurance.validFrom
    Form20Field.InsuranceValidTo -> insurance.validTo
    Form20Field.FeeDate -> fee.feeDate
    else -> error("$field is not a date")
}

fun Form20.withDate(field: Form20Field, date: LocalDate?): Form20 = when (field) {
    Form20Field.DateOfBirth -> copy(owner = owner.copy(dateOfBirth = date))
    Form20Field.MigratedOn -> copy(owner = owner.copy(migratedOn = date))
    Form20Field.InvoiceDate -> copy(purchase = purchase.copy(invoiceDate = date))
    Form20Field.InsuranceDate -> copy(insurance = insurance.copy(date = date))
    Form20Field.InsuranceValidFrom -> copy(insurance = insurance.copy(validFrom = date))
    Form20Field.InsuranceValidTo -> copy(insurance = insurance.copy(validTo = date))
    Form20Field.FeeDate -> copy(fee = fee.copy(feeDate = date))
    else -> error("$field is not a date")
}

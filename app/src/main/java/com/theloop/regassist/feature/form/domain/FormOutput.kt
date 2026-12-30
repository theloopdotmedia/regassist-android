package com.theloop.regassist.feature.form.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * The order fields are entered in Vahan 4.0 at the dealer point: chassis and engine numbers first,
 * since they fetch the vehicle's homologation details, then everything else in the form's order.
 * Adjust here if the portal changes.
 */
val VahanEntryOrder: List<Form20Field> =
    listOf(Form20Field.ChassisNumber, Form20Field.EngineOrMotorNumber).let { first ->
        first + (Form20Field.entries - first.toSet())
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
    if (!f.applies(field)) return null
    field.addressPart()?.let { (kind, part) -> return f.address(kind)[part].ifBlank { null } }
    val value = when (field) {
        Form20Field.FullName -> f.owner.fullName
        Form20Field.RelationType -> f.owner.relationType?.printed
        Form20Field.RelationName -> f.owner.relationName
        Form20Field.DateOfBirth -> f.owner.dateOfBirth?.format(OutputDateFormat)
        Form20Field.Age -> f.owner.ageOn(today)?.toString()
        Form20Field.OwnershipType -> f.owner.ownershipType.let { "${it.code}. ${it.printed}" }
        Form20Field.DurationOfStay -> f.owner.durationOfStay
        Form20Field.Mobile -> f.owner.mobile
        Form20Field.Pan -> f.owner.pan
        Form20Field.PlaceOfBirth -> f.owner.placeOfBirth
        Form20Field.MigratedOn -> f.owner.migratedOn?.format(OutputDateFormat)
        Form20Field.NomineeName -> f.owner.nomineeName
        Form20Field.NomineeRelationship -> f.owner.nomineeRelationship
        Form20Field.InvoiceNumber -> f.purchase.invoiceNumber
        Form20Field.InvoiceDate -> f.purchase.invoiceDate?.format(OutputDateFormat)
        Form20Field.VehicleClass -> f.vehicle.vehicleClass?.printed
        Form20Field.VehicleStatus -> f.vehicle.vehicleStatus.printed
        Form20Field.BodyType -> f.vehicle.bodyType?.name
        Form20Field.VehicleType -> f.vehicle.vehicleType
        Form20Field.Maker -> f.vehicle.maker
        Form20Field.Model -> f.vehicle.model
        Form20Field.Variant -> f.vehicle.variant
        Form20Field.MonthYearOfManufacture -> f.vehicle.monthYearOfManufacture
        Form20Field.Cylinders -> f.vehicle.cylinders
        Form20Field.Horsepower -> f.vehicle.horsepower
        Form20Field.CubicCapacity -> f.vehicle.cubicCapacity
        Form20Field.MakersClassificationOrWheelbase -> f.vehicle.makersClassificationOrWheelbase
        Form20Field.ChassisNumber -> f.vehicle.chassisNumber
        Form20Field.EngineOrMotorNumber -> f.vehicle.engineOrMotorNumber
        Form20Field.SeatingCapacity -> f.vehicle.seatingCapacity
        Form20Field.FuelType -> f.vehicle.fuelType?.name
        Form20Field.UnladenWeight -> f.vehicle.unladenWeight
        Form20Field.PreviousRegistration -> f.vehicle.previousRegistration
        Form20Field.Colour -> f.vehicle.colour
        Form20Field.InsuranceNumber -> f.insurance.certificateOrCoverNoteNumber
        Form20Field.InsuranceDate -> f.insurance.date?.format(OutputDateFormat)
        Form20Field.InsuranceCompany -> f.insurance.companyName
        Form20Field.InsuranceValidFrom -> f.insurance.validFrom?.format(OutputDateFormat)
        Form20Field.InsuranceValidTo -> f.insurance.validTo?.format(OutputDateFormat)
        Form20Field.ExemptionOrderReference -> f.insurance.exemptionOrderReference
        Form20Field.FeePaid -> f.fee.feePaid
        Form20Field.FeeDate -> f.fee.feeDate?.format(OutputDateFormat)
        Form20Field.FinanceType -> f.finance.type.printed
        Form20Field.FinancierName -> f.finance.financierName
        // Address parts returned above.
        else -> error("$field has no value of its own")
    }
    return value?.ifBlank { null }
}

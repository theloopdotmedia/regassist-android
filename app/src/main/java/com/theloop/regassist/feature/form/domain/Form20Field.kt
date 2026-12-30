package com.theloop.regassist.feature.form.domain

/**
 * Every value the app collects for Form 20. Item numbers, labels, order and whether each is
 * required come from the config (see [Form20Layout]), which names fields by [key].
 */
enum class Form20Field {
    FullName,
    RelationType,
    RelationName,
    DateOfBirth,
    Age,
    PermanentLine1,
    PermanentLine2,
    PermanentCity,
    PermanentDistrict,
    PermanentState,
    PermanentPinCode,
    TemporaryLine1,
    TemporaryLine2,
    TemporaryCity,
    TemporaryDistrict,
    TemporaryState,
    TemporaryPinCode,
    OwnershipType,
    DurationOfStay,
    Mobile,
    Pan,
    PlaceOfBirth,
    MigratedOn,
    NomineeName,
    NomineeRelationship,
    InvoiceNumber,
    InvoiceDate,
    VehicleClass,
    VehicleStatus,
    BodyType,
    VehicleType,
    Maker,
    Model,
    Variant,
    MonthYearOfManufacture,
    Cylinders,
    Horsepower,
    CubicCapacity,
    MakersClassificationOrWheelbase,
    ChassisNumber,
    EngineOrMotorNumber,
    SeatingCapacity,
    FuelType,
    UnladenWeight,
    PreviousRegistration,
    Colour,
    InsuranceNumber,
    InsuranceDate,
    InsuranceCompany,
    InsuranceValidFrom,
    InsuranceValidTo,
    ExemptionOrderReference,
    FeePaid,
    FeeDate,
    FinanceType,
    FinancierName,
    FinancierLine1,
    FinancierLine2,
    FinancierCity,
    FinancierDistrict,
    FinancierState,
    FinancierPinCode,
    ;

    /** The field's name in the config: FullName is "fullName". */
    val key: String = name.replaceFirstChar(Char::lowercaseChar)
}

/** Fields picked from a date picker. */
val DateFields: Set<Form20Field> = setOf(
    Form20Field.DateOfBirth,
    Form20Field.MigratedOn,
    Form20Field.InvoiceDate,
    Form20Field.InsuranceDate,
    Form20Field.InsuranceValidFrom,
    Form20Field.InsuranceValidTo,
    Form20Field.FeeDate,
)

/** Fields picked from a fixed list of options. */
val OptionFields: Set<Form20Field> = setOf(
    Form20Field.RelationType,
    Form20Field.OwnershipType,
    Form20Field.VehicleClass,
    Form20Field.VehicleStatus,
    Form20Field.BodyType,
    Form20Field.FuelType,
    Form20Field.FinanceType,
)

/** The vehicle's specs, which picking a catalog variant fills in. */
val SpecFields: List<Form20Field> = listOf(
    Form20Field.VehicleClass,
    Form20Field.BodyType,
    Form20Field.VehicleType,
    Form20Field.FuelType,
    Form20Field.Cylinders,
    Form20Field.Horsepower,
    Form20Field.CubicCapacity,
    Form20Field.MakersClassificationOrWheelbase,
    Form20Field.SeatingCapacity,
    Form20Field.UnladenWeight,
)

/** Item 10: the dealer's name and address, printed from the dealer profile rather than a field. */
const val DEALER_ITEM = "10"

/** The three addresses on the form, each with the field for every part. */
enum class AddressKind(vararg fields: Form20Field) {
    Permanent(
        Form20Field.PermanentLine1, Form20Field.PermanentLine2, Form20Field.PermanentCity,
        Form20Field.PermanentDistrict, Form20Field.PermanentState, Form20Field.PermanentPinCode,
    ),
    Temporary(
        Form20Field.TemporaryLine1, Form20Field.TemporaryLine2, Form20Field.TemporaryCity,
        Form20Field.TemporaryDistrict, Form20Field.TemporaryState, Form20Field.TemporaryPinCode,
    ),
    Financier(
        Form20Field.FinancierLine1, Form20Field.FinancierLine2, Form20Field.FinancierCity,
        Form20Field.FinancierDistrict, Form20Field.FinancierState, Form20Field.FinancierPinCode,
    ),
    ;

    val fields: Map<AddressPart, Form20Field> = AddressPart.entries.zip(fields).toMap()
}

/** Item 37, which an insurance exemption (item 38) replaces. */
val InsuranceCoverFields: Set<Form20Field> = setOf(
    Form20Field.InsuranceNumber,
    Form20Field.InsuranceDate,
    Form20Field.InsuranceCompany,
    Form20Field.InsuranceValidFrom,
    Form20Field.InsuranceValidTo,
)

/** The financier's details, needed unless the vehicle is free of any finance agreement. */
val FinancierFields: Set<Form20Field> = setOf(Form20Field.FinancierName) + AddressKind.Financier.fields.values

/** Which address [this] belongs to and which part of it, or null for other fields. */
fun Form20Field.addressPart(): Pair<AddressKind, AddressPart>? =
    AddressKind.entries.firstNotNullOfOrNull { kind ->
        kind.fields.entries.firstOrNull { it.value == this }?.let { kind to it.key }
    }

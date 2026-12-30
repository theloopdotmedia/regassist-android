package com.theloop.regassist.feature.form.domain

/**
 * Every value the app collects for Form 20, declared in the form's printed order. [item] is the
 * official item number, or null for values the form doesn't number (model, variant, invoice and
 * the financier note), so outputs can print it beside the value.
 */
enum class Form20Field(val item: String?) {
    FullName("1"),
    RelationType("1"),
    RelationName("1"),
    DateOfBirth("2"),
    Age("2"),
    PermanentLine1("3"),
    PermanentLine2("3"),
    PermanentCity("3"),
    PermanentDistrict("3"),
    PermanentState("3"),
    PermanentPinCode("3"),
    TemporaryLine1("4"),
    TemporaryLine2("4"),
    TemporaryCity("4"),
    TemporaryDistrict("4"),
    TemporaryState("4"),
    TemporaryPinCode("4"),
    OwnershipType("4A"),
    DurationOfStay("5"),
    Mobile("5(A)"),
    Pan("6"),
    PlaceOfBirth("7"),
    MigratedOn("8"),
    NomineeName("9A"),
    NomineeRelationship("9B"),
    // Item 10, the dealer, comes from the dealer profile: see DEALER_ITEM.
    InvoiceNumber(null),
    InvoiceDate(null),
    VehicleClass("12"),
    VehicleStatus("13"),
    BodyType("14"),
    VehicleType("15"),
    Maker("16"),
    Model(null),
    Variant(null),
    MonthYearOfManufacture("17"),
    Cylinders("18"),
    Horsepower("19"),
    CubicCapacity("20"),
    MakersClassificationOrWheelbase("21"),
    ChassisNumber("22"),
    EngineOrMotorNumber("23"),
    SeatingCapacity("24"),
    FuelType("25"),
    UnladenWeight("26"),
    PreviousRegistration("27"),
    Colour("28"),
    InsuranceNumber("37"),
    InsuranceDate("37"),
    InsuranceCompany("37"),
    InsuranceValidFrom("37"),
    InsuranceValidTo("37"),
    ExemptionOrderReference("38"),
    FeePaid("39"),
    FeeDate("39"),
    FinanceType(null),
    FinancierName(null),
    FinancierLine1(null),
    FinancierLine2(null),
    FinancierCity(null),
    FinancierDistrict(null),
    FinancierState(null),
    FinancierPinCode(null),
}

/** Item 10: the dealer's name and address, printed from the dealer profile. */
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

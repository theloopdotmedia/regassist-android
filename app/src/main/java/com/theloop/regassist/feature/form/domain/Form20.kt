@file:UseSerializers(LocalDateSerializer::class)

package com.theloop.regassist.feature.form.domain

import com.theloop.regassist.core.data.LocalDateSerializer
import java.time.LocalDate
import java.time.Period
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/**
 * Form 20 (Rule 47 and 53A, CMVR): application for registration of a motor vehicle.
 * Item numbers in comments are the official ones; [Form20Field.item] carries them for printing.
 *
 * Items left out:
 * - 10, the dealer's name and address, comes from the dealer profile saved in Settings.
 * - 11 asks for enclosed proof (ex-army, imported, trailer design approval), not a value.
 * - 24A (standing capacity), 24B (sleeper capacity) and 29–36 (tyres, axle weights, dimensions,
 *   semi-trailers) are only for transport vehicles such as buses and goods carriers. The app
 *   registers private two-wheelers, which never have them.
 *
 * Free-form numbers are kept as text, so a partly typed value survives in a draft.
 */
@Serializable
data class Form20(
    val owner: OwnerDetails = OwnerDetails(),
    val purchase: PurchaseDetails = PurchaseDetails(),
    val vehicle: VehicleDetails = VehicleDetails(),
    val insurance: InsuranceDetails = InsuranceDetails(),
    val fee: FeeDetails = FeeDetails(),
    val finance: FinanceDetails = FinanceDetails(),
)

@Serializable
data class OwnerDetails(
    val fullName: String = "", // 1
    val relationType: RelationType? = null, // 1, son/wife/daughter of
    val relationName: String = "", // 1
    val dateOfBirth: LocalDate? = null, // 2, optional: age is derived from it when given
    val age: String = "", // 2, typed only when the date of birth isn't known: see [ageOn]
    val permanentAddress: Address = Address(), // 3
    val temporarySameAsPermanent: Boolean = true, // 4
    val temporaryAddress: Address = Address(), // 4, optional
    val ownershipType: OwnershipType = OwnershipType.Individual, // 4A
    val durationOfStay: String = "", // 5
    val mobile: String = "", // 5(A)
    val pan: String = "", // 6, optional
    val placeOfBirth: String = "", // 7
    val bornOutsideIndia: Boolean = false, // 8
    val migratedOn: LocalDate? = null, // 8
    val nomineeName: String = "", // 9A
    val nomineeRelationship: String = "", // 9B
)

@Serializable
data class Address(
    val line1: String = "",
    val line2: String = "",
    val city: String = "",
    val district: String = "",
    val state: String = "",
    val pinCode: String = "",
) {
    fun isBlank(): Boolean = AddressPart.entries.all { get(it).isBlank() }

    operator fun get(part: AddressPart): String = when (part) {
        AddressPart.Line1 -> line1
        AddressPart.Line2 -> line2
        AddressPart.City -> city
        AddressPart.District -> district
        AddressPart.State -> state
        AddressPart.PinCode -> pinCode
    }

    fun with(part: AddressPart, value: String): Address = when (part) {
        AddressPart.Line1 -> copy(line1 = value)
        AddressPart.Line2 -> copy(line2 = value)
        AddressPart.City -> copy(city = value)
        AddressPart.District -> copy(district = value)
        AddressPart.State -> copy(state = value)
        AddressPart.PinCode -> copy(pinCode = value)
    }

    fun trimmed(): Address = AddressPart.entries.fold(this) { a, part -> a.with(part, a[part].trim()) }

    /** One line for printing, e.g. "12 MG Road, Shivaji Nagar, Pune, Pune, Maharashtra 411001". */
    fun formatted(): String =
        listOf(line1, line2, city, district, state).map(String::trim).filter(String::isNotEmpty)
            .joinToString(", ")
            .let { if (pinCode.isBlank()) it else "$it ${pinCode.trim()}".trim() }
}

enum class AddressPart { Line1, Line2, City, District, State, PinCode }

/** Item 1: how the owner is related to the person named after them. */
enum class RelationType(val printed: String) {
    SonOf("Son of"),
    WifeOf("Wife of"),
    DaughterOf("Daughter of"),
}

/**
 * Item 4A, with the official codes in the form's order. Divyangjan (code 5) is split into its two
 * official sub-options, (a) availing and (b) not availing GST concession.
 */
enum class OwnershipType(val code: Int, val printed: String) {
    AutonomousBody(1, "Autonomous body"),
    CentralGovernment(2, "Central government"),
    CharitableTrust(3, "Charitable trust"),
    DrivingTrainingSchool(4, "Driving training school"),
    DivyangjanWithGstConcession(5, "Divyangjan (availing GST concession)"),
    DivyangjanWithoutGstConcession(5, "Divyangjan (without availing GST concession)"),
    EducationalInstitute(6, "Educational institute"),
    Firm(7, "Firm"),
    GovernmentUndertaking(8, "Government undertaking"),
    Individual(9, "Individual"),
    LocalAuthority(10, "Local authority"),
    MultipleOwner(11, "Multiple owner"),
    Others(12, "Others"),
    PoliceDepartment(13, "Police department"),
    StateGovernment(14, "State government"),
    StateTransportCorporation(15, "State transport corporation or department"),
}

/** Needed to check the invoice against the documents; not a numbered item on the form. */
@Serializable
data class PurchaseDetails(
    val invoiceNumber: String = "",
    val invoiceDate: LocalDate? = null,
)

enum class FuelType { Petrol, Electric }

enum class BodyType { Motorcycle, Scooter, Moped }

/** Item 12: the class of vehicle, which for a motor cycle says whether it has gears. */
enum class VehicleClass(val printed: String) {
    MotorcycleWithGear("Motor cycle with gear"),
    MotorcycleWithoutGear("Motor cycle without gear"),
    Moped("Moped"),
}

/** Item 13. */
enum class VehicleStatus(val printed: String) {
    New("New vehicle"),
    ExArmy("Ex-army vehicle"),
    Imported("Imported vehicle"),
    InUseERickshaw("In use E-rickshaw or E-cart"),
}

/** Every vehicle the app registers is a private two-wheeler; see [Form20] on transport items. */
const val NON_TRANSPORT = "Non-transport"

/** Maker, model and variant come from the catalog, which also fills the specs; specs can be edited. */
@Serializable
data class VehicleDetails(
    val vehicleClass: VehicleClass? = null, // 12
    val vehicleStatus: VehicleStatus = VehicleStatus.New, // 13
    val bodyType: BodyType? = null, // 14
    val vehicleType: String = NON_TRANSPORT, // 15
    val maker: String = "", // 16
    val model: String = "",
    val variant: String = "",
    val monthYearOfManufacture: String = "", // 17, MM/YYYY
    val cylinders: String = "", // 18
    val horsepower: String = "", // 19, BHP
    val cubicCapacity: String = "", // 20, not for electric vehicles
    val makersClassificationOrWheelbase: String = "", // 21
    val chassisNumber: String = "", // 22
    val engineOrMotorNumber: String = "", // 23
    val seatingCapacity: String = "", // 24, including the driver
    val fuelType: FuelType? = null, // 25
    val unladenWeight: String = "", // 26, kg
    val previousRegistration: String = "", // 27, optional, never for new vehicles
    val colour: String = "", // 28
)

@Serializable
data class InsuranceDetails(
    val certificateOrCoverNoteNumber: String = "", // 37
    val date: LocalDate? = null, // 37
    val companyName: String = "", // 37
    val validFrom: LocalDate? = null, // 37
    val validTo: LocalDate? = null, // 37
    val exempted: Boolean = false, // 38
    val exemptionOrderReference: String = "", // 38
)

/** Item 39: the registration fee, often paid later, so both parts are optional. */
@Serializable
data class FeeDetails(
    val feePaid: String = "",
    val feeDate: LocalDate? = null,
)

/** The note at the end of the form: whether a financier holds an interest in the vehicle. */
enum class FinanceType(val printed: String) {
    None("Not held under hire-purchase, lease or hypothecation"),
    HirePurchaseOrLease("Subject to hire-purchase or lease agreement"),
    Hypothecation("Subject to hypothecation"),
}

@Serializable
data class FinanceDetails(
    val type: FinanceType = FinanceType.None,
    val financierName: String = "",
    val financierAddress: Address = Address(),
)

fun Form20.address(kind: AddressKind): Address = when (kind) {
    AddressKind.Permanent -> owner.permanentAddress
    AddressKind.Temporary -> owner.temporaryAddress
    AddressKind.Financier -> finance.financierAddress
}

fun Form20.withAddress(kind: AddressKind, address: Address): Form20 = when (kind) {
    AddressKind.Permanent -> copy(owner = owner.copy(permanentAddress = address))
    AddressKind.Temporary -> copy(owner = owner.copy(temporaryAddress = address))
    AddressKind.Financier -> copy(finance = finance.copy(financierAddress = address))
}

/** Item 2: the age given by the date of birth when known, otherwise as typed. */
fun OwnerDetails.ageOn(today: LocalDate): Int? =
    dateOfBirth?.let { Period.between(it, today).years } ?: age.trim().toIntOrNull()

/**
 * Whether Form 20 asks for [field] given the rest of the form: an electric vehicle has no
 * displacement or cylinders, a new vehicle no previous registration, and so on.
 */
fun Form20.applies(field: Form20Field): Boolean = when {
    field in AddressKind.Temporary.fields.values -> !owner.temporarySameAsPermanent
    field == Form20Field.MigratedOn -> owner.bornOutsideIndia
    field == Form20Field.Cylinders || field == Form20Field.CubicCapacity ->
        vehicle.fuelType != FuelType.Electric
    field == Form20Field.PreviousRegistration -> vehicle.vehicleStatus != VehicleStatus.New
    field in InsuranceCoverFields -> !insurance.exempted
    field == Form20Field.ExemptionOrderReference -> insurance.exempted
    field in FinancierFields -> finance.type != FinanceType.None
    else -> true
}

/** Trims every text field and uppercases codes: chassis, engine, PAN and registration numbers. */
fun Form20.normalized(): Form20 = copy(
    owner = owner.copy(
        fullName = owner.fullName.trim(),
        relationName = owner.relationName.trim(),
        age = owner.age.trim(),
        permanentAddress = owner.permanentAddress.trimmed(),
        temporaryAddress = owner.temporaryAddress.trimmed(),
        durationOfStay = owner.durationOfStay.trim(),
        mobile = owner.mobile.trim(),
        pan = owner.pan.trim().uppercase(),
        placeOfBirth = owner.placeOfBirth.trim(),
        nomineeName = owner.nomineeName.trim(),
        nomineeRelationship = owner.nomineeRelationship.trim(),
    ),
    purchase = purchase.copy(invoiceNumber = purchase.invoiceNumber.trim()),
    vehicle = vehicle.copy(
        vehicleType = vehicle.vehicleType.trim(),
        maker = vehicle.maker.trim(),
        model = vehicle.model.trim(),
        variant = vehicle.variant.trim(),
        monthYearOfManufacture = vehicle.monthYearOfManufacture.trim(),
        cylinders = vehicle.cylinders.trim(),
        horsepower = vehicle.horsepower.trim(),
        cubicCapacity = vehicle.cubicCapacity.trim(),
        makersClassificationOrWheelbase = vehicle.makersClassificationOrWheelbase.trim(),
        chassisNumber = vehicle.chassisNumber.trim().uppercase(),
        engineOrMotorNumber = vehicle.engineOrMotorNumber.trim().uppercase(),
        seatingCapacity = vehicle.seatingCapacity.trim(),
        unladenWeight = vehicle.unladenWeight.trim(),
        previousRegistration = vehicle.previousRegistration.trim().uppercase(),
        colour = vehicle.colour.trim(),
    ),
    insurance = insurance.copy(
        certificateOrCoverNoteNumber = insurance.certificateOrCoverNoteNumber.trim(),
        companyName = insurance.companyName.trim(),
        exemptionOrderReference = insurance.exemptionOrderReference.trim(),
    ),
    fee = fee.copy(feePaid = fee.feePaid.trim()),
    finance = finance.copy(
        financierName = finance.financierName.trim(),
        financierAddress = finance.financierAddress.trimmed(),
    ),
)

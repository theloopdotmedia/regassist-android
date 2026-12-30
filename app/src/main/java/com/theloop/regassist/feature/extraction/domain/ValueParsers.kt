package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.feature.form.domain.AddressPart
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.DateFields
import com.theloop.regassist.feature.form.domain.FinanceType
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.Form20Validator
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.RelationType
import com.theloop.regassist.feature.form.domain.VehicleClass
import com.theloop.regassist.feature.form.domain.addressPart
import com.theloop.regassist.feature.form.domain.bestScanMatch
import com.theloop.regassist.feature.form.domain.withValue
import java.time.DateTimeException
import java.time.LocalDate

/** The fields documents can fill. Ownership type and vehicle status are never printed on them. */
val ExtractableFields: Set<Form20Field> =
    Form20Field.entries.toSet() - setOf(Form20Field.OwnershipType, Form20Field.VehicleStatus)

/**
 * Typed parsers: each picks a value of its field's kind out of text, written as
 * [com.theloop.regassist.feature.form.domain.value] stores it. Whether a value is valid is
 * [Form20Validator]'s call, through [isValid].
 */
internal class ValueParsers(private val insurers: List<String>, private val today: LocalDate) {

    /** Whether [field] has a parser of its own; any other field takes the text as it is. */
    fun isTyped(field: Form20Field): Boolean = field !in UntypedFields

    /** [field]'s value in [text], what follows its label; null if there's none. */
    fun parse(field: Form20Field, text: String): String? = when {
        field.addressPart()?.second == AddressPart.PinCode -> pinCode(text)?.first
        field in DateFields -> date(field, text)
        else -> when (field) {
            Form20Field.ChassisNumber -> bestScanMatch(field, text.lines())
            Form20Field.EngineOrMotorNumber -> bestScanMatch(field, listOf(text))
            Form20Field.Mobile -> mobile.find(text)?.let { it.groupValues[1] + it.groupValues[2] }
            Form20Field.Pan -> pan(text)
            Form20Field.MonthYearOfManufacture -> monthYear(text)
            Form20Field.Age -> age(text)
            Form20Field.FullName, Form20Field.RelationName, Form20Field.NomineeName, Form20Field.FinancierName,
            -> name(text)
            Form20Field.Cylinders, Form20Field.SeatingCapacity, Form20Field.UnladenWeight,
            -> wholeNumber.find(text)?.value?.trimStart('0')?.ifEmpty { null }
            Form20Field.Horsepower, Form20Field.CubicCapacity, Form20Field.FeePaid -> amount(text)
            Form20Field.RelationType -> relationType(text)?.name
            Form20Field.VehicleClass -> vehicleClass(text)?.name
            Form20Field.FuelType -> oneOf(text, fuelKeywords)?.name
            Form20Field.BodyType -> oneOf(text, bodyKeywords)?.name
            Form20Field.FinanceType -> oneOf(text, financeKeywords)?.name
            Form20Field.InsuranceCompany -> insurer(text)
            else -> text.trim().ifEmpty { null }
        }
    }

    /** [field]'s value anywhere in a document's [text], for the few that can be told apart without a label. */
    fun find(field: Form20Field, text: String): String? = when (field) {
        Form20Field.ChassisNumber, Form20Field.Pan, Form20Field.InsuranceCompany -> parse(field, text)
        else -> null
    }

    fun isValid(field: Form20Field, value: String): Boolean =
        Form20().withValue(field, value)?.let { Form20Validator.fieldError(it, field, today) == null } ?: false

    /** The first six-digit code in [text], "411005" or "411 005", and where it starts. */
    fun pinCode(text: String): Pair<String, Int>? =
        pinCodePattern.find(text)?.let { it.groupValues[1] + it.groupValues[2] to it.range.first }

    /** Dates as dd/MM/yyyy, dd-MM-yyyy, dd.MM.yyyy or dd MMM yyyy, in the order printed. */
    fun dates(text: String): List<LocalDate> =
        (numericDate.findAll(text).map { it.range.first to toDate(it.groupValues[1], it.groupValues[2], it.groupValues[3]) } +
            namedDate.findAll(text).map {
                it.range.first to monthNumber(it.groupValues[2])?.let { month -> toDate(it.groupValues[1], month, it.groupValues[3]) }
            })
            .mapNotNull { (at, date) -> date?.let { at to it } }
            .sortedBy { it.first }
            .map { it.second }
            .toList()

    /** A period such as "28/12/2026 to 27/12/2027" ends on its second date. */
    private fun date(field: Form20Field, text: String): String? {
        val dates = dates(text)
        val date = if (field == Form20Field.InsuranceValidTo && dates.size >= 2) dates[1] else dates.firstOrNull()
        return date?.toString()
    }

    private fun pan(text: String): String? = panPattern.find(text.uppercase())?.value

    /** MM/YYYY from "11/2026", "11-2026", "Nov 2026" or "NOV-26". */
    private fun monthYear(text: String): String? {
        numericMonthYear.find(text)?.let { return formatMonthYear(it.groupValues[1].toInt(), it.groupValues[2]) }
        val named = namedMonthYear.find(text) ?: return null
        val month = monthNumber(named.groupValues[1]) ?: return null
        return formatMonthYear(month.toInt(), named.groupValues[2])
    }

    private fun formatMonthYear(month: Int, year: String): String? {
        if (month !in 1..12) return null
        val fullYear = if (year.length == 2) "20$year" else year
        return "%02d/%s".format(month, fullYear)
    }

    /** An age, or a year of birth ("YOB: 1990") turned into the age it gives this year. */
    private fun age(text: String): String? {
        birthYear.find(text)?.let { return (today.year - it.value.toInt()).toString() }
        return wholeNumber.find(text)?.value
    }

    /**
     * A person's or business's name: up to a comma or a relation such as "S/O", without a title
     * such as "Mr." or "Smt.".
     */
    private fun name(text: String): String? =
        text.split(relationMarker, limit = 2).first()
            .substringBefore(',')
            .replace(title, "")
            .replace(whitespace, " ")
            .trim(' ', '.', ':', ';', '-', '|')
            .ifEmpty { null }

    /** "Rs. 1,05,000.50" as 105000.50: Indian digit grouping and currency left out. */
    private fun amount(text: String): String? = amountPattern.find(text)?.value?.replace(",", "")

    private fun insurer(text: String): String? {
        val words = companyWords(text)
        return insurers.sortedByDescending { it.length }.firstOrNull { findPhrase(words, companyWords(it).joinToString(" ")) != null }
    }

    private companion object {
        val UntypedFields = setOf(
            Form20Field.InvoiceNumber, Form20Field.Maker, Form20Field.Model, Form20Field.Variant,
            Form20Field.Colour, Form20Field.InsuranceNumber, Form20Field.MakersClassificationOrWheelbase,
            Form20Field.PreviousRegistration, Form20Field.ExemptionOrderReference, Form20Field.DurationOfStay,
            Form20Field.PlaceOfBirth, Form20Field.NomineeRelationship, Form20Field.VehicleType,
        ) + Form20Field.entries.filter {
            it.addressPart()?.second.let { part -> part != null && part != AddressPart.PinCode }
        }

        val whitespace = Regex("\\s+")
        val pinCodePattern = Regex("(?<!\\d)(\\d{3}) ?(\\d{3})(?!\\d)")
        // An Indian mobile number, with or without +91 or a leading 0, maybe split after five digits.
        val mobile = Regex("(?<!\\d)(?:\\+?91[\\s-]?|0)?([6-9]\\d{4})[\\s-]?(\\d{5})(?!\\d)")
        val panPattern = Regex("(?<![A-Z0-9])[A-Z]{5}[0-9]{4}[A-Z](?![A-Z0-9])")
        val numericDate = Regex("(?<!\\d)(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{4})(?!\\d)")
        val namedDate = Regex("(?<!\\d)(\\d{1,2})[\\s-]+([A-Za-z]{3,9})[\\s,-]+(\\d{4})(?!\\d)")
        val numericMonthYear = Regex("(?<![\\d/.-])(\\d{1,2})[/.-](\\d{4})(?!\\d)")
        val namedMonthYear = Regex("(?<![A-Za-z])([A-Za-z]{3,9})[\\s,'-]+(\\d{4}|\\d{2})(?!\\d)")
        val birthYear = Regex("(?<!\\d)(19|20)\\d{2}(?!\\d)")
        val wholeNumber = Regex("(?<![\\d.])\\d+(?![\\d.])")
        val amountPattern = Regex("\\d{1,3}(?:,\\d{2,3})+(?:\\.\\d+)?|\\d+(?:\\.\\d+)?")
        val relationMarker = Regex("(?i)(?<![a-z])(?:[swdc]\\s*/\\s*o|son of|wife of|daughter of|care of)(?![a-z])")
        val title = Regex("(?i)^\\s*(?:mr|mrs|ms|miss|shri|sri|smt|kumari|kum|dr)\\.?\\s+")
        val companySuffixes = setOf("co", "company", "ltd", "limited", "pvt", "private", "the")

        val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

        // By word, so a label offering every relation, as in "Son/wife/daughter of", names none.
        val relationKeywords = mapOf(
            RelationType.SonOf to Regex("(?i)(?<![a-z])(?:s\\s*/\\s*o|son)(?![a-z])"),
            RelationType.WifeOf to Regex("(?i)(?<![a-z])(?:w\\s*/\\s*o|wife|husband's)(?![a-z])"),
            RelationType.DaughterOf to Regex("(?i)(?<![a-z])(?:d\\s*/\\s*o|daughter)(?![a-z])"),
        )
        val fuelKeywords = mapOf(
            FuelType.Petrol to Regex("(?i)petrol"),
            FuelType.Electric to Regex("(?i)electric|battery"),
        )
        val bodyKeywords = mapOf(
            BodyType.Motorcycle to Regex("(?i)motor ?cycle|solo"),
            BodyType.Scooter to Regex("(?i)scooter"),
            BodyType.Moped to Regex("(?i)moped"),
        )
        val financeKeywords = mapOf(
            FinanceType.Hypothecation to Regex("(?i)hypothecat"),
            FinanceType.HirePurchaseOrLease to Regex("(?i)hire[ -]?purchase|lease"),
        )

        fun monthNumber(name: String): String? =
            months.indexOf(name.take(3).lowercase()).takeIf { it >= 0 }?.let { (it + 1).toString() }

        fun toDate(day: String, month: String, year: String): LocalDate? = try {
            LocalDate.of(year.toInt(), month.toInt(), day.toInt())
        } catch (_: DateTimeException) {
            null
        }

        /** The one option whose keywords [text] has; null for none, or more than one, as in "Motor Cycle / Scooter". */
        fun <T> oneOf(text: String, keywords: Map<T, Regex>): T? =
            keywords.filterValues { it.containsMatchIn(text) }.keys.singleOrNull()

        fun relationType(text: String): RelationType? = oneOf(text, relationKeywords)

        /** Forms write the class out or in licence codes, MCWG and MCWOG. */
        fun vehicleClass(text: String): VehicleClass? {
            val t = text.lowercase()
            return when {
                "moped" in t -> VehicleClass.Moped
                "without gear" in t || "mcwog" in t || "gearless" in t -> VehicleClass.MotorcycleWithoutGear
                "with gear" in t || "mcwg" in t -> VehicleClass.MotorcycleWithGear
                else -> null
            }
        }

        fun companyWords(text: String) = words(text).filterNot { it in companySuffixes }
    }
}

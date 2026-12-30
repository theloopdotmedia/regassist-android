package com.theloop.regassist.feature.form.data

import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.SpecFields
import com.theloop.regassist.feature.form.domain.VehicleClass
import java.math.BigDecimal
import kotlinx.serialization.Serializable

/** Two-wheeler makers, their models and variants, with the specs Form 20 asks for. Part of the config. */
@Serializable
data class VehicleCatalog(val makers: List<VehicleMaker>) {

    fun models(maker: String): List<VehicleModel> =
        makers.firstOrNull { it.name == maker }?.models.orEmpty()

    fun variants(maker: String, model: String): List<VehicleVariant> =
        models(maker).firstOrNull { it.name == model }?.variants.orEmpty()
}

@Serializable
data class VehicleMaker(val name: String, val models: List<VehicleModel>)

@Serializable
data class VehicleModel(val name: String, val variants: List<VehicleVariant>)

/** One variant's specs, as on its Form 22 / homologation certificate. */
@Serializable
data class VehicleVariant(
    val name: String,
    val vehicleClass: VehicleClass,
    val fuelType: FuelType,
    /** Null for electric vehicles. */
    val cubicCapacityCc: Double? = null,
    /** Null for electric vehicles. */
    val cylinders: Int? = null,
    /** For electric vehicles, the motor's power converted to BHP. */
    val horsepowerBhp: Double,
    /** Form 20 item 21 accepts the wheelbase when the maker's classification isn't known. */
    val wheelbaseMm: Int,
    val seatingCapacity: Int,
    val unladenWeightKg: Int,
    val bodyType: BodyType,
)

/** Cubic capacity as written on forms: 109.51, or 349 rather than 349.0. */
fun VehicleVariant.cubicCapacityText(): String = cubicCapacityCc?.formNumber().orEmpty()

fun VehicleVariant.horsepowerText(): String = horsepowerBhp.formNumber()

fun VehicleVariant.wheelbaseText(): String = "$wheelbaseMm mm"

/** Every spec but the vehicle type, which the catalog doesn't know: what [specValues] fills. */
val CatalogSpecFields: List<Form20Field> = SpecFields - Form20Field.VehicleType

/**
 * The variant's specs as [com.theloop.regassist.feature.form.domain.value] writes them. Electric
 * vehicles have no cylinders or cubic capacity.
 */
fun VehicleVariant.specValues(): Map<Form20Field, String> = buildMap {
    put(Form20Field.VehicleClass, vehicleClass.name)
    put(Form20Field.BodyType, bodyType.name)
    put(Form20Field.FuelType, fuelType.name)
    cylinders?.let { put(Form20Field.Cylinders, it.toString()) }
    put(Form20Field.Horsepower, horsepowerText())
    cubicCapacityCc?.let { put(Form20Field.CubicCapacity, cubicCapacityText()) }
    put(Form20Field.MakersClassificationOrWheelbase, wheelbaseText())
    put(Form20Field.SeatingCapacity, seatingCapacity.toString())
    put(Form20Field.UnladenWeight, unladenWeightKg.toString())
}

private fun Double.formNumber(): String = BigDecimal(toString()).stripTrailingZeros().toPlainString()

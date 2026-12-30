package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.core.config.bundledConfig
import com.theloop.regassist.feature.form.data.VehicleCatalog
import com.theloop.regassist.feature.form.data.VehicleMaker
import com.theloop.regassist.feature.form.data.VehicleModel
import com.theloop.regassist.feature.form.data.VehicleVariant
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.VehicleClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogMatcherTest {

    private val matcher = CatalogMatcher(bundledConfig.catalog)

    private fun CatalogMatch?.names() = this?.let { listOf(it.maker.name, it.model?.name, it.variant?.name) }

    @Test
    fun `a model and variant named anywhere in the text are matched, whatever the case`() {
        assertEquals(listOf("Honda", "Activa 6G", "DLX"), matcher.match("Activa 6G DLX   87112019   1   78,500.00").names())
        assertEquals(listOf("TVS", "Jupiter", "Drum"), matcher.match("Vehicle Model: TVS JUPITER DRUM").names())
    }

    @Test
    fun `punctuation and OCR slips in long words don't stop a match`() {
        assertEquals(listOf("Hero MotoCorp", "Splendor Plus", null), matcher.match("HERO SPLENDER PLUS").names())
        assertEquals(listOf("Ather", "450X", "2.9 kWh"), matcher.match("ATHER 450X - 2.9 KWH").names())
    }

    @Test
    fun `the longest model name wins`() {
        assertEquals("Apache RTR 160 4V", matcher.match("TVS Apache RTR 160 4V Disc").names()?.get(1))
    }

    @Test
    fun `a maker on its own is matched without a model`() {
        assertEquals(listOf("Honda", null, null), matcher.match("Honda Motorcycle & Scooter India Pvt. Ltd.").names())
    }

    @Test
    fun `nothing in the catalog is no match`() {
        assertNull(matcher.match("Hotel Sai Palace, 2 x Masala Dosa"))
        assertNull(matcher.match(""))
    }

    @Test
    fun `a named variant gives all its specs`() {
        val specs = matcher.match("Activa 6G DLX")!!.specs()

        assertEquals(VehicleClass.MotorcycleWithoutGear.name, specs[Form20Field.VehicleClass])
        assertEquals("109.51", specs[Form20Field.CubicCapacity])
        assertEquals("7.79", specs[Form20Field.Horsepower])
        assertEquals("1260 mm", specs[Form20Field.MakersClassificationOrWheelbase])
        assertEquals("106", specs[Form20Field.UnladenWeight])
    }

    @Test
    fun `without a variant only the specs every variant shares are given`() {
        fun variant(name: String, weight: Int) = VehicleVariant(
            name = name,
            vehicleClass = VehicleClass.MotorcycleWithGear,
            fuelType = FuelType.Petrol,
            cubicCapacityCc = 149.5,
            cylinders = 1,
            horsepowerBhp = 13.8,
            wheelbaseMm = 1320,
            seatingCapacity = 2,
            unladenWeightKg = weight,
            bodyType = BodyType.Motorcycle,
        )
        val catalog = VehicleCatalog(
            listOf(VehicleMaker("Bajaj", listOf(VehicleModel("Pulsar 150", listOf(variant("Single Disc", 144), variant("Twin Disc", 148)))))),
        )

        val specs = CatalogMatcher(catalog).match("BAJAJ PULSAR 150")!!.specs()

        assertEquals("149.5", specs[Form20Field.CubicCapacity])
        assertNull(specs[Form20Field.UnladenWeight])
    }
}

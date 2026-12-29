package com.theloop.regassist.feature.form.data

import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.FuelType
import java.io.File
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the bundled catalog, so a bad edit to the JSON fails the build. */
class VehicleCatalogTest {

    private val catalog = VehicleCatalog.parse(bundledCatalogJson())

    private val variants = catalog.makers.flatMap { it.models }.flatMap { it.variants }

    @Test
    fun `bundled catalog parses and has entries at every level`() {
        assertTrue(catalog.makers.isNotEmpty())
        catalog.makers.forEach { maker ->
            assertTrue(maker.name, maker.models.isNotEmpty())
            maker.models.forEach { assertTrue(it.name, it.variants.isNotEmpty()) }
        }
    }

    @Test
    fun `names are unique within their parent`() {
        assertUnique(catalog.makers.map { it.name })
        catalog.makers.forEach { maker ->
            assertUnique(maker.models.map { it.name })
            maker.models.forEach { model -> assertUnique(model.variants.map { it.name }) }
        }
    }

    @Test
    fun `petrol variants have a cubic capacity and electric ones don't`() {
        variants.forEach {
            when (it.fuelType) {
                FuelType.Petrol -> assertTrue(it.name, (it.cubicCapacityCc ?: 0.0) > 0)
                FuelType.Electric -> assertNull(it.name, it.cubicCapacityCc)
            }
        }
    }

    @Test
    fun `seating capacity and unladen weight are positive`() {
        variants.forEach {
            assertTrue(it.name, it.seatingCapacity > 0)
            assertTrue(it.name, it.unladenWeightKg > 0)
        }
    }

    @Test
    fun `looks up models and variants by name`() {
        assertEquals(listOf("Activa 6G", "Shine"), catalog.models("Honda").map { it.name })
        assertEquals(listOf("Standard", "DLX"), catalog.variants("Honda", "Activa 6G").map { it.name })
        assertTrue(catalog.models("Unknown").isEmpty())
        assertTrue(catalog.variants("Honda", "Unknown").isEmpty())
    }

    @Test
    fun `cubic capacity is formatted without trailing zeros`() {
        assertEquals("109.51", variant(109.51).cubicCapacityText())
        assertEquals("97.2", variant(97.2).cubicCapacityText())
        assertEquals("349", variant(349.0).cubicCapacityText())
        assertEquals("", variant(null).cubicCapacityText())
    }

    @Test
    fun `repository reads the catalog only once`() = runTest {
        var reads = 0
        val repository = VehicleCatalogRepository(StandardTestDispatcher(testScheduler)) {
            reads++
            bundledCatalogJson()
        }

        val first = repository.catalog()
        val second = repository.catalog()

        assertEquals(1, reads)
        assertSame(first, second)
        assertNotNull(first.makers.firstOrNull())
    }

    private fun assertUnique(names: List<String>) = assertEquals(names.toString(), names.size, names.toSet().size)

    private fun variant(cc: Double?) = VehicleVariant(
        name = "Test",
        fuelType = FuelType.Petrol,
        cubicCapacityCc = cc,
        seatingCapacity = 2,
        unladenWeightKg = 100,
        bodyType = BodyType.Scooter,
    )
}

/** Unit tests run from the module directory, so the asset can be read straight from source. */
internal fun bundledCatalogJson(): String = File("src/main/assets/vehicle_models.json").readText()

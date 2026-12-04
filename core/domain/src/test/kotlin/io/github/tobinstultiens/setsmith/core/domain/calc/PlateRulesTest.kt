package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateRulesTest {
    private val stored =
        DefaultPlates.platesOf(UnitSystem.METRIC).mapIndexed { index, plate ->
            plate.copy(
                id =
                    index + 1L,
            )
        }
    private val custom = Plate(weight = 7.5, unit = UnitSystem.METRIC, color = PlateRules.palette[0], quantity = 4)

    @Test
    fun `a custom plate with a new weight, a palette colour and a quantity from 0 to 100 is accepted`() {
        assertNull(PlateRules.error(custom, stored))
        assertNull(PlateRules.error(custom.copy(quantity = 0), stored))
        assertNull(PlateRules.error(custom.copy(quantity = PlateRules.MAX_QUANTITY), stored))
        assertNull(PlateRules.error(custom.copy(weight = PlateRules.MAX_WEIGHT), stored))
        assertNull(PlateRules.error(custom.copy(weight = 0.01), stored))
    }

    @Test
    fun `the weight must be above zero and at most the maximum`() {
        for (weight in listOf(0.0, -2.5, 0.004, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertEquals(
                "$weight",
                PlateError.WEIGHT_NOT_ABOVE_ZERO,
                PlateRules.error(custom.copy(weight = weight), stored),
            )
        }
        assertEquals(PlateError.WEIGHT_TOO_HIGH, PlateRules.error(custom.copy(weight = 500.01), stored))
    }

    @Test
    fun `no two plates of one unit weigh the same, compared at two decimals`() {
        assertEquals(PlateError.DUPLICATE_WEIGHT, PlateRules.error(custom.copy(weight = 20.0), stored))
        assertEquals(PlateError.DUPLICATE_WEIGHT, PlateRules.error(custom.copy(weight = 1.254), stored))
        // The pound set is separate: 20 lb next to 20 kg is fine.
        assertNull(PlateRules.error(custom.copy(weight = 20.0, unit = UnitSystem.IMPERIAL), stored))
        // A plate keeps its own weight: changing its colour is not a duplicate of itself.
        val twenty = stored.single { it.weight == 20.0 }
        assertNull(PlateRules.error(twenty.copy(color = PlateRules.palette[1]), stored, twenty.color))
        // Moving it onto another plate's weight is.
        assertEquals(PlateError.DUPLICATE_WEIGHT, PlateRules.error(twenty.copy(weight = 25.0), stored, twenty.color))
    }

    @Test
    fun `the quantity is not negative and at most the maximum`() {
        assertEquals(PlateError.QUANTITY_NEGATIVE, PlateRules.error(custom.copy(quantity = -1), stored))
        assertEquals(PlateError.QUANTITY_TOO_HIGH, PlateRules.error(custom.copy(quantity = 101), stored))
    }

    @Test
    fun `the colour comes from the palette or is the one the plate had`() {
        assertEquals(PlateError.COLOR_NOT_ALLOWED, PlateRules.error(custom.copy(color = 0x12345678), stored))
        assertNull(PlateRules.error(custom.copy(color = 0x12345678), stored, currentColor = 0x12345678))
        assertTrue(PlateRules.isAllowedColor(PlateRules.palette.last(), null))
        assertFalse(PlateRules.isAllowedColor(0, null))
    }

    @Test
    fun `weights are compared and stored in hundredths`() {
        assertEquals(25L, PlateRules.hundredths(0.25))
        assertEquals(125L, PlateRules.hundredths(1.25))
        assertEquals(30L, PlateRules.hundredths(0.1 + 0.2))
        assertEquals(1L, PlateRules.hundredths(0.005))
        assertTrue(PlateRules.isSameWeight(0.1 + 0.2, 0.3))
        assertEquals(2.35, PlateRules.normalized(custom.copy(weight = 2.349)).weight, 0.0)
    }

    @Test
    fun `plates are listed per unit, heaviest first`() {
        val mixed = DefaultPlates.all.shuffled(kotlin.random.Random(3)).mapIndexed { i, p -> p.copy(id = i + 1L) }

        assertEquals(
            DefaultPlates.kilograms.map { it.weight },
            PlateRules.listed(mixed, UnitSystem.METRIC).map { it.weight },
        )
        assertEquals(
            DefaultPlates.pounds.map { it.weight },
            PlateRules.listed(mixed, UnitSystem.IMPERIAL).map { it.weight },
        )
    }

    @Test
    fun `the default plates are the weights of the requirement, ten of each, on, in palette colours`() {
        assertEquals(
            listOf(0.25, 0.5, 1.0, 1.25, 2.5, 5.0, 10.0, 15.0, 20.0, 25.0, 50.0),
            DefaultPlates.kilograms.map { it.weight }.sorted(),
        )
        assertEquals(
            listOf(0.25, 0.5, 1.0, 1.25, 2.5, 5.0, 10.0, 25.0, 35.0, 45.0, 55.0, 100.0),
            DefaultPlates.pounds.map { it.weight }.sorted(),
        )
        for (unit in UnitSystem.entries) {
            val plates = DefaultPlates.platesOf(unit)
            assertEquals(plates.sortedByDescending { it.weight }, plates)
            assertEquals(plates.indices.toList(), plates.map { it.position })
            assertTrue(plates.all { it.quantity == 10 && it.isEnabled && it.isDefault && it.unit == unit })
            assertTrue(plates.all { it.color in PlateRules.palette })
            // Neighbours on the bar differ in colour.
            assertTrue(plates.zipWithNext().none { (a, b) -> a.color == b.color })
            // Each default set passes the rules it is checked against later.
            plates.forEach { assertNull("$it", PlateRules.error(it, plates)) }
        }
        assertEquals(
            DefaultPlates.platesOf(UnitSystem.METRIC) + DefaultPlates.platesOf(UnitSystem.IMPERIAL),
            DefaultPlates.all,
        )
    }

    @Test
    fun `half the quantity, rounded down, goes on each side of a plate that is on`() {
        assertEquals(2, custom.perSide)
        assertEquals(1, custom.copy(quantity = 3).perSide)
        assertEquals(0, custom.copy(quantity = 1).perSide)
        assertEquals(0, custom.copy(quantity = 0).perSide)
        assertEquals(0, custom.copy(isEnabled = false).perSide)
    }

    @Test
    fun `a new plate starts with the first palette colour its unit does not use yet`() {
        val palette = PlateRules.palette
        // The default kilogram plates use every colour but orange (index 9) and brown (index 11).
        assertEquals(palette[9], PlateRules.newPlateColor(DefaultPlates.all, UnitSystem.METRIC))
        assertEquals(palette[0], PlateRules.newPlateColor(emptyList(), UnitSystem.METRIC))
        // Every colour in use: the first one again.
        val all =
            palette.mapIndexed {
                index,
                color,
                ->
                custom.copy(id = index + 1L, weight = index + 1.0, color = color)
            }
        assertEquals(palette[0], PlateRules.newPlateColor(all, UnitSystem.METRIC))
        // Only the plates of the unit count.
        assertEquals(palette[0], PlateRules.newPlateColor(all, UnitSystem.IMPERIAL))
    }
}

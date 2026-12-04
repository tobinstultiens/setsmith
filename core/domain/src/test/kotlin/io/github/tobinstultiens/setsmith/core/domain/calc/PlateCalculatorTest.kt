package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlateCalculatorTest {
    private val kilograms = DefaultPlates.platesOf(UnitSystem.METRIC)
    private val pounds = DefaultPlates.platesOf(UnitSystem.IMPERIAL)

    /** A plate of [weight] kilograms with [quantity] of them, coloured by its weight so a test can tell them apart. */
    private fun plate(
        weight: Double,
        quantity: Int = 10,
        isEnabled: Boolean = true,
    ) = Plate(
        weight = weight,
        unit = UnitSystem.METRIC,
        color = (weight * 100).toInt(),
        quantity = quantity,
        isEnabled = isEnabled,
    )

    /** The plates of one side as `weight x count` pairs, heaviest first. */
    private fun PlateResult?.side(): List<Pair<Double, Int>> =
        (this as PlateResult.Loaded).plates.map { it.weight to it.count }

    private fun loaded(
        target: Double,
        bar: Double,
        plates: List<Plate>,
    ): PlateResult.Loaded = PlateCalculator.calculate(target, bar, plates) as PlateResult.Loaded

    @Test
    fun `exact loads with the default kilogram plates use the fewest and then the heaviest plates`() {
        val cases =
            mapOf(
                60.0 to listOf(20.0 to 1),
                // Two plates either way: 25 + 15 has the heavier first plate than 20 + 20.
                100.0 to listOf(25.0 to 1, 15.0 to 1),
                140.0 to listOf(50.0 to 1, 10.0 to 1),
                102.5 to listOf(25.0 to 1, 15.0 to 1, 1.25 to 1),
                // 1.25 is one plate, 1 + 0.25 would be two.
                22.5 to listOf(1.25 to 1),
                21.0 to listOf(0.5 to 1),
                20.5 to listOf(0.25 to 1),
                // 76.5 per side in four plates: 50 + 25 + 1.25 + 0.25 beats 50 + 25 + 1 + 0.5 at the third plate.
                173.0 to listOf(50.0 to 1, 25.0 to 1, 1.25 to 1, 0.25 to 1),
                // 250 per side: five 50s, all there are on one side.
                520.0 to listOf(50.0 to 5),
            )
        for ((target, side) in cases) {
            val result = loaded(target, 20.0, kilograms)
            assertEquals("$target kg", side, result.plates.map { it.weight to it.count })
            assertTrue("$target kg", result.isExact)
            assertEquals("$target kg", target, result.loaded, 0.0)
            assertEquals("$target kg", 0.0, result.remainder, 0.0)
        }
    }

    @Test
    fun `exact loads with the default pound plates`() {
        val cases =
            mapOf(
                135.0 to listOf(45.0 to 1),
                // 90 per side: 55 + 35 and 45 + 45 are both two plates; the heavier first plate wins.
                225.0 to listOf(55.0 to 1, 35.0 to 1),
                315.0 to listOf(100.0 to 1, 35.0 to 1),
                405.0 to listOf(100.0 to 1, 55.0 to 1, 25.0 to 1),
                46.0 to listOf(0.5 to 1),
                47.5 to listOf(1.25 to 1),
                50.0 to listOf(2.5 to 1),
            )
        for ((target, side) in cases) {
            val result = loaded(target, 45.0, pounds)
            assertEquals("$target lb", side, result.plates.map { it.weight to it.count })
            assertTrue("$target lb", result.isExact)
        }
    }

    @Test
    fun `the plates and totals of a load are reported per side and for the bar`() {
        val result = loaded(102.5, 20.0, kilograms)

        assertEquals(41.25, result.perSide, 0.0)
        assertEquals(102.5, result.loaded, 0.0)
        assertEquals(3, result.plateCount)
        assertEquals(
            listOf(
                DefaultPlates.kilograms[1].color,
                DefaultPlates.kilograms[3].color,
                DefaultPlates.kilograms[7].color,
            ),
            result.plates.map { it.color },
        )
    }

    @Test
    fun `fewer plates win where the greedy choice uses more`() {
        // 30 a side: greedy takes 25 and five 1s; two 15s are fewer.
        val result = loaded(80.0, 20.0, listOf(plate(25.0), plate(15.0), plate(1.0)))

        assertEquals(listOf(15.0 to 2), result.plates.map { it.weight to it.count })
        assertTrue(result.isExact)
    }

    @Test
    fun `an exact load is found where the greedy choice finds none`() {
        // 30 a side with 20s and 15s: greedy takes a 20 and is stuck; two 15s make it.
        assertEquals(listOf(15.0 to 2), loaded(80.0, 20.0, listOf(plate(20.0), plate(15.0))).side())
        // With one 25 a side, two 10s a side and one 20 a side, 40 a side is 20 + 10 + 10; greedy reaches 35.
        val limited = listOf(plate(25.0, quantity = 2), plate(20.0, quantity = 2), plate(10.0, quantity = 4))
        assertEquals(listOf(20.0 to 1, 10.0 to 2), loaded(100.0, 20.0, limited).side())
    }

    @Test
    fun `fewer plates win over heavier ones`() {
        // 40 a side: 20 + 20 is two plates, 25 + 10 + 5 is three.
        val result = loaded(100.0, 20.0, listOf(plate(25.0), plate(20.0), plate(10.0), plate(5.0)))

        assertEquals(listOf(20.0 to 2), result.side())
    }

    @Test
    fun `each side gets half the quantity, rounded down`() {
        // Three 20s: one a side. The second 20 a side has to come from 10s.
        assertEquals(
            listOf(20.0 to 1, 10.0 to 2),
            loaded(100.0, 20.0, listOf(plate(20.0, quantity = 3), plate(10.0))).side(),
        )
        // Two 20s: one a side as well.
        assertEquals(
            listOf(20.0 to 1, 10.0 to 2),
            loaded(100.0, 20.0, listOf(plate(20.0, quantity = 2), plate(10.0))).side(),
        )
        // Four 20s: two a side.
        assertEquals(listOf(20.0 to 2), loaded(100.0, 20.0, listOf(plate(20.0, quantity = 4), plate(10.0))).side())
    }

    @Test
    fun `a single plate, no plates and a plate that is off are not used`() {
        for (unusable in listOf(plate(20.0, quantity = 1), plate(20.0, quantity = 0), plate(20.0, isEnabled = false))) {
            assertEquals(
                "$unusable",
                listOf(10.0 to 4),
                loaded(100.0, 20.0, listOf(unusable, plate(10.0))).side(),
            )
        }
    }

    @Test
    fun `switching a default plate off changes the load`() {
        val without25 = kilograms.map { if (it.weight == 25.0) it.copy(isEnabled = false) else it }

        assertEquals(listOf(25.0 to 1, 15.0 to 1), loaded(100.0, 20.0, kilograms).side())
        assertEquals(listOf(20.0 to 2), loaded(100.0, 20.0, without25).side())
    }

    @Test
    fun `an unreachable weight gives the closest lower loadable weight and the remainder`() {
        // 0.15 a side cannot be made with plates of 0.25 and more: the bar alone is the closest.
        val barAlone = loaded(20.3, 20.0, kilograms)
        assertEquals(emptyList<PlateCount>(), barAlone.plates)
        assertEquals(20.0, barAlone.loaded, 0.0)
        assertEquals(0.3, barAlone.remainder, 1e-9)

        // Only two 20s a side: 120 is 100 and 20 short.
        val limited = loaded(120.0, 20.0, listOf(plate(20.0, quantity = 4)))
        assertEquals(listOf(20.0 to 2), limited.side())
        assertEquals(100.0, limited.loaded, 0.0)
        assertEquals(20.0, limited.remainder, 0.0)

        // 103.3 kg: 41.65 a side, 41.5 is the closest (25 + 15 + 1.25 + 0.25), 103 kg loaded, 0.3 kg short.
        val fine = loaded(103.3, 20.0, kilograms)
        assertEquals(listOf(25.0 to 1, 15.0 to 1, 1.25 to 1, 0.25 to 1), fine.side())
        assertEquals(103.0, fine.loaded, 0.0)
        assertEquals(0.3, fine.remainder, 1e-9)
        assertEquals(false, fine.isExact)
    }

    @Test
    fun `an odd hundredth cannot be split over two sides`() {
        // 100.01 kg would need 40.005 a side: 40 a side, 0.01 short.
        val result = loaded(100.01, 20.0, kilograms)

        assertEquals(100.0, result.loaded, 0.0)
        assertEquals(0.01, result.remainder, 1e-9)
    }

    @Test
    fun `a target beyond every plate loads them all`() {
        val result = loaded(1000.0, 20.0, listOf(plate(20.0, quantity = 4), plate(5.0, quantity = 3)))

        assertEquals(listOf(20.0 to 2, 5.0 to 1), result.side())
        assertEquals(110.0, result.loaded, 0.0)
        assertEquals(890.0, result.remainder, 0.0)
    }

    @Test
    fun `no plates at all leaves the bar alone`() {
        val result = loaded(60.0, 20.0, emptyList())

        assertEquals(emptyList<PlateCount>(), result.plates)
        assertEquals(20.0, result.loaded, 0.0)
        assertEquals(40.0, result.remainder, 0.0)
    }

    @Test
    fun `a target below the bar and one equal to it are their own results`() {
        assertEquals(PlateResult.BelowBar(bar = 20.0, shortBy = 5.0), PlateCalculator.calculate(15.0, 20.0, kilograms))
        assertEquals(
            PlateResult.BelowBar(bar = 45.0, shortBy = 0.25),
            PlateCalculator.calculate(44.75, 45.0, pounds),
        )
        assertEquals(PlateResult.BarOnly(bar = 20.0), PlateCalculator.calculate(20.0, 20.0, kilograms))
        assertEquals(PlateResult.BarOnly(bar = 45.0), PlateCalculator.calculate(45.0, 45.0, pounds))
    }

    @Test
    fun `no target gives no result`() {
        assertNull(PlateCalculator.calculate(0.0, 20.0, kilograms))
        assertNull(PlateCalculator.calculate(-5.0, 20.0, kilograms))
    }

    @Test
    fun `fractional plates add up exactly`() {
        val small = listOf(plate(1.25), plate(0.25))
        // 1.5 a side: 1.25 + 0.25, exactly, without a remainder of floating-point dust.
        val result = loaded(23.0, 20.0, small)
        assertEquals(listOf(1.25 to 1, 0.25 to 1), result.side())
        assertEquals(0.0, result.remainder, 0.0)

        // 0.1 + 0.2 is not 0.3 in binary floating point; the calculator works in hundredths.
        val tenths = listOf(plate(0.2), plate(0.1))
        val exact = loaded(20.6, 20.0, tenths)
        assertEquals(listOf(0.2 to 1, 0.1 to 1), exact.side())
        assertEquals(0.0, exact.remainder, 0.0)
        assertEquals(20.6, exact.loaded, 0.0)

        // 2 a side: a 1.25 and three 0.25s (eight 0.25s would be more, and only five a side are there).
        assertEquals(listOf(1.25 to 1, 0.25 to 3), loaded(24.0, 20.0, small).side())
    }

    @Test
    fun `two plates of the same weight count as one weight with their quantities added`() {
        val twice = listOf(plate(20.0, quantity = 2), plate(20.0, quantity = 2).copy(color = 7))

        val result = loaded(100.0, 20.0, twice)

        assertEquals(listOf(20.0 to 2), result.side())
        assertEquals(2000, result.plates.single().color)
    }

    @Test
    fun `a target above the maximum is calculated as the maximum`() {
        val result = loaded(5000.0, 20.0, listOf(plate(50.0, quantity = 100)))

        // 2000 kg: 990 a side, of which 19 plates of 50 make 950; 1920 kg loaded, 80 kg short of 2000.
        assertEquals(listOf(50.0 to 19), result.side())
        assertEquals(1920.0, result.loaded, 0.0)
        assertEquals(80.0, result.remainder, 0.0)
    }

    @Test
    fun `the result matches an exhaustive search on small plate sets`() {
        val weights = listOf(0.25, 0.5, 1.0, 1.25, 2.5, 5.0, 7.5, 10.0, 15.0, 20.0, 25.0)
        val random = Random(31)
        repeat(400) { round ->
            val chosen = weights.shuffled(random).take(random.nextInt(1, 5))
            val plates = chosen.map { plate(it, quantity = random.nextInt(0, 8)) }
            val bar = listOf(0.0, 10.0, 15.0, 20.0)[random.nextInt(4)]
            val target = bar + random.nextInt(0, 16000) / 100.0
            val result = PlateCalculator.calculate(target, bar, plates)
            if (target <= bar) return@repeat
            val expected = bruteForce(target, bar, plates)
            assertEquals("round $round: $plates for $target on $bar", expected, result.side())
        }
    }

    /**
     * Every way to load a side, the heaviest that does not pass the target, then the fewest plates, then the
     * heaviest plates first: the rule written out as plainly as possible.
     */
    private fun bruteForce(
        target: Double,
        bar: Double,
        plates: List<Plate>,
    ): List<Pair<Double, Int>> {
        val usable = plates.filter { it.perSide > 0 }.sortedByDescending { it.weight }
        val sideLimit = PlateRules.hundredths(target - bar) / 2
        var combinations = listOf(emptyList<Int>())
        for (plate in usable) combinations = combinations.flatMap { counts -> (0..plate.perSide).map { counts + it } }

        fun total(counts: List<Int>) = usable.indices.sumOf { PlateRules.hundredths(usable[it].weight) * counts[it] }

        // The plates of one side heaviest first; lists with as many plates compare plate by plate.
        fun heaviestFirst(counts: List<Int>) =
            usable.indices.flatMap { index -> List(counts[index]) { usable[index].weight } }

        val lexicographic =
            Comparator<List<Double>> { first, second ->
                first.zip(second).map { (a, b) -> b.compareTo(a) }.firstOrNull { it != 0 } ?: 0
            }
        val chosen =
            combinations
                .filter { total(it) <= sideLimit }
                .sortedWith(
                    compareByDescending<List<Int>> { total(it) }
                        .thenBy { it.sum() }
                        .thenComparing({ heaviestFirst(it) }, lexicographic),
                ).first()
        return usable.indices.filter { chosen[it] > 0 }.map { usable[it].weight to chosen[it] }
    }
}

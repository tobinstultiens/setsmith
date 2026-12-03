package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.ExpectedBest
import io.github.tobinstultiens.setsmith.core.domain.fixture.ExpectedStatistics
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureStatistics
import io.github.tobinstultiens.setsmith.core.domain.fixture.StatisticsCase
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

private const val TOLERANCE = 0.00005

private fun assertBest(
    label: String,
    expected: ExpectedBest?,
    actual: StatisticBest?,
) {
    if (expected == null) {
        assertNull("$label should be absent", actual)
    } else {
        assertNotNull("$label should be present", actual)
        assertEquals("$label value", expected.value, actual!!.value, TOLERANCE)
        assertEquals("$label set", expected.setId, actual.set.id)
    }
}

private fun assertValue(
    label: String,
    expected: Number?,
    actual: Number?,
) {
    if (expected == null) {
        assertNull("$label should be absent", actual)
    } else {
        assertNotNull("$label should be present", actual)
        assertEquals("$label", expected.toDouble(), actual!!.toDouble(), TOLERANCE)
    }
}

private fun assertMatches(
    expected: ExpectedStatistics?,
    actual: ExerciseStatistics?,
) {
    if (expected == null) {
        assertNull("an empty period has no statistics", actual)
        return
    }
    assertNotNull("the period has sets", actual)
    actual!!
    assertEquals("workouts", expected.workouts, actual.workouts)
    assertEquals("sets", expected.sets, actual.sets)
    assertValue("reps", expected.reps, actual.reps)
    assertValue("volume", expected.volumeKg, actual.volumeKg)
    assertValue("total weight", expected.weightKg, actual.weightKg)
    assertValue("distance", expected.distanceMetres, actual.distanceMetres)
    assertEquals("distance unit", expected.distanceUnit, actual.distanceUnit)
    assertValue("time", expected.durationSeconds, actual.durationSeconds)
    assertBest("max weight", expected.maxWeight, actual.maxWeight)
    assertBest("max reps", expected.maxReps, actual.maxReps)
    assertBest("max set volume", expected.maxSetVolume, actual.maxSetVolume)
    assertBest("best 1RM", expected.bestOneRepMax, actual.bestOneRepMax)
    assertBest("max distance", expected.maxDistance, actual.maxDistance)
    assertBest("max time", expected.maxTime, actual.maxTime)
    assertBest("max speed", expected.maxSpeed, actual.maxSpeed)
    assertBest("best pace", expected.bestPace, actual.bestPace)
    assertEquals("pace unit", expected.paceUnit, actual.paceUnit)
}

/** Every period of [FixtureStatistics] against the statistics the calculation gives, kg and lb exercises alike. */
@RunWith(Parameterized::class)
class FixtureStatisticsTest(
    private val case: StatisticsCase,
) {
    @Test
    fun `the statistics are the hand worked ones`() {
        val exercise = FixtureDataset.exercises.first { it.id == case.exerciseId }
        val period = StatisticsPeriods.span(case.kind, case.day, case.weekStart, case.custom)

        val actual = ExerciseStatistics.of(exercise.type, FixtureDataset.setsOf(exercise), period, case.system)

        assertMatches(case.expected, actual)
    }

    @Test
    fun `the order the sets come in does not matter`() {
        val exercise = FixtureDataset.exercises.first { it.id == case.exerciseId }
        val period = StatisticsPeriods.span(case.kind, case.day, case.weekStart, case.custom)

        val actual =
            ExerciseStatistics.of(exercise.type, FixtureDataset.setsOf(exercise).reversed(), period, case.system)

        assertMatches(case.expected, actual)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any>> = FixtureStatistics.cases.map { arrayOf(it) }
    }
}

/** The ten exercise types: which statistics each one has. */
@RunWith(Parameterized::class)
class StatisticsPerTypeTest(
    private val type: ExerciseType,
) {
    private val day = LocalDate.of(2026, 9, 1)
    private val everything =
        WorkoutSet(
            id = 1,
            exerciseId = 1,
            date = day,
            order = 1,
            weightKg = 50.0,
            reps = 5,
            distanceMetres = 5000.0,
            distanceUnit = DistanceUnit.KILOMETRES,
            durationSeconds = 1500,
        )

    @Test
    fun `a type has the totals and maxima of the values it records and nothing else`() {
        val stats = ExerciseStatistics.of(type, listOf(everything), DateSpan(day, day), UnitSystem.METRIC)!!

        assertEquals(1, stats.workouts)
        assertEquals(1, stats.sets)
        val weightAndReps = type.hasWeight && type.hasReps
        assertEquals(type.hasReps, stats.reps != null)
        assertEquals(weightAndReps, stats.volumeKg != null)
        assertEquals(type.hasWeight && !type.hasReps, stats.weightKg != null)
        assertEquals(type.hasDistance, stats.distanceMetres != null)
        assertEquals(type.hasDistance, stats.distanceUnit != null)
        assertEquals(type.hasTime, stats.durationSeconds != null)
        assertEquals(type.hasWeight, stats.maxWeight != null)
        assertEquals(type.hasReps, stats.maxReps != null)
        assertEquals(weightAndReps, stats.maxSetVolume != null)
        assertEquals(weightAndReps, stats.bestOneRepMax != null)
        assertEquals(type.hasDistance, stats.maxDistance != null)
        assertEquals(type.hasTime, stats.maxTime != null)
        val speed = type == ExerciseType.DISTANCE_AND_TIME
        assertEquals(speed, stats.maxSpeed != null)
        assertEquals(speed, stats.bestPace != null)
        assertEquals(speed, stats.paceUnit != null)
    }

    @Test
    fun `a type with every value zero has totals of zero and no maximum`() {
        val zero = everything.copy(weightKg = 0.0, reps = 0, distanceMetres = 0.0, durationSeconds = 0)

        val stats = ExerciseStatistics.of(type, listOf(zero), DateSpan.Unbounded, UnitSystem.METRIC)!!

        assertEquals(1, stats.sets)
        listOf(
            stats.maxWeight,
            stats.maxReps,
            stats.maxSetVolume,
            stats.bestOneRepMax,
            stats.maxDistance,
            stats.maxTime,
            stats.maxSpeed,
            stats.bestPace,
        ).forEach { assertNull(it) }
        assertTrue((stats.reps ?: 0) == 0 && (stats.durationSeconds ?: 0L) == 0L)
    }

    @Test
    fun `no sets in the period gives no statistics`() {
        assertNull(ExerciseStatistics.of(type, listOf(everything), DateSpan(day.plusDays(1), null), UnitSystem.METRIC))
        assertNull(ExerciseStatistics.of(type, emptyList(), DateSpan.Unbounded, UnitSystem.METRIC))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun types(): List<ExerciseType> = ExerciseType.entries
    }
}

/** The rules at the edges that the fixture does not show. */
class ExerciseStatisticsRulesTest {
    private val day = LocalDate.of(2026, 9, 1)
    private val everything = DateSpan.Unbounded

    private fun lifted(
        id: Long,
        weight: Double,
        reps: Int,
        date: LocalDate = day,
        order: Int = 1,
    ) = WorkoutSet(id = id, exerciseId = 1, date = date, order = order, weightKg = weight, reps = reps)

    private fun run(
        id: Long,
        metres: Double,
        seconds: Long,
        unit: DistanceUnit,
        date: LocalDate = day,
        order: Int = 1,
    ) = WorkoutSet(
        id = id,
        exerciseId = 3,
        date = date,
        order = order,
        distanceMetres = metres,
        durationSeconds = seconds,
        distanceUnit = unit,
    )

    private fun weightAndReps(sets: List<WorkoutSet>) =
        ExerciseStatistics.of(ExerciseType.WEIGHT_AND_REPS, sets, everything, UnitSystem.METRIC)!!

    private fun distanceAndTime(
        sets: List<WorkoutSet>,
        system: UnitSystem = UnitSystem.METRIC,
    ) = ExerciseStatistics.of(ExerciseType.DISTANCE_AND_TIME, sets, everything, system)!!

    @Test
    fun `a set without weight counts as a set and as reps but adds nothing to the volume and has no estimate`() {
        val stats = weightAndReps(listOf(lifted(1, 0.0, 12), lifted(2, 60.0, 5, order = 2)))

        assertEquals(2, stats.sets)
        assertEquals(17, stats.reps)
        assertEquals(300.0, stats.volumeKg!!, 0.0)
        assertEquals(12.0, stats.maxReps!!.value, 0.0)
        assertEquals(1L, stats.maxReps!!.set.id)
        assertEquals(2L, stats.maxWeight!!.set.id)
        assertEquals(2L, stats.maxSetVolume!!.set.id)
        assertEquals(2L, stats.bestOneRepMax!!.set.id)
    }

    @Test
    fun `only sets without weight give no weight, volume or estimate maximum`() {
        val stats = weightAndReps(listOf(lifted(1, 0.0, 12), lifted(2, 0.0, 20)))

        assertEquals(32, stats.reps)
        assertEquals(0.0, stats.volumeKg!!, 0.0)
        assertNull(stats.maxWeight)
        assertNull(stats.maxSetVolume)
        assertNull(stats.bestOneRepMax)
        assertEquals(2L, stats.maxReps!!.set.id)
    }

    @Test
    fun `the best estimate has no rep cap`() {
        // 70 x 16 = 70 x (1 + 16 / 30) = 107.33; with 90 x 4 = 98.19 below it.
        val stats = weightAndReps(listOf(lifted(1, 90.0, 4), lifted(2, 70.0, 16)))

        assertEquals(2L, stats.bestOneRepMax!!.set.id)
        assertEquals(107.3333, stats.bestOneRepMax!!.value, TOLERANCE)
    }

    @Test
    fun `a tie goes to the earliest set by date, then position in the day, then id`() {
        val earlier = day.minusDays(1)
        val sets =
            listOf(
                lifted(9, 80.0, 5, date = day, order = 1),
                lifted(8, 80.0, 5, date = day, order = 2),
                lifted(7, 80.0, 5, date = earlier, order = 3),
                lifted(5, 80.0, 5, date = earlier, order = 3),
            )

        val stats = weightAndReps(sets)

        assertEquals(5L, stats.maxWeight!!.set.id)
        assertEquals(5L, stats.maxReps!!.set.id)
        assertEquals(5L, stats.maxSetVolume!!.set.id)
        assertEquals(5L, stats.bestOneRepMax!!.set.id)
        assertEquals(weightAndReps(sets.reversed()), stats)
    }

    @Test
    fun `values equal at four decimals tie`() {
        // 0.1 x 3 and 0.3 x 1 differ in floating point (0.30000000000000004) but are both 0.3.
        val stats = weightAndReps(listOf(lifted(2, 0.1, 3, order = 2), lifted(1, 0.3, 1, order = 1)))

        assertEquals(1L, stats.maxSetVolume!!.set.id)
    }

    @Test
    fun `the volume of weight and reps is summed before it is rounded, like the history totals`() {
        val sets = listOf(lifted(1, 83.9146, 5), lifted(2, 92.9864, 5, order = 2))
        val expected = WorkoutTotals.of(ExerciseType.WEIGHT_AND_REPS, sets).volumeKg

        assertEquals(expected, weightAndReps(sets).volumeKg)
    }

    @Test
    fun `the distance of mixed units is totalled in metres and shown in the unit of the most recent set`() {
        val sets =
            listOf(
                run(1, 5000.0, 1800, DistanceUnit.KILOMETRES, date = day.minusDays(2)),
                run(2, 1609.344, 600, DistanceUnit.MILES, date = day.minusDays(1)),
                run(3, 400.0, 100, DistanceUnit.METRES, date = day),
            )

        assertEquals(DistanceUnit.METRES, distanceAndTime(sets).distanceUnit)
        assertEquals(7009.344, distanceAndTime(sets).distanceMetres!!, 0.0)
        assertEquals(DistanceUnit.MILES, distanceAndTime(sets.take(2)).distanceUnit)
        assertEquals(DistanceUnit.KILOMETRES, distanceAndTime(sets.take(1)).distanceUnit)
    }

    @Test
    fun `the most recent set decides the unit by date, then position, then id`() {
        val sets =
            listOf(
                run(1, 1000.0, 300, DistanceUnit.KILOMETRES, order = 1),
                run(2, 1609.344, 600, DistanceUnit.MILES, order = 2),
                run(3, 1000.0, 300, DistanceUnit.FEET, order = 2),
            )

        // Set 3 is the latest: same position as set 2 but the higher id.
        assertEquals(DistanceUnit.FEET, distanceAndTime(sets).distanceUnit)
        assertEquals(DistanceUnit.MILES, distanceAndTime(sets.take(2)).distanceUnit)
    }

    @Test
    fun `speed and pace are measured in one unit for the period, the same numbers SetDetails gives for that unit`() {
        // 5 km in 25:00 is 12 km/h and 300 s/km; 1 mi in 8:00 is 7.5 mph, or 12.0701 km/h and 298 s/km.
        val km = run(1, 5000.0, 1500, DistanceUnit.KILOMETRES, date = day.minusDays(1))
        val mile = run(2, 1609.344, 480, DistanceUnit.MILES)

        val inMiles = distanceAndTime(listOf(km, mile))
        assertEquals(PaceUnit.MILE, inMiles.paceUnit)
        assertEquals(SetDetails.speedAndPaceIn(mile, PaceUnit.MILE)!!.speed, inMiles.maxSpeed!!.value, 0.0)
        assertEquals(7.5, inMiles.maxSpeed!!.value, 0.0)
        assertEquals(2L, inMiles.maxSpeed!!.set.id)
        assertEquals(480.0, inMiles.bestPace!!.value, 0.0)

        val inKm = distanceAndTime(listOf(mile, km.copy(date = day.plusDays(1))))
        assertEquals(PaceUnit.KILOMETRE, inKm.paceUnit)
        assertEquals(12.07, inKm.maxSpeed!!.value, 0.0)
        assertEquals(2L, inKm.maxSpeed!!.set.id)
        assertEquals(298.0, inKm.bestPace!!.value, 0.0)
    }

    @Test
    fun `a set entered in a single unit gives what SetDetails gives`() {
        val set = run(1, 10000.0, 3000, DistanceUnit.KILOMETRES)
        val details = SetDetails.of(ExerciseType.DISTANCE_AND_TIME, set, UnitSystem.METRIC).speedAndPace!!

        val stats = distanceAndTime(listOf(set))

        assertEquals(details.speed, stats.maxSpeed!!.value, 0.0)
        assertEquals(details.paceSeconds.toDouble(), stats.bestPace!!.value, 0.0)
        assertEquals(details.unit, stats.paceUnit)
    }

    @Test
    fun `metres and feet follow the unit system for speed and pace`() {
        val set = run(1, 5000.0, 1500, DistanceUnit.METRES)

        assertEquals(PaceUnit.KILOMETRE, distanceAndTime(listOf(set), UnitSystem.METRIC).paceUnit)
        assertEquals(PaceUnit.MILE, distanceAndTime(listOf(set), UnitSystem.IMPERIAL).paceUnit)
        assertEquals(12.0, distanceAndTime(listOf(set), UnitSystem.METRIC).maxSpeed!!.value, 0.0)
        assertEquals(7.46, distanceAndTime(listOf(set), UnitSystem.IMPERIAL).maxSpeed!!.value, 0.0)
    }

    @Test
    fun `sets without a distance or without a time have no speed or pace and the others still do`() {
        val sets =
            listOf(
                run(1, 0.0, 600, DistanceUnit.KILOMETRES),
                run(2, 3000.0, 0, DistanceUnit.KILOMETRES, order = 2),
                run(3, 1000.0, 300, DistanceUnit.KILOMETRES, order = 3),
            )

        val stats = distanceAndTime(sets)

        assertEquals(3, stats.sets)
        assertEquals(3L, stats.maxSpeed!!.set.id)
        assertEquals(3L, stats.bestPace!!.set.id)
        assertEquals(3000.0, stats.maxDistance!!.value, 0.0)
        assertEquals(600.0, stats.maxTime!!.value, 0.0)
    }

    @Test
    fun `a run with no distance or no time at all has no speed and no pace`() {
        val stats = distanceAndTime(listOf(run(1, 0.0, 600, DistanceUnit.KILOMETRES)))

        assertNull(stats.maxSpeed)
        assertNull(stats.bestPace)
        assertNull(stats.maxDistance)
        assertEquals(600L, stats.durationSeconds)
    }

    @Test
    fun `the best pace is the lowest, a tie goes to the earliest set`() {
        val sets =
            listOf(
                run(1, 5000.0, 1700, DistanceUnit.KILOMETRES, date = day.minusDays(1)),
                run(2, 5000.0, 1500, DistanceUnit.KILOMETRES, date = day),
                run(3, 5000.0, 1500, DistanceUnit.KILOMETRES, date = day.plusDays(1)),
            )

        val stats = distanceAndTime(sets)

        assertEquals(300.0, stats.bestPace!!.value, 0.0)
        assertEquals(2L, stats.bestPace!!.set.id)
        assertEquals(2L, stats.maxSpeed!!.set.id)
    }

    @Test
    fun `only the sets inside the period count, both ends included`() {
        val sets = (0L..4L).map { lifted(it + 1, 50.0 + it, 5, date = day.plusDays(it)) }

        val stats =
            ExerciseStatistics.of(
                ExerciseType.WEIGHT_AND_REPS,
                sets,
                DateSpan(day.plusDays(1), day.plusDays(3)),
                UnitSystem.METRIC,
            )!!

        assertEquals(3, stats.sets)
        assertEquals(3, stats.workouts)
        // Weights 51, 52 and 53 kg, five reps each: 780.
        assertEquals(53.0, stats.maxWeight!!.value, 0.0)
        assertEquals((51 + 52 + 53) * 5.0, stats.volumeKg!!, 0.0)
    }

    @Test
    fun `a span that starts after it ends has no statistics`() {
        val inverted = DateSpan(day.plusDays(1), day.minusDays(1))

        val sets = listOf(lifted(1, 50.0, 5))
        assertNull(ExerciseStatistics.of(ExerciseType.WEIGHT_AND_REPS, sets, inverted, UnitSystem.METRIC))
    }

    @Test
    fun `workouts are the days with a set, however many sets a day has`() {
        val sets = listOf(lifted(1, 50.0, 5), lifted(2, 50.0, 5, order = 2), lifted(3, 50.0, 5, date = day.plusDays(1)))

        val stats = weightAndReps(sets)

        assertEquals(2, stats.workouts)
        assertEquals(3, stats.sets)
    }
}

package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

private fun set(
    weightKg: Double = 0.0,
    reps: Int = 0,
    metres: Double = 0.0,
    seconds: Long = 0,
    unit: DistanceUnit = DistanceUnit.METRES,
) = WorkoutSet(
    exerciseId = 1,
    date = LocalDate.of(2026, 12, 2),
    weightKg = weightKg,
    reps = reps,
    distanceMetres = metres,
    durationSeconds = seconds,
    distanceUnit = unit,
)

/** Which details a set has, for each of the ten exercise types. */
@RunWith(Parameterized::class)
class SetDetailsAllTypesTest(
    private val type: ExerciseType,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun types(): List<ExerciseType> = ExerciseType.entries
    }

    @Test
    fun `volume is for weight and reps, speed for distance and time, nothing else`() {
        val details =
            SetDetails.of(
                type,
                set(weightKg = 100.0, reps = 5, metres = 5_000.0, seconds = 1_500, unit = DistanceUnit.KILOMETRES),
                UnitSystem.METRIC,
            )

        assertEquals(type == ExerciseType.WEIGHT_AND_REPS, details.volumeKg != null)
        assertEquals(type == ExerciseType.DISTANCE_AND_TIME, details.speedAndPace != null)
        if (type == ExerciseType.WEIGHT_AND_REPS) assertEquals(500.0, details.volumeKg!!, 0.0)
    }
}

class SetDetailsTest {
    private val running = ExerciseType.DISTANCE_AND_TIME

    private fun pace(
        set: WorkoutSet,
        system: UnitSystem,
    ) = SetDetails.of(running, set, system).speedAndPace

    @Test
    fun `5 km in 25 minutes entered in km`() {
        val result = pace(set(metres = 5_000.0, seconds = 1_500, unit = DistanceUnit.KILOMETRES), UnitSystem.IMPERIAL)!!

        // Entered in km, so km even when the app is imperial.
        assertEquals(PaceUnit.KILOMETRE, result.unit)
        assertEquals(12.0, result.speed, 0.0)
        assertEquals(300, result.paceSeconds)
    }

    @Test
    fun `3 mi in 30 minutes entered in mi`() {
        val result = pace(set(metres = 3 * 1_609.344, seconds = 1_800, unit = DistanceUnit.MILES), UnitSystem.METRIC)!!

        assertEquals(PaceUnit.MILE, result.unit)
        assertEquals(6.0, result.speed, 0.0)
        assertEquals(600, result.paceSeconds)
    }

    @Test
    fun `metres follow the app unit system`() {
        val set = set(metres = 400.0, seconds = 100, unit = DistanceUnit.METRES)

        val metric = pace(set, UnitSystem.METRIC)!!
        val imperial = pace(set, UnitSystem.IMPERIAL)!!

        // 0.4 km in 100 s = 14.4 km/h, 250 s/km.
        assertEquals(PaceUnit.KILOMETRE, metric.unit)
        assertEquals(14.4, metric.speed, 0.0)
        assertEquals(250, metric.paceSeconds)
        // 400 m = 0.248548 mi: 8.95 mph, 402 s/mi.
        assertEquals(PaceUnit.MILE, imperial.unit)
        assertEquals(8.95, imperial.speed, 0.0)
        assertEquals(402, imperial.paceSeconds)
    }

    @Test
    fun `feet follow the app unit system`() {
        val set = set(metres = 1_000 * 0.3048, seconds = 60, unit = DistanceUnit.FEET)

        assertEquals(PaceUnit.KILOMETRE, pace(set, UnitSystem.METRIC)!!.unit)
        val imperial = pace(set, UnitSystem.IMPERIAL)!!
        // 1000 ft = 0.189394 mi in 60 s = 11.36 mph; 317 s/mi.
        assertEquals(PaceUnit.MILE, imperial.unit)
        assertEquals(11.36, imperial.speed, 0.0)
        assertEquals(317, imperial.paceSeconds)
    }

    @Test
    fun `a zero duration or a zero distance gives no speed and pace`() {
        assertNull(pace(set(metres = 5_000.0, seconds = 0, unit = DistanceUnit.KILOMETRES), UnitSystem.METRIC))
        assertNull(pace(set(metres = 0.0, seconds = 600, unit = DistanceUnit.KILOMETRES), UnitSystem.METRIC))
        assertNull(pace(set(), UnitSystem.METRIC))
    }

    @Test
    fun `a tiny distance still gives numbers`() {
        assertNotNull(pace(set(metres = 0.0001, seconds = 1), UnitSystem.METRIC))
    }

    @Test
    fun `volume of a weight and reps set, also with zero weight`() {
        val type = ExerciseType.WEIGHT_AND_REPS

        assertEquals(990.0, SetDetails.of(type, set(weightKg = 82.5, reps = 12), UnitSystem.METRIC).volumeKg!!, 0.0)
        assertEquals(0.0, SetDetails.of(type, set(weightKg = 0.0, reps = 12), UnitSystem.METRIC).volumeKg!!, 0.0)
    }

    @Test
    fun `only weight and reps sets have an estimated 1RM, and not without weight or reps`() {
        val weightAndReps = ExerciseType.WEIGHT_AND_REPS

        assertEquals(
            73.26,
            UnitConverter.toDisplayWeight(
                SetDetails.of(weightAndReps, set(weightKg = 59.0, reps = 8), UnitSystem.METRIC).oneRepMaxKg!!,
                UnitSystem.METRIC,
            ),
            0.0,
        )
        assertNull(SetDetails.of(weightAndReps, set(weightKg = 0.0, reps = 12), UnitSystem.METRIC).oneRepMaxKg)
        assertNull(SetDetails.of(weightAndReps, set(weightKg = 50.0, reps = 0), UnitSystem.METRIC).oneRepMaxKg)
        for (type in ExerciseType.entries - weightAndReps) {
            assertNull(type.name, SetDetails.of(type, set(weightKg = 59.0, reps = 8), UnitSystem.METRIC).oneRepMaxKg)
        }
    }
}

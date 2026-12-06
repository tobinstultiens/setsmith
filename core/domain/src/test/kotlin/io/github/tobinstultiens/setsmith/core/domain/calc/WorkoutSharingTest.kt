package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** What a shared workout contains and in which order (LOG-08); the text itself is pinned in the app's tests. */
class WorkoutSharingTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat =
        Exercise(
            id = 2,
            name = "Squat",
            categoryId = 2,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.POUNDS,
        )
    private val run = Exercise(id = 3, name = "Run", categoryId = 3, type = ExerciseType.DISTANCE_AND_TIME)
    private val exercises = listOf(bench, squat, run)

    private val sets =
        listOf(
            WorkoutSet(
                id = 1,
                exerciseId = 2,
                date = day,
                order = 1,
                weightKg = 102.0582,
                reps = 5,
                exercisePosition = 1,
            ),
            WorkoutSet(id = 2, exerciseId = 1, date = day, order = 2, weightKg = 82.5, reps = 6, exercisePosition = 0),
            WorkoutSet(
                id = 3,
                exerciseId = 1,
                date = day,
                order = 1,
                weightKg = 80.0,
                reps = 8,
                comment = "Paused",
                exercisePosition = 0,
            ),
            WorkoutSet(
                id = 4,
                exerciseId = 3,
                date = day,
                order = 1,
                distanceMetres = 5000.0,
                distanceUnit = DistanceUnit.KILOMETRES,
                durationSeconds = 1500,
                exercisePosition = 2,
            ),
            WorkoutSet(id = 5, exerciseId = 1, date = day.minusDays(1), order = 1, weightKg = 200.0, reps = 1),
        )

    private fun share(
        options: WorkoutShareOptions,
        system: UnitSystem = UnitSystem.METRIC,
    ) = WorkoutSharing.content(day, sets, exercises, "Short on time", system, options)

    @Test
    fun `exercises in the day's order, sets numbered in set order with their comments, other days left out`() {
        val shared = share(WorkoutShareOptions())

        assertEquals(day, shared.date)
        assertEquals("Short on time", shared.workoutComment)
        assertEquals(listOf("Bench Press", "Squat", "Run"), shared.exercises.map { it.name })
        assertEquals(listOf(3L, 2L), shared.exercises[0].sets.map { it.set.id })
        assertEquals(listOf(1, 2), shared.exercises[0].sets.map { it.number })
        assertEquals(
            "Paused",
            shared.exercises[0]
                .sets[0]
                .set.comment,
        )
        assertEquals(
            listOf(UnitSystem.METRIC, UnitSystem.IMPERIAL, UnitSystem.METRIC),
            shared.exercises.map { it.weightUnits },
        )
        assertNull("neither option: no totals at all", shared.totals)
        assertEquals(listOf(null, null, null), shared.exercises.map { it.setCount })
        assertEquals(listOf(null, null, null), shared.exercises.map { it.volume })
    }

    @Test
    fun `a set's effort is shared while Track effort is on and left out while it is off, nothing else changes`() {
        val withEffort = sets.map { if (it.id == 3L) it.copy(effort = Effort.of(8)) else it }
        val options = WorkoutShareOptions(includeSetCounts = true, includeVolume = true)

        val on = WorkoutSharing.content(day, withEffort, exercises, null, UnitSystem.METRIC, options)
        val off =
            WorkoutSharing.content(day, withEffort, exercises, null, UnitSystem.METRIC, options, includeEffort = false)

        assertEquals(listOf(Effort.of(8), null), on.exercises[0].sets.map { it.set.effort })
        assertEquals(listOf(null, null), off.exercises[0].sets.map { it.set.effort })
        // The effort changes no number: the same sets, counts and volumes either way.
        assertEquals(on.totals, off.totals)
        assertEquals(on.exercises.map { it.volume }, off.exercises.map { it.volume })
        assertEquals(on.exercises.map { it.setCount }, off.exercises.map { it.setCount })
        assertEquals(
            on.exercises.flatMap { it.sets.map { numbered -> numbered.set.copy(effort = null) } },
            off.exercises.flatMap { it.sets.map { numbered -> numbered.set } },
        )
    }

    @Test
    fun `set counts per exercise and for the day`() {
        val shared = share(WorkoutShareOptions(includeSetCounts = true))

        assertEquals(listOf(2, 1, 1), shared.exercises.map { it.setCount })
        assertEquals(SharedDayTotals(setCount = 4), shared.totals)
        assertEquals(listOf(null, null, null), shared.exercises.map { it.volume })
    }

    @Test
    fun `volume per weight-and-reps exercise in its own unit, and for the day in the app's unit`() {
        val shared = share(WorkoutShareOptions(includeVolume = true))

        // Bench: 80 x 8 + 82.5 x 6 = 1135 kg. Squat (in pounds): 102.0582 kg x 5 = 510.291 kg = 1125 lb.
        assertEquals(SharedVolume(1135.0, UnitSystem.METRIC), shared.exercises[0].volume)
        assertEquals(SharedVolume(1125.0, UnitSystem.IMPERIAL), shared.exercises[1].volume)
        assertNull("a run has no volume", shared.exercises[2].volume)
        // The day: 1135 + 510.291 = 1645.291 kg, in the app's unit.
        assertEquals(SharedDayTotals(volume = SharedVolume(1645.29, UnitSystem.METRIC)), shared.totals)
        assertEquals(
            SharedDayTotals(volume = SharedVolume(3627.25, UnitSystem.IMPERIAL)),
            share(WorkoutShareOptions(includeVolume = true), UnitSystem.IMPERIAL).totals,
        )
    }

    @Test
    fun `both options together`() {
        val shared = share(WorkoutShareOptions(includeVolume = true, includeSetCounts = true))

        assertEquals(SharedDayTotals(4, SharedVolume(1645.29, UnitSystem.METRIC)), shared.totals)
        assertEquals(2, shared.exercises[0].setCount)
        assertEquals(SharedVolume(1135.0, UnitSystem.METRIC), shared.exercises[0].volume)
    }

    @Test
    fun `a day without weight-and-reps exercises shares no volume`() {
        val runOnly = sets.filter { it.exerciseId == run.id }
        val shared =
            WorkoutSharing.content(
                day,
                runOnly,
                exercises,
                null,
                UnitSystem.METRIC,
                WorkoutShareOptions(includeVolume = true),
            )

        assertNull(shared.totals)
        assertNull(shared.workoutComment)
        assertEquals(listOf("Run"), shared.exercises.map { it.name })
    }
}

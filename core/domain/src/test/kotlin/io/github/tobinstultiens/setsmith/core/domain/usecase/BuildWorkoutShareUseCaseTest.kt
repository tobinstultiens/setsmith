package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.SharedDayTotals
import io.github.tobinstultiens.setsmith.core.domain.calc.SharedVolume
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/**
 * What "Share workout" shares when only part of the day is ticked (GAP-01): the ticked sets in the day's order,
 * numbered, counted and totalled over what is ticked, with the workout comment and the set comments as before.
 */
class BuildWorkoutShareUseCaseTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row =
        Exercise(
            id = 2,
            name = "Row",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.POUNDS,
        )
    private val run = Exercise(id = 3, name = "Run", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)

    // Bench (1, 2, 3) and Row (4, 5) are a superset in the day's order; the run (6) comes last.
    private val workouts =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(
                        id = 1,
                        exerciseId = 1,
                        date = day,
                        order = 1,
                        weightKg = 80.0,
                        reps = 8,
                        comment = "Paused",
                    ),
                    WorkoutSet(
                        id = 2,
                        exerciseId = 1,
                        date = day,
                        order = 2,
                        weightKg = 82.5,
                        reps = 6,
                        effort = Effort.of(9),
                    ),
                    WorkoutSet(id = 3, exerciseId = 1, date = day, order = 3, weightKg = 85.0, reps = 4),
                    WorkoutSet(
                        id = 4,
                        exerciseId = 2,
                        date = day,
                        order = 1,
                        weightKg = 45.3592,
                        reps = 10,
                        exercisePosition = 1,
                    ),
                    WorkoutSet(
                        id = 5,
                        exerciseId = 2,
                        date = day,
                        order = 2,
                        weightKg = 49.8951,
                        reps = 10,
                        comment = "Strict",
                        exercisePosition = 1,
                    ),
                    WorkoutSet(
                        id = 6,
                        exerciseId = 3,
                        date = day,
                        order = 1,
                        distanceMetres = 5000.0,
                        durationSeconds = 1500,
                        exercisePosition = 2,
                    ),
                ),
            initialComments = listOf(WorkoutComment(day, "Short on time")),
        )
    private val settings = FakeSettingsRepository()
    private val build =
        BuildWorkoutShareUseCase(workouts, FakeExerciseRepository(listOf(bench, row, run)), settings)
    private val both = WorkoutShareOptions(includeVolume = true, includeSetCounts = true)

    @Test
    fun `no selection shares the whole day`() =
        runTest {
            val shared = build(day, both)

            assertEquals(listOf("Bench Press", "Row", "Run"), shared.exercises.map { it.name })
            assertEquals(6, shared.totals?.setCount)
        }

    @Test
    fun `a set's effort is shared while Track effort is on and not while it is off (EFF-02)`() =
        runTest {
            assertEquals(
                Effort.of(9),
                build(day, both)
                    .exercises[0]
                    .sets[1]
                    .set.effort,
            )

            settings.setTrackEffort(false)

            assertEquals(listOf(null, null, null), build(day, both).exercises[0].sets.map { it.set.effort })
            // The stored effort stays.
            assertEquals(Effort.of(9), workouts.getSet(2)?.effort)
        }

    @Test
    fun `one set unticked leaves it out and numbers the rest from 1`() =
        runTest {
            val shared = build(day, both, tickedSetIds = setOf(1, 3, 4, 5, 6))

            val bench = shared.exercises.first()
            assertEquals(listOf(1L, 3L), bench.sets.map { it.set.id })
            assertEquals(listOf(1, 2), bench.sets.map { it.number })
            assertEquals(2, bench.setCount)
            // 80 x 8 + 85 x 4 = 980 kg.
            assertEquals(SharedVolume(980.0, UnitSystem.METRIC), bench.volume)
            assertEquals(5, shared.totals?.setCount)
        }

    @Test
    fun `an exercise without a ticked set is left out entirely`() =
        runTest {
            val shared = build(day, both, tickedSetIds = setOf(4, 5, 6))

            assertEquals(listOf("Row", "Run"), shared.exercises.map { it.name })
            assertEquals(3, shared.totals?.setCount)
        }

    @Test
    fun `part of a superset is shared with the ticked exercises only, in the day's order`() =
        runTest {
            val shared = build(day, both, tickedSetIds = setOf(5, 2))

            assertEquals(listOf("Bench Press", "Row"), shared.exercises.map { it.name })
            assertEquals(listOf(2L), shared.exercises[0].sets.map { it.set.id })
            assertEquals(listOf(5L), shared.exercises[1].sets.map { it.set.id })
        }

    @Test
    fun `set comments follow their sets and the workout comment stays`() =
        runTest {
            val shared = build(day, WorkoutShareOptions(), tickedSetIds = setOf(2, 5))

            assertEquals("Short on time", shared.workoutComment)
            assertEquals(listOf(""), shared.exercises[0].sets.map { it.set.comment })
            assertEquals(listOf("Strict"), shared.exercises[1].sets.map { it.set.comment })
            assertNull("neither option: no totals", shared.totals)
        }

    @Test
    fun `volume totals are over what is ticked, in kg and in lb`() =
        runTest {
            // Row 45.3592 kg x 10 = 453.592 kg, which is 1000 lb in the exercise's own unit.
            val metric = build(day, WorkoutShareOptions(includeVolume = true), tickedSetIds = setOf(1, 4))
            assertEquals(SharedVolume(640.0, UnitSystem.METRIC), metric.exercises[0].volume)
            assertEquals(SharedVolume(1000.0, UnitSystem.IMPERIAL), metric.exercises[1].volume)
            assertEquals(SharedDayTotals(volume = SharedVolume(1093.59, UnitSystem.METRIC)), metric.totals)

            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val imperial = build(day, WorkoutShareOptions(includeVolume = true), tickedSetIds = setOf(1, 4))
            assertEquals(SharedDayTotals(volume = SharedVolume(2410.96, UnitSystem.IMPERIAL)), imperial.totals)
        }

    @Test
    fun `nothing ticked shares no exercises`() =
        runTest {
            val shared = build(day, both, tickedSetIds = emptySet())

            assertEquals(emptyList<String>(), shared.exercises.map { it.name })
            assertNull(shared.totals?.volume)
        }
}

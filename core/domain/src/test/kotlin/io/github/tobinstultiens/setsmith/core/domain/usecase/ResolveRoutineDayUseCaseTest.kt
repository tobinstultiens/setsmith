package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** A routine day resolved for logging (RTN-02), against the fixture dataset's history. */
class ResolveRoutineDayUseCaseTest {
    private val workouts = FakeWorkoutRepository(FixtureDataset.sets)
    private val exercises = FakeExerciseRepository(FixtureDataset.exercises)
    private val routines = FakeRoutineRepository()
    private val resolve =
        ResolveRoutineDayUseCase(routines, routines, exercises, FakeExerciseHistoryRepository(workouts))

    private fun planned(
        weightKg: Double? = null,
        reps: Int? = null,
    ) = PredefinedSetValues(weightKg = weightKg, reps = reps)

    /** A day with the bench press (three planned sets), the run (one blank set) and the plank (no sets). */
    private suspend fun day(): Long {
        val day = routines.addDay(routines.addRoutine(Routine(name = "Fixture")), "A")!!
        routines.addExercisesToDay(
            day,
            listOf(FixtureDataset.benchPress.id, FixtureDataset.run.id, FixtureDataset.plank.id),
        )
        val (bench, run) = routines.observeDayExercises(day).first()
        routines.addPredefinedSet(bench.id, planned())
        routines.addPredefinedSet(bench.id, planned(weightKg = 75.0))
        routines.addPredefinedSet(bench.id, planned(reps = 12))
        routines.addPredefinedSet(run.id, PredefinedSetValues.Blank)
        return day
    }

    @Test
    fun `blank fields come from the last bench workout before the day, fixed ones stay, a later workout is ignored`() =
        runTest {
            val day = day()

            // The bench press was last done before 1 November on 5 October: 90 x 4, then 0 x 12 (bodyweight).
            // Its workouts on 2, 9, 16 November and later are after the logged day and do not count.
            val resolved = resolve(day, LocalDate.of(2026, 11, 1))

            assertEquals(
                listOf(FixtureDataset.benchPress, FixtureDataset.run, FixtureDataset.plank),
                resolved.map { it.exercise },
            )
            assertEquals(
                listOf(
                    planned(90.0, 4),
                    // The weight is fixed; the reps come from the second set; its zero weight was not needed.
                    planned(75.0, 12),
                    // There is no third set that day: the blank weight stays empty.
                    planned(reps = 12),
                ),
                resolved[0].sets,
            )
            // The run's last workout before 1 November was 7 October: 10 km in 4000 s, entered in metres.
            assertEquals(
                listOf(
                    PredefinedSetValues(
                        distanceMetres = 10000.0,
                        distanceUnit = DistanceUnit.METRES,
                        durationSeconds = 4000,
                    ),
                ),
                resolved[1].sets,
            )
            assertEquals(emptyList<PredefinedSetValues>(), resolved[2].sets)
        }

    @Test
    fun `without an earlier workout every blank field stays empty`() =
        runTest {
            val day = day()

            val resolved = resolve(day, LocalDate.of(2026, 8, 3))

            assertEquals(listOf(planned(), planned(weightKg = 75.0), planned(reps = 12)), resolved[0].sets)
            assertEquals(listOf(PredefinedSetValues.Blank), resolved[1].sets)
        }

    @Test
    fun `the logged day itself is not its own last workout`() =
        runTest {
            val day = day()

            // 2 November has 40 x 20 and 20 x 30; logging to that day looks back to 5 October.
            val resolved = resolve(day, LocalDate.of(2026, 11, 2))

            assertEquals(planned(90.0, 4), resolved[0].sets[0])
        }

    @Test
    fun `an exercise deleted from the database is left out`() =
        runTest {
            val day = day()
            exercises.deleteExercise(
                FixtureDataset.run.id,
                exercises.getExerciseContents(FixtureDataset.run.id)!!,
            )

            val resolved = resolve(day, LocalDate.of(2026, 11, 1))

            assertEquals(listOf(FixtureDataset.benchPress, FixtureDataset.plank), resolved.map { it.exercise })
        }
}

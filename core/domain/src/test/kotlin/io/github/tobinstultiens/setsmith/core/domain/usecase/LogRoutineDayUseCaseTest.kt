package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineLogReview
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** "Log all" of a routine day (RTN-03) through the use case and the fakes, on the fixture dataset. */
class LogRoutineDayUseCaseTest {
    private val date = LocalDate.of(2026, 8, 31)
    private val red = CategoryRules.palette[0]
    private val bench = FixtureDataset.benchPress.id
    private val squat = FixtureDataset.squat.id
    private val pushUps = FixtureDataset.pushUps.id
    private val workouts = FakeWorkoutRepository(FixtureDataset.sets)
    private val exercises = FakeExerciseRepository(FixtureDataset.exercises)
    private val typeOf = FixtureDataset.exercises.associate { it.id to it.type }
    private val transfers = FakeWorkoutTransferRepository(workouts, typeOf::get)
    private val log = LogRoutineDayUseCase(transfers, exercises, FakeRoutineRepository())

    private fun exercise(
        routineExerciseId: Long,
        exerciseId: Long,
        vararg sets: PredefinedSetValues,
    ) = LogReviewExercise(routineExerciseId, exerciseId, sets.map { LogReviewSet(it) })

    private val review =
        listOf(
            exercise(10, squat, PredefinedSetValues(100.0, 5), PredefinedSetValues(100.0, 5)),
            exercise(11, bench, PredefinedSetValues(67.5, 5)),
            exercise(12, pushUps, PredefinedSetValues(reps = 20)),
        )

    private fun day() = workouts.allSets.filter { it.date == date }

    @Test
    fun `logging adds the ticked sets after the day's exercises, an exercise already there keeping its place`() =
        runTest {
            val before = WorkoutOrder.exerciseIds(day())

            val result = log(date, review, emptyList())

            assertTrue(result is RoutineLogResult.Logged)
            assertEquals(
                listOf(squat, squat, bench, pushUps),
                (result as RoutineLogResult.Logged).sets.map { it.exerciseId },
            )
            // The bench press was there and keeps its place; the squat and push-ups follow the day's exercises.
            assertEquals(before + listOf(squat, pushUps), WorkoutOrder.exerciseIds(day()))
            val benchSets = day().filter { it.exerciseId == bench }.sortedBy { it.order }
            assertEquals(listOf(65.0, 65.0, 67.5), benchSets.map { it.weightKg })
            assertTrue(result.sets.none { it.isCompleted })
            assertEquals(1, transfers.logRequests.size)
        }

    @Test
    fun `the record marks are right afterwards`() =
        runTest {
            // 300 x 1 on the bench press beats every record it had.
            log(date, listOf(exercise(11, bench, PredefinedSetValues(300.0, 1))), emptyList())

            val marked = workouts.allSets.filter { it.exerciseId == bench && it.isPersonalRecord }
            val logged = day().single { it.exerciseId == bench && it.weightKg == 300.0 }
            assertTrue(logged.isPersonalRecord)
            // 300 x 1 fades the 1-rep record only; the others stand.
            assertTrue(marked.size > 1)
        }

    @Test
    fun `a ticked set without values writes nothing, and nothing ticked is nothing to log`() =
        runTest {
            val blank = review + exercise(13, squat, PredefinedSetValues.Blank)
            val before = workouts.allSets

            assertEquals(RoutineLogResult.MissingValues, log(date, blank, emptyList()))
            val nothing =
                review.indices.fold(
                    review,
                ) { all, index -> RoutineLogReview.withExerciseTicked(all, index, false) }
            assertEquals(RoutineLogResult.NothingToLog, log(date, nothing, emptyList()))
            assertEquals(before, workouts.allSets)
            assertEquals(emptyList<Any>(), transfers.logRequests)
        }

    @Test
    fun `an exercise deleted since the review opened is left out`() =
        runTest {
            val gone = review + exercise(13, 999, PredefinedSetValues.Blank)

            val result = log(date, gone, emptyList()) as RoutineLogResult.Logged

            assertEquals(listOf(squat, squat, bench, pushUps), result.sets.map { it.exerciseId })
        }

    @Test
    fun `supersets are recreated with two members saved, not with one, and never merged into the day's`() =
        runTest {
            val supersets = FakeSupersetRepository(workouts)
            val pair = RoutineSuperset(1, 9, "Legs and push", red, listOf(10, 12), restAfterFullRound = true)
            val half = RoutineSuperset(2, 9, "Half", red, listOf(11, 99))

            log(date, review, listOf(pair, half))

            val created = workouts.supersetsOn(date)
            assertEquals(1, created.size)
            val superset = created.single()
            assertEquals(
                Superset(
                    superset.id,
                    date,
                    "Legs and push",
                    red,
                    true,
                    listOf(squat, pushUps),
                    restAfterFullRound = true,
                ),
                superset,
            )
            // The members stand together in the day.
            val order = WorkoutOrder.exerciseIds(day())
            assertEquals(order.indexOf(squat) + 1, order.indexOf(pushUps))
            // With one member saved: no superset.
            val other = LocalDate.of(2026, 12, 1)
            val unticked = RoutineLogReview.withExerciseTicked(review, 2, false)
            log(other, unticked, listOf(pair))
            assertEquals(emptyList<Superset>(), workouts.supersetsOn(other))
            // Logging again: the members stay in the day's superset (an exercise is in one superset of a day), which
            // is left as it is, not merged into or renamed.
            supersets.updateSuperset(superset.id, SupersetSettings("Renamed", red))
            log(date, review, listOf(pair))
            assertEquals(listOf("Renamed"), workouts.supersetsOn(date).map { it.name })
            assertEquals(listOf(squat, pushUps), workouts.supersetsOn(date).single().exerciseIds)
            assertEquals(emptyList<WorkoutSet>(), workouts.allSets.filter { it.date == date && it.isCompleted })
        }
}

package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * Replace and delete of LOG-07 against the fixture dataset (`docs/definition-of-done.md`): the record marks they
 * leave behind are the ones worked out by hand from the dataset's story.
 */
class WorkoutDayFixtureTest {
    private val bench = FixtureDataset.benchPress
    private val squat = FixtureDataset.squat
    private val workouts = FakeWorkoutRepository(FixtureDataset.sets)
    private val types = FixtureDataset.exercises.associate { it.id to it.type }
    private val rebuild = RebuildPersonalRecordsUseCase(FakeRecordMarkRepository(workouts) { types[it] })
    private val replace =
        ReplaceExerciseInWorkoutUseCase(workouts, FakeExerciseRepository(FixtureDataset.exercises), rebuild)
    private val delete = DeleteExercisesFromWorkoutUseCase(workouts, rebuild)

    @Before
    fun markAsTheAppDoes() =
        runTest {
            FixtureDataset.exercises.forEach { rebuild(it.id) }
            assertEquals(FixtureDataset.expectedRecordSetIdsByExercise.getValue(bench.id), trophies(bench.id))
        }

    private fun trophies(exerciseId: Long) =
        workouts.allSets
            .filter { it.exerciseId == exerciseId && it.isPersonalRecord }
            .map { it.id }
            .toSet()

    @Test
    fun `replacing the bench press of 23 November by the squat hands its 16-rep record to the later tie`() =
        runTest {
            // Set 19 (70 kg x 16) holds the bench press's 16-rep record; set 20 (11-30) is a later tie.
            val result = replace(LocalDate.of(2026, 11, 23), bench.id, squat.id)

            assertEquals(ReplaceExerciseResult.Replaced(1), result)
            assertEquals(setOf(11L, 13L, 15L, 16L, 20L), trophies(bench.id))
            // In the squat's history 70 kg x 16 (154 lb) is a new 16-rep record, and it fades 135 lb x 10 (set 26):
            // the same or more weight at more reps. The kilograms are not converted.
            assertEquals(setOf(19L, 27L, 28L), trophies(squat.id))
            assertEquals(70.0, workouts.getSet(19)!!.weightKg, 0.0)
        }

    @Test
    fun `deleting the bench press of 2 November removes its two high-rep records and leaves the rest`() =
        runTest {
            val date = LocalDate.of(2026, 11, 2)
            val removal = delete.removal(date, listOf(bench.id))
            assertEquals(WorkoutExerciseRemoval(exerciseCount = 1, setCount = 2, commentCount = 0), removal)

            val result = delete(date, listOf(bench.id), removal)

            assertEquals(WorkoutExerciseDeletion.Deleted(removal), result)
            // 40 x 20 (15) and 20 x 30 (16) are gone; nothing they faded is a record again (70 x 16 still fades it).
            assertEquals(setOf(11L, 13L, 19L), trophies(bench.id))
            assertEquals(FixtureDataset.expectedRecordSetIdsByExercise.getValue(squat.id), trophies(squat.id))
        }
}

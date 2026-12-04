package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecordMarkUseCasesTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val workouts = FakeWorkoutRepository()
    private val marks = FakeRecordMarkRepository(workouts)
    private val rebuild = RebuildPersonalRecordsUseCase(marks)
    private val save = SaveSetUseCase(workouts, rebuild, FakeSetAutomation())
    private val update = UpdateSetUseCase(workouts, rebuild)
    private val delete = DeleteSetUseCase(workouts, rebuild)

    private fun saved(result: SaveSetResult) = (result as SaveSetResult.Saved)

    private fun markedIds() = workouts.allSets.filter { it.isPersonalRecord }.map { it.id }

    @Test
    fun `the first set of an exercise is a new record`() =
        runTest {
            val result = saved(save(bench, day, SetValues(weightKg = 80.0, reps = 5)))

            assertTrue(result.isNewRecord)
            assertTrue(result.set.isPersonalRecord)
        }

    @Test
    fun `a heavier set at the same reps is a new record and takes the mark`() =
        runTest {
            val first = saved(save(bench, day, SetValues(weightKg = 80.0, reps = 5)))
            val second = saved(save(bench, day, SetValues(weightKg = 82.5, reps = 5)))

            assertTrue(second.isNewRecord)
            assertEquals(listOf(second.set.id), markedIds())
            assertFalse(workouts.getSet(first.set.id)!!.isPersonalRecord)
        }

    @Test
    fun `a set that only ties a record gets no mark and no notice`() =
        runTest {
            val first = saved(save(bench, day, SetValues(weightKg = 80.0, reps = 5)))
            val tie = saved(save(bench, day, SetValues(weightKg = 80.0, reps = 5)))

            assertFalse(tie.isNewRecord)
            assertFalse(tie.set.isPersonalRecord)
            assertEquals(listOf(first.set.id), markedIds())
        }

    @Test
    fun `a lighter set at a new rep count is a record`() =
        runTest {
            save(bench, day, SetValues(weightKg = 100.0, reps = 3))

            assertTrue(saved(save(bench, day, SetValues(weightKg = 60.0, reps = 12))).isNewRecord)
        }

    @Test
    fun `a set that fades an older record moves the mark and is itself the record`() =
        runTest {
            val old = saved(save(bench, day, SetValues(weightKg = 100.0, reps = 5)))
            val beyond = saved(save(bench, day, SetValues(weightKg = 100.0, reps = 6)))

            assertTrue(beyond.isNewRecord)
            assertEquals(listOf(beyond.set.id), markedIds())
            assertFalse(workouts.getSet(old.set.id)!!.isPersonalRecord)
        }

    @Test
    fun `a bodyweight set is no record`() =
        runTest {
            val result = saved(save(bench, day, SetValues(weightKg = 0.0, reps = 12)))

            assertFalse(result.isNewRecord)
            assertEquals(emptyList<Long>(), markedIds())
        }

    @Test
    fun `updating a set to a lower weight moves the mark to the set that is the record now`() =
        runTest {
            val low = saved(save(bench, day, SetValues(weightKg = 80.0, reps = 5)))
            val high = saved(save(bench, day.plusDays(1), SetValues(weightKg = 90.0, reps = 5)))
            assertEquals(listOf(high.set.id), markedIds())

            val result = saved(update(bench, high.set.id, SetValues(weightKg = 70.0, reps = 5)))

            assertFalse(result.isNewRecord)
            assertEquals(listOf(low.set.id), markedIds())
        }

    @Test
    fun `updating a set to a record weight gives it the mark and a notice`() =
        runTest {
            saved(save(bench, day, SetValues(weightKg = 80.0, reps = 5)))
            val other = saved(save(bench, day.plusDays(1), SetValues(weightKg = 70.0, reps = 5)))
            assertFalse(other.isNewRecord)

            val result = saved(update(bench, other.set.id, SetValues(weightKg = 85.0, reps = 5)))

            assertTrue(result.isNewRecord)
            assertEquals(listOf(other.set.id), markedIds())
        }

    @Test
    fun `updating a record without making it better is not a new record`() =
        runTest {
            val record = saved(save(bench, day, SetValues(weightKg = 80.0, reps = 5)))

            assertFalse(saved(update(bench, record.set.id, SetValues(weightKg = 80.0, reps = 5))).isNewRecord)
            assertEquals(listOf(record.set.id), markedIds())
        }

    @Test
    fun `deleting a record hands the mark to the next best set`() =
        runTest {
            val low = saved(save(bench, day, SetValues(weightKg = 80.0, reps = 5)))
            val high = saved(save(bench, day.plusDays(1), SetValues(weightKg = 90.0, reps = 5)))

            delete(high.set.id)

            assertEquals(listOf(low.set.id), markedIds())
        }

    @Test
    fun `deleting a set that does not exist does nothing`() =
        runTest {
            delete(99)

            assertEquals(emptyList<Long>(), marks.rebuilt)
        }

    @Test
    fun `copying sets rebuilds the marks like saving them`() =
        runTest {
            val source = saved(save(bench, day, SetValues(weightKg = 100.0, reps = 5)))
            val copy = CopySetsUseCase(save)

            copy(bench, listOf(source.set), day.plusDays(7))

            // The copy ties the record: the earlier set keeps the mark.
            assertEquals(listOf(source.set.id), markedIds())
            assertEquals(2, workouts.allSets.size)
        }

    @Test
    fun `rebuilding writes only the mark and leaves values and comments alone`() =
        runTest {
            val set = WorkoutSet(exerciseId = 1, date = day, weightKg = 80.1234, reps = 5, comment = "kept")
            val stored = workouts.addSet(set)

            rebuild(bench.id)

            assertEquals(stored.copy(isPersonalRecord = true), workouts.getSet(stored.id))
        }

    @Test
    fun `recalculating all rebuilds every exercise of the dataset to the hand worked trophies`() =
        runTest {
            val all = FakeWorkoutRepository(FixtureDataset.sets)
            val types = FixtureDataset.exercises.associate { it.id to it.type }
            val useCase = RebuildPersonalRecordsUseCase(FakeRecordMarkRepository(all) { types[it] })

            val changed = useCase.forAllExercises()

            assertEquals(
                FixtureDataset.expectedRecordSetIds,
                all.allSets
                    .filter { it.isPersonalRecord }
                    .map { it.id }
                    .toSet(),
            )
            assertEquals(FixtureDataset.expectedRecordSetIds.size, changed)
            // A second run changes nothing.
            assertEquals(0, useCase.forAllExercises())
        }
}

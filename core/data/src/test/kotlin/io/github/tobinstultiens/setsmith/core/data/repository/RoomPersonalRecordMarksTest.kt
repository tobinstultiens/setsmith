package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.room3.useWriterConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.dumpAll
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
import io.github.tobinstultiens.setsmith.core.domain.repository.WeightRewrite
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The personal record marks on the real Room repositories (PRG-02): after every path that changes the sets of an
 * exercise, the stored marks are exactly what `PersonalRecords.recordSetIds` says about the stored sets.
 */
@RunWith(AndroidJUnit4::class)
class RoomPersonalRecordMarksTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var categories: RoomCategoryRepository
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var workouts: RoomWorkoutRepository
    private lateinit var marks: RoomRecordMarkRepository
    private lateinit var rebuild: RebuildPersonalRecordsUseCase
    private lateinit var save: SaveSetUseCase
    private lateinit var update: UpdateSetUseCase
    private lateinit var delete: DeleteSetUseCase
    private var chest = 0L

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        categories = RoomCategoryRepository(database.categoryDao(), Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        marks = RoomRecordMarkRepository(database.workoutSetDao(), database, Dispatchers.IO)
        rebuild = RebuildPersonalRecordsUseCase(marks)
        save = SaveSetUseCase(workouts, rebuild, FakeSetAutomation())
        update = UpdateSetUseCase(workouts, rebuild)
        delete = DeleteSetUseCase(workouts, rebuild)
        runBlocking { chest = categories.addCategory(Category(name = "Chest", color = 1)) }
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun add(
        name: String,
        type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
        unit: ExerciseWeightUnit = ExerciseWeightUnit.APP_DEFAULT,
        categoryId: Long = chest,
    ) = exercises.getExercise(
        exercises.addExercise(Exercise(name = name, categoryId = categoryId, type = type, weightUnit = unit)),
    )!!

    private suspend fun log(
        exercise: Exercise,
        weightKg: Double,
        reps: Int,
        daysLater: Long = 0,
    ) = (
        save(
            exercise,
            day.plusDays(daysLater),
            SetValues(weightKg = weightKg, reps = reps),
        ) as SaveSetResult.Saved
    ).set

    private suspend fun markedIds(exercise: Exercise) =
        exercises
            .getLoggedSets(exercise.id)
            .filter {
                it.isPersonalRecord
            }.map { it.id }

    /** What the rule says about the stored sets of [exercise] now. */
    private suspend fun expectedIds(exercise: Exercise): Set<Long> =
        PersonalRecords.recordSetIds(
            exercises.getExercise(exercise.id)!!.type,
            exercises.getLoggedSets(exercise.id),
        )

    private suspend fun assertMarksAreCorrect(vararg all: Exercise) {
        for (exercise in all) {
            assertEquals(exercise.name, expectedIds(exercise), markedIds(exercise).toSet())
        }
    }

    /** Overwrites every mark with raw SQL, to simulate marks that are wrong. */
    private suspend fun setAllMarks(marked: Boolean) {
        database.useWriterConnection { connection ->
            connection.usePrepared("UPDATE workout_set SET is_personal_record = ${if (marked) 1 else 0}") { it.step() }
        }
    }

    @Test
    fun savingMarksARecordAndATieGetsNoMark() =
        runTest {
            val bench = add("Bench")
            val first = log(bench, 100.0, 5)
            val tie = log(bench, 100.0, 5, daysLater = 1)

            assertEquals(listOf(first.id), markedIds(bench))
            assertTrue(!workouts.getSet(tie.id)!!.isPersonalRecord)
            assertMarksAreCorrect(bench)
        }

    @Test
    fun updatingASetToALowerWeightMovesTheMark() =
        runTest {
            val bench = add("Bench")
            val low = log(bench, 80.0, 5)
            val high = log(bench, 90.0, 5, daysLater = 1)
            assertEquals(listOf(high.id), markedIds(bench))

            update(bench, high.id, SetValues(weightKg = 70.0, reps = 5))

            assertEquals(listOf(low.id), markedIds(bench))
            assertMarksAreCorrect(bench)
        }

    @Test
    fun deletingASetMovesTheMarkToTheNextBest() =
        runTest {
            val bench = add("Bench")
            val low = log(bench, 80.0, 5)
            val high = log(bench, 90.0, 5, daysLater = 1)

            delete(high.id)

            assertEquals(listOf(low.id), markedIds(bench))
            delete(low.id)
            assertEquals(emptyList<Long>(), markedIds(bench))
        }

    @Test
    fun copyingSetsKeepsTheMarksCorrect() =
        runTest {
            val bench = add("Bench")
            val record = log(bench, 100.0, 5)
            log(bench, 60.0, 8)

            CopySetsUseCase(save)(bench, exercises.getLoggedSets(bench.id), day.plusDays(7))

            assertEquals(4, exercises.getLoggedSets(bench.id).size)
            assertTrue(record.id in markedIds(bench))
            assertMarksAreCorrect(bench)
        }

    @Test
    fun aMarkChangeWritesOnlyTheMarkColumn() =
        runTest {
            val bench = add("Bench")
            val first = log(bench, 80.1234, 5)
            workouts.updateSetComment(first.id, "keep this\ncomment")
            log(bench, 82.5, 5, daysLater = 1)
            val before = database.dumpAll().getValue("workout_set")

            rebuild(bench.id)
            val after = database.dumpAll().getValue("workout_set")

            // Same rows, same cells: the rebuild changed nothing (marks were already right) ...
            assertEquals(before, after)
            // ... and a rebuild that does change a mark differs from before in that one column only.
            setAllMarks(false)
            val cleared = database.dumpAll().getValue("workout_set")
            rebuild(bench.id)
            val rebuilt = database.dumpAll().getValue("workout_set")
            assertEquals(before, rebuilt)
            val markColumn = MARK_COLUMN
            for ((cleared, rebuilt) in cleared.zip(rebuilt)) {
                assertEquals(
                    cleared.filterIndexed { i, _ -> i != markColumn },
                    rebuilt.filterIndexed { i, _ ->
                        i !=
                            markColumn
                    },
                )
            }
        }

    @Test
    fun aTypeChangeRebuildsTheMarksUnderTheNewRule() =
        runTest {
            val bench = add("Bench")
            val heavy = log(bench, 100.0, 5)
            log(bench, 60.0, 12)
            log(bench, 100.0, 5, daysLater = 1)
            assertEquals(2, markedIds(bench).size)

            val to = ExerciseType.WEIGHT_AND_TIME
            val impact = TypeChangeRules.impact(bench.type, to, exercises.getLoggedSets(bench.id))
            val result = exercises.updateExercise(ExerciseUpdate(bench.copy(type = to), bench, typeChange = impact))

            // Under weight and time the single best entry is the heaviest, the earliest of ties; the 60 kg set
            // lost its only value and was deleted by the type change.
            assertEquals(ExerciseUpdateResult.Updated, result)
            assertEquals(listOf(heavy.id), markedIds(bench))
            assertMarksAreCorrect(bench)
        }

    @Test
    fun keepingTheNumbersOnAUnitChangeKeepsTheMarksCorrect() =
        runTest {
            val bench = add("Bench")
            log(bench, 100.0, 5)
            log(bench, 102.0, 5, daysLater = 1)
            log(bench, 60.0, 12, daysLater = 2)

            val pounds = bench.copy(weightUnit = ExerciseWeightUnit.POUNDS)
            val result =
                exercises.updateExercise(
                    ExerciseUpdate(pounds, bench, keepNumbers = WeightRewrite(UnitSystem.METRIC, UnitSystem.IMPERIAL)),
                )

            assertEquals(ExerciseUpdateResult.Updated, result)
            assertEquals(
                UnitConverter.toStoredKilograms(102.0, UnitSystem.IMPERIAL),
                exercises.getLoggedSets(bench.id)[1].weightKg,
                0.0,
            )
            assertMarksAreCorrect(bench)
        }

    @Test
    fun aMarkIsNotLeftWhenAnUpdateIsRefusedOrNothingChanges() =
        runTest {
            val bench = add("Bench")
            log(bench, 100.0, 5)
            val before = database.dumpAll()

            exercises.updateExercise(ExerciseUpdate(bench.copy(name = "Renamed"), bench))

            assertEquals(before.getValue("workout_set"), database.dumpAll().getValue("workout_set"))
        }

    @Test
    fun deletingAnExerciseOrACategoryLeavesNoMarksBehindAndOtherExercisesKeepTheirs() =
        runTest {
            val bench = add("Bench")
            val squat = add("Squat")
            val legs = categories.addCategory(Category(name = "Legs", color = 2))
            val lunge = add("Lunge", categoryId = legs)
            log(bench, 100.0, 5)
            log(squat, 140.0, 3)
            log(lunge, 60.0, 10)

            val contents = exercises.getExerciseContents(bench.id)!!
            exercises.deleteExercise(bench.id, contents)

            assertEquals(emptyList<WorkoutSet>(), exercises.getLoggedSets(bench.id))
            assertEquals(1, markedIds(squat).size)
            assertMarksAreCorrect(squat, lunge)

            categories.deleteCategory(legs, categories.getCategoryContents(legs)!!)

            assertEquals(emptyList<WorkoutSet>(), exercises.getLoggedSets(lunge.id))
            assertEquals(1, markedIds(squat).size)
            assertMarksAreCorrect(squat)
        }

    @Test
    fun recalculatingAllRepairsEveryExerciseAndChangesOnlyTheMarkColumn() =
        runTest {
            val added =
                FixtureDataset.exercises.associate { fixture ->
                    fixture.id to
                        add(fixture.name, fixture.type, fixture.weightUnit)
                }
            for (set in FixtureDataset.sets) {
                workouts.addSet(set.copy(exerciseId = added.getValue(set.exerciseId).id))
            }
            // Marks that are wrong in every direction: all set, then all cleared for one exercise.
            setAllMarks(true)
            val stale = database.dumpAll().getValue("workout_set")

            val changed = marks.rebuildAllMarks { type, sets -> PersonalRecords.recordSetIds(type, sets) }

            val repaired = database.dumpAll().getValue("workout_set")
            val markedNow = exercises.run { added.values.flatMap { markedIds(it) } }.size
            assertEquals(FixtureDataset.expectedRecordSetIds.size, markedNow)
            assertEquals(FixtureDataset.sets.size - FixtureDataset.expectedRecordSetIds.size, changed)
            val markColumn = MARK_COLUMN
            for ((before, after) in stale.zip(repaired)) {
                assertEquals(
                    before.filterIndexed { i, _ -> i != markColumn },
                    after.filterIndexed { i, _ ->
                        i !=
                            markColumn
                    },
                )
            }
            assertEquals(0, marks.rebuildAllMarks { type, sets -> PersonalRecords.recordSetIds(type, sets) })
        }

    @Test
    fun theFixtureDatasetGetsTheHandWorkedMarksThroughTheRealDatabase() =
        runTest {
            val added =
                FixtureDataset.exercises.associate { fixture ->
                    fixture.id to
                        add(fixture.name, fixture.type, fixture.weightUnit)
                }
            for (set in FixtureDataset.sets) {
                val exercise = added.getValue(set.exerciseId)
                save(exercise, set.date, SetValues.of(set))
            }

            for (fixture in FixtureDataset.exercises) {
                val stored = exercises.getLoggedSets(added.getValue(fixture.id).id)
                val expectedCount = FixtureDataset.expectedRecordSetIdsByExercise.getValue(fixture.id).size
                assertEquals(fixture.name, expectedCount, stored.count { it.isPersonalRecord })
            }
        }

    private companion object {
        /** Position of `is_personal_record` among the columns of `workout_set` (see `WorkoutSetEntity`). */
        const val MARK_COLUMN = 11
    }
}

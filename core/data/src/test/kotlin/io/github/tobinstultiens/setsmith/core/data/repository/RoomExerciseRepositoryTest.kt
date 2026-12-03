package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.dumpAll
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseNameTakenException
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
import io.github.tobinstultiens.setsmith.core.domain.repository.WeightRewrite
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Exercise management through the repository, on an in-memory database. */
@RunWith(AndroidJUnit4::class)
class RoomExerciseRepositoryTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var categories: RoomCategoryRepository
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var workouts: RoomWorkoutRepository
    private var chest = 0L
    private var legs = 0L

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        categories = RoomCategoryRepository(database.categoryDao(), Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        runBlocking {
            chest = categories.addCategory(Category(name = "Chest", color = 1))
            legs = categories.addCategory(Category(name = "Legs", color = 2))
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun add(
        name: String,
        type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
        categoryId: Long = chest,
    ): Exercise =
        exercises.getExercise(exercises.addExercise(Exercise(name = name, categoryId = categoryId, type = type)))!!

    private suspend fun log(
        exercise: Exercise,
        weightKg: Double = 0.0,
        reps: Int = 0,
        comment: String = "",
        date: java.time.LocalDate = day,
    ): WorkoutSet {
        val stored =
            workouts.addSet(
                WorkoutSet(exerciseId = exercise.id, date = date, weightKg = weightKg, reps = reps),
            )
        if (comment.isNotEmpty()) workouts.updateSetComment(stored.id, comment)
        return workouts.getSet(stored.id)!!
    }

    @Test
    fun aCreatedExerciseIsReadBackWithNotesAndWeightUnit() =
        runTest {
            val id =
                exercises.addExercise(
                    Exercise(
                        id = 99,
                        name = "Zercher Squat",
                        categoryId = legs,
                        type = ExerciseType.WEIGHT,
                        notes = "Bar in the elbows\nslow",
                        weightUnit = ExerciseWeightUnit.POUNDS,
                    ),
                )

            assertEquals(
                Exercise(
                    id,
                    "Zercher Squat",
                    legs,
                    ExerciseType.WEIGHT,
                    "Bar in the elbows\nslow",
                    ExerciseWeightUnit.POUNDS,
                ),
                exercises.getExercise(id),
            )
            for (unit in ExerciseWeightUnit.entries) {
                val other =
                    exercises.addExercise(
                        Exercise(
                            name = "Unit $unit",
                            categoryId = chest,
                            type = ExerciseType.WEIGHT,
                            weightUnit = unit,
                        ),
                    )
                assertEquals(unit, exercises.getExercise(other)?.weightUnit)
            }
        }

    @Test
    fun aNameTakenIgnoringCaseIsRejectedOnCreateAndRenameAndOwnCapitalsAreAllowed() =
        runTest {
            val bench = add("Bench Press")
            val squat = add("Squat", categoryId = legs)

            val onCreate = runCatching { add("bench press", categoryId = legs) }.exceptionOrNull()
            val onRename =
                runCatching { exercises.updateExercise(ExerciseUpdate(squat.copy(name = "BENCH PRESS"), squat)) }
            val ownCapitals = exercises.updateExercise(ExerciseUpdate(bench.copy(name = "BENCH press"), bench))

            assertTrue(onCreate.toString(), onCreate is ExerciseNameTakenException)
            assertTrue(onRename.toString(), onRename.exceptionOrNull() is ExerciseNameTakenException)
            assertEquals(ExerciseUpdateResult.Updated, ownCapitals)
            assertEquals(listOf("BENCH press", "Squat"), exercises.observeExercises().first().map { it.name })
        }

    @Test
    fun twoExercisesWithTheSameNameAddedAtTheSameTimeAreNotBothStored() =
        runBlocking {
            val results =
                (1..8)
                    .map { attempt ->
                        async(Dispatchers.IO) {
                            runCatching {
                                exercises.addExercise(
                                    Exercise(
                                        name = if (attempt % 2 == 0) "Hip Thrust" else "HIP THRUST",
                                        categoryId = if (attempt % 2 == 0) chest else legs,
                                        type = ExerciseType.WEIGHT_AND_REPS,
                                    ),
                                )
                            }
                        }
                    }.awaitAll()

            assertEquals(1, results.count { it.isSuccess })
            assertTrue(results.filter { it.isFailure }.all { it.exceptionOrNull() is ExerciseNameTakenException })
            assertEquals(1, exercises.observeExercises().first().size)
        }

    @Test
    fun twoRenamesToTheSameNameAtTheSameTimeAreNotBothStored() =
        runBlocking {
            val stored = (1..6).map { add("Exercise $it") }
            val results =
                stored
                    .map { exercise ->
                        async(Dispatchers.IO) {
                            runCatching {
                                exercises.updateExercise(ExerciseUpdate(exercise.copy(name = "Same Name"), exercise))
                            }
                        }
                    }.awaitAll()

            assertEquals(1, results.count { it.isSuccess })
            assertEquals(1, exercises.observeExercises().first().count { it.name == "Same Name" })
        }

    @Test
    fun movingAndRenamingKeepsEverySetUntouched() =
        runTest {
            val bench = add("Bench")
            log(bench, 80.0, 8, comment = "felt easy")
            log(bench, 85.0, 6)
            val before = database.dumpAll().getValue("workout_set")

            val moved = bench.copy(name = "Paused Bench", categoryId = legs, notes = "2 s pause")
            assertEquals(ExerciseUpdateResult.Updated, exercises.updateExercise(ExerciseUpdate(moved, bench)))

            assertEquals(moved, exercises.getExercise(bench.id))
            assertEquals(before, database.dumpAll().getValue("workout_set"))
        }

    @Test
    fun aTypeChangeRemovesTheFieldsDeletesEmptySetsKeepsCommentsAndTouchesNothingElse() =
        runTest {
            val bench = add("Bench")
            val squat = add("Squat", categoryId = legs)
            val heavy = log(bench, 100.0, 5, comment = "easy")
            val bodyweight = log(bench, 0.0, 12)
            val loadedOnly = log(bench, 20.0, 0, comment = "hold")
            // A day whose only set is deleted by the change: its workout comment stays, like on any empty day.
            val otherDay = day.plusDays(1)
            log(bench, 30.0, 0, date = otherDay)
            workouts.saveWorkoutComment(WorkoutComment(otherDay, "short session"))
            val squatSet = log(squat, 140.0, 3, comment = "belt")
            val before = database.dumpAll()

            val to = ExerciseType.REPS
            val impact = TypeChangeRules.impact(bench.type, to, exercises.getLoggedSets(bench.id))
            assertEquals(
                TypeChangeImpact(bench.type, to, affectedSets = 3, deletedSets = 2, deletedComments = 1),
                impact,
            )

            val result = exercises.updateExercise(ExerciseUpdate(bench.copy(type = to), bench, typeChange = impact))

            assertEquals(ExerciseUpdateResult.Updated, result)
            assertEquals(to, exercises.getExercise(bench.id)?.type)
            val left = exercises.getLoggedSets(bench.id)
            assertEquals(listOf(heavy.id, bodyweight.id), left.map { it.id })
            // The marks are rebuilt under the new type and checked in RoomPersonalRecordMarksTest.
            assertEquals(listOf(heavy.copy(weightKg = 0.0), bodyweight), left.map { it.copy(isPersonalRecord = false) })
            assertNull(workouts.getSet(loadedOnly.id))
            assertEquals(WorkoutComment(otherDay, "short session"), workouts.observeWorkoutComment(otherDay).first())
            assertTrue(workouts.observeSetsOn(otherDay).first().isEmpty())
            assertEquals(squatSet, workouts.getSet(squatSet.id))
            val after = database.dumpAll()
            listOf("category", "measurement", "measurement_entry", "workout_comment").forEach {
                assertEquals(it, before.getValue(it), after.getValue(it))
            }
        }

    @Test
    fun aRemovedDistanceAlsoLosesItsUnitAndAddedFieldsStartEmpty() =
        runTest {
            val sled = add("Sled Push", type = ExerciseType.WEIGHT_AND_DISTANCE)
            val set =
                workouts.addSet(
                    WorkoutSet(
                        exerciseId = sled.id,
                        date = day,
                        weightKg = 120.0,
                        distanceMetres = 1609.344,
                        distanceUnit = DistanceUnit.MILES,
                    ),
                )
            val to = ExerciseType.WEIGHT_AND_TIME
            val impact = TypeChangeRules.impact(sled.type, to, exercises.getLoggedSets(sled.id))

            exercises.updateExercise(ExerciseUpdate(sled.copy(type = to), sled, typeChange = impact))

            assertEquals(
                set.copy(distanceMetres = 0.0, distanceUnit = DistanceUnit.METRES, isPersonalRecord = true),
                workouts.getSet(set.id),
            )
        }

    @Test
    fun aTypeChangeWhoseCountsChangedSinceTheyWereConfirmedWritesNothing() =
        runTest {
            val bench = add("Bench")
            log(bench, 100.0, 5)
            val shown = TypeChangeRules.impact(bench.type, ExerciseType.REPS, exercises.getLoggedSets(bench.id))
            log(bench, 40.0, 0)
            val before = database.dumpAll()

            val result =
                exercises.updateExercise(
                    ExerciseUpdate(bench.copy(type = ExerciseType.REPS), bench, typeChange = shown),
                )

            assertEquals(ExerciseUpdateResult.Changed, result)
            assertEquals(before, database.dumpAll())
        }

    @Test
    fun anUpdatePlannedFromAnotherTypeOrUnitWritesNothing() =
        runTest {
            val bench = add("Bench")
            log(bench, 100.0, 5)
            val stale = bench.copy(weightUnit = ExerciseWeightUnit.POUNDS)
            val before = database.dumpAll()

            val result =
                exercises.updateExercise(
                    ExerciseUpdate(
                        bench.copy(name = "Bench 2", weightUnit = ExerciseWeightUnit.KILOGRAMS),
                        basedOn = stale,
                        keepNumbers = WeightRewrite(UnitSystem.IMPERIAL, UnitSystem.METRIC),
                    ),
                )

            assertEquals(ExerciseUpdateResult.Changed, result)
            assertEquals(before, database.dumpAll())
            assertEquals(
                ExerciseUpdateResult.NotFound,
                exercises.updateExercise(ExerciseUpdate(bench.copy(id = 77), bench)),
            )
        }

    @Test
    fun convertingTheUnitChangesNoStoredValue() =
        runTest {
            val bench = add("Bench")
            log(bench, 100.0, 5, comment = "easy")
            val before = database.dumpAll().getValue("workout_set")

            exercises.updateExercise(ExerciseUpdate(bench.copy(weightUnit = ExerciseWeightUnit.POUNDS), bench))

            assertEquals(before, database.dumpAll().getValue("workout_set"))
            val stored = exercises.getLoggedSets(bench.id).single().weightKg
            assertEquals(220.46, UnitConverter.toDisplayWeight(stored, UnitSystem.IMPERIAL), 0.0)
        }

    @Test
    fun keepingTheNumbersRewritesOnlyTheKilogramsOfThatExercise() =
        runTest {
            val bench = add("Bench")
            val squat = add("Squat", categoryId = legs)
            val sets = listOf(log(bench, 100.0, 5, comment = "easy"), log(bench, 0.0, 12), log(bench, 82.55, 3))
            val squatSet = log(squat, 140.0, 3)

            val result =
                exercises.updateExercise(
                    ExerciseUpdate(
                        bench.copy(weightUnit = ExerciseWeightUnit.POUNDS),
                        bench,
                        keepNumbers = WeightRewrite(UnitSystem.METRIC, UnitSystem.IMPERIAL),
                    ),
                )

            assertEquals(ExerciseUpdateResult.Updated, result)
            val after = exercises.getLoggedSets(bench.id)
            // Only the weight changed, and it shows the same number in pounds as before in kilograms.
            // The personal record marks are rebuilt by the change and checked in RoomPersonalRecordMarksTest.
            assertEquals(
                sets.map { it.copy(weightKg = 0.0, isPersonalRecord = false) },
                after.map { it.copy(weightKg = 0.0, isPersonalRecord = false) },
            )
            assertEquals(
                listOf(100.0, 0.0, 82.55),
                after.map { UnitConverter.toDisplayWeight(it.weightKg, UnitSystem.IMPERIAL) },
            )
            assertEquals(listOf(45.3592, 0.0, 37.4441), after.map { it.weightKg })
            assertEquals(squatSet, workouts.getSet(squatSet.id))
        }

    @Test
    fun deleteWithCountRemovesTheExerciseAndItsSetsWithCommentsButKeepsWorkoutComments() =
        runTest {
            val bench = add("Bench")
            val squat = add("Squat", categoryId = legs)
            log(bench, 80.0, 8, comment = "felt easy")
            log(bench, 85.0, 6)
            val kept = log(squat, 140.0, 3)
            workouts.saveWorkoutComment(WorkoutComment(day, "heavy day"))

            val contents = exercises.getExerciseContents(bench.id)
            assertEquals(ExerciseContents(setCount = 2), contents)

            assertEquals(ExerciseDeletion.Deleted(contents!!), exercises.deleteExercise(bench.id, contents))

            assertNull(exercises.getExercise(bench.id))
            assertNull(exercises.getExerciseContents(bench.id))
            assertEquals(listOf(kept), workouts.observeSetsOn(day).first())
            assertEquals(WorkoutComment(day, "heavy day"), workouts.observeWorkoutComment(day).first())
            assertEquals(ExerciseDeletion.NotFound, exercises.deleteExercise(bench.id, contents))
        }

    @Test
    fun aDeleteWhoseCountIsOutdatedDeletesNothing() =
        runTest {
            val bench = add("Bench")
            val shown = exercises.getExerciseContents(bench.id)!!
            log(bench, 80.0, 8)

            assertEquals(ExerciseDeletion.Changed(ExerciseContents(1)), exercises.deleteExercise(bench.id, shown))
            assertEquals(bench, exercises.getExercise(bench.id))
            assertEquals(1, exercises.getLoggedSets(bench.id).size)
        }
}

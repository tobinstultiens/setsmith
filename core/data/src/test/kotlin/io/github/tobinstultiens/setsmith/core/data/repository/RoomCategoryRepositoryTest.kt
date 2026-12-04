package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryNameTakenException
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

/** Category management through the repository, on an in-memory database. */
@RunWith(AndroidJUnit4::class)
class RoomCategoryRepositoryTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var categories: RoomCategoryRepository
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var workouts: RoomWorkoutRepository

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        categories = RoomCategoryRepository(database.categoryDao(), Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun createdCategoriesAreReadBackWithTheirColourAndAPositionAtTheEnd() =
        runTest {
            val legs = categories.addCategory(Category(name = "Legs", color = 1, position = 9))
            val abs = categories.addCategory(Category(name = "Abs", color = 2))

            assertEquals(Category(id = legs, name = "Legs", color = 1, position = 0), categories.getCategory(legs))
            assertEquals(Category(id = abs, name = "Abs", color = 2, position = 1), categories.getCategory(abs))
            assertEquals(listOf("Abs", "Legs"), categories.observeCategories().first().map { it.name })
        }

    @Test
    fun renameAndRecolourKeepThePositionEvenWhenGivenAnother() =
        runTest {
            categories.addCategory(Category(name = "Abs", color = 1))
            val chest = categories.addCategory(Category(name = "Chest", color = 1))

            categories.updateCategory(Category(id = chest, name = "Pecs", color = 3, position = 0))

            assertEquals(Category(id = chest, name = "Pecs", color = 3, position = 1), categories.getCategory(chest))
        }

    @Test
    fun aNameTakenIgnoringCaseIsRejectedOnCreateAndRename() =
        runTest {
            val chest = categories.addCategory(Category(name = "Chest", color = 1))
            val legs = categories.addCategory(Category(name = "Legs", color = 1))

            val onCreate = runCatching { categories.addCategory(Category(name = "chest", color = 2)) }.exceptionOrNull()
            val onRename = runCatching { categories.updateCategory(Category(id = legs, name = "CHEST", color = 2)) }
            categories.updateCategory(Category(id = chest, name = "chest", color = 1))

            assertTrue(onCreate.toString(), onCreate is CategoryNameTakenException)
            assertTrue(onRename.toString(), onRename.exceptionOrNull() is CategoryNameTakenException)
            assertEquals(listOf("chest", "Legs"), categories.observeCategories().first().map { it.name })
            assertEquals(1, categories.getCategory(legs)?.color)
        }

    @Test
    fun twoCategoriesWithTheSameNameAddedAtTheSameTimeAreNotBothStored() =
        runBlocking {
            val results =
                (1..8)
                    .map { attempt ->
                        async(Dispatchers.IO) {
                            runCatching {
                                categories.addCategory(
                                    Category(
                                        name =
                                            if (attempt % 2 ==
                                                0
                                            ) {
                                                "Core"
                                            } else {
                                                "CORE"
                                            },
                                        color = attempt,
                                    ),
                                )
                            }
                        }
                    }.awaitAll()

            assertEquals(1, results.count { it.isSuccess })
            assertTrue(results.filter { it.isFailure }.all { it.exceptionOrNull() is CategoryNameTakenException })
            assertEquals(1, categories.observeCategories().first().size)
        }

    @Test
    fun reorderIsStoredAndObserved() =
        runTest {
            val abs = categories.addCategory(Category(name = "Abs", color = 1))
            val back = categories.addCategory(Category(name = "Back", color = 1))
            val chest = categories.addCategory(Category(name = "Chest", color = 1))

            categories.reorderCategories(listOf(back, chest, abs))

            assertEquals(
                mapOf(back to 0, chest to 1, abs to 2),
                categories.observeCategories().first().associate { it.id to it.position },
            )
        }

    @Test
    fun deleteWithCountsRemovesTheCategoryItsExercisesAndTheirSets() =
        runTest {
            val chest = categories.addCategory(Category(name = "Chest", color = 1))
            val legs = categories.addCategory(Category(name = "Legs", color = 1))
            val bench =
                exercises.addExercise(
                    Exercise(name = "Bench", categoryId = chest, type = ExerciseType.WEIGHT_AND_REPS),
                )
            exercises.addExercise(Exercise(name = "Fly", categoryId = chest, type = ExerciseType.WEIGHT_AND_REPS))
            val squat =
                exercises.addExercise(
                    Exercise(name = "Squat", categoryId = legs, type = ExerciseType.WEIGHT_AND_REPS),
                )
            repeat(2) { workouts.addSet(WorkoutSet(exerciseId = bench, date = day, weightKg = 80.0, reps = 8)) }
            val kept = workouts.addSet(WorkoutSet(exerciseId = squat, date = day, weightKg = 100.0, reps = 5))

            val contents = categories.getCategoryContents(chest)
            assertEquals(CategoryContents(exerciseCount = 2, setCount = 2), contents)

            assertEquals(CategoryDeletion.Deleted(contents!!), categories.deleteCategory(chest, contents))

            assertNull(categories.getCategory(chest))
            assertNull(categories.getCategoryContents(chest))
            assertEquals(listOf("Squat"), exercises.observeExercises().first().map { it.name })
            assertEquals(listOf(kept.id), workouts.observeSetsOn(day).first().map { it.id })
            assertEquals(CategoryDeletion.NotFound, categories.deleteCategory(chest, contents))
        }

    @Test
    fun theContentsOfACategoryCountTheGoalsOfAllItsExercisesAndOnlyThose() =
        runTest {
            val chest = categories.addCategory(Category(name = "Chest", color = 1))
            val legs = categories.addCategory(Category(name = "Legs", color = 1))
            val bench =
                exercises.addExercise(
                    Exercise(name = "Bench", categoryId = chest, type = ExerciseType.WEIGHT_AND_REPS),
                )
            val fly =
                exercises.addExercise(
                    Exercise(name = "Fly", categoryId = chest, type = ExerciseType.WEIGHT_AND_REPS),
                )
            val squat =
                exercises.addExercise(
                    Exercise(name = "Squat", categoryId = legs, type = ExerciseType.WEIGHT_AND_REPS),
                )
            val goals = RoomGoalRepository(database.goalDao, Dispatchers.IO)
            goals.addGoal(Goal(exerciseId = bench, type = GoalType.MAX_WEIGHT, target = 100.0))
            goals.addGoal(Goal(exerciseId = bench, type = GoalType.WORKOUT_REPS, target = 20.0))
            goals.addGoal(Goal(exerciseId = fly, type = GoalType.MAX_WEIGHT, target = 40.0))
            val kept = goals.addGoal(Goal(exerciseId = squat, type = GoalType.MAX_WEIGHT, target = 150.0))!!

            val contents = categories.getCategoryContents(chest)
            assertEquals(CategoryContents(exerciseCount = 2, setCount = 0, goalCount = 3), contents)
            assertEquals(
                CategoryContents(exerciseCount = 1, setCount = 0, goalCount = 1),
                categories.getCategoryContents(legs),
            )

            // A goal added after the counts were shown makes the delete refuse.
            goals.addGoal(Goal(exerciseId = fly, type = GoalType.WORKOUT_REPS, target = 30.0))
            val refused = categories.deleteCategory(chest, contents!!)
            assertEquals(CategoryDeletion.Changed(contents.copy(goalCount = 4)), refused)

            val current = categories.getCategoryContents(chest)!!
            assertEquals(CategoryDeletion.Deleted(current), categories.deleteCategory(chest, current))
            assertEquals(listOf(kept), goals.observeGoals().first().map { it.id })
        }

    @Test
    fun aDeleteWhoseCountsAreOutdatedDeletesNothing() =
        runTest {
            val chest = categories.addCategory(Category(name = "Chest", color = 1))
            val shown = categories.getCategoryContents(chest)!!
            exercises.addExercise(Exercise(name = "Bench", categoryId = chest, type = ExerciseType.WEIGHT_AND_REPS))

            assertEquals(CategoryDeletion.Changed(CategoryContents(1, 0)), categories.deleteCategory(chest, shown))
            assertEquals("Chest", categories.getCategory(chest)?.name)
            assertEquals(1, exercises.observeExercises().first().size)
        }
}

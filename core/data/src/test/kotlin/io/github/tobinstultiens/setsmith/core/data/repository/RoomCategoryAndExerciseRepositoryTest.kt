package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.emissionsOf
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.receiveUntil
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RoomCategoryAndExerciseRepositoryTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var database: SetsmithDatabase
    private lateinit var categories: RoomCategoryRepository
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var workouts: RoomWorkoutRepository

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        categories = RoomCategoryRepository(database.categoryDao(), dispatcher)
        exercises = RoomExerciseRepository(database.exerciseDao(), dispatcher)
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), dispatcher)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun addIgnoresTheGivenIdAndReturnsTheNewOne() =
        runTest(dispatcher) {
            val id = categories.addCategory(Category(id = 77, name = "Chest", color = 0xFFE53935.toInt()))
            val exerciseId = addExercise("Dip", id, ExerciseType.REPS, givenId = 77)

            assertEquals(Category(id = id, name = "Chest", color = 0xFFE53935.toInt()), categories.getCategory(id))
            assertEquals(Exercise(exerciseId, "Dip", id, ExerciseType.REPS), exercises.getExercise(exerciseId))
            assertNull(categories.getCategory(77))
            assertNull(exercises.getExercise(77))
        }

    @Test
    fun everyExerciseTypeSurvivesTheRoundTrip() =
        runTest(dispatcher) {
            val categoryId = categories.addCategory(Category(name = "Mixed", color = 0))

            ExerciseType.entries.forEach { type ->
                val id = exercises.addExercise(Exercise(name = type.name, categoryId = categoryId, type = type))
                assertEquals(type, exercises.getExercise(id)?.type)
            }
        }

    @Test
    fun observedCategoriesAndExercisesUpdateWhenTheyChange() =
        runTest(dispatcher) {
            val categoryEmissions = backgroundScope.emissionsOf(categories.observeCategories())
            assertEquals(emptyList<Category>(), categoryEmissions.receive())

            val chest = categories.addCategory(Category(name = "Chest", color = 1))
            val exerciseEmissions = backgroundScope.emissionsOf(exercises.observeExercisesInCategory(chest))
            assertEquals(emptyList<Exercise>(), exerciseEmissions.receive())
            assertEquals(listOf("Chest"), categoryEmissions.receiveUntil { it.isNotEmpty() }.map { it.name })

            categories.updateCategory(Category(id = chest, name = "Pecs", color = 2))
            val renamed = categoryEmissions.receiveUntil { it.first().name == "Pecs" }
            assertEquals(listOf("Pecs"), renamed.map { it.name })

            val fly = addExercise("Fly", chest)
            assertEquals(listOf(fly), exerciseEmissions.receiveUntil { it.isNotEmpty() }.map { it.id })

            val stored = exercises.getExercise(fly)!!
            exercises.updateExercise(ExerciseUpdate(stored.copy(name = "Dumbbell Fly"), basedOn = stored))
            assertEquals(
                "Dumbbell Fly",
                exerciseEmissions.receiveUntil { it.single().name == "Dumbbell Fly" }.single().name,
            )
        }

    @Test
    fun deletingACategoryRemovesItsExercisesAndTheirSetsFromEveryRepository() =
        runTest(dispatcher) {
            val chest = categories.addCategory(Category(name = "Chest", color = 1))
            val legs = categories.addCategory(Category(name = "Legs", color = 2))
            val bench = addExercise("Bench", chest)
            val squat = addExercise("Squat", legs)
            workouts.addSet(WorkoutSet(exerciseId = bench, date = day))
            val squatSet = workouts.addSet(WorkoutSet(exerciseId = squat, date = day))
            val setEmissions = backgroundScope.emissionsOf(workouts.observeSetsOn(day))
            assertEquals(2, setEmissions.receive().size)

            categories.deleteCategory(chest, categories.getCategoryContents(chest)!!)

            assertEquals(listOf(squatSet), setEmissions.receiveUntil { it.size == 1 })
            assertEquals(listOf("Legs"), categories.observeCategories().first().map { it.name })
            assertEquals(listOf(squat), exercises.observeExercises().first().map { it.id })
            assertNull(exercises.getExercise(bench))
        }

    @Test
    fun deletingAnExerciseRemovesItsSets() =
        runTest(dispatcher) {
            val chest = categories.addCategory(Category(name = "Chest", color = 1))
            val bench = addExercise("Bench", chest)
            val set = workouts.addSet(WorkoutSet(exerciseId = bench, date = day))

            exercises.deleteExercise(bench, ExerciseContents(setCount = 1))

            assertNull(workouts.getSet(set.id))
            assertTrue(workouts.observeSetsOn(day).first().isEmpty())
            assertEquals(listOf("Chest"), categories.observeCategories().first().map { it.name })
        }

    private suspend fun addExercise(
        name: String,
        categoryId: Long,
        type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
        givenId: Long = 0,
    ): Long = exercises.addExercise(Exercise(id = givenId, name = name, categoryId = categoryId, type = type))
}

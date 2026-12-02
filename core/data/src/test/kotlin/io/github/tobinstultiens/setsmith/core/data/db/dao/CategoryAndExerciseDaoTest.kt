package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.category
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.exercise
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.set
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryAndExerciseDaoTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var categories: CategoryDao
    private lateinit var exercises: ExerciseDao

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        categories = database.categoryDao()
        exercises = database.exerciseDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertedCategoryAndExerciseAreReadBack() =
        runTest {
            val categoryId = categories.insert(category("Chest"))
            val exerciseId = exercises.insert(exercise(categoryId, "Dumbbell Fly"))

            assertEquals(category("Chest").copy(id = categoryId), categories.getById(categoryId))
            assertEquals(exercise(categoryId, "Dumbbell Fly").copy(id = exerciseId), exercises.getById(exerciseId))
        }

    @Test
    fun categoriesAreOrderedByNameIgnoringCase() =
        runTest {
            listOf("legs", "Back", "Chest", "abs").forEach { categories.insert(category(it)) }

            assertEquals(listOf("abs", "Back", "Chest", "legs"), categories.observeAll().first().map { it.name })
        }

    @Test
    fun exercisesAreOrderedByNameAndFilteredByCategory() =
        runTest {
            val chest = categories.insert(category("Chest"))
            val legs = categories.insert(category("Legs"))
            exercises.insert(exercise(chest, "push-Up"))
            exercises.insert(exercise(legs, "Leg Press"))
            exercises.insert(exercise(chest, "Dumbbell Fly"))

            assertEquals(
                listOf("Dumbbell Fly", "Leg Press", "push-Up"),
                exercises.observeAll().first().map { it.name },
            )
            assertEquals(
                listOf("Dumbbell Fly", "push-Up"),
                exercises.observeByCategory(chest).first().map { it.name },
            )
        }

    @Test
    fun deletingACategoryDeletesItsExercisesAndTheirSets() =
        runTest {
            val chest = categories.insert(category("Chest"))
            val legs = categories.insert(category("Legs"))
            val bench = exercises.insert(exercise(chest, "Barbell Bench Press"))
            val squat = exercises.insert(exercise(legs, "Barbell Squat"))
            val benchSet = database.workoutSetDao().insert(set(bench))
            val squatSet = database.workoutSetDao().insert(set(squat))

            categories.deleteById(chest)

            assertNull(categories.getById(chest))
            assertNull(exercises.getById(bench))
            assertNull(database.workoutSetDao().getById(benchSet))
            assertEquals(listOf(squat), exercises.observeAll().first().map { it.id })
            assertEquals(
                listOf(squatSet),
                database
                    .workoutSetDao()
                    .observeByDate(day)
                    .first()
                    .map { it.id },
            )
        }

    @Test
    fun updateReplacesTheStoredRow() =
        runTest {
            val chest = categories.insert(category("Chest"))
            val exerciseId = exercises.insert(exercise(chest, "Bench"))

            categories.update(category("Pecs").copy(id = chest))
            exercises.update(exercise(chest, "Bench Press").copy(id = exerciseId, type = "REPS"))

            assertEquals("Pecs", categories.getById(chest)?.name)
            assertEquals("REPS", exercises.getById(exerciseId)?.type)
        }
}

package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.category
import io.github.tobinstultiens.setsmith.core.data.db.dumpAll
import io.github.tobinstultiens.setsmith.core.data.db.exercise
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.set
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryNameTakenException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The category writes the app makes: names unique ignoring case, positions, and deleting what was counted. */
@RunWith(AndroidJUnit4::class)
class CategoryDaoTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var categories: CategoryDao

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        categories = database.categoryDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun positions() = categories.observeAll().first().associate { it.name to it.position }

    @Test
    fun insertAtEndPutsEachNewCategoryAfterTheOthers() =
        runTest {
            val legs = categories.insertAtEnd(category("Legs", position = 42))
            categories.insertAtEnd(category("Abs"))
            categories.reorder(listOf(legs))
            categories.insertAtEnd(category("Back"))

            assertEquals(mapOf("Abs" to 1, "Back" to 2, "Legs" to 0), positions())
        }

    @Test
    fun aNameTakenIgnoringCaseIsRejectedAndNothingIsStored() =
        runTest {
            categories.insertAtEnd(category("Chest"))

            val failure = runCatching { categories.insertAtEnd(category("CHEST")) }.exceptionOrNull()

            assertTrue(failure.toString(), failure is CategoryNameTakenException)
            assertEquals(listOf("Chest"), categories.observeAll().first().map { it.name })
        }

    @Test
    fun renameChangesNameAndColourButKeepsThePosition() =
        runTest {
            categories.insertAtEnd(category("Abs"))
            val chest = categories.insertAtEnd(category("Chest"))

            categories.rename(chest, "Pecs", 7)

            val stored = categories.getById(chest)
            assertEquals("Pecs", stored?.name)
            assertEquals(7, stored?.color)
            assertEquals(1, stored?.position)
        }

    @Test
    fun aCategoryMayTakeItsOwnNameWithOtherCapitalsButNotAnothersName() =
        runTest {
            val chest = categories.insertAtEnd(category("Chest"))
            categories.insertAtEnd(category("Legs"))

            categories.rename(chest, "CHEST", 1)
            val failure = runCatching { categories.rename(chest, " legs ", 2) }.exceptionOrNull()

            assertTrue(failure.toString(), failure is CategoryNameTakenException)
            assertEquals("CHEST", categories.getById(chest)?.name)
            assertEquals(1, categories.getById(chest)?.color)
        }

    @Test
    fun reorderGivesTheListedCategoriesConsecutivePositions() =
        runTest {
            val abs = categories.insertAtEnd(category("Abs"))
            val back = categories.insertAtEnd(category("Back"))
            val chest = categories.insertAtEnd(category("Chest"))

            categories.reorder(listOf(chest, abs, back))

            assertEquals(mapOf("Chest" to 0, "Abs" to 1, "Back" to 2), positions())
        }

    @Test
    fun contentsCountTheCategorysExercisesAndTheirSetsOnly() =
        runTest {
            val chest = categories.insertAtEnd(category("Chest"))
            val legs = categories.insertAtEnd(category("Legs"))
            val empty = categories.insertAtEnd(category("Empty"))
            val exercises = database.exerciseDao()
            val bench = exercises.insert(exercise(chest, "Bench"))
            exercises.insert(exercise(chest, "Fly"))
            val squat = exercises.insert(exercise(legs, "Squat"))
            val sets = database.workoutSetDao()
            repeat(3) { sets.insert(set(bench, order = it + 1)) }
            sets.insert(set(squat))

            assertEquals(CategoryContents(exerciseCount = 2, setCount = 3), categories.contentsOf(chest))
            assertEquals(CategoryContents(exerciseCount = 1, setCount = 1), categories.contentsOf(legs))
            assertEquals(CategoryContents(exerciseCount = 0, setCount = 0), categories.contentsOf(empty))
            assertNull(categories.contentsOf(999))
        }

    @Test
    fun deleteRemovesOnlyWhatWasConfirmedAndOtherwiseNothing() =
        runTest {
            val chest = categories.insertAtEnd(category("Chest"))
            val legs = categories.insertAtEnd(category("Legs"))
            val bench = database.exerciseDao().insert(exercise(chest, "Bench"))
            val squat = database.exerciseDao().insert(exercise(legs, "Squat"))
            database.workoutSetDao().insert(set(bench))
            database.workoutSetDao().insert(set(squat))
            val shown = categories.contentsOf(chest)!!
            // A set is logged after the counts were shown.
            database.workoutSetDao().insert(set(bench, order = 2))
            val before = database.dumpAll()

            val changed = categories.deleteIfContentsAre(chest, shown)

            assertEquals(CategoryDeletion.Changed(CategoryContents(1, 2)), changed)
            assertEquals(before, database.dumpAll())

            val deleted = categories.deleteIfContentsAre(chest, CategoryContents(1, 2))

            assertEquals(CategoryDeletion.Deleted(CategoryContents(1, 2)), deleted)
            assertNull(categories.getById(chest))
            assertEquals(
                listOf(squat),
                database
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .map { it.id },
            )
            assertEquals(CategoryContents(1, 1), categories.contentsOf(legs))
            assertEquals(CategoryDeletion.NotFound, categories.deleteIfContentsAre(chest, CategoryContents(1, 2)))
        }
}

package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseNameTakenException
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** An exercise's equipment (EQP-01) through the repository, on an in-memory database. */
@RunWith(AndroidJUnit4::class)
class RoomExerciseEquipmentTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var exercises: RoomExerciseRepository
    private var chest = 0L
    private var back = 0L

    private val cableMachine = setOf(Equipment.CABLE, Equipment.MACHINE)

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        runBlocking {
            val categories = RoomCategoryRepository(database.categoryDao(), Dispatchers.IO)
            chest = categories.addCategory(Category(name = "Chest", color = 1))
            back = categories.addCategory(Category(name = "Back", color = 2))
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun add(
        name: String,
        categoryId: Long,
        equipment: Set<Equipment>,
    ): Exercise {
        val exercise =
            Exercise(name = name, categoryId = categoryId, type = ExerciseType.WEIGHT_AND_REPS, equipment = equipment)
        return exercise.copy(id = exercises.addExercise(exercise))
    }

    @Test
    fun everyReadCarriesTheEquipmentStoredAtCreation() =
        runTest {
            val pulldown = add("Lat Pulldown", back, cableMachine)
            val walk = add("Farmer's Walk", back, setOf(Equipment.DUMBBELL, Equipment.KETTLEBELL))
            val other = add("Sled Push", chest, emptySet())

            assertEquals(pulldown, exercises.getExercise(pulldown.id))
            assertEquals(listOf(walk, pulldown, other), exercises.observeExercises().first())
            assertEquals(listOf(walk, pulldown), exercises.observeExercisesInCategory(back).first())
            assertEquals(listOf(other), exercises.observeExercisesInCategory(chest).first())
            // Stored with the exercise as one text, in the fixed order of the codes.
            assertEquals(
                listOf("machine,cable", "dumbbell,kettlebell", ""),
                database
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .sortedBy { it.id }
                    .map { it.equipment },
            )
        }

    @Test
    fun anUpdateWritesTheEquipmentOfThatExerciseOnly() =
        runTest {
            val pulldown = add("Lat Pulldown", back, cableMachine)
            val row = add("Seated Cable Row", back, setOf(Equipment.CABLE))

            assertEquals(
                ExerciseUpdateResult.Updated,
                exercises.updateExercise(ExerciseUpdate(pulldown.copy(equipment = emptySet()), basedOn = pulldown)),
            )
            assertEquals(emptySet<Equipment>(), exercises.getExercise(pulldown.id)?.equipment)
            assertEquals(row, exercises.getExercise(row.id))

            val machine = pulldown.copy(name = "Pulldown", equipment = setOf(Equipment.MACHINE))
            exercises.updateExercise(ExerciseUpdate(machine, basedOn = pulldown))
            assertEquals(machine, exercises.getExercise(pulldown.id))
        }

    @Test
    fun anUpdateThatIsRefusedWritesNoEquipment() =
        runTest {
            val pulldown = add("Lat Pulldown", back, cableMachine)
            add("Seated Cable Row", back, setOf(Equipment.CABLE))
            RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
                .addSet(
                    WorkoutSet(exerciseId = pulldown.id, date = LocalDate.of(2026, 12, 1), weightKg = 50.0, reps = 8),
                )

            // A taken name: nothing is stored.
            assertThrows(ExerciseNameTakenException::class.java) {
                runBlocking {
                    exercises.updateExercise(
                        ExerciseUpdate(pulldown.copy(name = "seated cable row", equipment = emptySet()), pulldown),
                    )
                }
            }
            // A type change that is not what was confirmed: nothing is stored.
            val retyped = pulldown.copy(type = ExerciseType.TIME, equipment = emptySet())
            assertEquals(
                ExerciseUpdateResult.Changed,
                exercises.updateExercise(ExerciseUpdate(retyped, basedOn = pulldown, typeChange = null)),
            )
            assertEquals(pulldown, exercises.getExercise(pulldown.id))

            // The confirmed type change writes the equipment with it.
            val impact = TypeChangeRules.impact(pulldown.type, retyped.type, exercises.getLoggedSets(pulldown.id))
            assertEquals(
                ExerciseUpdateResult.Updated,
                exercises.updateExercise(ExerciseUpdate(retyped, basedOn = pulldown, typeChange = impact)),
            )
            assertEquals(emptySet<Equipment>(), exercises.getExercise(pulldown.id)?.equipment)
        }

    @Test
    fun aStoredCodeThisVersionDoesNotKnowIsLeftOutWhenRead() =
        runTest {
            val pulldown = add("Lat Pulldown", back, cableMachine)
            val dao = database.exerciseDao()
            dao.update(dao.getById(pulldown.id)!!.copy(equipment = "machine,hoverboard"))

            assertEquals(setOf(Equipment.MACHINE), exercises.getExercise(pulldown.id)?.equipment)
            assertEquals(
                setOf(Equipment.MACHINE),
                exercises
                    .observeExercises()
                    .first()
                    .single()
                    .equipment,
            )
        }
}

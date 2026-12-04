package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.dumpAll
import io.github.tobinstultiens.setsmith.core.data.db.emissionsOf
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.receiveUntil
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFavourites
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** An exercise's permanent extras (EXR-03) through the repository, on an in-memory database. */
@RunWith(AndroidJUnit4::class)
class RoomExerciseExtrasTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var workouts: RoomWorkoutRepository
    private var chest = 0L

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        runBlocking {
            chest =
                RoomCategoryRepository(
                    database.categoryDao(),
                    Dispatchers.IO,
                ).addCategory(Category(name = "Chest", color = 1))
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun add(
        name: String,
        type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
    ): Exercise = exercises.getExercise(exercises.addExercise(Exercise(name = name, categoryId = chest, type = type)))!!

    private suspend fun log(
        exercise: Exercise,
        date: String,
    ) {
        workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = LocalDate.parse(date), weightKg = 50.0, reps = 5))
    }

    @Test
    fun everyExtraIsStoredAndReadBackOnCreateAndUpdate() =
        runTest {
            val full =
                Exercise(
                    name = "Bench",
                    categoryId = chest,
                    type = ExerciseType.WEIGHT_AND_REPS,
                    notes = "Pause",
                    link = "https://example.com/bench?t=3",
                    weightIncrementKg = 1.134,
                    restSeconds = 150,
                    defaultGraph = GraphMetric.REP_MAXES,
                    isFavourite = true,
                )
            val id = exercises.addExercise(full)
            assertEquals(full.copy(id = id), exercises.getExercise(id))

            val changed =
                full.copy(
                    id = id,
                    link = "http://example.org/",
                    weightIncrementKg = 0.5,
                    restSeconds = 60,
                    defaultGraph = GraphMetric.MAX_WEIGHT,
                    isFavourite = false,
                )
            assertEquals(
                ExerciseUpdateResult.Updated,
                exercises.updateExercise(ExerciseUpdate(changed, full.copy(id = id))),
            )
            assertEquals(changed, exercises.getExercise(id))

            val cleared = changed.copy(link = "", weightIncrementKg = null, restSeconds = null, defaultGraph = null)
            exercises.updateExercise(ExerciseUpdate(cleared, changed))
            assertEquals(cleared, exercises.getExercise(id))
        }

    @Test
    fun aStoredGraphCodeThisVersionDoesNotKnowReadsAsNoDefaultGraph() =
        runTest {
            val bench = add("Bench")
            database.exerciseDao().update(bench.toEntity().copy(defaultGraph = "max_power_from_a_newer_version"))

            assertEquals(null, exercises.getExercise(bench.id)!!.defaultGraph)
            assertEquals(
                null,
                exercises
                    .observeExercises()
                    .first()
                    .single()
                    .defaultGraph,
            )
        }

    @Test
    fun starringChangesOnlyTheStarAndFavouritesAreListedByName() =
        runTest {
            val squat = add("squat")
            val bench = add("Bench Press")
            val curl = add("Arnold Curl")
            exercises.updateNotes(bench.id, "Arch", "https://example.com/bench")
            val before = database.dumpAll()

            exercises.setFavourite(squat.id, true)
            exercises.setFavourite(curl.id, true)
            exercises.setFavourite(bench.id, true)
            exercises.setFavourite(bench.id, false)

            val all = exercises.observeExercises().first()
            assertEquals(listOf("Arnold Curl", "squat"), ExerciseFavourites.favourites(all).map { it.name })
            assertEquals(exercises.getExercise(bench.id)!!.copy(isFavourite = false), exercises.getExercise(bench.id))
            assertEquals("Arch", exercises.getExercise(bench.id)!!.notes)
            // Nothing but the star column changed, and only on the starred rows.
            val after = database.dumpAll()
            assertEquals(before - "exercise", after - "exercise")
            // `is_favourite` is the eleventh column (index 10); the bar weight of version 14 follows it.
            assertEquals(
                before.getValue("exercise").map { row -> row.filterIndexed { column, _ -> column != 10 } },
                after.getValue("exercise").map { row -> row.filterIndexed { column, _ -> column != 10 } },
            )
            // Starring an exercise that is gone does nothing.
            exercises.setFavourite(999, true)
            assertEquals(after, database.dumpAll())
        }

    @Test
    fun theNotesPanelWritesOnlyNotesAndLinkTrimmed() =
        runTest {
            val bench =
                exercises.getExercise(
                    exercises.addExercise(
                        Exercise(
                            name = "Bench",
                            categoryId = chest,
                            type = ExerciseType.WEIGHT_AND_REPS,
                            weightIncrementKg = 2.5,
                            restSeconds = 90,
                            defaultGraph = GraphMetric.MAX_WEIGHT,
                            isFavourite = true,
                        ),
                    ),
                )!!

            assertTrue(exercises.updateNotes(bench.id, "  Elbows in\nslow  ", " https://example.com/v "))

            assertEquals(
                bench.copy(notes = "Elbows in\nslow", link = "https://example.com/v"),
                exercises.getExercise(bench.id),
            )
            assertTrue(exercises.updateNotes(bench.id, "", ""))
            assertEquals(bench, exercises.getExercise(bench.id))
            assertFalse(exercises.updateNotes(999, "notes", ""))
        }

    @Test
    fun aRefusedLinkStoresNothing() =
        runTest {
            val bench = add("Bench")
            exercises.updateNotes(bench.id, "Keep", "https://example.com/keep")
            val before = database.dumpAll()

            for (link in listOf("javascript:alert(1)", "file:///sdcard/a.mp4", "https://", "intent://x#Intent;end")) {
                assertThrows(IllegalArgumentException::class.java) {
                    runBlocking { exercises.updateNotes(bench.id, "Changed", link) }
                }
            }

            assertEquals(before, database.dumpAll())
        }

    @Test
    fun usageCountsDaysWithSetsAndTheLastDateForEveryExerciseInOneQuery() =
        runTest {
            val bench = add("Bench")
            val squat = add("Squat")
            val never = add("Never logged")
            // Bench: three sets on one day, two on another, one on a third: 3 workouts.
            repeat(3) { log(bench, "2026-03-02") }
            repeat(2) { log(bench, "2026-01-15") }
            log(bench, "2026-02-20")
            // Squat: one set on one day.
            log(squat, "2025-12-31")
            val emissions = backgroundScope.emissionsOf(exercises.observeExerciseUsage())

            val usage = emissions.receiveUntil { it.size == 2 }

            assertEquals(
                mapOf(
                    bench.id to ExerciseUsage(3, LocalDate.parse("2026-03-02")),
                    squat.id to ExerciseUsage(1, LocalDate.parse("2025-12-31")),
                ),
                usage,
            )
            assertFalse(never.id in usage)

            // A new set updates the counts; deleting every set of a day too.
            log(never, "2026-04-01")
            assertEquals(
                ExerciseUsage(1, LocalDate.parse("2026-04-01")),
                emissions.receiveUntil { never.id in it }.getValue(never.id),
            )
            workouts
                .observeSetsOn(
                    LocalDate.parse("2026-03-02"),
                    bench.id,
                ).first()
                .forEach { workouts.deleteSet(it.id) }
            assertEquals(
                ExerciseUsage(2, LocalDate.parse("2026-02-20")),
                emissions.receiveUntil { it[bench.id]?.workoutCount == 2 }.getValue(bench.id),
            )
        }
}

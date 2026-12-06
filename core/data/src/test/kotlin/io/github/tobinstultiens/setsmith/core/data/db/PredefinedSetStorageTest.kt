package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomSupersetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.PlanError
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.PlanWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
import io.github.tobinstultiens.setsmith.core.domain.repository.WeightRewrite
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddWorkoutResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddWorkoutToRoutineDayUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Predefined sets of routine exercises (RTN-02) on the real repositories and a seeded database: the bundled SQLite
 * driver the app ships ([BundledDriverPredefinedSetTest]) and the framework driver of the in-memory test database
 * ([InMemoryPredefinedSetTest]). Adding, changing, deleting and reordering; the cascades from every owner; a copied
 * routine, a moved exercise, "Add from workout" (one transaction, also when it fails midway); and an exercise's type
 * and unit change.
 */
abstract class PredefinedSetStorageTest {
    internal lateinit var database: SetsmithDatabase
    private lateinit var routines: RoomRoutineRepository
    private lateinit var sets: RoomPredefinedSetRepository
    private lateinit var exercises: RoomExerciseRepository
    private var bench = 0L
    private var running = 0L
    private var plank = 0L
    private var routine = 0L
    private var upper = 0L
    private var lower = 0L

    private val lift = PredefinedSetValues(weightKg = 100.0, reps = 5)
    private val heavySingle = PredefinedSetValues(weightKg = 120.0, reps = 1)
    private val run = PredefinedSetValues(distanceMetres = 8046.72, distanceUnit = DistanceUnit.MILES)

    internal abstract fun openDatabase(): SetsmithDatabase

    internal abstract fun deleteDatabase()

    @Before
    fun setUp() {
        deleteDatabase()
        database = openDatabase()
        routines = RoomRoutineRepository(database.routineDao(), Dispatchers.IO)
        sets = RoomPredefinedSetRepository(database.routineDao(), Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        runBlocking {
            val byName = exercises.observeExercises().first().associate { it.name to it.id }
            bench = byName.getValue("Barbell Bench Press")
            running = byName.getValue("Running")
            plank = byName.getValue("Plank")
            routine = routines.addRoutine(Routine(name = "Upper / Lower"))
            upper = routines.addDay(routine, "Upper")!!
            lower = routines.addDay(routine, "Lower")!!
            routines.addExercisesToDay(upper, listOf(bench, running, bench))
            routines.addExercisesToDay(lower, listOf(plank))
        }
    }

    @After
    fun tearDown() {
        database.close()
        deleteDatabase()
    }

    private suspend fun entries(day: Long) = routines.observeDayExercises(day).first().map { it.id }

    private suspend fun valuesOf(entry: Long) = sets.observePredefinedSets(entry).first().map(PredefinedSet::values)

    private suspend fun foreignKeyViolations(): List<String> =
        database.useWriterConnection { connection ->
            connection.usePrepared("PRAGMA foreign_key_check") { statement ->
                buildList { while (statement.step()) add(statement.getText(0)) }
            }
        }

    @Test
    fun setsAreAddedAtTheEndChangedToBlankDeletedAndReorderedInOneWrite() =
        runBlocking {
            val entry = entries(upper).first()
            val first = sets.addPredefinedSet(entry, lift)!!
            val second = sets.addPredefinedSet(entry, heavySingle)!!
            val third = sets.addPredefinedSet(entry, PredefinedSetValues(reps = 8))!!
            val others = database.dumpAll() - PREDEFINED_SET_TABLE

            assertTrue(sets.updatePredefinedSet(second, PredefinedSetValues.Blank))
            sets.reorderPredefinedSets(entry, listOf(third, first, second))
            assertEquals(
                listOf(
                    PredefinedSet(third, entry, 0, PredefinedSetValues(reps = 8)),
                    PredefinedSet(first, entry, 1, lift),
                    PredefinedSet(second, entry, 2, PredefinedSetValues.Blank),
                ),
                sets.observePredefinedSets(entry).first(),
            )
            // A blank field is a NULL column, not a zero; so is a plan with nothing planned (EFF-01, the last three).
            val blankRow = database.dumpAll().getValue(PREDEFINED_SET_TABLE).single { it[0] == second.toString() }
            assertEquals(listOf("null", "null", "null", "null", "null", "null", "null", "null"), blankRow.drop(3))

            sets.deletePredefinedSet(first)
            assertEquals(listOf(PredefinedSetValues(reps = 8), PredefinedSetValues.Blank), valuesOf(entry))
            // Nothing but the predefined sets changed.
            assertEquals(others, database.dumpAll() - PREDEFINED_SET_TABLE)
        }

    @Test
    fun aReorderIsReconciledWithTheSetsStoredThen() =
        runBlocking {
            val entry = entries(upper).first()
            val a = sets.addPredefinedSet(entry, lift)!!
            val b = sets.addPredefinedSet(entry, heavySingle)!!
            // The drop was planned before c was added and after a deleted one (99) was gone.
            val c = sets.addPredefinedSet(entry, PredefinedSetValues.Blank)!!

            sets.reorderPredefinedSets(entry, listOf(b, 99, a))

            assertEquals(listOf(b, a, c), sets.observePredefinedSets(entry).first().map { it.id })
            assertEquals(listOf(0, 1, 2), sets.observePredefinedSets(entry).first().map { it.position })
        }

    @Test
    fun writesToAMissingRoutineExerciseOrSetChangeNothing() =
        runBlocking {
            val before = database.dumpAll()

            assertNull(sets.addPredefinedSet(9_999, lift))
            assertFalse(sets.updatePredefinedSet(9_999, lift))
            sets.deletePredefinedSet(9_999)

            assertEquals(before, database.dumpAll())
        }

    @Test
    fun theDayListsEverySetByTheDaysOrderThenTheirOwn() =
        runBlocking {
            val (benchA, runEntry, benchB) = entries(upper)
            sets.addPredefinedSet(benchB, heavySingle)
            sets.addPredefinedSet(runEntry, run)
            sets.addPredefinedSet(benchA, lift)
            sets.addPredefinedSet(benchA, PredefinedSetValues.Blank)
            routines.reorderDayExercises(upper, listOf(benchB, benchA, runEntry))

            assertEquals(
                listOf(heavySingle, lift, PredefinedSetValues.Blank, run),
                sets.observeDayPredefinedSets(upper).first().map(PredefinedSet::values),
            )
            assertEquals(emptyList<PredefinedSet>(), sets.observeDayPredefinedSets(lower).first())
        }

    @Test
    fun removingTheRoutineExerciseItsDayItsRoutineOrTheExerciseDeletesItsSetsAndNothingElse() =
        runBlocking {
            val (benchA, runEntry, benchB) = entries(upper)
            val plankEntry = entries(lower).single()
            for (entry in listOf(benchA, runEntry, benchB, plankEntry)) {
                sets.addPredefinedSet(entry, PredefinedSetValues.Blank)
                sets.addPredefinedSet(entry, PredefinedSetValues(reps = 1))
            }
            val other = routines.addRoutine(Routine(name = "Other"))
            val otherDay = routines.addDay(other, "A")!!
            routines.addExercisesToDay(otherDay, listOf(plank))
            sets.addPredefinedSet(entries(otherDay).single(), lift)

            fun ownerCount() =
                runBlocking {
                    database
                        .dumpAll()
                        .getValue(PREDEFINED_SET_TABLE)
                        .groupingBy { it[1] }
                        .eachCount()
                }

            // Removed from its day: its two sets go.
            routines.removeExerciseFromDay(runEntry)
            assertEquals(
                mapOf("$benchA" to 2, "$benchB" to 2, "$plankEntry" to 2, "${entries(otherDay)[0]}" to 1),
                ownerCount(),
            )

            // The exercise deleted from the database: every routine exercise of it, in every routine, with their sets.
            val contents = exercises.getExerciseContents(plank)!!
            exercises.deleteExercise(plank, contents)
            assertEquals(mapOf("$benchA" to 2, "$benchB" to 2), ownerCount())

            // The day deleted: its exercises' sets go.
            assertEquals(RoutineDayDeletion.Deleted(2), routines.deleteDay(upper, 2))
            assertEquals(emptyMap<String, Int>(), ownerCount())
            assertEquals(emptyList<String>(), foreignKeyViolations())
        }

    @Test
    fun deletingARoutineDeletesTheSetsOfItsExercisesOnly() =
        runBlocking {
            sets.addPredefinedSet(entries(upper).first(), lift)
            val other = routines.addRoutine(Routine(name = "Other"))
            val otherDay = routines.addDay(other, "A")!!
            routines.addExercisesToDay(otherDay, listOf(bench))
            val kept = sets.addPredefinedSet(entries(otherDay).single(), heavySingle)!!

            val contents = routines.getRoutineContents(routine)!!
            assertEquals(RoutineDeletion.Deleted(contents), routines.deleteRoutine(routine, contents))

            assertEquals(listOf(kept.toString()), database.dumpAll().getValue(PREDEFINED_SET_TABLE).map { it[0] })
            assertEquals(emptyList<String>(), foreignKeyViolations())
        }

    @Test
    fun aCopiedRoutineHasItsOwnCopiesOfTheSetsInOrder() =
        runBlocking {
            val (benchA, runEntry) = entries(upper)
            sets.addPredefinedSet(benchA, lift)
            sets.addPredefinedSet(benchA, PredefinedSetValues.Blank)
            sets.addPredefinedSet(benchA, heavySingle)
            sets.addPredefinedSet(runEntry, run)
            sets.reorderPredefinedSets(
                benchA,
                sets
                    .observePredefinedSets(benchA)
                    .first()
                    .map { it.id }
                    .reversed(),
            )

            val copy = routines.copyRoutine(routine, "Copy")!!
            val copiedUpper =
                routines
                    .observeDays(copy)
                    .first()
                    .first()
                    .day.id
            val (copiedBench, copiedRun, copiedBenchB) = entries(copiedUpper)

            assertEquals(listOf(heavySingle, PredefinedSetValues.Blank, lift), valuesOf(copiedBench))
            assertEquals(listOf(run), valuesOf(copiedRun))
            assertEquals(emptyList<PredefinedSetValues>(), valuesOf(copiedBenchB))
            // The copy's sets are its own rows: changing them leaves the original as it was.
            sets.updatePredefinedSet(
                sets
                    .observePredefinedSets(copiedBench)
                    .first()
                    .first()
                    .id,
                lift,
            )
            assertEquals(listOf(heavySingle, PredefinedSetValues.Blank, lift), valuesOf(benchA))
            assertEquals(8, database.dumpAll().getValue(PREDEFINED_SET_TABLE).size)
        }

    @Test
    fun anExerciseMovedToAnotherDayKeepsItsSets() =
        runBlocking {
            val runEntry = entries(upper)[1]
            sets.addPredefinedSet(runEntry, run)
            sets.addPredefinedSet(runEntry, PredefinedSetValues(durationSeconds = 600))

            assertTrue(routines.moveExerciseToDay(runEntry, lower))

            assertEquals(listOf(entries(lower).single { it != runEntry }, runEntry), entries(lower))
            assertEquals(listOf(run, PredefinedSetValues(durationSeconds = 600)), valuesOf(runEntry))
            assertEquals(
                listOf(run, PredefinedSetValues(durationSeconds = 600)),
                sets.observeDayPredefinedSets(lower).first().map(PredefinedSet::values),
            )
        }

    @Test
    fun addFromWorkoutBringsTheLoggedSetsAsFixedPredefinedSets() =
        runBlocking {
            val workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
            val date = LocalDate.of(2026, 11, 30)
            workouts.addSet(
                WorkoutSet(
                    exerciseId = running,
                    date = date,
                    distanceMetres = 5000.0,
                    distanceUnit = DistanceUnit.KILOMETRES,
                    durationSeconds = 1500,
                ),
            )
            val commented = workouts.addSet(WorkoutSet(exerciseId = bench, date = date, weightKg = 80.0, reps = 8))
            workouts.addSet(WorkoutSet(exerciseId = bench, date = date, weightKg = 0.0, reps = 12))
            workouts.updateSetComment(commented.id, "Felt easy")
            val before = entries(lower)

            val supersets =
                RoomSupersetRepository(database.supersetDao(), database.workoutTransferDao(), Dispatchers.IO)
            val result = AddWorkoutToRoutineDayUseCase(workouts, exercises, supersets, routines)(lower, date)

            assertEquals(AddWorkoutResult.Added(2), result)
            val added = entries(lower) - before.toSet()
            assertEquals(
                listOf(running, bench),
                routines
                    .observeDayExercises(lower)
                    .first()
                    .drop(1)
                    .map { it.exerciseId },
            )
            assertEquals(
                listOf(
                    PredefinedSetValues(
                        distanceMetres = 5000.0,
                        distanceUnit = DistanceUnit.KILOMETRES,
                        durationSeconds = 1500,
                    ),
                ),
                valuesOf(added[0]),
            )
            assertEquals(listOf(PredefinedSetValues(80.0, 8), PredefinedSetValues(0.0, 12)), valuesOf(added[1]))
        }

    @Test
    fun addFromWorkoutThatFailsMidwayAddsNothing() =
        runBlocking {
            val before = database.dumpAll()
            database.useWriterConnection { connection ->
                connection.usePrepared(
                    "CREATE TEMP TRIGGER fail AFTER INSERT ON predefined_set WHEN NEW.position = 1 " +
                        "BEGIN SELECT RAISE(ABORT, 'interrupted'); END",
                ) { it.step() }
            }
            val planned =
                listOf(
                    PlannedExercise(plank, listOf(PredefinedSetValues(durationSeconds = 60))),
                    PlannedExercise(bench, listOf(lift, heavySingle)),
                )

            val failure = runCatching { routines.addPlannedExercisesToDay(lower, planned) }.exceptionOrNull()

            assertTrue(failure != null)
            assertEquals(before, database.dumpAll())
        }

    @Test
    fun addingPlannedExercisesSkipsDeletedExercisesAndRefusesAMissingDay() =
        runBlocking {
            val planned =
                listOf(PlannedExercise(9_999, listOf(lift)), PlannedExercise(plank, listOf(PredefinedSetValues.Blank)))

            assertFalse(routines.addPlannedExercisesToDay(9_999, planned))
            assertTrue(routines.addPlannedExercisesToDay(lower, planned))

            assertEquals(listOf(plank, plank), routines.observeDayExercises(lower).first().map { it.exerciseId })
            assertEquals(
                listOf(PredefinedSetValues.Blank),
                sets.observeDayPredefinedSets(lower).first().map(PredefinedSet::values),
            )
        }

    @Test
    fun aTypeChangeClearsTheRemovedFieldsOfThePredefinedSetsInEveryRoutine() =
        runBlocking {
            val (benchA, runEntry, benchB) = entries(upper)
            val a = sets.addPredefinedSet(benchA, lift)!!
            val b = sets.addPredefinedSet(benchB, PredefinedSetValues(weightKg = 60.0))!!
            sets.addPredefinedSet(runEntry, run)
            val benchExercise = exercises.getExercise(bench)!!
            val to = ExerciseType.REPS_AND_TIME
            val impact = TypeChangeRules.impact(benchExercise.type, to, exercises.getLoggedSets(bench))

            val result = exercises.updateExercise(ExerciseUpdate(benchExercise.copy(type = to), benchExercise, impact))

            assertEquals(ExerciseUpdateResult.Updated, result)
            // The weight goes, the reps stay; a set left with nothing is kept, all blank; the run is not touched.
            assertEquals(
                PredefinedSet(a, benchA, 0, PredefinedSetValues(reps = 5)),
                sets.observePredefinedSets(benchA).first().single(),
            )
            assertEquals(
                PredefinedSet(b, benchB, 0, PredefinedSetValues.Blank),
                sets.observePredefinedSets(benchB).first().single(),
            )
            assertEquals(listOf(run), valuesOf(runEntry))
        }

    @Test
    fun keepingTheNumbersOnAUnitChangeKeepsTheNumbersOfFixedWeights() =
        runBlocking {
            val entry = entries(upper).first()
            sets.addPredefinedSet(entry, lift)
            sets.addPredefinedSet(entry, PredefinedSetValues(reps = 3))
            val benchExercise = exercises.getExercise(bench)!!
            val inPounds = benchExercise.copy(weightUnit = ExerciseWeightUnit.POUNDS)

            val result =
                exercises.updateExercise(
                    ExerciseUpdate(
                        inPounds,
                        benchExercise,
                        keepNumbers = WeightRewrite(UnitSystem.METRIC, UnitSystem.IMPERIAL),
                    ),
                )

            assertEquals(ExerciseUpdateResult.Updated, result)
            val (fixed, blank) = valuesOf(entry)
            assertEquals(100.0, UnitConverter.toDisplayWeight(fixed.weightKg!!, UnitSystem.IMPERIAL), 0.0)
            assertEquals(5, fixed.reps)
            assertEquals(PredefinedSetValues(reps = 3), blank)
        }

    @Test
    fun anUpdateThatOnlyRenamesTouchesNoPredefinedSet() =
        runBlocking {
            sets.addPredefinedSet(entries(upper).first(), lift)
            val before = database.dumpAll().getValue(PREDEFINED_SET_TABLE)
            val benchExercise: Exercise = exercises.getExercise(bench)!!

            exercises.updateExercise(ExerciseUpdate(benchExercise.copy(name = "Bench"), benchExercise))

            assertEquals(before, database.dumpAll().getValue(PREDEFINED_SET_TABLE))
        }

    private suspend fun plansOf(entry: Long) = sets.observePredefinedSets(entry).first().map(PredefinedSet::plan)

    @Test
    fun aPlanIsStoredAsTheRulesMakeItAndRefusedWhenItDoesNotGoWithTheValues() =
        runBlocking {
            val entry = entries(upper).first()
            val fixed = sets.addPredefinedSet(entry, PredefinedSetValues(weightKg = 100.0, reps = 8))!!
            val blank = sets.addPredefinedSet(entry, PredefinedSetValues(weightKg = 100.0))!!
            val plan = PredefinedSetPlan(12, Effort.of(8), PlannedDrops.of(listOf(50, 70))!!)

            assertEquals(
                PlanWriteResult.Saved(plan),
                sets.updatePredefinedSetPlan(fixed, plan, ExerciseType.WEIGHT_AND_REPS),
            )
            assertEquals(
                PlanWriteResult.Refused(PlanError.RANGE_WITHOUT_REPS),
                sets.updatePredefinedSetPlan(blank, plan, ExerciseType.WEIGHT_AND_REPS),
            )
            assertEquals(
                PlanWriteResult.Refused(PlanError.RANGE_BELOW_REPS),
                sets.updatePredefinedSetPlan(fixed, plan.copy(repsMax = 6), ExerciseType.WEIGHT_AND_REPS),
            )
            assertEquals(
                PlanWriteResult.NotFound,
                sets.updatePredefinedSetPlan(9_999, plan, ExerciseType.WEIGHT_AND_REPS),
            )
            assertEquals(listOf(plan, PredefinedSetPlan.None), plansOf(entry))
            // The drops are stored largest first, as text.
            val row = database.dumpAll().getValue(PREDEFINED_SET_TABLE).single { it[0] == fixed.toString() }
            assertEquals(listOf("12", "8", "70,50"), row.takeLast(3))

            // Values that end the range end it in the same write; the effort and drops stay.
            assertTrue(sets.updatePredefinedSet(fixed, PredefinedSetValues(weightKg = 100.0, reps = 12)))
            assertEquals(plan.copy(repsMax = null), plansOf(entry).first())
        }

    @Test
    fun useForAllSetsGivesTheOthersTheRepsRangeAndEffortAndKeepsTheirWeightAndDrops() =
        runBlocking {
            val entry = entries(upper).first()
            val source = sets.addPredefinedSet(entry, PredefinedSetValues(weightKg = 100.0, reps = 8))!!
            val other = sets.addPredefinedSet(entry, PredefinedSetValues(weightKg = 90.0, reps = 5))!!
            val drops = PlannedDrops.of(listOf(70))!!
            sets.updatePredefinedSetPlan(other, PredefinedSetPlan(drops = drops), ExerciseType.WEIGHT_AND_REPS)
            sets.updatePredefinedSetPlan(source, PredefinedSetPlan(12, Effort.of(9)), ExerciseType.WEIGHT_AND_REPS)

            assertEquals(1, sets.applyRangeAndEffortToAll(source))

            assertEquals(
                listOf(PredefinedSetValues(weightKg = 90.0, reps = 8)),
                valuesOf(entry).drop(1),
            )
            assertEquals(PredefinedSetPlan(12, Effort.of(9), drops), plansOf(entry)[1])
            assertNull(sets.applyRangeAndEffortToAll(9_999))
        }

    @Test
    fun aSetIsAddedAndUpdatedWithItsPlanInOneWrite() =
        runBlocking {
            val entry = entries(upper).first()
            val type = ExerciseType.WEIGHT_AND_REPS
            val plan = PredefinedSetPlan(12, Effort.of(8), PlannedDrops.of(listOf(70))!!)
            sets.addPredefinedSetWithPlan(entry, PredefinedSetValues(weightKg = 100.0, reps = 8), plan, type)
            // A plan that does not go with the values is refused; the set is stored without it.
            val second = sets.addPredefinedSetWithPlan(entry, PredefinedSetValues(weightKg = 90.0), plan, type)!!
            assertNull(sets.addPredefinedSetWithPlan(9_999, lift, plan, type))
            assertEquals(listOf(plan, PredefinedSetPlan.None), plansOf(entry))

            val reps = PredefinedSetValues(weightKg = 90.0, reps = 6)
            assertTrue(sets.updatePredefinedSetWithPlan(second, reps, PredefinedSetPlan(10), type, false))
            assertEquals(PredefinedSetPlan(10), plansOf(entry)[1])
            // With "Use for all sets" the other set gets the range and effort; its weight and drops stay.
            val effort = PredefinedSetPlan(10, Effort.of(9))
            assertTrue(sets.updatePredefinedSetWithPlan(second, reps, effort, type, true))
            assertEquals(listOf(PredefinedSetPlan(10, Effort.of(9), plan.drops), effort), plansOf(entry))
            assertEquals(listOf(100.0 to 6, 90.0 to 6), valuesOf(entry).map { it.weightKg to it.reps })
            assertTrue(!sets.updatePredefinedSetWithPlan(9_999, reps, effort, type, true))
        }

    @Test
    fun aTypeChangeTakesTheRangeWithTheRepsAndTheDropsWithTheWeight() =
        runBlocking {
            val entry = entries(upper).first()
            val id = sets.addPredefinedSet(entry, PredefinedSetValues(weightKg = 100.0, reps = 8))!!
            val plan = PredefinedSetPlan(12, Effort.of(8), PlannedDrops.of(listOf(70))!!)
            sets.updatePredefinedSetPlan(id, plan, ExerciseType.WEIGHT_AND_REPS)
            val benchExercise = exercises.getExercise(bench)!!
            val to = ExerciseType.REPS
            val impact = TypeChangeRules.impact(benchExercise.type, to, exercises.getLoggedSets(bench))

            exercises.updateExercise(ExerciseUpdate(benchExercise.copy(type = to), benchExercise, impact))

            // Without a weight the drops go; the reps stay, so the range and the effort stay.
            assertEquals(listOf(plan.copy(drops = PlannedDrops.None)), plansOf(entry))
        }
}

/** [PredefinedSetStorageTest] on a database file opened with the bundled SQLite driver, as the app opens it. */
@RunWith(AndroidJUnit4::class)
class BundledDriverPredefinedSetTest : PredefinedSetStorageTest() {
    override fun openDatabase(): SetsmithDatabase =
        Room
            .databaseBuilder(context, SetsmithDatabase::class.java, FILE)
            .applySetsmithConfiguration(BundledSQLiteDriver())
            .build()

    override fun deleteDatabase() {
        context.deleteDatabase(FILE)
    }

    private companion object {
        const val FILE = "predefined-sets.db"
    }
}

/** [PredefinedSetStorageTest] on the in-memory test database (framework driver), seeded like the app's. */
@RunWith(AndroidJUnit4::class)
class InMemoryPredefinedSetTest : PredefinedSetStorageTest() {
    override fun openDatabase(): SetsmithDatabase = inMemoryDatabase(seeded = true)

    override fun deleteDatabase() = Unit
}

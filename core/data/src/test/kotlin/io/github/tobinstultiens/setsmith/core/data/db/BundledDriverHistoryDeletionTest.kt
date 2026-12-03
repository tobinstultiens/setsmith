package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.useReaderConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryCoverage
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteWorkoutHistoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * A bulk delete of workout history (DAT-04) on the database as the app opens it (bundled driver, seeded starter
 * data), for each of the three choices: a full dump of every table before and after, where the only differences are
 * the covered rows of `workout_set` and `workout_comment` (and the record marks of the sets that are left, which are
 * rebuilt), and, deliberately since supersets (LOG-11), the `superset_exercise` rows of exercises that have no set
 * left on their day and the `superset` rows left with fewer than two members; every other superset row stays as it
 * was. Deliberately since the workout timer (LOG-10), the covered `workout_time` rows go too, exactly like the
 * workout comments. The tables are read from `sqlite_master`, so a table added to the schema later is compared too without
 * anyone adding it here; the database header (`application_id`, `user_version`) is compared as well.
 */
@RunWith(AndroidJUnit4::class)
class BundledDriverHistoryDeletionTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var workouts: RoomWorkoutRepository
    private lateinit var deletions: RoomHistoryDeletionRepository
    private lateinit var bench: Exercise
    private lateinit var squat: Exercise
    private lateinit var custom: Exercise

    private val day1 = LocalDate.of(2026, 11, 23)
    private val day2 = day1.plusDays(2)
    private val day3 = day1.plusDays(4)
    private val day4 = day1.plusDays(6)
    private val restDay = day1.plusDays(5)

    @Before
    fun setUp() {
        context.deleteDatabase(FILE)
        database =
            Room
                .databaseBuilder(context, SetsmithDatabase::class.java, FILE)
                .applySetsmithConfiguration(BundledSQLiteDriver())
                .build()
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        deletions = RoomHistoryDeletionRepository(database.workoutSetDao(), Dispatchers.IO)
        runBlocking { fill() }
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(FILE)
    }

    /**
     * Three exercises (two starter ones and a custom one with notes and its own unit) logged on four days, with set
     * comments and ticks; workout comments on two of those days and on a day without sets; a routine with two days;
     * two body tracker entries. The record marks are built and stamped as on a first start.
     */
    private suspend fun fill() {
        val all = exercises.observeExercises().first()
        bench = all.single { it.name == "Barbell Bench Press" }
        squat = all.single { it.name == "Barbell Squat" }
        custom =
            exercises.getExercise(
                exercises.addExercise(
                    Exercise(
                        name = "Landmine Press",
                        categoryId = bench.categoryId,
                        type = ExerciseType.WEIGHT_AND_REPS,
                        notes = "Elbows in",
                        weightUnit = ExerciseWeightUnit.KILOGRAMS,
                    ),
                ),
            )!!
        val save =
            SaveSetUseCase(
                workouts,
                RebuildPersonalRecordsUseCase(
                    RoomRecordMarkRepository(database.workoutSetDao(), database, Dispatchers.IO),
                ),
                FakeSetAutomation(),
            )

        suspend fun log(
            exercise: Exercise,
            date: LocalDate,
            weightKg: Double,
            comment: String = "",
            completed: Boolean = false,
        ) {
            val set = (save(exercise, date, SetValues(weightKg = weightKg, reps = 5)) as SaveSetResult.Saved).set
            if (comment.isNotEmpty()) workouts.updateSetComment(set.id, comment)
            if (completed) workouts.updateSetCompleted(set.id, true)
        }
        log(bench, day1, 100.0, comment = "paused", completed = true)
        log(bench, day1, 90.0, completed = true)
        log(squat, day1, 140.0)
        log(bench, day2, 95.0)
        log(custom, day2, 40.0, comment = "new exercise")
        log(squat, day3, 150.0, completed = true)
        log(custom, day3, 45.0)
        log(bench, day4, 102.5, comment = "best")
        log(squat, day4, 130.0)
        // Supersets (LOG-11): one on each of the first three days.
        val pair = SupersetSettings("Pair", CategoryRules.palette[0])
        database.supersetDao().create(day1, listOf(bench.id, squat.id), pair)
        database.supersetDao().create(day2, listOf(bench.id, custom.id), pair)
        database.supersetDao().create(day3, listOf(squat.id, custom.id), pair)
        workouts.saveWorkoutComment(WorkoutComment(day1, "short on time"))
        workouts.saveWorkoutComment(WorkoutComment(day3, "tired"))
        workouts.saveWorkoutComment(WorkoutComment(restDay, "rest day, walked"))
        // Workout times (LOG-10): finished on days 1 and 3, one on the rest day, and day 4's still running.
        val times = RoomWorkoutTimeRepository(database.workoutTimeDao(), Dispatchers.IO)
        for ((date, running) in listOf(day1 to false, day3 to false, restDay to false, day4 to true)) {
            val start = TimePoint(date.atTime(17, 0).toInstant(ZoneOffset.UTC), ZoneOffset.ofHours(1))
            val end = if (running) null else start.copy(instant = start.instant.plusSeconds(3600))
            times.saveWorkoutTime(WorkoutTime(date, start, end), seen = null)
        }

        val routines = database.routineDao()
        val push = routines.insertIfNameFree(routine("Push", notes = "Mondays"))
        val dayA = routines.insertDayAtEnd(push, "A")!!
        val dayB = routines.insertDayAtEnd(push, "B")!!
        routines.appendExercises(dayA, listOf(bench.id, custom.id))
        routines.appendExercises(dayB, listOf(squat.id))

        val measurements = database.measurementDao().observeAll().first()
        database.measurementEntryDao().insert(entry(measurements[0].id, value = 82.5, comment = "morning"))
        database.measurementEntryDao().insert(entry(measurements[1].id, value = 15.0))
        database.rebuildAndStampMarks()
    }

    /** Every table of the database by name, each as its column names followed by its rows (as `dump` gives them). */
    private suspend fun dumpEverything(): Map<String, List<List<String>>> =
        database.useReaderConnection { connection ->
            val tables =
                connection.usePrepared("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name") {
                    buildList { while (it.step()) add(it.getText(0)) }
                }
            val header =
                listOf("PRAGMA application_id", "PRAGMA user_version").associateWith { pragma ->
                    connection.usePrepared(pragma) {
                        it.step()
                        listOf(listOf(it.getLong(0).toString()))
                    }
                }
            header +
                tables.associateWith { table ->
                    connection.usePrepared("SELECT * FROM \"$table\" ORDER BY 1") { statement ->
                        val columns = (0 until statement.getColumnCount()).map { statement.getColumnName(it) }
                        val rows =
                            buildList {
                                while (statement.step()) {
                                    add(
                                        (0 until statement.getColumnCount()).map {
                                            if (statement.isNull(it)) "null" else statement.getText(it)
                                        },
                                    )
                                }
                            }
                        listOf(columns) + rows
                    }
                }
        }

    private suspend fun pragmaRows(pragma: String): List<String> =
        database.useReaderConnection { connection ->
            connection.usePrepared(pragma) { buildList { while (it.step()) add(it.getText(0)) } }
        }

    /** The removed `workout_time` rows (LOG-10) are exactly those the rule covers, as many as [counted]. */
    private fun assertWorkoutTimesFollowTheRule(
        coverage: HistoryCoverage,
        counted: Int,
        before: Map<String, List<List<String>>>,
        after: Map<String, List<List<String>>>,
    ) {
        val timesBefore = before.getValue(WORKOUT_TIME_TABLE).drop(1)
        val coveredTimes =
            timesBefore.filter {
                coverage.coversWorkoutTime(
                    WorkoutTime(LocalDate.parse(it[0]), TimePoint(Instant.EPOCH, ZoneOffset.UTC)),
                )
            }
        assertEquals(counted, coveredTimes.size)
        assertEquals(
            listOf(before.getValue(WORKOUT_TIME_TABLE).first()) + (timesBefore - coveredTimes.toSet()),
            after.getValue(WORKOUT_TIME_TABLE),
        )
    }

    /**
     * Deletes [scope] the way the screen does (count, then delete with those counts) and checks the dumps: the
     * removed `workout_set` and `workout_comment` rows are exactly those the domain rule covers and as many as were
     * counted; the sets that are left differ at most in their record mark, which is what the rule says; every other
     * table and the header are unchanged; integrity and foreign keys hold.
     */
    private suspend fun deleteAndCompare(scope: HistoryScope) {
        val coverage = HistoryCoverage.of(scope)
        val before = dumpEverything()
        assertTrue(before.keys.containsAll(dataTables))

        val shown = deletions.observeCounts(scope).first()
        val result = DeleteWorkoutHistoryUseCase(deletions)(scope, shown)
        val after = dumpEverything()

        assertEquals(HistoryDeletion.Deleted(shown), result)
        assertEquals(before.keys, after.keys)
        val superset = setOf("superset", "superset_exercise")
        for (table in before.keys - setOf("workout_set", "workout_comment", WORKOUT_TIME_TABLE) - superset) {
            assertEquals(table, before.getValue(table), after.getValue(table))
        }

        val setColumns = before.getValue("workout_set").first()
        val exerciseColumn = setColumns.indexOf("exercise_id")
        val dateColumn = setColumns.indexOf("date")
        val markColumn = setColumns.indexOf("is_personal_record")
        val setsBefore = before.getValue("workout_set").drop(1)
        val setsAfter = after.getValue("workout_set").drop(1)
        val covered =
            setsBefore.filter {
                coverage.coversSet(
                    WorkoutSet(exerciseId = it[exerciseColumn].toLong(), date = LocalDate.parse(it[dateColumn])),
                )
            }
        assertEquals(shown.sets, covered.size)
        assertEquals(after.getValue("workout_set").first(), setColumns)

        fun withoutMark(row: List<String>) = row.filterIndexed { index, _ -> index != markColumn }
        assertEquals((setsBefore - covered.toSet()).map(::withoutMark), setsAfter.map(::withoutMark))

        val commentsBefore = before.getValue("workout_comment").drop(1)
        val coveredComments =
            commentsBefore.filter {
                coverage.coversWorkoutComment(WorkoutComment(LocalDate.parse(it[0]), it[1]))
            }
        assertEquals(shown.workoutComments, coveredComments.size)
        assertEquals(
            listOf(before.getValue("workout_comment").first()) + (commentsBefore - coveredComments.toSet()),
            after.getValue("workout_comment"),
        )

        assertWorkoutTimesFollowTheRule(coverage, shown.workoutTimes, before, after)

        for (exercise in listOf(bench, squat, custom)) {
            val sets = exercises.getLoggedSets(exercise.id)
            assertEquals(
                exercise.name,
                PersonalRecords.recordSetIds(exercise.type, sets),
                sets.filter { it.isPersonalRecord }.map { it.id }.toSet(),
            )
        }
        assertTrue(database.marksAreCurrent())
        assertSupersetsFollowTheSets(before, after)
        assertEquals(listOf("ok"), pragmaRows("PRAGMA integrity_check"))
        assertEquals(emptyList<String>(), pragmaRows("PRAGMA foreign_key_check"))
    }

    /**
     * The superset rows after the delete are exactly those of before whose exercise still has a set on its day, and
     * the supersets that still have two members of those; none is left on an emptied day.
     */
    private fun assertSupersetsFollowTheSets(
        before: Map<String, List<List<String>>>,
        after: Map<String, List<List<String>>>,
    ) {
        val setColumns = after.getValue("workout_set").first()
        val logged =
            after
                .getValue("workout_set")
                .drop(1)
                .map {
                    it[setColumns.indexOf("date")] to it[setColumns.indexOf("exercise_id")]
                }.toSet()
        val membersHeader = before.getValue("superset_exercise").first()
        val keptMembers =
            before.getValue("superset_exercise").drop(1).filter { member ->
                (member[membersHeader.indexOf("date")] to member[membersHeader.indexOf("exercise_id")]) in logged
            }
        val supersetColumn = membersHeader.indexOf("superset_id")
        val keptSupersets = keptMembers.groupBy { it[supersetColumn] }.filterValues { it.size >= 2 }.keys
        assertEquals(
            listOf(membersHeader) + keptMembers.filter { it[supersetColumn] in keptSupersets },
            after.getValue("superset_exercise"),
        )
        assertEquals(
            before.getValue("superset").filterIndexed { index, row -> index == 0 || row[0] in keptSupersets },
            after.getValue("superset"),
        )
    }

    @Test
    fun deletingOneExercisesHistoryChangesNothingButItsSets() =
        runTest {
            deleteAndCompare(HistoryScope.OneExercise(bench.id))
            // The supersets with the bench on days 1 and 2 dissolved; squat and custom on day 3 stay.
            assertEquals(1, dumpEverything().getValue("superset").drop(1).size)

            assertTrue(exercises.getLoggedSets(bench.id).isEmpty())
            assertEquals(3, exercises.getLoggedSets(squat.id).size)
            // The workout comment and time of every day stays, also where only bench sets were logged.
            assertEquals(3, workouts.getWorkoutComments(day1, day4).size)
            assertEquals(4, dumpEverything().getValue(WORKOUT_TIME_TABLE).drop(1).size)
        }

    @Test
    fun deletingADateRangeChangesNothingButItsSetsAndWorkoutComments() =
        runTest {
            // From the second to the fourth workout day, including the rest day with only a workout comment.
            deleteAndCompare(HistoryScope.DateRange(day2, day4.minusDays(1)))
            // No superset row is left for the emptied days 2 and 3; day 1's stays.
            assertEquals(listOf(day1.toString()), dumpEverything().getValue("superset").drop(1).map { it[1] })

            assertEquals(
                setOf(
                    day1,
                    day4,
                ),
                (exercises.getLoggedSets(bench.id) + exercises.getLoggedSets(squat.id))
                    .map {
                        it.date
                    }.toSet(),
            )
            assertEquals(listOf(day1), workouts.getWorkoutComments(day1, day4).map { it.date })
            // Day 3's time and the rest day's go; day 1's and day 4's running timer stay.
            assertEquals(
                listOf(day1.toString(), day4.toString()),
                dumpEverything().getValue(WORKOUT_TIME_TABLE).drop(1).map { it[0] },
            )
        }

    @Test
    fun deletingAllWorkoutHistoryChangesNothingButTheSetsAndWorkoutComments() =
        runTest {
            deleteAndCompare(HistoryScope.All)
            assertEquals(1, dumpEverything().getValue("superset").size)

            assertTrue(listOf(bench, squat, custom).all { exercises.getLoggedSets(it.id).isEmpty() })
            assertTrue(workouts.getWorkoutComments(day1, day4).isEmpty())
            assertEquals("the running timer too", 1, dumpEverything().getValue(WORKOUT_TIME_TABLE).size)
            assertEquals("Elbows in", exercises.getExercise(custom.id)!!.notes)
        }

    private companion object {
        const val FILE = "bundled-history-deletion.db"
    }
}

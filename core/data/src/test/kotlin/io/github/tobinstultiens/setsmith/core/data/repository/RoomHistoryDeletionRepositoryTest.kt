package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.dumpAll
import io.github.tobinstultiens.setsmith.core.data.db.emissionsOf
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.marksAreCurrent
import io.github.tobinstultiens.setsmith.core.data.db.rebuildAndStampMarks
import io.github.tobinstultiens.setsmith.core.data.db.receiveUntil
import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryCoverage
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteWorkoutHistoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Bulk delete of workout history (DAT-04) on the real Room repository: the three counts and the three deletes, the
 * recount guard, a delete that fails midway, empty choices, workout comments, and the record marks afterwards.
 *
 * The history: bench on days 0, 1 and 3; squat on days 1 and 2; deadlift (no sets). Workout comments on day 0,
 * day 2 and day 4, which has no sets.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RoomHistoryDeletionRepositoryTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var workouts: RoomWorkoutRepository
    private lateinit var deletions: RoomHistoryDeletionRepository
    private lateinit var delete: DeleteWorkoutHistoryUseCase
    private lateinit var save: SaveSetUseCase
    private lateinit var bench: Exercise
    private lateinit var squat: Exercise
    private lateinit var deadlift: Exercise

    private val day0 = day
    private val day1 = day.plusDays(1)
    private val day2 = day.plusDays(2)
    private val day3 = day.plusDays(3)
    private val day4 = day.plusDays(4)

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        val categories = RoomCategoryRepository(database.categoryDao(), Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        deletions = RoomHistoryDeletionRepository(database.workoutSetDao(), Dispatchers.IO)
        delete = DeleteWorkoutHistoryUseCase(deletions)
        save =
            SaveSetUseCase(
                workouts,
                RebuildPersonalRecordsUseCase(
                    RoomRecordMarkRepository(database.workoutSetDao(), database, Dispatchers.IO),
                ),
                FakeSetAutomation(),
            )
        runBlocking {
            val legs = categories.addCategory(Category(name = "Legs", color = 1))
            bench = add("Bench", legs)
            squat = add("Squat", legs)
            deadlift = add("Deadlift", legs)
            log(bench, day0, 100.0, comment = "felt easy")
            log(bench, day0, 80.0)
            log(bench, day1, 95.0, completed = true)
            log(squat, day1, 140.0, comment = "deep")
            log(squat, day2, 150.0)
            log(bench, day3, 90.0, comment = "last one")
            workouts.saveWorkoutComment(WorkoutComment(day0, "short on time"))
            workouts.saveWorkoutComment(WorkoutComment(day2, "tired"))
            workouts.saveWorkoutComment(WorkoutComment(day4, "rest day"))
            database.rebuildAndStampMarks()
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun add(
        name: String,
        category: Long,
    ) = exercises.getExercise(
        exercises.addExercise(Exercise(name = name, categoryId = category, type = ExerciseType.WEIGHT_AND_REPS)),
    )!!

    private suspend fun log(
        exercise: Exercise,
        date: LocalDate,
        weightKg: Double,
        comment: String = "",
        completed: Boolean = false,
    ): WorkoutSet {
        val set = (save(exercise, date, SetValues(weightKg = weightKg, reps = 5)) as SaveSetResult.Saved).set
        if (comment.isNotEmpty()) workouts.updateSetComment(set.id, comment)
        if (completed) workouts.updateSetCompleted(set.id, true)
        return set
    }

    private suspend fun allSets() = listOf(bench, squat, deadlift).flatMap { exercises.getLoggedSets(it.id) }

    private suspend fun allComments() =
        workouts.getWorkoutComments(LocalDate.of(1900, 1, 1), LocalDate.of(2999, 12, 31))

    private suspend fun markedWeights(exercise: Exercise) =
        exercises.getLoggedSets(exercise.id).filter { it.isPersonalRecord }.map { it.weightKg }

    /** The stored marks of every exercise are what the rule says about its stored sets. */
    private suspend fun assertMarksAreCorrect() {
        for (exercise in listOf(bench, squat, deadlift)) {
            val sets = exercises.getLoggedSets(exercise.id)
            assertEquals(
                exercise.name,
                PersonalRecords.recordSetIds(exercise.type, sets),
                sets.filter { it.isPersonalRecord }.map { it.id }.toSet(),
            )
        }
    }

    @Test
    fun theThreeCountsAgreeWithTheDomainRule() =
        runTest {
            val sets = allSets()
            val comments = allComments()
            val scopes =
                listOf(
                    HistoryScope.All,
                    HistoryScope.DateRange(day1, day2),
                    HistoryScope.DateRange(day0, day0),
                    HistoryScope.DateRange(day3, day4),
                    HistoryScope.OneExercise(bench.id),
                    HistoryScope.OneExercise(squat.id),
                    HistoryScope.OneExercise(deadlift.id),
                )
            for (scope in scopes) {
                assertEquals(
                    scope.toString(),
                    HistoryCoverage.of(scope).counts(sets, comments),
                    deletions.observeCounts(scope).first(),
                )
            }
            assertEquals(HistoryCounts(6, 3, 4, 3), deletions.observeCounts(HistoryScope.All).first())
            // Days 1 and 2 lose all their sets; day 2's comment goes.
            assertEquals(HistoryCounts(3, 1, 2, 1), deletions.observeCounts(HistoryScope.DateRange(day1, day2)).first())
            // Bench leaves days 0 and 3 empty; day 1 keeps its squat set; no workout comment is counted.
            assertEquals(HistoryCounts(4, 2, 2, 0), deletions.observeCounts(HistoryScope.OneExercise(bench.id)).first())
        }

    private suspend fun recordTimes(): RoomWorkoutTimeRepository {
        val times = RoomWorkoutTimeRepository(database.workoutTimeDao(), Dispatchers.IO)
        for ((date, running) in listOf(day0 to false, day2 to false, day4 to true)) {
            val start = TimePoint(date.atTime(17, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
            times.saveWorkoutTime(WorkoutTime(date, start, if (running) null else start), seen = null)
        }
        return times
    }

    @Test
    fun workoutTimesAreCountedAndDeletedLikeWorkoutCommentsAndNeverByOneExercise() =
        runTest {
            val times = recordTimes()
            val all = LocalDate.MIN to LocalDate.MAX
            assertEquals(3, deletions.observeCounts(HistoryScope.All).first().workoutTimes)
            assertEquals(0, deletions.observeCounts(HistoryScope.OneExercise(bench.id)).first().workoutTimes)
            val restDays = HistoryScope.DateRange(day4, day4.plusDays(10))
            assertEquals(HistoryCounts(0, 0, 0, 1, workoutTimes = 1), deletions.observeCounts(restDays).first())

            val oneExercise = HistoryScope.OneExercise(bench.id)
            delete(oneExercise, deletions.observeCounts(oneExercise).first())
            assertEquals(
                "day 0, left without sets, keeps its time",
                3,
                times.getWorkoutTimesBetween(all.first, all.second).size,
            )

            val range = HistoryScope.DateRange(day1, day2)
            val shown = deletions.observeCounts(range).first()
            assertEquals(1, shown.workoutTimes)
            assertEquals(HistoryDeletion.Deleted(shown), delete(range, shown))
            assertEquals(listOf(day0, day4), times.getWorkoutTimesBetween(all.first, all.second).map { it.date })

            delete(HistoryScope.All, deletions.observeCounts(HistoryScope.All).first())
            assertTrue("the running timer too", times.getWorkoutTimesBetween(all.first, all.second).isEmpty())
        }

    @Test
    fun aTimeRecordedBetweenCountAndDeleteStopsTheDelete() =
        runTest {
            val scope = HistoryScope.DateRange(day3, day4)
            val shown = deletions.observeCounts(scope).first()
            recordTimes()
            val before = database.dumpAll()

            assertEquals(HistoryDeletion.Changed(shown.copy(workoutTimes = 1)), delete(scope, shown))
            assertEquals(before, database.dumpAll())
        }

    @Test
    fun deletingAllLeavesNoSetNoCommentAndNoMarkAndKeepsTheExercises() =
        runTest {
            val scope = HistoryScope.All
            val shown = deletions.observeCounts(scope).first()

            assertEquals(HistoryDeletion.Deleted(shown), delete(scope, shown))

            assertTrue(allSets().isEmpty())
            assertTrue(allComments().isEmpty())
            assertEquals(3, exercises.observeExercises().first().size)
            assertEquals(HistoryCounts.None, deletions.observeCounts(scope).first())
            assertTrue(database.marksAreCurrent())
        }

    @Test
    fun deletingARangeRemovesItsSetsAndCommentsAndHandsTheRecordToTheNextBestSet() =
        runTest {
            // Bench's record (100 kg) is on day 0; squat's (150 kg) on day 2.
            assertEquals(listOf(100.0), markedWeights(bench))
            assertEquals(listOf(150.0), markedWeights(squat))
            val scope = HistoryScope.DateRange(day0, day2)
            val shown = deletions.observeCounts(scope).first()

            assertEquals(HistoryDeletion.Deleted(HistoryCounts(5, 2, 3, 2)), delete(scope, shown))

            assertEquals(listOf(day3), allSets().map { it.date })
            // The comment of day 4 (no sets, outside the range) stays; those of day 0 and day 2 go.
            assertEquals(listOf(WorkoutComment(day4, "rest day")), allComments())
            // The 90 kg bench set on day 3 is now the best and carries the mark.
            assertEquals(listOf(90.0), markedWeights(bench))
            assertTrue(markedWeights(squat).isEmpty())
            assertMarksAreCorrect()
            assertTrue(database.marksAreCurrent())
        }

    @Test
    fun aRangeDeletesTheCommentOfADayWithoutSets() =
        runTest {
            val scope = HistoryScope.DateRange(day4, day4.plusDays(10))
            val shown = deletions.observeCounts(scope).first()
            assertEquals(HistoryCounts(0, 0, 0, 1), shown)

            assertEquals(HistoryDeletion.Deleted(shown), delete(scope, shown))

            assertEquals(6, allSets().size)
            assertEquals(listOf(day0, day2), allComments().map { it.date })
        }

    @Test
    fun deletingOneExerciseKeepsTheWorkoutCommentOfADayItLeavesEmpty() =
        runTest {
            val scope = HistoryScope.OneExercise(bench.id)
            val shown = deletions.observeCounts(scope).first()
            val squatBefore = exercises.getLoggedSets(squat.id)

            assertEquals(HistoryDeletion.Deleted(HistoryCounts(4, 2, 2, 0)), delete(scope, shown))

            assertTrue(exercises.getLoggedSets(bench.id).isEmpty())
            assertEquals(squatBefore, exercises.getLoggedSets(squat.id))
            // Day 0 had only bench sets: it has none now, and its workout comment stays.
            assertEquals(listOf(day0, day2, day4), allComments().map { it.date })
            assertTrue(workouts.observeSetsOn(day0).first().isEmpty())
            assertMarksAreCorrect()
            assertTrue(database.marksAreCurrent())
        }

    @Test
    fun aSetAddedBetweenCountAndDeleteStopsTheDeleteAndReturnsTheNewCounts() =
        runTest {
            for (scope in listOf(
                HistoryScope.All,
                HistoryScope.DateRange(day0, day1),
                HistoryScope.OneExercise(squat.id),
            )) {
                val shown = deletions.observeCounts(scope).first()
                log(squat, day1, 120.0)
                val before = database.dumpAll()

                val result = delete(scope, shown)

                assertEquals(scope.toString(), HistoryDeletion.Changed(shown.copy(sets = shown.sets + 1)), result)
                assertEquals(before, database.dumpAll())
            }
        }

    @Test
    fun aDeleteThatFailsMidwayChangesNothing() =
        runTest {
            val before = database.dumpAll()
            val failing = RecordRule { _, _ -> throw IllegalStateException("crash while rebuilding the marks") }
            for (scope in listOf(
                HistoryScope.All,
                HistoryScope.DateRange(day1, day2),
                HistoryScope.OneExercise(bench.id),
            )) {
                val shown = deletions.observeCounts(scope).first()
                try {
                    deletions.deleteIfCountsAre(scope, shown, failing)
                    fail("The delete of $scope should have failed")
                } catch (expected: IllegalStateException) {
                    assertEquals("crash while rebuilding the marks", expected.message)
                }
                // The sets and comments were deleted before the rebuild failed; the transaction undid it all.
                assertEquals(scope.toString(), before, database.dumpAll())
            }
            assertTrue(database.marksAreCurrent())
        }

    @Test
    fun aChoiceThatHoldsNothingCountsNothingAndDeletesNothing() =
        runTest {
            val before = database.dumpAll()
            val scope = HistoryScope.OneExercise(deadlift.id)
            val shown = deletions.observeCounts(scope).first()
            assertEquals(HistoryCounts.None, shown)
            assertEquals(HistoryCounts.None, deletions.observeCounts(HistoryScope.OneExercise(9_999)).first())
            assertEquals(
                HistoryCounts.None,
                deletions.observeCounts(HistoryScope.DateRange(day4.plusDays(1), day4.plusDays(9))).first(),
            )

            assertEquals(HistoryDeletion.Changed(HistoryCounts.None), delete(scope, shown))
            assertEquals(
                HistoryDeletion.Deleted(HistoryCounts.None),
                deletions.deleteIfCountsAre(
                    scope,
                    shown,
                    RecordRule {
                        _,
                        _,
                        ->
                        emptySet()
                    },
                ),
            )
            assertEquals(before, database.dumpAll())
        }

    @Test
    fun theCountsAndTheDayAndRangeReadsFollowADelete() =
        runTest(UnconfinedTestDispatcher()) {
            val counts = backgroundScope.emissionsOf(deletions.observeCounts(HistoryScope.All))
            val day1Sets = backgroundScope.emissionsOf(workouts.observeSetsOn(day1))
            val range = backgroundScope.emissionsOf(workouts.observeSetsBetween(day0, day4))
            assertEquals(6, counts.receive().sets)
            assertEquals(2, day1Sets.receive().size)
            assertEquals(6, range.receive().size)

            log(squat, day1, 100.0)
            assertEquals(7, counts.receiveUntil { it.sets == 7 }.sets)
            val oneDay = HistoryScope.DateRange(day1, day1)
            delete(oneDay, deletions.observeCounts(oneDay).first())

            assertEquals(4, counts.receiveUntil { it.sets == 4 }.sets)
            assertTrue(day1Sets.receiveUntil { it.isEmpty() }.isEmpty())
            assertEquals(4, range.receiveUntil { it.size == 4 }.size)
        }
}

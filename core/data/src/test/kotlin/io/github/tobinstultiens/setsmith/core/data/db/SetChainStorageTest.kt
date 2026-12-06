package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.useWriterConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomGoalRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.DoneRefusal
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeightRule
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogRequest
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogSet
import io.github.tobinstultiens.setsmith.core.domain.model.SetDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Drop chains and planned sets in the database (EFF-01): every write that touches a chain keeps it whole in one
 * transaction (adding a drop, a set with its drops, deleting a set with its drops, reordering, making a planned set
 * done, removing a day's planned sets, "Log all" with planned drops), and every read of history sees done sets only
 * while a day's own sets include its planned ones.
 */
@RunWith(AndroidJUnit4::class)
class SetChainStorageTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var workouts: RoomWorkoutRepository
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var transfers: RoomWorkoutTransferRepository
    private lateinit var bench: Exercise
    private lateinit var squat: Exercise

    private val day = LocalDate.of(2026, 12, 2)
    private val planDay = LocalDate.of(2026, 12, 4)
    private val records = RecordRule(PersonalRecords::recordSetIds)
    private val percentOf = DropWeightRule { parentKg, percent -> parentKg * percent / 100 }

    @Before
    fun setUp() {
        database = inMemoryDatabase(seeded = true)
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        transfers = RoomWorkoutTransferRepository(database.workoutTransferDao(), Dispatchers.IO)
        runBlocking {
            val all = exercises.observeExercises().first()
            bench = all.single { it.name == "Barbell Bench Press" }
            squat = all.single { it.name == "Barbell Squat" }
        }
    }

    @After
    fun tearDown() = database.close()

    private fun set(
        kg: Double,
        date: LocalDate = day,
        exercise: Exercise = bench,
        planned: Boolean = false,
        percent: Int? = null,
    ) = WorkoutSet(
        exerciseId = exercise.id,
        date = date,
        weightKg = kg,
        reps = 5,
        isPlanned = planned,
        dropPercent = percent,
    )

    private suspend fun markDone(
        id: Long,
        kg: Double,
        reps: Int,
        effort: EffortEdit = EffortEdit.Keep,
    ) = workouts.markSetDone(id, SetValues(weightKg = kg, reps = reps), effort, percentOf, records)

    private suspend fun sets(date: LocalDate = day) = workouts.observeSetsOn(date, bench.id).first()

    /** Three bench sets; the first with two drops added after the others were logged. */
    private suspend fun logChain(): List<WorkoutSet> {
        val first = workouts.addSet(set(100.0))
        workouts.addSet(set(102.5))
        workouts.addSet(set(105.0))
        workouts.addDrop(first.id, set(70.0, percent = 70))
        workouts.addDrop(first.id, set(50.0))
        return sets()
    }

    @Test
    fun aDropGoesDirectlyAfterItsSetsLastDropAndTheLaterSetsMoveUp() =
        runBlocking {
            val stored = logChain()
            assertEquals(listOf(100.0, 70.0, 50.0, 102.5, 105.0), stored.map { it.weightKg })
            assertEquals(listOf(1, 2, 3, 4, 5), stored.map { it.order })
            val head = stored[0]
            assertEquals(listOf(null, head.id, head.id, null, null), stored.map { it.parentSetId })
            assertEquals(listOf(SetType.NORMAL, SetType.DROP, SetType.DROP), stored.take(3).map { it.setType })
            assertEquals(listOf(null, 70, null), stored.take(3).map { it.dropPercent })
            // A drop of a drop, and a drop of a set that is gone, write nothing.
            assertNull(workouts.addDrop(stored[1].id, set(40.0)))
            assertNull(workouts.addDrop(9_999, set(40.0)))
            assertEquals(stored, sets())
        }

    @Test
    fun deletingASetDeletesItsDropsAndTheOthersKeepTheirOrder() =
        runBlocking {
            val stored = logChain()
            assertEquals(SetDeletion(deleted = true, drops = 2), workouts.deleteSet(stored[0].id))
            // The rest keep their order, as a deleted set always left it (the ranks may have gaps).
            assertEquals(listOf(102.5, 105.0), sets().map { it.weightKg })
            assertEquals(listOf(4, 5), sets().map { it.order })
            // Deleting one drop leaves its set and the other drops.
            val again = logChain()
            val drop = again.first { it.isDrop }
            assertEquals(SetDeletion(deleted = true, drops = 0), workouts.deleteSet(drop.id))
            assertEquals(again.size - 1, sets().size)
            assertEquals(SetDeletion.Nothing, workouts.deleteSet(9_999))
        }

    @Test
    fun aReorderMovesASetWithItsDropsAndADropCannotLeaveItsSet() =
        runBlocking {
            val stored = logChain()
            // The set 100 with its drops 70 and 50, then 102.5 and 105.
            val ids = stored.map { it.id }
            // The drops are asked to go to the end and the set to the middle: the chain stays together.
            workouts.reorderSets(day, bench.id, listOf(ids[3], ids[0], ids[4], ids[1], ids[2]))
            assertEquals(listOf(ids[3], ids[0], ids[1], ids[2], ids[4]), sets().map { it.id })
            assertEquals(listOf(1, 2, 3, 4, 5), sets().map { it.order })
        }

    @Test
    fun aSetWithDropsIsStoredWholeAndEffortIsWrittenWithTheValues() =
        runBlocking {
            workouts.addSet(set(90.0))
            val head =
                workouts.addSetWithDrops(
                    set(100.0).copy(effort = Effort.of(9), plan = SetPlan(RepRange.of(8, 12), Effort.of(8))),
                    listOf(set(70.0, percent = 70), set(50.0)),
                )
            val stored = sets()
            assertEquals(listOf(90.0, 100.0, 70.0, 50.0), stored.map { it.weightKg })
            assertEquals(listOf(null, null, head.id, head.id), stored.map { it.parentSetId })
            assertEquals(Effort.of(9), stored[1].effort)
            assertEquals(SetPlan(RepRange.of(8, 12), Effort.of(8)), stored[1].plan)

            workouts.updateSetValuesAndEffort(stored[1].copy(reps = 6), EffortEdit.To(Effort.of(7)))
            assertEquals(stored[1].copy(reps = 6, effort = Effort.of(7)), workouts.getSet(head.id))
            workouts.updateSetValuesAndEffort(stored[1], EffortEdit.Keep)
            assertEquals(stored[1].copy(effort = Effort.of(7)), workouts.getSet(head.id))
            workouts.updateSetValuesAndEffort(stored[1], EffortEdit.To(null))
            assertNull(workouts.getSet(head.id)?.effort)
        }

    @Test
    fun aPlannedSetIsMadeDoneWithItsPlannedDropsReweighedAndItsMarkBuilt() =
        runBlocking {
            val head =
                workouts.addSetWithDrops(
                    set(100.0, planDay, planned = true),
                    // A drop by percentage and a typed one: drops of a planned set are planned too.
                    listOf(set(70.0, planDay, percent = 70), set(55.0, planDay)),
                )
            val planned = sets(planDay)
            assertEquals(listOf(true, true, true), planned.map { it.isPlanned })
            // A planned drop cannot be done before its set; a done set cannot be done again.
            assertEquals(
                SetDoneResult.Refused(DoneRefusal.PARENT_PLANNED),
                markDone(planned[1].id, 70.0, 5),
            )

            val done = markDone(head.id, 110.0, 6)

            assertTrue(done is SetDoneResult.Done)
            assertEquals(1, (done as SetDoneResult.Done).dropsReweighed)
            val after = sets(planDay)
            assertEquals(listOf(false, true, true), after.map { it.isPlanned })
            assertEquals(listOf(110.0, 77.0, 55.0), after.map { it.weightKg })
            assertEquals(6, after[0].reps)
            // The marks were rebuilt in the same transaction: the done set is a record, the planned drops are not.
            assertEquals(listOf(true, false, false), after.map { it.isPersonalRecord })
            assertEquals(
                SetDoneResult.Refused(DoneRefusal.NOT_PLANNED),
                markDone(head.id, 110.0, 6),
            )
            assertEquals(
                SetDoneResult.Refused(DoneRefusal.NOT_FOUND),
                markDone(9_999, 110.0, 6),
            )
            // Now the drop can be done.
            assertTrue(
                markDone(after[1].id, 77.0, 5) is
                    SetDoneResult.Done,
            )
        }

    @Test
    fun removingADaysPlannedSetsLeavesTheDoneOnesAndCountsAChainOnce() =
        runBlocking {
            workouts.addSet(set(90.0, planDay))
            workouts.addSetWithDrops(set(100.0, planDay, planned = true), listOf(set(70.0, planDay, percent = 70)))
            workouts.addSet(set(140.0, planDay, exercise = squat, planned = true))
            workouts.addSet(set(100.0, day, planned = true))

            assertEquals(2, workouts.deletePlannedSets(planDay))

            assertEquals(listOf(90.0), workouts.observeSetsOn(planDay).first().map { it.weightKg })
            // Another day's planned set stays.
            assertEquals(1, sets(day).size)
            assertEquals(0, workouts.deletePlannedSets(planDay))
        }

    @Test
    fun theReadsOfHistorySeeDoneSetsOnlyAndADayOfPlannedSetsIsNotEmpty() =
        runBlocking {
            val done = workouts.addSet(set(100.0))
            workouts.addDrop(done.id, set(70.0))
            workouts.addSet(set(120.0, planDay, planned = true))
            workouts.addSet(set(130.0, day, planned = true))
            RoomGoalRepository(database.goalDao, Dispatchers.IO).addGoal(
                Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 150.0),
            )

            assertEquals(setOf(day), workouts.getWorkoutDates())
            assertEquals(setOf(day, planDay), workouts.getDatesWithSets())
            assertEquals(setOf(day), transfers.observeWorkoutDates().first())
            // The day itself shows its planned set; history does not.
            assertEquals(3, workouts.observeSetsOn(day).first().size)
            assertEquals(
                listOf(100.0, 70.0),
                workouts.observeSetsBetween(day, planDay).first().map { it.weightKg },
            )
            assertEquals(70.0, workouts.getLatestSet(bench.id)?.weightKg)
            assertEquals(100.0, workouts.getFirstSetOfPreviousWorkout(bench.id, planDay.plusDays(1))?.weightKg)
            assertEquals(listOf(100.0, 70.0), exercises.getLoggedSets(bench.id).map { it.weightKg })
            val history = RoomExerciseHistoryRepository(database.workoutSetDao(), Dispatchers.IO)
            assertEquals(
                listOf(day to listOf(100.0, 70.0)),
                history.getHistoryPage(bench.id, null, 10).map { page -> page.date to page.sets.map { it.weightKg } },
            )
            assertEquals(
                listOf(100.0, 70.0),
                RoomGoalRepository(database.goalDao, Dispatchers.IO).observeGoalSets().first().map { it.weightKg },
            )
            // A chain is one set; the usage counts the workout of done sets only.
            assertEquals(1, exercises.getExerciseContents(bench.id)?.setCount)
            assertEquals(1, exercises.observeExerciseUsage().first()[bench.id]?.workoutCount)
            assertEquals(day, exercises.observeExerciseUsage().first()[bench.id]?.lastDate)
        }

    @Test
    fun deletingHistoryCountsDoneChainsAndKeepsThePlannedSetsOfTheRange() =
        runBlocking {
            val done = workouts.addSet(set(100.0))
            workouts.addDrop(done.id, set(70.0))
            val planned = workouts.addSet(set(130.0, day, planned = true))
            val deletion = RoomHistoryDeletionRepository(database.workoutSetDao(), Dispatchers.IO)
            val scope = HistoryScope.DateRange(day, day)
            val counts = deletion.observeCounts(scope).first()
            assertEquals(1, counts.sets)
            // The day keeps its planned set, so it is not left without sets.
            assertEquals(0, counts.emptiedDays)

            val result = deletion.deleteIfCountsAre(scope, counts, records)

            assertEquals(HistoryDeletion.Deleted(counts), result)
            assertEquals(listOf(planned), workouts.observeSetsOn(day).first())
            assertEquals(HistoryCounts.None, deletion.observeCounts(scope).first())
        }

    @Test
    fun logAllWritesPlannedSetsWithTheirPlannedDropsLinkedInOneWrite() =
        runBlocking {
            workouts.addSet(set(90.0, planDay))
            val plan = SetPlan(RepRange.of(8, 12), Effort.of(8))
            val request =
                RoutineLogRequest(
                    planDay,
                    listOf(
                        RoutineLogSet(bench.id, SetValues(weightKg = 100.0, reps = 8), plan, isPlanned = true),
                        RoutineLogSet(
                            bench.id,
                            SetValues(weightKg = 70.0, reps = 8),
                            isPlanned = true,
                            parentIndex = 0,
                            dropPercent = 70,
                        ),
                        RoutineLogSet(squat.id, SetValues(weightKg = 140.0, reps = 5), isPlanned = true),
                        RoutineLogSet(bench.id, SetValues(weightKg = 100.0, reps = 8), plan, isPlanned = true),
                    ),
                )

            val result = transfers.logRoutineDay(request, records)

            assertTrue(result is RoutineLogResult.Logged)
            val bench = sets(planDay)
            assertEquals(listOf(90.0, 100.0, 70.0, 100.0), bench.map { it.weightKg })
            assertEquals(listOf(false, true, true, true), bench.map { it.isPlanned })
            assertEquals(listOf(null, null, bench[1].id, null), bench.map { it.parentSetId })
            assertEquals(listOf(null, null, 70, null), bench.map { it.dropPercent })
            assertEquals(plan, bench[1].plan)
            assertEquals(SetPlan.None, bench[2].plan)
            // Planned sets hold no record and add no workout.
            assertTrue(bench.drop(1).none { it.isPersonalRecord })
            assertEquals(emptyList<String>(), database.pragmaRows("PRAGMA foreign_key_check"))
        }

    @Test
    fun aChainWriteInterruptedHalfwayChangesNothing() =
        runBlocking {
            val stored = logChain()
            val before = database.dumpAll()
            database.useWriterConnection { connection ->
                connection.usePrepared(
                    "CREATE TEMP TRIGGER fail BEFORE DELETE ON workout_set WHEN OLD.set_type = 'DROP' " +
                        "BEGIN SELECT RAISE(ABORT, 'interrupted'); END",
                ) { it.step() }
            }
            assertTrue(runCatching { workouts.deleteSet(stored[0].id) }.isFailure)
            assertEquals(before, database.dumpAll())
        }
}

package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.useWriterConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.repository.RoomHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.data.repository.toDomain
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeightRule
import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryCoverage
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.model.CopyPick
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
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
 * More chain writes in the database (EFF-01): a drop never holds an effort; the values and the effort of a set are
 * one transaction, also when a planned set is made done; a copy and a partial move carry a set with its drops; and
 * "Delete workout history" deletes the done sets with their drops, keeps the planned sets and counts what it deletes.
 */
@RunWith(AndroidJUnit4::class)
class SetChainWritesStorageTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var workouts: RoomWorkoutRepository
    private lateinit var transfers: RoomWorkoutTransferRepository
    private lateinit var deletions: RoomHistoryDeletionRepository
    private var bench = 0L

    private val day = LocalDate.of(2026, 12, 2)
    private val other = LocalDate.of(2026, 12, 5)
    private val records = RecordRule(PersonalRecords::recordSetIds)
    private val percentOf = DropWeightRule { parentKg, percent -> parentKg * percent / 100 }

    @Before
    fun setUp() {
        database = inMemoryDatabase(seeded = true)
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        transfers = RoomWorkoutTransferRepository(database.workoutTransferDao(), Dispatchers.IO)
        deletions = RoomHistoryDeletionRepository(database.workoutSetDao(), Dispatchers.IO)
        bench =
            runBlocking {
                database
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .single { it.name == "Barbell Bench Press" }
                    .id
            }
    }

    @After
    fun tearDown() = database.close()

    private fun set(
        kg: Double,
        date: LocalDate = day,
        planned: Boolean = false,
        effort: Effort? = null,
    ) = WorkoutSet(exerciseId = bench, date = date, weightKg = kg, reps = 5, isPlanned = planned, effort = effort)

    private suspend fun sets(date: LocalDate = day) = workouts.observeSetsOn(date).first()

    private suspend fun execute(sql: String) =
        database.useWriterConnection { connection ->
            connection.usePrepared(sql) {
                it.step()
            }
        }

    private suspend fun failOnEffortWrite() =
        execute(
            "CREATE TEMP TRIGGER fail BEFORE UPDATE OF effort ON workout_set " +
                "BEGIN SELECT RAISE(ABORT, 'interrupted'); END",
        )

    @Test
    fun aDropNeverHoldsAnEffortWhicheverWriteGivesItOne() =
        runBlocking {
            val head =
                workouts.addSetWithDrops(
                    set(100.0, effort = Effort.of(9)),
                    listOf(set(70.0, effort = Effort.of(10))),
                )
            val added = workouts.addDrop(head.id, set(50.0, effort = Effort.of(10)))!!
            assertEquals(listOf(Effort.of(9), null, null), sets().map { it.effort })

            // Its values are written with the update; the effort it is given is not.
            workouts.updateSetValuesAndEffort(added.copy(weightKg = 45.0), EffortEdit.To(Effort.of(8)))
            assertEquals(45.0, workouts.getSet(added.id)?.weightKg)
            assertNull(workouts.getSet(added.id)?.effort)
            val dropsWithEffort = "SELECT COUNT(*) FROM workout_set WHERE set_type = 'DROP' AND effort IS NOT NULL"
            assertEquals(listOf("0"), database.pragmaRows(dropsWithEffort))

            // A drop with an effort that only a file from elsewhere could hold reads as none.
            execute("UPDATE workout_set SET effort = 9 WHERE id = ${added.id}")
            assertNull(workouts.getSet(added.id)?.effort)
        }

    @Test
    fun theValuesAndTheEffortOfASetAreOneWrite() =
        runBlocking {
            val stored = workouts.addSet(set(100.0, effort = Effort.of(8)))
            val before = database.dumpAll()
            failOnEffortWrite()

            // The effort write fails after the values were written: the values are undone with it.
            val write =
                runCatching {
                    workouts.updateSetValuesAndEffort(
                        stored.copy(weightKg = 110.0),
                        EffortEdit.To(Effort.of(9)),
                    )
                }

            assertTrue(write.isFailure)
            assertEquals(before, database.dumpAll())
            // Without an effort to write, the values are written alone.
            workouts.updateSetValuesAndEffort(stored.copy(weightKg = 110.0), EffortEdit.Keep)
            assertEquals(stored.copy(weightKg = 110.0), workouts.getSet(stored.id))
        }

    @Test
    fun aPlannedSetIsMadeDoneWithItsEffortInTheSameTransaction() =
        runBlocking {
            val head =
                workouts.addSetWithDrops(
                    set(100.0, other, planned = true),
                    listOf(set(70.0, other).copy(dropPercent = 70)),
                )
            val drop = sets(other)[1]

            val done =
                workouts.markSetDone(
                    head.id,
                    SetValues(weightKg = 110.0, reps = 6),
                    EffortEdit.To(Effort.of(9)),
                    percentOf,
                    records,
                )
            assertEquals(Effort.of(9), (done as SetDoneResult.Done).set.effort)
            // The drop is made done with values and no effort, whatever it is given.
            workouts.markSetDone(
                drop.id,
                SetValues(weightKg = 77.0, reps = 6),
                EffortEdit.To(Effort.of(10)),
                percentOf,
                records,
            )
            assertEquals(listOf(Effort.of(9), null), sets(other).map { it.effort })
            assertEquals(listOf(false, false), sets(other).map { it.isPlanned })

            // An interrupted effort write undoes the values, the done flag and the drop weights with it.
            val next = workouts.addSetWithDrops(set(100.0, planned = true), listOf(set(70.0).copy(dropPercent = 70)))
            val before = database.dumpAll()
            failOnEffortWrite()
            val write =
                runCatching {
                    workouts.markSetDone(
                        next.id,
                        SetValues(weightKg = 120.0, reps = 5),
                        EffortEdit.To(Effort.of(8)),
                        percentOf,
                        records,
                    )
                }
            assertTrue(write.isFailure)
            assertEquals(before, database.dumpAll())
        }

    @Test
    fun aCopyTakesASetWithItsDropsLinkedToTheCopyKeepsThePlanAndStateAndDropsTheEffort() =
        runBlocking {
            val plan = SetPlan(RepRange.of(8, 12), Effort.of(8))
            val head =
                workouts.addSetWithDrops(
                    set(100.0, effort = Effort.of(9)).copy(plan = plan),
                    listOf(set(70.0).copy(dropPercent = 70), set(50.0)),
                )
            val planned = workouts.addSetWithDrops(set(105.0, planned = true), listOf(set(75.0).copy(dropPercent = 70)))
            workouts.addSet(set(80.0, other))
            val seen = sets()
            // Only the sets are picked: their drops come along.
            val picks = listOf(head, planned).map { CopyPick(it.id, SetValues.of(it)) }

            val result = transfers.copySets(WorkoutCopyRequest(day, other, seen, picks), records)

            assertTrue(result is WorkoutCopyResult.Copied)
            val copies = sets(other).drop(1)
            assertEquals(listOf(100.0, 70.0, 50.0, 105.0, 75.0), copies.map { it.weightKg })
            assertEquals(listOf(2, 3, 4, 5, 6), copies.map { it.order })
            assertEquals(
                listOf(null, copies[0].id, copies[0].id, null, copies[3].id),
                copies.map { it.parentSetId },
            )
            assertEquals(
                listOf(SetType.NORMAL, SetType.DROP, SetType.DROP, SetType.NORMAL, SetType.DROP),
                copies.map {
                    it.setType
                },
            )
            assertEquals(listOf(false, false, false, true, true), copies.map { it.isPlanned })
            assertEquals(listOf(null, 70, null, null, 70), copies.map { it.dropPercent })
            assertEquals(plan, copies[0].plan)
            assertEquals(List(5) { null }, copies.map { it.effort })
            // The source day is as it was, but for the record mark the copy's rebuild gave its best set.
            assertEquals(seen, sets().map { it.copy(isPersonalRecord = false) })
            assertEquals(emptyList<String>(), database.pragmaRows("PRAGMA foreign_key_check"))
        }

    @Test
    fun aPartialMoveTakesASetWithItsDropsAndKeepsTheirIdsLinksAndState() =
        runBlocking {
            val kept = workouts.addSetWithDrops(set(100.0), listOf(set(70.0)))
            val moved = workouts.addSetWithDrops(set(102.5, effort = Effort.of(9)), listOf(set(72.5), set(52.5)))
            val planned =
                workouts.addSetWithDrops(set(105.0, planned = true).copy(comment = "Next week"), listOf(set(75.0)))
            val before = sets()
            val movedDrop = before.first { it.parentSetId == moved.id }
            // The user keeps set 1 and one drop of set 2: that drop still goes with its set.
            val plan =
                WorkoutMove.plan(
                    day,
                    other,
                    before,
                    null,
                    emptyList(),
                    null,
                    kept = setOf(kept.id, movedDrop.id),
                )

            val result = transfers.moveWorkout(plan, records)

            assertTrue(result is WorkoutMoveResult.Moved)
            assertEquals(listOf(kept.id, before[1].id), sets().map { it.id })
            val after = sets(other)
            val movedIds = before.drop(2).map { it.id }
            assertEquals(movedIds, after.map { it.id })
            assertEquals(listOf(null, moved.id, moved.id, null, planned.id), after.map { it.parentSetId })
            assertEquals(listOf(false, false, false, true, true), after.map { it.isPlanned })
            assertEquals(Effort.of(9), after[0].effort)
            assertEquals(listOf(1, 2), sets().map { it.order })
            assertEquals(emptyList<String>(), database.pragmaRows("PRAGMA foreign_key_check"))
        }

    @Test
    fun deletingHistoryDeletesDoneSetsWithTheirDropsKeepsPlannedSetsAndCountsWhatItDeletes() =
        runBlocking {
            // A done set with a done drop; a set made done whose drop is still planned; a planned set with its drop.
            // Comments on the done set, on the planned drop under the set made done (deleted with it, EFF-04) and on
            // the planned set (it stays, so its comment is not counted).
            val done = workouts.addSetWithDrops(set(100.0).copy(comment = "Felt heavy"), listOf(set(70.0)))
            val madeDone =
                workouts.addSetWithDrops(
                    set(102.5, planned = true),
                    listOf(set(72.5).copy(dropPercent = 70, comment = "Grip gave out")),
                )
            workouts.markSetDone(
                madeDone.id,
                SetValues(weightKg = 102.5, reps = 5),
                EffortEdit.Keep,
                percentOf,
                records,
            )
            val planned = workouts.addSetWithDrops(set(105.0, planned = true), listOf(set(75.0)))
            // A day with only a done set, and a day with only a planned set.
            workouts.addSet(set(90.0, other))
            val planDay = other.plusDays(1)
            workouts.addSet(set(95.0, planDay, planned = true))
            val all = database.workoutSetDao().getByExercise(bench).map { it.toDomain() }
            val scope = HistoryScope.All
            val counts = deletions.observeCounts(scope).first()

            // Three done sets, a chain once; two deleted rows with a comment, the planned drop's included; only the
            // day that held nothing but a done set is left without sets.
            assertEquals(HistoryCounts(sets = 3, setsWithComments = 2, emptiedDays = 1, workoutComments = 0), counts)
            assertEquals(HistoryCoverage.of(scope).counts(all, emptyList()), counts)
            // The count read once, which the delete compares with what was confirmed, says the same.
            val coverage = HistoryCoverage.of(scope)
            val once =
                database
                    .workoutSetDao()
                    .historyCounts(coverage.from, coverage.to, coverage.exerciseId, coverage.includesWorkoutComments)
            assertEquals(2, once.setsWithComments)
            assertEquals(3, once.sets)

            assertEquals(HistoryDeletion.Deleted(counts), deletions.deleteIfCountsAre(scope, counts, records))

            assertEquals(listOf(planned.id, planned.id), sets().map { it.parentSetId ?: it.id })
            assertTrue(done.id !in sets().map { it.id })
            assertEquals(emptyList<WorkoutSet>(), sets(other))
            assertEquals(listOf(95.0), sets(planDay).map { it.weightKg })
            // What is left is planned only: nothing to delete, so the screen offers no delete.
            assertTrue(deletions.observeCounts(scope).first().isEmpty)
            assertEquals(emptyList<String>(), database.pragmaRows("PRAGMA foreign_key_check"))
        }
}

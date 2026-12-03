package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.CommentText
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.model.CopyPick
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.MoveRefusal
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** "Copy workout", "Copy previous workout" and "Move workout" (LOG-08) on the fakes. */
class WorkoutTransferUseCasesTest {
    private val source = LocalDate.of(2026, 11, 30)
    private val target = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 3, name = "Run", categoryId = 3, type = ExerciseType.DISTANCE_AND_TIME)
    private val all = listOf(bench, squat, run)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(all)
    private val typeOf = { id: Long -> all.first { it.id == id }.type }
    private val transfers = FakeWorkoutTransferRepository(workouts, typeOf)
    private val rebuild = RebuildPersonalRecordsUseCase(FakeRecordMarkRepository(workouts, typeOf))
    private val copy = CopyWorkoutUseCase(transfers, exercises)
    private val copyPrevious = CopyPreviousWorkoutUseCase(transfers)
    private val times = FakeWorkoutTimeRepository(workouts)
    private val move = MoveWorkoutUseCase(workouts, transfers, FakeSupersetRepository(workouts, typeOf), times)

    private suspend fun log(
        exercise: Exercise,
        date: LocalDate = source,
        weightKg: Double = 80.0,
        reps: Int = 5,
        comment: String = "",
        completed: Boolean = false,
    ): WorkoutSet {
        val added =
            workouts.addSet(
                WorkoutSet(
                    exerciseId = exercise.id,
                    date = date,
                    weightKg = if (exercise == run) 0.0 else weightKg,
                    reps = if (exercise == run) 0 else reps,
                    distanceMetres = if (exercise == run) 5000.0 else 0.0,
                    distanceUnit = if (exercise == run) DistanceUnit.KILOMETRES else DistanceUnit.METRES,
                    durationSeconds = if (exercise == run) 1500 else 0,
                    comment = comment,
                    isCompleted = completed,
                ),
            )
        rebuild(exercise.id)
        return workouts.getSet(added.id)!!
    }

    private suspend fun day(date: LocalDate) = workouts.observeSetsOn(date).first()

    private suspend fun request(
        picks: List<CopyPick>,
        seen: List<WorkoutSet>? = null,
    ) = WorkoutCopyRequest(source, target, seen ?: day(source), picks)

    @Test
    fun `copying ticked sets adds new sets to the target and leaves the source as it was`() =
        runTest {
            val first = log(bench, weightKg = 100.0, comment = "Belt", completed = true)
            log(bench, weightKg = 105.0)
            val runSet = log(run)
            val sourceBefore = day(source)

            val result =
                copy(
                    request(listOf(CopyPick(first.id, SetValues.of(first)), CopyPick(runSet.id, SetValues.of(runSet)))),
                )

            assertTrue(result is WorkoutCopyResult.Copied)
            assertEquals(sourceBefore, day(source))
            val copied = day(target)
            assertEquals(listOf(bench.id, run.id), copied.map { it.exerciseId })
            assertEquals(listOf("", ""), copied.map { it.comment })
            assertEquals(listOf(false, false), copied.map { it.isCompleted })
            assertEquals(100.0, copied[0].weightKg, 0.0)
            assertEquals(DistanceUnit.KILOMETRES, copied[1].distanceUnit)
            assertTrue(copied.none { it.id in sourceBefore.map { s -> s.id } })
        }

    @Test
    fun `a changed value is stored by the Track tab's rules and an invalid one writes nothing`() =
        runTest {
            val first = log(bench, weightKg = 100.0)

            val invalid = copy(request(listOf(CopyPick(first.id, SetValues(weightKg = 0.0, reps = 0)))))
            assertEquals(WorkoutCopyResult.InvalidValues(first.id), invalid)
            assertEquals(emptyList<WorkoutSet>(), day(target))

            // A distance typed into a weight-and-reps set is not stored: the type does not record it.
            copy(request(listOf(CopyPick(first.id, SetValues(weightKg = 90.0, reps = 3, distanceMetres = 7.0)))))
            val stored = day(target).single()
            assertEquals(90.0, stored.weightKg, 0.0)
            assertEquals(3, stored.reps)
            assertEquals(0.0, stored.distanceMetres, 0.0)
            assertEquals(100.0, workouts.getSet(first.id)!!.weightKg, 0.0)
        }

    @Test
    fun `an unchanged set is copied bit for bit, even a value its type does not record`() =
        runTest {
            // Imported data may carry a value outside the type; a copy is still the source's values exactly.
            val odd =
                workouts.addSet(
                    WorkoutSet(
                        exerciseId = bench.id,
                        date = source,
                        weightKg = 102.05828,
                        reps = 5,
                        distanceMetres = 3.0,
                    ),
                )

            copy(request(listOf(CopyPick(odd.id, SetValues.of(odd)))))

            val stored = day(target).single()
            assertEquals(odd.weightKg.toRawBits(), stored.weightKg.toRawBits())
            assertEquals(3.0, stored.distanceMetres, 0.0)
        }

    @Test
    fun `a source that changed since the user saw it writes nothing`() =
        runTest {
            val first = log(bench)
            val seen = day(source)
            log(bench, weightKg = 120.0)

            assertEquals(
                WorkoutCopyResult.SourceChanged,
                copy(request(listOf(CopyPick(first.id, SetValues.of(first))), seen)),
            )
            assertEquals(emptyList<WorkoutSet>(), day(target))

            // A set deleted "at the same time" as the write is caught in the write itself.
            val now = day(source)
            transfers.beforeWrite = { workouts.deleteSet(now.last().id) }
            assertEquals(
                WorkoutCopyResult.SourceChanged,
                copy(request(listOf(CopyPick(first.id, SetValues.of(first))), now)),
            )
            assertEquals(emptyList<WorkoutSet>(), day(target))
        }

    @Test
    fun `nothing ticked, or a day onto itself, copies nothing`() =
        runTest {
            val first = log(bench)

            assertEquals(WorkoutCopyResult.NothingToCopy, copy(request(emptyList())))
            assertEquals(
                WorkoutCopyResult.NothingToCopy,
                copy(WorkoutCopyRequest(source, source, day(source), listOf(CopyPick(first.id, SetValues.of(first))))),
            )
            assertEquals(1, workouts.allSets.size)
        }

    @Test
    fun `a copy that equals an existing record does not take the trophy from the earlier set`() =
        runTest {
            val record = log(bench, weightKg = 100.0)
            assertTrue(record.isPersonalRecord)

            copy(request(listOf(CopyPick(record.id, SetValues.of(record)))))

            assertTrue(workouts.getSet(record.id)!!.isPersonalRecord)
            assertEquals(listOf(false), day(target).map { it.isPersonalRecord })
            // A copy that beats it takes the trophy, since the marks are rebuilt after the write.
            copy(request(listOf(CopyPick(record.id, SetValues(weightKg = 110.0, reps = 5)))))
            assertEquals(listOf(false, true), day(target).map { it.isPersonalRecord })
            assertEquals(false, workouts.getSet(record.id)!!.isPersonalRecord)
        }

    @Test
    fun `copy previous copies the latest earlier workout whole and names it`() =
        runTest {
            log(squat, date = source.minusDays(3))
            log(bench, comment = "Paused", completed = true)
            log(squat)
            log(bench, date = target.plusDays(1))
            workouts.saveWorkoutComment(WorkoutComment(source, "Not copied"))

            val result = copyPrevious(target)

            assertEquals(source, (result as WorkoutCopyResult.Copied).source)
            assertEquals(listOf(bench.id, squat.id), day(target).map { it.exerciseId })
            assertEquals(listOf("", ""), day(target).map { it.comment })
            assertEquals(null, workouts.observeWorkoutComment(target).first())
            assertEquals(WorkoutCopyResult.NothingToCopy, copyPrevious(source.minusDays(3)))
        }

    @Test
    fun `a move onto an empty day moves every set with its id, comment and tick, and the workout comment`() =
        runTest {
            val first = log(bench, comment = "Belt", completed = true)
            val second = log(squat)
            workouts.saveWorkoutComment(WorkoutComment(source, "Heavy"))
            val plan = move.plan(source, target)

            val result = move(plan)

            assertEquals(WorkoutMoveResult.Moved(plan), result)
            assertEquals(emptyList<WorkoutSet>(), day(source))
            val moved = day(target)
            assertEquals(listOf(first.id, second.id), moved.map { it.id })
            assertEquals(first.copy(date = target, isPersonalRecord = moved[0].isPersonalRecord), moved[0])
            assertEquals(WorkoutComment(target, "Heavy"), workouts.observeWorkoutComment(target).first())
            assertEquals(null, workouts.observeWorkoutComment(source).first())
        }

    @Test
    fun `a move onto a workout appends the sets and joins the comments, target first`() =
        runTest {
            val existing = log(squat, date = target)
            val movedSquat = log(squat)
            val movedBench = log(bench)
            workouts.saveWorkoutComment(WorkoutComment(source, "Moved"))
            workouts.saveWorkoutComment(WorkoutComment(target, "Already there"))
            val plan = move.plan(source, target)

            move(plan)

            assertEquals(listOf(existing.id, movedSquat.id, movedBench.id), day(target).map { it.id })
            assertEquals(listOf(1, 2, 1), day(target).map { it.order })
            assertEquals("Already there\nMoved", workouts.observeWorkoutComment(target).first()?.text)
        }

    @Test
    fun `a move whose days changed since the confirmation moves nothing and states them again`() =
        runTest {
            log(bench)
            val plan = move.plan(source, target)
            log(squat, date = target)
            val before = workouts.allSets

            val result = move(plan)

            assertEquals(WorkoutMoveResult.Changed(move.plan(source, target)), result)
            assertEquals(before, workouts.allSets)
        }

    @Test
    fun `a move whose joined comment would be too long moves nothing`() =
        runTest {
            log(bench)
            workouts.saveWorkoutComment(WorkoutComment(source, "m".repeat(CommentText.MAX_LENGTH)))
            workouts.saveWorkoutComment(WorkoutComment(target, "t"))
            val before = workouts.allSets to workouts.allComments

            assertEquals(WorkoutMoveResult.Refused(MoveRefusal.COMMENT_TOO_LONG), move(move.plan(source, target)))
            assertEquals(before, workouts.allSets to workouts.allComments)
            assertEquals(WorkoutMoveResult.Refused(MoveRefusal.SAME_DAY), move(move.plan(source, source)))
            assertEquals(emptyList<Any>(), transfers.moveRequests)
        }

    @Test
    fun `a moved record keeps or loses the trophy by its new date`() =
        runTest {
            val earlier = log(bench, weightKg = 100.0)
            val later = log(bench, date = target, weightKg = 100.0)
            assertEquals(listOf(true, false), listOf(earlier, later).map { workouts.getSet(it.id)!!.isPersonalRecord })

            // Moved after the tie, the set that was first now comes second and hands the trophy over.
            move(move.plan(source, target.plusDays(1)))

            assertEquals(listOf(false, true), listOf(earlier, later).map { workouts.getSet(it.id)!!.isPersonalRecord })
        }

    private fun time(
        date: LocalDate,
        startHour: Int,
        endHour: Int? = startHour + 1,
    ) = WorkoutTime(
        date,
        TimePoint(date.atTime(startHour, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC),
        endHour?.let { TimePoint(date.atTime(it, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC) },
    )

    @Test
    fun `a move takes the workout time along with its instants and asks nothing more for it`() =
        runTest {
            log(bench)
            val recorded = time(source, 18)
            times.put(recorded)
            val plan = move.plan(source, target)

            assertEquals(recorded, plan.moved.time)
            assertFalse(WorkoutMove.needsConfirmation(plan))
            assertEquals(WorkoutMoveResult.Moved(plan), move(plan))
            assertEquals(listOf(recorded.copy(date = target)), times.all)
        }

    @Test
    fun `a move onto a day with its own time keeps that one, drops the moved one, and asks first`() =
        runTest {
            log(bench)
            times.put(time(source, 18))
            val kept = time(target, 7, endHour = null)
            times.put(kept)
            val plan = move.plan(source, target)

            assertTrue(WorkoutMove.needsConfirmation(plan))
            assertTrue(WorkoutMove.dropsMovedTime(plan))
            move(plan)
            assertEquals(listOf(kept), times.all)
        }

    @Test
    fun `a time started or stopped since the confirmation moves nothing`() =
        runTest {
            log(bench)
            times.put(time(source, 18, endHour = null))
            val plan = move.plan(source, target)
            times.stopWorkoutTime(source, time(source, 18).end!!)
            val before = times.all

            assertEquals(WorkoutMoveResult.Changed(move.plan(source, target)), move(plan))
            assertEquals(before, times.all)
            assertEquals(listOf(bench.id), day(source).map { it.exerciseId })
        }

    @Test
    fun `copying a workout never copies its time`() =
        runTest {
            val first = log(bench)
            times.put(time(source, 18))

            copy(request(listOf(CopyPick(first.id, SetValues.of(first)))))
            copyPrevious(target.plusDays(1))

            assertEquals(listOf(time(source, 18)), times.all)
        }
}

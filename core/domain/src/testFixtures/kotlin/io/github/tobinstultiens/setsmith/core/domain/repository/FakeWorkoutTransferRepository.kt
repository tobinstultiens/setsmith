package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetMoveStep
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetTransfer
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMoveWrites
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.CopyPick
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogRequest
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMovePlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * In-memory [WorkoutTransferRepository] for tests: it copies and moves the sets and comments of [workouts] by the
 * domain rules the Room implementation uses, and rebuilds the marks of the exercises it touched like
 * [FakeRecordMarkRepository], so screens that observe [workouts] follow. Supersets (LOG-11) are carried by the rules
 * of `SupersetTransfer`, as in the Room implementation. [typeOf] gives the type of an exercise; by default weight and
 * reps.
 */
class FakeWorkoutTransferRepository(
    private val workouts: FakeWorkoutRepository,
    private val typeOf: (Long) -> ExerciseType? = { ExerciseType.WEIGHT_AND_REPS },
) : WorkoutTransferRepository {
    /** Runs at the start of every write, before the days are read again: a test can change them "at the same time". */
    var beforeWrite: suspend () -> Unit = {}

    /** The copy requests that reached the repository, in order. */
    val copyRequests = mutableListOf<WorkoutCopyRequest>()

    /** The "Log all" requests of routine days (RTN-03) that reached the repository, in order. */
    val logRequests = mutableListOf<RoutineLogRequest>()

    /** The moves that reached the repository, in order, with the plan they were confirmed with. */
    val moveRequests = mutableListOf<WorkoutMovePlan>()

    private val supersets = FakeSupersetRepository(workouts, typeOf)

    override fun observeWorkoutDates(): Flow<Set<LocalDate>> =
        workouts.observeHistory().map { (sets, _) -> sets.mapTo(mutableSetOf()) { it.date } }.distinctUntilChanged()

    override suspend fun copySets(
        request: WorkoutCopyRequest,
        rule: RecordRule,
    ): WorkoutCopyResult {
        copyRequests += request
        beforeWrite()
        val sourceDay = day(request.source)
        if (!WorkoutTransfer.sourceIsUnchanged(request.seen, sourceDay) ||
            !SupersetTransfer.isUnchanged(request.seenSupersets, workouts.supersetsOn(request.source))
        ) {
            return WorkoutCopyResult.SourceChanged
        }
        return copy(request.source, sourceDay, request.picks, request.target, rule)
    }

    override suspend fun copyPreviousWorkout(
        target: LocalDate,
        rule: RecordRule,
    ): WorkoutCopyResult {
        beforeWrite()
        val source =
            WorkoutTransfer.previousWorkoutDate(workouts.allSets.map { it.date }, target)
                ?: return WorkoutCopyResult.NothingToCopy
        val sourceDay = day(source)
        return copy(source, sourceDay, WorkoutTransfer.wholeDay(sourceDay), target, rule)
    }

    private fun copy(
        source: LocalDate,
        sourceDay: List<WorkoutSet>,
        picks: List<CopyPick>,
        target: LocalDate,
        rule: RecordRule,
    ): WorkoutCopyResult {
        if (source == target) return WorkoutCopyResult.NothingToCopy
        val copies = WorkoutTransfer.copies(sourceDay, picks, day(target), target)
        if (copies.isEmpty()) return WorkoutCopyResult.NothingToCopy
        val stored = workouts.insertAsGiven(copies)
        supersets.carry(workouts.supersetsOn(source), copies.map { it.exerciseId }.toSet(), target)
        rebuild(copies.map { it.exerciseId }, rule)
        val byId = workouts.allSets.associateBy { it.id }
        return WorkoutCopyResult.Copied(source, stored.map { byId.getValue(it.id) })
    }

    override suspend fun logRoutineDay(
        request: RoutineLogRequest,
        rule: RecordRule,
    ): RoutineLogResult {
        logRequests += request
        beforeWrite()
        val known = request.sets.filter { typeOf(it.exerciseId) != null }
        val added = WorkoutTransfer.logged(known, day(request.date), request.date)
        if (added.isEmpty()) return RoutineLogResult.NothingToLog
        val stored = workouts.insertAsGiven(added)
        supersets.carry(request.supersets, added.map { it.exerciseId }.toSet(), request.date)
        rebuild(added.map { it.exerciseId }, rule)
        val byId = workouts.allSets.associateBy { it.id }
        return RoutineLogResult.Logged(stored.map { byId.getValue(it.id) })
    }

    override suspend fun moveWorkout(
        confirmed: WorkoutMovePlan,
        rule: RecordRule,
    ): WorkoutMoveResult {
        moveRequests += confirmed
        beforeWrite()
        val fromSets = day(confirmed.from)
        val toSets = day(confirmed.to)
        val fromSupersets = workouts.supersetsOn(confirmed.from)
        val toSupersets = workouts.supersetsOn(confirmed.to)
        val kept = confirmed.kept.toSet()
        val current =
            WorkoutMove.plan(
                confirmed.from,
                confirmed.to,
                fromSets,
                comment(confirmed.from),
                toSets,
                comment(confirmed.to),
                fromSupersets,
                toSupersets,
                workouts.workoutTimes.value[confirmed.from],
                workouts.workoutTimes.value[confirmed.to],
                kept,
            )
        if (current != confirmed) return WorkoutMoveResult.Changed(current)
        WorkoutMove.refusal(current)?.let { return WorkoutMoveResult.Refused(it) }
        val writes = WorkoutMoveWrites.of(fromSets, kept, toSets, fromSupersets, toSupersets)
        val steps = writes.supersets.associateBy { it.supersetId }
        workouts.relocate(writes.moves, confirmed.to) { stored ->
            stored.mapNotNull { superset ->
                when (val step = steps[superset.id].takeIf { superset.date == confirmed.from }) {
                    null -> {
                        superset
                    }

                    is SupersetMoveStep.Moved -> {
                        superset.copy(
                            date = confirmed.to,
                            exerciseIds = without(superset, step.leaving),
                        )
                    }

                    is SupersetMoveStep.Stays -> {
                        superset.copy(exerciseIds = without(superset, step.leaving))
                    }

                    is SupersetMoveStep.Dissolved -> {
                        null
                    }
                }
            }
        }
        workouts.relocate(writes.sourceOrder, confirmed.from)
        workouts.updateSupersets { all ->
            all + writes.created.map { it.source.copy(id = 0, date = confirmed.to, exerciseIds = it.exerciseIds) }
        }
        supersets.carry(emptyList(), emptySet(), confirmed.to)
        if (current.isWholeWorkout) {
            WorkoutMove.joinedComment(current)?.let { workouts.saveWorkoutComment(WorkoutComment(confirmed.to, it)) }
            workouts.deleteWorkoutComment(confirmed.from)
            // The workout time goes along unless the target day keeps its own (WorkoutTimeRules.afterMove).
            val time = WorkoutMove.timeAfter(current)
            workouts.workoutTimes.update { byDate ->
                (byDate - confirmed.from - confirmed.to) + listOfNotNull(time).associateBy { it.date }
            }
        }
        rebuild(writes.recordExerciseIds, rule)
        return WorkoutMoveResult.Moved(current)
    }

    private fun without(
        superset: Superset,
        leaving: List<Long>,
    ) = superset.exerciseIds - leaving.toSet()

    private fun day(date: LocalDate) = workouts.allSets.filter { it.date == date }

    private fun comment(date: LocalDate) = workouts.allComments.firstOrNull { it.date == date }?.text

    private fun rebuild(
        exerciseIds: List<Long>,
        rule: RecordRule,
    ) {
        exerciseIds.distinct().forEach { exerciseId ->
            val type = typeOf(exerciseId) ?: return@forEach
            workouts.replaceMarks(
                exerciseId,
                rule.recordIds(type, workouts.allSets.filter { it.exerciseId == exerciseId }),
            )
        }
    }
}

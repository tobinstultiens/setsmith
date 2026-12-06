package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryCoverage
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * In-memory [HistoryDeletionRepository] for tests: it counts and deletes the sets, comments and workout times of
 * [workouts] by
 * [HistoryCoverage], and rebuilds the marks of what is left like [FakeRecordMarkRepository] does, so screens that
 * observe [workouts] follow a delete. [typeOf] gives the type of an exercise; by default weight and reps.
 */
class FakeHistoryDeletionRepository(
    private val workouts: FakeWorkoutRepository,
    private val typeOf: (Long) -> ExerciseType? = { ExerciseType.WEIGHT_AND_REPS },
) : HistoryDeletionRepository {
    /** Runs at the start of every delete, before the recount: a test can change the history "at the same time". */
    var beforeDelete: suspend () -> Unit = {}

    /** The deletes that were asked for, in order, with the counts they were confirmed with. */
    val requests = mutableListOf<Pair<HistoryScope, HistoryCounts>>()

    override fun observeCounts(scope: HistoryScope): Flow<HistoryCounts> {
        val coverage = HistoryCoverage.of(scope)
        return combine(workouts.observeHistory(), workouts.workoutTimes) { (sets, comments), times ->
            coverage.counts(sets, comments, times.values.toList())
        }.distinctUntilChanged()
    }

    override suspend fun deleteIfCountsAre(
        scope: HistoryScope,
        confirmed: HistoryCounts,
        rule: RecordRule,
    ): HistoryDeletion {
        requests += scope to confirmed
        beforeDelete()
        val coverage = HistoryCoverage.of(scope)
        val current =
            coverage.counts(
                workouts.allSets,
                workouts.allComments,
                workouts.workoutTimes.value.values
                    .toList(),
            )
        if (current != confirmed) return HistoryDeletion.Changed(current)
        workouts.removeHistory(
            coverage.deletes(workouts.allSets),
            coverage::coversWorkoutComment,
            coverage::coversWorkoutTime,
        )
        val rebuilt = coverage.marksToRebuild?.let(::listOf) ?: workouts.allSets.map { it.exerciseId }.distinct()
        rebuilt.forEach { exerciseId ->
            val type = typeOf(exerciseId) ?: return@forEach
            workouts.replaceMarks(
                exerciseId,
                rule.recordIds(type, workouts.allSets.filter { it.exerciseId == exerciseId }),
            )
        }
        return HistoryDeletion.Deleted(current)
    }
}

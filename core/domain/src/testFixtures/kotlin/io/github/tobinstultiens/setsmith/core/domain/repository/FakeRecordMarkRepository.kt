package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase

/**
 * In-memory [RecordMarkRepository] for tests: it rewrites the marks of the sets of [workouts], so both stay in
 * step. [typeOf] gives the type of an exercise; by default every exercise is weight and reps.
 */
class FakeRecordMarkRepository(
    private val workouts: FakeWorkoutRepository,
    private val typeOf: (Long) -> ExerciseType? = { ExerciseType.WEIGHT_AND_REPS },
) : RecordMarkRepository {
    /** The ids of the exercises whose marks were rebuilt one by one, in order. */
    val rebuilt = mutableListOf<Long>()

    override suspend fun rebuildMarks(
        exerciseId: Long,
        rule: RecordRule,
    ) {
        rebuilt += exerciseId
        rebuildOne(exerciseId, rule)
    }

    override suspend fun rebuildAllMarks(rule: RecordRule): Int =
        workouts.allSets
            .map { it.exerciseId }
            .distinct()
            .sumOf { rebuildOne(it, rule) }

    /** True until the first [rebuildAllMarksIfStale]: like a database whose marks were never built. */
    var isStale = true

    override suspend fun rebuildAllMarksIfStale(rule: RecordRule): Boolean {
        if (!isStale) return false
        rebuildAllMarks(rule)
        isStale = false
        return true
    }

    private fun rebuildOne(
        exerciseId: Long,
        rule: RecordRule,
    ): Int {
        val type = typeOf(exerciseId) ?: return 0
        val sets = workouts.allSets.filter { it.exerciseId == exerciseId }
        return workouts.replaceMarks(exerciseId, rule.recordIds(type, sets))
    }
}

/** A [RebuildPersonalRecordsUseCase] that keeps the marks of the sets of this fake in step (weight and reps rule). */
fun FakeWorkoutRepository.rebuildRecords() = RebuildPersonalRecordsUseCase(FakeRecordMarkRepository(this))

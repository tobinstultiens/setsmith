package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetTransfer
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * In-memory [SupersetRepository] for tests, on the supersets [workouts] stores (see [FakeWorkoutRepository]), by the
 * domain rules the Room implementation uses: the same checks, the same order, the same copy rules. [typeOf] gives the
 * type of an exercise for rebuilding record marks after "Copy superset"; by default weight and reps.
 */
class FakeSupersetRepository(
    private val workouts: FakeWorkoutRepository,
    private val typeOf: (Long) -> ExerciseType? = { ExerciseType.WEIGHT_AND_REPS },
) : SupersetRepository {
    /** Runs at the start of every write: a test can change the day "at the same time". */
    var beforeWrite: suspend () -> Unit = {}

    /** The writes that reached the repository, by name, in order. */
    val writes = mutableListOf<String>()

    override fun observeSupersetsOn(date: LocalDate): Flow<List<Superset>> =
        workouts.observeSupersets().map { workouts.supersetsOn(date) }.distinctUntilChanged()

    override fun observeRecentSupersets(
        before: LocalDate,
        limit: Int,
    ): Flow<List<Superset>> =
        workouts
            .observeSupersets()
            .map { all ->
                all
                    .map { it.date }
                    .filter { it < before }
                    .distinct()
                    .sortedDescending()
                    .flatMap { workouts.supersetsOn(it) }
                    .take(limit)
            }.distinctUntilChanged()

    override suspend fun createSuperset(
        date: LocalDate,
        exerciseIds: List<Long>,
        settings: SupersetSettings,
    ): SupersetWriteResult {
        writes += "create"
        beforeWrite()
        val day = dayOrder(date)
        val ofDay = workouts.supersetsOn(date)
        if (SupersetRules.selection(exerciseIds, day, ofDay) != SupersetSelection.Create ||
            !SupersetRules.isValid(settings)
        ) {
            return SupersetWriteResult.Refused
        }
        val normalized = SupersetRules.normalized(settings)
        val created =
            Superset(
                0,
                date,
                normalized.name,
                normalized.color,
                normalized.jumpBetweenExercises,
                exerciseIds.distinct(),
                normalized.restAfterFullRound,
            )
        workouts.updateSupersets { it + created }
        regroup(date)
        return SupersetWriteResult.Done(workouts.allSupersets.last().id)
    }

    override suspend fun addToSuperset(
        supersetId: Long,
        exerciseIds: List<Long>,
    ): SupersetWriteResult {
        writes += "add"
        beforeWrite()
        val superset = find(supersetId) ?: return SupersetWriteResult.Refused
        val selection =
            SupersetRules.selection(
                superset.exerciseIds + exerciseIds,
                dayOrder(superset.date),
                workouts.supersetsOn(superset.date),
            )
        if (selection != SupersetSelection.AddTo(supersetId, exerciseIds.distinct())) return SupersetWriteResult.Refused
        val order = dayOrder(superset.date)
        // The added exercises follow the members, in their relative order.
        val moved = order.filter { it !in exerciseIds }.toMutableList()
        moved.addAll(moved.indexOf(superset.exerciseIds.last()) + 1, order.filter { it in exerciseIds })
        workouts.updateSupersets { all ->
            all.map { if (it.id == supersetId) it.copy(exerciseIds = it.exerciseIds + exerciseIds.distinct()) else it }
        }
        workouts.storeOrder(superset.date, moved)
        regroup(superset.date)
        return SupersetWriteResult.Done(supersetId)
    }

    override suspend fun updateSuperset(
        supersetId: Long,
        settings: SupersetSettings,
    ): SupersetWriteResult {
        writes += "update"
        beforeWrite()
        val superset = find(supersetId) ?: return SupersetWriteResult.Refused
        if (!SupersetRules.isValid(settings, superset.color)) return SupersetWriteResult.Refused
        val normalized = SupersetRules.normalized(settings)
        workouts.updateSupersets { all ->
            all.map {
                if (it.id == supersetId) {
                    it.copy(
                        name = normalized.name,
                        color = normalized.color,
                        jumpBetweenExercises = normalized.jumpBetweenExercises,
                        restAfterFullRound = normalized.restAfterFullRound,
                    )
                } else {
                    it
                }
            }
        }
        return SupersetWriteResult.Done(supersetId)
    }

    override suspend fun removeFromSuperset(
        supersetId: Long,
        exerciseId: Long,
    ): SupersetWriteResult {
        writes += "remove"
        beforeWrite()
        val superset = find(supersetId) ?: return SupersetWriteResult.Refused
        if (exerciseId !in superset.exerciseIds) return SupersetWriteResult.Refused
        val others = workouts.supersetsOn(superset.date).filter { it.id != supersetId }.map { it.exerciseIds }
        val order = SupersetOrder.afterLeaving(dayOrder(superset.date), others, superset.exerciseIds, exerciseId)
        workouts.updateSupersets { all ->
            all.map { if (it.id == supersetId) it.copy(exerciseIds = it.exerciseIds - exerciseId) else it }
        }
        workouts.storeOrder(superset.date, order)
        return SupersetWriteResult.Done(supersetId.takeIf { find(it) != null })
    }

    override suspend fun dissolveSuperset(supersetId: Long): SupersetWriteResult {
        writes += "dissolve"
        beforeWrite()
        find(supersetId) ?: return SupersetWriteResult.Refused
        workouts.updateSupersets { all -> all.filterNot { it.id == supersetId } }
        return SupersetWriteResult.Done(null)
    }

    override suspend fun copySuperset(
        request: SupersetCopyRequest,
        rule: RecordRule,
    ): WorkoutCopyResult {
        writes += "copy"
        beforeWrite()
        val seen = request.seen
        val now = find(seen.id)
        if (now == null || !SupersetTransfer.isUnchanged(listOf(seen), listOf(now))) {
            return WorkoutCopyResult.SourceChanged
        }
        val sourceDay = workouts.allSets.filter { it.date == now.date && it.exerciseId in now.exerciseIds }
        val target = request.target
        val copies =
            WorkoutTransfer.copies(
                sourceDay,
                WorkoutTransfer.wholeDay(sourceDay),
                workouts.allSets.filter { it.date == target },
                target,
            )
        if (copies.isEmpty() || now.date == target) return WorkoutCopyResult.NothingToCopy
        val stored = workouts.insertAsGiven(copies)
        carry(listOf(now), copies.map { it.exerciseId }.toSet(), target)
        copies.map { it.exerciseId }.distinct().forEach { exerciseId ->
            val type = typeOf(exerciseId) ?: return@forEach
            val sets = workouts.allSets.filter { it.exerciseId == exerciseId }
            workouts.replaceMarks(exerciseId, rule.recordIds(type, sets))
        }
        val byId = workouts.allSets.associateBy { it.id }
        return WorkoutCopyResult.Copied(now.date, stored.map { byId.getValue(it.id) })
    }

    /**
     * Recreates [incoming] on [target] as new supersets for the [arriving] exercises ([SupersetTransfer.carried]) and
     * keeps every superset of [target] together. Used by [FakeWorkoutTransferRepository] too.
     */
    fun carry(
        incoming: List<Superset>,
        arriving: Set<Long>,
        target: LocalDate,
    ) {
        val carried = SupersetTransfer.carried(incoming, arriving, workouts.supersetsOn(target))
        workouts.updateSupersets { all ->
            all +
                carried.map {
                    it.source.copy(id = 0, date = target, exerciseIds = it.exerciseIds)
                }
        }
        regroup(target)
    }

    private fun find(id: Long): Superset? = workouts.allSupersets.firstOrNull { it.id == id }

    private fun dayOrder(date: LocalDate): List<Long> =
        WorkoutOrder.exerciseIds(workouts.allSets.filter { it.date == date })

    private fun regroup(date: LocalDate) {
        val groups = workouts.supersetsOn(date).map { it.exerciseIds }
        workouts.storeOrder(date, SupersetOrder.grouped(dayOrder(date), groups))
    }
}

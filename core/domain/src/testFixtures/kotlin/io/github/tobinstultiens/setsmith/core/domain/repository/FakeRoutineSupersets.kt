package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineSupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult

/**
 * The superset writes of [FakeRoutineRepository] (RTN-03), on its data, by the domain rules the Room implementation
 * uses: the same checks ([SupersetRules]), the same order ([SupersetOrder]) and the dissolving below two members.
 */
internal class FakeRoutineSupersets(
    private val repository: FakeRoutineRepository,
) {
    private val data get() = repository.data

    fun create(
        dayId: Long,
        routineExerciseIds: List<Long>,
        settings: SupersetSettings,
    ): SupersetWriteResult {
        val all = data.value
        val order = all.exercisesOf(dayId).map { it.id }
        val existing = all.supersetsOf(dayId)
        if (RoutineSupersetRules.selection(routineExerciseIds, order, existing) !=
            SupersetSelection.Create ||
            !SupersetRules.isValid(settings)
        ) {
            return SupersetWriteResult.Refused
        }
        val stored = SupersetRules.normalized(settings)
        val members = routineExerciseIds.distinct()
        val id = repository.newId()
        val created = RoutineSuperset(id, dayId, stored.name, stored.color, members, stored.restAfterFullRound)
        val groups = existing.map { it.routineExerciseIds } + listOf(members)
        data.value =
            all.copy(supersets = all.supersets + created).withOrder(dayId, SupersetOrder.grouped(order, groups))
        return SupersetWriteResult.Done(id)
    }

    fun add(
        supersetId: Long,
        routineExerciseIds: List<Long>,
    ): SupersetWriteResult {
        val all = data.value
        val superset = all.supersets.firstOrNull { it.id == supersetId } ?: return SupersetWriteResult.Refused
        val dayId = superset.dayId
        val order = all.exercisesOf(dayId).map { it.id }
        val existing = all.supersetsOf(dayId)
        val current = existing.first { it.id == supersetId }
        val added = routineExerciseIds.distinct()
        val selection =
            RoutineSupersetRules.selection(current.routineExerciseIds + added, order, existing)
        if (selection != SupersetSelection.AddTo(supersetId, added)) return SupersetWriteResult.Refused
        val withoutAdded = order.filter { it !in added }.toMutableList()
        withoutAdded.addAll(withoutAdded.indexOf(current.routineExerciseIds.last()) + 1, order.filter { it in added })
        val supersets =
            all.supersets.map {
                if (it.id == supersetId) it.copy(routineExerciseIds = current.routineExerciseIds + added) else it
            }
        val groups = existing.map { if (it.id == supersetId) it.routineExerciseIds + added else it.routineExerciseIds }
        data.value = all.copy(supersets = supersets).withOrder(dayId, SupersetOrder.grouped(withoutAdded, groups))
        return SupersetWriteResult.Done(supersetId)
    }

    fun update(
        supersetId: Long,
        settings: SupersetSettings,
    ): SupersetWriteResult {
        val all = data.value
        val current = all.supersets.firstOrNull { it.id == supersetId }
        if (current == null || !SupersetRules.isValid(settings, current.color)) return SupersetWriteResult.Refused
        val stored = SupersetRules.normalized(settings)
        data.value =
            all.copy(
                supersets =
                    all.supersets.map {
                        if (it.id == supersetId) {
                            it.copy(
                                name = stored.name,
                                color = stored.color,
                                restAfterFullRound = stored.restAfterFullRound,
                            )
                        } else {
                            it
                        }
                    },
            )
        return SupersetWriteResult.Done(supersetId)
    }

    fun remove(
        supersetId: Long,
        routineExerciseId: Long,
    ): SupersetWriteResult {
        val all = data.value
        val superset = all.supersets.firstOrNull { it.id == supersetId }
        if (superset == null || routineExerciseId !in superset.routineExerciseIds) return SupersetWriteResult.Refused
        val dayId = superset.dayId
        val inOrder = all.supersetsOf(dayId)
        val others = inOrder.filter { it.id != supersetId }.map { it.routineExerciseIds }
        val members = inOrder.first { it.id == supersetId }.routineExerciseIds
        val order =
            SupersetOrder.afterLeaving(all.exercisesOf(dayId).map { it.id }, others, members, routineExerciseId)
        val left =
            all
                .copy(
                    supersets =
                        all.supersets.map {
                            if (it.id == supersetId) it.copy(routineExerciseIds = members - routineExerciseId) else it
                        },
                ).withOrder(dayId, order)
                .cascaded()
        data.value = left
        return SupersetWriteResult.Done(left.supersets.firstOrNull { it.id == supersetId }?.id)
    }

    fun dissolve(supersetId: Long): SupersetWriteResult {
        val all = data.value
        if (all.supersets.none { it.id == supersetId }) return SupersetWriteResult.Refused
        data.value = all.copy(supersets = all.supersets.filterNot { it.id == supersetId })
        return SupersetWriteResult.Done(null)
    }
}

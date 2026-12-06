package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * Where a new drop goes (EFF-01): its set [order] among the sets of its exercise that day, and the new set order of
 * every other set of that exercise and day whose order changes ([renumbered]).
 */
data class DropPlacement(
    val order: Int,
    val renumbered: Map<Long, Int>,
)

/**
 * The writes that keep drop chains whole (EFF-01, see [DropChains]); `docs/calculations.md`, "Drop sets and chains".
 * Every write path of the app that adds, moves, copies, reorders or deletes sets applies these, each in one
 * transaction with its read of the day.
 */
object DropChainWrites {
    /**
     * The order of the sets of one exercise on one day ([stored], any order) after the user asked for [requested]
     * (ids, first to last): the request reconciled with what is stored ([ListOrdering.reconcile]), then every set that
     * counts as a set in that order, each directly followed by its drops in the order they were added. A set can
     * therefore never land between a set and its drops, and dragging a drop away from its set does nothing.
     */
    fun reorder(
        requested: List<Long>,
        stored: List<WorkoutSet>,
    ): List<Long> {
        val chains = DropChains.chains(stored.sortedWith(DropChains.setOrder)).associateBy { it.set.id }
        return ListOrdering
            .reconcile(requested, stored.sortedWith(DropChains.setOrder).map { it.id })
            .mapNotNull(chains::get)
            .flatMap { chain -> chain.sets.map { it.id } }
    }

    /**
     * Where a new drop of the set [parentId] goes among [exerciseDay] (the sets of its exercise on its day): directly
     * after the set's last drop (or the set itself), with the sets of the day renumbered 1, 2, 3, ... in chain order
     * around it. Null when there is no such set, or it is a drop itself: a drop's parent is never a drop.
     */
    fun dropPlacement(
        parentId: Long,
        exerciseDay: List<WorkoutSet>,
    ): DropPlacement? {
        val parent = exerciseDay.firstOrNull { it.id == parentId }?.takeUnless { it.isDrop } ?: return null
        val ordered = DropChains.ordered(exerciseDay)
        val chainEnd = ordered.indexOfLast { it.id == parent.id || (it.isDrop && it.parentSetId == parent.id) }
        val newIndex = chainEnd + 1
        val renumbered =
            ordered
                .withIndex()
                .associate { (index, set) -> set.id to if (index < newIndex) index + 1 else index + 2 }
                .filter { (id, order) -> exerciseDay.first { it.id == id }.order != order }
        return DropPlacement(order = newIndex + 1, renumbered = renumbered)
    }

    /**
     * The ids deleting the set [setId] removes from [exerciseDay] (the sets of its exercise on its day): the set and,
     * when it is a set with drops, all of them; a drop alone takes nothing else with it. Empty when it is gone.
     */
    fun deletion(
        setId: Long,
        exerciseDay: List<WorkoutSet>,
    ): List<Long> {
        val set = exerciseDay.firstOrNull { it.id == setId } ?: return emptyList()
        val drops =
            DropChains
                .chains(exerciseDay)
                .firstOrNull { it.set.id == set.id }
                ?.drops
                .orEmpty()
        return listOf(set.id) + drops.map { it.id }
    }

    /**
     * The parent reference of a new set to the set at [index] of the same batch of new sets (copies, a logged routine
     * day): a batch is stored in one transaction before its sets have ids, so a drop names its parent by its place in
     * the batch. The reference is negative, which no stored id is; the writer replaces it with the parent's new id
     * ([batchLinks]) in the same transaction.
     */
    fun batchRef(index: Int): Long = -(index + 1L)

    /**
     * The parents of a batch of new sets ([batch], in the order they are stored, [newIds] their ids in the same
     * order): the new id of every set whose [WorkoutSet.parentSetId] is a [batchRef], mapped to the new id of the set
     * it refers to.
     */
    fun batchLinks(
        batch: List<WorkoutSet>,
        newIds: List<Long>,
    ): Map<Long, Long> {
        require(batch.size == newIds.size) { "${batch.size} sets for ${newIds.size} ids" }
        return batch
            .zip(newIds)
            .mapNotNull { (set, id) ->
                set.parentSetId?.takeIf { it < 0 }?.let { ref -> id to newIds[(-ref - 1).toInt()] }
            }.toMap()
    }

    /**
     * [batch] with every [batchRef] taken out, as it is first inserted: a set's parent is written once the batch has
     * its ids ([batchLinks]).
     */
    fun withoutBatchRefs(batch: List<WorkoutSet>): List<WorkoutSet> =
        batch.map { if ((it.parentSetId ?: 0) < 0) it.copy(parentSetId = null) else it }
}

package io.github.tobinstultiens.setsmith.core.domain.calc

/**
 * Keeping the exercises of a superset next to each other in the day's order (LOG-11). Every function takes the day's
 * exercise order (ids, first to last) and the supersets of the day as groups of exercise ids, and returns an order to
 * store; the writes store it as positions 0, 1, 2, ... ([WorkoutOrder.positions]). Because the stored order always
 * has every superset together, every reader of the day's order (home, calendar, history, CSV export, share text,
 * "Add from workout") sees the members together without knowing about supersets.
 *
 * - A superset is a block: it is placed where its first member is, with its members in their relative order
 *   ([grouped]); the other exercises keep their relative order.
 * - Reordering moves a block as one among the other exercises and blocks, and a member only within its block
 *   ([reconcile], [moveExercise], [moveGroup]).
 */
object SupersetOrder {
    /**
     * [order] cut into blocks: the members of each group together, placed where the group's first member is and in
     * their relative order, and every other exercise alone. Ids of a group that are not in [order] are ignored.
     */
    fun blocks(
        order: List<Long>,
        groups: Collection<Collection<Long>>,
    ): List<List<Long>> {
        val groupOf = mutableMapOf<Long, Int>()
        groups.forEachIndexed { index, group -> group.forEach { groupOf[it] = index } }
        val placed = mutableSetOf<Int>()
        return buildList {
            for (id in order.distinct()) {
                val group = groupOf[id]
                when {
                    group == null -> add(listOf(id))
                    placed.add(group) -> add(order.distinct().filter { groupOf[it] == group })
                }
            }
        }
    }

    /** [order] with every group's members next to each other where its first member is ([blocks]). */
    fun grouped(
        order: List<Long>,
        groups: Collection<Collection<Long>>,
    ): List<Long> = blocks(order, groups).flatten()

    /**
     * The order to store when the user asked for [requested] while the day holds [stored]
     * ([ListOrdering.reconcile]), with every group kept together ([grouped]): a request that would split a superset
     * (from a list shown before it was made) cannot.
     */
    fun reconcile(
        requested: List<Long>,
        stored: List<Long>,
        groups: Collection<Collection<Long>>,
    ): List<Long> = grouped(ListOrdering.reconcile(requested, stored), groups)

    /**
     * [order] with the exercise [id] moved one place up ([by] -1) or down (1), as TalkBack's "Move up" and "Move
     * down" do: a member of a group within its group, any other exercise past the whole block next to it. Null when
     * it cannot move that way (first or last of its group or of the day) or is not in [order].
     */
    fun moveExercise(
        order: List<Long>,
        groups: Collection<Collection<Long>>,
        id: Long,
        by: Int,
    ): List<Long>? {
        val blocks = blocks(order, groups)
        val blockIndex = blocks.indexOfFirst { id in it }
        val block = blocks.getOrNull(blockIndex)
        val from = block?.indexOf(id) ?: -1
        return when {
            block == null -> {
                null
            }

            block.size == 1 -> {
                moveBlock(blocks, blockIndex, by)
            }

            from + by !in block.indices -> {
                null
            }

            else -> {
                blocks
                    .toMutableList()
                    .apply { set(blockIndex, ListOrdering.move(block, from, from + by)) }
                    .flatten()
            }
        }
    }

    /**
     * [order] with the whole group that [memberId] is in moved one block up ([by] -1) or down (1) past the block next
     * to it. Null when it cannot move that way or [memberId] is not in [order].
     */
    fun moveGroup(
        order: List<Long>,
        groups: Collection<Collection<Long>>,
        memberId: Long,
        by: Int,
    ): List<Long>? {
        val blocks = blocks(order, groups)
        val blockIndex = blocks.indexOfFirst { memberId in it }
        return if (blockIndex < 0) null else moveBlock(blocks, blockIndex, by)
    }

    private fun moveBlock(
        blocks: List<List<Long>>,
        index: Int,
        by: Int,
    ): List<Long>? {
        if (index + by !in blocks.indices) return null
        val ids = blocks.indices.map { it.toLong() }
        return ListOrdering.move(ids, index, index + by).flatMap { blocks[it.toInt()] }
    }

    /**
     * [order] after [leaving] leaves the group [group] (its members before it left) while staying in the day: the
     * group stays where it was and [leaving] is placed directly after it. The other [groups] stay together.
     */
    fun afterLeaving(
        order: List<Long>,
        groups: Collection<Collection<Long>>,
        group: Collection<Long>,
        leaving: Long,
    ): List<Long> {
        val together = grouped(order, groups + listOf(group))
        val rest = together.filter { it != leaving }
        val lastOfGroup = rest.indexOfLast { it in group }
        if (leaving !in together || lastOfGroup < 0) return together
        return rest.toMutableList().apply { add(lastOfGroup + 1, leaving) }
    }
}

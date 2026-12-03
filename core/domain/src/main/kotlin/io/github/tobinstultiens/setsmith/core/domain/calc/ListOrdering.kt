package io.github.tobinstultiens.setsmith.core.domain.calc

/**
 * The rules for lists the user orders by hand (categories, routine days, the exercises of a routine day). An order
 * is a list of ids, first to last; it is stored as positions 0, 1, 2, ... in that order.
 */
object ListOrdering {
    /**
     * [ids] with the id at index [from] moved to index [to], as a drag or a "move up/down" does; [to] is clamped to
     * the list. An index outside the list leaves the order as it is.
     */
    fun move(
        ids: List<Long>,
        from: Int,
        to: Int,
    ): List<Long> {
        if (from !in ids.indices) return ids
        return ids.toMutableList().apply { add(to.coerceIn(0, ids.lastIndex), removeAt(from)) }
    }

    /**
     * The order to store when the user asked for [requested] while the list now holds [stored] (both first to last),
     * which can differ when something was added or removed between showing the list and the drop.
     *
     * Ids of [requested] that are no longer stored are dropped, and a repeated id counts once, where it first
     * appears. Stored ids the request does not mention (added meanwhile) follow, in their stored order, so a new
     * row stays at the end where it was added. The result always holds every stored id exactly once.
     */
    fun reconcile(
        requested: List<Long>,
        stored: List<Long>,
    ): List<Long> {
        val storedSet = stored.toSet()
        val kept = requested.filter { it in storedSet }.distinct()
        val keptSet = kept.toSet()
        return kept + stored.filter { it !in keptSet }
    }
}

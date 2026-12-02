package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder

/** The order categories are listed in. */
object CategoryOrdering {
    private val byName: Comparator<Category> =
        compareBy<Category, String>(String.CASE_INSENSITIVE_ORDER) { it.name }.thenBy { it.id }
    private val byPosition: Comparator<Category> = compareBy<Category> { it.position }.thenBy { it.id }

    /**
     * [categories] in [order]: [CategoryOrder.ALPHABETICAL] by name ignoring case, [CategoryOrder.MANUAL] by
     * [Category.position]. Ties (same name, same position) keep the category added first in front.
     */
    fun sorted(
        categories: List<Category>,
        order: CategoryOrder,
    ): List<Category> =
        when (order) {
            CategoryOrder.ALPHABETICAL -> categories.sortedWith(byName)
            CategoryOrder.MANUAL -> categories.sortedWith(byPosition)
        }

    /**
     * [ids] (first to last) with the id at index [from] moved to index [to], as a drag does; [to] is clamped to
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
}

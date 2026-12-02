package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryOrderingTest {
    private fun category(
        id: Long,
        name: String,
        position: Int,
    ) = Category(id = id, name = name, color = 0, position = position)

    private val categories =
        listOf(
            category(1, "legs", position = 0),
            category(2, "Back", position = 3),
            category(3, "abs", position = 1),
            category(4, "Chest", position = 2),
        )

    @Test
    fun `alphabetical order ignores case`() {
        assertEquals(
            listOf("abs", "Back", "Chest", "legs"),
            CategoryOrdering.sorted(categories, CategoryOrder.ALPHABETICAL).map { it.name },
        )
    }

    @Test
    fun `manual order follows the positions`() {
        assertEquals(
            listOf("legs", "abs", "Chest", "Back"),
            CategoryOrdering.sorted(categories, CategoryOrder.MANUAL).map { it.name },
        )
    }

    @Test
    fun `ties keep the category added first in front`() {
        val tied = listOf(category(9, "Same", 0), category(5, "same", 0), category(7, "Other", 0))

        assertEquals(listOf(7L, 5L, 9L), CategoryOrdering.sorted(tied, CategoryOrder.ALPHABETICAL).map { it.id })
        assertEquals(listOf(5L, 7L, 9L), CategoryOrdering.sorted(tied, CategoryOrder.MANUAL).map { it.id })
    }

    @Test
    fun `move takes one id from an index to another, clamped to the list`() {
        val ids = listOf(1L, 2L, 3L, 4L)

        assertEquals(listOf(2L, 3L, 1L, 4L), CategoryOrdering.move(ids, from = 0, to = 2))
        assertEquals(listOf(4L, 1L, 2L, 3L), CategoryOrdering.move(ids, from = 3, to = 0))
        assertEquals(listOf(1L, 3L, 4L, 2L), CategoryOrdering.move(ids, from = 1, to = 99))
        assertEquals(listOf(3L, 1L, 2L, 4L), CategoryOrdering.move(ids, from = 2, to = -5))
        assertEquals(ids, CategoryOrdering.move(ids, from = 2, to = 2))
        assertEquals(ids, CategoryOrdering.move(ids, from = 7, to = 0))
        assertEquals(emptyList<Long>(), CategoryOrdering.move(emptyList(), from = 0, to = 0))
    }
}

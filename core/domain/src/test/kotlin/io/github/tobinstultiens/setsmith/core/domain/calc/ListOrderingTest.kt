package io.github.tobinstultiens.setsmith.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class ListOrderingTest {
    private val ids = listOf(10L, 20L, 30L, 40L)

    @Test
    fun `move takes a row down and up and clamps the target to the list`() {
        assertEquals(listOf(20L, 30L, 10L, 40L), ListOrdering.move(ids, from = 0, to = 2))
        assertEquals(listOf(40L, 10L, 20L, 30L), ListOrdering.move(ids, from = 3, to = 0))
        assertEquals(listOf(20L, 30L, 40L, 10L), ListOrdering.move(ids, from = 0, to = 99))
        assertEquals(listOf(30L, 10L, 20L, 40L), ListOrdering.move(ids, from = 2, to = -5))
    }

    @Test
    fun `move from outside the list or onto itself keeps the order`() {
        assertEquals(ids, ListOrdering.move(ids, from = 7, to = 0))
        assertEquals(ids, ListOrdering.move(ids, from = -1, to = 0))
        assertEquals(ids, ListOrdering.move(ids, from = 1, to = 1))
        assertEquals(emptyList<Long>(), ListOrdering.move(emptyList(), from = 0, to = 0))
    }

    @Test
    fun `move agrees with the category ordering it replaces`() {
        for (from in -1..4) {
            for (to in -1..4) assertEquals(ListOrdering.move(ids, from, to), CategoryOrdering.move(ids, from, to))
        }
    }

    @Test
    fun `reconcile stores the requested order when it holds exactly what is stored`() {
        assertEquals(listOf(30L, 10L, 40L, 20L), ListOrdering.reconcile(listOf(30L, 10L, 40L, 20L), ids))
    }

    @Test
    fun `reconcile drops rows deleted meanwhile and puts rows added meanwhile at the end`() {
        val stored = listOf(10L, 20L, 40L, 50L, 60L)

        assertEquals(
            listOf(40L, 10L, 20L, 50L, 60L),
            ListOrdering.reconcile(requested = listOf(40L, 30L, 10L, 20L), stored = stored),
        )
    }

    @Test
    fun `reconcile counts a repeated id once and always returns every stored id once`() {
        val result = ListOrdering.reconcile(requested = listOf(20L, 20L, 99L, 10L), stored = ids)

        assertEquals(listOf(20L, 10L, 30L, 40L), result)
        assertEquals(ids.sorted(), result.sorted())
        assertEquals(ids, ListOrdering.reconcile(emptyList(), ids))
        assertEquals(emptyList<Long>(), ListOrdering.reconcile(listOf(1L, 2L), emptyList()))
    }
}

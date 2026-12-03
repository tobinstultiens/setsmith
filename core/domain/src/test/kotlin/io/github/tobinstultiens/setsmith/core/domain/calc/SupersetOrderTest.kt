package io.github.tobinstultiens.setsmith.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupersetOrderTest {
    // Day: 1, [2, 3], 4, [5, 6, 7], 8
    private val order = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L)
    private val groups = listOf(listOf(2L, 3L), listOf(5L, 6L, 7L))

    /** Whether every group is next to each other in [order]. */
    private fun together(
        order: List<Long>,
        groups: List<List<Long>> = this.groups,
    ) = groups.all { group ->
        val places = group.map { order.indexOf(it) }.sorted()
        places.last() - places.first() == group.size - 1
    }

    @Test
    fun `grouped puts members where the first one is and keeps the rest in order`() {
        assertEquals(listOf(1L, 3L, 2L, 4L), SupersetOrder.grouped(listOf(1L, 3L, 2L, 4L), emptyList()))
        assertEquals(listOf(1L, 3L, 4L, 2L), SupersetOrder.grouped(listOf(1L, 3L, 2L, 4L), listOf(listOf(3L, 4L))))
        assertEquals(listOf(1L, 4L, 3L, 2L), SupersetOrder.grouped(listOf(1L, 4L, 2L, 3L), listOf(listOf(4L, 3L))))
        assertEquals(listOf(4L, 1L, 3L, 2L), SupersetOrder.grouped(listOf(4L, 1L, 2L, 3L), listOf(listOf(1L, 3L))))
        assertEquals(order, SupersetOrder.grouped(order, groups))
        assertEquals(
            listOf(listOf(1L), listOf(2L, 3L), listOf(4L), listOf(5L, 6L, 7L), listOf(8L)),
            SupersetOrder.blocks(order, groups),
        )
    }

    @Test
    fun `reconcile never splits a superset, whatever is asked`() {
        // Asked to put 4 between 2 and 3: the block stays together where 2 is.
        assertEquals(
            listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L),
            SupersetOrder.reconcile(listOf(1L, 2L, 4L, 3L, 5L, 6L, 7L, 8L), order, groups),
        )
        // A member moved within its block is kept.
        assertEquals(
            listOf(1L, 3L, 2L, 4L, 5L, 6L, 7L, 8L),
            SupersetOrder.reconcile(listOf(1L, 3L, 2L, 4L, 5L, 6L, 7L, 8L), order, groups),
        )
        // Every permutation of a small day stays grouped.
        val small = listOf(1L, 2L, 3L, 4L)
        val smallGroups = listOf(listOf(2L, 3L))
        permutations(small).forEach { asked ->
            val result = SupersetOrder.reconcile(asked, small, smallGroups)
            assertEquals(small.toSet(), result.toSet())
            assertTrue("$asked -> $result", together(result, smallGroups))
        }
    }

    @Test
    fun `a member moves only within its block, another exercise past a whole block`() {
        assertEquals(listOf(1L, 3L, 2L, 4L, 5L, 6L, 7L, 8L), SupersetOrder.moveExercise(order, groups, 2, 1))
        assertNull(SupersetOrder.moveExercise(order, groups, 3, 1))
        assertNull(SupersetOrder.moveExercise(order, groups, 2, -1))
        assertEquals(listOf(1L, 2L, 3L, 4L, 6L, 5L, 7L, 8L), SupersetOrder.moveExercise(order, groups, 6, -1))
        assertEquals(listOf(2L, 3L, 1L, 4L, 5L, 6L, 7L, 8L), SupersetOrder.moveExercise(order, groups, 1, 1))
        assertEquals(listOf(1L, 4L, 2L, 3L, 5L, 6L, 7L, 8L), SupersetOrder.moveExercise(order, groups, 4, -1))
        assertEquals(listOf(1L, 2L, 3L, 5L, 6L, 7L, 4L, 8L), SupersetOrder.moveExercise(order, groups, 4, 1))
        assertNull(SupersetOrder.moveExercise(order, groups, 8, 1))
        assertNull(SupersetOrder.moveExercise(order, groups, 99, 1))
    }

    @Test
    fun `a superset moves as one block`() {
        assertEquals(listOf(2L, 3L, 1L, 4L, 5L, 6L, 7L, 8L), SupersetOrder.moveGroup(order, groups, 3, -1))
        assertEquals(listOf(1L, 4L, 2L, 3L, 5L, 6L, 7L, 8L), SupersetOrder.moveGroup(order, groups, 2, 1))
        assertEquals(listOf(1L, 2L, 3L, 4L, 8L, 5L, 6L, 7L), SupersetOrder.moveGroup(order, groups, 6, 1))
        assertNull(SupersetOrder.moveGroup(order, groups, 2, -2))
        assertNull(SupersetOrder.moveGroup(order, groups, 99, 1))
    }

    @Test
    fun `every move keeps every superset together`() {
        for (id in order) {
            for (by in listOf(-1, 1)) {
                SupersetOrder.moveExercise(order, groups, id, by)?.let { assertTrue("$id by $by: $it", together(it)) }
                SupersetOrder.moveGroup(order, groups, id, by)?.let { assertTrue("$id by $by: $it", together(it)) }
            }
        }
    }

    @Test
    fun `a member that leaves goes directly after its old block`() {
        assertEquals(
            listOf(1L, 3L, 2L, 4L, 5L, 6L, 7L, 8L),
            SupersetOrder.afterLeaving(order, groups - listOf(listOf(2L, 3L)), listOf(2L, 3L), 2),
        )
        assertEquals(
            listOf(1L, 2L, 3L, 4L, 5L, 7L, 6L, 8L),
            SupersetOrder.afterLeaving(order, listOf(listOf(2L, 3L)), listOf(5L, 6L, 7L), 6),
        )
        assertEquals(
            listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L),
            SupersetOrder.afterLeaving(order, listOf(listOf(2L, 3L)), listOf(5L, 6L, 7L), 7),
        )
    }

    private fun permutations(list: List<Long>): List<List<Long>> =
        if (list.size <= 1) {
            listOf(list)
        } else {
            list.flatMap { first -> permutations(list - first).map { listOf(first) + it } }
        }
}

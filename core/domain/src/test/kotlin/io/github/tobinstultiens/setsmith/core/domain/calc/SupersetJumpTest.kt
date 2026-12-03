package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SupersetJumpTest {
    private val day = LocalDate.of(2026, 12, 2)

    private fun superset(
        vararg members: Long,
        jump: Boolean = true,
    ) = Superset(members.first(), day, "Superset", 0, jump, members.toList())

    @Test
    fun `a superset of three goes round and round in the day's order`() {
        val supersets = listOf(superset(4, 2, 9))
        assertEquals(2L, SupersetJump.next(supersets, 4))
        assertEquals(9L, SupersetJump.next(supersets, 2))
        assertEquals(4L, SupersetJump.next(supersets, 9))
    }

    @Test
    fun `a superset of two goes back and forth`() {
        val supersets = listOf(superset(1, 2), superset(3, 4))
        assertEquals(2L, SupersetJump.next(supersets, 1))
        assertEquals(1L, SupersetJump.next(supersets, 2))
        assertEquals(4L, SupersetJump.next(supersets, 3))
    }

    @Test
    fun `a member is jumped to whatever its sets are`() {
        // The superset holds exercises, so a member whose sets are all ticked, or that has fewer sets, is next too;
        // only the superset's order counts.
        val supersets = listOf(superset(5, 6, 7))
        assertEquals(6L, SupersetJump.next(supersets, 5))
        assertEquals(7L, SupersetJump.next(supersets, 6))
    }

    @Test
    fun `no jump outside a superset or with the option off`() {
        assertNull(SupersetJump.next(listOf(superset(1, 2)), 3))
        assertNull(SupersetJump.next(listOf(superset(1, 2, jump = false)), 1))
        assertNull(SupersetJump.next(emptyList(), 1))
    }
}

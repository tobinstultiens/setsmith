package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SupersetRulesTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val red = CategoryRules.palette[0]
    private val blue = CategoryRules.palette[1]
    private val nameFor = { number: Int -> "Superset $number" }

    private fun superset(
        id: Long,
        vararg members: Long,
        name: String = "Superset $id",
        color: Int = red,
    ) = Superset(id, day, name, color, exerciseIds = members.toList())

    @Test
    fun `fewer than two selected or one not in the day offers nothing`() {
        val day = listOf(1L, 2L, 3L)
        assertEquals(SupersetSelection.None, SupersetRules.selection(emptyList(), day, emptyList()))
        assertEquals(SupersetSelection.None, SupersetRules.selection(listOf(1L), day, emptyList()))
        assertEquals(SupersetSelection.None, SupersetRules.selection(listOf(1L, 1L), day, emptyList()))
        assertEquals(SupersetSelection.None, SupersetRules.selection(listOf(1L, 9L), day, emptyList()))
    }

    @Test
    fun `two or more free exercises make a new superset`() {
        val day = listOf(1L, 2L, 3L, 4L)
        assertEquals(SupersetSelection.Create, SupersetRules.selection(listOf(3L, 1L), day, emptyList()))
        assertEquals(
            SupersetSelection.Create,
            SupersetRules.selection(listOf(3L, 4L), day, listOf(superset(7, 1, 2))),
        )
    }

    @Test
    fun `members of one superset with free exercises add those to it`() {
        val day = listOf(1L, 2L, 3L, 4L, 5L)
        val supersets = listOf(superset(7, 1, 2))
        assertEquals(
            SupersetSelection.AddTo(7, listOf(4L, 3L)),
            SupersetRules.selection(listOf(4L, 1L, 3L), day, supersets),
        )
        assertEquals(
            SupersetSelection.AddTo(7, listOf(5L)),
            SupersetRules.selection(listOf(1L, 2L, 5L), day, supersets),
        )
    }

    @Test
    fun `only members of one superset or members of two offer nothing`() {
        val day = listOf(1L, 2L, 3L, 4L, 5L)
        val supersets = listOf(superset(7, 1, 2), superset(8, 3, 4))
        assertEquals(SupersetSelection.None, SupersetRules.selection(listOf(1L, 2L), day, supersets))
        assertEquals(SupersetSelection.None, SupersetRules.selection(listOf(1L, 3L), day, supersets))
        assertEquals(SupersetSelection.None, SupersetRules.selection(listOf(1L, 3L, 5L), day, supersets))
    }

    @Test
    fun `the default name takes the lowest number no superset of the day uses`() {
        assertEquals("Superset 1", SupersetRules.defaultName(emptyList(), nameFor))
        assertEquals("Superset 2", SupersetRules.defaultName(listOf("Superset 1", "Legs"), nameFor))
        assertEquals("Superset 1", SupersetRules.defaultName(listOf("Superset 2", "Superset 3"), nameFor))
        assertEquals("Superset 3", SupersetRules.defaultName(listOf(" superset 1 ", "SUPERSET 2"), nameFor))
        assertEquals(4, SupersetRules.defaultNumber(listOf("Superset 1", "Superset 2", "Superset 3"), nameFor))
    }

    @Test
    fun `a name is trimmed and may not be empty, a colour must be from the palette`() {
        assertTrue(SupersetRules.isValid(SupersetSettings(" Arms ", red)))
        assertEquals(
            SupersetSettings("Arms", red, false),
            SupersetRules.normalized(SupersetSettings(" Arms ", red, false)),
        )
        assertFalse(SupersetRules.isValid(SupersetSettings("   ", red)))
        assertFalse(SupersetRules.isValid(SupersetSettings("Arms", 0x12345678)))
        // A colour already stored (from an older palette or a restore) may be kept.
        assertTrue(SupersetRules.isValid(SupersetSettings("Arms", 0x12345678), currentColor = 0x12345678))
    }

    @Test
    fun `the suggested colour is the first one the day does not use yet`() {
        assertEquals(red, SupersetRules.suggestedColor(emptyList()))
        assertEquals(blue, SupersetRules.suggestedColor(listOf(superset(1, 1, 2, color = red))))
    }

    @Test
    fun `settled drops members that left the day and supersets with fewer than two`() {
        val supersets = listOf(superset(1, 1, 2, 3), superset(2, 4, 5), superset(3, 6, 7))
        assertEquals(
            listOf(superset(1, 1, 3), superset(3, 6, 7)),
            SupersetRules.settled(supersets, listOf(1L, 3L, 4L, 6L, 7L)),
        )
        assertEquals(emptyList<Superset>(), SupersetRules.settled(supersets, emptyList()))
    }

    @Test
    fun `supersetOf finds the superset an exercise is in`() {
        val supersets = listOf(superset(1, 1, 2), superset(2, 3, 4))
        assertEquals(2L, SupersetRules.supersetOf(supersets, 4)?.id)
        assertNull(SupersetRules.supersetOf(supersets, 5))
    }
}

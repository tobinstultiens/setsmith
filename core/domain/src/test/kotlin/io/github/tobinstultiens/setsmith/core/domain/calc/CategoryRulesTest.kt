package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryRulesTest {
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt())
    private val stored = listOf(chest, legs)

    @Test
    fun `a name is stored trimmed`() {
        assertEquals("Upper Body", CategoryRules.normalizedName("  Upper Body \t"))
    }

    @Test
    fun `an empty or blank name is rejected`() {
        assertEquals(CategoryNameError.EMPTY, CategoryRules.nameError("", 0, stored))
        assertEquals(CategoryNameError.EMPTY, CategoryRules.nameError("   \n", 0, stored))
        assertEquals(CategoryNameError.EMPTY, CategoryRules.nameError(" ", chest.id, stored))
    }

    @Test
    fun `a new name must differ from every stored name ignoring case and surrounding spaces`() {
        assertEquals(CategoryNameError.TAKEN, CategoryRules.nameError("Chest", 0, stored))
        assertEquals(CategoryNameError.TAKEN, CategoryRules.nameError("chest", 0, stored))
        assertEquals(CategoryNameError.TAKEN, CategoryRules.nameError("  LEGS ", 0, stored))
        assertNull(CategoryRules.nameError("Chest 2", 0, stored))
        assertNull(CategoryRules.nameError("Mobility", 0, emptyList()))
    }

    @Test
    fun `case is ignored beyond ASCII`() {
        val bauch = Category(id = 3, name = "Übungen", color = 0)

        assertEquals(CategoryNameError.TAKEN, CategoryRules.nameError("übungen", 0, listOf(bauch)))
        assertTrue(CategoryRules.isSameName("ÉPAULES", "épaules"))
    }

    @Test
    fun `renaming a category to its own name with other capitals is allowed, to another's name is not`() {
        assertNull(CategoryRules.nameError("CHEST", chest.id, stored))
        assertNull(CategoryRules.nameError("Chest", chest.id, stored))
        assertEquals(CategoryNameError.TAKEN, CategoryRules.nameError("legs", chest.id, stored))
    }

    @Test
    fun `isNameTaken compares against the given names only`() {
        assertTrue(CategoryRules.isNameTaken(" back", listOf("Chest", "Back")))
        assertFalse(CategoryRules.isNameTaken("Back", listOf("Chest", "Backs")))
        assertFalse(CategoryRules.isNameTaken("Back", emptyList()))
    }

    @Test
    fun `the palette holds the starter colours and distinct values`() {
        val starter =
            listOf(0xFFF9A825, 0xFF1E88E5, 0xFF8E24AA, 0xFF43A047, 0xFFE53935, 0xFF6D4C41, 0xFFFB8C00, 0xFF00ACC1)

        assertTrue(CategoryRules.palette.containsAll(starter.map { it.toInt() }))
        assertEquals(CategoryRules.palette.size, CategoryRules.palette.toSet().size)
        assertTrue(CategoryRules.palette.size >= 12)
        assertTrue("every colour is opaque", CategoryRules.palette.all { it ushr 24 == 0xFF })
    }

    @Test
    fun `a colour must come from the palette unless the category already has it`() {
        val offPalette = 0xFF000000.toInt()

        assertTrue(CategoryRules.isAllowedColor(CategoryRules.palette.last(), currentColor = null))
        assertFalse(CategoryRules.isAllowedColor(offPalette, currentColor = null))
        assertTrue(CategoryRules.isAllowedColor(offPalette, currentColor = offPalette))
        assertFalse(CategoryRules.isAllowedColor(offPalette, currentColor = chest.color))
    }

    @Test
    fun `a new category is offered the first unused palette colour`() {
        val palette = CategoryRules.palette

        assertEquals(palette[0], CategoryRules.suggestedColor(emptyList()))
        assertEquals(palette[2], CategoryRules.suggestedColor(listOf(palette[0], palette[1], 0xFF000000.toInt())))
        assertEquals(palette[0], CategoryRules.suggestedColor(palette))
    }
}

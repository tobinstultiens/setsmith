package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class SetSelectionTest {
    private val sets =
        (1..6).map { WorkoutSet(id = it.toLong(), exerciseId = 1, date = LocalDate.of(2026, 1, 1), order = it) }

    private fun numbers(options: HomeDisplayOptions) = SetSelection.select(sets, options).map { it.number }

    @Test
    fun `no limit shows all sets`() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6), numbers(HomeDisplayOptions(maxSets = null)))
        assertEquals(listOf(1, 2, 3, 4, 5, 6), numbers(HomeDisplayOptions(maxSets = null, setsShown = SetsShown.LAST)))
    }

    @Test
    fun `first sets keeps the start of the list`() {
        assertEquals(listOf(1, 2), numbers(HomeDisplayOptions(maxSets = 2, setsShown = SetsShown.FIRST)))
    }

    @Test
    fun `last sets keeps the end of the list and its numbers`() {
        val selected = SetSelection.select(sets, HomeDisplayOptions(maxSets = 2, setsShown = SetsShown.LAST))
        assertEquals(listOf(5, 6), selected.map { it.number })
        assertEquals(listOf(5L, 6L), selected.map { it.set.id })
    }

    @Test
    fun `a limit above the number of sets shows them all`() {
        assertEquals(6, numbers(HomeDisplayOptions(maxSets = 10)).size)
    }

    @Test
    fun `no sets gives nothing`() {
        assertEquals(emptyList<NumberedSet>(), SetSelection.select(emptyList(), HomeDisplayOptions(maxSets = 3)))
    }

    @Test
    fun `a limit outside 1 to 10 is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { HomeDisplayOptions(maxSets = 0) }
        assertThrows(IllegalArgumentException::class.java) { HomeDisplayOptions(maxSets = 11) }
    }
}

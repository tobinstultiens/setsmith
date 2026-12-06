package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.SetType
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
    fun `a set with its drops is one set, its drops under it with its number`() {
        val day = LocalDate.of(2026, 1, 1)
        val chained =
            listOf(
                WorkoutSet(id = 1, exerciseId = 1, date = day, order = 1),
                WorkoutSet(id = 2, exerciseId = 1, date = day, order = 2, setType = SetType.DROP, parentSetId = 1),
                WorkoutSet(id = 3, exerciseId = 1, date = day, order = 3),
                WorkoutSet(id = 4, exerciseId = 1, date = day, order = 4),
                WorkoutSet(id = 5, exerciseId = 1, date = day, order = 5, setType = SetType.DROP, parentSetId = 4),
                WorkoutSet(id = 6, exerciseId = 1, date = day, order = 6, setType = SetType.DROP, parentSetId = 4),
            )
        val all = SetSelection.select(chained, HomeDisplayOptions(maxSets = null))
        assertEquals(listOf(1, 1, 2, 3, 3, 3), all.map { it.number })
        assertEquals(listOf(false, true, false, false, true, true), all.map { it.isDrop })
        // The first two sets bring their drop; the last one brings both of its drops.
        assertEquals(
            listOf(1L, 2L, 3L),
            SetSelection
                .select(
                    chained,
                    HomeDisplayOptions(maxSets = 2, setsShown = SetsShown.FIRST),
                ).map { it.set.id },
        )
        assertEquals(
            listOf(4L, 5L, 6L),
            SetSelection.select(chained, HomeDisplayOptions(maxSets = 1, setsShown = SetsShown.LAST)).map { it.set.id },
        )
    }

    @Test
    fun `a limit outside 1 to 10 is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { HomeDisplayOptions(maxSets = 0) }
        assertThrows(IllegalArgumentException::class.java) { HomeDisplayOptions(maxSets = 11) }
    }
}

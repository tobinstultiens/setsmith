package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RoutineRulesTest {
    private val routines = listOf(Routine(1, "Push Pull Legs"), Routine(2, "Upper / Lower", notes = "4 days"))

    /** The app's English texts. */
    private val english = CopyNaming { name, number -> if (number == 1) "$name (copy)" else "$name (copy $number)" }

    @Test
    fun `a routine name is trimmed and must not be empty`() {
        assertEquals("Full body", RoutineRules.normalizedName("  Full body \n"))
        assertEquals(RoutineNameError.EMPTY, RoutineRules.nameError("   ", 0, routines))
        assertEquals(RoutineNameError.EMPTY, RoutineRules.nameError("", 0, routines))
        assertNull(RoutineRules.nameError(" Full body ", 0, routines))
    }

    @Test
    fun `a routine name is taken by another routine ignoring case and surrounding spaces`() {
        assertEquals(RoutineNameError.TAKEN, RoutineRules.nameError("push pull legs", 0, routines))
        assertEquals(RoutineNameError.TAKEN, RoutineRules.nameError("  UPPER / LOWER ", 1, routines))
    }

    @Test
    fun `a routine may keep its own name with other capitals`() {
        assertNull(RoutineRules.nameError("PUSH PULL LEGS", 1, routines))
        assertNull(RoutineRules.nameError("Push Pull Legs", 1, routines))
    }

    @Test
    fun `notes are stored trimmed and blank notes are none`() {
        assertEquals("Deload every 4th week", RoutineRules.normalizedNotes("\n Deload every 4th week  "))
        assertEquals("", RoutineRules.normalizedNotes("   \n"))
    }

    @Test
    fun `a day name is trimmed, must not be empty and may repeat`() {
        assertEquals("Day A", RoutineRules.normalizedDayName(" Day A "))
        assertTrue(RoutineRules.isDayNameValid(" Rest "))
        assertFalse(RoutineRules.isDayNameValid("  "))
        assertFalse(RoutineRules.isDayNameValid(""))
    }

    @Test
    fun `the copy of a routine is named with the first free copy name`() {
        val names = routines.map { it.name }

        assertEquals("Push Pull Legs (copy)", RoutineRules.copyName("Push Pull Legs", names, english))
    }

    @Test
    fun `a taken copy name is followed by numbered ones, compared ignoring case`() {
        val names = listOf("Push", "push (COPY)", "Push (copy 2)", "Legs")

        assertEquals("Push (copy 3)", RoutineRules.copyName("Push", names, english))
    }

    @Test
    fun `numbered names fill the first gap`() {
        val names = listOf("Push", "Push (copy)", "Push (copy 3)")

        assertEquals("Push (copy 2)", RoutineRules.copyName("Push", names, english))
    }

    @Test
    fun `a copy of a copy gets its own suffix and the result is trimmed`() {
        val names = listOf("Push", "Push (copy)")
        val spaced = CopyNaming { name, number -> "  ${english.name(name, number)}  " }

        assertEquals("Push (copy) (copy)", RoutineRules.copyName("Push (copy)", names, english))
        assertEquals("Push (copy 2)", RoutineRules.copyName(" Push ", names, spaced))
    }

    @Test
    fun `the exercises of a workout are each taken once in the order first logged`() {
        val date = LocalDate.of(2026, 12, 1)
        val sets =
            listOf(5L, 5L, 9L, 5L, 2L, 9L).mapIndexed { index, exercise ->
                WorkoutSet(id = index + 1L, exerciseId = exercise, date = date, order = index + 1)
            }

        assertEquals(listOf(5L, 9L, 2L), RoutineRules.exercisesOfWorkout(sets))
        assertEquals(emptyList<Long>(), RoutineRules.exercisesOfWorkout(emptyList()))
    }
}

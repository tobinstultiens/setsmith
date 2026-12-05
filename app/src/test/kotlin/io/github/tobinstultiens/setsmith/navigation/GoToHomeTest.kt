package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

class GoToHomeTest {
    @Test
    fun `home from the training screen leaves exactly one home screen on the day`() {
        val stack = mutableListOf<NavKey>(HomeKey(), TrainingKey(1, "2026-12-02"), TrainingKey(2, "2026-12-02"))
        val navigate = navigateOn(stack, goToHomeOn(stack))

        navigate(HomeKey(date = "2026-12-02"))

        assertEquals(listOf<NavKey>(HomeKey(date = "2026-12-02", request = 1)), stack)
    }

    @Test
    fun `the exercise to select goes along to the new home screen`() {
        val stack = mutableListOf<NavKey>(HomeKey(date = "2026-12-01", request = 4), TrainingKey(1, "2026-12-02"))
        val navigate = navigateOn(stack, goToHomeOn(stack))

        navigate(HomeKey(date = "2026-12-02", selectExerciseId = 1))

        assertEquals(listOf<NavKey>(HomeKey(date = "2026-12-02", request = 5, selectExerciseId = 1)), stack)
    }

    @Test
    fun `another key is pushed on top`() {
        val stack = mutableListOf<NavKey>(HomeKey())
        val navigate = navigateOn(stack, goToHomeOn(stack))

        navigate(AddExerciseKey("2026-12-02"))

        assertEquals(listOf<NavKey>(HomeKey(), AddExerciseKey("2026-12-02")), stack)
    }
}

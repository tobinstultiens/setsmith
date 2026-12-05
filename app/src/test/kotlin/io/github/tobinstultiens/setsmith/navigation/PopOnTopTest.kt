package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

class PopOnTopTest {
    @Test
    fun `back closes the screen on top`() {
        val stack = mutableListOf<NavKey>(HomeKey(), GoalsKey)

        popOnTop(stack)

        assertEquals(listOf<NavKey>(HomeKey()), stack)
    }

    @Test
    fun `back twice in a row leaves the home screen instead of an empty stack`() {
        val stack = mutableListOf<NavKey>(HomeKey(), BodyTrackerKey)

        popOnTop(stack)
        popOnTop(stack)

        assertEquals(listOf<NavKey>(HomeKey()), stack)
    }
}

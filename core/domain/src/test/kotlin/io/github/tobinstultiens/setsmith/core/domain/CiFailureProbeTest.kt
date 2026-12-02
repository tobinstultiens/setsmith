package io.github.tobinstultiens.setsmith.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CiFailureProbeTest {
    @Test
    fun deliberatelyFails() {
        assertEquals(1, 2)
    }
}

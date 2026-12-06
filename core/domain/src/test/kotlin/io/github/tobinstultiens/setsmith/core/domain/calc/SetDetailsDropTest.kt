package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SetDetailsDropTest {
    @Test
    fun `a drop has a volume but no estimated 1RM (EFF-03)`() {
        val drop =
            WorkoutSet(
                exerciseId = 1,
                date = LocalDate.of(2026, 1, 1),
                weightKg = 30.0,
                reps = 10,
                parentSetId = 1,
                setType = SetType.DROP,
            )

        val details = SetDetails.of(ExerciseType.WEIGHT_AND_REPS, drop, UnitSystem.METRIC)

        assertEquals(300.0, checkNotNull(details.volumeKg), 0.0)
        assertNull(details.oneRepMaxKg)
    }
}

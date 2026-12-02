package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SetValidationTest {
    private fun set(
        weightKg: Double = 0.0,
        reps: Int = 0,
    ) = WorkoutSet(exerciseId = 1, date = LocalDate.of(2026, 1, 1), weightKg = weightKg, reps = reps)

    private fun validate(set: WorkoutSet) = SetValidation.validate(ExerciseType.WEIGHT_AND_REPS, set)

    @Test
    fun `weight and reps are valid`() {
        assertNull(validate(set(80.0, 8)))
    }

    @Test
    fun `zero weight with reps is valid for bodyweight work`() {
        assertNull(validate(set(0.0, 12)))
    }

    @Test
    fun `weight without reps is valid`() {
        assertNull(validate(set(80.0, 0)))
    }

    @Test
    fun `both zero is empty`() {
        assertEquals(SetError.EMPTY, validate(set(0.0, 0)))
    }

    @Test
    fun `a negative value is rejected`() {
        assertEquals(SetError.NEGATIVE, validate(set(-1.0, 5)))
        assertEquals(SetError.NEGATIVE, validate(set(10.0, -1)))
    }

    @Test
    fun `values the type does not record are ignored`() {
        assertEquals(SetError.EMPTY, SetValidation.validate(ExerciseType.REPS, set(weightKg = 50.0)))
        assertNull(SetValidation.validate(ExerciseType.REPS, set(reps = 3)))
    }
}

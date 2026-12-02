package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

/** The validation rule over all ten exercise types. */
@RunWith(Parameterized::class)
class SetValidationAllTypesTest(
    private val type: ExerciseType,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun types(): List<ExerciseType> = ExerciseType.entries
    }

    private fun set(
        weightKg: Double = 0.0,
        reps: Int = 0,
        distanceMetres: Double = 0.0,
        seconds: Long = 0,
    ) = WorkoutSet(
        exerciseId = 1,
        date = LocalDate.of(2026, 1, 1),
        weightKg = weightKg,
        reps = reps,
        distanceMetres = distanceMetres,
        durationSeconds = seconds,
    )

    @Test
    fun `all zero is empty`() {
        assertEquals(SetError.EMPTY, SetValidation.validate(type, set()))
    }

    @Test
    fun `each recorded value alone is valid and each other value alone is empty`() {
        assertEquals(type.hasWeight, SetValidation.validate(type, set(weightKg = 10.0)) == null)
        assertEquals(type.hasReps, SetValidation.validate(type, set(reps = 3)) == null)
        assertEquals(type.hasDistance, SetValidation.validate(type, set(distanceMetres = 100.0)) == null)
        assertEquals(type.hasTime, SetValidation.validate(type, set(seconds = 60)) == null)
    }

    @Test
    fun `a negative recorded value is rejected`() {
        if (type.hasWeight) {
            assertEquals(
                SetError.NEGATIVE,
                SetValidation.validate(type, set(weightKg = -1.0, reps = 5)),
            )
        }
        if (type.hasReps) assertEquals(SetError.NEGATIVE, SetValidation.validate(type, set(reps = -1, weightKg = 5.0)))
        if (type.hasDistance) assertEquals(SetError.NEGATIVE, SetValidation.validate(type, set(distanceMetres = -1.0)))
        if (type.hasTime) assertEquals(SetError.NEGATIVE, SetValidation.validate(type, set(seconds = -1)))
        assertNull(SetValidation.validate(type, set(weightKg = 1.0, reps = 1, distanceMetres = 1.0, seconds = 1)))
    }
}

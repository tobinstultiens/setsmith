package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseRulesTest {
    private val bench =
        Exercise(id = 1, name = "Barbell Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Barbell Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val stored = listOf(bench, squat)

    @Test
    fun `a name is stored trimmed`() {
        assertEquals("Zercher Squat", ExerciseRules.normalizedName("  Zercher Squat \t"))
    }

    @Test
    fun `an empty or blank name is rejected`() {
        assertEquals(ExerciseNameError.EMPTY, ExerciseRules.nameError("", 0, stored))
        assertEquals(ExerciseNameError.EMPTY, ExerciseRules.nameError(" \n\t", 0, stored))
        assertEquals(ExerciseNameError.EMPTY, ExerciseRules.nameError(" ", bench.id, stored))
    }

    @Test
    fun `a name must differ from every other exercise in every category ignoring case and surrounding spaces`() {
        assertEquals(ExerciseNameError.TAKEN, ExerciseRules.nameError("Barbell Squat", 0, stored))
        assertEquals(ExerciseNameError.TAKEN, ExerciseRules.nameError("barbell squat", 0, stored))
        assertEquals(ExerciseNameError.TAKEN, ExerciseRules.nameError("  BARBELL BENCH PRESS ", 0, stored))
        assertEquals(ExerciseNameError.TAKEN, ExerciseRules.nameError("barbell squat", bench.id, stored))
        assertNull(ExerciseRules.nameError("Barbell Squat 2", 0, stored))
        assertNull(ExerciseRules.nameError("Anything", 0, emptyList()))
    }

    @Test
    fun `an exercise may keep its name or change only its capitals`() {
        assertNull(ExerciseRules.nameError("Barbell Bench Press", bench.id, stored))
        assertNull(ExerciseRules.nameError("BARBELL bench press", bench.id, stored))
    }

    @Test
    fun `case is ignored beyond ASCII`() {
        val curl = Exercise(id = 3, name = "Überzug", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

        assertEquals(ExerciseNameError.TAKEN, ExerciseRules.nameError("überzug", 0, listOf(curl)))
    }

    @Test
    fun `exercises and categories use the same name rule`() {
        for ((first, second) in listOf("Chest" to " chest ", "Chest" to "Chests", "ÜBER" to "über", "a" to "A ")) {
            assertEquals(
                "$first / $second",
                CategoryRules.isNameTaken(first, listOf(second)),
                ExerciseRules.isNameTaken(first, listOf(second)),
            )
        }
    }
}

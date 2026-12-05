package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DayContents
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDay
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineExercise
import org.junit.Assert.assertEquals
import org.junit.Test

class RoutineSearchTest {
    private val bench = exercise(1, "Barbell Bench Press")
    private val row = exercise(2, "Barbell Row")
    private val squat = exercise(3, "Squat")
    private val byId = listOf(bench, row, squat).associateBy { it.id }

    private val upper = day(1, "Upper", bench, row)
    private val lower = day(2, "Lower", squat)
    private val rest = day(3, "Rest")
    private val days = listOf(upper, lower, rest)

    private fun exercise(
        id: Long,
        name: String,
    ) = Exercise(id = id, name = name, categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private fun day(
        id: Long,
        name: String,
        vararg exercises: Exercise,
    ) = DayContents(
        day = RoutineDay(id = id, routineId = 1, name = name),
        exercises = exercises.mapIndexed { i, e -> RoutineExercise(id = id * 10 + i, dayId = id, exerciseId = e.id) },
        setCounts = exercises.indices.associate { (id * 10 + it) to it + 1 },
        supersets = emptyList(),
    )

    private fun result(query: String) =
        RoutineSearch.filter(days, byId, query).map { it.day.name to it.exercises.map { e -> e.exerciseId } }

    @Test
    fun `a blank query leaves every day, also an empty one`() {
        assertEquals(days, RoutineSearch.filter(days, byId, ""))
        assertEquals(days, RoutineSearch.filter(days, byId, "   "))
    }

    @Test
    fun `a day keeps only its matching exercises, by the picker's rule`() {
        assertEquals(listOf("Upper" to listOf(1L)), result("pre bar"))
        assertEquals(listOf("Upper" to listOf(1L, 2L)), result("BARBELL"))
    }

    @Test
    fun `a day without a match is hidden`() {
        assertEquals(listOf("Lower" to listOf(3L)), result("squ"))
    }

    @Test
    fun `no match leaves no day`() {
        assertEquals(emptyList<Pair<String, List<Long>>>(), result("deadlift"))
    }

    @Test
    fun `the kept exercises keep their set counts`() {
        val kept = RoutineSearch.filter(days, byId, "row").single()

        assertEquals(listOf(11L), kept.exercises.map { it.id })
        assertEquals(2, kept.setCounts[11L])
    }

    @Test
    fun `an exercise missing from the catalogue never matches`() {
        assertEquals(emptyList<DayContents>(), RoutineSearch.filter(days, mapOf(3L to squat), "bench"))
    }
}

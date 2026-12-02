package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseSearchTest {
    private val bench = exercise(1, "Barbell Bench Press")
    private val curl = exercise(2, "Dumbbell Curl")
    private val squat = exercise(3, "Barbell Squat")
    private val cafe = exercise(4, "Café Press")
    private val all = listOf(bench, curl, squat, cafe)

    private fun exercise(
        id: Long,
        name: String,
    ) = Exercise(id = id, name = name, categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private fun names(query: String) = ExerciseSearch.filter(all, query).map { it.name }

    @Test
    fun `partial words match in any order`() {
        assertEquals(listOf("Barbell Bench Press"), names("pre bar"))
        assertEquals(listOf("Barbell Bench Press"), names("bar pre"))
        assertEquals(listOf("Barbell Bench Press"), names("ench ress"))
    }

    @Test
    fun `a single term matches inside any word and every exercise that contains it`() {
        assertEquals(listOf("Barbell Bench Press", "Dumbbell Curl", "Barbell Squat"), names("bell"))
    }

    @Test
    fun `case is ignored in the query and in the name`() {
        assertEquals(listOf("Dumbbell Curl"), names("CURL"))
        assertEquals(listOf("Dumbbell Curl"), names("dUmB cUr"))
    }

    @Test
    fun `extra spaces around and between terms are ignored`() {
        assertEquals(listOf("Barbell Bench Press"), names("   pre    bar  "))
        assertEquals(listOf("Barbell Bench Press"), names("\tpre\nbar"))
    }

    @Test
    fun `an empty or blank query matches everything in the original order`() {
        assertEquals(all, ExerciseSearch.filter(all, ""))
        assertEquals(all, ExerciseSearch.filter(all, "   "))
    }

    @Test
    fun `accents are ignored on both sides`() {
        assertEquals(listOf("Café Press"), names("cafe"))
        assertEquals(listOf("Café Press"), names("CAFÉ"))
        val plainName = listOf(exercise(5, "Romanian Deadlift"))
        assertEquals(plainName, ExerciseSearch.filter(plainName, "rómanian"))
    }

    @Test
    fun `every term must match, so one unmatched term gives no result`() {
        assertEquals(emptyList<String>(), names("pre xyz"))
        assertEquals(emptyList<String>(), names("zzz"))
    }

    @Test
    fun `no exercises gives no result`() {
        assertEquals(emptyList<Exercise>(), ExerciseSearch.filter(emptyList(), "bar"))
    }

    @Test
    fun `the same term twice still needs only one occurrence`() {
        assertEquals(listOf("Dumbbell Curl"), names("curl curl"))
    }

    @Test
    fun `the order of the input is kept`() {
        assertEquals(
            listOf("Barbell Squat", "Dumbbell Curl", "Barbell Bench Press"),
            ExerciseSearch.filter(all.reversed(), "bell").map { it.name },
        )
    }
}

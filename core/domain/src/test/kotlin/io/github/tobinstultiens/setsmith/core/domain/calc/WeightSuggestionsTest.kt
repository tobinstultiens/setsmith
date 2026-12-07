package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.calc.SuggestionReason.BELOW_BOTTOM
import io.github.tobinstultiens.setsmith.core.domain.calc.SuggestionReason.TOP_REACHED
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.IMPERIAL
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.METRIC
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** The rule of "Suggest the next weight" (EFF-05), one row per case of `docs/calculations.md`. */
class WeightSuggestionsTest {
    private val day = LocalDate.of(2026, 12, 6)

    private fun set(
        kg: Double,
        reps: Int,
        id: Long = 0,
        drop: Boolean = false,
        planned: Boolean = false,
    ) = WorkoutSet(
        id = id,
        exerciseId = 1,
        date = day,
        weightKg = kg,
        reps = reps,
        setType = if (drop) SetType.DROP else SetType.NORMAL,
        parentSetId = if (drop) 1 else null,
        isPlanned = planned,
    )

    private fun lb(pounds: Double) = UnitConverter.toStoredKilograms(pounds, IMPERIAL)

    private class Case(
        val name: String,
        val previous: List<WorkoutSet>,
        val expected: WeightSuggestion?,
        val bottom: Int = 8,
        val top: Int = 12,
        val n: Int = 1,
        val unit: UnitSystem = METRIC,
        val ownStepKg: Double? = null,
        val appStep: Double = 2.5,
    )

    private val cases =
        listOf(
            Case(
                "up: every set reached the top",
                listOf(set(60.0, 12), set(60.0, 12), set(60.0, 13)),
                WeightSuggestion(62.5, TOP_REACHED, 12),
            ),
            Case(
                "up from set n's own weight",
                listOf(set(60.0, 12), set(62.5, 12), set(65.0, 12)),
                WeightSuggestion(67.5, TOP_REACHED, 12),
                n = 3,
            ),
            Case(
                "down: one set stayed below the bottom",
                listOf(set(60.0, 10), set(60.0, 7), set(60.0, 9)),
                WeightSuggestion(57.5, BELOW_BOTTOM, 8),
            ),
            Case(
                "down when one set stayed below and the others reached the top",
                listOf(set(60.0, 12), set(60.0, 12), set(60.0, 6)),
                WeightSuggestion(57.5, BELOW_BOTTOM, 8),
                n = 2,
            ),
            Case("neither: inside the range", listOf(set(60.0, 12), set(60.0, 10), set(60.0, 8)), null),
            Case("no earlier workout", emptyList(), null),
            Case("no set n in it", listOf(set(60.0, 12), set(60.0, 12)), null, n = 3),
            Case(
                "drops are left out: neither counted nor set n",
                listOf(set(60.0, 12, id = 1), set(30.0, 4, id = 2, drop = true), set(62.5, 12, id = 3)),
                WeightSuggestion(65.0, TOP_REACHED, 12),
                n = 2,
            ),
            Case(
                "planned sets are left out",
                listOf(set(60.0, 12), set(60.0, 0, planned = true), set(60.0, 12)),
                WeightSuggestion(62.5, TOP_REACHED, 12),
                n = 2,
            ),
            Case(
                "a single number is top and bottom: reached",
                listOf(set(60.0, 8), set(60.0, 9)),
                WeightSuggestion(62.5, TOP_REACHED, 8),
                bottom = 8,
                top = 8,
            ),
            Case(
                "a single number is top and bottom: missed",
                listOf(set(60.0, 8), set(60.0, 7)),
                WeightSuggestion(57.5, BELOW_BOTTOM, 8),
                bottom = 8,
                top = 8,
            ),
            Case("a top below the bottom is no range", listOf(set(60.0, 12)), null, bottom = 12, top = 8),
            Case(
                "never below zero",
                listOf(set(1.0, 5)),
                WeightSuggestion(0.0, BELOW_BOTTOM, 8),
            ),
            Case(
                "zero stays zero",
                listOf(set(0.0, 5)),
                WeightSuggestion(0.0, BELOW_BOTTOM, 8),
            ),
            Case(
                "pounds: the app's step in pounds, shown in pounds",
                listOf(set(lb(135.0), 12), set(lb(135.0), 12)),
                WeightSuggestion(140.0, TOP_REACHED, 12),
                unit = IMPERIAL,
                appStep = 5.0,
            ),
            Case(
                "pounds from a weight logged in kilograms keeps two decimals",
                listOf(set(60.0, 7)),
                WeightSuggestion(127.28, BELOW_BOTTOM, 8),
                unit = IMPERIAL,
                appStep = 5.0,
            ),
            Case(
                "whole step",
                listOf(set(20.0, 12)),
                WeightSuggestion(21.0, TOP_REACHED, 12),
                appStep = 1.0,
            ),
            Case(
                "fractional step",
                listOf(set(20.0, 12)),
                WeightSuggestion(21.25, TOP_REACHED, 12),
                appStep = 1.25,
            ),
            Case(
                "the exercise's own step wins over the app's",
                listOf(set(20.0, 12)),
                WeightSuggestion(22.0, TOP_REACHED, 12),
                ownStepKg = 2.0,
                appStep = 2.5,
            ),
            Case(
                "the exercise's own step in pounds",
                listOf(set(lb(50.0), 6)),
                WeightSuggestion(47.5, BELOW_BOTTOM, 8),
                unit = IMPERIAL,
                ownStepKg = lb(2.5),
                appStep = 5.0,
            ),
        )

    @Test
    fun `every case of the rule`() {
        cases.forEach { case ->
            val result =
                WeightSuggestions.suggest(
                    bottom = case.bottom,
                    top = case.top,
                    setNumber = case.n,
                    previousWorkout = case.previous,
                    unit = case.unit,
                    exerciseStepKg = case.ownStepKg,
                    appStep = case.appStep,
                )
            assertEquals(case.name, case.expected, result)
        }
    }

    @Test
    fun `effort plays no part`() {
        val previous = listOf(set(60.0, 12), set(60.0, 12))
        val withEffort = previous.map { it.copy(effort = Effort.of(10)) }

        val plain = WeightSuggestions.suggest(8, 12, 1, previous, METRIC, null, 2.5)
        val hard = WeightSuggestions.suggest(8, 12, 1, withEffort, METRIC, null, 2.5)

        assertEquals(WeightSuggestion(62.5, TOP_REACHED, 12), plain)
        assertEquals(plain, hard)
    }
}

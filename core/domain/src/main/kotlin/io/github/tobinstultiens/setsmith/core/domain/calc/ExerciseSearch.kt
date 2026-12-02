package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import java.text.Normalizer
import java.util.Locale

/**
 * Finds exercises by typing part of their name.
 *
 * The query is split on whitespace into terms. An exercise matches when **every** term is a substring of its
 * name, so partial words match and the order of the terms does not matter: "pre bar" finds "Barbell Bench
 * Press" ("pre" is inside "Press", "bar" inside "Barbell"). Terms may match inside the same word or overlap.
 *
 * Case and accents are ignored on both sides ("curl" finds "Curl", "cafe" finds "Café Press"). Leading,
 * trailing and repeated spaces in the query do not matter. A blank query has no terms and matches everything.
 * The result keeps the order of the input.
 */
object ExerciseSearch {
    private val whitespace = Regex("\\s+")
    private val combiningMarks = Regex("\\p{Mn}+")

    fun filter(
        exercises: List<Exercise>,
        query: String,
    ): List<Exercise> {
        val terms = normalize(query).split(whitespace).filter { it.isNotEmpty() }
        if (terms.isEmpty()) return exercises
        return exercises.filter { exercise ->
            val name = normalize(exercise.name)
            terms.all { name.contains(it) }
        }
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(combiningMarks, "").lowercase(Locale.ROOT)
}

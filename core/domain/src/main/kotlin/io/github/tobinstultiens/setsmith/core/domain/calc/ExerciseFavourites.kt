package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise

/**
 * Where starred exercises (EXR-03) are listed in the picker: in a "Favourites" section of their own, in name order,
 * and first in search results. Starring changes nothing else about an exercise.
 */
object ExerciseFavourites {
    private val byName = compareBy(String.CASE_INSENSITIVE_ORDER, Exercise::name).thenBy(Exercise::id)

    /** The starred exercises of [exercises], by name ignoring case. */
    fun favourites(exercises: List<Exercise>): List<Exercise> = exercises.filter { it.isFavourite }.sortedWith(byName)

    /** [exercises] with the starred ones first; each group keeps the order it had (search results stay in order). */
    fun favouritesFirst(exercises: List<Exercise>): List<Exercise> {
        val (starred, others) = exercises.partition { it.isFavourite }
        return starred + others
    }
}

package io.github.tobinstultiens.setsmith.core.domain.model

import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric

/**
 * An exercise that sets are logged for.
 *
 * @property id database id; 0 for an exercise that has not been stored yet.
 * @property name unique among all exercises ignoring case (see `ExerciseRules`), stored trimmed.
 * @property categoryId the [Category] the exercise belongs to.
 * @property type which values a set of this exercise records.
 * @property notes free text about the exercise; empty when it has none.
 * @property weightUnit the unit its weights are shown and entered in; only matters for types that record weight.
 * @property link one web address (a video or an image of the exercise), stored trimmed as typed; empty when it has
 *   none. Only `http` and `https` addresses are accepted (`ExerciseLink`).
 * @property weightIncrementKg the step of the weight plus and minus buttons for this exercise, in kilograms like
 *   every stored weight; null means the app's increment (`ExerciseIncrement.resolve`).
 * @property restSeconds the default rest between sets in whole seconds (TLS-01 reads it); null means the app's
 *   default. Limited by `RestTime`.
 * @property defaultGraph the graph shown first on the Graph tab (PRG-03 reads it); null means none. Only a metric
 *   that applies to [type] is kept (`GraphMetric.keptFor`).
 * @property isFavourite starred: listed under "Favourites" in the picker and first in its search results.
 * @property barWeightKg the exercise's own bar weight for the plate calculator (TLS-03), in kilograms like every
 *   stored weight; null means the default bar of the unit its weights are shown in (`BarWeight.resolve`). It is set
 *   from the plate calculator only (`ExerciseRepository.setBarWeight`); the exercise editor never changes it.
 * @property equipment what the exercise can be done with (EQP-01): none, one or several kinds; empty is what the
 *   screens call "Other". A built-in exercise comes with the equipment of the library; an exercise that existed before
 *   schema version 18 got the library's (by its exact name) or a guess from its name (`EquipmentGuess`).
 */
data class Exercise(
    val id: Long = 0,
    val name: String,
    val categoryId: Long,
    val type: ExerciseType,
    val notes: String = "",
    val weightUnit: ExerciseWeightUnit = ExerciseWeightUnit.APP_DEFAULT,
    val link: String = "",
    val weightIncrementKg: Double? = null,
    val restSeconds: Long? = null,
    val defaultGraph: GraphMetric? = null,
    val isFavourite: Boolean = false,
    val barWeightKg: Double? = null,
    val equipment: Set<Equipment> = emptySet(),
) {
    /** Whether the training screen highlights its notes action: the exercise has notes or a link. */
    val hasNotesOrLink: Boolean get() = notes.isNotEmpty() || link.isNotEmpty()
}

package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise

/**
 * One chip of the exercise picker's equipment row besides "All" (EQP-03): a kind of [Equipment], or [OTHER], which
 * stands for the exercises that have none. The order of the constants is the order of the chips.
 */
enum class EquipmentChoice(
    val equipment: Equipment?,
) {
    DUMBBELL(Equipment.DUMBBELL),
    BARBELL(Equipment.BARBELL),
    MACHINE(Equipment.MACHINE),
    CABLE(Equipment.CABLE),
    BODYWEIGHT(Equipment.BODYWEIGHT),
    KETTLEBELL(Equipment.KETTLEBELL),
    OTHER(null),
    ;

    /** Whether [exercise] has this equipment; [OTHER] matches an exercise with no equipment at all. */
    fun matches(exercise: Exercise): Boolean =
        if (equipment == null) exercise.equipment.isEmpty() else equipment in exercise.equipment
}

/**
 * The equipment the picker lists exercises for (EQP-03): the [chosen] chips, or none of them, which is "All".
 *
 * An exercise is listed when it has **any** of the chosen equipment, so an exercise with two kinds (the farmer's walk:
 * dumbbell and kettlebell) is listed under either. With nothing chosen every exercise is listed. The choice is a
 * stored setting, shared by every way the picker is opened.
 */
data class EquipmentFilter(
    val chosen: Set<EquipmentChoice> = emptySet(),
) {
    /** True while no chip but "All" is chosen: nothing is filtered out. */
    val isAll: Boolean get() = chosen.isEmpty()

    fun accepts(exercise: Exercise): Boolean = isAll || chosen.any { it.matches(exercise) }

    /** The exercises of [exercises] this filter accepts, in their order. */
    fun apply(exercises: List<Exercise>): List<Exercise> = if (isAll) exercises else exercises.filter(::accepts)

    /** The filter after a tap on [choice]: chosen when it was not, else no longer chosen (none left is "All"). */
    fun toggled(choice: EquipmentChoice): EquipmentFilter =
        EquipmentFilter(if (choice in chosen) chosen - choice else chosen + choice)

    /**
     * How many exercises of each category this filter accepts, by category id. A category without any accepted
     * exercise is not in the map (its count is zero).
     */
    fun countsByCategory(exercises: List<Exercise>): Map<Long, Int> =
        apply(exercises).groupingBy { it.categoryId }.eachCount()

    companion object {
        /** Nothing chosen: every exercise is listed. */
        val ALL = EquipmentFilter()
    }
}

/**
 * The numbers on the picker's equipment chips (EQP-03) for one list of exercises (the whole library, the open
 * category, or what matches the search text): [all] is how many there are, and each chip counts those that have its
 * equipment, whatever is chosen. An exercise with two kinds counts under both, so the chips' numbers can add up to
 * more than [all].
 */
data class EquipmentCounts(
    val all: Int,
    private val byChoice: Map<EquipmentChoice, Int>,
) {
    operator fun get(choice: EquipmentChoice): Int = byChoice[choice] ?: 0

    companion object {
        fun of(exercises: List<Exercise>): EquipmentCounts =
            EquipmentCounts(
                all = exercises.size,
                byChoice = EquipmentChoice.entries.associateWith { choice -> exercises.count(choice::matches) },
            )
    }
}

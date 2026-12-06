package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DropPercents
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps

/**
 * How the "Drop steps" dialog of Settings (EFF-03) changes a list of drop steps, so that every list it shows is one
 * [DropSteps.of] accepts: one to [DropSteps.MAX_COUNT] steps, each 5 to 95 in steps of 5, none twice, largest first.
 * The list is always kept largest first, so a step is nudged only up to the step above it and down to the step below
 * it, never past them. Every function takes such a list and returns the changed one, or null when the change is not
 * allowed (the dialog then disables its button).
 */
object DropStepEditing {
    /**
     * [percents] with the step at [index] nudged one step of 5 up ([by] 1) or down ([by] -1): it stays above the next
     * smaller step and below the next larger one, and within 5 to 95. Null when it cannot move that way.
     */
    fun stepped(
        percents: List<Int>,
        index: Int,
        by: Int,
    ): List<Int>? {
        val current = percents.getOrNull(index) ?: return null
        val next = current + by * DropPercents.STEP
        val larger = percents.getOrNull(index - 1) ?: (DropPercents.MAX + DropPercents.STEP)
        val smaller = percents.getOrNull(index + 1) ?: (DropPercents.MIN - DropPercents.STEP)
        return if (next in (smaller + 1) until larger && DropSteps.isValidStep(next)) {
            percents.toMutableList().also { it[index] = next }
        } else {
            null
        }
    }

    /**
     * [percents] with one more step: the largest free step below the smallest one (so 70, 50, 30 becomes 70, 50, 30,
     * 25), or, when the smallest is already 5, the largest free step between the others. Null with
     * [DropSteps.MAX_COUNT] steps.
     */
    fun added(percents: List<Int>): List<Int>? {
        if (percents.size >= DropSteps.MAX_COUNT) return null
        val free = (DropPercents.MAX downTo DropPercents.MIN step DropPercents.STEP).filterNot { it in percents }
        val smallest = percents.minOrNull() ?: Int.MAX_VALUE
        val new = free.firstOrNull { it < smallest } ?: free.firstOrNull() ?: return null
        return (percents + new).sortedDescending()
    }

    /** [percents] without the step at [index]; null when it is the only one, as at least one step is kept. */
    fun removed(
        percents: List<Int>,
        index: Int,
    ): List<Int>? =
        if (percents.size <= 1 || index !in percents.indices) {
            null
        } else {
            percents.filterIndexed { i, _ -> i != index }
        }
}

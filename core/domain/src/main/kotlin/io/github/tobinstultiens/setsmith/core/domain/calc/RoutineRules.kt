package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/** Why a routine name is not accepted. */
enum class RoutineNameError {
    /** Nothing but whitespace. */
    EMPTY,

    /** Another routine already has this name, ignoring case. */
    TAKEN,
}

/**
 * How the copy of a routine is named in the user's language. [number] is 1 for the first name tried ("Push (copy)")
 * and 2, 3, ... for the next ones ("Push (copy 2)"), which are tried while a name is taken. The texts are UI work;
 * which name is chosen is [RoutineRules.copyName].
 */
fun interface CopyNaming {
    fun name(
        original: String,
        number: Int,
    ): String
}

/**
 * What a routine, its days and its exercises must be (RTN-01).
 *
 * - A routine's name follows the rule of category and exercise names ([NameRules]): stored trimmed, not empty,
 *   and no other routine may have the same name ignoring case. A routine may be renamed to its own name with
 *   different capitalisation. Its notes are stored trimmed; empty means none.
 * - A day's name is stored trimmed and must not be empty. Day names do not have to be unique within a routine:
 *   a routine may have two days called "Rest", and days are told apart by their place in the order.
 * - A copy of a routine is named with [copyName].
 * - "Add from workout" adds the exercises of a logged day with [exercisesOfWorkout].
 */
object RoutineRules {
    /** [name] as it is stored: without leading and trailing whitespace. */
    fun normalizedName(name: String): String = NameRules.normalizedName(name)

    /** [notes] as they are stored: without leading and trailing whitespace. */
    fun normalizedNotes(notes: String): String = notes.trim()

    /** Whether [name] is the same name as any of [otherNames], ignoring case. */
    fun isNameTaken(
        name: String,
        otherNames: Collection<String>,
    ): Boolean = NameRules.isNameTaken(name, otherNames)

    /**
     * What is wrong with [name] for the routine [routineId] (0 for a new one), given all stored [routines]; null
     * when it is accepted. The routine's own stored name does not count as taken.
     */
    fun nameError(
        name: String,
        routineId: Long,
        routines: Collection<Routine>,
    ): RoutineNameError? =
        when {
            normalizedName(name).isEmpty() -> RoutineNameError.EMPTY
            isNameTaken(name, routines.filter { it.id != routineId }.map { it.name }) -> RoutineNameError.TAKEN
            else -> null
        }

    /** A day's name as it is stored: trimmed. */
    fun normalizedDayName(name: String): String = name.trim()

    /** Whether [name] can be a day's name: not empty after trimming. Duplicates within a routine are allowed. */
    fun isDayNameValid(name: String): Boolean = normalizedDayName(name).isNotEmpty()

    /**
     * The name of a copy of the routine [original]: the first of `naming.name(original, 1)`, `(original, 2)`, ...
     * that is not one of [takenNames] ignoring case (trimmed, like every routine name). [takenNames] holds every
     * stored routine name, the original's included.
     */
    fun copyName(
        original: String,
        takenNames: Collection<String>,
        naming: CopyNaming,
    ): String {
        val base = normalizedName(original)
        // Among this many distinct candidates at least one is free.
        val candidates = (1..takenNames.size + 1).asSequence().map { normalizedName(naming.name(base, it)) }
        return candidates.firstOrNull { it.isNotEmpty() && !isNameTaken(it, takenNames) }
            ?: normalizedName(naming.name(base, takenNames.size + 1))
    }

    /**
     * The exercises "Add from workout" adds to a routine day, from the [sets] of one logged day in workout order:
     * each exercise once, in the order it was first logged that day.
     */
    fun exercisesOfWorkout(sets: List<WorkoutSet>): List<Long> = sets.map { it.exerciseId }.distinct()
}

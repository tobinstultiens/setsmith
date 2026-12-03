package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings

/** What "Superset" in the home screen's selection mode does with the selected exercises (LOG-11). */
sealed interface SupersetSelection {
    /** Not offered: fewer than two exercises, an exercise not in the day, or members of two supersets. */
    data object None : SupersetSelection

    /** Two or more exercises, none of them in a superset: they become a new superset. */
    data object Create : SupersetSelection

    /**
     * Members of the superset [supersetId] together with one or more exercises in no superset: those are added to
     * it. [exerciseIds] are the ones that are added, in the order they were selected.
     */
    data class AddTo(
        val supersetId: Long,
        val exerciseIds: List<Long>,
    ) : SupersetSelection
}

/**
 * The rules of supersets (LOG-11). See `docs/calculations.md`, "Supersets".
 *
 * - A superset groups at least [MIN_EXERCISES] exercises of one day. An exercise is in at most one superset on a
 *   day. A superset left with fewer than [MIN_EXERCISES] exercises dissolves itself, whatever caused it (a member
 *   removed, an exercise deleted from the day or its last set deleted, a replace, a move, a bulk delete of history):
 *   [settled] says what is left. The database enforces the same in one place (its triggers, see
 *   `Migration7To8`), so every write path keeps it.
 * - Its name is stored trimmed and may not be empty; the colour comes from the category palette
 *   ([CategoryRules.palette]); names need not be unique.
 */
object SupersetRules {
    /** The fewest exercises a superset has; with fewer it dissolves itself. */
    const val MIN_EXERCISES = 2

    /** [name] as it is stored: without leading and trailing whitespace. */
    fun normalizedName(name: String): String = NameRules.normalizedName(name)

    /** Whether [name] is accepted: not empty after trimming. */
    fun isValidName(name: String): Boolean = normalizedName(name).isNotEmpty()

    /** Whether a superset whose colour is [currentColor] (null for a new one) may be given [color]: a palette colour. */
    fun isAllowedColor(
        color: Int,
        currentColor: Int? = null,
    ): Boolean = color in CategoryRules.palette || color == currentColor

    /** Whether [settings] may be stored for a superset whose colour is [currentColor] (null for a new one). */
    fun isValid(
        settings: SupersetSettings,
        currentColor: Int? = null,
    ): Boolean = isValidName(settings.name) && isAllowedColor(settings.color, currentColor)

    /** [settings] as they are stored: the name trimmed. */
    fun normalized(settings: SupersetSettings): SupersetSettings = settings.copy(name = normalizedName(settings.name))

    /**
     * The name a new superset is offered: [nameFor] of the lowest number from 1 up whose name no superset of the day
     * ([usedNames]) has, compared like other names (trimmed, ignoring case). [nameFor] is the localised "Superset N".
     */
    fun defaultName(
        usedNames: Collection<String>,
        nameFor: (Int) -> String,
    ): String = nameFor(defaultNumber(usedNames, nameFor))

    /** The number in [defaultName]. */
    fun defaultNumber(
        usedNames: Collection<String>,
        nameFor: (Int) -> String,
    ): Int = generateSequence(1) { it + 1 }.first { !NameRules.isNameTaken(nameFor(it), usedNames) }

    /** The colour offered for a new superset: the first palette colour no superset of the day has, else the first. */
    fun suggestedColor(daySupersets: Collection<Superset>): Int =
        CategoryRules.suggestedColor(daySupersets.map { it.color })

    /** The superset of [supersets] that [exerciseId] is in, or null. */
    fun supersetOf(
        supersets: Collection<Superset>,
        exerciseId: Long,
    ): Superset? = supersets.firstOrNull { exerciseId in it.exerciseIds }

    /**
     * What "Superset" does with the [selected] exercises of a day whose exercises are [dayExerciseIds] and whose
     * supersets are [supersets]:
     *
     * - two or more selected and none of them in a superset: [SupersetSelection.Create];
     * - members of exactly one superset selected together with at least one exercise in no superset: those are
     *   added to it ([SupersetSelection.AddTo]);
     * - anything else (fewer than two, only members of one superset, members of two supersets, an exercise that is
     *   not in the day): [SupersetSelection.None].
     */
    fun selection(
        selected: Collection<Long>,
        dayExerciseIds: Collection<Long>,
        supersets: Collection<Superset>,
    ): SupersetSelection {
        val ids = selected.distinct()
        val touched = supersets.filter { superset -> ids.any { it in superset.exerciseIds } }
        val free = ids.filter { id -> touched.none { id in it.exerciseIds } }
        return when {
            ids.size < MIN_EXERCISES || !dayExerciseIds.containsAll(ids) -> SupersetSelection.None
            touched.isEmpty() -> SupersetSelection.Create
            touched.size == 1 && free.isNotEmpty() -> SupersetSelection.AddTo(touched.single().id, free)
            else -> SupersetSelection.None
        }
    }

    /**
     * What is left of [supersets] when the day's exercises are [dayExerciseIds]: members that left the day (no set
     * that day any more) are no longer in their superset, and a superset with fewer than [MIN_EXERCISES] members left
     * is dissolved. Members keep their order.
     */
    fun settled(
        supersets: List<Superset>,
        dayExerciseIds: Collection<Long>,
    ): List<Superset> =
        supersets
            .map { superset -> superset.copy(exerciseIds = superset.exerciseIds.filter { it in dayExerciseIds }) }
            .filter { it.exerciseIds.size >= MIN_EXERCISES }
}

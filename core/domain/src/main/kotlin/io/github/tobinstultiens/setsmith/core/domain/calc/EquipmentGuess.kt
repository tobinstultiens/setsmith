package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import java.util.Locale

/**
 * Guesses the equipment of an exercise from its name (EQP-01): what an exercise that is not in the built-in library
 * gets on the update to schema version 18, and what later code may offer for a new exercise.
 *
 * Each of these whole words, in any letter case, gives its kind; several give several, none gives none ("Other"):
 *
 * | Word | Equipment |
 * |---|---|
 * | dumbbell | [Equipment.DUMBBELL] |
 * | barbell, ez-bar, ez bar | [Equipment.BARBELL] |
 * | kettlebell | [Equipment.KETTLEBELL] |
 * | cable | [Equipment.CABLE] |
 * | machine, smith | [Equipment.MACHINE] |
 *
 * A whole word has no letter or digit right before or after it: "Single-Arm Dumbbell Row" and "(cable)" have one,
 * "Dumbbells" and "Cables" do not. No word gives [Equipment.BODYWEIGHT]: the issue's rule has none.
 *
 * The migration to version 18 holds its own frozen copy of this rule (`Migration17To18`); a test shows the two agree.
 */
object EquipmentGuess {
    /** Before and after a whole word: no letter and no digit. */
    private const val NOT_IN_WORD = "[\\p{L}\\p{N}]"

    private val words: List<Pair<Regex, Equipment>> =
        listOf(
            word("dumbbell") to Equipment.DUMBBELL,
            word("barbell") to Equipment.BARBELL,
            word("ez[- ]bar") to Equipment.BARBELL,
            word("kettlebell") to Equipment.KETTLEBELL,
            word("cable") to Equipment.CABLE,
            word("machine") to Equipment.MACHINE,
            word("smith") to Equipment.MACHINE,
        )

    /** The equipment the words of [name] name, in the order of [Equipment]; empty when it names none. */
    fun fromName(name: String): Set<Equipment> {
        val lower = name.lowercase(Locale.ROOT)
        val found = words.filter { (word, _) -> word.containsMatchIn(lower) }.map { it.second }.toSet()
        return Equipment.entries.filter { it in found }.toSet()
    }

    private fun word(pattern: String) = Regex("(?<!$NOT_IN_WORD)(?:$pattern)(?!$NOT_IN_WORD)")
}

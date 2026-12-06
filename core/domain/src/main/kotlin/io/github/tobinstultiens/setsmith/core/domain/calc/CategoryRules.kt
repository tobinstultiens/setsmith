package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Category

/** Why a category name is not accepted. */
enum class CategoryNameError {
    /** Nothing but whitespace. */
    EMPTY,

    /** Another category already has this name, ignoring case. */
    TAKEN,
}

/**
 * What a category's name and colour must be.
 *
 * - A name is stored trimmed. It must not be empty after trimming, and no other category may have the same name
 *   ignoring case ("chest" and "Chest" are the same name). A category may be renamed to its own name with
 *   different capitalisation.
 * - A colour is one of [palette]. A category keeps a colour from outside the palette (stored before the palette
 *   existed) until the user picks another one.
 */
object CategoryRules {
    /**
     * The colours a category can have, in the order they are offered. The starter categories' colours are marked
     * with their category. Values and contrast ratios are listed in `docs/style-guide.md`.
     */
    val palette: List<Int> =
        listOf(
            0xFFE53935, // red (Chest)
            0xFFD81B60, // pink (Glutes)
            0xFF8E24AA, // purple (Biceps)
            0xFF5C6BC0, // indigo
            0xFF1E88E5, // blue (Back)
            0xFF00ACC1, // cyan (Triceps)
            0xFF43A047, // green (Cardio)
            0xFF827717, // olive
            0xFFF9A825, // amber (Abs)
            0xFFFB8C00, // orange (Shoulders)
            0xFFF4511E, // deep orange
            0xFF6D4C41, // brown (Legs)
            0xFF546E7A, // blue grey (Forearms)
        ).map { it.toInt() }

    /** [name] as it is stored: without leading and trailing whitespace. */
    fun normalizedName(name: String): String = NameRules.normalizedName(name)

    /** Whether two names are the same name: equal after trimming, ignoring case. */
    fun isSameName(
        first: String,
        second: String,
    ): Boolean = NameRules.isSameName(first, second)

    /** Whether [name] is the same name as any of [otherNames]. */
    fun isNameTaken(
        name: String,
        otherNames: Collection<String>,
    ): Boolean = NameRules.isNameTaken(name, otherNames)

    /**
     * What is wrong with [name] for the category [categoryId] (0 for a new one), given all stored [categories];
     * null when it is accepted. The category's own stored name does not count as taken.
     */
    fun nameError(
        name: String,
        categoryId: Long,
        categories: Collection<Category>,
    ): CategoryNameError? =
        when {
            normalizedName(name).isEmpty() -> CategoryNameError.EMPTY
            isNameTaken(name, categories.filter { it.id != categoryId }.map { it.name }) -> CategoryNameError.TAKEN
            else -> null
        }

    /** Whether a category whose colour is [currentColor] (null for a new one) may be given [color]. */
    fun isAllowedColor(
        color: Int,
        currentColor: Int?,
    ): Boolean = color in palette || color == currentColor

    /** The colour offered for a new category: the first palette colour no category has yet, else the first. */
    fun suggestedColor(usedColors: Collection<Int>): Int = palette.firstOrNull { it !in usedColors } ?: palette.first()
}

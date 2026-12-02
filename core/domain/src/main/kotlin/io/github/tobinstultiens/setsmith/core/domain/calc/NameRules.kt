package io.github.tobinstultiens.setsmith.core.domain.calc

/**
 * The one rule for names that must be unique, shared by categories ([CategoryRules]) and exercises
 * ([ExerciseRules]): a name is stored trimmed, and two names are the same name when they are equal after trimming,
 * ignoring case ("chest" and "Chest").
 */
internal object NameRules {
    fun normalizedName(name: String): String = name.trim()

    fun isSameName(
        first: String,
        second: String,
    ): Boolean = normalizedName(first).equals(normalizedName(second), ignoreCase = true)

    fun isNameTaken(
        name: String,
        otherNames: Collection<String>,
    ): Boolean = otherNames.any { isSameName(it, name) }
}

package io.github.tobinstultiens.setsmith.core.domain.settings

/** Which of an exercise's sets the home screen keeps when it has more than [HomeDisplayOptions.maxSets]. */
enum class SetsShown {
    FIRST,
    LAST,
}

/**
 * How the home screen lists a day's workout.
 *
 * @property maxSets how many sets are shown per exercise, 1 to [MAX_SETS_LIMIT]; null shows all of them.
 * @property setsShown whether the first or the last sets are kept when there are more than [maxSets].
 * @property showCategoryName whether the category name is shown under the exercise name.
 * @property showCategoryColor whether the category colour marker is shown.
 */
data class HomeDisplayOptions(
    val maxSets: Int? = null,
    val setsShown: SetsShown = SetsShown.FIRST,
    val showCategoryName: Boolean = true,
    val showCategoryColor: Boolean = true,
) {
    init {
        require(maxSets == null || maxSets in 1..MAX_SETS_LIMIT) { "maxSets must be null or 1..$MAX_SETS_LIMIT" }
    }

    companion object {
        const val MAX_SETS_LIMIT = 10
        val Default = HomeDisplayOptions()
    }
}

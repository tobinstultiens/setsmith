package io.github.tobinstultiens.setsmith.core.domain.settings

/** How exercise categories are listed: by name, or in the order the user dragged them into. */
enum class CategoryOrder {
    ALPHABETICAL,
    MANUAL,
    ;

    companion object {
        val Default: CategoryOrder = ALPHABETICAL
    }
}

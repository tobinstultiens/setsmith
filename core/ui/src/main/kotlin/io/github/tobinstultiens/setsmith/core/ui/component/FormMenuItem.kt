package io.github.tobinstultiens.setsmith.core.ui.component

/** One entry of the overflow menu of a [FormTopBar] ("Delete", "Save and new"); [destructive] colours it as an error. */
data class FormMenuItem(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
)

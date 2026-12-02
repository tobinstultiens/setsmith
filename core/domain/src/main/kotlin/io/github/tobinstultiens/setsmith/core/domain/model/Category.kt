package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * A group of exercises, such as Chest or Cardio.
 *
 * @property id database id; 0 for a category that has not been stored yet.
 * @property color colour shown wherever the category appears, as a 32-bit ARGB value (`0xAARRGGBB`).
 */
data class Category(
    val id: Long = 0,
    val name: String,
    val color: Int,
)

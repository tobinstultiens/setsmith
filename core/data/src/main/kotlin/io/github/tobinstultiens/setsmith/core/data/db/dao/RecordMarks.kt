package io.github.tobinstultiens.setsmith.core.data.db.dao

import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity

/** How many ids go into one `IN (...)` list of the mark updates, well under SQLite's limit on variables. */
private const val MARK_CHUNK = 500

/**
 * Writes the personal record marks so that exactly the sets in [wanted] are marked among [sets] (the sets of one
 * exercise as they are stored now), and returns how many sets changed their mark. Only sets whose mark differs
 * are written, and [write] must change only the mark column.
 */
internal suspend fun applyRecordMarks(
    sets: List<WorkoutSetEntity>,
    wanted: Set<Long>,
    write: suspend (ids: List<Long>, marked: Boolean) -> Unit,
): Int {
    val toMark = sets.filter { it.id in wanted && !it.isPersonalRecord }.map { it.id }
    val toClear = sets.filter { it.id !in wanted && it.isPersonalRecord }.map { it.id }
    toMark.chunked(MARK_CHUNK).forEach { write(it, true) }
    toClear.chunked(MARK_CHUNK).forEach { write(it, false) }
    return toMark.size + toClear.size
}

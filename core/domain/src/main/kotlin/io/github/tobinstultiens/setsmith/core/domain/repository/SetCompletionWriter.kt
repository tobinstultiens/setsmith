package io.github.tobinstultiens.setsmith.core.domain.repository

/**
 * The write behind ticking sets off (LOG-09), split off from [WorkoutRepository] so that interface stays within the
 * detekt limit of functions per interface. [WorkoutRepository] extends it; there is no separate implementation.
 */
interface SetCompletionWriter {
    /**
     * Sets or clears the completed flag of the set with [id] and leaves all its other fields as they are. Does nothing
     * if there is no such set.
     */
    suspend fun updateSetCompleted(
        id: Long,
        isCompleted: Boolean,
    )
}

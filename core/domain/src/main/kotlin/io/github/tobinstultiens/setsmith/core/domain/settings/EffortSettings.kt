package io.github.tobinstultiens.setsmith.core.domain.settings

import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import kotlinx.coroutines.flow.Flow

/**
 * The three settings of effort and drop sets (EFF-01; their screens come with EFF-02 to EFF-05). Split off from
 * [SettingsRepository] (which extends it) for the detekt limit; stored, backed up and restored with the other
 * settings.
 */
interface EffortSettings {
    /** "Track effort": whether the training screen asks for a set's effort; true until stored. */
    val trackEffort: Flow<Boolean>

    suspend fun setTrackEffort(track: Boolean)

    /**
     * "Drop steps": the percentages the Drop pop-up offers; [DropSteps.Default] (70, 50, 30) until stored. A stored
     * value the rules do not accept reads as the default.
     */
    val dropSteps: Flow<DropSteps>

    suspend fun setDropSteps(steps: DropSteps)

    /**
     * "Suggest the next weight": whether the next weight of a routine's set is suggested from the reps of the last
     * workout against the routine's rep range (the owner's "Reps only" rule; effort plays no part); true until stored.
     */
    val suggestNextWeight: Flow<Boolean>

    suspend fun setSuggestNextWeight(suggest: Boolean)
}

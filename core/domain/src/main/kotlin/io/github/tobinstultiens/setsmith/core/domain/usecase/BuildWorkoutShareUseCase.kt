package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutShare
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutSharing
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * What "Share workout" (LOG-08) shares of the workout of a day, as [WorkoutSharing.content] decides it from the day's
 * sets and comment, the exercises, the app's unit system and the share [WorkoutShareOptions] the user sees in the
 * share review (the remembered ones, passed in so a choice made just before sharing is not raced by its own write).
 * With [tickedSetIds] only those sets are shared (GAP-01): in the day's order, numbered and totalled over them, an
 * exercise without a ticked set left out; null shares the whole day. The sets' efforts are shared while "Track
 * effort" is on (EFF-02). Nothing is sent anywhere; the screen hands the
 * text to the system share sheet.
 */
class BuildWorkoutShareUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val exercises: ExerciseRepository,
        private val settings: SettingsRepository,
    ) {
        suspend operator fun invoke(
            date: LocalDate,
            options: WorkoutShareOptions,
            tickedSetIds: Set<Long>? = null,
        ): WorkoutShare =
            WorkoutSharing.content(
                date = date,
                sets =
                    workouts
                        .observeSetsOn(date)
                        .first()
                        .filter { tickedSetIds == null || it.id in tickedSetIds },
                exercises = exercises.observeExercises().first(),
                workoutComment = workouts.observeWorkoutComment(date).first()?.text,
                appSystem = settings.unitSystem.first(),
                options = options,
                includeEffort = settings.trackEffort.first(),
            )
    }

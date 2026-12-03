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
 * share dialog (the remembered ones, passed in so a choice made just before sharing is not raced by its own write).
 * Nothing is sent anywhere; the screen hands the text to the system share sheet.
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
        ): WorkoutShare =
            WorkoutSharing.content(
                date = date,
                sets = workouts.observeSetsOn(date).first(),
                exercises = exercises.observeExercises().first(),
                workoutComment = workouts.observeWorkoutComment(date).first()?.text,
                appSystem = settings.unitSystem.first(),
                options = options,
            )
    }

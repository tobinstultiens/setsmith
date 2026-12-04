package io.github.tobinstultiens.setsmith.shared

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository

/**
 * A record history ViewModel of [exerciseId] for the tests of screens that only host the panel: it reads from the given
 * repositories (empty fakes unless the test says what the exercise has logged), and the panel stays closed until a
 * trophy or a records row opens it.
 */
fun recordHistoryViewModel(
    exerciseId: Long,
    exercises: ExerciseRepository = FakeExerciseRepository(),
    settings: SettingsRepository = FakeSettingsRepository(),
) = RecordHistoryViewModel(exerciseId, SavedStateHandle(), settings, exercises)

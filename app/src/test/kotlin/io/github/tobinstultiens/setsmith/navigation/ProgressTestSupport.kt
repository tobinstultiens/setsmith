package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.GoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.feature.progress.exercise.ProgressRoute
import io.github.tobinstultiens.setsmith.feature.progress.exercise.ProgressViewModel
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalsViewModel
import io.github.tobinstultiens.setsmith.feature.progress.records.RecordsViewModel
import io.github.tobinstultiens.setsmith.feature.progress.statistics.StatisticsViewModel
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import java.time.Clock

/**
 * The progress screen of [key] on the given fakes, for the flow tests. The ViewModels are kept by the navigation
 * entry with their saved state, so they survive a recreation of the activity as the real ones do. [recordsInitial]
 * is saved state the records tab starts with (a date range).
 */
@Composable
internal fun ProgressUnderTest(
    key: ProgressKey,
    onGoToDay: (String) -> Unit,
    onBack: () -> Unit,
    settings: SettingsRepository,
    exercises: ExerciseRepository,
    categories: CategoryRepository,
    goals: GoalRepository,
    clock: Clock,
    recordsInitial: Map<String, Any?> = emptyMap(),
) {
    ProgressRoute(
        key = key,
        onGoToDay = onGoToDay,
        onBack = onBack,
        viewModel = viewModel { ProgressViewModel(key, createSavedStateHandle(), exercises, categories) },
        recordsViewModel = {
            viewModel {
                val saved = createSavedStateHandle()
                for ((name, value) in recordsInitial) if (saved.get<Any?>(name) == null) saved[name] = value
                RecordsViewModel(key, saved, settings, exercises)
            }
        },
        statisticsViewModel = {
            viewModel { StatisticsViewModel(key, createSavedStateHandle(), settings, exercises, clock) }
        },
        goalsViewModel = {
            viewModel { GoalsViewModel(key.exerciseId, createSavedStateHandle(), goals, exercises, settings, clock) }
        },
        recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId, exercises, settings) } },
    )
}

/** The tab of the progress screen titled [title] (a tab of the row, not any text with the same words). */
internal fun isTab(title: String): SemanticsMatcher =
    SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText(title)

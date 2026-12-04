package io.github.tobinstultiens.setsmith.feature.settings

import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.SetCategoryOrderUseCase

/** A [SettingsViewModel] on fakes, with the fakes kept so a test can write and read the settings like other screens. */
internal class SettingsFixture(
    val settings: FakeSettingsRepository = FakeSettingsRepository(),
    val workouts: FakeWorkoutRepository = FakeWorkoutRepository(),
    val categories: FakeCategoryRepository = FakeCategoryRepository(),
) {
    fun viewModel() =
        SettingsViewModel(settings, workouts.rebuildRecords(), SetCategoryOrderUseCase(categories, settings))
}

package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
import java.time.LocalDate

/** The names of the categories a new installation has, with their order: they decide how the chips wrap. */
internal val DEFAULT_CATEGORY_NAMES =
    listOf("Abs", "Back", "Biceps", "Cardio", "Chest", "Legs", "Shoulders", "Triceps")

/**
 * The exercise editor on fakes, shown through its route so the ViewModel and its saved state take part; the
 * [restoration] tester emulates a rotation. The exercise 1 ("Barbell Squat", weight and reps) has two logged sets.
 */
internal class ExerciseEditorHarness(
    private val composeRule: ComposeContentTestRule,
    categoryNames: List<String> = DEFAULT_CATEGORY_NAMES,
    unitSystem: UnitSystem = UnitSystem.METRIC,
) {
    val categories =
        FakeCategoryRepository(categoryNames.mapIndexed { i, name -> Category(i + 1L, name, 0xFF6D4C41.toInt(), i) })
    val settings =
        FakeSettingsRepository(
            initialUnitSystem = unitSystem,
            initialCategoryOrder = CategoryOrder.MANUAL,
            initialLastRestSeconds = 120,
        )
    val squat = Exercise(id = 1, name = "Barbell Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    val exercises =
        FakeExerciseRepository(
            initial = listOf(squat),
            initialSets =
                listOf(
                    WorkoutSet(id = 1, exerciseId = 1, date = LocalDate.of(2026, 1, 15), weightKg = 100.0, reps = 5),
                    WorkoutSet(id = 2, exerciseId = 1, date = LocalDate.of(2026, 1, 16), weightKg = 90.0, reps = 6),
                ),
        )
    val restoration = StateRestorationTester(composeRule)
    var finished = false

    fun show(key: ExerciseEditorKey = ExerciseEditorKey()) {
        val viewModel =
            ExerciseEditorViewModel(
                key = key,
                exercises = exercises,
                orderedCategories = ObserveCategoriesInOrderUseCase(categories, settings),
                settings = settings,
                saveExercise = SaveExerciseUseCase(exercises, categories, settings, FakeGoalRepository(exercises)),
                saveCategory = SaveCategoryUseCase(categories),
                savedState = SavedStateHandle(),
            )
        restoration.setContent {
            SetsmithTheme { ExerciseEditorRoute(viewModel, onBack = { finished = true }) }
        }
    }

    fun nameField() = composeRule.onNode(hasSetTextAction() and hasText("Name"))
}

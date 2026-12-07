package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.RelativeDay
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun HomeScreenPreview() {
    val date = LocalDate.of(2026, 12, 2)
    SetsmithTheme {
        HomeScreen(
            state =
                HomeUiState(
                    date = LocalDate.of(2026, 12, 2),
                    relativeDay = RelativeDay.TODAY,
                    isLoading = false,
                    workoutComment = "Short on time, skipped the accessories.",
                    exercises =
                        listOf(
                            HomeExerciseUi(
                                exerciseId = 1,
                                name = "Bench Press",
                                type = ExerciseType.WEIGHT_AND_REPS,
                                categoryName = "Chest",
                                categoryColor = 0xFFD32F2F.toInt(),
                                sets =
                                    listOf(
                                        NumberedSet(
                                            1,
                                            WorkoutSet(id = 1, exerciseId = 1, date = date, weightKg = 80.0, reps = 8),
                                        ),
                                        NumberedSet(
                                            2,
                                            WorkoutSet(id = 2, exerciseId = 1, date = date, weightKg = 82.5, reps = 6),
                                        ),
                                    ),
                            ),
                        ),
                ),
            onPreviousDayClick = {},
            onNextDayClick = {},
            onTodayClick = {},
            onCalendarClick = {},
            onAddExerciseClick = {},
            onExerciseClick = {},
            onDrawerItemClick = {},
        )
    }
}

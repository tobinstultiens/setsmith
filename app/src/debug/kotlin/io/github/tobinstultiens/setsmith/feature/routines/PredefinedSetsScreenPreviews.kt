package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.PlanSummary
import io.github.tobinstultiens.setsmith.core.domain.calc.RepRangeEntry
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun PredefinedSetsScreenPreview() {
    SetsmithTheme {
        PredefinedSetsScreen(
            state =
                PredefinedSetsUiState(
                    isLoading = false,
                    exerciseName = "Flat Barbell Bench Press",
                    weightIncrement = 2.5,
                    sets =
                        listOf(
                            PredefinedSet(1, 1, 0, PredefinedSetValues(weightKg = 60.0, reps = 10)),
                            PredefinedSet(2, 1, 1, PredefinedSetValues(reps = 5)),
                            PredefinedSet(3, 1, 2, PredefinedSetValues.Blank),
                        ),
                    entry = PredefinedSetEntryUi(reps = 5),
                    selectedId = 2,
                    routineName = "Upper Lower",
                    dayName = "Upper",
                    range = RepRangeEntry(8, 12),
                    effort = Effort.of(8),
                    showEffort = true,
                    dropOptions = listOf(70, 50, 30),
                    summaries =
                        listOf(
                            PlanSummary(PredefinedSetValues(weightKg = 60.0, reps = 10), null, null, emptyList()),
                            PlanSummary(PredefinedSetValues(reps = 8), RepRange.of(8, 12), Effort.of(8), listOf(50)),
                            PlanSummary(PredefinedSetValues.Blank, null, null, emptyList()),
                        ),
                ),
            actions = PredefinedSetsActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun PredefinedSetsScreenRunPreview() {
    SetsmithTheme {
        PredefinedSetsScreen(
            state =
                PredefinedSetsUiState(
                    isLoading = false,
                    exerciseName = "Running",
                    type = ExerciseType.DISTANCE_AND_TIME,
                    entry = PredefinedSetEntryUi(distance = 5.0, distanceUnit = DistanceUnit.KILOMETRES),
                ),
            actions = PredefinedSetsActions(),
        )
    }
}

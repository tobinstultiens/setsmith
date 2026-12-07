package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryAge
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDateTime

@PreviewLightDark
@Composable
private fun BodyTrackerScreenPreview() {
    SetsmithTheme {
        BodyTrackerScreen(
            state =
                BodyTrackerScreenState(
                    track =
                        BodyTrackerUiState(
                            isLoading = false,
                            measurements =
                                listOf(
                                    TrackedMeasurementRow(
                                        1,
                                        "Body Weight",
                                        ShownUnit(MeasurementUnit.KILOGRAMS),
                                        EntryRow(1, 81.4, LocalDateTime.of(2026, 12, 2, 7, 30), ""),
                                        EntryAge.Days(3),
                                        EntryChange(ValueDirection.DOWN, 0.5, GoalEffect.TOWARDS),
                                    ),
                                    TrackedMeasurementRow(2, "Body Fat", ShownUnit(MeasurementUnit.PERCENT), null),
                                ),
                        ),
                ),
            tab = BodyTab.Track,
            actions = BodyTrackerActions(),
        )
    }
}

package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate
import java.time.LocalDateTime

@PreviewLightDark
@Composable
private fun BodyHistoryScreenPreview() {
    val weight = ShownUnit(MeasurementUnit.KILOGRAMS)
    SetsmithTheme {
        BodyHistoryScreen(
            state =
                BodyHistoryUiState(
                    isLoading = false,
                    filters =
                        listOf(
                            HistoryFilterOption(1, "Body Weight", true),
                            HistoryFilterOption(2, "Waist", true),
                        ),
                    days =
                        listOf(
                            HistoryDay(
                                LocalDate.of(2026, 12, 2),
                                listOf(
                                    HistoryRow(
                                        3,
                                        1,
                                        "Body Weight",
                                        weight,
                                        81.5,
                                        LocalDateTime.of(2026, 12, 2, 7, 30),
                                        "After a run",
                                        EntryChange(ValueDirection.DOWN, 0.5, GoalEffect.TOWARDS),
                                    ),
                                    HistoryRow(
                                        4,
                                        2,
                                        "Waist",
                                        ShownUnit(MeasurementUnit.CENTIMETRES),
                                        86.0,
                                        LocalDateTime.of(2026, 12, 2, 7, 35),
                                        "",
                                        EntryChange(null, 0.0, GoalEffect.NEUTRAL),
                                    ),
                                ),
                            ),
                        ),
                ),
            actions = BodyHistoryActions(),
        )
    }
}

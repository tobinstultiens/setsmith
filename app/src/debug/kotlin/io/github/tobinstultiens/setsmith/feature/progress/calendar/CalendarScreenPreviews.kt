package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate
import java.time.YearMonth

@PreviewLightDark
@Composable
private fun CalendarScreenPreview() {
    val today = LocalDate.of(2026, 12, 2)
    SetsmithTheme {
        CalendarScreen(
            state =
                CalendarUiState(
                    isPicker = false,
                    month = YearMonth.of(2026, 12),
                    today = today,
                    selectedDate = today,
                    isLoading = false,
                    workoutCount = 2,
                    dots =
                        mapOf(
                            today to
                                DayDotsUi(
                                    listOf(0xFFE53935.toInt(), 0xFF1E88E5.toInt()),
                                    0,
                                    listOf("Chest", "Back"),
                                ),
                            today.minusDays(3) to DayDotsUi(listOf(0xFF6D4C41.toInt()), 0, listOf("Legs")),
                        ),
                    panel =
                        DayPanelUi(
                            date = today,
                            exercises = emptyList(),
                            comment = "Short on time.",
                            categoryNames = listOf("Chest", "Back"),
                        ),
                ),
            actions = CalendarActions(),
        )
    }
}

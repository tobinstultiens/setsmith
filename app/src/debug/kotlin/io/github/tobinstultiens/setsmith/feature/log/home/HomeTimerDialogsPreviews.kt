package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.shared.LocalClock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@PreviewLightDark
@Composable
private fun WorkoutTimeEntryDialogPreview() {
    val date = LocalDate.of(2026, 12, 1)
    val start = TimePoint(Instant.parse("2026-12-01T22:40:00Z"), ZoneOffset.ofHours(1))
    SetsmithTheme {
        CompositionLocalProvider(
            LocalClock provides Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneOffset.UTC),
        ) {
            WorkoutTimeEntryDialog(
                WorkoutTimeEntryUi(
                    date = date,
                    startDate = date,
                    start = LocalTime.of(23, 40),
                    end = LocalTime.of(0, 55),
                    stored = WorkoutTime(date, start),
                    endsNextDay = true,
                    duration = Duration.ofMinutes(75),
                ),
                HomeTimerEntryActions(),
            )
        }
    }
}

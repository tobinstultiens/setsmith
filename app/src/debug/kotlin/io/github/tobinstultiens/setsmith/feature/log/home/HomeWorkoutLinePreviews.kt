package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@PreviewLightDark
@Composable
private fun WorkoutLinePreview() {
    val date = LocalDate.of(2026, 12, 2)
    val start = TimePoint(Instant.parse("2026-12-02T17:05:00Z"), ZoneOffset.UTC)
    val end = TimePoint(Instant.parse("2026-12-02T17:57:00Z"), ZoneOffset.UTC)
    SetsmithTheme {
        Column {
            WorkoutLine(WorkoutTime(date, start, end), "Good session, slept well", {}, {})
            WorkoutLine(WorkoutTime(date, start, end), null, {}, {})
            WorkoutLine(null, "Good session, slept well", {}, {})
        }
    }
}

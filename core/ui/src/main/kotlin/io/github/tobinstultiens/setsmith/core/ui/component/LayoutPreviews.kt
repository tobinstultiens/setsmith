package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.format.RangeFormats
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnFormatter
import io.github.tobinstultiens.setsmith.core.ui.format.SetValueFormat
import io.github.tobinstultiens.setsmith.core.ui.format.UnitLabels
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.util.Locale

/*
 * The only place the new layout is assembled in this change: a home-style day of exercise blocks and the Track tab,
 * so the look can be judged against the mock-ups in docs/design/ui-rework/ (Main and Track). No screen uses it.
 */

private val PreviewLabels = UnitLabels("kg", "lb", "m", "km", "mi", "ft", "reps")
private val PreviewFormatter =
    SetColumnFormatter(
        SetValueFormat(UnitSystem.METRIC, Locale.US, PreviewLabels),
        blank = "–",
        ranges = RangeFormats("%1\$d–%2\$d", "%1\$d to %2\$d"),
    )
private val PreviewWidths = SetColumnWidths.of(SetColumns.kindsOf(ExerciseType.WEIGHT_AND_REPS))
private val PreviewDate = LocalDate.of(2026, 12, 4)

private val Red = Color(0xFFE53935)
private val Blue = Color(0xFF1E88E5)
private val Brown = Color(0xFF6D4C41)

private fun previewColumns(
    weight: Double,
    reps: Int,
) = PreviewFormatter.format(
    SetColumns.of(
        WorkoutSet(exerciseId = 1, date = PreviewDate, weightKg = weight, reps = reps),
        ExerciseType.WEIGHT_AND_REPS,
    ),
)

@Composable
private fun DenseSets(
    sets: List<Pair<Double, Int>>,
    records: Set<Int> = emptySet(),
    commented: Set<Int> = emptySet(),
) {
    sets.forEachIndexed { index, (weight, reps) ->
        SetColumnsRow(
            texts = previewColumns(weight, reps),
            widths = PreviewWidths,
            height = SetColumnsHeight.Dense,
            comment = "Felt heavy".takeIf { index in commented },
            isPersonalRecord = index in records,
        )
    }
}

@PreviewLightDark
@Composable
private fun HomeDayPreview() {
    SetsmithTheme {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(Spacing.Md),
            verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            ExerciseBlock(name = "Barbell Bench Press", categoryColor = Red, trailingText = "2/4", onClick = {}) {
                DenseSets(
                    listOf(60.0 to 8, 62.5 to 8, 65.0 to 6, 67.5 to 5),
                    records = setOf(1, 2, 3),
                    commented = setOf(3),
                )
            }
            ExerciseBlock(name = "Barbell Row", categoryColor = Blue, onClick = {}) {
                DenseSets(listOf(50.0 to 10, 55.0 to 8, 57.5 to 8, 60.0 to 6), records = setOf(0, 2, 3))
            }
            ExerciseBlock(name = "Barbell Squat", categoryColor = Brown, supersetColor = Blue, onClick = {}) {
                DenseSets(listOf(80.0 to 8, 90.0 to 6, 95.0 to 5, 100.0 to 3))
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun TrackLayoutPreview() {
    SetsmithTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column {
                OneLineTopBar(
                    title = "Barbell Bench Press",
                    navigationIcon = { IconButton(onClick = {}) { Icon(SetsmithIcons.ArrowBack, "Back") } },
                    onTitleClick = {},
                    actions =
                        listOf(
                            TopBarAction(SetsmithIcons.Timer, "Rest timer") {},
                            TopBarAction(SetsmithIcons.Trophy, "Records") {},
                            TopBarAction(SetsmithIcons.Notes, "Notes") {},
                        ),
                    overflow = { IconButton(onClick = {}) { Icon(SetsmithIcons.MoreVert, "Calculators") } },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LargeNumberStepper(value = 67.5, onValueChange = {}, increment = 2.5, label = "Weight (kg)")
                LargeNumberStepper(value = 5.0, onValueChange = {}, increment = 1.0, label = "Reps")
                PrimaryActionRow(
                    first = PrimaryAction("Save", {}),
                    second = PrimaryAction("Clear", {}, PrimaryActionStyle.Tonal),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                listOf(60.0 to 8, 62.5 to 8, 65.0 to 6, 67.5 to 5).forEachIndexed { index, (weight, reps) ->
                    SetColumnsRow(
                        texts = previewColumns(weight, reps),
                        widths = PreviewWidths,
                        number = index + 1,
                        comment = "Paused rep".takeIf { index == 3 },
                        isPersonalRecord = index > 0,
                        isSelected = index == 1,
                        onClick = {},
                        onCommentClick = {},
                        onRecordClick = {},
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Text(
                    text = "Tap a set to change it. Press and hold to reorder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.Lg),
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun SetColumnsPreview() {
    SetsmithTheme {
        Surface {
            Column {
                for (type in ExerciseType.entries) {
                    val set =
                        WorkoutSet(
                            exerciseId = 1,
                            date = PreviewDate,
                            weightKg = 80.0,
                            reps = 8,
                            distanceMetres = 5000.0,
                            distanceUnit = DistanceUnit.KILOMETRES,
                            durationSeconds = 1500,
                        )
                    SetColumnsRow(
                        texts = PreviewFormatter.format(SetColumns.of(set, type)),
                        widths = SetColumnWidths.of(SetColumns.kindsOf(type)),
                        number = 1,
                        onClick = {},
                        onCommentClick = {},
                    )
                }
            }
        }
    }
}

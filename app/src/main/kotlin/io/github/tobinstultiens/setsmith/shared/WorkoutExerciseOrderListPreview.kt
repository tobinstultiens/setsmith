package io.github.tobinstultiens.setsmith.shared

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCount
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun WorkoutExerciseOrderListPreview() {
    val arms = SupersetLabel(1, "Arms", CategoryRules.palette[4], listOf(2, 3))
    val count = { completed: Int, total: Int -> SetCount.CompletedOfTotal(CompletionProgress(completed, total)) }
    SetsmithTheme {
        Surface {
            WorkoutExerciseOrderList(
                exercises =
                    listOf(
                        WorkoutExerciseOrderItem(1, "Barbell Squat", count(3, 3)),
                        WorkoutExerciseOrderItem(2, "Barbell Curl", count(1, 3), true, superset = arms),
                        WorkoutExerciseOrderItem(3, "Triceps Pushdown", count(0, 2), superset = arms),
                        WorkoutExerciseOrderItem(4, "Barbell Row", SetCount.Total(2)),
                    ),
                onReorder = {},
                onMove = { _, _ -> },
                onClick = {},
            )
        }
    }
}

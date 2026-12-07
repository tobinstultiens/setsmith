package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/** What the Track tab layout tests record from the screen's callbacks. */
class TrackCalls {
    val saves = mutableListOf<String>()
    val reorders = mutableListOf<List<Long>>()
    val moves = mutableListOf<Pair<Long, Int>>()
    val taps = mutableListOf<Long>()
    val efforts = mutableListOf<Effort?>()
    val drops = mutableListOf<String>()
    val weights = mutableListOf<Double>()
}

/** A [TrainingUiState] for the Track tab of an exercise of [type], with the given [sets]. */
fun trackState(
    type: ExerciseType,
    sets: List<WorkoutSet> = emptyList(),
    selectedSetId: Long? = null,
    markSetsComplete: Boolean = false,
    canSave: Boolean = true,
    showEffort: Boolean = true,
    effort: Effort? = null,
    drop: DropUi = DropUi(isAvailable = type.hasWeight, canDrop = sets.isNotEmpty()),
) = TrainingUiState(
    isLoading = false,
    exerciseName = "Test exercise",
    exerciseType = type,
    unitSystem = UnitSystem.METRIC,
    weightIncrement = 2.5,
    weight = 67.5,
    reps = 5,
    distance = 5.0,
    durationSeconds = 1500,
    canSave = canSave,
    sets = DropChains.numbered(sets),
    selectedSetId = selectedSetId,
    markSetsComplete = markSetsComplete,
    showEffort = showEffort,
    effort = effort,
    drop = drop,
)

/** [count] weight and reps sets, ids 1 to [count], on one day. */
fun benchSets(
    count: Int,
    transform: (index: Int, WorkoutSet) -> WorkoutSet = { _, set -> set },
): List<WorkoutSet> =
    (1..count).map { n ->
        transform(
            n - 1,
            WorkoutSet(
                id = n.toLong(),
                exerciseId = 1,
                date = LocalDate.of(2026, 12, 4),
                weightKg = 55.0 + 2.5 * n,
                reps = 10 - n,
            ),
        )
    }

/** The training screen on its Track tab, drawn from [state], with every callback recorded in [calls]. */
@Composable
fun TrackTabScreen(
    state: TrainingUiState,
    calls: TrackCalls = TrackCalls(),
) {
    TrainingScreen(
        state = state,
        onBackClick = {},
        onWeightChange = { calls.weights += it },
        onRepsChange = {},
        onDistanceChange = {},
        onDistanceUnitChange = {},
        onDurationChange = {},
        onSaveClick = { calls.saves += "save" },
        onClearClick = { calls.saves += "clear" },
        onUpdateClick = { calls.saves += "update" },
        onDeleteClick = { calls.saves += "delete" },
        onDeleteConfirm = {},
        onDeleteDismiss = {},
        onSetClick = { calls.taps += it },
        onEffortSelect = { calls.efforts += it },
        onCommentClick = {},
        onCommentChange = {},
        onCommentSave = {},
        onCommentDelete = {},
        onCommentDismiss = {},
        historyTab = {},
        reordering =
            TrainingReorderActions(
                onSetsReorder = { calls.reorders += it },
                onSetMove = { id, by -> calls.moves += id to by },
            ),
        drops =
            TrainingDropActions(
                onDropClick = { calls.drops += "drop" },
                onDismiss = { calls.drops += "dismiss" },
                onStepSelect = { calls.drops += "step $it" },
                onNotADrop = { calls.drops += "not a drop" },
            ),
    )
}

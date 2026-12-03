package io.github.tobinstultiens.setsmith.feature.data.history

import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryDeletionRules
import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryRangeProblem
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import java.time.Instant
import java.time.LocalDate

/** The three things that can be deleted (DAT-04). */
enum class HistoryChoice { ALL, RANGE, EXERCISE }

/**
 * The second step, open: the user is asked to confirm deleting [scope] with exactly the [counts] shown in it. With
 * [needsTypedWord] the delete button works only once the word shown on the screen is typed.
 */
data class HistoryConfirmation(
    val scope: HistoryScope,
    val counts: HistoryCounts,
) {
    val needsTypedWord: Boolean get() = HistoryDeletionRules.needsTypedWord(scope)
}

/** What the last confirmed delete did; shown until the choice changes. */
sealed interface DeleteHistoryResult {
    /** Exactly [removed] was deleted and the personal records were recalculated. */
    data class Deleted(
        val removed: HistoryCounts,
    ) : DeleteHistoryResult

    /** Nothing was deleted: the history no longer held what was confirmed; the counts shown are new. */
    data object Changed : DeleteHistoryResult
}

/** What the screen can say about automatic backups (DAT-02) without any extra work. */
data class AutomaticBackupInfo(
    val isOn: Boolean = false,
    val lastSuccessAt: Instant? = null,
)

/**
 * What the delete history screen shows.
 *
 * [scope] is what the current choice would delete, or null while it is incomplete (no choice, a range with a
 * problem, no exercise); [counts] is what deleting it removes now, or null while it is being counted. [confirmation]
 * is the open second step with the numbers it showed, and [typedWord] what the user typed into it.
 */
data class DeleteHistoryUiState(
    val choice: HistoryChoice? = null,
    val rangeStart: LocalDate? = null,
    val rangeEnd: LocalDate? = null,
    val exerciseId: Long? = null,
    val exerciseName: String? = null,
    val scope: HistoryScope? = null,
    val counts: HistoryCounts? = null,
    val confirmation: HistoryConfirmation? = null,
    val typedWord: String = "",
    val isDeleting: Boolean = false,
    val result: DeleteHistoryResult? = null,
    val automaticBackup: AutomaticBackupInfo = AutomaticBackupInfo(),
) {
    /** Why the range cannot be deleted yet; only while the range is chosen. */
    val rangeProblem: HistoryRangeProblem?
        get() = if (choice == HistoryChoice.RANGE) HistoryDeletionRules.rangeProblem(rangeStart, rangeEnd) else null

    /** True when the first step can be taken: there is something to delete and nothing else is going on. */
    val canDelete: Boolean
        get() = scope != null && counts != null && !counts.isEmpty && confirmation == null && !isDeleting
}

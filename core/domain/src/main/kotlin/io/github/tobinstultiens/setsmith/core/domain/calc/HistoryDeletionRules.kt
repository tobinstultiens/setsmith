package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import java.time.LocalDate
import java.util.Locale

/**
 * What a bulk delete of workout history (DAT-04) covers, as plain filters the storage can apply in one query each.
 *
 * - A set is covered if its exercise is [exerciseId] (any exercise when null) and its date lies from [from] to [to],
 *   both included (no limit on a side that is null).
 * - A covered set is deleted if it is done, and so is every drop of a deleted set (a chain goes whole, also a planned
 *   drop under a set made done) ([deletedSets]). Planned sets stay (EFF-01): they are no history, but a plan that
 *   exists only in its day's workout, removed there with "Remove planned sets". So a range that holds only planned
 *   sets holds nothing to delete.
 * - A workout comment is covered if [includesWorkoutComments] and its date lies in the same dates, whether or not
 *   that day has sets. Deleting one exercise's history never deletes a workout comment, also not of a day that is
 *   left without sets.
 * - A workout time (LOG-10) is covered exactly like a workout comment (the same flag and dates): deleting all history
 *   or a range removes the times of those days, running or not; deleting one exercise's history keeps every time.
 * - Nothing else is ever covered: exercises, categories, routines, body tracker, settings and goals stay.
 * - The personal record marks of [marksToRebuild] are rebuilt afterwards (null means every exercise).
 *
 * [counts] is the reference for what the storage counts; the Room queries are tested to agree with it.
 */
data class HistoryCoverage(
    val from: LocalDate?,
    val to: LocalDate?,
    val exerciseId: Long?,
    val includesWorkoutComments: Boolean,
) {
    /** The exercise whose record marks change, or null if they are rebuilt for every exercise. */
    val marksToRebuild: Long? get() = exerciseId

    fun coversDate(date: LocalDate): Boolean = (from == null || date >= from) && (to == null || date <= to)

    fun coversSet(set: WorkoutSet): Boolean =
        (exerciseId == null || set.exerciseId == exerciseId) && coversDate(set.date)

    fun coversWorkoutComment(comment: WorkoutComment): Boolean = includesWorkoutComments && coversDate(comment.date)

    fun coversWorkoutTime(time: WorkoutTime): Boolean = includesWorkoutComments && coversDate(time.date)

    /**
     * The sets of [sets] (all that is stored) a delete removes: the covered done sets, and every drop of a covered
     * done set that is not a drop itself, planned or not. Planned sets otherwise stay.
     */
    fun deletedSets(sets: List<WorkoutSet>): List<WorkoutSet> = sets.filter(deletes(sets))

    /** Whether a delete removes a set of [sets] (all that is stored), as [deletedSets] says. */
    fun deletes(sets: List<WorkoutSet>): (WorkoutSet) -> Boolean {
        val doneHeads = sets.filter { coversSet(it) && !it.isPlanned && !it.isDrop }.mapTo(HashSet()) { it.id }
        return { set -> coversSet(set) && (!set.isPlanned || (set.isDrop && set.parentSetId in doneHeads)) }
    }

    /**
     * What deleting the covered part of [sets], [comments] and [times] (all that is stored) removes. The sets are
     * counted as sets are counted everywhere ([SetCounting.count]: done sets, a set with its drops once); the sets with
     * a comment are every deleted set that has one, also a planned drop that goes with its done set (EFF-04); a day is
     * emptied if the delete leaves it without any set, so a day that keeps its planned sets is not.
     */
    fun counts(
        sets: List<WorkoutSet>,
        comments: List<WorkoutComment>,
        times: List<WorkoutTime> = emptyList(),
    ): HistoryCounts {
        val (deleted, kept) = sets.partition(deletes(sets))
        val keptDays = kept.mapTo(mutableSetOf()) { it.date }
        return HistoryCounts(
            sets = SetCounting.count(deleted),
            setsWithComments = deleted.count { it.comment.isNotEmpty() },
            emptiedDays = deleted.mapTo(mutableSetOf()) { it.date }.count { it !in keptDays },
            workoutComments = comments.count(::coversWorkoutComment),
            workoutTimes = times.count(::coversWorkoutTime),
        )
    }

    companion object {
        fun of(scope: HistoryScope): HistoryCoverage =
            when (scope) {
                HistoryScope.All -> {
                    HistoryCoverage(from = null, to = null, exerciseId = null, includesWorkoutComments = true)
                }

                is HistoryScope.DateRange -> {
                    HistoryCoverage(
                        from = scope.start,
                        to = scope.end,
                        exerciseId = null,
                        includesWorkoutComments = true,
                    )
                }

                is HistoryScope.OneExercise -> {
                    HistoryCoverage(
                        from = null,
                        to = null,
                        exerciseId = scope.exerciseId,
                        includesWorkoutComments = false,
                    )
                }
            }
    }
}

/** Why a date range for deleting history cannot be used yet. */
enum class HistoryRangeProblem {
    MISSING_START,
    MISSING_END,
    END_BEFORE_START,
}

/** The rules of the screen that deletes workout history (DAT-04), apart from what each choice covers. */
object HistoryDeletionRules {
    /**
     * The problem with a range from [start] to [end], or null if it can be deleted. Both ends are required and both
     * are included; a range of one day (start equal to end) is valid.
     */
    fun rangeProblem(
        start: LocalDate?,
        end: LocalDate?,
    ): HistoryRangeProblem? =
        when {
            start == null -> HistoryRangeProblem.MISSING_START
            end == null -> HistoryRangeProblem.MISSING_END
            end < start -> HistoryRangeProblem.END_BEFORE_START
            else -> null
        }

    /** The scope of the range from [start] to [end], or null if [rangeProblem] finds a problem with it. */
    fun rangeScope(
        start: LocalDate?,
        end: LocalDate?,
    ): HistoryScope.DateRange? =
        if (start != null && end != null &&
            rangeProblem(start, end) == null
        ) {
            HistoryScope.DateRange(start, end)
        } else {
            null
        }

    /**
     * Whether confirming the delete of [scope] needs the user to type a word shown on the screen, on top of a
     * second step: only for deleting all workout history.
     */
    fun needsTypedWord(scope: HistoryScope): Boolean = scope is HistoryScope.All

    /**
     * Whether [typed] is the confirmation [word]. Surrounding spaces and letter case do not matter (a keyboard may
     * capitalise the first letter); anything else must be the word itself.
     */
    fun isWordTyped(
        typed: String,
        word: String,
    ): Boolean = word.isNotBlank() && typed.trim().lowercase(Locale.ROOT) == word.trim().lowercase(Locale.ROOT)
}

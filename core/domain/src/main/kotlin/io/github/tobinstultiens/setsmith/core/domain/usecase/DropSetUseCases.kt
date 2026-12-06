package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeight
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeightRule
import io.github.tobinstultiens.setsmith.core.domain.calc.SetChain
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.AddDropResult
import io.github.tobinstultiens.setsmith.core.domain.model.DropAmount
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

/** The drop weight rule of [exercise] under the app's current unit system and weight increment ([DropWeight.ruleFor]). */
internal suspend fun SettingsRepository.dropWeightRule(exercise: Exercise): DropWeightRule {
    val appSystem = unitSystem.first()
    val unit = WeightUnitRules.resolve(exercise.weightUnit, appSystem)
    return DropWeight.ruleFor(exercise, appSystem, weightIncrement(unit).first())
}

/**
 * Adds a drop under a set (EFF-01; the screen is EFF-03): of [exercise], with the weight [amount] gives (a percentage
 * of the set's weight by the drop weight rule, [DropWeight], or a typed weight), the [values]' other fields and an
 * optional [effort][invoke]. The drop is stored directly after the set's last drop in one transaction
 * ([WorkoutRepository.addDrop]); a drop holds no record, so the marks stay. Like any saved set it is then handed to
 * [automation] (the rest timer restarts, LOG-10/TLS-01).
 *
 * Refused: a set that is gone, of another exercise or a drop itself ([AddDropResult.NoParent]); a planned set
 * ([AddDropResult.ParentPlanned]); values the exercise does not allow ([AddDropResult.Invalid]).
 */
class AddDropUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val settings: SettingsRepository,
        private val automation: SetAutomation,
    ) {
        suspend operator fun invoke(
            exercise: Exercise,
            parentSetId: Long,
            amount: DropAmount,
            values: SetValues,
            effort: Effort? = null,
        ): AddDropResult {
            val parent = workouts.getSet(parentSetId)
            if (parent == null || parent.exerciseId != exercise.id || parent.isDrop) return AddDropResult.NoParent
            if (parent.isPlanned) return AddDropResult.ParentPlanned
            val weightKg =
                when (amount) {
                    is DropAmount.Percent -> {
                        settings
                            .dropWeightRule(
                                exercise,
                            ).kilograms(parent.weightKg, amount.percent)
                    }

                    is DropAmount.Weight -> {
                        amount.kilograms
                    }
                }
            val stored = values.copy(weightKg = weightKg).forType(exercise.type)
            val drop =
                WorkoutSet(
                    exerciseId = exercise.id,
                    date = parent.date,
                    weightKg = stored.weightKg,
                    reps = stored.reps,
                    distanceMetres = stored.distanceMetres,
                    distanceUnit = stored.distanceUnit,
                    durationSeconds = stored.durationSeconds,
                    setType = SetType.DROP,
                    parentSetId = parent.id,
                    effort = effort,
                    dropPercent = (amount as? DropAmount.Percent)?.percent,
                )
            SetValidation.validate(exercise.type, drop)?.let { return AddDropResult.Invalid(it) }
            val added = workouts.addDrop(parent.id, drop) ?: return AddDropResult.NoParent
            automation.afterSave(added, SetOrigin.LOGGED)
            return AddDropResult.Added(added)
        }
    }

/**
 * A day's sets of one exercise as chains (EFF-01): each set with its drops in the order they were added, in chain
 * order ([DropChains.chains] of [DropChains.ordered]); planned sets included, as they are part of the day.
 */
class ObserveSetChainsUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
    ) {
        operator fun invoke(
            date: LocalDate,
            exerciseId: Long,
        ): Flow<List<SetChain>> =
            workouts.observeSetsOn(date, exerciseId).map { DropChains.chains(DropChains.ordered(it)) }
    }

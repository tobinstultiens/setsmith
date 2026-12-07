package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * A kind of equipment an exercise can be done with (EQP-01). An exercise has a set of them ([Exercise.equipment]):
 * none, one or several, as the farmer's walk can be done with dumbbells or a kettlebell. An exercise with none counts
 * as "Other"; there is no stored "Other".
 *
 * A Smith machine counts as [MACHINE] and an EZ bar as [BARBELL]; a "weighted" bodyweight exercise is [BODYWEIGHT].
 * The order of the constants is the order the issue lists them in. What is stored for each is written out in
 * `:core:data` (`EquipmentCodes`), so renaming or reordering a constant does not change stored data.
 */
enum class Equipment {
    DUMBBELL,
    BARBELL,
    MACHINE,
    CABLE,
    BODYWEIGHT,
    KETTLEBELL,
}

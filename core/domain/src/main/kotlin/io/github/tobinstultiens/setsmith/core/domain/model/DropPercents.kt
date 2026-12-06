package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * The percentages of drop sets (EFF-01): each the share of the set's own weight a drop goes down to ("70%" of 60 kg is
 * a drop to 42 kg before rounding, `DropWeight`). Shared limits of [PlannedDrops] and [DropSteps].
 */
object DropPercents {
    const val MIN = 5
    const val MAX = 95

    /** The step of the percentages offered as drop steps. */
    const val STEP = 5

    /** Whether [percent] may be a drop's percentage: a whole number from [MIN] to [MAX]. */
    fun isValid(percent: Int): Boolean = percent in MIN..MAX

    /**
     * The stored form of a list of percentages: the numbers joined by commas, largest first ("70,50,30"). Plain text
     * so that a migration can write it and a backup carries it without anything new to read it.
     */
    fun code(percents: List<Int>): String = percents.joinToString(",")

    /** The numbers of a stored [code]; null when it is not a comma-separated list of whole numbers. */
    fun numbers(code: String): List<Int>? =
        if (code.isBlank()) {
            null
        } else {
            code.split(",").map { it.trim().toIntOrNull() ?: return null }
        }

    /** [percents] largest first, or null when one is out of range or one is there twice. */
    internal fun normalized(percents: List<Int>): List<Int>? =
        percents
            .takeIf { list -> list.all(::isValid) && list.distinct().size == list.size }
            ?.sortedDescending()
}

/**
 * The drops a routine planned for a set (EFF-01): an ordered list of percentages, largest first, each from
 * [DropPercents.MIN] to [DropPercents.MAX], none twice; empty ([None]) when no drop is planned. [of] is the only way to
 * make one, so a list outside these limits cannot exist.
 */
@JvmInline
value class PlannedDrops private constructor(
    val percents: List<Int>,
) {
    val isEmpty: Boolean get() = percents.isEmpty()

    /** The stored form ([DropPercents.code]); null when nothing is planned. */
    val code: String? get() = if (isEmpty) null else DropPercents.code(percents)

    override fun toString(): String = "PlannedDrops($percents)"

    companion object {
        val None = PlannedDrops(emptyList())

        /** [percents] sorted largest first, or null when one is out of range or one is there twice. */
        fun of(percents: List<Int>): PlannedDrops? = DropPercents.normalized(percents)?.let(::PlannedDrops)

        /** A stored [code]: what it lists, or [None] for no code or one that breaks the limits. */
        fun ofStored(code: String?): PlannedDrops = code?.let(DropPercents::numbers)?.let(::of) ?: None
    }
}

/**
 * The drop steps of the settings (EFF-01): the percentages the Drop pop-up offers and a routine's Drops row toggles.
 * One to [MAX_COUNT] values, each from [DropPercents.MIN] to [DropPercents.MAX] in steps of [DropPercents.STEP], none
 * twice, kept largest first. [of] is the only way to make one.
 */
@JvmInline
value class DropSteps private constructor(
    val percents: List<Int>,
) {
    /** The stored form ([DropPercents.code]). */
    val code: String get() = DropPercents.code(percents)

    override fun toString(): String = "DropSteps($percents)"

    companion object {
        const val MAX_COUNT = 5

        /** 70, 50 and 30 percent, until the user changes them. */
        val Default = DropSteps(listOf(70, 50, 30))

        /** Whether [percent] may be a step: from 5 to 95 in steps of 5. */
        fun isValidStep(percent: Int): Boolean = DropPercents.isValid(percent) && percent % DropPercents.STEP == 0

        /** [percents] sorted largest first, or null when they break a limit. */
        fun of(percents: List<Int>): DropSteps? =
            DropPercents
                .normalized(percents)
                ?.takeIf { it.size in 1..MAX_COUNT && it.all(::isValidStep) }
                ?.let(::DropSteps)

        /** A stored [code]: what it lists, or [Default] for no code or one that breaks the limits. */
        fun ofStored(code: String?): DropSteps = code?.let(DropPercents::numbers)?.let(::of) ?: Default
    }
}

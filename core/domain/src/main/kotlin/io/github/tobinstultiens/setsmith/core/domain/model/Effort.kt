package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * How hard a set was (EFF-01), on the RPE scale the owner chose: a whole number from [MIN] to [MAX], where 10 is
 * nothing left and 8 means two more reps were possible. "No effort" is a null [Effort], never a value of this type;
 * [of] is the only way to make one, so no other number can exist. Effort takes part in no calculation. A drop has no
 * effort of its own ([forSet]).
 */
@JvmInline
value class Effort private constructor(
    val value: Int,
) {
    override fun toString(): String = "Effort($value)"

    companion object {
        const val MIN = 6
        const val MAX = 10

        /** Every effort, lowest first: the five choices of the effort row. */
        val all: List<Effort> get() = (MIN..MAX).map(::Effort)

        /** Whether [value] is an effort. */
        fun isValid(value: Int): Boolean = value in MIN..MAX

        /** The effort [value], or null when it is not a whole number from [MIN] to [MAX]. */
        fun of(value: Int): Effort? = if (isValid(value)) Effort(value) else null

        /** A stored value: an effort, or null for no value or one that is not an effort. */
        fun ofStored(value: Int?): Effort? = value?.let(::of)

        /**
         * The effort a set of [setType] holds when it is given [effort]: none for a drop, which has no effort of its
         * own (the effort of the set it follows covers the chain), else [effort]. Every write of a set's effort and
         * every read of a stored one goes through this, so a drop never holds one, whatever it is given.
         */
        fun forSet(
            setType: SetType,
            effort: Effort?,
        ): Effort? = effort.takeIf { setType != SetType.DROP }
    }
}

/** What a write does to a set's effort (EFF-01): keep it, or set it ([forSet]: a drop's stays none). */
sealed interface EffortEdit {
    /** The set keeps the effort it has. */
    data object Keep : EffortEdit

    /** The set gets [effort]; null clears it. A drop gets none ([Effort.forSet]). */
    data class To(
        val effort: Effort?,
    ) : EffortEdit
}

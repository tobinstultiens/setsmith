package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Plate

/** How many plates of one weight go on each side of the bar, and the [color] they are drawn in. */
data class PlateCount(
    val weight: Double,
    val count: Int,
    val color: Int,
)

/** What the plate calculator (TLS-03) says for a target weight and a bar. Weights are numbers in the plates' unit. */
sealed interface PlateResult {
    /** The target is lighter than the bar alone, by [shortBy]: no plates. */
    data class BelowBar(
        val bar: Double,
        val shortBy: Double,
    ) : PlateResult

    /** The target is the bar alone: no plates. */
    data class BarOnly(
        val bar: Double,
    ) : PlateResult

    /**
     * Plates to load: [plates] on each side, heaviest first (which is also their order on the bar from the inside
     * out), [perSide] their weight on one side, [loaded] the bar with both sides. [remainder] is what is missing to
     * the target, zero when the target is made exactly; otherwise [loaded] is the closest loadable weight below the
     * target, and [plates] may be empty (the bar alone is the closest).
     */
    data class Loaded(
        val plates: List<PlateCount>,
        val perSide: Double,
        val loaded: Double,
        val remainder: Double,
    ) : PlateResult {
        val isExact: Boolean get() = remainder == 0.0

        /** The number of plates on one side. */
        val plateCount: Int get() = plates.sumOf { it.count }
    }
}

/**
 * The plate calculator (TLS-03): which plates go on each side of the bar for a target weight.
 *
 * All arithmetic is on whole hundredths of the unit (`PlateRules.hundredths`), so there is no floating-point error:
 * 0.25 + 1.25 is exactly 1.5. One side has to carry (target - bar) / 2; when that is not a whole number of
 * hundredths the target cannot be made and the half hundredth is part of the remainder.
 *
 * Among all ways to load a side within the available plates (half the quantity of each switched-on plate, rounded
 * down), the calculator takes the heaviest side weight that is at most the target's side; among the ways that reach
 * it, the one with the fewest plates; and among those, the one with the heaviest plates, compared heaviest first: for
 * 40 kg a side, 25 + 15 rather than 20 + 20 (both two plates), but 20 + 20 rather than 25 + 10 + 5 (fewer plates).
 * A greedy choice (always the heaviest plate that still fits) is not enough: with 25, 15 and 1 kg plates and 30 kg a
 * side, greedy loads a 25 and five 1s where two 15s do; with only 20 and 15 kg plates it finds nothing for 30 kg a
 * side; and limited quantities break it the same way. This is an exact search instead: a bounded "fewest coins" table
 * over the side weights up to the target, one plate weight after the other, in steps of the greatest common divisor
 * of the plate weights.
 */
object PlateCalculator {
    /** The heaviest target the calculator accepts, in the unit of the plates. */
    const val MAX_TARGET = 2000.0

    /**
     * The result for [target] on a bar of [bar] with [plates] (the plates of the target's unit; plates that are off
     * or of which fewer than two are owned are not used). Null when there is no target (zero or less): the screen
     * shows a hint instead.
     */
    fun calculate(
        target: Double,
        bar: Double,
        plates: List<Plate>,
    ): PlateResult? {
        val targetH = PlateRules.hundredths(target.coerceAtMost(MAX_TARGET))
        val barH = PlateRules.hundredths(bar.coerceAtLeast(0.0))
        return when {
            targetH <= 0L -> null
            targetH < barH -> PlateResult.BelowBar(bar = barH.toUnits(), shortBy = (barH - targetH).toUnits())
            targetH == barH -> PlateResult.BarOnly(bar = barH.toUnits())
            else -> load(targetH, barH, plates)
        }
    }

    private fun load(
        targetH: Long,
        barH: Long,
        plates: List<Plate>,
    ): PlateResult.Loaded {
        val usable = usablePlates(plates)
        val side = fewestPlates((targetH - barH) / 2, usable.map { it.weightH }, usable.map { it.perSide })
        val loadedPlates =
            usable.indices
                .filter { side.counts[it] > 0 }
                .map { PlateCount(usable[it].weightH.toUnits(), side.counts[it], usable[it].color) }
        val loadedH = barH + 2 * side.total
        return PlateResult.Loaded(
            plates = loadedPlates,
            perSide = side.total.toUnits(),
            loaded = loadedH.toUnits(),
            remainder = (targetH - loadedH).toUnits(),
        )
    }

    /** One usable plate weight: its weight in hundredths, how many one side can take, its colour. */
    private class Usable(
        val weightH: Long,
        val perSide: Int,
        val color: Int,
    )

    /**
     * The plates that can be used, heaviest first. Two stored plates of the same weight (which the rules do not allow,
     * but a hand-made backup could hold) count as one weight with their quantities added; the first one's colour is
     * used.
     */
    private fun usablePlates(plates: List<Plate>): List<Usable> =
        plates
            .filter { it.isEnabled && it.quantity > 0 && it.weight.isFinite() && PlateRules.hundredths(it.weight) > 0 }
            .groupBy { PlateRules.hundredths(it.weight) }
            .map { (weightH, same) -> Usable(weightH, same.sumOf { it.quantity } / 2, same.first().color) }
            .filter { it.perSide > 0 }
            .sortedByDescending { it.weightH }

    /** The side found by [fewestPlates]: its weight [total] and how many of each plate weight it uses. */
    internal class Side(
        val total: Long,
        val counts: IntArray,
    )

    /**
     * The heaviest side weight up to [target] that [weights] (heaviest first) can make with at most [limits] of each,
     * with the fewest plates, and among those the most of the heaviest plates. All numbers are whole hundredths.
     *
     * The table holds, for each plate weight and each side weight `s`, the fewest plates of that weight and the
     * lighter ones that make exactly `s`; it is filled from the lightest weight up, and for each weight the window of "how many of this one" is slid along every residue class, so the table
     * costs one pass per weight. Where several counts of a weight give the fewest plates, the largest count is kept,
     * which taken from the heaviest weight down gives the heaviest plates.
     */
    internal fun fewestPlates(
        target: Long,
        weights: List<Long>,
        limits: List<Int>,
    ): Side {
        val step = weights.fold(0L, ::gcd)
        val reachable = weights.indices.sumOf { weights[it] * limits[it] }
        if (target <= 0L || step == 0L) return Side(0L, IntArray(weights.size))
        val cap = (minOf(target, reachable) / step).toInt()
        val units = weights.map { (it / step).toInt() }
        var next = IntArray(cap + 1) { if (it == 0) 0 else UNREACHABLE }
        val chosen = arrayOfNulls<IntArray>(weights.size)
        for (index in weights.indices.reversed()) {
            val current = IntArray(cap + 1)
            val count = IntArray(cap + 1)
            fillWithWeight(next, current, count, units[index], limits[index])
            chosen[index] = count
            next = current
        }
        var total = cap
        while (total > 0 && next[total] >= UNREACHABLE) total--
        val counts = IntArray(weights.size)
        var left = total
        for (index in weights.indices) {
            counts[index] = checkNotNull(chosen[index])[left]
            left -= counts[index] * units[index]
        }
        return Side(total * step, counts)
    }

    /**
     * Fills [current] (fewest plates per side weight) and [count] (how many of this plate) from [next], the table
     * without this plate, for a plate of [unit] steps of which [limit] are available: for every side weight `s`,
     * `current[s] = min over k in 0..limit of next[s - k * unit] + k`, keeping the largest such `k`.
     */
    private fun fillWithWeight(
        next: IntArray,
        current: IntArray,
        count: IntArray,
        unit: Int,
        limit: Int,
    ) {
        val size = next.size
        val window = IntArray(size / unit + 2)
        val values = IntArray(size / unit + 2)
        for (residue in 0 until minOf(unit, size)) {
            var head = 0
            var tail = 0
            var j = 0
            var s = residue
            while (s < size) {
                // next[s] - j, so that adding j back gives next[s - k * unit] + k for k = j - (index in window).
                val value = if (next[s] >= UNREACHABLE) UNREACHABLE else next[s] - j
                // Strictly greater only: an earlier index with the same value means more of this plate, which wins.
                while (tail > head && values[tail - 1] > value) tail--
                window[tail] = j
                values[tail] = value
                tail++
                while (window[head] < j - limit) head++
                if (values[head] >= UNREACHABLE) {
                    current[s] = UNREACHABLE
                    count[s] = 0
                } else {
                    current[s] = values[head] + j
                    count[s] = j - window[head]
                }
                j++
                s += unit
            }
        }
    }

    private fun gcd(
        first: Long,
        second: Long,
    ): Long = if (second == 0L) first else gcd(second, first % second)

    private fun Long.toUnits(): Double = this / HUNDRED

    private const val UNREACHABLE = Int.MAX_VALUE / 2
    private const val HUNDRED = 100.0
}

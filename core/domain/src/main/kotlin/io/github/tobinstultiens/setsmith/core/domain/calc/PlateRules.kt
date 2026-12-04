package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.math.BigDecimal
import java.math.RoundingMode

/** Why a plate cannot be stored. */
enum class PlateError {
    /** The weight is zero, negative, not a number, or rounds to zero at two decimals. */
    WEIGHT_NOT_ABOVE_ZERO,

    /** The weight is above [PlateRules.MAX_WEIGHT]. */
    WEIGHT_TOO_HIGH,

    /** Another plate of the same unit has the same weight (compared at two decimals). */
    DUPLICATE_WEIGHT,

    /** The quantity is below zero. */
    QUANTITY_NEGATIVE,

    /** The quantity is above [PlateRules.MAX_QUANTITY]. */
    QUANTITY_TOO_HIGH,

    /** The colour is not one of the palette (and not the colour the plate already had). */
    COLOR_NOT_ALLOWED,
}

/**
 * What a plate must be (TLS-03). The repository checks these in the transaction that writes, so no screen can store a
 * plate that breaks them.
 *
 * - The weight is above zero and at most [MAX_WEIGHT], in the plate's own unit, and is stored with at most two
 *   decimals ([normalized]); the number field accepts no more.
 * - No two plates of one unit have the same weight. The kilogram and pound sets are separate, so 25 kg and 25 lb are
 *   both allowed.
 * - The quantity is from 0 to [MAX_QUANTITY]; 0 means the plate is not used.
 * - The colour is one of [palette], the colours of categories and supersets, or the colour the plate already had.
 */
object PlateRules {
    /** The heaviest plate accepted, in the plate's unit: more is a typing slip. */
    const val MAX_WEIGHT = 500.0

    /** The most plates of one weight accepted. */
    const val MAX_QUANTITY = 100

    /** The colours a plate can have: the app's palette (`CategoryRules.palette`). */
    val palette: List<Int> get() = CategoryRules.palette

    /** [weight] in hundredths of its unit, rounded half up: 2.5 is 250, 0.25 is 25. Plates are compared on this. */
    fun hundredths(weight: Double): Long =
        BigDecimal
            .valueOf(weight)
            .setScale(2, RoundingMode.HALF_UP)
            .movePointRight(2)
            .toLong()

    /** [plate] as it is stored: its weight rounded to two decimals. */
    fun normalized(plate: Plate): Plate = plate.copy(weight = hundredths(plate.weight) / HUNDRED)

    /** Whether [first] and [second] weigh the same at two decimals. */
    fun isSameWeight(
        first: Double,
        second: Double,
    ): Boolean = hundredths(first) == hundredths(second)

    /** Whether a plate whose colour is [currentColor] (null for a new one) may be given [color]. */
    fun isAllowedColor(
        color: Int,
        currentColor: Int?,
    ): Boolean = color in palette || color == currentColor

    /**
     * The first thing wrong with [plate] among the stored plates [others] (the plate itself, by id, does not count);
     * null when it can be stored. [currentColor] is the colour the stored plate has, null for a new one.
     */
    fun error(
        plate: Plate,
        others: Collection<Plate>,
        currentColor: Int? = null,
    ): PlateError? =
        when {
            !plate.weight.isFinite() || hundredths(plate.weight) <= 0L -> {
                PlateError.WEIGHT_NOT_ABOVE_ZERO
            }

            plate.weight > MAX_WEIGHT -> {
                PlateError.WEIGHT_TOO_HIGH
            }

            others.any { it.id != plate.id && it.unit == plate.unit && isSameWeight(it.weight, plate.weight) } -> {
                PlateError.DUPLICATE_WEIGHT
            }

            plate.quantity < 0 -> {
                PlateError.QUANTITY_NEGATIVE
            }

            plate.quantity > MAX_QUANTITY -> {
                PlateError.QUANTITY_TOO_HIGH
            }

            !isAllowedColor(plate.color, currentColor) -> {
                PlateError.COLOR_NOT_ALLOWED
            }

            else -> {
                null
            }
        }

    /** The colour a new plate of [unit] starts with: the first of the palette no plate of [unit] has yet. */
    fun newPlateColor(
        plates: Collection<Plate>,
        unit: UnitSystem,
    ): Int {
        val used = plates.filter { it.unit == unit }.map { it.color }.toSet()
        return palette.firstOrNull { it !in used } ?: palette.first()
    }

    /** [plates] of [unit] in the order they are listed and used: heaviest first. */
    fun listed(
        plates: Collection<Plate>,
        unit: UnitSystem,
    ): List<Plate> =
        plates
            .filter { it.unit == unit }
            .sortedWith(compareByDescending<Plate> { it.weight }.thenBy { it.id })

    private const val HUNDRED = 100.0
}

/**
 * The default plates (TLS-03): one set in kilograms and one in pounds, [DEFAULT_QUANTITY] of each, all switched on.
 * A new installation gets them from the seed, an upgraded one from `Migration13To14`, and "Restore defaults" puts them
 * back; the three are tested to give the same rows. The colours are chosen from the palette so that neighbouring
 * weights differ and the heaviest plates have the strongest colours.
 */
object DefaultPlates {
    /** How many plates of each default weight the user is assumed to own: five per side. */
    const val DEFAULT_QUANTITY = 10

    /** One default plate: its [weight] in the unit of its set and its [color]. */
    data class DefaultPlate(
        val weight: Double,
        val color: Int,
    )

    private val palette = CategoryRules.palette
    private val red = palette[0]
    private val pink = palette[1]
    private val purple = palette[2]
    private val indigo = palette[3]
    private val blue = palette[4]
    private val cyan = palette[5]
    private val green = palette[6]
    private val olive = palette[7]
    private val amber = palette[8]
    private val orange = palette[9]
    private val deepOrange = palette[10]
    private val blueGrey = palette[12]

    /** The kilogram plates, heaviest first: 50, 25, 20, 15, 10, 5, 2.5, 1.25, 1, 0.5 and 0.25 kg. */
    val kilograms: List<DefaultPlate> =
        listOf(
            DefaultPlate(50.0, blueGrey),
            DefaultPlate(25.0, red),
            DefaultPlate(20.0, blue),
            DefaultPlate(15.0, amber),
            DefaultPlate(10.0, green),
            DefaultPlate(5.0, indigo),
            DefaultPlate(2.5, pink),
            DefaultPlate(1.25, cyan),
            DefaultPlate(1.0, olive),
            DefaultPlate(0.5, deepOrange),
            DefaultPlate(0.25, purple),
        )

    /** The pound plates, heaviest first: 100, 55, 45, 35, 25, 10, 5, 2.5, 1.25, 1, 0.5 and 0.25 lb. */
    val pounds: List<DefaultPlate> =
        listOf(
            DefaultPlate(100.0, blueGrey),
            DefaultPlate(55.0, red),
            DefaultPlate(45.0, blue),
            DefaultPlate(35.0, amber),
            DefaultPlate(25.0, green),
            DefaultPlate(10.0, indigo),
            DefaultPlate(5.0, pink),
            DefaultPlate(2.5, cyan),
            DefaultPlate(1.25, olive),
            DefaultPlate(1.0, orange),
            DefaultPlate(0.5, deepOrange),
            DefaultPlate(0.25, purple),
        )

    /** The default set of [unit], heaviest first. */
    fun of(unit: UnitSystem): List<DefaultPlate> =
        when (unit) {
            UnitSystem.METRIC -> kilograms
            UnitSystem.IMPERIAL -> pounds
        }

    /** The default plates of [unit] as they are stored: positions 0, 1, 2, ... heaviest first, on, not deleted. */
    fun platesOf(unit: UnitSystem): List<Plate> =
        of(unit).mapIndexed { position, plate ->
            Plate(
                weight = plate.weight,
                unit = unit,
                color = plate.color,
                quantity = DEFAULT_QUANTITY,
                isEnabled = true,
                position = position,
                isDefault = true,
            )
        }

    /** Both default sets, kilograms first: what a new installation is seeded with. */
    val all: List<Plate> get() = UnitSystem.entries.flatMap { platesOf(it) }
}

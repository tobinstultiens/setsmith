package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/** The points of a measurement's graph (BDY-02); documented in `docs/calculations.md`, "Body tracker graphs and goals". */
object MeasurementSeries {
    /**
     * One point per day that has an entry dated inside [span], ordered by date: the **last** entry of that day (latest
     * time, then the one added last). The x of a point is its day number (`LocalDate.toEpochDay`), as on the exercise
     * graphs; its value is in the shown unit of a measurement of [unit] in [system], rounded to the shown precision,
     * so what is plotted is what a tapped point shows. A day without an entry has no point. Pure: [entries] may be in
     * any order and of any dates.
     */
    fun of(
        entries: List<MeasurementEntry>,
        span: DateSpan,
        unit: MeasurementUnit,
        system: UnitSystem,
    ): List<GraphPoint> =
        entries
            .filter { it.dateTime.toLocalDate() in span }
            .groupBy { it.dateTime.toLocalDate() }
            .map { (date, day) ->
                val last = day.maxWith(GoalEntries.oldestFirst)
                GraphPoint(
                    x = date.toEpochDay().toDouble(),
                    value = MeasurementConversion.shownAtPrecision(last.value, unit, system).toDouble(),
                    date = date,
                )
            }.sortedBy { it.x }
}

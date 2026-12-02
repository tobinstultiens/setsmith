# Calculations

Every formula and numeric rule of the app. Each one is implemented in `:core:domain` (`calc`) and nowhere else; this page says what it is and why. Later issues add their formulas here.

## Weights: stored in kilograms, shown in the chosen unit

Weights are stored in kilograms (`WorkoutSet.weightKg`). The unit shown is the app-wide unit system (`UnitSystem`): kilograms in metric, pounds in imperial. `UnitConverter` converts with 1 kg = 2.20462262185 lb.

The user must see the number they typed after saving and reloading, although the stored value is a converted kilogram figure. The rule that guarantees it:

- **Entering**: a weight typed in the shown unit has at most 2 decimals (the number stepper accepts no more). It is converted to kilograms and rounded to **4 decimals** (`UnitConverter.toStoredKilograms`). Kilogram input is stored as typed.
- **Showing**: a stored weight is converted to the shown unit and rounded to **2 decimals**, half up (`UnitConverter.toDisplayWeight`).

Why the round trip is exact: rounding the kilograms to 4 decimals moves the value by at most 0.00005 kg, which is about 0.00011 lb. The displayed pounds are rounded to 2 decimals, so the displayed number only changes when the error reaches half a step, 0.005 lb. 0.00011 is far below that, so the entered pounds always come back. Stored kilograms are clean four-decimal numbers rather than values such as `102.05828...`, which also keeps backups and exports readable.

Tested in `UnitConverterTest` with awkward values (225 lb, 132.5 lb, 2.5 lb, 0.01 lb, 99.99 lb) and with every pounds value from 0.00 to 1000.00 in steps of 0.01, as well as round kilogram values.

Limitation: a weight stored in kilograms with more than 2 decimals (for example imported data) is shown rounded; saving that set from the training screen stores the rounded value.

## Distances: stored in metres with the unit they were entered in

A distance is entered in a unit chosen per set (m, km, mi or ft) and stored in metres (`WorkoutSet.distanceMetres`) together with that unit (`distanceUnit`), so it is shown again exactly as typed. Conversions: 1 km = 1000 m, 1 mi = 1609.344 m, 1 ft = 0.3048 m.

The same no-drift rule as for weights applies:

- **Entering**: a distance typed in the chosen unit has at most 2 decimals (the number stepper accepts no more). It is converted to metres and rounded to **4 decimals** (`DistanceConversion.toStoredMetres`). Metres and kilometres convert exactly.
- **Showing**: stored metres are converted to the set's unit and rounded to **2 decimals**, half up (`DistanceConversion.toDisplay`).
- **Saving without changing the distance**: `DistanceConversion.storedAfterEdit` returns the stored metres untouched when the field still shows what they display, so updating a set's time or reps never moves its metres, bit for bit.

Why the round trip is exact: rounding to 4 decimals moves the metres by at most 0.00005 m. In the unit with the smallest metres per unit (feet, 0.3048 m) that is 0.00017 ft, far below the half step of the 2-decimal display (0.005). `DistanceConversionTest` checks every value from 0.00 to 1000.00 in steps of 0.01 in all four units.

When the fields are pre-filled from a set (see below) its distance comes back exactly as it was entered, in the unit it was entered in: a 5 km set pre-fills as 5 km even if a later set used miles, and saving the untouched pre-fill stores the same metres. Only when there is nothing to pre-fill from, the unit offered first is the unit of the exercise's most recently logged set (latest date, then highest position), or, for an exercise with no sets, kilometres in metric and miles in imperial (`DistanceUnit.defaultFor`). Changing the unit in the training screen keeps the number in the field and reads it in the new unit.

## Durations: stored in seconds, entered as hours, minutes and seconds

A duration is stored in whole seconds (`WorkoutSet.durationSeconds`) and entered in three separate fields (hours up to 999, minutes, seconds). Minutes and seconds typed above 59 are **carried over** rather than refused: 75 seconds become 1 minute 15 seconds, 90 minutes become 1 hour 30 minutes (`Durations.toSeconds`, applied by the time entry as soon as the number is typed, so the fields always show a normal time). The longest duration is 999:59:59. `SetFormatter` shows a duration as `25:00` or, from one hour, `1:02:03` (`Durations.split`). Time has no plus and minus steps; it is typed.

## Empty fields in types with several values

An exercise type records one or two of weight, reps, distance and time. A field the user leaves empty is stored as **zero**, and so are the values a type does not record (`SetValues.forType`). Pre-fill copies the stored values back, so an empty field comes back as 0; the formatter shows what is stored (`80 kg × 0`, `0 km · 25:00`). A set needs at least one recorded value above zero (see below), so the combination "everything zero" never reaches the database.

## Stepping a value with plus and minus

`Stepping.step(current, delta)` adds `delta` (negative to subtract) in decimal arithmetic, rounds to 2 decimals and never returns less than zero, so repeated steps of 0.1 or 2.5 do not pick up floating point error. The weight steps by the weight increment (default 2.5 kg in metric, 5 lb in imperial, `WeightIncrement`, stored per unit system in the settings); reps step by 1 (`Stepping.REPS_INCREMENT`). Distance steps by 10 for metres and feet and by 0.5 for kilometres and miles (`Stepping.distanceIncrement`).

## Which sets may be saved

`SetValidation.validate(type, set)`, the same for all ten exercise types: among the values the exercise type records (weight, reps, distance, time) at least one must be above zero and none may be below zero. A set with weight 0 and reps above 0 is valid (bodyweight work); weight 0 and reps 0 is not. The training screen shows "Enter at least one value above zero to save this set." under the fields while the entry is empty and keeps the Save button disabled.

## Pre-filling the input fields

`GetInitialSetValuesUseCase`: when the training screen opens, the fields take the values of the last set the exercise already has on that day; with no sets that day, the first set of the exercise's most recent earlier workout; with no earlier workout, they are empty. After saving, the fields keep the saved values. This holds for every exercise type; the distance unit is pre-filled with the distance (see Distances).

## CSV export

Implemented in `core/domain/.../export` (`Csv`, `ExportFormats`, `WorkoutLayout`, `BodyLayout`, `CsvExportWriter`). The files are UTF-8 without a byte order mark, with a header row, CRLF line ends and RFC 4180 quoting: a field is quoted when it holds a comma, a double quote, a carriage return or a line feed (quotes doubled), and also when it starts or ends with a space or tab. Nothing depends on the device's locale.

- **Workout file**, columns `Date, Exercise, Category, Weight, Weight Unit, Reps, Distance, Distance Unit, Time, Set Type, Comment`: one row per set, by date, then the order of the exercises in that day's workout (as first logged), then set order. Which cells are filled is decided by the exercise type: a value the type does not record is an empty cell (its unit cell too), a recorded zero is `0`. Weight is in the app's unit system (`kg` or `lb`) and rounded like the screens (2 decimals, `UnitConverter.toDisplayWeight`); distance is in the unit the set was entered in (`m`, `km`, `mi`, `ft`) with the same rounding as the screens (`DistanceConversion.toDisplay`); time is `h:mm:ss` with the hours unlimited (`26:05:09`); `Set Type` is the set type's name (`Normal`).
- **Body tracker file**, columns `Date, Time, Measurement, Value, Unit, Comment`: one row per entry, by date and time, then the order of the measurements in the body tracker. The value is in the unit the body tracker shows (`MeasurementConversion.toShown`, 2 decimals), time is `HH:mm`.
- Numbers use a decimal point, no thousands separator and no trailing zeros; dates are ISO (`2026-12-02`).
- **Formulas**: a text cell (exercise, category, measurement name, unit text, comment) that starts with `=`, `+`, `-`, `@`, a tab or a carriage return gets a single quote in front, so a spreadsheet does not run it. Numeric columns are never changed.
- **Date range**: optional start and end, both inclusive; no start or no end leaves that side open. A body entry belongs to the day of its date and time. An empty result is still a file with the header row.
- No byte order mark: Excel for Windows may show non-ASCII text wrongly when it opens the file by double-click; import it as UTF-8 (Data, From Text/CSV) there. LibreOffice, Google Sheets and Numbers read it as UTF-8.

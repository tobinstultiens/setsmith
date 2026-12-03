# Calculations

Every formula and numeric rule of the app. Each one is implemented in `:core:domain` (`calc`) and nowhere else; this page says what it is and why. Later issues add their formulas here.

## Weights: stored in kilograms, shown in the chosen unit

Weights are stored in kilograms (`WorkoutSet.weightKg`). The unit shown is the exercise's weight unit (see "Weight unit of an exercise" below), which by default is the app-wide unit system (`UnitSystem`): kilograms in metric, pounds in imperial. `UnitConverter` converts with 1 kg = 2.20462262185 lb.

The user must see the number they typed after saving and reloading, although the stored value is a converted kilogram figure. The rule that guarantees it:

- **Entering**: a weight typed in the shown unit has at most 2 decimals (the number stepper accepts no more). It is converted to kilograms and rounded to **4 decimals** (`UnitConverter.toStoredKilograms`). Kilogram input is stored as typed.
- **Showing**: a stored weight is converted to the shown unit and rounded to **2 decimals**, half up (`UnitConverter.toDisplayWeight`).

Why the round trip is exact: rounding the kilograms to 4 decimals moves the value by at most 0.00005 kg, which is about 0.00011 lb. The displayed pounds are rounded to 2 decimals, so the displayed number only changes when the error reaches half a step, 0.005 lb. 0.00011 is far below that, so the entered pounds always come back. Stored kilograms are clean four-decimal numbers rather than values such as `102.05828...`, which also keeps backups and exports readable.

Tested in `UnitConverterTest` with awkward values (225 lb, 132.5 lb, 2.5 lb, 0.01 lb, 99.99 lb) and with every pounds value from 0.00 to 1000.00 in steps of 0.01, as well as round kilogram values.

Limitation: a weight stored in kilograms with more than 2 decimals (for example imported data) is shown rounded; saving that set from the training screen stores the rounded value.

## Weight unit of an exercise

Every exercise has a weight unit (`Exercise.weightUnit`): app default, kilograms or pounds. It is offered only for types that record weight. `WeightUnitRules.resolve(exerciseUnit, appSystem)` is the one function that decides the unit an exercise's weights are shown and entered in: app default follows the app's unit system, kilograms and pounds override it. Its result is expressed as a `UnitSystem` (metric means kilograms, imperial pounds), so `UnitConverter` and the per-system weight increment apply unchanged: an exercise in pounds steps by the imperial increment (5 lb by default) even in a metric app. Every place that shows or accepts a weight of an exercise uses it: the training screen's field, steps and set rows, the home screen's rows, the pre-filled weight and the CSV export. Distances do not follow it; they keep the app's unit system (`DistanceUnit.defaultFor`) and the unit each set was entered in.

Changing an exercise's weight unit changes the unit its weights are shown in only when the resolved unit changes. Switching between "app default" and the unit it resolves to (for example app default and kilograms in a metric app) asks nothing and rewrites nothing. When the resolved unit changes and the exercise has logged sets with a weight, the user chooses (`WeightUnitChangeMode`), with the worked example `WeightUnitRules.convertedExample`:

- **Convert**: the stored kilograms do not change at all; they are shown converted. 100 kg is then shown as 220.46 lb.
- **Keep the numbers**: every set of the exercise shows the same number in the new unit: 100 kg becomes 100 lb. The stored kilograms of every set are rewritten in one transaction with `WeightUnitRules.keptNumberKilograms(kg, from, to) = toStoredKilograms(toDisplayWeight(kg, from), to)`: the number shown in the old unit, read as a number typed in the new unit. Only `weight_kg` changes; comments, reps and everything else stay.

Why "keep the numbers" is exact: the number shown before is `toDisplayWeight(kg, from)`, a value with at most 2 decimals. Storing it as if it had been typed in the new unit is the entering rule above, and the round trip of the entering and showing rules returns every 2-decimal number unchanged, so the number shown after is the number shown before. Weights with more than 2 stored decimals are shown rounded before and keep that rounded number after. `WeightUnitRulesTest` checks every value from 0.00 to 1000.00 in steps of 0.01 in both directions (kilograms to pounds and pounds to kilograms), and weights that were converted before.

## An exercise's own weight increment

An exercise may have its own weight increment (EXR-03, `Exercise.weightIncrementKg`), the step of the weight plus and minus buttons for it. It is optional: empty means the app's increment for the unit the exercise's weights are shown in (the setting above, 2.5 kg or 5 lb by default). `ExerciseIncrement.resolve(exerciseIncrementKg, unit, appIncrement)` is the one function that decides the step: the exercise's own increment shown in its resolved unit (`WeightUnitRules.resolve`), else the app's. Every stepper that steps a weight of a known exercise uses it: the weight field of the training screen (`TrainingViewModel`), and the weight of the 1RM calculator and the maximum of the set calculator (`weightIncrement` in `CalculatorSupport.kt`). Body measurements and the reps, distance and percentage steppers are not weights of an exercise and keep their own steps.

It is a weight like any other: entered and shown in the exercise's resolved unit and stored in kilograms by the entering rule above, so 2.5 lb is stored as 1.1340 kg and shows as 2.5 lb again; a 2.5 lb increment on an exercise in pounds steps 2.5 lb even in a metric app. Its limits are those of the app's increment: above zero (`ExerciseIncrement.error` refuses 0 at the field) and at most 2 decimals as typed (the field accepts no more). A stored increment so small that it shows as 0 in the other unit falls back to the app's increment, so the buttons always step.

When the exercise's weight unit changes, an increment the user did not touch is treated exactly like its logged weights (`ExerciseIncrement.afterUnitChange`, the reasoning of the section above):

- **Convert**: the stored kilograms stay and are shown converted. A 2.5 kg increment then steps 5.51 lb.
- **Keep the numbers**: the number stays and is read in the new unit (`WeightUnitRules.keptNumberKilograms`). A 2.5 kg increment becomes 2.5 lb, just as 100 kg becomes 100 lb. Switching between app default and the unit it resolves to changes nothing.
- When the exercise has no logged weights the question is not asked and the increment is converted (its kilograms stay).

The editor shows the increment in the unit the form's weight unit resolves to while it is being changed, so the user sees what will be stored; an increment the user types after changing the unit is read in the new unit, whatever the answer to the question (`ExerciseIncrement.toStored`).

## An exercise's notes, link and defaults

EXR-03 adds to every exercise, all optional and all empty for the starter exercises:

- **Notes** and **one link**. `ExerciseLink.error(raw)` is the link rule: after trimming, an empty text means no link; otherwise it must be an absolute `http` or `https` address (scheme typed in any case) with a host, and must not contain whitespace. Anything else is refused at the field with `NOT_WEB` (another scheme or none: `www.example.com`, `ftp:`, `javascript:`, `file:`, `intent:`) or `MALFORMED` (`https://`, `https:example.com`, a space inside). The host is read from the address as typed, so internationalised and underscore hosts a browser opens are accepted. What is stored is `ExerciseLink.normalize(raw)`: the text trimmed and, for an accepted link, the scheme and the host in lower case (`HTTPS://Example.COM:8443/Path?Q=1` is stored as `https://example.com:8443/Path?Q=1`), because Android matches the scheme and host of an app's link filter case-sensitively. User info, port, path, query and fragment are kept exactly as typed, since servers may treat them case-sensitively; an internationalised host is lower-cased letter by letter (`BÜCHER.de` becomes `bücher.de`) and not converted to punycode. A refused text is only trimmed. The training screen applies the same normalisation, plus Android's `Uri.normalizeScheme`, when it opens a link, so a link that reached the database another way (a restored backup) opens too. Such a link is checked by the rule again: only a stored link that `ExerciseLink.canOpen` accepts (not empty and accepted by `error`) is offered with "Open link" and handed to the system. Any other stored text (`javascript:`, `intent:`, `content:`, `file:`, `data:`, a relative path) is shown as plain text with a note that it cannot be opened, nothing is started for it, and "Edit" corrects or removes it; a restore keeps it as it is. Nothing fetches a link: the training screen hands it to the system's ordinary "view this address" (with the browsable category), which opens the browser or the matching app; when nothing can, or starting it fails in any other way, the panel says so. The repository refuses an invalid link as well (`ExerciseRepository.updateNotes`), so no screen can store one.
- A **default rest time** in whole seconds, entered as minutes and seconds (the time entry without its hours field). 0:00 means the app's default; the longest is 30:00 (`RestTime.MAX_SECONDS`, 1800 s), refused above that. It is stored for the rest timer (TLS-01); nothing reads it yet.
- A **default graph** for the exercise statistics graphs (PRG-03): one of the metrics below, or none. `GraphMetric` gives each a stable stored code; an unknown code (from a newer version) reads as no default. A metric applies to a type when the type records every value the metric needs, so every type has at least one. The editor offers only the metrics of the form's type, and a type change clears a default that no longer applies, in the same write as the type.

| Metric | Stored code | Needs | Types |
|---|---|---|---|
| Estimated 1RM | `estimated_1rm` | weight, reps | weight and reps |
| Max weight | `max_weight` | weight | every type with weight |
| Workout volume | `workout_volume` | weight, reps | weight and reps |
| Workout reps | `workout_reps` | reps | every type with reps |
| Max reps | `max_reps` | reps | every type with reps |
| Weight for a rep count | `weight_for_reps` | weight, reps | weight and reps |
| Rep maxes | `rep_maxes` | weight, reps | weight and reps |
| Max distance | `max_distance` | distance | every type with distance |
| Max time | `max_time` | time | every type with time |
| Max speed | `max_speed` | distance, time | distance and time |
| Max pace | `max_pace` | distance, time | distance and time |
| Total distance | `total_distance` | distance | every type with distance |
| Total time | `total_time` | time | every type with time |

- A **favourite** star. The picker lists the starred exercises the filter accepts by name (case ignored, then id) in a "Favourites" section above the categories (`ExerciseFavourites.favourites`), and search results list favourites first, otherwise in their usual order (`ExerciseFavourites.favouritesFirst`). The lists of a category keep their order and show the star.

The picker's optional **usage line** (a setting, off by default) shows per exercise the number of workouts it was logged in, a workout being a day with at least one set of it, and the date of the last one, or "Never logged". It is one aggregate query over all sets (`COUNT(DISTINCT date)` and `MAX(date)` per exercise), read only while the line is on; the date is formatted on screen in the device's medium date format.

## Changing an exercise's type

`TypeChangeRules`: the fields removed from the history are those the old type records and the new one does not (`removedFields`). On every set of the exercise they are set to zero (a removed distance also loses its unit), as `SetValues.forType` stores a set of the new type; fields the new type adds start empty (zero). A set that loses a value above zero is *affected*; an affected set that is left with no value above zero under the new type is **deleted**, since `SetValidation` would not let it be saved, and its comment goes with it. Sets that lose nothing are not touched. The confirmation lists the removed fields, the number of affected sets, how many are deleted and how many of those have a comment (`TypeChangeImpact`); a change that affects no set asks nothing. The write counts again in its transaction and changes nothing unless the numbers still match what the user confirmed. Tested for all 90 ordered pairs of types in `TypeChangeRulesTest`.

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

`Stepping.step(current, delta)` adds `delta` (negative to subtract) in decimal arithmetic, rounds to 2 decimals and never returns less than zero, so repeated steps of 0.1 or 2.5 do not pick up floating point error. The weight steps by the weight increment (default 2.5 kg in metric, 5 lb in imperial, `WeightIncrement`, stored per unit system in the settings), or by the exercise's own increment when it has one (see above); reps step by 1 (`Stepping.REPS_INCREMENT`). Distance steps by 10 for metres and feet and by 0.5 for kilometres and miles (`Stepping.distanceIncrement`).

## Which sets may be saved

`SetValidation.validate(type, set)`, the same for all ten exercise types: among the values the exercise type records (weight, reps, distance, time) at least one must be above zero and none may be below zero. A set with weight 0 and reps above 0 is valid (bodyweight work); weight 0 and reps 0 is not. The training screen shows "Enter at least one value above zero to save this set." under the fields while the entry is empty and keeps the Save button disabled.

## Pre-filling the input fields

`GetInitialSetValuesUseCase`: when the training screen opens, the fields take the values of the last set the exercise already has on that day; with no sets that day, the first set of the exercise's most recent earlier workout; with no earlier workout, they are empty. After saving, the fields keep the saved values. This holds for every exercise type; the distance unit is pre-filled with the distance (see Distances).

## History: paging, totals and set details

Implemented in `calc/WorkoutTotals.kt` and `calc/SetDetails.kt`; the History tab of the training screen (PRG-01) shows them.

- **A workout** in the history is one day on which the exercise has at least one set; the day open in the Track tab is listed like any other. Workouts are listed newest first, a day's sets in set order (as reordered on the Track tab), numbered from 1 within the day.
- **Paging**: by date. A page is the sets of the next 30 dates before the last date already loaded (`ExerciseHistoryRepository.getHistoryPage`, a keyset on `(exercise_id, date)`), so a set added between two loads never repeats or skips a day, and a page costs the same however long the history is. A page with fewer workouts than asked for is the last one; a page that is exactly full is followed by an empty one.
- **Totals of a workout** (tap its date): the number of sets always, plus what the exercise type records.
  - weight and reps: **volume** = the sum of weight times reps (kilograms, rounded to 4 decimals, shown in the unit system's weight unit with 2 decimals), the sum of the reps, and the **best estimated 1RM** of the workout (the highest estimate of its sets, `WorkoutTotals.bestOneRepMaxKg`; the rep cap setting does not apply here, it belongs to the records views);
  - types with a weight but no reps (weight, weight and distance, weight and time): the sum of the weights;
  - types with reps (without a weight): the sum of the reps;
  - types with a distance: the **total distance**, summed in metres and shown in **one unit: the unit of the most recent set of that workout** (highest set order), whatever units the other sets were entered in; shown with the 2-decimal rule of distances;
  - types with a time: the total duration (`h:mm:ss`).
- **Details of a set** (tap it): the values the type records, and
  - weight and reps: **volume** = weight times reps;
  - distance and time: **speed** = distance in the unit / (time in hours), rounded to 2 decimals, and **pace** = time / distance in the unit, rounded to whole seconds and shown as `m:ss` (minutes may exceed 59). The unit follows the unit the distance was entered in when that is km (km/h, min/km) or mi (mph, min/mi); a distance entered in m or ft uses the app's unit system (metric: km, imperial: mi);
  - a zero distance or zero time gives no speed and no pace (the screen says so) rather than infinity;
  - weight and reps also show the **estimated 1RM** of the set (see below); the other types show just their values.
- **Copying sets** (`CopySetsUseCase`): the selected sets are saved to the open day through `SaveSetUseCase`, in the order they had (oldest date first, then set order), after the sets the exercise already has that day. A copy carries the values only (weight, reps, distance with its unit, time), not the comment.

## Order of a day's workout

Implemented in `calc/WorkoutOrder.kt` (LOG-07). Every list of a day's exercises follows it: the home screen, the training screen's "Exercises" panel, the calendar's day panel, the History tab (a day's sets), the CSV export and a routine day's "Add from workout". The database applies the same order in SQL (`WorkoutSetDao`), and `RoomWorkoutDayWriterTest` checks that all of them agree.

- **Exercises** of a day are ordered by their position in that day (`exercise_position`, shared by all sets of one exercise on one date); equal positions fall back to the order the exercises were first logged that day (lowest set id), which is the order every day had before the order could be changed. Schema version 6 gave every existing day the positions 0, 1, 2, ... in that first-logged order, so no day changed its order on the update.
- **Sets** of an exercise on a day are in set order, then id, and numbered from 1.
- The **first set of an exercise** on a day puts the exercise after the day's other exercises; further sets keep its place and go after its other sets. This holds for every way a set is added (the Track tab, copying from History, the calculators). An exercise whose last set of the day is deleted leaves the order, and comes back at the end when it is logged again. The bulk deletes of workout history (DAT-04) work the same way: they leave the remaining sets' positions as they are, so a day can have gaps (0, 2), which change no order; an exercise logged again goes after the highest remaining position, and on a day left empty the order starts again at 0.
- **Reordering sets** (Track tab) renumbers them 1, 2, 3, ... in the new order; **reordering exercises** (the "Exercises" panel, the home screen's selection mode) gives them the positions 0, 1, 2, ..., with the members of each superset kept together (see "Supersets"). Each drop is one transaction. The requested order is reconciled with what is stored at that moment (`ListOrdering.reconcile`), so a set or exercise added or deleted meanwhile is neither lost nor brought back. Comments, ticks and record marks belong to the sets and move with them.

**Replacing an exercise** in a day's workout (`ExerciseReplacement`, `ReplaceExerciseInWorkoutUseCase`): only an exercise of the same type, and not the exercise itself, may replace it; the picker offers only those. The day's sets of the replaced exercise become sets of the replacement, with their values, comments, ticks and order; other days are not touched. Stored kilograms are not converted when the two exercises have different weight units: the numbers are shown in the replacement's unit, as every weight is. When the replacement has no sets that day, the moved sets take the replaced exercise's place; when it already has sets that day, the moved sets follow them (numbered on from its last set) and it keeps its own place. The move is one transaction.

**Deleting exercises** from a day's workout (`DeleteExercisesFromWorkoutUseCase`, `WorkoutRemoval`): the confirmation states how many exercises and sets are removed and how many of those sets have a comment, which is deleted with them (`WorkoutExerciseRemoval`). The write counts again in its transaction and deletes nothing unless the numbers still match what the user confirmed; otherwise the new numbers are asked. Only that day's sets of the selected exercises go; the workout comment of the day and other days stay.

**Record marks.** Replace and delete rebuild the marks of every exercise whose sets changed (both exercises of a replace), right after their write: a record set moved away hands the trophy to the next best set of the old exercise, and the moved sets are judged against the new exercise's history. Reordering sets rebuilds the exercise's marks too, because ties go to the earlier set within a day (see below); reordering exercises changes no mark. As with saving and deleting a set, the rebuild is its own transaction after the write.

## Copying and moving a workout

Implemented in `calc/WorkoutTransfer.kt` and `calc/WorkoutMove.kt` (LOG-08); written by `WorkoutTransferDao`.

- **Copy workout** copies the sets ticked on the copy screen from a source day (picked in the calendar; a day without sets is refused, and so is the selected day itself) to the selected day. A copy is a new set: the values and units of the source set bit for bit (or the values changed for the copy, checked like the Track tab checks them; a value changed back to what was logged carries the logged bits again), and its set type. It is not ticked, has no comment and no record mark of its own, and no link to the source set. The workout comment is not copied.
- **Copy previous workout** copies all sets of the latest day with sets strictly before the selected day, the same way, in one step.
- **Where copies land.** An exercise the target day already has keeps its place, and the copies follow its own sets, numbered on from its last set. Exercises the target day does not have go after its exercises, in the order they had on the source day. Sets keep their relative order. The day's order is then read as described in "Order of a day's workout".
- **Move workout** moves all sets of the selected day to another date, with their values, comments, ticks, set types and ids, and the workout comment; only their date, set order and exercise position change, landing as above. Moving to the same date is refused. A target day with sets or a workout comment is asked about first: the question states what is there and that the moved workout is added after it.
- **Comments on a move.** When both days have a workout comment they are joined, the target day's first, with a line break. No text is ever dropped: if the joined comment would be longer than the 1,000 characters a comment may have, the move is refused and the question says so (exactly 1,000 is allowed).
- **Supersets** are carried by copy and move as described in "Supersets".
- **One transaction each.** Every copy and move reads the source again inside its transaction and compares it with what the user saw (for a copy: the same sets, exercises, values, set types and order; for a move: the same set ids and comment on both days). If anything changed, nothing is written and the screen shows the new state (a move asks again with the new numbers). The record marks of every exercise that got or lost sets are rebuilt in the same transaction, so a copy that only ties a record does not take the trophy; the stamp of the marks stays valid.

## Supersets

Implemented in `calc/SupersetRules.kt`, `calc/SupersetOrder.kt`, `calc/SupersetJump.kt` and `calc/SupersetTransfer.kt` (LOG-11); written by `SupersetDao`, `WorkoutSetDao` and `WorkoutTransferDao`.

- **What a superset is.** Two or more exercises of one day's workout, grouped under a name and a colour of the category palette, with the option "Jump between exercises" (on by default). It belongs to its day only. An exercise is in at most one superset on a day, and all its sets of that day are in it: the superset holds exercises, not sets, so a set logged later for a member belongs to it as well. Grouping changes no set value, comment, tick or record mark; only the day's order may change.
- **Storage.** `superset` has one row per superset (id, date, name, colour, jump option) and `superset_exercise` one row per member, keyed by (date, exercise), so the database itself refuses a second superset for an exercise on a day. A member row refers to its superset by (id, date), so it cannot name a superset of another day, and it is deleted with its superset and with its exercise (foreign keys with `ON DELETE CASCADE`). Moving a workout changes the superset's date, and its member rows follow (`ON UPDATE CASCADE`).
- **Creating.** "Superset" in the home screen's selection mode is offered when two or more exercises are selected and none is in a superset. Selecting exercises of one superset together with free exercises offers "Add to superset" instead, which adds the free ones to it at once; selecting exercises of two supersets, or only members, offers nothing. The screen states this rule under the actions (`SupersetRules.selection`). The dialog asks for the name, offered as "Superset N" with the lowest N no superset of that day has (`SupersetRules.defaultName`, names compared trimmed and ignoring case), and a palette colour, offered as the first one the day does not use yet.
- **Staying together.** The members of a superset are always next to each other in the day's order. Creating one moves its members to where the first of them is, keeping their relative order; adding moves the added ones after the members. Every reorder keeps them together (`SupersetOrder`): a dropped order is reconciled with what is stored and the members are pulled together at their first member's place; on the home screen's reorder sheet and in the "Exercises" panel a superset is one block, dragged by the handle on its name row, and a member's own handle moves it only within its block; TalkBack's "Move up" and "Move down" move a member within its superset and any other exercise past a whole superset, and "Move superset up" and "down" on the name row move the block. Every reader of the order (home, the panel, the calendar's day panel and list, the CSV export, the share text, a routine's "Add from workout") therefore sees members together; `SupersetStorageTest` checks all of them.
- **Editing.** Tapping a superset's name on the home screen opens its editor: rename, recolour and the jump option are stored by "Save"; removing an exercise and dissolving are stored at once. A removed exercise stays in the day with its sets, placed directly after the superset (`SupersetOrder.afterLeaving`); dissolving keeps every exercise and set where it is.
- **Fewer than two members.** A superset left with fewer than two exercises dissolves itself, whatever causes it: a member removed in the editor, an exercise deleted from the day, the last set of a member deleted, a member replaced by an exercise that is already in the superset, a bulk deletion of workout history, a move that brings fewer than two members. This is enforced in one place for every write path, including those that know nothing about supersets: the database triggers of schema version 8 (`Migration7To8`). A member whose last set of the day is deleted or moved away leaves the superset; a superset with fewer than two member rows is deleted. So a superset never has a member without a set that day, and an emptied day keeps no superset row.
- **Replacing a member** puts the new exercise in its place in the superset when the new exercise has no sets that day. When it already has sets that day, replace's own rule applies (the moved sets follow its sets and it keeps its own place): if it is in the same superset, the replaced member simply leaves it (and the superset dissolves if that leaves fewer than two); if it is in another superset or none, it stays where it is and the replaced member leaves.
- **Jump between exercises.** With the option on, saving a new set of a member on the Track tab opens the next member of the superset in the day's order, and the first again after the last (`SupersetJump`); a member without sets yet is opened like any other. Only saving a new set jumps: updating, deleting or ticking a set never does. The jump is state of the training screen, cleared before the screen switches, so it happens once per save and not again after rotation or the process being killed. The next member's screen replaces the current one rather than being stacked, so Back leaves training in one step however many jumps came before; opening another exercise from the "Exercises" panel or with "Go" on the next-exercise question replaces the screen the same way. When the saved set is a new personal record, its notice travels with the jump and is shown on the next member's screen, naming the exercise ("New personal record: Squat"), once. "Auto-select next set" (not built yet) acts on ticks, which never jump, so the two do not meet. The rest-timer option of a superset (TLS-01) is not part of this.
- **Copy and move.** Moving a workout carries its supersets unchanged: same id, name, colour and option, only the date changes; the target day may already have a superset of the same name (names are not unique). Members that end up with fewer than two in a superset (an exercise the target day already has in another superset) dissolve it. Copying a workout, "Copy previous workout" and "Copy superset" recreate each superset of the source as a new one on the target with the copied members, if at least two of its exercises were copied. A copied exercise that is already in another superset on the target day stays in that one. The supersets the copy screen showed are part of what a copy checks: a superset renamed, recoloured or regrouped meanwhile refuses the copy like a changed set does, and so does a move.
- **Copy superset** (home menu) lists the last 20 supersets on days before the selected day, newest day first, each with its name, date and exercises. The chosen one is copied by the rules of "Copy workout": every set of its members on that day becomes a new set (values only, not ticked, no comment, record marks rebuilt), and the members become a superset on the selected day with the same name, colour and option.
- **Backup and restore** carry both tables; a backup of version 7 or earlier restores without supersets. CSV export and the share text are unchanged: they list the day's exercises in its order (members together) without naming supersets.

## Workout time

Implemented in `calc/WorkoutTimeRules.kt` and `calc/WorkoutTimeEntry.kt` (LOG-10); the use cases are in `usecase/WorkoutTimerUseCases.kt` and `usecase/WorkoutTimerAutomation.kt`, written by `WorkoutTimeDao`.

- **What is stored.** At most one record per day in `workout_time` (schema version 9): the day it belongs to, the start and, once stopped, the end. Each moment is stored as UTC epoch milliseconds plus the UTC offset the device had then (`TimePoint`), so the wall-clock time the user saw is shown again unchanged after a time zone change. A record without an end is a running timer. The stored start is the truth: nothing counts or writes while a timer runs. The screen derives the elapsed time from the start with its own clock tick, and the notification uses the system chronometer from the same start, so the time is right after the app was killed, force-stopped or the device restarted.
- **Duration** = end minus start, between instants, and nothing else (`WorkoutTimeRules.duration`). Midnight, a time zone change and both daylight-saving changes therefore never add or lose time: a workout from 01:30 to 03:30 on the night the clocks go forward lasts one hour, on the night they go back three. If the device clock was set back so that the end is before the start, the duration shows as zero; it is never stored negative (the end is stored as it was read). A running timer's elapsed time is now minus start, also never below zero.
- **Which day.** A record belongs to the day its timer was started for, also when the workout runs past midnight. A timer can only be started for today (the device's date at that moment) and only when today has no record. Only one timer runs at a time: starting today's while another day's timer still runs asks first, and the answer "Stop it and start" stops that one now and starts today's in one transaction; the other answer opens that day to enter its end by hand. A timer left running from an earlier day is shown on that day as running, with Stop.
- **Stop** writes the end from the clock, only while the timer runs. The home screen's Stop, the notification's Stop and auto-stop all use `StopWorkoutTimerUseCase`, so a stop arriving twice writes once.
- **Resume and restart** take up today's finished timer again, each after a question: resume drops the end, so the timer runs on from its recorded start and the pause counts; restart replaces start and end by a new start now. Both refuse when the record changed since the question was asked.
- **Entering times by hand** (any day, from the timer's menu or "Workout times…" in the home menu) uses times of day to the minute, in the device's 12 or 24 hour format (`WorkoutTimeEntry.resolve`). The start is on the record's day (a stored record keeps its start's own day). An end earlier than the start is on the next day. A time is read in the device's current time zone; a time a daylight-saving change skips is moved forward by the gap, one that occurs twice is the earlier of the two. A time left as the dialog showed it keeps its stored instant exactly, and a replaced time of a record that was made in another time zone is read in that record's offset. Refused, with the reason shown before Save: an end missing (except for a running timer, which may keep running from a corrected start), a duration over 24 hours, an end before the start, and a time in the future. "Clear" deletes the day's record after a question. Every write compares the record with the one the dialog or question was opened with and writes nothing if it changed meanwhile (for example, stopped from the notification).
- **Auto-start** (off by default): when the first set of today is saved and today has no record and no other timer runs, today's timer starts (`WorkoutTimeRules.autoStarts`, applied by `SaveSetUseCase`). Only for a set the user saves: the Track tab, and a calculator's "Add to workout" when it adds to today (on another day it never starts one). Never for another day, and never by copying sets (History, copy workout, copy previous), moving a workout or a restore.
- **Auto-stop** (off by default): when a tick completes every set of today while "Mark sets complete" is on and today's timer runs, it stops (`WorkoutTimeRules.autoStops`, applied by `CompleteSetUseCase`). Unticking never starts it again.
- **Move** carries the record to the target day with its instants unchanged. If the target day has a record too, the target keeps its own and the moved day's record is deleted (`WorkoutTimeRules.afterMove`); the move question says so before anything is written. **Copy** never copies times.
- **Deleting history**: all history and a date range delete the records of those days (a running timer too); one exercise's history leaves them. A day whose last set is deleted keeps its record.
- **Durations per day** (`GetWorkoutDurationsUseCase`, for the analysis screen, PRG-06): one per day with a finished record between two dates, both included, by the duration rule above; a running timer has none yet.
- **Backup and restore** carry the records, running ones included: a restored running timer shows as running since its start. CSV export and the share text do not include workout times.

## Sharing a workout

Implemented in `calc/WorkoutSharing.kt` (what is shared) and `WorkoutShareText` in `:app` (the words and layout, from string resources). The text is plain, handed to the system share sheet, and has no app name, advertising line or emoji:

- the date written out in full, then the workout comment;
- every exercise in the day's order after an empty line: its name, then its sets numbered from 1 in the units the screens show (weights in the exercise's unit, distances in the unit they were entered in, at most 2 decimals), each set comment indented below its set;
- with "Include set counts": the number of sets under each exercise, and the day's total at the end;
- with "Include total volume": the volume (weight x reps) of each weight-and-reps exercise in its own unit, and the day's volume at the end in the app's unit system, converted once from the exact kilograms.

Both options are remembered in the settings (and in a backup). `WorkoutShareTextTest` pins the exact text.

## Estimated one-rep max

Implemented in `calc/OneRepMax.kt`. The estimated one-rep maximum (1RM) of `reps` repetitions of `weight` is

- **Brzycki** below 10 reps: `weight / (1.0278 - 0.0278 x reps)`;
- **Epley** from 10 reps up: `weight x (1 + reps / 30)`;
- one rep: the weight itself; zero reps or zero weight (or less): **no estimate** (null), not zero.

It is calculated on the stored kilograms and not rounded in the calculation; the screens convert it to the exercise's resolved weight unit (`WeightUnitRules.resolve`) and show it with 2 decimals rounded half up (`UnitConverter.toDisplayWeight`). Two values were confirmed in the reference app and are unit tests: 59 kg x 8 gives 73.26 (59 / 0.8054 = 73.2555) and 32 kg x 12 gives 44.8 (32 x 1.4).

The estimated records view needs the inverse, `OneRepMax.weightForReps(oneRepMax, n)`: the weight that n reps are worth when the 1RM is known. Brzycki solved for the weight is `1RM x (1.0278 - 0.0278 x n)` (2 to 9 reps) and Epley solved for the weight is `1RM / (1 + n / 30)` (10 to 15 reps); n = 1 is the 1RM itself. `OneRepMaxTest` checks that the forward formula gives the 1RM back for 1 to 30 reps.

## Personal records

Implemented in `calc/PersonalRecords.kt`; the one function `PersonalRecords.recordSetIds(type, sets)` says which sets of an exercise carry the trophy. It is a pure function of the exercise's sets, so the marks never depend on the order the sets were logged in. Ties are always won by the **earliest** set: by date, then position within the day (set order), then id. Dragging two tied sets of one day into the other order therefore moves the trophy, so a set reorder rebuilds the marks.

**Actual records (weight and reps).** For each rep count, the heaviest weight lifted at exactly that many reps is the record, with the date of the set. A record is **faded** when a set with the **same or more weight at more reps** exists (100 kg x 5 is faded by 100 kg x 6, and by 110 kg x 6). The trophy goes to exactly the records that are not faded: for each rep count the earliest set with the heaviest weight, unless a set with the same or more weight at more reps exists. A set that only ties a record gets no trophy and no notice.

**Zero weight.** Sets without weight (bodyweight work such as 0 kg x 12) or without reps take part in no record, no estimate and carry no trophy. This keeps the rule simple: a record is a weight that was lifted.

**Other types.** Every other exercise type has the trophy for the single best entry in its main measure: the weight for types with weight (weight, weight and distance, weight and time), otherwise the reps (reps, reps and distance, reps and time), otherwise the distance in metres (distance, distance and time), otherwise the time (time). The earliest of tied entries holds it; an exercise with no entry above zero in its main measure has none. These types have no records view.

**Estimated records (weight and reps).** The best estimated 1RM among the sets with a weight and at most `cap` reps (the setting "Most reps for the estimated 1RM": 1 to 15, default 15; the earliest set of equal estimates is named as the source), and from it 1RM to 15RM by the inverse above. Sets above the cap still count for the actual records and the trophies.

**Date range.** Both records views can be limited to an optional start and end date, both inclusive. The range chooses the sets the two views are calculated from (a record is faded only by sets in the range); the trophy marks always consider the whole history.

**Keeping the marks correct.** The mark is stored (`workout_set.is_personal_record`) so lists need no calculation. It is derived data: `RebuildPersonalRecordsUseCase` rebuilds the marks of one exercise from its sets in one transaction and writes only the mark column (values and comments stay bit for bit as they were). It is called after every path that changes the sets of an exercise: saving, updating, deleting and copying sets, and, inside the transaction that rewrites the sets, a change of the exercise's type (the marks are rebuilt under the new type's rule) and "keep the numbers" on a weight unit change. Deleting an exercise or a category removes its sets and with them their marks, and the marks of other exercises do not depend on it. The marks are part of a backup and come back with a restore. "Recalculate personal records" in the settings rebuilds the marks of every exercise (`forAllExercises`) and reports how many marks changed. The marks are maintained whether or not "Track personal records" is on; the setting only hides the trophies and the notice, so switching it on shows correct trophies at once.

**Marks of existing data and of restored backups.** The marks are right without the user doing anything. The database file carries a stamp next to them (SQLite's `application_id`, a header field Room does not use, so no schema change); it says the marks were built by this app's record rule. At every start `MainViewModel` asks `RebuildPersonalRecordsUseCase.ifStale()` on a background coroutine, never blocking the first frame: a stamp that is missing or different (sets logged before this feature, a database from another rule) means every exercise is rebuilt once and the database is stamped as the last step, so a process killed in between simply rebuilds again, and a normal start only reads one pragma. Until it is done trophies are simply absent, never wrong (all marks are false). A restore rebuilds and stamps the staged database while the backup is checked, before it is installed, so whatever marks a backup of any version carries (none, or another rule's) are replaced and the user never sees them; `VACUUM INTO` keeps the stamp, so the first start after the restore has nothing left to do. Nothing of this runs in the `:restart` process: it is started from the main activity's ViewModel, and the restore step runs in the main process during the check. Whoever changes the rule changes `RECORD_MARKS_STAMP`, and every database is rebuilt once on its next start. The rule itself never reads the stored marks, so a set saved before the first rebuild is judged against the sets, not against unmarked history; only the "newly a record" notice of an update compares with the old mark.

**The notice.** Saving (or updating) a set that becomes a trophy set it was not before shows "New personal record" once (state `TrainingUiState.recordNotice`, cleared by `onRecordNoticeShown` as soon as it is on screen, so a rotation does not show it again).

## Calculators

The 1RM calculator and the set calculator (TLS-02) are opened from the menu of the training screen of an exercise with weight and reps. Both work in the weight unit of that exercise (`WeightUnitRules.resolve`), shown next to every weight, and **calculate on the number shown, never through kilograms**: 100 at 75% is 75 in kilograms and in pounds. Only adding a set to the workout converts, with the entering rule above (`UnitConverter.toStoredKilograms`, 4 decimals), so the Track tab shows the number that was chosen.

- **1RM calculator** (`calc/OneRepMaxCalculator.kt`): a weight and reps give the estimated 1RM by `OneRepMax.estimate` (Brzycki below 10 reps, Epley from 10, one rep is the weight itself) and the table of 2RM to 15RM by `OneRepMax.weightForReps`, derived from the unrounded estimate. The values confirmed in the reference app hold: 59 x 8 gives 73.26 and 32 x 12 gives 44.8. No weight or no reps gives no result (the screen shows a hint, not zeros). Reps above 15 still give an estimate (Epley); the input stops at 100 reps (`OneRepMaxCalculator.MAX_REPS`), and the table stops at 15RM.
- **Set calculator** (`calc/SetCalculator.kt`): the weights of 50% to 100% of a maximum in steps of 5%, and one custom percentage from 1 to 200 (decimals allowed; a value outside shows no row and a message). A maximum of zero gives no rows.
- **The maximum** (`calc/CalculatorMaximum.kt`) is typed, or filled from the exercise's whole history with one tap: its **best estimated 1RM** (`PersonalRecords.estimatedRecords`, so the rep cap setting applies exactly as on the records screen) or its **heaviest weight** (the largest weight of a set with weight and reps, as in the actual records). A source without data is disabled. The calculator starts with the best estimate when there is one. Both are converted to the exercise's unit and shown with 2 decimals (`UnitConverter.toDisplayWeight`); the fixture bench press gives 98.19 and 90.
- **Rounding** (`calc/WeightRounding.kt`, choice `RoundingStep`, one stored setting shared by both calculators, saved in the backup): results are rounded to the nearest multiple of 2.5, 5 or 10, halves up (51.25 with steps of 2.5 is 52.5; 2.5 with steps of 5 is 5), in decimal arithmetic. The steps are numbers in the unit being shown (2.5 kg, or 2.5 lb). Without rounding a result is shown with 2 decimals, half up. Rounding is applied to the results only, never to the maximum or to the inputs.
- **Add to workout**: a chosen row and the reps typed for it (empty at first, at least 1) are saved through `SaveSetUseCase` as a set of the exercise on the day the training screen is open on, after the sets it already has that day. The set is an ordinary saved set: the record trophy and the "New personal record" notice come from the same rules as on the Track tab, and the calculator names it in its message when the setting is on.

## Exercise statistics

Implemented in `calc/StatisticsPeriod.kt` (the periods) and `calc/ExerciseStatistics.kt` (the numbers); the statistics screen of an exercise (PRG-04), reached from the training screen's menu, shows them. `ExerciseStatistics.of(type, sets, period, system)` is one pure function of an exercise's sets and the dates of a period; it needs no clock and no storage.

**Periods** (`StatisticsPeriods.span`, a `DateSpan` of two dates, both included). The screen is open on a day (the day of the training screen it came from), and the periods are relative to it, not to today:

- **This workout**: that day.
- **Week**: the seven days of the calendar week that contains the day, starting on the weekday chosen in the settings (Monday, Saturday or Sunday). It is the calendar week, not the last 7 days. Tuesday 1 September 2026 is in 31 August to 6 September (Monday start), 30 August to 5 September (Sunday start) and 29 August to 4 September (Saturday start); a week may cross a month or a year.
- **Month**: the calendar month that contains the day, from its first to its last day (29 days in February of a leap year).
- **Year**: 1 January to 31 December of the day's year.
- **All time**: no limit.
- **Custom range**: a start and an end date, both included. A range whose start is after its end holds no date and gives the empty state, as the date range of the records screen does; a range with an open side (a start or end that was not given or could not be read from the saved state) is open on that side. The range the screen starts with is today (from the injected `Clock`) to today.

The screen shows the dates the period covers.

**What counts.** The sets of the exercise dated inside the period. A **workout** is a day with at least one set. A period with no sets has no statistics (`of` returns null) and the screen shows an empty state, not zeros.

**Definitions.** Weights are in kilograms and converted for display like everywhere else (the exercise's resolved unit, 2 decimals), distances in metres, times in seconds.

- **Sets**: the number of sets. **Reps**: the sum of the reps. **Total weight**: the sum of the weights. **Total distance**: the sum of the metres, shown in **one unit: the unit of the most recent set of the period** (latest date, then highest position in the day, then highest id), the rule `WorkoutTotals` uses for a workout. **Total time**: the sum of the durations.
- **Volume**: the sum of weight times reps (weight and reps only), summed before rounding to 4 decimals, like the History totals. A set without weight adds nothing to it.
- **Max weight, max reps, max distance, max time**: the highest value in one set. **Max set volume**: the highest weight times reps of one set. A maximum needs a value above zero; with none it is absent (a dash on the screen) and has no set behind it.
- **Best estimated 1RM**: the highest `OneRepMax.estimate` of the sets (Brzycki below 10 reps, Epley from 10). It uses **no rep cap**: this is the History tab's best estimate (`WorkoutTotals.bestOneRepMaxKg`), not the records screen's, whose "Most reps for the estimated 1RM" setting does not apply here. Sets without weight or without reps give no estimate (zero-weight sets are sets and reps, but add nothing to volume and give no estimate, the rule personal records use).
- **Max speed** and **best pace** (distance and time only): per set as `SetDetails` computes them: speed = distance in the unit / (time in hours) rounded to 2 decimals, pace = time / distance in the unit rounded to whole seconds (`m:ss`); a set with a zero distance or zero time has neither. The best pace is the **lowest**. All sets of the period are measured **in one unit**, so that they can be compared: the unit of the period's most recent set, km or mi when that set was entered in km or mi and otherwise the app's unit system (km/h and min/km, or mph and min/mi, `SetDetails.paceUnitFor`); `SetDetails.speedAndPaceIn` computes a set in a given unit. With every set in the same unit this is exactly what the History tab shows for each set. The fastest set and the best pace can be different sets (the speed is rounded to 2 decimals, the pace to a second).
- **The set behind a maximum**: each maximum or best names its set. Tied values are compared at the stored 4 decimals, and the **earliest** set wins by the notion personal records use: date, then position within the day, then id. Tapping the value shows the set's date and its values in the row format of the app.

**Per type.** A statistic exists only for a value the type records; workouts and sets always exist.

| Type | Totals | Maxima and bests |
|---|---|---|
| weight and reps | reps, volume | max weight, max reps, max set volume, best estimated 1RM |
| weight | total weight | max weight |
| reps | reps | max reps |
| distance | total distance | max distance |
| time | total time | max time |
| weight and distance | total weight, total distance | max weight, max distance |
| weight and time | total weight, total time | max weight, max time |
| reps and distance | reps, total distance | max reps, max distance |
| reps and time | reps, total time | max reps, max time |
| distance and time | total distance, total time | max distance, max time, max speed, best pace |

Weights are shown in the exercise's resolved unit (`WeightUnitRules.resolve`), so an exercise in pounds shows pounds in a metric app. The period and an open "set behind it" panel are kept in the saved state (rotation and the app being restored). Tested in `FixtureStatisticsTest` against the hand-worked values of `FixtureStatistics`, in `StatisticsPeriodsTest` and in `ExerciseStatisticsTest`.

## Exercise graphs

Implemented in `calc/GraphSeries.kt` (the series), `calc/GraphRange.kt` (the ranges) and `calc/TrendLine.kt`; the Graph tab of the training screen (PRG-03) shows them. `GraphSeries.of(type, sets, metric, span, repCount, weightSystem, appSystem)` is one pure function from an exercise's sets, a metric, a range of dates and the unit context to a list of points; it needs no clock and no storage. The metrics are the enum `GraphMetric` (its stored codes never change) and each is offered only for the exercise types that record what it is computed from; a metric that does not apply to the type has no points.

**Points.** A series has **one point per day that has a qualifying set** (a day is a date with at least one set of the exercise inside the range), ordered by date; a day without a qualifying set has no point, so the line spans the gap rather than dropping to zero. A value must be above zero to qualify, as in the records and the statistics: a set without weight gives no estimate and no weight point, a day without any distance gives no distance point. The x position of a point is its date (the graph is a time axis: a gap of three weeks is three times as wide as a gap of one week). Values are converted to the unit shown and rounded for display (2 decimals, half up, `UnitConverter.toDisplayWeight`, `DistanceConversion.toDisplay`), so what is plotted is what the tapped point shows.

**Definitions** (a "day" below means the sets of the exercise on that date inside the range):

| Metric | Value of a day | Unit on the axis |
|---|---|---|
| Estimated 1RM | the best `OneRepMax.estimate` of the day's sets (`WorkoutTotals.bestOneRepMaxKg`); **no rep cap** (the setting of the records screen does not apply), as the History tab and the statistics do | the exercise's weight unit |
| Max Weight | the heaviest weight of one set | weight unit |
| Workout Volume | the sum of weight times reps (`WorkoutTotals.volumeKg`, summed before rounding) | weight unit |
| Workout Reps | the sum of the reps (`WorkoutTotals.reps`); a bodyweight set counts | reps |
| Max Reps | the most reps in one set | reps |
| Weight for a chosen rep count | the heaviest weight among the sets of **exactly** that many reps; no point on a day without such a set | weight unit |
| Rep Maxes | not a time series, see below | weight unit |
| Max Distance | the longest distance of one set | distance unit |
| Max Time | the longest time of one set | seconds, shown `h:mm:ss` |
| Max Speed | the highest speed of one set (`SetDetails.speedAndPaceIn`) | km/h or mph |
| Max Pace | the **lowest** pace of one set | min/km or min/mi, shown `m:ss` |
| Total Distance | the sum of the distances in metres (`WorkoutTotals.distanceMetres`) | distance unit |
| Total Time | the sum of the times (`WorkoutTotals.durationSeconds`) | seconds, shown `h:mm:ss` |

**Which metrics per type** (the rows of `GraphMetric.needs`): weight and reps: Estimated 1RM, Max Weight, Workout Volume, Workout Reps, Max Reps, Weight for reps, Rep Maxes; distance and time: Max Distance, Max Time, Max Speed, Max Pace, Total Distance, Total Time; weight and distance: Max Weight, Max Distance, Total Distance; weight and time: Max Weight, Max Time, Total Time; reps and distance: Workout Reps, Max Reps, Max Distance, Total Distance; reps and time: Workout Reps, Max Reps, Max Time, Total Time; weight: Max Weight; reps: Workout Reps, Max Reps; distance: Max Distance, Total Distance; time: Max Time, Total Time. Estimated 1RM, Workout Volume, Weight for reps and Rep Maxes need both weight and reps, Max Speed and Max Pace need distance and time.

**Units.** Weights are in the exercise's resolved weight unit (`WeightUnitRules.resolve`), so an exercise in pounds is drawn in pounds in a metric app; the axis names the unit. Distances, speeds and paces follow the rules of the statistics, with **one unit for the whole series**: the unit of the **most recent set inside the range** (latest date, then position in the day, then id), so that its points can be compared. A set entered in km or mi keeps that unit; a distance entered in m or ft is shown in m or ft, and its speed and pace use the app's unit system (`SetDetails.paceUnitFor`: km/h and min/km in metric, mph and min/mi in imperial). **Mixed distance units**: a day's sets are summed in metres whatever unit they were entered in (the `WorkoutTotals` rule) and converted to the series' unit; a series whose range holds sets entered in km and in mi is shown in the unit of the latest one, and the same range cut short can therefore show another unit. Without any set in the range the unit is the app's default (`DistanceUnit.defaultFor`).

**Pace: lower is better.** The pace of a day is its lowest set pace. The axis of Max Pace is turned upside down (`GraphSeries.lowerIsBetter`) so that a faster pace is higher in the graph, like every other metric where up is better; the axis is labelled with the unit and values on it and in a tapped point are shown as `m:ss`.

**Rep Maxes** are not a time series: for each rep count from 1 to 15, the heaviest weight lifted for exactly that many reps inside the range, the earliest of ties, drawn against the rep count (x is the rep count, not a date). It is `PersonalRecords.actualRecords` of the sets in the range, the same function as the records screen's actual records, limited to 1 to 15 reps (a rep count nobody lifted has no point; a record that is "faded" by a heavier set at more reps is still drawn). A tapped point shows the weight, the rep count and the day the record was lifted.

**The chosen rep count** of Weight for reps is 1 to 15. It starts at the exercise's most frequent rep count among its sets with a weight and 1 to 15 reps (`GraphRepCounts.default`, the lower one of equally frequent counts), and 5 when there are none. The choice is kept in the saved state of the tab.

**Ranges** (`GraphRanges.span`, a `DateSpan`, both days included). 1 month, 3 months, 6 months and 1 year end **today** (the injected `Clock`) and start the **same day of the month** that many months back (a year is 12 months); when that month has no such day the start is its last day: three months before 31 May is 28 February, one month before 31 March 2028 is 29 February, one year before 29 February 2028 is 28 February 2027. All is open on both sides. A custom range is the start and end the user chose, both included; a start after the end holds no date and gives the empty state, and an open side is open, as on the statistics screen. The custom range starts as today to today.

**The trend line** (`TrendLine.of`) is the ordinary least-squares line through the points in range, `y = a + b x` with x the day number (`LocalDate.toEpochDay`; the rep count for Rep Maxes), `b = sum((x - mean x)(y - mean y)) / sum((x - mean x)^2)` and `a = mean y - b mean x`, computed on x relative to its mean. It needs **at least two points at two different x**; fewer points, or all points on one x, give no line (nothing is drawn, not a flat line). It is drawn from the first to the last point.

**First shown.** The exercise's stored default graph when it applies to its type (`Exercise.defaultGraph`), otherwise the first metric of its type. Choosing another metric on the tab never changes the stored default; that is set in the exercise editor.

**Options** (stored settings, `GraphOptions`, applied to the graph of every exercise): show points (on by default), trend line (off), start the y-axis at zero (off). A graph with a single point draws that point even when points are off. With the axis not starting at zero it spans the lowest to the highest value with a small margin; a single value or equal values get a margin around them.

Tested in `FixtureGraphSeriesTest` (every case of `FixtureGraphs` against the fixture dataset, with the hand-worked sums in its comments), `GraphSeriesTest`, `GraphRangesTest` and `TrendLineTest`.

## Analysis

Implemented in `calc/WorkoutBreakdown.kt` (the figures and shares), `calc/AnalysisPeriods.kt` (stepping and drilling through periods), `calc/YearlyComparison.kt` and `calc/WorkoutDurationSeries.kt`; the analysis screen (PRG-06), reached from the menu of the home screen, shows them in three views: the breakdown, the yearly comparison and the workout duration. All of them are pure functions of the logged sets (and of the finished workout times); the repositories only read them (`observeSetsBetween` for a range of dates, `getWorkoutDates`, and `GetWorkoutDurationsUseCase` for the times), the sums, shares, averages and the bucketing into periods and months are done in the domain.

**The four figures** (`BreakdownFigures`), over a group of sets:

- **Workouts**: the number of days with at least one set of the group. A day with sets of two exercises is one workout, and the **total** number of workouts is the number of days with any set. A day with sets of two categories is a workout of each category and one of the total, so **the shares of the workouts of the categories need not add up to 100 percent** (they add up to more when days have sets of several categories). The same holds one level down: the workouts of the exercises of a category are counted against the days the category has.
- **Sets**: the number of sets. **Reps**: the sum of the reps of the sets of exercises whose type records reps (every set that has reps counts, whatever else the exercise records: jumping jacks, push-ups and broad jumps as well as weight and reps).
- **Volume**: the sum of weight times reps over the sets of weight-and-reps exercises only, in kilograms and summed before rounding to 4 decimals, like the History totals and the exercise statistics. It is shown in the app's unit (kg or lb, `UnitConverter.toDisplayWeight`, here as a whole number); an exercise's own weight unit does not matter, since a total over exercises has one unit. A set of an exercise that is not weight and reps adds nothing to it.

**Share** of a row = its figure divided by the total's, times 100, rounded half up to one decimal; 0 when the total's figure is 0 (cardio only has no volume). Shares of sets, reps and volume of the categories of one period add up to 100 (up to rounding).

**The breakdown** (`WorkoutBreakdowns.byCategory`, `byExercise`): for the sets dated inside a period, one row per category with sets, its figures and its shares of the total, ordered by id (the screen lists them by the figure the user chose, highest first, equal figures by id: `Breakdown.rowsBy`). Opening a category gives the same for its exercises, where the **total is the category's own figures** (so its shares are the exercise's part of that category's training). A period with no sets gives no breakdown (the screen shows an empty state, not zeros), as does a custom range whose start is after its end.

**Periods.** The same calendar periods as the exercise statistics (`StatisticsPeriods.span`; see "Exercise statistics"): a calendar week starting on the weekday chosen in the settings, a calendar month, a calendar year, or a custom range of two dates, both included (an open side is open). The screen opens on the month of today. The arrows step by a week, a month or a year (`AnalysisPeriods.step`; the day of the period just moves, so the period is always the calendar one) and the next arrow is off when the period already ends on or after today (`hasNext`); a custom range has no arrows.

**Drilling down** (`AnalysisPeriods.children`). A year lists its twelve months and a month lists its **calendar weeks that have a day in it**: the first week may start in the month before and the last may end in the month after, and each week is whole. The figures of a month or a week in the list are exactly the figures of the breakdown that opens when it is tapped (a week is always its whole seven days), so a week that lies in two months shows the same figures from either month, and the weeks of a month do not add up to the month's figures. Back goes up one level at a time: out of a category, then from the week to the month, from the month to the year. Choosing another period kind ends the drill-down. The list is not shown inside a category.

**Yearly comparison** (`YearlyComparisons.of`). For each chosen year, the four figures of each of its twelve calendar months (a day belongs to the month it is dated in), over the sets of the exercises the filter lets through: all, one category, or one exercise (an exercise wins over a category). The figures of a year are the sum of its months (`YearMonths.total`), which is exact for the workouts too since a day lies in one month. The screen shows one figure at a time as grouped bars per month, one bar per year, with the volume in the app's unit, and a table with the numbers under it. It starts with last year and this year; years can be ticked and unticked (at least one stays, at most four are shown: `AnalysisPeriods.toggleYear`), the years offered are those with a workout plus this year and last year (`yearsToOffer`). A comparison in which no chosen year has a set is empty and the screen says so instead of drawing zeros.

**Workout duration** (`WorkoutDurationSeries.of`). One point per day that has a **finished** workout time (end minus start, see "Workout time"), inside the range, by date; a timer that is still running has no duration and is left out, also of the average. The **average** is the sum of the durations divided by the number of points, rounded half up to a whole second, and is shown as a number (`h:mm:ss`) and as a dashed horizontal line across the graph. A duration of zero seconds (a clock set back) is a point like any other. The range works like the exercise graphs (`GraphRange`, `GraphRanges.span`: 1, 3, 6 months, 1 year, all, custom). The graph plots minutes from zero.

**What is kept.** The view, the period, the drill-down path, the open category, the figure, the years, the filters and the duration range are kept in the saved state (rotation and the app being restored); none is a setting.

Tested in `WorkoutBreakdownTest`, `AnalysisPeriodsTest`, `YearlyComparisonTest` and `WorkoutDurationSeriesTest` against the hand-worked values of `FixtureAnalysis`, which also lists the sums.

## Fixture dataset

`FixtureDataset` in the test fixtures of `:core:domain` (`io.github.tobinstultiens.setsmith.core.domain.fixture`) is the dataset with known expected values that every calculation is tested against; later calculations (graphs, statistics) are tested against it too (`FixtureGraphs` next to it holds the expected graph series of the bench press, squat, run and four more exercises, with the sums in its comments; it adds no set), so add to it rather than inventing a second dataset. It holds eleven exercises (`FixtureAnalysis` next to it holds the expected breakdowns of the categories and exercises for several periods, the monthly figures of the yearly comparison and five workout times, with the sums in its comments; `FixtureStatistics` next to it holds the expected statistics of every exercise over all time and of the bench press, run, farmer walk and jumping jacks for several periods, with the sums in its comments; the sets of 29 August to 5 September, with weeks that straddle August and September under each week start, were added for it and change no record), one of each of the ten types plus a second weight-and-reps exercise in pounds, with sets from August to November 2026: ties, faded records, a deload week, bodyweight (zero weight) sets, sets above the default rep cap of 15, and weights typed in pounds. Its comment explains each set, and the expected records (`benchActualRecords`, `squatActualRecords`, the date range variants), trophy ids (`expectedRecordSetIds`) and estimates (`benchEstimatedKg`, `squatEstimatedLb`) are written out by hand next to the sets; none is computed by the code under test. Use `FixtureDataset.exercises` and `FixtureDataset.sets` to fill a fake repository or a database, and `FixtureDataset.setsOf(exercise)` for one exercise. The numbers of the bench press: the best estimate is 90 kg x 4 = 90 / 0.9166 = 98.19 kg, 1RM to 15RM are 98.19, 95.46, 92.73, 90.00, 87.27, 84.54, 81.81, 79.08, 76.35, 73.64, 71.85, 70.13, 68.50, 66.95 and 65.46 kg; with the cap at 3 reps the best is 90 x 3 = 95.30. The squat's best, 255 lb x 3, is 115.6661 kg and 122.4758 kg estimated, shown as 270.01 lb.

## CSV export

Implemented in `core/domain/.../export` (`Csv`, `ExportFormats`, `WorkoutLayout`, `BodyLayout`, `CsvExportWriter`). The files are UTF-8 without a byte order mark, with a header row, CRLF line ends and RFC 4180 quoting: a field is quoted when it holds a comma, a double quote, a carriage return or a line feed (quotes doubled), and also when it starts or ends with a space or tab. Nothing depends on the device's locale.

- **Workout file**, columns `Date, Exercise, Category, Weight, Weight Unit, Reps, Distance, Distance Unit, Time, Set Type, Comment`: one row per set, by date, then the order of the exercises in that day's workout (see "Order of a day's workout"), then set order. Which cells are filled is decided by the exercise type: a value the type does not record is an empty cell (its unit cell too), a recorded zero is `0`. Weight is in the exercise's resolved weight unit (`WeightUnitRules.resolve`, the unit its screens show; `kg` or `lb`) and rounded like the screens (2 decimals, `UnitConverter.toDisplayWeight`); distance is in the unit the set was entered in (`m`, `km`, `mi`, `ft`) with the same rounding as the screens (`DistanceConversion.toDisplay`); time is `h:mm:ss` with the hours unlimited (`26:05:09`); `Set Type` is the set type's name (`Normal`).
- **Body tracker file**, columns `Date, Time, Measurement, Value, Unit, Comment`: one row per entry, by date and time, then the order of the measurements in the body tracker. The value is in the unit the body tracker shows (`MeasurementConversion.toShown`, 2 decimals), time is `HH:mm`.
- Numbers use a decimal point, no thousands separator and no trailing zeros; dates are ISO (`2026-12-02`).
- **Formulas**: a text cell (exercise, category, measurement name, unit text, comment) that starts with `=`, `+`, `-`, `@`, a tab or a carriage return gets a single quote in front, so a spreadsheet does not run it. Numeric columns are never changed.
- **Date range**: optional start and end, both inclusive; no start or no end leaves that side open. A body entry belongs to the day of its date and time. An empty result is still a file with the header row.
- No byte order mark: Excel for Windows may show non-ASCII text wrongly when it opens the file by double-click; import it as UTF-8 (Data, From Text/CSV) there. LibreOffice, Google Sheets and Numbers read it as UTF-8.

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

## Stepping a value with plus and minus

`Stepping.step(current, delta)` adds `delta` (negative to subtract) in decimal arithmetic, rounds to 2 decimals and never returns less than zero, so repeated steps of 0.1 or 2.5 do not pick up floating point error. The weight steps by the weight increment (default 2.5 kg in metric, 5 lb in imperial, `WeightIncrement`, stored per unit system in the settings); reps step by 1.

## Which sets may be saved

`SetValidation.validate(type, set)`: among the values the exercise type records (weight, reps, distance, time) at least one must be above zero and none may be below zero. A set with weight 0 and reps above 0 is valid (bodyweight work); weight 0 and reps 0 is not.

## Pre-filling the input fields

`GetInitialSetValuesUseCase`: when the training screen opens, the fields take the values of the last set the exercise already has on that day; with no sets that day, the first set of the exercise's most recent earlier workout; with no earlier workout, they are empty. After saving, the fields keep the saved values.

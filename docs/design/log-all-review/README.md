# Log all review in set columns (#144)

Screenshots of the routine day's "Log all" review after its sets moved to the
training screen's columns. All were taken on the `setsmith_current` emulator at
360 dp wide. The routine day "Upper" has two exercises:

- Lat Pulldown: 2 sets of 60 kg × 8–12 reps, target effort 8, set 1 with two
  planned drops (70 %, 50 %).
- Barbell Bench Press: 2 sets of 102.5 kg × 5 reps and a third set with no values.

| File | What it shows |
| --- | --- |
| `01-before-running-text-light.png` | Before (main): each set as running text "60 kg × 8–12 reps" in a `SetRow`. |
| `02-light-font-1.0-missing-value.png` | After, light, font 1.0: values in columns, the range in the reps column, "@8" in the marks column, the drops as a line under the values, the empty set tinted with dashes and "A value is missing". |
| `03-light-unticked-and-edited.png` | Bench set 2 unticked (exercise box partly ticked), set 3 changed to 100 kg × 6 reps; the button reads "Log 4 sets". |
| `04-dark-lb-missing-value.png` | Dark, units in lb (132.28 lb, 225.97 lb), opened after the "Already logged" warning. |
| `05-light-font-1.3.png` | Light, font 1.3: the columns still fit on one line. |
| `06-dark-font-1.3.png` | Dark, font 1.3. |
| `07-dark-font-2.0-gives-way.png` | Dark, font 2.0: the reps and the target move to a second line, as every set row does at large fonts; nothing is cut. |
| `08-copy-workout-review-already-columns.png` | The copy-workout review, unchanged by #144: it already used column rows. |

# Effort row and marker: as built (EFF-02)

Screenshots of the built screens of issue 164, taken on the emulator `setsmith_current` (API 37) at 360 x 640 dp (`wm density 480` on a 1080 x 1920 screen), scaled to 540 px wide. Font scale 1.0 unless named. The mock-ups are one folder up ([`../README.md`](../README.md)). These show the Track tab before EFF-07 (#190), which replaced its effort row with a chip on the Reps line ([`../../effort-chip/README.md`](../../effort-chip/README.md)).

| File | What it shows |
|---|---|
| [`track-row-empty-light.png`](track-row-empty-light.png) | Track tab, weight and reps, the effort row empty between the reps and Save / Clear; everything on screen without scrolling. |
| [`track-effort-chosen-light.png`](track-effort-chosen-light.png) | The same with 8 chosen: filled in the accent colour. |
| [`track-saved-set-selected-dark.png`](track-saved-set-selected-dark.png) | Dark theme: set 1 selected shows its effort 8 in the row, Update / Delete below; the sets show "@8" and "@9" before the trophy, set 3 has none. |
| [`track-time-only-light.png`](track-time-only-light.png) | A time-only exercise (Plank): the row under the time fields, 10 chosen, the saved set "1:00 @10". |
| [`home-markers-dark.png`](home-markers-dark.png) | Home screen, dark: the marks in both exercise blocks. |
| [`history-day-panel-markers-light.png`](history-day-panel-markers-light.png) | History tab with the day panel open: the marks on the day's sets; the panel itself is unchanged. |
| [`share-tick-list-markers-light.png`](share-tick-list-markers-light.png) | The share review's tick list with the marks. The text it shared was "1. 60 kg × 8 @8", "2. 60 kg × 7 @9", "3. 60 kg × 6", "1. 1:00 @10". |
| [`settings-track-effort-light.png`](settings-track-effort-light.png) | Settings, Workout section: "Track effort" with its one-line scale explanation, after "Skip empty days". |
| [`track-effort-off-light.png`](track-effort-off-light.png) | Track tab with "Track effort" off: no row, no marks; the stored efforts come back when it is turned on. |
| [`track-font-1.3-light.png`](track-font-1.3-light.png) | Font scale 1.3: "Effort" and the five choices still on one line, nothing cut, Save / Clear on screen. |

# Drop sets: as built (EFF-03)

Screenshots of the built screens of issue 165, taken the same way (emulator `setsmith_current`, 360 x 640 dp, scaled to 540 px wide, font scale 1.0 unless named). The day: Barbell Bench Press, set 1 60 kg x 8 at effort 9, set 2 62.5 kg x 8 (a record), and two drops of set 2 at 70% and 50% (42.5 kg x 8, 30 kg x 6).

| File | What it shows |
|---|---|
| [`drops-track-chain-light.png`](drops-track-chain-light.png) | Track tab: Save, Drop (outlined, accent) and Clear in one row; the two drops under set 2 with the arrow, "drop" at the row end and the light tint. |
| [`drops-drop-to-light.png`](drops-drop-to-light.png) | The "Drop to" pop-up from set 2: "From set 2, 62.5 kg. Rounded to your weight step.", the steps 70% 42.5 kg, 50% 30 kg, 30% 17.5 kg, Cancel. |
| [`drops-drop-state-dark.png`](drops-drop-state-dark.png) | Dark theme, the drop state after 50% (on a day with one set of 60 kg): "50% of 60 kg", "as many as you can", "Effort" with "Drop of set 1: to failure" under it and "Not a drop" at the end of its row, Save drop. |
| [`drops-drop-selected-light.png`](drops-drop-selected-light.png) | The second drop selected: its values in the fields, no effort row (a drop has no effort), Update, Drop and Delete. |
| [`drops-delete-set-with-drops-light.png`](drops-delete-set-with-drops-light.png) | Delete with set 2 selected: "Delete set?" and "This set and its 2 drops will be removed from the workout." |
| [`drops-history-light.png`](drops-history-light.png) | History tab: the chain under set 2; the day counts 2 sets, and its volume (1,500 kg) includes the drops. |
| [`drops-settings-row-light.png`](drops-settings-row-light.png) | Settings, Workout section: "Drop steps" after "Track effort", the board's summary (it wraps to three lines at 360 dp) and "70 · 50 · 30%" at the end. |
| [`drops-settings-dialog-light.png`](drops-settings-dialog-light.png) | The Drop steps dialog: one line of explanation, a row per step with minus, plus and Remove, Add step, Cancel and OK. |
| [`drops-track-chain-dark.png`](drops-track-chain-dark.png) | The Track tab of the first picture in the dark theme. |
| [`drops-track-font-1.3-light.png`](drops-track-font-1.3-light.png) | Font scale 1.3: the three buttons still on one line. The drop rows' values sit about 4 dp left of the set rows' (the word "drop" is wider than the effort column at this size); at 1.0 they line up. |

Also looked at on the device and not kept: the home screen and the share review's tick list with the chain (light and dark; a drop has no box in the tick list), the drop state in light, the pop-up and the dialog in dark.

# Planned sets: as built (EFF-06)

Screenshots of the built screens of issue 168, taken the same way (emulator `setsmith_current`, 360 x 640 dp, scaled to 540 px wide, font scale 1.0 unless named). The days come from "Log all" of a routine day with Barbell Bench Press (60, 62.5, 65 kg; for 8, 8, 6 or 8, 8, 8 reps) and Barbell Squat (3 x 100 kg for 5). The rep range, the target text, the dashed ring, the planned drop row and "Try" are issues 166 and 167, not this one.

Planned rows are drawn in the theme's planned grey (`plannedColor`: `#687272` light, `#8A9494` dark) since the review of pull request 175. The first four pictures were taken after that change. The four marked "earlier grey" were taken before it and show planned rows in `onSurfaceVariant`, which reads darker; the rest of what they show has not changed.

| File | What it shows |
|---|---|
| [`planned-home-counts-light.png`](planned-home-counts-light.png) | Home screen with "Mark sets complete" on and the workout timer running (0:00:23): set 1 done and ticked in the normal text colour, sets 2 and 3 planned in a visibly lighter grey and in italics, "1/1, 2 planned" as the block's trailing text, the foot line "Grey rows are planned by the routine. They count once you save them." under the block. |
| [`planned-track-standing-light.png`](planned-track-standing-light.png) | Track tab of a day with only planned sets, "Mark sets complete" on: the form stands on set 1 by itself (60 kg, 8); Save, Drop (off: no done set yet) and Clear; the three planned rows numbered 1 to 3 in the lighter grey and italics, each with its box, the foot line under them. |
| [`planned-track-ticked-dark.png`](planned-track-ticked-dark.png) | Dark: set 1 ticked, which made it done (normal colour, box ticked); the form stands on set 2 (62.5 kg, 8) and Drop is on; sets 2 and 3 in the dark planned grey, clearly dimmer than set 1. The workout timer kept running after this tick. |
| [`planned-track-row-tapped-light.png`](planned-track-row-tapped-light.png) | Planned set 3 tapped: the row tinted as selected and its values drawn in `onSurfaceVariant` (the planned grey has too little contrast on the tint), still in italics; its values in the form; Save, Drop (off) and Delete. Tapping it again puts the form back on set 2, without the tint. |
| [`planned-track-last-saved-light.png`](planned-track-last-saved-light.png) | The last planned set saved: every row done with its trophy, the form keeps the last values (65 kg, 6) for adding sets; the foot line is gone (the notice covers the bottom). No planned row, so the colour change does not show here. |
| [`planned-track-lb-drop-ticks-dark.png`](planned-track-lb-drop-ticks-dark.png) | Earlier grey. Dark, pounds, "Mark sets complete" on: squat set 1 done and not ticked, set 2 planned with its box, set 3 done and ticked (it was planned and became done by its tick), a drop of 155 lb under set 3 (Drop from the form standing on set 2 dropped from set 3, the last done set) with its empty place instead of a box, the foot line. |
| [`planned-calendar-planned-only-light.png`](planned-calendar-planned-only-light.png) | Calendar on a day with only planned sets: no mark on the day, the month counts 0 workouts, the day panel says there is no workout. |
| [`planned-share-tick-list-dark.png`](planned-share-tick-list-dark.png) | Earlier grey. Share review, dark: squat set 2 planned in italics with no box (the shared text leaving it out is shown by `ShareWorkoutScreenTest`, not on the device); done sets and the drop as before. The lb weights cut off in the narrow first column ("132.2…") are not part of this issue; they are tracked on #173. |
| [`planned-remove-question-dark.png`](planned-remove-question-dark.png) | Earlier grey (behind the dialog's scrim). Home menu "Remove planned sets", dark: "Remove planned sets?" and "The 1 planned set of this day will be removed. Done sets stay." with Cancel and Remove. After Remove the menu no longer offers it. |
| [`planned-home-font-1.3-light.png`](planned-home-font-1.3-light.png) | Earlier grey. Font scale 1.3, a day with only planned sets: "3 planned" at the end of each block, the exercise names cut ("Barbell Ben…") to make room for the category and the count, the planned rows and the foot line whole. |

Also looked at on the device and not kept: the Track tab standing on a set and with a row tapped in the other theme, the home screen in dark with the new grey, TalkBack's reading of a planned row ("2, planned, 62.5 kg, 8 reps") and of the count ("0 of 1 sets done, 2 planned"), the home menu with "Remove planned sets", the Track tab at font scale 1.3 (the three buttons on one line, the foot line below the rows), and the workout timer on a routine day: ticking planned set 1 and then set 2 left it running, ticking set 3 stopped it.

# Routine planning: as built (EFF-04)

Screenshots of the built screens of issue 166, taken the same way (emulator `setsmith_current`, 360 x 640 dp, scaled to 540 px wide, font scale 1.0 unless named). The routine "Upper Lower", day "Upper": Lat Pulldown with three sets of 50 kg for 8–12 reps at target 8, the third with a 50% drop; Barbell Row with one set of 60 kg for 8 and drops to 70% and 50%. The paragraph under the plan list of the board (`Plan.dc.html`) is left out on purpose: it explained the mock-up to the owner.

| File | What it shows |
|---|---|
| [`plan-form-adding-light.png`](plan-form-adding-light.png) | The plan form while adding: "Upper Lower, day Upper" under the name, no Save in the top bar; the weight with "empty: from your last workout", the reps as 8 to 12 on one row with their own minus and plus, Effort with "target for this set" wrapped under it beside the five choices (8 chosen), Drops with "after this set" and 50% on, Add and Clear; two sets listed as "50 kg × 8–12 reps" with "@8" at the end. |
| [`plan-form-selected-dark.png`](plan-form-selected-dark.png) | Dark: set 3 selected (tinted row): its values in the fields, Update and Delete; its line has "then drop to 50%" under it. |
| [`plan-use-for-all-light.png`](plan-use-for-all-light.png) | "Use for all sets" from the menu with set 1 selected while set 2 plans 10–12 at 9: "Use for all 3 sets?", what it copies and what it keeps, Cancel and "Use for all". After it every set read 8–12 @8 and set 3 kept its drop. |
| [`plan-day-view-light.png`](plan-day-view-light.png) | The routine screen: under each exercise its planned sets as the same lines, the drops on a second line, the set counts at the end. |
| [`plan-review-light.png`](plan-review-light.png) | The "Log all" review with the same lines, the targets and the drops, every set ticked, "Log 4 sets". |
| [`plan-track-targets-light.png`](plan-track-targets-light.png) | Track tab standing on planned set 1: the Reps label line ends in "target 8–12", "target 8" under "Effort" with 8 ringed in dashes, nothing higher than without targets; the planned rows show the range, the planned drop is the grey row with the arrow, 25 kg, "–" and "50%". |
| [`plan-track-targets-dark.png`](plan-track-targets-dark.png) | The same in the dark theme. |
| [`plan-track-drop-state-light.png`](plan-track-drop-state-light.png) | Set 3 saved at 52.5 kg (a record): the form went by itself to its planned drop, "50% of 52.5 kg", 25 kg (the drop weight rule from the weight just saved, not the 50 kg planned), "as many as you can", "Not a drop", Save drop. The record notice ("New personal record") came only once the drop was saved. |
| [`plan-track-drop-state-dark.png`](plan-track-drop-state-dark.png) | Dark, the drop state entered by itself after set 3 at 50 kg. "Not a drop" then left it: the drop stayed grey and the form went back to 50 kg × 8. |
| [`plan-form-font-1.3-light.png`](plan-form-font-1.3-light.png) | Font scale 1.3: the two reps values still on one row (about 4 dp from each edge), the notes wrap beside their choices, nothing cut. |

Also looked at on the device and not kept: the home screen with the planned range rows and planned drops (light and dark), the day view and review in the other theme, the plan form for Barbell Row with 70% and 50% on, the Track tab of Barbell Row in the drop state at 70% of 60 kg (42.5 kg) and after "Not a drop" (in the first build the form kept the drop's 42.5 kg and 0 reps; it now goes back to the set's values), and the saved drop with the record notice released after it. Not looked at on the device: TalkBack (covered by `TrackTabPlanTest` and `PlanFormScreenTest`), rotation of the review (covered by `LogRoutineDayViewModelTest`), the rest timer and the superset jump waiting for the drops (covered by `TrainingViewModelPlannedDropsTest`; the rest timer's auto start was off on the device).

# Suggested next weight: as built (EFF-05)

Screenshots of the built screens of issue 167, taken the same way (emulator `setsmith_current`, 360 x 640 dp, scaled to 540 px wide, font scale 1.0 unless named). The routine "Push", day "Upper", every set planned for 8–12 reps: Barbell Bench Press 3 x 60 kg, Dumbbell Bench Press 3 x 20 kg, Incline Barbell Bench Press 3 x 40 kg each with a 50% drop. Logged with "Log all" yesterday and done as 12, 12, 12 (bench), 10, 7, 9 (dumbbell) and 12, 10, 9 with drops of 6, 5, 4 reps (incline); then logged again today.

| File | What it shows |
|---|---|
| [`suggest-up-light.png`](suggest-up-light.png) | Today, Barbell Bench Press, the form on planned set 1 (60 kg): "Try 62.5 kg" at the end of the Weight label line, no taller than the line without it. TalkBack reads "Suggested weight 62.5 kg, last time every set reached 12 reps"; the touch area is 48 dp high. Tapping it put 62.5 in the weight and nothing else; Save stored set 1 at 62.5 kg and the form went to set 2, which offers the chip again. |
| [`suggest-down-light.png`](suggest-down-light.png) | Dumbbell Bench Press, where set 2 stayed at 7 reps: "Try 17.5 kg", read as "Suggested weight 17.5 kg, last time a set stayed below 8 reps". |
| [`suggest-up-dark.png`](suggest-up-dark.png) | Dark: the chip on set 2 after set 1 was saved at 62.5 kg. |
| [`suggest-font-1.3-dark.png`](suggest-font-1.3-dark.png) | Font scale 1.3, dark: the chip stays on the label line beside "Weight (kg)", nothing cut. |
| [`suggest-lb-light.png`](suggest-lb-light.png) | Pounds: 60 kg shows as 132.28 lb and the chip adds the app's pound step: "Try 137.28 lb". |
| [`suggest-settings-row-light.png`](suggest-settings-row-light.png) | Settings, Workout section: "Suggest the next weight" after "Drop steps", the board's text, on by default. |

Also looked at on the device and not kept: Incline Barbell Bench Press (12, 10, 9: neither rule holds) shows no chip, nor does its drop state; the Track tab with the setting off shows no chip; the day logged yesterday showed no chip (no earlier workout). The extra checks of EFF-04 and EFF-06 in pounds with "Mark sets complete" and the rest timer's "Start automatically" on: ticking planned set 2 of the incline made it done and moved the form to its planned drop, the rest timer stayed at "Ready", and it started (1:30) once the drop was saved. Seen there and not part of this issue: the planned drop of a done set shows 45 lb (rounded to the step), the planned drop of a planned set 44.09 lb (half the planned weight, not rounded).

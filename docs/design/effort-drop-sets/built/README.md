# Effort row and marker: as built (EFF-02)

Screenshots of the built screens of issue 164, taken on the emulator `setsmith_current` (API 37) at 360 x 640 dp (`wm density 480` on a 1080 x 1920 screen), scaled to 540 px wide. Font scale 1.0 unless named. The mock-ups are one folder up ([`../README.md`](../README.md)).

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

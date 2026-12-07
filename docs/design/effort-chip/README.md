# Effort as a chip: example screen

Board A for EFF-07 (issue 190): the effort of a set as a chip at the end of the Reps line of the Track tab, with its choices in a pop-up, in place of the effort row under the inputs. The owner chose it on 7 December 2026 ("I guess A is the best one"). Like the other folders under `docs/design/` it is a **placement specification, not app code**: what sits where, in which order, with which sizes. Colours, type and component shapes come from the app's theme and its components ([`docs/style-guide.md`](../../style-guide.md): the components `EffortChip`, `EffortChoiceRow` and `LargeNumberStepper`).

- **1 px is 1 dp**, at the 390 dp wide frame of the file.
- **It needs the design canvas to render.** [`Main.dc.html`](Main.dc.html) is a `.dc.html` page written for a design canvas. It loads a `support.js` that is not part of the repository and does not render in a browser on its own. Read it as source: its inline styles and its `<style>` block are the specification.
- It is kept unchanged. Where the built screen differs, the list below and the style guide say so.

## What differs in the built screen

Where the board and the style guide differ, the app's theme and components are used. Everything not listed matches the board in order and structure: "Reps", "target 8–12" right after it, the chip "Effort · target 8" with its arrow at the end of the line, the inputs, then Save, Drop and Clear directly under them; the pop-up under the chip, ending where the line ends, with the five choices 6 to 10 and the target ringed.

1. **The pill** is 20 dp high (the text in `labelMedium` with 2 dp above and below, as the "Try" chip), not 26; its touch target is 48 dp high.
2. **The arrow** is the app's filled drop-down triangle (16 dp), not the board's drawn chevron.
3. **The pop-up** is the Material drop-down menu of the theme (its surface colour, corner and shadow), not a white card with 16 dp corners.
4. **"target 8–12"** stands 8 dp after "Reps" (board 6), the spacing step of the app.
5. **The choices** are 4 dp apart (board 6), as in the plan form's effort row, so the five 48 dp choices fit a 360 dp screen.
6. **An unchosen pill** has no fill: the dashed accent outline (target) or a 1 dp `outline` border (no target) on the screen's background.

## Not on the board

1. **Without a target** the chip reads "Effort" in the accent colour with a plain 1 dp `outline` border.
2. **Types without reps** carry the chip on the line of their last field: time, else distance, else weight. Weight only shows "Try 62.5 kg" first, then the chip.
3. **The drop state and a selected drop** show no chip: a drop has no effort. The drop state keeps its line "Drop of set 3: to failure" and "Not a drop".
4. **When the line does not fit** the chip moves to a second line of its own, 48 dp high, at the end; everything else stays on the label's line, "Try" included. At 360 dp the Reps line with "target 8–12" and "Effort · target 8" fits up to font scale 1.3 and moves at 2.0. The Weight line of a weight-only exercise with "Try" fits at 1.0 (on the device "Try 57.5 kg" and "Try 127.28 lb"; the tests also "Try 62.5 kg" and "Try 137.5 lb") and at 1.3 the effort chip moves to its own line under "Try", in kg and in lb, which adds that line to the form while a weight is suggested (screenshots 11 to 13). Such a line only occurs after an exercise planned with a rep range was changed to log weight only: the plan form gives a weight-only set no rep range, and the suggestion needs one.
5. **TalkBack** reads the chip as one button: "Effort, 9", "Effort, not set, target 8" or "Effort, not set", with the action "open the choices". In the pop-up the group is "Effort, 6 to 10" and the target is read "8, the target", as in the plan form.
6. **Closing the pop-up**: a choice closes it, a tap on the chosen one clears it and closes it, a tap outside or Back closes it without a change. It stays open over a rotation, with the choice unchanged.
7. **"Track effort"** keeps hiding all of it; its summary now says "Rate each set from 6 to 10. 10 is nothing left, 8 is two more reps possible."

## Screenshots of what is built

On the emulator at 360 dp (light unless named), all 540 px wide, in [`built/`](built/):

| File | What it shows |
|---|---|
| [`01-chip-with-target.png`](built/01-chip-with-target.png) | A routine set 8–12 with target 8: "Reps target 8–12" and the dashed chip "Effort · target 8"; Save, Drop, Clear directly under the inputs |
| [`02-popup-open.png`](built/02-popup-open.png) | The pop-up open under the chip, 8 ringed as the target |
| [`03-chosen.png`](built/03-chosen.png) | After choosing 9: the filled chip "Effort 9", the pop-up closed |
| [`04-saved-set-selected.png`](built/04-saved-set-selected.png) | The saved set selected: its row shows "@9", the chip "Effort 9", Update, Drop, Delete |
| [`05-no-target.png`](built/05-no-target.png) | An exercise without a plan: the plain chip "Effort" |
| [`06-time-only-no-reps.png`](built/06-time-only-no-reps.png) | A time-only exercise (Plank): the chip on the Time line |
| [`07-drop-state-no-chip.png`](built/07-drop-state-no-chip.png) | The drop state after saving set 1: no chip, "Drop of set 1: to failure" and "Not a drop" |
| [`08-font-1.3.png`](built/08-font-1.3.png) | Font scale 1.3: "Reps target 8–12" and "Effort · target 8" still on one line |
| [`09-dark-popup-open.png`](built/09-dark-popup-open.png) | Dark theme with the pop-up open |
| [`10-font-2.0-own-line.png`](built/10-font-2.0-own-line.png) | Font scale 2.0: the chip on its own line at the end, under "Reps target 8–12" |
| [`11-weight-only-try-kg-1.0.png`](built/11-weight-only-try-kg-1.0.png) | Weight only with a suggestion, font scale 1.0: "Weight (kg)", "Try 57.5 kg" and "Effort · target 8" on one line |
| [`12-weight-only-try-kg-1.3.png`](built/12-weight-only-try-kg-1.3.png) | The same at font scale 1.3: "Try 57.5 kg" stays on the label's line, the effort chip takes its own line at the end |
| [`13-weight-only-try-lb-1.3.png`](built/13-weight-only-try-lb-1.3.png) | The same in lb at font scale 1.3: "Try 127.28 lb" on the label's line, the effort chip on its own line |

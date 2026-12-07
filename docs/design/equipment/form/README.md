# Equipment in the exercise form: example screen

Board for EQP-02 (issue 195): the exercise form with a section "Equipment" between Category and "What you log", six chips, any number chosen. The owner saw it on 7 December 2026, after asking that an exercise can have several kinds of equipment. Like the other folders under `docs/design/` it is a **placement specification, not app code**: what sits where, in which order. Colours, type and component shapes come from the app's theme and its components ([`docs/style-guide.md`](../../../style-guide.md): the exercise editor row; the chips are those of the Category section).

- **1 px is 1 dp**, at the 390 dp wide frame of the file.
- **It needs the design canvas to render.** [`Editor.dc.html`](Editor.dc.html) is a `.dc.html` page written for a design canvas. It loads a `support.js` that is not part of the repository and does not render in a browser on its own. Read it as source: its inline styles and its `<style>` block are the specification.
- It is kept unchanged. The board is a sketch of the form, not a copy of it: only the new section and its place come from it; the form's other sections are the built form's.

## What differs in the built screen

The order, structure and text of the section are the board's: the heading "Equipment", six chips in the order Dumbbell, Barbell, Machine, Cable, Bodyweight, Kettlebell, wrapping, and under them the line "Choose every one it can be done with. None chosen: listed under Other." The chips take the look of the Category chips (the app's chip look: 48 dp touch target, chosen with the accent container fill and a heavier name) instead of the board's 32 dp pills with a solid accent fill.

## Not on the board

1. **A new exercise** starts with no chip chosen; the form does not guess from the name.
2. **Saving** always sends the chosen set (also none), so what the form shows is what is stored. A built-in exercise's equipment is changed like any other.
3. **TalkBack** reads the group as "Equipment" and each chip with its name and "Selected" or "Not selected".
4. **Save and new** starts the next exercise with none chosen.
5. **A larger font** wraps the chips onto more lines.

## Screenshots of what is built

On the emulator (Android 17, 411 dp wide), scaled to 540 px wide, in [`built/`](built/):

| File | What it shows |
|---|---|
| [`01-light-edit-two-chosen.png`](built/01-light-edit-two-chosen.png) | Light theme, an exercise reopened after saving: Barbell and Machine chosen, the line under the six chips |
| [`02-dark-farmers-walk.png`](built/02-dark-farmers-walk.png) | Dark theme, the built-in Farmer's Walk: Dumbbell and Kettlebell chosen |
| [`03-dark-font-1.3.png`](built/03-dark-font-1.3.png) | Dark theme at font scale 1.3: the chips wrap onto two lines and the line under them onto two, nothing clipped |


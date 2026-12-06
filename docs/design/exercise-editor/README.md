# Exercise editor: example screens

Two example screens of the exercise editor rework (issue 161, UI-14), option A of three mock-ups. The owner chose it on 6 December 2026 ("I like A."). The three mock-ups were A (a short form: name, category chips, four "what you log" toggles, the rest behind a closed "More options"; when editing, a favourite star in the top bar and a Defaults section), B (rows like Settings) and C (a quick-add sheet over the exercise picker). Like the layout rework's screens in [`../ui-rework/`](../ui-rework/README.md) they are a **placement specification, not app code**: what sits where, in which order, with which sizes. Colours, type and component shapes come from the app's theme and its components ([`docs/style-guide.md`](../../style-guide.md), the row "Exercise editor").

- **1 px is 1 dp**, at the 390 dp wide frame of the files.
- **They need the design canvas to render.** The files are `.dc.html` pages written for a design canvas; they load a `support.js` that is not part of the repository and do not render in a browser on their own. Read them as source: the inline styles and the small `<style>` block of each file are the specification.
- They are kept unchanged. Where the built screen differs, the table below and the style guide say so.

| Screen | File |
|---|---|
| New exercise: name, category chips, what you log with its sample set, a closed or open "More options" | [`New.dc.html`](New.dc.html) |
| Edit exercise: the same top half, notes and link, the "Defaults" rows, the star in the top bar | [`Edit.dc.html`](Edit.dc.html) |

## What differs in the built screens

Where the mock-up and the issue differ the issue wins; where the mock-up and the style guide differ the app's theme and components are used. Everything not listed matches the mock-up in order and structure.

1. **Chips and toggles** are 48 dp high (mock-up 44 and 48); the chosen chip and the chosen toggle share one look (accent container fill, a 2 dp accent outline, a bold name, and TalkBack's selected or on state), where the mock-up fills the chosen toggle solid. The "New" chip is outlined solid, not dashed. At font scale 1.15 and above the four toggles wrap to two rows of two so no name is cut.
2. **The sample set** is written with the app's set format ("60 kg × 8", "5 km · 25:00"), not the mock-up's "60 kg 8 reps".
3. **The weight unit** of the new page is the shared `SegmentedChoice` (a check mark in the chosen segment) with its label above it, not beside it, so "App (kg)" does not wrap.
4. **More options** opens by itself while Notes, Link or Rest time has an error, and then cannot be closed; Rest time is a row that opens the same dialog as the edit page's.
5. **Defaults rows** are the Settings list's rows (title and value, a chevron, a thin rule) opening a dialog or menu; "App default (2:00)" names the rest time the rest timer last used, which is what the app uses without an own one. The edit page keeps the hint "Pick one or two" (the mock-up has none there) and shows the "N sets are logged as ..." line only when sets exist.
6. **The star** is the top bar's own icon action before Save, filled and in the accent colour when on.

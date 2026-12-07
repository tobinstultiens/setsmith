# Effort and drop sets: example screens

Four example boards for effort, drop sets and planned targets (issue 163, the design of EFF-02 to EFF-06). The owner approved them on 6 December 2026 ("It has my approval"). Like the other folders under `docs/design/` they are a **placement specification, not app code**: what sits where, in which order, with which sizes. Colours, type and component shapes come from the app's theme and its components ([`docs/style-guide.md`](../../style-guide.md): the layout rule "Set columns" and the components `SetColumnsRow` and `EffortChoiceRow`).

- **1 px is 1 dp**, at the 390 dp wide frame of the files.
- **They need the design canvas to render.** The files are `.dc.html` pages written for a design canvas; [`canvas.json`](canvas.json) lays the four boards side by side. They load a `support.js` that is not part of the repository and do not render in a browser on their own. Read them as source: the inline styles and the `<style>` block of each file are the specification.
- They are kept unchanged. Where a built screen differs, the list below and the style guide say so.
- Screenshots of what is built are in [`built/`](built/README.md).
- **Replaced on the Track tab by EFF-07 (#190):** board 1's effort row under the inputs, and its "target 8" under "Effort", became a chip at the end of the Reps line with the choices in a pop-up (board A in [`../effort-chip/`](../effort-chip/README.md)). The plan form (board 3) keeps the effort row. The EFF-02 notes and screenshots below describe the row as it was built then.

| Board | File | Built by |
|---|---|---|
| 1 Training: the effort row, the "@8" marker, the target texts and the Drop button | [`Main.dc.html`](Main.dc.html) | the effort row and the marker: EFF-02 (#164); the Drop button, the drop state and the drop rows: EFF-03 (#165); the targets: EFF-04 (#166); the planned rows: EFF-06 (#168); the "Try" chip: EFF-05 (#167) |
| 2 Training: the Drop pop-up | [`DropSheet.dc.html`](DropSheet.dc.html) | EFF-03 (#165) |
| 3 Routine: planning the sets of an exercise | [`Plan.dc.html`](Plan.dc.html) | EFF-04 (#166) |
| 4 Settings: "Track effort", "Drop steps", "Suggest the next weight" | [`Settings.dc.html`](Settings.dc.html) | "Track effort": EFF-02 (#164); "Drop steps": EFF-03 (#165); "Suggest the next weight": EFF-05 (#167) |

## What differs in the built screens (EFF-02)

Where the mock-up and the style guide differ the app's theme and components are used. Everything not listed matches the mock-up in order and structure.

1. **The effort choices** are 4 dp apart (mock-up 6) and outlined in the theme's `outline` colour (mock-up #AEB8B8), so "Effort" still fits on the same line at font scale 1.3 on a 360 dp screen. At larger fonts the five choices move under the label instead of cutting it.
2. **The "@8" marker** is its own column before the record trophy, in the accent colour, and only takes room in a list where some set has an effort.
3. **TalkBack** names the group "Effort, 6 to 10" (mock-up "Effort, RPE 6 to 10"): the app does not use the term RPE anywhere else, and the issue asks for the group "Effort". Each choice is read as its number with "selected" or "not selected"; the mock-up's ", the target" belongs to the planned targets of a later issue.
4. **"Track effort"** sits in the Workout section after "Skip empty days", before "Track personal records".

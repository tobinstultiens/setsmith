# UI layout rework: example screens

Nine example screens of the layout rework (tracking issue 103), which the owner approved on 4 December 2026 as "exactly what I'm looking for in the UI". They are a **placement specification, not app code**: they fix what sits where, in which order, with which alignment, grid columns and sizes. Colours, type and icons come from the app's theme (the colours in the files are the light theme's and the type sizes are only close to the app's type scale). The rules they follow are in [`docs/style-guide.md`](../../style-guide.md#layout-rules).

- **1 px is 1 dp.** Every size in the files (heights, widths, paddings, gaps, grid columns) is in dp in the app.
- **They need the design canvas to render.** The files are `.dc.html` pages written for a design canvas (`canvas.json` places them on it, and its `notes` say per screen what changes); they load a `support.js` that is not part of the repository and do not render in a browser on their own. Read them as source: the inline styles and the small `<style>` block of each file are the specification.
- They are kept unchanged. If a screen is built differently on purpose, say so in the pull request and in the style guide instead of editing the mock-up.

| Screen | File | Built by issue |
|---|---|---|
| 1 Home: today's workout | [`Main.dc.html`](Main.dc.html) | 105 |
| 2 Home: navigation drawer | [`Navigation.dc.html`](Navigation.dc.html) | 106 |
| 3 Training: Track | [`Track.dc.html`](Track.dc.html) | 107 (screen) and 108 (top bar) |
| 4 Training: History | [`History.dc.html`](History.dc.html) | 109 |
| 5 Training: Graph | [`Graph.dc.html`](Graph.dc.html) | 110 |
| 6 Exercise progress: Records | [`Progress.dc.html`](Progress.dc.html) | 111 |
| 7 Routine | [`Routine.dc.html`](Routine.dc.html) | 113 |
| 8 Body tracker | [`Body.dc.html`](Body.dc.html) | 114 |
| 9 Calendar | [`Calendar.dc.html`](Calendar.dc.html) | 115 |

The shared components these screens are built from (`SetColumnsRow`, `ExerciseBlock`, the large steppers, `PrimaryActionRow`, `SegmentedChoice`, `OneLineTopBar`) are in `:core:ui`, from issue 104; the `@PreviewLightDark` previews in `LayoutPreviews.kt` there assemble a home-style day and the Track layout to compare with `Main.dc.html` and `Track.dc.html`.

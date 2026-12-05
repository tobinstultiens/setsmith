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

## What differs in the built screens

One line per mock-up (UI-13, issue 117). The mock-ups stay unchanged, the differences below are on purpose; "PR" is the pull request that built the screen. Everything not listed matches the mock-up in placement, order, alignment and size. Sizes of controls that can be tapped are at least 48 dp where the mock-up has 44 (the layout rule "Dense, but touchable"); this is not repeated per screen.

1. **Home** (`Main.dc.html`, PR 119 and 123): the date bar and the slim line of workout time and comment are 48 dp (mock-up 44 and 40) for their touch targets; the time reads `0:52:00` while it runs and `52 min` when finished; the display option "category name" writes the name after the exercise name; a superset's name row and bar are added; Start, Stop, the times and the timer's two options are in the overflow menu's "Workout time" item, not in a row; three exercises of four sets need 585 dp and fit a 360 x 700 dp screen, not 360 x 640 (the mock-up has the same arithmetic), the list scrolls there.
2. **Navigation** (`Navigation.dc.html`, PR 123 and 143): no date line under the app name (owner decision: the app name only); the drawer opens by the menu icon alone, no edge swipe (owner decision "Icon alone"); filled Material icons of the app's own set, a gear for Settings where the mock-up draws sliders; the open area's label is bold as well as tinted; Exercises opens the exercise list for managing (PR 143), Plate calculator opens the calculator, Backup and export opens the backup screen, which has the Export row.
3. **Track** (`Track.dc.html`, PR 120 and 122): the title is 16 sp with a caret and truncates to "Barbell Ben…" at 360 dp with four icons (owner: "Leave it"); an hourglass for the rest timer (mock-up: stopwatch) and a document for the notes; the distance unit is a segmented row under the distance stepper (the mock-up has no distance); a set's comment text is shown under its row (the mock-up shows only the marker); a hint line ends the list; Save and Update close the keyboard.
4. **History** (`History.dc.html`, PR 121): the date has the year when it is not the current one; while sets are selected a 48 dp bar with cancel, the count and Copy sits above the list; rows are touch rows (at least 48 dp, taller with a comment) and the comment text is under the values.
5. **Graph** (`Graph.dc.html`, PR 124 and 141): the chosen range has a check mark as well as its tint; with the custom range chosen its two dates are one line under the range row, not in that row's place; the selected point shows the medium date with year ("Aug 24, 2026") and, since PR 141, the set behind the value ("77.6 kg (67.5 kg × 5)"); the metric "Weight for a rep count" has a second dropdown under the first; the point line's arrows are shown disabled while no point is selected.
6. **Exercise progress** (`Progress.dc.html`, PR 126): the date range is a calendar icon in the bar that opens a dialog (From, To, Clear); Statistics and Goals tabs follow the mock-up's Records tab, and a type without records has only those two; a subdued record row has a chevron, and TalkBack says "Personal record".
7. **Routine** (`Routine.dc.html`, PR 128): the title opens a menu to switch routines; edit mode (pencil) is added with its hint line, "Edit name and notes", "Add day" and "Add exercise"; an exercise moves to another day by "Move to another day" in its menu, not by dragging across blocks; superset selection is a full-width button at the bottom; "Log all" is disabled for a day without exercises and its footer line says "the workout of the selected day".
8. **Body tracker** (`Body.dc.html`, PR 140): "5 hours ago" is the app's calendar-day wording ("today", "3 days ago"); the footer says in words what the arrow means, not only by colour; a row is at least 68 dp; the entry form, the manage list (edit icon) and the Graph tab's goal line are added; the "Last" line of the entry form keeps a 48 dp slot (at font scale 1.3 it fits it, see the verification README).
9. **Calendar** (`Calendar.dc.html`, PR 127): the exercise lines of the day panel are 48 dp (mock-up 40); "Open day" is the shared `PrimaryActionRow`; the filter banner and the workout comment stay; the list view keeps the same panel; under a six-row month at 360 x 640 dp the panel's block of exercises scrolls inside the panel and shows about one line.

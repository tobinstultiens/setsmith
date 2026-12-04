# Style guide

How the app looks. The feel is simple, flat and dense, like a paper training log. The theme and the shared components live in `:core:ui` (`io.github.tobinstultiens.setsmith.core.ui`); screens use them instead of styling things themselves. The name, icon, colours and artwork are this app's own.

## Rules

- **Flat lists.** Rows sit on the background, separated by a thin divider (`outlineVariant`). No cards, no shadows, no elevation, no tonal surfaces that change colour with elevation.
- **One accent colour.** Teal marks what is interactive or important (section headers, the active field underline, personal records, selected rows). Everything else is neutral. The only other colours are the exercise category colours (chosen by the user), the plate colours of the plate calculator (from the same palette, chosen per plate), the error colour and the success colour of a body measurement's goal arrow and of the change of an entry.
- **No decorative imagery.** No illustrations, photos, gradients or background patterns. Icons only where a word would not fit, and only the few in `SetsmithIcons` (add, remove, more, calendar, chevrons, back, the trophy of a personal record, the drag handle of rows that can be reordered, the star of a favourite exercise, outline or filled, the notes sheet of the training screen, outline or filled when the exercise has notes or a link, and the hourglass of the training screen's rest timer, which shows the time left instead while the timer runs or is paused).
- **No animation beyond platform defaults.** Do not add custom transitions or animated values. Navigation, menus and dialogs animate the way Material 3 and Navigation 3 do by default.
- **Fixed colours.** No dynamic (wallpaper) colours: the app looks the same on every device.
- **Dense, but touchable.** Rows are compact; everything that can be tapped is at least 48 dp in both directions.

## Theme

`SetsmithTheme(themeMode)` wraps every screen. `ThemeMode` is `SYSTEM` (follow the device, the default), `LIGHT` or `DARK`. The choice is stored by the settings repository (`SettingsRepository.themeMode`, DataStore) and applied before the first frame, so the wrong theme never flashes; it is changed in Settings, General, and applies at once without recreating the activity.

### Colours

| Role | Light | Dark | Used for |
|---|---|---|---|
| `primary` (accent) | `#00695C` | `#4DB6AC` | headers, active field underline, records |
| `onPrimary` | `#FFFFFF` | `#00201B` | text on the accent |
| `primaryContainer` | `#D5EBE7` | `#1F3B38` | selected row |
| `background`, `surface` | `#FFFFFF` | `#121515` | screens, rows |
| `surfaceVariant` | `#F1F4F4` | `#1E2323` | input fields |
| `onSurface` | `#1B1F1F` | `#E2E6E6` | text |
| `onSurfaceVariant` | `#475252` | `#B4BEBE` | secondary text, set numbers |
| `outline` | `#6F7979` | `#8A9494` | borders of controls |
| `outlineVariant` | `#D0D7D7` | `#3A4343` | dividers |
| `error` | `#B3261E` | `#F2B8B5` | errors, destructive actions; a goal arrow or entry change against the goal |
| `successColor` | `#2E7D32` | `#81C995` | a goal arrow or entry change towards the goal (BDY-02, issue 97); not a Material slot, read it with `successColor` from `:core:ui` `theme` |

Contrast ratios (WCAG, text needs 4.5:1): accent on background 6.6 (light) and 7.5 (dark); text 16.6 and 14.6; secondary text 8.1 and 9.7; accent on selected row 5.3 and 4.9; `onPrimary` on accent 6.6 and 7.0; success on background 5.1 and 9.4.

Colour is never the only carrier of meaning: a category colour is shown next to the category name, a record carries the trophy icon with its content description "Personal record", and a goal arrow points up or down and is read as, for example, "up, towards your goal".

### Category colours

A category's colour is picked from this fixed palette; there is no free colour picker. It is `CategoryRules.palette` in `:core:domain` (the rule that a chosen colour must come from it lives there too), offered in this order. The first column of names is what TalkBack reads for each swatch. The starter categories keep the colours they were seeded with, which are the eight marked below. A category that has a colour from outside the palette (stored before the palette existed) keeps it until the user picks another; the editor offers it first as "Current colour".

| Name | Colour | Starter category | Contrast on light background (`#FFFFFF`) | Contrast on dark background (`#121515`) |
|---|---|---|---|---|
| Red | `#E53935` | Chest | 4.2 | 4.3 |
| Pink | `#D81B60` | | 4.9 | 3.7 |
| Purple | `#8E24AA` | Biceps | 7.0 | 2.6 |
| Indigo | `#5C6BC0` | | 4.9 | 3.8 |
| Blue | `#1E88E5` | Back | 3.7 | 5.0 |
| Cyan | `#00ACC1` | Triceps | 2.7 | 6.7 |
| Green | `#43A047` | Cardio | 3.3 | 5.6 |
| Olive | `#827717` | | 4.6 | 4.0 |
| Amber | `#F9A825` | Abs | 2.0 | 9.3 |
| Orange | `#FB8C00` | Shoulders | 2.4 | 7.7 |
| Deep orange | `#F4511E` | | 3.5 | 5.3 |
| Brown | `#6D4C41` | Legs | 7.6 | 2.4 |
| Blue grey | `#546E7A` | | 5.4 | 3.4 |

The five colours added to the starter ones were chosen to reach at least 3:1 (the WCAG ratio for graphics) on both backgrounds and to stay apart from each other and from the teal accent. The starter colours are kept as they were, so four of them fall below 3:1 on one of the two backgrounds (lowest: amber on white, 2.0). The marker is decoration next to the category's name, never the only way to tell categories apart, so this does not hide information.

### Type scale

The platform font, sizes in sp so they follow the user's font-size setting.

| Style | Size / line | Weight | Used for |
|---|---|---|---|
| `titleLarge` | 20 / 26 | Medium | top bar title |
| `titleMedium` | 16 / 22 | Medium | stepper value, dialog title |
| `titleSmall` | 14 / 20 | Medium | |
| `bodyLarge` | 16 / 22 | Regular | set summary, list rows |
| `bodyMedium` | 14 / 20 | Regular | secondary lines, messages |
| `bodySmall` | 12 / 16 | Regular | comments |
| `labelLarge` | 14 / 20 | Medium | section headers, buttons |
| `labelMedium` | 12 / 16 | Medium | record mark |
| `labelSmall` | 11 / 16 | Medium | |

### Spacing

`Spacing`: `Xs` 4 dp, `Sm` 8 dp, `Md` 12 dp, `Lg` 16 dp (screen edge padding), `Xl` 24 dp, and `MinTouchTarget` 48 dp. Use these constants, not literal dp values.

## Components

Every component has `@PreviewLightDark` previews in its file, so Android Studio shows light and dark side by side. User-visible text is a string resource; components in `:core:ui` that need text take it as a parameter or own a string for their accessibility labels.

| Component | Use |
|---|---|
| `NumberStepper` | A number with minus, an editable field and plus. Steps by `increment`, never below zero, up to two decimals, shows the locale's decimal separator and accepts "." or "," when typing. Rules in `NumberStepperLogic`. `label` names it for TalkBack ("Weight"). |
| `TimeEntry` | A duration as three digit fields, hours, minutes and seconds, each announced by its name. Minutes and seconds above 59 are carried over as they are typed (rules in `TimeEntryLogic` and `Durations`). No plus and minus. With `showHours = false` (short durations such as a rest time) only minutes, up to 99, and seconds are shown, and only seconds carry over; the entry stops at 99:59, so a carry past it (99 minutes and 60 seconds) shows and reports 99:59 rather than a three-digit minute. |
| `OptionalNumberStepper`, `OptionalTimeEntry` | `NumberStepper` and `TimeEntry` for a value that may be left blank (a routine's predefined set): a null value shows empty fields and emptying them reports null; a typed zero stays zero. Plus and minus step a blank number from zero; a time entry with one field typed counts the others as zero. |
| `SetRow` | One logged set: number, summary, optional comment (up to three lines), a "PR" mark, selected state. Takes plain text and flags; the caller formats weights and reps. With `onCommentClick` it ends in a comment icon, a separate 48 dp tap target that does not select the row: an outline when the set has no comment, filled and in the accent colour when it has one. With `onCompletedChange` (LOG-09, Track tab only) it also has a checkbox before the comment icon, a separate 48 dp tap target that does not select the row, named "Mark set N complete" for TalkBack. With `onRecordClick` (issue 96) the trophy of a record set is its own 48 dp tap target after the text, named `recordClickLabel` ("Record history for 5 reps") for TalkBack, that does not select the row; without it the trophy is a plain mark. `onLongClick` (with `onLongClickLabel` for TalkBack) adds a long press to the row, as the home screen's selection mode uses. `trailing` puts a control after the others (the Track tab's drag handle while reordering), and `contentModifier` adds semantics such as `moveActions` to the item TalkBack reads, not to the whole row. `isError` (RTN-03, a set of a routine review that misses a value) tints the row with `error` at 12 % over `surface` and draws the comment, which says what is missing, in `error`. |
| `CategoryMarker` | A 12 dp dot in a category colour, always next to the category name. |
| `ProgressCount` (in `:app` `shared`) | Completed and total sets of an exercise ("2/3", read as "2 of 3 sets done") in `labelLarge`, at the end of an exercise header on the home screen and in the exercise list of the training screen, only while "Mark sets complete" is on. |
| `RecordHistorySheet` (in `:app` `shared`) | The record history of one rep count (issue 96): a bottom sheet titled "Record history: 5 reps" listing the sets that were records, newest first, each as weight and date with a "Go to day" button (48 dp, named with the date) that opens the home screen on that day, and Close. Opened by the trophy of a set and by a row of the records screen's actual view. |
| `WorkoutExerciseOrderList` (in `:app` `shared`) | The exercises of one day's workout in their order, each with a drag handle and the TalkBack moves "Move up" and "Move down", optionally with its set progress and a tap action. The same list is the training screen's "Exercises" panel and the home screen's reorder sheet. An exercise that has no sets yet that day (the open one on the training screen) is listed last without a handle. A superset (LOG-11) is one block: its `SupersetHeader` with a handle that drags the whole block (TalkBack: "Move superset up/down"), then its members with the bar, whose handles move them only within the block (the dragged row stops at the block's edges). |
| `SupersetHeader`, `Modifier.supersetBar` (in `:app` `shared`) | A superset's name row (a dot in its colour and the name; TalkBack reads "Superset Arms, 2 exercises" as a heading, with an optional tap action) and the 4 dp bar in its colour along the start edge of each of its rows. Colour is never the only sign: the name is above the first member, and each member's row says "In superset Arms". |
| `ColorChoices` (in `:app` `shared`) | The category palette as round swatches, one chosen (ringed), each a 48 dp radio button named by its colour. Used by the category editor, the superset dialogs and the plate editor. |
| `ChoiceRow`, `GraphCustomRange`, `GraphOptionsSection` (in `:app` `shared`, `GraphControls.kt`) | The controls of a graph: a row of filter chips for one choice (metric, range), the From and To date fields of a custom range, and the three stored options as switch rows. Shared by the exercise graphs (PRG-03) and the body tracker graphs (BDY-02), so both look and behave the same. |
| `SupersetCreateDialog`, `SupersetEditorDialog` (in `:app` `shared`) | The superset dialogs of the home screen (LOG-11) and of a routine day (RTN-03): naming and colouring a new superset ("Superset N" offered), and the editor (name, colour, options, members to remove, dissolve). A routine day's editor hides "Jump between exercises" and says a removed exercise stays in the day. |
| Settings rows (in `:app` `feature/settings`) | The settings screen (SET-01) is one flat list under `SectionHeader`s, one row per option, separated by the divider. A switch row is `Modifier.toggleable` on the whole row (role switch), so TalkBack reads it as one switch with its state; a choice row shows the chosen value and opens a menu; a number is a text field (the weight increment, with its error under it) or a minus and plus pair that cannot leave its limits. An option that depends on another stays in the list, disabled (dimmed, not clickable) with its one-line reason in place of its summary, for example "Needs \"Mark sets complete\"". |
| `SectionHeader` | A heading for a group of rows, announced as a heading. An optional `action` (a text button such as "Reorder") sits at the end of the heading line, centred on it, above the divider. |
| `ConfirmationDialog` | Confirm a destructive or irreversible action. Title, message and both button labels are supplied by the caller. |
| `DragReorderState` | Drag to reorder the rows of a lazy list keyed by id (the category list, a routine's days, a routine day's exercises, a day's sets and exercises). `rememberDragReorderState(listState, storedIds, onReorder)`; each row gets `Modifier.reorderableItem` and a `DragHandle` (a 48 dp handle, not announced), and `Modifier.moveActions` for the TalkBack moves. A drop that changes the order calls `onReorder` once, to be stored in one write; held near an edge, the list scrolls. |
| `PlateBar` (in `:app` `feature/tools`) | One side of a loaded bar for the plate calculator (TLS-03), drawn on the Compose `Canvas`: the shaft and the collar in `outline`, the plates from the inside out in their own colours (from the category palette, chosen per plate), each taller and thicker with its weight and with a thin `onSurface` line at 40 % around it so two plates of one colour stay apart on both backgrounds. Geometry in `PlateBarLayout` (plain Kotlin, tested on the JVM). The plates are always also listed as text next to it, and TalkBack reads the drawing as one image with a description of the plates. |
| `LineChart` (in `:core:ui` `chart`) | A line chart over x and y values that knows nothing about what they are (the Graph tab of the training screen, the body tracker graphs and the analysis screen). A thin accent line (1.5 dp) on hairline grid lines, the name of the y axis (its unit) at the top left, round tick values on y and chosen labels on x; the x axis is a real axis, so uneven gaps between points show as uneven distances. Optional point markers (3 dp; a single point is always drawn), a dashed trend line, a y axis that starts at zero or at the lowest value with a margin, and an inverted y axis (a lower value is higher) for a pace. Tapping within 24 dp of a point selects it, tapping elsewhere deselects; the caller holds the selection (so it survives rotation) and shows the value and date as text above the chart, which also keeps the colour from being the only carrier. Every point is also a TalkBack custom action. An optional dashed reference line (`referenceY`, the average duration of the analysis, a body measurement's goal) can carry a label (`referenceLabel`, "Goal 80 kg") drawn small at its right end, above the line or below it where there is no room. Geometry is in `LineChartLayout`, which the drawing, the taps and the tests share; `LineChartImage` draws the same chart to a bitmap (white background, light-theme colours, with a title) for sharing. |
| `CommentDialog` | Add, change or delete a plain-text comment (set comments, the workout comment): a multi-line field with a character counter, Save, Cancel and, when a comment exists, Delete. Titles and labels are supplied by the caller; the length limit and the trimming rule are `CommentText` in `:core:domain` (1000 characters, blank means no comment). |

## Charting

The charts are drawn by our own code in `:core:ui` (`LineChart`, `LineChartLayout`, `LineChartImage`, and `BarChart` with `BarChartLayout` since PRG-06) on the Compose `Canvas`; there is no charting library dependency.

Decision (PRG-03). Library looked at: Vico (`com.patrykandpatrick.vico`), Apache-2.0, a Compose charting library, stable release 3.4.0 on Maven Central. Checked on 3 December 2026 against its GitHub README and its guide at `guide.vico.patrykandpatrick.com` (the pages for `CartesianChartModelProducer`, `LineCartesianLayer`, `Axis`, `CartesianMarker` and `Decoration`); no prototype was built with it, so "not documented" below means the guide does not say it, not that the library cannot do it. Per requirement:

- Time x axis with real gaps: the guide shows `series(x = listOf(1, 2, 3, 4), y = ...)` with explicit x values, so uneven x values may work; it says nothing about spacing, dates or an x step. Not a reason on its own to build our own.
- Several lines (the points and the trend): covered, `series` can be called several times in one `lineModel` block.
- Trend line between two arbitrary points: the guide lists two decorations, `HorizontalLine` and `HorizontalBox`, and says own `Decoration` implementations can be written; a sloped line is not offered, so it would be custom code in the library's extension API.
- Tap on a point: markers appear on press and disappear on release by default, and `CartesianMarkerController` has `rememberToggleOnTap`; the guide describes only a visibility listener and no way to hold the selected point outside the chart. We keep the selected index in the ViewModel (it survives rotation and the app being restored) and the chart is a pure function of it.
- Rep Maxes against rep count, and a pace axis (lower is higher): the `Axis` page documents tick placement and item placers but nothing on reversing an axis or on a value range, so both would be custom item placers or formatters; ours is one flag (`invertY`) and a list of x ticks.
- Image for sharing (title, plain background, fixed size): the guide has no page on drawing a chart to a bitmap; with a library it would be composed off-screen. Ours draws the same `DrawScope` function (`drawLineChart`) on a bitmap, so the picture is the screen's chart by construction.
- Robolectric: the guide has no page on testing. Our geometry (`LineChartLayout`: scaling, ticks, hit testing) is plain Kotlin tested on the JVM, and each point is a TalkBack custom action the flow test can invoke.
- Weight and look: an extra dependency with its own theming (`VicoTheme`, fills, shapes, components) to be pushed into the flat look of this guide (one accent colour, thin lines, no gradients, no animation), for one chart type.

Summary: Vico covers several series and probably explicit x values; it does not document the trend line, the inverted axis, externally held selection or image export, and each of those would be extension code that we would need to test against its internals. Our own drawing is about 400 lines with their tests. If other kinds of charts (bars, many series) are needed later, this decision should be looked at again.

Update (PRG-06). The analysis needed two things after all, and neither was a reason to change the decision. The workout duration graph is a `LineChart` with one more optional value, `LineChartSpec.referenceY`: a dashed horizontal line (in the label colour, like the trend line) at the average; the y axis always reaches it, and a chart without one is drawn exactly as before. The yearly comparison is a `BarChart` (about 150 lines with its layout and tests): grouped bars, one group per month and one bar per year, the y axis from zero with the same grid and labels as the line chart, and a label under every second or third group when they do not fit. The bar colours are `primary`, `tertiary`, `secondary` and `outline` (at most four years are shown at once, with a legend of the years under the chart); the numbers are in the table under the chart, so the bars have no tap action and are described to TalkBack as one chart. Its geometry (`BarChartLayout`) is plain Kotlin, tested on the JVM like `LineChartLayout`. A `LineChart` offers at most its newest 10 points to TalkBack as custom actions (`accessiblePointIndices`): Compose crashes the app when an accessibility service reads a node with too many, which a graph with a point for every day showed on the device check.

Chart colours: the line is `primary`, the axis `outline`, the grid `outlineVariant`, labels `onSurfaceVariant`, as everywhere else (legible in light and dark). The shared picture always uses the light theme's colours on white (accent `#00695C`, axis `#6F7979`, grid `#D0D7D7`, labels `#475252`, title `#1B1F1F`), because it is read in other apps.

## Accessibility

- Touch targets are at least 48 dp (`Spacing.MinTouchTarget`). Material icon buttons are drawn 40 dp and extend their touch area to 48 dp; the home screen test checks the touch bounds.
- Rows that can be dragged into another order also offer "Move up" and "Move down" as TalkBack actions, since dragging needs a finger; the drag handle itself is not announced. Holding a dragged row near the top or bottom edge scrolls the list, so a row can be moved anywhere in a list longer than the screen.
- Every icon button has a content description; text fields are named by their label. Rows that combine several texts (`SetRow`) are read out as one item. Decorative shapes (`CategoryMarker`) are not announced.
- Text and the accent colour meet the contrast ratios above in both themes.

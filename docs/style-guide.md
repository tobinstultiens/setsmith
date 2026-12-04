# Style guide

How the app looks. The feel is simple, flat and dense, like a paper training log. The theme and the shared components live in `:core:ui` (`io.github.tobinstultiens.setsmith.core.ui`); screens use them instead of styling things themselves. The name, icon, colours and artwork are this app's own.

## Rules

- **Blocks where a screen lists several exercises or days, plain rows elsewhere.** Where a screen lists several exercises of a day, or several days of a routine, each is one rounded block (12 dp corners, the `surface` colour) on a page background of `surfaceVariant`, with a thin rule under its heading. Everywhere else rows sit on the background, separated by a thin divider (`outlineVariant`). Never a shadow, an elevation or a tonal surface that changes colour with elevation: a block is told apart from the page by its colour alone. See the exercise block under [Layout rules](#layout-rules).
- **One accent colour.** Teal marks what is interactive or important (section headers, the active field underline, personal records, selected rows). Everything else is neutral. The only other colours are the exercise category colours (chosen by the user), the plate colours of the plate calculator (from the same palette, chosen per plate), the error colour and the success colour of a body measurement's goal arrow and of the change of an entry.
- **No decorative imagery.** No illustrations, photos, gradients or background patterns. Icons only where a word would not fit, and only the few in `SetsmithIcons` (add, remove, more, calendar, today (a calendar page with today's square), grid view (the calendar's month view), chevrons, back, menu, list, filter, the filled funnel of an active filter, tune (display options), edit, the caret of a title that opens a list, the check of the chosen segment, the stopwatch, the trophy of a personal record, the drag handle of rows that can be reordered, the star of a favourite exercise, outline or filled, the notes sheet of the training screen, outline or filled when the exercise has notes or a link, and the hourglass of the training screen's rest timer, which shows the time left instead while the timer runs or is paused).
- **No animation beyond platform defaults.** Do not add custom transitions or animated values. Navigation, menus and dialogs animate the way Material 3 and Navigation 3 do by default.
- **Fixed colours.** No dynamic (wallpaper) colours: the app looks the same on every device.
- **Dense, but touchable.** Rows are compact; everything that can be tapped is at least 48 dp in both directions.

## Layout rules

The layout rework (issue 103, approved by the owner on 4 December 2026) fixes where things go. The rules below apply to every screen; the nine example screens in [`design/ui-rework/`](design/ui-rework/README.md) are the target for placement (sizes in them are in dp, colours and type come from the theme). Nothing is taken from another app but the placement.

| Rule | Definition |
|---|---|
| **Set columns** | A logged set is shown in fixed columns, never as running text: comment marker, set number (where sets can be edited), value 1 right-aligned with its unit in small type, value 2 right-aligned with its unit, record mark. The same columns on Home, Track, History, the calendar panel and the routine review, for every exercise type. |
| **Exercise block** | On screens that list several exercises of a day, each exercise is one visually separate block: name with its category dot on one line, a rule, then its sets. The block is the tap target; rows inside it are 32 dp. |
| **Dense row, touch row** | A row that is not tappable on its own is 32 dp. A row that is tappable is 48 dp. No other row heights for sets. |
| **Top bar budget** | One line of title (an ellipsis when too long), at most three icons plus the overflow menu. No text buttons in a top bar. The bar is always 56 dp high. |
| **Sibling tabs** | Views of the same subject are tabs of one screen, in the same place everywhere: Track, History, Graph (exercise); Records, Statistics, Goals (exercise progress); Track, History, Graph (body tracker). |
| **Primary action row** | The main action of an entry screen is a full-width row of at most two equal buttons directly under the inputs (Save and Clear; Update and Delete). Editors that are a form save from the top bar. The same on every screen. |
| **Stepper** | A number input is always: label above, then minus, a large centred value, plus, on one centred row. |
| **Options menu** | A display option that is changed rarely (graph points, trend line, start at zero, calendar dots) is a checkable item in the screen's menu, not a switch on the page, and exists in one place only. |
| **One tap to open** | Tapping something that represents a day, an exercise or a record opens it. No preview that needs a second tap, unless the preview is the purpose (calendar day panel) and the open action is its largest control. |
| **Areas versus actions** | Going to another part of the app (areas) and doing something to the current workout (actions) never share a menu. |

### The owner's decisions

Asked the five open decisions of the rework, the owner answered (comment on issue 103, 4 December 2026), in their own words:

> 1. I agree with the drawer, 2. Yes do the rounded blocks which is closer to the reference, 3. Yes follow the reference for it, 4. If this means it looks like the screens you proposed then yes. 5. Yes do that instead of wrapping, wrapping never looks nice.

and about the nine example screens:

> Also the screens you show me in the artifacts is exactly what I'm looking for in the UI.

So all five proposals stand: (1) a navigation drawer for the areas of the app, opened from a menu icon at the top left of Home; (2) rounded exercise blocks on a tinted background, which is why the old "no cards" rule is replaced; (3) press and hold to reorder sets, instead of a "Reorder" header row; (4) Records, Statistics and Goals as one screen with three tabs, as on example screen 6; (5) one-line titles with an ellipsis, never wrapped onto two or three lines.

### Set columns for the ten exercise types

The numbers and which value goes in which column are `SetColumns` in `:core:domain` (tested for all ten types); the text, with its unit, is `SetColumnFormatter` in `:core:ui`, built from the same pieces (`SetValueFormat`) as the running text of today's `SetFormatter`, which stays until the screens have moved. A type with two values lists them in the order weight, reps, distance, time. A type with one value puts it in the second column and leaves the first empty, so a single value sits where the second value of the other types sits.

| Exercise type | Value 1 | Value 2 |
|---|---|---|
| `WEIGHT_AND_REPS` | weight, `82.5 kg` | reps, `8 reps` |
| `DISTANCE_AND_TIME` | distance, `5 km` | time, `25:00` |
| `WEIGHT_AND_DISTANCE` | weight | distance |
| `WEIGHT_AND_TIME` | weight | time |
| `REPS_AND_DISTANCE` | reps | distance |
| `REPS_AND_TIME` | reps | time |
| `WEIGHT` | empty | weight |
| `REPS` | empty | reps |
| `DISTANCE` | empty | distance |
| `TIME` | empty | time |

Units: weight in the exercise's unit (kg or lb, two decimals at most), reps always with "reps", a distance in the unit it was entered in (m, km, mi, ft), a time without a unit as `25:00` or `1:05:30`. A blank field of a routine's predefined set is a dash. The column widths are minimum widths in `sp` (`SetColumnWidths.of(kinds)`), one per list so the rows line up, sized for 1000.25 kg, 100 reps and 99:59:59; a wider value pushes the row wider instead of being cut off or wrapped. At large font sizes the units (small type already) stop growing at 1.3 times their size, which is what lets 1000.0 kg × 100 reps, a set number and two 48 dp controls fit a 320 dp row at font scale 2.0.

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
| `headlineSmall` | 28 / 36 | Medium | the value of the large stepper |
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

`Spacing`: `Xs` 4 dp, `Sm` 8 dp, `Md` 12 dp, `Lg` 16 dp (screen edge padding), `Xl` 24 dp, `MinTouchTarget` 48 dp, `DenseRow` 32 dp (a row that cannot be tapped on its own), `BlockCorner` 12 dp (an exercise block) and `TopBarHeight` 56 dp. Use these constants, not literal dp values.

## Components

Every component has `@PreviewLightDark` previews in its file, so Android Studio shows light and dark side by side. User-visible text is a string resource; components in `:core:ui` that need text take it as a parameter or own a string for their accessibility labels.

| Component | Use |
|---|---|
| `NumberStepper` | A number with minus, an editable field and plus. Steps by `increment`, never below zero, up to two decimals, shows the locale's decimal separator and accepts "." or "," when typing. Rules in `NumberStepperLogic`. `label` names it for TalkBack ("Weight"). |
| `TimeEntry` | A duration as three digit fields, hours, minutes and seconds, each announced by its name. Minutes and seconds above 59 are carried over as they are typed (rules in `TimeEntryLogic` and `Durations`). No plus and minus. With `showHours = false` (short durations such as a rest time) only minutes, up to 99, and seconds are shown, and only seconds carry over; the entry stops at 99:59, so a carry past it (99 minutes and 60 seconds) shows and reports 99:59 rather than a three-digit minute. |
| `OptionalNumberStepper`, `OptionalTimeEntry` | `NumberStepper` and `TimeEntry` for a value that may be left blank (a routine's predefined set): a null value shows empty fields and emptying them reports null; a typed zero stays zero. Plus and minus step a blank number from zero; a time entry with one field typed counts the others as zero. |
| `SetRow` | One logged set: number, summary, optional comment (up to three lines), a "PR" mark, selected state. Takes plain text and flags; the caller formats weights and reps. With `onCommentClick` it ends in a comment icon, a separate 48 dp tap target that does not select the row: an outline when the set has no comment, filled and in the accent colour when it has one. With `onCompletedChange` (LOG-09, Track tab only) it also has a checkbox before the comment icon, a separate 48 dp tap target that does not select the row, named "Mark set N complete" for TalkBack. With `onRecordClick` (issue 96) the trophy of a record set is its own 48 dp tap target after the text, named `recordClickLabel` ("Record history for 5 reps") for TalkBack, that does not select the row; without it the trophy is a plain mark. `onLongClick` (with `onLongClickLabel` for TalkBack) adds a long press to the row, as the home screen's selection mode uses. `trailing` puts a control after the others, and `contentModifier` adds semantics such as `moveActions` to the item TalkBack reads, not to the whole row. `isError` (RTN-03, a set of a routine review that misses a value) tints the row with `error` at 12 % over `surface` and draws the comment, which says what is missing, in `error`. |
| `SetColumnsRow` | One logged set in columns (the layout rule above), in two heights. `SetColumnsHeight.Dense` is 32 dp and not tappable: the comment marker and the record mark are plain icons, the row is read as one item. `Touch` is at least 48 dp and has everything `SetRow` has: `onClick` (the row; `isSelected` tints it), `onLongClick` with `onLongClickLabel`, `isError` (error tint, and the comment, which says what is missing, drawn in `error`), the comment text under the values with `showComment` (up to three lines; the marker, number, values and record mark stay on the first line, the text goes under it), `onCommentClick` (the marker at the start becomes a 48 dp button, an outline, or filled and in the accent colour when the set has a comment), `onRecordClick` with `recordClickLabel` (the record mark becomes a 48 dp button), `onCompletedChange` (a checkbox after the record mark, "Mark set N complete") and `trailing`. The controls do not call `onClick`. The Track tab (UI-04) lists its sets as Touch rows with comment marker, number, values, record mark and, with "Mark sets complete", the checkbox, and no trailing control, each row ending in a thin `outlineVariant` divider (drawn by the Track tab, not by the component): a set is dragged by pressing and holding it (`dragAfterLongPress` on `contentModifier`), with the TalkBack moves on the same item. TalkBack reads the row as one item, "4, 62.5 kg, 8 reps, Felt heavy, Personal record"; `contentModifier` adds semantics such as `moveActions` to that item. It takes `SetColumnTexts` (from `SetColumnFormatter`) and one `SetColumnWidths` per list. `SetRow` stays until its screens have moved. |
| `ExerciseBlock` | One exercise of a day (or one day of a routine) as a rounded 12 dp block of `surface` without a shadow, for a `surfaceVariant` page: the category dot and the name on one line (an ellipsis when too long), optionally `trailingText` at the end (the mark-complete count "2/3"), a rule, then the content (dense `SetColumnsRow`s). `categoryName` (the home screen's display option) is written after the name in small type. With `onClick` the whole block is the tap target, read as one button (name, category, then the sets), with `onLongClick` (and `onLongClickLabel` for TalkBack) for press and hold; `trailingDescription` is read with `trailingText` ("2 of 3 sets done"); `isSelected` tints it; `supersetColor` draws a 4 dp bar along the start edge. The home screen (UI-01) lists the day's exercises as blocks on the `surfaceVariant` page, with the slim line of workout time and comment under the day bar and, on an empty day, "Start new workout" and "Copy previous workout" in the lower half. |
| History tab (in `:app` `feature/log/training`) | The exercise history of the training screen and of the read-only exercise overview (UI-05): per day a header (a button of at least 48 dp, read as a heading with its totals) with the weekday and date at the start in the accent colour ("Friday, December 4"; with the year when it is not the current one), the day's set count and its headline figure at the end in small type ("4 sets · 1,817.5 kg": volume for weight and reps, else distance, else duration, else weight, else reps; `WorkoutTotals.headline`) and a rule under it; tapping it opens a dialog with all totals and, in the overview, "Go to day". Under it the day's sets as touch `SetColumnsRow`s with the comment text under a row. Tapping a set shows its details with "Edit set" (not in the overview); the record mark is a 48 dp button to the record history. There is no "Select sets" row: pressing and holding a set starts the selection for copying (TalkBack: the custom action "Select"), a bar above the list shows the count, "Copy" and a cancel button, a tap toggles a set, and Back cancels. The overview has no selection. |
| Exercise picker (in `:app` `feature/log/picker`) | The list of categories and exercises used to add an exercise (UI-08): a `OneLineTopBar` with back, the title (the open category's name, else "Choose exercise"), the add action (new exercise) and an overflow with "Edit categories" (category list only) and the checkable "Show workout count and last use" (the usage line); the search field directly under the bar; then 48 dp rows. A category row: colour dot and name. An exercise row: the name on one line (an ellipsis), under it the category (where categories mix) and the usage line when on, two lines at most, and the favourite star as its own 48 dp target at the end. Tapping an exercise chooses it; pressing and holding the row opens its menu ("View history", "Edit exercise"), which TalkBack gets as custom actions on the row. There is no per-row overflow button. |
| `LargeNumberStepper`, `LargeOptionalNumberStepper`, `LargeTimeEntry`, `LargeOptionalTimeEntry` | The stepper of the layout rule: the label above with a thin line, then minus (64 x 48 dp), a large value (`headlineSmall`, 132 dp wide and wider with the font size, an accent underline) and plus on one centred row. Typed and stepped exactly as `NumberStepper` (the same `NumberStepperLogic` and state), including the optional form (empty is null). The time forms put the hours, minutes and seconds fields of `TimeEntry` in the same place, without plus and minus. |
| Calendar (in `:app` `feature/progress/calendar`, UI-11) | The top bar is `OneLineTopBar`: back, "Calendar", today, the other view (the icon shows the view it switches to: the list icon in the month view, the grid icon in the list view) and the filter (a filled funnel in the accent colour and "Filter, on" for TalkBack while a filter is active), and an overflow menu with the display options as checkable items, which exist nowhere else (not in Settings). Under it one 48 dp month row: previous month, "December 2026 · 3 workouts" (the count in small type), next month; in the list view only the count. Then the weekday names (28 dp) and the grid: cells 50 dp high with 2 dp between them, the number, up to three category dots under it (one dot with the option, "+n" for the rest), the selected day tinted with a 2 dp outline, today with a 1 dp outline and its number in the accent colour, days with a workout in medium weight; TalkBack reads the date, "today", "workout: Chest, Legs" or "no workout", and "selected". The panel of the selected day sits at the bottom on a `surfaceVariant` surface with 20 dp top corners, at most half the screen high: a header with the previous-workout and next-workout arrows (48 dp, named "Previous workout, November 20", off and named "No earlier workout" at the ends, following the filter) around the weekday and date and a second line with the categories and the duration ("Chest, Legs · 52 min") or "No workout"; one white block with a 48 dp line per exercise (name at the start; "4 sets · top 67.5 kg × 5" at the end, the top set being `PersonalRecords.topSet`: the best main measure of the type, the earliest of ties; a tap opens the exercise's overview), which scrolls inside the panel when the lines do not fit; and a full-width "Open day" `PrimaryActionRow`. |
| `PrimaryActionRow` | One or two equal full-width buttons, 48 dp or higher: `PrimaryActionStyle.Filled` (the accent colour), `Tonal` (neutral, `outlineVariant`) and `Destructive` (`error`). Save and Clear; Update and Delete. |
| `SegmentedChoice` | Two to six equal segments in one pill, one selected (accent container and a check mark, so colour is not the only sign), each at least 48 dp high. TalkBack reads each as a radio button with its state, the row as a group named `groupDescription`. For a graph's range and for Actual or Estimated. |
| `SiblingTabs` | The tab row of sibling views: equal-width tabs of at least 48 dp, the selected one with an accent line under the whole tab. The training screen's Track, History and Graph look the same; the progress screen's Records, Statistics and Goals use it. |
| Progress screen (in `:app` `feature/progress/exercise`) | The Records, Statistics and Goals of one exercise as tabs (UI-07, example screen 6), opened by the trophy of the training screen and of the exercise overview, on Records, or on Statistics when the type has no records (only weight and reps has them; there is no Records tab then). `OneLineTopBar` with back, the exercise name and its category dot and name under it, and the tab's own action: the calendar (date range of the records, a dialog with From, To and Clear) on Records, add on Goals. Records: `SegmentedChoice` Actual / Estimated, then one 64 dp row per rep count: "5 reps", the weight with its unit and the date right-aligned, the record mark, a chevron; a record that the same weight at more reps matches or beats is subdued (70 % opacity, no mark) and TalkBack reads why; a row opens the record history. Statistics: the period as one dropdown (six periods do not fit one row at 360 dp), its dates under it, then the totals and bests. Goals: the goals of this exercise with their progress, add, change and delete (the form's exercise is fixed); the empty state says how to add one. The list of all goals stays a screen of its own, reached from the home screen's navigation. |
| `OneLineTopBar` | The top bar of every screen, always 56 dp high (plus the status bar): a `navigationIcon` slot, the title on one line with an ellipsis (20 sp, but 16 sp medium without letter spacing when it has a caret or the bar has three actions, and the caret is 20 dp right after the text, so at 360 dp with three actions and the overflow the title gets 100 dp: "Barbell Ben…"), optionally a title action (`onTitleClick`: a caret after the title makes it a button, read as `titleClickLabel`), at most three icon `actions` (`TopBarAction`, each with a content description; with `text` it shows that text in the same slot instead of the icon, for the rest timer's time left in tabular digits, and `tint` colours the icon) and an `overflow` slot for the caller's more button and menu. The training screen's bar and the exercise overview's (`ExerciseTopBar` in `:app`) are: back; the exercise name with a caret, one button that opens the day's exercises (TalkBack: name, then "show today's exercises"; not a button on the overview); rest timer (not on the overview; its time left replaces the icon and the title gives up width first); trophy (the records of a weight-and-reps exercise, the statistics of other types); notes; overflow with the calculators that apply, left out when none does. With `subtitle` a small line under the title (the exercise's category on the progress screen), inside the same 56 dp; not for a bar whose title is a button. |
| `CategoryMarker` | A 12 dp dot in a category colour, always next to the category name. |
| `ProgressCount` (in `:app` `shared`) | Completed and total sets of an exercise ("2/3", read as "2 of 3 sets done") in `labelLarge`, in the exercise list of the training screen (the home screen's block shows it as the block's trailing text), only while "Mark sets complete" is on. |
| `RecordHistorySheet` (in `:app` `shared`) | The record history of one rep count (issue 96): a bottom sheet titled "Record history: 5 reps" listing the sets that were records, newest first, each as weight and date with a "Go to day" button (48 dp, named with the date) that opens the home screen on that day, and Close. Opened by the trophy of a set and by a row of the Records tab's actual view. |
| `WorkoutExerciseOrderList` (in `:app` `shared`) | The exercises of one day's workout in their order, each with a drag handle and the TalkBack moves "Move up" and "Move down", optionally with its set progress and a tap action. The same list is the training screen's "Exercises" panel and the home screen's reorder sheet. An exercise that has no sets yet that day (the open one on the training screen) is listed last without a handle. A superset (LOG-11) is one block: its `SupersetHeader` with a handle that drags the whole block (TalkBack: "Move superset up/down"), then its members with the bar, whose handles move them only within the block (the dragged row stops at the block's edges). |
| `SupersetHeader`, `Modifier.supersetBar` (in `:app` `shared`) | A superset's name row (a dot in its colour and the name; TalkBack reads "Superset Arms, 2 exercises" as a heading, with an optional tap action) and the 4 dp bar in its colour along the start edge of each of its rows. Colour is never the only sign: the name is above the first member, and each member's row says "In superset Arms". |
| `ColorChoices` (in `:app` `shared`) | The category palette as round swatches, one chosen (ringed), each a 48 dp radio button named by its colour. Used by the category editor, the superset dialogs and the plate editor. |
| `ChoiceRow`, `GraphCustomRange`, `GraphOptionsSection` (in `:app` `shared`, `GraphControls.kt`) | The controls of a graph: a row of filter chips for one choice (metric, range), the From and To date fields of a custom range, and the three stored options as switch rows. Shared by the exercise graphs (PRG-03) and the body tracker graphs (BDY-02), so both look and behave the same. |
| `SupersetCreateDialog`, `SupersetEditorDialog` (in `:app` `shared`) | The superset dialogs of the home screen (LOG-11) and of a routine day (RTN-03): naming and colouring a new superset ("Superset N" offered), and the editor (name, colour, options, members to remove, dissolve). A routine day's editor hides "Jump between exercises" and says a removed exercise stays in the day. |
| Settings rows (in `:app` `feature/settings`) | The settings screen (SET-01) is one flat list under `SectionHeader`s, one row per option, separated by the divider. A switch row is `Modifier.toggleable` on the whole row (role switch), so TalkBack reads it as one switch with its state; a choice row shows the chosen value and opens a menu; a number is a text field (the weight increment, with its error under it) or a minus and plus pair that cannot leave its limits. An option that depends on another stays in the list, disabled (dimmed, not clickable) with its one-line reason in place of its summary, for example "Needs \"Mark sets complete\"". |
| `SectionHeader` | A heading for a group of rows, announced as a heading. An optional `action` (a text button such as "Reorder") sits at the end of the heading line, centred on it, above the divider. |
| `ConfirmationDialog` | Confirm a destructive or irreversible action. Title, message and both button labels are supplied by the caller. |
| `DragReorderState` | Drag to reorder the rows of a lazy list keyed by id (the category list, a routine's days, a routine day's exercises, a day's sets and exercises). `rememberDragReorderState(listState, storedIds, onReorder)`; each row gets `Modifier.reorderableItem` and a `DragHandle` (a 48 dp handle, not announced) or, in a list without handles, `Modifier.dragAfterLongPress` on the row's item (press and hold, with a vibration, then drag; a plain tap still reaches the row's click), and `Modifier.moveActions` for the TalkBack moves. A drop that changes the order calls `onReorder` once, to be stored in one write; held near an edge, the list scrolls. For rows that sit in a plain column inside a block of a list that is itself reordered (the exercises inside a routine day's block), `rememberColumnReorderState(storedIds, onReorder)` with `Modifier.measuredItem` on each row; it does not scroll. |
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
- Every icon button has a content description; text fields are named by their label. Rows that combine several texts (`SetRow`, `SetColumnsRow`) are read out as one item. Decorative shapes (`CategoryMarker`) are not announced.
- Text and the accent colour meet the contrast ratios above in both themes.

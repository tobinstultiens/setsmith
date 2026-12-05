# UI rework: verification on a device (UI-13, #117)

The rework (#103) was checked on emulators, before and after. This page says what was
captured, what the numbers are, what was found and what was done about it. Only
screenshots of this app are kept here, as contact sheets (JPEG, downscaled); the raw PNGs
were not committed.

## How it was captured

| Item | Value |
|---|---|
| Devices | `setsmith_current` (API 37) and `setsmith_api26` (API 26), emulators, headless |
| Display | 1080 x 1920, density 420 (1 dp = 2.625 px); "360 dp" = density 480 (360 x 640 dp) |
| Font scale | 1.0 and 1.3 |
| Themes | light and dark |
| Data | the same seeded database on every run (workouts 4, 3 and 1 December 2026, routine "Upper Lower", body weights, one goal) |
| Before | the build before UI-1 (`ui-current` set, API 37, light, 1.0, 35 screens) |
| After | this branch (debug build) |

Settings was not recaptured with the updater's section: PR #142 was still open.

Not captured: notes editing (15b), the "review" of a routine day (it is an "Already
logged" dialog, 22), the drawer from another area (it opens only from Home, 46), and
dark sets at 360 dp. The 360 dp set at font scale 1.3 has 12 screens (Home, drawer,
picker, Track, History, Graph, Records, calendar, routine, body tracker, body entry, six-row
month); the rest of the list was not captured at that size.

## Contact sheets

Before and after, side by side (six screens per sheet, the "before" first):

- `pairs-1.jpg` Home, menu, drawer, picker
- `pairs-2.jpg` picker search, Track, History, Graph
- `pairs-3.jpg` training menu, exercises of the day, timer, notes, progress
- `pairs-4.jpg` calendar, routines
- `pairs-5.jpg` body tracker, entry, history, graph, plate calculator
- `pairs-6.jpg` analysis, goals, settings, exercise editor, categories, dark

After only:

- `after-new-screens.jpg` screens that did not exist before (row menu, graph options,
  number setting dialog, goal form, keyboard on Track, record history, delete set)
- `after-dark-1.0.jpg`, `after-light-1.3.jpg`, `after-dark-1.3.jpg`
- `after-360dp-1.0.jpg`, `after-360dp-1.3.jpg`
- `after-api26.jpg` (API 26, light, 1.0)

Mapping from the old names: 04-home-navigation is 04-home-drawer; 16 and 17 are
16-progress-records and 17-progress-statistics (plus 17b Goals); 20/21/22 are
20-routine, 21-routine-edit and 22-routine-day-review (a dialog); 23b is the History tab
of the body tracker; 27 is gone (the screen no longer exists).

## Counts at 1080 x 1920, light, font scale 1.0

| Screen | Before | After |
|---|---|---|
| Home | 2 exercise cards, 8 set rows (the 8th cut off); 616 px (235 dp) taken by the workout time and comment rows; a set row about 49 dp | 3 exercises, all 12 sets, the last card ends at y 1915 of 1920; a set row 32 dp |
| Track | 4 sets visible; Save at y 715 to 841 px (272 to 320 dp) | 4 sets visible; Save at 871 to 997 px (332 to 380 dp), 48 dp high; with the keyboard open 1 set row is fully visible and Save stays put (the "before" with the keyboard was not measured) |
| History | 3 day headers, 8 full set rows, a "Select sets" row | 3 headers, 9 full rows and a 15 px sliver of the 10th |
| Graph | chart about 236 dp (approximate), 3 switches below it | chart 426 dp; dropdown, options icon, range row, previous/next bar; the switches are in the options menu |
| Calendar | 5 grid rows; a panel with Close and Go to day, 1 exercise name and 3 set lines | 5 grid rows; a panel with 2 exercise lines and Open day; cells about 55 x 50 dp |

At 360 x 640 dp: Home is 89 dp short (the Squat block is partly cut; the test
`HomeBlocksScreenTest` pins 585 dp needed against 535 dp available), Track fits 4 sets at
1.0 and clips the hint line at 1.3, History shows 3 headers and 7 full rows, the Graph
chart is 335 dp at 1.0 and 315 dp at 1.3, the drawer fits.

## Accessibility: what was and was not verified

TalkBack was installed and switched on in the API 37 emulator, and its focus ring and
TAB navigation worked. Its spoken output could not be read (no log tags, no speech in
logcat). So this is **not a TalkBack listening pass**: it is an accessibility-tree walk with
TalkBack running but its speech not readable. The owner accepted it for this criterion on
2026-12-05 (comment on #117); #146 keeps the findings for later. The "announced text" below
comes from uiautomator dumps (content descriptions and merged text), and roles (tab,
heading, switch) are unconfirmed. Focus order was checked with TAB on Home (menu, calendar, add,
more options, previous day, date, next day) and matches the visual order.

- Home: menu icon is the first stop, the title is not a stop; set rows read "62.5 kg,
  8 reps, Personal record".
- Drawer: focus lands on "Workout log" (selected); 9 items, all 137 px high.
- Track: Back, exercise dropdown, Rest timer, Records, Notes, Calculators, three tabs, the
  steppers (Decrease / value / Increase with the field name), Save, Clear, set rows.
- Records (the Records tab of the exercise progress screen, opened with the trophy icon of the
  training top bar): Back, title, category, Date range, three tabs, Actual / Estimated, rep maxes.
- No touch target on those four screens is below 48 dp (126 px).

Findings (filed as #146): the comment button is not named per set; a record set may be
read "Personal record" twice; the "Calculators" button has an overflow icon; the Weight
and Reps labels are separate stops with the same description as their field; the progress
title and its category are two stops.

## The "known things to check"

| Item | Outcome |
|---|---|
| Home 3 x 4 sets | Fits at 1080 x 1920; at 360 x 640 dp 89 dp short, as the existing test says. Recorded |
| Home weights in lb | Test added |
| Track: Save and Delete, the keyboard | Both close it; Delete asks "Delete set?". Test added for Delete |
| Long press on a set | Selects nothing without moving. By design; the text of #120 saying otherwise is wrong |
| Title truncation | Recorded only |
| Six-row month at 360 x 640 | One exercise line visible, the second hidden under Open day. Issue #147 |
| Body "Last" line at 1.3 | Does not move the form. A different bug, the Time button wrapping at 360 dp and 1.3, was fixed |
| Goal form, empty target | Invalid by design; Save stays enabled and shows "Enter a target above zero." |
| Plate delete | Had no confirmation; fixed |
| e1RM with two decimals | Consistent with `docs/calculations.md` (at most 2, zeros trimmed) |
| Custom range dates | Sit on a line under the range row |
| Picker overflow | "Edit categories" and "Show workout count and last use" are there |

## What was fixed (each with a test)

- Deleting an own plate asks first (`PlateCalculatorFlowTest`, `FormEditorsTest`).
- The time of a body entry stays on one line at 360 dp and 1.3 (`EntryEditorScreenTest`).
- Back never empties the navigation stack (`PopOnTopTest`). The device logged two
  `NavDisplay backstack cannot be empty` crashes after system Back on the body Graph tab
  and on the plate calculator following night mode and font changes; not reproduced with
  plain Back, so the guard is a last resort, not the fix. Filed as #151 with the odd Back
  then Calendar run that ended on Records (see API 26 below).
- One sibling tab row: `ExerciseTabs` merged into `SiblingTabs`.
- Home in pounds, long press and Delete on Track, tab rows at 360 dp: tests only.
- Docs say "navigation drawer" where they said "home menu" (`README.md`,
  `docs/calculations.md`, comments).

## Components removed

`LargeOptionalNumberStepper`, `LargeOptionalTimeEntry` (unused), `GraphStaticField`
(unused), `ExerciseTabs` (merged).

## Issues filed

#144 set rows as running text, #145 compact stepper in dense forms, #146 accessibility
labels, #147 calendar panel at six rows, #148 date pickers start on Sunday, #149 small
visual items, #151 the unreproduced `NavDisplay` empty back stack crash.

## API 26

Every captured screen rendered correctly; no clipping or missing icons; the crash log was
empty. The emulator is slow, so some screenshots show transitions. A Back from the Graph tab
followed by a tap on Calendar once ended on Records; it may have been a tap during a
transition and was not reproduced; it is added to #151.

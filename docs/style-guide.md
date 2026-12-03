# Style guide

How the app looks. The feel is simple, flat and dense, like a paper training log. The theme and the shared components live in `:core:ui` (`io.github.tobinstultiens.setsmith.core.ui`); screens use them instead of styling things themselves. The name, icon, colours and artwork are this app's own.

## Rules

- **Flat lists.** Rows sit on the background, separated by a thin divider (`outlineVariant`). No cards, no shadows, no elevation, no tonal surfaces that change colour with elevation.
- **One accent colour.** Teal marks what is interactive or important (section headers, the active field underline, personal records, selected rows). Everything else is neutral. The only other colours are the exercise category colours (chosen by the user) and the error colour.
- **No decorative imagery.** No illustrations, photos, gradients or background patterns. Icons only where a word would not fit, and only the few in `SetsmithIcons` (add, remove, more, calendar, chevrons, back, the trophy of a personal record, the drag handle of rows that can be reordered, the star of a favourite exercise, outline or filled, and the notes sheet of the training screen, outline or filled when the exercise has notes or a link).
- **No animation beyond platform defaults.** Do not add custom transitions or animated values. Navigation, menus and dialogs animate the way Material 3 and Navigation 3 do by default.
- **Fixed colours.** No dynamic (wallpaper) colours: the app looks the same on every device.
- **Dense, but touchable.** Rows are compact; everything that can be tapped is at least 48 dp in both directions.

## Theme

`SetsmithTheme(themeMode)` wraps every screen. `ThemeMode` is `SYSTEM` (follow the device, the default), `LIGHT` or `DARK`. The choice is stored by the settings repository (`SettingsRepository.themeMode`, DataStore) and applied before the first frame, so the wrong theme never flashes. Until the settings screen (SET-01) exists, the overflow menu on the home screen has a "Theme" entry that cycles through the three choices.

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
| `error` | `#B3261E` | `#F2B8B5` | errors, destructive actions |

Contrast ratios (WCAG, text needs 4.5:1): accent on background 6.6 (light) and 7.5 (dark); text 16.6 and 14.6; secondary text 8.1 and 9.7; accent on selected row 5.3 and 4.9; `onPrimary` on accent 6.6 and 7.0.

Colour is never the only carrier of meaning: a category colour is shown next to the category name, a record carries the trophy icon with its content description "Personal record".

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
| `SetRow` | One logged set: number, summary, optional comment (up to three lines), a "PR" mark, selected state. Takes plain text and flags; the caller formats weights and reps. With `onCommentClick` it ends in a comment icon, a separate 48 dp tap target that does not select the row: an outline when the set has no comment, filled and in the accent colour when it has one. With `onCompletedChange` (LOG-09, Track tab only) it also has a checkbox before the comment icon, a separate 48 dp tap target that does not select the row, named "Mark set N complete" for TalkBack. `onLongClick` (with `onLongClickLabel` for TalkBack) adds a long press to the row, as the home screen's selection mode uses. `trailing` puts a control after the others (the Track tab's drag handle while reordering), and `contentModifier` adds semantics such as `moveActions` to the item TalkBack reads, not to the whole row. |
| `CategoryMarker` | A 12 dp dot in a category colour, always next to the category name. |
| `ProgressCount` (in `:app` `shared`) | Completed and total sets of an exercise ("2/3", read as "2 of 3 sets done") in `labelLarge`, at the end of an exercise header on the home screen and in the exercise list of the training screen, only while "Mark sets complete" is on. |
| `WorkoutExerciseOrderList` (in `:app` `shared`) | The exercises of one day's workout in their order, each with a drag handle and the TalkBack moves "Move up" and "Move down", optionally with its set progress and a tap action. The same list is the training screen's "Exercises" panel and the home screen's reorder sheet. An exercise that has no sets yet that day (the open one on the training screen) is listed last without a handle. A superset (LOG-11) is one block: its `SupersetHeader` with a handle that drags the whole block (TalkBack: "Move superset up/down"), then its members with the bar, whose handles move them only within the block (the dragged row stops at the block's edges). |
| `SupersetHeader`, `Modifier.supersetBar` (in `:app` `shared`) | A superset's name row (a dot in its colour and the name; TalkBack reads "Superset Arms, 2 exercises" as a heading, with an optional tap action) and the 4 dp bar in its colour along the start edge of each of its rows. Colour is never the only sign: the name is above the first member, and each member's row says "In superset Arms". |
| `ColorChoices` (in `:app` `shared`) | The category palette as round swatches, one chosen (ringed), each a 48 dp radio button named by its colour. Used by the category editor and the superset dialogs. |
| `SectionHeader` | A heading for a group of rows, announced as a heading. An optional `action` (a text button such as "Reorder") sits at the end of the heading line, centred on it, above the divider. |
| `ConfirmationDialog` | Confirm a destructive or irreversible action. Title, message and both button labels are supplied by the caller. |
| `DragReorderState` | Drag to reorder the rows of a lazy list keyed by id (the category list, a routine's days, a routine day's exercises, a day's sets and exercises). `rememberDragReorderState(listState, storedIds, onReorder)`; each row gets `Modifier.reorderableItem` and a `DragHandle` (a 48 dp handle, not announced), and `Modifier.moveActions` for the TalkBack moves. A drop that changes the order calls `onReorder` once, to be stored in one write; held near an edge, the list scrolls. |
| `CommentDialog` | Add, change or delete a plain-text comment (set comments, the workout comment): a multi-line field with a character counter, Save, Cancel and, when a comment exists, Delete. Titles and labels are supplied by the caller; the length limit and the trimming rule are `CommentText` in `:core:domain` (1000 characters, blank means no comment). |

## Accessibility

- Touch targets are at least 48 dp (`Spacing.MinTouchTarget`). Material icon buttons are drawn 40 dp and extend their touch area to 48 dp; the home screen test checks the touch bounds.
- Rows that can be dragged into another order also offer "Move up" and "Move down" as TalkBack actions, since dragging needs a finger; the drag handle itself is not announced. Holding a dragged row near the top or bottom edge scrolls the list, so a row can be moved anywhere in a list longer than the screen.
- Every icon button has a content description; text fields are named by their label. Rows that combine several texts (`SetRow`) are read out as one item. Decorative shapes (`CategoryMarker`) are not announced.
- Text and the accent colour meet the contrast ratios above in both themes.

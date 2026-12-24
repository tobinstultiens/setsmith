# Copy a day to another routine (RTN-04, #201)

Screenshots of what is built. There was no mock-up: the item, the list and the message reuse the patterns of the routine screen (the day's menu, the dialog of "Move to another day", the snackbar of "Add from workout"). Taken on the `setsmith_current` emulator (Android 17) at 360 dp wide, font scale 1.0 unless named.

| File | What it shows |
|---|---|
| `01-menu-light.png`, `02-menu-dark.png` | Edit mode, the menu of the day "Upper" with "Copy to another routine" between "Rename day" and "Delete day" |
| `03-list-light.png`, `04-list-dark.png` | "Copy Upper to" with the three other routines, in the order of the title's list |
| `05-snackbar-light.png`, `06-snackbar-dark.png` | After the choice: still on Upper Lower in edit mode, "Upper copied to Push Pull Legs" |
| `07-copied-day-in-other-routine.png` | The copy at the end of Push Pull Legs (copied twice): the rep range, the target effort, the planned drops and the superset came along |
| `08-list-long-names-light-font-1.3.png`, `09-list-long-names-dark-font-1.3.png` | Sixteen other routines, long names, font scale 1.3: names wrap, the list scrolls, Cancel stays in view |
| `10-list-scrolled-to-end-dark-font-1.3.png` | The same list scrolled to its end |
| `11-snackbar-long-names-font-1.3.png` | The message with a long day name and a long routine name, in full |
| `12-list-after-rotation-font-1.3.png` | The open, scrolled list after rotating to landscape: still open, at the same place |
| `13-very-long-day-name-landscape-font-1.3.png` | A day name of over 100 characters in landscape: the title stops at three lines so the list keeps room |

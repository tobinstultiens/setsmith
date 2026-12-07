# The exercise picker with equipment chips

Board A for EQP-03 (issue 196): a row of equipment chips under the picker's search field, each with its number, and the categories with theirs, so the user chooses the equipment first and sees only the categories and exercises that can be done with it. The owner chose A on 7 December 2026, with the counts of option B: "I like A, what I also like form B is that it shows how many excercises there are, based on the currently active filter", and that an exercise can have several kinds of equipment. Like the other folders under `docs/design/` it is a **placement specification, not app code**: what sits where, in which order, with which sizes. Colours, type and component shapes come from the app's theme and its components ([`docs/style-guide.md`](../../../style-guide.md): the exercise picker's row).

- **1 px is 1 dp**, at the 390 dp wide frame of the file.
- **It needs the design canvas to render.** [`Main.dc.html`](Main.dc.html) is a `.dc.html` page written for a design canvas. It loads a `support.js` that is not part of the repository and does not render in a browser on its own. Read it as source: its markup, its inline styles, its `<style>` block and the script that drives its states are the specification. Its exercise list is a rough copy of the library; the real equipment is in the database (EQP-01).
- **It is a sketch of the picker around the new row.** The top bar, the search field, the favourites, the rows and the menus of the real picker stay as they were; the chip row, the numbers on the chips and the category rows, and the filtering come from the board.
- It is kept unchanged. Where the built screen differs, the list below and the style guide say so.

## What differs in the built screen

Everything not listed matches the board in order and structure: the chips All, Dumbbell, Barbell, Machine, Cable, Bodyweight, Kettlebell, Other directly under the search field on one line that scrolls sideways, each with its number after its name; several chosen at once, "All" chosen while no other is, and a tap on it dropping the others; a chosen chip filled in the accent colour; each category row ending in its number of matching exercises, and while chips are chosen only the categories with a match; inside a category the same chips with that category's numbers and only its matching exercises.

1. **Drawn by the app's theme.** The pill is the board's 32 dp, fully rounded, but its sides are 12 dp (board 14) and the number stands 4 dp after the name (board 6), the app's spacing steps. The name is `labelLarge` (14 sp medium, as the board), the number `bodyMedium` (14 sp regular, board 13), also on the category rows. An unchosen chip's border is the theme's `outline` (`#6F7979` light, `#8A9494` dark; board `#8A9494`).
2. **Spacing around the row.** Each chip has a 48 dp touch target, so the row is 48 dp high with the pill in its middle, and 4 dp under it: about 12 dp between the search field and the pills and 12 dp between the pills and the list (board 8 and 10).
3. **No rule above the list.** The board draws a 1 px line between the chips and the list; the real picker's list starts with its section header ("Favourites", "Categories", "Exercises", "Search results"), which has its own rule under it, so no line was added above it.

## Not on the board

1. **The choice is remembered**: it is a setting, kept after the app is closed and restored with a backup, and the same in every picker: adding to a day, a routine day's "Add exercise", replacing an exercise of a day (the picker limited to one type) and the drawer's "Exercises".
2. **Search and favourites follow the chips.** Search results list only matching exercises, and while there is a search text the chips' numbers count the exercises that match the text. The "Favourites" section lists only the favourites the chips accept.
3. **When the chips leave nothing** (a category opened earlier, a search, the category list itself) the list is replaced by one line, "Nothing here has the chosen equipment.", with the text button "Show all equipment" under it, which chooses "All". A category without any exercise and a search that finds nothing keep their own messages.
4. **The routine view** (a routine chosen in the title's menu) has no chip row; it comes back with "All exercises".
5. **The picker limited to one type** (replacing an exercise) shows the chips too; their numbers and the categories' count only the exercises of that type.
6. **A chosen chip off the screen's edge**: when the row appears it scrolls so the first chosen chip is in view (Kettlebell and Other are past the edge at 360 dp).
7. **TalkBack** reads a chip as one item, "Dumbbell, 47 exercises, selected" or "..., not selected" (no role, so a chosen chip can be tapped again), the row as "Equipment", and a category row as "Chest, 21 exercises".
8. **Inside a category** the picker keeps its title (the category's name) and has no search field, as before; the chips sit directly under the bar.

## Screenshots of what is built

On the emulator (Android 17) at 360 dp, the built-in library of 168 exercises, light and font scale 1.0 unless named, all 540 px wide, in [`built/`](built/):

| File | What it shows |
|---|---|
| [`01-dumbbell-chosen.png`](built/01-dumbbell-chosen.png) | A routine day's "Add exercise" with Dumbbell chosen: "All 168", "Dumbbell 50" filled, the row going on past the edge; Cardio is not listed, every other category ends in its number of dumbbell exercises (they add up to 50) |
| [`02-inside-chest.png`](built/02-inside-chest.png) | Chest opened with Dumbbell chosen: the chips directly under the bar with Chest's numbers ("All 21", "Dumbbell 8"), and the eight dumbbell exercises |
| [`03-forearms-dumbbell-kettlebell.png`](built/03-forearms-dumbbell-kettlebell.png) | Dumbbell and Kettlebell chosen, Forearms opened, the row scrolled to its end: Farmer's Walk listed once |
| [`04-search-with-chips.png`](built/04-search-with-chips.png) | "squat" searched with Dumbbell chosen and the keyboard open: three dumbbell squats, the chips counting squats ("All 9", "Dumbbell 3") |
| [`05-empty-state.png`](built/05-empty-state.png) | The same search with only Cable chosen: "Nothing here has the chosen equipment." and "Show all equipment" |
| [`06-drawer-exercises-after-reopen.png`](built/06-drawer-exercises-after-reopen.png) | After the app was closed and opened again, the drawer's "Exercises": Dumbbell still chosen |
| [`07-routine-view-no-chips.png`](built/07-routine-view-no-chips.png) | The picker from Home with the routine "Dumbbells" chosen in the title's menu: no chip row |
| [`08-dark.png`](built/08-dark.png) | The category list with Dumbbell chosen in the dark theme |
| [`09-font-1.3.png`](built/09-font-1.3.png) | The same at font scale 1.3: chips and numbers whole |
| [`10-dark-font-1.3.png`](built/10-dark-font-1.3.png) | Dark theme at font scale 1.3 |

# Calendar day panel under a six-row month (#146)

Screenshots of the calendar after #146: the grid leaves the day panel room for two exercise
lines and a "+N more" line, the panel shows only whole lines, and a wrapped exercise name keeps
8 dp above and below. The rule is in [`docs/style-guide.md`](../../style-guide.md) (Calendar).
There was no approved design; the choices are listed in the pull request.

## How they were captured

| Item | Value |
|---|---|
| Device | `setsmith_current` (API 37) emulator, headless, debug build of the branch |
| 360 dp | 1080 x 1920 at density 480: 360 x 640 dp, with a 24 dp status bar |
| 411 dp | the default density 420: 411 x 731 dp |
| Data | entered by hand: 4 exercises on 12 August 2026 (the first "Decline Barbell Bench Press"), 4 on 19 August and 4 on 16 September |
| Week | starts on Sunday (the emulator's locale), so August 2026 has six rows and September five |

The PNGs are downscaled to 540 px wide.

## Files

| File | What it shows |
|---|---|
| `six-rows-360dp-light-1.0.png` | August (six rows), 19 August with four exercises: cells about 39 dp, two whole lines, "+2 more exercises", "Open day" |
| `six-rows-360dp-dark-1.0.png` | the same in the dark theme |
| `six-rows-360dp-light-1.3.png` | the same at font scale 1.3: cells about 46 dp, one whole line and "+3 more exercises"; nothing cut |
| `six-rows-360dp-scrolled-light-1.0.png` | the lines scrolled by about a line: "+2 more exercises" counts the line above and the one below |
| `five-rows-360dp-light-1.0.png` | September (five rows), 16 September with four exercises: two lines and "+2 more exercises" |
| `long-name-wraps-360dp-dark-1.0.png` | 12 August: "Decline Barbell Bench Press" wraps to two lines with room above and below, then "+3 more exercises" |
| `long-name-360dp-light-1.3.png` | 12 August at font scale 1.3: the wrapped first line does not fit whole, so only "+4 more exercises" shows (see the pull request) |
| `five-rows-411dp-light-1.0.png` | 411 dp, September: 50 dp cells and all four lines, no "+N more" |

Also looked at on the device and not kept here: the six-row month at 411 dp in both themes (50 dp
cells, two lines and "+2 more exercises"; a third line would need 8 dp more), the five-row month at
360 dp in the dark theme and at 411 dp in the dark theme, the six-row month at font scale 1.3 in
the dark theme, and the more line's TalkBack text in the UI dump ("2 more exercises not shown.
Scroll the list or open the day.").

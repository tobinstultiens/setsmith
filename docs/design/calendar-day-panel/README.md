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
| 411 dp | the default density 420: 411 x 731 dp (first round only) |
| Data | entered by hand: 4 exercises on 12 August 2026 (the first "Decline Barbell Bench Press"), 4 on 19 August (from the second round with a comment of 182 characters); in the third round 2 on 13 August ("Barbell Bench Press", "Barbell Row") and 1 on 20 August with a comment of 167 characters; and 4 on 16 September; a comment of 162 characters and no sets on 26 August |
| Week | starts on Sunday (the emulator's locale), so August 2026 has six rows and September five |

The PNGs are downscaled to 540 px wide.

## Files

| File | What it shows |
|---|---|
| `six-rows-360dp-light-1.0.png` | August (six rows), 19 August with four exercises: cells about 39 dp, two whole lines, "+2 more exercises", "Open day" |
| `six-rows-360dp-light-1.3.png` | the same at font scale 1.3: cells about 46 dp, one whole line and "+3 more exercises"; nothing cut |
| `six-rows-360dp-scrolled-light-1.0.png` | the lines scrolled by about a line: "+2 more exercises" counts the line above and the one below |
| `five-rows-360dp-light-1.0.png` | September (five rows), 16 September with four exercises: two lines and "+2 more exercises" |
| `long-name-wraps-360dp-dark-1.0.png` | 12 August, dark theme: "Decline Barbell Bench Press" wraps to two lines with room above and below, then "+3 more exercises" |
| `long-name-360dp-light-1.3.png` | 12 August at font scale 1.3: the grid gives up a little room (cells about 43 dp) so the wrapped name shows whole on two lines, then "+3 more exercises"; nothing cut |
| `comment-and-exercises-360dp-light-1.0.png` | 19 August with a long comment: the comment in one line with an ellipsis, "Barbell Row" whole, "+3 more exercises" |
| `comment-under-exercises-360dp-light-1.3.png` | 19 August at font scale 1.3: the comment and the first exercise do not both fit, so the comment goes under the exercises: "Barbell Row" whole, "+3 more exercises and the comment" |
| `comment-below-one-exercise-360dp-light-1.3.png` | 20 August, one exercise and a comment, at font scale 1.3: "Barbell Squat" whole, "Workout comment below" |
| `comment-only-360dp-light-1.3.png` | 26 August, a comment and no sets, at font scale 1.3: the comment in two whole lines with an ellipsis, using the room the grid leaves; no more line |

The `long-name`, `comment-under` and `comment-below` shots are from the third round (after the second review), on the
final code; the other comment shots from the second round, whose code differs only for a first name that does not fit
wrapped and for the more line's words when the comment is below; the rest from the first round, whose code differs only
for days with a comment or a first line that does not fit.

Also looked at on the device and not kept here: in the third round, 13 August, the issue's own day ("Barbell Bench
Press" and "Barbell Row"), at font scale 1.3 ("Barbell Bench Press" whole on two lines, "+1 more exercise") and 1.0
(both whole on one line each), and 12, 19 and 20 August at 1.0 (all whole lines; on 19 and 20 August the comment comes
first in one line with an ellipsis), and the more line's TalkBack texts in the UI dump ("3 more exercises and the
workout comment not shown. Scroll the list or open the day.", "Workout comment not shown. Scroll the list or open the
day."); in the second round, 26 August at 1.0 (three comment lines) and the normal case again (19 August without its
comment: two lines and "+2 more exercises"); in the first round: the six-row month in the dark theme (the same as
light), the five-row month at 411 dp (50 dp cells and all four lines, no "+N more") and in the dark theme, the six-row
month at 411 dp in both themes (50 dp cells, two lines and "+2 more exercises"), the six-row month at font scale 1.3 in
the dark theme, and the more line's TalkBack text ("2 more exercises not shown. Scroll the list or open the day.").

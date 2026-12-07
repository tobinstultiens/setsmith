# Set row fit (issue 173)

Screenshots of the rule in `docs/style-guide.md`, "When a set row does not fit". Taken on the emulator (AVD `setsmith_current`, Android 37, 1080 px at density 480, so 360 dp wide), scaled down to 540 px.

The test data is extreme on purpose: 1000 kg (2204.62 lb) × 100 reps @10 with a record, its drop, a planned set with an 8–12 rep range and a planned 50% drop. "Mark sets complete" and effort are on.

| File | What it shows |
| --- | --- |
| `track-chain-light-1.0.png` | Track tab, the chain list at font scale 1.0: every row on one line, columns aligned. |
| `track-chain-dark-1.3.png` | The same list at 1.3, dark: value 2 and the mark move to a second line under value 1, in every row of the list. |
| `track-chain-light-2.0.png` | The same at 2.0: the same rule, nothing cut, controls on the first line. |
| `track-kg-ordinary-dark-1.3.png` | A list without range or drop (1000 kg × 100 @10 and 62.5 kg × 80 @8) at 1.3: still one line. |
| `track-rtl-light-1.0.png` | Track tab with the app in Arabic (right to left) at 1.0: the row mirrors, the comment marker and set number at the right, the values in mirrored order, the mark at the left. |
| `history-light-1.3.png` | History tab at 1.3: a day with 1000.5 kg × 100 @10 and its drop above a day with 62.5 kg × 8; one line, columns aligned across the days. |
| `history-light-2.0.png` | The History tab at 2.0: every day of the list gives way alike, uncut. |
| `share-lb-light-1.0.png` | Share review in lb at 1.0: 132.28 lb and 220.28 lb on one line (the issue's comment); the 2204.62 lb list gives way. Taken before the planned drop showed its percentage: its "drop" at the top is now "50%". |
| `share-planned-drop-light-1.0.png` | Share review with a planned set and its planned drop: the drop shows "50%", as the Track tab does. |
| `home-lb-dark-2.0.png` | Home screen in lb at 2.0, dark: the same rule in the workout cards. |

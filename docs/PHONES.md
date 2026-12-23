# Phones and odd screens (task 1987)

## Recommendation for 1.0

**Android: phones too. iOS: iPad only, as today.**

- **Evidence.** After the fixes in this task all three stories ran from the gift to the end screen, with no crash and no touch target under 48 dp, on a small phone (640 x 360 dp), a large phone (915 x 411 dp), an opened foldable (840 x 700 dp), and the tablet upright on Android 16 (see "Walks" for which build each walk used; the closed foldable only ran the bedtime story). The two real problems for phones (the text card covering the scene, and 10 dp labels) were small, are fixed, and are held by goldens. The Play closed test needs 12 testers who mostly have phones (docs/PLAN.md), and they would otherwise be unable to install the app or would see a layout built for another screen.
- **What phones cost on Android.** Nothing in the manifest changes. The Play listing needs phone screenshots (task 1991 already plans them). The remaining list below (mostly grown-up screens) is polish, not a blocker; it belongs to task 1974 (`settings/`).
- **Why not tablets only on Android.** Restricting would mean `<supports-screens android:requiresSmallestWidthDp="600" />` in the manifest (Play filters the device list by it; UNVERIFIED here, I did not try it in a Play Console) and would exclude the testers' own phones, so the closed test could not reach 12 people. It also would not make the app safe: on Android 16+ a tablet or an open foldable ignores the landscape lock (the app targets SDK 37; Android's own guide says there is no opt-out at 37), so the app must handle upright and split windows anyway.
- **Why iOS stays iPad only.** `iosApp/project.yml` has `TARGETED_DEVICE_FAMILY: "2"`. Offering iPhone means `"1,2"`, an iPhone landscape pass with the Dynamic Island and the home indicator (I could not run any iPhone simulator for this task, so none of it is checked), iPhone screenshots in App Store Connect (Apple asks for the largest iPhone size when iPhone is supported, and the 13-inch iPad size when iPad is; exact pixel sizes UNVERIFIED, check Apple's page), and a second round of Kids Category review. The Play testers do not use iOS, so there is nothing to gain for the test. Revisit after 1.0 once an iPhone walk like the one below exists.

## How the screens were walked

Emulator `ks_phone` (Pixel 7 image, Android 16, API 36, google_apis x86_64) with `wm size` and `wm density` overrides; `ks_fold` (Pixel Fold) and `ks_tablet36` (Pixel Tablet) the same way. Tools: `tools/qa/android_walk.py` (all three stories, `KS_AUDIT=1` runs `tools/qa/touch_audit.py` on every screenshot), `tools/qa/gate_check.py` (the grown-up question with the keyboard up, Settings, About, a licence page). See docs/QA.md. I looked at the screenshots myself (contact sheets).

The app is a fixed 1180 x 820 stage scaled to fit. On a phone held sideways the scale is 0.44 (640 x 360 dp) to 0.50 (915 x 411 dp) dp per stage unit; a tablet is about 0.98.

| Device | Window | Walk | Gate / Settings |
|---|---|---|---|
| Small phone | 640 x 360 dp, 2.0 density | 3 stories | question with keyboard up: Cancel and Check hidden (below) |
| Large phone | 915 x 411 dp, 2.625 | 3 stories | the same |
| Foldable open | 840 x 700 dp, 2.625 | 3 stories | Cancel and Check visible |
| Foldable closed | 797 x 411 dp, landscape override | bedtime story | the same as the large phone |
| Tablet upright, Android 16 | 800 x 1280 dp, 2.0 | 3 stories | all pass |

## Walks (which build)

Honest account, because the build changed while I walked:

- Small phone: walked on the build before the label and shelf fixes (the card fix was in), then again on the final build (`final_small`, result below).
- Large phone and opened foldable: the build before the 12 dp label floor (card fix and arrows in). The label floor only changes text that was under 12 dp, so these walks do not show it; the goldens do.
- Final build (this PR's code before the rebase, only comments changed since): small phone `final_small`, all three stories, 0 touch targets under 48 dp, 0 crashes, labels 12 dp or more (the audit's "small text" lines are line boxes of 12 to 16 dp). Foldable closed (override 2092 x 1080 px at 420 dpi, 797 x 411 dp): the bedtime story only, then the gate check. Tablet upright (`wm size` 1600 x 2560 at 320 dpi, 800 x 1280 dp, Android 16): all three stories and the gate check, 14 of 14 checks, 0 small targets. The device rotation setting could not be used for "upright": every `uiautomator dump` resets it, so the screen is overridden to portrait instead.
- Gate check on the final build: 13 of 14 on the small phone, the large phone and the closed foldable (the one failure is the hidden Cancel and Check, item 1 below); 14 of 14 on the open foldable and the upright tablet.

## What was wrong and is fixed

| # | Where | Found | Fix |
|---|---|---|---|
| 1 | Story card (`card/StoryCard.kt`) | The two touch slots were 96 dp, so on a phone the card was 96 dp of a 360 dp screen: it started at 72% of the stage height and covered the mushrooms the child counts, the snow friend and the numbers 1, 2, 3. The same in a portrait or split window (`window_story_split.png`). | The slot eases from 96 dp (stage scale 0.7 and up, every tablet) down to 56 dp (0.5 and under); the card then has the same 128-unit height it has on a tablet and starts at 83%, as it does there. 56 dp is still over 48. |
| 2 | Story text | 33 units x 0.44 = 14.5 dp. | Never under 16 dp (line height 1.36 x). Only below stage scale 0.485. |
| 3 | Home and end screen labels | "Animal Friends", "Who's coming tomorrow?" 9.7 dp; the end screen's "You found 1 of 4 ways" 11.4 dp; the shelf's "Bedtime" and "Family" tags 6.6 dp. | Home and end text is never under 12 dp (line height never under 14.5 dp). The "Today's story" pill now grows with its text instead of wrapping onto the books. |
| 4 | Shelf arrows and moon (`home/HomeScreen.kt`) | 96 dp round buttons on a 360 dp screen sat on top of the first and fifth book (`shelf_6_phone.png`). | They follow the same 96 to 56 dp ease. |
| 5 | Gate script | It could not run on a phone (fixed swipe coordinates, buttons it could not find). | It scrolls by the screenshot's size and uses the keyboard's done key and Back when Cancel and Check are hidden. |

Tablets: the 1280 x 800 dp tablet is unchanged (stage scale 0.98 is above every threshold). Goldens that changed, and why: `window_story_split.png` (the fix asked for in the task), `window_story_wide.png` (a 1280 x 480 dp window: stage scale 0.585, card slot 62 dp instead of 96), `window_home_split.png`, `window_home_square.png` and `window_home_wide.png` (only the "Bedtime" and "Family" tags: 15 units at scale 0.5 to 0.76 is under 12 dp, now 12 dp). New goldens (small phone, 640 x 360 dp): `window_story_phone.png`, `shelf_6_phone.png`, `end_pip_phone.png`, `end_friends_phone.png`. Tests in `WindowSizeScreenshotTest` assert that the card's buttons are at least 48 dp and that the card starts below 80% of the stage height, in the square, split, wide and phone windows.

## What is left (not fixed)

Owned by task 1974 (`settings/`, `pack/`); I did not edit them:

1. **The grown-up question with the keyboard up, in landscape on a phone** (`settings/GrownUpGate.kt`): the dialog is squeezed above the keyboard (keyboard top at 163 dp of 360 on the small phone, 191 dp of 411 on the large one), its top is cut off, and Cancel and Check are scrolled out of view. A grown-up can still type the answer and press the keyboard's done key (that works; it was tested), and Back closes the dialog. This is the one thing a phone tester will notice. Suggested: on a screen under 480 dp high, put Cancel and Check on the same row as the answer field, or drop the dialog's padding.
2. **Settings and About are not scaled** (`settings/SettingsScreen.kt`, `AboutScreen.kt`): fixed 640 dp column, 52 sp title, 36 sp rows; on 360 dp of height only about one and a half rows show at once, so it is scroll-heavy but usable. The back arrow sits at the top-left under the status bar with no inset padding. UNVERIFIED on a phone with a corner notch: on the emulator's Pixel 7 the landscape cut-out is at the side, away from the arrow.
3. **The lock on Home** is a 96 dp circle in the top-right (its picture is 58 dp). It is large on a phone but not wrong.
4. `pack/`: nothing seen. The walks did not exercise the download (no network use in these walks).
5. On a foldable open, Settings shows a clickable view 44 dp high at the bottom of the screen. It is a row cut by the screen edge, not a small target.

In the player, home and end (mine, not fixed on purpose):

6. **The gesture handle** (the thin bar the system draws at the bottom with gesture navigation) lies over the card's last text line on the small phone. It is only drawn there; taps go through. Lifting the card would put it back over the scene.
7. The prompt banner text is 13 dp on the small phone (30 units x 0.44) and 15 dp on the large one. Readable; not raised.
8. The system's font size setting does nothing in the story, Home or end screens: all text is set from stage units (`Dp.toSp()` cancels the font scale). Not a phone problem, an accessibility gap.
9. **Upright tablet / split window.** The stage keeps its shape, so in a tall window it is a strip with paper above and below; the card sits on the strip. Works, but a lot of unused space. A layout that puts the card in the spare space below would be the next step.
10. Camera cut-outs: the stage is centred, so on phones it starts 60 dp or more from the side, but the emulator's screenshots do not draw the cut-out, so nothing was seen cut off by it. UNVERIFIED on real hardware, in particular for Settings and About, which are full width.
11. The emulator's two-display Pixel Fold ignored the landscape lock when its screen was overridden to a closed-fold size (the app opened upright at 360 dp wide). I do not know whether a real closed Fold behaves that way (UNVERIFIED); real phones under 600 dp keep the lock.
12. Not tested at all: a real phone, a real foldable, iPhone, Android 8 to 14 (the emulators were Android 16), the pack download.

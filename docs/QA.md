# Checking a build

Before a build goes to TestFlight and the LAN page, it is walked on the Android tablet emulator and the iPad simulator, and the narration is checked on both and in the browser prototype. The tools are in `tools/qa/`, and each script's header has its usage. Every script exits non-zero when a check fails. The iPad scripts use a booted iPad Pro 13-inch simulator unless given a UDID. The Android scripts run on a Linux host with the Android SDK and the `tu_tablet35` AVD. The iPad scripts run on a build Mac as the login user, with Maestro. Screenshots are reviewed with vision as contact sheets, and every finding is checked against the story files and the code before it is called a bug.

| Tool | What it checks |
|---|---|
| `android_walk.py` | Installs fresh, then sets the emulator's date one day later per launch so the app unlocks each bundled story in turn (see "Opening each bundled story"), opens the gift, lets every page's auto help finish, taps Next, and screenshots every page and the end screen. `KS_PAGE_S` (default 150) is how long a page may take. |
| `ios_walk.sh` | The same walk on the iPad simulator, with Maestro. Installs once, then `KS_DAY_SHIFT` 0, 1 and 2 on consecutive launches give the three stories. |
| `narration_check.py` | Android. Page 1 of each story plays its clip (AudioFlinger frames against the manifest), with no TTS. A word tap plays a short span of the clip. Bedtime plays the shared clip about 1/0.85 slower. (Task 1984: the check for a typed name and the snowy story went with the family story;) |
| `highlight_check.py` | Android. A screen recording while page 1 is read. The word pill moves in reading order, every move is within 0.25 s of a word start in the clip, and every word a frame of the recording falls on is visited. |
| `perf_compare.py` | Android. Frame times (`dumpsys gfxinfo`) and memory (`dumpsys meminfo`) of several release APKs on the tablet emulator, same scenes and steps, plus each APK's size. Hold the `emulator:<host>` lease. Emulator numbers compare builds with each other only (task 1966). |
| `touch_audit.py` | Android. Lists the clickable nodes under 48 dp and the text lines under 18 dp of the screen the emulator shows now. `android_walk.py` and `gate_check.py` run it on every screenshot when `KS_AUDIT=1`. |
| `gate_check.py` | Android. The grown-up gate with the soft keyboard up: hold, wrong and right answer, Cancel, Settings, About, a licence page, and Back to Home. |
| `ios_tap_check.sh` | iPad. The speaker button and a tap on the card's first word (`POINT`, for any day's story via `KS_DAY_SHIFT`), told apart in the app's audio queue log (a pop, then a short span of the clip). It fails when no word span plays. |
| `pill_timing.py` | The pill's moves and their timing in any recording (`xcrun simctl io recordVideo`, `adb shell screenrecord`). |
| `proto_check.py` | The browser prototype as published: the LAN page, or a checkout laid out the same way (`--repo`). It checks that the manifest is fetched, the clip plays, the highlight moves, there are no page errors, a line with no clip goes to speechSynthesis, and clips play without a speech voice. Headless Chromium through Playwright. |

## Checks on `main` (task 3205)

`main` is protected. A pull request needs `build`, `connectedDebugAndroidTest` and `ios` to pass, has to be up to date with `main`, and needs every review thread resolved. History stays linear, and force pushes and deletion are off. A check whose files did not change is skipped, which counts as passed, so a docs-only pull request does not wait. The file patterns are in the `changes` job of each workflow. On a pull request `connectedDebugAndroidTest` runs only when the instrumented tests or its own workflow change; after a merge it runs for every app change.

## Phones and other screens (task 1987)

`android_walk.py` and `gate_check.py` make the emulator another screen with `KS_WM_SIZE` (pixels, `WxH`) and `KS_WM_DENSITY` (dpi), reset at the end, and turn it with `KS_USER_ROTATION`. The `ks_phone` AVD (Pixel 7, Android 16) plays the small phone (`720x1280` at 320 dpi, 640 x 360 dp held sideways) and the large phone (`1080x2400` at 420 dpi, 915 x 411 dp). The results and the list of what is left are in `docs/PHONES.md`. On a foldable the emulator has two displays and adb prints a warning in front of a screenshot: `touch_audit.screencap()` cuts it off.

## Pitfalls
- The iPad simulator runs on the Mac's clock, and a time zone moves it by at most a day. Open other days' stories with `SIMCTL_CHILD_KS_DAY_SHIFT` (task 1541), in order (see "Opening each bundled story").
- `KS_DAY_SHIFT` moves only the story day. The app looks for new stories once per 24 real hours, so later days repeat old stories unless a check runs. Between days, with the app closed, move `last_check_ms` and `last_attempt_ms` in the pack folder's `meta.json` back 25 hours (task 2773).
- Maestro writes `takeScreenshot` files under `~/.maestro/tests/<run>/`, never into the working directory. Quote any flow value that contains `: ` (a JavaScript ternary), or the flow fails to parse.
- The emulator's `screenrecord` gives about 5 real frames a second, so short words fall between frames. The iPad simulator records at about 60.
- `highlight_check.py` matches each pill move to the nearest word start. That catches a highlight that runs late or early by more than about half a word: with the clip's word times stretched by 1.4 it fails, worst 0.26 to 0.53 s. It does not catch a pill that is always exactly one word off. That is checked on the iPad recording, where every word is seen and the moves can be matched in order: 19 moves for 19 words, each within 0.08 s of its own word.
- A word tap bounces the word and plays it, but does not move the pill, so check it by its audio.
- A bedtime page with its auto help can take more than a minute on the emulator.
- The landscape app is drawn sideways in the simulator's portrait framebuffer. Turn recordings and screenshots upright before reading them.

## Build 2 (2026-12-16, main f9889ed, APK 0.1.48)
### Narration (task 1396)
| Check | Android emulator | iPad simulator | Browser prototype |
|---|---|---|---|
| Page 1 plays its clip, not the TTS voice | PASS for all three stories, in the debug APK and the 0.1.48 release APK. AudioFlinger frames against the manifest: 147456/147120, 132096/131280, 201728/201192. | PASS: 6.16 s of audio for Pip's 6.13 s clip. | PASS on the LAN page (0.1.48). Before task 1533 it was 0 of 6: the clip code was only in `dist/`, and it threw on any browser with a speech voice. |
| The highlight follows the clip | PASS. Every move is within 0.17 s of a word start. Release: 0.15, 0.10 and 0.17 s. | PASS: 19 of 19 words, worst 0.08 s. | PASS |
| A word tap plays that word | PASS: a pop, then 0.36 s (release) or 0.45 s (debug) of the clip. | PASS: a pop, then 0.27 s ("Pip" is 0.32 s in the clip). The speaker button replays the whole line (6.16 s). | |
| Bedtime pace (shared clips at 0.85) | PASS: 1.68 s against 1.46 s, a ratio of 1.166 (1/0.85 = 1.176). | Same shared code. | |
| A line with no clip (name set to Zoe) | PASS: the TTS engine speaks it, and the pill moves through it in order. | PASS: the platform voice reads it (the text-to-speech bundles load only then), and 16 of 16 words light up in order. | PASS: it goes to speechSynthesis. |
| No crash or page error | PASS | PASS | PASS |

Sizes, from 0529451 (before narration) to 171c3d5 (main when measured; the two later commits change only the prototype and an iOS test hook):
- **Android:** the release APK (unsigned both times) grew from 3,504,269 to 6,608,402 bytes (+3.1 MB). The narration clips are 2,958,731 bytes of that. The signed LAN APK is 6,620,694 bytes.
- **iPad:** the release IPA grew from 12,365,137 to 15,449,161 bytes (+3.1 MB).

### Walks (task 1342)
- **Android emulator (the debug APK of 171c3d5; the 0.1.48 release APK of f9889ed then passed `narration_check.py` and `highlight_check.py`):** all three stories ran from the gift to the end screen, with no crash: Pip 6 screens, the snowy story 7, the bedtime story 6. Review of the 43 screenshots found no app defects. Story-content nits (sky time, props carried from page to page) went to task 1544.
- **iPad simulator (iPad Pro 13-inch (M5), iOS 27.2, main f9889ed):** with Maestro and `KS_DAY_SHIFT` 0, 1 and 2, all three stories ran from the gift to the end screen with no failed step. They took the same paths as on Android: Pip 5 pages, the snowy story 6, the bedtime story 5, each followed by its end screen. Review of the 20 screenshots found no app defects: the app is full screen, nothing is cut off, and every story page has its Next arrow. On the 4:3 screen the stage keeps its aspect ratio, on paper-coloured bands above and below; the Android tablet has the same bands at its sides.

## Build 3 (2026-12-22, main aabb9d0, TestFlight 0.1.0 (3), APK 0.1.59)
- **Walks:** all three stories ran from the gift to the end screen on the Android tablet emulator (the release APK) and on the iPad simulator (iPad Pro 13-inch (M5)), with no crash and no failed step. Review of the screenshots found no blank or cut-off page, and every story page has its Next arrow.
- **Narration (Android, release APK):** `narration_check.py` 16 of 16. New in this build: with a typed name in lowercase, the snowy story's first line plays that name's own clip (131072 frames against 130080) and no TTS track.
- **Browser prototype:** `proto_check.py` 6 of 6.
- **Picture nits, not blocking:** Pip's flower stays on the grass after "tucks the flower under her wing"; one of Bo's cookies lies far from him; the present is already at the house while Matt walks there; the "?" on tomorrow's silhouette sat above short friends (fixed with task 1959).

## Opening each bundled story (task 1959)
Home no longer picks the story by `epochDay % count`. The app unlocks one story a day (`docs/PACK_FORMAT.md` section 5): on a fresh install the first launch shows story 1, and each later local day unlocks the next one. With no pack index applied the order is the bundled story ids: `goodnight-bo`, `pips-big-paddle` (task 1984 took the third, a family story, out of the app). A family story from an installed family pack is outside any index, so it stays on the shelf and is not scheduled.

To reach story N on a test device: install fresh (or clear the app's data), then launch it on N consecutive days, in order. A launch on a missed day unlocks the stories of the gap together and today's is the newest, so launching only on day N-1 of a fresh install gives story 1, not story N.
- **Android emulator:** set the device date (`adb shell date MMDDhhmmYYYY.ss`) to day 0, launch, set it to day 1, launch, and so on (what `android_walk.py`, `narration_check.py` and `highlight_check.py` do). Once all three are out, a date not later than the last one counted keeps the last story on Home; a later date starts the one-a-day repeat.
- **iPad simulator:** the simulator cannot set its own clock, so `SIMCTL_CHILD_KS_DAY_SHIFT=n` adds n whole days (-366 to 366) to the app's local day. It is read only on iOS and no device sets it. Install once, then launch with shift 0, 1, 2 in turn (`ios_walk.sh`; `ios_tap_check.sh` runs shifts 0 to `KS_DAY_SHIFT` for you).

## The shelf (task 1960)
Home's shelf is a sideways-scrolling row, newest story first, with a round arrow at each edge when there is more to see and, once there are more than five books, a moon button that jumps to the newest bedtime story. Books and buttons are tapped by test tag in the Robolectric tests (`HomeShelfTest`); on a device the book tags are `book-<story id>`, so the QA scripts that tap a shelf book must first page with the arrow (`shelf-forward`) if the book is not among the first five. The bundled walk scripts only use today's gift and are unaffected. Scroll smoothness on the tablet emulator needs a build with many stories installed; it was NOT measured for this task (UNVERIFIED).

## Settings downloads (task 1961)
Settings now has the story-download controls between the sound switch and About (`Download stories`, `Wi-Fi only`, the storage line, `Check for new stories`, `Remove downloaded stories`), so About can be below the fold on the tablet. `gate_check.py` swipes up to find it, and it checks "Back from About is Settings" by the `Download stories` row. Not run on an emulator for this task (UNVERIFIED); the Robolectric tests (`SettingsDownloadsTest`, `GrownUpBackTest`) cover the controls. The Wi-Fi-only setting on a real device (Android `ConnectivityManager`, iOS `allowsCellularAccess`) is also UNVERIFIED.

## Family story pack check (task 1974)
`tools/qa/family_check.py APK GOOD BAD NEWER OUT` on the tablet emulator uses the real system file picker: a pack for a newer app is refused, a good one is added and its story is on the shelf after a restart, a pack opened from another app waits for the grown-up's yes and does not start the app twice, a newer version replaces the old one, and Remove asks first. 2026-12-22: 14/14. The packs are built from `tests/fixtures/family-example-src` (see the script's header). iPad: the document picker, AirDrop and the backup exclusion were only compiled; check them in task 2100.

## Final art in the app, against Build 3 (task 1966, 2026-12-23)
Tablet emulator `tu_tablet35` (2560x1600, software GL), `tools/qa/perf_compare.py`, release APKs signed with a throwaway key, one run per build: 22 s of the first page after three taps on the first friend. "base" is main before this task (7114e02), so it shows what the art change alone does; Build 3 (aabb9d0, 0.1.59) also differs in its stories and code. Every frame is "janky" on the emulator, so only the comparison means anything. An emulator is not a real tablet: UNVERIFIED on hardware. One run per cell, so differences under about 30% are noise (the same build on its 2nd and 3rd day gave p50 350 and 350 ms, and frames 164 and 171).

| Scene | Build | Frames in 22 s | p50 / p90 / p99 ms | PSS MB | Native heap MB |
|---|---|---|---|---|---|
| Forest sunset (Bo p1) | Build 3 | 144 | 450 / 600 / 800 | 67 | 49 |
| | base | 164, 171 | 350 / 450 / 600 | 75 | 50 |
| | **this task** | 111 | 600 / 850 / 1000 | 106 | 80 |
| Pond day (Pip p1) | Build 3 | 182 | 350 / 450 / 550 | 72 | 47 |
| | base | 125 | 500 / 750 / 900 | 73 | 47 |
| | **this task** | 100 | 600 / 850 / 1050 | 94 | 75 |

Release APK size: Build 3 6,899,601 bytes (three stories); base 5,699,702; this task 5,879,245 (+180 KB, +3% over base).

**After the fix (review, same day).** The grass was two stage-sized vectors, about 16 MB of bitmap each on a tablet; it is now the 70-unit strip it fills, and the light is one small picture drawn once. Second run, same emulator and steps, two or more runs per cell:

| Scene | Build | Frames in 22 s | p50 / p90 / p99 ms | PSS MB | Native heap MB |
|---|---|---|---|---|---|
| Forest sunset | base | 169-172 | 300-350 / 450 / 500-600 | 74-76 | 49 |
| | first version | 113, 119 | 550 / 750 / 900-950 | 103, 104 | 77-78 |
| | **merged version** | 161-170 | 350 / 400-450 / 500-600 | 78-80 | 52 |
| Pond day | base | 181, 182 | 300 / 400 / 450 | 72-73 | 47 |
| | first version | 119 | 500 / 700 / 750 | 101 | 75 |
| | **merged version** | 169, 172 | 350 / 450 / 550-600 | 76-77 | 49 |

The merged version costs about 4 MB and up to about 7% of the frames against base; its release APK is 5,903,318 bytes. Still to check on a real tablet before the store build (#1994).

## 1.0.1 on the iPad simulator (task 2773, 2026-12-26)
iPad Pro 13-inch simulator, commit 9165e92, story pack 4. The app is iPad only on Apple, so no iPhone window was checked.

| Check | Result |
|---|---|
| Private names in the built app | none |
| `ios_tap_check.sh`, fresh install | passed: a pop, then a 0.16 s span of the clip |
| Update from 1.0.0 (e9d15a1) on day 13, data kept | 10 stories before and right after the update; 18 after the next daily check, the first 10 still there |
| New stories played to the end | days 13 (snowy hill), 14 (meadow), 15 (burrow), 16 (orchard), 18 (cove), 22 (puddles): the expected story each day, every page looked at |
| Day 15 offline | played to the end, 19 stories kept |
| Stories unlocked | 18 on day 13, 27 on day 22 |
| Crash reports | none |

After an update the new stories arrive with the next daily check, so up to a day later. Until then the app repeats an old story. This is by design (`docs/PACK_FORMAT.md`, section 4).

Not checked: a real iPad.

## 1.0.1 on Android (2026-12-26, commit 9165e92, bundle 1.0.1 / 10001, task 2772)
Tablet and phone emulators, with the release bundle turned into APKs.

- **Walk:** ten stories to the end on the tablet, eight of them new, all five new places, three bedtime stories. No crash, no missing picture. Two new stories on the small and on the large phone screen, and the grown-up gate on all three.
- **Update from 0.2.0, the closed test's version:** on days 13 and 14 the old app shows story 12 again; after the update on day 15 it shows a new story, the older ones are on the shelf and the sound setting is kept.
- **Offline:** day 15 after the pack was loaded, and a fresh install that never had a network.
- **Too old for the pack** (a local index whose newer stories need 9.9.9): four different installed stories on four days in a row.
- **Requests:** 99 to the pack's host, all GET, no query, body or cookie.
- **Narration:** 7 of 7. **Highlight:** `highlight_check.py` reported a failure on 1.0.1 and on 0.2.0. Its recordings also hold pill-coloured spots outside the sentence: the "Bedtime" tag on Home before the tap, and the glowing mushrooms after the line. Without those readings the worst move is 0.15 s from its word (limit 0.25 s).
- **In the crash log of the "too old" run:** a process that died at start, in Android's certificate code, each time the test changed the date. The test replaces the system certificates; the app was not running at that moment and went on normally. The runs with the real certificates have an empty crash log.
- **Not checked:** a real phone or tablet.

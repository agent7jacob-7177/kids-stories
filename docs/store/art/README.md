# Store art

- `play-icon-512.png`: made by `tools/app_icon/make_icons.py`.
- `play-feature-1024x500.png`: Play's feature graphic (24-bit PNG, no alpha), layout B. Made by `python3 tools/store_art/make_feature.py` (needs playwright, chromium, pillow). It writes everything below too.
- `feature-options.png`, `feature-a/b/c.png`: the three layouts, full size and at 340 px wide.
- Alt text for the Play form (under 140 characters): "Fern the frog laughs beside the pond, with Pip the duckling and Bo the rabbit. Giggle Hollow."
- Fern's face is the app icon's drawing without its yellow badge, because Play asks for no feature graphic that copies the icon. Nothing is drawn by hand or taken from outside the repo.

## Screenshots (task 1991)

Real screens of the app (never mock-ups), six scenes in this order, each with a 2 to 5 word caption (set in `tools/store_art/make_screens.py`, checked by `tests/test_store_screens.py`):

1. `01-pond-help` "Find the hiding friend": Pip and the Big Paddle, the find help done, Pip and Fern in view.
2. `02-pick-friend` "Pick a friend": the page where the child picks Fern or Tully.
3. `03-bedtime` "Sleepy bedtime stories": Goodnight, Bo, in the forest at night.
4. `04-gift` "Open a story each day": Home with the gift box.
5. `05-friends` "Meet the animal friends": the Animal Friends book (seven public friends and the "coming soon" card; no "Family" silhouette appears in this build).
6. `06-grownup` "Grown-up settings behind a lock": Settings after the hold and the question. The caption does not say "no ads, no accounts": the screen does not show it. `CLAIMS.md` would allow it, but the audit at task 1994 is still open.

| Folder | Size | Status |
|---|---|---|
| `play-phone/` | 1920 x 1080 | done (emulator, 915 x 411 dp phone) |
| `play-tablet7/` | 1920 x 1080 | done (the tablet emulator, same raw captures as the 10-inch set) |
| `play-tablet10/` | 2560 x 1440 | done (Pixel Tablet-class emulator, 1280 x 800 dp) |
| `apple-ipad13/` | 2752 x 2064 | **waiting for raw captures**: no Mac here. Run `tools/store_art/capture_ipad.sh` on a build Mac (not run, UNVERIFIED), then `python3 tools/store_art/make_screens.py OUT/raw apple-ipad13` |

`screens-sheet.png`: all 18 Play pictures at thumbnail size (rows: phone, 7-inch, 10-inch).

Format: JPEG (24-bit RGB, no alpha, quality 92), each under 1 MB (a 24-bit PNG of the same pictures is 1.2 to 3 MB). Limits and sources: `docs/store/SOURCES.md`. The 7-inch and 10-inch sets show the same captures at two sizes: Play's page does not give separate 7-inch and 10-inch rules (UNVERIFIED), and the app's stage is the same on both.

Redo them: boot `tu_tablet35` (hold the `emulator:agent7` lease), build the debug APK, then
`python3 tools/store_art/capture_android.py app-debug.apk /tmp/raw/tablet tablet` and `... /tmp/raw/phone phone`, then
`python3 tools/store_art/make_screens.py /tmp/raw/tablet play-tablet10` (also `play-tablet7`), `... /tmp/raw/phone play-phone`.
The raw captures (1 to 3 MB each) are not committed. The capture shuts the status bar off (`cmd statusbar send-disable-flag`); the framing cuts story pages to the app's fixed stage and paints out the thin gesture handle. No child's name is on any picture (the app asks for none), no device frame, no badge, no price.

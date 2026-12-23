# What the listings claim, and the file that proves it

Task 1990. Each row is a sentence (or idea) in `texts.json`. The listing itself carries no file names. "In 1.0" says whether the claim depends on work that is planned but not merged on 2026-12-22 (read `docs/PLAN.md`); those rows must be re-checked at task 1994 (release candidate) with the real build.

| Claim in the listing | Proof (file) | In 1.0? |
|---|---|---|
| Your child helps on every page: tap, find, count, rub, drag, pick a friend | `kit/kit.json` `help_types`; one `help` per page in `stories/samples/*.json`; `shared/src/commonMain/kotlin/com/code7/kidsstories/help/*Moment.kt` | Yes (built) |
| "Three lily pads need counting", "a lantern needs dimming", "a friend is hiding" | `stories/samples/edited/pips-big-paddle.json` (page p1: count, lily-pad, 3; page p4a: find Fern), `goodnight-bo.json` (lantern dim, `engine/StoryEngine.kt`; page p6: find Hazel), `help/FindMoment.kt` | Yes (task 1984 replaced the bells, which came from the removed family story) |
| If your child waits, the page helps itself | `help/HelpMoment.kt` (`autoMs = 16_000`), `help/HelpHost.kt` | Yes |
| Pick a friend and the story goes a different way; every ending is happy | `help/ChooseMoment.kt`, `engine/Paths.kt`; two forks per story (`docs/STORY_FORMAT.md`) | Yes. "Every ending is happy" is a story rule (`tools/validate_story.py`), not code |
| A warm voice reads each story aloud, words light up, tap a word to hear it | `narration/ClipNarrator.kt`, bundled clips in `shared/src/commonMain/composeResources/files/voice/`, `card/StoryCard.kt` (`onWordTap`), `player/StoryScreen.kt` | Yes. The bundled manifest holds clips of the two bundled stories and the shared line only; the build check (`tools/check_private_names.py`) finds no real name in the APK, AAB or IPA (task 1984) |
| Tap, pet or tickle a friend | `friends/FriendLife.kt` (tap reaction, hold = pet, rub) | Yes |
| Animal Friends book fills in as your child meets them | `end/FriendsBook.kt`, `progress/ProgressStore.kt` | Yes. Since task 1984 the book shows the seven public friends and "New friends coming soon"; the two family-only friends (their art stays in the app) are hidden unless an installed family pack uses them (`home/HomeModel.kt` `Library.of`) |
| A story to open each day, gift box, tomorrow's silhouette, shelf of stories read | `home/HomeScreen.kt`, `home/HomeModel.kt`, `pack/DailySchedule.kt`, `docs/PACK_FORMAT.md` section 5 | **Depends on #1962** (publish the pilot pack). The app code is merged (#1959, #1960). With only the two bundled stories (no pack) the child sees Goodnight, Bo on day 1, Pip and the Big Pond on day 2, then the two again, one a day (`FirstDaysTest`); nothing new arrives. If the pack is not live at 1.0, drop the "new story each day" sentences in the promotional text, description and What's New |
| Some stories are for the end of the day: read more slowly, sleepy animals, screen dims | `stories/samples/goodnight-bo.json` (`mode: bedtime`), `narration/ClipNarrator.kt` (`BEDTIME_COMMON_RATE = 0.85f`), `end/EndScreen.kt` (dim after a bedtime story), `help/` bedtime variants. This is a property of a story. There is no setting | Yes |
| Free; no ads, purchases, subscriptions or accounts | `docs/PLAN.md` Decisions (free, no purchases or ads); `app/src/main/AndroidManifest.xml` (no billing, no ads SDK); no sign-in code | Yes. Audit at 1994 (G4 in `docs/STORE_COMPLIANCE.md`) |
| The app asks for nothing about your child; what has been played stays on the device | `settings/SettingsScreen.kt` (`showName` is false without a family story), `home/HomeModel.kt` (`usesChildName`), `settings/PersistentProgressStore.kt`; `SettingsFamilyTest` | Yes (task 1984). With a private family pack installed a grown-up can type a name; it stays on the device, and the privacy page says so |
| Downloads new stories from a public web page; can be switched off or limited to Wi-Fi | `settings/SettingsScreen.kt` ("Download stories", "Wi-Fi only"), `settings/StoryDownloads.kt`, `pack/PackTransport.kt`, `docs/PACK_FORMAT.md` section 8. On by default (agent07, after #1985); Wi-Fi only on by default (`settings/AppSettings.kt`) | Yes |
| Grown-up area behind a lock: hold three seconds, answer a question | `settings/GrownUpGate.kt`, `settings/GateMath.kt` (two-digit multiplication, new each time) | Yes |
| Children see no links and no store | The only link out is "Privacy policy" in `settings/AboutScreen.kt`, behind the gate. No purchase code | Yes |
| Two stories are inside the app and work without internet | `docs/PACK_FORMAT.md` rule 1; `stories/samples/edited/` (goodnight-bo, pips-big-paddle) | Yes (task 1984 took the third, a family story, out). A third approved public story may be added after #1955; then change the count here and in `texts.json` |
| Stories written with AI help and checked by people; no chatbot; voice is computer-made | `settings/AboutScreen.kt` (`AboutInfo.STORIES_AI`, `VOICE_AI`) and `docs/STORE_COMPLIANCE.md` section 4. The listing uses the same words | Yes. The art line is left out until the art source is decided (#1348) |
| Apple: made for iPad, in landscape. Google: made for phones and tablets, held sideways | `iosApp/project.yml` (`TARGETED_DEVICE_FAMILY: "2"`, iPad only), `app/src/main/AndroidManifest.xml` (`sensorLandscape`, no screen-size limit), `docs/PHONES.md` (walks on two phone sizes, a foldable and a tablet) | Yes (Jacob, 2026-12-23). Checked on emulators; not yet on a real phone |
| No camera, microphone, location, contacts or notifications | `app/src/main/AndroidManifest.xml` (only `INTERNET` and `ACCESS_NETWORK_STATE`), `iosApp/iosApp/Info.plist`, `iosApp/iosApp/PrivacyInfo.xcprivacy` | Yes. Re-run the merged-manifest audit at 1994 |

## Left out on purpose

- Any real child's name, the two family-only friends, family stories and the family pack (not in the store version; `docs/PLAN.md`; `tools/check_private_names.py` checks the built app).
- The MIT license and the open-source repository.
- Any "educational", learning, school-readiness or development claim, and any age-benefit claim. We cannot prove one.
- "COPPA compliant" and any other legal-compliance claim. The checker (`tools/check_store_texts.py`) rejects these words.
- "Bedtime mode" as a setting.
- The art source (#1348 is open).
- iPhones, Fire tablets, the Play Age Signals and Declared Age Range APIs.

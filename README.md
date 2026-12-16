# Kids Stories (working title: Pop-Up Pals)

An interactive picture-book app for children aged 4-6 (Android + iPad). A new story every day:
each page is a layered scene with animals the child can touch, the story text stays in front and is
read aloud, and every page asks the child to help (tap, find, count, rub, drag, pick a colour, choose
a friend). Two choices per story change what happens.

**Status:** concept phase. Nothing is shipped. Tracking: agent_tasks project `kids-stories`.

| Path | What |
|---|---|
| `docs/CONCEPT.md` | The agreed concept and open decisions |
| `docs/STORY_FORMAT.md` | Story-as-data contract (v0.1) |
| `kit/kit.json` | The art kit: settings, props, friends, help types |
| `tools/validate_story.py` | Story checker (stdlib) |
| `tools/draft_story.py` | Drafts a story with the local model and repairs it until the checker passes |
| `tools/briefs/` | Story briefs for the drafter |
| `stories/samples/` | Sample stories (with drafting logs) |
| `prototype/` | Clickable story player prototype (HTML) |

```
python3 -m pytest -q tests
python3 tools/validate_story.py stories/samples/*.json
```

## Build the app

Kotlin Multiplatform with Compose Multiplatform: `:app` (Android shell), `:shared` (UI and logic for both
platforms) and `iosApp/` (iPad shell, generated with XcodeGen). Needs JDK 21 and the Android SDK
(`local.properties` with `sdk.dir`).

Android (debug APK in `app/build/outputs/apk/debug/`):

```
./gradlew assembleDebug
```

iOS (on a Mac with Xcode and XcodeGen; iPad only, landscape):

```
cd iosApp && xcodegen && open iosApp.xcodeproj
```

The sample stories (`stories/samples/edited/`) and `kit/kit.json` are copied into the app at build time
by the `copyBundledContent` task in `:shared`; there is no second copy in git.

Checks (same as CI): `./gradlew assembleDebug lintDebug ktlintCheck detekt testDebugUnitTest :shared:testAndroidHostTest verifyRoborazziDebug`.
Re-record the screenshot goldens with `./gradlew recordRoborazziDebug`.

## Android test build

Generate a release-signed APK and a LAN install page:

```bash
source ~/.config/kids-stories/signing.env
./scripts/publish_test_apk.sh
```

This writes `~/srv/giggle-hollow/index.html` and the APKs. Serve the directory
with any HTTP server (e.g. `python3 -m http.server 8790`) and open
`http://<host-ip>:8790/` on the tablet.

**ADB fallback:** `adb install -r app/build/outputs/apk/release/*.apk`

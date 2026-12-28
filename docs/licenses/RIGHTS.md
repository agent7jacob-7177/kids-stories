# Rights record

What the app ships, where it comes from, and what each licence asks of us (task 1973, checked 2026-12-22). This is a record, not legal advice.

**Result:** nothing third-party in the app blocks a free store release. Two things remain: an in-app credits screen (#1985), and the note on AI-made content below.

## Shipped in the app

| Part | Source | Licence | What it asks |
|---|---|---|---|
| Story text font: Andika | SIL International | OFL 1.1 ([text](Andika-OFL.txt)) | Ship the copyright notice and licence; don't sell the font alone; no reserved names on modified versions |
| Title font: Fredoka | The Fredoka Project Authors | OFL 1.1 ([text](Fredoka-OFL.txt)) | Same |
| Narration clips (voice D) | Made offline with [Qwen3-TTS VoiceDesign](https://huggingface.co/Qwen/Qwen3-TTS-12Hz-1.7B-VoiceDesign) and [Base](https://huggingface.co/Qwen/Qwen3-TTS-12Hz-1.7B-Base) | Models: Apache-2.0 (model cards) | The app ships audio only, not the models. The voice was designed from a text description; no real person was recorded or cloned |
| Sound effects | Synthesised from maths by `tools/sfx/render_sfx.py` | Our own work | Nothing; no samples or libraries used |
| Art, stories, `kit/kit.json` | Made for this project with AI help, then reviewed and edited | Our own work, see below | Nothing third-party |
| Kit 1.0 art: 7 friends, 21 props, 3 settings (#1348 decision A, #1965) | Our own vector code in `prototype/src/art.js`; no AI pictures, no third-party art | Our own work; record per item in [ART-KIT-1.0.md](ART-KIT-1.0.md) | Nothing; keep the git history as the edit record |
| Kotlin, kotlinx, AndroidX, Compose Multiplatform, Okio, JSpecify | Maven POM of every library in `releaseRuntimeClasspath` | Apache-2.0 | Include the licence text and any notices |
| `datastore-preferences-external-protobuf` | Google protobuf, inside DataStore | BSD-3-Clause | Include the copyright notice and licence text |
| `com.google.guava:listenablefuture:1.0` | Google Guava, through AndroidX | POM names none; [Guava](https://github.com/google/guava) is Apache-2.0 | Same as Apache-2.0 |
| Android only: CameraX 1.7.0 (`androidx.camera`, task 1979), with what it brings along: Dagger, Guava, AutoValue annotations, `javax.inject`, `jakarta.inject` | Google; the live camera picture for a drawing | Apache-2.0 ([text](CameraX-Apache-2.0.txt)) | Same as Apache-2.0 |
| Android only: libyuv, inside CameraX's `camera-core` | The LibYuv Project Authors | BSD-3-Clause ([text](LibYuv-BSD-3-Clause.txt)) | Include the copyright notice and licence text; it is in the in-app credits |
| Cut-out of drawings and the test pictures of drawings (task 1979) | Our own Kotlin; pictures drawn by `tools/drawings/make_fixtures.py` | Our own work | Nothing; no real child's drawing or photo is used |
| iOS only: Skiko, with Skia inside | JetBrains, Google | Skiko Apache-2.0, Skia BSD-3-Clause | Include both texts |

The library rows cover the Android release classpath. The iOS list was not resolved from a build; #1985 should generate the credits from both platforms.

## Not shipped (build and test only)

| Tool | Licence |
|---|---|
| Android Gradle Plugin, detekt, Roborazzi | Apache-2.0 |
| ktlint and its Gradle plugin, Robolectric | MIT |
| JUnit 4 | EPL-1.0 |

## AI-made content

US copyright covers human authorship. Purely AI-generated parts may not be protected, so others might be able to copy them; that doesn't stop us shipping them. Our edits, selection and arrangement are the stronger claim. Keep the edit history, and ask a lawyer before relying on copyright or registering it. The final art source (#1348) has its own row above and a record in [ART-KIT-1.0.md](ART-KIT-1.0.md).

## Redo this check

Run `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` and read the `<license>` tag in each POM. Repeat it before each store release and whenever a library, font, voice or art source is added.

# Giggle Hollow (kids story app): build plan v0.3 (2026-12-15)

**Goal:** get a testable version onto Aditi's iPad (TestFlight) and an Android tablet as soon as possible. Build it in small tasks at the lowest cost, then deliver the rest of `docs/CONCEPT.md` in later phases.

**Where we are:** phase 0 is done: the concept, 3 sample stories and the browser prototype (tasks 1299–1303). Aditi enjoyed the prototype and loved the interactions, but the browser version was a bit glitchy.

Tracking: agent_tasks project `kids-stories` (Task Desk). The epics are #1314 (phase 1) and #1323 (phase 2), with #1344–#1350 for the later phases.

## Approach
- **A native app on the same stack as Word of the World:** Kotlin Multiplatform with Compose Multiplatform. All screens and logic live in `:shared`. Android (`:app`) and iOS (`iosApp/`, XcodeGen) are thin shells. The app is for tablets only, in landscape, on a fixed 1180×820 stage scaled to the screen: exact on an 11" iPad, letterboxed elsewhere.
- **Port the prototype, don't redesign it.** `prototype/src` is the spec for layout, art, timings and interactions. The story format (`docs/STORY_FORMAT.md`), the kit (`kit/kit.json`) and the 3 edited stories are used as they are.
- **Art:** a script exports the prototype's drawings to vector resources, so nothing is redrawn by hand. The test build has one look.
- **Narration:** the tablet's built-in voice with word highlighting, which is free and works offline. The real narrator voice comes in phase 6.
- **Privacy:** offline, no accounts, ads, analytics or network calls. Nothing about the child leaves the tablet, which meets the Apple Kids category and Google Families rules from the start.
- **Delivery:**
  - iPad: TestFlight internal testing, so there is no Apple review. It uses the same Mac runners and signing scripts as Word of the World.
  - Android tablet: a signed test APK installed from a link on the home network. The Play Store isn't needed until phase 7.

## Phases
| Phase | Goal | Milestone | Rough timing |
|---|---|---|---|
| 1 Skeleton (#1314) | App skeleton, CI, both delivery paths | Placeholder app opens on both tablets | 1–2 days after Jacob's Apple steps |
| 2 Playable build (#1323) | The three stories natively, with every help moment, narration, friends, home and end screens | Build 2 on both tablets (a "Pip playable" build goes out earlier) | About a week after phase 1; aiming for before Christmas, not promised |
| 3 Family feedback (#1344) | Fixes from Aditi's test | Build 3 | Tasks are created from the feedback |
| 4 Daily stories (#1345) | Monthly Qwen batch with the stricter checker, review page, in-app download, one story unlocked per day, theme requests | New stories arrive without an app update | Later |
| 5 Personal touches (#1346) | Name read aloud, family voices, drawings come alive, private family pack | | Later |
| 6 Art and voice (#1347) | Final art in the chosen look, narrator voice licensed for store use | | Later; art source decided first (#1348) |
| 7 Store release (#1349) | Name, price, privacy policy, Kids/Families rules, listings, reviews | In the stores | Later; Play's 12-tester closed test can start early (#1350) |

## Phase 1 and 2 tasks
Lane by size (task 814): XS/S go to local Qwen (agent07, agent7, agent007), M to Claude Code Sonnet on agent7, and L or work that failed on Sonnet to Opus. Review, merges and ops are done by agent07 main.

| # | Task | Size | Lane | Waits on |
|---|---|---|---|---|
| 1315 | Decide: app ID, test-build look, tablets, what glitched | XS | Jacob | – |
| 1316 | Mac runners for the repo; clone on worker hosts | S | main (ops) | – |
| 1317 | Architecture contract `docs/APP_ARCHITECTURE.md` | S | main | 1315 |
| 1318 | Skeleton seeded from Word of the World (`:shared`, `:app`, `iosApp`, CI) | M | Sonnet | 1315 |
| 1319 | Apple setup: app record, 4 repo secrets, TestFlight testers | XS | Jacob | 1315 |
| 1320 | Build 1 to TestFlight | S | main | 1316, 1318, 1319 |
| 1321 | Android test APK and LAN install link | S | local Qwen | 1318 |
| 1322 | Install build 1 on both tablets | XS | Jacob | 1320, 1321 |
| 1324 | Art export script: prototype drawings to vector resources | S | local Qwen | 1317, 1318 |
| 1325 | Story and kit model + loader | S | local Qwen | 1317, 1318 |
| 1326 | Story engine: pages, choices, memory, fill-ins, paths found | S | local Qwen | 1325 |
| 1327 | Stage and scene renderer in the test-build look | M | Sonnet | 1324, 1325 |
| 1328 | Story card and narration with word highlighting | M | Sonnet | 1326 |
| 1329 | Help moments 1: banner, framework, tap, say, rub | M | Sonnet | 1326, 1327 |
| 1330 | Help moment: find | S | local Qwen | 1329 |
| 1331 | Help moment: count | S | local Qwen | 1329 |
| 1332 | Help moment: drag | S | local Qwen | 1329 |
| 1333 | Help moments: colour pick and choose | S | local Qwen | 1329 |
| 1334 | Hints and auto-help | S | local Qwen | 1329 |
| 1335 | Animal friends come alive | M | Sonnet | 1327 |
| 1336 | Sounds | S | local Qwen | 1317, 1318 |
| 1337 | Home screen | M | Sonnet | 1326, 1327 |
| 1338 | End screen and Animal Friends book | S | local Qwen | 1337 |
| 1339 | Bedtime mode | S | local Qwen | 1327, 1328 |
| 1340 | Grown-up gate and settings | S | local Qwen | 1337 |
| 1341 | Tablet checks: goldens, all 12 paths on a tablet emulator | S | agent7 | 1330–1333, 1338 |
| 1342 | Build 2 to TestFlight and APK; walkthrough review | S | main | 1328, 1334–1336, 1339–1341 |
| 1343 | Family test of build 2 | XS | Jacob | 1342 |

Local rows each own their own files, so the three local hosts can work in parallel. When a local row fails twice, it moves to Sonnet.

## Jacob's part
- **Done:** the four questions (#1315) and the app name.
- **Apple (#1319), about 15 minutes:**
  - Register the bundle ID and create the App Store Connect app record.
  - Add the same 4 secrets the other apps use (`APPLE_TEAM_ID`, `ASC_KEY_ID`, `ASC_ISSUER_ID`, `ASC_KEY_P8`) to this repo.
  - Put himself and Preeti in an internal TestFlight group.
  - On the iPad: TestFlight doesn't allow accounts under 13. If the iPad uses Aditi's own Apple Account, sign a parent into **Media & Purchases** only (Settings > name > Media & Purchases), then install TestFlight.
- **Android tablet:** allow the one-time "install unknown apps" prompt when opening the APK link.
- **Later:** the family test sessions, the art source and budget (#1348), and the store name, price and Play closed test (#1350).

## Costs
- **Cash:** $0. The Apple Developer and Play accounts are already paid, models run locally, and the APK is hosted on the LAN.
- **Claude Max:** about 6 Sonnet runs for the M rows (#1318, 1327, 1328, 1329, 1335, 1337). Opus is used only if Sonnet fails.
- **GitHub Actions:** the repo is private, so Android CI uses GitHub's free 2,000 minutes a month (path-filtered). iOS builds run on our own Macs.

## Risks
- **Art conversion** may lose gradients or effects. Task 1324 starts with a 3-item spike, with drawing the SVGs at runtime as the fallback.
- **TestFlight is not allowed for under-13 accounts.** The Media & Purchases switch above works around it.
- **A Fire tablet** has no Play Store, so it stays on the sideloaded APK. Its built-in voice may differ.
- **Local Qwen Kotlin quality:** rows stay small, are reviewed before merge, and escalate to Sonnet when they fail.
- **Browser glitches** may be interaction problems, not browser problems. The answers to #1315 go into the phase-2 briefs.

## Decisions
Decided by Jacob on 2026-12-15 (#1315 and in chat).
- **Name: Giggle Hollow**, the place where the animal friends live. It is used for test builds and the stores.
  - Checked on 2026-12-15: no app with this name on the App Store or Google Play, and gigglehollow.com and gigglehollow.app are unregistered.
  - The only other uses found are a trail area in the Catskills (NY DEC) and the small-kids ride area at Happy Hollow Park in San Jose.
  - A trademark search is part of phase 7 (#1350).
  - Ruled out as taken: Pop-Up Pals (Playskool/Battat), PopTale, Pop-Up Tales, Foldtale, StoryHug, Puddlepop, Hoppaloo, Wobbleberry, Hedgehugs, Pom Pom (a book character).
  - "Pip" is a common character name in similar apps, so Pip stays a character and is not used in the app name.
- **App and bundle ID:** `com.code7.kidsstories`. It is permanent and never shown to users, so the name can change without touching it.
- **Look for the test build:** Paper pop-up.
- **Test tablets:** Aditi's iPad, through TestFlight. Jacob has no Android tablet at hand (2026-12-15), so Android builds are checked on the tablet emulator (CI, agent7, agent007). The LAN APK link http://10.131.1.40:8790/ stays up for when a tablet or an Android phone is available. Builds target iPadOS 16+ and Android 8+ (minSdk 26) without Google Play services.
- **Domain:** gigglehollow.com is not registered (Jacob, 2026-12-15).
- **Narration voice:** Jacob found the built-in speech voices "very robotic" and picked sample **D** (2026-12-15) from four open-weight voices (`docs/design/voice/`). D is Qwen3-TTS VoiceDesign, Apache-2.0, rendered offline. Every spoken line ships as a pre-rendered clip in that voice. The voice is locked by cloning sample D with the Qwen3-TTS Base model, and word timings come from forced alignment (task 1363). The app and the prototype play the clips (task 1362). The platform voice is only the fallback for lines with no clip, such as another child's name.
- **Browser glitch:** some taps didn't register. The app uses large hit areas, gives visible feedback on every tap, and accepts taps during animations.

# Giggle Hollow (kids story app): build plan v0.4 (2026-12-21)

**Goal:** get a testable version onto Aditi's iPad (TestFlight) and an Android tablet as soon as possible. Build it in small tasks at the lowest cost, then deliver the rest of `docs/CONCEPT.md` in later phases.

**Where we are (2026-12-21):** phases 0-2 are done. Build 2 plays all three stories in the narrator's voice on the iPad (TestFlight), and the family test asked for no changes. Build 3 (polish) is next.

Tracking: agent_tasks project `kids-stories` (Task Desk). The open epics are #1945 (Build 3), #1345 (daily stories), #1346 (personal touches), #1347 (art and voice) and #1349 (store release).

## Approach
- **A native app on the same stack as Word of the World:** Kotlin Multiplatform with Compose Multiplatform. All screens and logic live in `:shared`. Android (`:app`) and iOS (`iosApp/`, XcodeGen) are thin shells. The app runs in landscape on a fixed 1180×820 stage scaled to the screen: exact on an 11" iPad, letterboxed elsewhere. Version 1.0 is for Android phones and tablets, and for iPad (`docs/PHONES.md`).
- **Port the prototype, don't redesign it.** `prototype/src` is the spec for layout, art, timings and interactions. The story format (`docs/STORY_FORMAT.md`), the kit (`kit/kit.json`) and the 3 edited stories are used as they are.
- **Art:** a script exports the prototype's drawings to vector resources, so nothing is redrawn by hand. The test build has one look.
- **Narration:** pre-rendered clips in voice D with word highlighting. The tablet's own voice is only the fallback for lines with no clip.
- **Privacy:** no accounts, ads or analytics, and nothing about the child leaves the tablet. From phase 4 the app fetches story files from GitHub Pages with plain requests that carry no identifiers (contract: #1949).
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
| 6 Art and voice (#1347) | Final art in the chosen look, narrator voice licensed for store use | | Needed for the store version; art source decided first (#1348) |
| 7 Store release (#1349) | Name, price, privacy policy, Kids/Families rules, listings, reviews | In the stores | Later; Play's 12-tester closed test can start early (#1350) |

## Work still to do (planned 2026-12-21)
Order: Build 3, then daily stories and final art side by side, then the store release as version 1.0. The personal touches follow as 1.1, because recordings and photos add microphone and camera rules to a kids' app review. One of them, the family pack (#1974), comes before 1.0: the store version must not hold the family's names or story, and the pack is how the family keeps them.

What shaped the plan:
- **Story text needs a stronger editor.** Local Qwen's structure held up, but its text was rewritten on all 33 sample pages. Each batch gets a Sonnet edit pass, and a pilot of 10 stories comes before a full month.
- **A month of daily stories needs a bigger kit.** Three settings and seven public friends would feel the same after a week or two, so the first full month waits on the new art.
- **Google's 14-day test is the long wait** for the store release. It starts with the current art and doesn't wait for the final art.
- **Testers have phones, the app was laid out for tablets**, so phones were checked and fixed before the test (#1987).

### Phase 3: Build 3 (#1945)
| # | Task | Size | Lane | Waits on |
|---|---|---|---|---|
| 1946 | Review and merge PRs #44 (glow cleanup) and #45 (story continuity) | S | main | – |
| 1947 | Build 3 to TestFlight and the LAN APK; walkthrough review | S | main | 1946, 1558 |
| 1948 | Family test of Build 3 on the iPad | XS | Jacob | 1947 |
| 1558 | Narration: Aditya's name in the {child} clips | S | main | – |

### Phase 4: daily stories (#1345)
| # | Task | Size | Lane | Waits on |
|---|---|---|---|---|
| 1949 | Story pack contract: format, schedule, download rules (docs/PACK_FORMAT.md) | M | main | – |
| 1950 | Stricter story checker: the four rules from the sample review | S | local Qwen | 1949 |
| 1951 | Storyboard review page: every path side by side, approve or flag | M | Sonnet | 1949 |
| 1952 | Batch drafting: Qwen structure, then a Sonnet edit pass on the text | S | main | 1950 |
| 1953 | Theme requests: a Task Desk note becomes a story brief | XS | main | 1952 |
| 1954 | Pilot batch: 10 stories, drafted, edited and checked | S | main | 1952, 1951 |
| 1955 | Review the 10 pilot stories with Preeti (about 30 minutes) | S | Jacob | 1954 |
| 1956 | Narration for story packs: render approved stories in voice D | S | main | 1949, 1955 |
| 1957 | Pack builder and GitHub Pages publishing | S | local Qwen | 1949 |
| 1958 | App: download story packs and keep them offline | M | Sonnet | 1949 |
| 1959 | App: one new story a day, with tomorrow's friend as the teaser | S | Sonnet | 1958 |
| 1960 | App: bookshelf for many stories | S | local Qwen | 1959 |
| 1961 | Grown-up settings: story downloads on or off, storage used, remove old stories | XS | local Qwen | 1959 |
| 1962 | Publish the pilot pack and prove it on both tablets | S | main | 1957, 1956, 1960, 1961 |
| 1969 | First full month: 30 stories, drafted, edited, on the review page | M | main | 1962, 1968 |
| 1970 | Review the first month of stories (1 to 1.5 hours) | S | Jacob | 1969 |
| 1971 | Monthly story routine: scheduled batch, reminder, runbook | S | main | 1970 |

### Phase 6: art and voice (#1347)
| # | Task | Size | Lane | Waits on |
|---|---|---|---|---|
| 1963 | Art options: one scene in each candidate source, with cost and rights | M | main | – |
| 1964 | Style guide and full kit list: 8 settings, about 20 friends | S | main | 1348 |
| 1965 | Final art for the current kit: 3 settings, 21 props, 7 friends | L | main | 1964 |
| 1966 | Put the final art into the app and the prototype | M | Sonnet | 1965, 1946 |
| 1967 | New art: 5 more settings and about 11 more friends | L | main | 1965 |
| 1968 | Extend the kit: new settings, friends, props and sounds in the tools and the app | M | Sonnet | 1966, 1967, 1950 |
| 1972 | App icon and store graphics | S | main | 1965 |
| 1973 | Rights record: voice D, fonts, sounds, libraries | XS | local Qwen | – |
| 1348 | Choose the art source and budget | XS | Jacob | 1963 |

### Phase 7: store release (#1349)
| # | Task | Size | Lane | Waits on |
|---|---|---|---|---|
| 1983 | Store rules checklist: Apple Kids category, Google Play Families, COPPA | M | main | – |
| 1984 | Store version: no family content, no default name | S | Sonnet | 1974, 1983 |
| 1985 | Grown-up gate to store standard, plus About: privacy, credits, contact | S | local Qwen | 1983 |
| 1986 | Privacy policy page for Giggle Hollow | S | local Qwen | 1983 |
| 1987 | Phones and odd screens: usable for Play testers | S | Sonnet | 1947 |
| 1988 | Play signing and release workflow | S | main | 1350 |
| 1989 | Create the Giggle Hollow app in Play Console (about 10 minutes) | XS | Jacob | 1988 |
| 1990 | Store texts and forms: listings, age rating, privacy answers | S | local Qwen | 1983 |
| 1991 | Store screenshots and preview for iPad, Android tablet and phone | S | main | 1966, 1984, 1972 |
| 1992 | Play closed test: release live, opt-in link checked | S | main | 1984, 1985, 1986, 1987, 1989, 1990 |
| 1993 | Send the invite: 12 or more testers for 14 days in a row | S | Jacob | 1992 |
| 1994 | Release candidate 1.0: full regression on both platforms | M | main | 1962, 1966, 1984, 1985, 1986, 1987 |
| 1995 | Final OK for the stores | XS | Jacob | 1994, 1991, 1990 |
| 1996 | Submit to the App Store (Kids category) and answer review | S | main | 1995 |
| 1997 | Google Play: apply for production and roll out | S | main | 1995, 1993 |
| 1998 | After launch: watch reviews and crashes, fix, thank testers | S | main | 1996, 1997 |
| 1350 | Store decisions: price and countries | XS | Jacob | – |

### Phase 5: personal touches (#1346)
| # | Task | Size | Lane | Waits on |
|---|---|---|---|---|
| 1974 | Family pack: import a private story pack from a file | M | Sonnet | 1958 |
| 1975 | Design and privacy rules for recordings and drawings | S | main | – |
| 1976 | Approve the recordings and drawings design | XS | Jacob | 1975 |
| 1977 | Say the child's name: a grown-up records it once | M | Sonnet | 1976 |
| 1978 | Family voices: record a story page by page, and your own animal sounds | M | Sonnet | 1977 |
| 1979 | Drawings come alive 1: photograph a drawing and cut it out on the device | L | main | 1976 |
| 1980 | Drawings come alive 2: the drawing hops, wiggles and has a sound | M | Sonnet | 1979, 1978 |
| 1981 | Personal touches build: checks, TestFlight, privacy texts updated | S | main | 1980 |
| 1982 | Matt & Misha's December 2027 family pack | M | main | 1974 |

## Phase 1 and 2 tasks (done)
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
- **Next:** test Build 3 (#1948); the art source and budget (#1348); story reviews (#1955, #1970, then monthly); the Play app and testers (#1989, #1993); final OK (#1995).

## Costs
- **Cash:** $0. The Apple Developer and Play accounts are already paid, models run locally, and the APK is hosted on the LAN.
- **Cash from here:** $0, unless #1348 picks a bought art pack or an illustrator.
- **Claude Max:** M rows run on Sonnet, L rows on Opus, and each story batch takes one Sonnet run.
- **GitHub Actions and Pages:** free, because the repo is public. iOS builds run on our own Macs.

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
  - Jacob, 2026-12-21: the name is not trademarked, go ahead (#1352). The automated register search was blocked by CAPTCHAs. A web search found one other use: *The Gigglelings*, a children's animated YouTube series set in "Giggle Hollow".
  - Ruled out as taken: Pop-Up Pals (Playskool/Battat), PopTale, Pop-Up Tales, Foldtale, StoryHug, Puddlepop, Hoppaloo, Wobbleberry, Hedgehugs, Pom Pom (a book character).
  - "Pip" is a common character name in similar apps, so Pip stays a character and is not used in the app name.
- **App and bundle ID:** `com.code7.kidsstories`. It is permanent and never shown to users, so the name can change without touching it.
- **Look for the test build:** Paper pop-up.
- **Test tablets:** Aditi's iPad, through TestFlight. Jacob has no Android tablet at hand (2026-12-15), so Android builds are checked on the tablet emulator (CI, agent7, agent007). The LAN APK link http://10.131.1.40:8790/ stays up for when a tablet or an Android phone is available. Builds target iPadOS 16+ and Android 8+ (minSdk 26) without Google Play services.
- **Plan v0.4 approved** (Jacob, 2026-12-21).
- **Price and countries for 1.0:** free, US first (Jacob, 2026-12-21, #1350). No purchases, subscriptions or ads.
- **Devices for 1.0:** Android phones as well as tablets; iPad only on Apple (Jacob, 2026-12-23, after #1987).
- **New friends and places:** drawn by us in the same style as the kit, not AI-drawn (Jacob, 2026-12-23, #1964; `docs/STYLE_GUIDE.md`).
- **Pilot stories:** all 10 approved (Jacob, 2026-12-23, #1955).
- **Domain:** gigglehollow.com is not registered (Jacob, 2026-12-15).
- **Narration voice:** Jacob found the built-in speech voices "very robotic" and picked sample **D** (2026-12-15) from four open-weight voices (`docs/design/voice/`). D is Qwen3-TTS VoiceDesign, Apache-2.0, rendered offline. Every spoken line ships as a pre-rendered clip in that voice. The voice is locked by cloning sample D with the Qwen3-TTS Base model, and word timings come from forced alignment (task 1363). The app and the prototype play the clips (task 1362). The platform voice is only the fallback for lines with no clip, such as another child's name.
- **Browser glitch:** some taps didn't register. The app uses large hit areas, gives visible feedback on every tap, and accepts taps during animations.

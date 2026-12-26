# Story pack format v1 (`kids-stories-pack/1`)

The contract between the pack builder (task 1957), the narration renderer (1956), the checker (`tools/check_pack.py`) and the app (1958 download, 1959 schedule, 1960 shelf, 1961 settings). Task 1949 wrote it; changes go through the main agent. The example that every later task tests against is `tests/fixtures/pack-example/`.

A pack is a folder of static files. The app downloads it with plain GETs and keeps it on the device. Nothing else about the app depends on the network.

## 1. Rules in one list
1. **Bundled stories always work.** They ship inside the app and need no network, now or ever. A download can only add stories, never remove or change a bundled one.
2. **A failed or partial download never breaks the shelf.** The app only ever shows stories that are fully downloaded and checked. Every failure leaves the device exactly as it was (section 6).
3. **One story unlocks per local calendar day** (section 5).
4. **Network rule (section 8):** a plain HTTPS GET of static files. No identifiers, query data, cookies, accounts or analytics. Nothing about the child leaves the device.
5. **Public stories only.** The pack is on a public site. No `family` story, no `{child}` name fill-in, no family-only friend (`matt`, `misha`), no private text, ever.

## 2. Hosting
- **Where:** GitHub Pages of this repo, `https://agent7jacob-7177.github.io/kids-stories/`. The repo is public (checked 2026-12-22 with `gh api repos/agent7jacob-7177/kids-stories`: `visibility: public`). Free.
- **Not yet done:** Pages is **not enabled** on this repo yet (`gh api repos/agent7jacob-7177/kids-stories/pages` answers 404 on 2026-12-22). Task 1957 turns it on: source is the `gh-pages` branch, root folder, so the builder only has to push files and no workflow is needed. Whether Pages serves `.m4a` as `audio/mp4` is UNVERIFIED; the app must not depend on the content type (it checks bytes and sha256 only).
- **Base URL** (compiled into the app, never read from a file): `https://agent7jacob-7177.github.io/kids-stories/packs/v1/`. Everything below is relative to it.
- **`v1` is the format major version.** A breaking change is published under `packs/v2/` and the old folder keeps being served as long as any shipped app reads it. Within `v1`, changes only add optional fields (section 3).
- Published files are immutable by name except `index.json`. A story file is replaced only by publishing a new index with its new `sha256` (clip files are named by content, below).

## 3. Layout
```
packs/v1/
  index.json                            what exists, in schedule order, with checksums
  stories/<id>.json                     one story, kids-stories/0.2 (docs/STORY_FORMAT.md)
  voice/<id>/narration.json             the story's clips and word timings
  voice/<id>/<hash10>.m4a               one narration clip per spoken line
```
`<hash10>` is the first 10 hex characters of the clip file's sha256. Paths are lowercase `a-z 0-9 _ - . /`, at most 120 characters (section 7 lists the exact rules).

### 3.1 `index.json`
```json
{
 "format": "kids-stories-pack/1",
 "pack_version": 1,
 "generated_at": "2027-01-01T00:00:00Z",
 "min_app_version": "1.0.0",
 "stories": [
  {"id": "pips-big-paddle", "title": "Pip and the Big Pond", "mode": "day", "setting": "pond",
   "teaser_friend": "pip", "bundled": true},
  {"id": "pip-and-the-stepping-stones", "title": "Pip and the Stepping Stones", "mode": "day", "setting": "pond",
   "teaser_friend": "tully",
   "story": {"path": "stories/pip-and-the-stepping-stones.json", "sha256": "14ca...3afd", "bytes": 5609},
   "narration": {"path": "voice/pip-and-the-stepping-stones/narration.json", "sha256": "8aca...ccdce", "bytes": 1765}},
  {"id": "the-withdrawn-example", "title": "A Withdrawn Story", "mode": "day", "setting": "pond",
   "teaser_friend": "fern", "withdrawn": true}
 ]
}
```
(Shortened; the full file is `tests/fixtures/pack-example/index.json`.)

| Field | Rule |
|---|---|
| `format` | `"kids-stories-pack/1"`. An app that does not know the value ignores the whole index. |
| `pack_version` | integer, +1 on every publish. The app ignores an index whose `pack_version` is lower than the one it has applied (a stale cache or a rollback). |
| `generated_at` | UTC, `YYYY-MM-DDTHH:MM:SSZ`. Informational; never used for the schedule. |
| `min_app_version` | dotted numbers (`1.0.0`). An older app ignores the whole index and keeps what it has. |
| `stories` | 1 to 400 entries, **in schedule order** (section 5). Append-only: a published id never moves, is never removed and never reused. |

Story entry:

| Field | Rule |
|---|---|
| `id` | lowercase slug, at most 40 characters, unique in the index and across the bundled stories. Equals the story file's `id` and its file name. |
| `title`, `mode`, `setting` | same values as in the story file. They let the shelf and the tomorrow teaser draw a book without opening the story. |
| `teaser_friend` | a kit friend with `public` in its `packs`. The silhouette shown the day before this story unlocks (task 1959). Apps up to 1.0.0 draw it even when they skip the story, and crash on a friend they do not have, so it must be a friend that every app reading this index knows: `build_pack.py` picks one and `check_pack.py` refuses others (task 2680). |
| `story` | `{path, sha256, bytes}`. `path` is exactly `stories/<id>.json`. |
| `narration` | `{path, sha256, bytes}` with `path` exactly `voice/<id>/narration.json`, or `null`/absent for a story with no clips (the platform voice reads it). |
| `bundled: true` | the story is inside the app. The id must be one of the app's bundled ids; no `story` or `narration`. It only fixes its place in the schedule. |
| `withdrawn: true` | taken down. No files. The app hides it and deletes any local copy; its position still counts, so nothing after it moves. |
| `min_app_version` | optional. An older app skips this story only (its position still counts) until it updates. Use it when a story needs a kit setting, prop or friend that older apps lack. |

`bundled` and `withdrawn` exclude each other. **Unknown fields in `index.json` and `narration.json` are ignored** (that is how v1 grows). Story files are the opposite: the app decodes them strictly, so an unknown field makes that one story invalid (section 6.4).

### 3.2 `voice/<id>/narration.json`
```json
{"format": "kids-stories-narration/1", "story": "pip-and-the-stepping-stones", "voice": "D",
 "clips": {
  "Pip the duckling woke up with a big idea. Splish, splash, here we go!": {
    "file": "09226eff44.m4a", "duration": 0.6, "sha256": "…", "bytes": 3059,
    "words": [[0.0, 0.034], [0.043, 0.077], ...]}}}
```
This is the bundled `files/voice/manifest.json` (task 1363) split per story, plus a checksum per clip.
- A clip is keyed by the spoken line after fill-ins, normalised as `trim, then collapse every run of whitespace to one space`. Public stories have no `{child}`, so the key is the story text itself; a `{color}` line has one clip per colour, as in the bundled manifest.
- `words[i] = [start, end]` seconds of token `i` of `text.split(/\s+/)` (blanks removed), so word `i` lights up at `start`. The number of pairs equals the number of tokens, starts and ends do not go backwards, and the last end is not after `duration`.
- `file` is a plain file name in the same folder. Clips are AAC `.m4a`, mono.
- A line with no clip is simply absent: the app falls back to the platform voice for that line, as it does today. The "Let's do it together!" clip and other `common/` lines stay bundled in the app.
- Bedtime clips are already slowed (0.85x), as in the bundled manifest.
- **Lookup (task 2235).** The app finds a clip by its line for the story that is playing: that story's own clips first (downloaded or family), then the bundled ones, then any other installed story's. The same line may therefore be in a day and a bedtime story, each with its own clip. When only a clip of the other pace exists, the app changes its speed: 0.85 in a bedtime story (as for `common/` clips), 1/0.85 in a day story; word times stay in clip time. The same holds for a tap on a single word.

## 4. Which files are fetched, and when
| File | When |
|---|---|
| `index.json` | At most once every 24 hours of the device clock: at app start and on coming back to the front, if the last successful check is older than 24 h, or when a grown-up taps "Check now" in settings (task 1961). The WOTW rule: a check counts only after a 200 or 304; errors retry at the next start or resume, but not sooner than 1 hour after the last attempt. A clock that moved backwards makes the check run again instead of waiting. |
| `stories/<id>.json`, `voice/<id>/*` | Only for a story that is **due**: unlocked today, or within the next **7 positions** ahead of the unlock count (so a week offline still has stories, and tomorrow's teaser is already known from the index). Skipped when the local copy already has the same `sha256`. Oldest position first. |
| Anything else | Never. The app never lists a folder and never follows a URL found inside a file. |

Downloads are on by default and can be switched off in settings (1961); off means no request at all, and the shelf is whatever is already on the device. Whether "on by default" is acceptable for the Kids Category is for task 1983 to confirm (UNVERIFIED).

The app asks for a cheap conditional request: `If-None-Match` with the ETag it last saw for `index.json`. A 304 means "nothing new". This follows the Word of the World updater, which uses the same pattern ([`PackUpdater.kt`](https://github.com/agent7jacob-7177/word-of-the-world-android/blob/main/shared/src/commonMain/kotlin/com/code7/wordoftheworld/data/update/PackUpdater.kt)): a result type (`Updated`, `NotModified`, `Skipped`, `Failed(reason)`) instead of throwing, failures returned and only coroutine cancellation rethrown, the last-check file written best effort, and the ETag stored only after the new content was installed, so a rejected body is never reported as "not modified". Differences from WOTW: this pack has many files, so it adds per-file checksums, staging, and the index applied last (sections 6 and 7); WOTW replaces one file in one step.

## 5. Schedule: one story a day
The reference is `tools/pack_schedule.py`; `tests/test_pack_schedule.py` is the case table the app ports.

State on the device (two numbers and a date): `unlocked` (how many stories, counted by position in the applied index), `last_day` (a local calendar date) and `replay` (days counted after the last story, or on days whose unlocked story this app version skips). The day is the **device's local calendar date**, never 24-hour spans, so a story unlocks at local midnight. The rule runs at app start, on resume, and whenever Home is shown.

| Situation | What happens |
|---|---|
| First run | `unlocked = 1`, `last_day = today`. Position 0 is today's story. |
| Same day | Nothing. |
| A new day | `unlocked += days since last_day`, at most 30 per check, never past the number of stories. |
| Missed days | The stories of the missed days unlock together. Today's story is the **newest** playable one (or a repeat if none of the days after the last playable story had a playable one); the others wait on the shelf. Nothing says "you missed". |
| After the last story | All are unlocked and stay unlocked. Today's story is a repeat, one different playable story a day, starting again from the first playable position (`replay` walks the shelf). Days past the end are not banked: when new stories arrive, they unlock one a day from then on. |
| Stories skipped by `min_app_version` | `unlocked` still counts every day, and `replay` counts each day whose unlocked story this app version cannot play (or that is `withdrawn`). Today's story and tomorrow's silhouette repeat one playable unlocked story a day, as after the last story. When a later playable story unlocks or the app updates, `replay` resets and today's story is the newest unlocked one; previously skipped stories are already unlocked on the shelf without resetting state. |
| New stories appended | `total` grows and `unlocked` keeps its value, so the next story unlocks the next day. |
| Clock moved back | Nothing is taken away and nothing is given; `last_day` becomes the new date. Moving back and forward again gains only the days actually passed. |
| Clock moved far forward | At most 30 stories in one check. This is a children's app and the stories are public, so it is not a security feature, only a guard against a shelf emptied by accident. |
| Time zone or daylight-saving change | Same rules on the new local date. A trip east can skip a day and a trip west can repeat one; both are fine. |

Positions come from the **applied index** only (section 6). Today's story must be installed to be shown. If a playable story is not installed yet (still downloading, offline), Home shows the newest unlocked story that **is** installed. There is no error and no spinner in front of the child. Played/unplayed flags belong to the progress store, not to the schedule.

Bundled stories the index does not list are not scheduled by the pack. (The family story that used to be one left the app in task 1984; the app bundles two stories, `goodnight-bo` and `pips-big-paddle`.) With no index applied (a new install that never reached the network), the schedule is the bundled stories sorted by id, with the same rules: day 1 Goodnight, Bo; day 2 Pip and the Big Pond; from day 3 the two repeat, one a day, until a pack index adds more (`FirstDaysTest`).

## 6. Offline and failure behaviour
**The shelf is `installed state`:** a small file (`installed.json`) listing the applied `pack_version` and, for every story that is fully on disk, its id and the `sha256` of its story and narration files. The shelf, the schedule and the player read only this plus the bundled stories. Nothing reads a half-downloaded file.

### 6.1 Order of work in one check
1. GET `index.json` into memory (or a temp file), subject to every rule in section 7. Parse it. Check `format`, `min_app_version`, `pack_version`, ids, paths and sizes. If anything is wrong, stop: **Failed**, nothing changes.
2. Work out the due stories (section 4) and which of them are new or changed (sha differs).
3. For each, stage it: download every file to a `.part` file in the app's private `packs/tmp/` folder, verify its size and `sha256`, then move it into `packs/tmp/<id>/`. When the story file, the narration file and every clip it lists are verified, validate the story (6.4) and move the folder into `packs/stories/<id>-<sha8>/` (an atomic rename on the same file system).
4. Rewrite `installed.json` through a temp file and an atomic rename, listing the new story. Delete the old folder of a replaced story only after this.
5. **The index is applied last.** Once every story due **today** (position below `unlocked`, not withdrawn) is installed, save the new `index.json` the same way (temp, then atomic rename) and update `pack_version` in `installed.json`. A story marked `skipped` (6.2) counts as handled. A failure in the look-ahead stories (the 7 ahead) does not hold the index back; a failure in a story due today does, and the next check retries.
6. Record the check time (best effort) and the ETag only after step 5.

### 6.2 Failures
| Failure | Result |
|---|---|
| No network, timeout, DNS or TLS error, HTTP error, redirect refused, size or checksum mismatch, bad JSON | `Failed(reason)`. Delete the temp files. `installed.json` and the applied index are untouched. Retried at the next start or resume, at least 1 hour later. |
| App killed or device off during a download | Only `packs/tmp/` has leftovers. At the start of every check, delete everything in `packs/tmp/` (no resuming: files are small). A rename is the only step that makes anything visible. |
| Disk full | Same as a failure; the app must not delete installed stories to make room. |
| A story's own file is invalid (6.4) | That story is marked `skipped` with its sha in `installed.json` and not retried until the sha changes. Its position still counts. The other stories install normally. |
| The index says a story changed (new sha) and the new download fails | The old copy stays and keeps working. |
| `withdrawn` | Delete the local copy after the new index is applied. |
| Pages is down or the repo is deleted | The app keeps working on what it has, forever. |

### 6.3 Never
Never delete or change a bundled story, delete an installed story because a check failed, show a story before all its files verified, apply an index before its due stories are installed, or retry in a tight loop.

### 6.4 Checks on the device before a story is installed
The full checker runs when the pack is built (`tools/validate_story.py`, `tools/check_pack.py`). On the device, before the story is moved into place: it decodes with the app's strict story model; `id` equals the index id; `format` is `kids-stories/0.1` or `0.2`; `pack` is `public`; the story has at most 18 pages; `start` and every `next` point at an existing page; every setting, friend, prop and colour exists in the bundled kit. One failure rejects the story, not the pack.

## 7. Integrity and size rules (exact)
**Transport**
- `https` only. A URL with any other scheme is never requested. The app builds each URL as `base URL + path`, from the compiled-in base and a path that passed the path rules below.
- **Redirects:** at most 2, and each target must be `https`, on the same host as the base URL and under the same `/kids-stories/packs/v1/` prefix. Any other redirect is a failure; the redirected response body is never read.
- The status must be 200 (or 304 for the index). Anything else is a failure.
- A declared size is a hard cap: stop reading, delete the `.part` file and fail as soon as more bytes arrive than `bytes` (or than the limit for `index.json`). A `Content-Length` that disagrees with `bytes` fails before the body is read. No decompression beyond what the HTTP stack does for `Content-Encoding`; the checksum is always over the bytes after that.
- Timeouts: 10 s to connect, 30 s with no data. No parallel downloads (one at a time).

**Paths** (every path in `index.json` and every `file` in `narration.json`)
- Only `a-z 0-9 _ - . /`, at most 120 characters, not empty.
- Split on `/`: no empty segment, no `.`, no `..`. No leading `/`, no `\`, no `%`, no `?`, no `#`, no `:` (so no scheme or drive letter).
- `story.path` must be exactly `stories/<id>.json` and `narration.path` exactly `voice/<id>/narration.json`. A clip `file` is a plain name with no `/`, ending `.m4a`. Story and narration files end `.json`.
- On disk the app does not use the path as given for the final location: it stores `packs/stories/<id>-<sha8>/` itself. If it ever joins a path to a folder, the result must still be inside that folder after normalising, or the file is refused.

**Checksums**
- `sha256` is 64 lowercase hex characters of the file's bytes. The file is accepted only if both the size equals `bytes` and the hash matches. A mismatch deletes the file and fails the check.
- The index has no checksum of its own (it is the root). Its safety is HTTPS, the size cap, strict parsing and "applied last". An index that points to files whose hashes do not match is refused file by file.

**Limits**
| What | Limit |
|---|---|
| `index.json` | 256 KiB, 400 stories |
| A story file | 64 KiB (the longest bundled one is about 10 KiB) |
| `narration.json` | 256 KiB |
| One clip | 256 KiB |
| All files of one story | 4 MiB |
| Installed packs on the device | 256 MiB; past that the check stops fetching look-ahead stories and reports it in settings (task 1961). Installed stories are never deleted for space. |
| Pending downloads in one check | The due stories only; at most 8 stories. |

## 8. Network rule
The only network use in the app is this download: **HTTPS GET requests for the static files above, to `agent7jacob-7177.github.io`, and nothing else.**
- No identifiers: no account, device id, advertising id, install id, app-generated token or name, in any URL, header or body.
- No query data: no `?`, no `#`, no parameters. The URL is the path.
- No cookies: the client keeps no cookie jar and ignores `Set-Cookie`.
- No analytics, crash reporting or other SDK, and no request that depends on the child, the settings, the stories played, the date or what was already installed. (The 7-ahead rule and the "skip if the sha matches" rule are decided on the device.)
- Request headers: the same on every device. `User-Agent: GiggleHollow` and `Accept-Language: en` replace the platform defaults, because Android's default `User-Agent` names the device model and build and iOS sends the device language (task 2100). Besides those only `If-None-Match` for `index.json` and what the HTTP stack needs (`Host`, `Connection`, `Accept`, `Accept-Encoding`). No app version and no `Authorization`.
- POST, PUT and uploads of any kind: never.
- What the server can see anyway: an IP address and time of a GET for a public file, as for any web page. GitHub Pages logs are GitHub's; this repo cannot see them. The privacy page must say so in one sentence (task 1983).
- Android needs the `INTERNET` permission for this, and `ACCESS_NETWORK_STATE` (task 1961) so that "Wi-Fi only" can tell an unmetered connection from a metered one (and nothing else new). iOS needs no entitlement; App Transport Security is satisfied by HTTPS. The Data Safety and App Privacy answers are task 1983's.

## 9. Compatibility
- **Old app, new pack:** `format`, `min_app_version` and per-story `min_app_version` make an old app skip what it cannot read, never fail.
- **New app, no pack:** the 3 bundled stories (all `kids-stories/0.1`) work unchanged. Pack stories are `kids-stories/0.2`; `validate_story.py` accepts both now and the app (task 1958) must. No bundled story file needs editing.
- **Kit:** the kit (`kit/kit.json`) is bundled, so a story that needs a new setting, prop or friend must not reach an app without it. A kit item added after the first kit names the first app version that has it (`"since": "1.0.1"` for kit 0.2: the store builds 0.2.0 and 1.0.0 were made before it; check the kit inside the released build, not its version number), and `tools/build_pack.py` puts the newest one a story uses into that story's `min_app_version`. Adding a setting to an existing prop has no `since` of its own: such a story needs an app that has the setting, which does.
- **Unknown fields:** ignored in the index and narration files, rejected in stories.

## 10. Checking
```
python3 tools/check_pack.py tests/fixtures/pack-example    # FAIL lines block, exit 1
python3 tools/check_pack.py PACK_DIR --update               # builder: rewrite sha256 and bytes from the files, then check
python3 -m pytest -q tests                                   # includes the example, tampering cases, the schedule table
```
`tests/fixtures/pack-example/` is a small, real pack: 2 bundled entries, 2 pack stories (one with three narration clips, one with none) and a withdrawn entry. Its clips are 0.6-second tones, not speech; its checksums are computed from the files. The app's download tests serve this folder from a fake local server and break it in the ways `tests/test_check_pack.py` lists (bad hash, too big, `../` path, redirect to another host, killed halfway).

The checker does not test what only a server can do (redirects, `Content-Length`, timeouts); the app's download tests do.

## 11. Not decided here
- The pack builder's command line and the publishing job (1957).
- Where today's story, teaser and shelf go on screen (1959, 1960).
- The settings screen (1961): switch, "Check now", storage used, remove old stories.
- Family pack import from a file (1974): section 12.

## 12. Family pack file (task 1974)
A private story pack for one family, carried as **one file** and never downloaded. It reuses sections 3, 6 and 7 (layout, staging, "list first and files after", size rules) with a picked file instead of a URL. Nothing is uploaded and no permission is added. The public rules of section 1 do not apply to it: family stories may use `pack: "family"` and `{child}`. They are still never in a public pack. Private packs are kept in a private repo that is **not** this one; this repo holds only the contract, the app and the tool, and tests use invented content ("Family Test Story").

### 12.1 The file
- Extension `.ghpack`: a plain **zip** (stored or deflate, no encryption, no zip64, no archive comment, no multi-disk). Entries are exactly the folder layout of section 3: `index.json`, `stories/<id>.json`, `voice/<id>/narration.json`, `voice/<id>/<name>.m4a`. No other file, no `__MACOSX/` or `.DS_Store`. Directory entries are allowed if their path is safe. `tools/build_family_pack.py` writes it (section 12.6).
- `index.json` is `kids-stories-family-pack/1`, **not** the public format string, so an app or tool that reads a public index ignores it by design:
```json
{"format": "kids-stories-family-pack/1", "pack_id": "family-test", "name": "Family Test Pack",
 "pack_version": 1, "generated_at": "2027-01-01T00:00:00Z", "min_app_version": "1.0.0",
 "stories": [{"id": "family-test-story", "title": "Family Test Story", "mode": "day", "setting": "pond",
   "story": {"path": "stories/family-test-story.json", "sha256": "…", "bytes": 1234},
   "narration": null}]}
```
- `pack_id`: slug, at most 40 characters. `name`: 1 to 60 characters, no control characters (shown in settings only). `pack_version`: integer of 1 or more. `min_app_version`: as in section 3.1; an older app refuses the file. `stories`: 1 to 50 entries, same fields as section 3.1 with `story` required and `narration` optional; `bundled`, `withdrawn` and `teaser_friend` have no meaning here (a `true` `bundled` or `withdrawn` refuses the file). Entries have no schedule order: family stories are not scheduled.
- Story files are `kids-stories/0.1` or `0.2`, `pack` must be **`family`**, and they pass the same on-device checks as a download (section 6.4: strict decode, `id` equals the index id, at most 18 pages, every `next`, setting, friend, prop and colour exists in the bundled kit).
- Clips and `narration.json`: as in section 3.2, with `{child}` lines keyed by the spoken line after the fill-in as the renderer produced it.

### 12.2 Ids
A family story id is a slug (section 3.1) and may **not** equal a bundled id, an id in the applied public index (any entry, withdrawn included), or an id of a downloaded public story. Such a file is refused whole, with nothing changed. If a public index published **later** uses an id a family story already has, the public story wins and the family copy is hidden on the shelf (still on disk, still counted, until the family pack is replaced or removed).

### 12.3 Newer version, one pack
One family pack is installed at a time. A file with the same `pack_id` and a **higher** `pack_version` replaces it as a whole (a story missing from the new file leaves the shelf). The same or a lower `pack_version` is refused ("already added"). A different `pack_id` is refused until the grown-up removes the installed one. Replacing is one step: the new stories are fully installed first and the list (`installed.json`) switches in one atomic rename; the old folders are deleted after it.

### 12.4 Art for family friends
**This version supports only friends already drawn in the app.** Friend art is drawn by code in the app (`art/generated/`), not carried as data, and a vector or image format from a file is too large a step now; it is not half-built. A family story may use any friend of `kit/kit.json` including family-only friends, so **the app must keep the drawings of `matt` and `misha` and their kit entries** for a family pack to show them. Task 1984 (taking family content out of the app) must keep that art or first add art-from-file; until then a "build without family content" shows family stories only if those friends stay in the app. A story with a friend the kit lacks is refused. Voice clips and stories live in the file and not in the app.

### 12.5 Untrusted input
The file may come from anywhere (AirDrop, Files, a download), so it is checked as hostile input. It is copied to the app's private `family/tmp/`, verified there and installed in one step. **Every failure leaves the device exactly as it was.**
- Refused: a path with `..`, a leading `/`, a `\`, a `:` or any character outside section 7's set; a symbolic link or any entry that is not a plain file or directory; two entries with the same name; an encrypted entry or a method other than stored and deflate; zip64, a comment or a damaged directory; a file not named in the index, or an index entry whose file is absent; a file that is not exactly what `index.json` says (`bytes`, `sha256`).
- Limits: file at most 64 MiB; at most 4000 entries; `index.json` 256 KiB; story file 64 KiB; `narration.json` 256 KiB; clip 256 KiB; all files of one story 4 MiB; all unpacked bytes 64 MiB.
- Zip bombs: the header's sizes are never trusted. An entry is read through a counter that stops at its limit; more real bytes than the limit, or than the header claims, refuses the file.
- The `family/` and `packs/` folders are kept out of iCloud and computer backups on iPad; Android backup is off for the app. After restoring a device, the grown-up adds the file again.
- Nothing is run, opened or followed from the file. Names are never used as on-device paths: stories are stored as `family/stories/<id>-<sha8>/`.

### 12.6 App and tool
- The app: settings (behind the grown-up gate) has "Add a story pack" and, once installed, the pack's name, story count and size with its own "Remove" and a confirm. Android uses the system file picker (no storage permission). iPad uses the document picker. A `.ghpack` opened or AirDropped into the app is only **held**; a grown-up must confirm it in settings, behind the gate, before anything is imported.
- Family stories live in their own store (`family/`). A public update, "Remove downloaded stories" and a withdrawn entry never touch them, and "Remove" of the family pack touches nothing else. They show on the shelf with the family tag, can be read at once, and are never today's gift or tomorrow's silhouette. The daily schedule of section 5 does not change.
- `python3 tools/build_family_pack.py STORIES_DIR OUT.ghpack`: STORIES_DIR holds `pack.json` (`pack_id`, `name`, `pack_version`), `stories/*.json` and optionally `voice/<id>/narration.json` and clips. It checks everything section 12.1 and 12.5 list, and **refuses to write into this repo**. Keep the source folder and the `.ghpack` outside it.

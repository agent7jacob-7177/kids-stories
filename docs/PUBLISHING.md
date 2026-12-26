# Building and publishing the story pack (task 1957)

Contract: `docs/PACK_FORMAT.md`. All commands run from the repo root, locally. There is no GitHub Actions workflow.
Enabling GitHub Pages and the first real publish are done by the main agent (task 1962), not by these tools.

## 1. Build
```
python3 tools/build_pack.py \
  --batch stories/batches/<batch>/edited stories/batches/<batch>/review.json \
  [--batch <edited2> <decisions2> ...] \
  --previous <previous pack folder | none> \
  [--narration <folder with <id>/narration.json and clips>] \
  --out <new or empty folder> \
  [--min-app-version 0.1.0] [--withdraw <id> ...]
```
(`review.json` stands for the batch's decisions file, see `docs/REVIEW_FORMAT.md`.)

- `--previous` must be given; say `none` for the first pack. It is the folder last published (a checkout of `packs/v1/`).
- Ships only what `review_store.approved_stories()` returns. Flagged, unreviewed and stale stories are left out and listed
  ("left out <id>: flagged"). A story that is not `pack: public`, has `{child}`, or names matt or misha stops the build.
- **Order is append-only.** Bundled public stories come first (sorted by id; the family story is not listed), then the previous
  entries in their old positions, then new stories in a deterministic order that alternates day and bedtime and avoids repeating
  a setting or hero within two stories. An edited story keeps its position. A published story that is no longer approved, or
  whose file is not in any batch given, stops the build; take it down on purpose with `--withdraw <id>` (entry stays, files go,
  the id is never reused).
- **Rerun:** nothing changed gives a byte-identical pack (`pack_version` and `generated_at` too). Anything changed gives
  `pack_version + 1` and a new `generated_at` (`--now` overrides it, for tests).
- **Narration** for a batch comes from `tools/voice/narrate.py render --batch EDITED_DIR --decisions FILE --out DIR`
  (`tools/voice/README.md`, "Pack narration"); pass that `DIR` as `--narration`. For several batches use one `DIR` per
  batch and gather the `<id>/` folders into one folder, since `--narration` is given once. Read its report and
  listening page first: a flagged clip is still in the pack.
- **Narration** is optional per story; clips are renamed to `<hash10>.m4a`. With no narration for a story, the previous pack's
  narration (if any) is kept.
- `--min-app-version` defaults to `0.1.0` (the app compares it with its real version; test builds are 0.1.x). A story using a kit
  item whose entry in `kit/kit.json` has `"since": "x.y.z"` newer than that gets its own `min_app_version`. Kit 0.2 needs
  1.0.1. The teaser friend is always one that every app knows. An unreadable `since` refuses the story.
- Built in a temporary folder beside `--out`, hashed from the bytes on disk, run through `check_pack`, then renamed. On any failure
  `--out` is not created. `--out` must be new or empty.

## 2. Publish (`gh-pages`, `packs/v1/`)
```
python3 tools/publish_pack.py <pack folder>            # dry run: prints added/changed/removed files
python3 tools/publish_pack.py <pack folder> --push --audio-checked     # one commit on origin/gh-pages, then push
```
**`--audio-checked`** says that every new clip was transcribed by a second recogniser and matches its approved text. The
tool then lists exactly this pack's clips in `.privacy-binaries` on `gh-pages`, and the pre-push privacy scan lets those
through. Without it, the scan blocks a push with new clips. Never give it for clips nobody checked. The check is
`tools/voice/listen_check.py`.

Works through a temporary git worktree (removed afterwards) and touches only `packs/v1/`, `.nojekyll` and `.privacy-binaries`. Refuses a pack that
fails `check_pack`, whose `pack_version` is not higher than the published one, or that removes or moves a published story or
brings back a withdrawn one. The same pack again says "nothing to publish". It never force-pushes. Files of the published pack that
the new pack no longer has (withdrawn stories, replaced clips) are removed in the same commit.

**Before publishing stories that use new kit items:** walk the store build with the new index past the position of the first
such story (`tools/qa/android_walk.py`, `KS_HOLD_FLAG`). Pack 3 passed every file check and still crashed the store builds.

## 3. Verify the live site
```
python3 tools/verify_published.py https://agent7jacob-7177.github.io/kids-stories/packs/v1/
```
Downloads `index.json` and every file it lists over https (no redirects followed), checks size and sha256, and prints status,
Content-Type and whether `Content-Length` is present for each. Exit 1 on any FAIL; a missing `Content-Length` or an unexpected
audio Content-Type is a WARN. `--allow-http` is for local tests only.

After a publish, `python3 tools/story_stock.py` prints the day on which fewer than 10 unseen stories are left.

## Tests
`python3 -m pytest -q tests/test_build_pack.py` (temporary folders, local bare git repos, a local HTTP server).

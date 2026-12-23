# Review decisions (`kids-stories-review/1`)

Jacob and Preeti review each batch of stories on the review page (`tools/review_server.py`). Their decisions are what the pack builder (task 1957) reads: **only a story that is approved, in exactly the form that was reviewed, may go into a pack.**

## The file

One JSON file per batch, `<batch>.json` (batch name: lowercase letters, digits, hyphens, at most 40 characters), in the server's `--decisions-dir`. The default is a folder in the reviewer machine's home directory, outside the repo. The file is never edited by hand; the server rewrites it atomically (temp file, fsync, rename) on every Approve or Flag, so a restart loses nothing.

```json
{
  "format": "kids-stories-review/1",
  "batch": "samples",
  "decisions": {
    "goodnight-bo": {
      "story": "goodnight-bo",
      "sha256": "56db8db4...(64 hex characters)",
      "decision": "flagged",
      "notes": [{"page": "p3", "note": "Check who helps Bo here."}],
      "time": "2026-12-23T00:56:01Z",
      "by": "optional reviewer label"
    }
  }
}
```

| Field | Rule |
|---|---|
| `decisions` | keyed by story id; one decision per story, the latest replaces the earlier one |
| `story` | the story's `id` |
| `sha256` | SHA-256 (lowercase hex) of the **bytes of the story file** that was shown on the page |
| `decision` | `approved` or `flagged` |
| `notes` | list of `{page, note}`; `page` is a page id in the story; a note is at most 600 characters. A flagged decision needs at least one note; an approved one may have notes |
| `time` | UTC, `YYYY-MM-DDTHH:MM:SSZ`, set by the server |
| `by` | optional free-text label from the "Your name" box, at most 40 characters |

## Rules for the build tools

1. Read the story file you are about to pack, compute its SHA-256, and look up its `id`.
2. It is **approved** only if the entry exists, `decision` is `approved`, and `sha256` equals the file's. No entry means unreviewed. A different `sha256` means the story was edited after the review (`stale`): it needs a new review and must not ship.
3. `flagged` stories never ship. Their notes say what to fix.
4. A missing batch file means nothing is approved. An unknown `format` value is an error.

`tools/review_store.py` does this: `approved_stories(load(path), story_files)` returns the approved files, `status()` returns `approved | flagged | stale | unreviewed`, and `python3 tools/review_store.py DECISIONS.json STORY.json ...` prints each story's status.

The server refuses a decision whose `sha256` differs from the file on disk at that moment (the story changed while the page was open), so a decision is only ever recorded against the current file.

## Running the page

```
python3 tools/review_server.py --bind ADDRESS [--port 8791] [--stories DIR] [--batch NAME] [--decisions-dir DIR]
```

- Defaults: stories in `stories/samples/edited`, batch `samples`, port 8791.
- `--bind` is required and must be a private or loopback address; `0.0.0.0` is refused. The server also answers only loopback and private client addresses. There is no login: the home network is the boundary. Do not port-forward it.
- No access log is kept and nothing leaves the machine. `Play` builds the prototype player for that one story on the fly (`prototype/build.py`).
- `scripts/lan/giggle-hollow-review.service.template` is a systemd user unit with placeholders for the address and path. The address and the install belong to the machine's owner, not the repo.

## The page

One storyboard per story: page pictures in reading order (the two sides of a choice side by side), each with page text, help prompt and reply; both choices with their pictures; the checker's FAIL and WARN lines; a note box on every page; Play, Flag and Approve. Pictures are stills drawn with the prototype's art code (`prototype/src/art.js`) using the player's layout and poses. They do not show the child's colour pick, or the snowman's nose and scarf.

# Story format v0.2 (`kids-stories/0.2`)

The contract between the story writer (local model, or a person), the checker (`tools/validate_story.py`)
and the player (the prototype now, the KMP app later). Stories are data; the art is a fixed kit
(`kit/kit.json`). A story may only use the settings, props and friends in the kit, so a new story
needs no new art.

## What changed in v0.2 (task 1949)
v0.2 changes the contract around the story, not the story's shape: every page, help moment and story-shape rule below is as in v0.1.
- `format` is `kids-stories/0.2`. Stories that ship in a downloadable pack (`docs/PACK_FORMAT.md`) must use it. The two bundled stories stay `kids-stories/0.1` and need no edit; the checker and the app accept both values.
- `id` has a length limit (40) and must be unique and permanent: it names the file, the pack entry, the narration folder and the saved progress.
- Pack stories are `pack: public` only: no `{child}`, no `matt` or `misha`, nothing private. The checker already enforces both.
- Narration is not in the story file. Clips and word timings are in the pack's `narration.json`, keyed by the spoken text, so the text of a line and the key of its clip must stay in step (`PACK_FORMAT.md` 3.2).
- The story file carries nothing about the schedule or the unlock day; the order is the pack index's.
- New fields: none. The app decodes stories strictly, so a field it does not know makes the story invalid; any later field needs a new `format` value and a new app first.

## File

One JSON object per story, `stories/<pack>/<id>.json`.

| Field | Type | Rule |
|---|---|---|
| `format` | string | `"kids-stories/0.2"`; `"kids-stories/0.1"` is still accepted |
| `id` | slug | lowercase, hyphens, at most 40 characters. Equals the file name. Unique across the bundled stories and every pack, and never reused |
| `title` | string | at most 40 characters |
| `pack` | `public` \| `family` | family stories only ship to the family's own devices |
| `mode` | `day` \| `bedtime` | bedtime: calm, ends at night with a tap or rub and a good night |
| `setting` | kit setting | one setting per story |
| `theme` | string | one line |
| `refrain` | string | the line that repeats (at least 3 times per path is the aim) |
| `cast` | friend ids | kit friends; family-only friends (Matt, Misha) only in the family pack |
| `start` | page id | first page |
| `pages` | list | see below |

## Page

```json
{"id": "p3",
 "scene": {"setting": "pond", "time": "day",
           "friends": [{"who": "pip", "spot": "left", "pose": "happy"}],
           "props": [{"kind": "stone", "count": 3}]},
 "text": "The pond looked very big. Three stones sat in the water.",
 "help": {"type": "count", "kind": "stone", "n": 3,
          "prompt": "Can you count the stones?",
          "after": "One, two, three stones! Maybe Pip can hop across."},
 "next": "p4"}
```

- `scene.time` must be one of the setting's times (it may change during the story).
- `friends`: `who` from the cast, `spot` from the setting's spots or `hidden` (find moments only),
  one friend per spot, at most 4. `water` only for swimmers, `tree` only for perchers (kit `can`). Times differ per
  setting: `burrow` is night only (bedtime stories), `meadow` day only.
  `pose`: `happy`, `sleepy` or `worried`.
- `props`: kit props allowed in the setting (and time), each kind once, with `count` up to the kit's `count_max`.
  The player lays them out in the setting's zones (apples in the tree, stones in the pond, stars in the sky).
- `text`: 1-2 sentences, at most 30 words, at most 97 characters. `help.prompt`: one question, at most 14 words, ends with `?`.
  `help.after`: one sentence, at most 16 words (not used on choose pages).
- `{child}` is replaced by the child's name on the device. Family pack only.
- A page has `next`, or `"end": true`. Choose pages have neither; their options carry `next`.

## Help moments (exactly one per page)

| type | Fields | The child... |
|---|---|---|
| `tap` | `target` (friend, or a prop kind that appears once) | taps it |
| `find` | `target` (friend whose spot is `hidden`), `hide_in` (hiding prop on the page) | taps the hiding place; the friend pops out |
| `count` | `kind`, `n` (2-5, equal to the page's count) | taps each one while the narrator counts |
| `say` | `target`, `line` (exactly the friend's kit sound) | taps the friend on its line ("...and Fern said—" *Ribbit!*) |
| `rub` | `target` | rubs back and forth (tickle, tuck in, polish) |
| `drag` | `item` (draggable prop), `to` (friend or another prop) | drags the prop there |
| `color` | `target` (colourable prop), `options` (3 kit colours) | picks a colour |
| `choose` | `options`: 2 × `{who, label, next}` | picks a friend; the story branches |

The player waits for the help moment, glows the target after a few seconds, and does it by itself
after about 15 seconds, so no child gets stuck.

**Only the fields above.** The app refuses a story with any other field, or a friend without a `pose`. The checker
fails such a story (`shape_errors` in `tools/validate_story.py`), and the drafter removes extra fields itself.

## Given things (task 2190)

A thing the child gives stays given. The story file carries nothing for this: the player works it out from the
help moments on the path the child actually took (pages finished, in order, with the colour picked on each colour
moment). One pure rule does it: `GivenRules.stateFor` in the app (`shared/.../engine/GivenThings.kt`) and
`GIVEN.stateFor` in the prototype (`prototype/src/given.js`); the review page draws the state of the shortest path
to each page. The state is rebuilt from the path, never saved, so "Read again" and reopening a story start clean.

**What gives.** A `drag` moment gives `item` to `to`. A `color` moment on `scarf` gives the scarf to the friend whose
possessive and the scarf are in the prompt ("What color should Fern's scarf be?"), if that friend is on the page;
with no such friend (the prompt says "the scarf") nothing is given. Colour picks on any other prop (blanket, flower,
gift) only recolour it where it lies. A page the path did not go through gives nothing, even when another fork
reaches the same later page: only the fork taken counts.

**From when.** From the page after the moment. On the moment's own page the drag or colour moment draws the result
itself.

| Given | To | What the child sees on later pages |
|---|---|---|
| `scarf` | a friend | worn: on the neck, in front of the body and behind the chin, in the picked colour |
| `blanket` | a friend | over the friend: lying across its feet, in the picked colour |
| `gift`, `flower`, `lantern`, any other prop | a friend | held: in front of the friend, in its colour if one was picked |
| `apple`, `cookie`, `acorn`, `carrot`, `berry` | a friend | eaten: gone, and not drawn anywhere (the drag moment already shows it eaten) |
| any prop | a prop (the acorn to the blanket, the lantern to the log) | stays at that prop, on top of it |
| `carrot`, `scarf` | the snowman | the snowman's nose and scarf, as before (`snowmanStartItems` and the engine's memory) |

**Drawn once.** What is given is not also lying on the ground. A page lists `count` copies of a kind; each give
takes one off, so later pages show at most (copies on the page where it was given - 1) of that kind, and never more
than the page itself lists. Four cookies, one eaten: three cookies on the next pages, and a page that already lists
three still shows three. The copy taken off is the last one, so the others keep their places and `count` moments keep
working.

**A page that asks for the thing.** A page whose help moment is about the given kind (`tap`, `rub`, `say`, `count`,
`find` on it, `color` it, `drag` it) shows it where the page puts it, on the ground, and not on the friend, so the
child can still tap, rub, colour, count or drag it. The next page without such a moment shows it with its holder
again (or, for a thing dragged there again, with the new holder as well).

**Colour.** A given thing takes the colour picked before it was given, or else the first pick after. A later pick
does not recolour it (it is the thing on the ground that the later pick colours). No pick: the thing's own colour.

**The friend.**

- Hidden (`spot: hidden`, still peeking behind its prop): a scarf shows above the prop; things lower down are behind
  the prop. It keeps everything when it steps out.
- On another spot, in the water or in the tree: the thing goes with the friend.
- Asleep (pose `sleepy`) or worried: nothing changes.
- Not on the page: the thing is with the friend, off stage: it is not drawn, and not on the ground either. It is
  back when the friend is.
- Two friends given the same kind (a flower to Luna, later one to Pip): each keeps its own. A friend given the same
  kind twice keeps one.

**The end screen** shows the same: it gets the path and the colours picked. Only when the system closed the app while
the end screen was open are the colours forgotten; a scarf given by a colour pick alone is then not shown.

## Story shape

- Exactly 2 choose pages, and every path passes both.
- After the first choice the paths rejoin within 2 pages. After the second they rejoin, or each ends
  within 3 pages (different happy endings).
- Every path is 7-10 pages; a story has at most 18 pages in total.
- At least 5 different help types per story; avoid the same type twice in a row.
- Every ending is happy; both options of a choice are good.

## Language

Ages 4-6: short sentences (about 10 words or fewer on average), everyday words, sounds and refrains.
No scary or dangerous content, villains, brands or TV characters. The checker bans a short word list
(scary, monster, hurt, fight, dead, ...).

## Checking

```
python3 tools/validate_story.py stories/samples/*.json   # FAIL lines block a story, WARN lines go to the reviewer
python3 tools/check_pack.py PACK_DIR                     # a whole pack: docs/PACK_FORMAT.md
python3 -m pytest -q tests
```

`tools/draft_story.py BRIEF --out FILE [--polish]` drafts a story with the local model, sends checker failures
back for repair (up to 4 tries) and writes a `.log.json` with attempts, warnings, tokens and timings.
A whole batch (plan, draft, text edit, check, review) is described in `docs/STORY_BATCHES.md`.

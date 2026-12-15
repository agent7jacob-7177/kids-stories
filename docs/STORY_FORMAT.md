# Story format v0.1 (`kids-stories/0.1`)

The contract between the story writer (local model, or a person), the checker (`tools/validate_story.py`)
and the player (the prototype now, the KMP app later). Stories are data; the art is a fixed kit
(`kit/kit.json`). A story may only use the settings, props and friends in the kit, so a new story
needs no new art.

## File

One JSON object per story, `stories/<pack>/<id>.json`.

| Field | Type | Rule |
|---|---|---|
| `format` | string | `"kids-stories/0.1"` |
| `id` | slug | lowercase, hyphens |
| `title` | string | at most 40 characters |
| `pack` | `public` \| `family` | family stories only ship to the family's own devices |
| `mode` | `day` \| `bedtime` | bedtime: calm, ends at night with a tap or rub and a good night |
| `setting` | kit setting | one setting per story (v0.1) |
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
  one friend per spot, at most 4. `water` only for swimmers, `tree` only for perchers (kit `can`).
  `pose`: `happy`, `sleepy` or `worried`.
- `props`: kit props allowed in the setting (and time), each kind once, with `count` up to the kit's `count_max`.
  The player lays them out in the setting's zones (apples in the tree, stones in the pond, stars in the sky).
- `text`: 1-2 sentences, at most 30 words. `help.prompt`: one question, at most 14 words, ends with `?`.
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
python3 -m pytest -q tests
```

`tools/draft_story.py BRIEF --out FILE [--polish]` drafts a story with the local model, sends checker failures
back for repair (up to 4 tries) and writes a `.log.json` with attempts, warnings, tokens and timings.

# Story batches (task 1952)

Local Qwen gets a story's structure right but not its writing (`stories/samples/REVIEW.md`). A batch is therefore
drafted locally, then one Claude Code Sonnet run edits only the text, a script proves that nothing else changed, the
checker runs, and a person reviews the storyboard. Batches hold public stories only: no `{child}`, no family friends.

```
stories/batches/<batch>/
  plan.json, briefs/<id>.json    step 1
  drafts/<id>.json + .log.json   step 2 (never edited)
  edited/<id>.json               step 3; these are what is reviewed and shipped
  edit_prompt.md, edit_manifest.json, edit_log.json
```

## The flow
Run from the repo root. `B` is the batch folder.

```
B=stories/batches/<batch>

# 1. Plan
python3 tools/plan_batch.py --batch <batch> --count 10 --seed 1

# 2. Draft, one story at a time (free, local model on port 8336)
for f in $B/briefs/*.json; do python3 tools/draft_story.py $f --out $B/drafts/$(basename $f); done

# 3. Edit the text: one prompt, one Sonnet run per 10 stories, then the proof. `run` again repeats only failed runs
python3 tools/edit_batch.py prepare $B
python3 tools/edit_batch.py run $B
python3 tools/edit_batch.py verify $B

# 4. Check, then review
python3 tools/validate_story.py $B/edited/*.json        # must be 0 errors
python3 tools/review_server.py --bind 127.0.0.1 --stories $B/edited --batch <batch>

# Time and cost per story
python3 tools/edit_batch.py report $B
```

## Story ideas from the family
A parent writes the idea as a note on the project's page in Task Desk ("a story about the first snow day"). The app
sends nothing: a note is the only way in. Whoever handles the note does this:

1. **Public or family?** Family when the note says so, or when the idea names or describes a real person, place, school
   or family event. When unsure, family: a public brief is in this repository for good. The script refuses a public
   brief for the private names it knows, but it cannot recognize other private details.
2. **Make the brief** (free, local model):

   ```
   python3 tools/note_brief.py NOTE --pack public                            # writes tools/briefs/<id>.json
   python3 tools/note_brief.py NOTE --pack family --out-dir PRIVATE_FOLDER   # refuses a folder in this repository
   ```

3. **Read it.** It must keep the point of the idea and hold nothing private. To change it, edit the file, or delete it
   and run the script again. The note's text is not copied, but the model may reuse some of its words. `request` is the
   note's number.
4. **Public:** commit the brief (branch, PR). `plan_batch.py` puts every requested brief that no batch holds yet at the
   front of the next batch, and it counts towards `--count`.
   **Family:** commit it in the private repository. Draft it with `tools/draft_story.py`, with `--out` in the private
   repository too, then build the family pack (`docs/PACK_FORMAT.md`, section 12.6).
5. **Close the note** with the story's id and the batch or pack it goes into.

## Every month
One batch of 30 stories a month keeps up with one story a day. `<batch>` is `month-02`, `month-03` and so on.

1. **First week:** plan, draft, edit, check and read the batch (the flow above), merge it, and open the review page.
   Plan with `--count 30 --bedtime 10` and a new `--seed`.
2. **A parent reviews it** and approves or flags every story (`docs/REVIEW_FORMAT.md`).
3. **After approval:** narrate the approved stories (`tools/voice/README.md`), do the second listen, build the pack on
   the published one, walk it in a **released** app build, publish and verify (`docs/PUBLISHING.md`).
4. **Look at the stock:** `python3 tools/story_stock.py` prints how many stories a child who came on the first day and
   opens the app daily has not seen yet, and the first day with fewer than 10 left. Run it with `--app-version` of the
   app in the stores too: stories that need a newer app do not count for it. New stories must be out before that day.

## Step notes
**Plan.** The same seed, count and stories on disk give the same briefs. The planner reads every story and brief
under `stories/` except the batch itself, and prefers the theme, setting, hero and cast least like them. A batch is
half day and half bedtime, unless `--bedtime N` says otherwise. Bedtime stories are set in the forest or on the snowy hill (the pond has no night). A
duckling, frog or turtle on the snowy hill is picked last, and so are the seal pup and the crab where there is no water. There are 13 themes, so large batches repeat them with
other settings and friends; add to `THEMES` in `tools/plan_batch.py` as the kit grows. It will not re-plan a batch
that already has drafts.

**Draft.** A story that still fails after `--tries` (default 4) writes only its log; run it again. The brief's id,
pack, mode, setting and cast are copied into the story. On a find page the `hide_in` prop is listed first, because
the app and the review page draw the hidden friend behind the first hiding prop (the checker warns otherwise).

The drafter then keeps friends and things in the picture from page to page (`carry_scenes`; the log lists what it
added). A page that two branches lead to keeps only what both branches show.

**Edit.** `prepare` copies the drafts to `edited/` and writes `edit_prompt.md`, which holds the review rules.
`run` calls `claude -p --model sonnet` in the batch folder with only the Read and Edit tools and no MCP servers. It
uses the CLI's existing login, meant to be the subscription; the script never sets or reads an API key, so run it
from a shell that does not export one. `prepare --force` throws the edits away and starts again.

**Verify** fails if anything differs from the drafts except `title`, `refrain`, page `text`, help `prompt`, `after`,
`bubble` and choice `label`; if a label no longer names its friend; if a field is added, removed or emptied; or if a
draft changed after `prepare`. Fix the file and run it again, or `prepare --force`.

**Review.** Read the `STRUCTURE:` lines at the end of the edit run: they name what text could not fix. The checker
does not see whether a thing or a friend stays in the picture from page to page, so look for that on the storyboard.

## Time and cost
Measured on the two trial stories (`stories/batches/trial`), with the local model shared with other work:

| Story | Local draft | Attempts | Local tokens | Cash |
|---|---|---|---|---|
| `luna-little-band` (day) | 506 s | 2 | 30.7k | $0 |
| `hazel-sleepover` (bedtime) | 364 s | 2 | 25.5k | $0 |

An earlier hazel draft (149 s, passed first try) was thrown away after it showed the hiding-prop problem above.

The trial's text edit was done by hand inside the task's own Sonnet session (33 s for both stories, after the drafts
had been read).

**The pilot (`stories/batches/pilot`, 10 stories, 2026-12-22).** Drafts: 198 s to 1052 s each, 91 minutes for the ten
that passed plus one failed first try, $0. Text edit of all ten with Claude Sonnet: 315 s in one run, 1.10 at the
CLI's list price (0.11 a story), which is not a charge to a subscription.

What the person who read them still had to fix, and what now prevents it:

| Found | Now |
|---|---|
| Two stories used a word on the checker's list | the checker (it already failed them) |
| Stars went from 5 to 1, or 4 to 0, as night fell | the checker warns |
| A star sat on the sun on counting pages; the blanket stood behind the tree, the snowman or the lantern | fixed places in `prototype/src/art.js` |
| An acorn to drag was behind the leaf pile | the drafter lists small things last, so they are drawn in front |
| Apples "all around" in the words, but on the tree in the picture (apples always hang on the pond's tree) | look for it on the storyboard |
| A blanket missing for two pages; a friend gone without a word | look for it on the storyboard |
| A scarf or present that was given lies on the ground again on the next page | app change, its own task |
| On a sideways phone (640 or 800 x 360) a long page text wraps to three lines, and the taller card covers the lowest things in the picture: `olive-picnic` p8a (103 characters, in the published pack v1) hides part of its three cookies | open (task 2288). `WindowSizeScreenshotTest` checks every setting's places against a card of up to two lines only. Other pages of the pack have 101 to 109 characters and are not measured yet |

**The first month (`stories/batches/month-01`, 30 stories, 2026-12-24).** 20 day and 10 bedtime stories, 18 friends, 7
settings. Drafts: 114 s to 524 s each, 110 minutes for all, $0. Text edit with Claude Sonnet: three runs of ten, 914 s,
3.22 at the CLI's list price (0.11 a story). The checker passed all 30 before anyone read them. Reading every path and
measuring the pictures still led to these fixes, most of them in the scenes or help moments (made in the draft and in
the edited story, then `edit_manifest.json` was updated, as in the pilot):

| Found | Look for it in the next batch |
|---|---|
| A friend helps on one page and is gone on the next without a word (7 stories) | list who leaves between two pages; keep them, or say that they go home |
| A thing's number jumps (cookies 1, 2, 1; shells 3, 1, 3), or a thing only one branch brought is there for both (5 stories) | list counts that drop between two pages |
| The words promise what the help moment never does: apples meant for the basket stay on the tree | follow the wish from the first page to the ending |
| Food dragged to a friend is eaten in the app, but the words said the friend holds it | drag food only when it is eaten |
| Both sides of a choice led to the same action | give one side another help moment |
| "Snug in bed" with no bed in the picture | in the burrow, a friend on the `bed` spot needs the `quilt-bed` prop |
| A prop behind another one: the blanket or the log behind the quilt bed, the basket behind the bush, the present behind the driftwood, two cookies on one place | props are drawn in list order: list `quilt-bed`, the blanket and `driftwood-pile` before what must be seen; in the orchard, one hiding prop at a time |
| 55 pages over 97 characters (three lines on a sideways phone) | none left; the refrain is best under about 45 characters |
| Seen only in the app: Otto "splashes up" on the grass while Skip the crab sits in the water (`finn-a-helping-paw` p8a) | a friend who splashes or swims stands on the `water` spot |

**The second month (`stories/batches/month-02`, 30 stories, 2026-12-30).** 20 day and 10 bedtime stories. Drafts: 67 s
to 488 s each, 80 minutes for all, $0; three stories needed a second round. Text edit with Claude Sonnet: three runs of
ten, 928 s, 3.27 at the CLI's list price. The checker found one banned word. Reading every path and looking at every page
led to scene or help fixes in most stories (made in the draft and in the edited story, then `edit_manifest.json` was
updated). Friends who vanish and counts that jump were the most common again. New this time:

| Found | Look for it in the next batch |
|---|---|
| A friend on the `bed` spot with no `quilt-bed` in the picture (4 stories; the checker does not see it) | every page of the story needs the prop, not only the endings |
| The burrow has no free place for a log beside the bed: with both, one stands on the other | in the burrow, hide friends only in the `quilt-bed`, and only while nobody is in it |
| The lost thing lies in the picture while the friend looks for it | take it out of the scene until it is found |
| "Take a look at the berry" as a drag: the app eats it | rub or tap instead, or let the friend eat it |
| A drag page that already shows one snack less | the drag page shows the count from before; the next page shows one less |
| More than five small things (acorns, mushrooms, flowers) in one scene lie on each other | at most five things of the front row on a page, all kinds together |
| A thing moves although nobody touched it | props take their places in list order: keep the same order on every page |
| At the cove, a present or a blanket lies on the driftwood; a bucket dragged to the shell covers it | leave one of them out |
| Friends change places from page to page for no reason | give each friend one spot and keep it |

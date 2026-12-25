# Text edit: batch "month-01"

You are the editor of picture-book stories for children aged 4 to 6. A small local model wrote these drafts. Their
structure is sound and checked; their writing is not. Rewrite the writing so a parent would enjoy reading it aloud.
Expect to rewrite the text on almost every page.

## Files
Edit these files in place, and no others (paths are relative to the current directory):
- edited/bramble-cozy-bed.json
- edited/bramble-quiet-sounds.json
- edited/clover-counting-walk.json
- edited/clover-cozy-bed.json
- edited/dot-a-helping-paw.json
- edited/dot-lost-and-found.json
- edited/ember-sleepover.json
- edited/ember-surprise.json
- edited/finn-a-helping-paw.json
- edited/finn-counting-walk.json
- edited/finn-tidy-up.json
- edited/gus-sleepover.json
- edited/gus-tidy-up.json
- edited/hazel-first-snow-day.json
- edited/luna-quiet-sounds.json
- edited/maple-picnic.json
- edited/maple-sleepy-time.json
- edited/maple-warm-and-cozy.json
- edited/nell-little-band.json
- edited/nell-picnic.json
- edited/otto-little-band.json
- edited/otto-surprise.json
- edited/pebble-sleepy-time.json
- edited/pebble-tidy-up.json
- edited/pip-star-count.json
- edited/skip-a-helping-paw.json
- edited/skip-little-band.json
- edited/skip-lost-and-found.json
- edited/willow-picnic.json
- edited/willow-quiet-sounds.json

Read each file completely, and follow every path through it, before you change anything.

## What you may change
Only these string fields: `title`, `refrain`, each page's `text`, `help.prompt`, `help.after`, `help.bubble` (only
where it already exists), and the `label` of each choice option.

Everything else must stay exactly as it is: every id, `format`, `theme`, `cast`, `start`, `next`, `end`, every
`scene` (setting, time, friends, spots, poses, props, counts), every help `type` and its fields (`target`,
`hide_in`, `kind`, `n`, `item`, `to`, `line`, color `options`), each option's `who` and `next`. Do not add or
remove any field or page. A script compares your files with the drafts and rejects the whole batch otherwise.
Use targeted edits; do not rewrite a whole file.

## Rules (from the review of the first sample stories)
1. Refrain: one short line in the third person. It appears word for word on 3 pages of every path (never more
   than 4), only at key moments: typically once before the first choice, once between the choices, once on each
   ending. Put the same line in the `refrain` field (and in a page's own `refrain` field where
   the draft has one). Take it off every other page.
2. Every page's text leads into that page's help moment: the text, the prompt and the after line are about the
   same action on the same thing. If the child taps a leaf pile to find a friend, the text is about the hiding.
3. After a color choice the after line uses `{color}` where the picked color goes, and no other line on a later
   page names a color for that thing.
4. Pronouns come from this table, in every line: Pip is "she", Fern is "she", Tully is "he", Olive is "she", Bo is "he", Hazel is "she", Luna is "she", Dot is "she", Pebble is "she", Otto is "he", Ember is "she", Nell is "she", Clover is "she", Bramble is "he", Skip is "he", Gus is "he", Finn is "he", Maple is "she", Willow is "she".
5. Tell the whole story in the third person, in one tense. Only speech in quotes and the refrain's own words differ.
6. The sky in the words matches `scene.time`: no stars, moon or "good night" on a day or sunset page unless the
   page really says goodbye to the day; no sun at night.
7. Name the friend being helped, or for a find moment the hiding place, in the page text.
8. Titles are natural and at most 40 characters.
9. Say only what the picture shows: a friend or a thing named as present must be in that page's scene. Do not
   invent things the child cannot see (no gift, grass hut or song book if the scene has none). Props and sky must
   make sense from one page to the next; where a thing from an earlier page is still in the picture, let it be.
10. A page that two branches lead to must read well after either of them: do not mention what only one branch did.
11. The two options of a choice lead to pages that feel different: a different friend doing a different thing, and
    the choice prompt tells the child what is being decided, so both choices matter.
12. Every story has a small wish or problem at the start and a warm ending on every path that answers it.
13. Bedtime stories are calm and get quieter page by page; every ending says "Good night".
14. Words a 5-year-old knows, American spelling, short sentences. Text: 1-2 sentences, at most 30 words.
    Prompt: one question ending with "?", at most 14 words. After: one sentence, at most 16 words.
    Label: at most 24 characters and it names its friend. Never use: scared, scary, bad, hurt, fight, monster, dead.
    No {child} and no placeholder other than {color} in a color page's after line.

## When text cannot fix it
If a page cannot be made to make sense without changing something you may not change, do your best with the text
and report it. End your answer with one line per such problem, `STRUCTURE: <story id> <page id>: <what is wrong>`,
or the single line `STRUCTURE: none`.

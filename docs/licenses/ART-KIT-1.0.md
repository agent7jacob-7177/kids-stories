# Final art, kit 1.0: source, edits and rights (task 1965)

Decision: Jacob, note N596 on #1348 (2026-12-22, "Proceed with the recommendations"): source A, our own vector art, polished. No money spent, no AI pictures, no stock or third-party art, no traced or imported artwork. This is a record, not legal advice; nothing here is a legal opinion (UNVERIFIED by a lawyer).

## Where the art comes from

Every item is a few lines of SVG written as code in `prototype/src/art.js`. The first version was drawn for this project and committed in `9fb6041` (2026-12-15, tasks 1301/1302). It was written with AI coding help (Claude, working for Jacob) and reviewed by Jacob; see "AI-made content" in [RIGHTS.md](RIGHTS.md). Nothing was copied from another picture, font, icon set or website. Colours are hex values chosen in the style guide (`docs/STYLE_GUIDE.md`). The only generated bitmap in the repo near this work is `docs/design/style/otto-ai.png` (FLUX.2 klein), an idea sample for a friend that is not in kit 1.0; it is not used by any item below.

Source files: `prototype/src/art.js` (all drawings), `docs/design/style/render_kit.py` (contact sheet and scenes), git history (every edit, with author and date).

## Edits made in this task

Done by an AI coding agent (Claude) in task 1965, on Jacob's brief from agent07; each change is a commit on branch `t1965-final-art` and is open to review in the PR. Jacob's own contribution is the decision above and the approval of the contact sheet (pending when this was written; UNVERIFIED until he approves it).

- Paper edge as plain vector for every friend, prop and backdrop layer (`edgeOf` in `art.js`): no filters.
- Friends: redrawn to the style guide in place (same box, feet, scale, spots, group names, poses): rounded Pip tail and beak; Fern's head dome like the app icon; Tully's shell with scutes and rim; Olive's rounded ear tufts, eye rings, wings; Bo's ears; Hazel's double spike rows; Luna's tail and ears. Parts keep hidden overlap under their neighbour.
- Props: highlights moved to the upper right (same light direction), outlines turned into fills, snow shading mirrored.
- Settings: lighter far layer, tidy trunk feet, stray dots and a stray branch-end blob removed, two rows of front grass as their own layer (`ART.GRASS`).

## Per item

All rows: source = our own vector code in `art.js`, first committed `9fb6041`; third-party material = none; AI picture inside = none; changes = this task (see above).

| Group | Items |
|---|---|
| Friends (7) | pip, fern, tully, olive, bo, hazel, luna |
| Props (21) | apple, stone, lily-pad, flower, bush, log, leaf-pile, mushroom, acorn, firefly, star, lantern, blanket, snowman, carrot, scarf, gift, sled, snow-pile, cookie, bell |
| Settings (3) | pond (day, sunset), forest (sunset, night), snowy-hill (day, night); sun, moon, clouds, front grass |

The family-only elves (matt, misha) stay in `art.js`, got the edge, and are not shown in any committed picture.

## Likeness check

Each friend was looked at against the "avoid" line in `docs/STYLE_GUIDE.md` section 4.2. This is a check by eye only. UNVERIFIED: no trademark or design search was done.

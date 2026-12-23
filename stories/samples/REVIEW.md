> Task 1984: the family story reviewed below, `the-snowy-surprise`, is no longer in the repository's bundled stories or in the app; it stays in git history. The review is kept as written.

# Sample stories: review notes (task 1301)

Drafted on 2026-12-15 by local Qwen (`qwen3.6-35b-a3b` on agent07) with
`tools/draft_story.py <brief> --polish --tries 4`, using the briefs in `tools/briefs/`. Cost: $0, about 18 minutes in total.

| Story | Pages (paths, pages per read) | Qwen time | Tokens | Checker errors: draft → repair → polish |
|---|---|---|---|---|
| Pip and the Big Pond (`pips-big-paddle`) | 11 (4 paths, 8 pages) | 6.0 min | 44.6k | 9 → 0 → 0 (1 warning left) |
| Goodnight, Bo (`goodnight-bo`) | 10 (4 paths, 8 pages) | 4.2 min | 38.8k | 5 → 0 → 0 |
| The Snowy Surprise (`the-snowy-surprise`, family pack) | 12 (4 paths, 9 pages) | 8.4 min | 44.6k | 7 → 0 → 0 (1 warning left) |

Each story has 2 choices that change what happens.

Most draft errors were help prompts that weren't questions. One repair round fixed every error in all three stories.

## Files
- `stories/samples/<id>.json`: Qwen's draft as the pipeline produced it. It passes the checker.
- `stories/samples/<id>.log.json`: the draft log (attempts, timings, checker errors).
- `stories/samples/edited/<id>.json`: the reviewed version. The prototype plays this one, and its "Qwen draft" switch shows the raw draft for comparison.

All six files pass `tools/validate_story.py` with 0 errors. The edited versions also have 0 warnings.

## What the review changed (hand edits by agent07 main)
The structure was usable as drafted: pages, forks, help moments and cast were all kept, and every page id and fork stayed the same. The prose was not usable. **Page text was rewritten on all 33 pages**, and help lines (prompt or reply) were changed on 26 of them:

1. **The refrain was pasted onto almost every page** (11/11 pages in Pip, 8/10 in Bo, 12/12 in Snowy). In the edits it comes back only at key moments, 3 or 4 times on any one path.
2. **Page text didn't match the page's help moment.** For example, Pip p4a says "Fern the frog jumps high!" on a page where the child finds Fern hiding in a log. Snowy p4a/p4b say "brings the softest scarf" on a page where the child pats the snow friend.
3. **The child's colour pick was ignored.** "A soft blue blanket covers Bo" appears whatever colour she picks. The edited replies use `{color}`.
4. **Pronoun slips:** Fern and Misha are called "he".
5. **Pip's refrain was in the first person** ("friends help me cross") while the rest of the story is in the third person.
6. **One day/night slip:** Snowy p7 has "the stars come out" on a day page. The checker now warns about this.
7. **Two help moments were changed.** Bo p5 "drag the lantern to the log" became "tap the lantern to turn it down". Pip p8a no longer uses rub twice in a row.
8. **Titles:** "Pip's Big Pond Hopper" became "Pip and the Big Pond", and "Goodnight Bo" became "Goodnight, Bo".
9. **Snowy uses the child's name more** (`{child}` on p1, p6 and p7), and the goodnight lines from Matt and Luna were rewritten.

The bedtime story is about Bo the bunny, with Olive the owl helping, rather than "Olive can't sleep" as in the task title. This was decided when the brief was written: an owl is awake at night anyway.

## Before the next batch
The checker enforces these since task 1950 (the last one as a warning):
- The refrain appears at most 4 times on any one path.
- The reply to a `color` help must contain `{color}`.
- Pronouns must match the kit, which needs a pronoun field for each friend in `kit/kit.json`.
- The page text must name the help target or its hiding place.

Even with these rules, expect the prose to need an edit pass by a stronger model or a person. Local Qwen gets the structure right but not the writing.

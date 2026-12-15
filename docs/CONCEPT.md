# Kids story app: concept (ideation, round 1)

Status: ideation only, nothing built. Working title "Pop-Up Pals" (not final).
Tracking: agent_tasks project `kids-stories` (round-1 decisions: task 1299; samples and prototype: 1300-1303).

## Decisions (Jacob, 2026-12-15)
1. Main reader: Aditi's age, 4-6 (listens, starting to read).
2. Experience: help-the-story on every page; picture choices change the story.
3. Daily story: local AI writes ahead; Jacob/Preeti approve monthly; theme requests welcome.
4. Platform: Android + iPad store app from the start (KMP/Compose, like Word of the World).
5. Personal touches, all four: kids' names and favourites, Matt & Misha in December,
   Aditi's drawings become tappable animals, family voices (narration + animal sounds).

## Core concept
- Screen layers, front to back:
  - Story card: 1-2 short lines, big rounded font, fixed, never covered. Words light up as read;
    tap a word to hear it.
  - Animals: today's cast (interactions below).
  - Middle: trees, houses, pond, windmill. Sway; tap = small surprise + says its name.
  - Far back: hills, sea, mountains. Parallax with device tilt (pop-up-book depth).
  - Sky: sun/moon, clouds, weather, time of day.
- Animals: tap = sound + move; repeated taps = bigger reaction, then "sleepy" (never a noise
  button); hold = pet (purr, hearts); drag = place (duck into pond = splash); rub = tickle;
  idle blink/breathe/eyes follow finger; doze in bedtime mode; refrains the child "says" by
  tapping the animal; first tap names it (optional second home language); Animal Friends
  collection; sounds cute, never scary, volume-capped.
- Daily ritual: gift box opens today's story; ending shows a silhouette of tomorrow's animal.
  Bookshelf keeps every past story; no streaks; calendar-aware (seasons, festivals, birthdays);
  each new kit animal gets a "new friend" day.
- Guardrails: no ads, purchases, links, accounts or tracking; grown-up gate; offline;
  bedtime mode (warm colours, slower voice, sleepy animals, ends dimmed on "Good night").

## Story shape (help on every page + choices)
- Every page waits for one help moment from a fixed menu: tap to wake/help, find who's hiding,
  drag to give/put, count along, say the line (tap the animal on its refrain),
  rub/tickle/clean, pick a colour, pick a friend or path (the fork).
- Hint glow after a few seconds; the page helps itself after ~15 s so no child gets stuck.
- 2 forks per story. A fork changes the next page or two, or which friend helps from then on,
  then the paths rejoin: ~3-4 versions, ~12-14 unique pages instead of 8.
  Every ending is happy; there are no wrong choices.
- Replays: the shelf shows which paths she has seen ("let's pick Elephant this time").
- Bedtime: help moments turn gentle (turn off the lamp, tuck in the bunny).

## Content pipeline (Word of the World pattern)
Stories are data; the art is a kit built once (~8 settings, background objects, ~20 animals
with moves and sounds).
1. Local Qwen writes each story as a script using only kit items and the help-moment menu.
2. Validator: schema, kit references, one help moment per page, fork rules, length,
   reading level, nothing scary.
3. Monthly batch reviewed by Jacob/Preeti in a storyboard view (all branches side by side,
   approve/flag). Estimate 2-3 min a story, 1-1.5 h a month.
4. Narration by a free local voice, with word timings for highlighting.
5. Pack published; the app downloads it, bundled copy as offline fallback.
Theme requests feed the next batch or the family pack.

## Store-app implications
- KMP + Compose Multiplatform (Android + iPad); reuse the WOTW pack pipeline, CI,
  TestFlight and Play testing tracks.
- Apple Kids category + Google Play Families policy: no ads or third-party analytics,
  grown-up gate before links/purchases, privacy policy, data safety form.
  Design rule: nothing leaves the device (no accounts, no uploads).
- Personal touches split into two layers:
  - For every family, on device: child's name (set by a grown-up), drawings come alive
    (camera, cut-out, hop/wiggle, recorded sound), family voice recordings.
  - Private family pack (only the family's devices): stories from Jacob/Preeti's theme
    requests, Aditi's favourites (Great Wolf, a wolf pup), the real Matt & Misha.
    Public December stories use original-drawn elves (clear of the Elf on the Shelf brand).
- Timing: the first test build is weeks away, so Matt & Misha's visit targets December 2027.

## Open (round 2)
- Art style (paper pop-up / soft flat / watercolour) and source (AI-drawn in one style plus
  cleanup, CC0 kits, or an illustrator). For a store app the look is the product.
- Price model: free, paid upfront, or subscription.
- Name.
- Test devices (which tablets the kids use).
- Narration voice and its licence for store use.
- How the narrator says the child's name (recorded once by a grown-up vs on-device voice).

## Proposed next steps (ideation artifacts, pending Jacob's go)
1. Local Qwen writes 3 sample stories with forks (free) for Jacob/Preeti to judge.
2. 3 look mockups of the same page (paper pop-up, soft flat, watercolour), HTML, tappable.
Then lock the concept, create the repo, write the plan and small tasks.

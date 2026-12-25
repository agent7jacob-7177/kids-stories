# Style guide and kit list (task 1964)

Source: Jacob's decisions on #1348 (2026-12-22) and #1964 (2026-12-23). **All art is our own vector art, drawn in code in one style.** Release 1.0 polishes the kit we have; the new settings and friends are drawn in the same style. AI pictures are used at most as ideas, never as art in the app. Every hex value below is read from `prototype/src/art.js` unless marked otherwise. The finished samples are `docs/design/style/sample-a.png` and `sample-otto-drawn.jpg`, made by the scripts beside them. "A" below means this style.

## 1. The look

| Thing | Rule |
|---|---|
| Line | **No outlines.** Shapes are solid colour. Ink `#3b2f2f` is used only for eyes, brows, mouths and small marks. Detail is a second, lighter or darker shape on top (belly, wing, cheek), not a line. |
| Paper edge | Polished A: every cut-out piece gets one even cream edge `#FFFBEF`, wobbled by a little noise so it looks hand-cut. Widths in stage units: far hills 2, mid layer 3, props 2.5, friends 4. |
| Paper texture | Fractal-noise fibre over the whole stage (`.grain`), about 32% opacity, plus a very faint vignette. Same for every setting. |
| Light | Warm, from the sun at the upper right. A soft warm glow `rgba(255,236,170,.30)` from the sun's side. Night and sunset scenes use the setting's own sky colours; the light stays warm (lantern, window, moon halo), never grey. |
| Shadow | By depth: the nearer the piece, the bigger, softer and darker the drop shadow. Far hills dy 3 / blur 2.2 / 28%; mid layer dy 7 / blur 4.5 / 38%; props dy 5 / blur 2.6 / 42%; friends dy 9 / blur 4 / 45%. Shadow colour `#3B2A1A` (friends `#2B1E10`). Pieces standing on the ground also get a flat oval contact shadow `#2B1E10` at 15%. Shadows fall straight down; do not cast sideways. |
| Grass in front | Two rows of tufts along the bottom edge, drawn **over** the friends: a back row (lighter greens `#6DBB57`/`#74C25E`, smaller) and a front row (darker `#3F8F3A`/`#4C9A3F`, taller). Each row has its paper edge and shadow. Keep both rows out of the card zone's reading area only by keeping them short (under 70 units); the card sits over them. |
| Faces | Round eye (ink, with a white highlight at the upper right), cheeks `#FF8FA3` at 55%, a small smile. Friends are always kind: no teeth, no sharp points on the face. |
| Colour per piece | A friend has one main colour, one lighter belly or face colour and one darker accent. Props are one colour plus a highlight. |

### Palette

| Role | Hex |
|---|---|
| Ink | `#3b2f2f` |
| Paper edge | `#FFFBEF` |
| Paint colours (the 7 the child can pick: red, orange, yellow, green, blue, purple, pink) | `#E63946`, `#F4A261`, `#FFD54A`, `#6BCB77`, `#4D96FF`, `#9B5DE5`, `#FF7EB6` |
| Cheek | `#FF8FA3` |
| Sky, pond day | `#9ED8FF` to `#E6F6FF`; sunset `#FFB27A` to `#FBE3C0` |
| Sky, forest | sunset `#F7A26B` to `#C9A3D6`; night `#1A2350` to `#3B3F7A` |
| Sky, snowy hill | day `#A9DBFF` to `#EAF6FF`; night `#16204A` to `#33407A` |
| Meadow (gradient) | `#8BD06F` to `#62B24E` |
| Moss | `#6FAA62` to `#4C8A4A` |
| Snow | `#FBFDFF` to `#DDE9F6` |
| Lantern / firefly / halo glow | `#FFF6C9` `#FFD27A` `#FF9F1C` / `#FFF9B0` `#FFE873` / `#FFE6A0` `#FFC861` |
| Water | `#4FAEDD`, `#7ACBF0` |
| Bark | `#8B5A2B` |
| Friend colours (main / light / dark) | Pip `#FFD54A` / `#FFE58A` / `#F7C232`, beak and feet `#FF9F43`. Fern `#66BB4A` / `#B8E58E` / `#4E9F35`, mouth `#2F4A22`. Tully shell greens `#3E9F6B` `#2F7F55`, skin `#9CCF7E` `#62BF88`. Olive `#9B6B4C` / `#EBD4B0` / `#7F543A`, beak and feet `#F2A541`. Bo `#F7F3EC` / `#F9B8C6` / `#DDD2C4`. Hazel `#C99B74` / `#F3D9B1` / `#8B5E3C`. Luna `#EEF2F6` / `#F4B9C6` / `#8FA3B8`. |
| New friend colours (main / light / dark) | Otto `#A8653F` / `#F6E3C5` / `#7E4A2C`. Skip `#F2894E` / `#FFC79A` / `#D8683A`. Finn `#6F9DBE` / `#D6E8F2` / `#517F9F`. Pebble `#A8978A` / `#EDE2D6` / `#857466`, pinks `#F4B9C6` `#D99AA0`. Dot `#DD3F4B` / `#F9B8C6` `#FFD6DF` (belly) `#FFE3DA` (face) / `#8E2F45`. Nell `#8C6650` with chest `#E4572E` / `#FBEBD3` / `#6F4E3D`, beak `#F7B733`. Maple `#B9503A` / `#F6DDBC` `#E08A62` / `#8C3527`. Clover wool `#F1E2C0` `#F7ECD2` / face `#F8D7C4` / `#B98F6E` `#D9AE8C`, nose `#E8708E`. Ember `#F8A23A` / `#FFF0D6` / `#B85A2A`. Gus shell `#9457B0` `#C794DC`, skin `#F4CDA0` `#DDA876`. Bramble `#7B4F43` / `#E8C49A` `#F6DFC0` / `#5A362F`, paws `#B5306B`. Willow `#CF9A62` / `#FBEBCB` / `#B57F4C` `#6E4A32`. |
| Cove and burrow | Sand `#F3DCA6` to `#DDBD7E`; earth floor `#C69063` to `#9A6640`; burrow wall `#9C6644` `#B98058`; lamp glow `#FFF6C9` `#FFD27A`. Skies: cove as the pond, burrow window as the forest night. |
| Orchard and meadow | Ground as the meadow gradient; far hills `#CBE0A0` `#B5D682` (orchard), `#C3E3A8` `#ABD98C` (meadow); autumn leaves `#E9A64F` `#D97F45` `#F6C453` `#E76F51`; bark as the pond tree. Skies as the pond. |
| Puddle lane | Sky day (rain) `#9DBBE6` to `#E3EDF8`, sunset `#F9B98F` to `#FBE3C0`; lane `#D2C1AC` to `#B39E8B`; wall `#A99689` `#C4B3A4` `#D2C3B4`; moss `#6FAA62`; water as the pond; rain `#6F93C9`; rainbow from the paint colours. |

New friends take a main colour that is not within a close shade of an existing one (yellow, three greens, brown-purple, white, tan and grey are taken).

## 2. Proportions and the stage

- Stage: **1180 x 820** units (`kit/kit.json`), scaled to fit the screen. The sample is rendered at 2x (2360 x 1640).
- Friend drawing: viewBox `-100 -198 200 208`, **feet at (0,0)**, centred on x. Fern, Tully and Hazel use a lower box (`pv` in art.js) because they are wide and low. Each friend has a `scale` (0.78 to 0.86) so an adult-height friend is about 150 units tall on the stage, a frog about 100.
- Shape: head about one third of the height or more, short legs, no neck. A new friend must fit the same 200-wide box and read as the same family as Fern (round, soft, big eyes).
- Props: origin bottom-centre, each with its own `w` x `h` in stage units (apple 40 x 46 up to snowman 136 x 222), padded 40 units for the shadow and edge.
- Settings: two backdrop layers (`far`, `mid`) of 1180 x 820, then props, then friends, then front grass. The horizon sits at about y 450 to 470.

### Where friends and props can stand (existing, in stage units)

| Setting | Friend spots | Prop zones |
|---|---|---|
| pond | left (330,632), middle (600,646), right (1010,630), water (738,548), tree (262,352) | tree, water, front, ground, sky, air |
| forest | left (250,630), middle (560,642), right (840,630), tree (1038,418) | same zone kinds |
| snowy-hill | left (404,634), middle (650,642), right (880,630), hilltop (1062,462) | same zone kinds |

| cove (task 2403) | left (386,636), middle (596,648), right (1000,632), water (716,562), rock (180,500) | tree (empty), water, front, ground, sky, air |
| burrow (task 2403) | left (320,634), middle (590,648), right (930,634), bed (200,550) | tree and water (empty), front, ground, sky, air |
| orchard (task 2404) | left (400,636), middle (652,646), right (960,634), tree (298,368) | tree, water (empty), front, ground, sky, air |
| meadow (task 2404) | left (340,636), middle (620,646), right (960,634), hilltop (180,446) | tree and water (empty), front, ground, sky, air |
| puddles (task 2405) | left (340,636), middle (560,646), right (950,636), water (722,566) | tree (empty), water, front, ground, sky, air |

Plus `hidden` (a friend peeking behind a prop, find moments only). The burrow is indoors (`indoors: true` in art.js): no night wash is laid over it and the moon shows through its round window. The prototype does this; the app does too. The burrow's two front rows are nest straw, the cove's dune grass, the orchard's, meadow's and puddle lane's meadow grass. The puddle lane has what only one time of day shows (rain clouds and rain by day, the rainbow at sunset) in `byTime` in art.js, drawn on top of `far` and `mid` (`ART.backdrop`); the export does the same.

### Safe areas

Nothing a child needs to see may sit in these (all in stage units, scaled with the stage):

| Area | Rule |
|---|---|
| Text card | Bottom **134 units** (card min 128 high, 14 from the bottom; 24 from each side). Keep every friend's head, face and held thing **above y 680**; feet on the ground line at y 600 to 660. The card covers the grass tufts, which is fine. |
| Next arrow and speaker | Inside the card, drawn 72 units wide in a touch slot of at least 96 dp (56 dp on phones, never under 48). Nothing to tap may sit under them. |
| Lock | Only on Home (top right, 58 dp picture in a 96 dp circle). Not on a story scene, but keep the top-right 150 x 150 units free of important art anyway so it never fights the sun. |
| Phones | A phone held sideways shows the stage at 0.44 to 0.50 dp per unit (`docs/PHONES.md`): a face feature under about 12 units, or a prop under about 40 units, becomes unreadable. Eyes are 16 units or bigger. The stage is centred, so cut-outs may take the outer edge: keep the outer 60 units free of faces and props. |
| Free spot | In every setting leave one friend spot (the `right` one) with no prop within 150 units on most pages, so a story can put a new friend there. The sample shows it lit. |

## 3. Moving parts per friend

The code animates these groups (names are the exact `class` names in `art.js`). A friend drawing has `fbody` (everything), and inside it `head` when it has one; every part is a separate group that turns about the point given by `player.css`.

| Group | Where | Turns about (of its own box) | Used by |
|---|---|---|---|
| `fbody` | the whole body | (squash and hop is done on the wrapper) | all |
| `head` | head, face, ears on the head, tuft | 50% / 75% | all 7 |
| `wing-r` | Pip's near wing | 15% / 12% | Pip |
| `wing-l`, `wing-r` | Olive's wings | 85% / 12% and 15% / 12% | Olive |
| `ear-l`, `ear-r` | Bo's ears | 60% / 95% and 40% / 95% | Bo |
| `tail` | Luna's tail | 0% / 90% | Luna |
| `claw-l`, `claw-r` | Skip's claws | 85% / 90% and 15% / 90% | Skip |
| `flipper-l`, `flipper-r` | Finn's flippers (the `flap` move swings them like wings) | 85% / 12% and 15% / 12% | Finn |
| `feelers` | Gus's feelers, inside `head` | 50% / 100% | Gus |
| `arm-l`, `arm-r` | the two family elves (not listed, out of scope) | 85% / 8% and 15% / 8% | |
| Face sets inside `head` | `eo` eyes open, `eh` happy eyes (closed arcs), `es` sleepy eyes, `brow` worried brows | shown or hidden by pose | all |

Poses: `happy` (`eo`), `sleepy` (`es`), `worried` (`eo` and `brow`). The app also uses a petted face (`eh` only, "bliss") and blinks (`eo` squashed to 10% high).

**What the app does today.** The prototype moves the groups above. The Android/iOS app (`docs/APP_ARCHITECTURE.md` section on friend life) exports **one drawing per pose** and approximates part moves with whole-friend transforms. Final art (#1965 to #1968) must therefore deliver the parts as separate layers, and #1966 must teach the app to use them; until then the app keeps the approximations.

### Moves (`moves` in art.js)

| Move | What moves | Friends today |
|---|---|---|
| `waddle`, `wiggle` | whole friend rocks left and right | Pip (waddle), Tully (wiggle) |
| `flap` | `wing-l`/`wing-r` swing 40 degrees, 3 times, plus a hop | Pip, Olive |
| `bighop` | squash, tall jump (120 units), landing | Fern |
| `hop2` | two small hops | Bo |
| `bob` | small up-and-down | Tully |
| `roll` | rolls into a ball, a full turn, lands | Hazel |
| `headspin` | `head` turns 360 degrees, then `flap` | Olive |
| `howl` | `head` tips back 16 degrees for 1.1 s, then `wag` | Luna |
| `wag` | `tail` swings, a small rise | Luna |
| `hop` (default) | one hop | any friend with no other move |

A new friend needs at least two moves from this list (or a new one added in #1968), each needing only groups it has.

### Worn, held and laid things

- **Scarf (worn).** Drawn before the `head` group so the head covers its top edge (the turtle's head is drawn before its shell and the snail's neck is part of its head, so their scarves go on last; the app does the same). Band centre, width, angle and the hanging end, in the friend's own units (`NECKS` in `given.js`; the band height is 16):

| Friend | centre x, y | width | angle | end x, y |
|---|---|---|---|---|
| Pip | -14, -62 | 76 | 0 | 14, -52 |
| Fern | 0, -44 | 104 | 0 | 30, -38 |
| Tully | 60, -52 | 38 | 30 | 56, -38 |
| Olive | 0, -66 | 100 | 0 | 22, -58 |
| Bo | 0, -56 | 66 | 0 | 14, -46 |
| Hazel | -28, -48 | 42 | 85 | -34, -34 |
| Luna | 0, -76 | 70 | 0 | 16, -68 |
| Otto | -2, -80 | 76 | 0 | 16, -72 |
| Skip | 0, -45 | 92 | 0 | 22, -40 |
| Finn | 0, -80 | 76 | 0 | 20, -72 |
| Pebble | 0, -69 | 60 | 0 | 14, -62 |
| Dot | 0, -71 | 70 | 0 | 16, -63 |
| Nell | 0, -72 | 70 | 0 | 18, -64 |
| Maple | -8, -76 | 62 | 0 | 8, -68 |
| Clover | 0, -73 | 68 | 0 | 16, -65 |
| Ember | 0, -78 | 62 | 0 | 16, -70 |
| Gus | 47, -48 | 48 | 0 | 60, -42 |
| Bramble | 0, -80 | 84 | 0 | 22, -72 |
| Willow | 0, -76 | 44 | 0 | 10, -68 |

  Every new friend needs one such row: a clear neck line under the head, where a 16-unit band can sit.
- **Held gift (and any held prop: flower, lantern).** In front of the friend, drawn at **0.72** of the prop's size, anchored at the bottom centre. Keep the front of the body, between the feet and the chin, free of detail so the thing reads. A friend with no hands holds it against its belly.
- **Blanket (laid over).** Lies across the friend's feet at **0.70** of its size, in front of the legs, behind nothing. Feet and lower body must be simple shapes it can cover.
- Eaten food (apple, cookie, acorn, carrot) disappears; nothing is drawn.
- A given thing does not change when a friend is asleep or worried.

## 4. Kit list

Marks: **exists** = in `kit/kit.json` and `art.js` today (checked in this task). **drawn** = approved by Jacob (2026-12-24, names as listed), drawn in `art.js` and, since row #1968, in `kit/kit.json` 0.2 (`since: 0.2.0`); previews are `docs/design/style/new-friends.png`, `scene-cove-*.jpg`, `scene-burrow-night.jpg`, `scene-orchard-*.jpg`, `scene-meadow-day.jpg` and `scene-puddles-*.jpg`, made by `render_new.py`; `family.jpg` shows all 19 friends and 8 settings together. **proposed** = a name or idea for Jacob to approve; nothing is drawn yet. Sounds, pronouns and names of proposed entries are suggestions only.

### 4.1 Settings (8)

| # | Setting | Status | Times | Spots | Look |
|---|---|---|---|---|---|
| 1 | `pond` Sunny pond | exists | day, sunset | left, middle, right, water, tree | Meadow, big apple tree left, round pond, reeds |
| 2 | `forest` Quiet forest | exists | sunset, night | left, middle, right, tree | Tall trees, old oak with a hole, moss, log |
| 3 | `snowy-hill` Snowy hill | exists | day, night | left, middle, right, hilltop | Pines, little house with a lit window, sledding hill |
| 4 | `cove` Sandy cove | drawn (task 2403) | day, sunset | left, middle, right, water, rock | Beach, rock pool, driftwood, calm sea |
| 5 | `burrow` Cosy burrow | drawn (task 2403) | night (bedtime) | left, middle, right, bed | Indoors: round earth room, a lit lamp, quilt, shelf |
| 6 | `orchard` Berry orchard | drawn (task 2404) | day, sunset | left, middle, right, tree | Berry bushes, a ladder, a basket, autumn leaves |
| 7 | `meadow` Windy meadow | drawn (task 2404) | day | left, middle, right, hilltop | Tall grass, dandelions, a gentle breeze, a kite hill |
| 8 | `puddles` Rainy puddle lane | drawn (task 2405) | day (rain), sunset | left, middle, right, water | Soft rain, puddles to splash, a mossy wall, a rainbow at the end |

New settings still need these keys in `kit/kit.json`: `label`, `times`, `spots`, `notes`.

### 4.2 Friends (7 exist, 12 drawn; 19 in all, "about 20")

All friends are `packs: public`. Pronouns: she, he (the kit has no other value today). Poses for every friend: happy, sleepy, worried.

| # | Friend | Animal | Status | Sound | Pronoun | Can | Parts / moves | Avoid (known characters) |
|---|---|---|---|---|---|---|---|---|
| 1 | Pip | duckling | exists | Quack! | she | water | head, wing-r / waddle, flap | the yellow chicks and ducklings of well-known shows; no bow tie, no hat |
| 2 | Fern | frog | exists | Ribbit! | she | water | head / bighop | keep her round, with white eye-bulbs; no neck ruff, no banjo |
| 3 | Tully | turtle | exists | Blub-blub! | he | water | head / bob, wiggle | no sunglasses, no ninja bands |
| 4 | Olive | owl | exists | Hoo-hoo! | she | tree | head, wing-l, wing-r / headspin, flap | no glasses, no wizard hat, no snowy white owl |
| 5 | Bo | bunny | exists | Thump-thump! | he | | head, ear-l, ear-r / hop2 | no waistcoat, no carrot-chewing line, no blue jacket |
| 6 | Hazel | hedgehog | exists | Snuffle-snuffle! | she | | head / roll | no blue spikes, no sneakers, no apron |
| 7 | Luna | wolf pup | exists | Awoo! | she | | head, tail / howl, wag | no red hood, no big bad wolf look |
| 8 | Dot | ladybird | drawn (task 2404) | Bzz-zz! | she | | head, wing-l, wing-r (the two wing covers) / flap, hop | red with black spots is common: give her a round face and a pink belly; no striped hero costume |
| 9 | Pebble | mouse | drawn (task 2403) | Squeak-squeak! | she | | head, tail / hop, wiggle | no dress, no bow, no cheese-hole house; plain warm grey-brown |
| 10 | Otto | otter | drawn (task 2403) | Chirrup! | he | water | head, tail / wiggle, roll | no waistcoat, no river-bank picnic set; cream face, brown body |
| 11 | Ember | fox kit | drawn (task 2405) | Yip-yip! | she | | head, tail / wag, hop | no green hat or tunic, no sly smile, no white-tipped tail pair; soft orange, cream tail tip |
| 12 | Nell | robin | drawn (task 2404) | Tweet-tweedle! | she | tree | head, wing-l, wing-r / flap | no angry brows, no slingshot look; round, orange-red chest, cream belly |
| 13 | Clover | lamb | drawn (task 2404) | Baa-baa! | she | | head, ear-l, ear-r / hop2, wiggle | no clay-style wool, no big ears; pink nose, cream wool in cloud puffs |
| 14 | Bramble | bear cub | drawn (task 2405) | Grumble-rumble! | he | | head, ear-l, ear-r / roll, wiggle | no red shirt, hat or coat, no honey pot, no marmalade; berry-stained paws instead |
| 15 | Skip | crab | drawn (task 2403) | Click-clack! | he | water | head, claw-l, claw-r / wiggle, hop | no red grump, no singing; round, small, soft orange |
| 16 | Gus | snail | drawn (task 2405) | Sloosh-sloosh! | he | | head, feelers / bob, wiggle | no racer shell, no blue-grey slime look; spiral shell in warm purple |
| 17 | Finn | seal pup | drawn (task 2403) | Arf-arf! | he | water | head, flipper-l, flipper-r / roll, flap | no white-coat spots on a fluffy white pup like famous seal pups; plain grey-blue |
| 18 | Maple | squirrel | drawn (task 2404) | Chitter-chit! | she | tree | head, tail / wag, hop | no acorn-hat or ice-age mannerisms; red-brown, big curly tail |
| 19 | Willow | fawn | drawn (task 2405) | Snort-snort! | she | | head, ear-l, ear-r, tail / hop, wag | no white-spotted baby-deer look; plain tan with a cream belly |

Notes:
- The two family-only elves in the kit are not part of this list; they stay as they are.
- `claw-l`, `claw-r`, `flipper-l` and `flipper-r` have their `player.css` origins (task 2403). Dot's wing covers use `wing-l` and `wing-r`, so they need no new ones. `feelers` have theirs too (task 2405).
- The sounds and `can` lists are in `kit/kit.json`; `docs/design/voice/friends/` has voice D saying each name and sound, and story narration is rendered per story by the batch tool.
- Pronoun mix: 11 she and 8 he; even out when names are final.
- Checking "clear of known characters" is a design check by eye, not a legal one (UNVERIFIED: no trademark search was done). Re-check each friend when its first picture exists.

### 4.3 Props (21 exist, with the settings they fit)

Settings column uses the kit's current 3 settings. "New" is where it could also fit the proposed ones (all proposed).

| Prop | Status | Fits today | Could also fit (proposed) | Limits |
|---|---|---|---|---|
| apple | exists | pond | orchard | 5, draggable, food |
| stone | exists | pond | cove, puddles | 5 |
| lily-pad | exists | pond | puddles | 4 |
| flower | exists | pond, forest | meadow, orchard, puddles | 5, colourable, draggable |
| bush | exists | pond, forest | orchard, meadow | hiding place |
| log | exists | pond, forest | cove (driftwood), burrow | hiding place |
| leaf-pile | exists | forest | orchard, puddles | hiding place |
| mushroom | exists | forest | burrow, puddles | 5 |
| acorn | exists | forest, pond | orchard, burrow | 5, draggable, food |
| firefly | exists | forest, pond (sunset, night) | meadow, burrow | 5, air |
| star | exists | forest, pond, snowy-hill (sunset, night) | cove, meadow, burrow | 5, sky |
| lantern | exists | forest, snowy-hill | burrow, cove | draggable |
| blanket | exists | forest, pond, snowy-hill | all | colourable, draggable |
| snowman | exists | snowy-hill | | takes carrot and scarf |
| carrot | exists | snowy-hill, pond | burrow | 3, draggable, food |
| scarf | exists | snowy-hill | burrow, puddles | colourable, draggable, worn |
| gift | exists | snowy-hill | all | 3, colourable, draggable |
| sled | exists | snowy-hill | | |
| snow-pile | exists | snowy-hill | | hiding place |
| cookie | exists | snowy-hill, forest, pond | all | 5, draggable, food |
| bell | exists | snowy-hill | burrow | 5 |

Proposed new props (kind, settings): `shell` (cove, 5), `bucket` (cove, draggable), `driftwood-pile` (cove, hiding place), `kite` (meadow, colourable, draggable), `dandelion` (meadow, 5), `umbrella` (puddles, colourable, draggable), `puddle` (puddles, 4), `boots` (puddles, hiding place), `berry` (orchard, burrow, 5, food, draggable), `basket` (orchard, draggable), `lamp` (burrow, draggable), `quilt-bed` (burrow, hiding place). `shell` (62 x 52), `bucket` (84 x 92), `driftwood-pile` (188 x 92), `lamp` (84 x 112) and `quilt-bed` (232 x 116) are **drawn (task 2403)**; `berry` (52 x 52), `basket` (108 x 92), `kite` (112 x 138, resting on the ground with its reel: nothing floats without a holder) and `dandelion` (60 x 96) are **drawn (task 2404)**. `umbrella` (132 x 104, resting on its rim and handle), `puddle` (156 x 48, flat, no contact shadow) and `boots` (148 x 132) are **drawn (task 2405)**. `berry` is food and is in the food lists. Each has a `kit.json` entry with `settings`, `count_max` and flags, and a zone in each setting.

### 4.4 Sounds

Sounds today are the friend's `sound` word (in the table above) plus the app's effects (`pop`, `splash`, `sparkle`, `crunch`, `jingle`, `boing`, `purr`, rendered by `tools/sfx/render_sfx.py`). New friends need their word plus a voice clip. Proposed effects for the new props: `shell-clink`, `rain-patter`, `kite-whoosh`, `lamp-glow`. Mark all **proposed**.

## 5. Making a new setting (order of layers)

1. Sky gradient from the table above, sun or moon, 2 clouds (day).
2. `far` hills (lighter, thin edge, dy 3 shadow).
3. `mid` ground and the setting's big feature (dy 7 shadow).
4. Props in their zones.
5. Friends at the spots.
6. Front grass, two rows.
7. Light (warm glow), then paper grain.

Check the finished scene against the safe areas in section 2 before cutting.

## 6. Rules for a new friend

1. **Draw it in code**, as `OTTO` in `docs/design/style/render_friend.py`: viewBox `-100 -198 200 208`, feet at (0,0), about 25 plain shapes, no outlines, no gradients.
2. **Read as the animal at 100 px.** Put the animal's own marks first (an otter: long body, thick tail, wide cream muzzle).
3. **Palette:** one main, one light and one dark colour plus ink, not close to an existing friend's main colour.
4. **Parts from the start:** the groups of section 3 (`fbody`, `head`, and the ears, wings, arms or tail its moves use), each with 6 to 10 units hidden under its neighbour, so a turn shows no gap.
5. **Eyes, brows and cheeks** come from the helpers in `art.js` (`eyes`, `worried`, `cheek`), so every friend blinks and changes pose the same way. Sleepy and worried swap the face layers only.
6. **Neck and front:** a clear neck for the scarf (a row in the scarf table), a plain front for a held gift, and visible feet that a blanket can cover.
7. **Matching test:** stand the friend beside Pip and Fern in the sample scene and look at it at full size and at phone size.
8. **Known characters:** check it against the "avoid" line in section 4.2 when the first picture exists.

## 7. Re-sized art tasks

Sizes were L, M, L, M. With one style for everything they become:

| Order | Task | Was | Now | Why |
|---|---|---|---|---|
| 1 | #1965 Final art for the current kit | L | **S** | Polish is a render pass over drawings that exist (edge, shadows, grass, light); remaining work is splitting each friend into the part layers of section 3 and finishing the 3 settings. |
| 2 (with 3) | #1966 Put the final art into the app and the prototype | M | **M** | Unchanged: the app currently has one drawing per pose and bakes the art by `tools/art_export`; it needs part layers, the polish (filters or baked bitmaps) and new goldens. |
| 3 (with 2) | #1967 New art: 5 settings, about 12 friends | L | **M**, in 3 parts | Drawn in code from the kit list, each friend about 25 shapes with its parts ready. No GPU. |
| 4 | #1968 Extend the kit in the tools and app | M | **S** | After this guide the entries are a list: `kit.json`, validator, narration clips, new part origins in `player.css`. Not S if the app also needs new part moves. |

1966 and 1967 can run in parallel once 1965 fixes the parts and the look; 1968 waits for both. These are proposed sizes; the task database is not edited here.

## 8. Gaps

- The app has no per-part animation yet (section 3); until #1966 it keeps the whole-friend approximations.
- The polish is SVG filters in the render script. Whether the app can draw them live or needs baked bitmaps is not decided (UNVERIFIED), and it affects #1966's size.
- The held-gift position is described only as "in front, at 0.72"; exact offsets are in `player.js` and the app's scene code and were not copied here.
- All proposed names, sounds, settings and props need Jacob's OK. No trademark search was done.

## 9. Why drawn and not AI (2026-12-23)

Otto the otter was made both ways in the sample scene: `sample-otto-drawn.jpg` and `sample-otto-ai.jpg` (FLUX.2 [klein] 4B, seed 52, the only one of 6 tries that read as an otter). The AI one has other eyes and another face, and would still have to be cut into parts and partly redrawn. Jacob chose drawing (2026-12-23).

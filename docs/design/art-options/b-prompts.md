# Option B: prompts for the render (task 1963)

Status: **render pending**. The planning run had no GPU, so nothing here has been drawn yet. agent07 renders these on gpu:agent07 (reserve it first) and drops the results next to this file as the `b-*.png` files listed at the bottom. The model choice and its licence check are on the comparison page (`index.html`, section B).

Settings that go with every render: 1180×820 for the scene, 1024×1024 for a character. Fixed seed per character (write the seed in the file name). Four candidates per prompt, keep the best one. No upscaling tricks that add detail. Keep the raw output beside the cleaned one so we can show what the clean-up changed.

## One style line (put it at the start of every prompt)

> flat vector children's picture-book illustration, paper cut-out layers with a thin white paper edge, soft solid colours, no outlines, no textures, gentle shadow under each shape, friendly rounded shapes, simple, cute, calm, for a 4-year-old

## Negative prompt (models that take one)

> photo, realistic, 3d render, text, letters, watermark, signature, logo, frame, border, scary, sharp teeth, dark, messy, noise, extra legs, extra eyes, blurry, gradient mesh, busy background, human

## The pond scene (no friends in it, so the friends can be placed and animated separately)

> {style line}. A sunny meadow seen from the front. A big round apple tree on the left with two red apples. A round blue pond in the middle with three green lily pads and two grey flat stones. Tall green reeds with brown cattails on the right edge. Soft rolling green hills behind, a few tiny round trees on the far hill. A bright pale-blue sky with two white clouds and a smiling yellow sun in the upper right. Empty grass in the front. No animals, no people, no text.

Also render the layers on their own, each on a plain white background so they can be cut out: (1) sky with sun and clouds, (2) far hills, (3) meadow with pond, (4) apple tree with its trunk, (5) reeds.

## Pip, the duckling, in three poses

Pip is a small round yellow duckling, a lighter yellow belly patch, an orange beak and orange feet, one small tuft on the head, a darker yellow wing, pink cheeks, a big dark round eye with a white highlight. Seen from the side, facing right, whole body, feet touching the ground. Plain white background, nothing else in the picture.

Use the same seed, the same character reference image (the first accepted render, or the approved sketch) and the same style line for all three, and change only the sentence in bold.

1. **happy**: {style line}. {Pip description}. **Pip is standing, eyes wide open, a small happy smile, head up.**
2. **sleepy**: {style line}. {Pip description}. **Pip is standing, both eyes closed in two soft curves, a tiny relaxed smile, head slightly lowered.**
3. **worried**: {style line}. {Pip description}. **Pip is standing, eyes wide open, eyebrows raised and tilted up in the middle, mouth small and straight, head slightly pulled back.**

Why the eyes are described this way: the app already swaps the eyes and brows as separate parts (open, closed, brows). For the animated version Pip needs to be cut into separate layers (head, eye open, eye closed, beak, wing, body, feet). Ask the model for the whole bird first, then cut the parts out by hand in the clean-up, and redraw the eyes and brows as simple vector shapes. Do not ask the model to draw the parts apart.

## Pip and Fern together (the finished page, for the side-by-side)

> {style line}. A sunny meadow: a big round apple tree on the left, a round blue pond in the middle with lily pads and stones, tall reeds on the right. A small round yellow duckling stands on the grass at the left of the pond, facing right, happy. A round green frog with big eyes sits on a lily pad in the pond, happy. A smiling yellow sun in the upper right.

This one is only here to show how the model does with two characters in one picture. The real pages are built from the separate pieces above, as option A is.

## Files to produce (the page picks these up)

| File | What |
|---|---|
| `b-pond-raw.png` | the scene, straight from the model |
| `b-pond-clean.png` | the scene after clean-up |
| `b-pip-happy.png`, `b-pip-sleepy.png`, `b-pip-worried.png` | the three poses of Pip, cleaned, on a transparent background |
| `b-pip-raw-strip.png` | the same three, straight from the model, side by side |
| `b-page.png` | Pip and Fern on the pond page, built from the pieces |
| `b-notes.md` | model and version, seed, steps, time per image, VRAM used, what the clean-up did, how many tries were thrown away |

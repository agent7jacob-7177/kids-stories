# Story player prototype (task 1302)

This is a clickable tablet prototype that plays the three sample stories (`stories/samples/edited/`) inside their scenes. It shows each story in all three looks so a look can be picked. The whole prototype is one self-contained HTML file: `prototype/dist/player.html`.

| File | What it shows |
|---|---|
| `board_pages.jpg` | 12 screens: home, the help moments (count, choose, find, drag, colour, tap), a bedtime page at night, the family pack, the end screen |
| `board_looks.jpg` | The same day page and night page in Paper pop-up, Soft flat and Watercolour |
| `demo_pip.mp4` | *Pip and the Big Pond*, played start to end in the Paper pop-up look (help moments done automatically, sound off) |
| `demo_bo.mp4` | *Goodnight, Bo*, played start to end in the Watercolour look (it replaced the family story's demo in task 1984) |

## Using the player
The bar at the top switches the **Look** (Paper pop-up, Soft flat or Watercolour), the **Text** (the edited story or Qwen's raw draft) and **Sound**. Sound plays the browser's own voice and simple effects, as stand-ins for the real narrator. Tap the glowing spot or the hand to do each page's help moment, and the arrow to turn the page.

The plain URL opens the home screen. Tap the gift for today's story, or a book on the shelf. These URL parameters are accepted:
- `look=paper|flat|water` and `text=edited|draft` set the switches.
- `demo=<id>&choices=1,0` plays a story by itself; add `speed=` or `mute=1` as needed.
- `shot=1&story=<id>&page=<page id>` or `shot=1&screen=home|end|friends` shows one page as a still, with no animation (used for screenshots).

To try it on another device, serve the folder on the LAN: `python3 -m http.server 8790 --bind 10.131.1.40 --directory prototype/dist`, then open `http://10.131.1.40:8790/player.html`.

## Limits
- **The art is a stand-in drawn in code** (SVG shapes), so the looks can be compared on the same scenes. The three looks are different treatments of that one set of drawings. Who makes the final art is still undecided: AI-drawn, art packs or an illustrator.
- Scenes can only place a friend on the kit's spots (left, middle, right, water, tree, hidden). For example, "Pip made it across" is told in the text, not shown by moving Pip to the far bank.

## Rebuild
```
python3 prototype/build.py                     # -> prototype/dist/player.html (uses edited/ stories when present)
uv run --with playwright --with pillow python prototype/render.py all OUT_DIR   # shots, boards, smoke test, videos
```
`render.py smoke` plays all 12 paths (4 per story) with the help moments done automatically at high speed. It fails if any path doesn't reach "The End" or the page logs an error.

"""Preview sheets for the new friends and settings (tasks 2403 to 2405, row #1967), drawn but not in kit/kit.json yet.

usage: python3 docs/design/style/render_new.py [--check DIR]     (needs playwright + chromium + pillow)
Writes next to this script:
  new-friends.png          Pip and Fern beside the new friends, happy, sleepy and worried
  scene-cove-day.jpg  scene-cove-sunset.jpg  scene-burrow-night.jpg
  scene-orchard-day.jpg  scene-orchard-sunset.jpg  scene-meadow-day.jpg
  scene-puddles-day.jpg  scene-puddles-sunset.jpg   (1770 x 1230), each with its props and two friends
  family.jpg               all 19 public friends and all 8 settings on one sheet
--check DIR also writes, for looking at only: every picture at phone size (0.45 of the stage) and turns.png, every
moving part of the new friends turned 15 degrees each way about its player.css point.
Uses the scene code of render_kit.py and prototype/src/art.js as they are.
"""
import importlib.util
import pathlib
import sys

from PIL import Image
from playwright.sync_api import sync_playwright

HERE = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("render_kit", HERE / "render_kit.py")
rk = importlib.util.module_from_spec(spec); spec.loader.exec_module(rk)

FRIENDS = ["pip", "fern", "otto", "skip", "finn", "pebble", "dot", "nell", "maple", "clover", "ember", "gus", "bramble", "willow"]
ALL_FRIENDS = rk.PUBLIC_FRIENDS + FRIENDS[2:]   # the 7 of the kit, then the new ones
PARTS = ["head", "tail", "claw-l", "claw-r", "flipper-l", "flipper-r", "wing-l", "wing-r", "ear-l", "ear-r", "feelers"]

SCENES = {
    "cove-day": dict(setting="cove", time="day",
        props=[["driftwood-pile", 500, 606], ["bucket", 830, 640], ["shell", 490, 656], ["shell", 290, 660]],
        friends=[["skip", "happy", 180, 500, {}], ["finn", "happy", 660, 650, {}]]),
    "cove-sunset": dict(setting="cove", time="sunset",
        props=[["bucket", 100, 640], ["driftwood-pile", 500, 606], ["shell", 720, 660], ["shell", 960, 660], ["star", 380, 290], ["lantern", 830, 622]],
        friends=[["otto", "happy", 290, 640, {}], ["finn", "sleepy", 716, 562, {"water": True}]]),
    "burrow-night": dict(setting="burrow", time="night",
        props=[["quilt-bed", 190, 608], ["lamp", 735, 606]],
        friends=[["pebble", "sleepy", 200, 550, {}], ["otto", "happy", 560, 648, {}]]),
    "orchard-day": dict(setting="orchard", time="day",
        props=[["apple", 90, 236], ["apple", 178, 176], ["apple", 278, 212], ["basket", 796, 624], ["berry", 530, 664], ["berry", 1134, 660]],
        friends=[["maple", "happy", 298, 368, {"tree": True}], ["clover", "happy", 652, 646, {}]]),
    "orchard-sunset": dict(setting="orchard", time="sunset",
        props=[["apple", 144, 292], ["apple", 232, 140], ["basket", 526, 620], ["berry", 790, 662], ["berry", 1134, 660]],
        friends=[["nell", "sleepy", 298, 368, {"tree": True}], ["maple", "happy", 652, 646, {}]]),
    "meadow-day": dict(setting="meadow", time="day",
        props=[["kite", 776, 622], ["dandelion", 482, 640], ["dandelion", 150, 660], ["dandelion", 1134, 662]],
        friends=[["nell", "happy", 180, 446, {"tree": True}], ["dot", "happy", 340, 636, {}], ["clover", "worried", 620, 646, {}]]),
    "puddles-day": dict(setting="puddles", time="day",
        props=[["boots", 130, 620], ["puddle", 770, 668], ["umbrella", 1096, 630, "red"]],
        friends=[["ember", "happy", 340, 636, {}], ["gus", "happy", 560, 646, {}]]),
    "puddles-sunset": dict(setting="puddles", time="sunset",
        props=[["umbrella", 130, 624, "blue"], ["puddle", 452, 668], ["puddle", 770, 668], ["boots", 1062, 624]],
        friends=[["bramble", "happy", 320, 640, {}], ["willow", "happy", 590, 646, {}]]),
}
# The quilt-bed is drawn under the friend on the 'bed' spot. Finn in the rock pool is cut at the water line, as in the app.
EXTRA_CSS = """
.friend.in-water .flook{clip-path:inset(-80% -50% 15% -50%)}
.friend.in-water::after{content:'';position:absolute;left:8%;right:8%;bottom:8%;height:22px;border-radius:50%;border:5px solid rgba(255,255,255,.75)}
.friend.in-water .shadow{display:none}
"""
EXTRA_JS = r"""
const mountBase = mount;
mount = (spec) => {
  mountBase(spec);
  const els = document.querySelectorAll('#stage .friends .friend');
  spec.friends.forEach(([, , , , o = {}], i) => { if (o.water) els[i].classList.add('in-water'); });
};
function newSheet(ids) {
  const root = document.getElementById('root'); root.innerHTML = '';
  const sh = D('', ''); sh.id = 'sheet'; sh.style.width = '1340px'; root.append(sh);
  sh.append(D('', '<h1>New friends</h1><p class="note">Beside Pip and Fern: happy, sleepy, worried.</p>'));
  const g = D('grid'); for (const id of ids) for (const p of ['happy', 'sleepy', 'worried']) g.append(cellFriend(id, p)); sh.append(g);
}
function family(ids, scenes) {
  const root = document.getElementById('root'); root.innerHTML = '';
  const sh = D('', ''); sh.id = 'sheet'; root.append(sh);
  sh.append(D('', `<h1>One family: ${ids.length} friends, ${scenes.length} settings</h1>`));
  const g = D('grid'); for (const id of ids) g.append(cellFriend(id, 'happy')); sh.append(g);
  sh.append(D('', '<h2>Settings</h2>'));
  const gs = D('grid');
  for (const sc of scenes) {
    const c = D('cell st'), t = D('thumb'), st = stageHTML({ ...sc, id: 'x' });
    st.querySelectorAll('.friends .friend').forEach((el, i) => { if ((sc.friends[i][4] || {}).water) el.classList.add('in-water'); });
    t.append(st); c.append(t); c.append(D('lab', `${sc.setting} · ${sc.time}`)); gs.append(c);
  }
  sh.append(gs);
}
function turns(ids, parts) {
  const root = document.getElementById('root'); root.innerHTML = '';
  const sh = D('', ''); sh.id = 'sheet'; root.append(sh);
  const g = D('grid'); sh.append(g);
  for (const id of ids) for (const part of parts) for (const deg of [-15, 15]) {
    const c = cellFriend(id, 'happy'), el = c.querySelector('.fbody .' + part);
    if (!el) continue;
    el.style.transformBox = 'fill-box'; el.style.transform = `rotate(${deg}deg)`;
    el.style.transformOrigin = ORIGINS[part];
    c.querySelector('.lab').textContent = `${id} ${part} ${deg}`; g.append(c);
  }
}
"""


def main():
    check = pathlib.Path(sys.argv[sys.argv.index("--check") + 1]) if "--check" in sys.argv else None
    css = (rk.ROOT / "prototype/src/player.css").read_text()
    origins = {p: css.split(f".friend .{p}{{transform-origin:")[1].split("}")[0] for p in PARTS}
    html = rk.page().replace("</style>", EXTRA_CSS + "</style>", 1) + f"<script>const ORIGINS = {origins};{EXTRA_JS}</script>"
    errs = []
    with sync_playwright() as p:
        b = p.chromium.launch()
        f = HERE / ".tmp_new.html"
        f.write_text(html)

        def shot(call, arg, sel, out, scale=1, w=rk.W, h=rk.H):
            pg = b.new_page(viewport={"width": w, "height": h}, device_scale_factor=scale)
            pg.on("pageerror", lambda e: errs.append(str(e)))
            pg.goto(f.as_uri())
            pg.evaluate(call, arg)
            pg.wait_for_timeout(500)
            tmp = HERE / ".tmp_new.png"
            pg.locator(sel).screenshot(path=str(tmp))
            im = Image.open(tmp).convert("RGB")
            im.save(out, quality=88) if out.suffix == ".jpg" else im.save(out, optimize=True)
            tmp.unlink()
            pg.close()

        shot("ids => newSheet(ids)", FRIENDS, "#sheet", HERE / "new-friends.png", w=1340, h=900)
        for name, sc in SCENES.items():
            shot("s => mount(s)", sc, "#stage", HERE / f"scene-{name}.jpg", scale=1.5)
        family = {**rk.SCENES, **SCENES}
        family = [family[n] for n in ("pond-day", "forest-night", "snowy-hill-day", "cove-day", "burrow-night",
                                      "orchard-day", "meadow-day", "puddles-day")]
        shot("a => family(a[0], a[1])", [ALL_FRIENDS, family], "#sheet", HERE / "family.jpg", w=1960, h=1000)
        if check:
            check.mkdir(parents=True, exist_ok=True)
            shot("ids => newSheet(ids)", FRIENDS, "#sheet", check / "friends-phone.png", scale=0.45, w=1340, h=900)
            for name, sc in SCENES.items():
                shot("s => mount(s)", sc, "#stage", check / f"{name}-phone.png", scale=0.45)
            shot("a => family(a[0], a[1])", [ALL_FRIENDS, family], "#sheet", check / "family-phone.png", scale=0.45, w=1960, h=1000)
            shot("a => turns(a[0], a[1])", [FRIENDS[2:], PARTS], "#sheet", check / "turns.png", w=1960, h=1000)
        b.close()
        f.unlink()
    if errs:
        raise SystemExit("page errors: " + "; ".join(errs))


if __name__ == "__main__":
    main()

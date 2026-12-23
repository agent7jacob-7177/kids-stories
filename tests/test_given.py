"""Given things (task 2190) in the prototype: prototype/src/given.js must follow the same rule as the app's
GivenRules (shared/.../engine/GivenThings.kt, docs/STORY_FORMAT.md "Given things"), and must never take away
something a help moment needs. Needs node; skipped without it."""
import json
import shutil
import subprocess
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parent.parent
GIVEN_JS = ROOT / "prototype" / "src" / "given.js"
DIRS = [ROOT / "stories" / "samples" / "edited", ROOT / "stories" / "batches" / "pilot" / "edited",
        ROOT / "stories" / "batches" / "trial" / "edited"]

pytestmark = pytest.mark.skipif(shutil.which("node") is None, reason="node is not installed")

RUNNER = r"""
const fs = require('fs');
const src = fs.readFileSync(process.argv[1], 'utf8');
const GIVEN = new Function(src + '; return GIVEN;')();
const kit = JSON.parse(fs.readFileSync(process.argv[2], 'utf8'));
const story = JSON.parse(fs.readFileSync(process.argv[3], 'utf8'));
const nameOf = id => kit.friends[id].name;
const by = Object.fromEntries(story.pages.map(p => [p.id, p]));
const out = { problems: [], states: {} };
function walks(id, seen, acc) {
  const p = by[id]; if (!p || seen.includes(id)) return;
  const now = [...seen, id];
  if (p.help.type === 'choose') p.help.options.forEach(o => walks(o.next, now, acc));
  else if (p.end || !p.next) acc.push(now); else walks(p.next, now, acc);
}
const all = []; walks(story.start, [], all);
for (const pick of [0, -1]) for (const ids of all) {
  const trail = [];
  for (const id of ids) {
    const p = by[id], h = p.help;
    const g = GIVEN.stateFor(story, trail, p, nameOf);
    out.states[ids.join('>') + '@' + id + '#' + pick] = g;
    const left = kind => (p.scene.props || []).filter(x => x.kind === kind).reduce((n, x) => n + Math.max(1, x.count || 1), 0);
    const groundLeft = kind => Math.min(left(kind), g.limits[kind] ?? Infinity);
    const friends = new Set((p.scene.friends || []).map(f => f.who));
    const has = k => friends.has(k) || groundLeft(k) > 0;
    const need = h.type === 'tap' || h.type === 'rub' || h.type === 'say' ? [h.target] : h.type === 'color' ? [h.target]
      : h.type === 'drag' ? [h.item, h.to] : [];
    for (const k of need) if (!has(k)) out.problems.push(`${story.id} ${ids.join('>')} at ${id}: ${k} missing`);
    if (h.type === 'count' && groundLeft(h.kind) < h.n) out.problems.push(`${story.id} at ${id}: count ${h.kind}`);
    trail.push({ id, color: h.type === 'color' ? (pick === 0 ? h.options[0] : h.options[h.options.length - 1]) : null });
  }
}
console.log(JSON.stringify(out));
"""


def run(story: Path) -> dict:
    res = subprocess.run(["node", "-e", RUNNER, str(GIVEN_JS), str(ROOT / "kit" / "kit.json"), str(story)],
                         capture_output=True, text=True, check=True)
    return json.loads(res.stdout)


def stories():
    return sorted(f for d in DIRS for f in d.glob("*.json"))


def test_no_help_moment_loses_what_it_needs():
    assert len(stories()) >= 15
    problems = [p for f in stories() for p in run(f)["problems"]]
    assert problems == []


def test_a_scarf_dragged_to_bo_stays_on_bo():
    states = run(ROOT / "stories/batches/pilot/edited/bo-a-helping-paw.json")["states"]
    after = states["p1>p2>p3>p4a>p5>p6>p7>p8>p9a@p9a#0"]
    held = {(t["kind"], t["holder"], t["look"]) for t in after["things"]}
    assert ("scarf", "bo", "worn") in held and ("gift", "bo", "held") in held
    assert after["limits"]["scarf"] == 0
    # the fork that never gave the gift does not have it
    other = states["p1>p2>p3>p4a>p5>p6>p7>p8>p9b@p9b#0"]
    assert ("gift", "bo", "held") in {(t["kind"], t["holder"], t["look"]) for t in other["things"]}


def test_scarf_colour_goes_to_the_friend_in_the_prompt():
    states = run(ROOT / "stories/batches/pilot/edited/fern-warm-and-cozy.json")["states"]
    first = states["p1>p2>p3>p4a>p5>p6>p7a@p7a#0"]["things"]
    last = states["p1>p2>p3>p4a>p5>p6>p7a@p7a#-1"]["things"]
    assert [(t["kind"], t["holder"], t["color"]) for t in first] == [("scarf", "fern", "red")]
    assert [(t["kind"], t["holder"], t["color"]) for t in last] == [("scarf", "fern", "green")]


def test_a_thing_given_to_a_place_stays_there():
    states = run(ROOT / "stories/batches/pilot/edited/tully-surprise.json")["states"]
    key = next(k for k in states if k.endswith("@p5a#0"))
    assert {(t["kind"], t["holder"], t["look"]) for t in states[key]["things"]} == {("acorn", "blanket", "stays")}


def test_review_page_draws_the_given_state_of_the_shortest_path():
    js = (ROOT / "prototype" / "review" / "review.js").read_text()
    assert "GIVEN.trailTo(story, p.id)" in js and "GIVEN.stateFor" in js
    assert "/*GIVEN*/" in (ROOT / "prototype" / "review" / "review.html").read_text()

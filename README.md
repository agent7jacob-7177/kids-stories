# Kids Stories (working title: Pop-Up Pals)

An interactive picture-book app for children aged 4-6 (Android + iPad). A new story every day:
each page is a layered scene with animals the child can touch, the story text stays in front and is
read aloud, and every page asks the child to help (tap, find, count, rub, drag, pick a colour, choose
a friend). Two choices per story change what happens.

**Status:** concept phase. Nothing is shipped. Tracking: agent_tasks project `kids-stories`.

| Path | What |
|---|---|
| `docs/CONCEPT.md` | The agreed concept and open decisions |
| `docs/STORY_FORMAT.md` | Story-as-data contract (v0.1) |
| `kit/kit.json` | The art kit: settings, props, friends, help types |
| `tools/validate_story.py` | Story checker (stdlib) |
| `tools/draft_story.py` | Drafts a story with the local model and repairs it until the checker passes |
| `tools/briefs/` | Story briefs for the drafter |
| `stories/samples/` | Sample stories (with drafting logs) |
| `prototype/` | Clickable story player prototype (HTML) |

```
python3 -m pytest -q tests
python3 tools/validate_story.py stories/samples/*.json
```

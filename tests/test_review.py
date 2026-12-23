import json
import sys
import threading
import urllib.error
import urllib.request
from http.server import ThreadingHTTPServer
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import review_server  # noqa: E402
import review_store as rs  # noqa: E402

STORIES = ROOT / "stories" / "samples" / "edited"


@pytest.fixture
def story_dir(tmp_path):
    d = tmp_path / "stories"
    d.mkdir()
    for f in STORIES.glob("*.json"):
        (d / f.name).write_text(f.read_text())
    return d


@pytest.fixture
def server(story_dir, tmp_path):
    batch = review_server.Batch(story_dir, "t", tmp_path / "dec")
    srv = ThreadingHTTPServer(("127.0.0.1", 0), review_server.make_handler(batch))
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    yield f"http://127.0.0.1:{srv.server_address[1]}", batch
    srv.shutdown()


def post(url, body):
    req = urllib.request.Request(url + "/api/decision", json.dumps(body).encode(), {"Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req) as r:
            return r.status, json.load(r)
    except urllib.error.HTTPError as e:
        return e.code, json.load(e)


def get(url, path):
    with urllib.request.urlopen(url + path) as r:
        return r.status, r.read().decode()


def test_all_three_stories_listed(server):
    url, _ = server
    stories = json.loads(get(url, "/api/batch")[1])["stories"]
    assert [s["id"] for s in stories] == ["goodnight-bo", "pips-big-paddle", "the-snowy-surprise"]
    assert all(s["status"] == "unreviewed" and s["errors"] == [] for s in stories)


def test_approve_flag_and_restart(server, story_dir, tmp_path):
    url, _ = server
    sha = rs.sha256_file(story_dir / "goodnight-bo.json")
    assert post(url, {"story": "goodnight-bo", "sha256": sha, "decision": "approved"})[0] == 200
    sha2 = rs.sha256_file(story_dir / "pips-big-paddle.json")
    assert post(url, {"story": "pips-big-paddle", "sha256": sha2, "decision": "flagged", "notes": []})[0] == 400
    code, r = post(url, {"story": "pips-big-paddle", "sha256": sha2, "decision": "flagged",
                         "notes": [{"page": "p1", "note": " too  long\n"}], "by": "x"})
    assert code == 200 and r["saved"]["notes"] == [{"page": "p1", "note": "too long"}]
    # a new Batch object (a restart) sees the same decisions
    again = review_server.Batch(story_dir, "t", tmp_path / "dec").snapshot()
    assert {s["id"]: s["status"] for s in again["stories"]} == {
        "goodnight-bo": "approved", "pips-big-paddle": "flagged", "the-snowy-surprise": "unreviewed"}
    doc = json.loads((tmp_path / "dec" / "t.json").read_text())
    assert doc["format"] == rs.FORMAT and set(doc["decisions"]) == {"goodnight-bo", "pips-big-paddle"}


def test_edited_story_needs_new_review(server, story_dir):
    url, batch = server
    f = story_dir / "goodnight-bo.json"
    sha = rs.sha256_file(f)
    post(url, {"story": "goodnight-bo", "sha256": sha, "decision": "approved"})
    assert rs.approved_stories(rs.load(batch.file), [f]) == [f]
    f.write_text(f.read_text().replace("Bo the bunny", "Bo the rabbit"))
    assert rs.approved_stories(rs.load(batch.file), [f]) == []
    assert {s["id"]: s["status"] for s in batch.snapshot()["stories"]}["goodnight-bo"] == "stale"
    assert post(url, {"story": "goodnight-bo", "sha256": sha, "decision": "approved"})[0] == 409


def test_bad_requests(server, story_dir):
    url, _ = server
    sha = rs.sha256_file(story_dir / "goodnight-bo.json")
    assert post(url, {"story": "nope", "sha256": sha, "decision": "approved"})[0] == 404
    assert post(url, {"story": "goodnight-bo", "sha256": sha, "decision": "maybe"})[0] == 400
    assert post(url, {"story": "goodnight-bo", "sha256": sha, "decision": "flagged",
                      "notes": [{"page": "zz", "note": "x"}]})[0] == 400


def test_pages_and_play(server):
    url, _ = server
    assert "Story review" in get(url, "/")[1]
    html = get(url, "/play/goodnight-bo")[1]
    assert "KS.startStory" in html
    with pytest.raises(urllib.error.HTTPError):
        get(url, "/play/..%2Fx")


def test_lan_only():
    assert review_server.is_lan("127.0.0.1") and review_server.is_lan("192.168.1.5") and review_server.is_lan("::1")
    assert not review_server.is_lan("8.8.8.8") and not review_server.is_lan("2001:4860:4860::8888")
    for bad in ("0.0.0.0", "8.8.8.8"):
        with pytest.raises(SystemExit):
            review_server.main(["--bind", bad])

"""Pack builder, publisher and verifier (task 1957). Temporary folders and local git repos only."""
import functools
import hashlib
import http.server
import json
import os
import shutil
import subprocess
import sys
import threading
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import build_pack  # noqa: E402
import publish_pack  # noqa: E402
import review_store  # noqa: E402
import verify_published  # noqa: E402
from build_pack import BuildError, build, order_new  # noqa: E402
from check_pack import bundled_ids_from, check_pack  # noqa: E402
from validate_story import load_kit  # noqa: E402

TRIAL = ROOT / "stories" / "batches" / "trial" / "edited"
T0, T1, T2 = "2027-01-01T00:00:00Z", "2027-01-02T00:00:00Z", "2027-01-03T00:00:00Z"


def make_batch(tmp, name, stories, approve=True, mutate=None):
    """stories: {new_id: trial story file stem}. Returns (edited_dir, decisions_file)."""
    ed = tmp / name / "edited"
    ed.mkdir(parents=True)
    dec = tmp / name / "review.json"
    for sid, base in stories.items():
        s = json.loads((TRIAL / f"{base}.json").read_text())
        s["id"], s["title"] = sid, sid.replace("-", " ").title()[:40]
        if mutate:
            mutate(sid, s)
        f = ed / f"{sid}.json"
        f.write_text(json.dumps(s, indent=1) + "\n")
        if approve:
            sha = review_store.sha256_file(f)
            review_store.save(dec, {"story": sid, "sha256": sha, "decision": "approved"}, s, sha)
    return ed, dec


def tree(root):
    return {str(p.relative_to(root)): p.read_bytes() for p in sorted(Path(root).rglob("*")) if p.is_file()}


def index(pack):
    return json.loads((Path(pack) / "index.json").read_text())


def ids(pack):
    return [e["id"] for e in index(pack)["stories"]]


@pytest.fixture
def b1(tmp_path):
    return make_batch(tmp_path, "b1", {"luna-one": "luna-little-band", "hazel-two": "hazel-sleepover"})


def first_pack(tmp_path, b1, **kw):
    out = tmp_path / "p1"
    build([b1], "none", out, now=T0, **kw)
    return out


# ---- build ------------------------------------------------------------------------------------

def test_first_build(tmp_path, b1):
    out = first_pack(tmp_path, b1)
    idx = index(out)
    assert idx["pack_version"] == 1 and idx["min_app_version"] == "0.1.0" and idx["generated_at"] == T0
    assert ids(out)[:2] == ["goodnight-bo", "pips-big-paddle"]  # the two bundled stories first
    assert sorted(ids(out)[2:]) == ["hazel-two", "luna-one"]
    assert check_pack(out, bundled_ids_from(ROOT / "stories/samples/edited"))[0] == []
    assert not [p for p in tmp_path.iterdir() if p.name.startswith(".build-")]


def test_no_fixture_content(tmp_path, b1):
    out = first_pack(tmp_path, b1)
    assert not any("stepping-stones" in k or "big-splash" in k for k in tree(out))
    assert "fixtures" not in Path(build_pack.__file__).read_text().replace("Never reads tests/fixtures.", "")


def test_rerun_is_byte_identical(tmp_path, b1):
    p1 = first_pack(tmp_path, b1)
    p2 = tmp_path / "p2"
    build([b1], p1, p2, now=T2)  # a later time must not matter
    assert tree(p2) == tree(p1)
    assert index(p2)["pack_version"] == 1 and index(p2)["generated_at"] == T0


def test_rerun_from_scratch_is_identical(tmp_path, b1):
    p1 = first_pack(tmp_path, b1)
    p2 = tmp_path / "again"
    build([b1], "none", p2, now=T0)
    assert tree(p2) == tree(p1)


def test_change_bumps_version_and_appends(tmp_path, b1):
    p1 = first_pack(tmp_path, b1)
    b2 = make_batch(tmp_path, "b2", {"aaa-first-alphabetically": "luna-little-band"})
    p2 = tmp_path / "p2"
    build([b1, b2], p1, p2, now=T1)
    assert index(p2)["pack_version"] == 2 and index(p2)["generated_at"] == T1
    assert ids(p2)[:len(ids(p1))] == ids(p1)  # nothing moved
    assert ids(p2)[-1] == "aaa-first-alphabetically"  # appended, not sorted by id
    for k, v in tree(p1).items():
        if k != "index.json":
            assert tree(p2)[k] == v


def test_edited_story_keeps_position_and_written_bytes_are_hashed(tmp_path, b1):
    p1 = first_pack(tmp_path, b1)
    ed, dec = b1
    f = ed / "luna-one.json"
    s = json.loads(f.read_text())
    s["pages"][0]["text"] += " Extra words here."
    f.write_text(json.dumps(s, indent=1) + "\n")
    sha = review_store.sha256_file(f)
    review_store.save(dec, {"story": "luna-one", "sha256": sha, "decision": "approved"}, s, sha)
    p2 = tmp_path / "p2"
    build([b1], p1, p2, now=T1)
    assert ids(p2) == ids(p1)
    e = next(x for x in index(p2)["stories"] if x["id"] == "luna-one")
    written = (p2 / e["story"]["path"]).read_bytes()
    assert written == f.read_bytes()
    assert hashlib.sha256(written).hexdigest() == e["story"]["sha256"] and len(written) == e["story"]["bytes"]
    assert index(p2)["pack_version"] == 2


def test_stale_approval_is_left_out(tmp_path, b1):
    ed, dec = b1
    f = ed / "luna-one.json"
    f.write_text(f.read_text().replace("Luna", "Lunaa", 1))  # edited after approval
    out = first_pack(tmp_path, b1)
    assert "luna-one" not in ids(out) and "hazel-two" in ids(out)


# ---- refusals ---------------------------------------------------------------------------------

def refused(tmp_path, batches, previous="none", **kw):
    out = tmp_path / "out"
    with pytest.raises(BuildError) as ex:
        build(batches, previous, out, now=T0, **kw)
    assert not out.exists()  # nothing reaches the final place
    assert not [p for p in tmp_path.iterdir() if p.name.startswith(".build-")]
    return str(ex.value)


def test_refuses_family_story(tmp_path):
    b = make_batch(tmp_path, "f", {"fam": "luna-little-band"}, mutate=lambda i, s: s.update(pack="family"))
    assert "family" in refused(tmp_path, [b])


def test_refuses_child_placeholder(tmp_path):
    def m(i, s):
        s["pages"][0]["text"] += " Hello {child}."
    assert "{child}" in refused(tmp_path, [make_batch(tmp_path, "c", {"kid": "luna-little-band"}, mutate=m)])


@pytest.mark.parametrize("name", ["Matt", "Misha", "misha"])
def test_refuses_private_friend(tmp_path, name):
    def m(i, s):
        s["pages"][0]["text"] += f" {name} waved."
    assert "family-only" in refused(tmp_path, [make_batch(tmp_path, "m", {"priv": "luna-little-band"}, mutate=m)])


def test_refuses_private_friend_in_cast(tmp_path):
    b = make_batch(tmp_path, "m", {"priv": "luna-little-band"}, mutate=lambda i, s: s["cast"].append("matt"))
    assert "family-only" in refused(tmp_path, [b])


def test_flagged_and_unreviewed_are_left_out(tmp_path):
    ed, dec = make_batch(tmp_path, "x", {"ok-one": "luna-little-band", "flag-me": "hazel-sleepover"})
    f = ed / "flag-me.json"
    s = json.loads(f.read_text())
    sha = review_store.sha256_file(f)
    review_store.save(dec, {"story": "flag-me", "sha256": sha, "decision": "flagged",
                            "notes": [{"page": "p1", "note": "too scary"}]}, s, sha)
    (ed / "new-one.json").write_text((ed / "ok-one.json").read_text().replace("ok-one", "new-one"))  # unreviewed
    notes = []
    out = tmp_path / "out"
    build([(ed, dec)], "none", out, now=T0, notes=notes)
    assert ids(out)[2:] == ["ok-one"]
    assert "left out flag-me: flagged" in notes and "left out new-one: unreviewed" in notes


def test_published_story_flagged_later_needs_withdraw(tmp_path, b1):
    p1 = first_pack(tmp_path, b1)
    ed, dec = b1
    f = ed / "hazel-two.json"
    s = json.loads(f.read_text())
    sha = review_store.sha256_file(f)
    review_store.save(dec, {"story": "hazel-two", "sha256": sha, "decision": "flagged",
                            "notes": [{"page": "p1", "note": "no"}]}, s, sha)
    assert "--withdraw hazel-two" in refused(tmp_path, [b1], p1)
    p2 = tmp_path / "p2"
    build([b1], p1, p2, now=T1, withdraw=["hazel-two"])
    assert ids(p2) == ids(p1)  # position stays
    e = next(x for x in index(p2)["stories"] if x["id"] == "hazel-two")
    assert e["withdrawn"] is True and "story" not in e
    assert not (p2 / "stories" / "hazel-two.json").exists()
    # and it can never come back
    ed2, dec2 = make_batch(tmp_path, "again", {"hazel-two": "hazel-sleepover"})
    assert "never reused" in refused(tmp_path, [(ed2, dec2)], p2)


def test_missing_published_story_is_not_silently_dropped(tmp_path, b1):
    p1 = first_pack(tmp_path, b1)
    other = make_batch(tmp_path, "o", {"other-one": "luna-little-band"})
    assert "not approved now" in refused(tmp_path, [other], p1)


def test_output_must_be_empty_or_new(tmp_path, b1):
    out = tmp_path / "out"
    out.mkdir()
    (out / "x").write_text("x")
    with pytest.raises(BuildError, match="not empty"):
        build([b1], "none", out, now=T0)
    assert (out / "x").read_text() == "x"
    empty = tmp_path / "empty"
    empty.mkdir()
    build([b1], "none", empty, now=T0)
    assert (empty / "index.json").is_file()


def test_failed_check_leaves_nothing(tmp_path):
    b = make_batch(tmp_path, "bad", {"bad-one": "luna-little-band"}, mutate=lambda i, s: s.update(setting="nowhere"))
    assert "check_pack failed" in refused(tmp_path, [b])


def test_bundled_id_refused(tmp_path):
    b = make_batch(tmp_path, "b", {"goodnight-bo": "luna-little-band"})
    assert "bundled" in refused(tmp_path, [b])


def test_same_id_in_two_batches(tmp_path):
    a = make_batch(tmp_path, "a", {"dup-one": "luna-little-band"})
    b = make_batch(tmp_path, "b", {"dup-one": "luna-little-band"})
    assert "two batches" in refused(tmp_path, [a, b])


# ---- order ------------------------------------------------------------------------------------

def e(i, mode, setting, hero="pip"):
    return {"id": i, "mode": mode, "setting": setting, "teaser_friend": hero}


def test_order_alternates_and_ignores_input_order():
    new = [e("a", "day", "pond"), e("b", "day", "pond"), e("c", "bedtime", "forest"),
           e("d", "bedtime", "forest"), e("f", "day", "forest", "fern")]
    out = order_new(new, [e("old", "day", "pond")])
    assert out[0]["mode"] == "bedtime"  # the schedule so far ended on a day story
    assert all(x["mode"] != y["mode"] for x, y in zip(out, out[1:])) or sum(
        x["mode"] == y["mode"] for x, y in zip(out, out[1:])) <= 1
    assert [x["id"] for x in order_new(list(reversed(new)), [e("old", "day", "pond")])] == [x["id"] for x in out]


# ---- narration and min_app_version ------------------------------------------------------------

def make_narration(tmp_path, sid, name="misnamed.m4a"):
    d = tmp_path / "narr" / sid
    d.mkdir(parents=True)
    (d / name).write_bytes(b"\x00\x00\x00\x18ftypM4A fake audio bytes")
    nar = {"format": "kids-stories-narration/1", "story": sid, "voice": "D", "clips": {
        "Hello little duck.": {"file": name, "duration": 1.0, "sha256": "0" * 64, "bytes": 1,
                               "words": [[0.0, 0.2], [0.3, 0.5], [0.6, 0.9]]}}}
    (d / "narration.json").write_text(json.dumps(nar))
    return tmp_path / "narr"


def test_narration_is_content_named_and_kept_from_previous(tmp_path, b1):
    narr = make_narration(tmp_path, "luna-one")
    p1 = first_pack(tmp_path, b1, narration=narr)
    e1 = next(x for x in index(p1)["stories"] if x["id"] == "luna-one")
    assert e1["narration"]["path"] == "voice/luna-one/narration.json"
    clip = next(p for p in (p1 / "voice" / "luna-one").glob("*.m4a"))
    assert clip.name == hashlib.sha256(clip.read_bytes()).hexdigest()[:10] + ".m4a"
    p2 = tmp_path / "p2"
    build([b1], p1, p2, now=T1)  # no narration folder this time: the published one stays
    assert tree(p2) == tree(p1)
    assert next(x for x in index(p2)["stories"] if x["id"] == "hazel-two").get("narration") is None


def test_missing_clip_refused(tmp_path, b1):
    narr = make_narration(tmp_path, "luna-one")
    next((narr / "luna-one").glob("*.m4a")).unlink()
    assert "missing" in refused(tmp_path, [b1], narration=narr)


def kit_with(since):
    kit = load_kit()
    for (table, name), v in since.items():
        kit[table][name]["since"] = v
    return kit


def test_story_needing_newer_kit_gets_own_min_app_version(tmp_path, b1):
    s = json.loads((b1[0] / "luna-one.json").read_text())
    friend = s["cast"][0]
    kit = kit_with({("friends", friend): "0.2.0"})
    out = tmp_path / "out"
    build([b1], "none", out, now=T0, kit=kit)
    es = {x["id"]: x for x in index(out)["stories"]}
    assert es["luna-one"]["min_app_version"] == "0.2.0"
    assert index(out)["min_app_version"] == "0.1.0"
    # a higher index-level minimum covers it
    out2 = tmp_path / "out2"
    build([b1], "none", out2, now=T0, kit=kit, min_app_version="0.2.0")
    assert "min_app_version" not in {x["id"]: x for x in index(out2)["stories"]}["luna-one"]


def test_teaser_is_a_friend_every_app_can_draw(tmp_path, b1):
    s = json.loads((b1[0] / "luna-one.json").read_text())
    kit = kit_with({("friends", s["cast"][0]): "1.0.1"})
    out = tmp_path / "out"
    build([b1], "none", out, now=T0, kit=kit)
    for e in index(out)["stories"]:
        assert "since" not in kit["friends"][e["teaser_friend"]], e["id"]
    assert check_pack(out, kit=kit)[0] == []
    idx = index(out)
    next(e for e in idx["stories"] if e["id"] == "luna-one")["teaser_friend"] = s["cast"][0]
    (out / "index.json").write_text(json.dumps(idx))
    assert any("older apps" in m for m in check_pack(out, kit=kit)[0])
    # an index only newer apps read may use the newer friend
    out2 = tmp_path / "out2"
    build([b1], "none", out2, now=T0, kit=kit, min_app_version="1.0.1")
    assert next(e for e in index(out2)["stories"] if e["id"] == "luna-one")["teaser_friend"] == s["cast"][0]


def test_unreadable_kit_version_refused(tmp_path, b1):
    s = json.loads((b1[0] / "luna-one.json").read_text())
    kit = kit_with({("friends", s["cast"][0]): "soon"})
    assert "cannot read" in refused(tmp_path, [b1], kit=kit)


def test_cli(tmp_path, b1):
    out = tmp_path / "cli"
    r = subprocess.run([sys.executable, str(ROOT / "tools/build_pack.py"), "--batch", str(b1[0]), str(b1[1]),
                        "--previous", "none", "--out", str(out), "--now", T0], capture_output=True, text=True)
    assert r.returncode == 0, r.stderr
    r = subprocess.run([sys.executable, str(ROOT / "tools/build_pack.py"), "--batch", str(b1[0]), str(b1[1]),
                        "--out", str(tmp_path / "x")], capture_output=True, text=True)
    assert r.returncode != 0  # --previous must be said, even if it is "none"


# ---- publish ----------------------------------------------------------------------------------

GIT_ENV = {"GIT_AUTHOR_NAME": "t", "GIT_AUTHOR_EMAIL": "t@example.invalid",
           "GIT_COMMITTER_NAME": "t", "GIT_COMMITTER_EMAIL": "t@example.invalid"}


def g(repo, *a):
    return subprocess.run(["git", "-C", str(repo), *a], capture_output=True, text=True, check=True,
                          env={**os.environ, **GIT_ENV}).stdout


@pytest.fixture
def repos(tmp_path, monkeypatch):
    for k, v in GIT_ENV.items():
        monkeypatch.setenv(k, v)
    bare = tmp_path / "remote.git"
    subprocess.run(["git", "init", "-q", "--bare", "-b", "main", str(bare)], check=True)
    work = tmp_path / "work"
    subprocess.run(["git", "init", "-q", "-b", "main", str(work)], check=True)
    (work / "a.txt").write_text("a")
    g(work, "add", "-A")
    g(work, "commit", "-qm", "init")
    g(work, "remote", "add", "origin", str(bare))
    g(work, "push", "-q", "origin", "main")
    return work, bare


def test_publish_dry_run_then_push(tmp_path, b1, repos):
    work, bare = repos
    p1 = first_pack(tmp_path, b1)
    lines = []
    assert publish_pack.publish(p1, work, out=lines.append) is True
    assert any("DRY RUN" in x for x in lines) and any("add packs/v1/index.json" in x for x in lines)
    assert "gh-pages" not in g(bare, "branch", "-a")  # dry run pushed nothing
    assert g(work, "worktree", "list").count("\n") == 1  # temporary worktree removed
    publish_pack.publish(p1, work, push=True, out=lines.append)
    assert g(bare, "rev-list", "--count", "gh-pages").strip() == "1"
    files = g(bare, "ls-tree", "-r", "--name-only", "gh-pages").split()
    assert ".nojekyll" in files and "packs/v1/index.json" in files and "a.txt" not in files
    assert g(bare, "show", "gh-pages:packs/v1/index.json").encode() == (p1 / "index.json").read_bytes()
    # same pack again: nothing to do
    assert publish_pack.publish(p1, work, push=True, out=lines.append) is False
    assert g(bare, "rev-list", "--count", "gh-pages").strip() == "1"


def test_publish_second_version_touches_only_the_pack(tmp_path, b1, repos):
    work, bare = repos
    p1 = first_pack(tmp_path, b1)
    publish_pack.publish(p1, work, push=True, out=lambda m: None)
    # someone else's file on the branch must survive
    other = tmp_path / "other"
    subprocess.run(["git", "clone", "-q", "-b", "gh-pages", str(bare), str(other)], check=True)
    (other / "CNAME-not-ours.txt").write_text("keep")
    g(other, "add", "-A")
    g(other, "commit", "-qm", "other")
    g(other, "push", "-q", "origin", "gh-pages")
    b2 = make_batch(tmp_path, "b2", {"newest": "hazel-sleepover"})
    p2 = tmp_path / "p2"
    build([b1, b2], p1, p2, now=T1)
    publish_pack.publish(p2, work, push=True, out=lambda m: None)
    assert g(bare, "rev-list", "--count", "gh-pages").strip() == "3"
    assert g(bare, "diff", "--name-only", "gh-pages~1", "gh-pages").split() == sorted(
        ["packs/v1/index.json", "packs/v1/stories/newest.json"])
    assert "CNAME-not-ours.txt" in g(bare, "ls-tree", "--name-only", "gh-pages")


def test_publish_refusals(tmp_path, b1, repos):
    work, bare = repos
    p1 = first_pack(tmp_path, b1)
    publish_pack.publish(p1, work, push=True, out=lambda m: None)

    def mutated(name, fn):
        d = tmp_path / name
        shutil.copytree(p1, d)
        idx = index(d)
        fn(idx)
        (d / "index.json").write_text(json.dumps(idx, indent=1))
        return d

    # a different pack with the same version
    b2 = make_batch(tmp_path, "b2", {"newest": "hazel-sleepover"})
    p2 = tmp_path / "p2"
    build([b1, b2], p1, p2, now=T1)
    low = tmp_path / "low"
    shutil.copytree(p2, low)
    idx = index(low)
    idx["pack_version"] = 1
    (low / "index.json").write_text(json.dumps(idx, indent=1))
    with pytest.raises(publish_pack.PublishError, match="not higher"):
        publish_pack.publish(low, work, out=lambda m: None)
    # removing a published story, and moving one
    old = index(p1)
    for name, change in (("removed", lambda i: i["stories"].pop(2)),
                         ("moved", lambda i: i["stories"].insert(2, i["stories"].pop(3)))):
        d = tmp_path / name
        shutil.copytree(p2, d)
        i = index(d)
        i["pack_version"] = 2
        change(i)
        (d / "index.json").write_text(json.dumps(i, indent=1))
        with pytest.raises(publish_pack.PublishError, match="removed or moved|check_pack|fails"):
            publish_pack.publish(d, work, out=lambda m: None)
    assert old["pack_version"] == 1
    # a pack that fails the checker
    bad = tmp_path / "bad"
    shutil.copytree(p2, bad)
    (bad / "stories" / "newest.json").write_text("{}")
    with pytest.raises(publish_pack.PublishError, match="check_pack"):
        publish_pack.publish(bad, work, out=lambda m: None)
    assert g(bare, "rev-list", "--count", "gh-pages").strip() == "1"


def test_publish_move_is_refused_by_append_only_rule():
    old = {"pack_version": 1, "stories": [{"id": "a"}, {"id": "b"}]}
    with pytest.raises(publish_pack.PublishError, match="removed or moved"):
        publish_pack.check_append_only(old, {"pack_version": 2, "stories": [{"id": "b"}, {"id": "a"}]})
    with pytest.raises(publish_pack.PublishError, match="removed or moved"):
        publish_pack.check_append_only(old, {"pack_version": 2, "stories": [{"id": "a"}]})
    with pytest.raises(publish_pack.PublishError, match="cannot come back"):
        publish_pack.check_append_only({"pack_version": 1, "stories": [{"id": "a", "withdrawn": True}]},
                                       {"pack_version": 2, "stories": [{"id": "a"}]})
    publish_pack.check_append_only(old, {"pack_version": 2, "stories": [{"id": "a"}, {"id": "b"}, {"id": "c"}]})


# ---- verify -----------------------------------------------------------------------------------

class Quiet(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *a):
        pass


def serve(directory, handler=Quiet):
    srv = http.server.ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(handler, directory=str(directory)))
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    return srv, f"http://127.0.0.1:{srv.server_port}/"


def test_verify_published(tmp_path, b1):
    narr = make_narration(tmp_path, "luna-one")
    p1 = first_pack(tmp_path, b1, narration=narr)
    srv, base = serve(p1)
    try:
        lines = []
        assert verify_published.verify(base, allow_http=True, out=lines.append) == 0
        text = "\n".join(lines)
        assert "200 index.json" in text and "content-length=yes" in text and ".m4a" in text
        assert verify_published.verify(base, out=lines.append) == 1  # http refused without the flag
        # a file that changed on the server
        clip = next((p1 / "voice" / "luna-one").glob("*.m4a"))
        clip.write_bytes(b"\x00" * clip.stat().st_size)
        lines.clear()
        assert verify_published.verify(base, allow_http=True, out=lines.append) == 1
        assert any("sha256 differs" in x for x in lines)
        (p1 / "stories" / "hazel-two.json").unlink()
        lines.clear()
        assert verify_published.verify(base, allow_http=True, out=lines.append) == 1
        assert any(x.startswith("FAIL stories/hazel-two.json") and "404" in x for x in lines)
    finally:
        srv.shutdown()


def test_audio_is_listed_for_the_privacy_scan_only_when_checked(tmp_path, b1, repos, monkeypatch):
    work, bare = repos
    p1 = first_pack(tmp_path, b1)
    clip = p1 / "voice" / "one" / "0123456789.m4a"
    clip.parent.mkdir(parents=True)
    clip.write_bytes(b"\0clip")
    monkeypatch.setattr(publish_pack, "check_pack", lambda *a: ([], []))  # the clip is only a stand-in
    publish_pack.publish(p1, work, push=True, out=lambda m: None)
    assert ".privacy-binaries" not in g(bare, "ls-tree", "--name-only", "gh-pages").split()

    second = tmp_path / "second.m4a"
    second.write_bytes(b"\0other")
    clip.unlink()
    second.rename(clip.with_name("abcdef0123.m4a"))
    idx = json.loads((p1 / "index.json").read_text())
    idx["pack_version"] += 1
    (p1 / "index.json").write_text(json.dumps(idx))
    lines = []
    assert publish_pack.main([str(p1), "--repo", str(work), "--audio-checked"]) == 0  # dry run writes nothing
    assert g(bare, "rev-list", "--count", "gh-pages").strip() == "1"
    publish_pack.publish(p1, work, push=True, out=lines.append, audio_checked=True)
    assert "  list 1 checked clips in .privacy-binaries" in lines
    listed = [x for x in g(bare, "show", "gh-pages:.privacy-binaries").splitlines() if not x.startswith("#")]
    assert listed == ["packs/v1/voice/one/abcdef0123.m4a"]

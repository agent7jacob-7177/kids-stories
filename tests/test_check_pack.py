import json
import shutil
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from check_pack import BUNDLED_FALLBACK, bundled_ids_from, check_pack, safe_rel, update_hashes  # noqa: E402

EXAMPLE = ROOT / "tests" / "fixtures" / "pack-example"
SID = "pip-and-the-stepping-stones"


@pytest.fixture
def pack(tmp_path):
    dest = tmp_path / "pack"
    shutil.copytree(EXAMPLE, dest)
    return dest


def edit_index(pack, fn):
    p = pack / "index.json"
    d = json.loads(p.read_text())
    fn(d)
    p.write_text(json.dumps(d))


def errors(pack):
    return check_pack(pack, BUNDLED_FALLBACK)[0]


def has(pack, text):
    return any(text in e for e in errors(pack))


def test_example_obeys_the_doc():
    errs, warns = check_pack(EXAMPLE, bundled_ids_from(ROOT / "stories" / "samples" / "edited"))
    assert errs == [] and warns == []


def test_bundled_entries_match_the_bundled_stories():
    ids = set(bundled_ids_from(ROOT / "stories" / "samples" / "edited"))
    idx = json.loads((EXAMPLE / "index.json").read_text())
    assert {e["id"] for e in idx["stories"] if e.get("bundled")} <= ids


def test_changed_story_file_fails_its_checksum(pack):
    f = pack / "stories" / f"{SID}.json"
    f.write_text(f.read_text().replace("Pip", "Pop", 1))
    assert has(pack, "sha256 does not match")


def test_changed_clip_fails_its_checksum(pack):
    clip = next((pack / "voice" / SID).glob("*.m4a"))
    clip.write_bytes(clip.read_bytes() + b"x")
    assert has(pack, "bytes says")


def test_update_rewrites_hashes_so_the_pack_passes_again(pack):
    f = pack / "stories" / "pip-and-the-big-splash.json"
    f.write_text(f.read_text() + "\n")
    assert errors(pack)
    update_hashes(pack)
    assert errors(pack) == []


def test_missing_file(pack):
    next((pack / "voice" / SID).glob("*.m4a")).unlink()
    assert has(pack, "is missing")


@pytest.mark.parametrize("bad", [
    "../index.json", "/etc/passwd", "stories/../../x.json", "stories//x.json", "stories/./x.json",
    "https://example.com/x.json", "stories\\x.json", "stories/x%2e.json", "stories/X.json", "stories/x.json?a=1", "",
])
def test_unsafe_paths_are_refused(bad):
    assert safe_rel(bad) is not None


def test_safe_path_is_accepted():
    assert safe_rel("voice/pip-and-the-stepping-stones/0a1b2c3d4e.m4a") is None


def test_story_path_must_be_the_standard_one(pack):
    def f(d):
        d["stories"][3]["story"]["path"] = "stories/../stories/pip-and-the-big-splash.json"
    edit_index(pack, f)
    assert has(pack, "path")


def test_index_with_a_url_is_refused(pack):
    def f(d):
        d["stories"][3]["story"]["path"] = "https://example.com/pip-and-the-big-splash.json"
    edit_index(pack, f)
    assert has(pack, "plain relative path")


def test_oversize_story_is_refused(pack):
    def f(d):
        d["stories"][3]["story"]["bytes"] = 64 * 1024 + 1
    edit_index(pack, f)
    assert has(pack, "over the story limit")


def test_duplicate_id(pack):
    edit_index(pack, lambda d: d["stories"].append(dict(d["stories"][0])))
    assert has(pack, "duplicate id")


def test_bundled_flag_needs_a_real_bundled_story(pack):
    def f(d):
        d["stories"][0]["id"] = "not-a-bundled-story"
    edit_index(pack, f)
    assert has(pack, "no bundled story has this id")


def test_a_second_copy_of_a_bundled_story_is_refused(pack):
    def f(d):
        del d["stories"][0]["bundled"]
    edit_index(pack, f)
    assert has(pack, "is a bundled story")


def test_story_id_must_match_the_index(pack):
    f = pack / "stories" / "pip-and-the-big-splash.json"
    d = json.loads(f.read_text())
    d["id"] = "other"
    f.write_text(json.dumps(d))
    update_hashes(pack)
    assert has(pack, "differs from the index")


def test_family_story_is_refused_in_a_pack(pack):
    f = pack / "stories" / "pip-and-the-big-splash.json"
    d = json.loads(f.read_text())
    d["pack"] = "family"
    f.write_text(json.dumps(d))
    update_hashes(pack)
    assert has(pack, "must be pack 'public'")


def test_pack_stories_must_be_format_0_2(pack):
    f = pack / "stories" / "pip-and-the-big-splash.json"
    d = json.loads(f.read_text())
    d["format"] = "kids-stories/0.1"
    f.write_text(json.dumps(d))
    update_hashes(pack)
    assert has(pack, "format")


def test_unknown_teaser_friend(pack):
    def f(d):
        d["stories"][3]["teaser_friend"] = "nobody"
    edit_index(pack, f)
    assert has(pack, "teaser_friend")


def test_clip_word_count_must_match_the_text(pack):
    nf = pack / "voice" / SID / "narration.json"
    d = json.loads(nf.read_text())
    next(iter(d["clips"].values()))["words"].pop()
    nf.write_text(json.dumps(d))
    update_hashes(pack)
    assert has(pack, "words must be")


def test_unknown_index_fields_are_ignored(pack):
    def f(d):
        d["something_new"] = {"a": 1}
        d["stories"][3]["also_new"] = 2
    edit_index(pack, f)
    assert errors(pack) == []


def test_wrong_index_format(pack):
    edit_index(pack, lambda d: d.update(format="kids-stories-pack/2"))
    assert has(pack, "format must be")

"""Family pack builder (task 1974). Invented content only; every folder is a temporary one outside the repo."""
import json
import shutil
import sys
import zipfile
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import build_family_pack as bfp  # noqa: E402
from build_family_pack import BuildError, build, main  # noqa: E402
from validate_story import load_kit  # noqa: E402

SRC = ROOT / "tests" / "fixtures" / "family-example-src"
FIXTURE = ROOT / "tests" / "fixtures" / "family-example.ghpack"
KIT = load_kit()
BUNDLED = bfp.ids_in(bfp.BUNDLED_DIR)


@pytest.fixture
def src(tmp_path):
    d = tmp_path / "src"
    shutil.copytree(SRC, d)
    return d


def story_path(src):
    return src / "stories" / "family-test-story.json"


def edit_story(src, change):
    f = story_path(src)
    s = json.loads(f.read_text())
    change(s)
    f.write_text(json.dumps(s))


def test_builds_the_committed_fixture_byte_for_byte(src, tmp_path):
    out = tmp_path / "out" / "x.ghpack"
    index = build(src, out, KIT, BUNDLED)
    assert index["format"] == "kids-stories-family-pack/1"
    assert out.read_bytes() == FIXTURE.read_bytes(), "regenerate tests/fixtures/family-example.ghpack"


def test_the_zip_is_plain(src, tmp_path):
    out = tmp_path / "x.ghpack"
    build(src, out, KIT, BUNDLED)
    z = zipfile.ZipFile(out)
    names = [i.filename for i in z.infolist()]
    assert sorted(names) == names and len(set(names)) == len(names)
    assert set(names) == {"index.json", "stories/family-test-story.json", "voice/family-test-story/narration.json",
                          "voice/family-test-story/abcdef0123.m4a"}
    assert not z.comment
    assert all(i.flag_bits & 1 == 0 and (i.external_attr >> 16) == 0o100644 for i in z.infolist())
    index = json.loads(z.read("index.json"))
    import hashlib
    for e in index["stories"]:
        data = z.read(e["story"]["path"])
        assert hashlib.sha256(data).hexdigest() == e["story"]["sha256"] and len(data) == e["story"]["bytes"]


def test_refuses_to_write_into_the_repo(src):
    out = ROOT / "family-leak-test.ghpack"
    with pytest.raises(BuildError, match="refusing to write"):
        build(src, out, KIT, BUNDLED)
    assert not out.exists()
    assert main([str(src), str(ROOT / "tests" / "x.ghpack")]) == 1
    assert not (ROOT / "tests" / "x.ghpack").exists()


def test_refuses_family_content_kept_inside_the_repo(tmp_path):
    with pytest.raises(BuildError, match="inside the kids-stories repo"):
        build(SRC, tmp_path / "x.ghpack", KIT, BUNDLED)


def test_output_must_be_a_ghpack(src, tmp_path):
    with pytest.raises(BuildError, match=".ghpack"):
        build(src, tmp_path / "x.zip", KIT, BUNDLED)


@pytest.mark.parametrize("change,message", [
    (lambda s: s.update(pack="public"), "pack must be family"),
    (lambda s: s.update(id="other"), "id differs"),
    (lambda s: s.update(cast=["zog"]), None),
    (lambda s: s.update(setting="moon-base"), None),
])
def test_bad_stories_are_refused(src, tmp_path, change, message):
    edit_story(src, change)
    out = tmp_path / "x.ghpack"
    with pytest.raises(BuildError, match=message):
        build(src, out, KIT, BUNDLED)
    assert not out.exists()


def test_reserved_ids_are_refused(src, tmp_path):
    with pytest.raises(BuildError, match="used by a bundled or public"):
        build(src, tmp_path / "x.ghpack", KIT, BUNDLED | {"family-test-story"})


def test_bad_pack_json_is_refused(src, tmp_path):
    for bad in ({"pack_id": "Bad Id", "name": "n", "pack_version": 1}, {"pack_id": "ok", "name": "", "pack_version": 1},
                {"pack_id": "ok", "name": "n", "pack_version": 0}, {"pack_id": "ok", "name": "n", "pack_version": 1,
                                                                       "min_app_version": "x"}):
        (src / "pack.json").write_text(json.dumps(bad))
        with pytest.raises(BuildError):
            build(src, tmp_path / "x.ghpack", KIT, BUNDLED)


def test_missing_unused_and_oversize_clips_are_refused(src, tmp_path):
    clip = src / "voice" / "family-test-story" / "abcdef0123.m4a"
    unused = src / "voice" / "family-test-story" / "spare.m4a"
    unused.write_bytes(b"x")
    with pytest.raises(BuildError, match="not used"):
        build(src, tmp_path / "x.ghpack", KIT, BUNDLED)
    unused.unlink()
    clip.write_bytes(b"x" * (256 * 1024 + 1))
    with pytest.raises(BuildError, match="clip size"):
        build(src, tmp_path / "x.ghpack", KIT, BUNDLED)
    clip.unlink()
    with pytest.raises(BuildError, match="missing"):
        build(src, tmp_path / "x.ghpack", KIT, BUNDLED)


def test_symlinks_in_the_source_are_refused(src, tmp_path):
    (src / "stories" / "link.json").symlink_to(story_path(src))
    with pytest.raises(BuildError, match="symbolic"):
        build(src, tmp_path / "x.ghpack", KIT, BUNDLED)

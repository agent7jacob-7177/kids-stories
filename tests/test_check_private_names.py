"""tools/check_private_names.py: a planted name is found in every place a built app can hold text (task 1984).

The invented name below is hashed here; the real list is hashes too. Two of the real entries are checked with words
built from character codes, so this file is not a list of names either.
"""
import gzip
import hashlib
import io
import sys
import zipfile
from pathlib import Path

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "tools"))
import check_private_names as cpn  # noqa: E402

PLANT = "Zorbleflux"
LIST = {hashlib.sha256(PLANT.lower().encode()).hexdigest(): False,
        hashlib.sha256(b"quillmoss").hexdigest(): True}


def word(*codes):
    return "".join(map(chr, codes))


def make_zip(entries: dict[str, bytes], compress=zipfile.ZIP_DEFLATED) -> bytes:
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w", compress) as z:
        for name, data in entries.items():
            z.writestr(name, data)
    return buf.getvalue()


def scan(tmp_path, data: bytes, suffix=".apk", blocklist=LIST):
    p = tmp_path / ("app" + suffix)
    p.write_bytes(data)
    return cpn.scan_path(p, blocklist)


CLEAN = {"classes.dex": b"dex\n035\x00 hello world", "assets/a.json": b'{"name": "Pip"}', "x.png": b"\x89PNG"}


@pytest.mark.parametrize("suffix", [".apk", ".aab", ".ipa"])
def test_clean_app_passes(tmp_path, suffix):
    assert scan(tmp_path, make_zip(CLEAN), suffix) == []


@pytest.mark.parametrize("where,data", [
    ("assets/story.json", f'{{"text": "Hi {PLANT}!"}}'.encode()),
    ("classes.dex", b"\x00\x00" + PLANT.encode() + b"\x00"),                       # dex string, MUTF-8
    ("resources.arsc", PLANT.encode("utf-16-le")),                                   # string pool, UTF-16
    ("base/resources.pb", b"\x01" + PLANT.encode("utf-16-le")),                      # odd alignment
    ("lib/native.bin", PLANT.encode("utf-16-be")),                                   # big endian
    ("assets/composeResources/files/kit.json", f"x {PLANT.upper()} y".encode()),       # upper case
    ("assets/camel.txt", f"userName{PLANT}Value".encode()),                          # camel case
    ("assets/id.txt", f"{PLANT.lower()}-story".encode()),                            # lower case id
])
@pytest.mark.parametrize("suffix", [".apk", ".aab", ".ipa"])
def test_planted_name_in_each_place(tmp_path, suffix, where, data):
    for compress in (zipfile.ZIP_DEFLATED, zipfile.ZIP_STORED):
        entries = dict(CLEAN)
        entries[where] = data
        hits = scan(tmp_path, make_zip(entries, compress), suffix)
        assert any(where in h for h in hits), hits


def test_name_in_an_entry_name(tmp_path):
    hits = scan(tmp_path, make_zip({**CLEAN, f"assets/voice_{PLANT}.wav": b"RIFF"}))
    assert any("entry name" in h for h in hits), hits


def test_inside_a_zip_inside_a_zip(tmp_path):
    inner = make_zip({"deep/story.json": PLANT.encode()})
    hits = scan(tmp_path, make_zip({**CLEAN, "assets/inner.zip": inner}))
    assert any("inner.zip!deep/story.json" in h for h in hits), hits


def test_inside_gzip_data(tmp_path):
    hits = scan(tmp_path, make_zip({**CLEAN, "assets/data.gz": gzip.compress(PLANT.encode())}))
    assert any("!gz" in h for h in hits), hits


def test_a_phrase_across_a_separator(tmp_path):
    two = {hashlib.sha256(b"foo bar").hexdigest(): False}
    assert scan(tmp_path, make_zip({"a.txt": b"the foo-bar story"}), blocklist=two)
    assert scan(tmp_path, make_zip({"a.txt": b"fooBar"}), blocklist=two)
    assert scan(tmp_path, make_zip({"a.txt": b"foo and bar"}), blocklist=two) == []


def test_kit_id_is_allowed_only_as_an_id(tmp_path):
    ok = scan(tmp_path, make_zip({"kit.json": b'{"quillmoss": 1}', "voice_quillmoss.wav": b"x", "e.txt": b"VOICE_QUILLMOSS"}))
    assert ok == []
    assert scan(tmp_path, make_zip({"kit.json": b'{"name": "Quillmoss"}'}))
    assert scan(tmp_path, make_zip({"kit.json": b'{"name": "QuillMoss"}'}))


def test_a_plain_file_and_a_folder(tmp_path):
    f = tmp_path / "Info.txt"
    f.write_text(f"hello {PLANT}")
    assert cpn.scan_path(f, LIST)
    d = tmp_path / "Payload" / "App.app"
    d.mkdir(parents=True)
    (d / "kit.json").write_text("{}")
    assert cpn.scan_path(tmp_path / "Payload", LIST) == []
    (d / "bad.json").write_text(PLANT)
    assert cpn.scan_path(tmp_path / "Payload", LIST)


def test_the_report_never_prints_the_name(tmp_path, capsys):
    p = tmp_path / "app.apk"
    p.write_bytes(make_zip({"a.txt": PLANT.encode()}))
    old = cpn.BLOCKLIST
    cpn.BLOCKLIST = LIST
    try:
        assert cpn.main([str(p)]) == 1
    finally:
        cpn.BLOCKLIST = old
    out = capsys.readouterr().out
    assert "PRIVATE NAME FOUND" in out and PLANT.lower() not in out.lower()


def test_a_missing_file_is_an_error_not_a_pass(tmp_path, capsys):
    assert cpn.main([str(tmp_path / "nope.apk")]) == 2


def test_the_real_list_catches_the_real_names(tmp_path):
    # built from character codes, so this file does not hold them in clear text
    first = word(65, 100, 105, 116, 105)
    second = first[:-1] + "ya"
    phrase = word(115, 110, 111, 119, 121) + "-" + word(115, 117, 114, 112, 114, 105, 115, 101)
    friend = word(77, 97, 116, 116)
    for text in (first, second, first.upper(), phrase, friend, "x_" + friend + "_y"):
        assert scan(tmp_path, make_zip({"a.txt": text.encode()}), blocklist=cpn.BLOCKLIST), text
        assert scan(tmp_path, make_zip({"a.txt": text.encode("utf-16-le")}), blocklist=cpn.BLOCKLIST), text
    # the kit id is fine, the same word written as a name is not
    assert scan(tmp_path, make_zip({"a.txt": friend.lower().encode()}), blocklist=cpn.BLOCKLIST) == []
    assert len(cpn.BLOCKLIST) == 6 and all(len(h) == 64 for h in cpn.BLOCKLIST)

import copy
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from check_store_texts import british, check_dir, check_texts  # noqa: E402

STORE = ROOT / "docs" / "store"


def texts():
    return json.loads((STORE / "texts.json").read_text(encoding="utf-8"))


def errs_with(store, field, value):
    t = copy.deepcopy(texts())
    t[store][field] = value
    return check_texts(t)


def test_real_store_texts_pass():
    assert check_dir(STORE) == []


def test_limits_are_the_documented_ones():
    assert any("limit 80" in e for e in errs_with("google", "short_description", "x" * 81))
    assert errs_with("google", "short_description", "x" * 80) == []
    assert any("limit 30" in e for e in errs_with("apple", "subtitle", "x" * 31))
    assert any("limit 170" in e for e in errs_with("apple", "promotional_text", "x" * 171))
    assert any("limit 4000" in e for e in errs_with("google", "full_description", "x" * 4001))


def test_keywords_count_bytes_not_characters():
    kw = ",".join(["é" * 4] * 12)  # 12 * 4 chars + 11 commas = 59 characters, 107 bytes
    assert len(kw) < 100 < len(kw.encode())
    assert any("bytes" in e for e in errs_with("apple", "keywords", kw))


def test_keyword_rules():
    assert any("spaces" in e for e in errs_with("apple", "keywords", "bedtime, animals"))
    assert any("already in the name or subtitle" in e for e in errs_with("apple", "keywords", "stories,animals"))
    assert any("repeated" in e for e in errs_with("apple", "keywords", "animals,Animals"))


def test_british_spelling_found():
    assert british("A colourful favourite") == ["colourful", "favourite"]
    assert any("British" in e for e in errs_with("google", "full_description", "Pick a colour."))
    assert british("Pick a color. Our license.") == []


def word(*codes):
    return "".join(map(chr, codes))


def test_forbidden_claims():
    for bad in ["COPPA compliant", "an educational app", "the best stories", "Turn on bedtime mode in Settings",
                "MIT licensed", "Helps your child learn"]:
        assert errs_with("google", "full_description", bad), bad


def test_no_private_names_in_a_listing():
    # built from character codes: this file is not a list of names either
    first = word(65, 100, 105, 116, 105)
    friends = word(77, 97, 116, 116) + " and " + word(77, 105, 115, 104, 97)
    owner = word(74, 97, 99, 111, 98)
    for bad in [first + "'s stories", friends, "Made by " + owner]:
        assert any("private name" in e for e in errs_with("google", "full_description", bad)), bad
    # the developer's address and privacy page carry the owner's name inside a URL, which is allowed
    assert errs_with("google", "full_description", "Questions: support@agent7" + owner.lower() + ".com") == []


def test_listing_may_not_name_github_but_review_notes_may():
    assert errs_with("apple", "description", "Hosted on GitHub")
    assert errs_with("apple", "review_notes", "Files come from agent7jacob-7177.github.io") == []


def test_privacy_url_must_be_the_live_page():
    assert any("privacy_url" in e for e in errs_with("apple", "privacy_url", "https://example.com/privacy"))


def test_other_email_rejected():
    assert any("email" in e for e in errs_with("apple", "description", "Write to me@example.com"))


def test_missing_field_reported(tmp_path):
    t = texts()
    del t["google"]["short_description"]
    (tmp_path / "texts.json").write_text(json.dumps(t))
    assert any("short_description: missing" in e for e in check_dir(tmp_path))


def test_markdown_british_spelling_reported(tmp_path):
    (tmp_path / "texts.json").write_text((STORE / "texts.json").read_text(encoding="utf-8"))
    (tmp_path / "NOTE.md").write_text("The colour of it.")
    assert any("NOTE.md" in e for e in check_dir(tmp_path))

# Store texts and forms (task 1990)

- `texts.json`: every text that is pasted into App Store Connect or Play Console, with the store's length limit enforced by `python3 tools/check_store_texts.py` (and by `tests/test_store_texts.py`). American spelling, no family names, no legal or learning claims.
- `FORMS.md`: answers for age rating, privacy label, content rating, Data safety, ads, target audience. OPEN items point to #2101.
- `CLAIMS.md`: each claim in the listings, with the file that proves it, and what is left out.
- `SOURCES.md`: the official page and date behind each limit and form. UNVERIFIED items listed.

Re-run the check after any edit: `python3 tools/check_store_texts.py`. Re-read `SOURCES.md` at task 1994 and before each submission.

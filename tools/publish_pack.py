#!/usr/bin/env python3
"""Put a checked pack under packs/v1/ on the gh-pages branch, in one commit. Stdlib + git.

usage: python3 tools/publish_pack.py PACK_DIR [--repo .] [--remote origin] [--branch gh-pages] [--push]
                                                [--audio-checked]

Dry run is the default: prints what would change and touches nothing (it only fetches the branch).
--push commits in a temporary worktree and pushes that one commit. Nothing else on the branch is
touched except a .nojekyll file at its root and, with --audio-checked, .privacy-binaries there: the exact
clips of this pack, which the pre-push privacy scan then lets through. Give that option only after every new
clip was transcribed and matches its approved text (tools/voice/README.md, "Pack narration"). Refuses a pack that fails check_pack, whose pack_version
is not higher than the published one, or that removes or moves a published story (a story may only
become withdrawn). Never force-pushes. No GitHub Actions: this runs locally.
"""
from __future__ import annotations

import argparse
import filecmp
import json
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from check_pack import bundled_ids_from, check_pack  # noqa: E402

DEST = "packs/v1"
AUDIO_LIST = ".privacy-binaries"
AUDIO_HEAD = ("# The voice clips of the published pack, one path per line, for the pre-push privacy scan.\n"
              "# Written by tools/publish_pack.py --audio-checked: each was transcribed and matches its approved text.\n")


class PublishError(Exception):
    pass


def git(repo, *args, check=True):
    r = subprocess.run(["git", "-C", str(repo), *args], capture_output=True, text=True)
    if check and r.returncode:
        raise PublishError(f"git {' '.join(args)}: {r.stderr.strip() or r.stdout.strip()}")
    return r


def tree(root: Path) -> dict[str, Path]:
    return {str(p.relative_to(root)): p for p in sorted(root.rglob("*")) if p.is_file()}


def check_append_only(old: dict, new: dict) -> None:
    if new["pack_version"] <= old["pack_version"]:
        raise PublishError(f"pack_version {new['pack_version']} is not higher than the published "
                           f"{old['pack_version']}")
    ne = new["stories"]
    for pos, o in enumerate(old["stories"]):
        if pos >= len(ne) or ne[pos]["id"] != o["id"]:
            raise PublishError(f"published story {o['id']} (position {pos}) was removed or moved")
        n = ne[pos]
        if o.get("bundled") and not n.get("bundled"):
            raise PublishError(f"{o['id']}: a bundled entry cannot change")
        if o.get("withdrawn") and not n.get("withdrawn"):
            raise PublishError(f"{o['id']}: a withdrawn story cannot come back")


def publish(pack: Path, repo: Path, remote="origin", branch="gh-pages", push=False, out=print,
            bundled_dir: Path | None = None, audio_checked=False) -> bool:
    """Returns True when something would change (or was pushed)."""
    pack = Path(pack)
    errs, _ = check_pack(pack, bundled_ids_from(bundled_dir or HERE.parent / "stories" / "samples" / "edited"))
    if errs:
        raise PublishError("pack fails check_pack:\n" + "\n".join(f"  FAIL {m}" for m in errs))
    new_idx = json.loads((pack / "index.json").read_text(encoding="utf-8"))

    # the branch as published: the remote's, else a local one, else a new orphan branch
    fetched = git(repo, "fetch", remote, f"+refs/heads/{branch}:refs/remotes/{remote}/{branch}", check=False)
    base = None
    for ref in (f"refs/remotes/{remote}/{branch}", f"refs/heads/{branch}"):
        if git(repo, "rev-parse", "--verify", "-q", ref, check=False).returncode == 0:
            base = ref
            break
    if base is None and fetched.returncode and "couldn't find remote ref" not in fetched.stderr:
        raise PublishError(f"cannot fetch {remote}: {fetched.stderr.strip()}")

    work = Path(tempfile.mkdtemp(prefix="publish-pack-"))
    wt = work / "wt"
    try:
        if base:
            git(repo, "worktree", "add", "--detach", str(wt), base)
        else:
            git(repo, "worktree", "add", "--detach", str(wt), "HEAD")
            git(wt, "checkout", "--orphan", "publish-tmp")
            git(wt, "rm", "-rfq", "--ignore-unmatch", ".")
            for p in wt.iterdir():
                if p.name != ".git":
                    shutil.rmtree(p) if p.is_dir() else p.unlink()
        dest = wt / DEST
        old_idx = None
        if (dest / "index.json").is_file():
            old_idx = json.loads((dest / "index.json").read_text(encoding="utf-8"))
        old_files = tree(dest) if dest.is_dir() else {}
        new_files = tree(pack)
        same = set(old_files) == set(new_files) and all(
            filecmp.cmp(old_files[k], new_files[k], shallow=False) for k in new_files)
        if old_idx and same:
            out(f"nothing to publish: pack_version {old_idx['pack_version']} is already on {branch}")
            return False
        if old_idx:
            check_append_only(old_idx, new_idx)
        added = sorted(set(new_files) - set(old_files))
        changed = sorted(k for k in new_files if k in old_files
                         and not filecmp.cmp(old_files[k], new_files[k], shallow=False))
        removed = sorted(set(old_files) - set(new_files))
        nojekyll = not (wt / ".nojekyll").exists()
        out(f"{'PUSH' if push else 'DRY RUN'}: {DEST} on {remote}/{branch}: pack_version "
            f"{old_idx['pack_version'] if old_idx else 'none'} -> {new_idx['pack_version']}")
        for label, names in (("add", added), ("change", changed), ("remove", removed)):
            for k in names:
                out(f"  {label} {DEST}/{k}")
        if nojekyll:
            out("  add .nojekyll")
        clips = [f"{DEST}/{k}" for k in sorted(new_files) if k.endswith(".m4a")]
        if audio_checked:
            out(f"  list {len(clips)} checked clips in {AUDIO_LIST}")
        if not push:
            out("dry run: nothing written or pushed; use --push")
            return True
        if dest.exists():
            shutil.rmtree(dest)
        shutil.copytree(pack, dest)
        (wt / ".nojekyll").touch()
        touched = [DEST, ".nojekyll"]
        if audio_checked:
            (wt / AUDIO_LIST).write_text(AUDIO_HEAD + "".join(f"{c}\n" for c in clips), encoding="utf-8")
            touched.append(AUDIO_LIST)
        git(wt, "add", "-A", "--", *touched)
        git(wt, "commit", "-q", "-m", f"Publish pack v{new_idx['pack_version']}")
        git(wt, "push", remote, f"HEAD:refs/heads/{branch}")
        out(f"pushed {git(wt, 'rev-parse', '--short', 'HEAD').stdout.strip()} to {remote}/{branch}")
        return True
    finally:
        git(repo, "worktree", "remove", "--force", str(wt), check=False)
        git(repo, "worktree", "prune", check=False)
        shutil.rmtree(work, ignore_errors=True)


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("pack")
    ap.add_argument("--repo", default=str(HERE.parent))
    ap.add_argument("--remote", default="origin")
    ap.add_argument("--branch", default="gh-pages")
    ap.add_argument("--push", action="store_true")
    ap.add_argument("--audio-checked", action="store_true",
                    help="every new clip was transcribed and matches its text: list this pack's clips for the privacy scan")
    a = ap.parse_args(argv)
    try:
        publish(Path(a.pack), Path(a.repo), a.remote, a.branch, a.push, audio_checked=a.audio_checked)
    except PublishError as ex:
        print(f"REFUSED: {ex}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

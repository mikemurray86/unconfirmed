#!/usr/bin/env python3
"""
Lists the cryptid research in research/cryptids/, grouped by status, from each file's front matter
(id, name, states, status, and fit for candidates). See research/cryptids/README.md.

It also checks the files against the game: every `added` id must be a suspect id in shared/, and
no candidate or rejected id may be one already, and every cryptid in the game (not the ordinary
animals behind false reports) needs a file. It exits 1 if a check fails.

Run from the project root:  python3 -B tools/cryptid_research.py [STATUS]
"""

import glob
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
RESEARCH = os.path.join(ROOT, "research", "cryptids")
SHARED = os.path.join(ROOT, "shared", "src", "main", "kotlin")
STATUSES = ("candidate", "added", "rejected")
FIT_ORDER = {"strong": 0, "possible": 1}


def front_matter(path):
    with open(path, encoding="utf-8") as fh:
        text = fh.read()
    m = re.match(r"---\n(.*?)\n---\n", text, re.S)
    if not m:
        return None
    meta = {}
    for line in m.group(1).splitlines():
        key, _, value = line.partition(":")
        value = value.split(" #")[0].strip()
        if value.startswith("[") and value.endswith("]"):
            value = [v.strip() for v in value[1:-1].split(",") if v.strip()]
        meta[key.strip()] = value
    return meta


def game_ids():
    """
    Every cryptid's id in the game: the first argument of each Suspect(...), leaving out the
    ordinary animals behind false reports (ordinary = true).
    """
    ids = set()
    for path in glob.glob(os.path.join(SHARED, "**", "*.kt"), recursive=True):
        with open(path, encoding="utf-8") as fh:
            for chunk in fh.read().split("Suspect(")[1:]:
                m = re.match(r'\s*"([a-z0-9-]+)"', chunk)
                if m and "ordinary = true" not in chunk:
                    ids.add(m.group(1))
    return ids


def main():
    only = sys.argv[1] if len(sys.argv) > 1 else None
    if only and only not in STATUSES:
        sys.exit(f"status must be one of: {', '.join(STATUSES)}")
    entries, problems = [], []
    for path in sorted(glob.glob(os.path.join(RESEARCH, "*.md"))):
        if os.path.basename(path) == "README.md":
            continue
        meta = front_matter(path)
        name = os.path.relpath(path, ROOT)
        if meta is None:
            problems.append(f"{name}: no front matter")
            continue
        for key in ("id", "name", "states", "status"):
            if not meta.get(key):
                problems.append(f"{name}: no {key}")
        if meta.get("status") not in STATUSES:
            problems.append(f"{name}: status {meta.get('status')!r} isn't one of {', '.join(STATUSES)}")
        if meta.get("id") and os.path.basename(path) != meta["id"] + ".md":
            problems.append(f"{name}: file should be named {meta['id']}.md")
        entries.append(meta)

    in_game = game_ids()
    for e in entries:
        if e.get("status") == "added" and e.get("id") not in in_game:
            problems.append(f"{e.get('id')}: marked added, but no suspect has that id")
        if e.get("status") in ("candidate", "rejected") and e.get("id") in in_game:
            problems.append(f"{e.get('id')}: marked {e['status']}, but it's already in the game")

    for status in STATUSES:
        if only and status != only:
            continue
        group = [e for e in entries if e.get("status") == status]
        group.sort(key=lambda e: (FIT_ORDER.get(e.get("fit"), 9), e.get("name", "")))
        print(f"{status.title()} ({len(group)})")
        for e in group:
            fit = f"  [{e['fit']}]" if e.get("fit") else ""
            states = e.get("states") or []
            states = ", ".join(states) if len(states) <= 4 else f"{len(states)} states"
            print(f"  {e.get('name', '?'):34} {states:10} {e.get('id', '?')}{fit}")
        print()
    for missing in sorted(in_game - {e.get("id") for e in entries}):
        problems.append(f"{missing}: in the game, but has no research file")
    for p in problems:
        print(f"! {p}", file=sys.stderr)
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()

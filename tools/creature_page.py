#!/usr/bin/env python3
"""
Builds a web page for looking at one creature's animation, straight from its rig in cryptid_frames.py.

The page plays the cycle full-size in a moonlit forest. For walkers and runners the forest slides past
at the speed the planted foot moves back, so you can see if the feet skate. It has play, pause, next
frame and speed controls, and a strip of every frame to pause on. It draws from the rigs themselves,
so it shows your latest change to the script without regenerating the drawables.

Below the animation is the review panel: for each creature the art is drawn for, its field-guide
entry and traits, lore and lures, and every case that ends on it. Each case shows its headlines,
teasers and lead, every clue with the trait it gives, the state's field guide side by side with the
answer's traits, and, for every hand of clues a playthrough can deal, the suspects left standing.
That part comes from shared/build/cryptid-review.json, which CatalogExportTest writes, and each clue
shows the picture the app draws for it, from app/build/clue-art/, which ClueArtExportTest renders
under Robolectric. `just preview` refreshes both first.

Run from the project root:  python3 tools/creature_page.py NAME [--out FILE] [--open]
NAME is a key from CREATURES or ANIMALS, like bigfoot or deer, or a creature id from the game, like
specter-moose. Run with no NAME to list them.
The page goes to build/creature-previews/NAME.html unless --out says otherwise.
"""

import base64
import html
import itertools
import json
import math
import os
import re
import statistics
import subprocess
import sys

sys.dont_write_bytecode = True  # Don't leave a fresh .pyc of cryptid_frames behind.
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cryptid_frames as cf  # noqa: E402
import cryptid_catalog as catalog  # noqa: E402

REVIEW = os.path.join(cf.ROOT, "shared", "build", "cryptid-review.json")
# The clue pictures as the app draws them, which ClueArtExportTest writes: TYPE_trait.png.
CLUE_ART = os.path.join(cf.ROOT, "app", "build", "clue-art")

OUT_DIR = os.path.join(cf.ROOT, "build", "creature-previews")
UNITS = {"walk": "strides", "run": "strides", "trot": "strides", "hop": "hops", "fly": "wingbeats", "stand": "loops", "swim": "strokes"}
DEFAULT_RATE = {"walk": 0.9, "run": 1.6, "trot": 1.4, "hop": 1.0, "fly": 1.2, "stand": 0.25, "swim": 0.6}

# Rigs whose ground speed is worked out by hand, for feet that ground_travel() can't follow: with toes close together,
# it mistakes one for the next.
TRAVEL = {"enfield_monster": round(cf.ENF_HOP), "lake_mazaska_serpent": round(cf.MAZ_STEP / cf.MAZ_DUTY), "momo": 60,
          "chatawa_monster": 53, "boojum": 58, "derry_fairy": 19.4,
          "el_reno_chicken_man": round(cf.CHKN_STEP / cf.CHKN_DUTY),
          "devil_monkey": round(cf.DEVM_STEP / cf.DEVM_DUTY)}


def find(name):
    for prefix, rigs in (("cryptid", cf.CREATURES), ("animal", cf.ANIMALS)):
        if name in rigs:
            rig, kind, about = rigs[name]
            return prefix, rig, kind, about
    return None


def frame_svgs(rig):
    """Each frame's paths, without the preview's background and ground line."""
    out = []
    for i in range(cf.FRAMES):
        lines = rig(2 * math.pi * i / cf.FRAMES).svg().splitlines()[1:-1]
        out.append("\n".join(l for l in lines if not l.startswith(("<rect", "<line"))))
    return out


def ground_travel(svgs):
    """
    About how far the ground moves back under the creature in one cycle, in art units, from the
    points on the ground line in each frame: a planted foot's points shift back between frames.
    """
    def contacts(svg):
        # Every x,y pair in the path data: line and curve points, and the ends of arcs. Faint fills,
        # like mist lying on the ground, aren't feet, so they're left out.
        solid = "".join(p for p in svg.splitlines() if not re.search(r'(fill|stroke)-opacity="0(\.\d+)?"', p))
        pts = [(float(x), float(y)) for x, y in re.findall(r"(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)", solid)]
        return [p for p in pts if p[1] >= cf.GROUND - 1.0]

    shifts = []
    for i in range(cf.FRAMES):
        a, b = contacts(svgs[i]), contacts(svgs[(i + 1) % cf.FRAMES])
        for p in a:
            near = [q[0] - p[0] for q in b if abs(q[1] - p[1]) < 0.6 and 0 < q[0] - p[0] < 15]
            if near:
                shifts.append(min(near))
    return round(statistics.median(shifts) * cf.FRAMES) if len(shifts) >= 4 else 0


def build(name, prefix, rig, kind, about, review=""):
    svgs = frame_svgs(rig)
    travel = TRAVEL.get(name) or (ground_travel(svgs) if kind in ("walk", "run", "trot", "hop") else 0)
    stage = "".join(f'<g class="fn" data-i="{i}"{"" if i == 0 else " hidden"}>{s}</g>' for i, s in enumerate(svgs))
    strip = "".join(
        f'<button class="cell" data-i="{i}" aria-label="Frame {i + 1}"><svg viewBox="0 0 100 100">{s}</svg><span>{i + 1}</span></button>'
        for i, s in enumerate(svgs))
    title = name.replace("_", " ").title()
    files = f"{prefix}_{name}_{kind}_00.xml … _{cf.FRAMES - 1:02d}.xml"
    subs = {
        "%%TITLE%%": html.escape(title),
        "%%ABOUT%%": html.escape(about),
        "%%FILES%%": html.escape(files),
        "%%KIND%%": kind,
        "%%UNIT%%": UNITS[kind],
        "%%RATE%%": str(DEFAULT_RATE[kind]),
        "%%TRAVEL%%": str(travel),
        "%%MOVES%%": "checked" if travel else "",
        "%%FRAMES%%": str(cf.FRAMES),
        "%%STAGE%%": stage,
        "%%STRIP%%": strip,
        "%%REVIEW%%": review,
        "%%REVIEW_CSS%%": REVIEW_CSS,
    }
    page = TEMPLATE
    for k, v in subs.items():
        page = page.replace(k, v)
    return page


# ---- The review panel ------------------------------------------------------------------------------

def esc(s):
    return html.escape(str(s))


def load_review():
    if not os.path.exists(REVIEW):
        return None
    with open(REVIEW, encoding="utf-8") as fh:
        return json.load(fh)


def ids_for(name, prefix, data):
    """The creature ids in the game whose art is this rig, the way creatureFrames() maps them."""
    ids = []
    try:
        for creature, drawables in catalog.creature_art().items():
            if drawables and drawables[0].startswith(f"{prefix}_{name}_"):
                ids.append(creature)
    except (OSError, AttributeError):
        pass
    guess = name.replace("_", "-")
    if data and guess in data["creatures"] and guess not in ids:
        ids.insert(0, guess)
    # The creature the art was drawn for first, then the ones that borrow it.
    return sorted(set(ids), key=lambda i: (not (i.replace("-", "_").startswith(name) or name.startswith(i.replace("-", "_"))), i))


def rig_for_id(creature):
    """The rig behind a creature id's art, if it has one."""
    drawables = catalog.creature_art().get(creature) or []
    if drawables:
        m = re.match(r"(cryptid|animal)_(\w+?)_(walk|run|fly|stand|trot|hop|swim)_\d+$", drawables[0])
        if m and find(m.group(2)):
            return m.group(2)
    snake = creature.replace("-", "_")
    return snake if find(snake) else None


def trait_cell(value, answer_value, is_answer):
    if value is None:
        return '<td class="t none" title="No trait: this clue can\'t rule it out">—</td>'
    cls = "ans" if is_answer else ("same" if value == answer_value else "diff")
    tip = {"ans": "The answer's trait", "same": "Same as the answer: this clue can't rule it out",
           "diff": "Differs from the answer: this clue rules it out"}[cls]
    return f'<td class="t {cls}" title="{tip}">{esc(value)}</td>'


def clue_picture(clue_type, trait):
    """The clue's picture, embedded so the page stands alone, or a note on how to get it."""
    png = os.path.join(CLUE_ART, f"{clue_type}_{trait}.png")
    if not trait or not os.path.exists(png):
        return '<span class="note">No picture: run <code>just preview</code> to draw them.</span>'
    with open(png, "rb") as fh:
        data = base64.b64encode(fh.read()).decode()
    return f'<img class="clueimg" src="data:image/png;base64,{data}" alt="{esc(trait)}" loading="lazy">'


def case_html(case, data, copies):
    types = data["clueTypes"]
    states = data["states"]
    answer = next(g for g in case["guide"] if g["id"] == case_answer(case))
    names = {g["id"]: g["name"] for g in case["guide"]}
    where = ", ".join(sorted({c["state"] for c in copies}))
    regional = len(copies) > 1 or case["story"] != case["id"]
    clue_types = [c["type"] for c in case["clues"]]

    # How well the clues pin it down, across every hand a playthrough can deal.
    hands = case["hands"]
    loose = [h for h in hands if len(h["standing"]) > 1]
    twins = [g for g in case["guide"] if g["id"] != answer["id"] and all(
        g["traits"].get(t) is None or g["traits"].get(t) == answer["traits"].get(t) for t in clue_types)]
    flags = []
    if twins:
        flags.append(("bad", "No set of clues can tell it from " + ", ".join(esc(t["name"]) for t in twins) + "."))
    if loose:
        flags.append(("warn", f"{len(loose)} of {len(hands)} hands leave more than one suspect standing."))
    else:
        flags.append(("good", f"Every one of the {len(hands)} hands narrows it to the answer."))
    missing = [types[t] for t in types if t not in clue_types]
    if missing:
        flags.append(("warn", "No clue of type: " + ", ".join(missing) + "."))
    flag_html = "".join(f'<li class="flag {k}">{m}</li>' for k, m in flags)

    heads = "".join(f"<li>{esc(h)}</li>" for h in case["headlines"])
    teas = "".join(f"<li>{esc(t)}</li>" for t in case["teasers"])
    clues = "".join(
        f'<tr><th scope="row">{esc(types[c["type"]])}</th><td><span class="trait">{esc(c.get("trait", "—"))}</span></td>'
        f'<td>{esc(c["text"])}{"<div class=who>Handed over by " + esc(c["witness"]) + "</div>" if c.get("witness") else ""}</td>'
        f'<td>{clue_picture(c["type"], c.get("trait"))}</td></tr>'
        for c in case["clues"])
    cols = "".join(f'<th scope="col">{esc(types[t])}</th>' for t in clue_types)
    rows = ""
    for g in case["guide"]:
        is_answer = g["id"] == answer["id"]
        tag = ' <span class="tag">answer</span>' if is_answer else (' <span class="tag ord">ordinary</span>' if g.get("ordinary") else "")
        cells = "".join(trait_cell(g["traits"].get(t), answer["traits"].get(t), is_answer) for t in clue_types)
        rows += f'<tr class="{"answer" if is_answer else ""}"><th scope="row">{esc(g["name"])}{tag}</th>{cells}</tr>'
    hand_rows = ""
    for h in hands:
        left = [names[i] for i in h["standing"]]
        cls = "good" if len(left) == 1 else "warn"
        hand_rows += (f'<tr class="{cls}"><td>{" · ".join(esc(types[t]) for t in h["clues"])}</td>'
                      f'<td class="num">{len(left)}</td><td>{esc(", ".join(left))}</td></tr>')
    place = f' · {esc(case["place"])}' if case.get("place") else ""
    title = case["headlines"][0]
    where_label = f"Runs in {len(copies)} states" if len(copies) > 1 else esc(states.get(case["state"], case["state"]))
    guide_note = ""
    if regional and len(copies) > 1:
        guide_note = (f'<p class="note">A regional story: it runs in {esc(where)}. The field guide below is '
                      f'{esc(states.get(case["state"], case["state"]))}\'s; other states\' guides differ, see the table under it.</p>')
    return f"""
<details class="case"{" open" if not regional else ""}>
  <summary><span class="h">{esc(title)}</span><span class="meta">{where_label} · {esc(case["scene"].replace("_", " ").title())}{place} · <code>{esc(case["story"])}</code></span></summary>
  <ul class="flags">{flag_html}</ul>
  <div class="cols">
    <div><h4>Headlines</h4><ol class="list">{heads}</ol></div>
    <div><h4>Teasers</h4><ol class="list">{teas}</ol></div>
  </div>
  <h4>Lead</h4><p class="lead">{esc(case["lead"])}</p>
  <h4>Evidence</h4>
  <table class="clues"><thead><tr><th scope="col">Clue</th><th scope="col">Trait</th><th scope="col">What the player reads</th><th scope="col">What the player sees</th></tr></thead><tbody>{clues}</tbody></table>
  <h4>Field guide</h4>{guide_note}
  <div class="scroll"><table class="guide"><thead><tr><th scope="col">Suspect</th>{cols}</tr></thead><tbody>{rows}</tbody></table></div>
  <p class="note"><span class="key same">same</span> can't be ruled out by that clue · <span class="key diff">differs</span> ruled out · — no trait, can't be ruled out</p>
  <h4>Every hand of {data["cluesPerCase"]} clues</h4>
  <div class="scroll"><table class="hands"><thead><tr><th scope="col">Clues dealt</th><th scope="col">Left</th><th scope="col">Still standing</th></tr></thead><tbody>{hand_rows}</tbody></table></div>
  {regional_table(copies, data) if len(copies) > 1 else ""}
  <h4>Solved note</h4><p class="lead">{esc(case["solvedNote"])}</p>
</details>"""


def case_answer(case):
    # The case's answer is the creature whose page this is; the JSON lists cases under it.
    return case["_answer"]


def regional_table(copies, data):
    """For a story run in many states: how each state's guide fares, grouped where the guides match."""
    groups = {}
    for c in copies:
        key = tuple(g["id"] for g in c["guide"])
        groups.setdefault(key, []).append(c)
    rows = ""
    for key, cs in groups.items():
        c = cs[0]
        names = {g["id"]: g["name"] for g in c["guide"]}
        loose = [h for h in c["hands"] if len(h["standing"]) > 1]
        worst = max(c["hands"], key=lambda h: len(h["standing"]))
        cls = "good" if not loose else "warn"
        rows += (f'<tr class="{cls}"><td>{esc(", ".join(sorted(x["state"] for x in cs)))}</td><td class="num">{len(key)}</td>'
                 f'<td class="num">{len(loose)} of {len(c["hands"])}</td>'
                 f'<td>{esc(", ".join(names[i] for i in worst["standing"]))}</td></tr>')
    return (f'<h4>Across the states it runs in</h4><div class="scroll"><table class="hands"><thead><tr>'
            f'<th scope="col">States</th><th scope="col">Guide size</th><th scope="col">Loose hands</th>'
            f'<th scope="col">Worst hand leaves</th></tr></thead><tbody>{rows}</tbody></table></div>')


def creature_html(creature_id, data):
    c = data["creatures"].get(creature_id)
    if not c:
        return f'<section class="band"><div class="wrap"><h2>{esc(creature_id)}</h2><p class="note">Not in any field guide or case yet.</p></div></section>'
    types = data["clueTypes"]
    states = data["states"]
    main = c["entries"][0] if c["entries"] else {"name": creature_id, "entry": "", "traits": {}, "states": []}
    entries = ""
    for e in c["entries"]:
        traits = "".join(f'<li><span class="k">{esc(types[t])}</span> <span class="trait">{esc(v)}</span></li>' for t, v in e["traits"].items())
        in_states = ", ".join(e["states"])
        entries += (f'<div class="entry"><h4>{esc(e["name"])}{" <span class=\"tag ord\">ordinary</span>" if e.get("ordinary") else ""}</h4>'
                    f'<p>{esc(e["entry"])}</p><ul class="traits">{traits}</ul><p class="note">In the field guides of {esc(in_states) or "no state"}.</p></div>')
    lures = ", ".join(data["lures"][l] for l in c["lures"]) or "none set in Bait.kt"
    lore = "".join(f"<p>{esc(p)}</p>" for p in c["lore"]) or '<p class="note">No lore written yet (CreatureLore.kt).</p>'
    rng = f'<p class="note">Regional: ranges over {esc(", ".join(c["range"]))}.</p>' if c.get("range") else ""

    # One card per story: a regional story runs as a copy in each state.
    stories = {}
    for case in c["cases"]:
        case["_answer"] = creature_id
        stories.setdefault(case["story"], []).append(case)
    cases = "".join(case_html(cs[0], data, cs) for cs in stories.values()) or '<p class="note">No case ends on it yet.</p>'
    count = f'{len(stories)} {"story" if len(stories) == 1 else "stories"}, {len(c["cases"])} {"case" if len(c["cases"]) == 1 else "cases"}'
    return f"""
<section class="band review" id="{esc(creature_id)}">
  <div class="wrap">
    <h2>{esc(main["name"])} <code class="id">{esc(creature_id)}</code></h2>
    <div class="cols">
      <div>{entries}{rng}<p><span class="k">Lures</span> {esc(lures)}</p></div>
      <div><h4>Lore</h4><div class="lore">{lore}</div><p class="note">The journal unlocks one paragraph per rank.</p></div>
    </div>
    <h3>Cases <span class="count">{count}</span></h3>
    {cases}
  </div>
</section>"""


def review_html(ids, data):
    if data is None:
        return ('<section class="band review"><div class="wrap"><h2>Cases and evidence</h2><p class="note">'
                'No case data yet. Run <code>just preview</code> (it writes shared/build/cryptid-review.json first).</p></div></section>')
    if not ids:
        return ('<section class="band review"><div class="wrap"><h2>Cases and evidence</h2><p class="note">'
                'No creature in the game uses this art yet: map its id in creatureFrames() in EncounterScreen.kt.</p></div></section>')
    nav = ""
    if len(ids) > 1:
        nav = ('<nav class="band jump"><div class="wrap"><span class="k">Creatures using this art</span> '
               + " ".join(f'<a href="#{esc(i)}">{esc(data["creatures"].get(i, {}).get("entries", [{}])[0].get("name", i) if data["creatures"].get(i, {}).get("entries") else i)}</a>' for i in ids)
               + "</div></nav>")
    return nav + "".join(creature_html(i, data) for i in ids)


REVIEW_CSS = """
.review h2{margin-bottom:18px}.review h3{font-family:Georgia,serif;font-size:22px;margin:28px 0 12px}
.review h4{font:600 13px system-ui,sans-serif;letter-spacing:.06em;text-transform:uppercase;color:var(--soft);margin:20px 0 8px}
.review+.review{border-top:1px solid light-dark(#cdd3d0,#26322f)}
code.id{font-size:15px;color:var(--soft);font-weight:400}
.cols{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:12px 36px}
.entry p{margin:4px 0 8px;max-width:72ch}.lore p{margin:0 0 10px;max-width:72ch}
.traits{list-style:none;padding:0;margin:0;display:flex;flex-wrap:wrap;gap:6px}
.traits li{background:light-dark(#dfe4e1,#1b2523);border-radius:6px;padding:3px 9px;font-size:14px}
.k{color:var(--soft);font-size:14px}
.trait{font-family:ui-monospace,monospace;font-size:13px;background:light-dark(#efe4c4,#3a3220);color:light-dark(#5b4410,#f2d58b);padding:1px 7px;border-radius:5px}
.tag{font:600 11px system-ui;text-transform:uppercase;letter-spacing:.05em;background:#F2C14E;color:#2a2208;border-radius:4px;padding:1px 6px;margin-left:6px;vertical-align:2px}
.tag.ord{background:light-dark(#cdd3d0,#33403d);color:var(--ink)}
.count{font:400 15px system-ui;color:var(--soft)}
details.case{border:1px solid light-dark(#cdd3d0,#26322f);border-radius:10px;margin:12px 0;background:light-dark(#f3f5f4,#141d1c)}
details.case>summary{cursor:pointer;padding:14px 18px;display:flex;flex-wrap:wrap;gap:4px 14px;align-items:baseline;min-height:44px}
details.case>summary .h{font:600 18px Georgia,serif}
details.case>summary .meta{color:var(--soft);font-size:14px}
details.case[open]>summary{border-bottom:1px solid light-dark(#cdd3d0,#26322f)}
details.case>:not(summary){margin-left:18px;margin-right:18px}
details.case>:last-child{margin-bottom:18px}
details.case>table{width:calc(100% - 36px)}
.list{margin:0;padding-left:22px}.list li{margin:2px 0}
.lead{max-width:80ch;margin:0}
.flags{list-style:none;padding:0;margin:14px 18px 0;display:flex;flex-direction:column;gap:6px}
.flag{padding:6px 12px;border-radius:6px;font-size:15px;border-left:4px solid}
.flag.good{border-color:#5d9b6b;background:light-dark(#e3efe5,#17271b)}
.flag.warn{border-color:#d9a43a;background:light-dark(#f6ecd6,#2a2414)}
.flag.bad{border-color:#c4574a;background:light-dark(#f5dfdc,#2e1a17)}
.scroll{overflow-x:auto}
table{border-collapse:collapse;width:100%;font-size:15px}
.clueimg{display:block;width:220px;max-width:40vw;height:auto;border-radius:6px}
th,td{text-align:left;vertical-align:top;padding:7px 10px;border-bottom:1px solid light-dark(#dde2df,#222d2b)}
thead th{font:600 13px system-ui;color:var(--soft);border-bottom-width:2px}
table.clues th[scope=row]{white-space:nowrap;font-weight:600}
table.clues td:nth-child(2){white-space:nowrap}
.who{color:var(--soft);font-size:14px;margin-top:3px}
td.t{font-family:ui-monospace,monospace;font-size:13px;white-space:nowrap}
td.ans{background:light-dark(#efe4c4,#3a3220);font-weight:700}
td.same{background:light-dark(#f6ecd6,#2a2414)}
td.diff{color:light-dark(#7c8784,#6b7673)}
td.none{color:var(--soft)}
tr.answer th{font-weight:700}
.key{font-family:ui-monospace,monospace;font-size:12px;padding:1px 6px;border-radius:4px}
.key.same{background:light-dark(#f6ecd6,#2a2414)}.key.diff{color:light-dark(#7c8784,#6b7673);border:1px solid currentColor}
table.hands tr.warn td:first-child{border-left:3px solid #d9a43a}
table.hands tr.good td:first-child{border-left:3px solid #5d9b6b}
td.num{font-variant-numeric:tabular-nums;text-align:right;width:4em}
nav.jump{padding-top:16px;padding-bottom:16px;background:light-dark(#dfe4e1,#141d1c)}
nav.jump a{color:inherit;margin-right:14px;display:inline-block;min-height:32px;line-height:32px}
"""


def review_only(name, review):
    """A page for a creature with no rig of its own (hand-drawn or borrowed art): just the review."""
    head = TEMPLATE.split("<body>")[0].replace("%%TITLE%%", esc(name)).replace("%%REVIEW_CSS%%", REVIEW_CSS)
    return (head + f'<body><header class="band hero"><div class="wrap"><h1>{esc(name)}</h1>'
            '<p>No rig in tools/cryptid_frames.py draws this creature, so there\'s no animation here.</p></div></header>'
            + review + "</body></html>")


def main():
    args = sys.argv[1:]
    names = [a for i, a in enumerate(args) if not a.startswith("--") and (i == 0 or args[i - 1] != "--out")]
    if not names:
        print("Creatures: " + ", ".join(cf.CREATURES))
        print("Animals:   " + ", ".join(cf.ANIMALS))
        print("Or a creature id from the game, like specter-moose: run `just cryptids` for those with art.")
        print("Usage: python3 tools/creature_page.py NAME [--out FILE] [--open]")
        return 0
    name = names[0]
    data = load_review()
    found = find(name)
    rig_name = name
    if found:
        ids = ids_for(name, found[0], data)
    elif data and name in data["creatures"]:
        # A creature id: show its rig's animation if it has one, and its own cases first.
        rig = rig_for_id(name)
        ids = [name]
        if rig:
            found, rig_name = find(rig), rig
            ids += [i for i in ids_for(rig, found[0], data) if i != name]
    else:
        print(f"No rig or creature called {name}. Run with no name to list them.", file=sys.stderr)
        return 1
    review = review_html(ids, data)
    out = args[args.index("--out") + 1] if "--out" in args else os.path.join(OUT_DIR, f"{name}.html")
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    with open(out, "w") as fh:
        if found:
            fh.write(build(rig_name, *found, review=review))
        else:
            title = data["creatures"][name]["entries"][0]["name"] if data["creatures"][name]["entries"] else name
            fh.write(review_only(title, review))
    print(os.path.abspath(out))
    if "--open" in args:
        subprocess.Popen(["xdg-open", os.path.abspath(out)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    return 0


TEMPLATE = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>%%TITLE%% preview</title>
<style>
:root{color-scheme:light dark;--bg:light-dark(#e9ecea,#101716);--ink:light-dark(#121a19,#e6e2d6);--soft:light-dark(#4c5856,#a6aca3);--amber:#F2C14E}
*{box-sizing:border-box;min-width:0}
body{margin:0;background:var(--bg);color:var(--ink);font:16px/1.55 system-ui,sans-serif;overflow-x:clip}
h1,h2{font-family:Georgia,serif;line-height:1.05;margin:0}
h1{font-size:clamp(30px,5vw,46px);color:#efe9da}
h2{font-size:clamp(22px,3vw,28px);margin-bottom:12px}
.band{padding:clamp(24px,4vw,48px) max(5vw,16px)}
.wrap{max-width:1240px;margin:0 auto}
.hero{background:#0d1514;color:#d9d4c6}
.hero p{max-width:70ch;color:#b8b5aa;margin:8px 0 20px}
.hero code{color:#d9d4c6}
.stage{width:100%;aspect-ratio:3/1.15;border-radius:10px;overflow:hidden;display:block;background:#6E7F86}
@media(max-width:600px){.stage{aspect-ratio:1.5/1}}
.controls{display:flex;flex-wrap:wrap;gap:12px 20px;align-items:center;margin-top:16px}
button{font:600 16px system-ui,sans-serif;min-height:44px;padding:0 18px;border-radius:8px;border:1px solid #3d4b48;background:#1c2725;color:#efe9da;cursor:pointer}
button:focus-visible,input:focus-visible{outline:2px solid var(--amber);outline-offset:2px}
.controls label{display:flex;align-items:center;gap:10px;color:#cfcabd}
input[type=range]{width:150px;height:44px;accent-color:var(--amber)}
input[type=checkbox]{width:20px;height:20px;accent-color:var(--amber)}
.readout{font-variant-numeric:tabular-nums;color:#9c998f;white-space:nowrap}
.strip{display:grid;grid-template-columns:repeat(8,minmax(0,1fr));gap:8px}
@media(max-width:700px){.strip{grid-template-columns:repeat(4,minmax(0,1fr))}}
.cell{padding:0;min-height:0;background:#6E7F86;border:2px solid transparent;border-radius:8px;overflow:hidden;position:relative}
.cell svg{display:block;width:100%;aspect-ratio:1}
.cell span{position:absolute;left:6px;top:4px;font-size:13px;color:#e9e4d6;font-variant-numeric:tabular-nums}
.cell.on{border-color:var(--amber)}
g[hidden]{display:none}
.note{color:var(--soft);font-size:14px;margin-top:14px}
%%REVIEW_CSS%%
</style>
</head>
<body>
<header class="band hero">
  <div class="wrap">
    <h1>%%TITLE%%</h1>
    <p>%%ABOUT%% Drawn by <code>tools/cryptid_frames.py</code> as <code>%%FILES%%</code>.</p>
    <svg class="stage" id="stage" viewBox="0 0 300 115" preserveAspectRatio="xMidYMax slice" role="img" aria-label="%%TITLE%% animated in a moonlit forest">
      <defs>
        <linearGradient id="sky" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#3f4e55"/><stop offset=".75" stop-color="#6E7F86"/><stop offset="1" stop-color="#7d8c8f"/></linearGradient>
        <radialGradient id="glow"><stop offset="0" stop-color="#efe8d6" stop-opacity=".55"/><stop offset="1" stop-color="#efe8d6" stop-opacity="0"/></radialGradient>
        <path id="fir" d="M0,0L-5,9H-2.5L-8,19H-3.5L-11,31H-2V36H2V31H11L3.5,19H8L2.5,9H5Z"/>
      </defs>
      <rect width="300" height="115" fill="url(#sky)"/>
      <circle cx="232" cy="24" r="22" fill="url(#glow)"/>
      <circle cx="232" cy="24" r="7" fill="#e8e1cf"/>
      <g id="farTrees" fill="#4a5a5e"></g>
      <g id="nearTrees" fill="#2b3836"></g>
      <rect y="95" width="300" height="20" fill="#25302e"/>
      <g id="grass" stroke="#3a4743" stroke-width=".6" stroke-linecap="round"></g>
      <svg x="100" y="0" width="100" height="100" viewBox="0 0 100 100" overflow="visible">%%STAGE%%</svg>
    </svg>
    <div class="controls">
      <button id="play" aria-pressed="true">Pause</button>
      <button id="step">Next frame</button>
      <label>Speed <input id="speed" type="range" min="0.1" max="3" step="0.1" value="%%RATE%%"> <span class="readout" id="spd"></span></label>
      <label><input id="scroll" type="checkbox" %%MOVES%%> Move the forest</label>
      <label>Ground <input id="travel" type="range" min="0" max="300" step="1" value="%%TRAVEL%%"> <span class="readout" id="trv"></span></label>
      <span class="readout" id="fno"></span>
    </div>
  </div>
</header>

<section class="band">
  <div class="wrap">
    <h2>All %%FRAMES%% frames</h2>
    <div class="strip" id="strip">%%STRIP%%</div>
    <p class="note">One full cycle. Pick a frame to pause on it. Ground is how far the forest moves per cycle, in the art's 100-unit box; it starts at an estimate from the feet on the ground line.</p>
  </div>
</section>

%%REVIEW%%

<script>
{
const N = %%FRAMES%%, UNIT = '%%UNIT%%';
const groups = [...document.querySelectorAll('.fn')], cells = [...document.querySelectorAll('.cell')];
const playBtn = document.getElementById('play'), stepBtn = document.getElementById('step');
const speed = document.getElementById('speed'), spd = document.getElementById('spd');
const travelIn = document.getElementById('travel'), trv = document.getElementById('trv');
const scrollBox = document.getElementById('scroll'), fno = document.getElementById('fno');
const far = document.getElementById('farTrees'), near = document.getElementById('nearTrees'), grass = document.getElementById('grass');

const rnd = (s => () => (s = (s * 16807) % 2147483647) / 2147483647)(7);
let farHtml = '', nearHtml = '', grassHtml = '';
for (let x = 0; x < 300; x += 14 + rnd() * 10) {
  const s = 1.1 + rnd() * .7;
  farHtml += `<use href="#fir" transform="translate(${x.toFixed(1)},${(95 - 36 * s).toFixed(1)}) scale(${s.toFixed(2)})"/>`;
}
for (let x = 10; x < 300; x += 55 + rnd() * 40) {
  const s = 2.2 + rnd() * .6;
  nearHtml += `<use href="#fir" transform="translate(${x.toFixed(1)},${(97 - 36 * s).toFixed(1)}) scale(${s.toFixed(2)})"/>`;
}
for (let x = 0; x < 300; x += 3 + rnd() * 4) {
  const y = 96 + rnd() * 15;
  grassHtml += `<path d="M${x.toFixed(1)},${y.toFixed(1)}l${(rnd() - .5).toFixed(2)},-${(1 + rnd() * 1.5).toFixed(2)}"/>`;
}
const twice = h => `<g>${h}</g><g transform="translate(300,0)">${h}</g>`;
far.innerHTML = twice(farHtml); near.innerHTML = twice(nearHtml); grass.innerHTML = twice(grassHtml);

let playing = !matchMedia('(prefers-reduced-motion: reduce)').matches, phase = 0, shown = -1, last = null, moved = 0;

function show(i) {
  if (i === shown) return;
  groups.forEach((g, k) => g.toggleAttribute('hidden', k !== i));
  cells.forEach((c, k) => c.classList.toggle('on', k === i));
  fno.textContent = `Frame ${i + 1} of ${N}`;
  shown = i;
}
function scenery() {
  const wrap = v => -(((v % 300) + 300) % 300);
  const on = scrollBox.checked;
  far.setAttribute('transform', on ? `translate(${wrap(moved * .25).toFixed(2)},0)` : '');
  near.setAttribute('transform', on ? `translate(${wrap(moved * .6).toFixed(2)},0)` : '');
  grass.setAttribute('transform', on ? `translate(${wrap(moved).toFixed(2)},0)` : '');
}
function advance(cycles) {
  phase = (((phase + cycles) % 1) + 1) % 1;
  moved -= cycles * +travelIn.value; // the creature faces left, so the ground slides right
  scenery();
}
function tick(t) {
  if (last !== null && playing) advance(+speed.value * Math.min(.1, (t - last) / 1000));
  last = t;
  show(Math.floor(phase * N) % N);
  requestAnimationFrame(tick);
}
function setPlaying(p) {
  playing = p;
  playBtn.textContent = p ? 'Pause' : 'Play';
  playBtn.setAttribute('aria-pressed', String(p));
}
function labels() {
  spd.textContent = `${(+speed.value).toFixed(1)} ${UNIT}/s`;
  trv.textContent = `${travelIn.value} units`;
}
playBtn.addEventListener('click', () => setPlaying(!playing));
stepBtn.addEventListener('click', () => { setPlaying(false); advance((shown + 1) / N - phase); });
cells.forEach((c, k) => c.addEventListener('click', () => { setPlaying(false); phase = k / N; }));
speed.addEventListener('input', labels);
travelIn.addEventListener('input', labels);
scrollBox.addEventListener('change', scenery);
labels(); setPlaying(playing); show(0);
requestAnimationFrame(tick);
}
</script>
</body>
</html>
"""

if __name__ == "__main__":
    sys.exit(main())

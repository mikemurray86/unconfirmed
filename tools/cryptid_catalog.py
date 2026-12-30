#!/usr/bin/env python3
"""
Builds a web page of every cryptid in the game, for deciding what to work on next.

Each creature gets a card with its animation, where it's reported (its own entry in a state's field
guide, or a regional creature that ranges over many), the cases that end on it, and which bait draws
it in and which put it off. Above the cards, a map of the states shaded by how many creatures each
field guide holds, counting all of them, only local ones or only regional ones, with the least covered
states listed beside it.

The game data comes from shared/build/cryptid-catalog.json, which CatalogExportTest writes from the
real cases. The art is the drawables the app ships, matched to each creature the way
creatureFrames() in EncounterScreen.kt matches them, so the page shows what a player sees.

Run from the project root:  just cryptid-catalog
Or, once the JSON is written:  python3 tools/cryptid_catalog.py [--out FILE] [--open]
The page goes to build/cryptid-catalog.html unless --out says otherwise.
"""

import datetime
import html
import json
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = os.path.join(ROOT, "shared", "build", "cryptid-catalog.json")
UI = os.path.join(ROOT, "app", "src", "main", "kotlin", "app", "unconfirmed", "game", "ui")
DRAWABLES = os.path.join(ROOT, "app", "src", "main", "res", "drawable")
OUT = os.path.join(ROOT, "build", "cryptid-catalog.html")
ANDROID = "{http://schemas.android.com/apk/res/android}"

# How quickly each kind of art plays, in cycles a second, as in creature_page.py.
RATE = {"walk": 0.9, "run": 1.6, "trot": 1.4, "hop": 1.0, "fly": 1.2, "stand": 0.25, "swim": 0.6, "still": 0}
MOTION = {"walk": "Walks", "run": "Runs", "trot": "Trots", "hop": "Hops", "fly": "Flies", "stand": "Stands watch", "swim": "Swims", "still": "Swims"}


def read(path):
    with open(path, encoding="utf-8") as fh:
        return fh.read()


def frame_lists():
    """CreatureFrames.kt's lists, by name: bigfoot -> [cryptid_bigfoot_walk_00, ...]."""
    lists = {}
    for name, body in re.findall(r"val (\w+) = listOf\((.*?)\)", read(os.path.join(UI, "CreatureFrames.kt")), re.S):
        lists[name] = re.findall(r"R\.drawable\.(\w+)", body)
    return lists


def creature_art():
    """Each creature id's drawables, from the creatureFrames() lookup in EncounterScreen.kt."""
    source = read(os.path.join(UI, "EncounterScreen.kt"))
    block = re.search(r"^fun creatureFrames\(.*?^}", source, re.S | re.M).group(0)
    lists = frame_lists()
    art = {}
    for ids, target in re.findall(r'^\s*((?:"[a-z-]+",?\s*)+)->\s*(.+)$', block, re.M):
        named = re.match(r"CreatureFrames\.(\w+)", target)
        drawables = lists.get(named.group(1), []) if named else re.findall(r"R\.drawable\.(\w+)", target)
        for creature in re.findall(r'"([a-z-]+)"', ids):
            art[creature] = drawables
    return art


def color(value, alpha):
    """An Android colour, #RGB, #RRGGBB or #AARRGGBB, as an SVG colour and opacity."""
    value = value.lstrip("#")
    if len(value) == 3:
        value = "".join(c * 2 for c in value)
    if len(value) == 8:
        alpha *= int(value[:2], 16) / 255
        value = value[2:]
    return f"#{value}", round(alpha, 3)


def drawable_svg(name):
    """A vector drawable's paths as SVG, in its 100-unit box."""
    out = []
    for path in ET.parse(os.path.join(DRAWABLES, f"{name}.xml")).getroot().iter("path"):
        a = {k.replace(ANDROID, ""): v for k, v in path.attrib.items()}
        d = html.escape(a.get("pathData", ""))
        if "fillColor" in a:
            fill, opacity = color(a["fillColor"], float(a.get("fillAlpha", 1)))
            out.append(f'<path d="{d}" fill="{fill}" fill-opacity="{opacity}"/>')
        if "strokeColor" in a:
            stroke, opacity = color(a["strokeColor"], float(a.get("strokeAlpha", 1)))
            out.append(
                f'<path d="{d}" fill="none" stroke="{stroke}" stroke-opacity="{opacity}" '
                f'stroke-width="{a.get("strokeWidth", 1)}" stroke-linecap="{a.get("strokeLineCap", "butt")}" '
                f'stroke-linejoin="{a.get("strokeLineJoin", "miter")}"/>'
            )
    return "".join(out)


def kind_of(drawables):
    if len(drawables) <= 1:
        return "still"
    match = re.search(r"_(walk|run|trot|hop|fly|stand|swim)_\d+$", drawables[0])
    return match.group(1) if match else "walk"


# ---- The coverage map -----------------------------------------------------------------------------
# The game's own state borders, projected Albers equal-area as US maps usually are, with Alaska and
# Hawaii moved down to the bottom left. Small eastern states also get a labelled box out in the
# Atlantic, as they're too small to point at.

BORDERS = os.path.join(ROOT, "shared", "src", "main", "resources", "state_borders.bin")
MAP_W, MAP_H = 960, 600
CALLOUTS = ["VT", "NH", "MA", "RI", "CT", "NJ", "DE", "MD"]


def read_borders():
    """Each state's rings of (longitude, latitude), from the file tools/state_borders.py writes."""
    import struct
    data = open(BORDERS, "rb").read()
    if data[:4] != b"USST":
        raise ValueError(f"{BORDERS} isn't a state borders file")
    count = struct.unpack_from(">H", data, 5)[0]
    at = 7
    states = {}
    for _ in range(count):
        code = data[at:at + 2].decode("ascii")
        rings = struct.unpack_from(">H", data, at + 2)[0]
        at += 4
        out = []
        for _ in range(rings):
            n = struct.unpack_from(">H", data, at)[0]
            at += 2
            pts = struct.unpack_from(f">{2 * n}i", data, at)
            at += 8 * n
            out.append([(pts[i] / 1e5, pts[i + 1] / 1e5) for i in range(0, 2 * n, 2)])
        states[code] = out
    return states


def albers(lon0, lat0, lat1, lat2):
    import math
    p0, p1, p2 = (math.radians(v) for v in (lat0, lat1, lat2))
    n = (math.sin(p1) + math.sin(p2)) / 2
    c = math.cos(p1) ** 2 + 2 * n * math.sin(p1)
    rho0 = math.sqrt(c - 2 * n * math.sin(p0)) / n

    def project(lon, lat):
        rho = math.sqrt(c - 2 * n * math.sin(math.radians(lat))) / n
        theta = n * math.radians(lon - lon0)
        return rho * math.sin(theta), -(rho0 - rho * math.cos(theta))
    return project


def fit(rings, box):
    """Scales and moves projected rings into box (x0, y0, x1, y1), keeping their shape."""
    xs = [x for r in rings for x, _ in r]
    ys = [y for r in rings for _, y in r]
    x0, y0, x1, y1 = box
    k = min((x1 - x0) / (max(xs) - min(xs)), (y1 - y0) / (max(ys) - min(ys)))
    ox = x0 + ((x1 - x0) - (max(xs) - min(xs)) * k) / 2 - min(xs) * k
    oy = y0 + ((y1 - y0) - (max(ys) - min(ys)) * k) / 2 - min(ys) * k
    return lambda p: (p[0] * k + ox, p[1] * k + oy)


def state_paths():
    """SVG path data for each state, in a MAP_W by MAP_H box, and where each state's middle is."""
    borders = read_borders()
    groups = {
        "AK": (albers(-154, 50, 55, 65), (20, 425, 225, 590)),
        "HI": (albers(-157, 19, 8, 18), (235, 500, 345, 585)),
    }
    conus = albers(-96, 37.5, 29.5, 45.5)
    projected = {}
    for code, rings in borders.items():
        project = groups[code][0] if code in groups else conus
        projected[code] = [[project(lon, lat) for lon, lat in ring] for ring in rings]
    main = fit([r for code, rings in projected.items() if code not in groups for r in rings], (10, 10, 870, 590))
    place = {code: fit(projected[code], box) for code, (_, box) in groups.items()}
    paths, middles = {}, {}
    for code, rings in projected.items():
        to = place.get(code, main)
        d = []
        biggest = None
        for ring in rings:
            pts = [to(p) for p in ring]
            kept = [pts[0]]
            for p in pts[1:]:
                if abs(p[0] - kept[-1][0]) + abs(p[1] - kept[-1][1]) > 0.9:
                    kept.append(p)
            if len(kept) < 3:
                continue
            d.append("M" + "L".join(f"{x:.1f},{y:.1f}" for x, y in kept) + "Z")
            if biggest is None or len(kept) > len(biggest):
                biggest = kept
        paths[code] = "".join(d)
        xs, ys = [x for x, _ in biggest], [y for _, y in biggest]
        middles[code] = ((min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2)
    return paths, middles


def map_svg(states):
    """The map's states, and boxes for the small eastern ones, each tagged with its code."""
    paths, middles = state_paths()
    out = []
    for code in sorted(paths):
        name = states.get(code, {}).get("name")
        attrs = f'data-state="{code}" tabindex="0" role="button" aria-label="{html.escape(name)}"' if name else 'class="off"'
        out.append(f'<path d="{paths[code]}" {attrs}/>')
    for i, code in enumerate(c for c in CALLOUTS if c in paths and c in states):
        y = 150 + i * 30
        mx, my = middles[code]
        out.append(f'<line x1="{mx:.1f}" y1="{my:.1f}" x2="900" y2="{y + 11}" class="lead"/>'
                   f'<rect x="900" y="{y}" width="42" height="22" rx="4" data-state="{code}" data-box="1" tabindex="-1"/>'
                   f'<text x="921" y="{y + 15.5}" text-anchor="middle">{code}</text>')
    return "".join(out)


def build(data):
    lures = {lure["id"]: lure for lure in data["lures"]}
    states = {state["code"]: state for state in data["states"]}
    creatures = data["creatures"]
    art_by_creature = creature_art()

    # Each set of drawables once, keyed by its first frame, and who uses it.
    art = {}
    users = {}
    for creature in creatures:
        drawables = art_by_creature.get(creature["id"])
        if not drawables:
            continue
        key = drawables[0]
        if key not in art:
            art[key] = {"kind": kind_of(drawables), "frames": [drawable_svg(d) for d in drawables]}
        users.setdefault(key, []).append(creature["id"])

    names = {c["id"]: c["entries"][0]["name"] for c in creatures}

    def owner(key):
        """Who the art was drawn for: the creature its drawables are named after, like billiwhack-monster for cryptid_billiwhack_walk."""
        rig = re.sub(r"^cryptid_|_(walk|run|trot|hop|fly|stand|swim)_\d+$", "", key)
        ids = users[key]
        return next((i for i in ids if i.replace("-", "_").startswith(rig) or rig.startswith(i.replace("-", "_"))),
                    next((i for i in ids if rig in i.replace("-", "_")), ids[0]))

    owners = {key: owner(key) for key in users}
    cards = []
    for c in creatures:
        drawables = art_by_creature.get(c["id"])
        key = drawables[0] if drawables else None
        main = next((e for e in c["entries"] if e["regional"]), c["entries"][0])
        guide_states = sorted({s for e in c["entries"] for s in e["states"]})
        case_states = sorted({case["state"] for case in c["cases"]})
        cards.append({
            "id": c["id"],
            "name": main["name"],
            "aliases": sorted({e["name"] for e in c["entries"]} - {main["name"]}),
            "entry": main["entry"],
            "traits": main["traits"],
            "entries": c["entries"],
            "range": c.get("range", []),
            "own": sorted({s for e in c["entries"] if not e["regional"] for s in e["states"]}),
            "guideStates": guide_states,
            "caseStates": case_states,
            "idleStates": [s for s in guide_states if s not in case_states],
            "cases": c["cases"],
            "lures": c["lures"],
            "art": key,
            "kind": art[key]["kind"] if key else None,
            "sharesWith": [names.get(u, u) for u in users.get(key, []) if u != c["id"]] if key else [],
            "borrowsFrom": names.get(owners[key]) if key and owners[key] != c["id"] else None,
        })

    no_case = [c for c in cards if not c["cases"]]
    rows = []
    for code in sorted(states):
        s = states[code]
        guide = s["guide"]
        local = [i for i in guide if any(code in e["states"] and not e["regional"] for c in creatures if c["id"] == i for e in c["entries"])]
        regional = [i for i in guide if i not in local]
        rows.append({
            "code": code,
            "name": s["name"],
            "region": s["region"].title(),
            "guide": len(guide),
            "local": len(local),
            "regional": len(regional),
            "localNames": sorted(names.get(i, i) for i in local),
            "regionalNames": sorted(names.get(i, i) for i in regional),
            "answers": len(s["answers"]),
            "cases": s["cases"],
            "playable": len(guide) >= data["minFieldGuide"],
        })

    total_cases = sum(s["cases"] for s in states.values())
    with_cases = len(cards) - len(no_case)
    regional = sum(1 for c in cards if c["range"])
    payload = {"cards": cards, "art": art, "lures": lures, "states": {k: v["name"] for k, v in states.items()}, "rows": rows,
               "rate": RATE, "motion": MOTION}
    script = json.dumps(payload, separators=(",", ":")).replace("</", "<\\/")
    state_options = "".join(
        f'<option value="{code}">{html.escape(states[code]["name"])}</option>' for code in sorted(states, key=lambda k: states[k]["name"])
    )
    subs = {
        "%%GENERATED%%": datetime.datetime.now().strftime("%-d %B %Y, %H:%M"),
        "%%CREATURES%%": str(len(cards)),
        "%%WITH_CASES%%": str(with_cases),
        "%%REGIONAL%%": str(regional),
        "%%CASES%%": str(total_cases),
        "%%STATES%%": str(sum(1 for r in rows if r["cases"])),
        "%%MAP%%": map_svg(states),
        "%%STATE_OPTIONS%%": state_options,
        "%%DATA%%": script,
    }
    page = TEMPLATE
    for k, v in subs.items():
        page = page.replace(k, v)
    return page


def main():
    args = sys.argv[1:]
    if not os.path.exists(DATA):
        print(f"{DATA} is missing. Run `just cryptid-catalog`, which writes it first.", file=sys.stderr)
        return 1
    out = args[args.index("--out") + 1] if "--out" in args else OUT
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    with open(out, "w", encoding="utf-8") as fh:
        fh.write(build(json.loads(read(DATA))))
    print(os.path.abspath(out))
    if "--open" in args:
        subprocess.Popen(["xdg-open", os.path.abspath(out)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    return 0


TEMPLATE = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Cryptid catalog</title>
<style>
:root{color-scheme:light dark;--bg:light-dark(#e9ecea,#101716);--card:light-dark(#f7f8f6,#18211f);--line:light-dark(#cfd5d2,#2c3835);
  --ink:light-dark(#121a19,#e6e2d6);--soft:light-dark(#4c5856,#a6aca3);--amber:#F2C14E;--good:light-dark(#2f6b3f,#8fc79c);--bad:light-dark(#9b3a2a,#e59a88)}
*{box-sizing:border-box;min-width:0}
body{margin:0;background:var(--bg);color:var(--ink);font:16px/1.55 system-ui,sans-serif;overflow-x:clip}
h1,h2{font-family:Georgia,serif;line-height:1.1;margin:0}
h1{font-size:clamp(32px,5vw,48px);color:#efe9da}
h2{font-size:clamp(24px,3vw,30px);margin-bottom:6px}
h3{font-size:16px;margin:0 0 8px}
.band{padding:clamp(24px,4vw,44px) max(5vw,16px)}
.wrap{max-width:1320px;margin:0 auto}
.hero{background:#0d1514;color:#d9d4c6}
.hero p{max-width:75ch;color:#b8b5aa;margin:8px 0 0}
.hero code{color:#d9d4c6}
.stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:12px;margin-top:24px}
.stat{background:#17211f;border:1px solid #26332f;border-radius:10px;padding:14px 16px}
.stat b{display:block;font:700 30px/1.1 Georgia,serif;color:#efe9da;font-variant-numeric:tabular-nums}
.stat span{color:#a6aca3;font-size:14px}
.lede{color:var(--soft);margin:0 0 20px;max-width:75ch}
.gaps{display:grid;grid-template-columns:repeat(auto-fit,minmax(300px,1fr));gap:16px;align-items:start}
.gap{background:var(--card);border:1px solid var(--line);border-radius:10px;padding:16px}
.count{display:inline-block;min-width:26px;padding:0 8px;border-radius:99px;background:var(--line);text-align:center;font-variant-numeric:tabular-nums}
.ok{color:var(--good);margin:0}
.chips{display:flex;flex-wrap:wrap;gap:6px}
.chip{font:14px system-ui,sans-serif;padding:4px 10px;min-height:32px;border-radius:99px;border:1px solid var(--line);background:transparent;color:var(--ink)}
button.chip{cursor:pointer}
button.chip:hover{border-color:var(--amber)}
.chip.dim{color:var(--soft);text-decoration:line-through;text-decoration-color:var(--bad)}
.chip.good{border-color:var(--good);color:var(--good);font-weight:600}
.chip.case{border-color:var(--amber)}
button:focus-visible,select:focus-visible,input:focus-visible,summary:focus-visible{outline:2px solid var(--amber);outline-offset:2px}
.tablewrap{overflow-x:auto;border:1px solid var(--line);border-radius:10px;max-height:520px;overflow-y:auto}
table{border-collapse:collapse;width:100%;font-variant-numeric:tabular-nums;background:var(--card)}
th,td{padding:8px 12px;text-align:left;border-bottom:1px solid var(--line);white-space:nowrap}
th{position:sticky;top:0;background:var(--card);z-index:1}
th button{all:unset;cursor:pointer;font-weight:700}
th button::after{content:attr(data-dir);margin-left:4px;color:var(--soft)}
td.num,th.num{text-align:right}
tr.warn td{color:var(--bad)}
tr.thin td:nth-child(5){color:var(--bad);font-weight:700}
tbody tr{cursor:pointer}
tbody tr:hover{background:color-mix(in srgb,var(--amber) 10%,transparent)}
.toolbar{display:flex;flex-wrap:wrap;gap:12px 16px;align-items:end;margin-bottom:20px}
.toolbar label{display:flex;flex-direction:column;gap:4px;font-size:14px;color:var(--soft)}
input[type=search],select{font:16px system-ui,sans-serif;min-height:44px;padding:0 12px;border-radius:8px;border:1px solid var(--line);background:var(--card);color:var(--ink)}
input[type=search]{width:min(320px,80vw)}
.shown{color:var(--soft);margin-left:auto;font-variant-numeric:tabular-nums}
.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(340px,1fr));gap:18px}
.card{background:var(--card);border:1px solid var(--line);border-radius:12px;overflow:hidden;display:flex;flex-direction:column;scroll-margin-top:16px}
.card.flash{outline:3px solid var(--amber)}
.stage{display:block;width:100%;aspect-ratio:16/10;background:#6E7F86}
.body{padding:14px 16px 16px;display:flex;flex-direction:column;gap:10px}
.title{display:flex;justify-content:space-between;align-items:baseline;gap:8px}
.title h3{font:700 22px/1.15 Georgia,serif;margin:0}
.id{font:13px ui-monospace,monospace;color:var(--soft)}
.aka{font-size:14px;color:var(--soft);margin-top:-6px}
.tags{display:flex;flex-wrap:wrap;gap:6px}
.tag{font-size:12px;font-weight:700;letter-spacing:.04em;text-transform:uppercase;padding:2px 8px;border-radius:6px;background:var(--line)}
.tag.regional{background:#2d4f6b;color:#e5eef6}
.tag.local{background:#4f5d3a;color:#eef2e3}
.tag.warn{background:#7a2f22;color:#fbe9e4}
.row{display:grid;grid-template-columns:76px 1fr;gap:8px;align-items:start}
.row > span{font-size:13px;font-weight:700;color:var(--soft);padding-top:5px}
.note{font-size:13px;color:var(--soft);margin:0}
details summary{cursor:pointer;font-size:14px;font-weight:600;min-height:32px;display:flex;align-items:center}
details ul{margin:4px 0 0;padding-left:18px;font-size:14px}
details p{font-size:14px;margin:6px 0}
dl.traits{display:grid;grid-template-columns:auto 1fr;gap:2px 12px;font-size:14px;margin:6px 0 0}
dl.traits dt{color:var(--soft)}
dl.traits dd{margin:0}
.empty{color:var(--soft);padding:24px 0}
/* The coverage map: an orange ramp from near nothing to the most creatures, its low end receding
   toward the page in each mode, and a neutral grey for none. */
:root{--h0:light-dark(#d7dbd9,#2b3432);--h1:light-dark(#fde3d2,#4a2512);--h2:light-dark(#fbc4a0,#6e3418);--h3:light-dark(#f89c66,#9a451c);
  --h4:light-dark(#f47230,#c85824);--h5:light-dark(#c9531a,#ee7a3e);--h6:light-dark(#953a0e,#f9ad7f);--edge:light-dark(#f7f8f6,#101716)}
.seg{display:inline-flex;border:1px solid var(--line);border-radius:8px;overflow:hidden}
.seg button{font:15px system-ui,sans-serif;min-height:44px;padding:0 16px;border:0;background:var(--card);color:var(--ink);cursor:pointer}
.seg button+button{border-left:1px solid var(--line)}
.seg button[aria-pressed=true]{background:var(--ink);color:var(--bg);font-weight:600}
.maplayout{display:grid;grid-template-columns:minmax(0,1fr) 260px;gap:18px;align-items:start}
@media (max-width:900px){.maplayout{grid-template-columns:1fr}}
.mapwrap{position:relative;background:var(--card);border:1px solid var(--line);border-radius:10px;padding:12px}
#map{display:block;width:100%;height:auto}
#map path{stroke:var(--edge);stroke-width:1;stroke-linejoin:round;cursor:pointer}
#map path.off{fill:var(--h0);opacity:.45;cursor:default}
#map path:hover,#map path:focus,#map path.hot,#map rect.hot{stroke:var(--ink);stroke-width:2;outline:none}
#map rect{stroke:var(--edge);cursor:pointer}
#map text{font:12px system-ui,sans-serif;fill:var(--ink);pointer-events:none}
#map line.lead{stroke:var(--soft);stroke-width:.6}
.tip{position:absolute;pointer-events:none;background:var(--card);border:1px solid var(--line);border-radius:8px;padding:8px 10px;font-size:14px;
  box-shadow:0 4px 14px rgb(0 0 0 / .18);max-width:280px;z-index:2}
.tip b{display:block}
.tip .n{font-variant-numeric:tabular-nums}
.tip ul{margin:4px 0 0;padding-left:16px;color:var(--soft)}
.legend{display:flex;flex-wrap:wrap;gap:4px 14px;align-items:center;margin-top:8px;font-size:13px;color:var(--soft);font-variant-numeric:tabular-nums}
.legend i{display:inline-block;width:18px;height:12px;border-radius:3px;margin-right:5px;vertical-align:-1px}
.coldest{margin:0;padding-left:22px;font-size:15px;font-variant-numeric:tabular-nums}
.coldest li{padding:2px 0}
.coldest button{all:unset;cursor:pointer}
.coldest button:hover,.coldest button:focus-visible{text-decoration:underline}
.coldest .n{color:var(--soft)}
g[hidden]{display:none}
/* Cards are flex boxes, which would otherwise override the hidden attribute the filters set. */
[hidden]{display:none !important}
@media (prefers-reduced-motion: reduce){.card.flash{outline-width:2px}}
</style>
</head>
<body>
<header class="band hero">
  <div class="wrap">
    <h1>Cryptid catalog</h1>
    <p>Every creature in the game's field guides: its art, where it's reported, the cases that end on it, and the bait that draws it in.
      Built %%GENERATED%% from the real cases (<code>CatalogExportTest</code>) and the drawables the app ships. Run <code>just cryptid-catalog</code> again after changing either.</p>
    <div class="stats">
      <div class="stat"><b>%%CREATURES%%</b><span>creatures</span></div>
      <div class="stat"><b>%%WITH_CASES%%</b><span>with a case of their own</span></div>
      <div class="stat"><b>%%REGIONAL%%</b><span>regional, ranging over many states</span></div>
      <div class="stat"><b>%%CASES%%</b><span>cases across every state</span></div>
      <div class="stat"><b>%%STATES%%</b><span>states with cases</span></div>
    </div>
  </div>
</header>

<section class="band">
  <div class="wrap">
    <h2>Coverage</h2>
    <p class="lede">How many creatures are in each state's field guide. The hotter the state, the more creatures; grey means none of that kind,
      which is where work is most needed. Pick a state to see its creatures.</p>
    <div class="toolbar">
      <div class="seg" role="group" aria-label="Which creatures to count">
        <button data-count="all" aria-pressed="true">All creatures</button>
        <button data-count="local" aria-pressed="false">Local</button>
        <button data-count="regional" aria-pressed="false">Regional</button>
      </div>
      <span class="shown" id="mapnote"></span>
    </div>
    <div class="maplayout">
      <div class="mapwrap">
        <svg id="map" viewBox="0 0 960 600" role="group" aria-label="Map of the states, shaded by how many creatures each has">%%MAP%%</svg>
        <div class="tip" id="tip" hidden></div>
        <div class="legend" id="legend"></div>
      </div>
      <div class="gap">
        <h3>Least covered</h3>
        <ol class="coldest" id="coldest"></ol>
        <p class="note">The states with the fewest creatures of the kind shown, then the fewest cases.</p>
      </div>
    </div>
  </div>
</section>

<section class="band" style="padding-top:0" id="catalog">
  <div class="wrap">
    <h2>Creatures</h2>
    <p class="lede">A lure that suits the creature warms a case, and any other cools it by as much. Cases marked <em>regional</em> are one story that runs in every state of the creature's range.</p>
    <div class="toolbar">
      <label>Search <input type="search" id="q" placeholder="Name, id or state"></label>
      <label>State <select id="state"><option value="">Any state</option>%%STATE_OPTIONS%%</select></label>
      <label>Show <select id="filter">
        <option value="all">Every creature</option>
        <option value="cases">With cases</option>
        <option value="nocases">No cases</option>
        <option value="regional">Regional</option>
        <option value="local">Local only</option>
        <option value="shared">Borrowed art</option>
      </select></label>
      <label>Sort <select id="sort">
        <option value="name">Name</option>
        <option value="most">Most cases</option>
        <option value="fewest">Fewest cases</option>
        <option value="reach">Most states</option>
      </select></label>
      <span class="shown" id="shown"></span>
    </div>
    <div class="grid" id="grid"></div>
  </div>
</section>

<script>
{
const D = %%DATA%%;
const esc = s => String(s).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const stateName = c => D.states[c] || c;
const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches;
const SCENE = {LAKE_SHORE:'Lakeshore',TIMBER:'Timber',PASTURE:'Pasture',RIDGE:'Ridge',RIVER_TOWN:'River town',PINE_BARRENS:'Pine barrens'};

function stage(c) {
  const water = c.kind === 'still' || c.kind === 'swim';
  const ground = water
    ? '<rect y="72" width="160" height="28" fill="#33464b"/><path d="M0,72h160" stroke="#8fa3a6" stroke-width=".5" opacity=".7"/>'
    : '<rect y="88" width="160" height="12" fill="#25302e"/>';
  const label = c.art ? `${esc(c.name)}, ${D.motion[c.kind].toLowerCase()}` : `No art for ${esc(c.name)}`;
  const art = c.art ? `<svg x="30" y="0" width="100" height="100" viewBox="0 0 100 100" overflow="visible" class="frames"></svg>`
    : '<text x="80" y="54" text-anchor="middle" fill="#e9e4d6" font-size="9" font-family="system-ui">No art</text>';
  return `<svg class="stage" viewBox="0 0 160 100" preserveAspectRatio="xMidYMax slice" role="img" aria-label="${label}">
    <defs><linearGradient id="sky-${esc(c.id)}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#3f4e55"/><stop offset="1" stop-color="#7d8c8f"/></linearGradient></defs>
    <rect width="160" height="100" fill="url(#sky-${esc(c.id)})"/><circle cx="132" cy="18" r="5" fill="#e8e1cf"/>${ground}${art}</svg>`;
}

function stateChips(list, cls) {
  return list.map(s => `<button class="chip ${cls || ''}" data-state="${s}" title="${esc(stateName(s))}">${s}</button>`).join('');
}

// Long lists of states fold away behind a count, so a creature that ranges widely doesn't bury the rest.
function fold(html, count, label) {
  return count > 10 ? `<details><summary>${label}</summary><div class="chips">${html}</div></details>` : `<div class="chips">${html}</div>`;
}

function card(c) {
  const tags = [];
  tags.push(c.range.length ? '<span class="tag regional">Regional</span>' : '<span class="tag local">Local</span>');
  if (c.kind) tags.push(`<span class="tag">${D.motion[c.kind]}</span>`);
  if (!c.cases.length) tags.push('<span class="tag warn">No cases</span>');
  if (!c.lures.length) tags.push('<span class="tag warn">No lure</span>');
  if (!c.art) tags.push('<span class="tag warn">No art</span>');
  if (c.borrowsFrom) tags.push('<span class="tag">Borrowed art</span>');

  const where = [];
  if (c.range.length) where.push(`<div class="row"><span>Range</span><div>${fold(stateChips(c.range), c.range.length, `${c.range.length} states`)}<p class="note">Regional: joins the field guide of all ${c.range.length} states.</p></div></div>`);
  if (c.own.length) where.push(`<div class="row"><span>${c.range.length ? 'Own entry' : 'Found in'}</span><div><div class="chips">${stateChips(c.own)}</div>${c.range.length ? '<p class="note">These states tell their own version.</p>' : ''}</div></div>`);

  const byState = {};
  c.cases.forEach(k => (byState[k.state] = byState[k.state] || []).push(k));
  const caseRow = c.cases.length
    ? `<div class="row"><span>Cases</span><div>${fold(Object.keys(byState).map(s => `<button class="chip case" data-state="${s}" title="${esc(stateName(s))}">${s} ×${byState[s].length}</button>`).join(''), Object.keys(byState).length, `In ${Object.keys(byState).length} states`)}
        ${c.idleStates.length ? `<p class="note">In the guide but no case in: ${c.idleStates.join(', ')}</p>` : ''}
        <details><summary>${c.cases.length} case${c.cases.length === 1 ? '' : 's'}, ${new Set(c.cases.map(k => k.story)).size} stor${new Set(c.cases.map(k => k.story)).size === 1 ? 'y' : 'ies'}</summary><ul>${
          Object.values(c.cases.reduce((m, k) => ((m[k.story] = m[k.story] || {k, states: []}).states.push(k.state), m), {}))
            .map(({k, states}) => `<li><b>${esc(k.headline)}</b> · ${SCENE[k.scene] || k.scene} · ${k.regional ? `regional, ${states.length} state${states.length === 1 ? '' : 's'}` : states.join(', ')}</li>`).join('')
        }</ul></details></div></div>`
    : `<div class="row"><span>Cases</span><p class="note" style="padding-top:5px">None yet. It's only ever a wrong answer.</p></div>`;

  const lures = Object.values(D.lures);
  const bait = c.lures.length
    ? `<div class="row"><span>Attracts</span><div class="chips">${c.lures.map(id => `<span class="chip good" title="${esc(D.lures[id].note)}">${esc(D.lures[id].title)}</span>`).join('')}</div></div>
       <div class="row"><span>Repels</span><div class="chips">${lures.filter(l => !c.lures.includes(l.id)).map(l => `<span class="chip dim" title="${esc(l.note)}">${esc(l.title)}</span>`).join('')}</div></div>`
    : `<div class="row"><span>Bait</span><p class="note" style="padding-top:5px">No lure set in Bait.kt: every bait cools its cases.</p></div>`;

  const art = c.borrowsFrom ? `<p class="note">Borrows the ${esc(c.borrowsFrom)}'s art.</p>`
    : c.sharesWith.length ? `<p class="note">Its art is also used for ${c.sharesWith.map(esc).join(', ')}.</p>` : '';
  const traits = Object.entries(c.traits).map(([k, v]) => `<dt>${esc(k)}</dt><dd>${esc(v)}</dd>`).join('');
  const variants = c.entries.length > 1
    ? `<details><summary>${c.entries.length} versions in different guides</summary>${c.entries.map(e => `<p><b>${esc(e.name)}</b> (${e.regional ? 'regional' : e.states.join(', ')}): ${esc(e.entry)}</p>`).join('')}</details>` : '';

  return `<article class="card" id="c-${esc(c.id)}" data-id="${esc(c.id)}">${stage(c)}<div class="body">
    <div class="title"><h3>${esc(c.name)}</h3><span class="id">${esc(c.id)}</span></div>
    ${c.aliases.length ? `<div class="aka">Also: ${c.aliases.map(esc).join(', ')}</div>` : ''}
    <div class="tags">${tags.join('')}</div>${art}
    ${where.join('')}${caseRow}${bait}
    <details><summary>Field notes and clues</summary><p>${esc(c.entry)}</p><dl class="traits">${traits}</dl></details>${variants}
  </div></article>`;
}

// Animation: each card's frames go in once it scrolls into view, and only visible cards play.
const visible = new Set();
const players = new Map();
const io = new IntersectionObserver(entries => entries.forEach(e => {
  const el = e.target, c = cardsById[el.dataset.id];
  if (e.isIntersecting) {
    if (!players.has(el) && c.art) {
      const a = D.art[c.art], box = el.querySelector('.frames');
      box.innerHTML = a.frames.map((f, i) => `<g${i ? ' hidden' : ''}>${f}</g>`).join('');
      players.set(el, {groups: [...box.children], rate: D.rate[a.kind], shown: 0, offset: Math.random()});
    }
    visible.add(el);
  } else visible.delete(el);
}), {rootMargin: '200px'});

function tick(t) {
  if (!reduced) for (const el of visible) {
    const p = players.get(el);
    if (!p || !p.rate || p.groups.length < 2) continue;
    const n = p.groups.length, i = Math.floor(((t / 1000) * p.rate + p.offset) % 1 * n) % n;
    if (i !== p.shown) { p.groups[p.shown].setAttribute('hidden', ''); p.groups[i].removeAttribute('hidden'); p.shown = i; }
  }
  requestAnimationFrame(tick);
}

const cardsById = Object.fromEntries(D.cards.map(c => [c.id, c]));
const grid = document.getElementById('grid');
grid.innerHTML = D.cards.map(card).join('');
const cardEls = [...grid.children];
cardEls.forEach(el => io.observe(el));
requestAnimationFrame(tick);

const q = document.getElementById('q'), stateSel = document.getElementById('state');
const filterSel = document.getElementById('filter'), sortSel = document.getElementById('sort'), shown = document.getElementById('shown');
function apply() {
  const term = q.value.trim().toLowerCase(), st = stateSel.value, f = filterSel.value;
  const keep = c => {
    if (st && !c.guideStates.includes(st)) return false;
    if (f === 'cases' && !c.cases.length) return false;
    if (f === 'nocases' && c.cases.length) return false;
    if (f === 'regional' && !c.range.length) return false;
    if (f === 'local' && c.range.length) return false;
    if (f === 'shared' && !c.borrowsFrom) return false;
    if (!term) return true;
    return [c.name, c.id, ...c.aliases, ...c.guideStates, ...c.guideStates.map(stateName)].some(s => s.toLowerCase().includes(term));
  };
  const count = c => st ? c.cases.filter(k => k.state === st).length : c.cases.length;
  const order = {
    name: (a, b) => a.name.localeCompare(b.name),
    most: (a, b) => count(b) - count(a) || a.name.localeCompare(b.name),
    fewest: (a, b) => count(a) - count(b) || a.name.localeCompare(b.name),
    reach: (a, b) => b.guideStates.length - a.guideStates.length || a.name.localeCompare(b.name),
  }[sortSel.value];
  const sorted = D.cards.filter(keep).sort(order);
  const els = Object.fromEntries(cardEls.map(el => [el.dataset.id, el]));
  cardEls.forEach(el => el.hidden = true);
  sorted.forEach(c => { els[c.id].hidden = false; grid.appendChild(els[c.id]); });
  shown.textContent = `${sorted.length} of ${D.cards.length} shown` + (st ? ` in ${stateName(st)}` : '');
  if (!sorted.length && !grid.querySelector('.empty')) grid.insertAdjacentHTML('beforeend', '<p class="empty">Nothing matches.</p>');
  if (sorted.length) grid.querySelector('.empty')?.remove();
}
[q, stateSel, filterSel, sortSel].forEach(el => el.addEventListener('input', apply));

function showState(code) {
  stateSel.value = code; q.value = ''; filterSel.value = 'all'; apply();
  document.getElementById('catalog').scrollIntoView({behavior: reduced ? 'auto' : 'smooth'});
}
document.addEventListener('click', e => { const b = e.target.closest('button[data-state]'); if (b) showState(b.dataset.state); });
document.querySelectorAll('.jump').forEach(b => b.addEventListener('click', () => {
  stateSel.value = ''; q.value = ''; filterSel.value = 'all'; apply();
  const el = document.getElementById('c-' + b.dataset.id);
  el.scrollIntoView({behavior: reduced ? 'auto' : 'smooth', block: 'center'});
  el.classList.add('flash'); setTimeout(() => el.classList.remove('flash'), 1600);
}));

// The coverage map: each state shaded by how many creatures of the kind chosen are in its guide.
const rowsByCode = Object.fromEntries(D.rows.map(r => [r.code, r]));
const map = document.getElementById('map'), tip = document.getElementById('tip');
let counting = 'all';
const countOf = r => counting === 'local' ? r.local : counting === 'regional' ? r.regional : r.guide;
const KIND = {all: 'creatures', local: 'local creatures', regional: 'regional creatures'};
function shadeMap() {
  // Counts are whole numbers. Grey is none; the rest spread over up to six shades from the fewest
  // to the most shown, so the differences between states show even when every state has a few.
  const counts = D.rows.map(countOf).filter(v => v > 0);
  const lo = counts.length ? Math.min(...counts) : 1, hi = counts.length ? Math.max(...counts) : 1;
  const steps = Math.min(6, hi - lo + 1);
  const step = v => Math.floor((v - lo) / (hi - lo + 1) * steps);
  const shade = v => v <= 0 ? 0 : steps === 1 ? 4 : 1 + Math.round(step(v) * 5 / (steps - 1));
  map.querySelectorAll('[data-state]').forEach(el => {
    const r = rowsByCode[el.dataset.state];
    if (r) el.style.fill = `var(--h${shade(countOf(r))})`;
  });
  const runs = [];
  if (D.rows.some(r => !countOf(r))) runs.push({s: 0, lo: 0, hi: 0});
  for (let v = lo; v <= hi && counts.length; v++) {
    const s = shade(v);
    if (runs.length && runs[runs.length - 1].s === s) runs[runs.length - 1].hi = v; else runs.push({s, lo: v, hi: v});
  }
  document.getElementById('legend').innerHTML = runs.map(({s, lo, hi}) =>
    `<span><i style="background:var(--h${s})"></i>${lo === hi ? lo : lo + '–' + hi}</span>`).join('') + `<span>${KIND[counting]} in the guide</span>`;
  const coldest = [...D.rows].sort((a, b) => countOf(a) - countOf(b) || a.cases - b.cases || a.name.localeCompare(b.name)).slice(0, 12);
  document.getElementById('coldest').innerHTML = coldest.map(r =>
    `<li><button data-state="${r.code}">${esc(r.name)}</button> <span class="n">${countOf(r)} · ${r.cases} case${r.cases === 1 ? '' : 's'}</span></li>`).join('');
  const none = D.rows.filter(r => !countOf(r)).length;
  document.getElementById('mapnote').textContent = none ? `${none} state${none === 1 ? '' : 's'} with no ${KIND[counting]}` : `Every state has ${KIND[counting]}`;
}
function showTip(el, x, y) {
  const r = rowsByCode[el.dataset.state];
  if (!r) return;
  map.querySelectorAll(`[data-state="${r.code}"]`).forEach(e => e.classList.add('hot'));
  const list = counting === 'regional' ? r.regionalNames : r.localNames;
  tip.innerHTML = `<b>${esc(r.name)}</b><span class="n">${r.local} local · ${r.regional} regional · ${r.cases} case${r.cases === 1 ? '' : 's'}</span>` +
    (list.length ? `<ul>${list.map(n => `<li>${esc(n)}</li>`).join('')}</ul>` : `<div class="n">No ${counting === 'regional' ? 'regional' : 'local'} creatures.</div>`);
  tip.hidden = false;
  const box = tip.parentElement.getBoundingClientRect();
  const left = Math.min(x - box.left + 14, box.width - tip.offsetWidth - 8);
  const top = y - box.top + 14 + tip.offsetHeight > box.height ? y - box.top - tip.offsetHeight - 10 : y - box.top + 14;
  tip.style.left = Math.max(8, left) + 'px'; tip.style.top = Math.max(8, top) + 'px';
}
function hideTip() { tip.hidden = true; map.querySelectorAll('.hot').forEach(e => e.classList.remove('hot')); }
map.addEventListener('mousemove', e => { const el = e.target.closest('[data-state]'); hideTip(); if (el) showTip(el, e.clientX, e.clientY); });
map.addEventListener('mouseleave', hideTip);
map.addEventListener('focusin', e => { const el = e.target.closest('[data-state]'); if (!el) return; const b = el.getBoundingClientRect(); hideTip(); showTip(el, b.left + b.width / 2, b.top + b.height / 2); });
map.addEventListener('focusout', hideTip);
map.addEventListener('keydown', e => { const el = e.target.closest('[data-state]'); if (el && (e.key === 'Enter' || e.key === ' ')) { e.preventDefault(); showState(el.dataset.state); } });
function countBy(kind) {
  counting = KIND[kind] ? kind : 'all';
  document.querySelectorAll('.seg button').forEach(o => o.setAttribute('aria-pressed', String(o.dataset.count === counting)));
  shadeMap();
}
// The filter can be picked from the address too: catalog.html#local or #regional.
document.querySelectorAll('.seg button').forEach(b => b.addEventListener('click', () => {
  countBy(b.dataset.count);
  history.replaceState(null, '', counting === 'all' ? location.pathname : '#' + counting);
}));
countBy(location.hash.slice(1));
apply();
}
</script>
</body>
</html>
"""

if __name__ == "__main__":
    sys.exit(main())

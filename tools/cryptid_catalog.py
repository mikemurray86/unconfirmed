#!/usr/bin/env python3
"""
Builds a web page of every cryptid in the game, for deciding what to work on next.

Each creature gets a card with its animation, where it's reported (its own entry in a state's field
guide, or a regional creature that ranges over many), the cases that end on it, and which bait draws
it in and which put it off. Above the cards, the gaps: creatures with no case, no lure or no art of
their own, and every state's field guide with how many cases it has.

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
RATE = {"walk": 0.9, "run": 1.6, "fly": 1.2, "stand": 0.25, "still": 0}
MOTION = {"walk": "Walks", "run": "Runs", "fly": "Flies", "stand": "Stands watch", "still": "Swims"}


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
    match = re.search(r"_(walk|run|fly|stand)_\d+$", drawables[0])
    return match.group(1) if match else "walk"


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
        rig = re.sub(r"^cryptid_|_(walk|run|fly|stand)_\d+$", "", key)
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
    no_lure = [c for c in cards if not c["lures"]]
    no_art = [c for c in cards if not c["art"]]
    borrowed = [c for c in cards if c["borrowsFrom"]]

    def chips(items, empty):
        if not items:
            return f'<p class="ok">{html.escape(empty)}</p>'
        return "".join(
            f'<button class="chip jump" data-id="{html.escape(c["id"])}">{html.escape(c["name"])}</button>' for c in items
        )

    gaps = [
        ("In a field guide, but no case ends on it", no_case, "Every creature answers a case."),
        ("No lure set in Bait.kt", no_lure, "Every creature has a lure."),
        ("No art of its own: the encounter can't show it", no_art, "Every creature has art."),
        ("Borrows another creature's art", borrowed, "Every creature has its own art."),
    ]
    gap_html = "".join(
        f'<div class="gap"><h3>{html.escape(title)} <span class="count">{len(items)}</span></h3>'
        f'<div class="chips">{chips(items, empty)}</div></div>'
        for title, items, empty in gaps
    )

    rows = []
    for code in sorted(states):
        s = states[code]
        guide = s["guide"]
        local = [i for i in guide if any(code in e["states"] and not e["regional"] for c in creatures if c["id"] == i for e in c["entries"])]
        rows.append({
            "code": code,
            "name": s["name"],
            "region": s["region"].title(),
            "guide": len(guide),
            "local": len(local),
            "regional": len(guide) - len(local),
            "answers": len(s["answers"]),
            "cases": s["cases"],
            "playable": len(guide) >= data["minFieldGuide"],
        })

    # States whose guide is all regional creatures: where a creature of their own would help most.
    no_own = [r for r in rows if r["local"] == 0]
    state_chips = "".join(
        f'<button class="chip" data-state="{r["code"]}" title="{html.escape(r["name"])}">{r["code"]}</button>' for r in no_own
    ) or '<p class="ok">Every state has a creature of its own.</p>'
    gap_html += (
        f'<div class="gap"><h3>States with no creature of their own <span class="count">{len(no_own)}</span></h3>'
        f'<div class="chips">{state_chips}</div><p class="note">Their guides are only regional creatures.</p></div>'
    )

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
        "%%GAPS%%": gap_html,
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
    <h2>Gaps</h2>
    <p class="lede">What's missing. Pick a creature to jump to its card, or a state to see its creatures.</p>
    <div class="gaps">%%GAPS%%</div>
  </div>
</section>

<section class="band" style="padding-top:0">
  <div class="wrap">
    <h2>States</h2>
    <p class="lede">Each state's field guide: its own creatures, the regional ones that reach it, and how many of them a case ends on.
      Red rows have too few suspects to offer a case. A red <em>with cases</em> count means only one creature answers there. Pick a row to see that state's creatures.</p>
    <div class="tablewrap">
      <table id="states">
        <thead><tr>
          <th><button data-key="name" data-dir="">State</button></th>
          <th><button data-key="region" data-dir="">Region</button></th>
          <th class="num"><button data-key="local" data-dir="">Own</button></th>
          <th class="num"><button data-key="regional" data-dir="">Regional</button></th>
          <th class="num"><button data-key="answers" data-dir="">With cases</button></th>
          <th class="num"><button data-key="cases" data-dir="">Cases</button></th>
        </tr></thead>
        <tbody></tbody>
      </table>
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
  const water = c.kind === 'still';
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

// The states table, sortable by any column.
const tbody = document.querySelector('#states tbody');
let sortKey = 'name', sortDir = 1;
function drawRows() {
  const rows = [...D.rows].sort((a, b) => (typeof a[sortKey] === 'number' ? a[sortKey] - b[sortKey] : String(a[sortKey]).localeCompare(b[sortKey])) * sortDir || a.name.localeCompare(b.name));
  tbody.innerHTML = rows.map(r => `<tr data-state="${r.code}" tabindex="0" class="${r.playable ? '' : 'warn'} ${r.playable && r.answers === 1 ? 'thin' : ''}">
    <td>${esc(r.name)} <span class="id">${r.code}</span></td><td>${esc(r.region)}</td>
    <td class="num">${r.local}</td><td class="num">${r.regional}</td><td class="num">${r.answers}</td><td class="num">${r.cases}</td></tr>`).join('');
  document.querySelectorAll('#states th button').forEach(b => b.dataset.dir = b.dataset.key === sortKey ? (sortDir > 0 ? '▲' : '▼') : '');
}
document.querySelectorAll('#states th button').forEach(b => b.addEventListener('click', () => {
  sortDir = sortKey === b.dataset.key ? -sortDir : (b.dataset.key === 'name' || b.dataset.key === 'region' ? 1 : -1);
  sortKey = b.dataset.key; drawRows();
}));
tbody.addEventListener('click', e => { const r = e.target.closest('tr'); if (r) showState(r.dataset.state); });
tbody.addEventListener('keydown', e => { if (e.key === 'Enter') { const r = e.target.closest('tr'); if (r) showState(r.dataset.state); } });
drawRows();
apply();
}
</script>
</body>
</html>
"""

if __name__ == "__main__":
    sys.exit(main())

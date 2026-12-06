#!/usr/bin/env python3
"""
Builds a web page for looking at one creature's animation, straight from its rig in cryptid_frames.py.

The page plays the cycle full-size in a moonlit forest. For walkers and runners the forest slides past
at the speed the planted foot moves back, so you can see if the feet skate. It has play, pause, next
frame and speed controls, and a strip of every frame to pause on. It draws from the rigs themselves,
so it shows your latest change to the script without regenerating the drawables.

Run from the project root:  python3 tools/creature_page.py NAME [--out FILE] [--open]
NAME is a key from CREATURES or ANIMALS, like bigfoot or deer. Run with no NAME to list them.
The page goes to build/creature-previews/NAME.html unless --out says otherwise.
"""

import html
import math
import os
import re
import statistics
import subprocess
import sys

sys.dont_write_bytecode = True  # Don't leave a fresh .pyc of cryptid_frames behind.
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cryptid_frames as cf  # noqa: E402

OUT_DIR = os.path.join(cf.ROOT, "build", "creature-previews")
UNITS = {"walk": "strides", "run": "strides", "fly": "wingbeats", "stand": "loops"}
DEFAULT_RATE = {"walk": 0.9, "run": 1.6, "fly": 1.2, "stand": 0.25}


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
        # Every x,y pair in the path data: line and curve points, and the ends of arcs.
        pts = [(float(x), float(y)) for x, y in re.findall(r"(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)", svg)]
        return [p for p in pts if p[1] >= cf.GROUND - 1.0]

    shifts = []
    for i in range(cf.FRAMES):
        a, b = contacts(svgs[i]), contacts(svgs[(i + 1) % cf.FRAMES])
        for p in a:
            near = [q[0] - p[0] for q in b if abs(q[1] - p[1]) < 0.6 and 0 < q[0] - p[0] < 15]
            if near:
                shifts.append(min(near))
    return round(statistics.median(shifts) * cf.FRAMES) if len(shifts) >= 4 else 0


def build(name, prefix, rig, kind, about):
    svgs = frame_svgs(rig)
    travel = ground_travel(svgs) if kind in ("walk", "run") else 0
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
    }
    page = TEMPLATE
    for k, v in subs.items():
        page = page.replace(k, v)
    return page


def main():
    args = sys.argv[1:]
    names = [a for i, a in enumerate(args) if not a.startswith("--") and (i == 0 or args[i - 1] != "--out")]
    if not names:
        print("Creatures: " + ", ".join(cf.CREATURES))
        print("Animals:   " + ", ".join(cf.ANIMALS))
        print("Usage: python3 tools/creature_page.py NAME [--out FILE] [--open]")
        return 0
    name = names[0]
    found = find(name)
    if not found:
        print(f"No rig called {name}. Run with no name to list them.", file=sys.stderr)
        return 1
    out = args[args.index("--out") + 1] if "--out" in args else os.path.join(OUT_DIR, f"{name}.html")
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    with open(out, "w") as fh:
        fh.write(build(name, *found))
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

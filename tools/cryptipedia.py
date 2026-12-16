#!/usr/bin/env python3
"""
Builds the website's Cryptipedia, docs/cryptipedia/: a page for every cryptid in the game and every
candidate worth showing, a page for each state, and an index of them all. It also writes the pictures
that show when a page is shared (docs/img/share/) and docs/sitemap.xml.

A creature in the game gets its field-guide entry and the first passage of its lore, both from
shared/build/cryptid-review.json, which CatalogExportTest writes from the real cases. What the game
keeps back stays back: the later lore, the bait, and which cases it answers. A candidate gets the
"## Website" section of its file in research/cryptids/, and no page without one.

Everything in docs/cryptipedia/ is generated, so change this script or the text it reads, not the pages.
The art is the rigs' own, brought up to date by art.py in the cryptid-art skill. Needs Pillow and
rsvg-convert. A creature with a drawing in docs/img/sketches/ shows that in the grids, and its rig at the
top of its own page. A sketch has the same name as the picture in docs/img/cryptids/ it was drawn from, so
creatures that share art share a sketch. The drawings are made by hand, so nothing here writes or deletes
them, only the grids' smaller copies in docs/img/sketches/small/.

Run from the project root:  just cryptipedia
"""

import difflib
import html
import io
import json
import os
import re
import subprocess
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from cryptid_catalog import creature_art  # noqa: E402
from cryptid_research import RESEARCH, front_matter  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = os.path.join(ROOT, "shared", "build", "cryptid-review.json")
DOCS = os.path.join(ROOT, "docs")
OUT = os.path.join(DOCS, "cryptipedia")
SHARE = os.path.join(DOCS, "img", "share")
SKETCHES = os.path.join(DOCS, "img", "sketches")
SMALL = os.path.join(SKETCHES, "small")
SMALL_SIZE = 480  # sharp on a high-density screen at a grid plate's usual width
ART = os.path.join(ROOT, ".claude", "skills", "cryptid-art", "scripts", "art.py")
SITE = "https://mikemurray86.github.io/unconfirmed/"

# At launch, change these to the Play listing, as in docs/index.html:
# https://play.google.com/store/apps/details?id=app.unconfirmed.game and "Get it on Google Play".
GET_URL = "https://groups.google.com/g/unconfirmed_app"
GET_LABEL = "Join the closed test"

# A regional creature's entry in one state is worth its own note only if it says something different.
SAME_ENTRY = 0.6


def esc(text):
    return html.escape(text, quote=True)


def read(path):
    with open(path, encoding="utf-8") as fh:
        return fh.read()


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as fh:
        fh.write(text)


def slug(text):
    return re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")


def listed(names):
    return names[0] if len(names) == 1 else ", ".join(names[:-1]) + " and " + names[-1]


def summary(text, limit=155):
    """The first sentences of [text] that fit a search result, or as many words as do."""
    out = ""
    for sentence in re.split(r"(?<=[.!?]) ", text.replace("\n", " ")):
        if len(out) + len(sentence) + 1 > limit:
            break
        out = (out + " " + sentence).strip()
    return out or text[: text.rfind(" ", 0, limit)].rstrip(",;:") + "…"


def stem(drawable):
    """cryptid_red_ghost_walk_00 -> red-ghost, the name of its picture in docs/img/cryptids/."""
    return re.sub(r"_[a-z]+_\d\d$", "", drawable.removeprefix("cryptid_")).replace("_", "-")


def load():
    """Every creature with a page, by name, and the states' names by code."""
    data = json.loads(read(DATA))
    art = creature_art()
    creatures = []
    for cid, c in data["creatures"].items():
        entries = [e for e in c["entries"] if not e["ordinary"]]
        if not entries:
            continue
        main = max(entries, key=lambda e: len(e["states"]))
        notes = [e for e in entries if e is not main
                 and difflib.SequenceMatcher(None, e["entry"], main["entry"], autojunk=False).ratio() < SAME_ENTRY]
        creatures.append({
            "id": cid,
            "name": main["name"],
            "in_game": True,
            "states": sorted({s for e in entries for s in e["states"]}),
            "paragraphs": [main["entry"], *c["lore"][:1]],
            "notes": [(e["name"], e["states"], e["entry"]) for e in notes],
            "local": {s: e["entry"] for e in entries for s in e["states"]},
            "img": stem(art[cid][0]),
        })
    skipped = []
    for file in sorted(os.listdir(RESEARCH)):
        path = os.path.join(RESEARCH, file)
        meta = front_matter(path)
        if not meta or meta.get("status") != "candidate":
            continue
        section = re.search(r"^## Website\n+(.*?)(?=\n## |\Z)", read(path), re.S | re.M)
        if not section:
            skipped.append(meta["name"])
            continue
        paragraphs = [" ".join(p.split()) for p in section.group(1).strip().split("\n\n")]
        creatures.append({
            "id": meta["id"],
            "name": meta["name"],
            "in_game": False,
            "states": sorted(meta["states"]),
            "paragraphs": paragraphs,
            "notes": [],
            "local": {s: paragraphs[0] for s in meta["states"]},
            "img": None,
        })
    if skipped:
        print("Candidates with no Website section, so no page: " + ", ".join(skipped))
    return sorted(creatures, key=lambda c: c["name"].lower()), data["states"]


# ---- Pages -------------------------------------------------------------------------------------

def page(title, description, path, body, depth, share="img/share/home.png"):
    """A whole page. [path] is its address under the site, and [depth] how many folders down it is."""
    up = "../" * depth
    here = ' aria-current="page"' if path == "cryptipedia/" else ""
    return f"""<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>{esc(title)}</title>
  <meta name="description" content="{esc(description)}">
  <meta name="theme-color" content="#0c0f0d">
  <link rel="canonical" href="{SITE}{path}">
  <meta property="og:type" content="article">
  <meta property="og:site_name" content="Unconfirmed">
  <meta property="og:title" content="{esc(title)}">
  <meta property="og:description" content="{esc(description)}">
  <meta property="og:url" content="{SITE}{path}">
  <meta property="og:image" content="{SITE}{share}">
  <meta property="og:image:width" content="1200">
  <meta property="og:image:height" content="630">
  <meta name="twitter:card" content="summary_large_image">
  <link rel="icon" href="{up}img/icon.svg" type="image/svg+xml">
  <link rel="preload" href="{up}fonts/abril_fatface.ttf" as="font" type="font/ttf" crossorigin>
  <link rel="preload" href="{up}fonts/special_elite.ttf" as="font" type="font/ttf" crossorigin>
  <link rel="stylesheet" href="{up}style.css">
</head>
<body>

  <header class="bar">
    <div class="wrap">
      <a class="mark" href="{up}index.html" aria-label="Unconfirmed home">
        <img src="{up}img/icon.svg" alt="" width="30" height="30">
        Unconfirmed
      </a>
      <nav aria-label="Sections">
        <a href="{up}index.html#how" class="hide-sm">How it plays</a>
        <a href="{up}cryptipedia/index.html"{here}>Cryptipedia</a>
        <a href="{up}privacy-policy" class="hide-sm">Privacy</a>
      </nav>
    </div>
  </header>

  <main class="pedia">
    <div class="wrap">
{body}
    </div>
  </main>

  <footer>
    <div class="wrap">
      <span>Unconfirmed · made by <a href="https://mikemurray86.github.io/">Mike Murray</a></span>
      <nav aria-label="Footer">
        <a href="{up}privacy-policy">Privacy policy</a>
        <a href="https://github.com/mikemurray86/unconfirmed">Source on GitHub</a>
      </nav>
    </div>
  </footer>

</body>
</html>
"""


def plate(creature, up, size, lazy=True):
    """The creature as the game draws it, or an empty plate for one that has no art of its own yet."""
    if not creature["img"]:
        return '<span class="plate empty"><span>No photograph on file</span></span>'
    load_how = ' loading="lazy"' if lazy else ""
    return (f'<span class="plate"><img src="{up}img/cryptids/{creature["img"]}.svg" '
            f'alt="{esc(creature["name"])}"{load_how} width="{size}" height="{size}"></span>')


def thumbnail(creature, up):
    """The creature's picture in a grid: its sketch if it has one, or else its plate."""
    if not creature["img"] or not os.path.exists(os.path.join(SKETCHES, creature["img"] + ".webp")):
        return plate(creature, up, 150)
    return (f'<span class="plate sketch"><img src="{up}img/sketches/small/{creature["img"]}.webp" '
            f'alt="Pencil sketch of {esc(creature["name"])}" loading="lazy" width="150" height="150"></span>')


def where(creature, names):
    states = creature["states"]
    if len(states) == len(names):
        return "Every state"
    return listed([names[s] for s in states]) if len(states) <= 3 else f"{len(states)} states"


def card(creature, names, up, text=None):
    """A creature in a grid. The index's filter reads the data attributes."""
    status = "" if creature["in_game"] else '<span class="open">Open file</span>'
    blurb = f"<span class=\"blurb\">{esc(summary(text, 170))}</span>" if text else ""
    return (f'        <li data-name="{esc(creature["name"].lower())}" data-states="{" ".join(creature["states"])}">'
            f'<a href="{up}cryptipedia/{creature["id"]}.html">{thumbnail(creature, up)}'
            f'<span class="name">{esc(creature["name"])}</span>'
            f'<span class="where">{esc(where(creature, names))}</span>{blurb}{status}</a></li>')


def game_box(line):
    return f"""      <aside class="game-box">
        <h2>Go and look for yourself</h2>
        <p>{line}</p>
        <div class="cta">
          <a class="btn" href="{GET_URL}">{GET_LABEL}</a>
          <span class="note">Free · Android · Plays in all 50 states</span>
        </div>
      </aside>"""


def state_links(codes, names):
    return ", ".join(f'<a href="states/{slug(names[s])}.html">{esc(names[s])}</a>'
                     for s in sorted(codes, key=lambda s: names[s]))


def creature_page(creature, before, after, everyone, names):
    paragraphs = "\n".join(f"          <p>{esc(p)}</p>" for p in creature["paragraphs"])
    notes = ""
    if creature["notes"]:
        items = []
        for name, states, entry in creature["notes"]:
            place = listed([names[s] for s in states])
            heading = place if name == creature["name"] else f"{place}: {name}"
            items.append(f"          <h3>{esc(heading)}</h3>\n          <p>{esc(entry)}</p>")
        notes = "\n          <h2>Local reports</h2>\n" + "\n".join(items)

    # Neighbors: creatures that share a state, the most local first.
    mine = set(creature["states"])
    near = [c for c in everyone if c is not creature and mine & set(c["states"])]
    near.sort(key=lambda c: (len(c["states"]), -len(mine & set(c["states"])), c["name"]))
    cards = "\n".join(card(c, names, "../") for c in near[:4])

    if creature["in_game"]:
        stamp = "In the game"
        line = ("Unconfirmed is a game about investigating reports like this one. Take a case from your state's "
                "paper, find the clues, work out what left them, and get the photo.")
    else:
        stamp = "Open file"
        line = (f"The {esc(creature['name'])} isn't in the game yet, but plenty of others are. Take a case from your "
                "state's paper, find the clues, work out what left them, and get the photo.")
    title = f"{creature['name']}: {where(creature, names)} cryptid" if len(mine) <= 3 else f"{creature['name']}: American cryptid"
    share = f"img/share/{creature['id']}.png" if creature["img"] else "img/share/home.png"
    body = f"""      <p class="crumbs"><a href="index.html">Cryptipedia</a> / {esc(creature["name"])}</p>
      <article class="entry">
        <p class="stamp">{stamp}</p>
        <h1>{esc(creature["name"])}</h1>
        <p class="reported">Reported in {state_links(mine, names)}</p>
        <div class="entry-body">
          {plate(creature, "../", 360, lazy=False)}
{paragraphs}{notes}
        </div>
        <nav class="turn" aria-label="More entries">
          <a href="{before["id"]}.html" rel="prev">← {esc(before["name"])}</a>
          <a href="{after["id"]}.html" rel="next">{esc(after["name"])} →</a>
        </nav>
      </article>
{game_box(line)}
      <section class="near">
        <h2>Reported nearby</h2>
        <ul class="pedia-grid">
{cards}
        </ul>
      </section>"""
    return page(f"{title} · Unconfirmed", summary(creature["paragraphs"][0]),
                f"cryptipedia/{creature['id']}.html", body, 1, share)


def state_page(code, everyone, names):
    name = names[code]
    here = [c for c in everyone if code in c["states"]]
    here.sort(key=lambda c: (len(c["states"]), c["name"]))
    cards = "\n".join(card(c, names, "../../", c["local"][code]) for c in here)
    body = f"""      <p class="crumbs"><a href="../index.html">Cryptipedia</a> / {esc(name)}</p>
      <div class="section-head">
        <p class="kicker">State file</p>
        <h1>Cryptids of {esc(name)}</h1>
        <p>{len(here)} creatures have been reported in {esc(name)}. The most local come first.</p>
      </div>
      <ul class="pedia-grid wide">
{cards}
      </ul>
{game_box(f"In Unconfirmed, {esc(name)} has its own newspaper full of sightings to investigate. Take a case, find the clues, work out what left them, and get the photo.")}"""
    first = listed([c["name"] for c in here[:4]])
    return page(f"Cryptids of {name} · Unconfirmed", summary(f"Cryptids and legends reported in {name}, including: {first}.", 200),
                f"cryptipedia/states/{slug(name)}.html", body, 2)


FILTER = """      <script>
        // The list works without this: it only hides what doesn't match.
        (function () {
          var form = document.querySelector('.finder'), none = document.querySelector('.none');
          var items = document.querySelectorAll('.pedia-grid li');
          function apply() {
            var text = form.q.value.trim().toLowerCase(), state = form.state.value, shown = 0;
            items.forEach(function (li) {
              var ok = li.dataset.name.indexOf(text) >= 0 && (!state || li.dataset.states.split(' ').indexOf(state) >= 0);
              li.hidden = !ok;
              if (ok) shown++;
            });
            none.hidden = shown > 0;
          }
          form.hidden = false;
          form.addEventListener('input', apply);
          form.addEventListener('submit', function (e) { e.preventDefault(); });
          apply();
        })();
      </script>"""


def index_page(everyone, names):
    in_game = sum(c["in_game"] for c in everyone)
    by_name = sorted(names.items(), key=lambda s: s[1])
    options = "".join(f'<option value="{code}">{esc(name)}</option>' for code, name in by_name)
    links = "\n".join(f'          <li><a href="states/{slug(name)}.html">{esc(name)}</a></li>' for _, name in by_name)
    cards = "\n".join(card(c, names, "../") for c in everyone)
    body = f"""      <div class="section-head">
        <p class="kicker">The Cryptipedia</p>
        <h1>Every creature on file</h1>
        <p>{len(everyone)} creatures from American folklore, tall tales and old newspapers. {in_game} of them are in Unconfirmed. The rest are open files: reports we're still looking into.</p>
      </div>
      <form class="finder" role="search" hidden>
        <label>Name <input type="search" name="q" placeholder="Mothman" autocomplete="off"></label>
        <label>State <select name="state"><option value="">All states</option>{options}</select></label>
      </form>
      <ul class="pedia-grid">
{cards}
      </ul>
      <p class="none" hidden>Nothing on file. Somebody should go and look.</p>
      <section class="by-state">
        <h2>State files</h2>
        <ul>
{links}
        </ul>
      </section>
{game_box("Unconfirmed is a game about investigating these reports. Take a case from your state's paper, find the clues, work out what left them, and get the photo.")}
{FILTER}"""
    return page("Cryptipedia: American cryptids by state · Unconfirmed",
                f"A field guide to {len(everyone)} American cryptids, from Bigfoot and Mothman to the Squonk, with the stories behind them and the states they're reported in.",
                "cryptipedia/", body, 1)


# ---- Pictures for shared links -------------------------------------------------------------------

def share_picture(path, title, line, img):
    """A 1200 x 630 card: the creature on a misty plate, with its name beside it."""
    from PIL import Image, ImageDraw, ImageFont

    def font(name, size):
        return ImageFont.truetype(os.path.join(DOCS, "fonts", name + ".ttf"), size)

    card_img = Image.new("RGB", (1200, 630), "#0c0f0d")
    draw = ImageDraw.Draw(card_img)
    left, top, size = 620, 45, 540
    for y in range(size):  # the same mist as .plate in style.css
        t = y / size
        shade = tuple(round(a + (b - a) * t) for a, b in zip((0x93, 0xA6, 0xA3), (0xCB, 0xBE, 0x9A)))
        draw.line([(left, top + y), (left + size, top + y)], fill=shade)
    svg = subprocess.run(["rsvg-convert", "-w", "480", "-h", "480", os.path.join(DOCS, "img", "cryptids", img + ".svg")],
                         capture_output=True, check=True).stdout
    creature = Image.open(io.BytesIO(svg)).convert("RGBA")
    card_img.paste(creature, (left + 30, top + 40), creature)
    draw.rectangle([left, top, left + size, top + size], outline="#e0a43a", width=3)

    def wrapped(text, face, width):
        lines = [""]
        for word in text.split():
            joined = (lines[-1] + " " + word).strip()
            if draw.textlength(joined, font=face) <= width or not lines[-1]:
                lines[-1] = joined
            else:
                lines.append(word)
        return lines

    points = 92
    while True:  # the largest size that fits in three lines
        face = font("abril_fatface", points)
        lines = wrapped(title, face, 520)
        if len(lines) <= 3 and max(draw.textlength(s, font=face) for s in lines) <= 520:
            break
        points -= 4
    draw.text((60, 70), "UNCONFIRMED", font=font("special_elite", 32), fill="#7fa66a")
    y = 150
    for text in lines:
        draw.text((60, y), text, font=face, fill="#e6e2d6")
        y += round(points * 1.08)
    small = font("special_elite", 32)
    y += 48
    for text in wrapped(line, small, 520):
        draw.text((60, y), text, font=small, fill="#e0a43a")
        y += 44

    out = io.BytesIO()
    card_img.quantize(128, dither=Image.Dither.NONE).save(out, "PNG", optimize=True)
    if os.path.exists(path):
        with open(path, "rb") as fh:
            if fh.read() == out.getvalue():
                return
    os.makedirs(SHARE, exist_ok=True)
    with open(path, "wb") as fh:
        fh.write(out.getvalue())


def small_sketches(names):
    """The grids' copies of the sketches: the full drawings are too heavy to show by the dozen."""
    from PIL import Image

    os.makedirs(SMALL, exist_ok=True)
    for name in names:
        out = io.BytesIO()
        with Image.open(os.path.join(SKETCHES, name)) as image:
            image.convert("L").resize((SMALL_SIZE, SMALL_SIZE), Image.LANCZOS).convert("RGB").save(out, "WEBP", quality=50, method=6)
        with open(os.path.join(SMALL, name), "wb") as fh:
            fh.write(out.getvalue())


def clear(folder, keep):
    """Deletes generated files in [folder] that this run didn't write, such as a renamed creature's."""
    for file in os.listdir(folder):
        path = os.path.join(folder, file)
        if os.path.isfile(path) and file not in keep:
            os.remove(path)
            print(f"  removed {os.path.relpath(path, ROOT)}")


def main():
    if not os.path.exists(DATA):
        sys.exit("shared/build/cryptid-review.json is missing: run this through just cryptipedia")
    creatures, names = load()
    pages = {"index.html": index_page(creatures, names)}
    for i, creature in enumerate(creatures):
        before, after = creatures[i - 1], creatures[(i + 1) % len(creatures)]
        pages[creature["id"] + ".html"] = creature_page(creature, before, after, creatures, names)
    states = {slug(name) + ".html": state_page(code, creatures, names) for code, name in names.items()}
    for file, text in pages.items():
        write(os.path.join(OUT, file), text)
    for file, text in states.items():
        write(os.path.join(OUT, "states", file), text)
    clear(OUT, pages)
    clear(os.path.join(OUT, "states"), states)

    sketches = {c["img"] + ".webp" for c in creatures if c["img"]} & set(os.listdir(SKETCHES))
    small_sketches(sorted(sketches))
    clear(SMALL, sketches)

    addresses = ["", "cryptipedia/", "privacy-policy"]
    addresses += [f"cryptipedia/{file}" for file in pages if file != "index.html"]
    addresses += [f"cryptipedia/states/{file}" for file in sorted(states)]
    write(os.path.join(DOCS, "sitemap.xml"),
          '<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
          + "".join(f"  <url><loc>{SITE}{a}</loc></url>\n" for a in addresses) + "</urlset>\n")

    # Draws any picture the pages use that's missing or out of date, which the share pictures need.
    subprocess.run([sys.executable, "-B", ART, "site", "--write"], check=True)
    shares = {"home.png"}
    share_picture(os.path.join(SHARE, "home.png"), "Something's out there.", "Go look. A cryptid investigation game for Android.", "bigfoot")
    for creature in creatures:
        if creature["img"]:
            shares.add(creature["id"] + ".png")
            share_picture(os.path.join(SHARE, creature["id"] + ".png"), creature["name"],
                          f"Reported in {where(creature, names)}" if len(creature["states"]) < len(names) else "Reported in every state",
                          creature["img"])
    clear(SHARE, shares)
    print(f"{len(creatures)} creatures and {len(states)} states in docs/cryptipedia/")


if __name__ == "__main__":
    main()

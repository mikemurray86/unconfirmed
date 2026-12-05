#!/usr/bin/env python3
"""
Builds the US state borders the game uses to tell which state the player is in, and draws as the
map players pick a state on. Nothing is looked up online: the borders ship inside the game.

The source is the Census Bureau's cartographic boundary file for states at 1:5,000,000, which is
public domain:

    https://www2.census.gov/geo/tiger/GENZ2023/shp/cb_2023_us_state_5m.zip

The script reads the shapefile straight from that zip, keeps the 50 states and DC, simplifies each
outline (the game only places the player to about 1 km, so finer detail is wasted), drops islands
too small to see or tap, and writes:

    shared/src/main/resources/state_borders.bin

Format, all big-endian: the bytes "USST", a version byte (1), a u16 count of states, then for each
state its two-letter code in ASCII, a u16 count of rings, and for each ring a u16 count of points
followed by that many (i32 longitude, i32 latitude) pairs in units of 1e-5 degrees. Rings are outer
edges and lakes alike; a point is inside a state when it's inside an odd number of its rings.
Alaska's Aleutians that cross 180 degrees are shifted to negative longitudes so the state is one
piece.

Run from the project root:  python3 tools/state_borders.py path/to/cb_2023_us_state_5m.zip
"""

import io
import struct
import sys
import zipfile

# Douglas-Peucker tolerance, in degrees. About 1 km north to south.
TOLERANCE = 0.01

# Islands smaller than this, in square degrees (about 25 km^2), are dropped. A state's largest
# ring is always kept.
MIN_AREA = 0.0025

STATES = {
    "AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "DC", "FL", "GA", "HI", "ID", "IL", "IN", "IA",
    "KS", "KY", "LA", "ME", "MD", "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH", "NJ", "NM",
    "NY", "NC", "ND", "OH", "OK", "OR", "PA", "RI", "SC", "SD", "TN", "TX", "UT", "VT", "VA", "WA",
    "WV", "WI", "WY",
}

OUT = "shared/src/main/resources/state_borders.bin"


def read_dbf(data):
    count, header_len, record_len = struct.unpack("<IHH", data[4:12])
    fields = []
    pos = 32
    while data[pos] != 0x0D:
        name = data[pos:pos + 11].split(b"\0")[0].decode()
        fields.append((name, data[pos + 16]))
        pos += 32
    rows = []
    for i in range(count):
        start = header_len + i * record_len + 1
        row = {}
        for name, length in fields:
            row[name] = data[start:start + length].decode("latin-1").strip()
            start += length
        rows.append(row)
    return rows


def read_shp(data):
    shapes = []
    pos = 100
    while pos < len(data):
        _, words = struct.unpack(">ii", data[pos:pos + 8])
        content = data[pos + 8:pos + 8 + words * 2]
        pos += 8 + words * 2
        kind = struct.unpack("<i", content[:4])[0]
        if kind != 5:
            shapes.append([])
            continue
        parts_count, points_count = struct.unpack("<ii", content[36:44])
        parts = list(struct.unpack(f"<{parts_count}i", content[44:44 + 4 * parts_count]))
        start = 44 + 4 * parts_count
        coords = struct.unpack(f"<{points_count * 2}d", content[start:start + 16 * points_count])
        points = list(zip(coords[0::2], coords[1::2]))
        rings = [points[a:b] for a, b in zip(parts, parts[1:] + [points_count])]
        shapes.append(rings)
    return shapes


def area(ring):
    return abs(sum(x0 * y1 - x1 * y0 for (x0, y0), (x1, y1) in zip(ring, ring[1:] + ring[:1]))) / 2


def simplify(points, tolerance):
    """Douglas-Peucker, without recursion so long coastlines don't overflow the stack."""
    if len(points) < 3:
        return points
    keep = [False] * len(points)
    keep[0] = keep[-1] = True
    stack = [(0, len(points) - 1)]
    while stack:
        a, b = stack.pop()
        (ax, ay), (bx, by) = points[a], points[b]
        dx, dy = bx - ax, by - ay
        length = (dx * dx + dy * dy) ** 0.5
        best, index = 0.0, -1
        for i in range(a + 1, b):
            px, py = points[i]
            if length == 0:
                d = ((px - ax) ** 2 + (py - ay) ** 2) ** 0.5
            else:
                d = abs(dy * px - dx * py + bx * ay - by * ax) / length
            if d > best:
                best, index = d, i
        if best > tolerance:
            keep[index] = True
            stack.append((a, index))
            stack.append((index, b))
    return [p for p, k in zip(points, keep) if k]


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    with zipfile.ZipFile(sys.argv[1]) as z:
        names = z.namelist()
        shp = z.read(next(n for n in names if n.endswith(".shp")))
        dbf = z.read(next(n for n in names if n.endswith(".dbf")))
    rows = read_dbf(dbf)
    shapes = read_shp(shp)

    states = []
    for row, rings in zip(rows, shapes):
        code = row["STUSPS"]
        if code not in STATES:
            continue
        if code == "AK":
            rings = [[(x - 360 if x > 0 else x, y) for x, y in ring] for ring in rings]
        largest = max(rings, key=area)
        kept = []
        for ring in rings:
            if ring is not largest and area(ring) < MIN_AREA:
                continue
            # Shapefile rings repeat their first point at the end; the format here doesn't.
            simple = simplify(ring, TOLERANCE)
            if simple[0] == simple[-1]:
                simple = simple[:-1]
            if len(simple) >= 3:
                kept.append(simple)
        states.append((code, kept))
    missing = STATES - {code for code, _ in states}
    if missing:
        sys.exit(f"The source has no borders for {sorted(missing)}")

    out = io.BytesIO()
    out.write(b"USST")
    out.write(struct.pack(">BH", 1, len(states)))
    total = 0
    for code, rings in sorted(states):
        out.write(code.encode("ascii"))
        out.write(struct.pack(">H", len(rings)))
        for ring in rings:
            out.write(struct.pack(">H", len(ring)))
            for x, y in ring:
                out.write(struct.pack(">ii", round(x * 1e5), round(y * 1e5)))
            total += len(ring)
    with open(OUT, "wb") as f:
        f.write(out.getvalue())
    print(f"{OUT}: {len(states)} states, {total} points, {len(out.getvalue()) // 1024} KB")


if __name__ == "__main__":
    main()

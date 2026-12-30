#!/usr/bin/env python3
"""
Generates the animation frames for the cryptids that walk or fly, as Android vector drawables.

Each creature is a small jointed rig. Walkers have a torso, a head, and legs and arms of two or three
bones. The script poses each walker at evenly spaced points through one full stride (both feet), sets
it down so its lowest foot touches the ground line, and writes one drawable per pose. Most fliers are
seen from the front, with wings that bend along their length as they beat. The flap runs out from the
shoulder to the tip, so the tips trail behind on the way up and whip through on the way down. The
body bobs against the wings, and the legs and tail swing behind it. Fliers get one drawable for each
point through one wingbeat. A creature that stands still gets one for each point through a loop of
whatever it does in place, like a cloak stirring in the wind.

    app/src/main/res/drawable/cryptid_<name>_walk_<NN>.xml
    app/src/main/res/drawable/cryptid_<name>_fly_<NN>.xml
    app/src/main/res/drawable/cryptid_<name>_stand_<NN>.xml

The art follows the same layers as the other cryptid art. It's drawn facing left in a 100-unit box
with the feet at y=95. There's a body in muted night colours (near-black only for creatures reported
black), limbs on the far side a shade apart so the stride reads, fur or skin detail, moonlight along
the upper-left edges, and eyeshine.

Run from the project root:  python3 tools/cryptid_frames.py [--preview DIR]
--preview also writes SVGs of every frame to DIR, for checking the art with rsvg-convert.
"""

import math
import re
import os
import sys

FRAMES = 16
GROUND = 95.0
ROOT = os.path.join(os.path.dirname(__file__), "..")
OUT = os.path.join(ROOT, "app", "src", "main", "res", "drawable")
KOTLIN = os.path.join(ROOT, "app", "src", "main", "kotlin", "app", "unconfirmed", "game", "ui", "CreatureFrames.kt")

INK = "#0B0B0B"
FAR = "#1F1C19"  # limbs on the far side, a shade lighter so they read behind the near ones
DETAIL = "#3A352F"
MOON = "#A39C8E"


def f(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


# ---- 2D helpers ---------------------------------------------------------------------------------
# Angles are in degrees from straight down, positive swinging forward (towards -x, the way it faces).


def ray(origin, angle, length):
    a = math.radians(angle)
    return (origin[0] - math.sin(a) * length, origin[1] + math.cos(a) * length)


class Frame:
    """A local coordinate frame: a point, turned by an angle (positive tips it forward)."""

    def __init__(self, origin, angle=0.0):
        self.o = origin
        self.a = math.radians(angle)

    def __call__(self, x, y):
        c, s = math.cos(self.a), math.sin(self.a)
        # Tipping forward turns the frame anticlockwise on screen (y down, facing -x).
        return (self.o[0] + x * c + y * s, self.o[1] - x * s + y * c)


def shape(fr, cmds):
    """Path data from commands in a local frame: ('M', x, y), ('L', x, y), ('C', x1, y1, x2, y2, x, y), ('Z',)."""
    out = []
    for c in cmds:
        op, pts = c[0], c[1:]
        xy = []
        for i in range(0, len(pts), 2):
            px, py = fr(pts[i], pts[i + 1])
            xy += [f(px), f(py)]
        out.append(op + ",".join(xy) if xy else op)
    return "".join(out)


def capsule(p, q, r1, r2):
    """A limb bone: a tapered capsule from p (radius r1) to q (radius r2) with round ends."""
    dx, dy = q[0] - p[0], q[1] - p[1]
    n = math.hypot(dx, dy) or 1e-6
    ux, uy = dx / n, dy / n
    nx, ny = -uy, ux
    a = (p[0] + nx * r1, p[1] + ny * r1)
    b = (q[0] + nx * r2, q[1] + ny * r2)
    bt = (q[0] + ux * r2, q[1] + uy * r2)
    c = (q[0] - nx * r2, q[1] - ny * r2)
    d = (p[0] - nx * r1, p[1] - ny * r1)
    dt = (p[0] - ux * r1, p[1] - uy * r1)
    R1, R2 = f(r1), f(r2)
    return (
        f"M{f(a[0])},{f(a[1])}L{f(b[0])},{f(b[1])}"
        f"A{R2},{R2} 0 0 0 {f(bt[0])},{f(bt[1])}A{R2},{R2} 0 0 0 {f(c[0])},{f(c[1])}"
        f"L{f(d[0])},{f(d[1])}"
        f"A{R1},{R1} 0 0 0 {f(dt[0])},{f(dt[1])}A{R1},{R1} 0 0 0 {f(a[0])},{f(a[1])}Z"
    )


def circle(c, r):
    return f"M{f(c[0] - r)},{f(c[1])}a{f(r)},{f(r)} 0,1 1,{f(2 * r)},0a{f(r)},{f(r)} 0,1 1,{f(-2 * r)},0"


def segment(p, q, t0, t1):
    """The part of the line p→q between fractions t0 and t1, as a stroke."""
    a = (p[0] + (q[0] - p[0]) * t0, p[1] + (q[1] - p[1]) * t0)
    b = (p[0] + (q[0] - p[0]) * t1, p[1] + (q[1] - p[1]) * t1)
    return f"M{f(a[0])},{f(a[1])}L{f(b[0])},{f(b[1])}"


def side_stroke(p, q, r, t0, t1, side=1.0, inset=0.6):
    """A line along one edge of the bone p→q, `side` 1 for its forward-facing edge."""
    dx, dy = q[0] - p[0], q[1] - p[1]
    n = math.hypot(dx, dy) or 1e-6
    nx, ny = dy / n * side, -dx / n * side
    off = r - inset
    return segment((p[0] + nx * off, p[1] + ny * off), (q[0] + nx * off, q[1] + ny * off), t0, t1)


def tufts(p, q, r, count, side=1.0, length=2.2, t0=0.2, t1=0.85):
    """Short fur strokes along the edge of the bone p→q, angled down it."""
    dx, dy = q[0] - p[0], q[1] - p[1]
    n = math.hypot(dx, dy) or 1e-6
    ux, uy = dx / n, dy / n
    nx, ny = uy * side, -ux * side
    out = []
    for i in range(count):
        t = t0 + (t1 - t0) * (i / max(1, count - 1))
        bx, by = p[0] + dx * t + nx * (r - 0.4), p[1] + dy * t + ny * (r - 0.4)
        ex, ey = bx + (ux * 0.8 + nx * 0.6) * length, by + (uy * 0.8 + ny * 0.6) * length
        out.append(f"M{f(bx)},{f(by)}L{f(ex)},{f(ey)}")
    return "".join(out)


def lowest(points):
    return max(p[1] for p in points)


# ---- Gait curves ---------------------------------------------------------------------------------
# phase runs 0..2π over one full stride. At 0 the leg is under the body moving back (mid-stance);
# at π/2 it's furthest back, about to lift; at 3π/2 furthest forward, about to land.


def thigh_angle(phase, amp, lean=0.0):
    return lean - amp * math.sin(phase)


def knee_flex(phase, stance, swing):
    # The knee folds most early in the swing, just after the foot lifts off behind.
    s = max(0.0, math.sin(phase - math.pi * 0.62))
    return stance + swing * s**1.4


def biped_leg(hip, phase, thigh, shin, amp, stance_flex, swing_flex, lean=0.0):
    a = thigh_angle(phase, amp, lean)
    knee = ray(hip, a, thigh)
    sa = a - knee_flex(phase, stance_flex, swing_flex)
    ankle = ray(knee, sa, shin)
    # The heel comes up as the leg trails behind, and the foot hangs toes-down as it swings through.
    p = phase % (2 * math.pi)
    roll = 34 * smooth(0.6, 1.75, p) * (1 - smooth(1.9, 4.1, p))
    return a, knee, sa, ankle, roll


def biped_foot(ankle, roll, heel, toe, depth):
    """Points of a flat foot under the ankle, pitched by `roll` degrees: heel up and toes down."""
    fr = Frame(ankle, roll)
    return [fr(heel, depth * 0.3), fr(heel, depth), fr(-toe, depth), fr(-toe - 1.0, depth * 0.55), fr(-toe * 0.4, -0.5)]


def plant_feet(near, far, thigh, shin, heel, toe, depth):
    """
    Puts a foot under each of a pair of biped_leg() legs hung from (0, 0), so that both stay on one level ground.
    A trailing foot pushes off from its toes: they stay where they'd be if it were flat, and the ankle comes up and
    over them, bending the knee. Returns both legs again, changed to match, and the two feet's points.
    """
    ground = max(near[3][1], far[3][1]) + depth
    legs, feet = [], []
    for leg in (near, far):
        a, knee, sa, ankle, roll = leg
        foot = biped_foot(ankle, roll, heel, toe, depth)
        dx = (ankle[0] - toe) - foot[2][0]
        dy = min(0.0, ground - lowest(foot))
        if roll > 0.01:
            ankle = (ankle[0] + dx, ankle[1] + dy)
            knee = reach((0, 0), ankle, thigh, shin, -1)
            a = math.degrees(math.atan2(-knee[0], knee[1]))
            sa = math.degrees(math.atan2(knee[0] - ankle[0], ankle[1] - knee[1]))
            foot = biped_foot(ankle, roll, heel, toe, depth)
        legs.append((a, knee, sa, ankle, roll))
        feet.append(foot)
    return legs[0], legs[1], feet


def bare_foot(art, ankle, shin_angle, roll, ball, skin, line, nail, toes, claw=0.0, cleft=None):
    """
    A bare foot in one piece: heel, instep and ankle, running up into the shin, for plant_feet(..., 4.4, 4.6, 4.4).
    `ball` is the ball of the foot, where the toes bend, so they stay flat on the ground while the heel comes up.
    `toes` are (x, y, radius) from the ball, the far side of the foot first. With `claw` they end in claws that long,
    otherwise in nails. `cleft` is how far back from the tips the toes are parted: all the way if it's None. Returns the shin's frame, for drawing the leg down to the ankle over it.
    """
    sole = Frame(ankle, roll)
    lift = max(0.0, GROUND - ball[1])
    toe = Frame(ball, min(roll, math.degrees(math.asin(min(1.0, lift / 5.0)))))
    for x, y, r in toes:
        root = toe(0.6, y - 0.2) if cleft is None else toe(x + cleft, y)
        art.fill(line, capsule(root, toe(x, y), r + 0.4, r + 0.4), 0.9)
        art.fill(skin, capsule(toe(1.2, y - 0.2), toe(x, y), r + 0.1, r))
        if cleft is not None:
            art.fill(skin, capsule(toe(1.2, y - 0.2), toe(x + cleft, y), r + 0.45, r + 0.45))
        if claw:
            art.fill(nail, poly([toe(x - r * 0.5, y - r * 0.75), toe(x - r - claw, y + r * 0.85), toe(x - r * 0.6, y + r * 0.6)]))
        else:
            art.fill(nail, capsule(toe(x - r * 0.45, y - r * 0.35), toe(x - r * 0.75, y + r * 0.1), 0.42, 0.36), 0.9)
    shank = Frame(ankle, -shin_angle)
    front, back = shank(-3.0, -7), shank(3.2, -7)
    s = [sole(*p) for p in ((4.0, -1.6), (5.6, 0.6), (5.4, 4.4), (3.0, 4.4), (-1.2, 3.9), (-4.4, 4.4), (-5.6, 3.6),
                            (-5.4, 1.2), (-4.2, 0.4), (-3.2, -0.6), (-2.9, -2.6))]
    art.fill(skin, path([("M", *back), ("L", *s[0]), ("C", *s[1], *s[2], *s[3]), ("Q", *s[4], *s[5]),
                         ("C", *s[6], *s[7], *s[8]), ("Q", *s[9], *s[10]), ("L", *front), ("Z",)]))
    return shank


def foot_path(pts):
    (a, b, c, d, e) = pts
    return (
        f"M{f(a[0])},{f(a[1])}L{f(b[0])},{f(b[1])}L{f(c[0])},{f(c[1])}"
        f"Q{f(d[0])},{f(d[1])} {f(e[0])},{f(e[1])}Z"
    )


# ---- Output ---------------------------------------------------------------------------------------


class Art:
    def __init__(self):
        self.layers = []

    def fill(self, color, data, alpha=None):
        # Each closed shape gets its own path. Merged into one, overlapping parts drawn in opposite
        # directions would cancel out and leave holes.
        for part in re.findall(r"M[^M]*", data):
            self.layers.append(("fill", color, part, alpha, None))

    def stroke(self, color, data, width, alpha=None):
        if data:
            self.layers.append(("stroke", color, data, alpha, width))

    def xml(self, comment):
        out = [
            '<?xml version="1.0" encoding="utf-8"?>',
            f"<!-- {comment} Generated by tools/cryptid_frames.py: edit the rig there, not this file. -->",
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
            '    android:width="100dp"',
            '    android:height="100dp"',
            '    android:viewportWidth="100"',
            '    android:viewportHeight="100">',
        ]
        for kind, color, data, alpha, width in self.layers:
            out.append("    <path")
            if kind == "fill":
                out.append(f'        android:fillColor="{color}"')
                if alpha is not None:
                    out.append(f'        android:fillAlpha="{alpha}"')
            else:
                out.append(f'        android:strokeColor="{color}"')
                if alpha is not None:
                    out.append(f'        android:strokeAlpha="{alpha}"')
                out.append(f'        android:strokeWidth="{width}"')
                out.append('        android:strokeLineCap="round"')
                out.append('        android:strokeLineJoin="round"')
            out.append(f'        android:pathData="{data}" />')
        out.append("</vector>")
        return "\n".join(out) + "\n"

    def svg(self):
        out = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="300" height="300">',
               '<rect width="100" height="100" fill="#6E7F86"/>',
               f'<line x1="0" y1="{GROUND}" x2="100" y2="{GROUND}" stroke="#40504f" stroke-width="0.4"/>']
        for kind, color, data, alpha, width in self.layers:
            a = 1 if alpha is None else alpha
            if kind == "fill":
                out.append(f'<path d="{data}" fill="{color}" fill-opacity="{a}"/>')
            else:
                out.append(f'<path d="{data}" fill="none" stroke="{color}" stroke-opacity="{a}" '
                           f'stroke-width="{width}" stroke-linecap="round" stroke-linejoin="round"/>')
        out.append("</svg>")
        return "\n".join(out)


def eyes(art, glow_color, centers, r_glow, r_eye):
    art.fill(glow_color, "".join(circle(c, r_glow) for c in centers), 0.3)
    art.fill(glow_color, "".join(circle(c, r_eye) for c in centers))


def coat(near, far, detail):
    """
    Paints a rig drawn in the shared near-black INK, FAR and DETAIL in its own colours instead, for
    creatures that are reported a colour other than black. Muted, so they still look like night.
    """
    swap = {INK: near, FAR: far, DETAIL: detail}

    def wrap(rig):
        def drawn(phase):
            art = rig(phase)
            art.layers = [(kind, swap.get(color, color), data, alpha, width) for kind, color, data, alpha, width in art.layers]
            return art
        drawn.__name__ = rig.__name__
        return drawn
    return wrap


# ---- Bigfoot ------------------------------------------------------------------------------------
# The figure from the 1967 film: massive and upright with a slight forward lean, a cone-crowned head
# sunk into huge shoulders with no neck to speak of, a heavy brow, a barrel chest, long arms that
# hang to the knees and swing wide, heavy legs on bent knees, big flat feet, and shaggy hair hanging
# off the backs of the arms and legs.


def fringe(p, q, r, count, side=1.0, length=2.4, width=1.1, t0=0.2, t1=0.85, droop=0.8):
    """Pointed locks of hair hanging off one edge of the bone p→q, as filled triangles."""
    dx, dy = q[0] - p[0], q[1] - p[1]
    n = math.hypot(dx, dy) or 1e-6
    ux, uy = dx / n, dy / n
    nx, ny = uy * side, -ux * side
    out = []
    for i in range(count):
        t = t0 + (t1 - t0) * (i / max(1, count - 1))
        bx, by = p[0] + dx * t + nx * (r - 0.8), p[1] + dy * t + ny * (r - 0.8)
        # The tip hangs out from the edge and down, with gravity as well as along the bone.
        tx = ux * droop + nx * 0.7
        ty = uy * droop + ny * 0.7 + 0.5
        m = math.hypot(tx, ty) or 1e-6
        tip = (bx + tx / m * length, by + ty / m * length)
        a = (bx - ux * width, by - uy * width)
        b = (bx + ux * width, by + uy * width)
        out.append(f"M{f(a[0])},{f(a[1])}L{f(tip[0])},{f(tip[1])}L{f(b[0])},{f(b[1])}Z")
    return "".join(out)


@coat("#3B2A1F", "#2A1E16", "#56402F")
def bigfoot(phase):
    thigh, shin = 22.0, 20.0
    near_leg = biped_leg((0, 0), phase, thigh, shin, 24, 14, 46, lean=4)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 24, 14, 46, lean=4)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 4.0, 10.0, 5.0)
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (50.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    # The body rocks a little with each step, and the head barely moves on that thick neck.
    rock = 1.5 * math.sin(2 * phase)
    torso = Frame(hip, 9 + rock)
    shoulder = torso(1, -23)
    neck = torso(-7, -27)
    nod = 1.5 * math.sin(2 * phase + 0.8)
    head = Frame(neck, 2 + nod)

    def arm(ph):
        # ph -π/2 is the arm furthest forward, when the elbow bends most.
        fwd = max(0.0, -math.sin(ph))
        upper = -3 - 26 * math.sin(ph)
        elbow = ray(shoulder, upper, 19)
        lower = upper + 4 + 18 * fwd
        wrist = ray(elbow, lower, 18)
        hand = ray(wrist, lower + 4 + 8 * fwd, 6.5)
        return elbow, wrist, hand

    near_arm = arm(phase + math.pi)
    far_arm = arm(phase)

    art = Art()

    def leg_parts(leg, foot, color):
        _, knee, _, ankle, _ = leg
        k, a = place(knee), place(ankle)
        h = place((0, 0))
        art.fill(color, capsule(h, k, 9.0, 6.4) + capsule(k, a, 6.4, 4.2) + foot_path([place(p) for p in foot]))
        # Hair hanging off the back of the thigh and the calf.
        art.fill(color, fringe(h, k, 9.0, 3, side=1, length=2.6, t0=0.35, t1=0.9)
                 + fringe(k, a, 6.4, 3, side=1, length=2.2, t0=0.05, t1=0.55))
        return h, k, a

    def arm_parts(a, color):
        e, w, hd = a
        art.fill(color, capsule(shoulder, e, 6.6, 5.0) + capsule(e, w, 5.0, 3.8) + capsule(w, hd, 4.0, 3.0))
        # The shaggy hair under the upper arm and off the back of the forearm.
        art.fill(color, fringe(shoulder, e, 6.6, 3, side=1, length=2.4, t0=0.4, t1=0.95)
                 + fringe(e, w, 5.0, 3, side=1, length=2.6, t0=0.0, t1=0.6))

    arm_parts(far_arm, FAR)
    leg_parts(far_leg, feet[1], FAR)

    # A barrel chest and big belly in front, a long straight back, and a great hump of shoulder that
    # rises behind the head so there's no neck.
    body = shape(torso, [
        ("M", 9, 6), ("C", 12.5, -3, 13.5, -14, 12, -22), ("C", 11, -29, 6, -34, 0, -35.5),
        ("L", -6, -31), ("C", -11, -29, -14.5, -24, -14, -17), ("C", -13.5, -10, -11, -6, -9.5, -2),
        ("C", -8.5, 1, -8, 4, -6, 7), ("Z",),
    ])
    # Hair standing out along the back, over the buttocks, and at the back of the crown.
    back_hair = shape(torso, [
        ("M", 12.3, -18), ("L", 13.9, -13.5), ("L", 12.8, -14), ("L", 13.8, -8.5), ("L", 12.4, -9.2),
        ("L", 12.9, -3.5), ("L", 11.6, -4.5), ("L", 11.4, 1.5), ("L", 10.2, 0), ("L", 10.6, -18), ("Z",),
        ("M", 8.5, -31), ("L", 11.6, -27.5), ("L", 10.4, -27.6), ("L", 12.4, -24), ("L", 10.5, -25), ("Z",),
    ])
    # A cone-crowned head with the peak towards the back, a heavy shelf of brow over sunken eyes, a
    # broad flat nose, and a jutting jaw.
    skull = shape(head, [
        ("M", 6, -1), ("C", 6, -7, 4.5, -12, 1.5, -15.5), ("C", -2, -14, -6.5, -12, -9.5, -8.5),
        ("L", -12, -7), ("L", -11.6, -5.6), ("L", -10.2, -5), ("L", -11.2, -3.6),
        ("C", -12.8, -2.8, -12.8, -1.2, -11.8, -0.6), ("L", -11.4, 0.6), ("L", -12, 1.6),
        ("C", -11.5, 3.8, -9, 5, -6, 5), ("C", -2, 5, 3, 3.5, 6, -1), ("Z",),
    ])
    art.fill(INK, body + back_hair + skull)
    # Fur on the chest and belly, the pecs, the line of the brow and the mouth.
    art.stroke(DETAIL, "".join([
        shape(torso, [("M", -12.5, -20), ("C", -10, -16.5, -6, -16.5, -3, -19)]),
        shape(torso, [("M", -11, -9), ("C", -9, -6, -6, -6, -4, -8)]),
        shape(torso, [("M", -12.5, -13), ("L", -11, -11.5)]), shape(torso, [("M", -9, -13.5), ("L", -7.5, -12)]),
        shape(torso, [("M", 10, -27), ("L", 12.5, -24.5)]), shape(torso, [("M", 11.5, -2), ("L", 13, 1)]),
        shape(head, [("M", -9.5, -6.8), ("Q", -7.5, -6, -6, -6.8)]),
        shape(head, [("M", -11.2, 0.6), ("Q", -9.5, 1.2, -8, 0.6)]),
        shape(head, [("M", -2, -11), ("L", 0, -9)]), shape(head, [("M", 1, -8), ("L", 3, -6)]),
    ]), 0.8, 0.9)
    art.stroke(MOON, "".join([
        shape(head, [("M", 1, -15), ("C", -3, -13.6, -6.5, -11.5, -9.3, -8.6)]),
        shape(torso, [("M", -7, -30.5), ("C", -11, -28.5, -14, -24, -13.6, -18)]),
        shape(torso, [("M", 0.5, -35), ("C", 5, -34, 9, -31, 11, -26)]),
    ]), 0.8, 0.45)

    h, k, a = leg_parts(near_leg, feet[0], INK)
    art.stroke(MOON, side_stroke(k, a, 6.4, 0.15, 0.85, -1) + side_stroke(h, k, 9.0, 0.3, 0.85, -1), 0.8, 0.45)

    arm_parts(near_arm, INK)
    e, w, hd = near_arm
    art.stroke(MOON, side_stroke(shoulder, e, 6.6, 0.2, 0.8, -1) + side_stroke(e, w, 5.0, 0.15, 0.7, -1), 0.8, 0.45)
    eyes(art, "#F2C14E", [head(-8.6, -4.8)], 2.1, 0.85)
    return art


# ---- Prairie Giant -------------------------------------------------------------------------------
# Very tall and thin, upright, walking stiffly with long arms barely moving: wrong in a quiet way.


def prairie_giant(phase):
    thigh, shin = 24.0, 23.0
    near_leg = biped_leg((0, 0), phase, thigh, shin, 17, 3, 34)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 17, 3, 34)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 2.2, 6.0, 2.6)
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (50.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    torso = Frame(hip, 3 + 0.6 * math.sin(2 * phase))
    shoulder = torso(0, -29)
    neck = torso(-0.5, -32)
    head = Frame(neck, 4 * math.sin(2 * phase - 1.2) * 0.3)

    def arm(ph):
        upper = 2 - 8 * math.sin(ph)
        elbow = ray(shoulder, upper, 20)
        lower = upper + 3 + 6 * max(0.0, -math.sin(ph))
        wrist = ray(elbow, lower, 19)
        return elbow, wrist, lower

    near_arm, far_arm = arm(phase + math.pi), arm(phase)
    art = Art()

    def arm_parts(a, color):
        e, w, lower = a
        art.fill(color, capsule(shoulder, e, 2.4, 1.8) + capsule(e, w, 1.8, 1.4))
        # Long fingers, curling a little at the tips.
        tips = []
        for spread, length in ((-9, 8.5), (-1, 9.5), (8, 8.0)):
            mid = ray(w, lower + spread, length * 0.6)
            tip = ray(mid, lower + spread + 14, length * 0.4)
            tips.append(f"M{f(w[0])},{f(w[1])}L{f(mid[0])},{f(mid[1])}L{f(tip[0])},{f(tip[1])}")
        art.stroke(color, "".join(tips), 0.9)

    def leg_parts(leg, foot, color):
        _, knee, _, ankle, _ = leg
        k, a = place(knee), place(ankle)
        art.fill(color, capsule(place((0, 0)), k, 3.4, 2.4) + capsule(k, a, 2.4, 1.6) + foot_path([place(p) for p in foot]))
        return k, a

    arm_parts(far_arm, FAR)
    leg_parts(far_leg, feet[1], FAR)
    # Narrow everywhere, the shoulders square and bony, the waist thinner than the hips.
    body = shape(torso, [
        ("M", 3.6, 3), ("C", 3, -6, 2.6, -12, 3.4, -18), ("C", 4.2, -23, 4.6, -28, 3.6, -30),
        ("L", 1, -31.5), ("L", -2, -31.5), ("L", -4.6, -30), ("C", -5.4, -27, -5, -22, -4.2, -18),
        ("C", -3.4, -12, -3.6, -6, -4, 3), ("Z",),
    ])
    skull = shape(head, [
        ("M", 1.6, 0.5), ("L", 2.4, -3), ("C", 4, -6, 3.5, -11.5, 0, -12),
        ("C", -3.5, -12, -4.5, -7, -3.6, -3.5), ("C", -3.2, -1.5, -2, 0.2, -1.2, 0.5), ("Z",),
    ])
    art.fill(INK, body + skull)
    # Ribs showing through, and a thin mouth.
    art.stroke(DETAIL, "".join([
        shape(torso, [("M", -4.4, -25), ("Q", -0.5, -23.5, 3.6, -25)]),
        shape(torso, [("M", -4.2, -21.5), ("Q", -0.5, -20, 3.4, -21.5)]),
        shape(torso, [("M", -3.8, -18), ("Q", -0.5, -16.5, 3, -18)]),
        shape(head, [("M", -2.6, -3), ("L", 0, -2.2), ("L", 2, -3)]),
    ]), 0.7, 0.9)
    art.stroke(MOON, "".join([
        shape(head, [("M", -0.5, -11.8), ("C", -3.4, -11.5, -4.4, -7.5, -3.6, -4)]),
        shape(torso, [("M", -4.4, -29.5), ("C", -5, -26, -4.6, -22, -4, -18)]),
    ]), 0.7, 0.45)
    k, a = leg_parts(near_leg, feet[0], INK)
    art.stroke(MOON, side_stroke(k, a, 2.4, 0.1, 0.9, 1, inset=0.4), 0.7, 0.45)
    arm_parts(near_arm, INK)
    e, w, _ = near_arm
    art.stroke(MOON, side_stroke(shoulder, e, 2.4, 0.15, 0.85, 1, inset=0.4), 0.7, 0.45)
    eyes(art, "#E8E2D0", [head(-3, -7), head(0.4, -7)], 1.6, 0.55)
    return art


# ---- Ringdocus -------------------------------------------------------------------------------------
# Drawn from the photographs of the mount shot near Ennis in the 1880s and shown for years in
# Sherwood's museum: a lean, wolf-like animal, long in the leg, standing high at the shoulders with
# its back sloping down to lower hindquarters like a hyena's. A long, narrow muzzle drawn back in a
# snarl, upright pointed ears, a shaggy coat of dark grizzled grey-brown that's roughest over the neck
# and shoulders, and a bushy tail hanging low behind.

RING_COAT = "#2A2521"
RING_FAR = "#3A332D"
RING_DETAIL = "#463F37"
RING_GRIZZLE = "#7A7165"


def ringdocus(phase):
    hind_near, fore_near = phase, phase + math.pi * 0.5
    hind_far, fore_far = phase + math.pi, phase + math.pi * 1.5

    # The body is tipped back, the shoulders well above the hips. Local x runs back along the body.
    rise = 0.8 * math.sin(2 * phase + 0.5)
    pitch = -12 + 1.0 * math.sin(2 * phase)
    body = Frame((34, 55 + rise), pitch)
    sh, hp = body(-2, 2), body(32, 1)

    def fore_leg(ph):
        fwd, lift = foot_cycle(ph, 23, 5.5)
        paw = (sh[0] - fwd - 1, GROUND - 1.8 - lift)
        # In the swing the wrist folds and the paw trails behind it.
        wrist = (paw[0] + 0.8 - 0.9 * lift, paw[1] - 3.2 + 0.2 * lift)
        elbow = reach(sh, wrist, 19, 17.5, 1)
        return elbow, wrist, paw

    def hind_leg(ph):
        fwd, lift = foot_cycle(ph, 23, 5.5)
        paw = (hp[0] - fwd + 1, GROUND - 1.8 - lift)
        hock = (paw[0] + 3.6 + 0.8 * lift, paw[1] - 8.5)
        knee = reach(hp, hock, 13.5, 12.5, -1)
        return knee, hock, paw

    legs = {"fn": fore_leg(fore_near), "ff": fore_leg(fore_far), "hn": hind_leg(hind_near), "hf": hind_leg(hind_far)}
    nod = 2.5 * math.sin(2 * phase - 0.5)
    head_angle = 7 + nod
    head = Frame(body(-14, -1), head_angle)
    art = Art()

    def paw(p, color):
        art.fill(color, path([("M", p[0] - 3.2, p[1] + 1.8), ("C", p[0] - 3.2, p[1] - 1.4, p[0] + 2, p[1] - 1.6, p[0] + 2.2, p[1] + 1.8), ("Z",)]))
        art.stroke(color, "".join(f"M{f(p[0] - 2.4 + k * 1.2)},{f(p[1] + 1.2)}L{f(p[0] - 3.4 + k * 1.2)},{f(p[1] + 2.0)}" for k in range(3)), 0.5)

    def fore_parts(l, color):
        e, w, p = l
        art.fill(color, capsule(sh, e, 5.6, 3.0) + capsule(e, w, 2.8, 2.1) + capsule(w, p, 2.1, 1.9))
        paw(p, color)
        # Long hair off the back of the upper leg.
        art.fill(color, fringe(sh, e, 5.0, 3, side=1, length=2.6, t0=0.4, t1=0.95))
        return e, w

    def hind_parts(l, color):
        k, h, p = l
        art.fill(color, capsule(hp, k, 7.0, 3.6) + capsule(k, h, 3.4, 2.1) + capsule(h, p, 2.1, 1.9))
        paw(p, color)
        art.fill(color, fringe(hp, k, 6.4, 3, side=-1, length=2.8, t0=0.3, t1=0.8))
        return k, h

    fore_parts(legs["ff"], RING_FAR)
    hind_parts(legs["hf"], RING_FAR)

    # The bushy tail, hanging low from the rump and swinging, with ragged hair along both sides.
    tail = [body(37.5, -3.5)]
    angle = -64.0
    for i in range(8):
        angle += 6 + 4 * math.sin(phase - i * 0.6)
        tail.append(ray(tail[-1], angle, 3.1))
    radii = [2.2, 3.0, 3.5, 3.7, 3.6, 3.2, 2.6, 1.8, 0.9]
    art.fill(RING_COAT, "".join(capsule(tail[i], tail[i + 1], radii[i], radii[i + 1]) for i in range(8)))
    art.fill(RING_COAT, "".join(fringe(tail[i], tail[i + 1], radii[i], 2, side=sd, length=2.0, width=0.8, t0=0.2, t1=0.8)
                                for i in range(1, 7) for sd in (-1, 1)))

    # The torso: deep in the chest, high and hunched over the shoulders, sloping down to the rump,
    # tucked up at the belly.
    torso = shape(body, [
        ("M", -7, 3), ("C", -8, -4, -6, -10, 0, -11.5), ("C", 8, -12, 18, -9, 28, -7.5),
        ("C", 35, -6.5, 39.5, -4, 39, 1), ("C", 38.5, 5, 35, 6.5, 30, 5.5), ("C", 24, 4, 18, 4.5, 12, 7),
        ("C", 6, 9.5, 0, 10.5, -4, 8.5), ("C", -6.5, 7, -7, 5, -7, 3), ("Z",),
    ])
    # The neck, thick with hair, running forward and a little down to the head.
    neck = poly([body(-3, -10.5), head(2.5, -6.5), head(3.5, 3), body(-6.5, 6.5)])
    # A long, narrow wolf's muzzle, the lips drawn back off the teeth.
    skull = shape(head, [
        ("M", 3.5, -5), ("C", 1, -7, -3, -7.2, -5.5, -5.8), ("C", -8, -4.6, -12, -3.2, -17, -1.8),
        ("C", -18.6, -1.4, -18.8, 0.2, -17.6, 0.8), ("L", -9, 1.2), ("C", -6, 1.4, -3, 2.4, -1, 3), ("L", 3.5, 3.5), ("Z",),
    ])
    # The lower jaw hangs a little open from the head, opening and closing as it breathes.
    gape = 3.5 + 1.5 * math.sin(2 * phase + 1)
    jaw = Frame(head(-3, 2.4), head_angle + gape)
    lower = shape(jaw, [("M", 2, -0.2), ("L", -13, 0.2), ("C", -14, 0.4, -14, 1.8, -12.8, 2.0), ("C", -8, 2.8, -2, 3.4, 4, 2.4), ("Z",)])
    ears = shape(head, [("M", -1.6, -6.2), ("L", 0.2, -13.5), ("L", 3.2, -5.4), ("Z",)])
    art.fill(RING_COAT, torso + neck + skull + lower + ears)
    # Teeth bared along both jaws.
    art.fill("#D9D2BF", "".join(poly([head(x - 0.45, 0.9), head(x, 2.4 if k % 3 == 0 else 1.8), head(x + 0.45, 0.9)])
                                for k, x in enumerate((-16.6, -15.2, -13.8, -12.4, -11, -9.6)))
             + "".join(poly([jaw(x - 0.45, 0.4), jaw(x, -1.4 if k % 2 == 0 else -0.9), jaw(x + 0.45, 0.4)])
                       for k, x in enumerate((-12.4, -11, -9.6, -8.2))), 0.9)

    # The shaggy coat: a ragged mane standing up along the neck and over the shoulders, and long
    # hair hanging under the chest and belly.
    mane = ""
    for i, t in enumerate([k / 9 for k in range(10)]):
        x, y = -4 + 22 * t, -11.2 + 1.6 * t - 0.4 * math.sin(t * math.pi)
        h = 2.0 * (1 - t) + 0.9 + 0.7 * ((i * 7) % 3) / 2
        lean = 2.6 + 0.4 * math.sin(phase + i)
        mane += poly([body(x - 1.4, y + 1.4), body(x + lean, y - h), body(x + 2.0, y + 1.0)])
    for t in (0.15, 0.4, 0.65):
        b = (head(2.8, -6.6)[0] * (1 - t) + body(-3, -10.5)[0] * t, head(2.8, -6.6)[1] * (1 - t) + body(-3, -10.5)[1] * t)
        mane += poly([(b[0] - 1.5, b[1] + 1), (b[0] + 1.6, b[1] - 2.2), (b[0] + 1.6, b[1] + 1)])
    shag = "".join(poly([body(x - 1.6, y), body(x + 0.8 + 0.3 * math.sin(phase * 2 + x), y + 2.4 + 0.8 * (k % 2)), body(x + 1.6, y)])
                   for k, (x, y) in enumerate([(-5, 7.5), (-1, 9.4), (3, 9.6), (7, 8.6), (11, 7.2), (15, 5.4), (19, 4.6), (23, 4.6)]))
    shag += "".join(poly([(b[0] - 1.2, b[1]), (b[0] - 0.2, b[1] + 3), (b[0] + 1.2, b[1])])
                    for b in (head(1, 3.4), head(-1.5, 3.0), body(-6.6, 4.5)))
    art.fill(RING_COAT, mane + shag)

    fe, fw = fore_parts(legs["fn"], RING_COAT)
    hk, hh = hind_parts(legs["hn"], RING_COAT)

    # Grizzled hair, the line of the mouth, and the moon along the mane, the muzzle and the near legs.
    grizzle = "".join(tufts(body(x, -9.5 + 0.08 * x), body(x + 6, -8.6 + 0.08 * x), 1.2, 2, side=-1, length=2.2)
                      for x in range(-2, 30, 6))
    art.stroke(RING_GRIZZLE, grizzle, 0.6, 0.4)
    art.stroke(RING_DETAIL, shape(head, [("M", -17, 0.6), ("L", -8, 1.3), ("Q", -5, 1.6, -3.4, 0.6)]), 0.6, 0.9)
    art.stroke(MOON, "".join([
        shape(head, [("M", -1, -6.6), ("C", -4, -6.6, -8, -4.6, -12, -3.2), ("L", -16.6, -2)]),
        shape(body, [("M", 1, -11.6), ("C", 8, -12, 18, -9.2, 27, -7.8)]),
        side_stroke(sh, fe, 5.6, 0.3, 0.85, 1, inset=0.8),
        side_stroke(fe, fw, 2.8, 0.1, 0.9, 1, inset=0.5),
        side_stroke(hh, legs["hn"][2], 2.1, 0.1, 0.8, 1, inset=0.4),
    ]), 0.7, 0.45)
    art.stroke(MOON, shape(head, [("M", -1.2, -6.6), ("L", 0.3, -12.6)]), 0.6, 0.4)
    eyes(art, "#E3A83A", [head(-7.2, -3.6)], 1.5, 0.6)
    return art


# ---- Gumberoo -------------------------------------------------------------------------------------
# Cox (1910): the size of a black bear and built like one, but "almost hairless", the body "smooth,
# tough and shiny" with "not even a wrinkle", apart from "prominent eyebrows and some long, bristly
# hairs on its chin". The specimens seen were coal black, though Cox thought that might be soot from
# the burned-out cedars it dens in. So: bare, greyish-pink bear skin, blacked with soot along the back,
# the crown and the paws, under a rubbery shine. A bear's head: domed skull, a clear stop at the brow,
# a blunt muzzle and round ears. A high shoulder hump, a heavy belly, a stub of a tail and a slow
# rolling walk with the head swinging low. Fire is the one thing that kills it, so its eyes glow like
# embers and threads of smoke rise off its back.

GUMB_SKIN = "#6E5C5E"
GUMB_FAR = "#4F4446"
GUMB_DETAIL = "#3A3032"
GUMB_SOOT = "#1C1918"  # dry charcoal soot: matte, never shined
GUMB_BRISTLE = "#9C9083"


def gumberoo(phase):
    hind_near, fore_near = phase, phase + math.pi * 0.5
    hind_far, fore_far = phase + math.pi, phase + math.pi * 1.5
    # A slow walk: each paw stays planted and slides back exactly with the ground, and the four
    # touch down in turn (hind, fore, hind, fore), so the body always has three paws under it.
    stride = 22

    def fore_leg(ph, shoulder):
        fwd, lift = foot_cycle(ph, stride, 5)
        wrist = (shoulder[0] - fwd + 1, GROUND - 5.4 - lift)
        elbow = reach(shoulder, wrist, 18, 16, 1)
        # The paw sits flat on the ground in stance and curls back under as it swings forward.
        toe = ray(wrist, 90 - 12 * lift, 5)
        return elbow, wrist, toe

    def hind_leg(ph, hip):
        fwd, lift = foot_cycle(ph, stride, 5)
        ankle = (hip[0] - fwd + 2, GROUND - 5.0 - lift)
        knee = reach(hip, ankle, 18, 17, -1)
        # Flat-footed like a bear: the whole sole goes down, heel and all.
        toe = ray(ankle, 90 - 9 * lift, 6.5)
        return knee, ankle, toe

    rise = 1.0 * math.sin(2 * phase + 0.5)
    pitch = 1.5 * math.sin(2 * phase)
    body = Frame((56, GROUND - 44 + rise), pitch)
    sh, hp = body(-19, 6), body(19, 8)
    legs = {
        "fn": fore_leg(fore_near, sh), "ff": fore_leg(fore_far, sh),
        "hn": hind_leg(hind_near, hp), "hf": hind_leg(hind_far, hp),
    }

    def place(p):
        return p

    # The head swings low and rises again, twice each stride, as a bear's does.
    nod = 4.0 * math.sin(2 * phase - 0.6)
    head = Frame(body(-27, -1), -8 + nod)
    art = Art()

    def fore_parts(l, color):
        e, w, t = (place(p) for p in l)
        s = body(-19, 6)
        art.fill(color, capsule(s, e, 10.5, 7.0) + capsule(e, w, 6.6, 5.4) + capsule(w, t, 4.6, 4.0))
        return e, w, t

    def hind_parts(l, color):
        k, a, t = (place(p) for p in l)
        s = body(19, 8)
        art.fill(color, capsule(s, k, 12.0, 7.2) + capsule(k, a, 6.8, 5.0) + capsule(a, t, 4.4, 4.0))
        return k, a, t

    def soot_paw(l, r_mid, r_joint, r_paw):
        # Soot to the ankle, from walking through burns, a hair inside the limb's own outline.
        j, w, t = (place(p) for p in l)
        mid = ((j[0] + w[0]) / 2, (j[1] + w[1]) / 2)
        upper = ((j[0] + 3 * w[0]) / 4, (j[1] + 3 * w[1]) / 4)
        art.fill(GUMB_SOOT, capsule(mid, w, r_mid - 0.1, r_joint - 0.1) + capsule(w, t, r_paw - 0.1, 3.9), 0.35)
        art.fill(GUMB_SOOT, capsule(upper, w, r_joint - 0.1, r_joint - 0.1) + capsule(w, t, r_paw - 0.1, 3.9), 0.45)

    fore_parts(legs["ff"], GUMB_FAR)
    soot_paw(legs["ff"], 6.0, 5.4, 4.6)
    hind_parts(legs["hf"], GUMB_FAR)
    soot_paw(legs["hf"], 5.9, 5.0, 4.4)

    top = [("M", -30, 2), ("C", -31, -8, -26, -17, -16, -19.5), ("C", -8, -21, -2, -18, 6, -16.5),
           ("C", 18, -15, 30, -11, 33, -1)]
    torso = shape(body, top + [
        ("C", 35, 8, 30, 15, 22, 17), ("C", 12, 21.5, -6, 22.5, -18, 18),
        ("C", -26, 15, -30, 10, -30, 2), ("Z",),
    ])
    stub = shape(body, [("M", 32, -4), ("C", 35, -4.5, 36, -2, 34.5, -0.5), ("L", 32.5, 0), ("Z",)])
    neck = poly([body(-24, -15), head(6, -9), head(6, 6), body(-28, 10)])
    # A bear's head: the skull domes up behind the eyes, drops at the stop, and runs out into a
    # straight, blunt muzzle with a deep chin.
    crown = [("M", 6, -8), ("C", 4, -12, -1, -14.5, -6, -13.5), ("C", -9, -13, -10.5, -11, -11.5, -9)]
    skull = shape(head, crown + [
        ("C", -12.5, -8, -14, -7.6, -16, -7.2), ("L", -20.5, -6.4),
        ("C", -22.4, -6, -23.2, -4.4, -22.8, -2.8), ("C", -22.4, -1.2, -21.4, -0.2, -20, 0.2),
        ("C", -18.5, 1.6, -15.5, 3.6, -12, 4.4), ("C", -6, 5.6, 2, 7, 6, 4),
        ("C", 8, 0, 7.5, -5, 6, -8), ("Z",),
    ])
    art.fill(GUMB_FAR, circle(head(4, -12.4), 2.6))
    art.fill(GUMB_SKIN, torso + stub + neck + skull)
    art.fill(GUMB_SKIN, circle(head(0.2, -13.4), 3.0))
    art.fill(GUMB_DETAIL, circle(head(0.0, -13.6), 1.5))
    # Soot over the back and down the shoulders. It's dry and powdery, so it's built up from thin
    # washes that each reach a little lower, leaving a soft, smudged edge rather than a hard one,.
    for alpha, edge in (
        (0.22, [("Q", 31, 7, 26, 5), ("Q", 21, 2, 17, 7), ("Q", 13, 3, 7, 3), ("Q", 2, 6, -3, 2),
                ("Q", -9, 0, -13, 5), ("Q", -19, 6, -23, 9), ("Q", -28, 9, -30, 2)]),
        (0.3, [("Q", 30, 1, 25, 0), ("Q", 20, -3, 16, 1), ("Q", 11, 0, 7, -3), ("Q", 2, -4, -3, -2),
               ("Q", -8, 0, -12, -5), ("Q", -17, -5, -21, -1), ("Q", -26, 3, -30, 2)]),
        (0.45, [("Q", 28, -6, 23, -8), ("Q", 18, -9, 14, -7), ("Q", 9, -6, 5, -10), ("Q", 0, -11, -5, -9),
                ("Q", -10, -8, -13, -12), ("Q", -18, -12, -22, -6), ("Q", -26, -2, -30, 2)]),
    ):
        art.fill(GUMB_SOOT, shape(body, top + edge + [("Z",)]), alpha)
    art.fill(GUMB_SOOT, shape(head, crown + [
        ("Q", -8, -9.6, -5, -10), ("Q", -2, -8.4, 1, -9), ("Q", 4, -7.2, 6, -7), ("Z",),
    ]), 0.3)
    art.fill(GUMB_SOOT, shape(head, crown + [
        ("Q", -8, -10.8, -5, -11.6), ("Q", -2, -10.4, 1, -11), ("Q", 4, -9, 6, -8), ("Z",),
    ]), 0.45)
    art.fill(GUMB_SOOT, circle(head(0.2, -13.4), 3.0), 0.55)
    # A dark, leathery nose pad.
    art.fill(GUMB_SOOT, shape(head, [
        ("M", -20.6, -6.2), ("C", -22.4, -6, -23.2, -4.4, -22.8, -2.8), ("C", -21.6, -2.6, -20.4, -3.4, -20.2, -4.6),
        ("C", -20.1, -5.4, -20.3, -6, -20.6, -6.2), ("Z",),
    ]))
    # The prominent brow ridge, with its few coarse hairs.
    art.fill(GUMB_DETAIL, shape(head, [
        ("M", -12.6, -9.2), ("C", -11.5, -11.6, -8, -12.4, -5.6, -11.2), ("C", -8, -10.8, -10.5, -10.2, -12.6, -9.2), ("Z",),
    ]))
    brows = "".join(shape(head, [("M", x, y), ("Q", x - 1.2, y - 1.6, x - 2.6, y - 2.4)])
                    for x, y in ((-11.6, -10.4), (-9.8, -11.3), (-8.0, -11.7), (-6.4, -11.6)))
    art.stroke(GUMB_BRISTLE, brows, 0.5, 0.85)

    fe, fw, ft = fore_parts(legs["fn"], GUMB_SKIN)
    soot_paw(legs["fn"], 6.0, 5.4, 4.6)
    hk, ha, ht = hind_parts(legs["hn"], GUMB_SKIN)
    soot_paw(legs["hn"], 5.9, 5.0, 4.4)

    # Smooth hide, so the only lines are the mouth and the long bristles on the chin.
    art.stroke(GUMB_DETAIL, shape(head, [("M", -20, 0), ("C", -17.5, 1.2, -15, 1.6, -12.5, 1.0)]), 0.8, 0.9)
    chin = "".join(shape(head, [("M", x, y), ("Q", x + 0.6, y + l * 0.6, x + 1.8, y + l)])
                   for x, y, l in ((-19.2, 1.4, 3.4), (-17.6, 2.4, 4.6), (-16, 3.2, 5.0), (-14.4, 3.8, 4.4), (-12.8, 4.2, 3.2)))
    art.stroke(GUMB_BRISTLE, chin, 0.5, 0.85)
    # The shine that makes it look hairless and rubbery sits on the bare skin only: the soot over it
    # is matte. A bright line on the muzzle, the haunch and the upper near limbs.
    art.stroke(MOON, "".join([
        shape(body, [("M", 31.5, 5), ("C", 30.5, 9, 28, 13, 24, 15.5)]),
        shape(head, [("M", -14, -7.2), ("L", -20.4, -6.0)]),
        side_stroke(hk, ha, 6.8, 0.1, 0.45, 1, inset=0.8),
        side_stroke(fe, fw, 6.6, 0.15, 0.45, 1, inset=0.8),
    ]), 1.0, 0.5)
    # Threads of smoke off its back, drifting up and back as it walks.
    smoke = ""
    for base, height, drift, lag in ((body(2, -17), 15, 4.0, 0.0), (body(12, -15.5), 10, 3.0, 1.7)):
        pts = [base]
        for i in range(1, 7):
            t = i / 6
            # The curl travels up the thread once a stride, so the cycle loops cleanly.
            pts.append((base[0] + drift * t + 1.8 * t * math.sin(phase - lag - i * 0.9), base[1] - height * t))
        smoke += f"M{f(pts[0][0])},{f(pts[0][1])}" + "".join(
            f"Q{f(pts[i][0])},{f(pts[i][1])} {f((pts[i][0] + pts[i + 1][0]) / 2)},{f((pts[i][1] + pts[i + 1][1]) / 2)}"
            for i in range(1, 6)
        )
    art.stroke("#8A8378", smoke, 2.2, 0.22)
    art.stroke("#A59D90", smoke, 0.9, 0.5)
    eyes(art, "#E8743B", [head(-9.4, -8.4)], 1.9, 0.7)
    return art


# ---- Billiwhack Monster ------------------------------------------------------------------------------
# Upright and muscular, part goat, part ape, part man: a long goat's face hung with a beard, drooping
# ears, and a pair of heavy ram's horns that twist back and curl round past the ears. Coarse, shaggy
# grey-white hair hangs ragged off the back, the chest and the backs of the arms and thighs. The arms
# hang in front of the chest and end in claws. The legs are a goat's: a forward knee, then the hock
# high up and angled back, then a long cannon bone down to a cloven hoof. A heavy, swaggering walk.

BILLI_FUR = "#9C998F"
BILLI_FAR = "#76736C"
BILLI_DETAIL = "#6C6961"
BILLI_MOON = "#E2DED3"
BILLI_HORN = "#3E3830"
BILLI_HORN_FAR = "#2C2823"
BILLI_HORN_RIDGE = "#615A4E"
BILLI_HOOF = "#26221E"


def billiwhack(phase):
    thigh, shin, cannon = 17.0, 17.0, 12.0
    stride, lift, duty = 24.0, 7.0, 0.6
    hip = (54.0, 53.4 - 0.9 * math.cos(2 * phase))

    def leg(ph):
        fx, up = foot_cycle(ph, stride, lift, duty)
        swing = up / lift
        # The hoof's sole: flat on the ground in stance, tipping toe-down as it lifts.
        sole = (hip[0] - fx, GROUND - up)
        roll = 38 * swing
        hoof = Frame(sole, roll)
        hoof_top = hoof(0.2, -3.2)
        # The cannon bone leans back from the hoof to the hock, more as the hoof trails and lifts.
        trail = max(0.0, -fx) / (stride / 2)
        tilt = math.radians(28 + 10 * trail + 28 * swing)
        hock = (hoof_top[0] + math.sin(tilt) * cannon, hoof_top[1] - math.cos(tilt) * cannon)
        knee = reach(hip, hock, thigh, shin, bend=-1)
        pts = [hoof(-3.2, 0), hoof(2.0, 0), hoof(1.7, -3.2), hoof(-1.6, -3.2)]
        return knee, hock, hoof_top, pts, hoof

    near_leg, far_leg = leg(phase), leg(phase + math.pi)

    rock = 1.5 * math.sin(2 * phase)
    torso = Frame(hip, 14 + rock)
    shoulder = torso(-2.5, -24)
    neck = torso(-7, -27.5)
    nod = 3 * math.sin(2 * phase + 0.8)
    head = Frame(neck, 16 + nod)

    def arm(ph):
        fwd = max(0.0, -math.sin(ph))
        upper = 8 - 15 * math.sin(ph)
        elbow = ray(shoulder, upper, 14)
        lower = upper + 10 + 14 * fwd
        wrist = ray(elbow, lower, 13)
        hand = ray(wrist, lower + 8 + 10 * fwd, 4.5)
        return elbow, wrist, hand, lower + 8 + 10 * fwd

    near_arm, far_arm = arm(phase + math.pi), arm(phase)
    art = Art()

    def leg_parts(l, color, near):
        knee, hock, hoof_top, pts, hoof = l
        art.fill(color, capsule(hip, knee, 7.6, 5.4) + capsule(knee, hock, 5.0, 2.6) + capsule(hock, hoof_top, 2.3, 1.9))
        # Shaggy hair off the back of the thigh, and a fetlock tuft above the hoof.
        art.fill(color, fringe(hip, knee, 7.6, 4, side=-1, length=3.0, width=1.2, t0=0.25, t1=0.9))
        art.fill(color, fringe(knee, hock, 5.0, 2, side=-1, length=2.2, width=1.0, t0=0.2, t1=0.55))
        art.fill(BILLI_HOOF, poly(pts))
        # The cleft between the two toes.
        art.stroke(color, shape(hoof, [("M", -0.6, -2.6), ("L", -1.0, 0)]), 0.6)
        if near:
            art.stroke(BILLI_DETAIL, tufts(hip, knee, 7.0, 3, side=1, t0=0.35, t1=0.8), 0.8, 0.9)
            art.stroke(BILLI_MOON, side_stroke(hip, knee, 7.6, 0.15, 0.75, 1), 0.8, 0.5)
            art.stroke(BILLI_MOON, side_stroke(knee, hock, 5.0, 0.1, 0.5, 1), 0.7, 0.4)

    def arm_parts(a, color, near):
        e, w, hd, ha = a
        # A broad, hairy hand: three thick fingers, slightly curled, each tipped with a hooked claw.
        fingers, claws = [], []
        for d in (-30, 0, 30):
            base = ray(hd, ha + d, 1.0)
            knuckle = ray(base, ha + d * 1.2, 3.2)
            tip = ray(knuckle, ha + d * 1.2 + 30, 2.2)
            fingers.append(capsule(base, knuckle, 1.05, 0.85) + capsule(knuckle, tip, 0.85, 0.7))
            cf = Frame(tip, -(ha + d * 1.2 + 55))
            claws.append(poly([cf(-0.7, -0.4), cf(0.7, -0.4), cf(0.15, 2.6)]))
        hand = capsule(e, w, 4.4, 3.2) + capsule(w, hd, 3.2, 2.6) + "".join(fingers)
        limb = capsule(shoulder, e, 6.0, 4.6) + hand
        if near:
            # A dark rim so the near forearm and hand stand out where they cross the body.
            art.stroke(BILLI_DETAIL, hand, 1.4)
        art.fill(color, limb)
        art.fill(color, fringe(e, w, 4.4, 3, side=-1, length=2.6, width=1.0, t0=0.2, t1=0.8))
        art.fill(BILLI_HORN, "".join(claws))
        if near:
            art.stroke(BILLI_MOON, side_stroke(shoulder, e, 6.0, 0.2, 0.8, 1), 0.8, 0.5)

    def horn(base, color, sweep):
        # A ram's horn: thick at the skull, twisting up and back, then down and round past the ear.
        pts = [base]
        angle = 222.0 + sweep
        for i in range(10):
            pts.append(ray(pts[-1], angle, 2.8 - i * 0.17))
            angle += 24 + i * 3.5
        rs = [2.7 - i * 0.18 for i in range(11)]
        art.fill(color, "".join(capsule(pts[i], pts[i + 1], rs[i], rs[i + 1]) for i in range(10)))
        return pts, rs

    # Far side first: arm, leg, horn.
    arm_parts(far_arm, BILLI_FAR, False)
    leg_parts(far_leg, BILLI_FAR, False)
    horn(head(0.8, -9.8), BILLI_HORN_FAR, nod - 8)

    # Barrel-chested and broad at the shoulders, narrowing to the hips.
    body = shape(torso, [
        ("M", 7, 4), ("C", 11, -5, 13.5, -16, 10.5, -25), ("C", 7.5, -30.5, -1, -33, -7, -31),
        ("L", -12, -27), ("C", -16.5, -21, -15.5, -14, -10.5, -8), ("C", -8, -4, -7.5, 0, -7, 4), ("Z",),
    ])
    # A thick neck joining the head to the shoulders.
    neck_fill = capsule(torso(-4, -26), head(-1, -2), 6.0, 4.6)
    # A long goat's face, sloping from the brow down to the muzzle.
    skull = shape(head, [
        ("M", 4, -3), ("C", 4, -9, -1, -11, -5, -10), ("L", -13.5, -3.5), ("C", -15.5, -2, -15.6, 1.4, -13.6, 2.6),
        ("L", -9, 3.8), ("C", -5, 4.6, 0, 4.2, 3.5, 1.5), ("Z",),
    ])
    # The beard hangs straight down from the chin whatever the head does.
    chin = head(-9.5, 3.6)
    beard_fr = Frame(chin, 0.4 * nod)
    beard = shape(beard_fr, [("M", -2.2, -0.6), ("L", -1.4, 8.5), ("L", 0.0, 5.0), ("L", 1.0, 7.6), ("L", 2.0, 3.6), ("L", 3.6, 4.6), ("L", 3.4, -1.0), ("Z",)])
    # Shaggy hair along the back and hanging under the chest.
    back = fringe(torso(11.0, -24), torso(9.5, -2), 1.5, 7, side=1, length=2.8, width=1.5, t0=0.05, t1=0.95, droop=2.0)
    chest = fringe(torso(-12.0, -24), torso(-9.0, -7), 1.5, 4, side=1, length=2.8, width=1.3, t0=0.15, t1=0.95)
    art.fill(BILLI_FUR, body + neck_fill + skull + beard + back + chest)
    # A drooping ear, out from under the horn.
    ear = shape(head, [("M", 0.5, -4.5), ("C", 4, -4, 7.5, -1.5, 8.8, 1.6), ("C", 6, 0.8, 3, -1.2, 0.2, -2.6), ("Z",)])
    art.fill(BILLI_FAR, ear)

    pts, rs = horn(head(-0.6, -9.2), BILLI_HORN, nod)
    ridges = []
    for i in range(1, 9):
        p, q = pts[i], pts[i + 1]
        dx, dy = q[0] - p[0], q[1] - p[1]
        n = math.hypot(dx, dy) or 1e-6
        r = rs[i] * 0.9
        ridges.append(
            f"M{f(p[0] + dy / n * r)},{f(p[1] - dx / n * r)}"
            f"L{f(p[0] - dy / n * r + dx * 0.35)},{f(p[1] + dx / n * r + dy * 0.35)}"
        )
    art.stroke(BILLI_HORN_RIDGE, "".join(ridges), 0.6, 0.9)

    art.stroke(BILLI_DETAIL, "".join([
        shape(torso, [("M", -8.5, -21), ("C", -5, -17, -1, -17, 2, -21)]),
        shape(torso, [("M", 3, -12), ("L", 5, -9)]), shape(torso, [("M", 6, -19), ("L", 8, -16)]),
        shape(head, [("M", -13.8, 1.4), ("L", -11.2, 2.1)]),
        shape(beard_fr, [("M", 0.6, 2.2), ("L", 0.4, 5.4)]),
    ]), 0.8, 0.9)
    art.fill(BILLI_HOOF, circle(head(-14.2, -0.8), 0.7), 0.8)
    art.stroke(BILLI_MOON, "".join([
        shape(head, [("M", -4.5, -9.6), ("L", -12.8, -3.6)]),
        shape(torso, [("M", -11, -26.5), ("C", -14.5, -21, -14, -14, -10, -8.5)]),
    ]), 0.8, 0.5)
    eyes(art, "#F2C14E", [head(-6.2, -6.0)], 2.0, 0.75)

    leg_parts(near_leg, BILLI_FUR, True)
    arm_parts(near_arm, BILLI_FUR, True)
    return art


# ---- Fresno Nightcrawlers ----------------------------------------------------------------------------
# Always seen in pairs: two small white figures that are nearly all legs, a small blank head sitting
# right on top of the hips, no arms and hardly any body. They walk with a stiff, smooth glide, legs
# swinging from the hip with the knees barely bending and the head never bobbing. The second walks a
# little behind and further off, out of step with the first.

CRAWLER = "#E9E6DC"
CRAWLER_FAR = "#BDB8AC"
CRAWLER_DETAIL = "#A8A397"


def nightcrawler_one(art, phase, x, ground, scale, fade):
    thigh, shin = 21.0 * scale, 22.0 * scale
    legs = [biped_leg((0, 0), ph, thigh, shin, 19, 2, 22) for ph in (phase, phase + math.pi)]
    # The legs end in points: whatever prints it leaves are tiny.
    toes = [ray(l[3], l[2] + 20, 2.5 * scale) for l in legs]
    low = lowest([l[3] for l in legs] + toes) + 0.8 * scale
    hip = (x, ground - low)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    def leg_parts(l, toe, color):
        k, a, t = place(l[1]), place(l[3]), place(toe)
        art.fill(color, capsule(hip, k, 3.0 * scale, 2.0 * scale) + capsule(k, a, 2.0 * scale, 1.2 * scale)
                 + capsule(a, t, 1.2 * scale, 0.7 * scale), fade)
        return k, a

    leg_parts(legs[1], toes[1], CRAWLER_FAR)
    # A small round head set right on the hips, with only a stub of a waist between.
    head = Frame(hip, 0)
    blob = shape(head, [
        ("M", 0, 2.5 * scale), ("C", 4 * scale, 2.5 * scale, 4.5 * scale, -2 * scale, 3.8 * scale, -6 * scale),
        ("C", 3 * scale, -10.5 * scale, -3 * scale, -10.5 * scale, -3.8 * scale, -6 * scale),
        ("C", -4.5 * scale, -2 * scale, -4 * scale, 2.5 * scale, 0, 2.5 * scale), ("Z",),
    ])
    art.fill(CRAWLER, blob, fade)
    k, a = leg_parts(legs[0], toes[0], CRAWLER)
    art.stroke(CRAWLER_DETAIL, shape(head, [("M", -3 * scale, -1 * scale), ("Q", 0, 0.5 * scale, 3 * scale, -1 * scale)])
               + side_stroke(k, a, 2.0 * scale, 0.1, 0.9, -1, inset=0.5), 0.6, 0.8 if fade is None else 0.8 * fade)


def nightcrawler(phase):
    art = Art()
    # The one behind is drawn first, smaller and higher up the ground, a little out of step.
    nightcrawler_one(art, phase + 0.9, 63.0, GROUND - 4, 0.82, 0.85)
    nightcrawler_one(art, phase, 40.0, GROUND, 1.0, None)
    return art


# ---- Lake Chelan Monster ------------------------------------------------------------------------------
# The dragon of the 1892 newspaper story, hauled out on the shore: the legs and body of an alligator
# and the head of a serpent. It goes low, its belly just clear of the stones, on short legs that
# sprawl out from its sides with the elbows and knees pushed up and out, each foot ending in hooked
# claws. A narrower neck lifts a flat, wedge-shaped snake's head that flicks its forked tongue, teeth
# set close along the lip. A single row of plates runs down the back and on down a heavy tail as long
# as the body, which droops to the ground and swings as it walks. The story calls it a great white
# dragon, so its hide is bone-pale.

CHELAN = "#BCB8AB"
CHELAN_FAR = "#918D81"
CHELAN_BELLY = "#CFCBBF"
CHELAN_DETAIL = "#858176"
CHELAN_CLAW = "#4B4740"
CHELAN_MOUTH = "#55514A"
CHELAN_TONGUE = "#6E3B3A"
CHELAN_MOON = "#ECE9E0"


def lake_chelan(phase):
    art = Art()
    dy = 0.5 * math.sin(2 * phase + 0.4)
    sway = math.sin(phase)
    stride, duty = 14.0, 0.68

    def leg(root, ph, color, fore):
        # A sprawling reptile leg seen side-on: bones longer than the drop to the ground, so the
        # elbow (behind) or knee (in front) folds up high and out from the body.
        fwd, lift = foot_cycle(ph, stride, 3.2, duty)
        ankle = (root[0] - fwd - (2.0 if fore else -1.0), GROUND - 2.4 - lift)
        upper, lower = (7.0, 7.4) if fore else (7.8, 7.6)
        joint = reach(root, ankle, upper, lower, 1 if fore else -1)
        r0, r1, r2 = (3.7, 2.6, 1.9) if fore else (4.8, 3.0, 2.1)
        # The foot: a flat sole reaching forward to the toes, which droop while it swings.
        toe = (ankle[0] - (3.4 if fore else 4.4), GROUND - 2.2 - lift * 0.6)
        art.fill(color, capsule(root, joint, r0, r1) + capsule(joint, ankle, r1, r2) + capsule(ankle, toe, r2 * 0.8, 1.1))
        # Three hooked claws fanning out from the toes.
        claws = ""
        for k in (-1, 0, 1):
            s = (toe[0] - 0.5, toe[1] + 0.35 * k)
            e = (s[0] - 2.3 + 0.4 * abs(k), s[1] + 1.25)
            claws += f"M{f(s[0])},{f(s[1])}Q{f(s[0] - 1.7)},{f(s[1] - 0.2)} {f(e[0])},{f(e[1])}"
        art.stroke(CHELAN_CLAW, claws, 0.75)
        return joint, ankle

    shoulder, hip = (32.0, 82.0 + dy), (58.0, 81.5 + dy)
    leg(shoulder, phase + math.pi * 1.5, CHELAN_FAR, True)
    leg(hip, phase + math.pi, CHELAN_FAR, False)

    # The tail: as long as the body, heavy at the hips, drooping to the ground, the swing running
    # down it from root to tip.
    tail = []
    for k in range(19):
        t = k / 18
        # It starts well inside the body, so its top carries on from the line of the back.
        x = 54 + 43 * t
        y = 79.5 + dy * (1 - t) + 12.5 * t ** 1.5 + 1.5 * t * math.sin(phase - 3.0 * t)
        tail.append((x, y, 6.0 * (1 - t) ** 0.85 + 0.4))
    art.fill(CHELAN, poly([(x, y - r) for x, y, r in tail] + [(x, y + r) for x, y, r in reversed(tail)]))

    # A long, low barrel of a body.
    body = path([
        ("M", 25, 79.5), ("C", 28, 74.6, 37, 73.4, 45, 73.4), ("C", 54, 73.4, 61, 74.2, 65, 77.2),
        ("L", 66, 84.8), ("C", 58, 87.4, 41, 87.8, 32, 86.4), ("C", 27, 85.6, 24.5, 83.4, 25, 79.5), ("Z",),
    ], 0, dy)

    # The neck: narrower than the body, lifting the head forward and a little up, swaying.
    p0, p1 = (29.0, 79.5 + dy), (21.0, 79.0 + dy)
    p2 = (18.5 + 0.5 * math.cos(phase), 71.0 + dy + 0.9 * sway)
    neck_pts = []
    for k in range(8):
        t = k / 7
        neck_pts.append(((1 - t) ** 2 * p0[0] + 2 * t * (1 - t) * p1[0] + t * t * p2[0],
                         (1 - t) ** 2 * p0[1] + 2 * t * (1 - t) * p1[1] + t * t * p2[1]))
    nr = [4.8 - 0.3 * k for k in range(8)]
    neck = "".join(capsule(neck_pts[k], neck_pts[k + 1], nr[k], nr[k + 1]) for k in range(7))

    # The head: a serpent's flat wedge, broad at the jaw hinge and tapering to a rounded snout,
    # dipping and lifting a little as it looks about.
    head = Frame((p2[0] + 1.0, p2[1] + 0.4), 6 + 4 * math.sin(phase * 2 + 1.2))
    skull = shape(head, [
        ("M", 2.2, -2.8), ("C", -1, -3.8, -6, -3.6, -9.6, -2.5), ("C", -11.8, -1.9, -13, -0.6, -12.8, 0.6),
        ("C", -12.6, 1.7, -11.2, 2.1, -9.2, 2.2), ("L", -3, 2.9), ("C", 0.2, 3.3, 2.8, 2.7, 3.4, 0.9),
        ("C", 3.8, -0.8, 3.4, -2.1, 2.2, -2.8), ("Z",),
    ])
    art.fill(CHELAN, body + neck + skull)

    # The paler belly, throat and lower jaw.
    art.fill(CHELAN_BELLY, path([
        ("M", 26, 84), ("C", 28.5, 86, 33, 86.6, 41, 87.2), ("C", 50, 87.4, 59, 86.8, 65.8, 84.4),
        ("L", 65.8, 83.2), ("C", 59, 85.4, 50, 86, 41, 85.8), ("C", 34, 85.4, 29, 85, 26, 84), ("Z",),
    ], 0, dy), 0.7)

    # The forked tongue, flicked out now and then.
    flick = max(0.0, math.sin(phase * 2 - 0.6)) ** 3
    if flick > 0.05:
        a, b = head(-12.6, 1.0), head(-12.6 - 4.4 * flick, 1.5)
        tongue = f"M{f(a[0])},{f(a[1])}L{f(b[0])},{f(b[1])}"
        for d in (-0.7, 0.8):
            c = head(-12.6 - 5.8 * flick, 1.5 + d * flick)
            tongue += f"M{f(b[0])},{f(b[1])}L{f(c[0])},{f(c[1])}"
        art.stroke(CHELAN_TONGUE, tongue, 0.5)

    # A single row of plates down the back, leaning back, carrying on smaller down the tail.
    def back_top(x):
        return 73.5 + dy + 0.0016 * (x - 46) ** 2 * 3.2
    plates = ""
    for x in range(31, 63, 3):
        base, h = back_top(x) + 0.9, 2.9 - abs(x - 46) * 0.05
        plates += (f"M{f(x - 1.5)},{f(base)}Q{f(x - 0.6)},{f(base - h - 0.5)} {f(x + 0.3)},{f(base - h)}"
                   f"Q{f(x + 1.1)},{f(base - h * 0.4)} {f(x + 1.6)},{f(base)}Z")
    for k in range(4, 17):
        x, y, r = tail[k]
        nx_, ny_, nr_ = tail[k + 1]
        base, h = y - r + 0.7, 2.2 * (1 - (k - 3) / 15)
        plates += (f"M{f(x - 0.9)},{f(base)}Q{f(x - 0.3)},{f(base - h - 0.3)} {f(x + 0.3)},{f(base - h)}"
                   f"Q{f(x + 0.9)},{f(base - h * 0.4)} {f(nx_ - 0.3)},{f(ny_ - nr_ + 0.7)}Z")
    # Two small plates start the row on the back of the neck.
    for k in (1, 3):
        (x, y), r = neck_pts[k], nr[k]
        plates += poly([(x + 1.0, y - r + 0.6), (x + 0.3, y - r - 1.1), (x - 0.6, y - r + 0.6)])
    art.fill(CHELAN_DETAIL, plates)

    # Scales: staggered rows of small arcs along the flank, opening toward the tail, and on down it.
    scales = ""
    for row, (y, x0, x1) in enumerate(((77.0, 32, 62), (80.2, 30, 63), (83.4, 34, 60))):
        for x in range(x0 + (row % 2) * 2, x1, 4):
            yy = y + dy
            scales += f"M{f(x)},{f(yy - 1.0)}Q{f(x - 1.3)},{f(yy)} {f(x)},{f(yy + 1.0)}"
    for k in range(4, 16):
        x, y, r = tail[k]
        s = 0.25 + r * 0.12
        scales += f"M{f(x)},{f(y - s)}Q{f(x - s * 1.3)},{f(y)} {f(x)},{f(y + s)}"
    art.stroke(CHELAN_DETAIL, scales, 0.5, 0.6)

    # The mouth: a long thin line curving up to the hinge, small teeth meeting along it, and a brow
    # ridge over the eye.
    art.stroke(CHELAN_MOUTH, shape(head, [("M", -12.4, 0.9), ("L", -3.5, 1.5), ("C", -1.5, 1.6, -0.2, 1.2, 0.6, 0.4)]), 0.55, 0.9)
    teeth = "".join(poly([head(x - 0.35, 1.05 + 0.067 * (x + 12.4)), head(x, (1.05 + 0.067 * (x + 12.4)) + (-0.8 if up else 0.8)),
                          head(x + 0.35, 1.05 + 0.067 * (x + 12.4))])
                    for x, up in ((-11, False), (-9.6, True), (-8.2, False), (-6.8, True), (-5.4, False)))
    art.fill("#F2EFE6", teeth, 0.9)
    art.stroke(CHELAN_DETAIL, shape(head, [("M", -7.6, -2.0), ("Q", -5.6, -2.9, -3.4, -2.1)]), 0.6, 0.9)

    # Moonlight along the top of the snout, the neck and the front of the back.
    art.stroke(CHELAN_MOON, "".join([
        shape(head, [("M", -11.8, -1.6), ("C", -9, -2.8, -5, -3.2, -1, -3.0)]),
        "M" + "L".join(f"{f(x + 0.4)},{f(y - r + 0.6)}" for (x, y), r in list(zip(neck_pts, nr))[1:6]),
        path([("M", 27, 77.6), ("C", 31, 75.0, 38, 74.3, 46, 74.3)], 0, dy),
    ]), 0.7, 0.5)
    eyes(art, "#C8E05A", [head(-5.5, -0.9)], 1.5, 0.6)

    leg(hip, phase, CHELAN, False)
    leg(shoulder, phase + math.pi * 0.5, CHELAN, True)
    return art


# ---- Batsquatch -------------------------------------------------------------------------------------
# The winged ape of Mount Rainier, nine feet tall: huge shoulders and a deep chest in shaggy bluish fur, a
# wolf's face with yellow eyes, sharp straight teeth and tufted ears, long arms with clawed hands, and
# furred thighs on bare bird's feet. The great leathery wings grow from its back, behind the arms. It's
# seen from the front, with its head turned a little to the left so the muzzle shows, and its beats are
# slow and laboured for something so heavy.

BAT_FUR = "#33415F"
BAT_FAR = "#293550"
BAT_SHADE = "#1D263B"
BAT_LIT = "#506286"
BAT_WING = "#20242F"
BAT_WING_DARK = "#171A23"
BAT_BONE = "#434B5F"
BAT_SKIN = "#5A5C69"
BAT_SKIN_DARK = "#40424E"
BAT_CLAW = "#12131A"
BAT_TEETH = "#EDE9DC"
BAT_EYE = "#F2C14E"
BAT_SIZE = 0.89  # the body against its wings, which fill the box from side to side

BAT_WRIST = (17, -8)
BAT_TIPS = [(46, -1), (43.5, 12), (35, 22), (23, 27.5), (11, 29), (0, 25)]


def bat_membrane():
    """The wing's outline, its trailing edge hung in curves between the finger tips."""
    edge = []
    for (x0, y0), (x1, y1) in zip(BAT_TIPS, BAT_TIPS[1:]):
        for k in range(6):
            t = k / 6
            pull = 0.62 * t * (1 - t)
            x, y = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t
            # Each stretch of skin is drawn in towards the wrist, where the fingers meet.
            edge.append((x + (BAT_WRIST[0] - x) * pull, y + (BAT_WRIST[1] - y) * pull))
    return [(0, -2), (8, -4), BAT_WRIST, (27, -7.6), (37, -5)] + edge + [BAT_TIPS[-1]]


BAT_WING_SHAPE = bat_membrane()


def batsquatch(phase):
    bob = 3.0 * math.sin(phase - 0.7)
    beat = wingbeat(phase, 15, 31, 46, 1.0, droop=9)
    # The wing bends a few units out from its root, so the root stays along the back.
    angle = lambda x: beat(x) * smooth(0, 9, x)
    chord = 0.92 - 0.12 * math.cos(phase)
    k = BAT_SIZE
    trunk = Frame((50.5, 58.5 + bob), 2 + 1.2 * math.sin(phase - 1.2))
    torso = lambda x, y: trunk(x * k, y * k)
    wl, wr = pair(torso(-5, -25), torso(5, -25), angle, chord, size=0.93)
    art = Art()

    # The wings: dark skin over long finger bones, with a darker fold behind each finger.
    art.fill(BAT_WING, wl.poly(BAT_WING_SHAPE) + wr.poly(BAT_WING_SHAPE))
    for w in (wl, wr):
        for (x0, y0), (x1, y1) in zip(BAT_TIPS[:-1], BAT_TIPS[1:]):
            mid = (x0 * 0.62 + x1 * 0.38, y0 * 0.62 + y1 * 0.38)
            mid = (mid[0] + (BAT_WRIST[0] - mid[0]) * 0.17, mid[1] + (BAT_WRIST[1] - mid[1]) * 0.17)
            art.fill(BAT_WING_DARK, w.poly([BAT_WRIST, (x0, y0), mid]), 0.85)
        art.stroke(BAT_BONE, "".join(w.line([BAT_WRIST, tip]) for tip in BAT_TIPS[1:-1]), 0.8, 0.95)
        art.stroke(BAT_BONE, w.line([BAT_WRIST, (27, -7.6), (37, -5), BAT_TIPS[0]]), 1.2)
        art.stroke(BAT_BONE, w.line([(0, -1), (8, -3.4), BAT_WRIST]), 2.6)
        art.stroke(BAT_CLAW, w.line([BAT_WRIST, (17.6, -11.4), (20.2, -13)], 3), 1.3)
    art.stroke(MOON, wl.line([(3, -3.2), (8, -4.6), (17, -9), (27, -8), (37, -5.4), (45, -1.8)]), 0.7, 0.5)
    art.stroke(MOON, wr.line([(8, -4.6), (17, -9), (27, -8), (37, -5.4)]), 0.6, 0.28)

    # The shared helpers, at the body's own size.
    def go(origin, a, length):
        return ray(origin, a, length * k)

    def bone(p, q, r0, r1):
        return capsule(p, q, r0 * k, r1 * k)

    def rim(p, q, r0, t0, t1):
        return side_stroke(p, q, r0 * k, t0, t1, -1)

    def ticks(p, q, r0, count, side, length, t0, t1):
        return tufts(p, q, r0 * k, count, side=side, length=length * k, t0=t0, t1=t1)

    def shag(p, q, r0, r1, count, side, length, width, t0, t1):
        """Locks of fur down one edge of a tapering limb, rooted well inside it, longer and shorter by turns."""
        out = ""
        for n in range(count):
            t = t0 + (t1 - t0) * n / max(1, count - 1)
            long = length * (1.35 if n % 2 == 0 else 1.0)
            out += fringe(p, q, (r0 + (r1 - r0) * t - 0.5) * k, 1, side=side, length=(long + 0.6) * k, width=width * k, t0=t, t1=t)
        return out

    # The legs hang a beat behind the body: shaggy bent thighs, then a bare shank and a bird's foot, its
    # three front toes spread and tipped with talons.
    swing = 4 * math.sin(phase - 1.6)

    def leg(side, fur, skin):
        hip = torso(side * 5.4, 0)
        thigh_a = -side * 21 + swing * 0.5
        knee = go(hip, thigh_a, 11.5)
        shin_a = side * 11 + swing
        hock = go(knee, shin_a, 7.5)
        ankle = go(knee, shin_a, 12.5)
        art.fill(skin, bone(knee, ankle, 2.6, 1.5))
        for spread, length in ((-36, 5.8), (0, 6.8), (36, 5.8)):
            joint = go(ankle, shin_a * 0.3 + 4 + spread, length)
            tip = go(joint, shin_a * 0.3 + spread * 0.2, 2.9)
            art.fill(BAT_CLAW, bone(joint, tip, 0.8, 0.18))
            art.fill(skin, bone(ankle, joint, 1.35, 1.0))
        art.stroke(BAT_SKIN_DARK, "".join(
            shape(Frame(go(hock, shin_a, d), -shin_a), [("M", -1.2, 0), ("Q", 0, 0.8, 1.2, 0)]) for d in (1.4, 2.9, 4.4)), 0.45, 0.9)
        art.fill(fur, bone(hip, knee, 6.0, 4.0) + bone(knee, hock, 4.0, 2.3)
                 + shag(hip, knee, 6.0, 4.0, 4, side, 3.0, 1.9, 0.3, 0.95)
                 + shag(knee, hock, 4.0, 2.3, 3, side, 3.0, 1.6, 0.1, 0.95)
                 + shag(knee, hock, 4.0, 2.3, 3, -side, 2.6, 1.6, 0.2, 0.95)
                 + shag(knee, hock, 0.6, 0.6, 1, side, 3.4, 1.9, 1.0, 1.0))
        art.stroke(BAT_LIT, ticks(hip, knee, 2.6, 2, -1, 2.4, 0.45, 0.85)
                   + ticks(hip, knee, 0.6, 2, 1, 2.4, 0.6, 1.0), 0.6, 0.6)
        if side < 0:
            art.stroke(MOON, rim(hip, knee, 5.2, 0.35, 0.85), 0.7, 0.4)

    leg(1, BAT_FAR, BAT_SKIN_DARK)
    leg(-1, BAT_FUR, BAT_SKIN)

    # The trunk: an ape's great shoulders and chest over a narrower waist, ragged with fur at the sides.
    half = [("C", 5, -32, 10, -30, 12.6, -26.5), ("C", 14, -23.5, 12.8, -19.5, 11.8, -16.5), ("L", 12.6, -14.6),
            ("L", 10.6, -14), ("L", 11, -11.4), ("L", 9.2, -11), ("L", 9.6, -8.2), ("L", 8.2, -8),
            ("C", 7.6, -5, 8.2, -2.5, 8.6, 0.5), ("C", 7.6, 4.2, 3.4, 5.6, 0, 6.4), ("L", 0, -32), ("Z",)]
    art.fill(BAT_FUR, shape(torso, [("M", 0, -32)] + half) + shape(torso, [("M", 0, -32)] + mirror_x(half, 0))
             + shape(torso, [("M", -2, -32), ("L", 2, -32), ("L", 2, 5.6), ("L", -2, 5.6), ("Z",)]))
    # The side away from the moon is in shadow, and so is the belly under the chest.
    art.fill(BAT_SHADE, shape(torso, [("M", 10, -29), ("C", 14, -26, 13.6, -21, 11.8, -16.5), ("L", 12.6, -14.6), ("L", 10.6, -14),
                                      ("L", 11, -11.4), ("L", 9.2, -11), ("L", 9.6, -8.2), ("L", 8.2, -8), ("C", 7.6, -5, 8.2, -2.5, 8.6, 0.5),
                                      ("C", 7.8, 3.2, 6, 4.4, 4, 5.2), ("C", 5.6, 0, 3.6, -6, 5.4, -12), ("C", 8, -17, 9.6, -22, 10, -29), ("Z",)]), 0.5)
    art.fill(BAT_SHADE, shape(torso, [("M", -9.4, -15.6), ("C", -6, -13.4, -2.4, -13.4, 0, -15.4), ("C", 2.4, -13.4, 6, -13.4, 9.4, -15.6),
                                      ("C", 7.4, -11.5, 4, -9.6, 0, -9.2), ("C", -4, -9.6, -7.4, -11.5, -9.4, -15.6), ("Z",)]), 0.6)
    # The two slabs of the chest, the near one catching the light.
    slab = [("M", -0.8, -24), ("C", -4.4, -26.4, -9, -25.6, -10.8, -22), ("C", -10.8, -17.6, -5.4, -14.8, -0.8, -16.6), ("Z",)]
    art.fill(BAT_LIT, shape(torso, slab), 0.45)
    art.fill(BAT_LIT, shape(torso, mirror_x(slab, 0)), 0.2)
    # Loose strokes of fur, hanging outward from the middle, over the chest and down the belly.
    fur = ""
    for x, y, length in ((-8, -22.6, 2.6), (-5.4, -20.4, 2.8), (-3, -22.4, 2.2), (4, -21.6, 2.4), (7.2, -22, 2.4), (-5, -8.4, 2.6),
                         (-1.4, -7.4, 3.0), (3, -8.2, 2.6), (-6.2, -3.8, 2.4), (-2.6, -2.4, 2.8), (1.4, -3, 2.4), (5.2, -3.6, 2.6),
                         (-0.6, 1.4, 2.6), (3.2, 0.8, 2.2)):
        fur += shape(torso, [("M", x, y), ("Q", x + x * 0.02, y + length * 0.6, x + x * 0.12, y + length)])
    art.stroke(BAT_LIT, fur, 0.6, 0.7)
    art.stroke(MOON, shape(torso, [("M", -8.4, -10.4), ("C", -7.4, -7.4, -7.2, -5, -7.5, -2.4)]), 0.7, 0.4)

    # The arms hang clear of the body, elbows out, and swing with the beat, the clawed hands open.
    reach_ = 5 * math.sin(phase - 1.2)

    def arm(side, fur_color, skin):
        sh = torso(side * 12, -24.5)
        upper = -side * (33 + reach_ * 0.6)
        lower = -side * (9 + reach_)
        elbow = go(sh, upper, 14)
        wrist = go(elbow, lower, 13)
        palm = go(wrist, lower, 2.6)
        for spread, length in ((-30, 6.8), (-10, 8.2), (10, 8.2), (30, 6.8), (64 * side, 5.0)):
            knuckle = go(palm, lower + spread, length * 0.75)
            tip = go(knuckle, lower + spread * 0.4, 2.8)
            art.fill(BAT_CLAW, bone(knuckle, tip, 0.7, 0.18))
            art.fill(skin, bone(palm, knuckle, 1.0, 0.75))
        art.fill(skin, bone(wrist, palm, 1.9, 2.0))
        art.fill(fur_color, bone(sh, elbow, 5.4, 3.7) + bone(elbow, wrist, 3.8, 2.5)
                 + shag(sh, elbow, 5.4, 3.7, 4, side, 3.0, 1.9, 0.25, 0.95)
                 + shag(elbow, wrist, 3.8, 2.5, 4, side, 3.6, 1.7, 0.1, 0.95)
                 + shag(elbow, wrist, 3.8, 2.5, 3, -side, 2.6, 1.5, 0.45, 0.95))
        art.stroke(BAT_LIT, ticks(sh, elbow, 2.0, 2, 1, 2.4, 0.4, 0.8)
                   + ticks(elbow, wrist, 1.2, 2, 1, 2.2, 0.25, 0.65), 0.6, 0.6)
        if side < 0:
            art.stroke(MOON, rim(sh, elbow, 4.9, 0.0, 0.8) + rim(elbow, wrist, 3.3, 0.1, 0.75), 0.7, 0.5)

    arm(1, BAT_FAR, BAT_SKIN_DARK)
    arm(-1, BAT_FUR, BAT_SKIN)

    # The head sits low between the shoulders, on a ragged ruff, and nods a little with the beat.
    nod = Frame(torso(-1, -34), 3 + 3 * math.sin(phase - 1.3))
    head = lambda x, y: nod(x * k, y * k)
    art.fill(BAT_SHADE, shape(head, [
        ("M", -7, 1), ("L", -8.6, 5.6), ("L", -6.4, 5.2), ("L", -6.6, 9), ("L", -4, 8), ("L", -3, 12), ("L", -0.6, 9.6), ("L", 1.4, 12.6),
        ("L", 3.4, 9.2), ("L", 6, 10.6), ("L", 6.6, 7), ("L", 9.4, 7), ("L", 8, 1), ("Z",)]))
    # Tall ears, each with a tuft at the tip and the hollow showing.
    for tip, inner, outer, color in (((-7.4, -14.4), (-0.8, -6.6), (-6.4, -2.4), BAT_FAR), ((9, -14), (2, -6.6), (7.4, -1.6), BAT_FUR)):
        art.fill(color, shape(head, [("M", *inner), ("Q", (inner[0] + tip[0]) / 2 - 0.3, -11.4, *tip),
                                     ("Q", outer[0] * 1.22, -7.6, *outer), ("Z",)]))
        c = (inner[0] * 0.42 + outer[0] * 0.58, -5.4)
        art.fill(BAT_SHADE, shape(head, [("M", c[0] - 1.3, c[1]), ("L", tip[0] * 0.9, tip[1] * 0.83), ("L", c[0] + 1.3, c[1] + 0.6), ("Z",)]))
        # The tuft: three dark locks fanning from the point of the ear.
        x, y = tip
        art.fill(BAT_SHADE, "".join(shape(head, [("M", x - 0.75, y + 2.4), ("Q", x - 0.7 + d * 0.2, y - 0.6, x + d, y - h), ("Q", x + 0.7 + d * 0.2, y - 0.6, x + 0.75, y + 2.4), ("Z",)])
                                    for d, h in ((-1.5, 2.6), (1.5, 2.6), (0, 4.6))))
    # The skull, with shaggy cheeks.
    art.fill(BAT_FUR, shape(head, [
        ("M", -6, -3.6), ("C", -4.6, -7.4, -1, -8.4, 1.4, -8), ("C", 5, -7.6, 7.4, -5, 7.6, -1.4), ("L", 9.2, 1.6), ("L", 7.4, 1.6),
        ("L", 8.4, 4.8), ("L", 6, 4.4), ("L", 6, 7.4), ("L", 3.4, 6.2), ("L", 0, 7.4), ("L", -5.4, 4), ("L", -7.4, 2.6), ("L", -6.4, 1.2), ("Z",)]))
    # The lower jaw, hung open a little on the dark of the mouth, with straight teeth above and below.
    art.fill(BAT_FAR, shape(head, [("M", 2.6, 4.6), ("C", 1.6, 8.6, -2.4, 10.4, -5.4, 9.8), ("C", -7, 9.4, -7.4, 8, -6.8, 6.8), ("Z",)]))
    art.fill(BAT_CLAW, shape(head, [("M", 2, 4), ("C", 1, 7, -2.6, 8.8, -5.2, 8.6), ("C", -6.8, 8.4, -7, 7, -6.8, 5), ("Z",)]))
    art.fill(BAT_TEETH, "".join(poly([head(x - 0.55, y - 0.5), head(x, y + l), head(x + 0.55, y - 0.5)])
                                for x, y, l in ((-6.2, 6.4, 1.5), (-4.9, 6.6, 1.1), (-3.6, 6.6, 1.1), (-2.2, 6.3, 1.6), (-0.8, 5.7, 1.1)))
             + "".join(poly([head(x - 0.5, y + 0.3), head(x, y - 1.2), head(x + 0.5, y + 0.3)])
                       for x, y in ((-5.6, 8.7), (-4.2, 8.8), (-2.8, 8.5), (-1.4, 7.8))))
    # The long muzzle, lit along its bridge, with a broad dark nose at the end.
    art.fill(BAT_LIT, shape(head, [("M", -2.8, -3.2), ("C", -4.4, -1, -7, 1.4, -8, 3), ("C", -8.8, 4.6, -8.2, 6.2, -6.8, 6.6),
                                   ("C", -4.6, 7.2, -1.8, 6.8, 0.4, 5.4), ("C", 2, 4.2, 2, 1.6, 0.8, -0.6), ("C", 0.2, -2, -1, -3.2, -2.8, -3.2), ("Z",)]))
    art.fill(BAT_SHADE, shape(head, [("M", 0.2, -1.6), ("C", 0, 1.4, -2.2, 4, -5.2, 5.2), ("L", -5, 6.9), ("C", -3, 6.9, -1, 6.3, 0.4, 5.4),
                                     ("C", 2, 4.2, 2, 1.6, 0.8, -0.6), ("Z",)]), 0.45)
    art.fill(BAT_CLAW, shape(head, [("M", -8.3, 2.5), ("C", -7.6, 1.5, -5.6, 1.7, -5, 2.7), ("C", -5, 4, -6.2, 4.8, -7.2, 4.8), ("C", -8.4, 4.6, -8.9, 3.4, -8.3, 2.5), ("Z",)]))
    art.stroke(BAT_SHADE, shape(head, [("M", -3.4, 1), ("L", -4.6, 2), ("M", -1.6, 1.4), ("L", -2.8, 2.8)]), 0.45, 0.8)
    # Eyes sunk under a heavy brow that slants down to the muzzle.
    far_eye, near_eye = head(-4.9, -1.9), head(2.5, -1.7)
    art.fill(BAT_SHADE, circle(far_eye, 1.5) + circle(near_eye, 1.9))
    eyes(art, BAT_EYE, [far_eye, near_eye], 2.0, 0.95)
    art.stroke(BAT_SHADE, shape(head, [("M", -6.4, -3.8), ("L", -3.4, -2.2), ("M", 5.2, -4.2), ("L", 0.6, -2.4)]), 1.3)
    art.stroke(BAT_LIT, shape(head, [("M", -0.6, -6.6), ("L", -1, -4.8), ("M", 1.6, -6.4), ("L", 1.4, -4.8), ("M", 5.2, 1), ("L", 6, 3),
                                     ("M", 3.6, 2.6), ("L", 4.2, 4.8)]), 0.55, 0.8)
    art.stroke(MOON, shape(head, [("M", -5.6, -4.2), ("C", -4.4, -6.8, -1.6, -8, 1, -7.7)]), 0.7, 0.5)
    return art


# ---- Jackalope ------------------------------------------------------------------------------------
# A jackrabbit with a small rack of antlers, bounding: it gathers its hind feet up under it, pushes
# off and stretches out long in the air with its ears laid back, lands on its front paws, and swings
# its hind feet past them to land again. Tawny-grey fur, a white scut and black-tipped ears.

JACK_FUR = "#6B5D4F"
JACK_FAR = "#4F4439"
JACK_DETAIL = "#3E352C"
JACK_MOON = "#D8CBB4"


def jackalope(phase):
    return hare(phase)


def hare(phase, rack=True, fur=None, far=None, detail=None, moon=None, ears=14.0):
    """
    A jackrabbit bounding. The Jackalope is one with a small rack of antlers; without the [rack] it's
    the ordinary hare, in its own colours and with its long ears.
    """
    fur, far, detail, moon = fur or JACK_FUR, far or JACK_FAR, detail or JACK_DETAIL, moon or JACK_MOON
    t = (phase / (2 * math.pi)) % 1.0
    # How stretched out it is: 1 at full stretch in the air, -1 gathered up on landing.
    s = math.sin(2 * math.pi * (t - 0.1))
    # Off the ground from push-off to the front paws landing.
    lift = 7.0 * max(0.0, math.sin(math.pi * (t - 0.18) / 0.42)) if 0.18 <= t <= 0.6 else 0.0
    # Nose up as it pushes off, nose down as it lands.
    pitch = 10 * math.sin(2 * math.pi * (t - 0.02))
    stretch = 1 + 0.1 * s

    body = Frame((0, 0), pitch)

    def hind_leg():
        # A jackrabbit's hind leg folds in a Z. Gathered, the big thigh slopes forward inside the
        # haunch, the heel sits on the ground behind it and the long foot lies flat forward almost to
        # the forepaws. Pushing off, the leg unfolds and the foot rises onto its toes; stretched out
        # in the air, the whole leg trails out behind, foot pointing back.
        g = 0.5 + 0.5 * s
        hip = body(8.5 * stretch, 1.5)
        hock = ray(hip, -28 - 32 * g, 12 + 4.5 * g)
        knee = reach(hip, hock, 8.5, 9, bend=-1)
        toe = ray(hock, 92 - 175 * g, 11)
        return hip, knee, hock, toe

    def fore_leg(off):
        # Slim and nearly straight. Stretched: reaching out ahead to land. Gathered: standing straight
        # down under the chest.
        g = 0.5 + 0.5 * s
        a = -4 + 64 * g + off
        sh = body(-9 * stretch, 2)
        elbow = ray(sh, a - 4 * g, 6.5)
        paw = ray(elbow, a - 12 * g, 6.5)
        toe = ray(paw, a + 80, 2.6)
        return sh, elbow, paw, toe

    hind = hind_leg()
    fores = [fore_leg(5), fore_leg(-5)]
    low = lowest(list(hind[1:]) + [p for l in fores for p in l[1:]]) + 1.5
    off = (52.0, GROUND - low - lift)

    def place(p):
        return (p[0] + off[0], p[1] + off[1])

    body = Frame(place((0, 0)), pitch)
    head = Frame(body(-14 * stretch, -5), -12 + 8 * s)
    art = Art()

    # Far-side legs first: a second hind leg just behind the near one, and the far foreleg.
    h, k, a, tp = (place(p) for p in hind)
    far_shift = (1.5, -0.8)
    art.fill(far, capsule((h[0] + far_shift[0], h[1] + far_shift[1]), (k[0] + far_shift[0], k[1] + far_shift[1]), 6.0, 3.0)
             + capsule((k[0] + far_shift[0], k[1] + far_shift[1]), (a[0] + far_shift[0], a[1] + far_shift[1]), 2.4, 1.4)
             + capsule((a[0] + far_shift[0], a[1] + far_shift[1]), (tp[0] + far_shift[0], tp[1] + far_shift[1]), 1.5, 1.2))
    s1, e1, p1, t1 = (place(p) for p in fores[1])
    art.fill(far, capsule(s1, e1, 2.2, 1.6) + capsule(e1, p1, 1.6, 1.2) + capsule(p1, t1, 1.3, 1.1))

    # Ears laid back along the neck in the air, raised when it's gathered.
    ear_a = 200 + 35 * (0.5 + 0.5 * s)
    ear_root = head(2, -3.5)
    ear_tip = ray(ear_root, ear_a, ears)
    ear2_root = head(3.5, -3)
    ear2_tip = ray(ear2_root, ear_a + 10, ears - 1)
    art.fill(far, capsule(ear2_root, ear2_tip, 1.7, 1.3))

    torso = shape(Frame(body.o, math.degrees(body.a)), [
        ("M", -13 * stretch, 1), ("C", -13 * stretch, -5, -7, -8, 0, -8), ("C", 7, -8, 13 * stretch, -6, 13.5 * stretch, 0),
        ("C", 14 * stretch, 5, 9, 7, 2, 6.5), ("L", -8, 5.5), ("C", -12 * stretch, 5, -13 * stretch, 3.5, -13 * stretch, 1), ("Z",),
    ])
    skull = shape(head, [
        ("M", 4, -1), ("C", 4, -4.5, 0, -5.5, -3, -5), ("C", -6, -4.5, -8.5, -2.5, -9, 0),
        ("C", -9.2, 1.8, -7.5, 3, -5, 3), ("C", -1, 3.2, 4, 2.5, 4, -1), ("Z",),
    ])
    art.fill(fur, torso + skull + capsule(ear_root, ear_tip, 2.0, 1.4))
    # Black ear tips and the white scut.
    art.fill(INK, capsule(ray(ear_root, ear_a, ears - 1.8), ear_tip, 1.5, 1.4))
    art.fill("#E6E0D2", circle(body(13.5 * stretch, -2.5), 2.6))

    # Antlers: a small rack in pale old bone, rooted on the crown in front of the ears. Each beam
    # rises and curves forward, with two tines off its front. The far one sits a little behind.
    if rack:
        for dx, shade in ((1.4, "#9C907A"), (0.0, "#CDBF9F")):
            base = head(-1.5 + dx, -4.6)
            beam = [base]
            ang = 196.0
            for _ in range(5):
                ang -= 9
                beam.append(ray(beam[-1], ang, 2.6))
            art.fill(shade, "".join(capsule(beam[i], beam[i + 1], 1.05 - i * 0.12, 0.93 - i * 0.12) for i in range(5)))
            art.fill(shade, capsule(beam[1], ray(beam[1], 120, 3.0), 0.7, 0.4) + capsule(beam[3], ray(beam[3], 112, 3.4), 0.65, 0.35))
            art.stroke(detail, "".join(segment(beam[i], beam[i + 1], 0, 1) for i in range(5)), 0.35, 0.6)

    hk = place(hind[1])
    art.fill(fur, capsule(h, k, 6.6, 3.2) + capsule(k, a, 2.6, 1.5) + capsule(a, tp, 1.6, 1.3))
    s0, e0, p0, t0 = (place(p) for p in fores[0])
    art.fill(fur, capsule(s0, e0, 2.4, 1.7) + capsule(e0, p0, 1.7, 1.3) + capsule(p0, t0, 1.4, 1.2))

    art.stroke(detail, "".join([
        shape(head, [("M", -8.5, 0.8), ("L", -6, 1.4)]),
        shape(Frame(body.o, math.degrees(body.a)), [("M", -6, -2), ("Q", -4, 2, -6, 5)]),
        shape(Frame(body.o, math.degrees(body.a)), [("M", 5, -5), ("Q", 8, 0, 5, 6)]),
    ]) + tufts(h, hk, 4.5, 3, side=-1, length=1.6), 0.6, 0.9)
    art.stroke(moon, "".join([
        shape(Frame(body.o, math.degrees(body.a)), [("M", -11, -4), ("C", -8, -7.5, -3, -8.2, 3, -7.8)]),
        shape(head, [("M", 1, -4.8), ("C", -2, -5.4, -5, -4.4, -7.5, -2)]),
    ]) + side_stroke(ear_root, ray(ear_root, ear_a, 8), 1.9, 0.1, 0.9, 1, inset=0.3), 0.7, 0.5)
    eyes(art, "#E8743B", [head(-4.5, -1.5)], 1.5, 0.6)
    return art


# ---- The Wimpus ------------------------------------------------------------------------------------
# The thing pulled out of Lake De Smet in 1915: about two feet long and the color of lead, a broad,
# blunt head with three "horns" sweeping back on each side (a water dog's feathery gills), a long
# flat-sided tail, and four small sprawling legs. It crawls with a wriggle, and the tail swings.

WIMPUS = "#6A6E72"
WIMPUS_FAR = "#4E5257"
WIMPUS_DETAIL = "#3D4145"
WIMPUS_MOON = "#C9CDD2"
WIMPUS_GILL = "#8E9398"  # a shade paler than the hide, so the gills read against the body


def wimpus(phase):
    hind_near, fore_near = phase, phase + math.pi
    hind_far, fore_far = phase + math.pi, phase

    def leg(ph, root, upper, lower, reach):
        swing = -reach * math.sin(ph)
        lift = max(0.0, math.sin(ph - math.pi * 0.6)) ** 1.3
        elbow = ray(root, swing - 70, upper)
        foot = ray(elbow, swing * 0.5 + 20 - 12 * lift, lower - 1.5 * lift)
        toe = ray(foot, 90 - 30 * lift, 3)
        return elbow, foot, toe

    # The body bends in a wave as it crawls; seen side-on, the back rises and falls a little.
    rise = 0.6 * math.sin(2 * phase)
    body = Frame((0, rise), 1.5 * math.sin(phase))
    sh, hp = body(-11, 3), body(9, 3)
    legs = {
        "fn": leg(fore_near, sh, 4.5, 5, 40), "ff": leg(fore_far, sh, 4.5, 5, 40),
        "hn": leg(hind_near, hp, 5, 5.5, 38), "hf": leg(hind_far, hp, 5, 5.5, 38),
    }
    low = lowest([p for l in legs.values() for p in l]) + 1.4
    off = (40.0, GROUND - low)

    def place(p):
        return (p[0] + off[0], p[1] + off[1])

    body = Frame(place((0, rise)), 1.5 * math.sin(phase))
    art = Art()

    def leg_parts(l, root, color):
        e, ft, t = (place(p) for p in l)
        s = body(*root)
        art.fill(color, capsule(s, e, 3.0, 2.2) + capsule(e, ft, 2.2, 1.6) + capsule(ft, t, 1.5, 1.1))
        art.stroke(color, "".join(f"M{f(t[0])},{f(t[1])}L{f(ray(t, 90 + d, 1.8)[0])},{f(ray(t, 90 + d, 1.8)[1])}"
                                  for d in (-25, 0, 25)), 0.7)

    leg_parts(legs["ff"], (-11, 3), WIMPUS_FAR)
    leg_parts(legs["hf"], (9, 3), WIMPUS_FAR)

    # A long tail, flattened like a paddle, swinging as it crawls.
    tail = [body(15, 0)]
    ang = -88.0
    for i in range(9):
        ang += 1.0 + 6 * math.sin(phase - i * 0.7)
        tail.append(ray(tail[-1], ang, 3.4))
    tr = [4.6 - i * 0.45 for i in range(10)]
    art.fill(WIMPUS, "".join(capsule(tail[i], tail[i + 1], tr[i], tr[i + 1]) for i in range(9)))

    torso = shape(body, [
        ("M", -16, 0), ("C", -15, -5, -9, -7, -1, -7), ("C", 8, -7, 15, -5, 17, -1),
        ("C", 18, 3, 14, 5.5, 8, 5.5), ("L", -10, 5.5), ("C", -15, 5, -17, 3, -16, 0), ("Z",),
    ])
    head = Frame(body(-16, -0.5), -3 + 3 * math.sin(phase + 0.8))
    # Broad and blunt: wider than the neck and flat across the snout.
    skull = shape(head, [
        ("M", 2, -5), ("C", -3, -6.5, -9, -6, -11.5, -3.5), ("C", -13, -1.5, -13, 1.5, -11.5, 3),
        ("C", -8, 5, -2, 5, 2, 4), ("Z",),
    ])
    art.fill(WIMPUS, torso + skull)

    # Three feathery "horns" on the near side, sweeping back from behind the head and waving a
    # little; the far side's show as darker stubs above them.
    def gill(root_y, angle, length, wave, color, width):
        # A stalk sweeping back from behind the jaw, curling as it goes, fringed like a feather.
        root = head(2, root_y)
        pts = [root]
        a = angle
        for i in range(5):
            a += 1.5 + 3 * math.sin(phase * 2 + wave + i * 0.8)
            pts.append(ray(pts[-1], a, length / 5))
        art.fill(color, "".join(capsule(pts[i], pts[i + 1], width - i * 0.18, width - (i + 1) * 0.18) for i in range(5)))
        fringe = ""
        for i in range(1, 5):
            p, q = pts[i], pts[i + 1]
            dx, dy = q[0] - p[0], q[1] - p[1]
            n = math.hypot(dx, dy) or 1e-6
            for side in (-1, 1):
                tip = (p[0] + dy / n * 2.0 * side + dx * 0.35, p[1] - dx / n * 2.0 * side + dy * 0.35)
                fringe += f"M{f(p[0])},{f(p[1])}L{f(tip[0])},{f(tip[1])}"
        art.stroke(color, fringe, 0.55)

    # The far side's three, darker, then the near side's three fanned out: up and back, straight
    # back, and back and down.
    for y, angle, wave in ((-5, 222, 0.4), (-3, 244, 1.4), (-1, 264, 2.4)):
        gill(y - 0.8, angle - 6, 11, wave, WIMPUS_FAR, 1.3)
    for y, angle, wave in ((-4.5, 226, 0.0), (-2.2, 250, 1.0), (0.2, 272, 2.0)):
        gill(y, angle, 12.5, wave, WIMPUS_GILL, 1.5)

    leg_parts(legs["fn"], (-11, 3), WIMPUS)
    leg_parts(legs["hn"], (9, 3), WIMPUS)
    # Mottling, the wide mouth line, a sheen of slime along the back.
    spots = "".join(circle(body(x, y), r) for x, y, r in ((-6, -3, 1.0), (1, -4.5, 0.8), (6, -2, 1.1), (11, -4, 0.7), (-2, 1, 0.8)))
    art.fill(WIMPUS_DETAIL, spots, 0.8)
    art.stroke(WIMPUS_DETAIL, shape(head, [("M", -12, 1), ("Q", -7, 2.5, -1, 2)]), 0.7, 0.9)
    art.stroke(WIMPUS_MOON, shape(body, [("M", -14, -3.5), ("C", -10, -6.6, -2, -7.2, 8, -6.6)])
               + shape(head, [("M", 0, -5.5), ("C", -4, -6.2, -8, -5.4, -10.5, -3.6)]), 0.8, 0.6)
    eyes(art, "#C8E05A", [head(-8, -3)], 1.3, 0.5)
    return art


# ---- Chupacabra -----------------------------------------------------------------------------------
# The Southwest's goat-sucker: a lean, hairless, dog-like thing with blue-grey skin stretched over its
# ribs. It's hunched, the shoulder blades standing up in a peak and the back sloping away to the hips,
# with the neck dropping forward so the head is carried below the line of the back. A long, narrow
# snout, the jaw a little open on its fangs, big ears swept back like a mangy coyote's (which is what
# most Texas specimens turned out to be), a ridge of spines from the withers down, a bare rat's tail,
# and red eyes. A slinking walk on clawed, dog-like feet.

CHUPA = "#5C6268"
CHUPA_FAR = "#44494E"
CHUPA_DETAIL = "#363A3F"
CHUPA_PALE = "#7A8187"
CHUPA_SPINE = "#2C3034"
CHUPA_MOUTH = "#3A2427"
CHUPA_CLAW = "#B9B3A6"
CHUPA_MOON = "#C4CACF"


def _bez(p0, p1, p2, p3, t):
    u = 1 - t
    return tuple(u ** 3 * a + 3 * u * u * t * b + 3 * u * t * t * c + t ** 3 * d for a, b, c, d in zip(p0, p1, p2, p3))


def chupacabra(phase):
    # Long cannon bones put the wrist and hock well up the leg, and long upper bones bring the elbow
    # and knee down below the body, so each leg shows two clear bends.
    q = Quad("walk", 20.0, 4.5, (14.5, 9.0, 10.0), (14.5, 9.5, 12.5), fold=60, hock=16, hock_swing=24, foot_r=1.0)
    rise = 0.8 * math.sin(2 * phase + 0.4)
    pitch = -4 + 0.8 * math.sin(2 * phase)
    body = Frame((52, 61.5 + rise), pitch)
    sh, hp = body(-13, -2), body(14, 0)
    legs = q.legs(phase, sh, hp)
    nod = 2.5 * math.sin(2 * phase - 0.4)
    head_angle = pitch + 22 + nod
    head = Frame(body(-25.5, 4.5), head_angle)
    jaw = Frame(head(-3, 1.6), head_angle + 7 + 2 * math.sin(2 * phase + 1.0))
    art = Art()
    r_fore = (3.8, 2.2, 1.5, 1.1)
    r_hind = (5.2, 2.6, 1.6, 1.1)

    def legs_of(names, color):
        for n in names:
            limb(art, legs[n], r_fore if n[0] == "f" else r_hind, color)
            paw(art, legs[n][3], color, 1.2, claws=CHUPA_CLAW)

    # Far ear and far legs.
    art.fill(CHUPA_FAR, shape(head, [("M", 1.5, -5), ("L", 9.5, -11.5), ("L", 5, -3.2), ("Z",)]))
    legs_of(("ff", "hf"), CHUPA_FAR)

    # A bare, thin tail that hangs and sways.
    # It starts well inside the rump, thick at the root, so it grows out of the body.
    tail = chain(body(15, -4.5), -68, 2.8, 11, lambda i: (9 if i < 2 else 4) + 3 * math.sin(phase - i * 0.6))
    art.fill(CHUPA, taper(tail, 2.6, 0.35))

    # Withers high, back sloping to the hips, a deep chest and a tucked waist.
    top1 = ((-21, 0), (-21, -6), (-17, -11), (-11, -12.5))
    top2 = ((-11, -12.5), (-5, -13.5), (2, -10), (10, -7.5))
    torso = shape(body, [
        ("M",) + top1[0], ("C",) + top1[1] + top1[2] + top1[3], ("C",) + top2[1] + top2[2] + top2[3],
        ("C", 15, -6, 20, -4.5, 21, -1), ("C", 22, 3, 19, 6, 15, 6), ("C", 10, 6, 5, 3, 0, 5),
        ("C", -5, 7.5, -11, 10, -16, 8.5), ("C", -20, 7, -21.5, 4, -21, 0), ("Z",),
    ])
    # The neck drops forward and down from the withers, so the head hangs below the back.
    neck = shape(body, [("M", -14, -11.5), ("C", -19, -10, -23, -6, -25, -1), ("L", -20, 7), ("Z",)])
    neck += poly([body(-14, -11.5), head(2, -5.5), head(4.5, 2), body(-20, 7)])
    skull = shape(head, [
        ("M", 4.5, -3), ("C", 3.5, -6.5, -1, -7, -4.5, -6), ("C", -7, -5, -9, -3.8, -11, -3),
        ("L", -16.5, -1.4), ("C", -18, -1, -18.2, 0.4, -17, 0.8), ("L", -7, 1.6),
        ("C", -2, 2.4, 3, 3, 4.5, 0), ("Z",),
    ])
    # Inside the open mouth, then the lower jaw below it.
    art.fill(CHUPA_MOUTH, poly([head(-4, 1.4), head(-16.5, 0.6), jaw(-11, -0.2), jaw(-1, -0.6)]))
    art.fill(CHUPA, torso + neck + skull + shape(jaw, [
        ("M", 2, -0.8), ("L", -11, -0.3), ("C", -12, -0.1, -12, 1.1, -11, 1.4), ("L", -2, 2.8),
        ("C", 1, 3.1, 3, 2, 2, -0.8), ("Z",),
    ]))
    # The near ear: big, bare and swept back.
    art.fill(CHUPA, shape(head, [("M", 0, -5.6), ("L", 8.5, -12.5), ("L", 3.5, -3.5), ("Z",)]))
    art.fill(CHUPA_DETAIL, shape(head, [("M", 1.6, -5.6), ("L", 7, -10.8), ("L", 3.6, -4.6), ("Z",)]), 0.7)

    # Fangs on the lip lines: the upper canine hangs down, the lower one rises just in front of it.
    art.fill(BONE, poly([head(-12.6, 1.1), head(-12.0, 4.4), head(-11.2, 1.3)])
             + poly([jaw(-10.6, -0.3), jaw(-10.0, -3.4), jaw(-9.2, -0.4)])
             + poly([head(-15.6, 0.7), head(-15.3, 2.2), head(-14.9, 0.8)]))

    # A paler belly and throat, and blotches of mangy skin.
    art.fill(CHUPA_PALE, shape(body, [("M", -19, 4), ("C", -15, 8.5, -8, 9, -1, 5), ("C", -6, 6.5, -12, 7.5, -19, 4), ("Z",)]), 0.55)
    art.fill(CHUPA_PALE, "".join(circle(body(x, y), r) for x, y, r in ((6, -3, 1.6), (9, -1, 0.9), (-3, -6, 1.1), (16, -1.5, 1.3))), 0.3)

    # The spines grow from the ridge, longest over the withers, swept back.
    ridge = [_bez(*top1, 0.6 + 0.4 * k / 20) for k in range(20)] + [_bez(*top2, 0.92 * k / 40) for k in range(41)]
    run = [0.0]
    for a, b in zip(ridge, ridge[1:]):
        run.append(run[-1] + math.dist(a, b))
    spines = []
    for i in range(12):
        t = i / 11
        j = min(range(len(ridge)), key=lambda k: abs(run[k] - t * run[-1]))
        x, y = ridge[j]
        length = 5.8 - 3.8 * t
        lean = 2.2 + 1.2 * t
        spines.append(shape(body, [("M", x - 1.2, y + 0.6), ("Q", x - 0.2, y - length * 0.6, x + lean, y - length),
                                   ("Q", x + 0.6, y - length * 0.4, x + 1.3, y + 0.6), ("Z",)]))
    art.fill(CHUPA_SPINE, "".join(spines))

    # Ribs curving round the barrel of the chest, the shoulder blade and hip bone through the skin,
    # folds at the neck and flank, the jaw line and brow.
    art.stroke(CHUPA_DETAIL, "".join(shape(body, [("M", x, -7 + 0.4 * (x + 8)), ("Q", x + 2.4, -2, x + 0.6, 3.5 - 0.4 * (x + 8))])
                                     for x in (-9, -6, -3, 0)), 0.6, 0.75)
    art.stroke(CHUPA_DETAIL, "".join([
        shape(body, [("M", -16, -9.5), ("Q", -11, -7, -13, 0)]),
        shape(body, [("M", 11, -6), ("Q", 14, -5, 16, -6.5)]),
        shape(head, [("M", 6, -3), ("Q", 7.5, 0, 6, 2.5)]),
        shape(head, [("M", 8.5, -4), ("Q", 10, -1, 8.6, 2)]),
        shape(head, [("M", -5.5, -4.5), ("Q", -7.5, -5.4, -9.5, -4.2)]),
    ]), 0.5, 0.7)

    # Moonlight along the withers, the top of the head and snout, and the near haunch.
    art.stroke(CHUPA_MOON, "".join([
        shape(body, [("M", -18, -6), ("C", -16, -10, -13, -12.3, -9, -12.8)]),
        shape(head, [("M", 2, -6.4), ("C", -2, -7, -6, -5.2, -10.5, -3.4), ("L", -16, -1.6)]),
    ]), 0.7, 0.5)
    eyes(art, "#D7262A", [head(-7.5, -3.2)], 1.9, 0.8)

    # Near legs, with the skin folded at the elbow. The haunch is left plain: strokes on it read as
    # loose pieces at this size.
    legs_of(("fn", "hn"), CHUPA)
    art.stroke(CHUPA_DETAIL, side_stroke(legs["fn"][0], legs["fn"][1], 3.0, 0.55, 0.9, 1, inset=0.6), 0.5, 0.7)
    return art


# ---- The Red Ghost -------------------------------------------------------------------------------
# A huge, shaggy red camel, pacing as camels do (both legs on a side together), its long neck bobbing,
# with a dead man strapped upright to its hump: a bare skull, ribs, and arms that swing loose.

RED = "#7A3B26"
RED_FAR = "#5A2B1C"
RED_DETAIL = "#4A2316"
RED_MOON = "#E0B39A"
BONE = "#D9D2BF"
BONE_DARK = "#8F8775"


def red_ghost(phase):
    # A pace: the near fore and near hind swing together, then the far pair.
    near, far = phase, phase + math.pi

    def leg(ph, top, upper, lower, cannon, fore):
        a = -20 * math.sin(ph) + (0 if fore else 4)
        knee = ray(top, a + (0 if fore else 10), upper)
        bend = 6 + 50 * max(0.0, math.sin(ph - math.pi * 0.6)) ** 1.3
        joint = ray(knee, a - (bend * 0.6 if fore else bend * 0.9), lower)
        foot = ray(joint, a + bend * (0.3 if fore else 0.6), cannon)
        toe = ray(foot, 90 - bend * 0.8, 4.0)
        return knee, joint, foot, toe

    rise = 1.2 * math.sin(2 * phase + 0.4)
    roll = 1.5 * math.sin(phase)
    body = Frame((0, rise), roll)
    sh, hp = body(-11, 2), body(11, 2)
    legs = {
        "fn": leg(near, sh, 13, 13, 9, True), "ff": leg(far, sh, 13, 13, 9, True),
        "hn": leg(near, hp, 12, 13, 10, False), "hf": leg(far, hp, 12, 13, 10, False),
    }
    low = lowest([p for l in legs.values() for p in l]) + 1.8
    off = (52.0, GROUND - low)

    def place(p):
        return (p[0] + off[0], p[1] + off[1])

    body = Frame(place((0, rise)), roll)
    art = Art()

    def leg_parts(l, root, color, r):
        k, j, ft, t = (place(p) for p in l)
        s = body(*root)
        art.fill(color, capsule(s, k, r, r * 0.6) + capsule(k, j, r * 0.55, r * 0.45) + capsule(j, ft, r * 0.42, r * 0.38)
                 + capsule(ft, t, r * 0.5, r * 0.45))
        return k, j

    leg_parts(legs["ff"], (-11, 2), RED_FAR, 5.0)
    leg_parts(legs["hf"], (11, 2), RED_FAR, 5.6)

    # The neck curves down from the shoulders and up again to the head, bobbing with the pace.
    bob = 3 * math.sin(2 * phase - 0.8)
    neck = [body(-13, -2)]
    for i, a in enumerate((88, 112, 145, 172, 186)):
        neck.append(ray(neck[-1], a + bob * (i / 4), 5.4))
    nr = [6.0, 5.0, 4.2, 3.6, 3.2, 3.0]
    head = Frame(neck[-1], -8 + bob)
    skull = shape(head, [
        ("M", 3, -3), ("C", 0, -5, -5, -5, -8, -3.5), ("L", -12, -2), ("C", -14, -1, -14, 1.5, -12, 2.5),
        ("L", -4, 3), ("C", 0, 3, 3, 1.5, 3, -3), ("Z",),
    ])
    ear = shape(head, [("M", 1, -4), ("L", 3, -7.5), ("L", 3.5, -3), ("Z",)])
    torso = shape(body, [
        ("M", -16, 0), ("C", -16, -6, -12, -8, -6, -8.5), ("C", 0, -9, 10, -8.5, 15, -6),
        ("C", 19, -4, 19, 3, 16, 6), ("C", 8, 8.5, -6, 8.5, -13, 6), ("C", -16, 5, -16.5, 3, -16, 0), ("Z",),
    ])
    hump = shape(body, [("M", -8, -7.5), ("C", -6, -17, 6, -18, 9, -7.5), ("Z",)])
    tail = capsule(body(17, -2), ray(body(17, -2), -20 + 8 * math.sin(phase), 9), 1.3, 0.9)
    art.fill(RED, torso + hump + tail + "".join(capsule(neck[i], neck[i + 1], nr[i], nr[i + 1]) for i in range(5)) + skull + ear)

    # The rider: strapped upright to the hump, slumped a little, swaying with the pace. A skull, a
    # ribcage, and arms hanging loose that swing a beat behind.
    seat = body(0.5, -15.5)
    sway = 4 * math.sin(phase + 0.5)
    rider = Frame(seat, -6 + sway)
    spine_top = rider(0, -16)
    skull_c = rider(-0.5, -20)
    art.fill(BONE_DARK, capsule(rider(-1, -15), ray(rider(-1, -15), 4 + sway * 1.5, 13), 0.9, 0.7)
             + capsule(ray(rider(-1, -15), 4 + sway * 1.5, 13), ray(ray(rider(-1, -15), 4 + sway * 1.5, 13), -10 + sway, 9), 0.7, 0.6))
    art.fill(BONE, capsule(rider(0, 0), spine_top, 1.0, 0.8) + circle(skull_c, 3.0)
             + capsule(rider(1.5, 2), ray(rider(1.5, 2), 30, 6), 1.1, 0.9))
    ribs = "".join(shape(rider, [("M", -3.2, -14 + k * 2.4), ("Q", 0, -12.5 + k * 2.4, 3.2, -14 + k * 2.4)]) for k in range(5))
    art.stroke(BONE, ribs, 0.8)
    art.fill(INK, circle(rider(-1.6, -20.4), 0.8) + circle(rider(0.6, -20.4), 0.8) + shape(rider, [("M", -1.5, -18.2), ("L", 0.8, -18.2), ("L", -0.3, -17.4), ("Z",)]))
    # The near arm hangs and swings, and rawhide straps hold the body to the hump.
    arm_top = rider(-0.5, -14.5)
    elbow = ray(arm_top, -2 + sway * 2, 7)
    hand = ray(elbow, -8 + sway * 1.2, 7)
    art.fill(BONE, capsule(arm_top, elbow, 0.9, 0.7) + capsule(elbow, hand, 0.7, 0.6))
    art.stroke("#2A1A10", shape(body, [("M", -7, -12), ("Q", 0.5, -7, 8, -12)]) + shape(rider, [("M", -3.5, -9), ("L", 3.5, -9)])
               + shape(rider, [("M", -3.5, -4), ("L", 3.5, -4)]), 1.2, 0.95)

    leg_parts(legs["fn"], (-11, 2), RED, 5.0)
    k, j = leg_parts(legs["hn"], (11, 2), RED, 5.6)
    # Shaggy hair on the hump, the neck and the tops of the legs.
    art.stroke(RED_DETAIL, tufts(neck[0], neck[2], 5.5, 4, side=-1, length=2.0)
               + shape(body, [("M", -5, -12), ("L", -6, -9), ("M", -1, -14), ("L", -2, -11), ("M", 3, -14), ("L", 2.5, -11), ("M", 7, -11), ("L", 6.5, -8.5)])
               + shape(body, [("M", -10, -3), ("Q", -8, 2, -10, 6)]) + shape(body, [("M", 9, -4), ("Q", 11, 1, 9, 6)]), 0.8, 0.9)
    art.stroke(RED_MOON, "".join([
        shape(body, [("M", -7.5, -9), ("C", -5.5, -16, 3, -17.5, 7, -12)]),
        shape(head, [("M", 1, -4.2), ("C", -3, -5, -7, -4.5, -10, -3)]),
        side_stroke(k, j, 3.1, 0.1, 0.9, 1, inset=0.4),
    ]), 0.8, 0.5)
    eyes(art, "#F2C14E", [head(-5.5, -2)], 1.4, 0.55)
    return art


# ---- Dark Watchers -------------------------------------------------------------------------------
# A tall, dark figure standing perfectly still on the skyline, facing you: a wide-brimmed hat with
# only shadow under it, sloped shoulders under a short cape, and a long cloak that falls to the
# ground and hides the feet, since they leave no tracks. It never moves. Only the wind does: it
# blows from the right, streaming that edge of the cloak, sending one slow wave along the hem and
# lifting the right of the brim a little. Its frames loop on the clock, not a stride.

def dark_watcher(phase):
    art = Art()

    def flutter(y, side, top=30.0):
        # The cloak hangs still at the shoulders, and the ripple grows towards the hem and runs
        # downward. The windward (right) edge streams out further.
        reach = max(0.0, (y - top) / (94 - top)) ** 1.5
        gust = 1.2 if side > 0 else 0.5
        return side * reach * gust * (1.2 + 1.0 * math.sin(phase - y * 0.12))

    # The cloak: from under the cape it falls nearly straight, then flares to a hem on the ground.
    left, right = [], []
    for k in range(13):
        y = 30 + 64 * k / 12
        half = 10 + 4.5 * ((y - 30) / 64) ** 1.3
        left.append((50 - half + flutter(y, -1), y))
        right.append((50 + half + flutter(y, 1), y))
    # One slow wave runs along the hem from the windward side, lifting it just off the ground.
    hem = []
    for k in range(1, 12):
        t = k / 12
        x = left[-1][0] + (right[-1][0] - left[-1][0]) * t
        hem.append((x, 94.5 + 0.55 * math.sin(phase + (1 - t) * 4.0) * (0.4 + 0.6 * t)))
    cloak = poly(right + list(reversed(hem)) + list(reversed(left)))

    # The cape over the shoulders: sloping from a high collar, its lower edge swinging a little.
    sway = 0.5 * math.sin(phase - 0.6)
    cape = path([
        ("M", 46.2, 18.5), ("L", 53.8, 18.5),
        ("C", 54.6, 21.8, 57.6, 23.6, 59.8, 26.2),
        ("C", 61.2, 28.4, 61.8, 32, 62.4 + sway, 38.5),
        ("C", 58, 40.6, 42, 40.6, 37.8 + sway * 0.4, 38.5),
        ("C", 38.2, 32, 38.8, 28.4, 40.2, 26.2),
        ("C", 42.4, 23.6, 45.4, 21.8, 46.2, 18.5), ("Z",),
    ])
    # The head is never seen: the crown sits on a collar turned up to the brim, with only dark
    # beneath, so there's no gap of sky between hat and shoulders.
    collar = path([("M", 45.2, 14.5), ("L", 54.8, 14.5), ("L", 55.4, 21), ("L", 44.6, 21), ("Z",)])
    tilt = 0.45 * math.sin(phase - 0.3)  # the wind lifts the right of the brim
    crown = path([("M", 44.5, 13.5), ("C", 44.5, 9, 45.5, 6.5, 50, 6.5), ("C", 54.5, 6.5, 55.5, 9, 55.5, 13.5), ("Z",)])
    brim = path([("M", 36, 14.9), ("C", 40, 12.5, 60, 12.4 - tilt, 64, 14.7 - tilt * 1.6),
                 ("C", 60, 16.3 - tilt, 40, 16.5, 36, 14.9), ("Z",)])
    art.fill(INK, cloak + collar + cape + crown + brim)

    # The band round the crown and the edge of the collar, faint against the black.
    art.stroke(DETAIL, path([("M", 44.6, 12.2), ("Q", 50, 13.2, 55.4, 12.2)]), 0.9, 0.9)
    art.stroke(DETAIL, path([("M", 45.6, 16.6), ("L", 46.4, 20.6), ("M", 54.4, 16.6), ("L", 53.6, 20.6)]), 0.6, 0.5)
    # The cape's lower edge, and a couple of short folds where it drapes over the shoulders.
    art.stroke(DETAIL, path([("M", 38.2 + sway * 0.4, 38.6), ("C", 42, 40.7, 58, 40.7, 62.4 + sway, 38.6)]), 0.8, 0.8)
    art.stroke(DETAIL, path([("M", 43.5, 26), ("Q", 42.6, 32, 43.2, 39.4), ("M", 56.8, 26.5), ("Q", 57.8, 32, 57.2, 39.2)]), 0.6, 0.5)

    # The cloak's folds fan out from under the cape, each a narrow wedge that widens to the hem,
    # of uneven length, and swaying with the wind.
    folds = ""
    for x0, y0, y1, spread, w in ((43.5, 44, 92, -0.55, 0.9), (47.2, 42, 80, -0.2, 0.7),
                                  (50.6, 46, 93, 0.05, 1.0), (54, 42, 86, 0.3, 0.8), (57.4, 48, 92, 0.6, 0.9)):
        side = 1 if x0 > 50 else -1
        pts = []
        for i in range(9):
            y = y0 + (y1 - y0) * i / 8
            pts.append((x0 + spread * (y - y0) * 0.12 + flutter(y, side) * 0.5, y, w * (i / 8) ** 0.8))
        folds += poly([(x - hw * 0.5, y) for x, y, hw in pts] + [(x + hw * 0.5, y) for x, y, hw in reversed(pts)])
    art.fill(DETAIL, folds, 0.6)

    # Moonlight caught in a few places on the upper left: the brim, the crown, the shoulder.
    art.stroke(MOON, path([("M", 37, 14.6), ("C", 39.5, 13.4, 42.5, 13, 44.5, 12.9),
                           ("M", 45.2, 9.4), ("C", 45.8, 7.6, 47, 6.9, 48.8, 6.8),
                           ("M", 45.4, 22.2), ("C", 43.2, 23.4, 41.6, 24.6, 40.4, 26.4),
                           ("M", 39.3, 28.6), ("L", 38.8, 32)]), 0.8, 0.45)
    return art


# ---- Fliers -------------------------------------------------------------------------------------
# Seen from the front, wings spread either side. Each wing is drawn flat in its own coordinates, x
# out from the shoulder and y down from the leading edge, then bent into the pose for the moment.


def smooth(e0, e1, x):
    t = min(1.0, max(0.0, (x - e0) / (e1 - e0)))
    return t * t * (3 - 2 * t)


class Wing:
    """
    One wing in one pose. `side` is 1 for the wing on the right of the picture, -1 for the left.
    The angle above level at a distance x out along the wing comes from `angle(x)`, so a wing can
    bend: the flap runs out from the shoulder, and the tip trails it. `chord` squashes the wing's
    depth, as it turns edge-on on the upstroke. `size` shrinks or grows the whole wing, bend and
    all, so a wingspan can be fitted inside the box without redrawing the wing.
    """

    STEP = 0.5

    def __init__(self, shoulder, side, angle, chord=1.0, size=1.0):
        self.shoulder, self.side, self.angle, self.chord, self.size = shoulder, side, angle, chord, size
        self.spine = [(shoulder[0], shoulder[1])]

    def _along(self, x):
        step = self.STEP * self.size
        while (len(self.spine) - 1) * self.STEP < x:
            n = len(self.spine) - 1
            a = math.radians(self.angle((n + 0.5) * self.STEP))
            px, py = self.spine[-1]
            self.spine.append((px + self.side * math.cos(a) * step, py - math.sin(a) * step))
        i = x / self.STEP
        lo = int(i)
        hi = min(lo + 1, len(self.spine) - 1)
        t = i - lo
        (ax, ay), (bx, by) = self.spine[lo], self.spine[hi]
        return ax + (bx - ax) * t, ay + (by - ay) * t

    def __call__(self, x, y):
        x = max(0.0, x)
        px, py = self._along(x)
        a = math.radians(self.angle(x))
        d = y * self.chord * self.size
        return px + self.side * math.sin(a) * d, py + math.cos(a) * d

    def poly(self, pts):
        q = [self(x, y) for x, y in pts]
        return "M" + "L".join(f"{f(a)},{f(b)}" for a, b in q) + "Z"

    def line(self, pts, samples=6):
        """A stroke through `pts`, sampled finely so it bends with the wing."""
        out = []
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            for k in range(samples + (1 if (x1, y1) == pts[-1] else 0)):
                t = k / samples
                out.append(self(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t))
        return "M" + "L".join(f"{f(a)},{f(b)}" for a, b in out)


def wingbeat(phase, base, amp, length, lag, droop=0.0):
    """The angle along a wing: a beat that runs from shoulder to tip, lagging `lag` radians at the tip."""
    return lambda x: base + amp * math.sin(phase - lag * x / length) - droop * (x / length) ** 2


def pair(shoulder_l, shoulder_r, angle, chord, size=1.0):
    return Wing(shoulder_l, -1, angle, chord, size), Wing(shoulder_r, 1, angle, chord, size)


def poly(pts, dx=0.0, dy=0.0):
    return "M" + "L".join(f"{f(x + dx)},{f(y + dy)}" for x, y in pts) + "Z"


def path(cmds, dx=0.0, dy=0.0):
    return shape(Frame((dx, dy)), cmds)


def mirror_x(cmds, about=50.0):
    out = []
    for c in cmds:
        op, pts = c[0], list(c[1:])
        for i in range(0, len(pts), 2):
            pts[i] = 2 * about - pts[i]
        out.append((op, *pts))
    return out


def dangle(top, angle, l1, l2, bend):
    """A leg hanging from `top`: knee then ankle, bending back by `bend` degrees at the knee."""
    knee = ray(top, angle, l1)
    return knee, ray(knee, angle - bend, l2)


# ---- Mothman --------------------------------------------------------------------------------------
# A man-shaped body with no head, the red eyes set in the top of the shoulders, under great moth wings
# joined along its back from shoulder to hip. Witnesses said it kept pace with cars without flapping,
# so it mostly glides, with one slow, shallow beat a cycle.

MOTH_WING = [(0, -2), (10, -4.5), (22, -5.5), (33, -5), (40, -2.5), (39, 3), (35, 9), (36.5, 13),
             (38, 18), (35, 24.5), (26, 29.5), (16, 30.5), (8, 28.5), (3, 25), (0, 22)]


def moth_glide(phase, lag, length):
    """The angle along a gliding wing: held in a shallow V, then one beat, up high and down a little."""
    def angle(x):
        s = math.sin(phase - lag * x / length)
        beat = 17 * s ** 3 if s > 0 else 7 * s ** 3
        # The wing bends a few units out from its root, so the root stays along the body.
        return (9 + beat - 5 * (x / length) ** 2) * smooth(0, 9, x)
    return angle


@coat("#403F3D", "#2F2E2D", "#5A5855")
def mothman(phase):
    # The body lifts a little on the downstroke and sinks back through the glide.
    bob = 1.4 * math.sin(phase - 2.2)
    angle = moth_glide(phase, 0.9, 40)
    chord = 0.92 - 0.06 * max(0.0, math.sin(phase))
    wl, wr = pair((40.5, 27 + bob), (59.5, 27 + bob), angle, chord, size=0.93)
    art = Art()
    art.fill(INK, wl.poly(MOTH_WING) + wr.poly(MOTH_WING))
    # Veins, a band in from the margin, and the eye-spot that stares back from each wing.
    veins = [[(3, 0), (20, -2), (38, -2)], [(4, 4), (20, 3), (35, 7.5)], [(4, 9), (21, 11), (37, 17)],
             [(4, 14), (17, 20), (30, 27)], [(3, 18), (10, 24), (15, 29)]]
    band = [(36, -1.5), (34, 7), (34.5, 14), (32, 22.5), (24, 27)]
    art.stroke(DETAIL, "".join(w.line(v) for w in (wl, wr) for v in veins), 0.8, 0.9)
    art.stroke(DETAIL, "".join(w.line(band) for w in (wl, wr)), 0.7, 0.6)
    art.stroke(DETAIL, "".join(circle(w(24, 5.5), 3.4) + circle(w(24, 5.5), 1.3) for w in (wl, wr)), 0.9, 0.9)
    art.stroke(MOON, wl.line([(1, -2), (12, -4.8), (24, -5.5), (34, -4.8), (39.5, -2.6)]), 0.8, 0.45)
    art.stroke(MOON, wr.line([(1, -2), (12, -4.8), (24, -5.5), (34, -4.8)]), 0.7, 0.25)

    # The legs hang loose and trail the body, knees turned a little out, feet hanging.
    swing = 1.6 * math.sin(phase - 3.4)
    legs = []
    for hip, side in (((45.5, 60 + bob), 1), ((54.5, 60 + bob), -1)):
        knee, ankle = dangle(hip, side * 4 + swing, 14, 13, side * 9)
        toe = ray(ankle, side * -3 + swing * 1.5, 2.6)
        legs.append((hip, knee, ankle, toe))
        art.fill(INK, capsule(hip, knee, 3.8, 2.7) + capsule(knee, ankle, 2.7, 1.7) + capsule(ankle, toe, 2.0, 1.5))

    # No head and no neck: the shoulders round straight over into the top of the body.
    body = [("M", 50, 19), ("C", 55, 19, 59, 19.5, 61.5, 21.5), ("C", 63.5, 23, 63.5, 27, 63, 31),
            ("C", 62.5, 39, 61, 46, 59.5, 52), ("C", 58.5, 56, 59, 60.5, 57, 64), ("C", 55, 65.5, 52, 64.5, 50, 62),
            ("C", 48, 64.5, 45, 65.5, 43, 64), ("C", 41, 60.5, 41.5, 56, 40.5, 52), ("C", 39, 46, 37.5, 39, 37, 31), ("C", 36.5, 27, 36.5, 23, 38.5, 21.5),
            ("C", 41, 19.5, 45, 19, 50, 19), ("Z",)]
    art.fill(INK, path(body, 0, bob))
    # Shaggy fur down the flanks and over the belly, kept clear of the eyes.
    fur = [("M", 41.5, 34), ("C", 41.5, 41, 42.5, 48, 44, 56), ("M", 58.5, 35), ("C", 58.5, 42, 57.5, 49, 56, 55),
           ("M", 46.5, 50), ("L", 47.2, 54), ("M", 49.8, 52), ("L", 50.2, 56.5), ("M", 53.3, 50.5), ("L", 52.8, 54.5),
           ("M", 45, 57.5), ("L", 45.6, 61.5), ("M", 55, 57), ("L", 54.4, 61)]
    art.stroke(DETAIL, path(fur, 0, bob), 0.8, 0.8)
    hip, knee, _, _ = legs[0]
    art.stroke(MOON, path([("M", 37.3, 25), ("C", 37.6, 22.5, 39, 21, 41, 20.3), ("C", 44, 19.3, 47, 19.1, 50, 19.1),
                           ("M", 37.4, 32), ("C", 37.9, 39, 39.2, 46, 40.8, 52)], 0, bob)
               + side_stroke(hip, knee, 3.8, 0.35, 0.85, -1), 0.8, 0.45)
    eyes(art, "#D7262A", [(43.6, 26 + bob), (56.4, 26 + bob)], 4.2, 2.5)
    return art


# ---- Jersey Devil -----------------------------------------------------------------------------------
# After Nelson Evans of Gloucester, January 1909: about three and a half feet high, "a head like a
# collie dog and a face like a horse", "a long neck", wings about two feet long, back legs "like those
# of a crane" with horse's hooves, and "two short front legs with paws" held up. The game adds the
# forked tail and coarse hair, and the small horns are the popular picture of it rather than Evans's.
#
# Seen side-on, like the winged monster, as its long face, neck and crane legs only show in profile.
# It faces left and hunches like a kangaroo, the wings joined along its back from shoulder to haunch
# and beating with the same side view, the long legs trailing with the hooves dangling and the tail
# lashing out behind.

JD_HIDE = "#3A2924"
JD_FAR = "#291D1A"
JD_DETAIL = "#58423B"
JD_NEAR_WING = "#634640"
JD_FAR_WING = "#6E534C"
JD_BONE = "#221916"
JD_HOOF = "#17110F"
JD_HORN = "#7A6D5E"
JD_MANE = "#21171A"

# The wing laid flat, as for the winged monster: (x along the back, fraction of the span out from it).
JD_SPAN = 40.0
JD_WRIST = (38.0, 0.42)
JD_FINGERS = [(42.0, 1.0), (51.0, 0.86), (58.0, 0.6)]
JD_OUTLINE = [(44.0, 0.0), (40.5, 0.22), JD_WRIST, (40.0, 0.7), (42.0, 1.0), (45.0, 0.86), (48.0, 0.8),
              (51.0, 0.86), (53.0, 0.72), (55.5, 0.62), (58.0, 0.6), (59.5, 0.4), (61.0, 0.2), (62.5, 0.06), (63.0, 0.0)]


def jersey_devil(phase):
    art = Art()
    # The body rises on each downstroke and hangs a little on the upstroke.
    bob = 3.0 * math.sin(phase - 1.2)
    elevation = lambda frac: 14 + 50 * math.sin(phase - 1.1 * frac) * (0.75 + 0.25 * math.sin(phase - 1.1 * frac)) - 12 * frac * frac
    # The wings join along the back, which slopes down from shoulder to haunch.
    near_w = side_wing(0, elevation, 0.42, 0.34, 1, JD_SPAN)
    far_w = side_wing(0, elevation, 0.42, 0.34, -1, JD_SPAN)
    back = lambda x: 45.5 + bob + 0.3 * (x - 44)
    near = lambda x, fr: (lambda p: (p[0], p[1] + back(x) + 1.5))(near_w(x, fr))
    far = lambda x, fr: (lambda p: (p[0], p[1] + back(x) - 2.0))(far_w(x, fr))

    def wing(w, color, alpha, moon_alpha):
        art.fill(color, poly([w(x, fr) for x, fr in JD_OUTLINE]), alpha)
        wrist = w(*JD_WRIST)
        arm = "M" + "L".join(f"{f(px)},{f(py)}" for px, py in (w(44, 0), w(40.5, 0.22), wrist))
        bones = "".join(f"M{f(wrist[0])},{f(wrist[1])}L{f(w(x, fr)[0])},{f(w(x, fr)[1])}" for x, fr in JD_FINGERS)
        art.stroke(JD_BONE, arm, 1.3, 0.95)
        art.stroke(JD_BONE, bones, 0.7, 0.9)
        # A hooked thumb-claw at the wrist, and the moon along the leading edge.
        art.stroke(JD_BONE, f"M{f(wrist[0])},{f(wrist[1])}L{f(wrist[0] - 2.2)},{f(wrist[1] - 0.6)}L{f(wrist[0] - 2.6)},{f(wrist[1] + 0.8)}", 0.8)
        art.stroke(MOON, "M" + "L".join(f"{f(px)},{f(py)}" for px, py in (w(44, 0.05), w(40.5, 0.22), wrist, w(40, 0.7), w(42, 1.0))), 0.7, moon_alpha)

    # The legs draw up after the downstroke and swing back down and out behind after it.
    tuck = 0.5 + 0.5 * math.sin(phase - 2.2)

    def hind_leg(hip, swing, color):
        # A horse's hind leg drawn long and thin: thigh forward to the stifle, back to the hock, then
        # a long cannon bone down to the fetlock and a dangling hoof.
        stifle = ray(hip, 15 - swing + 15 * tuck, 9.5)
        hock = ray(stifle, -50 - swing - 15 * tuck, 9.5)
        fetlock = ray(hock, -8 - swing + 30 * tuck, 10.5)
        coronet = ray(fetlock, 15 - swing + 25 * tuck, 3.2)
        art.fill(color, capsule(hip, stifle, 4.6, 3.0) + capsule(stifle, hock, 2.8, 1.6)
                 + capsule(hock, fetlock, 1.4, 1.2) + capsule(fetlock, coronet, 1.3, 1.3))
        # The hoof, a small wedge tipped with the pastern, toe forward.
        hf = Frame(coronet, 15 - swing + 25 * tuck)
        art.fill(JD_HOOF, shape(hf, [("M", -1.6, -0.4), ("L", 1.6, -0.4), ("L", 1.9, 2.6), ("L", -2.6, 2.6), ("Z",)]))
        return stifle, hock

    def foreleg(sh, color, lift):
        # Short arms held up against the chest, the paws curled.
        el = (sh[0] + 2.2, sh[1] + 5)
        paw = (sh[0] - 2.5 - lift, sh[1] + 6.5 - lift)
        art.fill(color, capsule(sh, el, 2.3, 1.6) + capsule(el, paw, 1.6, 1.4))
        art.stroke(JD_BONE, "".join(f"M{f(paw[0])},{f(paw[1])}Q{f(paw[0] - 1.6)},{f(paw[1] + k * 0.6)} {f(paw[0] - 1.4)},{f(paw[1] + 1.2 + k * 0.7)}"
                                    for k in (-0.6, 0.4, 1.4)), 0.55)

    wing(far, JD_FAR_WING, 0.85, 0.25)
    claw = math.sin(phase - 1.0)
    hind_leg((59, 58.5 + bob), 14, JD_FAR)
    foreleg((40.5, 55 + bob), JD_FAR, 0.6 + 0.6 * claw)

    # The tail: thin and whip-like from the rump, the wave running down to the forked tip.
    tail = [(67, 59 + bob)]
    a = -70.0
    for i in range(9):
        a += -3 + 10 * math.sin(phase - 1.4 - i * 0.6)
        tail.append(ray(tail[-1], a, 3.0))
    radii = [2.2 - i * 0.17 for i in range(10)]
    art.fill(JD_HIDE, "".join(capsule(tail[i], tail[i + 1], radii[i], radii[i + 1]) for i in range(9)))
    tip, prev = tail[-1], tail[-2]
    da = math.degrees(math.atan2(-(tip[0] - prev[0]), tip[1] - prev[1]))
    art.fill(JD_HIDE, poly([ray(tip, da + 90, 1.6), ray(tip, da + 32, 4.6), ray(tip, da, 1.6), ray(tip, da - 32, 4.6), ray(tip, da - 90, 1.6)]))

    # Body, neck and head. The body is hunched and heavy at the haunch like a kangaroo's.
    spine = [(40, 45), (47, 42), (57, 46), (64, 51)]
    body = path([("M", *spine[0]), ("C", *spine[1], *spine[2], *spine[3]), ("C", 69, 55, 71, 61, 67, 65.5),
                 ("C", 63, 69, 55, 67, 49, 63.5), ("C", 44, 61, 37, 59, 35.5, 54.5), ("C", 34.5, 51, 37, 46.5, 40, 45), ("Z",)], 0, bob)
    # The head: a horse's, hanging forward from the poll at the top of the long neck. A flat face with
    # a bump over the eye, a deep square muzzle with the upper lip over the chin, and a big round jowl
    # at the back of the jaw, so it is broad behind and blunt in front rather than tapering to a point.
    nod = 42 + 5 * math.sin(phase - 0.4)
    poll = (27, 30 + bob)
    hd = Frame(poll, nod)
    head = shape(hd, [("M", 2.0, -0.2), ("C", 0, -2.4, -4, -2.9, -6.8, -2.5),
                      ("C", -10, -1.8, -15, -0.6, -19.6, 0.4),
                      ("C", -21.7, 0.9, -22.5, 3.0, -21.9, 4.7),
                      ("C", -21.5, 5.4, -20.5, 5.6, -19.9, 5.4),
                      ("C", -20.6, 6.2, -20.4, 7.3, -19.0, 7.3),
                      ("C", -16, 7.3, -12, 7.5, -8.8, 8.2),
                      ("C", -5.5, 9.4, -1.2, 10.4, 1.8, 9.0),
                      ("C", 4.0, 7.9, 4.4, 4.8, 3.4, 2.4),
                      ("C", 3.0, 1.2, 2.6, 0.2, 2.0, -0.2), ("Z",)])
    # A thick horse's neck: the crest arches from the poll down to the withers, and the throat comes up
    # behind the jowl into a narrow throatlatch, so the head is set on the neck rather than run into it.
    throat = hd(3.6, 5.2)
    nape = hd(1.8, 0.2)
    crest = [nape, (nape[0] + 5, nape[1] - 1), (39, 35 + bob), (44, 44 + bob)]
    neck = path([("M", *crest[0]), ("C", *crest[1], *crest[2], *crest[3]),
                 ("L", 35.5, 55 + bob), ("C", 31, 52 + bob, throat[0] + 1.5, throat[1] + 6, throat[0], throat[1]),
                 ("L", hd(3.0, 1.0)[0], hd(3.0, 1.0)[1]), ("Z",)])
    # Ears up at the poll, the far one a shade darker just behind; a small horn beside them.
    ear = shape(hd, [("M", -1.2, -0.6), ("C", 0, -3.5, 1.8, -6, 4.2, -7.2), ("C", 3.8, -4.4, 3.2, -1.8, 1.8, 0.4), ("Z",)])
    far_ear = shape(Frame(hd(3.0, 0.2), nod - 14), [("M", -1.2, -0.6), ("C", 0, -3.3, 1.8, -5.6, 4.0, -6.8), ("C", 3.6, -4.2, 3.0, -1.8, 1.8, 0.4), ("Z",)])
    horn = shape(hd, [("M", -2.6, -2.0), ("C", -2.4, -3.8, -1.4, -5.0, 0.2, -5.6), ("C", -0.6, -4.4, -0.9, -3.0, -0.8, -1.6), ("Z",)])
    art.fill(JD_FAR, far_ear)
    art.fill(JD_HIDE, body + neck + head + ear)
    art.fill(JD_HORN, horn, 0.9)

    def bez(c, t):
        u = 1 - t
        return tuple(u ** 3 * c[0][i] + 3 * u * u * t * c[1][i] + 3 * u * t * t * c[2][i] + t ** 3 * c[3][i] for i in (0, 1))

    # A coarse mane along the crest: ragged locks standing up off it and swept back, stirring as it
    # flies, and a forelock falling forward between the ears over the forehead.
    locks = []
    n = 13
    for i in range(n):
        t0, t1 = i / n * 0.95, (i + 1) / n * 0.95
        a, b = bez(crest, t0), bez(crest, t1)
        tx, ty = b[0] - a[0], b[1] - a[1]
        m = math.hypot(tx, ty) or 1e-6
        nx, ny = ty / m, -tx / m
        h = (2.3 - 0.9 * t0) * (1 + 0.15 * math.sin(phase * 2 - i * 0.9)) * (1.0 if i % 2 else 0.75)
        tip = (b[0] + nx * h + tx / m * 2.6, b[1] + ny * h + ty / m * 2.6)
        locks.append(f"M{f(a[0] - nx * 0.8)},{f(a[1] - ny * 0.8)}L{f(a[0] + nx * 0.8)},{f(a[1] + ny * 0.8)}"
                     f"L{f(tip[0])},{f(tip[1])}L{f(b[0] - nx * 0.8)},{f(b[1] - ny * 0.8)}Z")
    forelock = shape(hd, [("M", 0.4, -2.0), ("C", -2.4, -3.4, -5.6, -3.2, -7.8, -1.6), ("L", -6.0, -1.8),
                          ("L", -7.0, 0.0), ("L", -4.6, -1.4), ("L", -4.4, 0.4), ("L", -2.8, -1.4), ("L", -1.6, -0.6), ("Z",)])
    art.fill(JD_MANE, "".join(locks) + forelock)
    # A few locks lying over the near side of the neck, under the crest.
    art.stroke(JD_MANE, "".join(
        f"M{f(x)},{f(y)}L{f(x + 1.6)},{f(y + 2.4)}" for x, y in (bez(crest, t) for t in (0.15, 0.3, 0.45, 0.6, 0.75))), 0.9, 0.9)

    # Coarse hair down the spine, then the face: the nostril, a short mouth, the cheekbone ridge under
    # the eye and the round line of the jowl.
    hair = [(x, y + bob) for x, y in (bez(spine, t) for t in (0.3, 0.5, 0.7, 0.9))]
    art.stroke(JD_HIDE, "".join(f"M{f(x - 0.4)},{f(y + 0.6)}L{f(x + 1.0)},{f(y - 1.0)}" for x, y in hair), 0.8)
    art.fill(JD_BONE, shape(hd, [("M", -18.6, 1.6), ("C", -20.2, 1.4, -20.6, 3.2, -19.4, 3.8),
                                 ("C", -18.9, 3.4, -18.9, 2.6, -18.2, 2.2), ("Z",)]), 0.85)
    art.stroke(JD_DETAIL, shape(hd, [("M", -21.6, 5.2), ("Q", -20.2, 5.7, -18.6, 5.2)])
               + shape(hd, [("M", -7.6, 4.0), ("Q", -10.5, 4.6, -13.4, 4.4)])
               + shape(hd, [("M", -9.4, 8.0), ("C", -8.6, 4.8, -3.6, 3.4, 0.8, 5.6)])
               + shape(hd, [("M", -5.0, -1.6), ("Q", -7.2, -1.2, -9.0, -0.4)]), 0.6, 0.9)
    art.stroke(JD_DETAIL, path([("M", 52, 63), ("C", 58, 60, 62, 58, 66, 54)], 0, bob), 0.6, 0.8)
    art.stroke(MOON, shape(hd, [("M", -21.2, 1.4), ("C", -18, 0.0, -13, -0.9, -9, -1.8), ("C", -6.8, -2.4, -4, -2.4, -1.6, -1.8)]), 0.6, 0.45)
    art.stroke(MOON, path([("M", 44, 42.8), ("C", 50, 42.6, 56, 45.6, 61, 49)], 0, bob), 0.6, 0.4)

    stifle, _ = hind_leg((62, 59.5 + bob), 0, JD_HIDE)
    art.stroke(MOON, side_stroke((62, 59.5 + bob), stifle, 4.6, 0.2, 0.8, -1), 0.5, 0.35)
    foreleg((38.5, 56 + bob), JD_HIDE, 0.6 * claw)
    eyes(art, "#D7262A", [hd(-7.4, 1.0)], 1.3, 0.75)

    wing(near, JD_NEAR_WING, 0.9, 0.45)
    return art


# ---- The winged monster -----------------------------------------------------------------------------
# What the Tombstone Epitaph described in April 1890: "a huge alligator with an extremely elongated
# tail and an immense pair of wings", the wings "a thick and nearly transparent membrane... devoid of
# feathers or hair, as was the entire body", smooth skin, a long head with jaws "thickly set with
# strong, sharp teeth", eyes "as large as a dinner plate" that "protruded halfway from the head", and
# "only two feet... a short distance from where the wings were joined to the body".
#
# Unlike the other fliers it's seen side-on, crossing the sky, so the jaws, the long body and the tail
# all show. It faces left like the walkers and is turned round when it flies right. Each wing is joined
# along the body from shoulder to hip and beats up and down, seen from a little above, so the near
# wing swings out below the body when it's level and the far wing shows above the back.

WM_SKIN = "#2B2723"
WM_BELLY = "#4A433C"
WM_NEAR_WING = "#3A332D"
WM_FAR_WING = "#4B433B"
WM_BONE = "#1C1916"
WM_DETAIL = "#403A33"

# The wing laid flat: (x along the body, fraction of the span out from it). The leading edge runs out
# from the shoulder to the wrist and on to the tip; finger bones spread from the wrist to the scalloped
# trailing edge, which comes back in to the hip.
WM_SPAN = 44.0
WM_WRIST = (25.0, 0.42)
WM_FINGERS = [(31.0, 1.0), (43.0, 0.86), (52.0, 0.56)]
WM_OUTLINE = [(30.0, 0.0), (27.0, 0.22), WM_WRIST, (28.0, 0.72), (31.0, 1.0), (35.0, 0.88), (39.0, 0.84),
              (43.0, 0.86), (45.5, 0.7), (48.5, 0.6), (52.0, 0.56), (55.0, 0.36), (58.0, 0.17), (61.0, 0.05), (62.0, 0.0)]


def side_wing(root_y, elevation, tilt, turn, sign, span=WM_SPAN):
    """
    A wing seen from the side, for one moment of the beat. `elevation(f)` is the angle above level at
    a fraction f out along the span, so the wing can bend. The view is from a little above and turned
    a little towards the tail, so a wing reaching towards us (sign 1) drops lower on the page and
    sweeps back, and the far one (sign -1) rises and reaches forward. Returns a function from (x, f)
    to a point on the page.
    """
    steps = 40
    xs, ys = [0.0], [0.0]
    for k in range(steps):
        a = math.radians(elevation((k + 0.5) / steps))
        xs.append(xs[-1] + sign * turn * math.cos(a) * span / steps)
        ys.append(ys[-1] + (-math.sin(a) + sign * tilt * math.cos(a)) * span / steps)

    def at(x, frac):
        i = min(max(frac, 0.0), 1.0) * steps
        lo = min(int(i), steps - 1)
        t = i - lo
        return x + xs[lo] + (xs[lo + 1] - xs[lo]) * t, root_y + ys[lo] + (ys[lo + 1] - ys[lo]) * t
    return at


def winged_monster(phase):
    art = Art()
    # Mostly flapping, with a little glide: the downstroke is stronger than the upstroke, and the body
    # rises on each downstroke.
    beat = math.sin(phase) * (0.75 + 0.25 * math.sin(phase))
    bob = 2.6 * math.sin(phase - 1.2)
    elevation = lambda frac: 12 + 46 * math.sin(phase - 1.1 * frac) * (0.75 + 0.25 * math.sin(phase - 1.1 * frac)) - 10 * frac * frac
    root_y = 52 + bob
    near = side_wing(root_y + 1.5, elevation, 0.42, 0.34, 1)
    far = side_wing(root_y - 2.5, elevation, 0.42, 0.34, -1)

    def wing(w, color, alpha, moon_alpha):
        art.fill(color, poly([w(x, fr) for x, fr in WM_OUTLINE]), alpha)
        wrist = w(*WM_WRIST)
        bones = "".join(f"M{f(wrist[0])},{f(wrist[1])}L{f(w(x, fr)[0])},{f(w(x, fr)[1])}" for x, fr in WM_FINGERS)
        arm = "M" + "L".join(f"{f(px)},{f(py)}" for px, py in (w(30, 0), w(27, 0.22), wrist))
        art.stroke(WM_BONE, arm, 1.3, 0.95)
        art.stroke(WM_BONE, bones, 0.7, 0.9)
        # A hooked claw at the wrist, and the moon along the leading edge.
        art.stroke(WM_BONE, f"M{f(wrist[0])},{f(wrist[1])}L{f(wrist[0] - 2.2)},{f(wrist[1] - 0.6)}L{f(wrist[0] - 2.6)},{f(wrist[1] + 0.8)}", 0.8)
        art.stroke(MOON, "M" + "L".join(f"{f(px)},{f(py)}" for px, py in (w(30, 0.05), w(27, 0.22), wrist, w(28, 0.72), w(31, 1.0))), 0.7, moon_alpha)

    wing(far, WM_FAR_WING, 0.8, 0.25)

    # The tail: very long, tapering to a point, rippling up and down a beat behind the body.
    tail = []
    for k in range(19):
        t = k / 18
        x = 60 + 37 * t
        y = root_y + 0.5 + 4 * t * t + 2.6 * t * math.sin(phase - 1.6 - t * 3.2)
        tail.append((x, y, 4.2 * (1 - t) ** 0.8 + 0.35))
    art.fill(WM_SKIN, poly([(x, y - r) for x, y, r in tail] + [(x, y + r) for x, y, r in reversed(tail)]))

    # Two short legs just behind where the wings join, drawn up under the body, claws curled.
    tuck = 0.5 + 0.5 * math.sin(phase - 2.0)
    feet = ""
    for dx, c in ((0, WM_SKIN), (-3.2, WM_FAR_WING)):
        hip = (58 + dx, root_y + 3.5)
        knee = (60.5 + dx, root_y + 8 - tuck)
        ankle = (64 + dx, root_y + 9.5 - tuck * 1.5)
        art.fill(c, capsule(hip, knee, 2.8, 2.0) + capsule(knee, ankle, 2.0, 1.4))
        feet += "".join(f"M{f(ankle[0])},{f(ankle[1])}Q{f(ankle[0] + 2)},{f(ankle[1] + k)} {f(ankle[0] + 3.2)},{f(ankle[1] + k * 1.6 - 0.6)}"
                        for k in (-0.4, 0.8, 2.0))
    art.stroke(WM_BONE, feet, 0.7)

    # The body: long, thick and alligator-like, with a paler belly.
    body = path([
        ("M", 22, root_y - 1.5), ("C", 27, root_y - 6.5, 40, root_y - 7.2, 52, root_y - 6),
        ("C", 58, root_y - 5.2, 62, root_y - 4.6, 63, root_y - 3.4), ("L", 63, root_y + 4.6),
        ("C", 55, root_y + 6.8, 38, root_y + 7.2, 28, root_y + 5.4), ("C", 24, root_y + 4.6, 22, root_y + 2, 22, root_y - 1.5), ("Z",),
    ])
    # The head: about a quarter of the body's length, long flat jaws hanging a little open on rows of
    # teeth, and a great eye bulging out of the top of the skull.
    gape = 3 + 2.5 * (0.5 + 0.5 * math.sin(phase * 2 + 0.6))
    jaw_drop = Frame((22, root_y + 2), gape)
    skull = path([
        ("M", 25, root_y - 3.5), ("C", 21, root_y - 5.4, 16, root_y - 5.6, 12, root_y - 4.4), ("L", 4, root_y - 2.4),
        ("C", 2, root_y - 1.9, 1.8, root_y, 3.2, root_y + 0.4), ("L", 14, root_y + 1), ("C", 18, root_y + 1.2, 22, root_y + 2, 25, root_y + 3), ("Z",),
    ])
    jaw = shape(jaw_drop, [("M", 3, 0), ("L", -17.5, -0.6), ("C", -19, -0.4, -19, 1.4, -17.4, 1.8),
                           ("C", -11, 2.6, -3, 3.0, 4, 2.4), ("Z",)])
    eye_c = (14.8, root_y - 4.6)
    art.fill(WM_SKIN, body + skull + jaw + circle(eye_c, 3.0))
    art.fill(WM_BELLY, path([("M", 28, root_y + 4.2), ("C", 38, root_y + 6, 55, root_y + 5.6, 63, root_y + 3.4),
                             ("L", 63, root_y + 4.6), ("C", 55, root_y + 6.8, 38, root_y + 7.2, 28, root_y + 5.4), ("Z",)]), 0.7)
    art.fill("#D9D2BF", "".join(poly([(x - 0.5, root_y + 0.6 + (x - 3) * 0.03), (x, root_y + 2.0 + (x - 3) * 0.03), (x + 0.5, root_y + 0.6 + (x - 3) * 0.03)])
                                for x in (4.5, 6.5, 8.5, 10.5, 12.5, 14.5))
             + "".join(poly([jaw_drop(x - 0.5, -0.3), jaw_drop(x, -1.6), jaw_drop(x + 0.5, -0.3)]) for x in (-16, -13.5, -11, -8.5, -6)), 0.9)
    # Faint scales on the smooth hide, the line of the mouth, and the moon along the head and back.
    art.stroke(WM_DETAIL, "".join(path([("M", x - 1.2, y), ("Q", x, y + 1.1, x + 1.2, y)])
                                  for x, y in [(30 + 4 * k, root_y - 2.2 + (k % 2) * 2.4) for k in range(8)]), 0.5, 0.8)
    art.stroke(WM_DETAIL, path([("M", 3.5, root_y + 0.2), ("L", 14, root_y + 0.8), ("Q", 19, root_y + 1.1, 22, root_y - 0.4)]), 0.6, 0.9)
    art.stroke(MOON, path([("M", 2.6, root_y - 1.8), ("L", 12, root_y - 4.4), ("C", 16, root_y - 5.6, 21, root_y - 5.4, 25, root_y - 3.8),
                           ("M", 27, root_y - 5), ("C", 36, root_y - 7, 46, root_y - 6.8, 56, root_y - 5.6)]), 0.6, 0.45)
    art.stroke(MOON, "M" + "L".join(f"{f(x)},{f(y - r + 0.4)}" for x, y, r in tail[:12]), 0.5, 0.35)
    # The eye, as big as a dinner plate and bulging from the head, shining back.
    eyes(art, "#F2C14E", [(eye_c[0] - 0.4, eye_c[1] - 0.2)], 2.8, 1.5)

    wing(near, WM_NEAR_WING, 0.88, 0.45)
    return art


# ---- Thunderbird -----------------------------------------------------------------------------------
# An enormous dark bird, condor-built: broad wings with a deep row of secondaries along the trailing
# edge and long primaries splayed like fingers at the tip. The head is turned aside in profile to show
# the long hooked beak, and a pale ruff rings the base of the neck (the 1977 Lawndale witnesses
# described a black bird with a white ring around its neck). Big slow beats.

TB_COAT = "#33281F"
TB_DARK = "#271E17"
TB_COVERT = "#41342A"
TB_DETAIL = "#56473B"
TB_RUFF = "#968E80"
TB_BEAK = "#7D705D"
TB_TALON = "#6A5F50"


def scallops(x0, x1, y0, y1, count, depth):
    """A feathered trailing edge from x0 back to x1: rounded tips at y0..y1 with notches `depth` up."""
    pts = []
    for i in range(count):
        a, b = i / count, (i + 1) / count
        xa, xb = x0 + (x1 - x0) * a, x0 + (x1 - x0) * b
        ya, yb = y0 + (y1 - y0) * a, y0 + (y1 - y0) * b
        pts += [(xa, ya - depth), (xa + (xb - xa) * 0.3, ya + (yb - ya) * 0.3), (xa + (xb - xa) * 0.7, ya + (yb - ya) * 0.7)]
    pts.append((x1, y1 - depth))
    return pts


# The wing flat: leading edge out to the wrist and hand, then the secondaries back along the trailing
# edge, deepest at mid-wing as on a condor.
TB_SECONDARIES = scallops(28, 0, 12, 14, 10, 2.4)
TB_SECONDARIES = [(x, y + 2.5 * math.sin(math.pi * (28 - x) / 28)) for x, y in TB_SECONDARIES]
BIRD_WING = [(0, -2.5), (6, -4), (12, -5.2), (18, -5.6), (24, -4.6), (30, -3), (31.5, 3), (30.5, 9)] + TB_SECONDARIES
TB_COVERTS = [(0, -2), (6, -3.5), (12, -4.7), (18, -5.1), (24, -4.1), (29.5, -2.5), (30, 1)] + \
    [(x, y + 0.5 * math.sin(math.pi * (29 - x) / 29)) for x, y in scallops(29, 0, 5.5, 5, 12, 1.6)]
# Primaries: base along the hand, angle below the span line (degrees), and length.
PRIMARIES = [(28.5, -2.6, -6, 13.5), (29.5, -0.5, 2, 15.5), (30.3, 1.6, 10, 16), (30.5, 3.8, 18, 15.5),
             (30.3, 5.8, 27, 14.5), (29.8, 7.6, 36, 13), (29, 9.2, 45, 11.5)]


def thunderbird(phase):
    bob = 4.5 * math.sin(phase - 0.5)
    angle = wingbeat(phase, 10, 30, 47, 1.0, droop=10)
    # On the upstroke the primaries open into a gap-fingered fan, and the wing turns edge-on.
    chord = 0.8 - 0.2 * math.cos(phase)
    spread = 0.5 + 0.5 * math.sin(phase + 0.4)
    wl, wr = pair((44, 41 + bob), (56, 41 + bob), angle, chord, size=0.94)
    art = Art()

    # The tail fans out under the body, tilting a touch as the bird steers.
    tilt = 3 * math.sin(phase * 0.5)
    tail = [("M", 46, 55), ("L", 39.5, 71 + tilt), ("L", 42, 73.5 + tilt * 0.7), ("L", 44.5, 72.5 + tilt * 0.4),
            ("L", 47, 75), ("L", 50, 73.5), ("L", 53, 75), ("L", 55.5, 72.5 - tilt * 0.4), ("L", 58, 73.5 - tilt * 0.7),
            ("L", 60.5, 71 - tilt), ("L", 54, 55), ("Z",)]
    art.fill(TB_COAT, path(tail, 0, bob))
    art.stroke(TB_DETAIL, path([("M", 47.5, 60), ("L", 43, 71), ("M", 50, 60), ("L", 50, 72), ("M", 52.5, 60), ("L", 57, 71)], 0, bob), 0.7, 0.8)

    for w in (wl, wr):
        for bx, by, th, ln in PRIMARIES:
            # Splayed further apart as the wing opens, closed into a blade on the downstroke.
            a = math.radians(th * (0.45 + 0.75 * spread))
            l = ln * (0.92 + 0.08 * spread)
            mid = (bx + math.cos(a) * l * 0.55, by + math.sin(a) * l * 0.55)
            # The tips lift a touch, bent up by the air.
            tip = (bx + math.cos(a) * l, by + math.sin(a) * l - 1.2)
            art.fill(TB_COAT, capsule(w(bx, by), w(*mid), 2.0, 1.6) + capsule(w(*mid), w(*tip), 1.6, 0.5))
        art.fill(TB_COAT, w.poly(BIRD_WING))
        art.fill(TB_COVERT, w.poly(TB_COVERTS))
        # The separations between the secondaries, from under the coverts to each notch.
        notches = TB_SECONDARIES[0::3]
        art.stroke(TB_DETAIL, "".join(w.line([(x + 0.3, 5.5), (x, y)], 3) for x, y in notches[1:-1:2]), 0.6, 0.55)
        art.stroke(TB_DETAIL, w.line([(1, 1), (10, -0.5), (20, -1), (28, 0)]), 0.6, 0.6)
    art.stroke(MOON, wl.line([(1, -2.5), (12, -5.3), (18, -5.7), (24, -4.7), (30, -3.1)]), 0.8, 0.45)
    art.stroke(MOON, wr.line([(1, -2.5), (12, -5.3), (18, -5.7), (24, -4.7), (30, -3.1)]), 0.7, 0.25)

    body = [("M", 50, 36), ("C", 55.5, 36, 58, 40.5, 58, 46), ("C", 58, 52, 55, 57.5, 50, 58.5),
            ("C", 45, 57.5, 42, 52, 42, 46), ("C", 42, 40.5, 44.5, 36, 50, 36), ("Z",)]
    art.fill(TB_COAT, path(body, 0, bob))
    # Breast feathers, rows of small chevrons.
    chevrons = []
    for row, (y, xs) in enumerate([(43, (46, 50, 54)), (47.5, (44.5, 48, 52, 55.5)), (52, (47, 50.5, 53.5))]):
        for x in xs:
            chevrons += [("M", x - 1.3, y), ("L", x, y + 1.3), ("L", x + 1.3, y)]
    art.stroke(TB_DETAIL, path(chevrons, 0, bob), 0.6, 0.85)
    art.stroke(MOON, path([("M", 42.7, 43), ("C", 42.5, 48, 43.5, 52.5, 46, 56)], 0, bob), 0.8, 0.4)

    # Feathered legs drawn up under the body, talons flexing with each beat.
    art.fill(TB_DARK, capsule((46.8, 54.5 + bob), (47.2, 58.5 + bob), 2.2, 1.6) + capsule((53.2, 54.5 + bob), (52.8, 58.5 + bob), 2.2, 1.6))
    grip = 0.5 + 0.5 * math.sin(phase - 1.8)
    talons = ""
    for x in (47, 53):
        for k in (-1.6, 0, 1.6):
            talons += f"M{f(x)},{f(59 + bob)}Q{f(x + k * 1.2)},{f(61.5 + bob)} {f(x + k * (0.6 + 0.6 * grip))},{f(62.5 + bob - grip)}"
    art.stroke(TB_TALON, talons, 0.9)

    # The neck rises out of a pale ruff, the head turned to look ahead along the flight.
    nod = 4 * math.sin(phase - 1.2)
    art.fill(TB_DARK, capsule((50, 39 + bob), (49.5, 31 + bob), 3.6, 3.0))
    # A soft collar of pale feathers, rounded lobes overlapping the dark breast.
    ruff = [(43.8, 38.5)]
    for i in range(7):
        t0, t1 = i / 7, (i + 1) / 7
        sag = 1.2 * math.sin(math.pi * (t0 + t1) / 2)
        x0, x1 = 43.8 + 12.4 * t0, 43.8 + 12.4 * t1
        ruff += [(x0 + (x1 - x0) * 0.25, 40.2 + sag), (x0 + (x1 - x0) * 0.75, 40.2 + sag), (x1, 39 + 1.2 * math.sin(math.pi * t1))]
    ruff += [(56.2, 38.5), (55, 35.6), (50, 34.2), (45, 35.6)]
    art.fill(TB_RUFF, poly(ruff, 0, bob))
    art.stroke(MOON, path([("M", 44.6, 37.4), ("C", 46, 35.4, 48, 34.8, 50, 34.8)], 0, bob), 0.6, 0.5)

    hf = Frame((49.5, 29 + bob), nod)
    head = [("M", 4, -1), ("C", 4, -4.8, 1, -6.2, -2, -6), ("C", -4.4, -5.8, -5.8, -4.4, -6.2, -2.4),
            ("L", -6.2, 1.8), ("C", -4.5, 3.6, -1.5, 4.6, 1.5, 4.6), ("C", 3.4, 4.2, 4, 2, 4, -1), ("Z",)]
    art.fill(TB_COAT, shape(hf, head))
    upper = [("M", -5.6, -2.8), ("C", -8.8, -3.4, -12.4, -2.6, -13.8, 0.2), ("C", -14.4, 1.5, -14, 2.9, -13, 3.6),
             ("C", -13, 2.4, -12.5, 1.4, -11.6, 1.1), ("L", -5.8, 1.3), ("Z",)]
    lower = [("M", -5.8, 1.3), ("L", -11.2, 1.3), ("C", -9.8, 2.6, -7.8, 3, -5.8, 2.8), ("Z",)]
    art.fill(TB_BEAK, shape(hf, upper) + shape(hf, lower))
    art.stroke(TB_DARK, shape(hf, [("M", -5.8, 1.3), ("L", -11.2, 1.3)]), 0.5)
    # A heavy brow over the eye gives the hawk's glare.
    art.stroke(TB_DARK, shape(hf, [("M", -5.6, -3.3), ("C", -4, -4, -2, -3.8, -0.6, -3)]), 1.0)
    art.stroke(MOON, shape(hf, [("M", -5.6, -3.6), ("C", -4.6, -5.6, -1.5, -6.4, 1, -5.6)]), 0.8, 0.45)
    art.stroke(MOON, shape(hf, [("M", -6.6, -3.2), ("C", -9, -3.6, -12, -2.8, -13.4, -0.4)]), 0.5, 0.35)
    eyes(art, "#F2C14E", [hf(-3, -1.8)], 1.8, 0.65)
    return art


# ---- Black panther -------------------------------------------------------------------------------
# A long, low black cat, padding along with its head level and its heavy tail swinging low, then
# curling up at the tip. Green eyeshine. It has no spines, no ribs showing: all smooth muscle.

PANTHER_FAR = "#1C1A18"
PANTHER_DETAIL = "#2E2B27"
PANTHER_MOON = "#9DA3A8"
PANTHER_SHEEN = "#3B3D40"
PANTHER_NOSE = "#2A2624"


def capsule_top(chain, r):
    """A highlight along the upper edge of a chain of capsules, such as a tail."""
    pts = []
    for i in range(min(9, len(chain) - 1)):
        (x0, y0), (x1, y1) = chain[i], chain[i + 1]
        n = math.hypot(x1 - x0, y1 - y0) or 1e-6
        # The normal on the upper side of a tail running back and down.
        pts.append((x0 + (y1 - y0) / n * r * 0.6, y0 - (x1 - x0) / n * r * 0.6))
    return "M" + "L".join(f"{f(x)},{f(y)}" for x, y in pts)


def black_panther(phase):
    hind_near, fore_near = phase, phase + math.pi * 0.5
    hind_far, fore_far = phase + math.pi, phase + math.pi * 1.5

    def fore_leg(ph, shoulder):
        a = -20 * math.sin(ph)
        elbow = ray(shoulder, a, 12)
        bend = 4 + 60 * max(0.0, math.sin(ph - math.pi * 0.6)) ** 1.3
        wrist = ray(elbow, a - bend * 0.5, 11)
        paw = ray(wrist, a - bend * 1.3 + 90, 3.6)
        return elbow, wrist, paw

    def hind_leg(ph, hip):
        a = 8 - 19 * math.sin(ph)
        knee = ray(hip, a + 16, 11)
        bend = 32 + 26 * max(0.0, math.sin(ph - math.pi * 0.6)) ** 1.3
        hock = ray(knee, a - bend, 11)
        ankle = ray(hock, a + 6 - bend * 0.15, 6)
        paw = ray(ankle, 90 - 0.6 * bend + a, 3.6)
        return knee, hock, ankle, paw

    rise = 0.6 * math.sin(2 * phase + 0.5)
    body = Frame((0, rise), 0.5 * math.sin(2 * phase))
    sh, hp = body(-17, 2), body(15, 2)
    legs = {
        "fn": fore_leg(fore_near, sh), "ff": fore_leg(fore_far, sh),
        "hn": hind_leg(hind_near, hp), "hf": hind_leg(hind_far, hp),
    }
    low = lowest([p for l in legs.values() for p in l]) + 1.6
    off = (46.0, GROUND - low)

    def place(p):
        return (p[0] + off[0], p[1] + off[1])

    body = Frame(place((0, rise)), 0.5 * math.sin(2 * phase))
    art = Art()

    def paw(t, color):
        art.fill(color, path([("M", t[0] - 2.6, t[1] + 1.4), ("C", t[0] - 2.6, t[1] - 1.2, t[0] + 2.2, t[1] - 1.2, t[0] + 2.2, t[1] + 1.4), ("Z",)]))

    def fore_parts(l, color):
        e, w, t = (place(p) for p in l)
        s = body(-17, 2)
        art.fill(color, capsule(s, e, 5.0, 3.0) + capsule(e, w, 2.8, 2.1) + capsule(w, t, 2.1, 1.9))
        paw(t, color)
        return e, w

    def hind_parts(l, color):
        k, h, a, t = (place(p) for p in l)
        s = body(15, 2)
        art.fill(color, capsule(s, k, 6.5, 3.6) + capsule(k, h, 3.2, 2.0) + capsule(h, a, 2.0, 1.8) + capsule(a, t, 1.8, 1.7))
        paw(t, color)
        return k, h

    fore_parts(legs["ff"], PANTHER_FAR)
    hind_parts(legs["hf"], PANTHER_FAR)

    # The tail hangs low from the rump, nearly to the ground, then the last part curls up. It is
    # thick and long, near two thirds the length of the body, and sways a little with the walk.
    tail = [body(23, -5)]
    angle = -30.0
    for i in range(15):
        angle += (1.2 if i < 9 else -15) + 3 * math.sin(phase - i * 0.45)
        tail.append(ray(tail[-1], angle, 2.6))
    art.fill(INK, "".join(capsule(tail[i], tail[i + 1], 2.7 - i * 0.06, 2.64 - i * 0.06) for i in range(15)))

    # A long back: the shoulder blades ride up as each foreleg takes the weight, a dip behind them,
    # the rump a touch higher, a deep chest and the flank tucked up in front of the haunch.
    scap = 0.9 + 0.9 * math.cos(fore_near)
    torso = shape(body, [
        ("M", -22, -4), ("C", -21, -9, -18, -10.4 - scap, -14, -10.8 - scap), ("C", -10, -11.2, -6, -9.6, 0, -9.6),
        ("C", 8, -9.6, 14, -11, 19, -10), ("C", 24, -9, 26.5, -4, 25, 1), ("C", 23.5, 5, 19, 7, 14, 5.5),
        ("C", 8, 3.5, 1, 3.2, -5, 6), ("C", -10, 9, -17, 9.5, -21.5, 6.5), ("C", -24, 4.5, -25.5, 1, -24, -3), ("Z",),
    ])
    # The head is carried low, at or under the line of the back, on a thick neck. It nods with the step.
    head = Frame(body(-25, -3), -6 + 2.5 * math.sin(2 * phase - 0.4))
    neck = poly([body(-15, -10.5 - scap * 0.6), head(1.5, -7), head(2, 2.5), body(-17, 7)])
    skull = shape(head, [
        ("M", 3, -3), ("C", 2, -7.5, -2, -8.6, -6, -8.1), ("C", -8, -7.7, -9, -6.5, -9.6, -4.9),
        ("C", -10.4, -4.3, -11.6, -3.6, -12.2, -2.3), ("L", -12.4, -0.9), ("C", -12, 0.2, -11.2, 0.6, -10.4, 0.8),
        ("C", -10.2, 2, -9, 2.8, -7, 2.9), ("C", -4, 3.3, 0, 3, 3, 1), ("Z",),
    ])
    # Short, rounded ears set well back.
    ears = shape(head, [("M", -3.2, -7.8), ("C", -3, -11, 0.8, -11, 1.2, -7.2), ("Z",)])
    art.fill(INK, torso + neck + skull + ears)
    fe, fw = fore_parts(legs["fn"], INK)
    hk, hh = hind_parts(legs["hn"], INK)

    # The coat's sheen on the shoulder and haunch, where the muscle rounds out under it.
    art.fill(PANTHER_SHEEN, shape(body, [("M", -19, -6), ("C", -14, -9.5 - scap, -10, -6, -11, 0), ("C", -12, 4, -16, 5, -18, 2), ("Z",)]), 0.14)
    art.fill(PANTHER_SHEEN, shape(body, [("M", 12, -7.5), ("C", 19, -9, 24, -5, 22, 0), ("C", 20, 4, 15, 3, 13, -1), ("Z",)]), 0.14)
    # Muscle lines, the cheek, mouth and the dark nose leather.
    art.stroke(PANTHER_DETAIL, "".join([
        shape(body, [("M", -17, -5), ("C", -13, -2, -12.5, 2, -14.5, 5.5)]),
        shape(body, [("M", 11, -6), ("C", 17, -4, 19, 0, 16, 4)]),
        shape(body, [("M", 1, 3.6), ("C", 5, 2.6, 9, 3, 12, 4.4)]),
        shape(head, [("M", -9.2, -1.4), ("C", -7, -0.2, -4.5, -0.3, -3, -2)]),
        shape(head, [("M", -10.4, 0.8), ("L", -7.8, 1.2)]),
    ]), 0.7, 0.9)
    art.fill(PANTHER_NOSE, shape(head, [("M", -12.4, -2.1), ("L", -11.2, -2.4), ("L", -11.3, -0.9), ("L", -12.4, -0.9), ("Z",)]))
    art.stroke(PANTHER_MOON, "".join([
        shape(body, [("M", -20, -8.5), ("C", -18, -10.2 - scap, -15, -10.9 - scap, -12, -10.6)]),
        shape(body, [("M", -6, -9.7), ("C", 2, -9.8, 9, -10.2, 14, -10.6)]),
        shape(head, [("M", -1, -8), ("C", -5, -8.5, -8.6, -7, -9.7, -5)]),
        shape(head, [("M", -10.2, -4.2), ("C", -11.2, -3.6, -12, -2.8, -12.3, -2)]),
        side_stroke(hk, hh, 3.2, 0.1, 0.9, 1, inset=0.4),
        side_stroke(fe, fw, 2.8, 0.1, 0.9, 1, inset=0.4),
        capsule_top(tail, 2.3),
    ]), 0.6, 0.4)
    art.stroke("#C9C4B6", shape(head, [("M", -10.6, -0.2), ("L", -15, -1.2), ("M", -10.6, 0.4), ("L", -15, 1.0), ("M", -10.4, 0.9), ("L", -14.4, 2.6)]), 0.25, 0.55)
    # A narrow eye under a heavy brow, the green eyeshine.
    art.stroke(PANTHER_DETAIL, shape(head, [("M", -9.4, -5.6), ("C", -8, -6.4, -6.4, -6.4, -5.2, -5.6)]), 0.6)
    eyes(art, "#B8D94A", [head(-7.4, -4.4)], 1.4, 0.55)
    return art


# ---- Cactus Cat --------------------------------------------------------------------------------------
# The fearsome critter of the Arizona desert, as William T. Cox set it down in 1910: a cat with thorns for
# hair, longest and stiffest on its ears, a branched tail, and knife-like blades of bone on its forearms. Cox gives
# no size or colour. It's drawn as big and leggy as a bobcat, in the dusty grey-green of the cactus it lives among,
# its thorns in clusters and its tail jointed and forked like a cholla. It's on its way home from the last cactus
# of the night, so its head rolls a little as it goes.

CC_COAT = "#7C8069"
CC_FAR = "#565A4A"
CC_PALE = "#A19F84"
CC_DARK = "#4A4D3E"
CC_THORN = "#DCCFA3"
CC_THORN_FAR = "#9C9477"
CC_BONE = "#E9E3D0"
CC_BONE_FAR = "#A8A492"
CC_BONE_EDGE = "#8C8671"
CC_NOSE = "#6B4640"
CC_EYE = "#E8C24A"


def cactus_cat(phase):
    art = Art()
    stride, duty = 20.0, 0.64
    tau = 2 * math.pi
    rise = 0.6 * math.sin(2 * phase + 0.5)
    body = Frame((49, 66 + rise), 1.0 * math.sin(2 * phase - 0.6))

    def thorn(base, angle, length, width):
        # A thin, straight triangle. The angle is as in ray(): 0 down, 90 forward, -90 back, 180 up.
        tip = ray(base, angle, length)
        return poly([ray(base, angle + 90, width / 2), tip, ray(base, angle - 90, width / 2)])

    def cluster(at, angle, length):
        # Thorns fan out from one spot, as a cactus's spines do, the longest lying back along the coat.
        return "".join(segment(at, ray(at, angle + turn, length * part), 0, 1) for turn, part in ((-118, 0.5), (-58, 0.8), (-8, 1.15), (46, 0.75), (104, 0.5)))

    def edge_thorns(points, count, length, lean, width=1.0):
        # Thorns standing out from an outline, given in order along the top of it from front to back.
        out = []
        for k in range(count):
            at = (k + 0.5) / count * (len(points) - 1)
            i = min(int(at), len(points) - 2)
            (x0, y0), (x1, y1) = points[i], points[i + 1]
            base = (x0 + (x1 - x0) * (at - i), y0 + (y1 - y0) * (at - i))
            along_edge = math.degrees(math.atan2(-(x1 - x0), y1 - y0))
            size = length * (0.8 + 0.3 * math.sin(k * 5.3))
            out.append(thorn(base, along_edge - lean + 9 * math.sin(k * 3.7), size, width))
        return "".join(out)

    def curve(fr, *beziers):
        return [fr(*_bez(*b, k / 10)) for b in beziers for k in range(11)]

    def paw(foot, color):
        x, y = foot
        art.fill(color, path([("M", x - 4.0, y + 2), ("C", x - 4.4, y - 0.8, x - 2, y - 1.8, x + 0.4, y - 1.8), ("C", x + 2.6, y - 1.6, x + 2.8, y + 1, x + 2.4, y + 2), ("Z",)]))

    def fore_leg(ph, near):
        color = CC_COAT if near else CC_FAR
        ahead, lift = foot_cycle(ph, stride, 4.5, duty)
        shoulder = body(-14, 1)
        foot = (shoulder[0] - 1.0 - ahead, GROUND - 2 - lift)
        wrist = (foot[0] + 0.8 + 0.5 * lift, foot[1] - 3.2)
        elbow = reach(shoulder, wrist, 13.0, 13.4, 1)
        art.fill(color, capsule(shoulder, elbow, 5.2, 3.2) + capsule(elbow, wrist, 3.0, 2.0) + capsule(wrist, foot, 2.0, 1.9))
        paw(foot, color)
        # The blade: rooted along the back of the forearm above the paw, curving up and back to its point.
        dx, dy = elbow[0] - wrist[0], elbow[1] - wrist[1]
        arm = Frame(wrist, math.degrees(math.atan2(-dx, -dy)))
        blade = [("M", 0.6, -2.0), ("C", 5.0, -3.0, 8.6, -7.6, 9.4, -15.0), ("C", 6.6, -11.4, 4.4, -9.8, 1.2, -9.2), ("Z",)]
        art.fill(CC_BONE if near else CC_BONE_FAR, shape(arm, blade))
        art.stroke(CC_BONE_EDGE, shape(arm, [("M", 1.6, -4.6), ("C", 5.0, -5.6, 7.4, -9, 8.8, -13.4)]), 0.5, 0.9 if near else 0.5)
        if near:
            art.stroke(CC_THORN, "".join(cluster(p, a, 2.6) for p, a in (
                (ray(elbow, 100, 1.6), 50), (((elbow[0] + wrist[0]) / 2 - 1.2, (elbow[1] + wrist[1]) / 2), 45), (wrist, 50))), 0.45, 0.9)
        return elbow, wrist

    def hind_leg(ph, near):
        color = CC_COAT if near else CC_FAR
        ahead, lift = foot_cycle(ph, stride, 4.5, duty)
        hip = body(15, 0)
        foot = (hip[0] + 2.5 - ahead, GROUND - 2 - lift)
        # The heel comes up as the foot trails behind, and stays up through the swing.
        pitch = -24 - 1.6 * max(0.0, -ahead) - 3.0 * lift
        hock = (foot[0] + 9.5 * math.sin(math.radians(-pitch)), foot[1] - 9.5 * math.cos(math.radians(-pitch)))
        knee = reach(hip, hock, 13.0, 12.0, -1)
        art.fill(color, capsule(hip, knee, 7.6, 4.2) + capsule(knee, hock, 3.8, 2.1) + capsule(hock, foot, 2.0, 1.9))
        paw(foot, color)
        if near:
            art.stroke(CC_THORN, "".join(cluster(p, a, 2.6) for p, a in (
                (ray(knee, 60, 1.0), -20), (((knee[0] + hock[0]) / 2, (knee[1] + hock[1]) / 2), -20), (hock, -35))), 0.45, 0.9)
            art.fill(CC_THORN, edge_thorns([ray(hock, -90, 1.6), ray(knee, -90, 2.4)][::-1], 3, 2.8, 70, 0.8))
        return knee, hock

    fore_leg(phase + math.pi / 2, False)
    hind_leg(phase + math.pi, False)

    # The tail: jointed like a cholla, held up behind, with two branches off it. It sways a beat late.
    sway = math.sin(phase - 0.8)

    def limb_of(start, angle, steps, length, r, bend):
        pts = [start]
        for k in range(steps):
            angle += bend + 2.2 * math.sin(phase - 0.9 - 0.5 * k)
            pts.append(ray(pts[-1], angle, length))
        return pts, angle, r

    trunk = limb_of(body(21, -5), -122 + 4 * sway, 6, 5.8, 2.9, -8)
    low = limb_of(trunk[0][2], -78 + 5 * sway, 3, 5.2, 2.3, -20)
    high = limb_of(trunk[0][3], 112 + 5 * sway, 3, 5.0, 2.2, 18)
    for pts, _, r in (low, high, trunk):
        n = len(pts) - 1
        art.fill(CC_COAT, "".join(capsule(pts[k], pts[k + 1], r - 0.18 * k, r - 0.18 * k - 0.3) for k in range(n)))
        art.stroke(CC_DARK, "".join(segment(ray(pts[k], math.degrees(math.atan2(-(pts[k][0] - pts[k - 1][0]), pts[k][1] - pts[k - 1][1])) + 90, r * 0.6),
                                            ray(pts[k], math.degrees(math.atan2(-(pts[k][0] - pts[k - 1][0]), pts[k][1] - pts[k - 1][1])) - 90, r * 0.6), 0, 1)
                                    for k in range(1, n)), 0.5, 0.6)
        for k in range(n):
            (x0, y0), (x1, y1) = pts[k], pts[k + 1]
            way = math.degrees(math.atan2(-(x1 - x0), y1 - y0))
            mid = ((x0 + x1) / 2, (y0 + y1) / 2)
            for side in (-1, 1):
                art.fill(CC_THORN, thorn(ray(mid, way + 90 * side, r * 0.75), way + 62 * side, 4.0, 0.9)
                         + thorn(ray(pts[k + 1], way + 90 * side, r * 0.6), way + 50 * side, 3.4, 0.8))
        tip_way = math.degrees(math.atan2(-(pts[-1][0] - pts[-2][0]), pts[-1][1] - pts[-2][1]))
        art.fill(CC_THORN, "".join(thorn(pts[-1], tip_way + turn, 5.2, 0.9) for turn in (-26, 0, 26)))

    # The body: a bobcat's, high at the rump, deep at the chest and tucked up at the flank.
    scap = 0.7 + 0.7 * math.cos(phase - math.pi / 2)
    back = curve(body, ((-20, -7), (-17, -10.5 - scap), (-12, -10.6 - scap), (-6, -9.2)), ((-6, -9.2), (2, -8), (10, -11), (17, -10.4)),
                 ((17, -10.4), (22, -9.6), (24.5, -5), (23, 1)))
    belly = [("C", 21, 6, 16, 7, 12, 5), ("C", 6, 3.6, 0, 5, -6, 7.4), ("C", -12, 9.4, -18, 8, -21, 4), ("C", -23, 1, -23, -4, -20, -7), ("Z",)]
    art.fill(CC_THORN, edge_thorns(back, 25, 5.2, 38 + 90 - 58, 1.1))
    art.fill(CC_COAT, "M" + "L".join(f"{f(x)},{f(y)}" for x, y in back) + shape(body, belly))
    art.fill(CC_PALE, shape(body, [("M", 5, 4.2), ("C", 1, 4.6, -3, 6.0, -6, 7.2), ("C", -12, 9.2, -18, 7.8, -20.8, 4), ("C", -16, 5.6, -8, 5.8, 5, 4.2), ("Z",)]), 0.75)

    # The head rolls as it walks: it's had a good deal to drink.
    head = Frame(body(-25 + 0.6 * math.sin(phase), -10 + 0.9 * math.sin(phase + 0.7)), 2 + 5 * math.sin(phase + 0.4))

    def ear(x, y, tilt, color, thorns, size):
        e = Frame(head(x, y), tilt)
        art.fill(thorns, "".join(thorn(e(bx, by), 180 - tilt_by + tilt, length * size, 1.1) for bx, by, tilt_by, length in (
            (-2.2, -3.0, -20, 8.0), (-1.0, -5.4, -9, 10.5), (0.2, -6.4, 2, 12.0), (1.3, -4.6, 14, 10.0), (2.4, -2.2, 27, 7.5))))
        art.fill(color, shape(e, [("M", -3.4, 0.8), ("C", -3, -3, -1.4, -6, 0.2, -7.6), ("C", 2, -5.6, 3.2, -2.6, 3.4, 1.0), ("Z",)]))
        return e

    ear(-4.6, -6.4, 10, CC_FAR, CC_THORN_FAR, 0.9)
    # The neck, with a ruff of thorns.
    art.fill(CC_COAT, poly([head(3, -6.5), body(-12, -10.4 - scap), body(-11, 5), body(-20.5, 5.5), head(-1.5, 6.2)]))
    art.fill(CC_COAT, shape(head, [
        ("M", 5.4, 0), ("C", 5.6, -5.4, 1.6, -8.6, -3.0, -8.4), ("C", -6.4, -8.2, -8.6, -6.2, -9.4, -3.4),
        ("C", -11.0, -2.8, -12.8, -1.8, -13.2, -0.2), ("C", -13.5, 1.4, -12.8, 2.6, -11.8, 3.2), ("C", -10.8, 5.0, -8.4, 5.8, -5.6, 5.9),
        ("C", -1, 6.6, 5, 5.4, 5.4, 0), ("Z",)]))
    art.fill(CC_THORN, "".join(thorn(head(x, y), a, n, 1.0) for x, y, a, n in (
        (-1.0, 5.4, -10, 5.0), (1.4, 5.0, -24, 5.8), (3.6, 3.8, -38, 6.2), (5.0, 1.8, -54, 6.2), (5.2, -0.8, -70, 5.8), (4.4, -3.6, -88, 5.4), (3.0, -5.8, -106, 5.0))))
    near_ear = ear(-0.4, -6.6, -6, CC_COAT, CC_THORN, 1.0)
    art.fill(CC_DARK, shape(near_ear, [("M", -1.8, 0.2), ("C", -1.6, -2.4, -0.8, -4.2, 0.1, -5.4), ("C", 1.0, -4, 1.6, -2, 1.7, 0.2), ("Z",)]), 0.7)
    # The face: a pale muzzle and cheek, the nose, the mouth turned up at its corner, and thorns for whiskers.
    art.fill(CC_PALE, shape(head, [("M", -9.6, -1.6), ("C", -11.6, -1.6, -13.2, -0.4, -13.0, 1.0), ("C", -12.8, 2.6, -11.6, 3.4, -10.8, 4.0),
                                   ("C", -9, 5.4, -6.4, 5.2, -5.8, 3.0), ("C", -5.6, 0.6, -7.4, -1.4, -9.6, -1.6), ("Z",)]), 0.9)
    art.fill(CC_NOSE, shape(head, [("M", -13.4, -0.9), ("L", -11.4, -1.5), ("L", -11.9, 0.5), ("L", -13.3, 0.4), ("Z",)]))
    art.stroke(CC_DARK, shape(head, [("M", -12.6, 0.6), ("C", -12.2, 2.4, -9.6, 3.2, -7.2, 1.2)])
               + shape(head, [("M", -1.8, -7.6), ("C", -2.6, -6.6, -3, -5.8, -3.2, -4.8)]) + shape(head, [("M", -4.2, -7.8), ("C", -4.8, -7, -5.2, -6.4, -5.4, -5.6)])
               + shape(head, [("M", -3.6, -1.2), ("C", -2, 0, 0, 0.4, 1.8, 0.2)]) + shape(head, [("M", -4.2, 1.4), ("C", -2.6, 2.6, -0.8, 3, 1, 2.8)]), 0.6, 0.85)
    art.fill(CC_BONE, poly([head(-11.6, 2.3), head(-11.0, 4.4), head(-10.4, 2.8)]))
    art.stroke(CC_THORN, "".join(segment(head(-9.4, 1.0 + 0.6 * k), head(-3.4 + 0.4 * k, -0.2 + 2.4 * k), 0, 1) for k in range(3)), 0.4, 0.95)

    # Thorn clusters in rows over the coat.
    def coat_cluster(x, y, turn, size=3.0):
        return cluster(body(x, y), turn, size)

    rows = [(-17 + 5.4 * k + 2.7 * (row % 2), -6.6 + 3.9 * row + 1.1 * math.sin(k * 4.1 + 2.3 * row)) for row in range(3) for k in range(8)]
    fur = "".join(coat_cluster(x, y, -66 + 22 * math.sin(k * 2.3), 2.5 + 0.5 * math.sin(k * 1.7)) for k, (x, y) in enumerate(rows) if x < 22)

    fe, fw = fore_leg(phase - math.pi / 2, True)
    hk, hh = hind_leg(phase, True)
    art.stroke(CC_DARK, shape(body, [("M", 8.5, -5), ("C", 6.4, 0, 7, 5, 10, 8.4)]) + shape(body, [("M", -9.6, -5), ("C", -7.8, -1, -8.2, 3, -10, 6)]), 0.7, 0.55)
    art.stroke(CC_THORN, fur, 0.5, 0.9)
    art.stroke(CC_BONE, "".join([
        "M" + "L".join(f"{f(x)},{f(y)}" for x, y in back[2:24]),
        shape(head, [("M", -4.6, -8.1), ("C", -7, -7.4, -8.6, -5.6, -9.3, -3.6)]),
        side_stroke(hk, hh, 2.9, 0.1, 0.8, -1, inset=0.7),
        side_stroke(fe, fw, 2.5, 0.1, 0.8, -1, inset=0.7),
    ]), 0.6, 0.45)
    # A heavy-lidded eye.
    eyes(art, CC_EYE, [head(-7.2, -3.0)], 1.9, 0.95)
    art.fill(CC_DARK, circle(head(-7.4, -2.9), 0.4))
    art.stroke(CC_DARK, shape(head, [("M", -8.9, -3.5), ("C", -8, -4.4, -6.6, -4.4, -5.4, -3.3)]), 0.7)
    return art


# ---- Northfield Pigman -------------------------------------------------------------------------------
# Vermont's half-man, half-pig, as the 1971 reports have it: a naked man's body of ordinary height, covered
# in thin white hair, with a boar's face, beady eyes and hands that are neither a man's nor a pig's, ending in
# long claws. The prints were cloven, so a man's legs come down to trotters. The skin shows pink where the hair
# is thin: the face, the hands, the paunch and the shins. A hunched, heavy shamble with the head pushed forward.

PIG_HAIR = "#C6BEB1"
PIG_HAIR_FAR = "#948B81"
PIG_LOCK = "#E4DED2"
PIG_SKIN = "#BD9488"
PIG_SKIN_FAR = "#8C6F67"
PIG_DETAIL = "#7B6158"
PIG_MOON = "#F3EEE3"
PIG_HOOF = "#352C28"
PIG_CLAW = "#4A3F38"
PIG_TUSK = "#E6DDC6"


def northfield_pigman(phase):
    thigh, shin = 21.0, 20.5
    stride, lift, duty = 32.0, 5.5, 0.6
    hip = (54.0, 55.0 - 0.9 * math.cos(2 * phase))

    def leg(ph):
        fx, up = foot_cycle(ph, stride, lift, duty)
        swing = up / lift
        trail = max(0.0, -fx) / (stride / 2)
        sole = (hip[0] - 1.0 - fx, GROUND - up)
        hoof = Frame(sole, 34 * swing)
        ankle = hoof(1.0 + 0.6 * trail, -4.6)
        return reach(hip, ankle, thigh, shin, bend=-1), ankle, hoof

    near_leg, far_leg = leg(phase), leg(phase + math.pi)

    rock = 1.4 * math.sin(2 * phase)
    torso = Frame(hip, 15 + rock)
    shoulder = torso(0.5, -24)
    nod = 2.4 * math.sin(2 * phase + 0.8)
    head = Frame(torso(-8.5, -29.5), 10 + nod)

    def arm(ph):
        s = math.cos(ph)
        fwd = max(0.0, s)
        upper = 2 + 19 * s
        elbow = ray(shoulder, upper, 15.5)
        lower = upper + 13 + 15 * fwd
        wrist = ray(elbow, lower, 14.5)
        palm = lower + 6 + 8 * fwd
        return elbow, wrist, ray(wrist, palm, 4.0), palm

    # Each arm swings with the opposite leg.
    near_arm, far_arm = arm(phase + math.pi), arm(phase)
    art = Art()

    def locks(p, q, r1, r2, count, side, length, t0=0.15, t1=0.9):
        """Thin, pointed wisps off one edge of a tapered limb p→q, rooted inside its edge."""
        dx, dy = q[0] - p[0], q[1] - p[1]
        n = math.hypot(dx, dy) or 1e-6
        ux, uy = dx / n, dy / n
        nx, ny = uy * side, -ux * side
        out = ""
        for i in range(count):
            t = t0 + (t1 - t0) * i / max(1, count - 1)
            r = r1 + (r2 - r1) * t - 1.2
            bx, by = p[0] + dx * t + nx * r, p[1] + dy * t + ny * r
            ln = length * (0.75 + 0.35 * ((i * 5) % 3) / 2) + 1.2
            tx, ty = ux * 0.8 + nx * 0.7, uy * 0.8 + ny * 0.7 + 0.35 + 0.08 * math.sin(phase + i)
            m = math.hypot(tx, ty) or 1e-6
            out += poly([(bx - ux * 0.9, by - uy * 0.9), (bx + tx / m * ln, by + ty / m * ln), (bx + ux * 0.9, by + uy * 0.9)])
        return out

    def cuff(at, p, q, r, length):
        """A ragged edge of hair across a limb p→q at a point on it, where the coat gives out over bare skin."""
        way = math.degrees(math.atan2(-(q[0] - p[0]), q[1] - p[1]))
        out = ""
        for i, s in enumerate((-0.75, -0.28, 0.22, 0.7)):
            base = ray(at, way + 90, r * s)
            tip = ray(base, way + 10 * s, length + 1.6 * ((i * 3) % 4) / 3)
            out += poly([ray(base, way + 90, r * 0.36), tip, ray(base, way - 90, r * 0.36)])
        return out

    def leg_parts(l, near):
        knee, ankle, hoof = l
        hair, skin = (PIG_HAIR, PIG_SKIN) if near else (PIG_HAIR_FAR, PIG_SKIN_FAR)
        calf = (knee[0] + (ankle[0] - knee[0]) * 0.34 + 1.3, knee[1] + (ankle[1] - knee[1]) * 0.34)
        # The shin's bare skin first, with the hair thinning out over it below the knee.
        art.fill(skin, capsule(knee, ankle, 4.0, 2.3) + capsule(calf, ankle, 4.0, 2.2) + capsule(ankle, hoof(0.1, -2.6), 2.3, 2.5))
        art.fill(hair, capsule(hip, knee, 7.6, 4.8) + capsule(knee, calf, 4.6, 4.2))
        art.fill(hair, locks(hip, knee, 7.6, 4.8, 5, 1, 2.2, 0.3, 0.95) + locks(knee, ankle, 4.6, 2.4, 5, 1, 2.0, 0.1, 0.8)
                 + locks(knee, ankle, 4.2, 2.4, 3, -1, 1.4, 0.15, 0.55) + cuff(calf, knee, ankle, 3.9, 6.0))
        # A trotter: two toes with a cleft between them, and a dewclaw up behind.
        art.fill(PIG_HOOF, shape(hoof, [("M", 2.9, 0), ("L", -3.4, 0), ("C", -3.2, -1.8, -2.6, -3, -1.9, -3.7), ("L", 2.3, -3.7), ("Z",)]))
        art.fill(PIG_HOOF, shape(hoof, [("M", 2.0, -4.4), ("L", 4.0, -2.5), ("L", 2.2, -3.0), ("Z",)]))
        art.stroke(skin, shape(hoof, [("M", -0.6, -3.1), ("L", -1.1, 0)]), 0.6)
        if near:
            art.stroke(PIG_MOON, side_stroke(hip, knee, 5.2, 0.45, 0.9, -1), 0.7, 0.4)

    def arm_parts(a, near):
        elbow, wrist, hand, palm = a
        hair, skin = (PIG_HAIR, PIG_SKIN) if near else (PIG_HAIR_FAR, PIG_SKIN_FAR)
        fingers = claws = ""
        for d in (-26, -4, 18):
            knuckle = ray(ray(hand, palm + d, 0.8), palm + d, 2.4)
            tip = ray(knuckle, palm + d + 22, 1.8)
            fingers += capsule(hand, knuckle, 1.2, 1.0) + capsule(knuckle, tip, 1.0, 0.8)
            base = palm + d + 34
            claws += poly([ray(tip, base - 90, 0.75), ray(tip, base + 8, 4.4), ray(tip, base + 90, 0.75)])
        if near:
            # A dark rim, so the arm stands out where it crosses the body.
            art.stroke(PIG_DETAIL, side_stroke(shoulder, elbow, 4.4, 0.45, 1, 1, inset=0), 0.9, 0.45)
            art.stroke(PIG_DETAIL, capsule(elbow, wrist, 3.9, 2.6) + capsule(wrist, hand, 2.5, 2.4) + fingers, 0.9, 0.45)
        art.fill(PIG_CLAW, claws)
        art.fill(skin, capsule(wrist, hand, 2.5, 2.4) + fingers)
        art.fill(hair, capsule(shoulder, elbow, 5.4, 4.0) + capsule(elbow, wrist, 3.9, 2.6))
        art.fill(hair, locks(shoulder, elbow, 5.4, 4.0, 4, 1, 2.0, 0.35, 0.95) + locks(elbow, wrist, 3.9, 2.6, 5, 1, 2.2, 0.1, 1.0)
                 + cuff(wrist, elbow, wrist, 2.4, 4.0))
        if near:
            art.stroke(PIG_LOCK, tufts(shoulder, elbow, 2.6, 3, side=1, length=2.4) + tufts(elbow, wrist, 1.6, 3, side=1, length=2.2), 0.5, 0.8)
            art.stroke(PIG_MOON, side_stroke(shoulder, elbow, 4.4, 0.3, 0.9, -1), 0.7, 0.4)

    arm_parts(far_arm, False)
    leg_parts(far_leg, False)

    # The trunk: a man's, round-shouldered, with a paunch hanging over the hips.
    art.fill(PIG_HAIR, shape(torso, [
        ("M", 7.2, 3), ("C", 9.4, -3, 8.2, -8, 9.2, -14), ("C", 10.4, -21, 9.6, -28, 4, -31.5),
        ("C", 0, -34, -6, -33, -9, -29), ("C", -12, -24.5, -11.4, -20, -10.8, -17),
        ("C", -13.6, -12, -14, -5.5, -10.4, -1.4), ("C", -8, 1.6, -6.4, 3.4, -4.4, 5), ("Z",),
    ]))
    # Pink skin showing through down the paunch.
    art.fill(PIG_SKIN, shape(torso, [
        ("M", -10.6, -15), ("C", -13.2, -11, -13.4, -5.6, -10.2, -2), ("C", -7.6, -2.6, -6.4, -6, -7, -9.6), ("C", -7.4, -12.4, -8.8, -14.4, -10.6, -15), ("Z",),
    ]), 0.75)
    # Bristles standing along the spine, longest over the shoulders, and wisps under the chest and the paunch.
    ridge = ""
    for i, (x, y) in enumerate(((1.0, -32.6), (3.6, -31.4), (6.2, -29.6), (8.0, -27.0), (9.1, -24.0), (9.5, -20.6), (9.2, -17.2), (8.8, -13.8), (8.4, -10.4), (8.5, -7.0))):
        ln = 4.2 - 0.26 * i + 0.5 * ((i * 7) % 3)
        ridge += poly([torso(x - 1.6, y - 0.9), torso(x + 0.62 * ln, y - 0.5 * ln + 0.35 * i + 0.25 * math.sin(phase + i)), torso(x - 1.0, y + 1.5)])
    for x, y in ((-10.6, -21.5), (-10.4, -18.6), (-9.0, -1.6), (-7.0, 1.0)):
        ridge += poly([torso(x + 1.2, y - 1.0), torso(x - 1.5, y + 2.2), torso(x + 1.5, y + 1.0)])
    art.fill(PIG_HAIR, ridge)

    # The far ear, then a thick neck and a boar's head: a steep brow, a dished face, and a long snout cut off flat.
    art.fill(PIG_SKIN_FAR, shape(head, [("M", -5.4, -7.4), ("C", -7.6, -11, -9.4, -13, -11.4, -13.6), ("C", -11.2, -10.2, -9.8, -7.4, -7.4, -5.6), ("Z",)]))
    art.fill(PIG_HAIR, poly([torso(5.5, -31), head(4.2, -6.4), head(-2.4, 6.6), torso(-11, -23.5)]))
    art.fill(PIG_SKIN, shape(head, [
        ("M", 5.4, -1), ("C", 5.2, -6.6, 1.8, -9.8, -2.8, -9.4), ("C", -6.6, -9, -8.8, -6.8, -10.2, -4.2),
        ("C", -11.6, -2.6, -14.2, -2.4, -17.2, -2.8), ("L", -18.6, -3.4), ("C", -20, -1.8, -20, 1.8, -18.8, 3.4),
        ("L", -16.8, 3.2), ("C", -14.6, 4.6, -11.2, 6.2, -7.4, 7.4), ("C", -2.4, 8.8, 4.4, 6.6, 5.4, -1), ("Z",),
    ]))
    # White hair over the crown and down the jowl, leaving the face bare.
    art.fill(PIG_HAIR, shape(head, [
        ("M", 5.8, -1), ("C", 5.6, -7, 1.8, -10.4, -3, -9.8), ("L", -6.4, -8.4), ("L", -3.8, -7.2), ("L", -4.6, -5.0), ("L", -1.6, -4.6), ("L", -2.6, -1.4),
        ("L", -0.4, 0), ("L", -2.8, 2.8), ("L", -1.4, 3.6), ("L", -5.8, 7.2), ("C", -1, 9.2, 5.2, 6.8, 5.8, -1), ("Z",),
    ]))
    for x, y in ((-6.6, 7.0), (-4.0, 7.8), (-1.2, 7.8)):
        art.fill(PIG_HAIR, poly([head(x - 1.1, y - 1.0), head(x + 0.8, y + 3.2), head(x + 1.3, y - 0.8)]))
    # The snout's flat disc, its nostril, the mouth, and a short tusk turned up over the lip.
    art.fill(PIG_DETAIL, shape(head, [("M", -18.4, -3.6), ("C", -20.4, -2, -20.4, 2, -18.8, 3.6), ("C", -17.6, 2, -17.4, -2, -18.4, -3.6), ("Z",)]), 0.55)
    art.fill(PIG_HOOF, circle(head(-19.1, -0.5), 0.75), 0.9)
    art.stroke(PIG_DETAIL, "".join([
        shape(head, [("M", -16.8, 3.0), ("C", -13.6, 2.6, -10.8, 3.8, -7.4, 2.6)]),
        shape(head, [("M", -16.0, -2.2), ("C", -15.4, -1.2, -15.4, -0.2, -15.8, 0.6)]),
        shape(head, [("M", -13.6, -2.2), ("C", -13.0, -1.2, -13.0, -0.4, -13.4, 0.4)]),
    ]), 0.6, 0.85)
    art.fill(PIG_TUSK, shape(head, [("M", -13.4, 3.4), ("C", -14.2, 2, -14.4, 0.8, -14.0, -0.8), ("C", -12.8, 0.4, -12, 1.8, -11.8, 3.5), ("Z",)]))
    # The near ear: big and pointed, tipped forward over the brow, and flicking as it walks.
    ear = Frame(head(-1.4, -7.4), 10 + 1.5 * nod)
    art.fill(PIG_SKIN, shape(ear, [("M", 2.8, 0.6), ("C", 3.2, -4, 1, -7.6, -4.6, -9.8), ("C", -5.6, -5.6, -4.8, -1.8, -2.4, 1.2), ("Z",)]))
    art.fill(PIG_DETAIL, shape(ear, [("M", 1.0, -0.4), ("C", 1, -3.6, -0.6, -6.2, -3.8, -8), ("C", -4.2, -5, -3.4, -2, -1.6, 0.2), ("Z",)]), 0.55)

    art.stroke(PIG_LOCK, "".join(
        shape(torso, [("M", x, y), ("L", x + 1.0, y + 3.0)])
        for x, y in ((-5, -27), (4.6, -27), (6.2, -22), (-7.6, -22), (5.8, -16), (-4.6, -16), (2.6, -10), (6.2, -9), (-2.8, -7), (3.8, -3), (-5, -2))
    ), 0.6, 0.85)
    art.stroke(PIG_MOON, "".join([
        shape(head, [("M", -4.6, -8.9), ("C", -7.4, -8, -9, -6.4, -10.2, -4.2), ("C", -11.6, -2.6, -14.2, -2.4, -17.2, -2.8)]),
        shape(ear, [("M", -2.6, 0.4), ("C", -4.6, -2.4, -5.2, -5.6, -4.5, -9)]),
        shape(torso, [("M", -12.6, -11), ("C", -13.4, -7, -12.4, -3.6, -10.2, -1.4)]),
    ]), 0.7, 0.55)
    # A small, beady eye under a heavy brow.
    art.stroke(PIG_DETAIL, shape(head, [("M", -9.6, -4.8), ("L", -6.0, -5.2)]), 0.9)
    eyes(art, "#E8A850", [head(-7.9, -3.5)], 1.6, 0.65)

    leg_parts(near_leg, True)
    arm_parts(near_arm, True)
    return art


# ---- Dogman -------------------------------------------------------------------------------------
# A wolf's head on a man's body, seven feet tall. It walks upright with a forward stoop on a dog's
# hind legs: the thigh forward to the knee, the shin back to a high heel, then a long foot down to the
# toes, so the leg seems to bend backwards. A deep chest and hunched shoulders over a narrow waist,
# long clawed arms, a ragged ruff at the neck, and a long wolf's muzzle with the lips off the teeth.
# Coarse grey-brown hair, paler at the throat and muzzle, and amber eyeshine.

DOG_COAT = "#57524B"
DOG_FAR = "#3C3833"
DOG_DETAIL = "#6E685F"
DOG_PALE = "#7A7368"
DOG_MOON = "#D8D3C8"
DOG_CLAW = "#2A2622"


@coat(DOG_COAT, DOG_FAR, DOG_DETAIL)
def dogman(phase):
    thigh, shin, foot = 20.0, 19.5, 14.0
    stride, lift, duty = 36.0, 6.0, 0.6
    hip = (52.0, 50.0 - 1.0 * math.cos(2 * phase))

    def leg(ph):
        fx, up = foot_cycle(ph, stride, lift, duty)
        swing = up / lift
        # The toes: flat on the ground in stance, curling toe-down as the foot lifts.
        toe = (hip[0] - fx - 4.0, GROUND - up)
        paw = Frame(toe, 30 * swing)
        ball = paw(0, -2.2)
        # The long foot leans back from the toes to the heel, more as it trails and lifts.
        trail = max(0.0, -fx) / (stride / 2)
        tilt = math.radians(16 + 16 * trail + 30 * swing)
        heel = (ball[0] + math.sin(tilt) * foot, ball[1] - math.cos(tilt) * foot)
        knee = reach(hip, heel, thigh, shin, bend=-1)
        return knee, heel, ball, paw

    near_leg, far_leg = leg(phase), leg(phase + math.pi)

    rock = 1.5 * math.sin(2 * phase)
    torso = Frame(hip, 22 + rock)
    shoulder = torso(-1, -23)
    neck = torso(-6, -28)
    nod = 2.5 * math.sin(2 * phase + 0.8)
    head_angle = 2 + nod
    head = Frame(neck, head_angle)

    def arm(ph):
        s = math.cos(ph)
        fwd = max(0.0, s)
        upper = 2 + 24 * s
        elbow = ray(shoulder, upper, 18)
        lower = upper + 10 + 22 * fwd
        wrist = ray(elbow, lower, 17)
        hand = ray(wrist, lower + 8 + 10 * fwd, 5.0)
        return elbow, wrist, hand

    # Each arm swings with the opposite leg.
    near_arm, far_arm = arm(phase + math.pi), arm(phase)
    art = Art()

    def shag(p, q, r1, r2, count, side, length, t0=0.2, t1=0.85, sway=0.0):
        """Locks of coarse hair off one edge of a tapered limb p→q, rooted well inside its edge."""
        dx, dy = q[0] - p[0], q[1] - p[1]
        n = math.hypot(dx, dy) or 1e-6
        ux, uy = dx / n, dy / n
        nx, ny = uy * side, -ux * side
        out = ""
        for i in range(count):
            t = t0 + (t1 - t0) * i / max(1, count - 1)
            r = r1 + (r2 - r1) * t - 1.4
            bx, by = p[0] + dx * t + nx * r, p[1] + dy * t + ny * r
            ln = length * (0.8 + 0.3 * ((i * 5) % 3) / 2)
            tx, ty = ux * 0.9 + nx * 0.6, uy * 0.9 + ny * 0.6 + 0.3 + sway * math.sin(phase + i)
            m = math.hypot(tx, ty) or 1e-6
            tip = (bx + tx / m * (ln + 1.4), by + ty / m * (ln + 1.4))
            out += poly([(bx - ux * 1.3, by - uy * 1.3), tip, (bx + ux * 1.3, by + uy * 1.3)])
        return out

    def leg_parts(l, color, near):
        knee, heel, ball, paw = l
        art.fill(color, capsule(hip, knee, 7.0, 4.8) + capsule(knee, heel, 4.4, 2.2) + capsule(heel, ball, 2.1, 2.0))
        art.fill(color, shape(paw, [("M", 2.4, 0), ("L", -4.6, 0), ("C", -5.4, -0.4, -5.2, -2.4, -3.6, -2.8),
                                    ("C", -1.5, -3.4, 1.2, -3.4, 2.4, -2.2), ("Z",)]))
        art.stroke(DOG_CLAW, "".join(shape(paw, [("M", -4.2 + d, -0.8), ("L", -5.8 + d, 0)]) for d in (0, 1.3)), 0.6)
        # Coarse hair off the back of the thigh and the calf.
        art.fill(color, shag(hip, knee, 7.0, 4.8, 4, 1, 2.4, 0.3, 0.9) + shag(knee, heel, 4.4, 2.2, 3, 1, 1.8, 0.1, 0.6))
        if near:
            art.stroke(DOG_MOON, side_stroke(heel, ball, 2.1, 0.15, 0.85, 1, inset=0.4), 0.6, 0.35)

    def arm_parts(a, color, near):
        e, w, hd = a
        art.fill(color, capsule(shoulder, e, 5.0, 3.6) + capsule(e, w, 3.4, 2.4) + capsule(w, hd, 2.6, 2.0))
        art.fill(color, shag(shoulder, e, 5.0, 3.6, 3, -1, 2.0, 0.35, 0.9) + shag(e, w, 3.4, 2.4, 3, -1, 1.8, 0.15, 0.7))
        d = math.degrees(math.atan2(-(hd[0] - w[0]), hd[1] - w[1]))
        claws = "".join(poly([ray(hd, d + s - 25, 1.0), ray(ray(hd, d + s, 1.4), d + s + 12, 3.6), ray(hd, d + s + 25, 1.0)])
                        for s in (-22, 0, 22))
        art.fill(DOG_CLAW, claws, 0.9)
        if near:
            art.stroke(DOG_MOON, side_stroke(shoulder, e, 5.0, 0.35, 0.7, 1, inset=0.9), 0.5, 0.15)

    arm_parts(far_arm, DOG_FAR, False)
    leg_parts(far_leg, DOG_FAR, False)

    # The torso: a deep chest and a hump of shoulder over a narrow, tucked waist.
    body = shape(torso, [
        ("M", 6.5, 3), ("C", 8, -3, 6, -8, 7, -12), ("C", 9.5, -18, 11, -25, 7, -30),
        ("C", 3, -34, -3, -33.5, -7, -30), ("C", -11.5, -26, -13, -19, -10.5, -13),
        ("C", -8.5, -9, -5.5, -7, -5.5, -3), ("C", -6, 0, -6, 2, -5, 4), ("Z",),
    ])
    neck_fill = poly([torso(-2, -33), head(3.5, -6.5), head(4.5, 2.5), torso(-10, -25)])
    # The skull: a domed crown, a stop at the brow, and a long, deep muzzle.
    skull = shape(head, [
        ("M", 5, -3), ("C", 5, -8.5, 1, -10.5, -3, -9.8), ("C", -5.5, -9.4, -7, -8, -8.5, -6.6),
        ("C", -12, -5.6, -16, -4.6, -19.5, -3.4), ("C", -21, -2.9, -21.4, -1.2, -20.4, -0.4),
        ("L", -9, 0.4), ("C", -5, 0.8, 0, 3, 5, 1.5), ("Z",),
    ])
    # The lower jaw hangs a little open, opening and closing as it breathes.
    gape = 4 + 1.5 * math.sin(2 * phase + 1)
    jaw = Frame(head(-4, 0.8), head_angle + gape)
    lower = shape(jaw, [("M", 3, -0.4), ("L", -15, -0.2), ("C", -16.2, 0, -16, 1.6, -14.8, 1.8),
                        ("C", -9, 2.8, -2, 3.6, 4, 2.4), ("Z",)])
    # Broad, upright ears, set high and back on the crown.
    ears = shape(head, [("M", -3.4, -9.2), ("L", -1.6, -17.5), ("L", 2.4, -8.6), ("Z",),
                        ("M", 0.6, -9.6), ("L", 3.6, -16.8), ("L", 5, -6.2), ("Z",)])
    art.fill(DOG_FAR, shape(head, [("M", 0.6, -9.6), ("L", 3.6, -16.8), ("L", 5, -6.2), ("Z",)]))
    art.fill(INK, body + neck_fill + skull + lower + ears[:ears.index("M", 1)])

    # A ragged ruff standing off the nape and over the shoulders, and hanging down the throat.
    ruff = ""
    for i in range(6):
        t = i / 5
        b = torso(-3 + 10 * t, -33 + 7 * t)
        ruff += poly([(b[0] - 1.6, b[1] + 0.8), (b[0] + 2.4 + 0.4 * math.sin(phase + i), b[1] - 2.2 + 0.5 * t), (b[0] + 1.8, b[1] + 1.8)])
    for i in range(4):
        t = i / 3
        a, c = head(4.2, 2.2), torso(-10, -25)
        b = (a[0] * (1 - t) + c[0] * t, a[1] * (1 - t) + c[1] * t)
        # Each lock starts inside the neck's front edge and hangs just past it.
        ruff += poly([(b[0] + 2.4, b[1] - 1.2), (b[0] - 0.9, b[1] + 2.4), (b[0] + 1.4, b[1] + 1.6)])
    # Ragged hair down the back and hanging off the chest and belly, rooted inside the outline.
    back = [(8.4, -27.5), (9.8, -24.5), (10.5, -21.5), (10.3, -18.5), (9.5, -15.5), (8.2, -12.5), (7.2, -9), (7.0, -5.5)]
    for i, (x, y) in enumerate(back):
        ln = 2.6 + 1.2 * ((i * 7) % 4) / 3
        ruff += poly([torso(x - 1.4, y - 1.6), torso(x + 1.1 + 0.3 * math.sin(phase + i), y + ln), torso(x - 1.2, y + 1.4)])
    belly = [(-10.2, -16), (-9, -12.5), (-6.6, -9), (-5.4, -5.5)]
    for i, (x, y) in enumerate(belly):
        ruff += poly([torso(x + 1.4, y - 1.4), torso(x - 1.8 - 0.4 * (i % 2), y + 2.0), torso(x + 1.6, y + 1.2)])
    art.fill(INK, ruff)
    # Paler hair along the muzzle and under the throat.
    art.fill(DOG_PALE, shape(head, [("M", -8, -0.2), ("L", -19.5, -0.8), ("C", -15, -2, -11, -2.2, -8, -1.6), ("Z",)]), 0.6)
    art.fill(DOG_CLAW, circle(head(-20.3, -2.4), 1.1))
    # Teeth bared on the lip lines, upper and lower interlocking, with long fangs at the front.
    teeth = "".join(poly([head(x - 0.5, 0.1), head(x, 1.6 + (0.9 if k == 0 else 0)), head(x + 0.5, 0.1)])
                    for k, x in enumerate((-18.4, -16.6, -14.8, -13, -11.2)))
    teeth += "".join(poly([jaw(x - 0.5, -0.1), jaw(x, -1.5 - (0.8 if k == 0 else 0)), jaw(x + 0.5, -0.1)])
                     for k, x in enumerate((-13.6, -11.8, -10, -8.2)))
    art.fill("#D9D2BF", teeth, 0.9)
    art.stroke(DETAIL, "".join([
        shape(torso, [("M", -9, -12), ("C", -6.5, -9.5, -3.5, -10, -1, -12)]),
        shape(head, [("M", -3.5, -8.2), ("C", -1.5, -6.5, 0.5, -6, 2.5, -6.5)]),
    ]), 0.7, 0.9)
    art.stroke(MOON, "".join([
        shape(head, [("M", -3, -9.8), ("C", -5.5, -9.4, -7, -8, -8.5, -6.6), ("C", -12, -5.6, -16, -4.6, -19.5, -3.4)]),
        shape(head, [("M", -3, -9.6), ("L", -1.7, -16.5)]),
        shape(torso, [("M", -7.5, -29.5), ("C", -11.5, -26, -12.8, -19, -10.5, -13.5)]),
    ]), 0.7, 0.45)

    leg_parts(near_leg, INK, True)
    arm_parts(near_arm, INK, True)
    # A narrow eye under a heavy brow, with the amber eyeshine.
    art.stroke(DETAIL, shape(head, [("M", -10, -6.4), ("C", -8.5, -7.6, -6.5, -7.6, -5.2, -6.6)]), 0.8)
    eyes(art, "#F0A030", [head(-7.8, -5.4)], 2.0, 0.8)
    return art


# ---- Rougarou -----------------------------------------------------------------------------------
# The Cajun loup-garou: a big, muscular man with a wolf's head and red eyes. Unlike Dogman it walks
# upright on a man's legs, heel to toe, and keeps what's left of the man about it: ragged trousers
# torn off below the knee. Bare, hairy shins and clawed toes below them, a broad bare chest over a
# narrow waist, a shorter, heavier muzzle than Dogman's, and a long, shaggy mane down the nape and
# over the shoulders. Dark, red-brown hair, and red eyeshine.

ROUG_COAT = "#4A3A31"
ROUG_FAR = "#33281F"
ROUG_DETAIL = "#67523F"
ROUG_PALE = "#7C6A58"
ROUG_MOON = "#D2C8B8"
ROUG_CLAW = "#231D19"
ROUG_CLOTH = "#434C57"
ROUG_CLOTH_FAR = "#2E343C"
ROUG_SEAM = "#5F6976"
ROUG_ROPE = "#7E6E52"
ROUG_MANE = "#2B211B"


@coat(ROUG_COAT, ROUG_FAR, ROUG_DETAIL)
def rougarou(phase):
    thigh, shin = 21.0, 20.0
    near_leg = biped_leg((0, 0), phase, thigh, shin, 22, 12, 44, lean=3)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 22, 12, 44, lean=3)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 3.5, 9.0, 4.2)
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (50.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    # Upright, with only a little lean, the shoulders rolling with each step.
    rock = 1.2 * math.sin(2 * phase)
    torso = Frame(hip, 6 + rock)
    shoulder = torso(-1, -25)
    neck = torso(-4.5, -30)
    nod = 2.0 * math.sin(2 * phase + 0.8)
    head_angle = 4 + nod
    head = Frame(neck, head_angle)

    def arm(ph):
        # ph -π/2 is the arm furthest forward, when the elbow bends most.
        fwd = max(0.0, -math.sin(ph))
        upper = -2 - 22 * math.sin(ph)
        elbow = ray(shoulder, upper, 15.5)
        lower = upper + 6 + 22 * fwd
        wrist = ray(elbow, lower, 14.5)
        hand = ray(wrist, lower + 6 + 10 * fwd, 5.0)
        return elbow, wrist, hand

    near_arm, far_arm = arm(phase + math.pi), arm(phase)
    art = Art()

    def tatters(k, a, r, t_end, cloth):
        """Trousers from the knee down to a ragged hem partway down the shin k→a."""
        dx, dy = a[0] - k[0], a[1] - k[1]
        n = math.hypot(dx, dy) or 1e-6
        ux, uy = dx / n, dy / n
        nx, ny = uy, -ux
        m = (k[0] + dx * t_end, k[1] + dy * t_end)
        pts = [(k[0] + nx * r, k[1] + ny * r), (m[0] + nx * r, m[1] + ny * r)]
        # A jagged hem across the bottom, torn longer at the back and front than in the middle.
        jags = (3.2, 0.6, 2.2, 0.2, 2.8, 0.8, 3.6)
        for i, j in enumerate(jags):
            s = 1 - 2 * (i + 0.5) / len(jags)
            pts.append((m[0] + nx * r * s + ux * j, m[1] + ny * r * s + uy * j))
        pts += [(m[0] - nx * r, m[1] - ny * r), (k[0] - nx * r, k[1] - ny * r)]
        art.fill(cloth, poly(pts))

    def trouser_edge(h, k, a, side, inset, t0, t1):
        """
        One line down an edge of the trouser leg, hip to ragged hem, following its taper and rounding
        the corner at the knee. The thigh runs t 0..1 and the cloth below the knee 1..2.
        """
        def normal(p, q):
            dx, dy = q[0] - p[0], q[1] - p[1]
            n = math.hypot(dx, dy) or 1e-6
            return dy / n * side, -dx / n * side

        def at(p, q, r1, r2, t):
            nx, ny = normal(p, q)
            r = r1 + (r2 - r1) * t - inset
            return (p[0] + (q[0] - p[0]) * t + nx * r, p[1] + (q[1] - p[1]) * t + ny * r)

        def point(t):
            return at(h, k, 8.6, 6.0, t) if t <= 1 else at(k, a, 6.0, 6.0, (t - 1) * 0.42)

        above = [t0 + (0.85 - t0) * i / 6 for i in range(7)]
        below = [1.25 + (t1 - 1.25) * i / 4 for i in range(5)]
        (n1x, n1y), (n2x, n2y) = normal(h, k), normal(k, a)
        m = math.hypot(n1x + n2x, n1y + n2y) or 1e-6
        r = 6.0 - inset
        bend = (k[0] + (n1x + n2x) / m * r, k[1] + (n1y + n2y) / m * r)
        out = "M" + "L".join(f"{f(x)},{f(y)}" for x, y in map(point, above))
        out += f"Q{f(bend[0])},{f(bend[1])} {f(point(1.25)[0])},{f(point(1.25)[1])}"
        return out + "".join(f"L{f(x)},{f(y)}" for x, y in map(point, below[1:]))

    def leg_parts(leg, foot, color, cloth, near):
        _, knee, _, ankle, roll = leg
        h, k, a = place((0, 0)), place(knee), place(ankle)
        # The bare shin and foot, hairy down the back of the calf.
        art.fill(color, capsule(k, a, 4.6, 3.2) + foot_path([place(p) for p in foot]))
        art.fill(color, fringe(k, a, 4.6, 3, side=1, length=2.0, t0=0.5, t1=0.9))
        # Claws curling off the toes.
        toe = place(foot[2])
        fr = Frame(toe, 0 if toe[1] > GROUND - 0.3 else roll)  # They lie flat while the toes are down.
        art.fill(ROUG_CLAW, "".join(poly([fr(0.2 + d, -1.4), fr(-2.8 + d, 0.1), fr(0.6 + d, 0)]) for d in (0, 1.8)), 0.9)
        # The trousers over thigh and knee, torn off below it.
        art.fill(cloth, capsule(h, k, 8.6, 6.0))
        tatters(k, a, 6.0, 0.42, cloth)
        art.stroke(ROUG_SEAM, trouser_edge(h, k, a, 1, 1.6, 0.15, 1.85), 0.5, 0.6)
        if near:
            art.stroke(ROUG_MOON, trouser_edge(h, k, a, -1, 0.7, 0.25, 1.8), 0.6, 0.3)
            art.stroke(ROUG_MOON, side_stroke(k, a, 4.6, 0.5, 0.9, -1, inset=0.4), 0.6, 0.4)

    def arm_parts(a, color, near):
        e, w, hd = a
        art.fill(color, capsule(shoulder, e, 5.6, 4.2) + capsule(e, w, 4.2, 2.8) + capsule(w, hd, 2.8, 2.2))
        art.fill(color, fringe(e, w, 4.2, 3, side=1, length=2.2, t0=0.1, t1=0.7))
        d = math.degrees(math.atan2(-(hd[0] - w[0]), hd[1] - w[1]))
        claws = "".join(poly([ray(hd, d + s - 25, 1.0), ray(ray(hd, d + s, 1.4), d + s + 14, 3.2), ray(hd, d + s + 25, 1.0)])
                        for s in (-22, 0, 22))
        art.fill(ROUG_CLAW, claws, 0.9)
        if near:
            art.stroke(ROUG_MOON, side_stroke(shoulder, e, 5.6, 0.2, 0.8, -1, inset=0.8), 0.6, 0.35)
            art.stroke(ROUG_MOON, side_stroke(e, w, 4.2, 0.1, 0.6, -1, inset=0.6), 0.5, 0.3)

    arm_parts(far_arm, FAR, False)
    leg_parts(far_leg, feet[1], FAR, ROUG_CLOTH_FAR, False)

    # A broad, bare chest and a hump of shoulder over a narrow waist.
    body = shape(torso, [
        ("M", 7.5, 5), ("C", 8.5, -2, 7, -8, 8.5, -14), ("C", 10.5, -20, 11.5, -26, 7.5, -31),
        ("C", 3, -34.5, -4, -34, -8, -30.5), ("C", -12.5, -27, -14, -21, -12, -15.5),
        ("C", -10, -11, -7.5, -7, -7.5, -2), ("C", -7.5, 1, -7, 3, -6, 5), ("Z",),
    ])
    neck_fill = poly([torso(-1, -33), head(4.5, -6), head(4, 2.5), torso(-10.5, -26)])
    # A wolf's skull, heavier and shorter in the muzzle than Dogman's.
    skull = shape(head, [
        ("M", 5, -3), ("C", 5, -9, 1, -11, -3, -10.5), ("C", -6, -10, -7.5, -8.5, -9, -7),
        ("C", -11.5, -6.4, -14, -5.6, -15.6, -4.6), ("C", -17, -3.8, -17.2, -1.6, -16, -0.6),
        ("L", -8, 0.6), ("C", -4, 1.2, 0, 3.2, 5, 1.5), ("Z",),
    ])
    gape = 2.5 + 1.2 * math.sin(2 * phase + 1)
    jaw = Frame(head(-3, 0.8), head_angle + gape)
    lower = shape(jaw, [("M", 3, -0.4), ("L", -11.8, -0.2), ("C", -12.9, 0, -12.7, 1.8, -11.5, 2.1),
                        ("C", -6, 3.1, -1, 3.9, 4, 2.6), ("Z",)])
    # Pointed ears, laid a little back.
    near_ear = shape(head, [("M", -2.8, -9.6), ("L", 0.8, -17.2), ("L", 3.2, -8.4), ("Z",)])
    far_ear = shape(head, [("M", 0.8, -9.8), ("L", 4.6, -16.0), ("L", 5.2, -6.0), ("Z",)])
    art.fill(FAR, far_ear)
    art.fill(INK, body + neck_fill + skull + lower + near_ear)

    # The waist of the trousers, tied with a length of rope.
    art.fill(ROUG_CLOTH, shape(torso, [
        ("M", 7.6, 5.5), ("C", 8.2, 1, 8, -2, 8.2, -4.5), ("L", -7.6, -4.5),
        ("C", -7.6, -1, -7.4, 2, -6.4, 5.5), ("Z",),
    ]))
    art.stroke(ROUG_ROPE, shape(torso, [("M", -7.7, -3.8), ("L", 8.3, -3.8)]), 1.1)
    art.stroke(ROUG_ROPE, shape(torso, [("M", -6.5, -3.6), ("L", -7.8, 0.5), ("M", -6.2, -3.6), ("L", -5.8, 0.8)]), 0.6)

    # A long, shaggy mane from the crown down the nape and over the shoulders.
    # Each lock is rooted just inside the back's outline and hangs back and down past it.
    mane = ""
    roots = [head(0.5, -10.2), head(3.2, -8.6), head(4.6, -5.4), torso(1.5, -33.4), torso(5, -32.4),
             torso(7.8, -30.2), torso(9.6, -27.4), torso(10.4, -24.2), torso(10.2, -21)]
    for i, root in enumerate(roots):
        ln = 5.2 + 2.0 * ((i * 5) % 3) / 2
        sway = 0.6 * math.sin(phase + i * 0.9)
        tip = (root[0] + 4.6 + sway, root[1] + ln)
        mane += poly([(root[0] - 3.2, root[1] - 0.6), (root[0] - 1.6, root[1] - 1.8), tip, (root[0] - 1.2, root[1] + 3.0)])
    # Shaggy cheeks and a ruff hanging under the throat.
    for i in range(4):
        t = i / 3
        a, c = head(3, 2.2), torso(-10.5, -24)
        b = (a[0] * (1 - t) + c[0] * t, a[1] * (1 - t) + c[1] * t)
        mane += poly([(b[0] + 2.4, b[1] - 1.2), (b[0] - 1.2, b[1] + 2.6), (b[0] + 1.4, b[1] + 1.6)])
    mane += "".join(poly([head(x + 1.2, -1.6), head(x - 0.8, 2.4), head(x - 0.6, -0.4)]) for x in (-2, 0.4))
    art.fill(ROUG_MANE, mane)
    art.stroke(DETAIL, "".join(f"M{f(r[0] + 0.2)},{f(r[1] + 0.6)}L{f(r[0] + 2.6)},{f(r[1] + 4.6)}" for r in roots[1::2]), 0.5, 0.7)
    # Hair over the chest and down the belly.
    art.stroke(DETAIL, "".join([
        shape(torso, [("M", -12, -19), ("C", -9.5, -15.5, -5.5, -15.5, -2.5, -18.5)]),
        shape(torso, [("M", -9.5, -11.5), ("L", -8.5, -9.5)]), shape(torso, [("M", -7.5, -13.5), ("L", -6.5, -11.5)]),
        shape(torso, [("M", -8.5, -8), ("L", -7.6, -6)]),
        shape(torso, [("M", 8, -12), ("L", 9.6, -9.5)]), shape(torso, [("M", 8.2, -18), ("L", 10, -15.5)]),
        shape(head, [("M", -3, -8.6), ("C", -1, -7, 1, -6.6, 3, -7)]),
    ]), 0.7, 0.9)
    # Paler hair along the muzzle, the nose, and teeth on the lip lines.
    art.fill(ROUG_PALE, shape(head, [("M", -7.5, -0.2), ("L", -15.4, -0.6), ("C", -12.5, -1.8, -10, -2, -7.5, -1.6), ("Z",)]), 0.6)
    art.fill(ROUG_CLAW, circle(head(-16.1, -2.8), 1.1))
    teeth = "".join(poly([head(x - 0.5, 0.1), head(x, 1.5 + (0.9 if k == 0 else 0)), head(x + 0.5, 0.1)])
                    for k, x in enumerate((-14.4, -12.6, -10.8, -9.0)))
    teeth += "".join(poly([jaw(x - 0.5, -0.1), jaw(x, -1.4 - (0.8 if k == 0 else 0)), jaw(x + 0.5, -0.1)])
                     for k, x in enumerate((-10.4, -8.6, -6.8)))
    art.fill("#D6CDB9", teeth, 0.9)
    art.stroke(MOON, "".join([
        shape(head, [("M", -3, -10.4), ("C", -6, -10, -7.5, -8.5, -9, -7), ("C", -11.5, -6.4, -14, -5.6, -15.6, -4.6)]),
        shape(head, [("M", -2.6, -10), ("L", 0.6, -16.4)]),
        shape(torso, [("M", -8.5, -30), ("C", -12.5, -26.5, -13.6, -21, -11.8, -16)]),
    ]), 0.7, 0.45)

    leg_parts(near_leg, feet[0], INK, ROUG_CLOTH, True)
    arm_parts(near_arm, INK, True)
    # A heavy brow over the red eyeshine.
    art.stroke(DETAIL, shape(head, [("M", -9.4, -7.4), ("C", -8, -8.6, -6, -8.6, -4.6, -7.6)]), 0.9)
    eyes(art, "#E8392B", [head(-7.2, -6.2)], 2.1, 0.8)
    return art


# ---- Van Meter Visitor ------------------------------------------------------------------------------
# What Van Meter, Iowa reported in the autumn of 1903: "half human and half animal", with great wings
# like a bat's, a single blunt horn on its forehead that its light came from, a huge beak it used to
# climb down a pole the way a parrot does, and three-toed tracks. Nobody gave its colour or its size.
#
# The human half is a gaunt man's body, though not a starved one: ribs showing over a drawn-in belly,
# and long, thin limbs with some sinew on them, seen from the front and leaning into its
# flight. The wings grow from its back behind the arms, darker than the hide so the limbs stand out
# against them. The head is turned side-on so the horn and beak show.

VM_HIDE = "#7A695D"
VM_FAR = "#5D5047"
VM_SHADE = "#4C413A"
VM_LIT = "#94826F"
VM_WING = "#3F3531"
VM_BONE = "#62534A"
VM_BEAK = "#B5A07A"
VM_BEAK_DARK = "#7C6C50"
VM_BEAK_LOW = "#A08C67"
VM_MOUTH = "#2E1C1A"
VM_CLAW = "#1B1715"
VM_HORN = "#E0D2AE"
VM_HORN_DARK = "#A8946A"
VM_LIGHT = "#FFF3C4"


def sag(points, depth):
    """Points along a wing's trailing edge, hung in a shallow curve between each pair of finger tips."""
    out = []
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        for k in range(6):
            t = k / 6
            out.append((x0 + (x1 - x0) * t, y0 + (y1 - y0) * t - depth * 4 * t * (1 - t)))
    return out + [points[-1]]


VM_WRIST = (17, -7)
VM_TIPS = [(45, 0), (40, 14), (29, 23), (15, 27), (0, 25)]
VM_WING_SHAPE = [(0, -2), (8, -3.5), VM_WRIST, (27, -6.5), (36, -4)] + sag(VM_TIPS, 4.2)


def van_meter_visitor(phase):
    bob = 2.4 * math.sin(phase - 0.8)
    beat = wingbeat(phase, 14, 30, 45, 1.0, droop=8)
    # The wing bends a few units out from its root, so the root stays along the back.
    angle = lambda x: beat(x) * smooth(0, 8, x)
    chord = 0.9 - 0.1 * math.cos(phase)
    # Everything on the trunk hangs from the pelvis: x across the body, y up it.
    torso = Frame((53.5, 56.6 + bob), 9 + 1.5 * math.sin(phase - 1.2))
    wl, wr = pair(torso(-5, -24), torso(5, -24), angle, chord, size=0.86)
    art = Art()
    art.fill(VM_WING, wl.poly(VM_WING_SHAPE) + wr.poly(VM_WING_SHAPE))
    art.stroke(VM_BONE, "".join(w.line([VM_WRIST, tip]) for w in (wl, wr) for tip in VM_TIPS[:-1]), 0.8, 0.9)
    art.stroke(VM_BONE, "".join(w.line([(0, -1), VM_WRIST]) for w in (wl, wr)), 2.4)
    art.stroke(VM_CLAW, "".join(w.line([VM_WRIST, (17.5, -10.5), (19.8, -12)], 3) for w in (wl, wr)), 1.1)
    art.stroke(MOON, wl.line([(2, -3), (8, -4.6), (17, -8), (27, -7), (36, -4.4), (44.5, -0.4)]), 0.7, 0.5)
    art.stroke(MOON, wr.line([(2, -3), (8, -4.6), (17, -8), (27, -7), (36, -4.4)]), 0.6, 0.3)

    # A man's legs, long and wiry, with a slight swell to the thigh and calf. They trail and swing a beat
    # late, one knee drawn up ahead of the other. Each foot has three long clawed toes.
    swing = 3.5 * math.sin(phase - 1.8)

    def leg(hip, thigh_a, shin_a, hide, near):
        knee = ray(hip, thigh_a, 15)
        ankle = ray(knee, shin_a, 12.6)
        art.fill(hide, capsule(hip, knee, 4.0, 2.2) + capsule(knee, ankle, 2.2, 1.25)
                 + capsule(ray(knee, shin_a - 6, 3), ray(knee, shin_a - 2, 6), 2.15, 1.8))
        for spread in (-26, 0, 26):
            joint = ray(ankle, shin_a + 12 + spread, 4.4)
            tip = ray(joint, shin_a - 10 + spread * 0.5, 3.0)
            art.fill(hide, capsule(ankle, joint, 1.1, 0.8))
            art.fill(VM_CLAW, capsule(joint, tip, 0.75, 0.2))
        # A sinew down the thigh, and the kneecap.
        art.stroke(VM_SHADE, shape(Frame(hip, -thigh_a), [("M", 1.7, 4.5), ("Q", 2, 8.5, 0.6, 11.5)])
                   + path([("M", knee[0] - 1.5, knee[1] + 0.7), ("Q", knee[0], knee[1] + 2, knee[0] + 1.5, knee[1] + 0.5)]), 0.5, 0.8)
        if near:
            art.stroke(MOON, side_stroke(hip, knee, 3.2, 0.3, 0.8, -1) + side_stroke(knee, ankle, 1.9, 0.2, 0.85, -1), 0.6, 0.45)

    leg(torso(4.4, 0.5), -13 + swing * 0.5, -33 + swing, VM_FAR, False)
    leg(torso(-4.2, 1), 8 + swing * 0.5, -17 + swing, VM_HIDE, True)

    # The arms: long and sinewy, with a rounded shoulder, a little swell to the upper arm and forearm, and
    # a man's hands with very long clawed fingers. The near one reaches ahead and the far one hangs back.
    reach_ = 5 * math.sin(phase - 1.0)

    def arm(shoulder, upper_a, lower_a, side, hide):
        elbow = ray(shoulder, upper_a, 14)
        wrist = ray(elbow, lower_a, 14)
        palm = ray(wrist, lower_a, 2.4)
        art.fill(hide, capsule(shoulder, elbow, 3.1, 1.8) + capsule(ray(shoulder, upper_a, 4.5), ray(shoulder, upper_a, 8), 2.6, 2.3)
                 + capsule(elbow, wrist, 1.9, 1.1) + capsule(ray(elbow, lower_a, 2.5), ray(elbow, lower_a, 5), 2.05, 1.8) + capsule(wrist, palm, 1.1, 1.5))
        # Four fingers and a thumb, on the side of the hand towards the body.
        for spread, length in ((-36, 4.8), (-12, 6.2), (12, 6.2), (36, 5.0), (-66 * side, 3.6)):
            middle = ray(palm, lower_a + spread, length * 0.55)
            knuckle = ray(middle, lower_a + spread * 0.5, length * 0.45)
            art.fill(hide, capsule(palm, middle, 0.75, 0.7) + capsule(middle, knuckle, 0.7, 0.5))
            art.fill(VM_CLAW, capsule(knuckle, ray(knuckle, lower_a + spread * 0.2, 1.9), 0.5, 0.18))
        # The point of the shoulder muscle, and the crook of the elbow.
        art.stroke(VM_SHADE, shape(Frame(shoulder, -upper_a), [("M", -2.5, 2), ("Q", -1.2, 4.8, 0.2, 5.6), ("Q", 1.4, 4.8, 2.3, 2.4)])
                   + shape(Frame(elbow, -upper_a), [("M", -1.1, 0.2), ("Q", 0, 1.2, 1.1, 0.2)]), 0.5, 0.5)
        return elbow, wrist

    arm(torso(10.6, -23), -24 - reach_ * 0.6, -2 + reach_, -1, VM_FAR)

    # The trunk: wide shoulders over a lean chest, a narrow waist and narrow hips.
    half = [("C", 3.4, -28.4, 7, -27.4, 10.8, -25.8), ("C", 12.4, -24.4, 11.4, -20.6, 9.9, -18.2), ("C", 9.5, -14.6, 8.2, -11.6, 6.4, -9.4),
            ("C", 5.1, -7.8, 5, -5.8, 5.4, -4.2), ("C", 6, -3, 7.6, -2.2, 7.8, 0), ("C", 7.4, 3.4, 3, 5.2, 0, 5.2)]
    flank = [("M", 2.7, -31.5)] + half
    other = [("M", -2.7, -31.5)] + mirror_x(half, 0)
    art.fill(VM_HIDE, shape(torso, flank + [("L", 0, -31.5), ("Z",)]) + shape(torso, other + [("L", 0, -31.5), ("Z",)])
             + shape(torso, [("M", -2.7, -31.5), ("L", 2.7, -31.5), ("L", 2.7, 4.6), ("L", -2.7, 4.6), ("Z",)]))
    # The side turned away from the moon falls into shadow, and the belly lies a little in the shade of
    # the ribs.
    art.fill(VM_SHADE, shape(torso, [("M", 10, -26), ("C", 12.4, -24.4, 11.4, -20.6, 9.9, -18.2), ("C", 9.5, -14.6, 8.2, -11.6, 6.4, -9.4),
                                     ("C", 5.1, -7.8, 5, -5.8, 5.4, -4.2), ("C", 6, -3, 7.6, -2.2, 7.8, 0), ("C", 7.4, 2.4, 5.6, 3.6, 4, 4.4),
                                     ("C", 4.6, 0, 3, -4, 4, -9), ("C", 5.4, -14, 8, -19, 10, -26), ("Z",)]), 0.45)
    art.fill(VM_SHADE, shape(torso, [("M", 0, -13.4), ("C", -2.4, -12.4, -5, -11, -5.8, -9), ("C", -4.9, -7.4, -4.8, -5, -4.8, -3.4),
                                     ("C", -3, -0.6, 3, -0.6, 4.8, -3.4), ("C", 4.8, -5, 4.9, -7.4, 5.8, -9),
                                     ("C", 5, -11, 2.4, -12.4, 0, -13.4), ("Z",)]), 0.38)
    # A flat chest, catching the light.
    chest = [("M", -0.7, -23.8), ("C", -3.6, -25.2, -7.6, -24.8, -9.4, -22), ("C", -9.4, -18.6, -4.6, -17, -0.7, -18.2), ("Z",)]
    art.fill(VM_LIT, shape(torso, chest), 0.35)
    art.fill(VM_LIT, shape(torso, mirror_x(chest, 0)), 0.16)
    # The ribs below the chest show at the sides, each lit along its top, short of the middle.
    ribs, tops = [], []
    for k in range(4):
        y = -17 + 2 * k
        ribs += [("M", -2 - 0.6 * k, y), ("Q", -5.6, y - 0.1, -8.6 + 0.5 * k, y + 2)]
        tops += [("M", -2.4 - 0.6 * k, y - 0.8), ("Q", -5.6, y - 0.9, -8.5 + 0.5 * k, y + 1.1)]
    art.stroke(VM_LIT, shape(torso, tops), 0.7, 0.6)
    art.stroke(VM_LIT, shape(torso, mirror_x(tops, 0)), 0.7, 0.28)
    art.stroke(VM_SHADE, shape(torso, ribs) + shape(torso, mirror_x(ribs, 0)), 0.55, 0.75)
    # Collarbones, a faint fold under the chest, the arch of the ribs, the midline, the navel and the hips.
    lines = [("M", -1, -26), ("Q", -4.5, -27.2, -9, -25.6), ("M", -8.8, -20.4), ("Q", -7.2, -18.4, -4, -18.2),
             ("M", -0.3, -12.8), ("C", -2.2, -12.2, -4.4, -10.8, -5.4, -8.8), ("M", -7.2, -1.8), ("Q", -5.2, 0.4, -2.2, 3.6)]
    art.stroke(VM_SHADE, shape(torso, lines) + shape(torso, mirror_x(lines, 0))
               + shape(torso, [("M", 0, -24), ("L", 0, -13.2), ("M", 0, -5.4), ("L", 0, -4.6)]), 0.55, 0.75)
    art.stroke(MOON, shape(torso, [("M", -9.5, -17.6), ("C", -9.1, -14.4, -7.8, -11.6, -6, -9.2), ("C", -4.9, -7.6, -4.8, -5.8, -5.1, -4.2)]), 0.6, 0.5)

    near_shoulder = torso(-10.6, -23)
    elbow, wrist = arm(near_shoulder, 24 + reach_ * 0.6, 46 + reach_, 1, VM_HIDE)
    art.stroke(MOON, side_stroke(near_shoulder, elbow, 2.7, 0.1, 0.8, -1) + side_stroke(elbow, wrist, 1.8, 0.15, 0.85, -1), 0.6, 0.5)

    # The head, nodding a little with the beat. Everything on it hangs from this one frame.
    nod = Frame(torso(-2.2, -36.5), 4 + 3 * math.sin(phase - 1.3))
    head = lambda x, y: nod(x * 0.86, y * 0.86)
    art.fill(VM_HIDE, capsule(torso(0, -27), head(2, 2), 3.3, 3.2))
    art.stroke(VM_SHADE, segment(head(3.6, 6), torso(1, -26.6), 0, 1) + segment(head(0.6, 7), torso(-0.8, -26.4), 0, 1), 0.5, 0.8)
    gape = 15 + 5 * math.sin(phase - 0.4)
    # The light the horn gives off, a strong beam ahead, laid down as one cone at four lengths
    # so it fades as it goes, and only a small, faint halo, so the horn still shows against it.
    tip = head(-6.4, -14.6)
    shine = 0.5 + 0.5 * math.sin(phase * 2 + 0.5)
    for length in (13, 20, 27, 34):
        edge = [ray(tip, 74 + a, length) for a in (-13, -6.5, 0, 6.5, 13)]
        art.fill(VM_LIGHT, poly([tip] + edge), round(0.1 + 0.04 * shine, 3))
    for r, alpha in ((6.0 + 0.6 * shine, 0.1), (3.8 + 0.4 * shine, 0.16)):
        art.fill(VM_LIGHT, circle(tip, r), alpha)
    # The horn over its glow: one smooth piece, thick at the brow, bending a little forward to a blunt
    # end, rounded by a shadow down its back, with only the tip alight. The brow and beak go on after it
    # and close over its root.
    root = head(-1.2, -4.5)
    n = math.hypot(tip[0] - root[0], tip[1] - root[1])
    ux, uy = (tip[0] - root[0]) / n, (tip[1] - root[1]) / n

    def horn(t, side):
        """A point t of the way up the horn and `side` of the way across it, -1 its front and 1 its back."""
        across = (3.1 - 1.5 * t) * side + 1.5 * math.sin(math.pi * t)
        return root[0] + ux * n * t - uy * across, root[1] + uy * n * t + ux * across

    steps = [k / 10 for k in range(11)]
    art.fill(VM_HORN, poly([horn(t, -1) for t in steps] + [horn(t, 1) for t in reversed(steps)]) + circle(tip, 1.6))
    art.fill(VM_HORN_DARK, poly([horn(t, 0.25 + 0.35 * t) for t in steps] + [horn(t, 1) for t in reversed(steps)]), 0.8)
    art.fill(VM_LIGHT, circle(tip, 1.25), 0.95)
    hinge = Frame(head(-3.5, 3.6), math.degrees(nod.a) + gape)
    jaw = lambda x, y: hinge(x * 0.86, y * 0.86)
    # The lower bill: a scoop in the beak's own horn, hinged at the cheek, its point turned up to close
    # inside the hook of the upper one. The dark of the mouth shows between them.
    art.fill(VM_MOUTH, poly([head(-2.5, 1.5), head(-9, 2.4), head(-14.2, 4.2), jaw(-11, 0), jaw(-5, 1.6), jaw(1, 1.6)]))
    art.fill(VM_BEAK_LOW, shape(jaw, [("M", 1.5, -0.6), ("C", -3, 0.9, -8, 1.2, -11.8, -1), ("C", -10.6, 1.6, -7.4, 3.5, -3.6, 3.7),
                                      ("C", -1, 3.8, 1.6, 3, 2.4, 0), ("Z",)]))
    art.stroke(VM_BEAK, shape(jaw, [("M", -2.4, 0.9), ("C", -5.6, 1.4, -8.8, 1, -11.3, -0.3)]), 0.7, 0.9)
    art.stroke(VM_BEAK_DARK, shape(jaw, [("M", -9.6, 1.1), ("C", -7.8, 2.6, -5.4, 3.2, -2.4, 3.3)]), 0.5, 0.8)
    art.fill(VM_HIDE, shape(head, [("M", -5, -5), ("C", -3, -8.2, 3, -8.6, 6, -4.8), ("C", 8.6, -1.4, 7.6, 4.6, 4, 6.6),
                                   ("C", 1, 8, -3, 7.4, -4.4, 4.8), ("C", -5.6, 2, -6, -2, -5, -5), ("Z",)]))
    # The great hooked beak, as long again as the head, its point hanging below the lower half.
    art.fill(VM_BEAK, shape(head, [("M", -3.6, -4.6), ("C", -10, -5.8, -17.5, -2.6, -18.6, 8.6), ("C", -16.4, 5, -13.6, 3.9, -10, 3.9),
                                   ("C", -7.6, 3.9, -5, 4.2, -3, 3.6), ("C", -1.9, 1, -2, -2.4, -3.6, -4.6), ("Z",)]))
    art.stroke(VM_BEAK_DARK, shape(head, [("M", -13.4, 3.4), ("C", -14.8, 3.5, -16.4, 4.6, -17.4, 6.2), ("M", -6.2, -2.2), ("L", -7.6, -1.6)]), 0.7, 0.9)
    art.stroke(MOON, shape(head, [("M", -5, -4.9), ("C", -10.4, -5.2, -15.8, -2.6, -17.8, 4)]), 0.7, 0.6)
    # A man's ear and heavy brow on the bare skull.
    art.fill(VM_SHADE, shape(head, [("M", 3.4, -1.8), ("C", 5.6, -3, 6.6, -0.4, 5.2, 1.4), ("C", 4.6, 2.6, 3.6, 2.4, 3.6, 1), ("Z",)]), 0.8)
    art.stroke(VM_SHADE, shape(head, [("M", -3, -4), ("Q", -0.8, -4.8, 1.6, -3.2)]), 1.0, 0.9)
    art.fill(VM_CLAW, circle(head(-0.6, -1.6), 1.35))
    art.fill(VM_LIGHT, circle(head(-0.95, -1.9), 0.5))
    return art


# ---- Flying serpent -------------------------------------------------------------------------------
# The great writhing serpent of Bedford, Iowa, in 1887: as much as a foot wide, with glistening scales,
# a forked tongue and big protruding eyes, and no wings. It swims through the air like a snake through
# water. Bends run down the body from the neck to the tail, wider as they go, while the head leads
# steadily. The reports give no colour, so the bronze-green is ours.

FS_COAT = "#46503A"
FS_SADDLE = "#2B3226"
FS_BELLY = "#9C9470"
FS_SCALE = "#222820"
FS_GLINT = "#C9CFA8"
FS_MOUTH = "#1B1512"
FS_TONGUE = "#A5403A"
FS_EYE = "#E8C24A"


def flying_serpent(phase):
    art = Art()
    n = 120
    length = 120.0
    step = length / n

    def heading(s):
        # How far the body is turned from level at s, 0 at the neck and 1 at the tail's tip, in radians.
        return math.radians(24 + 54 * smooth(0.0, 0.4, s)) * math.sin(2 * math.pi * 1.9 * s - phase)

    pts = [(0.0, 0.0)]
    for k in range(n):
        a = heading((k + 0.5) / n)
        pts.append((pts[-1][0] + math.cos(a) * step, pts[-1][1] + math.sin(a) * step))
    # Its weight hangs level in the air, so the bends move through it and it doesn't bob about.
    mx = (min(p[0] for p in pts) + max(p[0] for p in pts)) / 2
    my = sum(p[1] for p in pts) / len(pts)
    pts = [(x - mx + 57.5, y - my + 74.0) for x, y in pts]

    def radius(k):
        s = k / n
        return (2.5 + 1.5 * smooth(0.0, 0.3, s)) * (1 - smooth(0.42, 1.0, s)) + 0.25

    def normal(k):
        # The unit normal at point k, on the snake's back.
        (ax, ay), (bx, by) = pts[max(0, k - 1)], pts[min(n, k + 1)]
        d = math.hypot(bx - ax, by - ay) or 1e-6
        return (by - ay) / d, -(bx - ax) / d

    def at(k, across):
        # A point on the body: across runs from 1 on its back to -1 on its belly.
        nx, ny = normal(k)
        r = radius(k) * across
        return pts[k][0] + nx * r, pts[k][1] + ny * r

    def line(points):
        return "M" + "L".join(f"{f(x)},{f(y)}" for x, y in points)

    def band(k0, k1, high, low):
        ks = range(k0, k1 + 1)
        return poly([at(k, high) for k in ks] + [at(k, low) for k in reversed(ks)])

    art.fill(FS_COAT, band(0, n, 1.0, -1.0))
    # The pale belly, crossed by its broad plates.
    art.fill(FS_BELLY, band(0, n - 6, -0.5, -1.0), 0.85)
    art.stroke(FS_SCALE, "".join(line([at(k, -0.52), at(k, -0.95)]) for k in range(2, n - 12, 2)), 0.35, 0.6)
    # Dark saddles over the back.
    saddles = ""
    for k in range(5, n - 10, 8):
        edge = [(k + j, 1.0) for j in range(6)]
        saddles += poly([at(*p) for p in edge + [(k + 4, 0.35), (k + 3, 0.2), (k + 2, 0.2), (k + 1, 0.35)]])
    art.fill(FS_SADDLE, saddles, 0.85)
    # Rows of scales, each a little chevron, pointing back towards the tail.
    scales = ""
    for row, across in enumerate((0.62, 0.2, -0.22)):
        for k in range(2 + row % 2, n - 16, 2):
            scales += line([at(k, across + 0.2), at(k + 1, across), at(k, across - 0.2)])
    art.stroke(FS_SCALE, scales, 0.35, 0.65)
    # Glistening: moonlight from the upper left catches the back where it turns that way, so the shine
    # slides along the body as it writhes.
    for k in range(0, n - 8, 2):
        nx, ny = normal(k + 1)
        shine = max(0.0, -0.55 * nx - 0.84 * ny)
        if shine > 0.45:
            art.fill(MOON, band(k, k + 2, 0.94, 0.76), round(0.65 * shine ** 2, 2))
        if shine > 0.86 and k % 6 == 0:
            art.fill(FS_GLINT, circle(at(k + 1, 0.4), 0.38), 0.9)

    # The head carries on from the neck, held nearer level than the body behind it.
    tilt = math.degrees(heading(0.0))
    neck = pts[0]
    head = Frame(neck, -0.55 * tilt)
    # The tongue flicks out twice in each cycle, its fork quivering.
    flick = max(0.0, math.sin(2 * phase + 0.9)) ** 0.6
    if flick > 0.1:
        root, fork = head(-9.6, 1.1), head(-9.6 - 3.6 * flick, 1.5)
        wave = 0.5 * math.sin(6 * phase)
        tips = [head(-9.6 - 6.4 * flick, 1.5 + side * 1.2 * flick + wave) for side in (-1, 1)]
        art.stroke(FS_TONGUE, line([root, fork]) + "".join(line([fork, tip]) for tip in tips), 0.6)
    # A snake's wedge of a head: broad at the jaw, pinched at the neck, blunt at the snout.
    art.fill(FS_COAT, shape(head, [
        ("M", 2.4, -2.4), ("C", 0.4, -3.0, -1.6, -4.1, -4.0, -3.8), ("C", -6.6, -3.4, -8.8, -2.0, -10.2, -0.7),
        ("C", -10.8, 0.1, -10.5, 1.0, -9.6, 1.4), ("C", -7.0, 2.4, -4.2, 3.6, -1.8, 3.7),
        ("C", 0.2, 3.7, 1.4, 2.8, 2.4, 2.4), ("Z",)]))
    art.fill(FS_BELLY, shape(head, [
        ("M", -9.4, 1.5), ("C", -6.8, 1.7, -4.0, 2.2, -1.6, 2.3), ("C", -0.4, 2.3, 1.2, 2.0, 2.4, 1.4),
        ("L", 2.4, 2.4), ("C", 1.4, 2.8, 0.2, 3.7, -1.8, 3.7), ("C", -4.2, 3.6, -7.0, 2.4, -9.4, 1.5), ("Z",)]), 0.85)
    art.stroke(FS_MOUTH, shape(head, [("M", -10.1, 1.0), ("C", -7.2, 1.3, -4.0, 1.9, -1.4, 1.5)])
               + shape(head, [("M", -9.3, -0.5), ("L", -8.9, -0.3)]), 0.5, 0.9)
    # A dark stripe back from the eye.
    art.stroke(FS_SADDLE, shape(head, [("M", -3.4, -1.6), ("C", -1.6, -0.9, 0.4, -0.7, 2.6, -0.8)]), 1.0, 0.85)
    art.stroke(MOON, shape(head, [("M", 1.6, -2.4), ("C", 0.0, -2.8, -1.0, -3.3, -2.4, -3.5)])
               + shape(head, [("M", -6.8, -2.9), ("C", -8.2, -2.2, -9.2, -1.4, -9.9, -0.7)]), 0.6, 0.6)
    # The eye stands out from the skull, bulging above the line of the brow.
    eye = head(-4.6, -3.0)
    art.fill(FS_SADDLE, circle(eye, 2.0))
    eyes(art, FS_EYE, [eye], 2.7, 1.45)
    art.fill(FS_MOUTH, capsule(head(-4.8, -4.0), head(-4.8, -2.0), 0.32, 0.32))
    return art


# ---- Stansbury Island monster ------------------------------------------------------------------------
# What two hunters told a Denver paper's man in 1903 they'd watched for three days on the Great Salt Lake:
# "a combination of fish, alligator and bat". An alligator's head with glowing eyes and saw-edged teeth, bat
# wings twice as wide as it was long, and a short tail like a huge fish's. Its diving had crusted it with salt,
# so in the sun it shone like "a brilliant rainbow folded into compact mass". Drawn side-on so the jaws and the
# tail fin show. It's salt-white, short and deep in the body, where the Southwest's winged monster is dark and
# long-tailed. The report mentions tracks but no legs: the four short clawed ones are an alligator's.

SI_SALT = "#BDBBB0"
SI_SALT_FAR = "#8B8B84"
SI_HIDE = "#4E5A55"
SI_CRACK = "#6E746D"
SI_CRUST = "#E9E7DC"
SI_NEAR_WING = "#6D7170"
SI_FAR_WING = "#565B5B"
SI_BONE = "#A9A89F"
SI_MOUTH = "#4A2A28"
SI_TOOTH = "#F0EAD6"
SI_EYE = "#F2B84A"
SI_RAINBOW = ["#E79AA8", "#EBCB85", "#A5D9A6", "#93C9E8", "#BBA3E2"]

# The wing laid flat, as WM_OUTLINE is: (x along the body, fraction of the span). Broader and more deeply
# scalloped, on four fingers.
SI_WRIST = (26.0, 0.40)
SI_FINGERS = [(28.0, 1.0), (41.0, 0.93), (52.0, 0.74), (59.0, 0.46)]
SI_OUTLINE = [(33.0, 0.0), (29.0, 0.2), SI_WRIST, (25.0, 0.7), (28.0, 1.0), (32.0, 0.9), (36.0, 0.87), (41.0, 0.93),
              (43.5, 0.79), (47.0, 0.71), (52.0, 0.74), (53.0, 0.59), (55.0, 0.49), (59.0, 0.46), (58.5, 0.3),
              (60.0, 0.14), (62.0, 0.0)]


def stansbury_monster(phase):
    art = Art()
    bob = 2.6 * math.sin(phase - 1.2)
    root_y = 53 + bob

    def elevation(frac):
        s = math.sin(phase - 1.1 * frac)
        return 14 + 45 * s * (0.75 + 0.25 * s) - 12 * frac * frac

    def line(points):
        return "M" + "L".join(f"{f(x)},{f(y)}" for x, y in points)

    # The body along its length, t 0 at the neck and 1 at the root of the tail fin: (centre, radius). The
    # back half sways like a swimming fish's, a beat behind the wings.
    def spine(t):
        x = 27 + 49 * t
        y = root_y - 1.5 + 5.0 * t * t + 2.2 * t * t * math.sin(phase - 1.9 - 1.4 * t)
        r = 6.2 + 3.0 * math.sin(math.pi * min(1.0, t / 0.75)) if t < 0.375 else 2.1 + 7.1 * (1 - smooth(0.375, 1.0, t))
        return x, y, r

    def on(t, across):
        # A point on the side of the body: across runs from 1 on its back to -1 on its belly.
        x, y, r = spine(t)
        return x, y - r * across

    def band(t0, t1, high, low, n=14):
        ts = [t0 + (t1 - t0) * k / n for k in range(n + 1)]
        return poly([on(t, high) for t in ts] + [on(t, low) for t in reversed(ts)])

    def joined(flat, across):
        # The wing is joined along the curve of the body, from the shoulder to the hip.
        def at(x, frac):
            px, py = flat(x, frac)
            return px, py + on((min(max(x, 33.0), 62.0) - 27) / 49, across)[1] - root_y
        return at

    near = joined(side_wing(root_y, elevation, 0.40, 0.30, 1, span=45.0), 0.12)
    far = joined(side_wing(root_y, elevation, 0.40, 0.30, -1, span=45.0), 0.7)

    def wing(w, color, alpha, near_one):
        root = [(x, 0.0) for x in range(59, 33, -3)]
        art.fill(color, poly([w(x, fr) for x, fr in SI_OUTLINE + root]), alpha)
        wrist = w(*SI_WRIST)
        # Salt caked along the trailing edge, where the water dried off it.
        art.stroke(SI_CRUST, line([w(x, fr) for x, fr in SI_OUTLINE[4:15]]), 0.8, 0.55 if near_one else 0.3)
        bone = SI_BONE if near_one else SI_SALT_FAR
        art.stroke(bone, "".join(line([wrist, w((wrist_x + x) / 2, (SI_WRIST[1] + fr) / 2), w(x, fr)])
                                 for wrist_x, (x, fr) in ((SI_WRIST[0], finger) for finger in SI_FINGERS)), 0.8, 0.95)
        art.stroke(bone, line([w(33, 0.0), w(29, 0.2), wrist]), 1.9, 1)
        art.stroke(bone, line([wrist, (wrist[0] - 2.6, wrist[1] - 1.0), (wrist[0] - 3.2, wrist[1] + 0.8)]), 0.9)
        art.stroke(SI_CRUST, line([w(31.5, 0.06), w(29, 0.2), wrist, w(25, 0.7), w(28, 1.0)]), 0.6, 0.7 if near_one else 0.35)

    wing(far, SI_FAR_WING, 0.9, False)

    # Short alligator's legs, trailing in the air, the claws hanging.
    def leg(t, dx, color, swing):
        x, y, r = spine(t)
        hip = (x + dx, y + r * 0.55)
        knee = ray(hip, -28 + 5 * swing, 6.2)
        ankle = ray(knee, -62 + 8 * swing, 5.2)
        art.fill(color, capsule(hip, knee, 3.0, 2.1) + capsule(knee, ankle, 2.1, 1.5))
        for spread in (-34, -8, 18):
            toe = ray(ankle, -58 + spread, 3.0)
            art.stroke(color, line([ankle, toe]), 1.2)
            art.stroke(SI_HIDE, line([toe, ray(toe, -30 + spread, 1.7)]), 0.7)

    leg(0.16, -2.5, SI_SALT_FAR, math.sin(phase - 1.4))
    leg(0.66, -2.5, SI_SALT_FAR, math.sin(phase - 2.4))

    # The fish's tail: a tall, forked fin, short behind the body. It swings from side to side, so it's seen
    # narrower at each end of the stroke.
    sweep = math.sin(phase - 2.9)
    tx, ty, _ = spine(1.0)
    ax, ay, _ = spine(0.9)
    tail = Frame((tx, ty), -math.degrees(math.atan2(ty - ay, tx - ax)))
    wide = 1 - 0.28 * sweep * sweep
    fin = [("M", -3.0, -2.0), ("C", 3 * wide, -4.5, 8 * wide, -11, 15 * wide, -15.5), ("C", 12.5 * wide, -9, 10.5 * wide, -4, 10 * wide, 0),
           ("C", 10.5 * wide, 4, 12 * wide, 8, 14 * wide, 13.5), ("C", 7.5 * wide, 10, 3 * wide, 4.5, -3.0, 2.2), ("Z",)]
    art.fill(SI_NEAR_WING, shape(tail, fin))
    art.stroke(SI_BONE, "".join(line([tail(1.0, a * 0.12), tail(b * wide, a)])
                                for a, b in ((-12.5, 12.2), (-9, 10.4), (-5.5, 9.6), (-2, 9.2), (2, 9.2), (5, 9.6), (8, 10.2), (10.8, 11.2))), 0.6, 0.8)
    art.stroke(SI_CRUST, shape(tail, fin[:2]), 0.8, 0.8)

    # A spiny fin along the back, between the wings and the tail.
    sail = [on(0.5, 0.9)]
    for k in range(6):
        t = 0.54 + 0.07 * k
        x, y = on(t, 1.0)
        sail += [(x + 1.8, y - 4.6 + 0.6 * k), on(t + 0.035, 1.25)]
    art.fill(SI_NEAR_WING, poly(sail + [on(0.94, 0.7), on(0.7, 0.4)]))

    # The body, its wet hide dark below where the crust has cracked off.
    x0, y0, r0 = spine(0.0)
    art.fill(SI_SALT, circle((x0, y0), r0) + band(0.0, 1.0, 1.0, -1.0, 30))
    # The crust runs on over the root of the tail and thins out into the fin.
    art.fill(SI_SALT, shape(tail, [("M", -3.5, -2.5), ("C", 1, -2.6, 4, -3.6, 8 * wide, -7.5), ("L", 5.5 * wide, -2.6), ("L", 8 * wide, -0.4),
                                  ("L", 5.5 * wide, 1.8), ("L", 7.5 * wide, 5.6), ("C", 4, 3.2, 1, 2.6, -3.5, 2.5), ("Z",)]))
    art.fill(SI_HIDE, poly([on(k / 20, -1.0 + 0.4 * math.sin(math.pi * k / 20)) for k in range(21)] + [on(k / 20, -1.0) for k in range(20, -1, -1)]), 0.75)

    # The salt lies in small, uneven crystals. A rainbow runs slowly back over them as the body turns in the light,
    # one band of colour fading into the next.
    def crystals(point, cells):
        for k, (t, across, dt, da) in enumerate(cells):
            jog = 0.5 * math.sin(k * 12.9)
            middle = point(t + dt / 2, across - da / 2)
            hue = (middle[0] * 0.075 + across * 0.8 + jog * 0.25 - 5 * phase / (2 * math.pi)) % 5
            fade = math.sin(math.pi * (hue % 1.0))
            gem = [point(t, across - da * (0.3 + 0.3 * jog)), point(t + dt * (0.5 + 0.3 * jog), across), point(t + dt, across - da * (0.45 - 0.3 * jog)),
                   point(t + dt * (0.5 - 0.4 * jog), across - da)]
            art.fill(SI_CRUST, poly(gem), round(0.35 + 0.25 * math.sin(k * 7.3), 2))
            art.fill(SI_RAINBOW[int(hue)], poly(gem), round(0.62 * fade, 2))

    crystals(on, [(0.0 + 0.052 * k + 0.026 * (row % 2), 0.92 - 0.27 * row, 0.05, 0.3) for row in range(6) for k in range(18)])
    # Cracks in the crust over the shoulder, and salt standing up in knobs along the ridge of the back.
    art.stroke(SI_CRACK, "".join(line([on(t, -0.5), on(t + 0.03, -0.74), on(t + 0.01, -0.95)]) for t in (0.12, 0.26, 0.4, 0.54, 0.68, 0.8)), 0.5, 0.8)
    art.fill(SI_CRUST, "".join(poly([on(t - 0.018, 0.92), (on(t, 1.0)[0] + 0.6, on(t, 1.0)[1] - 1.7), on(t + 0.022, 0.92)])
                               for t in (0.03, 0.09, 0.15, 0.21, 0.27, 0.33, 0.39, 0.45)))
    art.stroke(SI_CRUST, line([on(k / 20, 0.97) for k in range(0, 11)]), 0.7, 0.8)

    # An alligator's head: long flat jaws, broad at the cheek, the snout turned up at the nostril.
    nod = 2.5 * math.sin(phase - 0.6)
    head = Frame(on(0.02, 0.1), -3 + nod)
    gape = 9 + 5 * (0.5 + 0.5 * math.sin(phase + 0.4))
    jaw = Frame(head(-1.0, 2.2), -3 + nod + gape)
    art.fill(SI_MOUTH, poly([head(-1, 0.5), head(-17, 1.4), jaw(-16, 0.6), jaw(1, 1.5)]))
    # The throat, slung from the back of the jaw to the chest.
    art.fill(SI_SALT_FAR, poly([jaw(-3, 3.4), jaw(2, -1), on(0.06, 0.0), on(0.14, -0.97), on(0.05, -1.0)]))
    art.fill(SI_SALT_FAR, shape(jaw, [("M", 4, -1.5), ("L", -18, -0.3), ("C", -20, -0.2, -20.4, 1.8, -18.4, 2.2),
                                     ("C", -12, 3.0, -4, 4.4, 4, 3.8), ("Z",)]))
    art.fill(SI_SALT, shape(head, [
        ("M", 5, -6.2), ("C", 2, -7.2, -0.5, -8.0, -3.0, -7.6), ("C", -5.4, -7.2, -6.4, -4.8, -9, -3.8),
        ("C", -12, -2.9, -15, -3.0, -17.4, -3.9), ("C", -19.6, -4.5, -21.4, -3.0, -21.2, -0.8), ("C", -21, 0.9, -19.6, 1.5, -18, 1.3),
        ("L", -11, 1.0), ("C", -7, 1.0, -3.6, 2.4, 0, 3.4), ("L", 5, 5.4), ("Z",)]))
    # Saw-edged teeth: close-set triangles down both jaws, interlocking.
    art.fill(SI_TOOTH, "".join(poly([head(x - 0.85, 0.8), head(x, 3.3), head(x + 0.85, 0.8)]) for x in (-19, -17, -15, -13, -11, -9, -7))
             + "".join(poly([jaw(x - 0.85, 0.2), jaw(x, -2.2), jaw(x + 0.85, 0.2)]) for x in (-17, -15, -13, -11, -9, -7)))
    # Salt crystals on the cheek and snout.
    def face(t, across):
        return head(-20 + 24 * t, -1.2 - across * 2.0 - 1.4 * smooth(0.55, 0.9, t))
    crystals(face, [(0.02 + 0.11 * k, 0.7, 0.1, 0.8) for k in range(5)] + [(0.06 + 0.11 * k, 0.05, 0.1, 0.8) for k in range(5)]
             + [(0.78 + 0.1 * (k % 2), 0.1 - 0.7 * k, 0.11, 0.8) for k in range(4)])
    art.stroke(SI_HIDE, shape(head, [("M", -19.2, 1.2), ("L", -11, 0.9), ("C", -7, 0.9, -3.6, 2.2, -0.4, 3.2)])
               + shape(head, [("M", -19.4, -3.1), ("L", -18.6, -2.7)]), 0.6, 0.9)
    art.stroke(SI_CRUST, shape(head, [("M", -20.6, -2.8), ("C", -19.6, -4.1, -18, -3.9, -16.6, -3.5), ("C", -13.6, -2.8, -11, -3.0, -9, -3.8),
                                     ("C", -6.6, -4.8, -5.4, -7.0, -3.0, -7.4)]), 0.7, 0.85)
    art.fill(SI_HIDE, circle(head(-3.6, -5.2), 2.1))
    eyes(art, SI_EYE, [head(-3.7, -5.2)], 2.8, 1.25)
    art.fill(SI_MOUTH, capsule(head(-3.8, -6.1), head(-3.8, -4.3), 0.32, 0.32))

    leg(0.2, 1.0, SI_SALT, math.sin(phase - 1.0))
    leg(0.7, 1.0, SI_SALT, math.sin(phase - 2.0))
    wing(near, SI_NEAR_WING, 0.86, True)

    # Glints where the crust catches the light, each flashing in its own turn.
    glints = [on(0.1, 0.6), on(0.24, 0.2), on(0.42, 0.75), on(0.6, 0.3), on(0.8, 0.5), head(-14, -2.0), tail(8 * wide, -8), far(27, 0.4)]
    for k, (gx, gy) in enumerate(glints):
        flash = max(0.0, math.sin(phase + 2.4 * k)) ** 2
        if flash > 0.15:
            s = 2.2 * flash
            art.stroke("#FFFFFF", f"M{f(gx - s)},{f(gy)}L{f(gx + s)},{f(gy)}M{f(gx)},{f(gy - s)}L{f(gx)},{f(gy + s)}", 0.5, round(0.4 + 0.55 * flash, 2))
    return art


# ---- Hoop snake ---------------------------------------------------------------------------------
# A snake with its tail in its mouth, rolling along like a wheel. One full stride is one turn, so
# the stride is the hoop's circumference. Bands round the body and the head turning over show the roll.

HOOP_BAND = "#272017"
HOOP_BELLY = "#6A5D46"


@coat("#3E3426", "#2C251B", "#5A4E3C")
def hoop_snake(phase):
    art = Art()
    r = 26.0
    width = 7.0
    cx, cy = 50.0, GROUND - r - width / 2
    # Rolling left, the top of the hoop moves left: the body turns anticlockwise on screen.
    turn = phase

    def at(theta, rad=r):
        return (cx + rad * math.cos(theta), cy - rad * math.sin(theta))

    art.stroke(INK, circle((cx, cy), r), width)
    # The pale belly scales on the inside of the hoop.
    art.stroke(HOOP_BELLY, circle((cx, cy), r - width / 2 + 0.7), 1.0, 0.8)
    # Dark bands every so often round the body, turning with it.
    bands = ""
    for k in range(14):
        t = turn + k * 2 * math.pi / 14 + 0.25
        a, b = at(t, r - width / 2 + 0.9), at(t, r + width / 2 - 0.4)
        bands += f"M{f(a[0])},{f(a[1])}L{f(b[0])},{f(b[1])}"
    art.stroke(HOOP_BAND, bands, 1.6, 0.9)
    # The head bites down on the tail. It's a little wider than the body, with a stinger on the
    # tail's tip poking out past the jaw.
    h = turn + math.pi * 0.5
    head_pts = [at(h + d, r + o) for d, o in ((-0.05, -4.6), (0.08, -5.0), (0.2, -3.8), (0.27, -0.5), (0.2, 3.6), (0.08, 5.0), (-0.05, 4.6))]
    art.fill(INK, poly(head_pts))
    tip_base, tip = at(h + 0.27, r + 0.5), at(h + 0.38, r + 1.2)
    art.fill("#2A2620", poly([at(h + 0.26, r - 1.2), tip, at(h + 0.26, r + 2.0)]))
    art.stroke(DETAIL, segment(tip_base, tip, 0, 1), 0.5, 0.8)
    eye = at(h + 0.17, r + 2.2)
    eyes(art, "#E8C24A", [eye], 1.3, 0.55)
    # Moonlight along the upper left of the hoop, which stays put while the body turns under it.
    moon = "M" + "L".join(f"{f(x)},{f(y)}" for x, y in (at(math.radians(a), r + width / 2 - 0.6) for a in range(95, 200, 5)))
    art.stroke(MOON, moon, 0.8, 0.45)
    return art


# ---- Hidebehind ---------------------------------------------------------------------------------
# It's never seen in the open: it keeps a trunk between itself and whoever's looking. Long fingers
# hook round the edge of a dead snag; then a gaunt, narrow-skulled thing tips out from behind it,
# slowly, holds still to look with pale, wide-set eyes, and snaps back. Only the fingers stay.

SNAG = "#2B2722"
SNAG_DETAIL = "#3E3830"
SNAG_BARK = "#1E1B17"
HIDEBEHIND_EYE = "#CFC8B0"


def hidebehind(phase):
    art = Art()
    edge = 50.0  # the trunk's left edge
    # Hidden, a slow creep out, a long still look, then a quick snap back behind the trunk. The cycle
    # starts partway through the look, so the first frame (the website's still) shows it peering out.
    t = (phase / (2 * math.pi) + 0.6) % 1.0
    lean = smooth(0.08, 0.42, t) * (1 - smooth(0.74, 0.84, t))
    # It swings out round a fixed pivot at the hips, which stay hidden behind the trunk, so the whole
    # body rotates out past the edge like a door opening. The head goes with it, canted over, and turns
    # to face the watcher as it comes.
    hip = (edge + 6, 62.0)
    torso = Frame(hip, 30 * lean)
    head = Frame(torso(-1.5, -38), 22 * lean)
    turn = smooth(0.45, 1.0, lean)

    def scaled(fr, cmds, k=0.8):
        return shape(fr, [(c[0], *[v * k for v in c[1:]]) for c in cmds])

    body = shape(torso, [
        ("M", -2.6, 0), ("C", -2.2, -6, -2.4, -11, -3.4, -16), ("C", -4.4, -22, -4.8, -28, -4.4, -32),
        ("C", -4, -34.5, -2.6, -36, -1.6, -36.5), ("L", 1.2, -36), ("C", 3, -33, 3.6, -26, 3.4, -18),
        ("C", 3.2, -10, 3, -4, 2.6, 0), ("Z",),
    ])
    skull = scaled(head, [
        ("M", 2, -1), ("C", 3.8, -6, 3.6, -13, 0.5, -16.5), ("C", -2.5, -18.5, -5.6, -16.5, -6.4, -12.5),
        ("L", -7.2, -10.4), ("L", -6.3, -9.4), ("C", -6.9, -7, -6.9, -4, -6.2, -1),
        ("C", -5.8, 1.2, -5.2, 3, -4.2, 3.6), ("C", -2.6, 3.4, -1, 1.2, 0, -0.5), ("Z",),
    ])
    neck_bone = capsule(torso(-0.4, -33), head(0.2, -1.2), 2.1, 1.7)
    # One long leg down to the ground behind the roots, its knee to the front.
    knee = (edge + 3 - 4 * lean, 78.0)
    ankle = (edge + 1.5 - 2.5 * lean, 92.5)
    leg = capsule(hip, knee, 2.4, 1.5) + capsule(knee, ankle, 1.5, 1.0) + capsule(ankle, (ankle[0] - 4, 94.2), 0.9, 0.6)
    # Both arms reach round behind the trunk, so only the hands come past its edge.
    shoulder = torso(-1.5, -31)
    # Swung out, the high arm crosses the gap, bent at the elbow, up to its grip on the bark.
    high_elbow = (edge + 3 - 6.5 * lean, 30 - 1.5 * lean)
    high_arm = capsule(shoulder, high_elbow, 1.6, 1.2) + capsule(high_elbow, (edge - 0.3, 22.5), 1.2, 1.0)
    low_arm = capsule(shoulder, (edge + 3.5, 44), 1.6, 1.2) + capsule((edge + 3.5, 44), (edge - 0.3, 50), 1.2, 1.0)
    # Ribs, faint, down the side that shows.
    ribs = "".join(shape(torso, [("M", -4.2 + 0.25 * k, -28 + 3 * k), ("Q", -2.5, -27 + 3 * k, -0.5, -25.8 + 3 * k)])
                   for k in range(4))
    art.fill(FAR, leg + low_arm)
    art.fill(INK, body + neck_bone + skull + high_arm)
    if lean > 0.3:
        art.stroke(DETAIL, ribs, 0.5, round(0.7 * smooth(0.3, 0.7, lean), 2))

    # The snag: a broken, barkless trunk with a jagged top, drawn over the creature.
    trunk = poly([(edge, 95), (edge + 1, 60), (edge + 0.5, 30), (edge + 1.5, 10), (edge + 3, 6), (edge + 4.5, 11),
                  (edge + 6, 4), (edge + 8, 9), (edge + 10, 7), (edge + 11.5, 12), (edge + 12, 35), (edge + 13, 70),
                  (edge + 15, 95)])
    root = poly([(edge - 3, 95), (edge + 1, 86), (edge + 3, 95)]) + poly([(edge + 12, 95), (edge + 14, 85), (edge + 19, 95)])
    stub = poly([(edge + 11.8, 36), (edge + 17, 32.5), (edge + 17.6, 34), (edge + 12.2, 40)])
    art.fill(SNAG, trunk + root + stub)
    # What's left of the bark, a dark strip down the far side, and a knot hole.
    art.fill(SNAG_BARK, poly([(edge + 11.4, 14), (edge + 9.5, 30), (edge + 10.2, 52), (edge + 11.5, 74),
                              (edge + 14.2, 93), (edge + 13, 70), (edge + 12, 35)]))
    art.fill(SNAG_BARK, circle((edge + 6.5, 66), 1.3))
    cracks = "".join(f"M{f(edge + x)},{f(y0)}L{f(edge + x + 0.6)},{f(y1)}" for x, y0, y1 in
                     ((4, 14, 40), (7.5, 22, 62), (3, 55, 80), (6, 72, 93)))
    art.stroke(SNAG_DETAIL, cracks, 0.7, 0.9)
    art.stroke(MOON, "M{0},{1}L{2},{3}L{4},{5}".format(f(edge + 0.6), "88", f(edge + 1.1), "60", f(edge + 0.8), "30"), 0.7, 0.35)

    # Long, jointed fingers over the front of the bark: always on the high hand, and on the low one
    # once it's leaning out. Hidden, they draw back to the first knuckle.
    def fingers(y, count, reach_out):
        out = ""
        for k in range(count):
            fy = y + k * 1.9
            knuckle = (edge + 0.5, fy)
            mid = (edge + 1.5 + 2.8 * reach_out, fy - 0.6 + 0.2 * k)
            tip = (mid[0] + 2.4 * reach_out, mid[1] + 1.4 * reach_out)
            out += capsule(knuckle, mid, 0.75, 0.6) + capsule(mid, tip, 0.6, 0.4)
        return out

    art.fill(INK, capsule((edge - 1, 22.5), (edge + 1, 23.5), 1.6, 1.4) + fingers(20.5, 4, 0.55 + 0.45 * lean))
    if lean > 0.3:
        art.fill(INK, capsule((edge - 1, 49.5), (edge + 1, 50.5), 1.5, 1.3) + fingers(48.0, 3, smooth(0.3, 0.7, lean)))

    # Moonlight down the brow, cheek and shoulder, once there's any of it out past the trunk.
    if lean > 0.3:
        a = round(0.45 * smooth(0.3, 0.7, lean), 2)
        art.stroke(MOON, scaled(head, [("M", 0, -16.8), ("C", -2.8, -18.2, -5.6, -16.2, -6.4, -12.5), ("L", -7.2, -10.4)]), 0.6, a)
        art.stroke(MOON, shape(torso, [("M", -2, -36), ("C", -4, -34.5, -4.6, -31, -4.4, -28)]), 0.6, a)
        # Pale eyes, wide-set: the far one just shows past the bridge as the head turns to look.
        e = smooth(0.35, 0.75, lean)
        # Side-on only the near eye shows; as it turns to face out the far one comes round the bridge.
        near_eye, far_eye = head(-4.4 + 0.4 * turn, -6.7), head(-2.6 + 1.6 * turn, -7.0)
        art.fill(HIDEBEHIND_EYE, circle(near_eye, 1.4), round(0.12 * e, 2))
        art.fill(HIDEBEHIND_EYE, circle(near_eye, 0.75), round(0.95 * e, 2))
        art.fill(HIDEBEHIND_EYE, circle(far_eye, 0.45 + 0.25 * turn), round(0.8 * turn, 2))
    return art


# ---- Tommyknocker -------------------------------------------------------------------------------
# A little miner's ghost, half a man's height: big head, long beard, a pointed hood, a short pick over
# its shoulder and a lantern swinging from its forward hand.

KNOCKER_LAMP = "#F2C14E"
KNOCKER_COAT = "#4A3C2D"
KNOCKER_COAT_FAR = "#382E23"
KNOCKER_TROUSERS = "#35302A"
KNOCKER_HOOD = "#6A3A28"
KNOCKER_SKIN = "#8A6A52"
KNOCKER_BEARD = "#8A857A"
KNOCKER_BEARD_DETAIL = "#68635A"
KNOCKER_IRON = "#26221D"


def tommyknocker(phase):
    thigh, shin = 9.0, 8.5
    near_leg = biped_leg((0, 0), phase, thigh, shin, 26, 10, 50, lean=2)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 26, 10, 50, lean=2)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 2.0, 5.0, 2.6)
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (52.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    rock = 2.5 * math.sin(2 * phase)
    torso = Frame(hip, 6 + rock)
    shoulder = torso(-1, -13)
    head = Frame(torso(-2, -17), -4 + 2 * math.sin(2 * phase + 0.8))
    art = Art()

    def leg_parts(leg, foot, color):
        _, knee, _, ankle, _ = leg
        k, a = place(knee), place(ankle)
        h = place((0, 0))
        art.fill(color, capsule(h, k, 3.6, 2.6) + capsule(k, a, 2.6, 2.0) + foot_path([place(p) for p in foot]))

    # The far arm carries a short pick over the shoulder.
    grip = torso(4, -7)
    art.fill(KNOCKER_COAT_FAR, capsule(shoulder, grip, 2.4, 1.8))
    leg_parts(far_leg, feet[1], "#2A2621")
    handle_top = torso(10, -24)
    art.stroke("#2C251C", segment(grip, handle_top, -0.2, 1.0), 1.3)
    art.fill(KNOCKER_IRON, shape(Frame(handle_top, 6 + rock), [("M", -7, 1.5), ("C", -3, -1.5, 3, -1.5, 7, 2.5), ("L", 6.5, 3.2), ("C", 3, 1, -3, 1, -6.8, 2.6), ("Z",)]))

    body = shape(torso, [
        ("M", 5, 2), ("C", 7, -4, 7, -10, 5, -14), ("C", 2, -17, -4, -17, -7, -14),
        ("C", -9, -10, -8.5, -4, -6, 2), ("Z",),
    ])
    hood = shape(head, [
        ("M", 6, 1), ("C", 7, -5, 6, -9, 4, -11), ("C", 8, -11, 11, -8, 12, -3),
        ("C", 9, -6, 6, -8, 1, -13.5), ("C", -4, -13, -8.5, -8, -8, -3), ("Z",),
    ])
    face = shape(head, [("M", -8.5, -6), ("C", -9.5, -4, -9.5, -2, -8, -1), ("L", -5, -1), ("L", -5, -6), ("Z",)])
    # A long beard down to the belt, stirring as it walks.
    sway = 1.2 * math.sin(2 * phase + 1.2)
    beard = shape(head, [("M", -8.5, -1.5), ("C", -10, 3, -9 + sway, 9, -6 + sway, 13), ("C", -3, 9, -1, 4, 1, -1), ("Z",)])
    art.fill(KNOCKER_COAT, body)
    art.fill(KNOCKER_HOOD, hood)
    art.fill(KNOCKER_SKIN, face)
    art.fill(KNOCKER_BEARD, beard)
    art.stroke(KNOCKER_BEARD_DETAIL, "".join(shape(head, [("M", -7 + d, 0), ("Q", -7.5 + d + sway * 0.5, 6, -6 + d + sway, 11)]) for d in (0, 2.2)), 0.5, 0.9)
    art.stroke(KNOCKER_IRON, shape(torso, [("M", -7.5, -3), ("L", 5.5, -3)]), 1.0, 0.9)

    leg_parts(near_leg, feet[0], KNOCKER_TROUSERS)
    # The near arm hangs forward holding the lantern, which swings on its bail.
    swing = 14 * math.sin(phase + math.pi)
    elbow = ray(shoulder, -18 + swing * 0.6, 6.5)
    hand = ray(elbow, -30 + swing * 0.6, 6)
    art.fill(KNOCKER_COAT, capsule(shoulder, elbow, 2.4, 1.9) + capsule(elbow, hand, 1.9, 1.6))
    lamp_angle = -swing * 0.4
    lamp = Frame(ray(hand, lamp_angle, 3.5), lamp_angle)
    art.stroke(KNOCKER_IRON, segment(hand, lamp(0, 0), 0, 1), 0.5)
    art.fill(KNOCKER_LAMP, circle(lamp(0, 3.4), 6.5), 0.22)
    art.fill(KNOCKER_IRON, shape(lamp, [("M", -2.2, 0), ("L", 2.2, 0), ("L", 2.6, 1.2), ("L", -2.6, 1.2), ("Z",),
                               ("M", -2.4, 5.6), ("L", 2.4, 5.6), ("L", 2.8, 6.8), ("L", -2.8, 6.8), ("Z",)]))
    art.fill(KNOCKER_LAMP, shape(lamp, [("M", -1.8, 1.2), ("L", 1.8, 1.2), ("L", 2.1, 5.6), ("L", -2.1, 5.6), ("Z",)]))
    art.stroke(MOON, "".join([
        shape(head, [("M", -5, -11.5), ("C", -2, -13.5, 2, -13.5, 4.5, -11)]),
        shape(torso, [("M", -7, -13), ("C", -8.6, -9, -8.4, -4, -6.6, 1)]),
    ]), 0.6, 0.45)
    eyes(art, KNOCKER_LAMP, [head(-6.8, -4.2)], 1.3, 0.5)
    return art


# ---- Pukwudgie ----------------------------------------------------------------------------------
# The little people of southeastern Massachusetts: two or three feet tall, grey-skinned, with a big
# hooked nose, big pointed ears and long thin fingers, and seen from behind, more like a porcupine
# than a man, so a ridge of long quills runs from the crown down the back. It walks with a forward
# stoop, the quills lifting and settling with each step, and a small pale light, the kind they lead
# walkers astray with, drifts low ahead of it.

PUK = "#7E7B73"
PUK_FAR = "#605E58"
PUK_SHADE = "#69665F"
PUK_DETAIL = "#4C4A45"
PUK_QUILL = "#B3AE9F"
PUK_QUILL_FAR = "#8C887C"
PUK_QUILL_TIP = "#2E2C29"
PUK_MOON = "#C9C4B6"
PUK_EYE = "#D9C27A"
PUK_WISP = "#DDEBD2"


def puk_spine(root, angle, length, width):
    """One quill: a needle tapering from a round base to a point, and the length of its dark tip."""
    tip = ray(root, angle, length)
    side = ray((0, 0), angle + 90, width / 2)
    base = poly([(root[0] + side[0], root[1] + side[1]), tip, (root[0] - side[0], root[1] - side[1])])
    dark_from = ray(root, angle, length * 0.72)
    w2 = width * 0.14
    side2 = ray((0, 0), angle + 90, w2)
    dark = poly([(dark_from[0] + side2[0], dark_from[1] + side2[1]), tip,
                 (dark_from[0] - side2[0], dark_from[1] - side2[1])])
    return base, dark


def pukwudgie(phase):
    thigh, shin = 8.0, 7.5
    near_leg = biped_leg((0, 0), phase, thigh, shin, 26, 12, 50, lean=5)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 26, 12, 50, lean=5)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 1.5, 4.6, 2.0)
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (54.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    rock = 2.0 * math.sin(2 * phase)
    lean = 18 + rock
    torso = Frame(hip, lean)
    shoulder = torso(-2.5, -12.5)
    head = Frame(torso(-4.5, -15.5), 4 + 2.5 * math.sin(2 * phase + 0.8))
    bristle = 3.0 * math.sin(2 * phase + 1.6)  # the quills lift and settle with each step
    art = Art()

    # The light it leads walkers with, drifting low out ahead.
    wisp = (16 + 1.5 * math.sin(phase), 74 + 2.2 * math.sin(2 * phase + 0.5))
    art.fill(PUK_WISP, circle(wisp, 6.0), 0.12)
    art.fill(PUK_WISP, circle(wisp, 3.0), 0.3)
    art.fill(PUK_WISP, circle(wisp, 1.4), 0.9)

    def leg_parts(leg, foot, color, near):
        _, knee, _, ankle, _ = leg
        k, a = place(knee), place(ankle)
        h = place((0, 0))
        # Thin, knobbly legs: a bony knee, a stick of a shin, and a long, splay-toed foot.
        art.fill(color, capsule(h, k, 3.0, 1.9) + capsule(k, a, 1.7, 1.2) + circle(k, 2.0))
        fp = [place(p) for p in foot]
        heel, toe = fp[0], fp[3]
        art.fill(color, capsule(a, heel, 1.3, 1.1) + capsule(heel, toe, 1.2, 0.7))
        toes = "".join(segment(toe, (toe[0] - 1.8, toe[1] + dy), 0, 1) for dy in (-0.6, 0.4))
        art.stroke(color, toes, 0.7)
        if near:
            art.stroke(PUK_DETAIL, side_stroke(k, a, 1.7, 0.2, 0.8, 1, 0.5), 0.4, 0.6)

    def arm(swing, color, r, near):
        elbow = ray(shoulder, swing * 0.7 - 4, 7.5)
        wrist = ray(elbow, swing * 1.1 + 12, 7.5)
        art.fill(color, capsule(shoulder, elbow, r, r * 0.65) + circle(elbow, r * 0.75)
                 + capsule(elbow, wrist, r * 0.65, r * 0.5))
        # Four long, jointed fingers, hanging slack and curling at the ends.
        a = swing * 1.1 + 12
        fingers = ""
        for s in (-18, -6, 6, 18):
            j = ray(wrist, a + s, 3.4)
            fingers += segment(wrist, j, 0, 1) + segment(j, ray(j, a + s - 30, 2.6), 0, 1)
        art.stroke(color, fingers, 0.75 if near else 0.65)
        if near:
            # A line down the back of the arm so it reads against the body.
            art.stroke(PUK_DETAIL, side_stroke(shoulder, elbow, r, 0.25, 1.0, -1, 0.3)
                       + side_stroke(elbow, wrist, r * 0.65, 0.0, 0.85, -1, 0.25), 0.45, 0.8)

    swing = 22 * math.sin(phase)
    arm(-swing, PUK_FAR, 1.8, False)
    leg_parts(far_leg, feet[1], PUK_FAR, False)

    # The quills, in two layers: a darker far row behind, then the near row, raked back from the
    # crown down to the rump, longest over the shoulders.
    def quill_row(count, offset, shade, scale, width):
        bases, tips = "", ""
        for i in range(count):
            t = (i + offset) / count
            if t < 0.18:
                root = head(3.0 - 2 * t, -10.5 + 30 * t)
            else:
                u = (t - 0.18) / 0.82
                root = torso(5.2 - 1.5 * u, -15.5 + 16.5 * u)
            angle = -(88 - 50 * t) - bristle * (1 - 0.5 * t) + lean
            length = (8.0 + 6.5 * math.sin(math.pi * min(1.0, t * 1.4 + 0.1))) * scale
            length *= 1.0 if i % 3 else 0.8
            b, d = puk_spine(root, angle, length, width)
            bases += b
            tips += d
        art.fill(shade, bases)
        art.fill(PUK_QUILL_TIP, tips)

    quill_row(15, 0.5, PUK_QUILL_FAR, 0.92, 1.3)

    body = shape(torso, [
        ("M", 4.5, 2), ("C", 7.5, -3, 7.5, -10, 5, -14.5), ("C", 2.5, -17.5, -3, -17.5, -6, -14),
        ("C", -9, -10, -9.5, -4, -6.5, 2), ("Z",),
    ])
    belly = shape(torso, [("M", -6.5, 1.5), ("C", -9.4, -3.5, -9, -8, -7.2, -11), ("C", -5.5, -7, -4.5, -2, -3, 1.8), ("Z",)])
    art.fill(PUK, body)
    art.fill(PUK_SHADE, belly)
    # Loose, wrinkled skin at the neck and belly.
    art.stroke(PUK_DETAIL, "".join([
        shape(torso, [("M", -6.8, -12.8), ("C", -5, -12, -3.5, -12.4, -2.2, -13.6)]),
    ]), 0.45, 0.7)

    quill_row(13, 0.0, PUK_QUILL, 1.0, 1.5)

    # The head: a high, bald, wrinkled dome, a heavy brow, a long nose hooked down over a wide thin
    # mouth, and a small pointed chin.
    skull = shape(head, [
        ("M", 4.5, 1), ("C", 7, -3.5, 6.5, -10.5, 1.5, -12.5), ("C", -3, -14, -7.5, -11, -8.2, -7.5),
        ("C", -9.4, -6.6, -11.6, -5.6, -13.2, -3.6),         # bridge of the nose, running out
        ("C", -14.6, -1.8, -14.2, 0.8, -12.8, 1.6),          # hooked down at the tip
        ("C", -12, 2, -11.2, 1.2, -11, 0.2),
        ("C", -10.6, -0.6, -10, -0.8, -9.6, -0.6),
        ("L", -9.2, -0.6), ("C", -9, 0.6, -8.8, 1.4, -8.2, 2.2),  # upper lip
        ("C", -8.6, 3, -8.4, 4.2, -7, 4.4),                  # the chin
        ("C", -4, 4.6, 0.5, 3.6, 4.5, 1), ("Z",),
    ])
    ear = shape(head, [("M", 0.2, -6.8), ("C", 3, -10.5, 9, -12, 14, -11.2), ("L", 12.4, -9.8),
                       ("C", 10.5, -7, 6.5, -3.5, 2.2, -2.4), ("Z",)])
    inner = shape(head, [("M", 2.4, -6), ("C", 5, -8.6, 8.5, -9.8, 11.6, -10.2), ("C", 8.6, -7.6, 5.4, -5, 2.8, -4), ("Z",)])
    art.fill(PUK, skull)
    art.fill(PUK, ear)
    art.fill(PUK_DETAIL, inner, 0.7)
    art.fill(PUK_SHADE, shape(head, [("M", -7.6, -7.4), ("C", -6.4, -8.6, -3.6, -8.8, -2.4, -7.2),
                                     ("C", -3.6, -6.2, -6, -6, -7.6, -7.4), ("Z",)]))
    art.stroke(PUK_DETAIL, "".join([
        shape(head, [("M", -8, -7.9), ("C", -6.5, -9, -3.8, -9.2, -2.2, -7.6)]),       # brow ridge
        shape(head, [("M", -12, -0.6), ("C", -11.4, -0.2, -11, -0.4, -10.8, -1)]),       # nostril
        shape(head, [("M", -8.6, 1.6), ("C", -6.4, 2.2, -3.8, 2, -1.8, 0.8)]),         # mouth
        shape(head, [("M", -1.8, 0.8), ("C", -1.2, 1.6, -1.4, 2.6, -2.2, 3.2)]),        # jowl
        shape(head, [("M", -2.8, -4.6), ("C", -1.6, -3.8, -1.4, -2.4, -2, -1.4)]),      # cheek
    ]), 0.45, 0.85)

    art.stroke(PUK_DETAIL, "".join([
        shape(head, [("M", -5.6, -11.2), ("C", -3.6, -11.9, -1.6, -12, 0.2, -11.6)]),
        shape(head, [("M", -6.2, -10), ("C", -4.6, -10.6, -3, -10.7, -1.4, -10.4)]),
    ]), 0.35, 0.45)

    leg_parts(near_leg, feet[0], PUK, True)
    arm(swing, PUK, 2.0, True)
    art.stroke(PUK_MOON, "".join([
        shape(head, [("M", -8, -8.4), ("C", -6, -12, -1.5, -13.4, 2, -12.2)]),
        shape(head, [("M", -11.6, -5), ("C", -13, -3.6, -13.6, -2, -13.4, -0.6)]),
        shape(torso, [("M", -6.4, -13.2), ("C", -8.6, -9.5, -9, -4, -6.8, 1)]),
    ]), 0.55, 0.5)
    eyes(art, PUK_EYE, [head(-5.2, -5.6)], 1.2, 0.5)
    return art

# ---- Caiman -------------------------------------------------------------------------------------
# A small crocodilian doing the "high walk" it uses on land: belly carried clear of the ground on
# legs tucked under it, a long flat snout with the teeth showing along the jaw line, eyes raised on
# top of the head with the bony ridge between them that gives the spectacled caiman its name, rows of
# bony scutes down the back, and a heavy tail with a double crest that merges into one, swinging as
# it goes and dragging its tip.

CAIMAN = "#32341F"
CAIMAN_FAR = "#40422B"
CAIMAN_DETAIL = "#4A4C34"
CAIMAN_BELLY = "#6E6B4A"
CAIMAN_MOON = "#A9AC92"


def caiman(phase):
    art = Art()
    rise = 0.4 * math.sin(2 * phase)
    dy = rise
    sway = math.sin(phase)

    def leg(root, ph, color, fore):
        # Each foot is down for most of the stride and moves back steadily while it is, then swings
        # forward. Elbows point back and knees forward, splayed a little out from the body.
        fwd, lift = foot_cycle(ph, 13, 2.8, duty=0.7)
        foot = (root[0] - fwd - (1.5 if fore else 0.5), GROUND - 1.4 - lift)
        ankle = (foot[0] + (0.8 if fore else 2.2), foot[1] - 1.6)
        joint = reach(root, ankle, 6.0 if fore else 6.8, 6.0, 1 if fore else -1)
        art.fill(color, capsule(root, joint, 3.0 if fore else 3.8, 2.3) + capsule(joint, ankle, 2.3, 1.7))
        # The foot: a small hand in front, a longer webbed foot behind, with splayed clawed toes.
        n, length = (4, 2.6) if fore else (3, 3.6)
        toes = ""
        for k in range(n):
            spread = (k - (n - 1) / 2) * (1.1 if fore else 0.9)
            toes += f"M{f(ankle[0])},{f(ankle[1])}L{f(foot[0] - length + spread)},{f(foot[1] + 1.2)}"
        art.stroke(color, toes, 1.0)
        art.fill(color, circle((ankle[0] - 0.4, ankle[1] + 0.6), 1.5))
        return joint, ankle

    shoulder, hip = (30, 82.5 + dy), (56, 81.5 + dy)
    leg(shoulder, phase + math.pi * 1.5, CAIMAN_FAR, True)
    leg(hip, phase + math.pi, CAIMAN_FAR, False)

    # The tail: thick at the hips, thinning to a point that drags, swinging with the stride.
    tail = []
    for k in range(17):
        t = k / 16
        x = 61 + 36 * t
        y = 81.9 + dy * (1 - t) + 10.4 * t ** 1.4 + sway * 1.4 * t * t
        tail.append((x, y, 4.7 * (1 - t) ** 0.9 + 0.4))
    art.fill(CAIMAN, poly([(x, y - r) for x, y, r in tail] + [(x, y + r) for x, y, r in reversed(tail)]))
    # The crest: two rows of scutes near the hips, merging into one taller row down the tail.
    crest = ""
    for k, (x, y, r) in enumerate(tail[1:15], 1):
        h = 1.0 + 1.2 * (k / 15) if k > 6 else 1.1
        crest += poly([(x - 1.0, y - r + 0.4), (x - 0.1, y - r - h), (x + 0.9, y - r + 0.4)])
        if k <= 6:
            crest += poly([(x + 0.2, y - r + 0.9), (x + 1.1, y - r - 0.6), (x + 2.0, y - r + 0.9)])
    art.fill(CAIMAN, crest)
    # Dark bands across the tail, and its paler underside.
    art.stroke(CAIMAN_DETAIL, "".join(segment((x - 0.6, y - r + 0.6), (x + 0.6, y + r - 0.6), 0, 1)
                                      for x, y, r in tail[3:15:2]), 0.8, 0.55)
    art.stroke(CAIMAN_BELLY, "M" + "L".join(f"{f(x)},{f(y + r - 0.5)}" for x, y, r in tail[:10]), 0.9, 0.6)

    # The body: a long low barrel, flat along the back.
    body = path([
        ("M", 20, 81.5), ("C", 24, 76.4, 34, 75.6, 44, 75.6), ("C", 53, 75.6, 59, 75.8, 63, 77.4),
        ("L", 63.5, 86.5), ("C", 55, 88.6, 37, 88.8, 27, 87.4), ("C", 22.5, 86.8, 20, 85, 20, 81.5), ("Z",),
    ], 0, dy)
    # The head: a broad skull, eyes raised on top, a long snout tapering to the nostrils at the tip.
    head = path([
        ("M", 25, 79), ("C", 21, 77.4, 18, 77.4, 14.5, 78.4), ("L", 6, 80.2), ("C", 3.6, 80.6, 2.4, 82, 3.2, 83.4),
        ("L", 13.5, 84.6), ("C", 18, 85.4, 22, 86, 26, 85.6), ("Z",),
    ], 0, dy)
    bumps = circle((16, 77.9 + dy), 1.7) + circle((4.6, 80.4 + dy), 1.0)
    art.fill(CAIMAN, body + head + bumps)
    # The paler belly and throat.
    art.fill(CAIMAN_BELLY, path([("M", 4, 83.6), ("L", 13.5, 84.7), ("C", 18, 85.4, 22, 86, 27, 87.2),
                                 ("C", 37, 88.6, 55, 88.4, 63.4, 86.4), ("L", 63.3, 85.2), ("C", 55, 87, 37, 87.2, 27, 85.8),
                                 ("C", 22, 84.8, 18, 84.2, 13.5, 83.6), ("Z",)], 0, dy), 0.6)
    # The jaw line, curving up at the back in the crocodilian grin, with teeth along it.
    art.stroke(CAIMAN_DETAIL, path([("M", 3.6, 82.4), ("L", 14, 83), ("Q", 18.5, 83.2, 21.5, 81.6)], 0, dy), 0.7, 0.9)
    art.fill("#D9D2BF", "".join(poly([(x - 0.4, y), (x + (0.1 if up else 0), y + (-1.0 if up else 1.0)), (x + 0.4, y)])
                                for x, y, up in ((5.5, 82.5 + dy, False), (8, 82.6 + dy, True), (10.5, 82.8 + dy, False),
                                                 (13, 82.95 + dy, True), (16, 83.05 + dy, False))), 0.85)
    # The bony ridge between the eyes, and rows of scutes down the back and flank.
    art.stroke(CAIMAN_DETAIL, path([("M", 14.2, 78.6), ("Q", 12.8, 79, 11.6, 79.4)], 0, dy), 0.7, 0.9)
    art.fill(CAIMAN, "".join(poly([(x - 1.0, 76.1 + dy + max(0, x - 53) * 0.14), (x, 74.4 + dy + max(0, x - 53) * 0.14),
                                   (x + 1.0, 76.1 + dy + max(0, x - 53) * 0.14)]) for x in range(27, 62, 3)))
    art.stroke(CAIMAN_DETAIL, "".join(segment((x - 0.8, 79.4 + dy + (0.5 if x % 2 else 0)), (x + 0.8, 79.4 + dy + (0.5 if x % 2 else 0)), 0, 1)
                                      for x in range(29, 61, 3))
               + "".join(segment((x - 0.7, 82.2 + dy), (x + 0.7, 82.2 + dy), 0, 1) for x in range(31, 59, 4)), 1.1, 0.8)

    hk, ha = leg(hip, phase, CAIMAN, False)
    fe, fa = leg(shoulder, phase + math.pi * 0.5, CAIMAN, True)

    art.stroke(CAIMAN_MOON, "".join([
        path([("M", 3.4, 81.2), ("L", 6, 80.4), ("L", 14.2, 78.5), ("C", 17, 77.6, 21, 77.4, 24.5, 78.8)], 0, dy),
        path([("M", 24, 77.6), ("C", 32, 75.8, 42, 75.7, 52, 75.8)], 0, dy),
        side_stroke(hip, hk, 3.8, 0.2, 0.8, 1, inset=0.5),
        side_stroke(fe, fa, 2.3, 0.1, 0.8, 1, inset=0.5),
    ]), 0.6, 0.45)
    # Eyes raised on top of the head, shining back.
    eyes(art, "#E3A83A", [(16, 77.6 + dy)], 1.5, 0.65)
    return art


# ---- Kraken -------------------------------------------------------------------------------------
# A giant squid at the surface: the water heaves in a dark swell and long arms rise out of it,
# curling and uncurling, suckers along their inner edges. It never comes out any further than that.

KRAKEN = "#1A0F12"
KRAKEN_DETAIL = "#3C2328"
SWELL = "#141A1C"


def kraken(phase):
    art = Art()
    base_y = GROUND - 6.0

    def arm(root_x, lean, length, ph, width, color):
        # Each arm is a chain of short bones that curl more towards the tip, waving in its own time.
        pts = [(root_x, base_y)]
        angle = 180 + lean
        n = 16
        for k in range(n):
            t = k / (n - 1)
            angle += (2.5 + 9 * t * t) * math.sin(ph - t * 2.2) + lean * 0.05
            pts.append(ray(pts[-1], angle, length / n))
        shape_ = "".join(capsule(pts[k], pts[k + 1], width * (1 - k / n) + 0.4, width * (1 - (k + 1) / n) + 0.4) for k in range(n))
        art.fill(color, shape_)
        return pts

    arms = [
        (34, 18, 52, phase, 3.2, KRAKEN_DETAIL),
        (64, -20, 48, phase + 2.1, 3.0, KRAKEN_DETAIL),
        (42, 6, 72, phase + 0.9, 4.0, KRAKEN),
        (56, -8, 64, phase + 3.4, 3.8, KRAKEN),
        (49, -2, 40, phase + 4.6, 3.4, KRAKEN),
    ]
    for root_x, lean, length, ph, width, color in arms:
        pts = arm(root_x, lean, length, ph, width, color)
        if color == KRAKEN:
            # Pale suckers along one edge of the nearer arms.
            dots = ""
            for k in range(2, len(pts) - 2, 2):
                (ax, ay), (bx, by) = pts[k], pts[k + 1]
                n_ = math.hypot(bx - ax, by - ay) or 1
                off = width * (1 - k / len(pts)) * 0.7
                dots += circle((ax - (by - ay) / n_ * off, ay + (bx - ax) / n_ * off), 0.45 + 0.4 * (1 - k / len(pts)))
            art.fill("#8C6E6A", dots, 0.8)
    # The swell where the body lies just under the surface.
    heave = 1.2 * math.sin(phase)
    swell = path([("M", 12, GROUND), ("C", 22, GROUND - 6 - heave, 38, GROUND - 9 - heave, 50, GROUND - 9 - heave),
                  ("C", 62, GROUND - 9 - heave, 78, GROUND - 6 - heave, 88, GROUND), ("Z",)])
    art.fill(SWELL, swell)
    ripples = "".join(path([("M", x0, GROUND - 0.6), ("Q", x0 + w / 2, GROUND - 2 - 0.6 * math.sin(phase + x0), x0 + w, GROUND - 0.6)])
                      for x0, w in ((4, 10), (86, 10), (20, 12), (68, 12)))
    art.stroke(MOON, ripples, 0.6, 0.35)
    art.stroke(MOON, path([("M", 24, GROUND - 5.6 - heave), ("C", 34, GROUND - 8.6 - heave, 44, GROUND - 9.2 - heave, 50, GROUND - 9.2 - heave)]), 0.6, 0.4)
    # One great eye, just breaking the surface.
    eyes(art, "#C9D7D2", [(46, GROUND - 6 - heave)], 2.4, 1.1)
    return art

# ---- Menehune -----------------------------------------------------------------------------------
# Two of the small people of Hawaiian tradition, walking one behind the other at night with stones
# for the wall they're building. Stocky and strong: broad shoulders, thick arms and legs, knees bent
# under the load, a malo at the waist, a face in profile under thick hair. The one in front carries
# a block of basalt up on its shoulder, steadied with both hands; the one behind hugs its stone to
# its chest. Shown as silhouettes, with the moon along the shoulders and the top of each stone.

STONE = "#47453F"
STONE_TOP = "#5E5B54"
STONE_DETAIL = "#2E2C28"
MALO = "#7A5B3B"  # a loincloth of kapa, bark cloth
MENEHUNE_SKIN = "#6B4A35"
MENEHUNE_SKIN_FAR = "#56392A"
MENEHUNE_BACK = "#5C3F2E"
MENEHUNE_BACK_FAR = "#4A3326"
MENEHUNE_HAIR = "#17130F"


def reach(a, b, l1, l2, bend=1.0):
    """
    The elbow or knee for a limb from a to b with bones l1 and l2. For a limb pointing down, `bend`
    1 puts the joint behind the line a→b (+x, as for an elbow) and -1 in front of it (as for a knee).
    """
    dx, dy = b[0] - a[0], b[1] - a[1]
    d = min(math.hypot(dx, dy), l1 + l2 - 1e-3) or 1e-6
    x = (d * d + l1 * l1 - l2 * l2) / (2 * d)
    h = math.sqrt(max(0.0, l1 * l1 - x * x))
    ux, uy = dx / d, dy / d
    return (a[0] + ux * x + uy * h * bend, a[1] + uy * x - ux * h * bend)


def menehune_one(art, phase, x, scale, color, far_color, carry):
    s = scale
    thigh, shin = 7.6 * s, 7.0 * s
    near = biped_leg((0, 0), phase, thigh, shin, 22, 16, 48, lean=3)
    far = biped_leg((0, 0), phase + math.pi, thigh, shin, 22, 16, 48, lean=3)
    near, far, feet = plant_feet(near, far, thigh, shin, 2.0 * s, 4.4 * s, 2.6 * s)
    hip = (x, GROUND - lowest(feet[0] + feet[1]))

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    # Leaning into the walk under the weight, rocking a little with each step.
    rock = 1.5 * math.sin(2 * phase)
    torso = Frame(hip, 8 + rock)
    shoulder = torso(-0.5 * s, -13 * s)
    head = Frame(torso(-1.8 * s, -15.5 * s), -6 + 1.5 * math.sin(2 * phase + 0.8))

    def leg_parts(leg, foot, c):
        _, knee, _, ankle, _ = leg
        h, k, a = place((0, 0)), place(knee), place(ankle)
        art.fill(c, capsule(h, k, 3.9 * s, 3.1 * s) + capsule(k, a, 3.0 * s, 2.1 * s) + foot_path([place(p) for p in foot]))
        return k, a

    def arm(c, hand, bend):
        elbow = reach(shoulder, hand, 6.6 * s, 6.2 * s, bend)
        art.fill(c, capsule(shoulder, elbow, 2.6 * s, 2.1 * s) + capsule(elbow, hand, 2.1 * s, 1.7 * s) + circle(hand, 1.9 * s))
        return elbow

    # The stone, a rough block of basalt, and where the hands hold it.
    # Up on the shoulder, it rests across the top of the back behind the head, the far hand reaching
    # round behind to steady it while the near arm swings with the stride. Hugged to the chest, it
    # sits in the crook of both arms.
    if carry == "shoulder":
        stone = Frame(torso(8 * s, -19 * s), 10 + rock)
        far_hand, far_bend = stone(5.2 * s, 1.4 * s), -1
        fwd = max(0.0, -math.sin(phase + math.pi))
        swing = -30 * math.sin(phase + math.pi)
        near_elbow = ray(shoulder, swing, 6.6 * s)
        near_hand, near_bend = ray(near_elbow, swing + 10 + 34 * fwd, 6.2 * s), 1
    else:
        stone = Frame(torso(-9.5 * s, -9.5 * s), -4 + rock)
        near_hand, far_hand = stone(0.5 * s, 3.8 * s), stone(-4.5 * s, 3.0 * s)
        near_bend, far_bend = -1, -1

    # Far side first: the far arm, the far leg.
    if carry == "shoulder":
        arm(far_color, far_hand, far_bend)
    leg_parts(far, feet[1], far_color)

    body = shape(torso, [
        ("M", 5.5 * s, 1 * s), ("C", 7.6 * s, -4 * s, 8.6 * s, -10 * s, 6.8 * s, -14 * s),
        ("C", 5 * s, -16.8 * s, 0 * s, -17.4 * s, -3.6 * s, -16.2 * s),
        ("C", -7.6 * s, -14.8 * s, -8.8 * s, -10.5 * s, -7.8 * s, -7 * s),
        ("C", -7.2 * s, -4 * s, -6.6 * s, -1.4 * s, -5.6 * s, 1 * s), ("Z",),
    ])
    neck = capsule(torso(-0.8 * s, -14 * s), head(0.2 * s, -2.4 * s), 3.0 * s, 2.7 * s)
    # A face in profile: brow, nose, lips and chin, under a thick mass of hair.
    face = shape(head, [
        ("M", 3.2 * s, -1 * s), ("C", 5 * s, -4 * s, 5.4 * s, -8 * s, 3.6 * s, -10 * s),
        ("C", 1.6 * s, -12 * s, -2.4 * s, -12 * s, -4 * s, -10 * s), ("L", -4.5 * s, -8 * s),
        ("L", -4.1 * s, -7.1 * s), ("L", -5.8 * s, -5.1 * s), ("L", -4.6 * s, -4.5 * s),
        ("L", -5 * s, -3.6 * s), ("L", -4.4 * s, -2.7 * s), ("C", -4.5 * s, -1.4 * s, -3.4 * s, -0.6 * s, -2.2 * s, -0.8 * s), ("Z",),
    ])
    # Thick, curly hair: a ring of small curls round the crown and the back of the head.
    hair = "".join(circle(head(cx * s, cy * s), r * s) for cx, cy, r in (
        (-3.4, -10.4, 1.5), (-1.6, -12.2, 1.7), (0.8, -12.9, 1.8), (3.1, -12.2, 1.8), (4.8, -10.4, 1.7),
        (5.5, -8, 1.6), (5.3, -5.6, 1.5), (4.4, -3.6, 1.3)))
    art.fill(color, body + neck + face)
    art.fill(MENEHUNE_HAIR, hair)
    # The malo: a band of cloth round the waist, its ends hanging front and back and swinging.
    sway = 1.0 * math.sin(phase * 2 + 0.6)
    art.fill(MALO, shape(torso, [
        ("M", -6.4 * s, -1.2 * s), ("C", -2 * s, -0.4 * s, 2.5 * s, -0.4 * s, 6.4 * s, -1.6 * s),
        ("L", 6.2 * s, 1.4 * s), ("C", 2.5 * s, 2.4 * s, -2 * s, 2.4 * s, -6 * s, 1.6 * s), ("Z",),
        ("M", -5.6 * s, 1.4 * s), ("L", -6.4 * s + sway * s, 6.4 * s), ("L", -3.4 * s + sway * s, 6.6 * s), ("L", -3.2 * s, 2 * s), ("Z",),
        ("M", 4 * s, 1.6 * s), ("L", 4.4 * s + sway * s, 5.6 * s), ("L", 6.6 * s + sway * s, 5.2 * s), ("L", 6 * s, 1.2 * s), ("Z",),
    ]))

    k, a = leg_parts(near, feet[0], color)

    rock_pts = [(-6.2, 1.6), (-5.4, -2.4), (-1.6, -4.4), (4.2, -3.8), (6.6, -0.6), (5.8, 2.8), (-1.8, 3.6)]
    top_pts = [(-5.4, -2.4), (-1.6, -4.4), (4.2, -3.8), (3, -1.6), (-2.6, -0.8)]
    scaled = lambda pts: [(px * s, py * s) for px, py in pts]
    if carry == "chest":
        # The far arm comes round under the stone from the far side before the stone is drawn.
        arm(far_color, far_hand, far_bend)
    art.fill(STONE, poly([stone(*p) for p in scaled(rock_pts)]))
    art.fill(STONE_TOP, poly([stone(*p) for p in scaled(top_pts)]))
    art.stroke(STONE_DETAIL, shape(stone, [("M", 0.4 * s, -1.2 * s), ("L", 1.2 * s, 1.4 * s), ("L", 0.2 * s, 3.2 * s)]), 0.5, 0.9)
    art.stroke(MOON, shape(stone, [("M", -5.6 * s, -2.2 * s), ("L", -1.6 * s, -4.4 * s), ("L", 4 * s, -3.9 * s)]), 0.6, 0.55)
    # The near arm over the stone.
    e = arm(color, near_hand, near_bend)

    # Moonlight on the head, the shoulders, the front of the chest and the near shin.
    art.stroke(MOON, "".join([
        shape(head, [("M", -4.2 * s, -9.6 * s), ("L", -4.6 * s, -8 * s)]),
        shape(torso, [("M", -3.4 * s, -16.2 * s), ("C", -7.4 * s, -14.8 * s, -8.6 * s, -10.5 * s, -7.7 * s, -7 * s)]),
        side_stroke(k, a, 3.0 * s, 0.15, 0.85, 1, inset=0.5),
        side_stroke(shoulder, e, 2.6 * s, 0.2, 0.8, 1, inset=0.5),
        side_stroke(e, near_hand, 2.1 * s, 0.1, 0.8, 1, inset=0.5),
    ]), 0.6, 0.45)
    # The line of the mouth, and the ear.
    art.stroke(DETAIL, "".join([
        shape(head, [("M", -4.4 * s, -2.7 * s), ("L", -3.2 * s, -2.6 * s)]),
        shape(head, [("M", 1.2 * s, -7 * s), ("C", 2.4 * s, -7.4 * s, 2.6 * s, -5 * s, 1.4 * s, -4.6 * s)]),
    ]), 0.5, 0.8)


def menehune(phase):
    art = Art()
    # The one behind is a little smaller and fainter, a step out of time with the one in front.
    menehune_one(art, phase + 2.2, 70, 1.0, MENEHUNE_BACK, MENEHUNE_BACK_FAR, "chest")
    menehune_one(art, phase, 37, 1.15, MENEHUNE_SKIN, MENEHUNE_SKIN_FAR, "shoulder")
    return art


# ---- Quadruped foot cycle ---------------------------------------------------------------------------
# A foot that's down for `duty` of the stride and moves back at a steady speed while it is, so it
# stays put on the ground as the ground slides past, then lifts and swings forward again.


def foot_cycle(phase, stride, height, duty=0.62):
    """(forward offset, lift) for a foot: 0 at mid-stance, + forward of the hip, at this phase."""
    t = (phase / (2 * math.pi)) % 1.0
    if t < duty:
        return stride * (0.5 - t / duty), 0.0
    u = (t - duty) / (1 - duty)
    return stride * (smooth(0, 1, u) - 0.5), height * math.sin(math.pi * u)


# ---- Sheepsquatch ----------------------------------------------------------------------------------
# West Virginia's woolly beast: as big as a bear and built like one, with a great hump of shoulder
# and the back sloping down to the rump, in a coat of dirty white wool that hangs ragged under the
# belly. A ram's horns curl round beside a long, dark face with a heavy brow and a mouth open on its
# fangs. It goes on all fours to travel, heavy and rolling, on clawed feet that leave prints like a
# bear's.

SHEEP_WOOL = "#A8A190"
SHEEP_FAR = "#837D70"
SHEEP_DETAIL = "#8A8374"
SHEEP_STAIN = "#7C7566"
SHEEP_SKIN = "#2B2723"
SHEEP_SKIN_FAR = "#3B3732"
SHEEP_HORN = "#5E5649"
SHEEP_HORN_DETAIL = "#7A7163"
SHEEP_MOON = "#E6E1D5"
BONE = "#D9D2BF"


def wool(fr, cx, cy, rx, ry, bumps, depth, lift=None):
    """A woolly blob in frame `fr`: an ellipse with a scalloped edge, and `lift(x)` raising its top."""
    pts = []
    n = bumps * 5
    for k in range(n):
        th = 2 * math.pi * k / n
        b = 1 + depth * (abs(math.sin(bumps * th / 2)) - 0.6)
        x, y = cx + rx * math.cos(th) * b, cy + ry * math.sin(th) * b
        if lift and y < cy:
            y -= lift(x) * (cy - y) / ry
        pts.append(fr(x, y))
    return poly(pts)


def sheepsquatch(phase):
    hind_near, fore_near = phase, phase + math.pi * 0.5
    hind_far, fore_far = phase + math.pi, phase + math.pi * 1.5

    def fore_leg(ph, shoulder):
        fwd, lift = foot_cycle(ph, 22, 6)
        paw = (shoulder[0] - fwd - 2, GROUND - 2.6 - lift)
        wrist = (paw[0] + 1.0 + 0.4 * lift, paw[1] - 4)
        elbow = reach(shoulder, wrist, 17, 14, 1)
        return elbow, wrist, paw

    def hind_leg(ph, hip):
        fwd, lift = foot_cycle(ph, 22, 6)
        paw = (hip[0] - fwd - 1, GROUND - 2.6 - lift)
        ankle = (paw[0] + 3.5 + 0.6 * lift, paw[1] - 3.5)
        knee = reach(hip, ankle, 15, 14, -1)
        return knee, ankle, paw

    # The body rolls and the head swings low, twice each stride.
    rise = 1.0 * math.sin(2 * phase + 0.5)
    pitch = 1.2 * math.sin(2 * phase)
    body = Frame((53, GROUND - 42 + rise), pitch)
    sh, hp = body(-17, 4), body(19, 4)
    legs = {
        "fn": fore_leg(fore_near, sh), "ff": fore_leg(fore_far, sh),
        "hn": hind_leg(hind_near, hp), "hf": hind_leg(hind_far, hp),
    }
    nod = 3.5 * math.sin(2 * phase - 0.6)
    head = Frame(body(-31, 1), -20 + nod)
    art = Art()

    def paw(p, color):
        art.fill(color, path([("M", p[0] - 3.6, p[1] + 2.6), ("C", p[0] - 3.8, p[1] - 1.6, p[0] + 3, p[1] - 2, p[0] + 3.2, p[1] + 2.6), ("Z",)]))
        art.stroke(BONE, "".join(f"M{f(p[0] - 2.6 + k * 1.6)},{f(p[1] + 1.4)}Q{f(p[0] - 4 + k * 1.6)},{f(p[1] + 1.8)} {f(p[0] - 4.6 + k * 1.6)},{f(p[1] + 2.6)}"
                                 for k in range(3)), 0.6, 0.75)

    def fore_parts(l, wool_color, skin):
        e, w, p = l
        art.fill(skin, capsule(e, w, 4.0, 3.2) + capsule(w, p, 3.2, 2.9))
        paw(p, skin)
        art.fill(wool_color, capsule(sh, e, 6.6, 4.2) + fringe(sh, e, 5.8, 3, side=1, length=2.6, t0=0.55, t1=1.0))
        return e, w

    def hind_parts(l, wool_color, skin):
        k, a, p = l
        art.fill(skin, capsule(k, a, 4.2, 3.0) + capsule(a, p, 3.0, 2.9))
        paw(p, skin)
        art.fill(wool_color, capsule(hp, k, 8.0, 4.8) + fringe(hp, k, 6.8, 3, side=-1, length=2.6, t0=0.55, t1=1.0))
        return k, a

    fore_parts(legs["ff"], SHEEP_FAR, SHEEP_SKIN_FAR)
    hind_parts(legs["hf"], SHEEP_FAR, SHEEP_SKIN_FAR)

    # A heavy, woolly body: a great hump at the shoulders, the back sloping down to the rump, a
    # ruff at the neck, ragged wool hanging under the belly, and a short tail.
    cx, cy, rx, ry = 1, 1, 30, 13
    hump = lambda x: 8 * math.exp(-((x + 13) / 11) ** 2) - 2.5 * smooth(5, 28, x)

    def back(x):
        u = (x - cx) / rx
        return cy - ry * math.sqrt(max(0.0, 1 - u * u)) - hump(x)

    coat = wool(body, cx, cy, rx, ry, 26, 0.16, hump) + wool(body, -25, -3, 9, 12, 12, 0.22)
    coat += wool(body, 30, -3, 3.2, 3.6, 6, 0.3)
    shag = "".join(poly([body(x - 2, 11), body(x + 0.4 * math.sin(phase * 2 + x), 17.5 + 1.8 * math.sin(x * 1.7)), body(x + 2, 11)])
                   for x in range(-20, 27, 4))
    art.fill(SHEEP_WOOL, coat + shag)
    # Dirt worked into the wool of the ruff, where it drags through the brush.
    art.fill(SHEEP_STAIN, wool(body, -24, 5, 5, 5, 8, 0.4), 0.45)

    # The head, low and thrust forward: a long dark face with a Roman nose under a heavy brow and
    # a cap of wool, the jaw dropping open on its fangs as it breathes.
    gape = 10 + 4 * math.sin(2 * phase + 1.0)
    jaw = Frame(head(1, 2.4), -gape)
    art.fill(SHEEP_SKIN, shape(jaw, [("M", 0, 0), ("L", -12.4, 0.6), ("C", -13.4, 0.8, -13.4, 2.6, -12, 3),
                                      ("C", -8, 3.8, -3, 3.6, 1, 2.2), ("Z",)]))
    art.fill(BONE, shape(jaw, [("M", -11, 0.7), ("L", -10.4, -1.4), ("L", -9.6, 0.7), ("Z",),
                               ("M", -7.6, 0.5), ("L", -7.2, -0.8), ("L", -6.6, 0.4), ("Z",)]), 0.9)
    face = shape(head, [
        ("M", 3, -5), ("C", 0, -7.5, -4, -8.2, -6.8, -7.2), ("C", -9.6, -5.8, -12.6, -2.6, -14, 0.6),
        ("C", -14.4, 1.8, -13.8, 2.6, -12.6, 2.6), ("L", -6, 2.4), ("C", -2, 2.6, 1, 2.6, 3, 2.6), ("C", 4.6, 1, 4.6, -2.6, 3, -5), ("Z",),
    ])
    art.fill(SHEEP_SKIN, face)
    art.fill(BONE, shape(head, [("M", -12, 2.5), ("L", -11.4, 4.8), ("L", -10.6, 2.5), ("Z",),
                                ("M", -8.6, 2.4), ("L", -8.2, 3.8), ("L", -7.6, 2.4), ("Z",)]), 0.9)
    art.fill(SHEEP_WOOL, wool(head, 0.5, -5.4, 5.5, 3.6, 10, 0.3))
    art.stroke(DETAIL, shape(head, [("M", -8.6, -5.6), ("Q", -6.6, -4.4, -4.6, -5.2)]), 0.9, 0.9)

    # A ram's horn: thick at the root, sweeping back and down and curling round forward beside the
    # face, ridged across its length.
    horn = [head(1.5, -7)]
    angle, seg = -150.0, 3.4
    for i in range(10):
        angle += 25
        horn.append(ray(horn[-1], angle, seg))
        seg *= 0.9
    hr = [3.0 - i * 0.22 for i in range(11)]
    art.fill(SHEEP_HORN, "".join(capsule(horn[i], horn[i + 1], hr[i], hr[i + 1]) for i in range(10)))
    ridges = []
    for i in range(1, 10):
        (px, py), (qx, qy) = horn[i], horn[i + 1]
        n_ = math.hypot(qx - px, qy - py) or 1e-6
        r = hr[i] * 0.95
        ridges.append(f"M{f(px + (qy - py) / n_ * r)},{f(py - (qx - px) / n_ * r)}L{f(px - (qy - py) / n_ * r)},{f(py + (qx - px) / n_ * r)}")
    art.stroke(SHEEP_HORN_DETAIL, "".join(ridges), 0.5, 0.9)

    fe, fw = fore_parts(legs["fn"], SHEEP_WOOL, SHEEP_SKIN)
    hk, ha = hind_parts(legs["hn"], SHEEP_WOOL, SHEEP_SKIN)

    # Curls in the wool, and the moon along the back, the face and the near foreleg.
    curls = ""
    for i, x in enumerate(range(-18, 26, 5)):
        for row, dy in enumerate((3.5, 8.5)):
            y = back(x) + dy + 1.5 * ((i + row) % 2)
            w_ = 1.4 + 0.3 * ((i + row) % 3)
            curls += shape(body, [("M", x - w_, y), ("Q", x, y - 1.8, x + w_, y)])
    for x, y in ((-6, 6), (2, 7), (10, 6), (-26, 0), (-22, 6)):
        curls += shape(body, [("M", x - 1.5, y), ("Q", x, y - 1.8, x + 1.5, y)])
    art.stroke(SHEEP_DETAIL, curls, 0.7, 0.9)
    art.stroke(SHEEP_MOON, "".join([
        shape(body, [("M", x, back(x) + 2.4) if k == 0 else ("L", x, back(x) + 2.4) for k, x in enumerate(range(-22, 24, 2))]),
        shape(head, [("M", -6.8, -7), ("C", -9.6, -5.6, -12.6, -2.4, -13.8, 0.6)]),
        side_stroke(sh, fe, 6.6, 0.45, 0.9, 1, inset=1.2),
    ]), 0.8, 0.5)
    eyes(art, "#E3A83A", [head(-6.4, -3.6)], 1.7, 0.65)
    return art


# ---- Ogua ---------------------------------------------------------------------------------------
# A giant turtle of the Potomac, hauled out on the bank: a high, ridged shell like a snapping
# turtle's with a saw-toothed rim at the back, thick scaly legs sprawling out under it on big claws,
# a tail longer than the shell with a crest of plates along it, dragging on the ground, and two
# heads on long necks, as some tell it, each looking about on its own.

OGUA = "#191B14"
OGUA_FAR = "#292C22"
OGUA_DETAIL = "#363A2E"
OGUA_MOON = "#8F947E"


def ogua(phase):
    art = Art()
    rise = 0.5 * math.sin(2 * phase)
    base = GROUND - 9 + rise   # the underside of the shell
    cx, rx, ry = 43.5, 18.0, 20.0

    def top(x):
        u = (x - cx) / rx
        return base - 2 - ry * math.sqrt(max(0.0, 1 - u * u)) ** 0.8

    def leg(x, ph, color):
        # A sprawled leg: the upper part juts out to the side, so from here the knee sits high and
        # the foot plants out ahead of it and pushes back.
        fwd, lift = foot_cycle(ph, 11, 3.5, duty=0.65)
        hip = (x, base - 2)
        foot = (x - 3 - fwd, GROUND - 2.4 - lift)
        knee = (x - 2 - fwd * 0.5, base + 0.5 - lift * 0.4)
        art.fill(color, capsule(hip, knee, 5.0, 4.2) + capsule(knee, foot, 4.2, 3.2))
        art.fill(color, path([("M", foot[0] - 4, foot[1] + 2.4), ("C", foot[0] - 4, foot[1] - 1.8, foot[0] + 3.4, foot[1] - 2, foot[0] + 3.6, foot[1] + 2.4), ("Z",)]))
        art.stroke(color, "".join(f"M{f(foot[0] - 3 + k * 1.6)},{f(foot[1] + 2)}Q{f(foot[0] - 4.6 + k * 1.6)},{f(foot[1] + 2.4)} {f(foot[0] - 5.2 + k * 1.6)},{f(foot[1] + 2.4)}" for k in range(3)), 0.8)
        art.stroke(OGUA_DETAIL, "".join(circle((knee[0] + dx, knee[1] + dy), 0.6) for dx, dy in ((-1, -1), (1.2, 0.4), (-0.4, 1.8), (0.6, 3.6))), 0.5, 0.9)
        return knee, foot

    # Two heads, each on a long neck from under the front of the shell, looking about out of step.
    def neck_head(root, aim, nod, color, size):
        hd = (aim[0], aim[1] + nod)
        art.fill(color, capsule(root, hd, 3.8 * size, 3.2 * size))
        fr = Frame(hd, 4 + nod * 2)
        k = size
        art.fill(color, shape(fr, [
            ("M", 2.5 * k, -3.6 * k), ("C", -1 * k, -5.6 * k, -6 * k, -5.6 * k, -9 * k, -3.8 * k), ("L", -11.2 * k, -2.2 * k),
            ("L", -11.6 * k, 0.6 * k), ("L", -10.2 * k, 1.6 * k), ("L", -10 * k, 0.4 * k), ("C", -7 * k, 2.6 * k, -2 * k, 3.4 * k, 2.6 * k, 2.6 * k), ("Z",),
        ]))
        art.stroke(OGUA_DETAIL, shape(fr, [("M", -10 * k, 0.4 * k), ("Q", -6 * k, 0.8 * k, -2.5 * k, -0.2 * k)]), 0.6, 0.9)
        art.stroke(OGUA_MOON, shape(fr, [("M", 1 * k, -4.4 * k), ("C", -2 * k, -5.6 * k, -6 * k, -5.4 * k, -9 * k, -3.6 * k)]), 0.6, 0.45)
        return fr

    far_head = neck_head((cx - 13.5, base - 6), (cx - 25.5, base - 15), 1.8 * math.sin(phase + 1.9), OGUA_FAR, 0.9)
    near_head = neck_head((cx - 14.5, base - 3), (cx - 27.5, base - 6), 1.6 * math.sin(phase * 2 - 0.4) * 0.6 + 1.2 * math.sin(phase), OGUA, 1.0)

    leg(cx - 12.5, phase + math.pi * 1.5, OGUA_FAR)
    leg(cx + 11, phase + math.pi, OGUA_FAR)

    # The tail: thick at the root, tapering to a point, lying along the ground and swinging a
    # little, with a row of plates standing up along its top.
    tail = []
    for k in range(15):
        t = k / 14
        x = cx + rx - 2 + 37 * t
        y = base - 3 + (GROUND - 1.8 - (base - 3)) * smooth(0, 0.55, t) + 0.6 * t * math.sin(phase - t * 3)
        tail.append((x, y, 3.8 * (1 - t) + 0.4))
    art.fill(OGUA, poly([(x, y - r) for x, y, r in tail] + [(x, y + r) for x, y, r in reversed(tail)]))
    art.fill(OGUA, "".join(poly([(x - 1.2, y - r + 0.3), (x - 0.2, y - r - 2.2 * (1 - k / 14) - 0.6), (x + 1.2, y - r + 0.3)])
                           for k, (x, y, r) in enumerate(tail[1:12], 1)))

    # The shell: a high dome with three ridged keels, the plates marked out, and a saw-toothed rim
    # at the back.
    xs = [cx - rx + 2 * rx * k / 30 for k in range(31)]
    dome = [(x, top(x)) for x in xs]
    teeth = []
    for k in range(5):
        x0 = cx + rx - 1 - k * 2.6
        teeth += [(x0 + 1.2, base + 1.2), (x0 - 0.2, base + 3.2), (x0 - 1.4, base + 1.2)]
    shell = poly(dome + [(cx + rx + 0.5, base)] + teeth + [(cx - rx + 3, base + 1.6), (cx - rx - 0.5, base - 2)])
    art.fill(OGUA, shell)
    knobs = "".join(poly([(x - 1.6, top(x) + 0.6), (x, top(x) - 2.2), (x + 1.6, top(x) + 0.6)]) for x in (cx - 11, cx - 5, cx + 1, cx + 7, cx + 12))
    art.fill(OGUA, knobs)
    plates = "".join(f"M{f(x)},{f(top(x) + 0.5)}Q{f(x + 1.5)},{f((top(x) + base) / 2)} {f(x + 0.5)},{f(base - 4)}" for x in (cx - 12, cx - 4, cx + 4, cx + 11))
    plates += f"M{f(cx - rx + 1)},{f(base - 4)}Q{f(cx)},{f(base - 2.6)} {f(cx + rx - 1)},{f(base - 4)}"
    plates += f"M{f(cx - rx + 4)},{f(top(cx - rx + 4) + 5)}Q{f(cx)},{f(top(cx) + 7)} {f(cx + rx - 4)},{f(top(cx + rx - 4) + 5)}"
    art.stroke(OGUA_DETAIL, plates, 0.8, 0.9)
    art.stroke(OGUA_MOON, "M" + "L".join(f"{f(x)},{f(top(x) + 0.5)}" for x in xs[1:17]), 0.8, 0.5)

    nk1, _ = leg(cx - 10.5, phase + math.pi * 0.5, OGUA)
    nk2, _ = leg(cx + 10, phase, OGUA)
    art.stroke(OGUA_MOON, segment((nk1[0] - 4, nk1[1] - 1), (nk1[0] - 3.4, nk1[1] + 4), 0, 1), 0.6, 0.4)
    eyes(art, "#C9B458", [near_head(-6.4, -2.2)], 1.5, 0.6)
    eyes(art, "#C9B458", [far_head(-6.4 * 0.9, -2.2 * 0.9)], 1.3, 0.5)
    return art


# ---- Grafton Monster --------------------------------------------------------------------------------
# What a reporter saw at the roadside on River Road in 1964: seven to nine feet tall, smooth and white
# like a seal's hide, standing upright, and with no head at all, the body simply rounding off on top
# where the head should be. It stands facing you and barely moves: it breathes, it shifts its weight,
# its arms stir at its sides. Its frames loop on the clock.

GRAFTON = "#C9C5BA"
GRAFTON_SHADE = "#A29E93"
GRAFTON_DEEP = "#837F75"
GRAFTON_MOON = "#EFECE4"


def grafton_monster(phase):
    art = Art()
    sway = 1.0 * math.sin(phase)
    breath = 0.5 + 0.5 * math.sin(phase * 2 - 0.5)

    def lean(x, y):
        # The whole body pivots a little at the feet as the weight shifts.
        return (x + sway * (93 - y) / 85, y)

    # Thick legs, a little apart, under the hips.
    for side in (-1, 1):
        hip = lean(50 + side * 6.5, 64)
        knee = lean(50 + side * 6.8, 78)
        ankle = (50 + side * 6.6, 90.5)
        art.fill(GRAFTON_SHADE, capsule(hip, knee, 5.6, 4.8) + capsule(knee, ankle, 4.8, 3.6)
                 + poly([(ankle[0] - 4.4, 91.4), (ankle[0] + 4.4, 91.4), (ankle[0] + 4.8, 95), (ankle[0] - 4.8, 95)]))
    # The body: a smooth dome on top where a head should be, broad sloping shoulders, a thick trunk.
    rows = [(9, 0.0), (10.5, 5.5), (13, 9.0), (17, 12.0), (22, 14.2), (30, 15.4), (40, 15.6),
            (50, 15.0), (58, 14.0), (64, 12.8), (67, 11.0), (68.5, 6)]
    left, right = [], []
    for y, half in rows:
        h = half * (1 + 0.025 * breath * (1 if 20 < y < 55 else 0))
        left.append(lean(50 - h, y))
        right.append(lean(50 + h, y))
    trunk = poly(left + list(reversed(right)))
    art.fill(GRAFTON, trunk)
    # Shadow down the side away from the moon, deepest at the edge.
    art.fill(GRAFTON_SHADE, poly([lean(50 + h * 0.45, y) for y, h in rows] + [lean(50 + h, y) for y, h in reversed(rows)]), 0.55)
    art.fill(GRAFTON_DEEP, poly([lean(50 + h * 0.8, y) for y, h in rows[2:]] + [lean(50 + h, y) for y, h in reversed(rows[2:])]), 0.5)
    # Arms hanging close at the sides, stirring out of step with each other.
    for side in (-1, 1):
        stir = 2.2 * math.sin(phase + (0 if side < 0 else 2.4))
        sh = lean(50 + side * 13.5, 20)
        el = lean(50 + side * (16.5 + stir * 0.3), 37)
        wr = lean(50 + side * (16 + stir), 53 - abs(stir) * 0.4)
        color = GRAFTON if side < 0 else GRAFTON_SHADE
        art.fill(color, capsule(sh, el, 4.2, 3.6) + capsule(el, wr, 3.6, 3.0)
                 + path([("M", wr[0] - 3, wr[1]), ("C", wr[0] - 3.4, wr[1] + 5, wr[0] + 3.4, wr[1] + 5, wr[0] + 3, wr[1]), ("Z",)]))
        art.stroke(GRAFTON_DEEP, segment(sh, el, 0.1, 0.9), 0.5, 0.5)
    # Folds in the hide where a neck would be, and at the waist, as on a seal.
    art.stroke(GRAFTON_DEEP, "".join([
        "M" + "L".join(f"{f(x)},{f(y)}" for x, y in (lean(42, 15.5), lean(46, 16.8), lean(50, 17.2), lean(54, 16.8), lean(58, 15.5))),
        "M" + "L".join(f"{f(x)},{f(y)}" for x, y in (lean(44, 19.6), lean(50, 20.6), lean(56, 19.6))),
        "M" + "L".join(f"{f(x)},{f(y)}" for x, y in (lean(39, 57), lean(45, 58.4), lean(52, 58.6), lean(60, 57.4))),
    ]), 0.6, 0.6)
    # The wet-looking sheen of the hide: moonlight along the top and down the near side.
    art.stroke(GRAFTON_MOON, "".join([
        "M" + "L".join(f"{f(x + 0.8)},{f(y + 0.4)}" for x, y in left[:8]),
        "M" + "L".join(f"{f(x)},{f(y)}" for x, y in (lean(44, 12), lean(47, 10.6), lean(50, 10.2))),
        "M" + "L".join(f"{f(x)},{f(y)}" for x, y in (lean(42, 28), lean(41.5, 36), lean(42, 44))),
    ]), 1.0, 0.7)
    return art


# ---- Flatwoods Monster ------------------------------------------------------------------------------
# What Kathleen May and the boys met on the hilltop in 1952: ten feet tall and man-shaped, under a
# great pointed hood shaped like the ace of spades, its face glowing orange-red with two brighter
# eyes, a dark green body that falls in stiff pleats like a skirt, and small arms ending in long
# claws. It glided rather than walked, so it hangs just off the ground, bobbing, the hem stirring
# over a faint mist, the glow of its face pulsing. Its frames loop on the clock.

FLATWOODS_BODY = "#1C2A1E"
FLATWOODS_PLEAT = "#30432F"
FLATWOODS_FACE = "#D9673B"
FLATWOODS_EYES = "#F6E27F"


def flatwoods_monster(phase):
    art = Art()
    bob = -(1.4 + 1.2 * math.sin(phase))
    glow = 0.5 + 0.5 * math.sin(phase * 2)
    stir_p = phase * 2

    # A faint mist on the ground under it, thinner as it rises, drifting a little.
    drift = 1.5 * math.sin(phase)
    art.fill("#9FB8A0", path([("M", 28 + drift, GROUND), ("C", 35, GROUND - 2.8, 65, GROUND - 2.8, 72 + drift, GROUND),
                              ("C", 64, GROUND + 0.9, 36, GROUND + 0.9, 28 + drift, GROUND), ("Z",)]), round(0.2 + 0.08 * (1 + bob / 2.6), 3))

    # The body, falling from under the hood and flaring like a stiff skirt to a pleated hem.
    left, right = [], []
    for k in range(12):
        t = k / 11
        y = 36 + 56 * t
        half = 9 + 7 * t ** 1.2
        stir = 0.9 * t * t * math.sin(stir_p - t * 3)
        left.append((50 - half + stir, y + bob))
        right.append((50 + half + stir, y + bob))
    n = 8
    hem_x = [left[-1][0] + (right[-1][0] - left[-1][0]) * i / n for i in range(n + 1)]
    # Stiff folds end in points, so the hem zigzags a little, each point stirring on its own.
    hem = [(hem_x[i], 92 + bob + (0.9 if i % 2 else 0) + 0.5 * math.sin(stir_p + i * 1.3)) for i in range(1, n)]
    art.fill(FLATWOODS_BODY, poly(left + hem + list(reversed(right))))
    # The pleats as panels that catch a little light, fanning from the chest to the hem points.
    top_x = [50 - 7 + 14 * i / n for i in range(n + 1)]
    for i in range(1, n, 2):
        b0 = (hem_x[i], hem[i - 1][1] - 0.2)
        b1 = (hem_x[i + 1], (hem[i][1] if i + 1 < n else 92 + bob) - 0.2)
        art.fill(FLATWOODS_PLEAT, poly([(top_x[i], 41 + bob), (top_x[i + 1], 41 + bob), b1, b0]), 0.75)
    art.stroke(MOON, "M" + "L".join(f"{f(x + 0.6)},{f(y)}" for x, y in left[1:9]), 0.7, 0.35)

    # Small arms from under the hood, held out from the sides, long claws flexing.
    flex = math.sin(phase * 2 + 0.8)
    for side in (-1, 1):
        sh = (50 + side * 9, 43 + bob)
        el = (50 + side * 14, 51 + bob)
        wr = (50 + side * 16, 57 + bob + flex * 0.6)
        art.fill(FLATWOODS_BODY, capsule(sh, el, 2.5, 2.0) + capsule(el, wr, 2.0, 1.5))
        art.stroke(MOON, path([("M", sh[0] - side * 1.6 + 0.4, sh[1] + 1), ("L", el[0] - side * 1.4 + 0.4, el[1])]), 0.6, 0.3)
        claws = ""
        for k in (-1, 0, 1):
            a = side * (-6 + k * 16) - 10 * side * flex
            mid = ray(wr, a, 3.4)
            tip = ray(mid, a + side * (14 + 8 * flex), 3.4)
            claws += f"M{f(wr[0])},{f(wr[1])}Q{f(mid[0])},{f(mid[1])} {f(tip[0])},{f(tip[1])}"
        art.stroke(INK, claws, 0.8)

    # The hood: the ace of spades, its point high above the head and its two lobes over the shoulders.
    hood = path([("M", 50, 4), ("C", 47, 12, 32.5, 17, 31.2, 29), ("C", 30.4, 37, 34, 43.4, 40, 43.6),
                 ("C", 44, 43.8, 47.6, 41.6, 50, 39), ("C", 52.4, 41.6, 56, 43.8, 60, 43.6), ("C", 66, 43.4, 69.6, 37, 68.8, 29),
                 ("C", 67.5, 17, 53, 12, 50, 4), ("Z",)], 0, bob)
    art.fill(INK, hood)
    # Its stiff ribs, running from the point out to each lobe.
    art.stroke(DETAIL, path([("M", 50, 8), ("C", 47.5, 14, 37.5, 19, 36, 29), ("C", 35.5, 35, 37.5, 39, 41, 40.5),
                             ("M", 50, 8), ("C", 52.5, 14, 62.5, 19, 64, 29), ("C", 64.5, 35, 62.5, 39, 59, 40.5)], 0, bob), 0.8, 0.9)
    # The opening of the hood, lit from inside.
    art.fill("#2A1410", path([("M", 50, 15), ("C", 56.5, 15, 60, 21, 60, 27.5), ("C", 60, 34, 55.5, 38, 50, 38),
                              ("C", 44.5, 38, 40, 34, 40, 27.5), ("C", 40, 21, 43.5, 15, 50, 15), ("Z",)], 0, bob))

    # The face: a pulsing orange-red glow, a stern brow and two bright round eyes. No mouth was reported.
    art.fill(FLATWOODS_FACE, circle((50, 27 + bob), 9 + 2.5 * glow), round(0.14 + 0.12 * glow, 3))
    art.fill(FLATWOODS_FACE, path([("M", 50, 19.5), ("C", 54.8, 19.5, 56.5, 23.5, 56, 28), ("C", 55.5, 32.5, 53, 35.5, 50, 35.5),
                                   ("C", 47, 35.5, 44.5, 32.5, 44, 28), ("C", 43.5, 23.5, 45.2, 19.5, 50, 19.5), ("Z",)], 0, bob))
    art.fill("#8E3A22", path([("M", 44.4, 23.2), ("L", 50, 25.2), ("L", 55.6, 23.2), ("L", 55.6, 24.4), ("L", 50, 26.6),
                               ("L", 44.4, 24.4), ("Z",)], 0, bob), 0.85)
    eyes(art, FLATWOODS_EYES, [(47.5, 27.4 + bob), (52.5, 27.4 + bob)], 2.2 + 0.6 * glow, 1.3)
    art.stroke(MOON, path([("M", 49.5, 5.5), ("C", 46.5, 13, 34, 18, 32.6, 29)], 0, bob), 0.8, 0.45)
    return art


# ---- Ordinary animals -------------------------------------------------------------------------------
# Not cryptids: the deer, raccoon and owl behind a false alarm, glimpsed making off while the player
# searches. They're drawn the same way, in their own plain colours, and kept small and quick.

DEER = "#7B5B3F"
DEER_FAR = "#5D4430"
DEER_DETAIL = "#4B3727"
DEER_MOON = "#C9AE88"
DEER_WHITE = "#EEE8DC"


def deer(phase):
    """A white-tailed deer bounding away, flag up: gathered on landing, stretched out in the air."""
    t = (phase / (2 * math.pi)) % 1.0
    g = 0.5 + 0.5 * math.sin(2 * math.pi * (t - 0.1))  # 1 stretched out, 0 gathered up
    lift = 9.0 * math.sin(math.pi * (t - 0.16) / 0.46) if 0.16 <= t <= 0.62 else 0.0
    pitch = 7 * math.sin(2 * math.pi * (t - 0.02))
    stretch = 1 + 0.07 * (2 * g - 1)
    body = Frame((0, 0), pitch)

    def hind_leg(off):
        # Gathered: driven forward under the belly. Stretched: trailing far out behind.
        a = 30 - 95 * g + off
        hip = body(13 * stretch, 0)
        stifle = ray(hip, a + 35, 10)
        hock = ray(stifle, a - 30, 11)
        fetlock = ray(hock, a + 8 + 25 * (1 - g), 12)
        hoof = ray(fetlock, a + 45, 3)
        return hip, stifle, hock, fetlock, hoof

    def fore_leg(off):
        # Stretched: reaching out ahead to land. Gathered: folded up under the chest.
        a = -25 + 90 * g + off
        sh = body(-12 * stretch, 1)
        elbow = ray(sh, a - 5, 9)
        knee = ray(elbow, a, 10)
        fetlock = ray(knee, a - 15 - 70 * (1 - g), 11)
        hoof = ray(fetlock, a + 30 - 40 * (1 - g), 3)
        return sh, elbow, knee, fetlock, hoof

    hinds = [hind_leg(6), hind_leg(-4)]
    fores = [fore_leg(10), fore_leg(-6)]
    low = lowest([p for l in hinds + fores for p in l[1:]]) + 1.0
    off = (50.0, GROUND - low - lift)

    def place(p):
        return (p[0] + off[0], p[1] + off[1])

    body = Frame(place((0, 0)), pitch)
    art = Art()

    def leg(parts, color, radii):
        pts = [place(p) for p in parts]
        art.fill(color, "".join(capsule(pts[i], pts[i + 1], radii[i], radii[i + 1]) for i in range(4)))
        art.fill(INK, capsule(pts[3], pts[4], 1.0, 0.9))
        return pts

    leg(hinds[1], DEER_FAR, (4.5, 2.4, 1.3, 1.0, 0.9))
    leg(fores[1], DEER_FAR, (3.0, 1.8, 1.3, 1.0, 0.9))

    # A long neck held up and forward, the head out level, big ears turned back as it runs.
    neck_base, neck_top = body(-12 * stretch, -4), body(-19 * stretch, -17)
    head = Frame(neck_top, -18 + 8 * g)
    torso = shape(body, [
        ("M", -15 * stretch, -2), ("C", -15 * stretch, -7, -10, -9, -3, -8.5), ("C", 4, -8, 11, -9, 15 * stretch, -6),
        ("C", 18 * stretch, -3, 17 * stretch, 3, 13, 4.5), ("C", 7, 5.5, 0, 5, -6, 5.5),
        ("C", -11, 6, -15 * stretch, 3, -15 * stretch, -2), ("Z",),
    ])
    # The muzzle points forward (to the left) and a little down; the ears sit back on the crown.
    skull = shape(head, [
        ("M", 3, -2.2), ("C", 3, -4.5, -3, -4.5, -6, -3), ("L", -11.5, -0.8), ("C", -12.8, -0.2, -12.6, 1.8, -11.2, 2.2),
        ("L", -5, 3), ("C", -1, 3.6, 3, 2, 3, -2.2), ("Z",),
    ])
    ears = capsule(head(1, -3), head(6, -8), 1.3, 2.0) + capsule(head(-0.5, -3.2), head(3.5, -9), 1.2, 1.8)
    art.fill(DEER, torso + skull + ears + capsule(neck_base, neck_top, 5.2, 3.2))
    art.fill(INK, circle(head(-12, 0.7), 0.9))

    # The white flag: the tail thrown straight up, white underneath, as deer do when they run.
    tail_root = body(15.5 * stretch, -5)
    tail_tip = ray(tail_root, 175 - 20 * g, 6.5)
    art.fill(DEER_WHITE, capsule(tail_root, tail_tip, 2.4, 2.0))
    art.fill(DEER_WHITE, shape(body, [("M", 11, 4), ("C", 14, 4.5, 16, 2, 16, -1), ("L", 13, 0), ("Z",)]))

    for parts, radii in ((hinds[0], (5.0, 2.6, 1.4, 1.05, 0.9)), (fores[0], (3.3, 2.0, 1.35, 1.05, 0.9))):
        leg(parts, DEER, radii)
    art.fill(DEER_WHITE, capsule(head(-3, 2.2), head(-9, 1.8), 0.8, 0.6))
    art.stroke(DEER_DETAIL, "".join([
        shape(body, [("M", -9, -5), ("C", -7, -1, -8, 3, -10, 5)]),
        shape(body, [("M", 7, -6), ("C", 11, -3, 11, 1, 9, 4)]),
    ]), 0.6, 0.9)
    art.stroke(DEER_MOON, "".join([
        shape(body, [("M", -12, -6.5), ("C", -6, -8.8, 4, -8.2, 13, -7)]),
        segment(neck_base, neck_top, 0.15, 0.9),
        shape(head, [("M", 0, -3.6), ("C", -3, -4, -6, -3.2, -10, -1.4)]),
    ]), 0.6, 0.45)
    eyes(art, "#9BD15A", [head(-4.5, -1.4)], 1.2, 0.5)
    return art


RACCOON = "#7A766C"
RACCOON_FAR = "#5E5B54"
RACCOON_DARK = "#24221E"
RACCOON_LIGHT = "#CFC9BB"
RACCOON_MOON = "#D7D1C4"


def raccoon(phase):
    """A raccoon scuttling off at a hunched trot, its back arched high and its ringed tail out behind."""
    near_h, near_f = phase, phase + math.pi
    far_h, far_f = phase + math.pi, phase

    def leg(ph, top, length, back):
        a = (-18 if back else 18) * 0 - 32 * math.sin(ph)
        mid = ray(top, a + (10 if back else -6), length * 0.55)
        bend = 30 * max(0.0, math.sin(ph - math.pi * 0.6)) ** 1.2
        foot = ray(mid, a - bend + (-14 if back else 8), length * 0.5)
        toe = ray(foot, a + 90 - bend * 0.5, 2.4)
        return mid, foot, toe

    rise = 0.8 * math.sin(2 * phase + 0.4)
    body = Frame((0, rise), 2 * math.sin(2 * phase))
    hip, sh = body(9, 0), body(-9, 2)
    legs = {"hn": leg(near_h, hip, 10, True), "hf": leg(far_h, hip, 10, True),
            "fn": leg(near_f, sh, 8.5, False), "ff": leg(far_f, sh, 8.5, False)}
    low = lowest([p for l in legs.values() for p in l]) + 0.8
    off = (52.0, GROUND - low)

    def place(p):
        return (p[0] + off[0], p[1] + off[1])

    body = Frame(place((0, rise)), 2 * math.sin(2 * phase))
    head = Frame(body(-15, -1), -6 + 4 * math.sin(2 * phase))
    art = Art()

    def limb(l, top, color, r):
        m, fo, tp = (place(p) for p in l)
        art.fill(color, capsule(top, m, r, r * 0.7) + capsule(m, fo, r * 0.7, r * 0.55) + capsule(fo, tp, r * 0.55, r * 0.5))

    limb(legs["hf"], body(9, 0), RACCOON_FAR, 3.2)
    limb(legs["ff"], body(-9, 2), RACCOON_FAR, 2.4)

    # The bushy tail, held out low behind, with its dark rings.
    tail = [body(13, -4)]
    angle = -70.0
    for i in range(7):
        angle += 3 + 5 * math.sin(phase * 2 - i * 0.6)
        tail.append(ray(tail[-1], angle, 2.6))
    for i in range(7):
        art.fill(RACCOON_DARK if i % 2 else RACCOON, capsule(tail[i], tail[i + 1], 3.2 - i * 0.1, 3.1 - i * 0.1))
    art.fill(RACCOON_DARK, circle(tail[-1], 2.6))

    # A round, high-humped back: raccoons run with their hindquarters up.
    torso = shape(body, [
        ("M", -12, 1), ("C", -12, -5, -6, -9.5, 2, -10), ("C", 9, -10.5, 14, -6, 14, 0),
        ("C", 14, 4, 10, 5.5, 4, 5.5), ("L", -6, 5.5), ("C", -10, 5.5, -12, 4, -12, 1), ("Z",),
    ])
    skull = shape(head, [
        ("M", 3, -3), ("C", 1, -6, -4, -6, -7, -3.5), ("L", -10.5, -0.5), ("C", -11, 0.5, -10.5, 1.2, -9.5, 1.2),
        ("L", -4, 2.5), ("C", 0, 3.5, 4, 1.5, 3, -3), ("Z",),
    ])
    ears = shape(head, [("M", -1, -5), ("L", 0.5, -8.5), ("L", 2.5, -4.5), ("Z",)])
    art.fill(RACCOON, torso + skull + ears)
    # The pale face round the black mask.
    art.fill(RACCOON_LIGHT, shape(head, [("M", -1, -5.2), ("C", -4, -5.5, -7, -3.8, -9, -1.5), ("L", -6, -1), ("C", -4, -3, -2, -3.5, -1, -5.2), ("Z",)]))
    art.fill(RACCOON_DARK, shape(head, [("M", 0.5, -3.5), ("C", -2, -4, -5, -3.2, -7, -1.6), ("C", -5, -0.4, -2, -0.6, 0.5, -1.5), ("Z",)]))
    art.fill(RACCOON_DARK, circle(head(-10.2, 0.2), 0.8))

    limb(legs["hn"], body(9, 0), RACCOON, 3.4)
    limb(legs["fn"], body(-9, 2), RACCOON, 2.5)
    art.stroke(RACCOON_DARK, "".join(tufts(body(-6, -8), body(10, -9), 1.0, 5, side=1, length=1.2)), 0.5, 0.7)
    art.stroke(RACCOON_MOON, shape(body, [("M", -9, -5.5), ("C", -4, -9.6, 5, -10.4, 11, -7)]), 0.6, 0.45)
    eyes(art, "#F0C24A", [head(-4.2, -2.4)], 1.1, 0.45)
    return art


OWL = "#6E5A44"
OWL_DARK = "#43362A"
OWL_FACE = "#B29772"
OWL_MOON = "#CDB997"
OWL_WING = [(0, -1.5), (8, -3), (16, -3.5), (24, -2.5), (29, 0), (30, 4), (28, 8), (24, 11), (19, 11.5),
            (15, 10.5), (11, 11.5), (6, 10.5), (2, 9), (0, 7)]


def owl(phase):
    """A great horned owl seen from behind and below as it flies off: broad rounded wings, soft slow beats."""
    bob = 2.2 * math.sin(phase - 0.5)
    angle = wingbeat(phase, 6, 24, 30, 0.9, droop=6)
    chord = 0.85 - 0.15 * math.cos(phase)
    wl, wr = pair((45, 52 + bob), (55, 52 + bob), angle, chord)
    art = Art()
    for w in (wl, wr):
        art.fill(OWL, w.poly(OWL_WING))
        # Barred flight feathers, and the slotted tips.
        art.stroke(OWL_DARK, "".join(w.line([(x, 1), (x + 1.5, 10)]) for x in (8, 13, 18, 23)), 0.9, 0.7)
        art.stroke(OWL_DARK, w.line([(2, 4), (14, 3.5), (27, 5)]), 0.7, 0.6)
    art.stroke(OWL_MOON, wl.line([(1, -1.5), (10, -3.2), (20, -3.2), (27, -1.2)]), 0.7, 0.45)
    art.stroke(OWL_MOON, wr.line([(1, -1.5), (10, -3.2), (20, -3.2)]), 0.6, 0.25)
    # A short, fanned tail and a round, heavy body.
    art.fill(OWL_DARK, path([("M", 46.5, 60), ("L", 44, 69), ("C", 47, 70.5, 53, 70.5, 56, 69), ("L", 53.5, 60), ("Z",)], 0, bob))
    body = [("M", 50, 43), ("C", 56, 43, 58.5, 49, 58, 54), ("C", 57.5, 59, 54.5, 62, 50, 62),
            ("C", 45.5, 62, 42.5, 59, 42, 54), ("C", 41.5, 49, 44, 43, 50, 43), ("Z",)]
    head = [("M", 50, 36), ("C", 54.5, 36, 56, 39, 55.5, 42.5), ("C", 55, 45, 52.5, 46, 50, 46),
            ("C", 47.5, 46, 45, 45, 44.5, 42.5), ("C", 44, 39, 45.5, 36, 50, 36), ("Z",)]
    tufts_ = [("M", 45.5, 38), ("L", 44.5, 33), ("L", 47.5, 36.5), ("Z",), ("M", 54.5, 38), ("L", 55.5, 33), ("L", 52.5, 36.5), ("Z",)]
    art.fill(OWL, path(body, 0, bob) + path(head, 0, bob) + path(tufts_, 0, bob))
    art.stroke(OWL_DARK, path([("M", 46, 48), ("L", 47.5, 49), ("M", 50, 49), ("L", 50, 50.5), ("M", 54, 48), ("L", 52.5, 49),
                                ("M", 45.5, 53), ("L", 47, 54.5), ("M", 50, 54), ("L", 50, 55.5), ("M", 54.5, 53), ("L", 53, 54.5)], 0, bob), 0.7, 0.8)
    art.stroke(OWL_MOON, path([("M", 45.2, 40), ("C", 46, 37.3, 48, 36.2, 50, 36.2), ("M", 42.6, 51), ("C", 42.6, 55, 44, 58.5, 46.5, 60.5)], 0, bob), 0.6, 0.45)
    return art


# ---- Specter Moose --------------------------------------------------------------------------------
# Maine's ghost of Lobster Lake, reported from 1891 and in the national papers by 1899: a bull moose
# far bigger than any living one, grey-white all over, with a rack said to span ten feet. Bullets
# went through it or it was gone before they got there. It walks slow and unhurried, head carried
# low under the weight of the rack, a ragged pale coat hanging off its belly and throat. It gives off
# a faint light of its own, its legs thin out into mist towards the ground, and its eyes shine pale.
# Not the ambient moose: longer-legged and gaunter, shaggy where that one is sleek, with a far wider
# rack of many points, and no colour at all.

SPECTER = "#C4C9C4"
SPECTER_FAR = "#959C98"
SPECTER_SHADE = "#A9AFAA"
SPECTER_DETAIL = "#7A827E"
SPECTER_ANTLER = "#D9DCD3"
SPECTER_ANTLER_FAR = "#A3A89F"
SPECTER_MOON = "#F1F4EE"
SPECTER_GLOW = "#DCEBEE"
SPECTER_EYE = "#BFE8F2"


def specter_moose(phase):
    q = Quad("walk", 19.0, 5.0, (13.0, 13.5, 15.0), (15.0, 14.0, 15.5), fold=60, hock=12, hock_swing=24, foot_r=1.1)
    L, D, hump = 19.0, 10.5, 6.5
    rise = 0.6 * math.sin(2 * phase + 0.5)
    pitch = 0.6 * math.sin(2 * phase)
    body = Frame((58, 44.5 + rise), pitch)
    sh, hp = body(-13, 3), body(13, 2)
    legs = q.legs(phase, sh, hp)
    nod = 1.6 * math.sin(2 * phase - 0.4)
    art = Art()

    torso = shape(body, [
        ("M", -L - 1, 1), ("C", -L - 1, -D + 1, -L + 4, -D - hump, -L + 9, -D - hump + 0.5), ("C", -4, -D - 1, 6, -D + 0.5, L - 4, -D),
        ("C", L + 1, -D + 0.5, L + 2, -2, L + 1.5, 2), ("C", L + 1, 5.5, L - 3, 7.5, L - 7, 7), ("C", 0, D - 1.5, -8, D - 1, -L + 4, D - 1.5),
        ("C", -L + 1, D - 2, -L - 1, 5, -L - 1, 1), ("Z",),
    ])
    # The head hangs low and forward off a thick neck, as if the rack weighed it down.
    head = Frame(body(-L - 6, -D + 1), 34 + nod)
    neck = poly([body(-L + 8, -D - hump + 1), head(4, -4.5), head(5, 4), body(-L + 1, 6)])
    # A moose's head: long and heavy, the eye set far back, a Roman-nosed bridge running down to a
    # broad, bulbous muzzle whose upper lip overhangs a small, receding chin.
    skull = shape(head, [
        ("M", 4.5, -3.8), ("C", 2.5, -6.4, -3, -6.6, -6.5, -5.4), ("C", -10, -4.6, -14, -4.6, -17.5, -3.4),
        ("C", -21.5, -2.4, -23.4, 0.4, -23.0, 3.4), ("C", -22.7, 6.2, -21.2, 7.8, -19.2, 7.6),
        ("C", -18.2, 7.0, -17.6, 6.0, -16.6, 6.0), ("C", -16.8, 7.4, -15.8, 8.0, -14.2, 7.6),
        ("C", -10, 6.6, -5, 6.2, -1, 5.4), ("C", 2.5, 4.6, 4.5, 2.4, 4.5, -3.8), ("Z",),
    ])
    # A long bell of ragged hair at the throat, swinging a little as it walks.
    sway = 1.2 * math.sin(2 * phase - 1.0)
    bell = shape(head, [("M", -2, 5.5), ("C", -1.5, 9, -2.5 + sway, 12, -3.5 + sway, 15), ("L", -4.5 + sway, 12.8), ("L", -5.8 + sway, 15.8),
                        ("C", -6.5, 12, -7, 9, -7.5, 6.2), ("Z",)])
    # Big ears set back below the antlers, held out to the side and back.
    # Big, long ears set behind the antlers, cocked up and back.
    ears = shape(head, [("M", 1.6, -4.4), ("C", 5.0, -7.0, 10.0, -6.6, 14.8, -3.0), ("C", 11.0, -0.8, 6.8, 0.4, 3.0, 0.0),
                        ("C", 1.4, -1.0, 1.0, -3.0, 1.6, -4.4), ("Z",)])
    ear_inner = shape(head, [("M", 3.8, -3.8), ("C", 6.8, -5.4, 10.2, -5.0, 13.2, -3.0), ("C", 10.2, -1.6, 7.0, -1.0, 4.4, -1.4), ("Z",)])

    # The light it gives off: a soft halo just outside the body and rack.
    art.stroke(SPECTER_GLOW, torso + neck + skull, 7.0, 0.08)
    art.stroke(SPECTER_GLOW, torso + neck + skull, 3.5, 0.12)

    def lower(pts):
        # The leg below the wrist or hock, fading as it goes down into mist.
        return pts[2:]

    # A low bank of mist, fixed under the body from forefeet to hind feet.
    mist = ((30, 0.4, 2.2), (34, -0.2, 3.0), (39, 0.2, 2.6), (44, -0.3, 3.2), (49, 0.3, 2.4), (54, -0.2, 3.0),
            (59, 0.2, 2.6), (64, -0.3, 3.2), (69, 0.2, 2.6), (74, -0.2, 3.0), (79, 0.3, 2.4), (83, 0.4, 1.8))

    def legs_of(names, color):
        for n in names:
            pts = legs[n]
            radii = (4.6, 2.4, 1.4, 0.9) if n[0] == "f" else (5.6, 2.8, 1.5, 0.9)
            limb(art, pts[:3], radii[:3], color)
            # Below the wrist or hock the leg thins out, and is gone into mist before the hoof.
            limb(art, lower(pts), radii[2:], color)

    # Antlers on the far side first.
    def rack(root, color, s):
        # A bull moose's antler seen from the side: a long, broad paddle lifting up and back from the
        # skull at about thirty degrees, about as long as the head, widest towards the back, its
        # upper rim set with short, blunt points. A notch splits off a small brow palm that reaches
        # forward and up over the face with three points of its own. It nods with the head.
        lift = math.radians(18 - 0.5 * nod)
        ax = (math.cos(lift), -math.sin(lift))     # along the paddle: back and up
        up = (-math.sin(lift), -math.cos(lift))    # across it: up and a little forward

        def pt(u, v):
            return (root[0] + (ax[0] * u + up[0] * v) * s, root[1] + (ax[1] * u + up[1] * v) * s)

        # Width of the paddle along its length, from the beam out to the rounded back end.
        widths = [(1.5, 2.0), (3.5, 2.4), (6.5, 3.8), (10, 5.4), (13.5, 6.4), (17, 6.8), (20, 6.2), (22.5, 4.6), (24, 2.6), (24.6, 0.8)]
        lower = [pt(u, -0.6 * math.sin(math.pi * u / 24.6)) for u in (0, 4, 8, 12, 16, 20, 24.6)]
        rim = [pt(u, w) for u, w in reversed(widths)]
        out = poly(lower + rim + [pt(1.0, 1.4)])
        # Short, blunt points along the rim, leaning back a little more towards the back.
        # Uneven, the way real points are: some longer, some barely more than a bump.
        points = [(7.5, 1.6, 0.1), (11, 2.4, 0.2), (14, 1.8, 0.3), (16.8, 2.8, 0.4), (19.6, 2.2, 0.55), (22.2, 2.6, 0.75)]
        for u, ln, lean in points:
            w = next(wv for uu, wv in reversed(widths) if uu <= u + 1.5)
            out += capsule(pt(u, w - 0.5), pt(u + lean * ln, w + ln), 1.0, 0.5)
        out += capsule(pt(23.8, 1.8), pt(26.2, 1.6), 0.9, 0.45)
        # The brow palm, split off by a notch, reaching forward and up.
        brow = [pt(0.8, 1.0), pt(-0.6, 2.2), pt(-2.2, 4.8), pt(-2.6, 7.0), pt(-0.8, 7.2), pt(0.4, 5.0), pt(1.2, 3.0)]
        out += poly(brow)
        out += "".join(capsule(pt(a, b), pt(c, d), 0.75, 0.35) for a, b, c, d in (
            (-2.0, 5.0, -4.4, 6.4), (-1.8, 6.6, -2.6, 9.0), (-0.2, 6.6, 0.6, 8.6)))
        art.fill(color, out)

    legs_of(("ff", "hf"), SPECTER_FAR)
    rack(head(-0.6, -8.4), SPECTER_ANTLER_FAR, 0.9)
    chest = poly([body(-L - 1, 1), body(-L + 6, -D - 2), head(4, -4.5), head(5, 4), body(-L + 3, 8)]) + circle(head(3, 0), 5.0)
    chest += poly([head(4, -5), body(-L + 9, -D - hump + 1), body(-L + 2, 2), head(5, 4.5)])
    art.fill(SPECTER, chest + neck + skull + bell)
    art.fill(SPECTER, torso)
    # Ragged hair hanging off the belly and the neck.
    belly = [body(-L + 2, D - 2), body(-6, D - 0.5), body(6, D - 1), body(L - 6, 6.5)]
    shag = "".join(fringe(belly[i], belly[i + 1], 1.2, 5, -1, 4.2, 1.2, 0.05, 0.95, 0.2) for i in range(3))
    shag += fringe(body(-L + 1, 6), head(5, 4), 1.2, 4, -1, 3.0, 1.0, 0.1, 0.9, 0.3)
    art.fill(SPECTER, shag)
    art.fill(SPECTER_SHADE, shape(body, [("M", -L + 4, D - 3.5), ("C", -6, D - 1.5, 6, D - 2, L - 6, 5), ("L", L - 7, 6.8),
                                         ("C", 4, D - 0.5, -6, D, -L + 4, D - 1.5), ("Z",)]), 0.8)
    # Gaunt: the ribs and the hollow in front of the hip show through the coat.
    art.stroke(SPECTER_DETAIL, "".join(shape(body, [("M", -7 + 3.2 * k, -2.5), ("C", -6 + 3.2 * k, 1, -6.5 + 3.2 * k, 4, -8 + 3.2 * k, 6.5)]) for k in range(4))
               + shape(body, [("M", L - 8, -D + 1.5), ("C", L - 4, -3, L - 3.5, 2, L - 6, 6)]), 0.5, 0.5)
    # The heavy muzzle in shade, hanging over the chin.
    art.fill(SPECTER_SHADE, shape(head, [("M", -16.5, -3.8), ("C", -21.5, -2.4, -23.4, 0.4, -23.0, 3.4), ("C", -22.7, 6.2, -21.2, 7.8, -19.2, 7.6),
                                         ("C", -18.2, 7.0, -17.6, 6.0, -16.6, 6.0), ("C", -18.6, 3.5, -18.4, 0, -16.5, -3.8), ("Z",)]), 0.6)
    # A long nostril slit high on the muzzle, the crease where the lip hangs over the chin, and the
    # hollow under the eye.
    art.fill(SPECTER_DETAIL, shape(head, [("M", -18.0, -0.4), ("C", -19.8, -1.2, -21.6, 0.2, -21.6, 2.4), ("C", -20.4, 1.0, -19.2, 0.6, -18.0, -0.4), ("Z",)]), 0.85)
    art.stroke(SPECTER_DETAIL, shape(head, [("M", -16.6, 6.0), ("C", -15.4, 5.0, -13.2, 4.8, -11.5, 5.4)])
               + shape(head, [("M", -6.5, -1.2), ("C", -8.5, 0.6, -11, 1.2, -13.5, 0.8)]), 0.45, 0.6)
    rack(head(-2.6, -5.8), SPECTER_ANTLER, 1.0)
    # The ears lie back below the palms. Drawn over the near palm's root so they read against it.
    art.fill(SPECTER, ears)
    art.fill(SPECTER_SHADE, ear_inner)
    # Outline only the ear's free edges, so its root runs smoothly into the head.
    art.stroke(SPECTER_DETAIL, shape(head, [("M", 1.6, -4.4), ("C", 5.0, -7.0, 10.0, -6.6, 14.8, -3.0), ("C", 11.0, -0.8, 6.8, 0.4, 3.0, 0.0)]), 0.4, 0.6)
    legs_of(("fn", "hn"), SPECTER)
    art.stroke(SPECTER_MOON, "".join([
        shape(body, [("M", -L + 3, -D - hump + 1.8), ("C", -L + 8, -D - hump, -6, -D - 1, 4, -D - 0.4), ("C", 9, -D, 13, -D, L - 1, -D + 1.5)]),
        shape(head, [("M", 1, -4.6), ("C", -3, -5.8, -9, -4.6, -14, -3.8), ("C", -17, -3.2, -19.5, -2.2, -20.8, 0)]),
    ]), 0.6, 0.7)
    # Mist lying on the ground round its hooves: low, soft banks sitting on the ground, which stay
    # where they are as the legs step through them, only stirring a little.
    def bank(cx, w, h):
        return path([("M", cx - w, GROUND), ("C", cx - w, GROUND - h, cx + w, GROUND - h, cx + w, GROUND), ("Z",)])

    for k, (x, dy, r) in enumerate(mist):
        stir = 0.6 * math.sin(phase + k * 1.3)
        art.fill(SPECTER_GLOW, bank(x + stir, r * 2.4, r * 1.9 + dy), 0.16)
        art.fill(SPECTER_GLOW, bank(x + stir + 1.2, r * 1.4, r * 1.2 + dy), 0.16)
    eyes(art, SPECTER_EYE, [head(-5.5, -3.0)], 1.6, 0.55)
    return art


# ---- Regional wildlife ---------------------------------------------------------------------------
# Ordinary animals that wander through the background of the search, each only in the states it lives
# in, and the animals behind false reports. Life-size and at their own pace in the scene, so they're
# drawn plainly, in their own muted colours, and never made more striking than they are.


class Quad:
    """
    Leg geometry for a four-legged animal seen side-on, facing left. Each foot follows `foot_cycle`,
    so a planted foot stays put on the ground. A fore leg runs shoulder, elbow, wrist (a hoofed
    animal's "knee") and foot; a hind leg hip, stifle, hock and foot. `fore` and `hind` are the three
    bone lengths of each. `fold` is how far the lower fore leg tucks back as it swings (degrees, at
    the top of the lift), and `hock` the hind cannon's usual slope back from upright, with `hock_swing`
    more while it's lifted. A plantigrade animal, like a bear, has a short last bone laid nearly flat.
    """

    def __init__(self, gait, stride, lift, fore, hind, fold=55.0, hock=14.0, hock_swing=20.0,
                 duty=None, fore_off=0.0, hind_off=0.0, foot_r=1.0, fore_hock=0.0):
        self.gait, self.stride, self.lift = gait, stride, lift
        self.fore, self.hind = fore, hind
        self.fold, self.hock, self.hock_swing = fold, hock, hock_swing
        self.duty = duty if duty is not None else (0.5 if gait == "trot" else 0.64)
        self.fore_off, self.hind_off, self.foot_r = fore_off, hind_off, foot_r
        # A plantigrade forefoot lies flat too: its wrist sits a little behind the toes.
        self.fore_hock = fore_hock

    def offsets(self):
        if self.gait == "trot":
            return {"hn": 0.0, "ff": 0.0, "fn": math.pi, "hf": math.pi}
        # A walk's lateral sequence: near hind, near fore, far hind, far fore, a quarter apart.
        return {"hn": 0.0, "fn": math.pi * 0.5, "hf": math.pi, "ff": math.pi * 1.5}

    def legs(self, phase, sh, hp):
        out = {}
        for name, off in self.offsets().items():
            ph = phase + off
            fwd, lift = foot_cycle(ph, self.stride, self.lift, self.duty)
            up = lift / self.lift if self.lift else 0.0
            if name[0] == "f":
                upper, lower, cannon = self.fore
                foot = (sh[0] - fwd + self.fore_off, GROUND - self.foot_r - lift)
                a = math.radians(self.fold * up - self.fore_hock)
                wrist = (foot[0] - cannon * math.sin(a), foot[1] - cannon * math.cos(a))
                elbow = reach(sh, wrist, upper, lower, 1)
                out[name] = (sh, elbow, wrist, foot)
            else:
                thigh, shin, cannon = self.hind
                foot = (hp[0] - fwd + self.hind_off, GROUND - self.foot_r - lift)
                b = math.radians(self.hock + self.hock_swing * up)
                hock = (foot[0] + cannon * math.sin(b), foot[1] - cannon * math.cos(b))
                stifle = reach(hp, hock, thigh, shin, -1)
                out[name] = (hp, stifle, hock, foot)
        return out


def limb(art, pts, radii, color):
    """A leg as a chain of tapered bones through `pts`, with a radius at each joint."""
    art.fill(color, "".join(capsule(pts[i], pts[i + 1], radii[i], radii[i + 1]) for i in range(len(pts) - 1)))


def hoof(art, foot, color, size=1.0):
    """A small hoof under `foot`, toe forward (to the left)."""
    x, y = foot
    s = size
    art.fill(color, path([("M", x + 1.2 * s, y - 1.2 * s), ("L", x - 1.4 * s, y - 1.0 * s), ("L", x - 2.0 * s, y + 1.0 * s),
                          ("L", x + 1.4 * s, y + 1.0 * s), ("Z",)]))


def paw(art, foot, color, size=1.0, claws=None):
    """A rounded paw on the ground under `foot`, with claws if there's a colour for them."""
    x, y = foot
    s = size
    art.fill(color, path([("M", x - 2.6 * s, y + 1.0 * s), ("C", x - 2.8 * s, y - 1.4 * s, x + 1.8 * s, y - 1.6 * s, x + 2.0 * s, y + 1.0 * s), ("Z",)]))
    if claws:
        art.stroke(claws, "".join(f"M{f(x - 2.2 * s + k * 1.1 * s)},{f(y + 0.8 * s)}L{f(x - 3.1 * s + k * 1.1 * s)},{f(y + 1.2 * s)}"
                                  for k in range(3)), 0.45, 0.9)


def chain(start, angle, step, count, bend):
    """Points along a tail or neck: from `start`, `count` steps of `step`, turning by bend(i) each step."""
    pts = [start]
    a = angle
    for i in range(count):
        a += bend(i)
        pts.append(ray(pts[-1], a, step))
    return pts


def taper(pts, r0, r1):
    """A smooth filled band along `pts`, `r0` wide at the start and `r1` at the end."""
    n = len(pts) - 1
    left, right = [], []
    for i, p in enumerate(pts):
        q0 = pts[max(0, i - 1)]
        q1 = pts[min(n, i + 1)]
        dx, dy = q1[0] - q0[0], q1[1] - q0[1]
        d = math.hypot(dx, dy) or 1e-6
        nx, ny = -dy / d, dx / d
        r = r0 + (r1 - r0) * i / max(1, n)
        left.append((p[0] + nx * r, p[1] + ny * r))
        right.append((p[0] - nx * r, p[1] - ny * r))
    return poly(left + list(reversed(right)))


# ---- Coyote ---------------------------------------------------------------------------------------
# A lean, grizzled grey-tan dog at an easy trot, head level and tail carried low with a dark tip.
# The same animal with sarcoptic mange is the usual answer to a Chupacabra report: thin and hunched,
# almost bald, grey wrinkled skin with a few ragged tufts left on the back, and a bare, rat-like tail.

COYOTE = "#86765F"
COYOTE_FAR = "#665A49"
COYOTE_DETAIL = "#54493B"
COYOTE_PALE = "#C4B69C"
COYOTE_MOON = "#D8CCB3"
MANGE_SKIN = "#7E766C"
MANGE_FAR = "#5F5952"
MANGE_DETAIL = "#4E4943"
MANGE_MOON = "#C9C2B6"


def canid(phase, coat, far, detail, moon, pale, mangy=False, fox=False):
    q = Quad("trot", 15.0, 5.0, (10.5, 10.5, 7.0), (11.5, 11.5, 8.5), fold=70, hock=16, hock_swing=28, foot_r=1.0)
    if fox:
        q = Quad("trot", 13.0, 4.5, (9.0, 9.2, 6.0), (10.0, 10.2, 7.0), fold=70, hock=16, hock_swing=28, foot_r=0.9)
    rise = 0.6 * math.sin(2 * phase + 0.4)
    pitch = 0.8 * math.sin(2 * phase)
    lean = 0.86 if mangy else 1.0
    top = 66.0 if not fox else 69.0
    body = Frame((51, top + rise), pitch)
    sh, hp = body(-13, 3), body(13, 2)
    legs = q.legs(phase, sh, hp)
    head = Frame(body(-22, -8 + (1.5 if mangy else 0)), -4 + (10 if mangy else 0) + 2 * math.sin(2 * phase + 0.5))
    art = Art()
    r_fore = (3.2 * lean, 1.8 * lean, 1.3, 1.0) if not fox else (2.7, 1.5, 1.0, 0.85)
    r_hind = (4.4 * lean, 2.2 * lean, 1.4, 1.0) if not fox else (3.8, 1.8, 1.1, 0.85)
    leg_far = detail if fox else far
    leg_near = "#2E2620" if fox else coat

    def legs_of(names, color, upper):
        for n in names:
            pts = legs[n]
            radii = r_fore if n[0] == "f" else r_hind
            limb(art, pts, radii, color)
            # A fox's black stockings stop at the elbow and stifle; above them it's red.
            if upper != color:
                limb(art, pts[:2], radii[:2], upper)
            paw(art, pts[3], color, 0.75 if fox else 0.9, claws=detail if mangy else None)

    legs_of(("ff", "hf"), "#241E19" if fox else leg_far, far if fox else leg_far)

    # The tail: a coyote's carried low and bushy, a fox's held out long behind, the mangy one bare.
    if fox:
        tail = chain(body(17, -5), -62, 3.0, 7, lambda i: 4 + 3 * math.sin(phase * 2 - i * 0.6))
        art.fill(coat, taper(tail, 2.6, 3.6))
        art.fill("#E6DED0", taper(tail[-3:], 3.0, 3.4) + circle(tail[-1], 3.3))
    elif mangy:
        tail = chain(body(18, -4), -30, 2.6, 8, lambda i: 3 + 2 * math.sin(phase * 2 - i * 0.6))
        art.fill(coat, taper(tail, 1.4, 0.45))
        art.fill(detail, circle(tail[1], 1.7), 0.8)
    else:
        tail = chain(body(18, -4), -52, 2.8, 7, lambda i: 2 + 2.5 * math.sin(phase * 2 - i * 0.6))
        art.fill(coat, taper(tail, 2.0, 2.6) + taper(tail[-2:], 2.6, 0.6))
        art.fill(detail, taper(tail[-3:], 2.5, 0.5))

    # A deep chest, a tucked waist and a narrow rump.
    if mangy:
        torso = shape(body, [
            ("M", -18, -1), ("C", -18, -5.5, -14, -7.5, -9, -7), ("C", -3, -6.5, 4, -7.5, 12, -7.5),
            ("C", 17, -7, 19.5, -3, 19, 0.5), ("C", 18.5, 3.5, 15, 4.5, 11, 3), ("C", 6, 1.5, 1, 1.5, -4, 4.5),
            ("C", -9, 7, -14, 7, -16.5, 5), ("C", -18.5, 3, -18.5, 1, -18, -1), ("Z",),
        ])
    else:
        torso = shape(body, [
            ("M", -19, -1), ("C", -19, -5, -15, -7, -10, -6.6), ("C", -2, -6.2, 6, -6.6, 13, -6.2),
            ("C", 18, -5.8, 20, -3, 19.5, 0.5), ("C", 19, 3.5, 16, 4.5, 12, 3.5), ("C", 7, 2.4, 2, 2.4, -4, 4.5),
            ("C", -9, 6.4, -15, 6.4, -17.5, 4.6), ("C", -19.5, 3, -19.5, 1, -19, -1), ("Z",),
        ])
    neck = poly([body(-12, -6.5), head(2.5, -4.5), head(3.5, 2.5), body(-18, 4)])
    skull = shape(head, [
        ("M", 3.5, -3), ("C", 2.5, -6, -1.5, -6.5, -4.5, -5.5), ("L", -11.5, -2.4), ("C", -12.6, -1.9, -12.6, -0.4, -11.6, 0.1),
        ("L", -5, 1.6), ("C", -1, 2.6, 3.5, 1.6, 3.5, -3), ("Z",),
    ])
    ear = shape(head, [("M", -1, -5.2), ("L", 0.6, -11.5 if not fox else -11), ("L", 3, -4.2), ("Z",)])
    far_ear = shape(head, [("M", 0.6, -5), ("L", 2.8, -10.8), ("L", 4.2, -3.8), ("Z",)])
    art.fill(far, far_ear)
    art.fill(coat, torso + neck + skull + ear)
    if fox:
        art.fill("#E6DED0", shape(head, [("M", -4, 1.4), ("L", -11.5, 0), ("L", -10.6, -1.2), ("L", -3, -0.5), ("Z",)])
                 + poly([body(-18, 2), body(-14.5, 6.5), head(1.5, 2.4), head(-2, 1.2)]))
        art.fill("#241E19", shape(head, [("M", -0.3, -10), ("L", 0.6, -11), ("L", 1.6, -9.6), ("Z",)]))
    elif not mangy:
        art.fill(pale, poly([body(-18.5, 2), body(-14, 7), head(1, 2.4), head(-3, 1.4)]), 0.75)
        art.fill(pale, shape(head, [("M", -4, 1.4), ("L", -11, 0), ("L", -10.5, -0.8), ("L", -3.5, -0.2), ("Z",)]), 0.6)
    art.fill(INK, circle(head(-12, -1.1), 0.75))

    legs_of(("fn", "hn"), leg_near, coat)

    if mangy:
        # What fur is left: a few ragged tufts along the spine and shoulders. Everywhere else the
        # skin is bare, thickened and folded into wrinkles.
        art.fill(COYOTE_FAR, "".join(poly([body(x - 1.6, -7.2), body(x + 0.2, -9.6 - 0.6 * math.sin(x)), body(x + 1.8, -7.0)])
                                     for x in (-9, -6, -2, 7, 10)), 0.9)
        art.stroke(detail, "".join(shape(body, [("M", x, -4), ("Q", x + 1.2, -1, x, 2)]) for x in (-9, -5.5, 9))
                   + "".join(shape(body, [("M", x - 2, y), ("Q", x, y - 0.8, x + 2, y)]) for x, y in ((-15, 1), (-14.5, 3.5), (15, -2), (14.5, 0.5))),
                   0.45, 0.55)
        # The ribs and hip bones showing through.
        art.stroke(detail, "".join(shape(body, [("M", x, -3), ("Q", x - 0.6, 0, x - 0.2, 3)]) for x in (-2, 0.5, 3)), 0.4, 0.45)
        art.stroke(detail, "".join(side_stroke(legs[n][0], legs[n][1], 3.0, 0.2, 0.8, 1, inset=0.6) for n in ("fn", "hn")), 0.5, 0.7)
    else:
        art.stroke(detail, "".join([
            shape(body, [("M", -10, -7), ("C", -8, -3, -8.5, 1, -11, 4)]),
            shape(body, [("M", 9, -7), ("C", 14, -4, 14.5, 0, 12, 3)]),
        ]), 0.5, 0.75)
    art.stroke(moon, "".join([
        shape(body, [("M", -16, -6), ("C", -12, -8.6, -5, -8.4, 4, -8), ("C", 9, -7.8, 13, -7.8, 16, -6.5)]),
        shape(head, [("M", 1, -5.5), ("C", -2.5, -6, -6, -4.4, -11, -2.6)]),
    ]), 0.55, 0.45)
    eyes(art, "#C9D36A", [head(-5.2, -3.2)], 1.1, 0.42)
    return art


def coyote(phase):
    """A coyote at an easy trot: lean and grizzled, head level, bushy tail low with a dark tip."""
    return canid(phase, COYOTE, COYOTE_FAR, COYOTE_DETAIL, COYOTE_MOON, COYOTE_PALE)


def mangy_coyote(phase):
    """A coyote with sarcoptic mange: thin, hunched, almost bald, wrinkled grey skin and a bare tail."""
    return canid(phase, MANGE_SKIN, MANGE_FAR, MANGE_DETAIL, MANGE_MOON, MANGE_SKIN, mangy=True)


FOX = "#8E4F2C"
FOX_FAR = "#6E3D23"
FOX_DETAIL = "#5A321E"
FOX_MOON = "#D9AE8A"


def red_fox(phase):
    """A red fox trotting: small and slim, rusty red, black stockings, white chin and a white-tipped brush."""
    return canid(phase, FOX, FOX_FAR, FOX_DETAIL, FOX_MOON, "#E6DED0", fox=True)


# ---- Black bear -----------------------------------------------------------------------------------
# A black bear ambling: heavy, the head carried low on a short neck, a rise of muscle over the
# shoulders, short round ears, a tan muzzle and hardly any tail. It walks flat-footed, so the hind
# heel and fore wrist come down on the ground.

BEAR = "#1F1C1A"
BEAR_FAR = "#2E2A27"
BEAR_DETAIL = "#3B3632"
BEAR_MUZZLE = "#6A5644"
BEAR_MOON = "#8F897F"


def black_bear(phase):
    q = Quad("walk", 15.0, 4.0, (10.5, 10.0, 3.2), (11.0, 10.5, 5.0), fold=40, hock=72, hock_swing=-30,
             duty=0.66, fore_hock=-20, foot_r=2.4)
    rise = 0.9 * math.sin(2 * phase + 0.6)
    roll = 1.0 * math.sin(2 * phase)
    body = Frame((51, 63 + rise), roll)
    sh, hp = body(-15, 5), body(14, 4)
    legs = q.legs(phase, sh, hp)
    nod = 2.5 * math.sin(2 * phase - 0.5)
    head = Frame(body(-24, 1), 10 + nod)
    art = Art()
    r_fore = (6.0, 4.2, 3.2, 2.6)
    r_hind = (7.2, 4.6, 3.2, 2.6)

    def legs_of(names, color):
        for n in names:
            pts = legs[n]
            limb(art, pts, r_fore if n[0] == "f" else r_hind, color)
            paw(art, pts[3], color, 1.5, claws=BEAR_MUZZLE)

    legs_of(("ff", "hf"), BEAR_FAR)
    # A big barrel of a body, highest at the shoulders and again at the rump, with a stub of tail.
    torso = shape(body, [
        ("M", -21, 2), ("C", -21, -6, -17, -11, -10, -11.5), ("C", -4, -12, 2, -10, 8, -10.5),
        ("C", 15, -11, 21, -8, 21.5, -1), ("C", 22, 5, 18, 10, 11, 10), ("C", 4, 10, -4, 11, -11, 11),
        ("C", -17, 11, -21, 8, -21, 2), ("Z",),
    ])
    neck = poly([body(-13, -11), head(4, -5), head(4, 4), body(-18, 8)])
    skull = shape(head, [
        ("M", 4.5, -4), ("C", 3, -7.5, -2, -8, -5, -6.5), ("C", -7, -5.5, -8, -3.5, -10.5, -2.6),
        ("C", -12, -2, -12.2, 0.4, -11, 1), ("L", -5, 2.6), ("C", -1, 3.6, 4.5, 2.6, 4.5, -4), ("Z",),
    ])
    ears = circle(head(0.5, -7.2), 2.0) + circle(head(2.5, -6.8), 1.8)
    art.fill(BEAR, torso + neck + skull + ears + circle(body(21, -5), 1.6))
    art.fill(BEAR_MUZZLE, shape(head, [("M", -5.5, -5), ("C", -7.5, -4, -9, -3, -10.8, -2.3), ("C", -12, -1.6, -11.8, 0.4, -10.8, 0.8),
                                        ("L", -5.5, 2.2), ("C", -4.2, 0, -4.2, -3, -5.5, -5), ("Z",)]), 0.9)
    art.fill(INK, circle(head(-11.6, -1.3), 0.9))
    legs_of(("fn", "hn"), BEAR)
    art.stroke(BEAR_DETAIL, "".join([
        shape(body, [("M", -12, -8), ("C", -9, -3, -9, 3, -12, 8)]),
        shape(body, [("M", 10, -8), ("C", 15, -4, 15.5, 2, 12, 7)]),
    ]), 0.6, 0.85)
    art.stroke(BEAR_MOON, "".join([
        shape(body, [("M", -18, -6), ("C", -14, -11, -6, -12, 2, -10.5), ("C", 9, -11, 16, -10.5, 20, -5)]),
        shape(head, [("M", 2, -7), ("C", -2, -7.5, -5, -6, -7.5, -4.4)]),
    ]), 0.6, 0.4)
    eyes(art, "#D8B54A", [head(-5.6, -4.4)], 1.0, 0.4)
    return art


# ---- Deer kin: elk, moose, caribou and pronghorn ----------------------------------------------------
# All four walk the same way, on long legs with the lower leg folding back as it swings, so they
# share the legs and differ in their build, coat, head and what they carry on it.

def antler(art, base, beam_angles, step, tines, color, width=1.1):
    """An antler from `base`: a beam bending through `beam_angles`, and tines (beam index, angle, length) off it."""
    beam = [base]
    for a in beam_angles:
        beam.append(ray(beam[-1], a, step))
    n = len(beam) - 1
    art.fill(color, "".join(capsule(beam[i], beam[i + 1], width * (1 - 0.45 * i / n), width * (1 - 0.45 * (i + 1) / n)) for i in range(n)))
    for i, a, length in tines:
        art.fill(color, capsule(beam[i], ray(beam[i], a, length), width * 0.6, width * 0.25))
    return beam


def deer_kin(phase, kind):
    if kind == "elk":
        q = Quad("walk", 17.0, 5.0, (10.0, 10.5, 11.0), (12.0, 12.0, 12.0), fold=65, hock=12, hock_swing=26, foot_r=1.0)
        top, sh_x, hp_x, length, depth = 61.5, -14, 14, 20, 9
        coat, far, dark, rump, moon = "#86684A", "#664F38", "#4A3627", "#D2BE98", "#D9C6A4"
    elif kind == "moose":
        q = Quad("walk", 19.0, 6.0, (11.0, 12.0, 13.5), (13.0, 13.0, 14.0), fold=65, hock=12, hock_swing=26, foot_r=1.0)
        top, sh_x, hp_x, length, depth = 57.0, -14, 13, 20, 10
        coat, far, dark, rump, moon = "#2F2621", "#3F342E", "#231C18", "#2F2621", "#8E8174"
    elif kind == "caribou":
        q = Quad("walk", 15.0, 4.5, (9.0, 9.5, 9.0), (10.5, 10.5, 10.0), fold=65, hock=12, hock_swing=26, foot_r=1.4)
        top, sh_x, hp_x, length, depth = 66.5, -13, 13, 19, 9
        coat, far, dark, rump, moon = "#6C5F4F", "#544A3E", "#3E362D", "#DAD3C6", "#D4CCBE"
    else:  # pronghorn
        q = Quad("walk", 13.0, 4.5, (7.5, 8.0, 9.0), (9.0, 9.0, 9.5), fold=70, hock=12, hock_swing=26, foot_r=0.8)
        top, sh_x, hp_x, length, depth = 71.0, -11, 11, 15, 7
        coat, far, dark, rump, moon = "#A97A46", "#7F5C36", "#2A2320", "#ECE5D7", "#E2C9A2"
    rise = 0.7 * math.sin(2 * phase + 0.5)
    pitch = 0.8 * math.sin(2 * phase)
    body = Frame((51, top + rise), pitch)
    sh, hp = body(sh_x, 3), body(hp_x, 2)
    legs = q.legs(phase, sh, hp)
    nod = 2.0 * math.sin(2 * phase - 0.4)
    art = Art()
    L, D = length, depth
    shins = {"elk": (3.8, 2.2, 1.3, 1.0), "moose": (4.4, 2.6, 1.5, 1.2), "caribou": (3.8, 2.3, 1.5, 1.3), "pronghorn": (3.0, 1.6, 0.9, 0.7)}[kind]
    thighs = {"elk": (5.6, 2.8, 1.4, 1.0), "moose": (6.0, 3.0, 1.6, 1.2), "caribou": (5.4, 2.8, 1.6, 1.3), "pronghorn": (4.4, 2.2, 1.0, 0.7)}[kind]
    leg_near = {"elk": "#3F2F22", "moose": "#8A7C6A", "caribou": "#4F4539", "pronghorn": coat}[kind]
    leg_far = {"elk": "#33261C", "moose": "#6C6153", "caribou": "#40382E", "pronghorn": far}[kind]

    def legs_of(names, color, hoof_color):
        for n in names:
            pts = legs[n]
            radii = shins if n[0] == "f" else thighs
            limb(art, pts, radii, color)
            # A moose's long legs are pale only below the body; above, they're its dark coat.
            if kind == "moose":
                limb(art, pts[:2], radii[:2], coat if color == leg_near else far)
            hoof(art, pts[3], hoof_color, 1.25 if kind == "caribou" else (0.8 if kind == "pronghorn" else 1.0))

    legs_of(("ff", "hf"), leg_far, "#1B1714")
    # The body: a barrel with the withers high, and for the moose a great hump of shoulder.
    hump = 5.0 if kind == "moose" else (2.0 if kind in ("elk", "caribou") else 0.5)
    torso = shape(body, [
        ("M", -L - 1, 1), ("C", -L - 1, -D + 1, -L + 4, -D - hump, -L + 9, -D - hump + 0.4), ("C", -4, -D - 0.5, 6, -D + 0.5, L - 4, -D),
        ("C", L + 1, -D + 0.5, L + 2, -2, L + 1.5, 2), ("C", L + 1, 5.5, L - 3, 7.5, L - 7, 7), ("C", 0, D + 0.5, -8, D, -L + 4, D - 0.5),
        ("C", -L + 1, D - 1, -L - 1, 5, -L - 1, 1), ("Z",),
    ])
    # The neck rises up and forward from the withers to the head.
    if kind == "moose":
        head = Frame(body(-L - 7, -D - 2), 26 + nod)
        neck = poly([body(-L + 7, -D - 4), head(4, -4), head(5, 4), body(-L - 1, 4)])
    elif kind == "pronghorn":
        head = Frame(body(-L - 4, -D - 13), 8 + nod)
        neck = taper([body(-L + 2, -D + 3), body(-L - 1.5, -D - 4), head(2, -1)], 4.6, 2.4)
    else:
        head = Frame(body(-L - 5, -D - 12), 12 + nod)
        neck = taper([body(-L + 3, -D + 3), body(-L - 1, -D - 4), head(2, -1)], 6.4, 3.4)
    if kind == "moose":
        skull = shape(head, [
            ("M", 4.5, -3.5), ("C", 2, -6, -4, -6, -9, -4.5), ("C", -12, -3.8, -15.5, -3, -16.5, -1),
            ("C", -17.5, 1, -17, 3.5, -15.5, 4), ("C", -13, 4.4, -12, 3, -9, 3.2), ("C", -4, 3.6, 4.5, 3, 4.5, -3.5), ("Z",),
        ])
        # The bell: a flap of skin and hair hanging from the throat.
        bell = shape(head, [("M", 0, 3), ("C", 0.5, 7, -0.5, 10, -1.5, 11), ("C", -2.4, 9, -3, 6, -3.5, 3.4), ("Z",)])
        ears = shape(head, [("M", 3, -4), ("L", 8.5, -7.2), ("L", 4.5, -2), ("Z",)])
        art.fill(coat, neck + skull + bell + ears)
    else:
        skull = shape(head, [
            ("M", 3, -2.5), ("C", 1.5, -4.8, -3, -4.8, -6, -3.6), ("L", -11, -1.6), ("C", -12.2, -1, -12, 1, -10.8, 1.4),
            ("L", -5, 2.4), ("C", -1, 3.4, 3, 2, 3, -2.5), ("Z",),
        ])
        if kind == "pronghorn":
            skull = shape(head, [
                ("M", 2.4, -2), ("C", 1.2, -3.8, -2.4, -3.8, -4.8, -2.9), ("L", -8.8, -1.3), ("C", -9.8, -0.8, -9.6, 0.8, -8.6, 1.1),
                ("L", -4, 1.9), ("C", -0.8, 2.7, 2.4, 1.6, 2.4, -2), ("Z",),
            ])
        ears = shape(head, [("M", 1, -3.4), ("L", 7, -6.4), ("L", 3, -1.4), ("Z",)])
        art.fill(dark if kind == "elk" else coat, neck)
        art.fill(dark if kind == "elk" else coat, skull + ears)
    art.fill(coat, torso)
    # Markings: the elk's dark mane and pale rump, the caribou's white neck and rump, the
    # pronghorn's white belly, rump, throat bands and black cheek.
    if kind == "elk":
        art.fill(dark, "".join(poly([body(-L + 3 + k * 1.2, -D + 1), body(-L - 1 + k * 1.2, -D - 3 + k * 0.4), body(-L + 2 + k * 1.2, D - 2)]) for k in range(3)))
        art.fill(dark, poly([body(-L + 3, -D + 1), body(-L + 7, -D + 1), body(-L + 5, D - 1), body(-L, D - 2)]))
        art.fill(rump, shape(body, [("M", L - 2, -D + 1), ("C", L + 1.5, -D + 1.5, L + 2, -1, L + 1.5, 2), ("C", L + 1, 4.5, L - 1, 5.5, L - 3, 5),
                                     ("C", L - 4, 1, L - 4, -5, L - 2, -D + 1), ("Z",)]))
        art.fill(dark, circle(body(L + 1.3, -D + 1.5), 1.4))
    elif kind == "caribou":
        art.fill(rump, taper([body(-L + 2, -D + 3), body(-L - 1, -D - 4), head(2, -1)], 4.0, 2.6))
        art.fill(rump, "".join(poly([body(-L - 1 + k * 1.4, -D - 2 + k * 2), body(-L - 3 + k * 1.4, -D + 6 + k * 2), body(-L + 1 + k * 1.4, -D + 1 + k * 2)]) for k in range(4)))
        art.fill(rump, shape(body, [("M", L - 1, -2), ("C", L + 1.5, -1, L + 1.5, 4, L - 2, 6), ("C", L - 3, 3, L - 3, 0, L - 1, -2), ("Z",)]))
        art.fill("#4A4034", shape(body, [("M", -L + 3, 3), ("C", -6, 5, 6, 5, L - 4, 3), ("L", L - 5, 5), ("C", 4, 7, -6, 7, -L + 3, 5.5), ("Z",)]), 0.8)
    elif kind == "pronghorn":
        art.fill(rump, shape(body, [("M", -L + 3, 3), ("C", -6, 6, 6, 5, L - 4, 3), ("C", L, 2, L + 1.5, -1, L + 1, -3),
                                     ("C", L + 2, 1, L + 1, 5.5, L - 6, 6.5), ("C", 0, D, -8, D, -L + 3, 5.5), ("Z",)]))
        art.fill(rump, "".join(poly([body(-L + 0.5 + k * 1.8, -D + 2 - k * 4), body(-L - 2.5 + k * 1.8, -D + 0 - k * 4), body(-L - 2 + k * 1.8, -D + 2.6 - k * 4),
                                     body(-L + 1 + k * 1.8, -D + 4.4 - k * 4)]) for k in range(2)))
        art.fill(dark, shape(head, [("M", -2.5, 1), ("C", -3.5, 2.2, -1.5, 2.6, -0.5, 1.6), ("Z",)]) + circle(head(-9.4, -0.3), 0.7))
        art.fill(dark, shape(head, [("M", -4.8, -2.9), ("L", -8.8, -1.3), ("L", -8.6, -0.3), ("L", -4.2, -1.6), ("Z",)]), 0.6)
    elif kind == "moose":
        art.fill("#5A4C42", shape(head, [("M", -13, -2.4), ("C", -15, -2, -16, -0.5, -16, 1.4), ("L", -14, 1), ("Z",)]), 0.8)
    if kind != "pronghorn":
        art.fill(INK, circle(head(-11.2 if kind != "moose" else -16, 0), 0.75))

    # What each carries on its head.
    if kind == "elk":
        for dx, shade in ((1.2, "#9C8F76"), (0.0, "#CBBE9E")):
            # Each beam sweeps up and back over the shoulders, with its tines curving up and forward.
            antler(art, head(-0.5 + dx, -4), [196, 202, 208, 214, 220, 226, 232], 3.6,
                   [(1, 118, 5.0), (2, 128, 4.4), (3, 158, 5.6), (5, 168, 5.4), (6, 178, 4.0)], shade, 1.15)
    elif kind == "caribou":
        for dx, shade in ((1.2, "#9C927C"), (0.0, "#CEC4AA")):
            # Each beam sweeps up and back, then curves forward at the top into a palm of points.
            beam = antler(art, head(-0.5 + dx, -4), [196, 204, 204, 192, 176, 160, 146], 3.3,
                          [(2, 140, 4.0), (6, 120, 3.2), (7, 150, 3.0), (5, 190, 2.6)], shade, 1.0)
            # The brow tine, flattened into a shovel out over the face.
            shovel = [beam[1], ray(beam[1], 100, 3.5), ray(ray(beam[1], 100, 3.5), 64, 3.0)]
            art.fill(shade, taper(shovel, 0.6, 1.4))
    elif kind == "moose":
        for dx, shade, s in ((1.8, "#8F826B", 0.92), (0.0, "#B8A98B", 1.0)):
            root = head(1 + dx, -5)
            # A short beam out from the skull, then a broad flat palm reaching up and back, its
            # upper rim set with points.
            base = ray(root, 250, 3 * s)
            along = [ray(base, 228, 14 * s * k / 5) for k in range(6)]
            upper = [ray(p, 138, w * s) for p, w in zip(along, (1.2, 4.0, 5.6, 6.2, 5.6, 3.0))]
            lower = [ray(p, 318, w * s) for p, w in zip(along, (1.0, 1.6, 2.0, 2.0, 1.6, 0.6))]
            art.fill(shade, capsule(root, base, 1.5, 1.4) + poly(upper + list(reversed(lower))))
            art.fill(shade, "".join(capsule(p, ray(p, 168, 2.4 * s), 0.75, 0.25) for p in upper[1:]))
    else:
        for dx, shade in ((1.0, "#2E2621"), (0.0, "#161210")):
            base = head(0 + dx, -3.4)
            prong = ray(base, 170, 4.0)
            art.fill(shade, capsule(base, prong, 0.9, 0.7) + capsule(prong, ray(prong, 192, 3.6), 0.7, 0.35)
                     + capsule(prong, ray(prong, 110, 1.6), 0.55, 0.3))

    legs_of(("fn", "hn"), leg_near, "#1B1714")
    art.stroke(far, "".join([
        shape(body, [("M", -L + 7, -D + 2), ("C", -L + 9, -2, -L + 9, 3, -L + 6, D - 2)]),
        shape(body, [("M", L - 8, -D + 1), ("C", L - 4, -3, L - 3.5, 2, L - 6, 6)]),
    ]), 0.6, 0.8)
    art.stroke(moon, "".join([
        shape(body, [("M", -L + 3, -D - hump + 1.5), ("C", -L + 8, -D - hump, -6, -D - 0.6, 4, -D - 0.2), ("C", 9, -D, 13, -D, L - 1, -D + 1.5)]),
        shape(head, [("M", 1, -3.8), ("C", -2.5, -4.6, -6, -3.4, -10, -1.4)]),
    ]), 0.55, 0.4)
    eyes(art, "#9BD15A", [head(-4.4 if kind != "moose" else -7, -1.8 if kind != "moose" else -2.2)], 1.1, 0.42)
    return art


def elk(phase):
    """A bull elk walking: tan body, dark shaggy neck, pale rump and a great swept-back rack."""
    return deer_kin(phase, "elk")


def moose(phase):
    """A bull moose walking: very dark, humped at the shoulder, long pale legs, a drooping nose, a bell and broad palmate antlers."""
    return deer_kin(phase, "moose")


def caribou(phase):
    """A caribou walking: brown-grey with a white neck and mane, a white rump, big hooves and tall antlers with a shovel over the face."""
    return deer_kin(phase, "caribou")


def pronghorn(phase):
    """A pronghorn walking: slim and tan, with a white belly, rump and throat bands, and short black pronged horns."""
    return deer_kin(phase, "pronghorn")


def jackrabbit(phase):
    """A black-tailed jackrabbit bounding: grey-buff, with very long black-tipped ears and no antlers."""
    return hare(phase, rack=False, fur="#857A69", far="#66604F", detail="#4B4539", moon="#D6CDB9", ears=17.0)


# ---- Armadillo and mongoose -----------------------------------------------------------------------
# Two small, low animals that scuttle. The nine-banded armadillo is a domed shell of bands on short
# legs, with a long narrow snout, upright ears and a ringed tail. The small Indian mongoose, brought
# to Hawaii for the rats, is long and low and grizzled brown, with a pointed face and a long tail.

ARMA = "#8E8170"
ARMA_FAR = "#6C6255"
ARMA_BAND = "#5F564A"
ARMA_SKIN = "#9C8F7E"
ARMA_MOON = "#D9CFBF"


def armadillo(phase):
    q = Quad("walk", 7.0, 2.0, (3.5, 3.5, 1.8), (4.0, 4.0, 2.2), fold=40, hock=30, hock_swing=20, foot_r=0.8, duty=0.6)
    rise = 0.3 * math.sin(2 * phase)
    body = Frame((52, 86.5 + rise), 0.6 * math.sin(2 * phase + 0.3))
    sh, hp = body(-7, 1), body(7, 1)
    legs = q.legs(phase, sh, hp)
    head = Frame(body(-11, -0.5), 14 + 3 * math.sin(2 * phase))
    art = Art()

    def legs_of(names, color):
        for n in names:
            limb(art, legs[n], (1.6, 1.1, 0.8, 0.7), color)
            paw(art, legs[n][3], color, 0.55, claws=ARMA_BAND)

    legs_of(("ff", "hf"), ARMA_FAR)
    tail = chain(body(11, -0.5), -70, 1.7, 7, lambda i: 2.5)
    art.fill(ARMA, taper(tail, 1.4, 0.35))
    art.stroke(ARMA_BAND, "".join(segment(ray(tail[i], 0, 1.2 - i * 0.12), ray(tail[i], 180, 1.2 - i * 0.12), 0, 1) for i in range(1, 6)), 0.35, 0.8)
    # The shell: a high dome, the shoulder and hip shields smooth and the bands across the middle.
    shell = shape(body, [("M", -10, 2), ("C", -10, -4, -6, -7.5, 0, -7.5), ("C", 6, -7.5, 11, -4, 11, 2), ("C", 6, 3, -5, 3, -10, 2), ("Z",)])
    skull = shape(head, [("M", 1.5, -2), ("C", 0, -3.2, -2, -3, -3.5, -2), ("L", -8.5, -0.3), ("C", -9.2, 0, -9.2, 0.8, -8.5, 1),
                         ("L", -3, 1.4), ("C", -0.5, 1.8, 1.5, 1, 1.5, -2), ("Z",)])
    ears = shape(head, [("M", -0.6, -2.4), ("L", -0.2, -5.2), ("L", 1.2, -2.2), ("Z",)])
    art.fill(ARMA_SKIN, skull + ears)
    art.fill(ARMA, shell)
    art.stroke(ARMA_BAND, "".join(shape(body, [("M", x, -7.3 + abs(x) * 0.12), ("Q", x + 0.4, -2, x + 0.2, 2.4)]) for x in (-3.6, -2, -0.4, 1.2, 2.8, 4.4))
               + shape(body, [("M", -10, 2), ("C", -5, 3, 6, 3, 11, 2)]), 0.45, 0.9)
    art.stroke(ARMA_BAND, "".join(circle(body(x, y), 0.35) for x, y in ((-7, -3), (-5.5, -5), (-8, -0.5), (7, -3), (8.5, -1), (6, -5))), 0.3, 0.7)
    legs_of(("fn", "hn"), ARMA_SKIN)
    art.stroke(ARMA_MOON, shape(body, [("M", -8.5, -3.5), ("C", -6, -7, 0, -8, 6, -6.5)]), 0.5, 0.5)
    art.fill(INK, circle(head(-3.2, -1.4), 0.4))
    return art


MONGOOSE = "#76674F"
MONGOOSE_FAR = "#5A4E3C"
MONGOOSE_DETAIL = "#463D30"
MONGOOSE_MOON = "#CFC1A6"


def mongoose(phase):
    q = Quad("trot", 8.0, 2.4, (4.2, 4.2, 2.6), (4.8, 4.8, 3.0), fold=60, hock=20, hock_swing=25, foot_r=0.6)
    rise = 0.5 * math.sin(2 * phase)
    body = Frame((50, 84.6 + rise), 1.5 * math.sin(2 * phase + 0.3))
    sh, hp = body(-9, 1), body(9, 0.5)
    legs = q.legs(phase, sh, hp)
    head = Frame(body(-15.5, -2.5), 4 + 3 * math.sin(2 * phase + 0.4))
    art = Art()

    def legs_of(names, color):
        for n in names:
            limb(art, legs[n], (1.9, 1.0, 0.75, 0.6), color)
            paw(art, legs[n][3], color, 0.5)

    legs_of(("ff", "hf"), MONGOOSE_FAR)
    # A long, tapering tail held out low behind, as long as the body.
    tail = chain(body(13, -1), -76, 2.4, 9, lambda i: 1.2 * math.sin(phase * 2 - i * 0.5))
    art.fill(MONGOOSE, taper(tail, 2.0, 0.4))
    torso = shape(body, [("M", -13, 0), ("C", -13, -3.6, -9, -4.4, -4, -4.2), ("C", 2, -4, 9, -4.6, 13, -2.6),
                         ("C", 15, -1, 14, 2.6, 11, 2.6), ("C", 4, 2.6, -4, 3.2, -9, 3), ("C", -12, 2.8, -13, 2, -13, 0), ("Z",)])
    skull = shape(head, [("M", 3, -1.8), ("C", 2, -3.6, -1, -3.8, -3, -2.8), ("L", -7.5, -0.6), ("C", -8.2, -0.2, -8, 0.8, -7.2, 1),
                         ("L", -2, 1.8), ("C", 1, 2.4, 3, 1.4, 3, -1.8), ("Z",)])
    neck = poly([body(-9, -4), head(2, -2.5), head(2.5, 2), body(-12, 2.5)])
    art.fill(MONGOOSE, torso + skull + neck + circle(head(0.8, -3.2), 1.1))
    art.fill(INK, circle(head(-7.6, 0.1), 0.45))
    legs_of(("fn", "hn"), MONGOOSE)
    # Grizzled: flecks of pale and dark through the coat.
    art.stroke(MONGOOSE_DETAIL, "".join(shape(body, [("M", x, -3), ("L", x + 0.8, -1.4)]) for x in range(-9, 12, 3)), 0.4, 0.7)
    art.stroke(MONGOOSE_MOON, shape(body, [("M", -11, -2.8), ("C", -6, -4.6, 4, -4.4, 12, -3.4)])
               + shape(head, [("M", 1, -3.2), ("C", -1.5, -3.4, -4, -2.4, -7, -0.6)]), 0.45, 0.5)
    eyes(art, "#D9A441", [head(-3.2, -1.6)], 0.8, 0.32)
    return art


# ---- Wild turkey and nene ---------------------------------------------------------------------------
# Two birds that walk. Each leg runs from the hip, hidden in the feathers, down to a backward "knee"
# that's really the ankle, then a bare shank to the toes, planted while the foot is down.

def bird_legs(phase, hip_near, hip_far, thigh, shank, stride, lift, duty=0.62):
    out = []
    for hip, off in ((hip_far, math.pi), (hip_near, 0.0)):
        fwd, up = foot_cycle(phase + off, stride, lift, duty)
        foot = (hip[0] - fwd, GROUND - 0.6 - up)
        ankle = reach(hip, foot, thigh, shank, 1)
        out.append((hip, ankle, foot, up / lift if lift else 0.0))
    return out


def bird_foot(art, foot, curl, color, size=1.0):
    """Three toes spread forward and one back, curled up while the foot is lifted."""
    x, y = foot
    s = size
    toes = "".join(f"M{f(x)},{f(y)}L{f(x - (3.2 - k * 0.5) * s * (1 - 0.5 * curl))},{f(y + (0.5 - k * 0.6) * s + curl * 1.5 * s)}" for k in range(3))
    toes += f"M{f(x)},{f(y)}L{f(x + 1.6 * s)},{f(y + 0.4 * s)}"
    art.stroke(color, toes, 0.7 * s)


TURKEY = "#3B3027"
TURKEY_FAR = "#2C241D"
TURKEY_SHEEN = "#5E4A35"
TURKEY_BAR = "#B9AE98"
TURKEY_HEAD = "#8EA7BA"
TURKEY_RED = "#A9473B"
TURKEY_LEG = "#9A8B7F"


def wild_turkey(phase):
    """A wild turkey gobbler walking: a dark bronze body, barred wings, a drooping fan, and a bare blue-and-red head on a long neck."""
    bob = 0.9 * math.sin(2 * phase + 0.6)
    body = Frame((54, 68 + bob), -6 + 1.5 * math.sin(2 * phase))
    legs = bird_legs(phase, body(1, 8), body(3, 7), 8.5, 11.5, 12.0, 3.5)
    art = Art()
    for hip, ankle, foot, up in legs[:1]:
        art.fill(TURKEY_FAR, capsule(hip, ankle, 3.0, 1.2))
        art.fill(TURKEY_LEG, capsule(ankle, foot, 1.0, 0.8))
        bird_foot(art, foot, up, TURKEY_LEG, 1.2)
    # The tail, folded and drooping behind, barred at the end.
    tail = shape(body, [("M", 10, -5), ("C", 17, -4, 22, 0, 24, 6), ("C", 22, 8, 18, 8, 14, 6), ("C", 12, 4, 10, 2, 9, 0), ("Z",)])
    art.fill(TURKEY_FAR, tail)
    art.stroke(TURKEY_BAR, shape(body, [("M", 22.5, 4), ("C", 20, 6.5, 17, 6.6, 14.5, 5)]), 0.8, 0.6)
    # A deep, round body, the breast full and the back rising to the tail.
    torso = shape(body, [("M", -12, -1), ("C", -12, -7, -6, -10, 1, -10), ("C", 8, -10, 13, -6, 13, 0),
                         ("C", 13, 6, 8, 10, 1, 10), ("C", -6, 10, -12, 6, -12, -1), ("Z",)])
    art.fill(TURKEY, torso)
    # The long neck in a curve, and the small bare head with its snood and wattle.
    neck = [body(-8, -6), body(-11, -11), body(-12, -15), body(-13.5, -19)]
    head = Frame(neck[-1], 8 + 6 * math.sin(2 * phase + 1.2))
    art.fill(TURKEY_HEAD, taper(neck[1:], 1.6, 1.4) + shape(head, [("M", 2, -1.5), ("C", 1, -3.4, -2, -3.4, -3.4, -1.8),
                                                                    ("L", -5.4, -0.4), ("L", -3, 0.8), ("C", -1, 1.8, 2, 1, 2, -1.5), ("Z",)]))
    art.fill(TURKEY, taper(neck[:2], 4.0, 2.2))
    art.fill(TURKEY_RED, shape(head, [("M", -1, 0.5), ("C", -1.5, 3, 0.5, 5.5, 1.5, 4), ("C", 1.5, 2.5, 0.5, 1, -1, 0.5), ("Z",)])
             + capsule(head(-3.4, -1.8), head(-5.6, 1.8), 0.55, 0.35))
    art.fill("#C9A45A", shape(head, [("M", -3.4, -0.6), ("L", -6.2, -0.1), ("L", -3.4, 0.6), ("Z",)]))
    art.fill(INK, circle(head(-1.2, -1.4), 0.5))
    # The beard, a tassel of black bristles hanging from the breast.
    art.fill("#17120E", shape(body, [("M", -9, -3), ("L", -10.5, 4), ("L", -9.5, 4.4), ("L", -8, -2.5), ("Z",)]))
    # The folded wing, barred white across its flight feathers.
    wing = shape(body, [("M", -6, -6), ("C", 0, -8, 8, -7, 13, -3), ("C", 12, 1, 6, 4, -1, 3), ("C", -5, 2, -7, -2, -6, -6), ("Z",)])
    art.fill(TURKEY_SHEEN, wing)
    art.stroke(TURKEY_BAR, "".join(shape(body, [("M", x, -6 + (x + 2) * 0.3), ("L", x - 1, 2.5 - (x - 2) * 0.1)]) for x in (2, 4.5, 7, 9.5)), 0.6, 0.6)
    for hip, ankle, foot, up in legs[1:]:
        art.fill(TURKEY, capsule(hip, ankle, 3.2, 1.3))
        art.fill(TURKEY_LEG, capsule(ankle, foot, 1.05, 0.85))
        bird_foot(art, foot, up, TURKEY_LEG, 1.2)
    art.stroke("#8C7B63", shape(body, [("M", -10, -5), ("C", -7, -9.5, 0, -10.6, 8, -8)]), 0.6, 0.45)
    return art


NENE = "#7A6B5B"
NENE_FAR = "#5E5346"
NENE_BAR = "#C9BBA5"
NENE_HEAD = "#1D1A17"
NENE_CHEEK = "#CDB98E"


def nene(phase):
    """A nene, Hawaii's goose, walking: barred grey-brown, a black face and crown, buff cheeks and a furrowed buff neck."""
    bob = 0.5 * math.sin(2 * phase + 0.6)
    body = Frame((52, 82 + bob), -4 + 2 * math.sin(2 * phase))
    legs = bird_legs(phase, body(0, 5), body(1.5, 4.5), 4.2, 5.2, 6.0, 2.2)
    art = Art()
    for hip, ankle, foot, up in legs[:1]:
        art.fill(NENE_FAR, capsule(hip, ankle, 2.0, 0.8))
        art.fill(NENE_HEAD, capsule(ankle, foot, 0.75, 0.6))
        bird_foot(art, foot, up, NENE_HEAD, 1.0)
    torso = shape(body, [("M", -9, -1), ("C", -9, -5, -5, -7, 0, -7), ("C", 6, -7, 11, -5, 13, -2),
                         ("C", 12, 2, 7, 6, 0, 6), ("C", -6, 6, -9, 3, -9, -1), ("Z",)])
    art.fill(NENE, torso)
    neck = [body(-6, -4), body(-8.5, -9), body(-9, -13), body(-10, -16.5)]
    head = Frame(neck[-1], 4 + 4 * math.sin(2 * phase + 1.0))
    art.fill(NENE_CHEEK, taper(neck, 2.6, 1.6))
    art.stroke(NENE_FAR, "".join(segment(ray(p, 270, 1.6), ray(p, 90, 1.6), 0, 1) for p in neck[1:3]), 0.35, 0.7)
    # A dark stripe down the back of the neck, from the black crown.
    art.fill(NENE_HEAD, taper([ray(p, 270, 1.4) for p in neck[1:]], 0.5, 0.8))
    art.fill(NENE_HEAD, shape(head, [("M", 2, -1), ("C", 1, -3, -2, -3, -3, -1.6), ("L", -5.4, -0.4),
                                                                  ("L", -3, 0.8), ("C", -1, 1.6, 2, 1, 2, -1), ("Z",)]))
    art.fill(NENE_CHEEK, shape(head, [("M", 1.5, -0.6), ("C", 1, 0.8, -1, 1.2, -1.6, 0.4), ("C", -0.8, -0.6, 0.5, -1.2, 1.5, -0.6), ("Z",)]))
    art.fill(INK, circle(head(-1.4, -1.2), 0.4))
    # Barring across the back and flanks, pale-edged feathers in rows.
    art.stroke(NENE_BAR, "".join(shape(body, [("M", x, -5.5 + abs(x) * 0.1), ("Q", x + 1.2, -2, x + 0.6, 2)]) for x in (-3, 0, 3, 6, 9)), 0.45, 0.7)
    for hip, ankle, foot, up in legs[1:]:
        art.fill(NENE, capsule(hip, ankle, 2.1, 0.85))
        art.fill(NENE_HEAD, capsule(ankle, foot, 0.8, 0.65))
        bird_foot(art, foot, up, NENE_HEAD, 1.0)
    art.stroke("#CFC1AA", shape(body, [("M", -7, -4), ("C", -4, -7, 3, -7.4, 10, -4.5)]), 0.5, 0.45)
    return art


# ---- Great blue heron and sandhill crane, in flight ------------------------------------------------
# Big grey birds flying past side-on on slow, deep beats, their legs trailing out behind the tail.
# The heron flies with its neck pulled back into an S and the dagger bill pointing ahead; the crane
# flies with its neck stretched straight out, a red crown on its head.

# The wing laid flat, as (x along the body, fraction of the span out): a rounded leading edge out to
# the wrist, long primaries fanning to the tip, and a straight trailing edge of secondaries.
BIRD_SIDE_WING = [(0.0, 0.0), (-3.0, 0.25), (-4.0, 0.5), (-3.0, 0.7), (-1.0, 0.86), (2.0, 1.0), (5.0, 0.95), (7.0, 0.86),
                  (9.0, 0.78), (11.0, 0.66), (13.0, 0.5), (14.0, 0.3), (14.5, 0.12), (14.0, 0.0)]


def big_bird(phase, kind):
    art = Art()
    heron = kind == "heron"
    coat, far_wing, near_wing, dark, moon = (
        ("#5F6A76", "#535D68", "#66717D", "#2E343B", "#C6CCD2") if heron else
        ("#7E807B", "#6D6F6A", "#878984", "#3B3C39", "#D3D5CF")
    )
    bob = 2.0 * math.sin(phase - 1.2)
    # Slow, deep beats: further down than up, and the tip a little behind.
    elevation = lambda frac: 8 + 42 * math.sin(phase - 1.0 * frac) - 8 * frac * frac
    root_y = 52 + bob
    near = side_wing(root_y + 1.5, elevation, 0.36, 0.3, 1, span=38.0)
    far = side_wing(root_y - 2.0, elevation, 0.36, 0.3, -1, span=38.0)

    def wing(w, color, alpha, moon_alpha):
        outline = [(x + 42, fr) for x, fr in BIRD_SIDE_WING]
        art.fill(color, poly([w(x, fr) for x, fr in outline]), alpha)
        # The dark flight feathers along the outer wing, and the moon on the leading edge.
        tip = [(x + 42, fr) for x, fr in BIRD_SIDE_WING[3:9]] + [(48.0, 0.62), (44.0, 0.66)]
        art.fill(dark, poly([w(x, fr) for x, fr in tip]), 0.75 * alpha)
        art.stroke(moon, "M" + "L".join(f"{f(px)},{f(py)}" for px, py in (w(42, 0.05), w(39, 0.25), w(38, 0.5), w(39, 0.7))), 0.6, moon_alpha)

    wing(far, far_wing, 0.85, 0.2)
    # Legs trailing straight out behind, past a short tail.
    art.fill(dark if heron else "#262422", capsule((58, root_y + 2), (79, root_y + 3.5), 0.75, 0.55) + capsule((57, root_y + 3), (78.5, root_y + 5), 0.7, 0.5))
    art.fill(coat, path([("M", 55, root_y - 2), ("L", 64, root_y - 0.5), ("L", 64.5, root_y + 1.5), ("L", 55, root_y + 3), ("Z",)]))
    # A slim body.
    art.fill(coat, path([("M", 35, root_y - 0.5), ("C", 37, root_y - 4.5, 45, root_y - 5, 52, root_y - 3.6), ("C", 57, root_y - 2.6, 58, root_y + 1, 56, root_y + 2.6),
                         ("C", 50, root_y + 4.6, 41, root_y + 4.6, 36, root_y + 2.4), ("C", 34.6, root_y + 1.6, 34.6, root_y + 0.6, 35, root_y - 0.5), ("Z",)]))
    if heron:
        # The neck folded back into an S, the head drawn in close over the shoulders, and the long
        # yellow dagger of a bill pointing straight ahead.
        neck = [(37, root_y), (33, root_y + 2.5), (29.5, root_y + 1), (29, root_y - 2.5), (27, root_y - 4)]
        art.fill(coat, taper(neck, 3.0, 1.8))
        head = (26, root_y - 4.4)
        art.fill(coat, circle(head, 2.2))
        art.fill("#C2A048", path([("M", 24.5, root_y - 5.4), ("L", 13, root_y - 4.2), ("L", 24.5, root_y - 3.4), ("Z",)]))
        art.fill("#1C2026", path([("M", 27.5, root_y - 6.2), ("C", 29, root_y - 6, 31, root_y - 5, 33.5, root_y - 3.6), ("C", 31, root_y - 4.4, 29, root_y - 5, 27, root_y - 5), ("Z",)]))
        art.fill("#D9DCDE", circle((25.2, root_y - 4.8), 1.2), 0.8)
        art.fill(INK, circle((25, root_y - 5), 0.45))
    else:
        # The neck stretched straight out ahead, a little drooped, to a small head with a red crown.
        neck = [(37, root_y), (30, root_y + 0.5), (22, root_y + 1.5), (16, root_y + 2.5)]
        art.fill(coat, taper(neck, 2.6, 1.5))
        head = (15, root_y + 2.6)
        art.fill(coat, circle(head, 1.9))
        art.fill("#D8D6CF", path([("M", 16.5, root_y + 3.2), ("C", 15, root_y + 4.8, 12, root_y + 4.2, 11.5, root_y + 3.6), ("L", 14, root_y + 3.8), ("Z",)]), 0.7)
        art.fill("#9E3A32", circle((14.6, root_y + 1.6), 1.25))
        art.fill("#2E2D2A", path([("M", 13.4, root_y + 2.2), ("L", 6.6, root_y + 3.6), ("L", 13.4, root_y + 3.4), ("Z",)]))
        art.fill(INK, circle((14.1, root_y + 2.2), 0.4))
    art.stroke(moon, path([("M", 38, root_y - 3), ("C", 43, root_y - 5, 50, root_y - 4.4, 55, root_y - 2.8)]), 0.6, 0.4)
    wing(near, near_wing, 0.95, 0.45)
    return art


def heron(phase):
    """A great blue heron flying past side-on: slow deep beats, neck folded into an S, a yellow dagger bill and legs trailing."""
    return big_bird(phase, "heron")


def sandhill_crane(phase):
    """A sandhill crane flying past side-on: grey, neck stretched straight out, a red crown, legs trailing."""
    return big_bird(phase, "crane")


# ---- River otters ----------------------------------------------------------------------------------
# A family of otters swimming in a line, each arching up out of the water and diving again a beat
# after the one ahead, so from the shore they make a row of dark humps: a lake monster's back.
# The waterline is at OTTER_WATER; below it the scene cuts them off.

OTTER = "#3D3129"
OTTER_DARK = "#2A221C"
OTTER_MOON = "#A79A8C"
OTTER_WATER = 80.0


def river_otters(phase):
    art = Art()
    for i, (x, size) in enumerate(((30.0, 1.0), (50.0, 0.9), (68.0, 0.85))):
        # How far each one is through its arc: up out of the water at the back, over and down in front.
        u = ((phase / (2 * math.pi)) - i * 0.3) % 1.0
        r = 9.0 * size
        cy = OTTER_WATER + r * 0.35
        length = 150.0
        head_a = -20 + (200 + length) * u
        tail_a = head_a - length
        lo, hi = 16.0, 164.0
        a0, a1 = max(tail_a, lo), min(head_a, hi)
        if a1 <= a0:
            continue
        steps = 12
        angles = [a0 + (a1 - a0) * k / steps for k in range(steps + 1)]
        # Arcs run from the back (angle 0, on the right) over to the front (180, on the left).
        pts = [(x + r * math.cos(math.radians(a)), cy - r * math.sin(math.radians(a))) for a in angles]
        widths = [2.6 * size * math.sin(math.pi * min(1.0, max(0.0, (a - tail_a) / length))) + 0.6 for a in angles]
        left, right = [], []
        for k, p in enumerate(pts):
            q0, q1 = pts[max(0, k - 1)], pts[min(steps, k + 1)]
            dx, dy = q1[0] - q0[0], q1[1] - q0[1]
            d = math.hypot(dx, dy) or 1e-6
            nx, ny = -dy / d, dx / d
            left.append((p[0] + nx * widths[k], p[1] + ny * widths[k]))
            right.append((p[0] - nx * widths[k], p[1] - ny * widths[k]))
        art.fill(OTTER, poly(left + list(reversed(right))))
        # The head, while it's still above the water: a blunt, flat head with small ears.
        if lo < head_a < hi:
            hp = (x + r * math.cos(math.radians(head_a)), cy - r * math.sin(math.radians(head_a)))
            # The way it's swimming, along the arc, as a ray angle.
            ahead = 180 - head_a
            art.fill(OTTER, circle(hp, 2.3 * size) + capsule(hp, ray(hp, ahead, 3.0 * size), 1.9 * size, 1.3 * size))
            art.fill(OTTER_DARK, circle(ray(hp, ahead + 40, 1.9 * size), 0.55 * size))
        art.stroke(OTTER_MOON, "M" + "L".join(f"{f(px)},{f(py)}" for px, py in left[2:-2]), 0.5, 0.45)
    # Wakes where the line cuts through the water.
    art.stroke("#C7CDD1", "".join(f"M{f(x - 6)},{f(OTTER_WATER - 0.2)}Q{f(x)},{f(OTTER_WATER - 1.2)} {f(x + 6)},{f(OTTER_WATER - 0.2)}" for x in (28, 49, 67)), 0.5, 0.35)
    return art


# ---- Lizard Man of Scape Ore Swamp ----------------------------------------------------------------
# What Christopher Davis described on the road by the swamp in 1988: about seven feet tall, upright
# and man-shaped, covered in rough green scales, with red eyes, three long clawed fingers on each
# hand and three toes on each foot. Taller and straighter than Dogman, with a blunt, earless
# reptile's head and a paler throat and belly.

LIZ = "#3B4933"
LIZ_FAR = "#2B3526"
LIZ_DETAIL = "#26301F"
LIZ_BELLY = "#5C6948"
LIZ_MOON = "#B7C3A2"
LIZ_CLAW = "#1C211A"


def lizard_man(phase):
    thigh, shin = 21.0, 20.0
    near_leg = biped_leg((0, 0), phase, thigh, shin, 24, 12, 50, lean=4)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 24, 12, 50, lean=4)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 2.0, 7.5, 3.4)
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (50.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    rock = 1.2 * math.sin(2 * phase)
    torso = Frame(hip, 8 + rock)
    shoulder = torso(0, -27)
    neck = torso(-2.5, -32)
    head = Frame(neck, -4 + 2.5 * math.sin(2 * phase + 0.8))

    def arm(ph):
        fwd = max(0.0, -math.sin(ph))
        upper = -2 - 24 * math.sin(ph)
        elbow = ray(shoulder, upper, 16)
        lower = upper + 8 + 22 * fwd
        wrist = ray(elbow, lower, 15)
        return elbow, wrist, lower

    art = Art()

    def leg_parts(leg, foot, color):
        _, knee, _, ankle, roll = leg
        k, a, h = place(knee), place(ankle), place((0, 0))
        pts = [place(p) for p in foot]
        art.fill(color, capsule(h, k, 6.0, 4.2) + capsule(k, a, 4.0, 2.6) + foot_path(pts))
        # Three toes splayed from the front of the foot, each ending in a claw.
        toe = pts[2]
        art.stroke(color, "".join(segment(toe, (toe[0] - 3.2, toe[1] + dy), 0, 1) for dy in (-2.2, -1.2, -0.7)), 1.4)
        art.stroke(LIZ_CLAW, "".join(segment((toe[0] - 3.0, toe[1] + dy), (toe[0] - 4.4, toe[1] + dy + 0.2), 0, 1) for dy in (-2.2, -1.2, -0.7)), 0.7)
        return h, k, a

    def arm_parts(a, color):
        e, w, lower = a
        art.fill(color, capsule(shoulder, e, 4.4, 3.4) + capsule(e, w, 3.4, 2.4))
        # Three long fingers, spread a little, with dark hooked claws.
        tips = []
        for s in (-18, 0, 16):
            knuckle = ray(w, lower + 8 + s * 0.4, 2.5)
            tip = ray(knuckle, lower + 14 + s, 5.0)
            art.stroke(color, segment(w, knuckle, 0, 1) + segment(knuckle, tip, 0, 1), 1.3)
            tips.append((tip, lower + 14 + s))
        art.stroke(LIZ_CLAW, "".join(segment(t, ray(t, d + 40, 1.8), 0, 1) for t, d in tips), 0.7)
        return e, w

    arm_parts(arm(phase), LIZ_FAR)
    leg_parts(far_leg, feet[1], LIZ_FAR)

    body = shape(torso, [
        ("M", 6, 4), ("C", 8.5, -5, 9, -16, 7.5, -24), ("C", 6.5, -29, 2.5, -31.5, -2, -31.5),
        ("C", -6.5, -31, -9, -28, -9.5, -24), ("C", -10.5, -17, -10, -9, -7.5, -3), ("C", -6.5, 0, -6, 2, -5.5, 4), ("Z",),
    ])
    belly = shape(torso, [
        ("M", -9, -24), ("C", -6.5, -25, -5.5, -22, -5.5, -16), ("C", -5.5, -9, -4.5, -3, -3.5, 2),
        ("L", -5.5, 4), ("C", -6.2, 1, -7, -2, -7.8, -4), ("C", -10, -10, -10.4, -18, -9, -24), ("Z",),
    ])
    neck_fill = capsule(torso(-1, -28), head(-1, -1), 5.0, 4.4)
    # A blunt, earless head: a low dome, a heavy brow ridge over the eye and a short, rounded snout.
    skull = shape(head, [
        ("M", 4, -1), ("C", 4, -7, 1, -10, -3.5, -10.2), ("C", -7.5, -10.2, -10, -8.2, -11.5, -6.2),
        ("C", -13.6, -5.6, -14.6, -4, -14.4, -2.4), ("C", -14.2, -0.6, -12.6, 0.6, -10.2, 0.8),
        ("C", -6, 1.6, -1, 2.4, 4, -1), ("Z",),
    ])
    art.fill(LIZ, body + neck_fill + skull)
    art.fill(LIZ_BELLY, belly, 0.85)
    # Rows of scales across the chest and back, the line of the mouth, nostril and brow ridge.
    scales = ""
    for row in range(6):
        y = -27 + row * 4.6
        for k in range(4):
            x = -6 + k * 3.4 + (row % 2) * 1.7
            if -9 < x < 7.5:
                scales += shape(torso, [("M", x - 1.4, y), ("Q", x, y + 1.3, x + 1.4, y)])
    art.stroke(LIZ_DETAIL, scales, 0.5, 0.9)
    art.stroke(LIZ_DETAIL, "".join([
        shape(head, [("M", -14, -1.6), ("C", -10, -0.6, -5, -0.4, -1.5, -2)]),
        shape(head, [("M", -11.6, -6.6), ("C", -9, -7.8, -6.6, -7.8, -5, -6.6)]),
        shape(torso, [("M", -7.5, -4), ("C", -4, -1, 2, -1, 5.5, -3)]),
    ]), 0.6, 0.95)
    art.fill(LIZ_DETAIL, circle(head(-13.2, -3.8), 0.45))
    art.stroke(LIZ_MOON, "".join([
        shape(head, [("M", -3, -10.2), ("C", -7, -10.2, -9.6, -8.4, -11.3, -6.4), ("C", -13.2, -5.8, -14.2, -4.4, -14.3, -3)]),
        shape(torso, [("M", -8.8, -25), ("C", -9.8, -18, -9.6, -10, -7.4, -4)]),
    ]), 0.7, 0.5)

    h, k, a = leg_parts(near_leg, feet[0], LIZ)
    art.stroke(LIZ_DETAIL, side_stroke(h, k, 6.0, 0.2, 0.8, -1), 0.5, 0.8)
    art.stroke(LIZ_MOON, side_stroke(k, a, 4.0, 0.15, 0.85, 1), 0.6, 0.45)
    e, w = arm_parts(arm(phase + math.pi), LIZ)
    art.stroke(LIZ_MOON, side_stroke(shoulder, e, 4.4, 0.25, 0.8, 1), 0.6, 0.45)
    eyes(art, "#E0442E", [head(-8.2, -5.8)], 2.0, 0.85)
    return art


# ---- Loveland Frog --------------------------------------------------------------------------------
# What was reported by the Little Miami River at Loveland, Ohio, in 1955 and 1972: a frog-like
# thing three or four feet tall, standing upright on its hind legs. A wide, flat frog's head that
# sits straight on the shoulders, with bulging eyes on top and a mouth that runs right across it,
# leathery, wrinkled skin, a pale throat and pot belly, and long webbed feet. It waddles on bent
# knees, rocking from side to side.

FROG = "#4C5844"
FROG_FAR = "#384131"
FROG_DETAIL = "#2F3729"
FROG_BELLY = "#8D9578"
FROG_MOON = "#C7D0B6"


def loveland_frog(phase):
    thigh, shin = 13.0, 13.0
    near_leg = biped_leg((0, 0), phase, thigh, shin, 22, 34, 40, lean=12)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 22, 34, 40, lean=12)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 2.5, 9.5, 2.6)
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (52.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    # The waddle: the body rocks forward and back twice a stride, and bobs.
    rock = 3.0 * math.sin(2 * phase)
    torso = Frame(hip, 6 + rock)
    shoulder = torso(-1, -18)
    head = Frame(torso(-1.5, -22), -6 + 2 * math.sin(2 * phase + 0.6))

    def arm(ph):
        upper = 10 - 18 * math.sin(ph)
        elbow = ray(shoulder, upper, 9)
        lower = upper + 30
        wrist = ray(elbow, lower, 8)
        return elbow, wrist, lower

    art = Art()

    def leg_parts(leg, foot, color):
        _, knee, _, ankle, _ = leg
        k, a, h = place(knee), place(ankle), place((0, 0))
        pts = [place(p) for p in foot]
        art.fill(color, capsule(h, k, 5.6, 3.6) + capsule(k, a, 3.4, 2.2) + foot_path(pts))
        # Long webbed toes fanning out at the front of the foot.
        toe = pts[2]
        web = path([("M", toe[0] + 3, toe[1] - 1.4), ("L", toe[0] - 3.8, toe[1] - 2.2), ("L", toe[0] - 2.4, toe[1] - 0.6),
                    ("L", toe[0] - 4.4, toe[1] + 0.2), ("L", toe[0] - 1.8, toe[1] + 0.6), ("L", toe[0] + 3, toe[1] + 0.4), ("Z",)])
        art.fill(color, web)
        return h, k, a

    def arm_parts(a, color):
        e, w, lower = a
        art.fill(color, capsule(shoulder, e, 3.2, 2.6) + capsule(e, w, 2.6, 2.0))
        # A webbed hand: three fingers with round pads at the tips.
        fan = []
        for s in (-22, 0, 22):
            tip = ray(w, lower + 10 + s, 4.4)
            fan.append(tip)
            art.fill(color, circle(tip, 0.9))
        art.fill(color, poly([w] + fan), 0.9)
        return e, w

    arm_parts(arm(phase), FROG_FAR)
    leg_parts(far_leg, feet[1], FROG_FAR)

    # A pear-shaped body: narrow shoulders, a round pot belly out in front.
    body = shape(torso, [
        ("M", 6, 3), ("C", 9.5, -3, 9, -13, 6, -19), ("C", 3.5, -23, -3.5, -23.5, -6.5, -20),
        ("C", -10, -16, -12.5, -9, -11.5, -3), ("C", -10.5, 1.5, -6, 4.5, 0, 4.5), ("C", 3, 4.5, 5, 4, 6, 3), ("Z",),
    ])
    belly = shape(torso, [
        ("M", -6.5, -19), ("C", -9.5, -15, -11.4, -9, -10.6, -3.5), ("C", -9.8, 0.5, -6.5, 3.4, -2.5, 4.2),
        ("C", -6, 1, -7.4, -5, -7.2, -10), ("C", -7, -14, -6, -17, -4.5, -19.5), ("Z",),
    ])
    # The head: wide and flat, no neck, the mouth splitting it from the snout to behind the eye,
    # and two big eyes bulging up off the top.
    skull = shape(head, [
        ("M", 6.5, 1), ("C", 7, -4, 4, -7.5, -1, -8), ("C", -6, -8.4, -11, -7, -14, -3.6),
        ("C", -15.4, -2, -15.2, 0.6, -13.4, 1.6), ("C", -9, 3.6, -2, 3.8, 6.5, 1), ("Z",),
    ])
    bulges = circle(head(-6.6, -8.2), 3.4) + circle(head(-1.4, -8.6), 2.8)
    art.fill(FROG, body + skull + bulges)
    art.fill(FROG_BELLY, belly, 0.85)
    art.fill(FROG_BELLY, shape(head, [("M", -13.8, 1.2), ("C", -9, 3.2, -3, 3.4, 3, 1.8), ("C", -3, 2.2, -9, 1.6, -13.8, 1.2), ("Z",)]), 0.8)
    # The wide mouth line, the nostril, the wrinkles of leathery skin and warts on the back.
    art.stroke(FROG_DETAIL, "".join([
        shape(head, [("M", -14.6, -0.4), ("C", -10, 0.8, -3, 0.8, 4.5, -1.6)]),
        shape(torso, [("M", 5, -16), ("C", 7, -13, 7.5, -10, 7, -7)]),
        shape(torso, [("M", 3, -20), ("C", 0, -18.6, -3, -18.6, -5.5, -19.6)]),
        shape(torso, [("M", -9, -6), ("C", -6, -5, -3, -5.6, -1, -7)]),
    ]), 0.6, 0.9)
    art.fill(FROG_DETAIL, circle(head(-13.4, -3.4), 0.45) + "".join(circle(torso(x, y), 0.7) for x, y in ((4, -12), (6, -6), (2, -15), (5.5, -1))))
    art.stroke(FROG_MOON, "".join([
        shape(head, [("M", -1, -8), ("C", -6, -8.2, -11, -6.8, -13.8, -3.8)]),
        shape(torso, [("M", -7, -19.5), ("C", -10.5, -15, -12, -9, -11.2, -4)]),
    ]), 0.7, 0.5)

    h, k, a = leg_parts(near_leg, feet[0], FROG)
    art.stroke(FROG_MOON, side_stroke(h, k, 5.6, 0.2, 0.8, 1), 0.6, 0.45)
    arm_parts(arm(phase + math.pi), FROG)
    # Big round eyes on the bulges, with a pale shine.
    eyes(art, "#D8C25A", [head(-6.8, -8.6), head(-1.6, -9.0)], 2.4, 1.3)
    return art


# ---- Squonk ---------------------------------------------------------------------------------------
# From the hemlock forests of Pennsylvania, as Cox told it in 1910: a small, shy, hunched beast in
# a skin far too big for it, hanging in loose folds and covered with warts and moles. It's so
# ashamed of its looks that it weeps all the time, and leaves a trail of tears. It shuffles along
# on stubby legs with its head hung low, tears dripping from its eye.

SQUONK = "#6B5F57"
SQUONK_FAR = "#51473F"
SQUONK_DETAIL = "#43392F"
SQUONK_WART = "#82746A"
SQUONK_MOON = "#D2C6B8"
SQUONK_TEAR = "#BBD3DA"


def squonk(phase):
    art = Art()
    rise = 0.8 * math.sin(2 * phase)
    cx = 52.0
    base = GROUND - 11 + rise   # the hem of the hanging skin under the belly

    def leg(x, ph, color):
        fwd, lift = foot_cycle(ph, 8, 2.6, duty=0.66)
        hip = (x, base - 6)
        foot = (x - fwd, GROUND - 2.0 - lift)
        knee = (x - fwd * 0.5 - 0.8, (hip[1] + foot[1]) / 2)
        art.fill(color, capsule(hip, knee, 4.2, 3.6) + capsule(knee, foot, 3.6, 2.8))
        art.fill(color, path([("M", foot[0] - 3.6, foot[1] + 2.0), ("C", foot[0] - 3.6, foot[1] - 1.6, foot[0] + 2.6, foot[1] - 1.8, foot[0] + 2.8, foot[1] + 2.0), ("Z",)]))
        return foot

    leg(cx - 10, phase + math.pi * 1.5, SQUONK_FAR)
    leg(cx + 9, phase + math.pi, SQUONK_FAR)

    # The body: a hunched hump, highest over the shoulders, with the loose skin hanging under it in
    # three sagging folds that sway as it walks, like a coat several sizes too big.
    sway = 1.2 * math.sin(phase * 2 - 0.6)
    drape = [base + 3.2 + sway * 0.6, base + 4.2 - sway * 0.4, base + 3.4 + sway * 0.5]
    art.fill(SQUONK, path([
        ("M", cx - 15, base - 9), ("C", cx - 15, base - 18, cx - 9, base - 25, cx - 2, base - 25.5),
        ("C", cx + 6, base - 26, cx + 15, base - 21, cx + 18, base - 12), ("C", cx + 19.5, base - 7, cx + 19, base - 2, cx + 17, base + 0.5),
        ("C", cx + 15, drape[0], cx + 10.5, drape[0] + 0.2, cx + 8.5, base - 0.5),
        ("C", cx + 6, drape[1] + 0.4, cx - 1, drape[1] + 0.4, cx - 3, base - 0.8),
        ("C", cx - 5, drape[2], cx - 11, drape[2], cx - 13, base - 1.5),
        ("C", cx - 14.8, base - 3, cx - 15, base - 6, cx - 15, base - 9), ("Z",),
    ]))
    # The head hangs low and forward, a long, drooping face with sagging jowls and a heavy lid.
    nod = 1.4 * math.sin(phase * 2 + 0.4)
    head = Frame((cx - 16, base - 9 + nod), 14)
    face = shape(head, [
        ("M", 4, -6), ("C", 0, -9, -6, -8.4, -9, -5), ("C", -11.4, -2.4, -12, 1, -11, 3.6),
        ("C", -10, 6, -7, 6.6, -5, 5.4), ("C", -4, 7.8, -1, 8.4, 1, 6.6), ("C", 3, 5, 5, 1, 4, -6), ("Z",),
    ])
    ear = shape(head, [("M", 1, -6.4), ("C", 3.4, -6, 5.4, -2, 4.6, 2.6), ("C", 3, 0.4, 1.6, -2, 1, -6.4), ("Z",)])
    art.fill(SQUONK, face + ear)
    # Folds and wrinkles in the loose skin, and warts and moles all over it.
    # Loose skin drapes in long folds down the flanks, gathering into each sagging hem.
    art.stroke(SQUONK_DETAIL, "".join([
        path([("M", cx - 7, base - 21), ("C", cx - 9, base - 14, cx - 8, base - 6, cx - 8 + sway * 0.4, base + 1.5)]),
        path([("M", cx + 2, base - 24), ("C", cx + 1, base - 15, cx + 2.5, base - 6, cx + 2.6 - sway * 0.3, base + 2.6)]),
        path([("M", cx + 11, base - 21), ("C", cx + 12.5, base - 13, cx + 13, base - 6, cx + 12.4 + sway * 0.4, base + 1.8)]),
        path([("M", cx - 13, base - 11), ("C", cx - 11, base - 9, cx - 10.6, base - 6, cx - 11.4, base - 3)]),
        shape(head, [("M", -10, 2.4), ("C", -8, 3.8, -6, 4.2, -4.6, 3.2)]),
        shape(head, [("M", -3.4, 5.4), ("C", -2, 3.4, 0, 2.6, 2.2, 3)]),
    ]), 0.6, 0.9)
    warts = [(cx - 11, base - 15), (cx - 4, base - 20), (cx + 3, base - 18), (cx + 8, base - 21), (cx + 13, base - 15),
             (cx - 6, base - 9), (cx + 6, base - 10), (cx + 15, base - 8), (cx - 1, base - 4), (cx - 12, base - 5)]
    art.fill(SQUONK_WART, "".join(circle(p, 0.9 + 0.3 * (i % 3)) for i, p in enumerate(warts)))
    art.fill(SQUONK_DETAIL, "".join(circle((x + 1.4, y + 1.2), 0.5) for x, y in warts[::2]))
    art.fill(SQUONK_WART, "".join(circle(head(x, y), 0.6) for x, y in ((-6, -6), (-2, -7), (2, -3))))
    art.stroke(SQUONK_MOON, path([("M", cx - 14.4, base - 12), ("C", cx - 13, base - 19, cx - 8, base - 24.6, cx - 1, base - 25)]), 0.7, 0.45)
    art.stroke(SQUONK_MOON, shape(head, [("M", 2.4, -7.2), ("C", -2, -9, -6.6, -8, -9, -5.2)]), 0.6, 0.4)

    leg(cx - 11, phase + math.pi * 0.5, SQUONK)
    leg(cx + 8, phase, SQUONK)
    # A small, sad eye under a heavy, drooping lid.
    eye = head(-5.4, -3.2)
    eyes(art, "#C9BFA8", [eye], 1.2, 0.55)
    art.stroke(SQUONK_DETAIL, shape(head, [("M", -7.4, -4.6), ("C", -6, -5.4, -4.2, -5.2, -3.2, -3.6)]), 0.8)
    # Tears: running down the cheek, and drops falling off the jaw one after another.
    art.stroke(SQUONK_TEAR, shape(head, [("M", -5.6, -2.4), ("C", -6.4, 0, -6.2, 2, -6.8, 4.4)]), 0.6, 0.7)
    chin = head(-6.8, 5.0)
    for k in range(3):
        t = (phase / (2 * math.pi) * 2 + k / 3) % 1.0
        y = chin[1] + t * (GROUND - 1 - chin[1])
        r = 0.7
        art.fill(SQUONK_TEAR, path([("M", chin[0], y - r * 2.2), ("C", chin[0] + r, y - r, chin[0] + r, y + r, chin[0], y + r),
                                    ("C", chin[0] - r, y + r, chin[0] - r, y - r, chin[0], y - r * 2.2), ("Z",)]), 0.8 * (1 - t * 0.4))
    # A little puddle of tears where it walks.
    art.fill(SQUONK_TEAR, path([("M", chin[0] - 4, GROUND - 0.2), ("C", chin[0] - 3, GROUND - 1.2, chin[0] + 3, GROUND - 1.2, chin[0] + 4, GROUND - 0.2), ("Z",)]), 0.35)
    return art


# ---- Hodag -------------------------------------------------------------------------------------------
# The beast of Rhinelander, Wisconsin. The New North of October 28, 1893 made it black, with huge claws and
# "the most deadly hooks imaginable" on its tail. Later accounts add a frog's head, a grinning face, short
# thick legs, horns, green eyes and a row of spikes down its back. It's built low and heavy like a bull, in
# coal-dark hide, and it's kept well away from the green statue in the town.

HODAG = "#403A35"
HODAG_FAR = "#2C2825"
HODAG_DETAIL = "#282420"
HODAG_SPIKE = "#BDB294"
HODAG_SPIKE_FAR = "#857C67"
HODAG_MOUTH = "#54201F"
HODAG_MOON = "#A9A59B"
HODAG_EYE = "#A6D65C"


def hodag(phase):
    def bezier(p0, p1, p2, p3, t):
        u = 1 - t
        return tuple(u ** 3 * a + 3 * u * u * t * b + 3 * u * t * t * c + t ** 3 * d for a, b, c, d in zip(p0, p1, p2, p3))

    # Heavy and rolling: the body dips twice a stride, and the head swings against it.
    body = Frame((49, GROUND - 28 + 0.8 * math.sin(2 * phase + 0.5)), 1.0 * math.sin(2 * phase))
    tilt = 2 + 3 * math.sin(2 * phase - 0.7)
    head = Frame(body(-20, -3), tilt)
    sh, hp = body(-12, 5), body(17, 4)
    art = Art()

    def leg(ph, hip, color, bend, claw):
        fwd, lift = foot_cycle(ph, 15, 4.5)
        foot = (hip[0] - fwd - 1, GROUND - 3.0 - lift)
        ankle = (foot[0] + 1.6 + 0.4 * lift, foot[1] - 2.6)
        knee = reach(hip, ankle, 10.5, 10, bend)
        art.fill(color, capsule(hip, knee, 7.6, 5.4) + capsule(knee, ankle, 5.4, 4.2) + capsule(ankle, foot, 4.2, 3.0))
        # A rounded paw, flat to the ground, and three toes along its front. Each claw grows out from under
        # its toe, so the toe goes on top of the claw's root.
        art.fill(color, capsule((foot[0] + 1.8, foot[1]), (foot[0] - 2.2, foot[1] + 0.3), 3.0, 2.7))
        for k in range(3):
            x, y = foot[0] - 4.6 + k * 2.9, foot[1] + 1.1
            art.fill(claw, path([("M", x - 0.4, y - 1.4), ("C", x - 2.6, y - 1.6, x - 4.2, y - 0.2, x - 4.5, y + 1.9),
                                 ("C", x - 3.2, y + 0.9, x - 1.8, y + 0.9, x - 0.2, y + 1.5), ("Z",)]))
            art.fill(color, circle((x, y), 1.85))
            art.stroke(HODAG_DETAIL, path([("M", x - 1.3, y - 1.3), ("C", x + 0.2, y - 2.1, x + 1.7, y - 1.2, x + 1.8, y + 0.4)]), 0.45, 0.8)
        return knee, ankle

    # Each foot lands in turn: hind, fore, then the other side.
    leg(phase + math.pi * 1.5, sh, HODAG_FAR, 1, HODAG_SPIKE_FAR)
    leg(phase + math.pi, hp, HODAG_FAR, -1, HODAG_SPIKE_FAR)

    # The tail, carried out behind in a low curve, swaying.
    sway = math.sin(phase)
    tail = [body(21, -5)]
    angle = -70.0
    for i in range(9):
        angle += (3 if i < 4 else -11) + 1.6 * sway
        tail.append(ray(tail[-1], angle, 2.5))
    tr = [6.0 - i * 0.52 for i in range(10)]

    def spike(p, up, along, height, width):
        """A spike rooted at p, standing along `up` and raked back along `along`."""
        tip = (p[0] + up[0] * height + along[0] * height * 0.45, p[1] + up[1] * height + along[1] * height * 0.45)
        a = (p[0] - along[0] * width - up[0] * 1.6, p[1] - along[1] * width - up[1] * 1.6)
        b = (p[0] + along[0] * width - up[0] * 1.6, p[1] + along[1] * width - up[1] * 1.6)
        mid = (p[0] + up[0] * height * 0.6, p[1] + up[1] * height * 0.6)
        return path([("M", *a), ("Q", *mid, *tip), ("L", *b), ("Z",)])

    # The hooks at the end of the tail, three of them, curling back on themselves.
    end, prev = tail[-1], tail[-2]
    aim = math.degrees(math.atan2(-(end[0] - prev[0]), end[1] - prev[1]))
    for turn, size in ((38, 6.2), (0, 7.0), (-38, 6.2)):
        hook = [end]
        curl = -1 if turn < 0 else 1
        for k in range(6):
            hook.append(ray(hook[-1], aim + turn + curl * k * 27, size / 4.4))
        art.fill(HODAG_SPIKE, "".join(capsule(hook[k], hook[k + 1], 1.35 - k * 0.2, 1.15 - k * 0.2) for k in range(6)))

    # The row of spikes, from the nape to the end of the tail, tallest over the shoulders.
    ridge = [(body(-22, -9), body(-14, -20), body(-4, -15), body(5, -14)), (body(5, -14), body(12, -13.5), body(18, -14), body(23, -8))]
    spikes = []
    for (curve, count, tall) in ((ridge[0], 5, 9.5), (ridge[1], 4, 8.0)):
        for k in range(count):
            t = (k + 0.8) / (count + 0.3) if curve is ridge[0] else (k + 0.5) / count
            p, q = bezier(*curve, t), bezier(*curve, min(1.0, t + 0.02))
            n = math.hypot(q[0] - p[0], q[1] - p[1]) or 1e-6
            along = ((q[0] - p[0]) / n, (q[1] - p[1]) / n)
            spikes.append(spike(p, (along[1], -along[0]), along, tall - 0.35 * k, 2.1))
    for i in range(2, 9, 2):
        p, q = tail[i], tail[i + 1]
        n = math.hypot(q[0] - p[0], q[1] - p[1]) or 1e-6
        along = ((q[0] - p[0]) / n, (q[1] - p[1]) / n)
        up = (along[1], -along[0])
        spikes.append(spike((p[0] + up[0] * tr[i], p[1] + up[1] * tr[i]), up, along, 6.2 - 0.45 * i, 1.6))
    art.fill(HODAG_SPIKE, "".join(spikes))

    art.fill(HODAG, "".join(capsule(tail[i], tail[i + 1], tr[i], tr[i + 1]) for i in range(9)))
    art.fill(HODAG, shape(body, [
        ("M", -22, -9), ("C", -14, -20, -4, -15, 5, -14), ("C", 12, -13.5, 18, -14, 23, -8), ("C", 27, -2, 25, 7, 19, 10),
        ("C", 10, 14, -4, 15, -13, 13), ("C", -22, 12, -27, 4, -22, -9), ("Z",),
    ]))

    def horn(root, scale, color):
        pts, a = [root], 168.0
        for k in range(6):
            pts.append(ray(pts[-1], a, 2.5 * scale))
            a -= 17
        # Up off the brow, then curving forward to a point.
        art.fill(color, "".join(capsule(pts[k], pts[k + 1], (2.0 - k * 0.3) * scale, (1.7 - k * 0.3) * scale) for k in range(6)))

    horn(head(-9.5, -11.5), 0.9, HODAG_SPIKE_FAR)

    # A frog's head: broad and flat, the eye standing up on top, and a mouth that runs back past it in
    # a grin, with interlocking teeth.
    corner = (3, -6)
    gape = Frame(head(*corner), tilt + 5 + 1.8 * math.sin(2 * phase + 1.0))
    upper = ((-22, 0.6), (-16, 3.6), (-6, 3.8), corner)
    lower = ((-24, 9.0), (-18, 13.0), (-8, 12.6), (0, 0))
    # Upper and lower teeth take turns along the lips, rooted on them, and each stops short of the far lip.
    lip = lambda t: head(*bezier(*upper, t))
    chin = lambda t: gape(*bezier(*lower, t))
    teeth = []
    for k in range(8):
        for t, root, far, reach_ in ((0.04 + k * 0.105, lip, chin, 0.62), (0.0925 + k * 0.105, chin, lip, 0.56)):
            p, q = root(t), far(t)
            teeth.append(poly([root(t - 0.03), (p[0] + (q[0] - p[0]) * reach_, p[1] + (q[1] - p[1]) * reach_), root(t + 0.03)]))
    art.fill(HODAG, shape(gape, [
        ("M", -24, 9), ("C", -18, 13, -8, 12.6, 0, 0), ("L", 7, 4), ("C", 5, 13, -8, 18, -18, 15.8), ("C", -23, 14.6, -25.6, 11.6, -24, 9), ("Z",),
    ]))
    art.fill(HODAG, shape(head, [
        ("M", 6, -8), ("C", 2, -11.5, -2, -11.6, -4.6, -10.6), ("C", -6, -14.4, -12.6, -14, -12.8, -9), ("C", -17, -8, -22.4, -5, -23, -1.4),
        ("C", -23.2, 0, -22.8, 0.6, -22, 0.6), ("C", -16, 3.6, -6, 3.8, 3, -6), ("L", 8, 4), ("Z",),
    ]))
    art.fill(HODAG_MOUTH, poly([head(*bezier(*upper, k / 10)) for k in range(11)] + [gape(*bezier(*lower, 1 - k / 10)) for k in range(11)]))
    art.fill(BONE, "".join(teeth))
    art.fill(HODAG_DETAIL, circle(head(-20.6, -3.0), 0.7))
    art.stroke(HODAG_DETAIL, "".join([
        shape(head, [("M", 2.2, -7.6), ("Q", 4.4, -6.6, 4.2, -4.2)]),
        shape(head, [("M", 7, -6), ("C", 9, -1, 8, 6, 3, 11)]),
        shape(head, [("M", -18, -5.2), ("Q", -16.4, -3.8, -14.6, -4.6)]),
        shape(head, [("M", -15.6, -6.4), ("Q", -14, -5, -12.2, -5.8)]),
        shape(body, [("M", -9, -8), ("C", -5, -3, -4, 3, -6, 9)]),
        shape(body, [("M", 11, -6), ("C", 8, -1, 8, 4, 11, 8)]),
    ]), 0.8, 0.9)
    eyes(art, HODAG_EYE, [head(-8.8, -10)], 2.4, 1.25)
    art.fill(HODAG_DETAIL, poly([head(-9.9, -10.2), head(-7.7, -10.2), head(-7.7, -9.7), head(-9.9, -9.7)]))
    horn(head(-1.5, -9.4), 1.1, HODAG_SPIKE)

    leg(phase + math.pi * 0.5, sh, HODAG, 1, HODAG_SPIKE)
    leg(phase, hp, HODAG, -1, HODAG_SPIKE)

    art.stroke(HODAG_MOON, "".join([
        shape(body, [("M", -15, -14.2), ("C", -8, -14.8, -2, -13.4, 5, -12.8), ("C", 12, -12.3, 17, -12.6, 21, -8.4)]),
        shape(head, [("M", -21.6, -2.6), ("C", -20, -5, -16.4, -6.9, -13, -7.8)]),
    ]), 0.8, 0.5)
    return art


# ---- Beast of Busco -----------------------------------------------------------------------------------
# Oscar, the giant snapping turtle of Fulk Lake at Churubusco, Indiana: 500 pounds by the fishermen's guess
# in 1948, with a shell the size of a dining table. Built like the state's common snapper and not like the
# Ogua: one heavy head with a hooked beak on a thick, warty neck, a long, low shell gone smooth with age and
# grown over with weed, notched along its back edge, and a saw-toothed tail. It walks as snappers do on
# land, with the shell hoisted clear of the ground.

BUSCO = "#4F4A38"
BUSCO_FAR = "#38352A"
BUSCO_DETAIL = "#2E2B20"
BUSCO_SHELL = "#3E3A2A"
BUSCO_RIM = "#686046"
BUSCO_UNDER = "#8C8262"
BUSCO_WEED = "#59623A"
BUSCO_CLAW = "#B3A988"
BUSCO_CLAW_FAR = "#7D7661"
BUSCO_MOON = "#A8A88E"
BUSCO_EYE = "#D9B95A"


def beast_of_busco(phase):
    # Slow and heavy: the shell tips from one pair of legs to the other, and the head swings after it.
    body = Frame((53, GROUND - 19.5 + 0.5 * math.sin(2 * phase + 0.5)), 0.8 * math.sin(2 * phase) - 1.5)
    art = Art()

    def leg(ph, hip, color, claw, bend):
        fwd, lift = foot_cycle(ph, 12, 3.6, duty=0.7)
        foot = (hip[0] - fwd + (-2.5 if bend > 0 else 1.5), GROUND - 2.6 - lift)
        ankle = (foot[0] + 1.4 + 0.3 * lift, foot[1] - 2.6)
        knee = reach(hip, ankle, 7.4, 6.6, bend)
        art.fill(color, capsule(hip, knee, 5.4, 4.3) + capsule(knee, ankle, 4.3, 3.4) + capsule(ankle, foot, 3.4, 2.6))
        # A broad paddle of a foot. Each claw comes out from under its toe, so the toe goes on top.
        art.fill(color, capsule((foot[0] + 1.6, foot[1]), (foot[0] - 2.6, foot[1] + 0.2), 2.6, 2.3))
        for k in range(4):
            x, y = foot[0] - 4.8 + k * 2.1, foot[1] + 1.1
            art.fill(claw, path([("M", x - 0.2, y - 1.0), ("C", x - 1.8, y - 1.1, x - 3.1, y, x - 3.4, y + 1.5),
                                 ("C", x - 2.4, y + 0.9, x - 1.2, y + 0.9, x, y + 1.2), ("Z",)]))
            art.fill(color, circle((x, y), 1.45))
        # Big plated scales down the front of the leg.
        art.stroke(BUSCO_DETAIL, "".join(
            side_stroke(knee, ankle, 3.9, t, t + 0.14, 1.0, 1.3) for t in (0.05, 0.4, 0.75)), 0.6, 0.7)
        return knee, ankle

    fore, hind = body(-16, 4), body(15, 4)
    leg(phase + math.pi * 1.5, (fore[0] + 2, fore[1]), BUSCO_FAR, BUSCO_CLAW_FAR, 1)
    leg(phase + math.pi, (hind[0] - 2, hind[1]), BUSCO_FAR, BUSCO_CLAW_FAR, -1)

    # The tail: thick at the root and nearly as long as half the shell, with a row of saw teeth on top.
    sway = math.sin(phase)
    tail = [body(20, 1)]
    angle = -62.0
    for i in range(10):
        angle += (3.0 if i < 5 else -5.0) + 1.2 * sway
        tail.append(ray(tail[-1], angle, 2.35))
    tr = [4.6 - i * 0.42 for i in range(11)]
    saw = []
    for i in range(3, 10):
        p, q = tail[i], tail[i + 1]
        n = math.hypot(q[0] - p[0], q[1] - p[1]) or 1e-6
        ax, ay = (q[0] - p[0]) / n, (q[1] - p[1]) / n
        r = tr[i] - 0.5
        root = (p[0] + ay * r, p[1] - ax * r)
        h = 2.9 - 0.2 * i + 0.4
        saw.append(poly([(root[0] - ax * 1.2, root[1] - ay * 1.2), (root[0] + ay * h + ax * 1.1, root[1] - ax * h + ay * 1.1),
                         (root[0] + ax * 1.2, root[1] + ay * 1.2)]))
    art.fill(BUSCO, "".join(saw) + "".join(capsule(tail[i], tail[i + 1], tr[i], tr[i + 1]) for i in range(10)))

    # The neck and head, low and stretched out ahead, as a snapper carries them.
    nod = 1.0 * math.sin(2 * phase - 0.8)
    neck0, neck1 = body(-20, 0), body(-31, -1.5 + nod)
    art.fill(BUSCO, capsule(neck0, neck1, 8.0, 6.7))
    head = Frame(neck1, 4 + 2.0 * math.sin(2 * phase - 0.8))
    art.fill(BUSCO, shape(head, [
        ("M", 8, -5.4), ("C", 3, -7.6, -4, -7.9, -8.6, -5.6), ("C", -12, -4.0, -14.8, -2.2, -15.4, -0.2),
        ("C", -15.6, 1.2, -15.6, 2.6, -14.8, 4.2), ("C", -14, 3.2, -13.2, 2.8, -12.4, 2.8),
        ("C", -11.4, 5.2, -7, 7.0, 0, 6.6), ("L", 8, 5.4), ("Z",),
    ]))
    # The mouth: a long, shut line back from the hook of the beak.
    art.stroke(BUSCO_DETAIL, shape(head, [("M", -14.2, 2.9), ("C", -12, 1.5, -8, 2.3, -1.6, 1.0)]), 0.7)
    art.fill(BUSCO_DETAIL, circle(head(-13.8, -1.8), 0.5))
    # Warts and skin folds on the neck.
    art.stroke(BUSCO_DETAIL, "".join([
        shape(head, [("M", 3.6, -4.6), ("Q", 2.0, 0, 4.0, 4.8)]),
        shape(head, [("M", 7.4, -5), ("Q", 5.8, 0, 7.8, 5.2)]),
    ]), 0.7, 0.8)
    art.fill(BUSCO_DETAIL, "".join(circle(head(x, y), 0.45) for x, y in ((0.4, -3.6), (-1.2, -1.2), (1.0, 0.6), (5.6, -2), (5.2, 2.4))), 0.8)
    eyes(art, BUSCO_EYE, [head(-9.8, -3.0)], 1.6, 0.8)
    art.fill(BUSCO_DETAIL, circle(head(-9.9, -3.0), 0.35))
    art.stroke(BUSCO_DETAIL, shape(head, [("M", -12.0, -3.5), ("L", -7.4, -4.6)]), 0.9)

    # The small, pale plate underneath, then the shell over everything.
    art.fill(BUSCO_UNDER, shape(body, [("M", -17, 3), ("C", -10, 8.6, 10, 8.6, 18, 3), ("Z",)]))
    art.fill(BUSCO_FAR, shape(body, [("M", -20, 2), ("C", -10, 6.6, 10, 6.6, 20, 2), ("Z",)]))

    # The near legs come out from under the rim, so they go in before the shell.
    leg(phase + math.pi * 0.5, (fore[0], fore[1] + 1), BUSCO, BUSCO_CLAW, 1)
    leg(phase, (hind[0], hind[1] + 1), BUSCO, BUSCO_CLAW, -1)

    dome = [("M", -26, -1), ("C", -24, -9, -14, -16.5, -1, -16.5), ("C", 11, -16.5, 22, -10, 27.5, 1)]
    # Notches along the back edge of the rim, deepest at the tail.
    back = [(27.5, 1), (24.6, 1.9), (24.8, 3.9), (21.6, 3.5), (21.2, 5.2), (17.8, 4.4), (16.8, 5.7), (13.4, 4.7)]
    art.fill(BUSCO_SHELL, shape(body, dome + [("L", x, y) for x, y in back[1:]] + [
        ("C", 2, 5.4, -14, 5.2, -22, 3.2), ("C", -25, 2.2, -26.6, 0.8, -26, -1), ("Z",)]))
    art.fill(BUSCO_RIM, shape(body, [("M", -26, -1), ("C", -16, 1.4, 8, 1.8, 26.0, -2.2), ("L", 27.5, 1)] +
                              [("L", x, y) for x, y in back[1:]] +
                              [("C", 2, 5.4, -14, 5.2, -22, 3.2), ("C", -25, 2.2, -26.6, 0.8, -26, -1), ("Z",)]))
    # The plates, worn down, and the seams of the rim.
    seams = [
        shape(body, [("M", -20.4, -8.4), ("C", -10, -11.4, 8, -11.6, 20.6, -7.2)]),
        shape(body, [("M", -12, -10.4), ("Q", -14.4, -4, -12.4, 0.8)]),
        shape(body, [("M", -1.4, -11), ("Q", -2.4, -4, -1.2, 1.4)]),
        shape(body, [("M", 9.6, -10.4), ("Q", 10.8, -4, 10.4, 0.8)]),
        shape(body, [("M", -7.4, -15.6), ("L", -6.6, -11)]),
        shape(body, [("M", 4.4, -16), ("L", 4.2, -11.2)]),
        shape(body, [("M", 14, -13), ("L", 13.6, -9.4)]),
    ]
    seams += [shape(body, [("M", x, y), ("L", x + 0.6, y + 3)]) for x, y in ((-18, 0.6), (-11, 1.2), (-4, 1.5), (3, 1.5), (10, 1), (17, 0))]
    art.stroke(BUSCO_DETAIL, "".join(seams), 0.8, 0.9)

    # Pond weed: thin mats grown along its back, and fine strands hanging off them that stir as it walks.
    art.fill(BUSCO_WEED, shape(body, [
        ("M", -15.4, -13.0), ("C", -12, -15.4, -7, -16.9, -3, -17.0), ("C", -4.4, -15.4, -5.6, -14.2, -8, -14.4), ("C", -10.4, -14.6, -11.4, -12.4, -15.4, -13.0), ("Z",),
        ("M", 0, -16.9), ("C", 6, -17, 11.6, -15.2, 16, -12.2), ("C", 13.4, -11.6, 12, -13.4, 9.6, -13.2), ("C", 6.8, -13, 5, -15.4, 0, -16.9), ("Z",),
        ("M", 18, -10.8), ("C", 20.6, -8.8, 22.6, -6.6, 24.2, -4.2), ("C", 22, -5, 20, -7.6, 18, -10.8), ("Z",),
    ]), 0.85)
    strands = []
    for k, (x, y, n) in enumerate(((-13, -13.2, 6), (-11.4, -13.4, 9), (-6.2, -14.4, 5), (5.4, -14.4, 7), (7.2, -13.4, 11), (12.4, -12.6, 6), (21, -6.6, 6))):
        drift = 0.7 * math.sin(phase * 2 + k * 1.4)
        strands.append(shape(body, [("M", x, y), ("C", x - 0.7, y + n * 0.4, x + 0.9 + drift, y + n * 0.7, x + drift, y + n)]))
    art.stroke(BUSCO_WEED, "".join(strands), 0.55, 0.9)

    art.stroke(BUSCO_MOON, "".join([
        shape(body, [("M", -25, -3), ("C", -22.4, -9, -17, -13.2, -11, -15)]),
        shape(head, [("M", 3, -6.6), ("C", -1, -7.4, -5.4, -7, -8.6, -5.1), ("C", -11.6, -3.9, -13.8, -2.6, -14.6, -0.8)]),
    ]), 0.8, 0.55)
    return art


# ---- Creature of the Cumberlands ----------------------------------------------------------------------
# What two scouts met on Cove Creek in February 1794, from the Knoxville Gazette: "only two legs and stood
# almost upright, covered with scales of a black, brown, and light yellow color in spots like rings, a white
# tuft on the top of its head, about four feet high", with a head the size of a two-pound stone and large eyes
# "of a fiery red". Its prints were like a goose's, but larger. Nobody mentioned arms or wings, so it has none.

CUMB = "#5D4933"
CUMB_FAR = "#40342A"
CUMB_DETAIL = "#2A221B"
CUMB_BLACK = "#1E1A17"
CUMB_YELLOW = "#AF985F"
CUMB_YELLOW_FAR = "#80714E"
CUMB_TUFT = "#E4DFD1"
CUMB_MOON = "#B8AE93"
CUMB_EYE = "#EE4426"


def cumberland_creature(phase):
    art = Art()
    bob = 0.9 * math.sin(2 * phase + 0.6)
    body = Frame((56, 61 + bob), 7 + 1.6 * math.sin(2 * phase))
    # It keeps looking round as it goes: the head sways once a stride, and dips with each step.
    sway = math.sin(phase + 0.5)
    legs = bird_legs(phase, body(-1, 1), body(-3, 0), 17.0, 20.0, 20, 6)

    # `edge(t, s)` is a point at t down a part and s across it, from 0 at the front to 1 at the back.
    def scales(edge, start, stop, rows, count):
        """Fine rows of scale right across a part, each row sagging a little to show it's round."""
        lines = []
        for i in range(rows):
            t = start + (stop - start) * (i + 0.5) / rows
            pts = []
            for k in range(4 * count + 1):
                s = 0.04 + 0.92 * k / (4 * count)
                pts.append(edge(t + 0.12 * s * (1 - s) + 0.018 * abs(math.sin(math.pi * count * k / (4 * count))), s))
            lines.append("M" + "L".join(f"{f(x)},{f(y)}" for x, y in pts))
        art.stroke(CUMB_DETAIL, "".join(lines), 0.35, 0.5)

    def spots(edge, places, light):
        """Spots like rings: an uneven black blotch, a thin yellow ring in it, and brown again in the middle."""
        def blot(c, r, squash, seed):
            pts = []
            for k in range(12):
                a = 2 * math.pi * k / 12
                rr = r * (1 + 0.08 * math.sin(2 * a + seed * 2.7) + 0.05 * math.sin(3 * a + seed))
                pts.append((c[0] + rr * squash * math.cos(a), c[1] + rr * math.sin(a)))
            return spline(pts)

        for i, (t, s, r) in enumerate(places):
            c = edge(t, s)
            squash = 0.62 + 0.38 * math.sin(math.pi * s)   # narrower where the body turns away
            art.fill(CUMB_BLACK, blot(c, r, squash, i))
            art.fill(light, blot(c, r * 0.66, squash, i + 0.4))
            art.fill(CUMB_BLACK if light != CUMB_YELLOW else CUMB, blot(c, r * 0.42, squash, i + 0.8))

    def bone_edge(p, q, r1, r2):
        dx, dy = q[0] - p[0], q[1] - p[1]
        n = math.hypot(dx, dy) or 1e-6

        def edge(t, s):
            half = math.sqrt(max(0.0, r1 * r1 - (t * n) ** 2)) if t < 0 else r1 + (r2 - r1) * min(t, 1)
            side = half * (1 - 2 * s)
            return (p[0] + dx * t + dy / n * side, p[1] + dy * t - dx / n * side)
        return edge

    def leg(joint, color, light):
        hip, ankle, foot, curl = joint
        sole = (foot[0], foot[1] - 1.2)
        art.fill(color, capsule(hip, ankle, 7.2, 2.7) + capsule(ankle, sole, 2.5, 1.7))
        thigh = bone_edge(hip, ankle, 7.2, 2.7)
        scales(thigh, -0.34, 0.96, 9, 4)
        spots(thigh, ((0.12, 0.52, 2.7), (0.56, 0.42, 1.7)), light)
        scales(bone_edge(ankle, sole, 2.5, 1.7), 0.1, 0.95, 7, 1)
        # A goose's foot, but larger: three long toes with a web between them, and a small one behind.
        fr = Frame((foot[0], foot[1] + 0.5), 22 * curl)
        art.fill(color, shape(fr, [
            ("M", 3.2, -0.2), ("L", 1.8, -2.4), ("C", -1.4, -3.4, -5.0, -3.0, -8.8, -3.0), ("Q", -7.6, -1.8, -10.6, -0.8),
            ("Q", -7.4, -0.2, -8.0, 0.5), ("L", -1.0, 0.5), ("Z",),
        ]))
        art.stroke(CUMB_DETAIL, shape(fr, [("M", 0.2, -1.6), ("L", -8.0, -2.7)]) + shape(fr, [("M", 0.2, -1.3), ("L", -9.8, -0.8)])
                   + shape(fr, [("M", 0.2, -1.0), ("L", -7.2, 0.3)]), 0.5, 0.85)

    leg(legs[0], CUMB_FAR, CUMB_YELLOW_FAR)

    # A body like an upturned pear, leaning a little forward, on a long neck. It ends in a blunt rump.
    neck = lambda x, y: body(x - 0.9 * sway * max(0.0, (-y - 24) / 18), y)
    front = [(-9.4, -37.4), (-8.4, -31.4), (-7.6, -26), (-9.6, -20), (-11.6, -11), (-10.6, -1), (-5, 6)]
    back = [(-1.8, -37.6), (1.6, -33), (6.0, -27.6), (10.4, -19), (12.4, -9), (12.8, 0), (12.4, 5.4)]

    def side(points, t):
        """A point t of the way along a smooth line through the points."""
        u = max(0.0, min(0.9999, t)) * (len(points) - 1)
        i = int(u)
        v = u - i
        p0, p1, p2, p3 = (points[max(0, min(len(points) - 1, i + k))] for k in (-1, 0, 1, 2))
        return tuple(0.5 * (2 * b + (c - a) * v + (2 * a - 5 * b + 4 * c - d) * v * v + (3 * b - a - 3 * c + d) * v ** 3)
                     for a, b, c, d in zip(p0, p1, p2, p3))

    def trunk(t, s):
        p, q = side(front, t), side(back, t)
        return neck(p[0] + (q[0] - p[0]) * s, p[1] + (q[1] - p[1]) * s)

    rump = [neck(*p) for p in ((11.9, 7.0), (10.8, 8.3), (9.0, 9.1), (6, 9.2), (0, 8.4), (-3, 7.4))]
    art.fill(CUMB, poly([trunk(k / 40, 1) for k in range(41)] + rump + [trunk(1 - k / 40, 0) for k in range(41)]))
    scales(trunk, 0.06, 0.98, 19, 7)
    # Few and uneven, biggest down the back and fading out toward the belly.
    spots(trunk, (
        (0.17, 0.62, 1.4), (0.31, 0.74, 2.1), (0.40, 0.30, 1.5), (0.50, 0.62, 2.9), (0.66, 0.84, 2.3), (0.67, 0.30, 2.0), (0.90, 0.88, 1.9),
    ), CUMB_YELLOW)

    # Hunched, with the head pushed forward off the end of the neck.
    head = Frame(neck(-7.4, -39.6), 2 + 4 * sway + 1.5 * math.sin(2 * phase))
    # The tuft: ragged white locks swept back off the crown, stirring as it walks.
    lift = 4 * math.sin(2 * phase - 0.8)
    tuft = []
    for root, angle, length in ((4.0, 238, 5.0), (3.2, 222, 7.6), (2.0, 208, 8.6), (0.6, 196, 7.4), (-0.6, 184, 4.8)):
        base = head(root, -2.6)
        tip, mid = ray(base, angle + lift, length), ray(base, angle + lift - 16, length * 0.6)
        tuft.append(path([("M", base[0] - 1.3, base[1] + 0.4), ("Q", mid[0] - 0.7, mid[1], *tip), ("Q", mid[0] + 1.1, mid[1] + 0.8, base[0] + 1.3, base[1] + 0.8), ("Z",)]))
    art.fill(CUMB_TUFT, "".join(tuft))
    # The head: small, low and flat on top, with a heavy brow and a short, blunt muzzle.
    art.fill(CUMB, shape(head, [
        ("M", 6.0, 1.4), ("C", 6.2, -1.8, 4.0, -4.0, 0.4, -4.2), ("C", -1.8, -4.4, -4.0, -4.2, -5.4, -3.2), ("C", -7.4, -2.4, -10.0, -1.6, -11.4, -0.2),
        ("C", -12.4, 1.0, -12.0, 2.6, -10.8, 3.2), ("C", -7.6, 4.6, -3.4, 5.4, 0.4, 5.4), ("C", 3.6, 5.4, 5.8, 4.2, 6.0, 1.4), ("Z",),
    ]))
    art.stroke(CUMB_DETAIL, shape(head, [("M", -11.6, 1.7), ("C", -8.6, 1.5, -5.4, 1.8, -1.0, 3.0)]), 0.65)
    art.fill(CUMB_DETAIL, circle(head(-10.4, -0.1), 0.4))
    art.fill(CUMB_BLACK, circle(head(2.6, 1.0), 0.9))
    eyes(art, CUMB_EYE, [head(-3.8, -1.2)], 2.7, 1.55)
    art.fill(CUMB_BLACK, shape(head, [("M", -3.9, -2.5), ("Q", -3.2, -1.2, -3.9, 0.1), ("Q", -4.6, -1.2, -3.9, -2.5), ("Z",)]))
    # The brow, coming down over the top of the eye.
    art.stroke(CUMB_DETAIL, shape(head, [("M", -7.0, -1.8), ("L", -1.4, -3.4)]), 1.1)

    leg(legs[1], CUMB, CUMB_YELLOW)
    art.stroke(CUMB_MOON, spline([neck(x, y) for x, y in ((-7.9, -31), (-7.2, -26), (-9.1, -20), (-11.0, -11))], closed=False)
               + shape(head, [("M", -11.0, -0.4), ("C", -9.6, -1.6, -7.4, -2.4, -5.4, -3.1)]), 0.7, 0.5)
    return art


# ---- White Thang ------------------------------------------------------------------------------------
# North Alabama's screaming white creature. Nobody agrees on its shape, so this is the one that isn't just a
# white Bigfoot: "lion-like", somewhere between a dog and a big cat, on all fours. White and shaggy, with a
# heavy ruff, a dog's length of muzzle on a cat's broad face, red eyes, and the tail one Winston County
# telling gives it, with a great bush of hair at the end.

THANG = "#CBC8BE"
THANG_FAR = "#96948D"
THANG_LOCK = "#DEDBD2"
THANG_LOCK_FAR = "#A9A69D"
THANG_STRAND = "#A29F95"
THANG_SHADE = "#B4B1A7"
THANG_FACE = "#A8A49A"
THANG_DARK = "#3A3633"
THANG_MOON = "#F4F2EA"
THANG_EYE = "#E8412C"


def white_thang(phase):
    # A big cat's joints: the elbow at the line of the chest and the wrist low down; the stifle at the line of
    # the belly, and the hock a third of the way up the leg.
    q = Quad("walk", 19.0, 5.0, (16.0, 18.5, 5.0), (15.0, 16.0, 11.0), fold=62, hock=12, hock_swing=26,
             duty=0.64, foot_r=1.4, fore_off=3.0, hind_off=2.0)
    rise = 0.7 * math.sin(2 * phase + 0.5)
    body = Frame((47.5, 60 + rise), 0.9 * math.sin(2 * phase))
    sh, hp = body(-17, -3), body(16, -3)
    legs = q.legs(phase, sh, hp)
    # Head carried a little below the line of the back, nodding with the step.
    head = Frame(body(-27, -9), 4 + 2.5 * math.sin(2 * phase - 0.4))
    # Long hair swings a beat behind the stride.
    sway = 0.8 * math.sin(2 * phase - 0.9)
    art = Art()

    def leg(name, color, lock, seed):
        pts = legs[name]
        fore = name[0] == "f"
        radii = (6.0, 4.0, 2.7, 2.3) if fore else (7.8, 5.4, 2.7, 2.3)
        limb(art, pts, radii, color)
        paw(art, pts[3], color, 1.35, claws=THANG_DARK)
        # Feathering down the back of the leg, like a long-haired dog's.
        h1, s1 = locks(pts[0], pts[1], 4, 6.5, side=1, width=1.2, t0=0.45, sway=sway, seed=seed, inset=2.6)
        h2, s2 = locks(pts[1], pts[2], 4, 4.6, side=1, width=0.95, t0=0.05, t1=0.85, sway=sway, seed=seed + 4, inset=1.6)
        art.fill(color, h1 + h2)
        art.stroke(lock, s1 + s2, 0.45, 0.6)

    leg("ff", THANG_FAR, THANG_SHADE, 1)
    leg("hf", THANG_FAR, THANG_SHADE, 2)

    # The tail: thin and rope-like, swung up behind it, with the great bush at the end of it nodding over.
    # It grows out of the end of the spine, so it starts well inside the rump and is thickest there.
    tail = [body(16, -6), body(19.5, -6.2), body(22.6, -5.6)]
    angle = -66.0
    for i in range(11):
        angle += (-15.0 if i < 7 else 13.0) + 1.6 * math.sin(phase - i * 0.4)
        tail.append(ray(tail[-1], angle, 2.0))
    art.fill(THANG, "".join(capsule(tail[i], tail[i + 1], 3.4 - 0.16 * i, 3.24 - 0.16 * i) for i in range(len(tail) - 1)))
    # Broad locks laid over each other from the root of the brush, so it reads as one heavy tassel.
    root, end = tail[-3], tail[-1]
    aim = angle + 10 + 5 * math.sin(phase - 4.2)
    for k, (turn, size) in enumerate(((-30, 9.4), (32, 9.0), (-17, 11.4), (19, 11.0), (1, 12.6))):
        a = aim + turn + 2 * math.sin(phase * 2 + k)
        tip, m1, m2 = ray(end, a + 10, size), ray(end, a + 34, size * 0.5), ray(end, a - 34, size * 0.5)
        art.fill(THANG if k < 2 else THANG_LOCK, path([("M", *root), ("Q", *m1, *tip), ("Q", *m2, *root), ("Z",)]))
        art.stroke(THANG_STRAND, segment(end, tip, 0.15, 0.75), 0.4, 0.6)

    # A deep chest and heavy shoulders, sloping back to leaner haunches.
    art.fill(THANG, shape(body, [
        ("M", -23, -3), ("C", -22, -11, -16, -14, -9, -13), ("C", -2, -12, 5, -11, 13, -11), ("C", 21, -11, 25.5, -6, 24.6, 0),
        ("C", 23.6, 6, 18, 8, 12, 6), ("C", 6, 4.6, 0, 6, -6, 8.6), ("C", -13, 11, -20, 9.6, -22.6, 4.6), ("Z",),
    ]))
    # Shaggy hair along the back, and hanging in a skirt under the chest and belly.
    skirt, s1 = locks(body(-19, 7.5), body(17, 5), 15, 11.0, side=-1, width=1.9, sway=sway, seed=5, out=0.05, inset=-1.6)
    flank, s2 = locks(body(-6, -2), body(20, -4), 8, 8.5, side=-1, width=1.3, sway=sway, seed=8, out=0.05)
    rump, s3 = locks(body(23, -7), body(20, 7), 5, 9.0, side=1, width=1.5, sway=sway, seed=6, out=0.4, inset=-0.6)
    art.fill(THANG, skirt + rump)
    art.stroke(THANG_STRAND, s1 + s2 + s3, 0.45, 0.6)
    ridge = ""
    for i in range(5):
        # Lying nearly flat, so it reads as a rough coat and not as spines.
        x, h = -6 + i * 4.2, 0.9 + 0.8 * jitter(i, 9)
        ridge += shape(body, [("M", x - 3.0, -10.6), ("C", x, -11.6 - h, x + 3.4, -12.0 - h, x + 6.6 + 0.5 * sway, -11.4 - h * 0.4), ("C", x + 4.6, -10.8, x + 3.6, -10.2, x + 2.6, -9.6), ("Z",)])
    art.fill(THANG, ridge)

    leg("hn", THANG, THANG_STRAND, 3)
    leg("fn", THANG, THANG_STRAND, 4)
    # Where the haunch and shoulder round out over the body, so the legs read from the hip and not the belly.
    art.stroke(THANG_STRAND, "".join([
        shape(body, [("M", 10, -7), ("C", 5.6, -3, 4.6, 3, 6.4, 8)]),
        shape(body, [("M", -8.6, -5), ("C", -6.4, -1, -6.4, 4, -8, 8)]),
    ]), 0.6, 0.7)

    # The ruff: rings of locks fanned round the back of the head, from the crown to the throat.
    hub = head(2.5, 0.5)
    for ring, (size, count, color) in enumerate(((17.5, 15, THANG_SHADE), (14.2, 14, THANG), (10.6, 12, THANG_LOCK))):
        fan, lines = "", ""
        for i in range(count):
            t = i / (count - 1)
            # From up over the crown, round the back, to straight down under the throat.
            a = 196 - 214 * t
            stretch = size * (0.88 + 0.24 * jitter(i, ring * 5 + 2)) * (1 + 0.16 * math.sin(math.pi * t) ** 2 + 0.12 * t)
            a_tip = a * -1 + 5 * sway * t
            droop = 1.6 + 1.6 * math.sin(math.pi * t)
            tip = ray(hub, a_tip, stretch)
            tip = (tip[0], tip[1] + droop)
            l, r = ray(hub, a_tip + 13, stretch * 0.62), ray(hub, a_tip - 13, stretch * 0.62)
            fan += path([("M", *hub), ("L", *l), ("Q", *ray(hub, a_tip + 7, stretch * 0.88), *tip),
                         ("Q", *ray(hub, a_tip - 7, stretch * 0.88), *r), ("Z",)])
            lines += segment(hub, tip, 0.62, 0.92)
        art.fill(color, fan)
        art.stroke(THANG_STRAND, lines, 0.4, 0.55)

    # Pointed ears laid back into the ruff like a dog's, a cat's broad brow and cheek, and a dog's length of muzzle.
    art.fill(THANG_SHADE, shape(head, [("M", -4.2, -6.4), ("C", -4.0, -10.4, -0.6, -13.8, 3.4, -15.4), ("C", 3.8, -11.6, 3.4, -8.4, 1.6, -5.4), ("Z",)]))
    art.fill(THANG_FACE, shape(head, [("M", -2.8, -6.8), ("C", -2.4, -9.8, 0.0, -12.2, 2.4, -13.4), ("C", 2.4, -10.8, 1.8, -8.6, 0.6, -6.6), ("Z",)]), 0.9)
    jaw = 3 + 3 * max(0.0, math.sin(phase))
    low = Frame(head(-3, 3.0), 4 + 2.5 * math.sin(2 * phase - 0.4) + jaw)
    art.fill(THANG_DARK, poly([head(-14.6, 1.6), head(-4, 2.4), low(-3, 1.6), low(-10.4, 1.8)]))
    art.fill(THANG_FACE, shape(low, [("M", 1.5, -0.6), ("C", -3, 0.4, -7, 0.2, -10.8, 0.6), ("C", -11.4, 1.8, -10, 3.0, -8, 3.2), ("C", -4, 3.8, 0.6, 3.6, 2.6, 1.6), ("Z",)]))
    art.fill(BONE, poly([low(-10.0, 0.9), low(-9.3, -1.6), low(-8.6, 0.8)]))
    art.fill(THANG_LOCK, shape(head, [
        ("M", 4, -4), ("C", 2.4, -8.2, -2.4, -8.8, -5.8, -6.8), ("C", -7.6, -5.6, -8.4, -4.2, -10.2, -3.4), ("C", -13, -2.8, -15.4, -2.4, -16, -0.8),
        ("C", -16.3, 0.8, -15.6, 1.9, -14, 2.2), ("C", -10.6, 2.8, -7, 2.8, -4, 3.2), ("C", 0, 4.4, 4.4, 2.6, 4, -4), ("Z",),
    ]))
    art.fill(BONE, poly([head(-13.6, 1.8), head(-12.9, 4.4), head(-12.1, 2.1)]))
    art.fill(THANG_DARK, shape(head, [("M", -16.2, -1.4), ("C", -15.4, -2.8, -14.2, -2.8, -13.6, -2.2), ("L", -14.6, -0.4), ("L", -16.1, -0.1), ("Z",)]))
    art.stroke(THANG_STRAND, "".join([
        shape(head, [("M", -14.4, 0.0), ("C", -12.6, 1.4, -9, 1.6, -5.6, 1.0)]),
        shape(head, [("M", -3.4, -0.6), ("L", -0.6, 0.8)]), shape(head, [("M", -3.2, 1.2), ("L", -0.8, 2.4)]),
        shape(head, [("M", -9.8, -2.2), ("L", -7.8, -1.2)]),
    ]), 0.5, 0.9)
    # Deep-set under a heavy brow, and red.
    art.fill(THANG_DARK, shape(head, [("M", -9.0, -4.0), ("C", -7.8, -5.8, -5.4, -5.8, -4.0, -4.2), ("C", -5.4, -2.6, -7.6, -2.6, -9.0, -4.0), ("Z",)]), 0.75)
    eyes(art, THANG_EYE, [head(-6.6, -4.2)], 2.2, 0.95)

    art.stroke(THANG_MOON, "".join([
        shape(head, [("M", -0.4, -7.8), ("C", -3.4, -8.2, -6.4, -6.8, -8.8, -4.8), ("C", -11, -3.6, -13, -3.2, -14.4, -2.8)]),
        shape(body, [("M", 4, -10.9), ("C", 9, -11, 17, -11.6, 22, -7.6)]),
        side_stroke(legs["fn"][1], legs["fn"][2], 3.0, 0.1, 0.9, 1, inset=0.5),
        side_stroke(legs["hn"][1], legs["hn"][2], 3.2, 0.1, 0.9, 1, inset=0.5),
    ]), 0.7, 0.7)
    return art


# ---- Slide-Rock Bolter ------------------------------------------------------------------------------
# From William T. Cox's Fearsome Creatures of the Lumberwoods (1910): it lives on slopes steeper than 45
# degrees in Colorado, with an immense head, small eyes, a mouth like a sculpin's running back past its ears,
# and a divided flipper of a tail with grab-hooks, which it fastens over the crest. It hangs there for days,
# drooling skid grease, watching the gulch. So it's drawn on its own crag, head down, quite still.

BOLT = "#6C7378"
BOLT_SHADE = "#50575C"
BOLT_DARK = "#31363A"
BOLT_BELLY = "#9A9A8C"
BOLT_LIP = "#858880"
BOLT_MOUTH = "#33201F"
BOLT_GUM = "#5E3533"
BOLT_HOOK = "#D3C9AE"
BOLT_HOOK_FAR = "#978F79"
BOLT_MOON = "#D5DBDC"
BOLT_EYE = "#EBC04E"
BOLT_GREASE = "#D8D29A"
CRAG = "#4A443D"
CRAG_DARK = "#36312C"
CRAG_LIT = "#6A6258"


def slide_rock_bolter(phase):
    art = Art()
    breath = math.sin(phase)
    crest = (75.0, 17.0)
    # Everything on the slope is drawn in one frame: -x runs down it to the left, and -y stands out from it.
    slope = Frame(crest, 51)

    # The crag: steep on the side it hangs down, sheer on the other.
    art.fill(CRAG, poly([(12.6, 95.5), slope(-84, 1), slope(-70, 3), slope(-52, 1.5), slope(-36, 3), slope(-20, 1), slope(-7, 2),
                         (73, 15.4), (78, 16.0), (81.5, 21), (82, 31), (86.5, 38), (86, 52), (91, 61), (91.5, 76), (97, 95.5)]))
    art.fill(CRAG_DARK, poly([(78, 16.0), (81.5, 21), (82, 31), (86.5, 38), (86, 52), (91, 61), (91.5, 76), (97, 95.5), (80, 95.5),
                              (77, 80), (79, 64), (74, 50), (77, 36), (74.5, 26)]))
    art.stroke(CRAG_DARK, "".join(path([("M", *a), ("L", *b), ("L", *c)]) for a, b, c in (
        ((60, 50), (64, 62), (60, 74)), ((48, 66), (53, 76), (50, 90)), ((68, 40), (70, 50), (67, 58)), ((36, 80), (40, 86), (38, 94)),
        ((66, 70), (71, 80), (69, 92)),
    )), 0.6, 0.6)
    art.stroke(CRAG_LIT, "".join(path([("M", *a), ("L", *b)]) for a, b in (
        ((61, 50), (69, 53)), ((49, 66), (59, 69)), ((37, 80), (47, 82)), ((62, 74), (70, 77)), ((22, 90), (32, 91)),
    )), 0.6, 0.45)

    # The near and far halves of its tail, thrown over the crest, each ending in hooks that bite into the rock.
    def fluke(points, r0, r1, color, hook_color, hooks):
        # Points filled in between by a Catmull-Rom curve, so the bend over the crest is smooth.
        fine, n = [], len(points)
        for i in range(n - 1):
            p0, p1, p2, p3 = (points[max(0, min(n - 1, i + k))] for k in (-1, 0, 1, 2))
            for j in range(6):
                v = j / 6
                fine.append(tuple(0.5 * (2 * b + (c - a) * v + (2 * a - 5 * b + 4 * c - d) * v * v + (3 * b - a - 3 * c + d) * v ** 3)
                                  for a, b, c, d in zip(p0, p1, p2, p3)))
        art.fill(color, taper(fine + [points[-1]], r0, r1) + circle(points[-1], r1))
        for (x, y), turn, size in hooks:
            pts, a = [(x, y)], turn
            for k in range(6):
                pts.append(ray(pts[-1], a, size / 4.6))
                a += 25
            art.fill(hook_color, "".join(capsule(pts[k], pts[k + 1], 1.35 - 0.2 * k, 1.15 - 0.2 * k) for k in range(6)))

    fluke([(62, 27), (72, 13.4), (81.4, 11), (89, 15.4), (92.4, 21.4)], 4.2, 3.0, BOLT_SHADE, BOLT_HOOK_FAR,
          (((90.6, 21), -20, 7.4), ((93, 23), -34, 6.0)))

    # Its outline swells and sinks along the flank as it breathes, but the head and tail never move.
    def top(x, y):
        return slope(x, y - 1.1 * breath * math.exp(-((x + 36) / 13.0) ** 2))

    back = [(4, -3), (-6, -7.4), (-18, -11), (-30, -17), (-43, -24.5), (-56, -29.5), (-68, -30.4), (-78, -27.2), (-86, -20.6), (-91.5, -13.4)]
    gape = 0.7 * math.sin(phase + 0.8)
    upper = [(-92.6, -10.2), (-88, -8.8), (-78, -10.6), (-66, -13.4), (-56, -15.6), (-48, -18.2)]
    lower = [(-50, -13.6), (-62, -7.6 + gape * 0.4), (-76, -3.8 + gape * 0.8), (-88, -3.2 + gape), (-94, -4.6 + gape)]
    # The hinge of the jaw, under the corner of the mouth.
    art.fill(BOLT, circle(slope(-46, -10), 7.5))
    art.fill(BOLT_MOUTH, spline([slope(*p) for p in upper + lower]))
    art.fill(BOLT_GUM, spline([slope(-87, -4.4 + gape), slope(-74, -5.4 + gape), slope(-62, -9.6), slope(-70, -7.0 + gape), slope(-80, -4.0 + gape)]), 0.8)
    outline = [top(*p) for p in back] + [slope(*p) for p in upper] + [slope(*p) for p in ((-47, -13), (-49, -6), (-52, 3.6), (-34, 4.0), (-18, 3.4), (-4, 3.0))]
    art.fill(BOLT, spline(outline))
    # The lower jaw, a scoop lying along the rock, with a thick pale lip.
    art.fill(BOLT_BELLY, spline([slope(*p) for p in lower] + [slope(-93.6, -1.0 + gape * 0.6), slope(-86, 3.0), slope(-68, 4.6), slope(-50, 4.0), slope(-45, -6)]))
    art.stroke(BOLT_LIP, spline([slope(*p) for p in lower], closed=False), 2.0)
    art.stroke(BOLT_LIP, spline([slope(*p) for p in upper], closed=False), 1.8)

    fluke([slope(-17, -4), slope(-8, -4), (74.6, 13.4), (81, 15.6), (84.6, 23), (85, 30)], 5.6, 3.6, BOLT, BOLT_HOOK,
          (((82.6, 30.6), -4, 8.6), ((86.2, 30), -22, 8.0), ((84.8, 22), -40, 6.4)))
    # The underside of the body, paler where it lies on the slope.
    art.fill(BOLT_BELLY, spline([slope(*p) for p in ((-46, -5), (-34, -4.0), (-20, -2.2), (-8, 0.6), (-8, 2.6), (-20, 3.2), (-36, 3.8), (-47, 3.8))]), 0.7)
    art.stroke(BOLT_SHADE, path([("M", 74, 12.6), ("Q", 79.6, 15, 82.4, 24)]) + path([("M", 78, 12.4), ("Q", 83, 16.4, 85.4, 26)]), 0.7, 0.9)

    # Rolls of hide where the great head hangs its weight on the neck, folds at the corner of the mouth, and blotches.
    folds = ""
    for x, y0, y1 in ((-40, -20.5, -7), (-34.4, -17.4, -6.4), (-28.6, -13.2, -5.4)):
        folds += spline([top(x, y0), slope(x - 3.0, (y0 + y1) / 2), slope(x - 0.6, y1)], closed=False)
    art.stroke(BOLT_SHADE, folds, 0.8, 0.9)
    for i, (x, y, r) in enumerate(((-52, -24, 2.4), (-62, -25.6, 1.8), (-58, -20.4, 1.3), (-70, -18.4, 1.5), (-24, -10.4, 1.8), (-17, -7.2, 1.2),
                                   (-80, -20.4, 1.4), (-33, -11.4, 1.3), (-66, -21.6, 1.0), (-85, -15.6, 1.0))):
        c = top(x, y)
        art.fill(BOLT_SHADE, spline([(c[0] + r * (1 + 0.25 * math.sin(2 * a + i)) * math.cos(a), c[1] + r * 0.8 * (1 + 0.2 * math.cos(3 * a + i)) * math.sin(a))
                                     for a in (2 * math.pi * j / 8 for j in range(8))]), 0.75)

    # A small ear, folded back flat, well forward of the corner of its mouth.
    art.fill(BOLT_SHADE, spline([slope(*p) for p in ((-59.5, -25.6), (-57.6, -30.6), (-51.6, -32.4), (-44.6, -29.6), (-42.2, -25.4), (-47.6, -24.6), (-54, -23.2))]))
    art.stroke(BOLT_DARK, spline([slope(-57.0, -26.2), slope(-52, -28.6), slope(-45.4, -27.0)], closed=False), 0.6, 0.9)

    # A small eye for such a head, half lidded, sliding slowly along the gulch below.
    look = 0.5 * math.sin(phase - 0.6)
    ex, ey = -77.0, -20.4
    art.fill(BOLT_DARK, circle(slope(ex, ey), 2.5))
    eyes(art, BOLT_EYE, [slope(ex + look * 0.7, ey + 0.2)], 2.2, 1.15)
    art.fill(BOLT_DARK, circle(slope(ex - 0.3 + look, ey + 0.1), 0.55))
    art.fill(BOLT, spline([slope(ex + 3.0, ey - 0.8), slope(ex + 1.0, ey - 3.0), slope(ex - 2.2, ey - 2.8), slope(ex - 3.0, ey - 0.8), slope(ex, ey - 1.1)]))
    art.stroke(BOLT_SHADE, spline([slope(ex + 3.0, ey - 0.4), slope(ex, ey - 1.5), slope(ex - 3.0, ey - 0.2)], closed=False), 0.7)
    art.fill(BOLT_DARK, circle(slope(-89.2, -14.0), 0.7))

    # Skid grease: strings of it stretch off the lip, let go and run on down the rock, once round each loop.
    for k, (x, y, length) in enumerate(((-93.4, -3.6, 8.5), (-89.6, -2.0, 6.0), (-84, -1.4, 4.4))):
        t = (phase / (2 * math.pi) + k * 0.37) % 1.0
        a = slope(x, y + gape * 0.6)
        n = length * (0.35 + 0.65 * smooth(0, 0.7, t)) * (1 - smooth(0.8, 1.0, t) * 0.65)
        art.fill(BOLT_GREASE, capsule(a, (a[0] - 0.2, a[1] + n), 0.75, 0.45) + circle((a[0] - 0.2, a[1] + n), 0.95), 0.85)
    art.stroke(BOLT_GREASE, spline([slope(-92, 2.6), slope(-94.6, 2.2), slope(-97, 2.2)], closed=False), 1.6, 0.5)

    art.stroke(BOLT_MOON, spline([top(*p) for p in ((-22, -11.6), (-30, -16.2), (-40, -21.8))], closed=False)
               + spline([top(*p) for p in ((-60, -29.2), (-68, -29.4), (-77, -26.4), (-84.6, -20.6))], closed=False), 0.9, 0.55)
    return art


# ---- Glawackus ----------------------------------------------------------------------------------------
# Glastonbury, Connecticut, January 1939: "something between a bear, a panther and a lion", which "looked like a
# dog, yet resembled a cat somewhat". Witnesses gave it a cat-like head, a long bushy tail and a black or dark
# tawny coat. It's a bear before anything else: a great hump over the shoulders with the head slung below it, a
# barrel of a body and thick legs on flat feet. The short face and the tail are a cat's, and the dark, matted fur
# over its neck and shoulders is all there is of the lion.

GLAW = "#59432F"
GLAW_FAR = "#35281E"
GLAW_SHADE = "#4B3828"
GLAW_LIT = "#6B523A"
GLAW_RUFF = ("#47352A", "#3E2E24", "#36281F", "#2F231B")
GLAW_HEAD = "#2F231B"
GLAW_CHEEK = "#3F2F24"
GLAW_PALE = "#6E5842"
GLAW_DARK = "#15100D"
GLAW_CLAW = "#D2C7AE"
GLAW_MOON = "#CDB893"
GLAW_EYE = "#F0B93C"


def fur_clump(base, angle, length, width, curl=16.0):
    """A clump of matted fur: one long lock and a shorter one beside it, both bending the same way as they fall."""
    out = ""
    for shift, ln, w in ((0.0, length, width), (0.75, length * 0.66, width * 0.75)):
        across = ray((0, 0), angle + 90, width * shift)
        root = (base[0] + across[0], base[1] + across[1])
        a, b = ray(root, angle + 90, w), ray(root, angle - 90, w)
        tip = ray(ray(root, angle - curl, ln * 0.55), angle + curl, ln * 0.5)
        m = ray(root, angle - curl, ln * 0.6)
        ma, mb = ray(m, angle + 90, w * 0.85), ray(m, angle - 90, w * 0.55)
        out += path([("M", *a), ("Q", *ma, *tip), ("Q", *mb, *b), ("Q", *ray(root, angle + 180, w * 1.5), *a), ("Z",)])
    return out


def glawackus(phase):
    # A bear's amble: heavy, flat-footed behind and in front, the head swinging low under the hump.
    q = Quad("walk", 16.0, 4.2, (14.5, 13.8, 3.4), (15.8, 15.2, 6.0), fold=38, hock=70, hock_swing=-28,
             duty=0.66, fore_hock=-18, foot_r=3.0, hind_off=-1.0)
    rise = 0.9 * math.sin(2 * phase + 0.6)
    body = Frame((49, 60 + rise), 1.2 * math.sin(2 * phase))
    sh, hp = body(-13, 3), body(15, 3)
    legs = q.legs(phase, sh, hp)
    head = Frame(body(-26, 0.5), 12 + 3.0 * math.sin(2 * phase - 0.5))
    sway = 3.0 * math.sin(2 * phase - 0.9)

    def face(x, y):
        # The head is drawn at its own size, then made bigger to suit the body.
        return head(x * 1.16, y * 1.16)

    art = Art()

    def leg(name, color):
        pts = legs[name]
        fore = name[0] == "f"
        r = (8.8, 6.8, 5.0, 3.8) if fore else (11.0, 7.4, 4.6, 3.8)
        fur = ""
        for i, (a, b, ra, rb) in enumerate(zip(pts[:2], pts[1:3], r, r[1:])):
            for k in range(3):
                t = 0.25 + 0.3 * k
                x, y = a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t
                fur += fur_clump((x + (ra + (rb - ra) * t) * 0.72, y), -24 + sway, 4.6 + 1.6 * jitter(k, i + 2), 1.7)
        art.fill(color, fur)
        limb(art, pts, r, color)
        x, y = pts[3]
        art.fill(GLAW_CLAW, "".join(
            path([("M", x - 4.6 + k * 1.9, y + 0.5), ("Q", x - 7.4 + k * 1.9, y + 0.7, x - 8.0 + k * 1.9, y + 2.9), ("Q", x - 6.4 + k * 1.9, y + 2.0, x - 4.4 + k * 1.9, y + 2.0), ("Z",)])
            for k in range(3)))
        paw(art, (x + 0.6, y), color, 2.4)
        # The toes, each over the root of its claw.
        art.fill(color, "".join(circle((x - 4.4 + k * 1.9, y + 0.9), 1.45) for k in range(3)))

    leg("ff", GLAW_FAR)
    leg("hf", GLAW_FAR)

    # The tail runs on from the spine, low, and thickens into a heavy brush.
    tail = [body(16, -5), body(21, -4)]
    angle = -48.0
    for i in range(9):
        angle += (1.0 if i < 3 else -10.0) + 3.0 * math.sin(phase - i * 0.4)
        tail.append(ray(tail[-1], angle, 2.55))
    girth = [4.6, 3.9, 3.1, 2.7, 2.8, 3.1, 3.5, 3.7, 3.5, 2.7, 1.6]
    brush = "".join(capsule(tail[i], tail[i + 1], girth[i], girth[i + 1]) for i in range(len(tail) - 1))
    for i in range(3, len(tail)):
        dx, dy = tail[i][0] - tail[i - 1][0], tail[i][1] - tail[i - 1][1]
        along = math.degrees(math.atan2(-dx, dy))
        under = ray(tail[i], along + 90, girth[i] * 0.55)
        brush += fur_clump(under, along + 24, 6.4, 1.8, curl=-12) + fur_clump(ray(tail[i], along - 90, girth[i] * 0.4), along - 9, 5.2, 1.6, curl=8)
    art.fill(GLAW, brush)

    # One outline from the crown, up over the hump, along the back and round the rump to the belly and throat.
    hump = 0.8 * math.cos(phase + math.pi * 0.5)
    trunk = [
        head(-1, -8), body(-23, -11), body(-17, -17 - hump), body(-10, -19.4 - hump), body(-3, -17), body(4, -13.6), body(12, -13.4),
        body(20, -11), body(25.4, -4), body(25, 4), body(20, 10), body(9, 12), body(-3, 13), body(-13, 14), body(-21, 12), head(-2, 5),
    ]
    art.fill(GLAW, spline(trunk))
    fringe_ = ""
    for i in range(12):
        t = i / 11
        fringe_ += fur_clump(body(-14 + 33 * t, 11.4 - 2.6 * t * t), -12 + sway, 5.4 + 2.6 * jitter(i, 5), 2.0)
    for i in range(5):
        fringe_ += fur_clump(body(22.6 - 0.3 * i, -4 + 3.4 * i), -34 + 4 * i + sway, 5.0 + 1.6 * jitter(i, 6), 1.9)
    art.fill(GLAW, fringe_)
    # Long hair over the flank, lying back along it.
    for row, (y, color) in enumerate(((-8.5, GLAW_LIT), (-3.5, GLAW_SHADE), (1.5, GLAW_LIT), (6.5, GLAW_SHADE))):
        hairs = ""
        for i in range(5):
            x0, y0 = 1 + 3.7 * (i + 0.7 * jitter(i, row + 20)), y + 2.6 * jitter(i, row + 30)
            ln = 3.2 + 2.0 * jitter(i, row)
            hairs += shape(body, [("M", x0, y0), ("Q", x0 + ln * 0.7, y0 + ln * 0.1, x0 + ln, y0 + ln * (0.5 + 0.12 * row))])
        art.stroke(color, hairs, 0.7, 0.8)

    leg("hn", GLAW)
    leg("fn", GLAW)
    art.stroke(GLAW_SHADE, shape(body, [("M", 8, -5), ("C", 4.6, 0, 4.6, 6, 7.4, 11)]), 0.8, 0.9)

    # The matted fur of the neck and shoulders, darker towards the head. Each row lies over the one behind it and
    # flows the way the neck does: back along the top, down at the chest.
    rear = (body(-6.6, -15.6 - hump), body(-3.6, -4), body(-13, 12.5))
    front = (head(1.5, -8.0), body(-20.5, -2), head(-1.0, 5.4))
    art.fill(GLAW_RUFF[1], spline([
        head(-1, -8), body(-23, -11), body(-17, -17.0 - hump), body(-10, -19.4 - hump), body(-4.6, -16.6), body(-4.4, -3), body(-8, 7), body(-14, 14), body(-21, 12), head(-2, 5),
    ]))
    for row, color in enumerate(GLAW_RUFF):
        u = row / 3
        a, m, b = ((p[0] + (r[0] - p[0]) * u, p[1] + (r[1] - p[1]) * u) for p, r in zip(rear, front))
        c = (2 * m[0] - (a[0] + b[0]) / 2, 2 * m[1] - (a[1] + b[1]) / 2)
        count = 9 - row
        clumps, line = "", []
        for i in range(count):
            t = (i + 0.3 * jitter(i, row + 40)) / (count - 0.7)
            x = (1 - t) ** 2 * a[0] + 2 * t * (1 - t) * c[0] + t * t * b[0]
            y = (1 - t) ** 2 * a[1] + 2 * t * (1 - t) * c[1] + t * t * b[1]
            line.append((x, y))
            clumps += fur_clump((x, y), -76 + 70 * t ** 0.8 + sway, 7.4 + 3.4 * jitter(i, row + 9), 2.5, curl=14)
        # Filled forward to the head as well, so no lock shows its root.
        ridge = [head(-1, -7.6), body(-23, -10.6), body(-17, -16.4 - hump), body(-10, -18.8 - hump)]
        art.fill(color, poly([*line, head(-2, 5), *(p for p in ridge if p[0] < a[0])]))
        art.fill(color, clumps)

    # The head, the same dark as the fur it grows out of: a big cat's, long and flat in the brow, square and deep in
    # the muzzle, on a bear's scale. The ears are a bear's, small and round.
    art.fill(GLAW_FAR, circle(face(-2.0, -8.6), 2.3))
    art.fill(GLAW_HEAD, circle(face(2.6, -8.2), 3.0))
    art.fill(GLAW_DARK, circle(face(2.2, -8.2), 1.6))
    # The jaws are well open on its yell. The lower fang closes in front of the upper one, as a cat's does.
    yell = 27 + 4 * math.sin(phase + 0.4)
    jaw_fr = Frame(face(-3.0, 1.6), 12 + 3.0 * math.sin(2 * phase - 0.5) + yell)

    def jaw(x, y):
        return jaw_fr(x * 1.16, y * 1.16)

    art.fill("#3E1614", poly([face(-11.6, 0.6), face(-2.0, 0.0), jaw(1.0, 1.6), jaw(-8.0, 1.4)]))
    art.fill("#8A4A44", shape(jaw, [("M", -1.0, 0.8), ("C", -3, -1.4, -5.4, -1.2, -6.4, 0.8), ("Z",)]))
    art.fill(BONE, path([("M", *jaw(-9.0, 1.0)), ("Q", *jaw(-9.0, -0.8), *jaw(-7.7, -2.0)), ("Q", *jaw(-7.5, -0.4), *jaw(-7.7, 1.0)), ("Z",)]))
    art.fill(GLAW_CHEEK, shape(jaw, [
        ("M", 3.4, -1.6), ("C", 0, 0.4, -4, 0.8, -9.0, 0.2), ("C", -10.2, 0.8, -10.0, 3.2, -8.2, 3.8), ("C", -4.4, 4.6, 0, 5.2, 5.0, 3.4), ("Z",),
    ]))
    art.fill(GLAW_PALE, shape(jaw, [("M", -5.0, 0.7), ("L", -9.0, 0.2), ("C", -10.2, 0.8, -10.0, 3.2, -8.2, 3.8), ("L", -5.4, 3.9), ("L", -6.2, 2.4), ("Z",)]))
    art.fill(BONE, path([("M", *face(-9.7, 0.8)), ("Q", *face(-9.5, 3.0), *face(-8.2, 4.7)), ("Q", *face(-8.0, 2.6), *face(-8.1, 0.8)), ("Z",)])
             + poly([face(-6.6, 0.8), face(-6.0, 2.3), face(-5.3, 0.6)]))
    art.fill(GLAW_HEAD, shape(face, [
        ("M", 9, -3), ("C", 7.4, -8.0, 2, -9.8, -2.4, -9.0), ("L", -6.6, -7.2), ("C", -7.8, -6.4, -8.6, -5.8, -9.8, -5.4), ("L", -12.8, -4.6),
        ("C", -13.8, -4.2, -13.8, -3.0, -13.4, -2.2), ("L", -13.0, 0.2), ("C", -12.8, 1.4, -11.8, 1.8, -10.6, 1.7), ("C", -8.0, 1.5, -5.4, 0.2, -3.0, 0.8),
        ("C", 2, 5.6, 9, 4, 9, -3), ("Z",),
    ]))
    # Heavy cheek fur, sweeping back from the hinge of the jaw into the neck.
    art.fill(GLAW_CHEEK, "".join(fur_clump(face(-1.0 + 0.8 * i, 3.2 - 2.1 * i), -34 - 13 * i + sway, 6.8 - 0.5 * i, 1.8) for i in range(4)))
    # The pale whisker pad, with the dark bridge of the nose running down over it.
    art.fill(GLAW_PALE, shape(face, [
        ("M", -12.6, -2.0), ("C", -11.2, -3.6, -8.8, -3.0, -7.8, -1.4), ("L", -6.4, -1.2), ("L", -7.2, -0.4), ("L", -5.8, 0.4), ("C", -7.6, 0.8, -9, 1.5, -10.6, 1.7),
        ("C", -11.8, 1.8, -12.8, 1.4, -13.0, 0.2), ("Z",),
    ]))
    art.fill(GLAW_DARK, shape(face, [("M", -13.9, -4.0), ("C", -13.2, -4.9, -11.8, -4.6, -11.0, -4.0), ("L", -12.4, -2.4), ("L", -13.4, -1.9), ("Z",)]))
    art.fill(GLAW_DARK, "".join(circle(face(x, y), 0.32) for x, y in ((-10.9, -1.3), (-9.6, -1.6), (-10.3, -0.2), (-8.9, -0.5))))
    # The eye, set forward and slanting to the nose, under a hard brow.
    art.fill(GLAW_DARK, shape(face, [("M", -9.2, -3.9), ("C", -7.8, -6.0, -5.6, -6.2, -4.0, -5.6), ("C", -5.0, -3.9, -6.8, -3.3, -9.2, -3.9), ("Z",)]))
    eyes(art, GLAW_EYE, [face(-6.6, -4.7)], 1.7, 0.95)
    art.fill(GLAW_DARK, shape(face, [("M", -6.6, -5.6), ("Q", -6.25, -4.7, -6.6, -3.8), ("Q", -6.95, -4.7, -6.6, -5.6), ("Z",)]))
    art.fill(GLAW_HEAD, shape(face, [("M", -9.2, -4.6), ("L", -7.4, -5.1), ("L", -3.8, -6.2), ("L", -2.6, -8.0), ("L", -7.0, -6.8), ("Z",)]))
    art.stroke(GLAW_MOON, "".join(
        path([("M", *face(-9.4 + 0.5 * i, -1.0 + 0.7 * i)), ("Q", *face(-6.4, 0.2 + 1.2 * i), *face(-3.6 + 0.3 * i, 1.4 + 1.9 * i))]) for i in range(3)), 0.28, 0.6)

    art.stroke(GLAW_MOON, "".join([
        shape(body, [("M", 1, -13.8), ("C", 5, -12.6, 9, -12.6, 13, -12.4), ("C", 18, -12.0, 22.4, -9.4, 24.4, -4.4)]),
        shape(face, [("M", -1.4, -8.5), ("C", -3.4, -8.1, -6.4, -6.8, -7.6, -6.0), ("C", -8.8, -5.2, -10.0, -4.8, -11.2, -4.5)]),
    ]), 0.7, 0.4)
    return art


# ---- Selbyville Swamp Monster ------------------------------------------------------------------------
# Delaware's Great Cypress Swamp. The old story, from the 1920s, is of a scream and something "large and heavy" that
# walked on two legs. In 1964 a local man played it in his aunt's raccoon coat and hat, a mask, and a club with a
# railroad spike through it. This is the old one, in the new one's clothes: big, stooped and shaggy, the coat too
# short in the sleeve, the mask not quite straight, and its own eyes behind the holes.

SELBY_COAT = "#6F675A"
SELBY_COAT_FAR = "#464037"
SELBY_BAND = "#3F382F"
SELBY_LIT = "#8E8573"
SELBY_HAIR = "#2A231C"
SELBY_HAIR_FAR = "#201A15"
SELBY_HAND = "#6B5F50"
SELBY_HAND_FAR = "#463E34"
SELBY_MASK = "#A9AD98"
SELBY_MASK_SHADE = "#7C8070"
SELBY_DARK = "#14100D"
SELBY_WOOD = "#7A5F43"
SELBY_WOOD_DARK = "#523E2B"
SELBY_IRON = "#4B4A4C"
SELBY_MOON = "#D5CDB6"
SELBY_EYE = "#F2C14A"
SELBY_CLAW = "#C9BFA8"


def ringed_tail(art, base, angle, length, sway=0.0, rings=8):
    """A raccoon's tail hanging from `base`: bushy, in dark and light rings, with a dark tip."""
    pts, a = [base], angle
    for i in range(rings):
        a += sway * (i + 1) / rings
        pts.append(ray(pts[-1], a, length / rings))
    for i in range(rings):
        r0 = 1.0 + 0.8 * math.sin(math.pi * min(1.0, (i + 0.8) / rings))
        r1 = 1.0 + 0.8 * math.sin(math.pi * min(1.0, (i + 1.6) / rings))
        art.fill(SELBY_BAND if i % 2 else SELBY_LIT, capsule(pts[i], pts[i + 1], r0, r1 if i < rings - 1 else 0.4))


def selbyville_swamp_monster(phase):
    thigh, shin = 19.5, 18.5
    stride, lift, duty = 21.0, 5.0, 0.62
    hip = (55.0, 58.0 - 0.8 * math.cos(2 * phase))

    def leg(ph):
        fx, up = foot_cycle(ph, stride, lift, duty)
        trail = max(0.0, -fx) / (stride / 2)
        foot = Frame((hip[0] - 2.0 - fx, GROUND - up), -24 * (up / lift) if up else 0.0)
        ankle = foot(1.5 + 0.8 * trail, -4.4)
        return reach(hip, ankle, thigh, shin, bend=-1), ankle, foot

    rock = 1.6 * math.sin(2 * phase)
    torso = Frame(hip, 20 + rock)
    head = Frame(torso(-13, -31), 6 + 2.5 * math.sin(2 * phase + 0.8))
    # The coat swings behind the stride, a beat late.
    sway = math.sin(phase - 0.7)
    art = Art()

    def leg_parts(l, color, skin, seed):
        knee, ankle, foot = l
        # Big bare feet: a round heel, a high instep, and separate toes, each with a blunt claw.
        art.fill(skin, shape(foot, [
            ("M", 4.8, -0.2), ("C", 6.4, -2.6, 5.0, -6.4, 2.0, -7.4), ("C", -1.8, -7.8, -5.6, -5.8, -9.4, -4.0), ("C", -10.6, -2.8, -9.6, -0.8, -7.6, -0.4), ("L", 0, 0), ("L", 3.0, 0), ("Z",),
        ]))
        # Seen a little from in front, so the toes step back from the big one to the small.
        for x, y, r in ((-10.4, -2.3, 1.75), (-8.3, -1.8, 1.55), (-6.2, -1.45, 1.4), (-4.2, -1.2, 1.25)):
            art.fill(SELBY_DARK, capsule(foot(x + 3.0, y - 0.5), foot(x, y), r + 0.35, r + 0.35), 0.75)
            art.fill(skin, capsule(foot(x + 3.4, y - 0.6), foot(x, y), r, r))
            art.fill(SELBY_CLAW, path([("M", *foot(x - r * 0.5, y - r * 0.75)), ("Q", *foot(x - r - 1.7, y - 0.5), *foot(x - r - 1.9, y + 1.5)),
                                       ("Q", *foot(x - r - 0.6, y + 0.9), *foot(x - r * 0.4, y + r * 0.6)), ("Z",)]))
        fur = ""
        for k in range(5):
            t = 0.02 + 0.15 * k
            x, y = knee[0] + (ankle[0] - knee[0]) * t, knee[1] + (ankle[1] - knee[1]) * t
            fur += fur_clump((x + 3.0, y - 0.6), -18 + 5 * sway, 5.6 + 2 * jitter(k, seed), 1.8) + fur_clump((x - 2.6, y), 6 + 5 * sway, 4.6 + 2 * jitter(k, seed + 1), 1.6)
        art.fill(color, capsule(hip, knee, 8.6, 6.0) + capsule(knee, ankle, 6.0, 3.6) + fur)

    def hand(at, angle, color):
        fingers = ""
        for d, ln in ((-20, 3.8), (-2, 4.6), (16, 4.4), (46, 3.0)):
            knuckle = ray(ray(at, angle + d, 1.2), angle + d, ln * 0.6)
            fingers += capsule(at, knuckle, 1.5, 1.15) + capsule(knuckle, ray(knuckle, angle + d + 26, ln * 0.7), 1.1, 0.7)
        art.fill(color, circle(at, 2.7) + fingers)

    # The far arm reaches ahead as it goes, feeling for the way.
    s = math.cos(phase)
    far_sh = torso(-5, -27)
    upper = 18 + 13 * s
    elbow = ray(far_sh, upper, 17)
    lower = upper + 16 + 8 * max(0.0, s)
    wrist = ray(elbow, lower, 16)
    hand(ray(wrist, lower, 2.4), lower + 4, SELBY_HAND_FAR)
    art.fill(SELBY_HAIR_FAR, capsule(elbow, wrist, 4.2, 2.9) + "".join(fur_clump(ray(ray(elbow, lower, 7 + 2.6 * k), lower - 90, 1.6), 0, 5.0, 1.4) for k in range(4)))
    cuff = ray(elbow, lower, 6.5)
    art.fill(SELBY_COAT_FAR, capsule(far_sh, elbow, 6.4, 5.4) + capsule(elbow, cuff, 5.4, 4.8)
             + "".join(fur_clump(ray(cuff, lower + 90, 3.4 - 2.2 * k), lower - 8, 3.6, 1.4) for k in range(4)))

    leg_parts(leg(phase + math.pi), SELBY_HAIR_FAR, SELBY_HAND_FAR, 3)
    leg_parts(leg(phase), SELBY_HAIR, SELBY_HAND, 5)

    # The coat: one heavy bell of fur from the hump of the shoulders to the knees.
    def hem(x, y):
        return hip[0] + x + 1.8 * sway, hip[1] + y

    front = [torso(-12, -24), torso(-13.5, -14), torso(-13, -4), hem(-13, 9), hem(-12.6, 19)]
    back = [hem(14.6, 18), hem(14.4, 6), torso(14.8, -10), torso(14.2, -23), torso(10.6, -35.5), torso(2.0, -41), torso(-6.6, -37)]
    art.fill(SELBY_COAT, spline([*front, hem(-5, 21), hem(5, 21.6), *back]))
    ragged = "".join(fur_clump(hem(-11.6 + 2.6 * i, 18.6), -6 + 8 * sway, 5.0 + 2.4 * jitter(i, 4), 2.0) for i in range(10))
    for i in range(9):
        t = i / 8
        j = t * 3.4
        k = min(3, int(j))
        p, q = back[1 + k], back[2 + k]
        ragged += fur_clump((p[0] + (q[0] - p[0]) * (j - k) - 1.0, p[1] + (q[1] - p[1]) * (j - k)), -26 - 26 * t + 4 * sway, 4.4 + 1.8 * jitter(i, 8), 1.8)
    art.fill(SELBY_COAT, ragged)
    # Its pelts are sewn in upright strips, each with a dark stripe down the middle, ragged at the edges.
    for n, (tx, ty, hx) in enumerate(((-7.4, -27, -8.6), (-0.6, -34, -1.6), (6.0, -33.5, 5.0), (11.0, -26, 10.8))):
        top, mid, low = torso(tx, ty), torso(tx * 1.05, -7), hem(hx, 13)
        c = (2 * mid[0] - (top[0] + low[0]) / 2, 2 * mid[1] - (top[1] + low[1]) / 2)
        line = [((1 - t) ** 2 * top[0] + 2 * t * (1 - t) * c[0] + t * t * low[0], (1 - t) ** 2 * top[1] + 2 * t * (1 - t) * c[1] + t * t * low[1])
                for t in (i / 15 for i in range(16))]
        stripe, lit = taper(line, 0.5, 1.5), ""
        for i, (x, y) in enumerate(line):
            a = -10 + 6 * i / 15 + 5 * sway * i / 15
            stripe += fur_clump((x + (0.7 if i % 2 else -0.7), y), a + (-7 if i % 2 else 7), 5.4 + 1.6 * jitter(i, n), 0.9, curl=4)
            if n < 3 and i % 3 == 1:
                lit += fur_clump((x + 3.3, y), a, 5.4 + 1.6 * jitter(i, n + 5), 0.55, curl=5)
        art.fill(SELBY_BAND, stripe, 0.8)
        art.fill(SELBY_LIT, lit, 0.55)
    for x, ln in ((-8.4, 11.5), (2.4, 10.5), (11.4, 12.0)):
        ringed_tail(art, hem(x, 18.5), 3 * sway, ln, sway=9 * sway)

    # The neck and the back of the head: its own black hair, coming out of the collar.
    art.fill(SELBY_HAIR, spline([torso(-4, -34), head(5.4, -6), head(1, -9), head(-4, -7), head(-4.6, 6), head(-1, 11), torso(-11, -20), torso(-3, -24)]))
    art.fill(SELBY_HAIR, "".join(fur_clump(head(-5.4 + 1.9 * i, 7.0 + 0.5 * i), 8 - 5 * i + 5 * sway, 6.6 + 2.6 * jitter(i, 2), 1.8) for i in range(6)))

    # The mask: gray-green rubber gone slack, with a heavy brow, a flat stub of a nose and a wide, sagging mouth. It has
    # slipped, and doesn't fit what's under it.
    mask = Frame(head(-0.6, 0.6), 7)
    art.fill(SELBY_MASK, shape(mask, [
        ("M", 1.6, -8.4), ("C", -2.6, -10.8, -8.0, -10.0, -9.6, -7.0), ("C", -10.4, -5.4, -9.8, -4.2, -8.8, -3.4), ("C", -9.4, -2.0, -10.6, -0.8, -10.8, 0.4),
        ("C", -10.8, 1.8, -9.8, 2.2, -9.0, 2.4), ("C", -10.0, 3.2, -10.6, 4.2, -10.4, 5.4), ("L", -9.4, 8.6), ("C", -10.0, 10.4, -9.0, 12.6, -6.6, 13.0),
        ("C", -3.0, 13.4, 0.8, 10.8, 2.0, 6.0), ("C", 3.2, 1.6, 3.2, -4.4, 1.6, -8.4), ("Z",),
    ]))
    art.fill(SELBY_MASK_SHADE, shape(mask, [
        ("M", 1.6, -8.4), ("C", 3.2, -4.4, 3.2, 1.6, 2.0, 6.0), ("C", 0.8, 10.8, -3.0, 13.4, -6.6, 13.0), ("C", -3.2, 11.8, -1.0, 8.4, -0.4, 4.0), ("C", 0.2, 0, 0.4, -4.6, 1.6, -8.4), ("Z",),
    ]), 0.75)
    # The slack mouth, with the dark behind it and a few bad teeth, and the hole its eye looks through.
    art.fill(SELBY_DARK, shape(mask, [("M", -10.5, 5.0), ("C", -7.6, 4.0, -4.4, 4.6, -1.8, 8.8), ("C", -4.6, 7.6, -7.0, 7.8, -9.4, 8.8), ("Z",)]))
    art.fill(SELBY_MASK, "".join(poly([mask(x - 0.7, y), mask(x, y + 1.5), mask(x + 0.7, y + 0.1)]) for x, y in ((-8.4, 4.4), (-5.6, 4.6))))
    art.fill(SELBY_DARK, shape(mask, [("M", -9.0, -3.6), ("C", -8.6, -6.6, -4.4, -7.4, -2.4, -4.4), ("C", -2.4, -1.2, -7.4, 0.2, -9.0, -3.6), ("Z",)]))
    art.fill(SELBY_DARK, circle(mask(-9.6, 0.9), 0.6))
    art.stroke(SELBY_MASK_SHADE, "".join([
        shape(mask, [("M", -9.0, -7.0), ("Q", -5.6, -9.2, -1.6, -6.6)]),
        shape(mask, [("M", -7.6, 1.6), ("C", -5.0, 1.4, -2.4, 3.4, -1.2, 7.0)]),
        shape(mask, [("M", -7.0, 0.4), ("Q", -3.4, 0.4, -0.8, 3.6)]),
        shape(mask, [("M", -8.4, 10.6), ("Q", -5.6, 11.4, -3.2, 9.8)]),
    ]), 0.6, 0.95)
    eyes(art, SELBY_EYE, [mask(-6.2 + 0.3 * math.sin(phase), -3.8)], 1.7, 0.75)

    # A raccoon hat, too small, with the tail down behind.
    ringed_tail(art, head(5.6, -11.0), -34 + 6 * sway, 17, sway=26 + 6 * sway)
    for x, y, c in ((-3.8, -15.0, SELBY_BAND), (3.0, -15.8, SELBY_COAT)):
        art.fill(c, shape(head, [("M", x - 2.2, y + 2.6), ("C", x - 2.8, y - 1.4, x - 1.0, y - 3.0, x + 0.4, y - 2.8), ("C", x + 2.0, y - 2.0, x + 2.6, y + 0.6, x + 2.2, y + 2.8), ("Z",)]))
    art.fill(SELBY_DARK, shape(head, [("M", 1.9, -14.4), ("C", 1.6, -16.4, 2.6, -17.6, 3.4, -17.4), ("C", 4.4, -16.8, 4.6, -15.4, 4.2, -14.0), ("Z",)]))
    cap = [("M", -9.0, -8.2), ("C", -9.6, -11.6, -6.0, -14.8, -0.6, -15.0), ("C", 4.4, -15.0, 7.6, -12.4, 7.4, -7.6), ("C", 3.0, -9.6, -4.2, -9.8, -9.0, -8.2), ("Z",)]
    art.fill(SELBY_COAT, shape(head, cap) + "".join(fur_clump(head(-7.4 + 1.7 * i, -9.6 - 0.35 * i + 0.055 * i * i), -34 - 3 * i, 4.4 + 1.6 * jitter(i, 6), 1.5) for i in range(9)))
    art.fill(SELBY_BAND, "".join(fur_clump(head(-6.4 + 2.5 * i, -14.0 + 0.9 * abs(i - 2)), -58, 4.4 + 1.2 * jitter(i, 16), 0.9, curl=6) for i in range(5)), 0.8)

    # The collar, turned up round its neck.
    art.fill(SELBY_BAND, "".join(fur_clump(torso(-12.5 + 2.3 * i, -23.5 - 9.5 * math.sin(math.pi * 0.5 * min(1.0, i / 5))), 22 - 13 * i + 4 * sway, 8.0 + 2 * jitter(i, 12), 2.6) for i in range(8)))

    # The near arm hangs straight down past the coat, and the club trails from its fist along the ground behind it: a
    # length of swamp cypress with a railroad spike up through the end. Nothing crosses the arm.
    near_sh = torso(4, -28)
    grip = (53.5 - 2.6 * s, 63.5 + 0.7 * math.cos(2 * phase))
    size = 38.0
    end = (grip[0] + math.sqrt(size ** 2 - (GROUND - 2.9 - grip[1]) ** 2), GROUND - 2.9)
    ux, uy = (end[0] - grip[0]) / size, (end[1] - grip[1]) / size

    def club(along, across):
        return grip[0] + ux * along - uy * across, grip[1] + uy * along + ux * across

    art.fill(SELBY_IRON, poly([club(size - 6.0, -1.0), club(size - 4.6, -9.4), club(size - 3.8, -1.0)]))
    art.fill(SELBY_WOOD, taper([club(-4.5, 0), club(size * 0.3, 0.3), club(size * 0.65, -0.3), club(size, 0)], 1.2, 2.9)
             + circle(club(size, 0), 2.85) + circle(club(-4.5, 0), 1.7))
    art.stroke(SELBY_WOOD_DARK, segment(club(10, 0.4), club(size - 1, 1.2), 0.1, 0.95) + segment(club(16, -0.5), club(size, -1.0), 0.1, 0.9), 0.5, 0.8)

    elbow = reach(near_sh, grip, 18.5, 17.5, 1)
    way = math.degrees(math.atan2(-(grip[0] - elbow[0]), grip[1] - elbow[1]))
    art.fill(SELBY_HAIR, capsule(elbow, grip, 4.6, 2.9) + "".join(
        fur_clump(ray(ray(elbow, way, 7 + 2.2 * k), way + side * 90, 1.4), way + side * 8, 5.0, 1.4) for k in range(4) for side in (-1, 1)))
    cuff = ray(elbow, way, 6.0)
    sleeve = capsule(near_sh, elbow, 7.0, 5.6) + capsule(elbow, cuff, 5.6, 5.0)
    sleeve += "".join(fur_clump((near_sh[0] + (elbow[0] - near_sh[0]) * t + 3.6, near_sh[1] + (elbow[1] - near_sh[1]) * t), -26 + 4 * sway, 5.2, 1.9) for t in (0.4, 0.65, 0.9, 1.1))
    # A dark edge round the sleeve, so it stands clear of the coat.
    art.stroke(SELBY_BAND, side_stroke(near_sh, elbow, 7.0, 0.25, 1.0, -1, inset=0.2) + side_stroke(near_sh, elbow, 7.0, 0.35, 1.0, 1, inset=0.2) + capsule(elbow, cuff, 5.6, 5.0), 1.1, 0.7)
    art.fill(SELBY_LIT, "".join(fur_clump(ray(cuff, way + 90, 4.4 - 2.2 * k), way - 4, 3.8, 1.6) for k in range(5)))
    art.fill(SELBY_COAT, sleeve)
    art.fill(SELBY_BAND, "".join(fur_clump((near_sh[0] + (cuff[0] - near_sh[0]) * t / 10 + (0.6 if t % 2 else -0.6), near_sh[1] + (cuff[1] - near_sh[1]) * t / 10), -8 + 12 * (t % 2), 5.0, 0.9, curl=4) for t in range(10)), 0.8)
    # The fist, its fingers closed round the handle.
    art.fill(SELBY_HAND, capsule(ray(grip, way + 180, 2.0), grip, 2.6, 3.0) + "".join(capsule(club(-2.6 + 1.7 * k, -2.2), club(-2.4 + 1.7 * k, 2.5), 1.05, 1.0) for k in range(4)))
    art.stroke(SELBY_DARK, "".join(segment(club(-1.75 + 1.7 * k, -1.6), club(-1.55 + 1.7 * k, 2.4), 0, 1) for k in range(3)), 0.35, 0.5)

    art.stroke(SELBY_MOON, "".join([
        shape(head, [("M", -5.4, -11.8), ("C", -4.2, -13.4, -1.8, -13.9, 0.4, -13.8)]),
    ]), 0.7, 0.5)
    return art


# ---- Enfield Monster ---------------------------------------------------------------------------------
# Enfield, Illinois, April 1973: "three legs on it, a short body, two little short arms, and two pink eyes as big as
# flashlights", four and a half feet tall, grayish, and "almost like a human body". It went off in great jumps. The
# man who saw it had kept a kangaroo and said it wasn't one, so: no snout, no long ears and no tail. The third leg
# is a leg, under the back of it, and its knee bends the other way.

ENF_SKIN = "#8B8D8A"
ENF_MID = "#6F726F"
ENF_FAR = "#585B5A"
ENF_FOLD = "#5F625F"
ENF_PALE = "#A9AAA3"
ENF_DARK = "#2B2C2D"
ENF_CLAW = "#3A3B3C"
ENF_MOON = "#D9DDD6"
ENF_SOCKET = "#454746"
ENF_TOOTH = "#D8D3C2"
ENF_EYE = "#FF7F9E"
ENF_EYE_HOT = "#FFD0DB"

ENF_HOP = 64.0  # The ground it covers in one hop, in units.


def enfield_monster(phase):
    t = (phase / (2 * math.pi)) % 1.0
    # Low and gathered at a quarter of the way through, at the top of its jump at three quarters.
    rise = math.sin(2 * math.pi * (t - 0.52))
    pelvis = (54.0, 61.0 - 9.0 * rise)
    # It leans into the push-off and rocks back to land.
    torso = Frame(pelvis, 9 + 9 * math.sin(2 * math.pi * (t - 0.24)))
    head_nod = 1.5 * math.sin(2 * math.pi * (t - 0.4))

    def leg(hip, land, down, up, upper, lower, bend, height):
        """One leg: the foot lands at x `land` when t is `down`, rides back with the ground until `up`, then swings through."""
        u = (t - down) % 1.0
        held = (up - down) % 1.0
        if u <= held:
            x, lift = land + ENF_HOP * u, 0.0
        else:
            v = (u - held) / (1 - held)
            off = land + ENF_HOP * held
            x, lift = off + (land - off) * smooth(0, 1, v), height * math.sin(math.pi * v) ** 0.8
        foot = (pelvis[0] + x, GROUND - lift)
        tilt = 0.0 if lift == 0 else 46 * math.sin(math.pi * ((u - held) / (1 - held))) * (1 if u < held + (1 - held) * 0.6 else 0.4)
        sole = Frame(foot, -tilt)
        ankle = sole(0.8, -4.0)
        d = math.hypot(ankle[0] - hip[0], ankle[1] - hip[1])
        far = upper + lower - 0.4
        if d > far:
            k = far / d
            ankle = (hip[0] + (ankle[0] - hip[0]) * k, hip[1] + (ankle[1] - hip[1]) * k)
            sole = Frame((ankle[0] - 0.8, ankle[1] + 4.0), -tilt)
        return hip, reach(hip, ankle, upper, lower, bend), ankle, sole

    near = leg(torso(-3.5, 1), -14.0, 0.0, 0.42, 17.5, 17.5, -1, 15.0)
    far_ = leg(torso(-6.5, 0), -20.0, 0.97, 0.38, 17.5, 17.5, -1, 16.0)
    third = leg(torso(7.0, 1), -1.0, 0.13, 0.55, 20.0, 19.5, 1, 13.0)
    art = Art()

    def draw_leg(l, color, thigh):
        hip, knee, ankle, sole = l
        # Lean, with the muscle high on the thigh and the calf, and a thin ankle.
        calf = (knee[0] + (ankle[0] - knee[0]) * 0.3, knee[1] + (ankle[1] - knee[1]) * 0.3)
        mid = (hip[0] + (knee[0] - hip[0]) * 0.4, hip[1] + (knee[1] - hip[1]) * 0.4)
        art.fill(color, capsule(hip, mid, thigh, thigh * 0.86) + capsule(mid, knee, thigh * 0.86, 3.5) + capsule(knee, calf, 3.5, 3.8) + capsule(calf, ankle, 3.8, 2.0))
        # A broad pad of a foot, like a dog's, but with six toes, seen a little from in front so they all show.
        art.fill(color, shape(sole, [("M", 2.6, -0.1), ("C", 6.6, -0.3, 5.6, -4.6, 1.6, -5.8), ("C", -2.6, -5.8, -6.6, -4.6, -9.6, -3.0), ("L", -3.0, -0.5), ("Z",)]))
        for i in range(6):
            # Spread apart, so there's a gap between each and the next.
            x, y = -10.4 + 2.4 * i, -1.9 + 0.16 * i
            art.fill(ENF_CLAW, poly([sole(x - 0.4, y - 0.5), sole(x - 1.9, y + 1.7), sole(x + 0.5, y + 0.8)]))
            art.fill(color, capsule(sole(x + 2.0, y - 1.5), sole(x, y), 1.0, 0.98))
            if i:
                art.stroke(ENF_DARK, segment(sole(x + 0.3, y - 1.9), sole(x - 0.9, y - 0.8), 0, 1), 0.5, 0.45)
        # The sinew down the thigh, and loose skin at the knee.
        way = math.degrees(math.atan2(-(ankle[0] - hip[0]), ankle[1] - hip[1]))
        fold = ENF_DARK if color == ENF_FAR else ENF_FOLD
        art.stroke(fold, segment(mid, knee, 0.0, 0.8) + "".join(
            segment(ray(ray(knee, way, d), way + 90, 2.0), ray(ray(knee, way, d + 0.9), way - 90, 1.6), 0, 1) for d in (-1.2, 1.0)), 0.55, 0.6)

    def arm(shoulder, swing, color):
        # Two little short arms, held out in front of the chest.
        elbow = ray(shoulder, 8 + swing, 7.4)
        wrist = ray(elbow, 84 + swing, 6.4)
        fingers = ""
        for d in (-40, -10, 20):
            k = ray(wrist, 70 + swing + d, 3.0)
            fingers += capsule(wrist, k, 0.85, 0.65) + capsule(k, ray(k, 30 + swing + d, 2.8), 0.62, 0.2)
        art.stroke(ENF_FOLD, capsule(shoulder, elbow, 2.1, 1.6) + capsule(elbow, wrist, 1.6, 1.1), 0.9, 0.7 if color == ENF_SKIN else 0.0)
        art.fill(color, capsule(shoulder, elbow, 2.1, 1.6) + capsule(elbow, wrist, 1.6, 1.1) + fingers)

    flap = 9 * math.sin(2 * math.pi * (t - 0.62))
    draw_leg(far_, ENF_FAR, 6.2)
    draw_leg(third, ENF_MID, 7.6)
    arm(torso(-8.6, -18.8), flap - 6, ENF_FAR)

    # One short, gaunt body, nearly a person's, with no neck to it: the head is slung forward, straight off the shoulders.
    def skin(x, y):
        return torso(x + (0.5 * head_nod if x < 2 and y < -21 else 0.0), y)

    knobs = ((6.2, -35.6), (9.4, -33.2), (12.0, -29.6), (13.6, -25.4), (14.4, -20.8), (14.5, -16.0), (14.2, -11.2), (13.6, -6.6))
    art.fill(ENF_SKIN, "".join(circle(torso(x - 0.75, y + 0.35), 1.2) for x, y in knobs))
    art.fill(ENF_SKIN, spline([
        skin(-8, 0), skin(-12.2, -6), skin(-11.0, -12.5), skin(-9.2, -18), skin(-12, -21.6), skin(-17.4, -23.6), skin(-19.6, -28), skin(-18.8, -33),
        skin(-14.4, -36.4), skin(-7, -38.0), skin(0.6, -37.4), skin(6, -35.0), skin(10.4, -31.4), skin(13.4, -24.6), skin(14.2, -15), skin(13, -5),
        skin(8.4, 4), skin(-1, 6), skin(-5, 4),
    ]))
    # Its ribs, the shoulder blade, the hollow under them, and folds of loose skin at the neck.
    art.fill(ENF_MID, spline([torso(-8.4, -8.0), torso(-3.0, -10.4), torso(4.6, -8.8), torso(9.0, -4.6), torso(3.6, -3.4), torso(-4.0, -4.6)]), 0.3)
    ribs = "".join(shape(torso, [("M", 10.6 - 0.3 * k, -21.4 + 3.4 * k), ("C", 5.6, -18.8 + 3.2 * k, -0.6, -17.2 + 2.8 * k, -6.4 + 0.7 * k, -17.4 + 2.5 * k)]) for k in range(4))
    art.stroke(ENF_FOLD, ribs, 0.75, 0.8)
    art.stroke(ENF_PALE, "".join(shape(torso, [("M", 9.4 - 0.3 * k, -22.4 + 3.4 * k), ("C", 5.0, -20.0 + 3.2 * k, -0.4, -18.4 + 2.8 * k, -5.4 + 0.7 * k, -18.6 + 2.5 * k)]) for k in range(4)), 0.55, 0.55)
    art.stroke(ENF_FOLD, "".join([
        shape(torso, [("M", 11.0, -29.0), ("C", 7.0, -30.0, 3.4, -28.0, 2.8, -23.6)]),
        shape(torso, [("M", -8.8, -20.6), ("C", -4.4, -20.6, 0.2, -23.0, 2.8, -27.0)]),
        shape(torso, [("M", -5.8, -22.4), ("C", -2.4, -23.0, 0.8, -25.6, 2.4, -29.4)]),
        shape(torso, [("M", -11.4, -4.6), ("C", -9.2, -2.6, -6.6, -2.0, -4.0, -2.8)]),
    ]) + "".join(segment(torso(x - 2.8, y + 1.3), torso(x - 0.9, y + 1.5), 0, 1) for x, y in knobs[1:]), 0.6, 0.7)
    blotch = ((1.0, -36.4, 2.0, 1.1), (5.2, -31.6, 1.4, 1.9), (9.4, -25.6, 1.3, 2.0), (6.6, 0.4, 1.9, 1.1))
    art.fill(ENF_MID, "".join(spline([torso(x + rx * math.cos(a) * (0.8 + 0.4 * jitter(k, x)), y + ry * math.sin(a)) for k, a in enumerate(i * math.pi / 3 for i in range(6))])
                              for x, y, rx, ry in blotch), 0.6)

    # The eyes: pink, blank and as big as flashlights, burning in deep sockets under heavy lids.
    for x, y, rx, ry in ((-16.6, -30.4, 2.1, 3.3), (-8.0, -31.0, 3.9, 3.9)):
        def oval(kx, ky, dy=0.0, x=x, y=y, rx=rx, ry=ry):
            return spline([skin(x + rx * kx * math.cos(a), y + dy + ry * ky * math.sin(a)) for a in (i * math.pi / 6 for i in range(12))])

        art.fill(ENF_SOCKET, oval(1.42, 1.36, 0.2), 0.7)
        art.fill(ENF_DARK, oval(1.13, 1.12))
        art.fill(ENF_EYE, oval(1.0, 1.0))
        art.fill(ENF_EYE_HOT, oval(0.5, 0.5, 0.3), 0.85)
        # The far lid stops at the edge of the face.
        edge = 1.4 if x > -12 else 1.05
        art.fill(ENF_SKIN, path([("M", *skin(x - rx * edge, y - ry * 0.45)), ("Q", *skin(x, y - ry * 0.95), *skin(x + rx * 1.4, y - ry * 0.55)),
                                 ("L", *skin(x + rx * 0.9, y - ry * 1.55)), ("L", *skin(x - rx * (edge - 0.65), y - ry * 1.4)), ("Z",)]))
        for spread in (1.6, 2.8, 4.0):
            art.fill(ENF_EYE, circle(skin(x, y + 0.3), rx + spread), 0.08)
    # Two slits for a nose, and a wide lipless mouth, hissing.
    art.stroke(ENF_DARK, shape(torso, [("M", -14.0, -28.6), ("L", -14.7, -27.0)]) + shape(torso, [("M", -12.2, -28.4), ("L", -12.2, -26.8)]), 0.6, 0.9)
    gape = 0.6 + 0.5 * math.sin(2 * math.pi * (t - 0.5))
    art.fill(ENF_DARK, shape(torso, [("M", -19.0, -25.6), ("C", -14.0, -25.6, -8.6, -24.8, -3.8, -22.4), ("C", -8.4, -23.4 + gape, -13.6, -23.8 + gape, -18.2, -24.4 + 0.6 * gape), ("Z",)]))
    art.fill(ENF_TOOTH, "".join(poly([torso(x - 0.28, y), torso(x + 0.05, y + 1.1), torso(x + 0.32, y)]) for x, y in (
        (-17.4, -25.5), (-16.0, -25.4), (-14.5, -25.4), (-13.0, -25.3), (-11.4, -25.1), (-9.8, -24.8), (-8.2, -24.4))))

    draw_leg(near, ENF_SKIN, 6.6)
    arm(torso(-4.4, -18.4), flap, ENF_SKIN)
    art.stroke(ENF_MOON, "".join([
        shape(torso, [("M", -14.0, -35.8), ("C", -10.6, -37.2, -5.0, -37.8, -0.6, -36.8)]),
        side_stroke(near[0], near[1], 5.4, 0.35, 0.8, 1),
    ]), 0.7, 0.55)
    return art


def tube(pts, radii, n=48):
    """The spine worked out finely, as (point, normal, radius); the normal points to the back."""
    out = []
    for k in range(n + 1):
        u = k / n * (len(pts) - 1)
        i = min(int(u), len(pts) - 2)
        v = u - i
        p0, p1, p2, p3 = pts[max(i - 1, 0)], pts[i], pts[i + 1], pts[min(i + 2, len(pts) - 1)]
        c = [0.5 * (2 * b + (c_ - a) * v + (2 * a - 5 * b + 4 * c_ - d) * v * v + (3 * b - a - 3 * c_ + d) * v ** 3)
             for a, b, c_, d in zip(p0, p1, p2, p3)]
        r = radii[i] + (radii[i + 1] - radii[i]) * smooth(0, 1, v)
        out.append((c, r))
    full = []
    for k, (c, r) in enumerate(out):
        a, b = out[max(k - 1, 0)][0], out[min(k + 1, n)][0]
        d = math.hypot(b[0] - a[0], b[1] - a[1]) or 1
        # Running from the head back, the back is on the left of the way it goes.
        full.append((c, ((b[1] - a[1]) / d, -(b[0] - a[0]) / d), r))
    return full


# ---- Sinkhole Sam ------------------------------------------------------------------------------------
# Inman, Kansas, 1952: "wormy", fifteen feet long and as big around as a tire. The next year witnesses gave it a fluted
# tail, a long fin on its back and a "non-snakelike" grin. So it's a fat worm, not one of the lake serpents: blunt at
# the front, the same thickness all along, and ringed. No report gives a color. The mud brown is ours.

SAM_SKIN = "#8A6E5E"
SAM_RING = "#5E493F"
SAM_BELLY = "#B3988A"
SAM_FIN = "#5B5A48"
SAM_FIN_RAY = "#3E3E33"
SAM_DARK = "#2E2523"
SAM_TOOTH = "#D9CFB8"
SAM_MOON = "#E0D3C6"


def sinkhole_sam(phase):
    art = Art()
    water = SERPENT_WATER
    floor = water + 1.0

    def at(t, k, off):
        (x, y), (nx, ny), r = t[k]
        return x + nx * r * off, y + ny * r * off

    def dip(p):
        return p[0], min(p[1], floor)

    def body(t, color):
        art.fill(color, poly([dip(at(t, k, 1)) for k in range(len(t))] + [dip(at(t, k, -1)) for k in reversed(range(len(t)))]))

    def fin(t, first, last, high):
        """The long fin down its back, in soft scallops with a ray to each."""
        top, rays = [], ""
        for k in range(first, last + 1):
            u = (k - first) / (last - first)
            h = high * math.sin(math.pi * u) ** 0.5 * (0.82 + 0.18 * abs(math.cos(math.pi * (k - first) / 4)))
            h += 0.5 * math.sin(phase * 2 - k * 0.35) * math.sin(math.pi * u)
            (x, y), (nx, ny), r = t[k]
            # It leans back a little, the way the water leaves it.
            px, py = x + nx * (r + h) - ny * h * 0.45, y + ny * (r + h) + nx * h * 0.45
            top.append(dip((px, py)))
            if (k - first) % 4 == 0 and 0 < u < 1 and y + ny * r < water - 0.5:
                rays += segment(at(t, k, 0.98), (x + (px - x) * 0.96, y + (py - y) * 0.96), 0, 1)
        art.fill(SAM_FIN, poly(top + [dip(at(t, k, 0.9)) for k in reversed(range(first, last + 1))]))
        art.stroke(SAM_FIN_RAY, rays, 0.55, 0.7)

    def rings(t, marks, color):
        d = ""
        for k in marks:
            line = [at(t, k, v) for v in (0.95, 0.6, 0.2, -0.2, -0.6, -0.92)]
            (dx, dy) = t[k][1]
            line = [(x + dy * 1.4 * (1 - v * v), py - dx * 1.4 * (1 - v * v)) for (x, py), v in zip(line, (0.95, 0.6, 0.2, -0.2, -0.6, -0.92))]
            line = [p for p in line if p[1] < water - 0.6]
            if len(line) > 1:
                d += spline(line, closed=False)
        art.stroke(color, d, 0.6, 0.55)

    # A slow roll runs back along it: the front lifts, then the middle, then the tail.
    lift = 1.6 * math.sin(phase)
    roll = 2.4 * math.sin(phase - 1.5)
    flick = math.sin(phase - 3.0)

    # The tail: up out of the water at the far end, and spread in a pleated, fluted fan.
    tail = tube([(73, 83), (78.5, 71.5), (82, 63 - flick), (83.4, 55.5 - 1.5 * flick)], [6.8, 5.8, 4.2, 2.6])
    root = Frame(tail[-1][0], 13 + 8 * flick)
    # Its sides carry on the line of the tail, and the end is gathered into seven rounded flutes.
    edge, pleats = [], ""
    for i in range(43):
        u = i / 42
        a = math.radians(-50 + 100 * u)
        long_ = (15.0 - 9.0 * (u - 0.5) ** 2) * (0.90 + 0.10 * abs(math.sin(math.pi * 7 * u)) ** 0.7)
        edge.append(root(math.sin(a) * long_, -math.cos(a) * long_))
        if i % 6 == 0 and 0 < i < 42:
            pleats += path([("M", *root(math.sin(a) * 1.5, 1.0)), ("Q", *root(math.sin(a) * 3.2, -6.0), *root(math.sin(a) * long_ * 0.95, -math.cos(a) * long_ * 0.95))])
    art.fill(SAM_FIN, path([("M", *root(-2.5, 3.0)), ("Q", *root(-3.0, -3.0), *edge[0])] + [("L", *p) for p in edge] + [("Q", *root(3.0, -3.0), *root(2.5, 3.0)), ("Z",)]))
    art.stroke(SAM_FIN_RAY, pleats, 0.6, 0.75)
    # The same brown as the rest of it: any darker and it looks like another animal.
    body(tail, SAM_SKIN)
    art.fill(SAM_SKIN, circle(tail[-1][0], 2.6))
    rings(tail, range(23, 47, 5), SAM_RING)

    # The middle of it, one big arch.
    mid = tube([(41, 84), (47, 71 - roll * 0.4), (58, 62.5 - roll), (69, 71 - roll * 0.4), (75, 84)], [8.0, 8.0, 8.0, 7.6, 7.0])
    fin(mid, 9, 39, 4.6)
    body(mid, SAM_SKIN)
    rings(mid, range(8, 42, 4), SAM_RING)
    art.stroke(SAM_MOON, "M" + "L".join(f"{f(x)},{f(y)}" for x, y in (at(mid, k, 0.84) for k in range(15, 25))), 0.8, 0.4)

    # The front, up out of the water in a thick bend, and the head no more than its blunt end.
    y = -lift
    front = tube([(12.8, 50.0 + y * 1.1), (18.5, 48.5 + y * 1.1), (28, 49.5 + y), (36.5, 58 + y * 0.8), (40.5, 72 + y * 0.3), (42, 86)],
                 [6.6, 8.6, 8.0, 8.0, 8.3, 8.4])
    fin(front, 13, 41, 5.0)
    body(front, SAM_SKIN)
    # The curve of the snout, closing off the end.
    (cx, cy), (nx, ny), r = front[0]
    art.fill(SAM_SKIN, poly([at(front, 2, 1)] + [
        (cx + r * (nx * math.cos(a) + ny * 0.8 * math.sin(a)), cy + r * (ny * math.cos(a) - nx * 0.8 * math.sin(a)))
        for a in (k * math.pi / 14 for k in range(15))] + [at(front, 2, -1)]))
    head = Frame((18.5, 48.5 + y * 1.1), 2.0 * math.sin(phase - 0.5))
    # The pale underside, down the inside of the bend.
    under = [k for k in range(13, 45) if at(front, k, -0.5)[1] < floor]
    art.fill(SAM_BELLY, poly([dip(at(front, k, -0.95 + 0.5 * smooth(13, 22, k))) for k in under] + [dip(at(front, k, -1)) for k in reversed(under)]), 0.55)
    rings(front, range(15, 42, 4), SAM_RING)
    # That grin: far too wide, turned up at the end, with flat little teeth. Nothing a snake could do.
    art.fill(SAM_DARK, shape(head, [("M", -10.6, 2.0), ("C", -7.0, 5.4, 0.6, 5.6, 4.2, -1.2), ("C", 1.6, 7.2, -7.2, 7.6, -10.2, 3.6), ("Z",)]))
    teeth = ""
    for i in range(8):
        u = 0.12 + 0.095 * i
        bx = (1 - u) ** 3 * -10.6 + 3 * (1 - u) ** 2 * u * -7.0 + 3 * (1 - u) * u * u * 0.6 + u ** 3 * 4.2
        by = (1 - u) ** 3 * 2.0 + 3 * (1 - u) ** 2 * u * 5.4 + 3 * (1 - u) * u * u * 5.6 + u ** 3 * -1.2
        teeth += poly([head(bx - 0.5, by - 0.1), head(bx + 0.45, by - 0.1), head(bx + 0.4, by + 0.95), head(bx - 0.4, by + 0.95)])
    art.fill(SAM_TOOTH, teeth, 0.9)
    art.stroke(SAM_RING, shape(head, [("M", 3.4, -2.8), ("Q", 5.8, -1.6, 5.2, 0.8)]) + shape(head, [("M", -9.6, -1.6), ("L", -8.8, -1.0)]), 0.7, 0.8)
    # One small round bead of an eye, with no lid.
    art.fill(SAM_DARK, circle(head(-3.0, -2.8), 1.35))
    eyes(art, "#D9C36A", [head(-3.0, -2.8)], 1.5, 0.6)
    art.stroke(SAM_MOON, "M" + "L".join(f"{f(px)},{f(py)}" for px, py in (at(front, k, 0.84) for k in range(3, 14))), 0.8, 0.45)

    wakes(art, phase, 41, 8.4, [(50, 68, 0, 0), (74, 84, 0, 0)])
    return art
# ---- Lake Mazaska Serpent ---------------------------------------------------------------------------
# Shieldsville, Minnesota, August 1886, from the St. Paul Daily Globe: thirty feet long, a head of "gigantic
# proportions", two "straight horns rising above its eyes", scales that shimmered "from yellow to blue to green", and
# a "royal flush of teeth". It "got up on its hind feet and walked out into the road", its tail over its shoulder
# "like a fan". So it's one long serpent from the jaws to the tail, stood up on two legs. The arms are ours.

MAZ_BASE = "#3E6A5C"
MAZ_FAR = "#2F4F48"
MAZ_BELLY = "#B8B48C"
MAZ_LINE = "#25403B"
MAZ_HORN = "#CFC4A4"
MAZ_HORN_FAR = "#A39A80"
MAZ_FAN = "#5C7F6B"
MAZ_MOUTH = "#4A2226"
MAZ_TOOTH = "#E6DFC8"
MAZ_CLAW = "#D2C8A8"
MAZ_MOON = "#DCE6D8"
# The shimmer: yellow, through green, to blue.
MAZ_SCALES = ("#B8A64C", "#8E9C52", "#5F8F5E", "#437F74", "#3C6E8A", "#46629A")


MAZ_STEP, MAZ_DUTY = 25.0, 0.58  # How far a planted foot rides back, and for how much of the cycle.


def lake_mazaska_serpent(phase):
    hip = (58.0, 61.6 - 0.7 * math.cos(2 * phase))
    sway = math.sin(phase)

    def step(ph):
        """One leg: a planted foot rides back with the ground, then comes up on its toes to push off."""
        fwd, lift = foot_cycle(ph, MAZ_STEP, 5.0, MAZ_DUTY)
        t = (ph / (2 * math.pi)) % 1.0
        heel = 30 * smooth(MAZ_DUTY * 0.6, MAZ_DUTY, t) * (1 - smooth(MAZ_DUTY + 0.06, 0.92, t))
        sole = Frame((hip[0] - 3.5 - fwd, GROUND - lift), heel)
        ankle = sole(5.2, -4.4)
        root = (hip[0], hip[1] + 1.0)
        return root, reach(root, ankle, 17.5, 16.5, -1), ankle, sole, (heel if lift == 0 else heel * 0.4)

    near_leg, far_leg = step(phase), step(phase + math.pi)
    rock = 1.6 * math.sin(2 * phase)
    torso = Frame(hip, rock)

    # The whole of it, from the back of the skull to the root of the fan. The tail lags the walk.
    spine = [(-24.5, -31.0), (-16.5, -32.5), (-9.5, -25.0), (-7.0, -12.5), (0.0, 0.0), (11.5, 5.5), (23.0, -0.5 + 0.6 * sway),
             (28.5 + 0.8 * sway, -14.0 + 0.8 * sway), (24.5 + 1.2 * sway, -29.0 + 0.8 * sway), (12.0 + 1.6 * sway, -35.0 + 0.8 * sway)]
    radii = [5.8, 5.2, 5.8, 7.4, 8.4, 6.6, 5.0, 4.0, 3.1, 2.2]
    pts = [torso(*p) for p in spine]
    n = 108
    tube = []
    for k in range(n + 1):
        u = k / n * (len(pts) - 1)
        i = min(int(u), len(pts) - 2)
        v = u - i
        p0, p1, p2, p3 = pts[max(i - 1, 0)], pts[i], pts[i + 1], pts[min(i + 2, len(pts) - 1)]
        c = tuple(0.5 * (2 * b + (c_ - a) * v + (2 * a - 5 * b + 4 * c_ - d) * v * v + (3 * b - a - 3 * c_ + d) * v ** 3)
                  for a, b, c_, d in zip(p0, p1, p2, p3))
        tube.append((c, radii[i] + (radii[i + 1] - radii[i]) * smooth(0, 1, v)))

    def at(k, off):
        """A point on the body: off is 1 at the edge of its back and -1 at the edge of its belly."""
        (x, y), r = tube[k]
        a, b = tube[max(k - 1, 0)][0], tube[min(k + 1, n)][0]
        d = math.hypot(b[0] - a[0], b[1] - a[1]) or 1
        return x + (b[1] - a[1]) / d * r * off, y - (b[0] - a[0]) / d * r * off

    art = Art()

    def limb_scales(p, q, r0, r1, rows, u0, u1, far=False):
        """The same shimmering scales down a limb from p to q, pointing along it."""
        d = math.hypot(q[0] - p[0], q[1] - p[1]) or 1
        ux, uy = (q[0] - p[0]) / d, (q[1] - p[1]) / d
        tiles = {c: "" for c in MAZ_SCALES}
        for i in range(rows):
            u = u0 + (u1 - u0) * i / rows
            r = r0 + (r1 - r0) * u if u >= 0 else math.sqrt(max(0.5, r0 * r0 - (d * u) ** 2))
            across = max(2, round(r / 1.6))
            for j in range(across + i % 2):
                off = (j - (across - 1 + i % 2) / 2) * 2 * r * 0.78 / across
                if abs(off) > r * 0.8:
                    continue
                x, y = p[0] + ux * d * u - uy * off, p[1] + uy * d * u + ux * off
                shade = 0.5 + 0.5 * math.sin(phase - i * 0.5 - u0 + off * 0.12 + 2.0)
                half, long_ = r * 0.62 / across, min(3.2, d * (u1 - u0) / rows * 1.25)
                tiles[MAZ_SCALES[min(5, int(shade * 6))]] += path([
                    ("M", x - uy * half, y + ux * half), ("Q", x - uy * half + ux * long_ * 0.6, y + ux * half + uy * long_ * 0.6, x + ux * long_, y + uy * long_),
                    ("Q", x + uy * half + ux * long_ * 0.6, y - ux * half + uy * long_ * 0.6, x + uy * half, y - ux * half), ("Z",)])
        for c, t in tiles.items():
            if t:
                art.fill(c, t, 0.35 if far else 0.85)

    def leg(l, color, line, far=False):
        h, k, a, sole, flat = l
        art.fill(color, capsule(h, k, 7.4, 4.6) + capsule(k, a, 4.6, 2.9) + circle(a, 2.9)
                 + shape(sole, [("M", 6.8, 0), ("C", 9.0, -1.0, 8.6, -4.6, 6.8, -6.0), ("L", 2.6, -5.4), ("C", 1.4, -4.2, 0.2, -3.4, -1.0, -2.6), ("L", -0.6, 0), ("Z",)]))
        # Three long toes, spread, with a claw to each. They stay flat on the ground as the heel comes up.
        toe = Frame(sole(-1.0, 0), 0 if flat == 0 else (0 if sole(0, 0)[1] >= GROUND - 0.01 else flat))
        for dx, dy in ((-1.4, -2.9), (0.6, -2.1), (2.6, -1.3)):
            q, tip = toe(dx, dy), toe(dx - 5.4, dy + 0.2)
            art.fill(line, capsule(q, tip, 1.55, 1.25), 0.6)
            art.fill(color, capsule(q, tip, 1.3, 1.0))
            art.fill(MAZ_CLAW, poly([toe(dx - 5.7, dy - 0.6), toe(dx - 8.3, dy + 1.1), toe(dx - 5.6, dy + 0.95)]))
        limb_scales(h, k, 7.0, 4.6, 7, -0.3, 0.95, far)
        limb_scales(k, a, 4.6, 2.9, 4, 0.12, 0.85, far)

    def arm(ph, color, line, root):
        # Little arms, hardly used, held bent in front of the chest.
        swing = 12 * math.sin(ph)
        elbow = ray(root, -6 + swing, 7.6)
        wrist = ray(elbow, 62 + swing, 6.6)
        art.fill(line, capsule(root, elbow, 3.1, 2.3) + capsule(elbow, wrist, 2.3, 1.7), 0.6)
        art.fill(color, capsule(root, elbow, 2.8, 2.0) + capsule(elbow, wrist, 2.0, 1.4))
        for d in (-26, 4, 34):
            tip = ray(wrist, 48 + swing + d, 3.6)
            art.fill(color, capsule(wrist, tip, 0.95, 0.6))
            art.fill(MAZ_CLAW, capsule(tip, ray(tip, 24 + swing + d, 1.5), 0.5, 0.12))

    arm(phase, MAZ_FAR, MAZ_LINE, torso(-14.5, -20.0))
    leg(far_leg, MAZ_FAR, MAZ_LINE, far=True)

    # The tail's end, spread open over the shoulder like a lady's fan.
    end = tube[n][0]
    fan = Frame(end, 34 + 6 * math.sin(phase - 1.0))
    ribs, rim = "", []
    for i in range(41):
        a = math.radians(-74 + 148 * i / 40)
        r = 15.0 * (0.94 + 0.06 * abs(math.cos(math.pi * i / 5)))
        rim.append(fan(math.sin(a) * r, -math.cos(a) * r))
        if i % 5 == 0:
            ribs += segment(fan(math.sin(a) * 1.0, -math.cos(a) * 1.0), fan(math.sin(a) * r, -math.cos(a) * r), 0, 1)
    art.fill(MAZ_FAN, poly([fan(-2.0, 2.6)] + rim + [fan(2.0, 2.6)]))
    band = [math.radians(-74 + 148 * i / 24) for i in range(25)]
    for k, r in enumerate((12.4, 9.2, 6.0)):
        art.stroke(MAZ_SCALES[int(3 + 2.5 * math.sin(phase - k * 1.1)) % 6], "M" + "L".join(
            f"{f(x)},{f(y)}" for x, y in (fan(math.sin(a) * r, -math.cos(a) * r) for a in band)), 1.6, 0.6)
    art.stroke(MAZ_LINE, ribs, 0.6, 0.8)

    # The body, in one piece.
    art.fill(MAZ_BASE, circle(end, 2.2))
    art.fill(MAZ_BASE, poly([at(k, 1) for k in range(n + 1)] + [at(k, -1) for k in reversed(range(n + 1))]))
    # The shimmer runs down it as it moves, each scale turning from yellow to green to blue.
    tiles = {c: "" for c in MAZ_SCALES}
    for row, k in enumerate(range(3, n - 3, 2)):
        r = tube[k][1]
        rows = max(2, round(1.5 * r / 2.3))
        for j in range(rows):
            off = -0.42 + 1.36 * (j + (0.5 if row % 2 else 0.0)) / rows
            if off > 0.9:
                continue
            shade = 0.5 + 0.5 * math.sin(phase - k * 0.13 + off * 1.1)
            c = MAZ_SCALES[min(5, int(shade * 6))]
            half = 0.62 / rows
            p, q = at(k, off - half), at(k, off + half)
            tip = at(min(n, k + 3), off)
            tiles[c] += path([("M", *p), ("Q", *at(min(n, k + 2), off - half), *tip), ("Q", *at(min(n, k + 2), off + half), *q), ("Z",)])
    for c, d in tiles.items():
        if d:
            art.fill(c, d, 0.85)
    # Broad pale plates down the front of it.
    ks = range(4, 88)
    art.fill(MAZ_BELLY, poly([at(k, -0.98) for k in ks] + [at(k, -0.98 + 0.56 * smooth(4, 14, k) * (1 - smooth(52, 87, k))) for k in reversed(ks)]))
    art.stroke(MAZ_LINE, "".join(segment(at(k, -0.95), at(k + 1, -0.44), 0, 1) for k in range(14, 60, 4)), 0.5, 0.6)
    art.stroke(MAZ_MOON, "M" + "L".join(f"{f(x)},{f(y)}" for x, y in (at(k, 0.86) for k in range(6, 34))), 0.7, 0.45)

    # The head: far too big for it.
    head = Frame(torso(-24.0, -32.0), -4 + 2.5 * math.sin(2 * phase + 0.7))
    jaw = Frame(head(-1.0, 1.6), -4 + 2.5 * math.sin(2 * phase + 0.7) + 13 + 3 * math.sin(phase))
    art.fill(MAZ_HORN_FAR, poly([head(-7.6, -6.6), head(-6.4, -22.0), head(-4.4, -7.2)]))
    art.fill(MAZ_MOUTH, poly([head(-1, -1), head(-18.5, 1.6), jaw(-16.5, 1.4), jaw(-1, 3.0)]))
    art.fill(MAZ_BASE, shape(jaw, [("M", 3.0, -1.0), ("C", -4, 1.4, -10, 1.4, -16.6, 0.6), ("C", -18.6, 1.6, -18.0, 4.0, -15.6, 4.4),
                                   ("C", -9, 6.6, -2, 7.0, 4.0, 5.0), ("C", 6.6, 3.0, 6.0, -1.0, 3.0, -1.0), ("Z",)]))
    art.fill(MAZ_TOOTH, "".join(poly([jaw(x - 0.75, 1.0), jaw(x, -2.0 - 0.5 * (i % 2)), jaw(x + 0.75, 1.0)])
                                for i, x in enumerate((-15.8, -13.8, -11.8, -9.8, -7.8, -5.8))))
    art.fill(MAZ_BASE, shape(head, [("M", 5.4, 3.0), ("C", 6.4, -4.0, 3.4, -8.4, -2.0, -8.6), ("C", -5.6, -8.8, -8.0, -7.4, -9.6, -5.4),
                                    ("C", -12.6, -4.8, -15.6, -4.8, -18.2, -4.6), ("C", -21.4, -4.2, -21.8, -0.4, -19.6, 1.4),
                                    ("C", -14, 2.6, -8, 1.4, -2.0, 3.0), ("C", 0.0, 5.2, 3.6, 5.8, 5.4, 3.0), ("Z",)]))
    art.fill(MAZ_TOOTH, "".join(poly([head(x - 0.85, 1.0), head(x, 4.2 + 0.7 * (i % 2)), head(x + 0.85, 1.0)])
                                for i, x in enumerate((-18.6, -16.6, -14.6, -12.6, -10.6, -8.6, -6.6))))
    # Scales on the crown and cheek, catching the same light.
    for i, (x, y) in enumerate(((2.6, -4.6), (3.4, -1.4), (0.6, -2.4), (1.4, 1.2), (-1.6, 0.4), (0.0, -6.2), (-12.4, -3.0), (-14.8, -2.8), (-10.6, -1.4))):
        c = MAZ_SCALES[min(5, int((0.5 + 0.5 * math.sin(phase + 0.6 + i * 0.5)) * 6))]
        art.fill(c, shape(head, [("M", x - 1.2, y - 0.9), ("Q", x + 2.2, y, x - 1.2, y + 0.9), ("Q", x - 0.4, y, x - 1.2, y - 0.9), ("Z",)]), 0.85)
    art.stroke(MAZ_LINE, shape(head, [("M", -19.4, 1.2), ("C", -14, 2.4, -8, 1.2, -2.2, 2.8)]) + shape(head, [("M", -19.4, -2.6), ("L", -18.4, -2.2)]), 0.6, 0.8)
    # Two straight horns, right above the eyes.
    art.fill(MAZ_HORN, poly([head(-6.2, -6.6), head(-2.4, -23.0), head(-1.6, -7.4)]))
    art.stroke(MAZ_LINE, "".join(segment(head(-5.6 + 0.55 * i, -9.4 - 2.6 * i), head(-1.8 - 0.05 * i, -9.8 - 2.6 * i), 0, 1) for i in range(4)), 0.45, 0.45)
    art.fill(MAZ_LINE, circle(head(-5.4, -4.4), 2.0))
    eyes(art, "#F0D45A", [head(-5.6, -4.3)], 2.4, 1.2)
    art.stroke(MAZ_LINE, shape(head, [("M", -8.4, -6.2), ("Q", -5.4, -7.6, -2.6, -5.6)]), 1.0, 0.9)
    art.stroke(MAZ_MOON, shape(head, [("M", -18.6, -4.4), ("C", -15.6, -4.6, -12.6, -4.6, -9.8, -5.2)]), 0.7, 0.5)

    leg(near_leg, MAZ_BASE, MAZ_LINE)
    root = torso(-9.5, -18.5)
    arm(phase + math.pi, MAZ_BASE, MAZ_LINE, root)
    limb_scales(root, ray(root, -6 + 12 * math.sin(phase + math.pi), 7.6), 2.8, 2.0, 4, 0.0, 0.95)
    return art
# ---- Momo ----------------------------------------------------------------------------------------
# The Missouri Monster of Louisiana, Missouri, 1972: seven feet tall and nothing but hair. A head like a
# pumpkin sits straight on its shoulders with no neck, and the black hair falls from the crown over the
# whole face, so there are no eyes to see. It has three fingers on each hand and three toes on each foot.

MOMO = "#262329"
MOMO_FAR = "#17151A"
MOMO_SHADE = "#141216"
MOMO_STRAND = "#454049"
MOMO_SHINE = "#77717F"
MOMO_SKIN = "#5B5153"
MOMO_SKIN_FAR = "#3A3437"
MOMO_NAIL = "#8C8080"
MOMO_HAZE = "#B9C08A"


def hair_fall(top, hem, clumps, seed, drift=0.0, notch=5.0, rough=6.0):
    """
    One long curtain of hair. `top` and `hem` turn 0..1 (front to back) into a point: where the hair is rooted and
    where it ends. The ends gather into uneven, soft-pointed clumps, and `drift` swings them.
    Returns (fill, partings, strands): the curtain, the dark gaps between locks, and the light on single hairs.
    """
    edges = [0.0] + [(i + 0.8 * (jitter(i, seed) - 0.5)) / clumps for i in range(1, clumps)] + [1.0]

    def at(u, t):
        # A point `t` of the way down the hair rooted at `u`. It swings more the further down it is.
        p, q = top(u), hem(u)
        wave = 0.5 * math.sin(t * 5 + u * 23 + seed)
        return p[0] + (q[0] - p[0]) * t ** 1.25 + drift * t * t + wave, p[1] + (q[1] - p[1]) * t

    outline = [top(i / 40) for i in range(41)] + [at(1.0, t) for t in (0.25, 0.5, 0.75)]
    cmds = [("M", *outline[0])] + [("L", *p) for p in outline[1:]]
    for i in reversed(range(clumps)):
        a, b = edges[i], edges[i + 1]
        x, y = at((a + b) / 2, 1.0)
        tip = (x + drift * 0.5 * jitter(i, seed + 2), y + rough * (jitter(i, seed + 4) - 0.5))
        right, left = at(b, 1.0), at(a, 1.0)
        if i == clumps - 1:
            cmds.append(("L", right[0], right[1] - notch))
        cmds.append(("Q", right[0] * 0.7 + tip[0] * 0.3, tip[1] - 1.2, *tip))
        cut = notch * (0.7 + 0.6 * jitter(i, seed + 6))
        cmds.append(("Q", left[0] * 0.75 + tip[0] * 0.25, tip[1] - 2.0, left[0], left[1] - cut))
    cmds += [("L", *at(0.0, t)) for t in (0.7, 0.45, 0.2)] + [("Z",)]

    def lock(u, t0, t1, half):
        side = [(t0 + (t1 - t0) * k / 8, half * math.sin(math.pi * (k / 8) ** 1.6)) for k in range(9)]
        pts = [at(u, t) for t, _ in side]
        return poly([(p[0] - w, p[1]) for p, (_, w) in zip(pts, side)]
                    + [(p[0] + w, p[1]) for p, (_, w) in reversed(list(zip(pts, side)))])

    partings, strands = "", ""
    for i, u in enumerate(edges[1:-1]):
        partings += lock(u, 0.12 + 0.4 * jitter(i, seed + 8), 0.97, 0.42)
    for i in range(clumps * 3):
        u = (i + 0.2 + 0.6 * jitter(i, seed + 9)) / (clumps * 3)
        t0 = 0.05 + 0.6 * jitter(i, seed + 10)
        strands += lock(u, t0, min(0.93, t0 + 0.25 + 0.3 * jitter(i, seed + 11)), 0.24)
    return path(cmds), partings, strands


def momo(phase):
    thigh, shin = 16.5, 15.5
    near_leg = biped_leg((0, 0), phase, thigh, shin, 21, 12, 40, lean=5)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 21, 12, 40, lean=5)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 4.4, 4.6, 4.4)
    hip = (55.0, GROUND - lowest(feet[0] + feet[1]))
    sway = math.sin(phase - 0.6)
    bob = math.sin(2 * phase - 0.8)

    def place(p):
        return p[0] + hip[0], p[1] + hip[1]

    torso = Frame(hip, 5 + 1.2 * math.sin(2 * phase))
    shoulder = torso(-1.0, -29)
    head = Frame(torso(-6.0, -38.0), 2 * math.sin(2 * phase + 0.7) + 1)
    art = Art()

    def leg(l, foot, color, skin):
        _, knee, sa, ankle, roll = l
        h, k, a = place((0, 0)), place(knee), place(ankle)
        # Three thick toes with no claws.
        shank = bare_foot(art, a, sa, roll, place(foot[2]), skin, MOMO_SHADE, MOMO_NAIL if skin == MOMO_SKIN else MOMO_SKIN,
                          ((-5.2, -3.5, 1.35), (-4.2, -2.55, 1.55), (-2.7, -1.75, 1.8)))
        # The hair of the leg stops short of the foot and hangs over the ankle in ragged ends.
        cuff = shank(0, -5.5)
        hang = shape(shank, [
            ("M", -5.0, -9), ("Q", -5.3, -3, -4.3, -0.4), ("Q", -3.4, -1.4, -3.1, -3.0), ("Q", -2.8, -0.4, -1.7, 1.2),
            ("Q", -0.8, -0.6, -0.5, -2.6), ("Q", 0.1, -0.4, 1.2, 0.6), ("Q", 1.8, -0.8, 1.9, -2.8),
            ("Q", 2.6, -0.8, 4.0, 0.0), ("Q", 4.5, -1.8, 4.4, -3.4), ("Q", 4.9, -2.6, 5.7, -2.2), ("Q", 5.9, -5, 5.2, -9), ("Z",),
        ])
        art.fill(color, capsule(h, k, 8.6, 6.6) + capsule(k, cuff, 6.4, 5.0) + hang)
        ends = ((-3.1, -3.4, -2.4, -9), (-0.5, -3.0, -0.2, -10), (1.9, -3.2, 2.0, -9))
        art.fill(MOMO_SHADE, "".join(poly([shank(x - 0.35, y), shank(u, v), shank(x + 0.35, y)]) for x, y, u, v in ends), 0.8)
        for x, y in ((-4.0, -2.6), (-1.7, -1.2), (0.9, -1.4), (3.5, -2.0)):
            art.stroke(MOMO_STRAND, shape(shank, [("M", x, y), ("Q", x - 0.3, y - 2.5, x + 0.1, y - 4.6)]), 0.4, 0.7)
        f1, s1 = locks(k, cuff, 4, 6.5, side=1, width=2.8, t0=0.05, t1=0.7, sway=sway, seed=3, out=0.25, inset=3.4)
        f2, s2 = locks(k, cuff, 3, 5.0, side=-1, width=2.4, t0=0.2, t1=0.6, sway=sway, seed=5, out=0.1, inset=3.0)
        art.fill(color, f1 + f2)
        art.stroke(MOMO_STRAND, s1 + s2, 0.4, 0.5)

    def arm(ph, color, skin):
        upper = 3 - 19 * math.sin(ph)
        elbow = ray(shoulder, upper, 20)
        lower = upper + 9 + 7 * max(0.0, -math.sin(ph))
        wrist = ray(elbow, lower, 19)
        hand = Frame(wrist, lower)
        # Three long, blunt fingers.
        for x, turn, ln in ((-1.9, 10, 5.4), (0.1, 0, 6.2), (2.0, -10, 5.2)):
            root = hand(x, 2.0)
            tip = ray(root, lower + turn, ln)
            art.fill(MOMO_SHADE, capsule(root, tip, 1.45, 1.15), 0.7)
            art.fill(skin, capsule(root, tip, 1.2, 0.9))
        art.fill(skin, capsule(wrist, hand(0, 2.2), 2.4, 2.7))
        limb = capsule(shoulder, elbow, 7.2, 5.2) + capsule(elbow, wrist, 5.2, 3.2)

        # Hair as long as its forearm hanging off the whole length of the arm.
        def root(u):
            a, b, t = (wrist, elbow, u * 2) if u < 0.5 else (elbow, shoulder, u * 2 - 1)
            return a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t

        def ends(u):
            x, y = root(u)
            return x + 1.5 + 5.0 * u, y + 2.0 + 14.0 * math.sin(math.pi * min(1.0, u * 1.15)) ** 0.8

        fill, partings, strands = hair_fall(root, ends, 6, 13, drift=1.2 * sway, notch=3.6, rough=3.5)
        if color == MOMO:
            art.stroke(MOMO_SHADE, limb + fill, 0.8, 0.75)
        art.fill(color, limb + fill)
        art.fill(MOMO_SHADE, partings, 0.8)
        art.fill(MOMO_STRAND, strands, 0.7)

    arm(phase, MOMO_FAR, MOMO_SKIN_FAR)
    leg(far_leg, feet[1], MOMO_FAR, MOMO_SKIN_FAR)
    leg(near_leg, feet[0], MOMO, MOMO_SKIN)

    # The body, one great sack of hair from the shoulders to the knees, in one long fall.
    def back(u):
        a = math.pi * (1 - u)
        return torso(0.5 + 17.5 * math.cos(a), -21 - 17.5 * math.sin(a) ** 0.7)

    def skirt(u):
        return torso(1.5 + 31 * (u - 0.5), 15 - 2 * u + 0.8 * bob)

    def layer(top, hem, clumps, seed, swing, notch, rough, line=0.0):
        fill, partings, strands = hair_fall(top, hem, clumps, seed, drift=swing * sway, notch=notch, rough=rough)
        if line:
            art.stroke(MOMO_SHADE, fill, 0.9, line)
        art.fill(MOMO, fill)
        art.fill(MOMO_SHADE, partings, 0.95)
        art.fill(MOMO_STRAND, strands, 0.75)

    layer(back, skirt, 9, 21, 1.6, 7.0, 6.0)

    arm(phase + math.pi, MOMO, MOMO_SKIN)

    # The head: wide, squat and lobed like a pumpkin. The hair parts at the crown and falls all round it.
    def dome(u):
        a = math.pi * (1 - u)
        lobe = 1 + 0.045 * abs(math.sin(a * 3.5))
        return head(14.6 * lobe * math.cos(a), 1.5 - 13.2 * lobe * math.sin(a) ** 0.62)

    def fringe_end(u):
        return head(0.5 + 26.5 * (u - 0.5), 20.5 - 9.5 * u + 0.7 * bob)

    layer(dome, fringe_end, 8, 43, 0.9, 6.5, 6.0, line=0.85)
    ribs = ""
    for n in range(1, 7):
        x = 14.6 * math.cos(math.pi * (1 - n / 7))
        # A groove from the crown down over the bulge of the head, tapering out among the hair below.
        line = []
        for k in range(13):
            t, s = k / 12, 1 - k / 12
            line.append((s**3 * x * 0.1 + 3 * s * s * t * x * 0.75 + 3 * s * t * t * x * 1.1 + t**3 * x * 0.98 + 0.2,
                         -11.7 * s**3 - 37.2 * s * s * t - 15 * s * t * t + 9 * t**3, 0.6 * (1 - t) ** 0.7))
        ribs += poly([head(a - w, b) for a, b, w in line] + [head(a + w, b) for a, b, w in reversed(line)])
    art.fill(MOMO_SHADE, ribs, 0.95)
    art.stroke(MOMO_SHINE, "".join([
        path([("M", *head(-2.6, -12.2)), ("C", *head(-6.4, -12.4), *head(-9.6, -10), *head(-10.4, -5.5))]),
        path([("M", *head(-11.2, -8.6)), ("C", *head(-13.6, -6.6), *head(-14.6, -3), *head(-14.2, 1.5))]),
        path([("M", *head(3.0, -12.2)), ("C", *head(5.4, -11.8), *head(6.8, -9), *head(7.2, -5.5))]),
        path([("M", *torso(9, -36.6)), ("Q", *torso(15.4, -33), *torso(17.4, -24))]),
    ]), 0.75, 0.5)

    # The stench coming off it.
    haze = ""
    for i, (x, y) in enumerate(((19, -34), (22, -21), (11, -43))):
        b = torso(x, y)
        d = 1.6 * math.sin(phase + i * 2.1)
        haze += path([("M", *b), ("C", b[0] + 3 + d, b[1] - 3, b[0] - 2 + d, b[1] - 6, b[0] + 1.5 + d, b[1] - 9)])
    art.stroke(MOMO_HAZE, haze, 0.9, 0.3)
    return art
# ---- Chatawa Monster -----------------------------------------------------------------------------
# The ape that got loose when a circus train left the rails in the Tangipahoa swamps, Mississippi. Heavy in the
# chest, with a crest on its skull, fangs, clawed fingers and arms that hang nearly to the ground. It never got
# out of its costume: a broken iron collar with the end of its chain, and the rags of a bandsman's vest.

CHAT = "#4A443F"
CHAT_FAR = "#2F2B29"
CHAT_LINE = "#1B1817"
CHAT_STRAND = "#6E665E"
CHAT_SILVER = "#A39C92"
CHAT_SKIN = "#3A3331"
CHAT_SKIN_FAR = "#292424"
CHAT_TOE = "#231E1D"
CHAT_LIP = "#6B5E59"
CHAT_MOUTH = "#5B2023"
CHAT_TOOTH = "#E3DAC2"
CHAT_CLAW = "#B7A98C"
CHAT_VEST = "#8E3430"
CHAT_VEST_DARK = "#5E2223"
CHAT_BRAID = "#C2A04E"
CHAT_IRON = "#7C8288"


def chatawa_monster(phase):
    thigh, shin = 15.0, 13.5
    near_leg = biped_leg((0, 0), phase, thigh, shin, 21, 20, 40, lean=9)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 21, 20, 40, lean=9)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 4.4, 4.6, 4.4)
    hip = (57.0, GROUND - lowest(feet[0] + feet[1]))
    sway = math.sin(phase - 0.6)
    rock = 1.8 * math.sin(2 * phase)

    def place(p):
        return p[0] + hip[0], p[1] + hip[1]

    torso = Frame(hip, 19 + rock)
    shoulder = torso(-2.5, -31)
    head = Frame(torso(-8.5, -42), 1.5 * math.sin(2 * phase + 0.7) - 2)
    art = Art()

    def leg(l, foot, color, skin):
        _, knee, sa, ankle, roll = l
        h, k, a = place((0, 0)), place(knee), place(ankle)
        shank = bare_foot(art, a, sa, roll, place(foot[2]), skin, CHAT_TOE, CHAT_CLAW,
                          ((-5.7, -4.1, 0.95), (-5.5, -3.3, 1.0), (-5.0, -2.55, 1.05), (-4.2, -1.9, 1.15), (-2.8, -1.45, 1.45)),
                          claw=1.4, cleft=1.2)
        cuff = shank(0, -6.2)
        hang = shape(shank, [
            ("M", -4.6, -9), ("Q", -5.0, -3, -3.9, -1.2), ("Q", -3.0, -2, -2.6, -3.4), ("Q", -1.8, -1.0, -0.8, -0.4),
            ("Q", 0.2, -1.6, 0.6, -3.2), ("Q", 1.6, -1.2, 3.2, -1.0), ("Q", 3.8, -2.4, 3.9, -3.8), ("Q", 5.4, -3.4, 5.4, -9), ("Z",),
        ])
        f1, s1 = locks(h, k, 4, 6.0, side=1, width=2.2, t0=0.35, t1=0.95, sway=sway, seed=2, out=0.35, inset=4.6)
        f2, s2 = locks(k, cuff, 3, 5.0, side=1, width=2.2, t0=0.1, t1=0.8, sway=sway, seed=6, out=0.35, inset=3.2)
        art.fill(color, capsule(h, k, 9.0, 6.6) + capsule(k, cuff, 6.2, 4.3) + hang + f1 + f2)
        art.stroke(CHAT_STRAND, s1 + s2, 0.4, 0.5)
        tufts = ""
        for x, y in ((-3.4, -4.4), (-1.0, -3.6), (1.6, -4.0), (-2.4, -8.0), (0.6, -7.4)):
            tufts += shape(shank, [("M", x, y), ("Q", x - 0.5, y - 1.6, x - 0.2, y - 3.0)])
        art.stroke(CHAT_STRAND, tufts, 0.4, 0.5)

    def arm(ph, color, skin):
        upper = 8 - 19 * math.sin(ph)
        elbow = ray(shoulder, upper, 23)
        lower = upper + 6 + 9 * max(0.0, -math.sin(ph))
        wrist = ray(elbow, lower, 21)
        hand = Frame(wrist, -lower)
        # Four thick fingers half curled under, with claws, and the thumb held forward.
        for x, ln in ((2.6, 4.6), (1.0, 5.6), (-0.6, 5.8), (-2.2, 5.2)):
            bend, tip = hand(x - 0.3, 2.6 + ln * 0.62), hand(x + 0.9, 2.6 + ln)
            art.fill(CHAT_LINE, capsule(hand(x, 2.2), bend, 1.5, 1.4) + capsule(bend, tip, 1.4, 1.1), 0.9)
            art.fill(skin, capsule(hand(x, 2.2), bend, 1.2, 1.1) + capsule(bend, tip, 1.1, 0.8))
            art.fill(CHAT_CLAW, poly([hand(x + 0.1, 2.9 + ln), hand(x + 2.0, 4.6 + ln), hand(x + 1.7, 2.5 + ln)]))
        thumb = (hand(-2.4, 1.0), hand(-4.2, 3.8))
        art.fill(skin, capsule(wrist, hand(0, 2.6), 3.0, 3.2) + capsule(*thumb, 1.4, 1.0))
        art.fill(CHAT_CLAW, poly([hand(-4.9, 3.9), hand(-4.7, 6.2), hand(-3.6, 4.4)]))
        f1, s1 = locks(shoulder, elbow, 5, 6.5, side=1, width=2.3, t0=0.35, t1=0.98, sway=sway, seed=11, out=0.35, inset=3.6)
        f2, s2 = locks(elbow, wrist, 6, 7.5, side=1, width=2.1, t0=0.0, t1=0.82, sway=sway, seed=12, out=0.35, inset=2.4)
        f3, s3 = locks(elbow, wrist, 4, 4.5, side=-1, width=2.0, t0=0.3, t1=0.85, sway=sway, seed=13, out=0.15, inset=2.6)
        cuff = shape(hand, [("M", -3.9, -3), ("Q", -4.4, 0.6, -3.4, 2.0), ("Q", -2.4, 1.2, -2.0, 0.2), ("Q", -1.2, 2.0, 0, 2.8),
                               ("Q", 0.8, 1.4, 1.2, 0.4), ("Q", 2.2, 1.8, 3.4, 2.2), ("Q", 4.4, 0.4, 3.9, -3), ("Z",)])
        limb = cuff + capsule(shoulder, elbow, 8.0, 5.6) + capsule(elbow, hand(0, -2.4), 5.8, 3.9) + f1 + f2 + f3
        if color == CHAT:
            art.stroke(CHAT_LINE, limb, 0.8, 0.7)
        art.fill(color, limb)
        art.stroke(CHAT_STRAND, s1 + s2 + s3, 0.45, 0.6)

    arm(phase, CHAT_FAR, CHAT_SKIN_FAR)
    leg(far_leg, feet[1], CHAT_FAR, CHAT_SKIN_FAR)
    leg(near_leg, feet[0], CHAT, CHAT_SKIN)

    # Chest, belly, the hump of the shoulders, the neck and the crested skull, all one mass.
    body = shape(torso, [
        ("M", 8.5, 5), ("C", 13, -2, 14.5, -14, 14, -24), ("C", 13.6, -34, 8, -42, 0, -43),
        ("C", -6, -43, -11, -40, -13.5, -34), ("C", -17.5, -28, -17.5, -18, -14.5, -10), ("C", -12.5, -3, -9.5, 4, -4, 7),
        ("C", 1, 9, 6, 8.5, 8.5, 5), ("Z",),
    ])
    skull = shape(head, [
        ("M", 11, 6), ("C", 12, -2, 9, -11, 4, -15), ("C", 1.6, -16.8, -1.2, -16.2, -3.2, -13.8),
        ("C", -5.4, -11.4, -7.4, -9.6, -9.2, -8.8), ("C", -10.4, -8.0, -10.2, -6.6, -9.2, -5.8),
        ("C", -11.0, -4.8, -13.6, -3.4, -14.6, -1.6), ("C", -15.2, -0.2, -14.6, 0.8, -13.2, 1.0), ("L", -5, 2.2),
        ("L", -3, 8), ("Z",),
    ])
    jaw = Frame(head(-3.4, 1.4), 7 + 3 * math.sin(phase))
    chin = shape(jaw, [("M", 2.4, -1.6), ("L", -7.8, 1.2), ("C", -9.6, 1.4, -9.8, 3.6, -8.4, 5.0), ("C", -5.4, 7.2, 0, 7.4, 4.4, 5.6), ("Z",)])
    f1, s1 = locks(torso(9, -40), torso(13.6, -24), 5, 6.5, side=1, width=2.4, sway=sway, seed=21, out=0.5, inset=-1.4)
    f2, s2 = locks(torso(14, -10), torso(9, 5), 4, 6.5, side=1, width=2.4, sway=sway, seed=22, out=0.4, inset=-1.6)
    f3, s3 = locks(torso(-15, -14), torso(-3, 6.5), 5, 5.0, side=-1, width=2.4, sway=sway, seed=23, out=0.1, inset=-1.8)
    art.fill(CHAT_MOUTH, poly([head(-3, 0), head(-12.4, 0.4), jaw(-7.4, 2.0), jaw(1, 1)]))
    art.fill(CHAT, body + skull + chin + f1 + f2 + f3)
    art.stroke(CHAT_STRAND, s1 + s2 + s3, 0.45, 0.6)
    # Clumps of coarse fur over the belly and flank.
    marks = ""
    for i in range(16):
        x, y = -12 + 23 * jitter(i, 31), -7 + 11 * jitter(i, 32)
        if abs(x + 1) < 12 - max(0, y) * 0.8:
            marks += shape(torso, [("M", x, y - 1.6), ("Q", x - 0.8, y, x + 0.4, y + 1.8)])
    art.stroke(CHAT_STRAND, marks, 0.5, 0.55)

    # What's left of the vest: open in front, out at the seams, and hanging in rags at the hem.
    flap = 0.9 * sway
    art.fill(CHAT_VEST_DARK, shape(torso, [("M", -9, -39), ("C", -13, -33, -15.6, -25, -14.6, -17 + flap), ("L", -11.4, -20), ("L", -8, -36), ("Z",)]))
    vest = shape(torso, [
        ("M", 3, -43.4), ("C", 9.6, -41.6, 14.6, -34, 14.9, -24), ("C", 15.1, -18, 14.8, -13, 14.2, -9 + flap),
        ("L", 12.0, -12.6), ("L", 10.2, -6.4 + flap), ("L", 7.6, -11.4), ("L", 5.0, -7.6 + flap), ("L", 3.4, -10.8),
        ("L", 0.2, -5.4 + flap), ("L", -2.2, -10.4), ("L", -5.2, -7.8 + flap), ("C", -8.4, -16, -9.4, -26, -5.6, -40), ("Z",),
    ])
    art.fill(CHAT_VEST, vest)
    art.stroke(CHAT_VEST_DARK, shape(torso, [("M", 12.6, -30), ("Q", 11.6, -22, 12.2, -13.4)]) + shape(torso, [("M", 7.4, -16), ("L", 7.8, -12.4)]), 0.6, 0.9)
    braid = shape(torso, [("M", -6.2, -38), ("C", -9.4, -27, -8.4, -17, -5.6, -10 + flap)])
    for y, w in ((-19.5, 5.2), (-15.4, 4.6), (-11.8, 3.4)):
        x = -8.2 + 0.045 * (y + 24) ** 2 * 0.35
        braid += shape(torso, [("M", x, y), ("Q", x + w * 0.5, y + 1.0, x + w, y)])
        art.fill(CHAT_BRAID, circle(torso(x + w + 0.6, y), 0.85))
    art.stroke(CHAT_BRAID, braid, 0.75, 0.95)

    # The iron collar, too big round to come off over the skull, and the last links of its chain.
    p, c, q = torso(-14.4, -34.4), torso(-5.5, -30.5), head(11.6, 4.6)

    def ring(offset, a=0.0, b=1.0):
        pts = []
        for i in range(17):
            t = a + (b - a) * i / 16
            x = (1 - t) ** 2 * p[0] + 2 * t * (1 - t) * c[0] + t * t * q[0]
            y = (1 - t) ** 2 * p[1] + 2 * t * (1 - t) * c[1] + t * t * q[1]
            dx, dy = (1 - t) * (c[0] - p[0]) + t * (q[0] - c[0]), (1 - t) * (c[1] - p[1]) + t * (q[1] - c[1])
            n = math.hypot(dx, dy)
            pts.append((x - dy / n * offset, y + dx / n * offset))
        return pts

    art.fill(CHAT_LINE, poly(ring(-2.0) + ring(2.0)[::-1]))
    art.fill(CHAT_IRON, poly(ring(-1.5) + ring(1.5)[::-1]))
    art.fill("#A9AEB2", poly(ring(-1.1, 0.04, 0.96) + ring(-0.6, 0.04, 0.96)[::-1]), 0.8)
    for t in (0.2, 0.5):
        art.fill(CHAT_LINE, circle(ring(0.3, t, t + 0.01)[0], 0.5))
    # A thick ruff of hair from the crest down the back of the skull, falling over the collar behind.
    ruff = ""
    lines = ""
    for (x0, y0), (x1, y1), n, ln, sd in (((2.0, -15.0), (9.6, -6.0), 6, 5.0, 25), ((9.0, -7.0), (11.6, 3.0), 5, 8.0, 24), ((5.0, -2.0), (9.0, 1.0), 4, 7.0, 27)):
        a, b = locks(head(x0, y0), head(x1, y1), n, ln, side=1, width=2.1, sway=sway, seed=sd, out=0.45, inset=-1.0)
        ruff += a
        lines += b
    art.fill(CHAT, ruff)
    art.stroke(CHAT_STRAND, lines, 0.45, 0.7)
    link = torso(-12.2, -32.4)
    swing = 10 * math.sin(phase - 1.1)
    for i in range(4):
        end = ray(link, swing * (0.5 + 0.35 * i), 2.9)
        if i % 2:
            art.stroke(CHAT_IRON, segment(link, end, 0, 1), 1.1)
        else:
            m = ((link[0] + end[0]) / 2, (link[1] + end[1]) / 2)
            fr = Frame(m, -swing * (0.5 + 0.35 * i))
            art.stroke(CHAT_IRON, shape(fr, [("M", 0, -1.9), ("C", 1.6, -1.9, 1.6, 1.9, 0, 1.9), ("C", -1.6, 1.9, -1.6, -1.9, 0, -1.9), ("Z",)]), 0.8)
        link = end

    # The bare face: heavy brow, flat nose and a muzzle full of teeth.
    art.fill(CHAT_SKIN, shape(head, [
        ("M", -5.6, -9.4), ("C", -7.4, -9.4, -9.0, -8.8, -9.6, -7.8), ("C", -9.8, -6.8, -9.6, -6.2, -9.0, -5.6),
        ("C", -11.0, -4.6, -13.4, -3.2, -14.3, -1.5), ("C", -14.8, -0.4, -14.3, 0.5, -13.0, 0.8), ("L", -5.4, 1.6),
        ("C", -3.8, -0.6, -3.4, -6.0, -5.6, -9.4), ("Z",),
    ]) + shape(jaw, [("M", -2.4, 0.2), ("L", -7.6, 1.5), ("C", -9.2, 1.8, -9.2, 3.6, -8.0, 4.4), ("C", -6, 5.6, -3.4, 5.4, -2, 4.0), ("Z",)]))
    for x, ln in ((-12.4, 3.4), (-10.7, 1.4), (-9.2, 1.4), (-7.8, 1.2)):
        art.fill(CHAT_TOOTH, poly([head(x - 0.75, 0.7), head(x - 0.1, 0.8 + ln), head(x + 0.7, 0.9)]))
    for x, ln in ((-6.6, 2.6), (-5.0, 1.1), (-3.6, 1.1)):
        art.fill(CHAT_TOOTH, poly([jaw(x - 0.7, 1.4), jaw(x, 1.2 - ln), jaw(x + 0.7, 1.1)]))
    art.stroke(CHAT_LIP, shape(head, [("M", -13.2, 0.7), ("L", -5.6, 1.4)]) + shape(head, [("M", -12.2, -3.0), ("Q", -10.6, -2.6, -9.8, -1.2)])
               + shape(head, [("M", -8.6, -4.2), ("Q", -7.2, -3.4, -6.8, -1.6)]), 0.5, 0.9)
    art.fill(CHAT_LINE, circle(head(-13.0, -2.5), 0.6))
    art.stroke(CHAT, shape(head, [("M", -9.7, -8.0), ("Q", -7.6, -8.8, -4.8, -7.6)]), 1.7)
    # A small ear, close to the skull and half lost in the hair, and hair along the jaw.
    art.fill(CHAT_SKIN, shape(head, [("M", 1.4, -2.6), ("C", 0.2, -4.6, 1.2, -7.2, 3.2, -6.8), ("C", 5.0, -6.4, 4.6, -3.6, 2.8, -2.4), ("Z",)]))
    art.stroke(CHAT_LIP, shape(head, [("M", 1.9, -3.6), ("C", 1.2, -5.2, 2.2, -6.2, 3.2, -5.6)]), 0.45, 0.9)
    marks = ""
    for x, y in ((-3.0, -1.0), (-2.0, 2.2), (-0.6, -2.4), (0.4, 0.8), (-2.8, 4.8), (-0.4, 4.2), (-2.6, -10.6), (0.0, -11.2), (1.2, -9.0), (-1.6, -7.8)):
        marks += shape(head, [("M", x, y - 1.3), ("Q", x + 0.2, y + 0.2, x + 1.2, y + 1.3)])
    art.stroke(CHAT_STRAND, marks, 0.5, 0.75)
    eyes(art, "#E0B04A", [head(-7.4, -6.0)], 1.6, 0.7)
    # Moonlight on the crest.
    art.stroke(CHAT_SILVER, shape(head, [("M", 2.4, -15.2), ("C", 0.4, -16.2, -1.4, -15.4, -3.4, -13)]), 0.6, 0.6)

    arm(phase + math.pi, CHAT, CHAT_SKIN)
    cap = shape(Frame(shoulder, 8), [("M", -8.6, -1), ("C", -8.4, -11.0, 7.4, -12.2, 9.0, -1.6), ("Q", 8.4, 1.6, 7.0, 2.6), ("L", 5.2, -0.2),
                                     ("L", 3.0, 3.6), ("L", 0.4, 0.2), ("L", -2.2, 3.4), ("L", -4.4, 0.2), ("L", -6.6, 2.6), ("Z",)])
    art.fill(CHAT_VEST, cap)
    art.stroke(CHAT_BRAID, shape(Frame(shoulder, 8), [("M", -6.4, -3.6), ("C", -4, -6.6, 4, -7.4, 7.0, -3.2)]), 0.8, 0.9)
    return art
# ---- Boojum --------------------------------------------------------------------------------------
# The Boojum of the Balsam Mountains, North Carolina: eight feet of shaggy gray hair with a long, sad, human face.
# It digs up gemstones and hides them in old stoneware jugs, so it carries one under its arm, heaped to the neck.

BOO = "#8A8B88"
BOO_FAR = "#626461"
BOO_SHADE = "#4C4E4D"
BOO_STRAND = "#B7B6AF"
BOO_BEARD = "#A5A5A0"
BOO_SKIN = "#A98870"
BOO_SKIN_FAR = "#75604F"
BOO_CREASE = "#6E5342"
BOO_NAIL = "#D2BFA8"
BOO_JUG = "#B99F78"
BOO_JUG_DARK = "#7A5B3E"
BOO_GEMS = ("#C93A55", "#2FA873", "#9762CC", "#3F74D6")


def gem(art, at, size, turn, color, glint):
    """A rough-cut stone: a six-sided face, one side in shadow and one in the light. `glint` 0..1 is its sparkle."""
    fr = Frame(at, turn)
    pts = [(math.cos(a) * size, math.sin(a) * size * 0.88) for a in (0.2, 1.2, 2.3, 3.3, 4.4, 5.4)]
    art.fill(BOO_SHADE, poly([fr(x * 1.2, y * 1.2) for x, y in pts]), 0.8)
    art.fill(color, poly([fr(*p) for p in pts]))
    art.fill("#1B1420", poly([fr(*pts[0]), fr(*pts[1]), fr(*pts[2]), fr(0.1 * size, 0.1 * size)]), 0.3)
    art.fill("#FFFFFF", poly([fr(*pts[3]), fr(*pts[4]), fr(-0.1 * size, -0.1 * size)]), 0.45)
    if glint > 0.05:
        r = 2.2 * glint
        x, y = fr(-0.4 * size, -0.5 * size)
        art.fill("#FFFDF0", poly([(x - r, y), (x - 0.22, y - 0.22), (x, y - r), (x + 0.22, y - 0.22),
                                  (x + r, y), (x + 0.22, y + 0.22), (x, y + r), (x - 0.22, y + 0.22)]), 0.9)


def boojum(phase):
    thigh, shin = 17.0, 16.0
    near_leg = biped_leg((0, 0), phase, thigh, shin, 20, 12, 40, lean=5)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 20, 12, 40, lean=5)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 4.4, 4.6, 4.4)
    hip = (55.0, GROUND - lowest(feet[0] + feet[1]))
    sway = math.sin(phase - 0.6)
    bob = math.sin(2 * phase - 0.8)

    def place(p):
        return p[0] + hip[0], p[1] + hip[1]

    torso = Frame(hip, 7 + 1.2 * math.sin(2 * phase))
    shoulder = torso(1.0, -28.5)
    head = Frame(torso(-4.0, -38.5), 4 + 1.6 * math.sin(2 * phase + 0.7))
    art = Art()

    def hair(top, hem, clumps, seed, color, swing=1.0, notch=5.0, rough=5.0, line=0.0):
        fill, partings, strands = hair_fall(top, hem, clumps, seed, drift=swing * sway, notch=notch, rough=rough)
        if line:
            art.stroke(BOO_SHADE, fill, 0.8, line)
        art.fill(color, fill)
        art.fill(BOO_SHADE, partings, 0.55)
        art.fill(BOO_STRAND, strands, 0.7)

    def leg(l, foot, color, skin):
        _, knee, sa, ankle, roll = l
        h, k, a = place((0, 0)), place(knee), place(ankle)
        shank = bare_foot(art, a, sa, roll, place(foot[2]), skin, BOO_CREASE, BOO_NAIL if skin == BOO_SKIN else BOO_SKIN,
                          ((-5.4, -4.0, 0.95), (-5.4, -3.3, 1.0), (-5.0, -2.6, 1.05), (-4.3, -1.95, 1.15), (-3.0, -1.6, 1.55)), cleft=1.2)
        cuff = shank(0, -6.0)
        hang = shape(shank, [
            ("M", -4.8, -9), ("Q", -5.2, -3, -4.2, -0.6), ("Q", -3.4, -1.6, -3.0, -3.0), ("Q", -2.6, -0.4, -1.4, 0.8),
            ("Q", -0.7, -0.8, -0.4, -2.6), ("Q", 0.4, -0.6, 1.6, 0.4), ("Q", 2.0, -1.0, 2.1, -2.8),
            ("Q", 3.0, -1.0, 4.4, -0.8), ("Q", 5.6, -4, 5.0, -9), ("Z",),
        ])
        f1, s1 = locks(h, k, 4, 7.0, side=1, width=2.4, t0=0.4, t1=0.95, sway=sway, seed=2, out=0.3, inset=4.0)
        f2, s2 = locks(k, cuff, 4, 6.5, side=1, width=2.4, t0=0.05, t1=0.75, sway=sway, seed=6, out=0.3, inset=2.8)
        f3, s3 = locks(k, cuff, 3, 5.0, side=-1, width=2.2, t0=0.2, t1=0.7, sway=sway, seed=8, out=0.12, inset=2.6)
        art.fill(color, capsule(h, k, 8.4, 6.0) + capsule(k, cuff, 5.8, 4.5) + hang + f1 + f2 + f3)
        lines = s1 + s2 + s3
        for x, y in ((-3.6, -2.4), (-1.3, -1.4), (1.6, -1.8), (-2.2, -7), (1.0, -8)):
            lines += shape(shank, [("M", x, y), ("Q", x - 0.4, y - 2.4, x, y - 4.4)])
        art.stroke(BOO_STRAND, lines, 0.4, 0.55)

    # The far arm swings with the stride. The near one has the jug to look after.
    upper = 11 - 14 * math.sin(phase)
    elbow = ray(shoulder, upper, 20)
    lower = upper + 9 + 7 * max(0.0, -math.sin(phase))
    wrist = ray(elbow, lower, 18)
    hand = Frame(wrist, -lower)
    for x, ln in ((2.4, 5.0), (0.8, 6.0), (-0.8, 6.2), (-2.3, 5.4)):
        art.fill(BOO_CREASE, capsule(hand(x, 2.4), hand(x * 0.9 + 0.4, 2.4 + ln), 1.35, 1.05), 0.8)
        art.fill(BOO_SKIN_FAR, capsule(hand(x, 2.4), hand(x * 0.9 + 0.4, 2.4 + ln), 1.1, 0.8))
    art.fill(BOO_SKIN_FAR, capsule(wrist, hand(0, 2.6), 2.7, 3.0) + capsule(hand(-2.0, 1.2), hand(-4.0, 4.8), 1.3, 0.9))
    f1, s1 = locks(shoulder, elbow, 4, 8.0, side=1, width=2.4, t0=0.4, t1=0.98, sway=sway, seed=11, out=0.3, inset=2.8)
    f2, s2 = locks(elbow, wrist, 6, 8.5, side=1, width=2.2, t0=0.0, t1=0.9, sway=sway, seed=12, out=0.3, inset=1.8)
    f3, s3 = locks(elbow, wrist, 4, 5.0, side=-1, width=2.0, t0=0.3, t1=0.95, sway=sway, seed=13, out=0.12, inset=2.0)
    art.fill(BOO_FAR, capsule(shoulder, elbow, 6.4, 4.8) + capsule(elbow, wrist, 4.8, 3.2) + f1 + f2 + f3)
    art.stroke(BOO_STRAND, s1 + s2 + s3, 0.4, 0.4)

    leg(far_leg, feet[1], BOO_FAR, BOO_SKIN_FAR)
    leg(near_leg, feet[0], BOO, BOO_SKIN)

    # The body, broad at the shoulders, its coat hanging past the hips.
    def back(u):
        a = math.pi * (1 - u)
        return torso(0.5 + 14.5 * math.cos(a), -21 - 15.5 * math.sin(a) ** 0.7)

    def coat(u):
        return torso(1.0 + 27.5 * (u - 0.5), 10.5 - 2 * u + 0.6 * bob)

    hair(back, coat, 8, 21, BOO, swing=1.2, notch=6.0, rough=5.5)

    # The jug, held against its side.
    jug = Frame(torso(-11.5, -8.0), 5 + 1.5 * bob)
    ear = shape(jug, [("M", 2.6, -9.6), ("C", 7.2, -10.4, 8.2, -5.4, 5.4, -3.6)])
    art.stroke(BOO_SHADE, ear, 2.6)
    art.stroke(BOO_JUG_DARK, ear, 1.7)
    pot = shape(jug, [
        ("M", -6.0, 9), ("L", 6.0, 9), ("C", 7.2, 8.6, 7.2, 2, 6.8, -1.6), ("C", 6.2, -5.8, 3.4, -6.6, 2.8, -8.6), ("L", 3.0, -10.6),
        ("L", -3.0, -10.6), ("L", -2.8, -8.6), ("C", -3.4, -6.6, -6.2, -5.8, -6.8, -1.6), ("C", -7.2, 2, -7.2, 8.6, -6.0, 9), ("Z",),
    ])
    art.stroke(BOO_SHADE, pot, 1.0)
    art.fill(BOO_JUG, pot)
    art.fill(BOO_JUG_DARK, shape(jug, [
        ("M", 6.8, -1.6), ("C", 6.2, -5.8, 3.4, -6.6, 2.8, -8.6), ("L", 3.0, -10.6), ("L", -3.0, -10.6), ("L", -2.8, -8.6),
        ("C", -3.4, -6.6, -6.2, -5.8, -6.8, -1.6), ("Q", -3.4, -0.2, 0, -1.4), ("Q", 3.4, -2.6, 6.8, -1.6), ("Z",),
    ]))
    art.stroke("#DCC8A2", shape(jug, [("M", -5.0, 0.8), ("Q", -5.6, 4, -5.0, 7.4)]), 0.8, 0.7)
    for i, (x, y, s) in enumerate(((2.3, -11.4, 1.5), (-2.4, -11.5, 1.6), (0.9, -13.2, 1.5), (-1.0, -13.0, 1.4), (0.0, -11.3, 1.7))):
        gem(art, jug(x, y), s, 40 * i, BOO_GEMS[i % 4], max(0.0, math.sin(phase + i * 2.2)) ** 6)

    # The near arm, crooked round the jug with its hand spread underneath.
    elbow = torso(7.0, -9.5)
    grip = jug(1.6, 6.4)
    f1, s1 = locks(shoulder, elbow, 5, 8.0, side=1, width=2.4, t0=0.3, t1=1.0, sway=sway, seed=31, out=0.3, inset=2.8)
    f2, s2 = locks(elbow, grip, 5, 8.0, side=1, width=2.4, t0=0.05, t1=0.75, sway=sway, seed=32, out=0.05, inset=1.8)
    for y, ln in ((8.2, 5.4), (6.4, 6.4), (4.6, 6.6), (2.9, 5.8)):
        art.fill(BOO_CREASE, capsule(jug(0.6, y * 0.8 + 1.2), jug(0.6 - ln, y), 1.4, 1.1), 0.9)
        art.fill(BOO_SKIN, capsule(jug(0.6, y * 0.8 + 1.2), jug(0.6 - ln, y), 1.12, 0.85))
    art.fill(BOO_SKIN, capsule(grip, jug(0.2, 5.8), 3.0, 3.1))
    f3, s3 = locks(shoulder, elbow, 4, 6.0, side=-1, width=2.4, t0=0.3, t1=0.95, sway=sway, seed=33, out=0.15, inset=3.0)
    end = (grip[0] * 0.86 + elbow[0] * 0.14, grip[1] * 0.86 + elbow[1] * 0.14)
    sleeve = capsule(shoulder, elbow, 7.0, 5.2) + capsule(elbow, end, 5.2, 3.5) + f1 + f2 + f3
    art.stroke(BOO_SHADE, sleeve, 0.8, 0.75)
    art.fill(BOO, sleeve)
    art.stroke(BOO_STRAND, s1 + s2 + s3, 0.45, 0.7)

    # The mane down its neck, then the long face, then the beard and the hair that falls round it.
    def crown(u):
        a = math.pi * (0.86 - 0.86 * u)
        return head(2.0 + 9.4 * math.cos(a), -5.6 - 10.6 * math.sin(a))

    def nape(u):
        return head(-2.6 + 16.0 * u, 7 + 9 * u + 0.5 * bob)

    hair(crown, nape, 6, 41, BOO, swing=0.9, notch=5.0, rough=5.0, line=0.5)
    art.fill(BOO_SKIN, shape(head, [
        ("M", -3, -12.4), ("C", -6.6, -12.4, -8.3, -10.6, -8.6, -8.4), ("C", -8.9, -7.4, -8.6, -6.8, -8.2, -6.2),
        ("C", -9.0, -4.6, -11.6, -1.4, -11.4, 0.1), ("C", -11.2, 1.3, -9.8, 1.4, -8.8, 1.0), ("L", -8.6, 4),
        ("L", -2, 6), ("C", 0.8, 1, 0.6, -8, -3, -12.4), ("Z",),
    ]))
    # Hollow cheek, the folds beside the nose, and tired lines under the eye.
    art.stroke(BOO_CREASE, shape(head, [("M", -8.6, -0.8), ("Q", -7.0, 0.2, -6.6, 2.4)]) + shape(head, [("M", -7.6, -5.2), ("Q", -6.2, -4.0, -4.4, -4.6)])
               + shape(head, [("M", -3.4, -2.8), ("Q", -4.4, -0.4, -3.8, 1.8)]) + shape(head, [("M", -7.2, -10.6), ("Q", -5.4, -10.9, -3.8, -10.2)]), 0.5, 0.75)
    art.fill("#EFE6D2", shape(head, [("M", -7.7, -6.4), ("Q", -6.4, -7.7, -4.6, -6.2), ("Q", -6.2, -5.3, -7.7, -6.4), ("Z",)]))
    art.fill("#3A4A58", circle(head(-6.5, -6.4), 0.75))
    # A heavy lid and a brow that slopes down at the outside, which is what makes it look so sad.
    art.stroke(BOO_CREASE, shape(head, [("M", -8.0, -6.7), ("Q", -6.4, -8.0, -4.2, -5.9)]), 0.7)

    def jaw(u):
        return head(-9.4 + 11.0 * u, 2.2 + 1.2 * u - 3.4 * max(0.0, u - 0.55))

    def beard(u):
        return head(-9.4 + 12.0 * u, 17.5 - 5.0 * u + 0.6 * bob)

    hair(jaw, beard, 5, 51, BOO_BEARD, swing=0.8, notch=5.0, rough=5.0, line=0.6)
    art.fill(BOO_STRAND, shape(head, [("M", -9.6, 0.9), ("C", -11.4, 2.0, -11.4, 4.4, -10.8, 6.0), ("C", -9.6, 4.6, -7.8, 3.8, -5.2, 5.4),
                                      ("C", -5.4, 2.6, -7.2, 0.8, -9.6, 0.9), ("Z",)]))
    art.fill(BOO_STRAND, shape(head, [("M", -9.2, -8.9), ("C", -8.2, -10.4, -5.2, -10.2, -2.9, -6.6), ("C", -4.6, -7.8, -6.8, -8.4, -9.2, -8.9), ("Z",)]))

    def parting(u):
        return head(-6.8 + 8.6 * u, -13.6 - 2.6 * math.sin(u * math.pi * 0.7))

    def temple(u):
        return head(-3.4 + 7.0 * u, -8.5 + 15 * min(1.0, u * 1.5) + 0.4 * bob)

    hair(parting, temple, 4, 61, BOO, swing=0.6, notch=4.0, rough=3.0)
    return art
# ---- Devils Lake Monster ------------------------------------------------------------------------------
# Devils Lake, North Dakota, as the New York Sun had it in October 1894: "alligator jaws and glaring red eyes", horny
# projections from the jaws, a "slimy green" skin whose scales sometimes glisten, "ragged and enormous fins on its side",
# and three or four waves of motion at once running from its head to its tail. The darting tongue is from 1904. It has
# no horns on its head: the 1908 report does, but so does a being sacred to the Dakota, and this isn't that.

DEVL_SKIN = "#5F7D41"
DEVL_DARK = "#3B5230"
DEVL_BELLY = "#B3B886"
DEVL_FIN = "#87913F"
DEVL_FIN_FAR = "#56632F"
DEVL_RAY = "#454F26"
DEVL_HORN = "#CDBF98"
DEVL_MOUTH = "#5A2530"
DEVL_TOOTH = "#E8E2CC"
DEVL_TONGUE = "#B5414C"
DEVL_EYE = "#FF3B26"
DEVL_SHINE = "#DDEBC4"


def devils_lake_monster(phase):
    art = Art()
    water = SERPENT_WATER
    floor = water + 1.0

    def dip(p):
        return p[0], min(p[1], floor)

    # The spine: the head held up in front, then waves that start at the neck and travel back, then the lashing tail.
    bob = math.sin(phase - 0.4)
    lash = math.sin(phase - 5.2)

    def wave(x):
        return 64.0 - 5.6 * smooth(36, 48, x) * math.sin(2 * math.pi * (x - 40) / 23.0 - phase)

    pts = [(27, 44.5 - bob), (32.5, 45.8 - bob), (37, 52 - 0.7 * bob), (41, wave(41))]
    pts += [(x, wave(x)) for x in range(45, 86, 4)]
    pts += [(89.5, 58 - 2.5 * lash), (93.6, 51 - 3 * lash), (94.6 - lash, 43.0 - 3 * lash), (90.6 - 2 * lash, 38.0 - 2.5 * lash),
            (86.8 - 2 * lash, 41.0 - 2 * lash)]
    radii = [6.2, 6.4, 6.5, 6.6] + [6.6 - 0.27 * i for i in range(11)] + [3.2, 2.5, 1.7, 0.9, 0.12]
    body = tube(pts, radii, 140)

    def at(k, off):
        (x, y), (nx, ny), r = body[k]
        return x + nx * r * off, y + ny * r * off

    def index(x):
        return min(range(len(body)), key=lambda k: abs(body[k][0][0] - x) + (100 if k < 24 else 0))

    def fin(x, long_, turn, beat, color, near):
        """A ragged fin on its flank, wide at the root, with torn webbing between the rays, beating like an oar."""
        k = index(x)
        a, b = at(k - 4, 0.15 if near else 0.7), at(k + 5, 0.15 if near else 0.7)
        slope = math.degrees(math.atan2(b[1] - a[1], b[0] - a[0]))
        fr = Frame(((a[0] + b[0]) / 2, (a[1] + b[1]) / 2), 0.5 * slope - turn - 17 * math.sin(phase - beat))
        tips, webs = [], []
        for i in range(6):
            s = i / 5
            ang = math.radians(-18 + 82 * s)
            reach_ = long_ * (1.0 - 0.42 * s) * (1.0, 0.84, 1.06, 0.8, 0.98, 0.86)[i]
            root = (-1.0 + 2.0 * s, 1.0)
            tips.append((root, (root[0] + math.sin(ang) * reach_, root[1] - math.cos(ang) * reach_)))
        edge = [fr(*tips[0][0]), fr(*tips[0][1])]
        for (r0, t0), (r1, t1) in zip(tips, tips[1:]):
            mid = ((t0[0] + t1[0]) / 2, (t0[1] + t1[1]) / 2)
            root = ((r0[0] + r1[0]) / 2, (r0[1] + r1[1]) / 2)
            webs.append((mid, root))
            edge += [fr(root[0] + (mid[0] - root[0]) * 0.72, root[1] + (mid[1] - root[1]) * 0.72), fr(*t1)]
        edge.append(fr(*tips[-1][0]))
        edge.append(fr(0, 2.0))
        art.stroke(DEVL_RAY, poly([dip(p) for p in edge]), 0.7, 0.8)
        art.fill(color, poly([dip(p) for p in edge]))
        rays = ""
        for r, tip in tips:
            p, q = dip(fr(*r)), dip(fr(r[0] + (tip[0] - r[0]) * 0.95, r[1] + (tip[1] - r[1]) * 0.95))
            if q[1] < water - 1:
                rays += segment(p, q, 0, 1)
        art.stroke(DEVL_RAY, rays, 0.6, 0.8)

    for x, long_, beat in ((45, 16, 0.8), (62, 15, 2.6), (77, 12, 4.4)):
        fin(x, long_, 6, beat + 1.2, DEVL_FIN_FAR, False)

    # The body, one outline from the back of the skull to the tip of the tail.
    last = len(body) - 1
    ridge = ""
    for k in range(6, last - 16, 4):
        p, q = at(k - 2, 0.9), at(k + 2, 0.9)
        (x, y), (nx, ny), r = body[k]
        h = 1.2 + 1.8 * smooth(0, 20, k) * (1 - k / last)
        if y - r < water - 1:
            ridge += poly([dip(p), dip((x + nx * (r + h) - ny * 2.2, y + ny * (r + h) + nx * 2.2)), dip(q)])
    art.fill(DEVL_DARK, ridge)
    art.fill(DEVL_SKIN, poly([dip(at(k, 1)) for k in range(last + 1)] + [dip(at(k, -1)) for k in reversed(range(last + 1))]))
    art.fill(DEVL_BELLY, poly([dip(at(k, -0.45 - 0.5 * smooth(last - 30, last, k))) for k in range(last + 1)] + [dip(at(k, -1)) for k in reversed(range(last + 1))]), 0.8)
    # Scales, in rows that lie flat, except where they catch the light.
    flat, bright = "", ""
    for k in range(4, last - 12, 4):
        for j, off in enumerate((0.62, 0.2, -0.2)):
            kk = k + (2 if j % 2 else 0)
            p = at(kk, off)
            if p[1] > water - 1.5:
                continue
            (nx, ny) = body[kk][1]
            tx, ty = -ny, nx
            s = 1.25 * body[kk][2] / 7
            arc = path([("M", p[0] - nx * s, p[1] - ny * s), ("Q", p[0] + tx * s * 1.7, p[1] + ty * s * 1.7, p[0] + nx * s, p[1] + ny * s)])
            if math.sin(phase - kk * 0.21 + j * 1.7) > 0.72:
                bright += arc
            else:
                flat += arc
    art.stroke(DEVL_DARK, flat, 0.5, 0.75)
    art.stroke(DEVL_SHINE, bright, 0.7, 0.9)
    shine = [k for k in range(2, last - 16) if at(k, 0.8)[1] < water - 3]
    runs, run = [], []
    for k in shine:
        if run and k != run[-1] + 1:
            runs.append(run)
            run = []
        run.append(k)
    runs.append(run)
    art.stroke(DEVL_SHINE, "".join("M" + "L".join(f"{f(x)},{f(y)}" for x, y in (at(k, 0.8) for k in r)) for r in runs if len(r) > 3), 0.7, 0.4)

    for x, long_, beat in ((44, 19, 0.8), (61, 17.5, 2.6), (76, 13.5, 4.4)):
        fin(x, long_, -22, beat, DEVL_FIN, True)

    # The head: an alligator's, with the jaws apart.
    head = Frame((27.5, 44.0 - bob), 2.5 + 2.0 * math.sin(phase + 0.6))
    gape = 12 + 5 * math.sin(phase + 1.0)
    jaw = Frame(head(0.5, 2.2), 2.5 + 2.0 * math.sin(phase + 0.6) + gape)

    def spikes(fr, rows, color=DEVL_HORN):
        d = ""
        for x, y, dx, dy, w in rows:
            n = math.hypot(dx, dy)
            px, py = -dy / n * w, dx / n * w
            d += path([("M", *fr(x - px, y - py)), ("Q", *fr(x + dx * 0.35 - px, y + dy * 0.6 - py), *fr(x + dx, y + dy)),
                       ("Q", *fr(x + dx * 0.55 + px, y + dy * 0.45 + py), *fr(x + px, y + py)), ("Z",)])
        art.stroke(DEVL_DARK, d, 0.6, 0.8)
        art.fill(color, d)

    art.fill(DEVL_MOUTH, poly([head(1, 0), head(-20, 0.8), jaw(-19, 1.0), jaw(1, 1.5)]))
    dart = max(0.0, math.sin(2 * phase + 0.5))
    if dart > 0.05:
        n = 10 + 10 * dart
        tongue = path([("M", *jaw(-6, -0.4)), ("Q", *jaw(-6 - n * 0.4, -3.0), *jaw(-6 - n * 0.7, -1.6)), ("L", *jaw(-6 - n, -3.2)),
                       ("M", *jaw(-6 - n * 0.7, -1.6)), ("L", *jaw(-6 - n, 0.2))])
        art.stroke(DEVL_TONGUE, tongue, 1.0)
    # Lower jaw, its teeth and the growths underneath it.
    art.fill(DEVL_TOOTH, "".join(poly([jaw(x - 0.75, 0.4), jaw(x - 0.1, -h), jaw(x + 0.75, 0.4)]) for x, h in
                                 ((-18.6, 2.6), (-16.2, 1.8), (-13.8, 2.3), (-11.2, 1.7), (-8.6, 2.1), (-6.0, 1.5))))
    spikes(jaw, ((-16.5, 3.2, 1.6, 3.2, 0.9), (-12.2, 3.9, 2.0, 3.9, 1.0), (-7.6, 4.6, 2.6, 4.6, 1.15), (-2.8, 5.4, 3.4, 5.0, 1.3)))
    art.fill(DEVL_SKIN, shape(jaw, [("M", 5, -3), ("L", 0, -0.4), ("C", -6, 0.6, -14, 0.4, -19.6, -0.4), ("C", -21.4, 0.4, -21.2, 2.6, -19.2, 3.2),
                                    ("C", -12, 4.4, -5, 5.4, 3, 6.6), ("L", 9, 4), ("Z",)]))
    art.fill(DEVL_BELLY, shape(jaw, [("M", -20.2, 2.4), ("C", -12, 3.0, -5, 4.2, 4.4, 6.4), ("L", 3, 6.6), ("C", -5, 5.4, -12, 4.4, -19.2, 3.2), ("Z",)]), 0.8)
    # Upper jaw and skull in one piece, running back into the neck.
    spikes(head, ((-17.4, -3.0, -0.6, -2.8, 0.8), (-13.2, -3.4, 0.6, -3.4, 0.95)))
    art.fill(DEVL_TOOTH, "".join(poly([head(x - 0.8, 0.6), head(x - 0.1, 0.8 + h), head(x + 0.8, 0.6)]) for x, h in
                                 ((-20.0, 3.4), (-17.4, 2.2), (-14.8, 3.0), (-12.2, 2.0), (-9.6, 2.6), (-7.0, 1.8), (-4.4, 1.6))))
    art.fill(DEVL_SKIN, shape(head, [
        ("M", 11, -2.0), ("C", 7.5, -6.0, 2.5, -9.2, -1.6, -8.8), ("C", -4.2, -8.6, -5.2, -6.6, -7.2, -5.2), ("C", -11, -3.6, -15, -3.4, -18.4, -3.6),
        ("C", -20, -5.2, -22.4, -4.6, -22.8, -2.4), ("C", -23.4, -0.8, -23, 1.0, -21.4, 1.4), ("C", -19.6, 1.8, -18.4, 0.6, -16.4, 0.8),
        ("C", -14, 1.2, -13, 1.8, -10.8, 1.4), ("C", -8, 0.8, -6, 1.0, -3.6, 2.2), ("L", 1, 4.2), ("L", 9, 4.6), ("Z",),
    ]))
    spikes(head, ((0.6, 2.6, 5.4, 2.4, 1.3), (1.8, -0.6, 5.6, -0.6, 1.2)))
    art.stroke(DEVL_DARK, shape(head, [("M", -21.6, 0.2), ("C", -18, -0.6, -14, 0.4, -10.8, 0.2), ("C", -8, -0.4, -5, 0.0, -2.4, 1.6)])
               + shape(head, [("M", -7.4, -3.6), ("Q", -11, -2.0, -15.6, -2.2)]) + shape(head, [("M", 1.6, -5.6), ("Q", 3.0, -3.4, 2.2, -1.2)]), 0.55, 0.8)
    art.fill(DEVL_DARK, circle(head(-20.8, -3.2), 0.7))
    art.stroke(DEVL_SHINE, shape(head, [("M", -5.2, -7.2), ("Q", -2.6, -8.9, 1.4, -8.2)]) + shape(head, [("M", -20.6, -4.4), ("L", -19.4, -4.3)]), 0.7, 0.6)
    # The eye under a heavy brow, flashing red as it turns its head.
    flash = 0.5 + 0.5 * math.sin(phase + 0.6)
    eye = head(-2.6, -5.2)
    art.fill(DEVL_DARK, circle(eye, 2.3))
    art.fill(DEVL_EYE, circle(eye, 3.4 + 1.2 * flash), 0.10 + 0.12 * flash)
    eyes(art, DEVL_EYE, [eye], 1.7, 0.8)
    art.fill("#2A0A08", path([("M", eye[0], eye[1] - 1.5), ("Q", eye[0] + 0.7, eye[1], eye[0], eye[1] + 1.5), ("Q", eye[0] - 0.7, eye[1], eye[0], eye[1] - 1.5), ("Z",)]))
    art.stroke(DEVL_DARK, shape(head, [("M", -5.6, -6.2), ("Q", -3.0, -8.0, 0.6, -6.4)]), 1.1)

    # Where the body meets the water, whatever parts of it are up.
    wet = [k for k in range(20, last - 4) if at(k, -1)[1] >= water - 0.5 and at(k, 1)[1] < water]
    spans, start = [], None
    for k in range(20, last):
        if k in wet and start is None:
            start = k
        if start is not None and (k not in wet or k == last - 1):
            if k - start > 3:
                spans.append((body[start][0][0], body[k - 1][0][0], 0, 0))
            start = None
    if spans:
        wakes(art, phase, spans[0][0] + 2, 6.5, [(min(s[0] for s in spans) + 6, max(s[1] for s in spans), 0, 0)])
    return art


# ---- Derry Fairy -------------------------------------------------------------------------------------
# Derry, New Hampshire, December 15, 1956: two feet tall and bright green, "wrinkled much like" an elephant, with a big
# domed head, ears like a basset hound's, two slits for a nose and a clear film over its eyes. Its arms and legs are
# stumps, with no toes. It did nothing but stare, so it waddles along looking worried. "Fairy" came later.

DERR_SKIN = "#74A34C"
DERR_FAR = "#54793A"
DERR_FOLD = "#3E5E2F"
DERR_LIGHT = "#B4D487"
DERR_EAR = "#5F8A41"
DERR_EAR_IN = "#93885A"
DERR_HOLE = "#141C16"
DERR_FILM = "#B9D3C6"

DERR_STEP, DERR_DUTY = 12.0, 0.62  # How far a planted foot rides back, and for how much of the cycle.


def derry_fairy(phase):
    art = Art()
    waddle = math.sin(phase)
    bob = 0.9 * abs(math.cos(phase))
    body = Frame((52.5, 81.0 - bob), 5 + 2.4 * waddle)
    head = Frame(body(-1.0, -21.5), -3 - 2.0 * math.sin(phase - 0.6))

    def folds(fr, rows, width=0.6, alpha=0.75):
        d = ""
        for x0, y0, cx, cy, x1, y1 in rows:
            d += shape(fr, [("M", x0, y0), ("Q", cx, cy, x1, y1)])
        art.stroke(DERR_FOLD, d, width, alpha)

    def leg(hx, turn, color):
        """A stump like an elephant's: the skin hangs in rolls down to a round foot, flat underneath."""
        off, lift = foot_cycle(turn, DERR_STEP, 4.0, DERR_DUTY)
        foot = Frame((hx - off, GROUND + 0.5 - lift), 14 * math.sin(math.pi * min(1.0, lift / 4.0)) * (1 if off < 0 else -0.6))
        top = body(hx - 52.5, -1.0)
        art.fill(color, capsule(top, foot(0, -6.0), 5.4, 4.5) + shape(foot, [
            ("M", -5.4, -0.9), ("C", -6.4, -3.0, -5.8, -5.8, -4.4, -7.8), ("L", 4.4, -7.8), ("C", 5.4, -5.4, 5.8, -2.6, 5.0, -0.9),
            ("Q", 4.6, 0, 3.4, 0), ("L", -4.0, 0), ("Q", -5.0, 0, -5.4, -0.9), ("Z",)])
            + capsule(foot(-4.4, -4.6), foot(4.0, -4.8), 1.7, 1.8) + capsule(foot(-3.4, -8.4), foot(3.4, -9.0), 1.7, 2.0))
        folds(foot, ((-5.4, -3.6, -2.4, -2.0, 1.0, -2.8), (-4.6, -7.0, 0, -5.0, 3.4, -6.4), (-1.0, -10.0, 1.6, -8.8, 4.2, -10.6), (1.8, -4.6, 3.6, -4.2, 5.2, -5.0)))

    def arm(at_, swing, color):
        """A short, thick arm with no wrist to speak of, ending in a stub like a mitten."""
        s = body(*at_)
        elbow = ray(s, swing + 4, 6.5)
        end = ray(elbow, swing + 26, 6.0)
        hand = Frame(end, -(swing + 26))
        limb = capsule(s, elbow, 3.7, 3.4) + capsule(elbow, end, 3.4, 2.9) + capsule(end, hand(0.1, 1.6), 3.3, 3.0) + capsule(hand(-1.6, 0.0), hand(-3.6, 1.0), 1.6, 1.3)
        limb += capsule(ray(elbow, swing + 100, 2.2), ray(elbow, swing - 70, 3.2), 1.9, 2.2)
        art.stroke(DERR_FOLD, limb, 0.8, 0.7)
        art.fill(color, limb)
        folds(hand, ((-2.8, -1.8, 0, -0.6, 2.9, -2.0), (-2.6, -4.2, 0.2, -3.0, 3.0, -4.6)))
        return s, elbow

    def ear(root, hang, long_, wide, near):
        """One long ear, hung from the side of its head and swinging behind the rest of it."""
        fr = Frame(head(*root), hang)
        w = wide
        lobe = shape(fr, [("M", -2.2, -2.0), ("C", -0.4, -3.6, 2.6, -3.2, 3.2, -0.6), ("C", 3.6, 4, 5.4 * w, long_ * 0.42, 6.6 * w, long_ * 0.62),
                          ("C", 7.4 * w, long_ * 0.78, 5.6 * w, long_ * 0.86, 4.2 * w, long_ - 2.4), ("C", 2.8 * w, long_ + 0.8, 0.8 * w, long_ - 0.8, -0.6 * w, long_ + 0.4),
                          ("C", -3.2 * w, long_ + 1.4, -6.0 * w, long_ - 2.4, -5.6 * w, long_ * 0.72), ("C", -5.2 * w, long_ * 0.5, -2.4, long_ * 0.3, -2.2, -2.0), ("Z",)])
        art.stroke(DERR_FOLD, lobe, 0.9, 0.8)
        art.fill(DERR_EAR if near else DERR_FAR, lobe)
        if near:
            # The front edge turns over low down, and shows the paler inside.
            art.fill(DERR_EAR_IN, shape(fr, [("M", -2.6, long_ * 0.36), ("C", -5.0 * w, long_ * 0.55, -5.6 * w, long_ * 0.78, -4.0 * w, long_ - 2.6),
                                             ("C", -2.4 * w, long_ - 5, -3.4 * w, long_ * 0.6, -2.6, long_ * 0.36), ("Z",)]), 0.9)
            folds(fr, ((0.6, 1.0, 1.8, long_ * 0.3, 1.2 * w, long_ * 0.52), (2.2, 5.0, 4.6 * w, long_ * 0.5, 4.0 * w, long_ * 0.74),
                       (0.8 * w, long_ * 0.64, 0.4, long_ * 0.8, 1.2 * w, long_ - 3), (-1.6, 0.6, -0.2, 1.8, 1.8, 1.0)), 0.55, 0.6)
            art.stroke(DERR_LIGHT, shape(fr, [("M", 0.4, -2.0), ("Q", 2.4, -1.6, 2.8, 1.6)]), 0.7, 0.7)

    flop = 7 * math.sin(phase - 1.7)
    ear((-13.8, -18.5), -9 + 0.7 * flop, 25, 0.8, False)
    arm((-6.5, -16.0), 6 - 15 * waddle, DERR_FAR)
    leg(49.0, phase + math.pi, DERR_FAR)
    leg(56.0, phase, DERR_SKIN)

    # A narrow trunk in a skin two sizes too big, sagging in rolls over the tops of its legs.
    sag = 0.5 * math.sin(2 * phase - 0.8)
    trunk = shape(body, [
        ("M", -4.6, -23.5), ("C", -7.4, -20, -8.2, -15.5, -8.6, -11.5), ("C", -10.6, -8.4, -11.2, -4.4, -10.0, -0.6 + sag),
        ("C", -8.6, 2.8 + sag, -5.0, 2.0 + sag, -3.0, 3.2 + sag), ("C", -0.6, 4.6 + sag, 2.4, 2.6 + sag, 4.6, 3.6 + sag), ("C", 8.4, 4.0 + sag, 10.4, 0.6, 9.8, -3.4),
        ("C", 10.6, -7.6, 8.2, -10.6, 7.6, -13.6), ("C", 7.4, -17.4, 6.4, -21, 4.4, -23.5), ("Z",),
    ])
    # The rolls stand out past the rest of it at the sides.
    trunk += capsule(body(-9.0, -3.2 + sag), body(8.6, -1.4 + sag), 2.6, 2.9) + capsule(body(-7.6, -8.8), body(7.2, -8.2), 2.4, 2.6) + capsule(body(-6.6, -14.0), body(6.4, -14.2), 1.9, 2.2)
    art.fill(DERR_SKIN, trunk)
    folds(body, (
        (-10.6, -4.6, -7.0, -1.4 + sag, -2.4, -2.6), (-1.0, -5.0, 2.4, -2.6 + sag, 5.4, -5.2), (-8.6, 0.0 + sag, -5.0, 1.8 + sag, -2.0, 0.6 + sag),
        (-8.4, -10.6, -6.0, -7.8, -3.0, -8.4), (-4.6, -12.0, -1.6, -9.8, 1.8, -11.4), (-7.4, -15.4, -5.4, -13.4, -2.8, -14.2), (-3.2, -17.2, -0.6, -15.2, 1.8, -16.6),
        (-6.2, -19.4, -4.4, -17.8, -2.0, -18.6), (10.0, -4.4, 7.4, -1.2, 3.8, -0.6), (8.6, -9.4, 7.4, -6.8, 5.0, -6.4), (0.8, -1.0 + sag, 3.0, 0.6 + sag, 5.4, -0.2 + sag)))
    art.stroke(DERR_LIGHT, shape(body, [("M", -7.6, -14.2), ("Q", -8.0, -12.2, -8.0, -11.4)]) + shape(body, [("M", -9.8, -8.0), ("Q", -10.4, -5.2, -9.8, -2.6)]), 0.8, 0.7)

    arm((3.4, -16.5), 2 + 15 * waddle, DERR_SKIN)

    # The head: one big dome, wider than its shoulders, narrowing to a small, worried face.
    skull = shape(head, [
        ("M", 5.4, 1.4), ("C", 11.6, -1.2, 14.6, -7.6, 14.2, -14.6), ("C", 13.8, -24.8, 7.0, -31.6, -1.4, -31.8), ("C", -9.8, -31.8, -15.8, -25.2, -16.0, -16.6),
        ("C", -16.2, -12.4, -15.0, -9.6, -14.6, -6.8), ("C", -14.2, -2.0, -10.0, 1.8, -4.6, 2.4), ("Q", 1.4, 3.0, 5.4, 1.4), ("Z",),
    ])
    # Jowls, hanging over what neck it has.
    skull += capsule(head(-9.6, 0.2 + 0.6 * sag), head(3.6, 1.6 + 0.6 * sag), 2.4, 3.2)
    art.stroke(DERR_FOLD, shape(head, [("M", 7.0, 3.2), ("Q", 0.0, 6.4, -10.4, 2.8)]), 1.2, 0.8)
    art.fill(DERR_SKIN, skull)
    folds(head, (
        (-13.6, -21.2, -10.6, -23.6, -6.4, -22.6), (-5.0, -23.6, -1.6, -24.8, 2.6, -22.0), (-11.2, -25.6, -7.4, -27.6, -3.6, -26.4), (-13.8, -4.4, -11.6, -3.2, -10.6, -4.6), (-1.6, -7.0, 0.6, -4.2, -0.6, -1.0),
        (1.2, -8.0, 3.8, -4.4, 2.0, -0.6), (-9.8, 0.2, -5.6, 2.2, -1.4, 0.8), (3.8, -9.4, 6.4, -5.0, 4.4, 0.4), (-9.6, -28.4, -5.4, -30.0, -1.0, -29.0),
        (3.4, -23.2, 6.6, -22.4, 8.2, -20.6), (3.0, -26.8, 6.8, -25.6, 9.2, -23.0), (-13.0, -1.8, -12.2, -0.4, -10.8, -0.2)))
    art.stroke(DERR_LIGHT, shape(head, [("M", -13.6, -22.6), ("C", -11.4, -28.0, -6.6, -30.6, -1.4, -30.4)]), 0.9, 0.75)

    # Holes for eyes, with a clear film that slides across them now and then.
    blink = smooth(0.80, 1.0, math.sin(phase - 0.9))
    for x, y, rx, ry in ((-11.8, -13.0, 2.9, 3.9), (-2.6, -12.8, 4.1, 4.5)):
        def oval(kx, ky, dy=0.0, x=x, y=y, rx=rx, ry=ry):
            return spline([head(x + rx * kx * math.cos(a), y + dy + ry * ky * math.sin(a)) for a in (i * math.pi / 6 for i in range(12))])

        art.fill(DERR_FOLD, oval(1.28, 1.24), 0.55)
        art.fill(DERR_HOLE, oval(1.0, 1.0))
        art.fill(DERR_FILM, oval(0.94, 0.94), 0.10 + 0.55 * blink)
        # The film catches the light in one curved gleam, with nothing behind it.
        art.stroke(DERR_FILM, shape(head, [("M", x - rx * 0.72, y + ry * 0.05), ("Q", x - rx * 0.66, y - ry * 0.72, x + rx * 0.05, y - ry * 0.76)]), 0.75, 0.85)
        art.stroke(DERR_FILM, shape(head, [("M", x + rx * 0.2, y + ry * 0.74), ("Q", x + rx * 0.58, y + ry * 0.6, x + rx * 0.7, y + ry * 0.2)]), 0.45, 0.5)
        art.stroke(DERR_FOLD, shape(head, [("M", x - rx * 1.1, y + ry * 1.28), ("Q", x, y + ry * 1.62, x + rx * 1.1, y + ry * 1.2)]), 0.55, 0.7)
    # A pinched brow, two slits for a nose, and a small mouth with nothing to say.
    folds(head, ((-14.4, -18.0, -12.4, -19.6, -9.6, -18.8), (-6.4, -18.9, -2.4, -20.4, 1.6, -17.4)), 0.9, 0.85)
    folds(head, ((-9.6, -9.6, -9.9, -8.2, -9.4, -7.2), (-7.5, -9.6, -7.2, -8.2, -7.6, -7.2)), 0.8, 1.0)
    folds(head, ((-11.4, -2.6, -8.4, -4.4, -5.2, -2.8),), 0.8, 0.95)

    ear((8.4, -19.5), -7 + flop, 27, 1.0, True)
    return art


# ---- El Reno Chicken Man -------------------------------------------------------------------------------
# El Reno, Oklahoma, December 1970: something on all fours tore into a chicken coop and left the print of an ape's hand
# on the door, seven inches by five, with a crooked thumb. Nobody saw it. It was after chickens and isn't one itself, so
# this is an ape on four legs, palms flat on the ground, with somebody's feathers stuck all over it.

CHKN = "#4B3E37"
CHKN_FAR = "#332A26"
CHKN_LIT = "#75655A"
CHKN_SHADE = "#2B2320"
CHKN_SKIN = "#A58A76"
CHKN_SKIN_FAR = "#6F5C4F"
CHKN_CREASE = "#5D4A3F"
CHKN_LIP = "#8A7161"
CHKN_EYE = "#E8A33C"
CHKN_PLUME = "#EDE6D6"
CHKN_QUILL = "#B9AD97"

CHKN_STEP, CHKN_DUTY = 21.0, 0.62  # How far a planted hand or foot rides back, and for how much of the cycle.


def feather(art, at, angle, size, alpha=1.0):
    """A small white hen's feather, by its quill end. `angle` is the way it lies, as for `ray`."""
    fr = Frame(at, -angle)
    # Long and bowed, with a rounded tip, and a split in the vane.
    art.fill(CHKN_PLUME, shape(fr, [
        ("M", 0.02 * size, 0.1 * size), ("C", -0.2 * size, 0.24 * size, -0.24 * size, 0.7 * size, 0.0, 0.98 * size), ("C", 0.08 * size, 1.06 * size, 0.2 * size, 1.02 * size, 0.22 * size, 0.92 * size),
        ("C", 0.26 * size, 0.8 * size, 0.25 * size, 0.68 * size, 0.22 * size, 0.58 * size), ("L", 0.07 * size, 0.54 * size), ("L", 0.2 * size, 0.48 * size), ("C", 0.2 * size, 0.32 * size, 0.14 * size, 0.2 * size, 0.02 * size, 0.1 * size), ("Z",)]), alpha)
    art.stroke(CHKN_QUILL, shape(fr, [("M", 0, -0.16 * size), ("Q", -0.04 * size, 0.4 * size, 0.09 * size, 0.92 * size)]), 0.4, alpha)


def set_down(at, angle, soles):
    """`at`, raised or lowered so a hand or foot tipped to `angle` never goes under the ground, or hovers when flat."""
    fr = Frame(at, angle)
    low = max(fr(x, y)[1] + r for x, y, r in soles)
    return (at[0], at[1] + min(GROUND - low, 0.0))


def el_reno_chicken_man(phase):
    art = Art()
    rise = 0.9 * math.sin(2 * phase + 0.6)
    body = Frame((50, 59 + rise), 1.4 * math.sin(2 * phase))
    head = Frame(body(-26.5, -13.5), 5 + 3.0 * math.sin(2 * phase - 0.6))
    sway = math.sin(2 * phase - 1.0)

    def arm(root, turn, color, skin, near):
        """A long arm, set down on the flat of its hand."""
        off, lift = foot_cycle(turn, CHKN_STEP, 6.0, CHKN_DUTY)
        up = lift / 6.0
        wrist = (root[0] - 1.0 - off, GROUND - 4.1 - lift)
        wrist = set_down(wrist, 52 * up, ((-12.6, 1.6, 1.1), (-10.4, 3.1, 1.1), (1.0, 4.2, 0.0)))
        elbow = reach(root, wrist, 21.5, 20.5, 1.0)
        # The fingers trail as the hand comes up, and it lands flat.
        hand = Frame(wrist, 52 * up)
        for i, (x, y, r) in enumerate(((-11.4, 0.8, 0.95), (-12.6, 1.6, 1.05), (-12.2, 2.4, 1.1), (-10.4, 3.1, 1.1))):
            finger = capsule(hand(-4.6, 1.0 + 0.55 * i), hand(x, y), r + 0.25, r)
            art.stroke(CHKN_CREASE, finger, 0.7, 0.9)
            art.fill(skin, finger)
        art.fill(skin, shape(hand, [
            ("M", 2.9, -3.0), ("C", 3.6, 0.6, 3.4, 4.2, 1.0, 4.2), ("L", -5.4, 4.2), ("C", -7.0, 3.4, -7.0, 0.8, -5.4, 0.0), ("C", -4.0, -0.8, -3.2, -1.8, -2.8, -3.4), ("Z",)]))
        art.stroke(CHKN_CREASE, shape(hand, [("M", -4.2, 0.4), ("Q", -4.8, 1.0, -4.8, 1.8)]) + shape(hand, [("M", -2.6, -0.6), ("Q", -0.4, 0.6, 2.0, -0.2)]), 0.5, 0.8)
        if not near:
            # The crooked thumb is on the inside, so it's the far hand that shows it.
            thumb = capsule(hand(-0.4, 1.6), hand(-3.6, 3.0), 1.4, 1.2) + capsule(hand(-3.6, 3.0), hand(-6.6, 1.0), 1.2, 0.85)
            art.stroke(CHKN_CREASE, thumb, 0.6, 0.9)
            art.fill(skin, thumb)
        f1, s1 = locks(root, elbow, 5, 8.0, side=1, width=2.4, t0=0.35, t1=1.0, sway=sway, seed=3, out=0.3, inset=3.4)
        f2, s2 = locks(elbow, wrist, 6, 9.0, side=1, width=2.3, t0=0.0, t1=0.72, sway=sway, seed=5, out=0.35, inset=2.4)
        f3, s3 = locks(elbow, wrist, 4, 5.0, side=-1, width=2.0, t0=0.1, t1=0.8, sway=sway, seed=8, out=0.12, inset=2.6)
        end = (wrist[0] + (elbow[0] - wrist[0]) * 0.05, wrist[1] + (elbow[1] - wrist[1]) * 0.05)
        limb = capsule(root, elbow, 8.0, 5.6) + capsule(elbow, end, 5.6, 3.5) + f1 + f2 + f3
        if near:
            art.stroke(CHKN_SHADE, limb, 0.9, 0.8)
        art.fill(color, limb)
        art.stroke(CHKN_LIT, s1 + s2 + s3, 0.45, 0.6 if near else 0.3)
        return elbow

    def leg(root, turn, color, skin, near):
        """A short, bowed leg on a flat foot, with a big toe that stands off like a thumb."""
        off, lift = foot_cycle(turn, CHKN_STEP, 5.0, CHKN_DUTY)
        up = lift / 5.0
        t = (turn / (2 * math.pi)) % 1.0
        # The heel comes up first at the end of the stride, and the toes hang until it lands.
        push = smooth(CHKN_DUTY * 0.7, CHKN_DUTY, t) * (1 - smooth(CHKN_DUTY, 1.0, t))
        ankle = (root[0] + 2.4 - off, GROUND - 4.5 - lift - 2.0 * push)
        ankle = set_down(ankle, 30 * push + 14 * up, ((-10.6, 2.4, 1.0), (-8.8, 3.6, 1.05), (2.4, 4.6, 0.0)))
        knee = reach(root, ankle, 16.0, 15.0, -1.0)
        foot = Frame(ankle, 30 * push + 14 * up)
        for i, (x, y, r) in enumerate(((-10.0, 1.6, 0.95), (-10.6, 2.4, 1.0), (-10.0, 3.1, 1.05), (-8.8, 3.6, 1.05))):
            toe = capsule(foot(-5.0, 1.6 + 0.5 * i), foot(x, y), r + 0.2, r)
            art.stroke(CHKN_CREASE, toe, 0.7, 0.9)
            art.fill(skin, toe)
        art.fill(skin, shape(foot, [
            ("M", 3.2, -4.0), ("C", 4.4, -1.4, 5.4, 1.8, 4.4, 3.8), ("Q", 3.8, 4.7, 2.4, 4.6), ("L", -5.4, 4.6), ("C", -7.0, 4.2, -7.0, 1.8, -5.4, 0.9), ("C", -3.6, 0.2, -3.0, -1.6, -3.2, -4.0), ("Z",)]))
        big = capsule(foot(-2.6, 2.6), foot(-7.0, 2.4), 1.6, 1.3)
        if not near:
            art.stroke(CHKN_CREASE, big, 0.6, 0.9)
            art.fill(skin, big)
        f1, s1 = locks(root, knee, 4, 7.0, side=1, width=2.4, t0=0.3, t1=0.95, sway=sway, seed=12, out=0.3, inset=4.6)
        f2, s2 = locks(knee, ankle, 5, 7.0, side=1, width=2.3, t0=0.0, t1=0.75, sway=sway, seed=14, out=0.3, inset=3.0)
        f3, s3 = locks(knee, ankle, 3, 5.0, side=-1, width=2.0, t0=0.2, t1=0.8, sway=sway, seed=16, out=0.12, inset=2.8)
        end = (ankle[0] + (knee[0] - ankle[0]) * 0.08, ankle[1] + (knee[1] - ankle[1]) * 0.08)
        art.fill(color, capsule(root, knee, 9.6, 6.2) + capsule(knee, end, 6.2, 4.0) + f1 + f2 + f3)
        art.stroke(CHKN_LIT, s1 + s2 + s3, 0.45, 0.6 if near else 0.3)

    sh, hp = body(-15.5, -4.5), body(16.5, 6.0)
    arm((sh[0] - 3.0, sh[1] + 0.5), phase + math.pi, CHKN_FAR, CHKN_SKIN_FAR, False)
    leg((hp[0] - 2.0, hp[1]), phase, CHKN_FAR, CHKN_SKIN_FAR, False)

    # One outline: the crown runs into high shoulders, the back slopes to a low rump, and the belly hangs between.
    belly = 0.6 * math.sin(2 * phase + 1.4)
    trunk = spline([
        head(-2, -10.5), head(6, -11.5), body(-17, -23.5), body(-9, -23.0), body(1, -17.5), body(12, -11.5), body(21, -5.5), body(26, 3), body(25, 11), body(18, 15),
        body(8, 13.5 + belly), body(-2, 13.8 + belly), body(-11, 11.0), body(-19, 7.0), body(-24, 1.0), head(1, 9),
    ])
    hang = "".join(fur_clump(body(-15 + 32 * i / 10, 9.6 + 1.6 * math.sin(math.pi * i / 10)), -6 + 4 * sway, 5.6 + 3.0 * jitter(i, 5), 2.2) for i in range(11))
    hang += "".join(fur_clump(body(23.6 - 0.2 * i, -3 + 3.6 * i), -30 + 4 * i + 4 * sway, 5.0 + 2.0 * jitter(i, 6), 2.6) for i in range(5))
    # Hackles over the shoulders.
    hang += "".join(fur_clump(body(-14 + 4.0 * i, -21.0 + 0.42 * i * i), -74 + 5 * i + 4 * sway, 5.4 + 1.8 * jitter(i, 9), 2.4, curl=10) for i in range(6))
    hang += "".join(fur_clump(body(6 + 3.8 * i, -13.6 + 2.0 * i), -58 + 6 * i + 4 * sway, 5.0 + 2.0 * jitter(i, 12), 2.4, curl=8) for i in range(5))
    art.fill(CHKN, trunk + hang)
    for row, (y, color) in enumerate(((-14.5, CHKN_LIT), (-9, CHKN_SHADE), (-3.5, CHKN_LIT), (2.5, CHKN_SHADE), (7.5, CHKN_LIT))):
        hairs = ""
        for i in range(7):
            x0, y0 = -8 + 4.3 * (i + 0.7 * jitter(i, row + 20)), y + 0.42 * (4.3 * i) * (1 if row < 3 else 0.35) + 2.4 * jitter(i, row + 30)
            if x0 > 19:
                continue
            ln = 3.4 + 2.2 * jitter(i, row)
            hairs += shape(body, [("M", x0, y0), ("Q", x0 + ln * 0.6, y0 + ln * 0.2, x0 + ln * 0.8, y0 + ln * (0.6 + 0.1 * row))])
        art.stroke(color, hairs, 0.6, 0.6)

    leg(hp, phase + math.pi, CHKN, CHKN_SKIN, True)
    arm(sh, phase, CHKN, CHKN_SKIN, True)

    # The head: "it resembles a gorilla, but it's more like a man". An ape's brow, jaw and long lip, with a man's nose
    # between them, a small ear, and a beard.
    skull = spline([head(9, -7), head(4, -12.8), head(-2.6, -14.0), head(-7.6, -11.0), head(-8.8, -5), head(-7, 5), head(-3, 11), head(5, 11), head(10, 3)])
    whisk = "".join(fur_clump(head(-9.4 + 2.3 * i, 7.0 - 0.1 * i * i), 14 - 6 * i + 5 * sway, 6.6 + 3.4 * jitter(i, 41), 2.1) for i in range(8))
    crest = "".join(fur_clump(head(-6.0 + 3.6 * i, -10.6 - 0.5 * i + 0.4 * i * i), -92 + 10 * i + 4 * sway, 5.0 + 2.0 * jitter(i, 44), 2.4, curl=14) for i in range(5))
    art.fill(CHKN, skull + whisk + crest)
    art.fill(CHKN_SKIN, shape(head, [
        ("M", -3.8, -9.8), ("C", -6.4, -11.4, -9.4, -10.6, -10.4, -8.4), ("C", -10.9, -7.2, -10.2, -6.0, -10.2, -5.0), ("C", -10.8, -3.0, -13.2, -1.2, -13.8, 0.4),
        ("C", -14.2, 1.6, -13.4, 2.2, -12.4, 2.3), ("C", -13.8, 3.2, -14.4, 4.4, -14.0, 5.6), ("C", -13.6, 6.6, -12.4, 7.2, -11.2, 7.4), ("L", -6.0, 7.0), ("C", -3.4, 5.4, -2.2, 3.4, -2.2, 0.6),
        ("C", -1.6, -3.4, -1.6, -8.0, -3.8, -9.8), ("Z",)]))
    # The beard grows up over the chin and along the jaw.
    beard = "".join(fur_clump(head(-11.6 + 1.9 * i, 7.4 - 0.16 * i * i), 20 - 7 * i + 5 * sway, 5.0 + 2.6 * jitter(i, 47), 1.7) for i in range(6))
    art.fill(CHKN, shape(head, [("M", -13.4, 6.6), ("C", -11.0, 8.4, -7.0, 8.0, -4.4, 5.0), ("L", -1.8, -1.0), ("L", 1.0, 6.0), ("L", -5.0, 11.0), ("L", -11.0, 10.4), ("C", -13.0, 9.6, -13.8, 8.2, -13.4, 6.6), ("Z",)]) + beard)
    art.stroke(CHKN_LIT, "".join(shape(head, [("M", -10.6 + 2.2 * i, 8.6 - 0.5 * i), ("Q", -10.4 + 2.5 * i, 10.4 - 0.5 * i, -9.7 + 2.7 * i, 12.0 - 0.5 * i)]) for i in range(4)), 0.45, 0.7)
    art.stroke(CHKN_SHADE, shape(head, [("M", -13.9, 5.7), ("C", -11.6, 6.7, -8.6, 6.6, -6.0, 5.0)]), 0.8)
    # The wing of the nose, the fold beside the lip, and the bag under the eye.
    art.stroke(CHKN_CREASE, shape(head, [("M", -10.6, 0.2), ("C", -9.4, 0.4, -9.4, 2.2, -10.8, 2.2)]) + shape(head, [("M", -9.2, 0.0), ("Q", -7.2, 1.8, -6.6, 4.2)])
               + shape(head, [("M", -8.4, -3.0), ("Q", -6.2, -2.0, -4.6, -3.2)]) + shape(head, [("M", -8.0, -1.9), ("Q", -6.2, -1.2, -5.0, -1.9)]), 0.5, 0.8)
    art.fill(CHKN_SHADE, shape(head, [("M", -12.6, 1.9), ("Q", -11.8, 0.9, -10.9, 1.6), ("Q", -11.6, 2.3, -12.6, 1.9), ("Z",)]))
    # A heavy brow, and a small, deep, guilty eye.
    art.fill(CHKN_CREASE, spline([head(-9.4, -6.4), head(-7.6, -7.8), head(-5.2, -7.2), head(-4.8, -5.2), head(-6.8, -4.2), head(-8.8, -4.8)]), 0.8)
    eyes(art, CHKN_EYE, [head(-7.3, -5.8)], 1.35, 0.7)
    art.fill("#1A1210", circle(head(-7.6, -5.8), 0.55))
    art.fill(CHKN_SKIN, shape(head, [("M", -11.0, -7.6), ("C", -10.2, -10.0, -5.8, -10.2, -3.4, -7.8), ("C", -5.4, -8.0, -8.0, -7.9, -11.0, -7.6), ("Z",)]))
    art.fill(CHKN_SHADE, shape(head, [("M", -11.0, -7.7), ("C", -9.2, -9.1, -5.8, -9.2, -3.2, -7.2), ("C", -5.6, -7.7, -8.0, -7.6, -11.0, -7.7), ("Z",)]))
    ear = spline([head(1.8, -5.0), head(3.6, -7.2), head(6.2, -6.4), head(6.9, -3.6), head(5.5, -0.6), head(3.2, 0.2), head(2.0, -2.0)])
    art.stroke(CHKN_SHADE, ear, 0.8, 0.8)
    art.fill(CHKN_SKIN, ear)
    art.stroke(CHKN_CREASE, shape(head, [("M", 3.3, -5.0), ("C", 5.4, -5.8, 5.9, -3.4, 4.6, -1.8)]), 0.55, 0.85)
    art.fill(CHKN, "".join(fur_clump(head(4.4 + 1.2 * i, -8.4 + 0.7 * i), -20 - 12 * i + 5 * sway, 4.2 + 1.0 * i, 1.7) for i in range(3)))
    art.stroke(CHKN_LIT, shape(head, [("M", -5.8, -12.4), ("C", -2.4, -14.4, 2, -13.8, 6, -10.8)]), 0.7, 0.6)

    # The evidence. One sticks out of the corner of its mouth.
    feather(art, head(-9.0, 6.0), -14 + 5 * sway, 8.6)
    for (x, y), a, s in (((-12, -20), -112, 8.4), ((2, -13), -72, 7.2), ((16, -4), -50, 8.6), ((-3, 2), -24, 7.0), ((9, 5), -40, 6.6)):
        feather(art, body(x, y), a + 7 * math.sin(2 * phase - x * 0.2), s)
    # And one has worked loose, and rocks its way down to the ground behind.
    t = (phase / (2 * math.pi)) % 1.0
    feather(art, (84 + 4.5 * math.sin(4 * math.pi * t) + 5 * t, 56 + 34 * t), 70 * math.cos(4 * math.pi * t), 7.2, min(1.0, 6 * t, 6 * (1 - t)))
    return art


# ---- Lake Kampeska Monster ----------------------------------------------------------------------------
# Watertown, South Dakota. In 1888 it broke up a picnic: "lizard-like", scaly, with a fluked tail and a "crested head as
# large as a yearling calf". "Opening its awful jaws" it "uttered the most unearthly laugh that ever broke on mortal
# ears". So it swims with its head thrown back, laughing. The colors and the humps are
# ours.

KAMP_SKIN = "#2F4C6E"
KAMP_DARK = "#1D3149"
KAMP_LIT = "#6F93B4"
KAMP_BELLY = "#CDBE94"
KAMP_CREASE = "#9C8C66"
KAMP_CREST = "#C4823A"
KAMP_CREST_FAR = "#8A5A2C"
KAMP_RAY = "#6B431F"
KAMP_MOUTH = "#5E2030"
KAMP_TONGUE = "#C2606A"
KAMP_TOOTH = "#EDE6D0"
KAMP_EYE = "#F2C14A"


def lake_kampeska_monster(phase):
    art = Art()
    water = SERPENT_WATER
    floor = water + 1.0

    def dip(p):
        return p[0], min(p[1], floor)

    # Three laughs to a cycle, the first the biggest, and the head thrown back a little with each.
    ha = 0.5 + 0.5 * math.cos(3 * phase)
    big = 0.7 + 0.3 * math.cos(phase - 0.3)
    laugh = ha * big
    bob = math.sin(phase - 0.6)
    pitch = -13 - 7 * laugh + 2 * bob
    neck = Frame((29.5, 47.5 - 0.9 * bob - 0.7 * laugh), pitch)

    # The spine: down the neck and under, then humps that travel back, then the root of the tail coming up.
    def wave(x):
        return 71.5 - 8.2 * smooth(43, 52, x) * math.cos(2 * math.pi * (x - 57) / 22.0 - phase)

    flick = math.sin(phase - 3.9)
    pts = [neck(-1, 0.5), neck(5.0, 3.5), (37.5, 57 - 0.6 * bob), (39.0, 66), (42.5, 74)]
    pts += [(x, wave(x)) for x in range(47, 80, 4)]
    pts += [(83.5, 74), (87.2, 67), (88.6 + 0.4 * flick, 58), (88.8 + 1.4 * flick, 49.5)]
    radii = [7.0, 7.4, 7.4, 7.6, 7.4] + [7.2 - 0.3 * i for i in range(9)] + [4.2, 3.2, 2.3, 1.7]
    body = tube(pts, radii, 150)
    last = len(body) - 1

    def at(k, off):
        (x, y), (nx, ny), r = body[k]
        return x + nx * r * off, y + ny * r * off

    # The flukes, seen from a little behind: two broad lobes that curl as the tail comes over.
    tip = body[last][0]
    tail = Frame(tip, 7 * flick)
    curl = 2.4 * math.sin(phase - 4.6)

    def lobe(side):
        return shape(tail, [
            ("M", 0, 3.4), ("C", 1.8 * side, 1.0, 5.0 * side, -2.4 + 0.3 * curl, 10.4 * side, -6.6 + curl), ("C", 8.6 * side, -7.6 + curl, 4.4 * side, -7.0 + 0.4 * curl, 1.5 * side, -4.0),
            ("Q", 0.6 * side, -3.2, 0, -2.6), ("Z",)])

    art.fill(KAMP_SKIN, lobe(-1) + lobe(1))
    art.fill(KAMP_DARK, shape(tail, [("M", 0, 3.4), ("C", 1.8, 1.0, 5.0, -2.4 + 0.3 * curl, 10.4, -6.6 + curl), ("C", 6.0, -4.4 + 0.6 * curl, 2.6, -1.6, 0, -2.6), ("Z",)]), 0.55)
    art.stroke(KAMP_LIT, "".join(shape(tail, [("M", 0.8 * s, 0.4), ("Q", 3.6 * s, -2.8 + 0.2 * curl, 7.6 * s, -5.4 + 0.8 * curl)]) for s in (-1, 1)), 0.5, 0.6)

    # The crest: a tall sail on the head that runs on as a low, notched ridge down the neck and over the humps.
    ridge, rays = "", ""
    for k in range(8, last - 22, 5):
        p, q = at(k - 3, 0.9), at(k + 3, 0.9)
        (x, y), (nx, ny), r = body[k]
        h = 1.4 + 3.4 * (1 - smooth(6, 40, k))
        if y - r < water - 1.5:
            peak = (x + nx * (r + h) - ny * 1.8, y + ny * (r + h) + nx * 1.8)
            ridge += path([("M", *dip(p)), ("Q", *dip((x + nx * (r + h * 0.7), y + ny * (r + h * 0.7))), *dip(peak)), ("L", *dip(q)), ("Z",)])
    art.fill(KAMP_CREST, ridge)

    # The back is worked out finer than the spine, or the tops of the humps come out faceted.
    back = []
    for k in range(last):
        (x0, y0), (a0, b0), r0 = body[k]
        (x1, y1), (a1, b1), r1 = body[k + 1]
        for s in range(4):
            u = s / 4
            nx, ny, r = a0 + (a1 - a0) * u, b0 + (b1 - b0) * u, r0 + (r1 - r0) * u
            n = math.hypot(nx, ny) or 1
            back.append(dip((x0 + (x1 - x0) * u + nx / n * r, y0 + (y1 - y0) * u + ny / n * r)))
    art.fill(KAMP_SKIN, poly([*back, dip(at(last, 1))] + [dip(at(k, -1)) for k in reversed(range(last + 1))]))
    # The pale throat and belly, with the broad plates of a snake's.
    pale = [k for k in range(last) if k < 46]  # Only the neck shows its underside. The humps are all back.
    art.fill(KAMP_BELLY, poly([dip(at(k, -0.42 - 0.5 * smooth(34, 45, k))) for k in pale] + [dip(at(k, -1)) for k in reversed(pale)]))
    plates = ""
    for k in range(5, 36, 3):
        a, b = at(k, -0.46), at(k, -0.98)
        if max(a[1], b[1]) < water:
            plates += path([("M", *a), ("L", *b)])
    art.stroke(KAMP_CREASE, plates, 0.5, 0.8)
    # Scales, in rows that lean the way the body runs.
    flat, bright = "", ""
    for k in range(5, last - 10, 4):
        for j, off in enumerate((0.7, 0.36, 0.02, -0.28)):
            kk = k + (2 if j % 2 else 0)
            p = at(kk, off)
            if p[1] > water - 1.2 or (off < 0.3 and 44 < k < last - 28):
                continue
            nx, ny = body[kk][1]
            tx, ty = -ny, nx
            s = 1.3 * body[kk][2] / 7
            arc = path([("M", p[0] - nx * s, p[1] - ny * s), ("Q", p[0] + tx * s * 1.6, p[1] + ty * s * 1.6, p[0] + nx * s, p[1] + ny * s)])
            if off > 0.3 and (kk * 7 + j * 5) % 4 == 0:
                bright += arc
            else:
                flat += arc
    art.stroke(KAMP_DARK, flat, 0.55, 0.8)
    art.stroke(KAMP_LIT, bright, 0.6, 0.8)

    head = Frame(neck(-1.5, -1.5), pitch)
    gape = 20 + 17 * laugh
    jaw = Frame(head(0.5, 3.0), pitch + gape)

    # The sail on the head stands up as it laughs.
    fan = Frame(head(1.5, -5.0), pitch - 3 * laugh)
    tips = []
    for i in range(6):
        ang = math.radians(-34 + 24 * i)
        ln = (8.4, 11.2, 12.2, 11.4, 9.8, 7.4)[i]
        tips.append((math.sin(ang) * ln, -math.cos(ang) * ln))
    edge = [("M", -6.0, -1.0), ("L", *tips[0])]
    for a, b in zip(tips, tips[1:]):
        edge.append(("Q", (a[0] + b[0]) * 0.38, (a[1] + b[1]) * 0.38, *b))
    edge += [("L", 5.0, 5.0), ("L", -2.0, 4.0), ("Z",)]
    art.fill(KAMP_CREST, shape(fan, edge))
    art.stroke(KAMP_RAY, "".join(shape(fan, [("M", 0.12 * x, 0.12 * y), ("Q", 0.5 * x + 0.5, 0.5 * y, 0.95 * x, 0.95 * y)]) for x, y in tips), 0.7, 0.9)

    # Inside the mouth, then the lower jaw, then the skull over both.
    art.fill(KAMP_MOUTH, path([("M", *head(4.0, -1.0)), ("L", *head(-14.0, 0.0)), ("Q", *head(-7.0, 3.4), *jaw(-10.5, 0.6)), ("L", *jaw(3.0, 2.0)), ("Z",)]))
    lick = 1.4 * laugh
    art.fill(KAMP_TONGUE, shape(jaw, [("M", -0.5, 0.6), ("C", -3.5, -2.8 - lick, -8.0, -3.0 - lick, -12.0, -1.2 - lick), ("C", -13.4, -0.4 - lick, -13.0, 0.8, -11.4, 0.8), ("Z",)]))
    art.fill(KAMP_TOOTH, "".join(poly([jaw(-15.8 + 2.3 * i, 0.5), jaw(-15.4 + 2.3 * i, -1.9 + 0.12 * i), jaw(-14.2 + 2.3 * i, 0.5)]) for i in range(6)))
    art.fill(KAMP_SKIN, shape(jaw, [
        ("M", 3.4, -1.4), ("C", 0.4, 0.6, -6.0, 0.4, -15.6, -0.2), ("C", -17.8, 0.0, -18.0, 2.4, -16.2, 3.4), ("C", -11.0, 5.2, -4.0, 6.6, 4.0, 6.4), ("C", 6.4, 4.0, 6.0, 0.0, 3.4, -1.4), ("Z",)]))
    art.fill(KAMP_BELLY, shape(jaw, [("M", -17.2, 2.4), ("C", -12.0, 3.4, -5.0, 4.2, 1.6, 4.4), ("L", 4.0, 6.6), ("C", -4.0, 6.7, -11.0, 5.3, -16.2, 3.4), ("Z",)]))
    art.fill(KAMP_TOOTH, "".join(poly([head(-17.2 + 2.2 * i, 0.2 + 0.08 * i), head(-16.2 + 2.2 * i, 2.7 - 0.1 * i), head(-15.4 + 2.2 * i, 0.2 + 0.08 * i)]) for i in range(7)))
    art.fill(KAMP_SKIN, shape(head, [
        ("M", 7.0, 4.0), ("C", 8.6, -2.0, 6.0, -7.4, 0.0, -8.4), ("C", -3.0, -8.9, -5.6, -8.6, -7.4, -7.4), ("C", -9.6, -5.8, -12.6, -5.2, -16.0, -5.2), ("C", -19.4, -5.0, -20.6, -2.6, -19.6, -0.6),
        ("C", -19.0, 0.8, -17.6, 1.0, -16.0, 0.8), ("C", -10.0, 0.2, -5.4, 1.6, -1.6, 0.0), ("C", 0.0, -0.8, 1.6, -0.6, 2.0, 0.8), ("C", 2.4, 3.0, 4.0, 5.0, 7.0, 4.0), ("Z",)]))
    # The corner of the mouth runs up into a grin, and the cheek bunches over it.
    art.stroke(KAMP_DARK, shape(head, [("M", -16.8, 0.9), ("C", -10.4, 0.3, -5.6, 1.7, -1.6, 0.1), ("C", 0.4, -0.9, 1.8, -1.4, 2.4, -3.0)]) + shape(head, [("M", 1.0, 0.8), ("Q", 3.4, 0.4, 3.8, -1.8)]), 0.7, 0.9)
    art.fill(KAMP_DARK, circle(head(-17.4, -3.2), 0.8))
    art.stroke(KAMP_DARK, "".join(shape(head, [("M", x, y), ("Q", x + 1.0, y + 0.8, x + 0.2, y + 1.8)]) for x, y in ((-13.6, -4.0), (-11.0, -3.6), (-12.4, -1.8), (-9.4, -1.6), (4.0, -4.6), (5.4, -2.2), (2.2, -6.4))), 0.5, 0.8)
    # The eye: a heavy lid above, and a fold below that screws it shut at the top of each laugh.
    eyes(art, KAMP_EYE, [head(-4.6, -4.8)], 2.0, 1.15)
    art.fill(KAMP_DARK, circle(head(-5.0, -4.8), 0.62))
    art.fill(KAMP_SKIN, shape(head, [("M", -7.8, -3.7), ("Q", -4.8, -3.6 - 4.4 * ha, -1.6, -3.6), ("L", -2.4, -1.8), ("L", -7.0, -2.0), ("Z",)]))
    art.stroke(KAMP_DARK, shape(head, [("M", -7.6, -3.6), ("Q", -4.8, -3.5 - 4.4 * ha, -1.6, -3.5)]), 0.55, 0.9)
    art.fill(KAMP_SKIN, shape(head, [("M", -8.2, -6.0), ("C", -7.0, -8.2, -3.2, -8.8, -1.0, -6.0), ("L", -1.4, -5.2), ("Q", -4.4, -7.0, -7.6, -5.4), ("Z",)]))
    art.stroke(KAMP_DARK, shape(head, [("M", -8.0, -5.4), ("Q", -4.4, -7.2, -1.2, -5.0)]), 0.9, 0.95)
    art.stroke(KAMP_LIT, shape(head, [("M", -17.6, -4.6), ("C", -13.0, -5.0, -10.0, -5.6, -7.8, -7.0), ("C", -5.6, -8.4, -3.0, -8.5, -0.6, -8.0)]), 0.7, 0.7)

    # Where the body meets the water, whatever parts of it are up.
    wet = [k for k in range(20, last - 4) if at(k, -1)[1] >= water - 0.5 and at(k, 1)[1] < water]
    if wet:
        xs = [body[k][0][0] for k in wet]
        wakes(art, phase, min(xs) + 2, 6.5, [(min(xs) + 6, max(xs), 0, 0)])
    return art


# ---- Devil Monkey -------------------------------------------------------------------------------------
# Saltville, Virginia, 1959: "light, taffy-colored hair", "a white blaze running down the neck and underbelly", "two
# strong hind legs" and "shorter front legs or arms". It grabbed at a moving car and left three long scratches. No tail
# was visible, so it has none. The long muzzle, the small pointed ears, the kangaroo's hind feet and the walk on all
# fours are from another family near Saltville. Theirs had a long bare tail.

DEVM = "#C08A55"
DEVM_FAR = "#80593A"
DEVM_LIT = "#E3B884"
DEVM_SHADE = "#7C5435"
DEVM_BLAZE = "#EFE6D2"
DEVM_BLAZE_SHADE = "#C9BBA0"
DEVM_SKIN = "#7A544B"
DEVM_SKIN_FAR = "#4A3431"
DEVM_SKIN_LIT = "#A67C6E"
DEVM_DARK = "#2A1A18"
DEVM_CLAW = "#E9DFC8"
DEVM_EYE = "#FF9A3C"

DEVM_STEP, DEVM_DUTY = 20.0, 0.62  # How far a planted hand or foot rides back, and for how much of the cycle.


def devil_monkey(phase):
    art = Art()
    rise = 0.9 * math.sin(2 * phase + 0.6)
    body = Frame((51, 54 + rise), 2.0 * math.sin(2 * phase))
    head_fr = Frame(body(-23.0, -5.5), 4 + 3.0 * math.sin(2 * phase - 0.6))

    def head(x, y):
        # The muzzle is drawn at a dog's length, then set back to a baboon's.
        return head_fr(x if x > -7 else -7 + (x + 7) * 0.7, y)

    sway = math.sin(2 * phase - 1.0)

    def claws(fr, tips, r):
        d = ""
        for x, y in tips:
            d += path([("M", *fr(x + 0.6, y - r)), ("Q", *fr(x - 2.4, y - r * 0.9), *fr(x - 3.6, y + r * 0.8)), ("Q", *fr(x - 1.8, y + r * 0.2), *fr(x + 0.4, y + r * 0.7)), ("Z",)])
        art.stroke(DEVM_DARK, d, 0.5, 0.7)
        art.fill(DEVM_CLAW, d)

    def arm(root, turn, near):
        color, skin = (DEVM, DEVM_SKIN) if near else (DEVM_FAR, DEVM_SKIN_FAR)
        off, lift = foot_cycle(turn, DEVM_STEP, 6.0, DEVM_DUTY)
        up = lift / 6.0
        turn_ = 48 * up
        wrist = set_down((root[0] - 1.5 - off, GROUND - 3.6 - lift), turn_, ((-8.4, 2.2, 1.1), (-11.4, 2.6, 0.2), (0.8, 3.6, 0.0)))
        elbow = reach(root, wrist, 18.0, 17.0, 1.0)
        hand = Frame(wrist, turn_)
        tips = ((-7.6, 1.0), (-8.6, 1.8), (-7.8, 2.6))
        claws(hand, tips, 0.9)
        for i, (x, y) in enumerate(tips):
            finger = capsule(hand(-3.0, 0.9 + 0.7 * i), hand(x, y), 1.3, 1.05)
            art.stroke(DEVM_DARK, finger, 0.6, 0.8)
            art.fill(skin, finger)
        art.fill(skin, shape(hand, [("M", 2.4, -3.0), ("C", 3.2, 0.4, 3.0, 3.6, 0.8, 3.6), ("L", -3.8, 3.6), ("C", -5.2, 2.8, -5.0, 0.6, -3.8, 0.0), ("C", -2.8, -0.8, -2.4, -1.8, -2.4, -3.2), ("Z",)]))
        f1, s1 = locks(root, elbow, 4, 7.0, side=1, width=2.2, t0=0.35, t1=1.0, sway=sway, seed=3, out=0.35, inset=2.8)
        f2, s2 = locks(elbow, wrist, 5, 7.6, side=1, width=2.0, t0=0.0, t1=0.75, sway=sway, seed=5, out=0.4, inset=2.0)
        end = (wrist[0] + (elbow[0] - wrist[0]) * 0.06, wrist[1] + (elbow[1] - wrist[1]) * 0.06)
        limb = capsule(root, elbow, 6.6, 4.4) + capsule(elbow, end, 4.4, 2.8) + f1 + f2
        if near:
            art.stroke(DEVM_SHADE, limb, 0.8, 0.8)
        art.fill(color, limb)
        if near:
            # No line round the shoulder: the arm grows out of the body.
            art.fill(color, circle((root[0], root[1] - 0.6), 7.4))
            art.stroke(DEVM_SHADE, path([("M", root[0] + 4.6, root[1] - 5.6), ("Q", root[0] + 7.4, root[1] - 1.4, root[0] + 6.0, root[1] + 4.4)]), 0.8, 0.7)
        art.stroke(DEVM_LIT if near else DEVM_SHADE, s1 + s2, 0.45, 0.7)

    def leg(root, turn, near):
        """The strong hind leg: a great thigh, and a long flat foot like a kangaroo's."""
        color, skin = (DEVM, DEVM_SKIN) if near else (DEVM_FAR, DEVM_SKIN_FAR)
        off, lift = foot_cycle(turn, DEVM_STEP, 6.0, DEVM_DUTY)
        up = lift / 6.0
        t = (turn / (2 * math.pi)) % 1.0
        push = smooth(DEVM_DUTY * 0.68, DEVM_DUTY, t) * (1 - smooth(DEVM_DUTY, 1.0, t))
        tilt = 34 * push + 12 * up
        ankle = set_down((root[0] + 7.0 - off, GROUND - 3.8 - lift), tilt, ((-14.4, 2.2, 1.2), (-17.6, 2.6, 0.2), (-12.6, 3.0, 1.2), (2.4, 3.8, 0.0)))
        knee = reach(root, ankle, 23.0, 22.0, -1.0)
        foot = Frame(ankle, tilt)
        tips = ((-13.6, 1.0), (-14.6, 1.8), (-13.6, 2.6))
        claws(foot, tips, 1.0)
        for i, (x, y) in enumerate(tips):
            toe = capsule(foot(-7.6, 0.6 + 0.8 * i), foot(x, y), 1.5, 1.2)
            art.stroke(DEVM_DARK, toe, 0.6, 0.8)
            art.fill(skin, toe)
        art.fill(skin, shape(foot, [("M", 2.8, -3.6), ("C", 4.4, -1.0, 5.0, 1.8, 3.8, 3.2), ("Q", 3.2, 3.9, 2.0, 3.8), ("L", -8.6, 3.8), ("C", -10.2, 3.2, -10.0, 0.8, -8.4, 0.0), ("C", -5.0, -1.0, -3.0, -2.0, -2.8, -3.8), ("Z",)]))
        f1, s1 = locks(root, knee, 4, 7.0, side=1, width=2.4, t0=0.45, t1=1.0, sway=sway, seed=12, out=0.3, inset=5.0)
        f2, s2 = locks(knee, ankle, 5, 6.4, side=1, width=2.1, t0=0.1, t1=0.72, sway=sway, seed=14, out=0.4, inset=2.6)
        end = (ankle[0] + (knee[0] - ankle[0]) * 0.06, ankle[1] + (knee[1] - ankle[1]) * 0.06)
        limb = capsule(root, knee, 12.4, 6.6) + capsule(knee, end, 6.6, 3.2) + f1 + f2
        if near:
            art.stroke(DEVM_SHADE, limb, 0.8, 0.8)
        art.fill(color, limb)
        if near:
            art.fill(color, circle((root[0] + 0.3, root[1] - 0.8), 13.1))
            art.stroke(DEVM_SHADE, path([("M", root[0] - 8.0, root[1] - 8.4), ("C", root[0] - 13.2, root[1] - 3.0, root[0] - 13.0, root[1] + 3.0, root[0] - 11.4, root[1] + 7.4)]), 0.8, 0.75)
            hairs = ""
            for i in range(13):
                a, b = root[0] - 7.5 + 4.6 * (i % 4) + 2.0 * jitter(i, 61), root[1] - 8 + 6.0 * (i // 4) + 2.4 * jitter(i, 62)
                hairs += path([("M", a, b), ("Q", a + 2.2, b + 1.4, a + 2.4, b + 4.2)])
            art.stroke(DEVM_LIT, hairs, 0.6, 0.6)
        art.stroke(DEVM_LIT if near else DEVM_SHADE, s1 + s2, 0.45, 0.7)

    sh, hp = body(-14.5, 1.5), body(14.0, -3.5)
    arm((sh[0] - 3.0, sh[1] + 0.5), phase + math.pi, False)
    leg((hp[0] - 2.5, hp[1] + 0.5), phase, False)

    # One outline, highest at the haunches: down the neck to the low head, and tucked up at the waist.
    belly = 0.6 * math.sin(2 * phase + 1.4)
    trunk = spline([
        head(-1, -8.6), head(6, -9.4), body(-14, -13.0), body(-5, -14.2), body(5, -17.0), body(14, -18.6), body(22, -15.5), body(27, -8), body(26, -1), body(20, 5),
        body(12, 7.0 + belly), body(2, 8.5 + belly), body(-8, 12.0), body(-16, 11.5), body(-22, 7.0), head(1, 8),
    ])
    shag = "".join(fur_clump(body(-15 + 4.4 * i, -11.8 - 0.72 * i), -96 + 2 * i + 4 * sway, 6.2 + 2.6 * jitter(i, 9), 2.1, curl=-10) for i in range(8))
    shag += "".join(fur_clump(body(25.0, -10 + 3.2 * i), -24 + 8 * i + 3 * sway, 3.0 + 0.8 * jitter(i, 6), 2.2) for i in range(4))
    art.fill(DEVM, trunk + shag)
    # The white blaze, down the throat and the chest and on along the belly.
    fringe_ = "".join(fur_clump(body(-20 + 3.5 * i, 7.6 + 3.2 * math.sin(math.pi * min(1, (i + 1.5) / 6)) - (0.55 * max(0, i - 4))), -4 + 4 * sway, 5.4 + 2.6 * jitter(i, 5), 2.1) for i in range(11))
    art.fill(DEVM_BLAZE, shape(body, [("M", -24, 1), ("C", -20, 3.0, -15, 7.0, -8, 8.0), ("C", 0, 7.6, 8, 5.0, 17, 5.4), ("L", 15, 7.4 + belly), ("C", 6, 7.8 + belly, 0, 9.6 + belly, -8, 12.2), ("C", -14, 13.0, -20, 10.0, -24, 5.0), ("Z",)]) + fringe_)
    art.stroke(DEVM_BLAZE_SHADE, "".join(shape(body, [("M", -18 + 3.6 * i, 8.2 + 2.0 * math.sin(math.pi * i / 9)), ("Q", -17.6 + 3.6 * i, 10.0 + 2.0 * math.sin(math.pi * i / 9), -18.4 + 3.6 * i, 12.0 + 2.0 * math.sin(math.pi * i / 9))]) for i in range(9)), 0.5, 0.8)
    for row, (y, color) in enumerate(((-10.5, DEVM_LIT), (-6, DEVM_SHADE), (-1.5, DEVM_LIT), (2.6, DEVM_SHADE))):
        hairs = ""
        for i in range(7):
            x0, y0 = -9 + 4.6 * (i + 0.7 * jitter(i, row + 20)), y - 0.12 * 4.6 * i + 2.2 * jitter(i, row + 30)
            if x0 > 14:
                continue
            ln = 3.4 + 2.2 * jitter(i, row)
            hairs += shape(body, [("M", x0, y0), ("Q", x0 + ln * 0.6, y0 + ln * 0.15, x0 + ln * 0.9, y0 + ln * (0.5 + 0.12 * row))])
        art.stroke(color, hairs, 0.6, 0.65)

    leg(hp, phase + math.pi, True)
    arm(sh, phase, True)

    # The head: a dog's long muzzle on a monkey, bare and dark, in a ruff of hair, with small pointed ears.
    def ear(color):
        art.fill(color, shape(head, [("M", 1.6, -4.4), ("C", 1.4, -7.4, 3.6, -10.4, 7.4, -12.0), ("C", 8.0, -8.6, 7.6, -4.8, 5.4, -2.4), ("C", 3.8, -1.6, 2.0, -2.4, 1.6, -4.4), ("Z",)]))
        art.fill(DEVM_SKIN, shape(head, [("M", 2.7, -4.6), ("C", 2.8, -7.0, 4.4, -9.0, 6.7, -10.2), ("C", 6.9, -7.6, 6.4, -5.0, 4.8, -3.3), ("Z",)]))
        art.stroke(DEVM_DARK, shape(head, [("M", 4.0, -4.6), ("Q", 5.4, -5.6, 5.4, -7.4)]), 0.5, 0.7)

    skull = spline([head(10, -6), head(5, -12.0), head(-1.4, -13.4), head(-6.4, -10.8), head(-7.6, -4), head(-6, 4), head(-1, 8.6), head(6, 8), head(10, 2)])
    ruff = "".join(fur_clump(head(-3.4 + 2.2 * i, 4.8 - 0.26 * i * i + 0.4 * i), 2 + 14 * i + 4 * sway, 8.6 + 3.0 * jitter(i, 41), 2.4) for i in range(6))
    crown = "".join(fur_clump(head(-5.0 + 2.7 * i, -10.6 - 1.2 * math.sin(0.9 * i)), -112 + 13 * i + 4 * sway, 5.6 + 2.0 * jitter(i, 44), 2.2, curl=14) for i in range(5))
    art.fill(DEVM, skull + ruff + crown)
    # The blaze starts under the chin.
    art.fill(DEVM_BLAZE, "".join(fur_clump(head(-8.4 + 2.2 * i, 5.8 + 0.3 * i), 6 + 5 * i + 4 * sway, 5.6 + 2.2 * jitter(i, 47), 1.9) for i in range(4)) + spline([head(-9, 4.6), head(-4, 4.0), head(0, 6.0), head(-2, 9.0), head(-7, 8.0)]))
    snarl = 0.5 + 0.5 * math.sin(phase + 0.8)
    jaw_fr = Frame(head(-3.6, 3.0), 4 + 3.0 * math.sin(2 * phase - 0.6) + 5 + 7 * snarl)

    def jaw(x, y):
        return jaw_fr(x * 0.78, y)

    art.fill(DEVM_DARK, poly([head(-4.0, 1.6), head(-17.4, 1.2), jaw(-12.4, 0.8), jaw(0.5, 1.4)]))
    art.fill(DEVM_CLAW, poly([jaw(-11.6, 0.6), jaw(-11.4, -2.2), jaw(-10.0, 0.6)]) + "".join(poly([jaw(-9.2 + 1.7 * i, 0.7), jaw(-8.6 + 1.7 * i, -0.7), jaw(-7.8 + 1.7 * i, 0.7)]) for i in range(4)))
    art.fill(DEVM_SKIN, shape(jaw, [("M", 1.0, -0.6), ("C", -3.0, 0.6, -8.0, 0.6, -12.4, 0.2), ("C", -14.0, 0.6, -13.8, 2.6, -12.2, 3.0), ("C", -8.0, 3.8, -3.0, 4.2, 1.4, 3.4), ("Z",)]))
    art.fill(DEVM_CLAW, poly([head(-16.6, 0.8), head(-15.8, 4.6 - 0.6 * (1 - snarl)), head(-14.4, 0.8)]) + "".join(poly([head(-13.4 + 1.8 * i, 1.0), head(-12.7 + 1.8 * i, 2.6), head(-11.8 + 1.8 * i, 1.0)]) for i in range(4)))
    art.fill(DEVM_SKIN, shape(head, [
        ("M", -1.6, -7.0), ("C", -3.8, -9.0, -7.4, -9.0, -8.8, -7.0), ("C", -9.6, -5.6, -10.6, -4.6, -12.4, -4.0), ("C", -15.0, -3.4, -17.8, -3.8, -19.0, -2.6), ("C", -20.0, -1.4, -19.8, 0.6, -18.6, 1.4),
        ("C", -17.0, 2.0, -14.0, 1.2, -10.8, 1.4), ("C", -8.4, 1.6, -5.6, 2.8, -3.2, 3.8), ("C", -0.8, 1.8, -0.2, -4.0, -1.6, -7.0), ("Z",)]))
    # Ridges down the muzzle, as a baboon's has, and the lip wrinkling over the fangs.
    art.stroke(DEVM_SKIN_LIT, shape(head, [("M", -10.0, -3.6), ("Q", -13.0, -2.2, -16.4, -2.4)]) + shape(head, [("M", -9.0, -2.0), ("Q", -12.0, -0.8, -15.8, -1.0)]), 0.7, 0.8)
    art.stroke(DEVM_DARK, shape(head, [("M", -18.6, 1.3), ("C", -16.4, 1.8, -13.6, 1.0, -10.6, 1.3), ("C", -8.0, 1.6, -5.6, 2.8, -3.4, 3.4), ("Q", -2.6, 2.4, -2.8, 1.2)])
               + "".join(shape(head, [("M", -15.0 + 1.6 * i, 0.4), ("Q", -14.4 + 1.6 * i, -0.4 - 0.4 * snarl, -13.6 + 1.6 * i, -0.4 - 0.5 * snarl)]) for i in range(3)), 0.55, 0.85)
    art.fill(DEVM_DARK, circle(head(-18.7, -2.0), 0.85) + circle(head(-17.2, -2.9), 0.5))
    # Close-set eyes, deep under one hard brow.
    art.fill(DEVM_DARK, spline([head(-9.8, -5.6), head(-7.6, -7.4), head(-4.6, -7.0), head(-3.8, -5.0), head(-6.2, -3.2), head(-8.8, -3.8)]), 0.9)
    eyes(art, DEVM_EYE, [head(-6.8, -5.2)], 2.0, 1.2)
    art.fill(DEVM_DARK, circle(head(-7.1, -5.2), 0.55))
    art.fill(DEVM_SKIN, shape(head, [("M", -10.4, -5.6), ("C", -9.6, -8.6, -5.0, -9.6, -2.2, -7.6), ("L", -3.0, -6.6), ("Q", -6.4, -7.2, -10.4, -5.6), ("Z",)]))
    art.stroke(DEVM_DARK, shape(head, [("M", -10.2, -5.5), ("Q", -6.4, -7.2, -3.0, -6.6)]), 0.7, 0.9)
    # Cheek hair, swept back like a baboon's.
    cheek = "".join(fur_clump(head(-1.6 + 0.5 * i, 3.8 - 2.6 * i), 62 + 9 * i + 4 * sway, 6.4 - 0.5 * i, 1.7) for i in range(4))
    art.fill("#D6A46C", cheek)
    ear(DEVM_LIT)
    art.stroke(DEVM_LIT, shape(head, [("M", -6.0, -9.4), ("C", -4.0, -11.0, -1.4, -11.4, 0.8, -10.6)]) + shape(body, [("M", 4, -16.2), ("C", 9, -18.2, 15, -18.6, 21, -15.6)]), 0.7, 0.7)
    return art


# ---- Snarly Yow -----------------------------------------------------------------------------------
# The phantom black dog of South Mountain, Maryland, as Madeleine Dahlgren collected the stories in
# 1882: a great black dog, bigger than any breed, with huge paws and a snarling red mouth, that
# stands in the road and won't be shot, the bullets passing straight through it. Some tell of a
# heavy chain hanging round its neck. It lopes along with its head low and its lips drawn back.

YOW_FAR = "#1D1B19"
YOW_DETAIL = "#302C28"
YOW_MOON = "#8F959A"
YOW_MOUTH = "#7A1E18"
YOW_CHAIN = "#55534F"


def snarly_yow(phase):
    hind_near, fore_near = phase, phase + math.pi * 0.5
    hind_far, fore_far = phase + math.pi, phase + math.pi * 1.5

    def fore_leg(ph, shoulder):
        a = -22 * math.sin(ph)
        elbow = ray(shoulder, a, 14)
        bend = 4 + 64 * max(0.0, math.sin(ph - math.pi * 0.6)) ** 1.3
        wrist = ray(elbow, a - bend * 0.5, 13)
        paw = ray(wrist, a - bend * 1.3 + 90, 4.2)
        return elbow, wrist, paw

    def hind_leg(ph, hip):
        a = 8 - 21 * math.sin(ph)
        knee = ray(hip, a + 16, 13)
        bend = 32 + 28 * max(0.0, math.sin(ph - math.pi * 0.6)) ** 1.3
        hock = ray(knee, a - bend, 13)
        ankle = ray(hock, a + 6 - bend * 0.15, 7)
        paw = ray(ankle, 90 - 0.6 * bend + a, 4.2)
        return knee, hock, ankle, paw

    rise = 0.8 * math.sin(2 * phase + 0.5)
    tilt = 0.8 * math.sin(2 * phase)
    body = Frame((0, rise), tilt)
    sh, hp = body(-15, 2), body(14, 2)
    legs = {
        "fn": fore_leg(fore_near, sh), "ff": fore_leg(fore_far, sh),
        "hn": hind_leg(hind_near, hp), "hf": hind_leg(hind_far, hp),
    }
    low = lowest([p for l in legs.values() for p in l]) + 1.8
    off = (52.0, GROUND - low)

    def place(p):
        return (p[0] + off[0], p[1] + off[1])

    body = Frame(place((0, rise)), tilt)
    art = Art()

    def paw(t, color):
        art.fill(color, path([("M", t[0] - 3.2, t[1] + 1.6), ("C", t[0] - 3.2, t[1] - 1.4, t[0] + 2.6, t[1] - 1.4, t[0] + 2.6, t[1] + 1.6), ("Z",)]))
        art.stroke(color, "".join(f"M{f(t[0] - 2.6 + k * 1.4)},{f(t[1] + 1.4)}L{f(t[0] - 3.4 + k * 1.4)},{f(t[1] + 2.0)}" for k in range(3)), 0.6)

    def fore_parts(l, color):
        e, w, t = (place(p) for p in l)
        art.fill(color, capsule(body(-15, 2), e, 5.4, 3.2) + capsule(e, w, 3.0, 2.3) + capsule(w, t, 2.3, 2.1))
        paw(t, color)
        return e, w

    def hind_parts(l, color):
        k, h, a, t = (place(p) for p in l)
        art.fill(color, capsule(body(14, 2), k, 6.6, 3.8) + capsule(k, h, 3.4, 2.2) + capsule(h, a, 2.2, 2.0) + capsule(a, t, 2.0, 1.9))
        paw(t, color)
        return k, h

    fore_parts(legs["ff"], YOW_FAR)
    hind_parts(legs["hf"], YOW_FAR)

    # A thick tail carried low and straight out, swinging with the lope.
    tail = [body(20, -6)]
    angle = -55.0
    for i in range(9):
        angle += 4 + 4 * math.sin(phase - i * 0.5)
        tail.append(ray(tail[-1], angle, 2.6))
    art.fill(INK, "".join(capsule(tail[i], tail[i + 1], 2.6 - i * 0.15, 2.45 - i * 0.15) for i in range(9)))
    art.fill(INK, fringe(tail[1], tail[-1], 1.6, 6, side=1, length=2.2, width=0.8, t0=0.1, t1=0.95))

    # A deep chest, a tucked waist and a heavy, shaggy neck, the hackles up.
    torso = shape(body, [
        ("M", -21, -6), ("C", -19, -11, -15, -13, -10, -12.4), ("C", -4, -11.6, 4, -10.8, 12, -11),
        ("C", 18, -11, 22, -8, 22.5, -3), ("C", 23, 2, 19, 6, 14, 5), ("C", 8, 3.6, 2, 2.6, -4, 6),
        ("C", -9, 9.6, -16, 10, -20.5, 7), ("C", -23, 4, -23.5, -2, -21, -6), ("Z",),
    ])
    hackles = "".join(poly([body(x - 1.4, -11.8 - (x + 22) * 0.02), body(x + 0.4, -14.6 - 0.4 * math.sin(x)), body(x + 1.6, -11.6)])
                      for x in (-18, -15, -12, -9, -6))
    head = Frame(body(-22, -5), -2 + 2.5 * math.sin(2 * phase - 0.3))
    neck = poly([body(-12, -12.4), head(2, -7.5), head(2.5, 3.5), body(-16, 8)])
    # A long, heavy muzzle with the lips drawn back off the teeth, and tall pointed ears laid back.
    gape = 1.2 + 0.8 * math.sin(phase * 2)
    jaw = Frame(head(-3, 1.6), gape * 3)
    skull = shape(head, [
        ("M", 3, -4), ("C", 1.5, -8, -3, -9.2, -6.5, -8), ("C", -8.6, -7.2, -10, -5.6, -12, -4.6),
        ("L", -16.4, -3.6), ("C", -17.4, -3.2, -17.6, -1.6, -16.6, -0.8), ("L", -8, 0.6), ("C", -4, 1.4, 0, 2, 3, 1.2), ("Z",),
    ])
    lower = shape(jaw, [("M", 2, 0), ("L", -12.6, 0.2), ("C", -13.4, 0.6, -13.2, 1.8, -12.2, 2.2), ("C", -7, 3, -2, 3.4, 2, 2.4), ("Z",)])
    ears = shape(head, [("M", -2.6, -8.2), ("L", 3.4, -13.4), ("L", 1.8, -6.6), ("Z",)])
    art.fill(INK, torso + hackles + neck + skull + lower + ears)
    # The red inside of the snarl, and the teeth.
    mouth = poly([head(-15.6, -0.6), head(-3.4, 1.0), jaw(-1, 0.4), jaw(-12.2, 0.8)])
    art.fill(YOW_MOUTH, mouth, 0.95)
    art.fill("#D8D0BC", "".join(poly([head(x - 0.45, -0.7 + (x + 16) * 0.03), head(x, 0.6 + (x + 16) * 0.03), head(x + 0.45, -0.7 + (x + 16) * 0.03)]) for x in (-15, -13, -11, -9, -7))
             + "".join(poly([jaw(x - 0.45, 0.6), jaw(x, -0.6), jaw(x + 0.45, 0.6)]) for x in (-11.5, -9.5, -7.5, -5.5)), 0.95)
    fe, fw = fore_parts(legs["fn"], INK)
    hk, hh = hind_parts(legs["hn"], INK)
    # The chain: a collar of heavy links round the neck, the loose end swinging under the chest.
    swing = 2.2 * math.sin(phase + 0.6)
    collar = [head(3.2 + 0.4 * k, -6 + 1.8 * k) for k in range(6)]
    hang = [body(-17 + swing * 0.25 * k, 6 + 2.0 * k) for k in range(1, 5)]
    art.stroke(YOW_CHAIN, "".join(circle(p, 0.9) for p in collar + hang), 0.6, 0.95)
    art.stroke(YOW_DETAIL, "".join([
        shape(body, [("M", -14, -6), ("C", -10, -3, -10, 2, -13, 6)]),
        shape(body, [("M", 10, -7), ("C", 16, -4, 17, 0, 14, 4)]),
        shape(head, [("M", -8.6, -5.6), ("C", -7, -6.8, -5, -6.8, -3.6, -5.6)]),
    ]), 0.7, 0.9)
    art.stroke(YOW_MOON, "".join([
        shape(body, [("M", -19, -9), ("C", -16, -12, -12, -12.6, -8, -12.2)]),
        shape(body, [("M", -2, -11.4), ("C", 4, -11, 10, -11, 15, -10.8)]),
        shape(head, [("M", 0, -8), ("C", -4, -8.8, -8, -7.2, -11.8, -4.8), ("L", -16.2, -3.8)]),
        side_stroke(hk, hh, 3.4, 0.1, 0.9, 1, inset=0.4),
        side_stroke(fe, fw, 3.0, 0.1, 0.9, 1, inset=0.4),
    ]), 0.6, 0.4)
    eyes(art, "#E2412A", [head(-7, -5)], 1.8, 0.7)
    return art


# ---- Snallygaster ---------------------------------------------------------------------------------
# Frederick County, Maryland's flying terror, from the newspaper accounts of 1909: enormous wings,
# a long pointed bill, claws like steel hooks, and a single eye in the centre of its forehead. Drawn
# side-on, so the bill and hooks show: a scaly, bird-built body, a crest of quills behind the head,
# the great eye in the brow, and the steel hooks reaching forward under it.

SG_SKIN = "#373A31"
SG_BELLY = "#535545"
SG_NEAR_WING = "#454739"
SG_FAR_WING = "#565848"
SG_BONE = "#23251E"
SG_DETAIL = "#2A2C24"
SG_BILL = "#A69E86"
SG_BILL_DARK = "#6F6956"
SG_STEEL = "#9BA3A8"


def snallygaster(phase):
    art = Art()
    bob = 2.4 * math.sin(phase - 1.2)
    elevation = lambda frac: 14 + 44 * math.sin(phase - 1.1 * frac) * (0.75 + 0.25 * math.sin(phase - 1.1 * frac)) - 12 * frac * frac
    root_y = 50 + bob
    near = side_wing(root_y + 1.5, elevation, 0.42, 0.34, 1, span=42.0)
    far = side_wing(root_y - 2.5, elevation, 0.42, 0.34, -1, span=42.0)

    def wing(w, color, alpha, moon_alpha):
        art.fill(color, poly([w(x + 6, fr) for x, fr in WM_OUTLINE]), alpha)
        wrist = w(WM_WRIST[0] + 6, WM_WRIST[1])
        bones = "".join(f"M{f(wrist[0])},{f(wrist[1])}L{f(w(x + 6, fr)[0])},{f(w(x + 6, fr)[1])}" for x, fr in WM_FINGERS)
        arm = "M" + "L".join(f"{f(px)},{f(py)}" for px, py in (w(36, 0), w(33, 0.22), wrist))
        art.stroke(SG_BONE, arm, 1.3, 0.95)
        art.stroke(SG_BONE, bones, 0.7, 0.9)
        art.stroke(MOON, "M" + "L".join(f"{f(px)},{f(py)}" for px, py in (w(36, 0.05), w(33, 0.22), wrist, w(34, 0.72), w(37, 1.0))), 0.7, moon_alpha)

    wing(far, SG_FAR_WING, 0.8, 0.25)

    # A long tail with a barbed tip, trailing and rippling a beat behind.
    tail = []
    for k in range(13):
        t = k / 12
        x = 62 + 28 * t
        y = root_y + 1 + 5 * t * t + 2.2 * t * math.sin(phase - 1.6 - t * 3)
        tail.append((x, y, 3.2 * (1 - t) ** 0.8 + 0.4))
    art.fill(SG_SKIN, poly([(x, y - r) for x, y, r in tail] + [(x, y + r) for x, y, r in reversed(tail)]))
    tx, ty, _ = tail[-1]
    art.fill(SG_SKIN, poly([(tx - 2, ty - 0.6), (tx + 3.4, ty - 2.6), (tx + 1.4, ty + 0.2), (tx + 3.4, ty + 2.6), (tx - 2, ty + 0.8)]))

    # The legs reach forward under the body, ending in great curved hooks of steel.
    reach = 0.5 + 0.5 * math.sin(phase - 1.8)
    hooks = ""
    for dx, c in ((0, SG_SKIN), (-3.4, SG_FAR_WING)):
        hip = (46 + dx, root_y + 5)
        knee = (42 + dx, root_y + 11 + reach)
        ankle = (37 + dx - reach * 1.5, root_y + 14 + reach)
        art.fill(c, capsule(hip, knee, 3.2, 2.2) + capsule(knee, ankle, 2.2, 1.6))
        for k in (-1.2, 0.6, 2.4):
            hooks += (f"M{f(ankle[0])},{f(ankle[1])}C{f(ankle[0] - 2)},{f(ankle[1] + k)} {f(ankle[0] - 5.2)},{f(ankle[1] + k + 1.4)} "
                      f"{f(ankle[0] - 5.4)},{f(ankle[1] + k + 3.6)}")
    art.stroke(SG_STEEL, hooks, 1.0, 0.95)

    # The body: deep-chested and bird-built, tapering into the tail, with a paler belly.
    body = path([
        ("M", 29, root_y - 3), ("C", 33, root_y - 9, 44, root_y - 9, 54, root_y - 7),
        ("C", 59, root_y - 6, 62, root_y - 4, 63, root_y - 2), ("L", 63, root_y + 4),
        ("C", 56, root_y + 6, 44, root_y + 9, 36, root_y + 7), ("C", 31, root_y + 5, 28, root_y + 2, 29, root_y - 3), ("Z",),
    ])
    # A neck curving up to a narrow head, and the long pointed bill.
    head = Frame((27, root_y - 8 + 0.8 * math.sin(phase * 2)), -4 + 3 * math.sin(phase - 0.4))
    neck = capsule((33, root_y - 2.5), head(1.5, 0.5), 5.0, 3.6)
    skull = shape(head, [("M", 4, -2), ("C", 3, -6, -1, -7.4, -4.5, -6.6), ("C", -7, -6, -8, -4, -8, -1.6),
                         ("C", -7.6, 0.8, -4.6, 2.6, 0, 2.6), ("C", 2.6, 2.6, 4, 1, 4, -2), ("Z",)])
    crest = "".join(shape(head, [("M", x, -5.4), ("L", x + 5.5, -9 - k), ("L", x + 1.8, -4.4), ("Z",)]) for k, x in enumerate((-2.5, -0.5, 1.5)))
    art.fill(SG_SKIN, body + neck + skull + crest)
    art.fill(SG_BELLY, path([("M", 30, root_y + 4), ("C", 40, root_y + 6.6, 52, root_y + 5.8, 63, root_y + 3),
                             ("L", 63, root_y + 4), ("C", 56, root_y + 6, 44, root_y + 9, 34, root_y + 7), ("Z",)]), 0.7)
    gape = 0.8 + 0.8 * (0.5 + 0.5 * math.sin(phase * 2 + 0.6))
    upper = shape(head, [("M", -7, -3.4), ("L", -25, -0.6), ("L", -7.2, 0.2), ("Z",)])
    lower = shape(Frame(head(-7, 0.4), gape * 2.4), [("M", 0, -0.2), ("L", -16, 0.8), ("L", 0, 1.8), ("Z",)])
    art.fill(SG_BILL, upper)
    art.fill(SG_BILL_DARK, lower)
    art.stroke(SG_BILL_DARK, shape(head, [("M", -8, -2.4), ("L", -20, -0.9)]), 0.4, 0.8)
    # Scales on the hide, and the moon along the head, neck and back.
    art.stroke(SG_DETAIL, "".join(path([("M", x - 1.2, y), ("Q", x, y + 1.1, x + 1.2, y)])
                                  for x, y in [(33 + 3.6 * k, root_y - 4 + (k % 2) * 2.6) for k in range(8)]), 0.5, 0.8)
    art.stroke(MOON, "".join([
        shape(head, [("M", -1, -6.8), ("C", -4, -6.8, -7, -5.6, -7.6, -3.4)]),
        path([("M", 27, root_y - 4.6), ("C", 33, root_y - 8.6, 44, root_y - 8.8, 55, root_y - 6.8)]),
    ]), 0.6, 0.45)
    # The one great eye, in the middle of the forehead.
    eyes(art, "#E5D45A", [head(-3.4, -4.6)], 2.6, 1.3)

    wing(near, SG_NEAR_WING, 0.88, 0.45)
    return art


# ---- Hopkinsville Goblin --------------------------------------------------------------------------
# What a farm family near Kelly, Kentucky, said came up to their house through the night of
# 21 August 1955: little figures about three feet tall, silvery, with a big round head, huge
# pointed ears standing out from it, large glowing yellow eyes, thin legs and long arms that hung
# nearly to the ground, ending in claws. They seemed to float more than walk, and came up with
# their hands raised. It faces you, hanging just off the ground, its arms slowly rising and
# falling. Its frames loop on the clock.

GOBLIN = "#A9AEB2"
GOBLIN_SHADE = "#80868B"
GOBLIN_DEEP = "#5F656A"
GOBLIN_MOON = "#E4E8EA"
GOBLIN_EYE = "#F0CF57"


def hopkinsville_goblin(phase):
    art = Art()
    bob = -(2.2 + 1.4 * math.sin(phase))
    cx = 50.0
    lift = 0.5 - 0.5 * math.cos(phase)   # how far the arms are raised, 0 hanging to 1 up

    def at(x, y):
        return (x, y + bob)

    # A faint glow round the whole figure.
    art.fill(GOBLIN_MOON, circle(at(cx, 38), 16), 0.06)
    # Thin legs, short, under a small body, the feet hanging.
    for side in (-1, 1):
        hip = at(cx + side * 3.4, 72)
        knee = at(cx + side * 4.2, 81)
        foot = at(cx + side * 4.4, 89.5)
        art.fill(GOBLIN_SHADE if side > 0 else GOBLIN, capsule(hip, knee, 2.4, 2.0) + capsule(knee, foot, 2.0, 1.5)
                 + path([("M", foot[0] - 2.6, foot[1] + 1.4), ("C", foot[0] - 2.4, foot[1] - 1.0, foot[0] + 2.4, foot[1] - 1.0, foot[0] + 2.6, foot[1] + 1.4), ("Z",)]))
    # Long thin arms: hanging nearly to the knees, then slowly raised, the claws spread.
    for side in (-1, 1):
        sh = at(cx + side * 7.5, 53)
        down, up = 6 * side, 150 * side
        upper = down + (up - down) * lift * 0.55
        elbow = ray(sh, -upper, 15)
        lower = down + (up - down) * lift
        wrist = ray(elbow, -lower, 15)
        color = GOBLIN if side < 0 else GOBLIN_SHADE
        art.fill(color, capsule(sh, elbow, 2.2, 1.8) + capsule(elbow, wrist, 1.8, 1.4))
        art.stroke(color, "".join(segment(wrist, ray(wrist, -lower + s, 4.6), 0, 1) for s in (-22, -6, 10, 24)), 0.9)
    # The body: small and narrow, a little pot-bellied.
    body = path([("M", cx - 7, 52), ("C", cx - 8.6, 58, cx - 8, 66, cx - 5, 73), ("L", cx + 5, 73),
                 ("C", cx + 8, 66, cx + 8.6, 58, cx + 7, 52), ("C", cx + 4, 50, cx - 4, 50, cx - 7, 52), ("Z",)], 0, bob)
    # The head: big and round, wider than the shoulders, with huge pointed ears standing out from it.
    head = path([("M", cx, 24), ("C", cx + 10, 24, cx + 13, 32, cx + 12, 39), ("C", cx + 11, 46, cx + 6, 51, cx, 51),
                 ("C", cx - 6, 51, cx - 11, 46, cx - 12, 39), ("C", cx - 13, 32, cx - 10, 24, cx, 24), ("Z",)], 0, bob)
    ears = (path([("M", cx - 10.5, 34), ("L", cx - 27, 22), ("C", cx - 24, 30, cx - 18, 38, cx - 11.5, 41), ("Z",)], 0, bob)
            + path([("M", cx + 10.5, 34), ("L", cx + 27, 22), ("C", cx + 24, 30, cx + 18, 38, cx + 11.5, 41), ("Z",)], 0, bob))
    art.fill(GOBLIN, ears + body + head)
    art.fill(GOBLIN_SHADE, path([("M", cx + 3, 25), ("C", cx + 11, 27, cx + 13, 34, cx + 12, 40), ("C", cx + 11, 46, cx + 7, 50, cx + 2, 51),
                                 ("C", cx + 7, 45, cx + 8.4, 34, cx + 3, 25), ("Z",)], 0, bob), 0.6)
    art.fill(GOBLIN_DEEP, path([("M", cx - 22, 26), ("C", cx - 20, 31, cx - 16, 36, cx - 12, 38.6), ("L", cx - 11.4, 36.4), ("Z",),
                                ("M", cx + 22, 26), ("C", cx + 20, 31, cx + 16, 36, cx + 12, 38.6), ("L", cx + 11.4, 36.4), ("Z",)], 0, bob), 0.6)
    # A slit of a mouth, and the metallic sheen across the crown and down the body.
    art.stroke(GOBLIN_DEEP, path([("M", cx - 4, 46), ("C", cx - 1.6, 46.8, cx + 1.6, 46.8, cx + 4, 46)], 0, bob), 0.6, 0.9)
    art.stroke(GOBLIN_MOON, path([("M", cx - 9, 29), ("C", cx - 6, 25.6, cx - 2, 24.8, cx + 2, 25.2),
                                  ("M", cx - 6.6, 55), ("C", cx - 7.4, 60, cx - 7, 66, cx - 5, 71)], 0, bob), 0.9, 0.7)
    # Big, wide-set, glowing yellow eyes.
    art.fill(GOBLIN_EYE, "".join(circle(at(cx + dx, 38), 4.6) for dx in (-5.6, 5.6)), 0.25)
    art.fill(GOBLIN_EYE, "".join(path([("M", cx + dx - 3.4, 38), ("C", cx + dx - 3.4, 35.2, cx + dx + 3.4, 35.2, cx + dx + 3.4, 38),
                                       ("C", cx + dx + 3.4, 40.8, cx + dx - 3.4, 40.8, cx + dx - 3.4, 38), ("Z",)], 0, bob) for dx in (-5.6, 5.6)))
    return art


# ---- Dover Demon --------------------------------------------------------------------------------
# Seen three times on 21-22 April 1977 in Dover, Massachusetts. Bill Bartlett saw it creeping along a
# stone wall on Farm Street in his headlights, John Baxter met it walking on Miller Hill Road, and
# Abby Brabham and Will Taintor passed it by the bridge on Springdale Avenue. All of them describe a
# thing about three and a half to four feet tall, thin as a stick, with a head as big as its body,
# shaped like a watermelon, no nose, mouth or ears that anyone could see, and two big round eyes that
# glowed orange like marbles, with no pupils. Its skin was hairless, peach to tan, and rough like
# sandpaper, and its long, thin fingers and toes curled round whatever it stood on. Side-on, it walks
# upright and carefully on spindly legs, the huge head carried forward on a thin neck and bobbing a
# little with each step, its long arms hanging loose and the tendril fingers trailing.

DOVER = "#A88C72"
DOVER_FAR = "#82705E"
DOVER_SHADE = "#93785F"
DOVER_DETAIL = "#6B5646"
DOVER_MOON = "#DCC8B0"
DOVER_EYE = "#F0862C"


def dover_demon(phase):
    thigh, shin = 11.5, 11.0
    near_leg = biped_leg((0, 0), phase, thigh, shin, 22, 14, 52, lean=3)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 22, 14, 52, lean=3)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 1.2, 4.4, 1.5)
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (54.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    rock = 1.6 * math.sin(2 * phase)
    lean = 9 + rock
    torso = Frame(hip, lean)
    shoulder = torso(-1.2, -16)
    neck_top = torso(-3.4, -21.5)
    nod = 3.0 * math.sin(2 * phase + 0.9)  # the big head bobs a beat behind the step
    head = Frame(neck_top, -6 + nod)
    art = Art()

    def leg_parts(leg, foot, color, near):
        _, knee, _, ankle, _ = leg
        k, a = place(knee), place(ankle)
        h = place((0, 0))
        # Legs like sticks, a knob of a knee, and long thin toes that curl at the tips.
        art.fill(color, capsule(h, k, 2.0, 1.25) + circle(k, 1.4) + capsule(k, a, 1.2, 0.85))
        fp = [place(p) for p in foot]
        heel, toe = fp[0], fp[3]
        art.fill(color, capsule(a, heel, 0.9, 0.8) + capsule(heel, toe, 0.9, 0.55))
        toes = ""
        for dy, ln in ((-0.5, 2.6), (0.3, 3.0)):
            tip = (toe[0] - ln, toe[1] + dy)
            toes += f"M{f(toe[0])},{f(toe[1])}Q{f(toe[0] - ln * 0.7)},{f(toe[1] + dy - 0.6)} {f(tip[0])},{f(min(tip[1], GROUND))}"
        art.stroke(color, toes, 0.55)
        if near:
            art.stroke(DOVER_DETAIL, side_stroke(h, k, 2.0, 0.25, 0.85, -1, 0.45) + side_stroke(k, a, 1.2, 0.1, 0.8, -1, 0.35), 0.35, 0.6)

    def arm(swing, color, r, near):
        # Long, thin arms hanging past the hips, swinging only a little.
        elbow = ray(shoulder, swing * 0.6 - 2, 10.5)
        a = swing * 0.9 + 8
        wrist = ray(elbow, a, 10)
        art.fill(color, capsule(shoulder, elbow, r, r * 0.7) + circle(elbow, r * 0.75) + capsule(elbow, wrist, r * 0.7, r * 0.5))
        # The tendril fingers: long and thin, each with two joints, curling in at the ends.
        fingers = ""
        for s in (-16, -5, 6, 16):
            j1 = ray(wrist, a + s, 3.4)
            j2 = ray(j1, a + s * 0.6 - 14, 2.8)
            j3 = ray(j2, a + s * 0.3 - 40, 1.8)
            fingers += f"M{f(wrist[0])},{f(wrist[1])}L{f(j1[0])},{f(j1[1])}L{f(j2[0])},{f(j2[1])}L{f(j3[0])},{f(j3[1])}"
        art.stroke(color, fingers, 0.6 if near else 0.5)
        if near:
            art.stroke(DOVER_DETAIL, side_stroke(shoulder, elbow, r, 0.2, 1.0, -1, 0.3), 0.35, 0.7)

    swing = 12 * math.sin(phase)
    arm(-swing, DOVER_FAR, 1.4, False)
    leg_parts(far_leg, feet[1], DOVER_FAR, False)

    # A narrow, thin trunk, a little pot-bellied, with the ribs just showing.
    body = shape(torso, [
        ("M", 3.4, 1.5), ("C", 4.6, -4, 4.4, -11, 2.4, -16.5), ("C", 0.8, -18.2, -2.6, -18.2, -4.0, -16.2),
        ("C", -5.6, -12, -6.4, -6, -5.0, -1.0), ("C", -4.2, 1.2, 0, 2.6, 3.4, 1.5), ("Z",),
    ])
    belly = shape(torso, [("M", -5.0, -1.0), ("C", -6.4, -5, -6.0, -9, -4.6, -11.5), ("C", -3.8, -7.6, -3.0, -3.6, -1.4, 1.2), ("Z",)])
    art.fill(DOVER, body)
    art.fill(DOVER_SHADE, belly)
    art.stroke(DOVER_DETAIL, "".join(
        shape(torso, [("M", -3.6, -14 + 2.2 * i), ("C", -1.6, -13.4 + 2.2 * i, 0.6, -13.4 + 2.2 * i, 1.8, -14.4 + 2.2 * i)]) for i in range(3)
    ), 0.3, 0.5)

    # A thin stalk of a neck holding the head forward.
    art.fill(DOVER, capsule(torso(-0.8, -15.5), neck_top, 1.5, 1.2))

    # The head: as big as the body, a watermelon on end, tipped forward. Smooth, with no nose, no
    # mouth and no ears: only the eyes.
    skull = shape(head, [
        ("M", 1.5, 1.2), ("C", 6.5, 0.6, 9.4, -5, 9.6, -11.5), ("C", 9.8, -19.5, 5.5, -25.5, -1.5, -25.8),
        ("C", -8.5, -26, -12.4, -20.5, -12.6, -13.5), ("C", -12.8, -7.5, -10.6, -2.6, -6.6, -0.4),
        ("C", -4, 1.2, -1, 1.5, 1.5, 1.2), ("Z",),
    ])
    art.fill(DOVER, skull)
    # Shade under the jaw and down the back of the head.
    art.fill(DOVER_SHADE, shape(head, [("M", 1.5, 1.2), ("C", 6.5, 0.6, 9.4, -5, 9.6, -11.5), ("C", 9.7, -16, 8.2, -19.6, 6, -22),
                                       ("C", 7.2, -17, 6.8, -9, 3.8, -4.2), ("C", 1.4, -1.4, -2.2, -0.2, -6.6, -0.4),
                                       ("C", -4, 1.2, -1, 1.5, 1.5, 1.2), ("Z",)]), 0.75)
    # The sandpaper skin: a faint stipple over the crown and cheek.
    grit = ""
    for i in range(30):
        u, v = jitter(i, 3.1), jitter(i, 7.7)  # jitter() is defined further down; it's only called at draw time
        x, y = -9.5 + 16 * u, -22 + 19 * v
        if ((x + 1.5) / 10.5) ** 2 + ((y + 12.5) / 12.5) ** 2 < 0.8:
            p = head(x, y)
            grit += f"M{f(p[0])},{f(p[1])}l0.25,0.15"
    art.stroke(DOVER_DETAIL, grit, 0.45, 0.45)
    # A faint brow ridge over the eye. Nothing below it: no nose and no mouth.
    art.stroke(DOVER_DETAIL, shape(head, [("M", -12.2, -15.4), ("C", -10.8, -17.8, -7.4, -18.4, -4.8, -16.8)]), 0.4, 0.6)

    leg_parts(near_leg, feet[0], DOVER, True)
    arm(swing, DOVER, 1.6, True)

    art.stroke(DOVER_MOON, "".join([
        shape(head, [("M", -11.8, -16), ("C", -10.6, -22, -6.2, -25.4, -0.8, -25.2)]),
        shape(torso, [("M", -4.2, -15.6), ("C", -5.6, -11.5, -6.2, -6, -5.2, -1.6)]),
    ]), 0.55, 0.5)
    # Two great round eyes, glowing orange like marbles, with no pupils. Side-on the far one only
    # shows as a sliver of light past the brow.
    eye = head(-8.6, -12.2)
    art.fill(DOVER_EYE, circle(eye, 5.4), 0.22)
    art.fill(DOVER_EYE, circle(head(-12.2, -12.0), 1.1), 0.55)
    art.fill("#5A2E12", circle(eye, 3.3), 0.6)
    art.fill(DOVER_EYE, circle(eye, 2.9))
    art.fill("#FFD39A", circle(head(-9.6, -13.2), 0.8), 0.8)
    return art


# ---- Barking Spider -------------------------------------------------------------------------------
# Blamed for a noise under porches, picnic tables and tent floors all over the country, and drawn on
# Australia's barking or whistling tarantulas (Selenocosmia), which rear up and hiss when cornered: a
# fist-sized, heavy-bodied spider, dark brown and furred, with a big round abdomen behind a smaller
# head end, and eight thick, hairy legs that arch up over the body at the knee and come down to the
# ground. Seen side-on, it walks with the alternating gait spiders use: on each side the first and
# third legs step together and the second and fourth, and the other side the opposite way round.
# The short palps feel the ground ahead, and a small cluster of eyes on top of the head end catches
# the light, as real spiders' eyes do in a torch beam.

SPIDER_BODY = "#4A3A2C"
SPIDER_FAR = "#33281F"
SPIDER_DETAIL = "#2A2019"
SPIDER_HAIR = "#8C7458"
SPIDER_MOON = "#C9B79C"
SPIDER_FANG = "#16110D"


def barking_spider(phase):
    art = Art()
    rise = 0.5 * math.sin(2 * phase)
    sway = 0.6 * math.sin(2 * phase + 0.8)
    head = (38.0, GROUND - 15.0 + rise)       # the cephalothorax, where the legs join
    belly = (63.0, GROUND - 19.0 + rise + sway * 0.3)  # the abdomen, carried a little higher
    # Where each leg's foot comes down at mid-stance, front to back, and how high its knee stands
    # at rest: the front pair reach far forward, the back pair far behind, and every knee rises
    # above the carapace.
    rest = [6.0, 19.0, 60.0, 84.0]
    knee_at = [(18.0, GROUND - 30.0), (25.0, GROUND - 33.0), (51.0, GROUND - 34.0), (63.0, GROUND - 30.0)]
    roots = [(head[0] - 6 + 4.0 * i, head[1] + 1.0) for i in range(4)]
    still = [(head[0] - 6 + 4.0 * i, GROUND - 14.0) for i in range(4)]
    bones = [(math.dist(still[i], knee_at[i]), math.dist(knee_at[i], (rest[i], GROUND - 0.6))) for i in range(4)]

    def leg(i, ph, dx, color, r0):
        root = (roots[i][0] + dx, roots[i][1])
        fwd, lift = foot_cycle(ph, 7.0, 3.2, duty=0.6)
        foot = (rest[i] + dx - fwd, GROUND - 0.6 - lift)
        upper, lower = bones[i]
        # Of the two places the knee could go, the one above the line from hip to foot.
        a, b = reach(root, foot, upper, lower, 1.0), reach(root, foot, upper, lower, -1.0)
        knee = a if a[1] < b[1] else b
        art.fill(color, capsule(root, knee, r0, r0 * 0.85) + capsule(knee, foot, r0 * 0.85, r0 * 0.45))
        # Bristles along the top of each leg.
        up = 1.0 if foot[0] < root[0] else -1.0
        art.stroke(SPIDER_HAIR if color == SPIDER_BODY else SPIDER_DETAIL,
                   tufts(root, knee, r0, 4, side=up, length=1.4) + tufts(knee, foot, r0 * 0.85, 4, side=up, length=1.2),
                   0.35, 0.7)
        return foot

    # The far side's legs, a shade darker and a little behind, in step opposite to the near side's.
    for i in range(4):
        leg(i, phase + math.pi * ((i + 1) % 2), 3.0, SPIDER_FAR, 1.6)

    # The abdomen: a big furred oval, and the head end: smaller, flatter, in front of it.
    art.fill(SPIDER_BODY, path([
        ("M", belly[0] - 14, belly[1] + 1), ("C", belly[0] - 14, belly[1] - 9, belly[0] - 5, belly[1] - 13, belly[0] + 3, belly[1] - 12.5),
        ("C", belly[0] + 11, belly[1] - 12, belly[0] + 15.5, belly[1] - 5, belly[0] + 15, belly[1] + 1),
        ("C", belly[0] + 14.5, belly[1] + 8, belly[0] + 7, belly[1] + 11, belly[0] - 1, belly[1] + 10.5),
        ("C", belly[0] - 9, belly[1] + 10, belly[0] - 14, belly[1] + 7, belly[0] - 14, belly[1] + 1), ("Z",),
    ]))
    art.fill(SPIDER_BODY, path([
        ("M", head[0] - 11, head[1] + 0.5), ("C", head[0] - 11, head[1] - 5, head[0] - 4, head[1] - 7.5, head[0] + 3, head[1] - 7),
        ("C", head[0] + 9, head[1] - 6.5, head[0] + 13, head[1] - 3, head[0] + 13, head[1] + 1),
        ("C", head[0] + 13, head[1] + 4.5, head[0] + 6, head[1] + 5.5, head[0] - 1, head[1] + 5),
        ("C", head[0] - 7, head[1] + 4.6, head[0] - 11, head[1] + 4, head[0] - 11, head[1] + 0.5), ("Z",),
    ]))
    # The waist between them.
    art.fill(SPIDER_BODY, capsule((head[0] + 10, head[1]), (belly[0] - 12, belly[1] + 1), 3.0, 3.6))
    # Fur: tufts all round the abdomen's edge, and the grooves fanning out on the carapace.
    fur = []
    for k in range(18):
        a = math.pi * (0.95 + 1.1 * k / 17)
        bx, by = belly[0] + 0.5 + math.cos(a) * 14.6, belly[1] - 0.5 + math.sin(a) * 11.4
        fur.append(f"M{f(bx)},{f(by)}L{f(bx + math.cos(a + 0.35) * 1.8)},{f(by + math.sin(a + 0.35) * 1.8)}")
    art.stroke(SPIDER_HAIR, "".join(fur), 0.45, 0.8)
    art.stroke(SPIDER_DETAIL, "".join(
        segment((head[0] + 2, head[1] - 2.5), (head[0] + 2 + math.cos(a) * 8, head[1] - 2.5 + math.sin(a) * 4.5), 0.3, 1.0)
        for a in (math.pi * 0.85, math.pi * 1.15, math.pi * 1.85, math.pi * 0.15)
    ) + path([("M", belly[0] - 6, belly[1] - 8), ("C", belly[0] - 1, belly[1] - 10, belly[0] + 6, belly[1] - 9, belly[0] + 10, belly[1] - 5)]), 0.5, 0.8)
    art.stroke(SPIDER_MOON, path([("M", belly[0] - 12, belly[1] - 4), ("C", belly[0] - 9, belly[1] - 11, belly[0] - 1, belly[1] - 13, belly[0] + 6, belly[1] - 12)])
               + path([("M", head[0] - 9.5, head[1] - 2.5), ("C", head[0] - 7, head[1] - 6.4, head[0] - 2, head[1] - 7.4, head[0] + 3, head[1] - 7)]), 0.7, 0.45)

    # Chelicerae hanging under the front, with the fangs folded back beneath.
    art.fill(SPIDER_DETAIL, capsule((head[0] - 9, head[1] + 1), (head[0] - 11.5, head[1] + 5.5), 2.4, 1.8))
    art.fill(SPIDER_FANG, path([("M", head[0] - 12.6, head[1] + 6.2), ("C", head[0] - 12, head[1] + 8.4, head[0] - 10, head[1] + 8.6, head[0] - 8.6, head[1] + 7.6),
                                 ("C", head[0] - 10, head[1] + 7.4, head[0] - 11, head[1] + 6.8, head[0] - 11, head[1] + 5.6), ("Z",)]))
    # The eye cluster on the raised front of the carapace.
    eyes(art, "#D8C98E", [(head[0] - 6.2, head[1] - 5.4), (head[0] - 4.4, head[1] - 6.0)], 1.1, 0.5)

    # Near legs, then the palps out in front, feeling the ground.
    for i in range(4):
        leg(i, phase + math.pi * (i % 2), 0.0, SPIDER_BODY, 1.9)
    for k, dx in ((0, 1.0), (1, -1.0)):
        sweep = 2.0 * math.sin(phase + k * math.pi)
        root = (head[0] - 9 + dx, head[1] + 2)
        tip = (head[0] - 17 + sweep + dx, GROUND - 1.2 - max(0.0, math.cos(phase + k * math.pi)) * 2.0)
        mid = reach(root, tip, 5.2, 5.0, -1.0)
        color = SPIDER_BODY if k == 0 else SPIDER_FAR
        art.fill(color, capsule(root, mid, 1.1, 1.0) + capsule(mid, tip, 1.0, 0.8))
    return art


# ---- Florida ----------------------------------------------------------------------------------------


def spline(pts, closed=True):
    """A smooth path through `pts` (Catmull-Rom, as cubic Béziers), closed unless told otherwise."""
    n = len(pts)
    out = f"M{f(pts[0][0])},{f(pts[0][1])}"
    last = n if closed else n - 1
    for i in range(last):
        p0 = pts[(i - 1) % n] if closed or i > 0 else pts[0]
        p1 = pts[i]
        p2 = pts[(i + 1) % n]
        p3 = pts[(i + 2) % n] if closed or i + 2 < n else pts[-1]
        c1 = (p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6)
        c2 = (p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6)
        out += f"C{f(c1[0])},{f(c1[1])} {f(c2[0])},{f(c2[1])} {f(p2[0])},{f(p2[1])}"
    return out + ("Z" if closed else "")


# The Skunk Ape, drawn after the orangutan the Myakka letter took it for rather than after Bigfoot:
# stooped right over on short, bowed legs, a pot belly, a high, domed crown over a dark, dished face
# with a jutting, heavy-lipped mouth and a ragged beard, and arms so long the fists nearly brush the
# ground as they swing. Shaggier than any orangutan: long, soft locks of rust-red hair hang off its
# arms, back, belly and crown, longest from the forearms, and sway as it goes. A faint haze of its
# stink hangs over its shoulders.

SKUNK = "#623822"
SKUNK_FAR = "#4A2A19"
SKUNK_STRAND = "#4E2C19"
SKUNK_SHINE = "#86563A"
SKUNK_FACE = "#352B27"
SKUNK_LIP = "#4A3B35"
SKUNK_MOON = "#D7A784"
SKUNK_HAZE = "#A3A77E"


def jitter(i, seed):
    """A steady pseudo-random number from 0 to 1 for lock `i`, so each lock keeps its own length."""
    v = math.sin(i * 12.9898 + seed * 78.233) * 43758.5453
    return v - math.floor(v)


def locks(p, q, count, length, side=1.0, width=1.6, t0=0.0, t1=1.0, sway=0.0, seed=0.0, out=0.45, inset=0.0):
    """
    Soft locks of hair hanging off the line p→q: each starts on the line (pushed `inset` towards the
    `side` edge), falls mostly straight down with a little lean out to that side, curving as it goes,
    and tapers to a point. Lengths vary lock to lock; `sway` swings the tips. Returns (fill, strands):
    the locks, and a darker strand down the middle of each.
    """
    dx, dy = q[0] - p[0], q[1] - p[1]
    n = math.hypot(dx, dy) or 1e-6
    ux, uy = dx / n, dy / n
    nx, ny = uy * side, -ux * side
    fill, strands = "", ""
    for i in range(count):
        t = t0 + (t1 - t0) * (i + 0.5 * jitter(i, seed + 3)) / max(1, count - 0.5)
        bx, by = p[0] + dx * t + nx * inset, p[1] + dy * t + ny * inset
        ln = length * (0.6 + 0.4 * jitter(i, seed))
        w = width * (0.8 + 0.4 * jitter(i, seed + 7))
        lean = out * (0.7 + 0.6 * jitter(i, seed + 11))
        tip = (bx + nx * ln * lean + sway * ln * 0.18, by + ln * (1 - 0.3 * lean) + ny * ln * lean * 0.3)
        mid = (bx + nx * ln * lean * 0.25 + sway * ln * 0.04, by + ln * 0.55)
        a = (bx - ux * w, by - uy * w)
        b = (bx + ux * w, by + uy * w)
        fill += path([("M", a[0], a[1]), ("Q", mid[0] - ux * w * 0.9, mid[1] - uy * w * 0.9, tip[0], tip[1]),
                      ("Q", mid[0] + ux * w * 0.9, mid[1] + uy * w * 0.9, b[0], b[1]), ("Z",)])
        strands += path([("M", bx, by + ln * 0.15), ("Q", mid[0], mid[1], tip[0] * 0.75 + bx * 0.25, tip[1] * 0.75 + by * 0.25)])
    return fill, strands


def skunk_ape(phase):
    thigh, shin = 14.0, 13.0
    near_leg = biped_leg((0, 0), phase, thigh, shin, 20, 24, 40, lean=10)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 20, 24, 40, lean=10)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 3.5, 8.5, 4.0)
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (56.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    # Stooped well forward, rolling a little with each step; the head comes up to look ahead.
    rock = 2.0 * math.sin(2 * phase)
    torso = Frame(hip, 30 + rock)
    shoulder = torso(-3, -25)
    head = Frame(torso(-9, -29), -24 - rock + 1.5 * math.sin(2 * phase + 0.7))
    # The hair swings behind the stride, a beat late.
    sway = math.sin(phase - 0.6)

    def arm(ph):
        # The long arms swing from the shoulder, nearly straight, the hands curled into fists that
        # come down almost to the ground at the front of the swing.
        fwd = max(0.0, -math.sin(ph))
        upper = 4 - 22 * math.sin(ph)
        elbow = ray(shoulder, upper, 22)
        lower = upper + 6 + 8 * fwd
        wrist = ray(elbow, lower, 20)
        return elbow, wrist, lower

    art = Art()

    def leg_parts(leg, foot, color, seed):
        _, knee, _, ankle, _ = leg
        k, a, h = place(knee), place(ankle), place((0, 0))
        art.fill(color, capsule(h, k, 7.0, 5.0) + capsule(k, a, 5.0, 3.4) + foot_path([place(p) for p in foot]))
        hair, strands = locks(h, k, 4, 6.5, side=1, width=1.3, t0=0.4, t1=0.95, sway=sway, seed=seed, inset=3.6)
        art.fill(color, hair)
        art.stroke(SKUNK_STRAND, strands, 0.5, 0.6)
        return h, k, a

    def arm_parts(a, color, seed):
        e, w, lower = a
        # A fist, knuckles forward, the thumb tucked along the front.
        fist = Frame(w, lower + 10)
        hand = shape(fist, [("M", -2.6, -0.6), ("C", -3.4, 2.6, -2.4, 5.4, 0.4, 5.8), ("C", 2.8, 6, 3.6, 3.6, 3, 0.4),
                            ("C", 2.4, -1.6, -1.6, -2.2, -2.6, -0.6), ("Z",)])
        art.fill(color, capsule(shoulder, e, 5.0, 3.8) + capsule(e, w, 3.8, 3.0) + hand)
        # Long hair hanging off the back of the arm, longest from the forearm, as on an old
        # orangutan, but longer and more ragged.
        h1, s1 = locks(shoulder, e, 6, 7.5, side=1, width=1.3, t0=0.2, t1=1.0, sway=sway, seed=seed, inset=2.4)
        h2, s2 = locks(e, w, 6, 9.5, side=1, width=1.15, t0=0.0, t1=0.85, sway=sway, seed=seed + 5, inset=1.6)
        art.fill(color, h1 + h2)
        art.stroke(SKUNK_STRAND, s1 + s2, 0.5, 0.6)
        if color != SKUNK:
            return e, w
        art.stroke(SKUNK_FACE, shape(fist, [("M", -2.2, 2.4), ("Q", -1, 3.4, 0.6, 3.0)]), 0.5, 0.7)
        return e, w

    arm_parts(arm(phase), SKUNK_FAR, 1)
    leg_parts(far_leg, feet[1], SKUNK_FAR, 2)

    # A short, thick body: a great round belly in front and the back hunched high behind the head.
    body = shape(torso, [
        ("M", 8, 5), ("C", 12, -3, 13, -15, 10.5, -24), ("C", 8, -31, 1, -33.5, -6, -31),
        ("C", -11, -28, -15, -20, -15, -11), ("C", -15, -3, -11, 4, -4, 6.5), ("C", 0, 7.5, 5, 7, 8, 5), ("Z",),
    ])
    # A high crown peaked towards the back; below the brow the face dishes in, then the mouth juts
    # out in heavy lips over a short chin.
    skull = shape(head, [
        ("M", 5, 1), ("C", 8, -6, 6, -14.5, 0.5, -16.8), ("C", -3.8, -17.6, -7.4, -15, -8.4, -11.4),
        ("C", -8.6, -10, -8.2, -8.6, -7.6, -7.4), ("C", -7.8, -6.4, -8.6, -5.6, -9.6, -4.6),
        ("C", -11, -3.6, -11.6, -2.2, -11.2, -1.2), ("C", -11, 0, -10.2, 0.8, -9, 1.2),
        ("C", -8, 2.4, -6.4, 3, -4, 3.4), ("C", -1, 3.8, 3, 3, 5, 1), ("Z",),
    ])
    hair, strands = locks(torso(9, -29), torso(12, -10), 8, 9.5, side=1, width=1.5, t0=0.15, sway=sway, seed=3, out=0.75, inset=-1.4)
    h2, s2 = locks(torso(12, -10), torso(8.5, 5), 6, 10.0, side=1, width=1.5, sway=sway, seed=4, out=0.55, inset=-1.4)
    h3, s3 = locks(torso(-14.5, -6), torso(6, 6.5), 9, 7.5, side=-1, width=1.4, sway=sway, seed=5, out=0.1, inset=-1.2)
    h4, s4 = locks(head(-2, -17), head(5.6, -8), 5, 6.0, side=1, width=1.0, t0=0.2, sway=sway, seed=6, out=0.85, inset=-1.0)
    h5, s5 = locks(head(5.6, -8), head(4.6, 1.5), 4, 8.0, side=1, width=1.1, sway=sway, seed=7, out=0.6, inset=-1.0)
    # A ragged beard and cheek hair hanging under the jaw.
    h6, s6 = locks(head(-9, 1), head(-1, 3.8), 5, 5.0, side=-1, width=1.0, sway=sway, seed=8, out=0.1, inset=-0.8)
    art.fill(SKUNK, body + skull + hair + h2 + h3 + h4 + h5 + h6)
    art.stroke(SKUNK_STRAND, strands + s2 + s3 + s4 + s5 + s6, 0.5, 0.6)
    # The bare, dark face from the brow down over the mouth, with the eye set in it under the brow.
    art.fill(SKUNK_FACE, shape(head, [
        ("M", -8.3, -11.6), ("C", -8.6, -10, -8.2, -8.6, -7.6, -7.4), ("C", -7.8, -6.4, -8.6, -5.6, -9.6, -4.6),
        ("C", -11, -3.6, -11.6, -2.2, -11.2, -1.2), ("C", -11, 0, -10.2, 0.8, -9, 1.2), ("C", -7.8, 1.6, -6.6, 1.4, -5.8, 0.6),
        ("C", -4.8, -1.8, -4.4, -5, -4.8, -8), ("C", -5.2, -10, -6.6, -11.6, -8.3, -11.6), ("Z",),
    ]))
    # The lips and the line of the mouth, the nostril, and the heavy brow over the eye.
    art.stroke(SKUNK_LIP, shape(head, [("M", -11.0, -1.6), ("Q", -9.4, -1.0, -7.4, -1.6)]), 0.6, 0.9)
    art.fill(SKUNK_LIP, circle(head(-9.2, -4.4), 0.45))
    art.stroke(SKUNK, shape(head, [("M", -8.6, -10.4), ("Q", -7.2, -10.6, -5.6, -9.8)]), 0.9, 1.0)
    # Light catching the top of the crown, the hump of the shoulders and the shine of the locks.
    art.stroke(SKUNK_SHINE, strands[: strands.rfind("M", 0, len(strands) // 2)] + s4, 0.5, 0.5)
    art.stroke(SKUNK_MOON, "".join([
        shape(head, [("M", 1, -16.4), ("C", -3.5, -17.4, -6.8, -15, -8.2, -11.6)]),
        shape(torso, [("M", -4, -31.4), ("C", -10, -28.5, -14.4, -21, -14.6, -12)]),
    ]), 0.8, 0.4)

    leg_parts(near_leg, feet[0], SKUNK, 9)
    e, w = arm_parts(arm(phase + math.pi), SKUNK, 10)
    art.stroke(SKUNK_MOON, side_stroke(shoulder, e, 5.0, 0.15, 0.7, -1), 0.7, 0.35)
    eyes(art, "#E2A64C", [head(-6.6, -8.0)], 1.5, 0.6)

    # The stink, a faint haze rising off its back and shoulders.
    haze = ""
    for k_, (x0, y0) in enumerate(((10, -30), (4, -33), (12, -18))):
        base = torso(x0, y0)
        drift = 1.6 * math.sin(phase + k_ * 2.1)
        haze += path([("M", base[0], base[1] - 2), ("C", base[0] + 3 + drift, base[1] - 5, base[0] - 2 + drift, base[1] - 8,
                                                      base[0] + 1.5 + drift, base[1] - 11)])
    art.stroke(SKUNK_HAZE, haze, 0.8, 0.18)
    return art


# Two-Toed Tom: a huge old bull alligator in the high walk, its belly lifted off the mud. Heavier
# than the caiman in every way: a broad, blunt, rounded snout with the upper teeth showing down the
# jaw, a deep jowl, a thick back studded with rows of keeled scutes, and a tail as long as the body
# that carries a double crest into a single one. The near forefoot has only two toes left, the rest
# taken by the trap, and a stump where they were.

TOM = "#25281D"
TOM_FAR = "#34372A"
TOM_DETAIL = "#3E4231"
TOM_DARK = "#1A1C14"
TOM_BELLY = "#5E5C45"
TOM_MOON = "#9DA089"
TOM_TOOTH = "#CFC8B3"

# The outline, snout tip round the back to the tail tip and along the belly back to the chin.
TOM_TOP = [(1.6, 81.4), (2.6, 79.4), (5, 78.6), (9, 78), (13, 76.9), (17, 75.8), (21, 76.0), (24, 75.6), (29, 72.8),
           (36, 71.2), (44, 70.8), (52, 71.0), (58, 72.0), (65, 74.4), (73, 78.2), (81, 82.2), (89, 86.4), (95, 89.6), (98.6, 91.6)]
TOM_BOTTOM = [(97.6, 92.4), (90, 91.2), (81, 89.4), (72, 88.2), (63, 87.8), (54, 88.6), (44, 89.0), (34, 88.8), (27, 87.8),
              (21, 86.8), (14, 85.8), (7, 84.8), (3, 83.8)]


def along(points, x):
    """The y of the polyline `points` (sorted by x) at x."""
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        if x0 <= x <= x1:
            return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
    return points[-1][1] if x > points[-1][0] else points[0][1]


def two_toed_tom(phase):
    art = Art()
    dy = 0.5 * math.sin(2 * phase)
    sway = math.sin(phase)

    def bend(p):
        # The body rises and falls a little with the stride, and the tail swings more towards its tip.
        x, y = p
        t = max(0.0, (x - 60) / 38)
        return (x, y + dy * (1 - t) + sway * 1.8 * t * t)

    def leg(root, ph, color, fore, two_toed=False):
        fwd, lift = foot_cycle(ph, 12, 2.4, duty=0.72)
        foot = (root[0] - fwd - (1.5 if fore else 0.5), GROUND - 1.3 - lift)
        ankle = (foot[0] + (0.8 if fore else 2.6), foot[1] - 1.9)
        joint = reach(root, ankle, 6.6 if fore else 7.6, 6.4, 1 if fore else -1)
        art.fill(color, capsule(root, joint, 4.2 if fore else 5.4, 3.1) + capsule(joint, ankle, 3.1, 2.3))
        # The foot: a broad pad, and toes splayed forward, each a tapering finger with a claw.
        art.fill(color, path([("M", ankle[0] + 2.2, ankle[1] - 0.6), ("C", ankle[0] + 2.6, foot[1] + 1.2, ankle[0] - 1, foot[1] + 1.4,
                                                                         ankle[0] - 2.6, foot[1] + 0.6), ("L", ankle[0] - 1.8, ankle[1]), ("Z",)]))
        spreads = (-1.9, 1.5) if two_toed else ((-2.2, -1.1, 0, 1.1, 2.2) if fore else (-1.8, -0.6, 0.6, 1.8))
        length = 3.4 if fore else 4.2
        for s in spreads:
            tip = (foot[0] - length + s * 0.9, foot[1] + 1.0 + 0.15 * abs(s))
            art.fill(color, capsule((ankle[0] - 1.2 + s * 0.3, foot[1] + 0.2), tip, 0.75, 0.38))
        if two_toed:
            # The healed stump where the trap took the others.
            art.fill(color, circle((ankle[0] - 2.4, foot[1] + 0.5), 0.9))
        return joint, ankle

    shoulder, hip = (29, 81.0 + dy), (55, 80.0 + dy)
    leg(shoulder, phase + math.pi * 1.5, TOM_FAR, True)
    leg(hip, phase + math.pi, TOM_FAR, False)

    top = [bend(p) for p in TOM_TOP]
    bottom = [bend(p) for p in TOM_BOTTOM]
    art.fill(TOM, spline(top + bottom))
    # The raised orbit over the eye and the knob of the nostrils on the tip of the snout.
    art.fill(TOM, circle((16.4, 75.6 + dy), 1.9) + circle((3.4, 79.0 + dy), 1.1))

    # The crest: low keeled scutes in a double row over the back, merging into one tall row down
    # the tail, each sitting on the line of the back.
    crest = ""
    for i, x in enumerate([26 + 2.7 * k for k in range(27)]):
        y = along(top, x)
        h = 1.1 if x < 60 else 1.1 + 1.7 * (x - 60) / 36
        w = 1.0 if x < 60 else 1.0 + 0.2 * (x - 60) / 36
        crest += poly([(x - w, y + 1.0), (x - 0.1, y - h), (x + w, y + 1.0)])
        if x < 62:
            crest += poly([(x + 0.4, y + 1.6), (x + 1.3, y - 0.5), (x + 2.2, y + 1.6)])
    art.fill(TOM, crest)

    # Rows of osteoderms down the back and flank, as small, staggered keels, fading down the side.
    plates = ""
    for row, (depth, x0, x1) in enumerate(((3.0, 28, 60), (5.6, 30, 59), (8.2, 32, 57))):
        x = x0 + (1.3 if row % 2 else 0)
        while x < x1:
            y = along(top, x) + depth
            plates += path([("M", x - 0.8, y + 0.3), ("Q", x, y - 0.6, x + 0.8, y + 0.3), ("Z",)])
            x += 2.6
    art.fill(TOM_DETAIL, plates, 0.7)
    # Dark bands down the tail, faint, leaning back with its taper.
    bands = ""
    for x in range(64, 96, 4):
        y0, y1 = along(top, x), along(bottom[::-1], x)
        bands += segment((x - 0.6, y0 + 1.0), (x + 0.9, y1 - 0.8), 0, 1)
    art.stroke(TOM_DARK, bands, 1.4, 0.45)

    # The paler belly and throat, and the jaw line rising at the back in the grin, the upper teeth
    # showing all along it.
    art.stroke(TOM_BELLY, spline([(3.6, 83.2 + dy), (14, 85.0 + dy), (27, 87.0 + dy), (44, 88.2 + dy), (60, 87.2 + dy)], closed=False),
               1.1, 0.5)
    art.stroke(TOM_DARK, spline([(2.2, 82.0 + dy), (8, 82.5 + dy), (14, 83.1 + dy), (18.5, 82.9 + dy), (22, 81.0 + dy)], closed=False),
               0.8, 0.9)
    art.fill(TOM_TOOTH, "".join(poly([(x - 0.45, y + dy), (x, y + 1.0 + dy), (x + 0.45, y + dy)])
                                for x, y in ((4.4, 82.15), (6.6, 82.35), (8.8, 82.55), (11, 82.75), (13.2, 82.95), (15.6, 83.0), (17.9, 82.8))),
             0.85)
    # The scaly brow ridge before the eye.
    art.stroke(TOM_DETAIL, path([("M", 13.4, 76.8), ("Q", 11.4, 77.4, 9.6, 77.9)], 0, dy), 0.7, 0.8)

    hk, ha = leg(hip, phase, TOM, False)
    fe, fa = leg(shoulder, phase + math.pi * 0.5, TOM, True, two_toed=True)

    art.stroke(TOM_MOON, "".join([
        spline([(2.2, 80.0 + dy), (5, 78.7 + dy), (9, 78.1 + dy), (13, 77.0 + dy)], closed=False),
        spline([(23, 75.4 + dy), (29, 72.6 + dy), (36, 71.1 + dy), (46, 70.8 + dy)], closed=False),
        side_stroke(hip, hk, 5.4, 0.2, 0.8, 1, inset=0.7),
        side_stroke(fe, fa, 3.1, 0.1, 0.8, 1, inset=0.6),
    ]), 0.7, 0.45)
    eyes(art, "#E3A83A", [(16.4, 75.3 + dy)], 1.7, 0.7)
    return art


# Pinky, the St. Johns River monster, as the 1975 boaters told it: it rears up out of the river on
# a long neck, a dinosaur's head the size of a man's with slanting eyes and a pair of horns like a
# snail's, gill frills behind the jaw, and its skin the pink of boiled shrimp. Two humps of its back
# roll behind it in the swell. It never comes out any further than that.

PINKY = "#A0625A"
PINKY_FAR = "#7E4A44"
PINKY_BELLY = "#C99488"
PINKY_DETAIL = "#6A3B36"
PINKY_MOON = "#F2CDBF"
RIVER = "#141B1A"


def pinky(phase):
    art = Art()
    water = GROUND - 5.0
    heave = 0.9 * math.sin(phase)

    # The humps behind, rolling one after the other, the further one a shade darker.
    for x0, x1, h, lag, color in ((76, 96, 7.0, 2.2, PINKY_FAR), (52, 74, 9.5, 1.1, PINKY)):
        rise = h + 2.4 * math.sin(phase - lag)
        mid = (x0 + x1) / 2
        hump = path([("M", x0, water + 1), ("C", x0 + 2, water - rise, mid - 4, water - rise - 0.8, mid, water - rise - 0.8),
                     ("C", mid + 4, water - rise - 0.8, x1 - 2, water - rise, x1, water + 1), ("Z",)])
        art.fill(color, hump)
        art.stroke(PINKY_DETAIL, "".join(segment((x, water - rise * 0.55), (x + 1.2, water - rise * 0.25), 0, 1)
                                         for x in (mid - 6, mid - 2, mid + 2, mid + 6)), 0.6, 0.6)
        art.stroke(PINKY_MOON, path([("M", x0 + 2.5, water - rise * 0.6), ("C", x0 + 4, water - rise, mid - 4, water - rise - 0.6, mid + 1, water - rise - 0.7)]),
                   0.6, 0.45)

    # The neck rises from the water and bends forward at the top, swaying as it looks about.
    look = math.sin(phase)
    pts = [(40 + heave * 0.5, water + 1.0)]
    angle = 176.0
    n = 14
    for k in range(n):
        t = k / (n - 1)
        angle += (1.0 + 13.0 * t ** 2) + 1.6 * look * t
        pts.append(ray(pts[-1], angle, 4.2))
    neck = taper(pts, 6.4, 3.4)
    art.fill(PINKY, neck)

    def normal(k):
        # The unit normal at point k, on the neck's back (+x) side while it rises.
        (ax, ay), (bx, by) = pts[max(0, k - 1)], pts[min(n, k + 1)]
        d = math.hypot(bx - ax, by - ay) or 1
        return -(by - ay) / d, (bx - ax) / d

    def radius(k):
        return 6.4 + (3.4 - 6.4) * k / n

    # The paler throat down the front of the neck.
    throat = []
    for k in range(1, n - 1):
        nx, ny = normal(k)
        throat.append((pts[k][0] - nx * radius(k) * 0.55, pts[k][1] - ny * radius(k) * 0.55))
    art.stroke(PINKY_BELLY, "M" + "L".join(f"{f(x)},{f(y)}" for x, y in throat), 1.8, 0.65)
    # Wrinkles across the neck.
    wr = ""
    for k in range(2, n - 2, 2):
        nx, ny = normal(k)
        r = radius(k)
        wr += segment((pts[k][0] + nx * r * 0.7, pts[k][1] + ny * r * 0.7), (pts[k][0] - nx * r * 0.2, pts[k][1] - ny * r * 0.2), 0, 1)
    art.stroke(PINKY_DETAIL, wr, 0.6, 0.55)

    # The head at the top, as big as a man's, pointing forward and a little down.
    tip = pts[-1]
    head_frame = Frame(tip, 270 - angle - 6 + 4 * look)

    def hd(x, y):
        return head_frame(x * 1.4, y * 1.4)
    skull = shape(hd, [
        ("M", 3, -2.6), ("C", 1, -5, -3, -5.6, -6, -5), ("C", -9, -4.4, -12, -3, -13.6, -1.6),
        ("C", -14.6, -0.6, -14.4, 0.8, -13.2, 1.4), ("C", -10, 2.6, -6, 3.4, -2, 3.6), ("C", 1, 3.6, 3.4, 2, 3.6, 0), ("Z",),
    ])
    jaw = shape(hd, [("M", -12.6, 1.2), ("C", -9, 2.2, -5, 2.8, -1.4, 3.0)])
    horns = "".join(capsule(hd(x, -4.6), hd(x + 1.6, -8.6), 0.55, 0.45) + circle(hd(x + 1.6, -8.8), 0.9) for x in (-4.0, -1.4))
    frill = shape(hd, [("M", 2.4, -2.2), ("L", 6.2, -4.4), ("L", 5.0, -1.4), ("L", 7.0, 0.2), ("L", 4.4, 1.0),
                       ("L", 5.6, 3.6), ("L", 2.4, 2.4), ("Z",)])
    art.fill(PINKY_FAR, frill)
    art.fill(PINKY, skull + horns)
    art.stroke(PINKY_DETAIL, jaw + shape(hd, [("M", -12.8, -2.0), ("L", -12.0, -1.6)]), 0.6, 0.9)
    art.stroke(PINKY_MOON, shape(hd, [("M", 1.6, -4.4), ("C", -2, -5.6, -7, -5, -12.6, -2.6)]), 0.6, 0.5)
    # A slanting eye.
    eye = hd(-5.6, -2.4)
    art.fill("#E7C76A", path([("M", eye[0] - 1.4, eye[1] + 0.5), ("Q", eye[0], eye[1] - 1.0, eye[0] + 1.5, eye[1] - 0.6),
                              ("Q", eye[0], eye[1] + 0.6, eye[0] - 1.4, eye[1] + 0.5), ("Z",)]), 0.95)
    art.fill("#E7C76A", circle(eye, 1.9), 0.25)

    # The river, over the bottom of the neck and humps, with ripples spreading round the neck.
    art.fill(RIVER, path([("M", 0, water + 0.6), ("Q", 25, water - 0.4 - heave * 0.3, 50, water + 0.6), ("Q", 75, water + 1.6 + heave * 0.3, 100, water + 0.6),
                          ("L", 100, GROUND), ("L", 0, GROUND), ("Z",)]))
    ripples = "".join(path([("M", cx - w, water + 1.4), ("Q", cx, water + 0.2 - 0.6 * math.sin(phase + cx), cx + w, water + 1.4)])
                      for cx, w in ((pts[0][0], 9), (pts[0][0], 14), (64, 12), (86, 10), (14, 8)))
    art.stroke(MOON, ripples, 0.6, 0.35)
    return art


# ---- Lake and river serpents ----------------------------------------------------------------------
# One rig for the serpents seen in humps with a neck raised at one end, with parts that set each
# apart. They swim: the neck leans forward over the bow wave and the humps roll from front to back as
# it goes, with the waterline at SERPENT_WATER, where the scene cuts swimmers off. Two rear up in
# place instead, like Pinky. The White River Monster is crusty grey, short in the neck, with a horn on
# its forehead and a spiny ridge down its back, as the 1971 witnesses told it. The Carbuncle of
# Coventry is a long, dark, slender snake with a red gem in its forehead that lights the water.
#
# The swimmers, all regional versions of one kind of creature:
#   - Flathead: dark, a long neck and a reptile's head. Bessie, the Bear Lake Monster and the
#     Pacific serpent share it.
#   - Champ: the Mansi photograph, a slender neck held high with a small head.
#   - Caddy: a horse-like head on a long neck. The Atlantic serpent, "a head like a snake's or a
#     horse's", shares it.
#   - Smetty: as thick as a tree trunk, the bay brown of the "wet bay mare" of 1924, with a bony
#     ridge down its back like a horse's mane.
#   - The Altamaha-ha: eel-like and low, a porpoise's head and two front flippers paddling.

SERPENT_WATER = 70.0
WAKE = "#C7CDD1"

WHITEY = "#6B6A62"
WHITEY_FAR = "#56554E"
WHITEY_DETAIL = "#43423C"
WHITEY_BELLY = "#8C897E"
WHITEY_MOON = "#CFCBBE"
WHITEY_HORN = "#B5AE9C"

CARBUNCLE = "#3B4534"
CARBUNCLE_FAR = "#2D3528"
CARBUNCLE_DETAIL = "#252C20"
CARBUNCLE_BELLY = "#6E7558"
CARBUNCLE_MOON = "#AEB89E"
CARBUNCLE_GEM = "#E0303A"
CARBUNCLE_GLINT = "#FFD0C8"

FLATHEAD = ("#403C35", "#312E29", "#2A2723", "#58544B", "#B3AD9F")
CHAMP = ("#4B4339", "#3A342C", "#302A24", "#6A6152", "#BDB4A3")
CADDY = ("#463F33", "#363027", "#2D2821", "#675D4C", "#B9B09D")
SMETTY = ("#5A4231", "#463325", "#38291E", "#7A5E48", "#C9B39C")
ALTIE = ("#545249", "#424038", "#36342E", "#7A776B", "#C4C0B2")


def serpent_humps(art, phase, humps, water, coat, far, detail, moon, ridge=None, swim=False):
    """
    Humps rolling behind the neck, listed far first; the further ones a shade darker. A swimmer's
    roll runs from front to back, each hump rising as the one in front of it falls.
    """
    for i, (x0, x1, h, lag) in enumerate(humps):
        color = far if i < len(humps) - 1 else coat
        if swim:
            rise = h * (0.72 + 0.28 * math.sin(phase - lag))
            slide = 1.2 * math.cos(phase - lag)
        else:
            rise = h + 2.2 * math.sin(phase - lag)
            slide = 0.0
        x0, x1 = x0 + slide, x1 + slide
        top = [(x0 + (x1 - x0) * u, water + 1.0 - (rise + 1.0) * math.sin(math.pi * u) ** 0.75)
               for u in (k / 16 for k in range(17))]
        if ridge:
            kind, size = ridge
            marks = ""
            for k in range(3, 14, 2):
                (ax, ay), (bx, by) = top[k - 1], top[k + 1]
                cx, cy = top[k]
                d = math.hypot(bx - ax, by - ay) or 1
                nx, ny = (by - ay) / d, -(bx - ax) / d
                marks += ridge_mark(kind, (ax, ay + 0.4), (cx, cy), (bx, by + 0.4), (nx, ny), size)
            art.fill(detail, marks)
        art.fill(color, poly(top))
        mid = (x0 + x1) / 2
        art.stroke(detail, "".join(segment((x, water - rise * 0.55), (x + 1.2, water - rise * 0.25), 0, 1)
                                   for x in (mid - (x1 - x0) * 0.25, mid, mid + (x1 - x0) * 0.25)), 0.6, 0.6)
        art.stroke(moon, "M" + "L".join(f"{f(x)},{f(y + 0.5)}" for x, y in top[2:8]), 0.6, 0.45)


def ridge_mark(kind, a, c, b, n, size):
    """One mark of a ridge standing up from a back between a and b: a spike, or a blunt bony plate."""
    nx, ny = n
    if kind == "plates":
        return poly([a, (a[0] + (c[0] - a[0]) * 0.4 + nx * size * 0.8, a[1] + (c[1] - a[1]) * 0.4 + ny * size * 0.8),
                     (c[0] + nx * size, c[1] + ny * size),
                     (b[0] + (c[0] - b[0]) * 0.4 + nx * size * 0.8, b[1] + (c[1] - b[1]) * 0.4 + ny * size * 0.8), b])
    return poly([a, (c[0] + nx * size, c[1] + ny * size), b])


def serpent_neck(art, phase, base, n, step, r0, r1, start, curl, look, coat, detail, belly, moon, ridge=None, scales=False):
    """
    A neck from the water up to the head: it leaves the water at `start` (a ray angle, 180 straight
    up) and arches forward to the head, like a swan's. Returns its points and the angle at the top.
    """
    pts = [base]
    angle = start
    for k in range(n):
        t = k / (n - 1)
        angle -= curl * t ** 2 + 1.6 * look * t
        pts.append(ray(pts[-1], angle, step))

    def normal(k):
        # The unit normal at point k, on the neck's back (+x) side while it rises.
        (ax, ay), (bx, by) = pts[max(0, k - 1)], pts[min(n, k + 1)]
        d = math.hypot(bx - ax, by - ay) or 1
        return -(by - ay) / d, (bx - ax) / d

    def radius(k):
        return r0 + (r1 - r0) * k / n

    if ridge:
        kind, size = ridge
        marks = ""
        for k in range(1, n - 1):
            nx, ny = normal(k)
            r = radius(k)
            (ax, ay), (bx, by) = pts[k - 1], pts[k + 1]
            marks += ridge_mark(kind, (ax + nx * r * 0.8, ay + ny * r * 0.8), (pts[k][0] + nx * r, pts[k][1] + ny * r),
                                (bx + nx * r * 0.8, by + ny * r * 0.8), (nx, ny), size)
        art.fill(detail, marks)
    art.fill(coat, taper(pts, r0, r1))
    # The paler throat down the front of the neck, and scales or creases across it.
    throat = []
    for k in range(1, n - 1):
        nx, ny = normal(k)
        throat.append((pts[k][0] - nx * radius(k) * 0.55, pts[k][1] - ny * radius(k) * 0.55))
    art.stroke(belly, "M" + "L".join(f"{f(x)},{f(y)}" for x, y in throat), 1.6 if scales else 2.0, 0.6)
    marks = ""
    for k in range(2, n - 1, 1 if scales else 2):
        nx, ny = normal(k)
        r = radius(k)
        if scales:
            # A snake's scales: little chevrons down the back of the neck.
            p = (pts[k][0] + nx * r * 0.45, pts[k][1] + ny * r * 0.45)
            q0, q1 = pts[k - 1], pts[min(n, k + 1)]
            ux, uy = (q1[0] - q0[0]) / 2, (q1[1] - q0[1]) / 2
            m = math.hypot(ux, uy) or 1
            ux, uy = ux / m * 1.1, uy / m * 1.1
            marks += f"M{f(p[0] - ux + nx * 0.9)},{f(p[1] - uy + ny * 0.9)}L{f(p[0])},{f(p[1])}L{f(p[0] - ux - nx * 0.9)},{f(p[1] - uy - ny * 0.9)}"
        else:
            marks += segment((pts[k][0] + nx * r * 0.75, pts[k][1] + ny * r * 0.75), (pts[k][0] - nx * r * 0.15, pts[k][1] - ny * r * 0.15), 0, 1)
    art.stroke(detail, marks, 0.6, 0.6)
    # Moonlight along the top of the arch.
    art.stroke(moon, "M" + "L".join(f"{f(p[0] + normal(k)[0] * radius(k) * 0.8)},{f(p[1] + normal(k)[1] * radius(k) * 0.8)}"
                                    for k, p in enumerate(pts[n // 2:n], n // 2)), 0.6, 0.4)
    return pts, angle


# Head outlines in the head's own frame: facing -x, the back of the skull at the top of the neck.
HEADS = {
    # A reptile's: a flat crown and a long, blunt snout.
    "reptile": [("M", 3, -2.6), ("C", 1, -4.8, -3, -5.2, -6, -4.8), ("C", -9, -4.2, -12, -3, -13.4, -1.4),
                ("C", -14.2, -0.4, -13.8, 0.8, -12.8, 1.4), ("C", -10, 2.6, -6, 3.4, -2, 3.6), ("C", 1, 3.6, 3.4, 2, 3.6, 0), ("Z",)],
    # A horse's: a long face sloping down from the brow to a deep, rounded muzzle.
    "horse": [("M", 3, -3.4), ("C", 1, -5.8, -3, -6, -5.4, -5.2), ("C", -8.6, -4, -12.4, -2.2, -14.6, 0.2),
              ("C", -15.8, 1.6, -15.2, 3.4, -13.4, 3.8), ("C", -10.6, 4.2, -7.4, 3.6, -4.4, 3.8),
              ("C", -1.6, 4.4, 2.6, 3.2, 3.6, 0.4), ("Z",)],
    # A porpoise's: a round, bulging forehead dropping to a short beak.
    "porpoise": [("M", 3, -2.8), ("C", 2, -6.2, -5.4, -7, -8.6, -4.6), ("C", -10.4, -3.2, -11.4, -1.8, -14.4, -1.3),
                 ("C", -15.4, -0.8, -15.2, 0.6, -14, 0.9), ("C", -10, 2.4, -5, 3.4, -1, 3.4), ("C", 1.5, 3.4, 3.4, 2, 3.6, 0), ("Z",)],
}
# Where each head's mouth line runs, and its eye sits.
MOUTHS = {"reptile": [("M", -12.4, 1.2), ("C", -9, 2.2, -5, 2.8, -1.4, 3.0)],
          "horse": [("M", -14.6, 2.0), ("C", -12.4, 2.6, -10.4, 2.6, -8.6, 2.4)],
          "porpoise": [("M", -14.2, 0.3), ("C", -11, 1.4, -7, 1.8, -4.6, 1.6)]}
HEAD_EYES = {"reptile": (-8.6, -2.0), "horse": (-4.2, -3.0), "porpoise": (-7.6, -2.2)}


def serpent_head(art, tip, angle, look, kind, scale, stretch, coat, detail, moon, eye, horn=False, gem=False, phase=0.0,
                 water=None):
    """The head on the top of the neck, carried on from it, nose a little down, nodding as it looks about."""
    head_frame = Frame(tip, 90 - angle + 10 + 3 * look)

    def hd(x, y):
        return head_frame(x * scale * stretch if x < 0 else x * scale, y * scale)

    if horn:
        # One horn on the forehead, thick at the root and curving up and forward.
        art.fill(WHITEY_HORN, shape(hd, [("M", -4.0, -4.4), ("C", -4.8, -7.5, -6.6, -10.2, -9.4, -11.6),
                                         ("C", -8.4, -9.6, -7.4, -7.0, -7.0, -4.6), ("Z",)]))
        art.stroke(WHITEY_DETAIL, shape(hd, [("M", -5.0, -6.4), ("L", -6.2, -6.0), ("M", -6.0, -8.4), ("L", -7.0, -8.0)]), 0.5, 0.6)
    if kind == "horse":
        # Small pricked ears behind the brow.
        art.fill(detail, shape(hd, [("M", 0.4, -5.2), ("L", 1.4, -8.6), ("L", 2.6, -4.8), ("Z",)]))
    art.fill(coat, shape(hd, HEADS[kind]))
    nostril = {"reptile": [("M", -12.6, -1.8), ("L", -11.8, -1.4)], "horse": [("M", -14.0, -0.2), ("L", -13.0, 0.2)],
               "porpoise": [("M", -6.6, -5.8), ("L", -5.6, -5.4)]}[kind]
    art.stroke(detail, shape(hd, MOUTHS[kind] + nostril), 0.6, 0.9)
    brow = {"reptile": [("M", 1.6, -4.2), ("C", -2, -5.2, -7, -4.8, -12.4, -2.4)],
            "horse": [("M", 1.6, -5.0), ("C", -2, -5.8, -7, -4.4, -13.4, -0.6)],
            "porpoise": [("M", 1.6, -4.6), ("C", -1, -6.4, -6, -6.4, -9, -4.2)]}[kind]
    art.stroke(moon, shape(hd, brow), 0.6, 0.5)
    if gem:
        # The carbuncle in its forehead, glowing and pulsing, lighting the water below.
        pulse = 0.5 + 0.5 * math.sin(phase * 2)
        g = hd(-5.0, -4.0)
        r = 1.15 * scale
        art.fill(CARBUNCLE_GEM, circle(g, r * 5.5), 0.08 + 0.05 * pulse)
        art.fill(CARBUNCLE_GEM, circle(g, r * 2.8), 0.18 + 0.1 * pulse)
        art.fill(CARBUNCLE_GEM, poly([hd(-6.3, -4.0), hd(-5.0, -5.1), hd(-3.7, -4.0), hd(-5.0, -3.0)]))
        art.fill(CARBUNCLE_GLINT, circle(hd(-5.3, -4.4), 0.35 * scale), 0.9)
        art.fill(CARBUNCLE_GEM, path([("M", g[0] - 10, water + 2.0), ("Q", g[0], water + 0.6, g[0] + 10, water + 2.0),
                                      ("Q", g[0], water + 3.4, g[0] - 10, water + 2.0), ("Z",)]), 0.12 + 0.08 * pulse)
    ex, ey = HEAD_EYES[kind]
    eyes(art, eye, [hd(ex, ey)], 1.1, 0.55)


def flipper(art, phase, root, color, detail, scale=1.0):
    """A front flipper paddling at the waterline: back through the water, then forward clear of it."""
    sweep = 35 * math.sin(phase)
    fr = Frame(root, -60 + sweep)
    art.fill(color, shape(fr, [("M", 0, -1.2 * scale), ("C", -3 * scale, -2.2 * scale, -7 * scale, -1.4 * scale, -9 * scale, 0.6 * scale),
                               ("C", -6 * scale, 1.6 * scale, -2.5 * scale, 1.8 * scale, 0, 1.2 * scale), ("Z",)]))
    art.stroke(detail, shape(fr, [("M", -1.5 * scale, 0), ("L", -7 * scale, 0.4 * scale)]), 0.5, 0.5)


def wakes(art, phase, neck_x, r0, humps):
    """The bow wave off the front of the neck, a curl where each hump cuts the water, and a trail behind."""
    w = SERPENT_WATER - 0.2
    reach = 9 + 1.5 * math.sin(phase)
    bow = (f"M{f(neck_x - r0)},{f(w)}Q{f(neck_x - r0 - reach * 0.45)},{f(w - 1.6)} {f(neck_x - r0 - reach)},{f(w)}"
           f"M{f(neck_x - r0 - 2)},{f(w + 0.2)}Q{f(neck_x - r0 - reach * 0.7)},{f(w - 0.8)} {f(neck_x - r0 - reach * 1.4)},{f(w + 0.2)}")
    curls = "".join(f"M{f(x0 - 3)},{f(w)}Q{f(x0 - 1)},{f(w - 1.0)} {f(x0 + 0.5)},{f(w - 0.2)}"
                    f"M{f(x1 - 0.5)},{f(w - 0.2)}Q{f(x1 + 1.5)},{f(w - 0.8)} {f(x1 + 4)},{f(w)}" for x0, x1, _, _ in humps)
    tail = max(x1 for _, x1, _, _ in humps)
    trail = "".join(f"M{f(min(96.0, tail + 2 + k * 1.5))},{f(w)}L{f(min(98.0, tail + 5 + k * 1.5 + 1.5 * math.sin(phase + k)))},{f(w)}" for k in range(2))
    art.stroke(WAKE, bow + curls + trail, 0.5, 0.35)


def swimming_serpent(phase, colors, humps, neck, head, ridge=None, flippers=False):
    """
    A lake or river serpent swimming. `neck` is (base x, steps, step length, base radius, tip radius,
    lean, curl), where lean is its ray angle leaving the water; `head` is (kind, scale, stretch).
    """
    coat, far, detail, belly, moon = colors
    art = Art()
    water = SERPENT_WATER
    look = math.sin(phase)
    serpent_humps(art, phase, humps, water, coat, far, detail, moon, ridge=ridge, swim=True)
    base_x, n, step, r0, r1, lean, curl = neck
    # The neck dips and lifts with each roll, half a beat behind the front hump.
    base = (base_x, water + 1.0)
    if flippers:
        flipper(art, phase + math.pi * 0.5, (base_x - r0 * 0.2, water - 0.6), far, detail)
    pts, angle = serpent_neck(art, phase, base, n, step, r0, r1, lean + 3 * math.sin(phase - 0.6), curl, look * 0.6,
                              coat, detail, belly, moon, ridge=ridge)
    if flippers:
        flipper(art, phase, (base_x - r0 * 0.7, water - 0.4), coat, detail)
    kind, scale, stretch = head
    serpent_head(art, pts[-1], angle, look * 0.6, kind, scale, stretch, coat, detail, moon, "#D9C36A")
    wakes(art, phase, base_x, r0, humps)
    return art


def rearing_serpent(phase, coat, far, detail, belly, moon, humps, neck, head, ridge=None, horn=False, gem=False,
                    eye="#D9C36A"):
    """
    A serpent rearing out of the water in place, like Pinky, with its humps rolling behind it.
    `neck` is (base x, steps, step length, base radius, tip radius, curl); `head` is (scale, stretch).
    """
    art = Art()
    water = GROUND - 5.0
    heave = 0.9 * math.sin(phase)
    look = math.sin(phase)
    serpent_humps(art, phase, humps, water, coat, far, detail, moon, ridge=ridge)
    base_x, n, step, r0, r1, curl = neck
    pts, angle = serpent_neck(art, phase, (base_x + heave * 0.5, water + 1.0), n, step, r0, r1, 188.0, curl, look,
                              coat, detail, belly, moon, ridge=ridge, scales=gem)
    scale, stretch = head
    serpent_head(art, pts[-1], angle, look, "reptile", scale, stretch, coat, detail, moon, eye, horn=horn, gem=gem,
                 phase=phase, water=water)

    # The water, over the bottom of the neck and humps, with ripples spreading round the neck.
    art.fill(RIVER, path([("M", 0, water + 0.6), ("Q", 25, water - 0.4 - heave * 0.3, 50, water + 0.6), ("Q", 75, water + 1.6 + heave * 0.3, 100, water + 0.6),
                          ("L", 100, GROUND), ("L", 0, GROUND), ("Z",)]))
    ripples = "".join(path([("M", cx - w, water + 1.4), ("Q", cx, water + 0.2 - 0.6 * math.sin(phase + cx), cx + w, water + 1.4)])
                      for cx, w in [(pts[0][0], 9), (pts[0][0], 14)] + [((x0 + x1) / 2, (x1 - x0) * 0.6) for x0, x1, _, _ in humps])
    art.stroke(MOON, ripples, 0.6, 0.35)
    return art


def flathead_lake_monster(phase):
    return swimming_serpent(phase, FLATHEAD, humps=[(79, 94, 6.0, 2.8), (63, 77, 8.0, 1.9), (45, 61, 9.5, 1.0)],
                            neck=(31, 9, 3.6, 4.6, 2.8, 172, 14), head=("reptile", 0.95, 1.0))


def champ(phase):
    return swimming_serpent(phase, CHAMP, humps=[(70, 92, 7.0, 2.0), (50, 66, 8.5, 1.0)],
                            neck=(33, 11, 3.6, 3.6, 2.0, 178, 12), head=("reptile", 0.72, 1.2))


def caddy(phase):
    return swimming_serpent(phase, CADDY, humps=[(81, 94, 5.0, 3.0), (66, 78, 6.5, 2.0), (50, 63, 7.5, 1.0)],
                            neck=(33, 10, 3.6, 4.0, 2.8, 174, 13), head=("horse", 0.95, 1.0))


def smetty(phase):
    return swimming_serpent(phase, SMETTY, humps=[(74, 94, 8.0, 2.2), (52, 71, 10.0, 1.1)],
                            neck=(30, 7, 3.8, 5.4, 3.8, 170, 18), head=("reptile", 1.1, 1.0), ridge=("plates", 2.2))


def altamaha_ha(phase):
    return swimming_serpent(phase, ALTIE, humps=[(83, 94, 4.0, 3.3), (70, 81, 5.0, 2.4), (55, 67, 6.0, 1.5)],
                            neck=(30, 7, 3.6, 4.2, 3.2, 166, 16), head=("porpoise", 1.0, 1.0), flippers=True)


def white_river_monster(phase):
    return rearing_serpent(phase, WHITEY, WHITEY_FAR, WHITEY_DETAIL, WHITEY_BELLY, WHITEY_MOON,
                           humps=[(74, 97, 9.0, 2.2), (46, 72, 12.5, 1.1)], neck=(30, 8, 4.4, 8.0, 5.2, 24.0),
                           head=(1.55, 1.0), ridge=("spikes", 2.6), horn=True, eye="#C9B46A")


def carbuncle(phase):
    return rearing_serpent(phase, CARBUNCLE, CARBUNCLE_FAR, CARBUNCLE_DETAIL, CARBUNCLE_BELLY, CARBUNCLE_MOON,
                           humps=[(80, 96, 5.0, 3.0), (62, 77, 6.5, 2.0), (45, 59, 7.5, 1.0)],
                           neck=(34, 15, 4.0, 4.4, 2.6, 13.0), head=(1.05, 1.35), gem=True)

# The giant penguin of Clearwater: a penguin standing as tall as a man, side-on and waddling, with
# a little head and short bill, a fat body, flippers held out from its sides and swinging with the
# rock of each step, and broad three-toed feet. A dark back, a pale front.

PENGUIN = "#2A2C31"
PENGUIN_FAR = "#202226"
PENGUIN_FRONT = "#AAA79D"
PENGUIN_DETAIL = "#3F4248"
PENGUIN_FOOT = "#5F5547"
PENGUIN_FOOT_FAR = "#4A4237"
PENGUIN_MOON = "#C9CCD1"


def giant_penguin(phase):
    art = Art()

    def foot(ph, color):
        fwd, lift = foot_cycle(ph, 7.0, 1.8, duty=0.6)
        x, y = 50 - fwd, GROUND - lift - 1.45
        # A broad, webbed, three-toed foot, toes forward, the heel lifting first.
        tilt = 6 * lift
        fr = Frame((x, y), tilt)
        big = lambda u, v: fr(u * 1.45, v * 1.45)  # noqa: E731
        art.fill(color, shape(big, [("M", 3.6, 0), ("L", 3.6, -2.2), ("C", 0, -3.4, -4, -2.6, -6.8, -1.2),
                                   ("L", -9.4, -0.4), ("L", -7.0, 0), ("L", -9.0, 0.6), ("L", -5.0, 0.4), ("L", -6.4, 1.0),
                                   ("L", -2.0, 0.4), ("Z",)]))
        return (x, y), lift

    far_foot, _ = foot(phase + math.pi, PENGUIN_FOOT_FAR)

    # The waddle: it rocks onto each foot in turn, tipping a little forward and back, and bobs.
    rock = 4.0 * math.sin(phase)
    bob = -1.2 * abs(math.cos(phase))
    body = Frame((50, GROUND - 3.0 + bob), rock)
    flap = 8 * math.sin(2 * phase)

    # The far flipper, held out in front of the body and showing past the belly.
    far_flip = Frame(body(-6, -55), -38 - flap)
    art.fill(PENGUIN_FAR, shape(far_flip, [("M", -2.4, 0), ("C", -3.6, 10, -2.6, 20, 0.4, 27), ("C", 2.6, 20, 3, 10, 2.4, 0), ("Z",)]))

    outline = [(-3, 0.5), (-12, -6), (-17, -22), (-16.5, -40), (-12, -55), (-8.5, -63), (-9.5, -66.5),
               (-15, -69.5), (-21.5, -71.3), (-15, -73.6), (-9, -76.6), (-3, -78.6), (3, -77.2), (6.5, -71),
               (7.5, -62), (12, -46), (17, -26), (17.5, -10), (22.5, 0.5), (14, 1.2), (6, 1.6)]
    art.fill(PENGUIN, spline([body(x, y) for x, y in outline]))
    # The pale front, from under the bill to the feet.
    front = [(-3, 0.4), (-12, -6), (-17, -22), (-16.5, -40), (-12, -55), (-8.5, -63), (-6.6, -62.4),
             (-7.4, -54), (-9.4, -40), (-8, -22), (-3, -6), (1, 0.6)]
    art.fill(PENGUIN_FRONT, spline([body(x, y) for x, y in front]), 0.9)
    # The bill, a little paler, and the line of its mouth.
    art.stroke(PENGUIN_DETAIL, spline([body(x, y) for x, y in ((-10, -70.6), (-15, -71.2), (-21, -71.4))], closed=False), 0.6, 0.9)
    art.stroke(PENGUIN_DETAIL, "".join(spline([body(x, y) for x, y in pts], closed=False) for pts in (
        ((9, -40), (13, -28), (14, -16)), ((4, -50), (8, -38), (9.5, -24)),
    )), 0.6, 0.7)
    art.stroke(PENGUIN_MOON, spline([body(x, y) for x, y in ((-9, -76.2), (-3, -78.2), (3, -76.8), (6.2, -71))], closed=False)
               + spline([body(x, y) for x, y in ((7.6, -60), (12, -45), (16.6, -27))], closed=False), 0.7, 0.45)

    # The near flipper, held out behind the shoulder and swinging with the rock of the step.
    near_flip = Frame(body(4, -56), 24 + flap)
    art.fill(PENGUIN, shape(near_flip, [("M", -2.8, 0), ("C", -4, 11, -3, 22, 0.6, 30), ("C", 3, 22, 3.4, 11, 2.8, 0), ("Z",)]))
    art.stroke(PENGUIN_MOON, shape(near_flip, [("M", -2.6, 2), ("C", -3.6, 11, -2.8, 20, 0.2, 27)]), 0.6, 0.4)

    foot(phase, PENGUIN_FOOT)
    eyes(art, "#D8D2BE", [body(-7.6, -71.6)], 1.5, 0.6)
    return art


# ---- Witnesses -----------------------------------------------------------------------------------
# Not cryptids: the people who saw something and tell the player about it. Each has a rig standing
# and facing the player while they talk, and one in profile walking off once they're done. Night
# colours like the rest, but warmer, so a person never reads as the creature.

CHILD_SKIN = "#C2A28B"
CHILD_SKIN_FAR = "#A68A75"
CHILD_SKIN_SHADE = "#9A7D69"
CHILD_HAIR = "#B59B66"
CHILD_HAIR_DARK = "#8C7549"
CHILD_HOODIE = "#A99BB9"
CHILD_HOODIE_FAR = "#8F82A2"
CHILD_HOODIE_SHADE = "#7F7392"
CHILD_JEANS = "#5E6F8C"
CHILD_JEANS_FAR = "#4E5C75"
CHILD_JEANS_SHADE = "#46536A"
CHILD_SHOE = "#CFCAC0"
CHILD_SHOE_FAR = "#ACA79E"
CHILD_SOLE = "#7E7A72"
CHILD_EYE = "#2A2430"
CHILD_CHEEK = "#C98FA6"
CHILD_PAPER = "#D8CFB8"


def sleeve_edges(sh, el, wr, r0, r1, r2):
    """
    The two edges of a sleeve from the shoulder through the elbow to the wrist, in one smooth bend
    rather than two bones, `r0`, `r1` and `r2` wide at each. Each edge runs from shoulder to wrist.
    """
    def mix(p, q, t):
        return (p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t)

    into, out = mix(sh, el, 0.72), mix(el, wr, 0.28)
    pts = [mix(sh, into, k / 5) for k in range(5)]
    pts += [mix(mix(into, el, k / 8), mix(el, out, k / 8), k / 8) for k in range(9)]
    pts += [mix(out, wr, k / 5) for k in range(1, 6)]
    left, right = [], []
    last = len(pts) - 1
    for i, p in enumerate(pts):
        q0, q1 = pts[max(0, i - 1)], pts[min(last, i + 1)]
        dx, dy = q1[0] - q0[0], q1[1] - q0[1]
        d = math.hypot(dx, dy) or 1e-6
        t = i / last
        r = r0 + (r1 - r0) * t * 2 if t < 0.5 else r1 + (r2 - r1) * (t * 2 - 1)
        for edge, turn in ((left, 1), (right, -1)):
            q = (p[0] - dy / d * r * turn, p[1] + dx / d * r * turn)
            # Inside a tight bend the edge would double back on itself: it's pinched to a point there.
            if min(math.hypot(q[0] - c[0], q[1] - c[1]) for c in pts) < r * 0.93 and edge:
                q = edge[-1]
            edge.append(q)
    return left, right


def line_through(pts):
    return "M" + "L".join(f"{f(x)},{f(y)}" for x, y in pts)


def sleeve_of(art, sh, el, wr, radii, color, shade, side):
    """
    A sleeve with a turned cuff, a crease or two where it bends, and its under side in shadow. `side`
    is 1 for the arm on the right of the picture, -1 for the left. Its edges are drawn in, so it
    shows against a coat of the same colour, but not at the shoulder, where it's all one cloth.
    """
    r0, r1, r2 = radii
    left, right = sleeve_edges(sh, el, wr, r0, r1, r2)
    art.fill(color, circle(sh, r0))
    art.fill(color, poly(left + right[::-1]))
    # The shadow widens from nothing at the shoulder.
    last = len(left) - 1
    inner = []
    for i, (p, q) in enumerate(zip(right, left)):
        k = 0.4 * smooth(0.05, 0.6, i / last)
        inner.append((p[0] + (q[0] - p[0]) * k, p[1] + (q[1] - p[1]) * k))
    art.fill(shade, poly(right + inner[::-1]), 0.45)
    art.stroke(shade, line_through(left[3:]) + line_through(right[3:]), 0.4, 0.75)
    # Creases running out from the inside of the elbow.
    a1 = math.atan2(sh[1] - el[1], sh[0] - el[0])
    a2 = math.atan2(wr[1] - el[1], wr[0] - el[0])
    mid = (math.cos(a1) + math.cos(a2), math.sin(a1) + math.sin(a2))
    bent = math.hypot(*mid)
    if bent > 0.6:
        ux, uy = mid[0] / bent, mid[1] / bent
        x, y = el[0] + ux * r1 * 0.9, el[1] + uy * r1 * 0.9
        for turn, far in ((0.55, 1.25), (-0.5, 1.0)):
            c, s = math.cos(turn), math.sin(turn)
            vx, vy = -(ux * c - uy * s), -(ux * s + uy * c)
            art.stroke(shade, f"M{f(x)},{f(y)}L{f(x + vx * r1 * far)},{f(y + vy * r1 * far)}", 0.4, 0.7)
    else:
        art.stroke(shade, "".join(f"M{f(el[0] - side * r1 * 0.8)},{f(el[1] + dy)}Q{f(el[0])},{f(el[1] + dy + 0.7)} {f(el[0] + side * r1 * far)},{f(el[1] + dy + 0.1)}"
                                  for dy, far in ((-0.6, 0.3), (1.3, -0.1))), 0.4, 0.7)
    # The cuff, a little fuller than the sleeve.
    dx, dy = wr[0] - el[0], wr[1] - el[1]
    d = math.hypot(dx, dy) or 1e-6
    back = (wr[0] - dx / d * 1.7, wr[1] - dy / d * 1.7)
    nx, ny = -dy / d * (r2 + 0.25), dx / d * (r2 + 0.25)
    cuff = [(back[0] + nx, back[1] + ny), (wr[0] + nx, wr[1] + ny), (wr[0] - nx, wr[1] - ny), (back[0] - nx, back[1] - ny)]
    art.fill(color, poly(cuff))
    art.fill(shade, poly(cuff), 0.55)


def open_hand(art, wrist, angle, size, skin, shade, thumb):
    """
    A relaxed hand hanging from `wrist` along `angle` (as for ray), `size` long from wrist to fingertips,
    the fingers a little curled together. `thumb` is the side the thumb's on, 1 for the right.
    """
    fr = Frame(wrist, -angle)
    w, n = size * 0.52, size
    art.fill(skin, capsule(fr(thumb * w * 0.3, n * 0.2), fr(thumb * w * 0.62, n * 0.56), w * 0.2, w * 0.14))
    art.fill(skin, shape(fr, [("M", -w * 0.4, -n * 0.1), ("C", -w * 0.56, n * 0.25, -w * 0.54, n * 0.6, -w * 0.38, n * 0.84),
                              ("C", -w * 0.28, n * 1.02, w * 0.2, n * 1.04, w * 0.34, n * 0.84),
                              ("C", w * 0.52, n * 0.6, w * 0.52, n * 0.22, w * 0.4, -n * 0.1), ("Z",)]))
    art.stroke(shade, "".join(shape(fr, [("M", x * w, n * 0.58), ("L", x * w * 0.86, n * 0.93)]) for x in (-0.2, 0.02, 0.22)), 0.28, 0.75)
    art.stroke(shade, shape(fr, [("M", thumb * w * 0.36, n * 0.28), ("L", thumb * w * 0.46, n * 0.5)]), 0.28, 0.7)


def held_sketch(art, wrist, angle, size, skin, shade, tilt, crease):
    """
    A hand at the end of a raised forearm holding up a folded sheet, fingers behind it and thumb in
    front. What's drawn on it is only a scribble: it never shows what they saw.
    """
    fr = Frame(wrist, -angle)
    w = size * 0.56
    art.fill(skin, shape(fr, [("M", -w * 0.42, -size * 0.1), ("C", -w * 0.6, size * 0.2, -w * 0.6, size * 0.6, -w * 0.4, size * 0.74),
                              ("L", w * 0.36, size * 0.74), ("C", w * 0.56, size * 0.6, w * 0.56, size * 0.2, w * 0.42, -size * 0.1), ("Z",)]))
    grip = fr(0, size * 0.5)
    paper = Frame(grip, tilt)
    k = size / 7.0
    art.fill(CHILD_PAPER, shape(paper, [("M", -4.2 * k, -9.6 * k), ("L", 3.6 * k, -9.8 * k), ("L", 3.8 * k, 1.0 * k), ("L", -4.0 * k, 1.2 * k), ("Z",)]))
    art.fill(crease, shape(paper, [("M", -4.1 * k, -4.3 * k), ("L", 3.7 * k, -4.5 * k), ("L", 3.8 * k, 1.0 * k), ("L", -4.0 * k, 1.2 * k), ("Z",)]), 0.14)
    art.stroke(crease, shape(paper, [("M", -4.1 * k, -4.3 * k), ("L", 3.7 * k, -4.5 * k)]), 0.35, 0.7)
    art.stroke("#5A4A3A", shape(paper, [("M", -2.6 * k, -7.6 * k), ("Q", -0.8 * k, -8.6 * k, 0.4 * k, -7.4 * k), ("L", 2.2 * k, -7.8 * k),
                                        ("M", -2.4 * k, -6.1 * k), ("L", 1.4 * k, -6.3 * k)]), 0.35, 0.6)
    # The thumb, laid over the sheet's edge, and the finger ends showing at its far side.
    root, tip = fr(-w * 0.1, size * 0.12), fr(-w * 0.34, size * 0.68)
    art.fill(shade, capsule(root, tip, w * 0.2 + 0.28, w * 0.17 + 0.28))
    art.fill(skin, capsule(root, tip, w * 0.2, w * 0.17))


def child_stand(phase):
    """
    A girl of about seven facing the player: long fair hair, a lavender hoodie, jeans and sneakers,
    standing with her weight on one leg and the other foot turned out. She holds a folded sheet of
    paper at her side and fidgets with the other hand.
    """
    art = Art()
    s = math.sin(phase)
    sway = 0.7 * s  # her weight rocking a little from foot to foot
    tilt = -2.0 * math.sin(phase + 0.5)  # her head tips the other way
    hip = (50.0 + sway, 60.0)
    torso = Frame(hip, -1.2 * s)
    neck = torso(0, -32.5)
    head = Frame(neck, -1.2 * s + tilt)

    # Legs in jeans: the near-side foot planted under her, the other out to the side, toes turned out.
    feet = [(46.0, 93.4), (56.4, 93.2)]
    hips = [torso(-3.8, 0), torso(3.8, 0)]
    for (hx, hy), (fx, fy), out in zip(hips, feet, (-0.6, 1.4)):
        knee = ((hx + fx) / 2 + out * 0.4, (hy + fy) / 2)
        art.fill(CHILD_JEANS, capsule((hx, hy), knee, 3.9, 3.2) + capsule(knee, (fx, fy - 2.4), 3.2, 2.9))
        art.stroke(CHILD_JEANS_SHADE, segment(knee, (fx, fy - 2.4), 0.1, 0.9), 0.5, 0.6)
        # A sneaker seen from in front: a rounded toe, a pale upper and a darker sole.
        art.fill(CHILD_SHOE, path([("M", fx - 2.4, fy - 2.6), ("L", fx + 2.4, fy - 2.6),
                                   ("C", fx + 3.3 + out * 0.4, fy - 1.6, fx + 3.4 + out * 0.6, fy + 0.4, fx + 2.2 + out * 0.5, fy + 1.4),
                                   ("L", fx - 2.2 + out * 0.3, fy + 1.4),
                                   ("C", fx - 3.4 + out * 0.2, fy + 0.4, fx - 3.3, fy - 1.6, fx - 2.4, fy - 2.6), ("Z",)]))
        art.fill(CHILD_SOLE, path([("M", fx - 3.0 + out * 0.2, fy + 0.4), ("L", fx + 3.1 + out * 0.6, fy + 0.4),
                                   ("L", fx + 2.4 + out * 0.5, fy + 1.6), ("L", fx - 2.4 + out * 0.3, fy + 1.6), ("Z",)]))
        art.stroke(CHILD_SOLE, path([("M", fx - 1.2, fy - 1.6), ("L", fx + 1.2, fy - 1.6), ("M", fx - 1.0, fy - 0.6), ("L", fx + 1.0, fy - 0.6)]), 0.4, 0.7)

    # The long hair that falls down behind her shoulders, swaying a beat behind her head.
    lag = 0.9 * math.sin(phase - 0.9)
    art.fill(CHILD_HAIR_DARK, shape(head, [
        ("M", -8.2, -9), ("C", -9.6, -2, -10.2 + lag, 6, -10 + lag, 15), ("L", -6 + lag, 16.5),
        ("L", 6 + lag, 16.5), ("L", 10 + lag, 15), ("C", 10.2 + lag, 6, 9.6, -2, 8.2, -9), ("Z",),
    ]))

    # The hoodie: roomy, down to the hips, with a ribbed band at the bottom, the hood lying in folds
    # round the back of her neck, drawstrings and a front pocket.
    art.fill(CHILD_HOODIE_SHADE, shape(torso, [("M", -7, -32.6), ("C", -6, -36, 6, -36, 7, -32.6), ("L", 5, -30.6), ("L", -5, -30.6), ("Z",)]))
    body = shape(torso, [
        ("M", -4.2, -33), ("Q", 0, -30.2, 4.2, -33), ("L", 9.2, -31.4), ("C", 10.4, -24, 10.2, -10, 10.0, 0.6),
        ("L", 10.2, 3.4), ("Q", 0, 4.6, -10.2, 3.4), ("L", -10.0, 0.6), ("C", -10.2, -10, -10.4, -24, -9.2, -31.4), ("Z",),
    ])
    art.fill(CHILD_HOODIE, body)
    art.fill(CHILD_HOODIE_SHADE, shape(torso, [("M", 9.2, -31.4), ("C", 10.4, -24, 10.2, -10, 10.0, 0.6), ("L", 7.6, 0.8),
                                               ("C", 8.2, -10, 8.4, -22, 8.2, -30.6), ("Z",)]), 0.7)
    art.stroke(CHILD_HOODIE_SHADE, shape(torso, [("M", -10, 0.6), ("Q", 0, 1.8, 10, 0.6)]), 0.6, 0.9)
    art.fill(CHILD_HOODIE_SHADE, shape(torso, [("M", -6.4, -11.6), ("L", 6.4, -11.6), ("L", 7.8, -2.4), ("Q", 0, -1.6, -7.8, -2.4), ("Z",)]), 0.45)
    art.stroke(CHILD_HOODIE_SHADE, shape(torso, [("M", -6.2, -11.4), ("L", -7.6, -2.6), ("M", 6.2, -11.4), ("L", 7.6, -2.6)]), 0.5, 0.8)
    swing = 0.4 * math.sin(phase - 0.7)
    art.stroke(CHILD_PAPER, shape(torso, [("M", -1.6, -31.4), ("L", -1.8 + swing, -23.6), ("M", 1.6, -31.4), ("L", 1.8 + swing, -24.4)]), 0.5, 0.8)

    # Arms in the hoodie's long sleeves: her right (on the left of the picture) fidgets at the pocket,
    # her left holds the folded paper up in front of her.
    fidget = 1.0 + math.sin(2 * phase)
    shoulders = [torso(-8.6, -30.2), torso(8.6, -30.2)]
    hands = [(39.4 + sway * 0.6 + fidget * 0.5, 57.6 - fidget * 0.9), (52.6 + sway * 0.8, 44.6 + 0.4 * s)]
    # The raised forearm comes towards the player, so it's drawn short.
    elbows = [reach(shoulders[0], hands[0], 14.0, 14.0, 1), torso(11.2, -16.6)]
    for side, sh, el, hd in zip((-1, 1), shoulders, elbows, hands):
        cuff = (el[0] + (hd[0] - el[0]) * 0.88, el[1] + (hd[1] - el[1]) * 0.88)
        along = math.degrees(math.atan2(-(hd[0] - el[0]), hd[1] - el[1]))
        if side < 0:
            open_hand(art, cuff, along, 5.4, CHILD_SKIN, CHILD_SKIN_SHADE, 1)
        else:
            held_sketch(art, cuff, along, 5.6, CHILD_SKIN, CHILD_SKIN_SHADE, 8 + 2 * s, CHILD_HOODIE_SHADE)
        sleeve_of(art, sh, el, cuff, (3.2, 2.8, 2.3), CHILD_HOODIE, CHILD_HOODIE_SHADE, side)

    # Her neck and face, a child's: round, with a soft chin and big eyes set low.
    art.fill(CHILD_SKIN, capsule(torso(0, -32), neck, 2.2, 2.2))
    art.fill(CHILD_SKIN, shape(head, [
        ("M", 0, -15.5), ("C", 4.6, -15.5, 6.6, -11.5, 6.6, -7.5), ("C", 6.6, -2.5, 4, 0.8, 0, 0.8),
        ("C", -4, 0.8, -6.6, -2.5, -6.6, -7.5), ("C", -6.6, -11.5, -4.6, -15.5, 0, -15.5), ("Z",),
    ]))
    art.fill(CHILD_EYE, circle(head(-2.5, -6.6), 0.85) + circle(head(2.5, -6.6), 0.85))
    art.fill(MOON, circle(head(-2.8, -6.9), 0.25) + circle(head(2.2, -6.9), 0.25), 0.8)
    art.stroke(CHILD_SKIN_SHADE, shape(head, [("M", -0.3, -5.6), ("Q", 0.3, -4, -0.4, -3.4)]), 0.45, 0.8)
    art.stroke(CHILD_SKIN_SHADE, shape(head, [("M", -1.6, -1.8), ("Q", 0, -1.1, 1.6, -1.8)]), 0.5, 0.9)
    art.fill(CHILD_CHEEK, circle(head(-4, -3.8), 1.2) + circle(head(4, -3.8), 1.2), 0.25)

    # Hair over the top of the head, parted off centre, with locks falling in front of her shoulders.
    art.fill(CHILD_HAIR, shape(head, [
        ("M", -7.4, -6), ("C", -8, -13, -4.6, -17, 0.8, -17), ("C", 5.6, -17, 8.2, -13, 7.4, -6),
        ("C", 6.4, -10, 4.4, -12.6, 1.4, -13.6), ("C", -1.4, -11.4, -4.6, -10.6, -6.4, -9.4),
        ("C", -6.8, -8.4, -7, -7.2, -7.4, -6), ("Z",),
    ]))
    for side in (-1, 1):
        sw = lag * 0.6
        art.fill(CHILD_HAIR, shape(head, [
            ("M", side * 7.4, -6), ("C", side * 8.8, 0, side * (9.2 + sw), 8, side * (8.6 + sw), 15),
            ("L", side * (6.6 + sw), 14), ("C", side * (6.8 + sw), 6, side * 5.8, 0, side * 5.8, -5),
            ("C", side * 6.2, -8, side * 6.8, -9.4, side * 6.6, -9.6), ("Z",),
        ]))
    art.stroke(CHILD_HAIR_DARK, shape(head, [("M", 1.4, -16.4), ("C", 1.6, -15.4, 1.5, -14.4, 1.4, -13.8)])
               + shape(head, [("M", 3.4, -15.6), ("C", 5.6, -13.6, 6.8, -11, 7.1, -7.4)])
               + shape(head, [("M", -7.6, 0), ("C", -8.2, 5, -8, 9, -7.6, 13)])
               + shape(head, [("M", 7.8, 1), ("C", 8.2, 6, 8, 10, 7.8, 13)]), 0.5, 0.8)
    art.stroke(MOON, shape(head, [("M", -6.6, -11), ("C", -5, -15, -2, -16.6, 1, -16.6)])
               + shape(torso, [("M", -9.4, -30.6), ("L", -10.2, -24)]), 0.8, 0.5)
    return art


def child_walk(phase):
    """The same girl in profile, walking off to the left: a quick, light step, hair bouncing behind."""
    thigh, shin = 16.0, 15.0
    near_leg = biped_leg((0, 0), phase, thigh, shin, 26, 6, 52, lean=2)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 26, 6, 52, lean=2)
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, 2.6, 7.6, 3.0)
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (50.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    rock = 1.2 * math.sin(2 * phase)
    torso = Frame(hip, 3 + rock)
    shoulder = torso(0.6, -25)
    neck = torso(-0.4, -29.5)
    head = Frame(neck, 2 + 1.2 * math.sin(2 * phase + 0.8))

    def arm(ph):
        fwd = max(0.0, -math.sin(ph))
        upper = -2 - 22 * math.sin(ph)
        elbow = ray(shoulder, upper, 11.5)
        lower = upper + 4 + 12 * fwd
        wrist = ray(elbow, lower, 10)
        return elbow, wrist

    near_arm = arm(phase + math.pi)
    far_arm = arm(phase)
    art = Art()

    # The hair hangs down her back and swings out behind, a beat late on each step.
    bounce = 1.4 * math.sin(2 * phase - 1.2)
    art.fill(CHILD_HAIR_DARK, shape(head, [
        ("M", -1, -15.6), ("C", 5, -15.6, 8.4, -11, 8, -5), ("C", 8.6 + bounce * 0.4, 4, 10 + bounce, 12, 11 + bounce, 17),
        ("L", 7.4 + bounce * 0.8, 16), ("L", 8.2 + bounce * 0.6, 18), ("C", 4.6 + bounce * 0.4, 13, 2.6, 6, 2, -1), ("Z",),
    ]))

    def arm_parts(sh, el, wr, sleeve, skin):
        cuff = (el[0] + (wr[0] - el[0]) * 0.9, el[1] + (wr[1] - el[1]) * 0.9)
        open_hand(art, cuff, math.degrees(math.atan2(-(wr[0] - el[0]), wr[1] - el[1])) + 6, 5.2, skin, CHILD_SKIN_SHADE, -1)
        sleeve_of(art, sh, el, cuff, (3.1, 2.7, 2.3), sleeve, CHILD_HOODIE_SHADE, 1)

    arm_parts(shoulder, *far_arm, CHILD_HOODIE_FAR, CHILD_SKIN_FAR)

    def leg_parts(leg, foot, jeans, shoe):
        _, knee, _, ankle, _ = leg
        h, k, a = place((0, 0)), place(knee), place(ankle)
        art.fill(jeans, capsule(h, k, 3.9, 3.1) + capsule(k, a, 3.1, 2.8))
        pts = [place(p) for p in foot]
        art.fill(shoe, foot_path(pts))
        art.stroke(CHILD_SOLE, segment(pts[1], pts[2], 0.0, 1.0), 0.9, 0.9)
        return h, k, a

    leg_parts(far_leg, feet[1], CHILD_JEANS_FAR, CHILD_SHOE_FAR)
    _, nk, na = leg_parts(near_leg, feet[0], CHILD_JEANS, CHILD_SHOE)
    art.stroke(CHILD_JEANS_SHADE, side_stroke(nk, na, 3.0, 0.1, 0.9, 1), 0.5, 0.6)

    # The hoodie, from the shoulders to the hips, the hood lumped at the back of her neck.
    hoodie = path([
        ("M", *torso(-3.8, -27.8)), ("C", *torso(-6, -24), *torso(-6.6, -16), *torso(-6.4, -8)),
        ("L", *torso(-6.6, 3.4)), ("L", *torso(6.4, 3.4)), ("C", *torso(6.8, -6), *torso(6.4, -18), *torso(5.4, -25)),
        ("C", *torso(6.8, -26.6), *torso(6.4, -30), *torso(3, -30.6)), ("L", *torso(-1, -29.4)), ("Z",),
    ])
    art.fill(CHILD_HOODIE, hoodie)
    art.stroke(CHILD_HOODIE_SHADE, path([("M", *torso(-6.5, 0.8)), ("L", *torso(6.5, 0.8))]), 0.6, 0.9)
    art.stroke(CHILD_HOODIE_SHADE, path([("M", *torso(-6.2, -11)), ("Q", *torso(-1, -10), *torso(-0.4, -2))]), 0.5, 0.7)
    art.stroke(CHILD_HOODIE_SHADE, path([("M", *torso(5.8, -26)), ("Q", *torso(3.6, -27), *torso(2, -29.4))]), 0.5, 0.8)

    # The head: a round child's skull, a small nose and soft chin, with the hair over the crown and
    # down behind, leaving the face clear.
    art.fill(CHILD_SKIN, capsule(torso(0, -27), neck, 2.0, 2.0))
    art.fill(CHILD_SKIN, shape(head, [
        ("M", 1, -15.4), ("C", -4.4, -15.4, -7.2, -11.6, -7, -7.6), ("L", -7.8, -5.4), ("L", -6.8, -4.8),
        ("C", -6.8, -2.6, -5.6, -0.4, -3.4, 0.4), ("C", -0.6, 1.2, 3, 0.2, 5, -2), ("L", 5.6, -9), ("Z",),
    ]))
    art.fill(CHILD_HAIR, shape(head, [
        ("M", -6.6, -9.6), ("C", -6.2, -14, -2.6, -16.6, 1.4, -16.4), ("C", 6, -16, 8.8, -11.8, 8.4, -6),
        ("C", 8.4, -1, 7, 3, 5.6, 6 + bounce * 0.3), ("L", 2.2, 4), ("C", 2.8, 1, 2.6, -3, 1.4, -6.4),
        ("C", -0.6, -9.4, -3.6, -10.6, -6.6, -9.6), ("Z",),
    ]))
    art.stroke(CHILD_HAIR_DARK, shape(head, [("M", 1.6, -12), ("C", 4.6, -9, 6.2, -4, 6, 2)]), 0.5, 0.8)
    art.fill(CHILD_EYE, circle(head(-4.4, -7), 0.75))
    art.stroke(CHILD_SKIN_SHADE, shape(head, [("M", -5.6, -2.2), ("Q", -4.6, -1.6, -3.8, -2.1)]), 0.45, 0.9)
    art.fill(CHILD_CHEEK, circle(head(-3.2, -4), 1.1), 0.25)
    art.stroke(MOON, shape(head, [("M", -5.8, -11), ("C", -4.4, -14.6, -1.4, -16, 1.4, -16)]), 0.8, 0.45)

    arm_parts(shoulder, *near_arm, CHILD_HOODIE, CHILD_SKIN)
    art.stroke(MOON, side_stroke(shoulder, near_arm[0], 3.1, 0.2, 0.8, -1), 0.6, 0.4)
    return art


# ---- People ---------------------------------------------------------------------------------------
# Every other witness is drawn by one rig, built from a body (how tall, how broad, how old) and what
# they're wearing (hat, hair, top, trousers or skirt, shoes, and things like a cane or a backpack).
# Like the girl, each has a pose facing the player and a walk in profile. Night colours, kept warm.

class Build:
    """Where a body's parts fall in the 100-unit box, feet on the ground line, all as y downward."""

    def __init__(self, crown, head_h, head_hw, sh_y, sh_hw, waist_hw, hip_y, hip_hw, thigh_r, ankle_r,
                 arm_r, neck_r, stoop=0.0, belly=0.0, child=False):
        self.crown, self.head_h, self.head_hw = crown, head_h, head_hw
        self.sh_y, self.sh_hw, self.waist_hw = sh_y, sh_hw, waist_hw
        self.hip_y, self.hip_hw = hip_y, hip_hw
        self.thigh_r, self.ankle_r, self.arm_r, self.neck_r = thigh_r, ankle_r, arm_r, neck_r
        self.stoop, self.belly, self.child = stoop, belly, child

    def arm(self):
        """
        How long the upper arm, the forearm and the hand are. From shoulder to wrist is about a third of
        someone's height, whatever their age, and the hand a little under a tenth.
        """
        tall = GROUND - self.crown
        return tall * 0.168, tall * 0.15, tall * 0.085

    @property
    def chin(self):
        return self.crown + self.head_h


BUILDS = {
    "man": Build(9.5, 12.0, 4.6, 25.5, 11.0, 8.8, 52.0, 8.2, 4.4, 2.7, 3.1, 2.4),
    "woman": Build(13.0, 11.4, 4.3, 28.2, 9.4, 7.2, 54.0, 8.4, 4.2, 2.4, 2.7, 2.1),
    "heavy": Build(9.0, 12.4, 5.0, 25.5, 12.0, 12.4, 52.0, 9.6, 5.0, 3.0, 3.5, 2.9, belly=2.6),
    "elder": Build(12.5, 12.0, 4.5, 28.0, 10.0, 9.2, 53.5, 8.4, 4.0, 2.6, 2.9, 2.3, stoop=1.0),
    "grandma": Build(15.5, 11.2, 4.3, 30.0, 9.2, 8.8, 55.5, 9.0, 4.0, 2.4, 2.7, 2.1, stoop=0.8),
    "child": Build(12.0, 15.5, 6.4, 30.5, 8.6, 8.0, 60.0, 6.4, 3.6, 2.6, 2.3, 2.1, child=True),
}


class Outfit:
    """
    What someone's wearing. `top` is one of coat, slicker, uniform, vest, fleece, cardigan, jacket,
    tee; `legs` trousers or skirt; `shoes` boots, rubber or sneakers; `hat` cap, campaign, knit,
    flat or None; `hair` short, long, shoulder, bun or none. Colours are (main, far, shade).
    """

    def __init__(self, top, top_c, legs, legs_c, shoes, shoes_c, hair, hair_c, skin, hat=None, hat_c=None,
                 sleeve_c=None, inner_c=None, beard=False, glasses=False, cane=False, backpack=None):
        self.top, self.top_c, self.legs, self.legs_c = top, top_c, legs, legs_c
        self.shoes, self.shoes_c, self.hair, self.hair_c, self.skin = shoes, shoes_c, hair, hair_c, skin
        self.hat, self.hat_c = hat, hat_c
        self.sleeve_c = sleeve_c or top_c
        self.inner_c = inner_c
        self.beard, self.glasses, self.cane, self.backpack = beard, glasses, cane, backpack


def tone(main, far, shade):
    return (main, far, shade)


SKIN_FAIR = tone("#C6A48C", "#A88A76", "#9A7D69")
SKIN_TAN = tone("#B08A6C", "#94735A", "#866650")
SKIN_BROWN = tone("#8C6A52", "#735642", "#654A38")
SKIN_DEEP = tone("#6E5040", "#5A4134", "#4E382C")
PERSON_EYE = "#2A2430"
PERSON_PAPER = "#D8CFB8"
PERSON_SOLE = "#3A342E"
PERSON_CANE = "#6E5236"

PEOPLE = {
    # Farmers and ranchers, ranch hands, foremen, drivers, fathers and uncles: a canvas chore coat
    # with a corduroy collar, a feed cap, jeans and work boots.
    "farmer": ("man", Outfit(
        "coat", tone("#9A7F55", "#7E6744", "#6C5739"), "trousers", tone("#55627A", "#475266", "#3C465A"),
        "boots", tone("#5A4230", "#4A3628", "#3C2C20"), "short", tone("#6A5038", "#56412E", "#4A3726"),
        SKIN_TAN, hat="cap", hat_c=tone("#7A3A30", "#62302A", "#542822"), inner_c="#5E4A34")),
    # Deckhands, skippers, captains and fishermen: a yellow slicker, a knit cap, rubber boots, a beard.
    "deckhand": ("heavy", Outfit(
        "slicker", tone("#C9A43C", "#A88832", "#8C712A"), "trousers", tone("#3E4A48", "#333D3C", "#2A3332"),
        "rubber", tone("#3C4A3E", "#323E34", "#28322A"), "short", tone("#5C4A3A", "#4A3C2F", "#3E3227"),
        SKIN_FAIR, hat="knit", hat_c=tone("#4A5A6E", "#3E4C5C", "#344050"), beard=True)),
    # Rangers, lookouts, watchmen and naturalists: a uniform shirt with a badge, a campaign hat.
    "ranger": ("man", Outfit(
        "uniform", tone("#8E8A6A", "#767256", "#646048"), "trousers", tone("#4E5A44", "#424C3A", "#384030"),
        "boots", tone("#4A3828", "#3C2E22", "#30251B"), "short", tone("#2E2622", "#26201C", "#1E1916"),
        SKIN_BROWN, hat="campaign", hat_c=tone("#8A7450", "#725F42", "#625036"))),
    # Hunters and shooters: blaze-orange vest and cap over a brown canvas jacket.
    "hunter": ("man", Outfit(
        "vest", tone("#D0683A", "#AE5730", "#924828"), "trousers", tone("#5E5440", "#4E4636", "#423A2E"),
        "boots", tone("#4A3828", "#3C2E22", "#30251B"), "short", tone("#7A6248", "#644F3A", "#56432F"),
        SKIN_FAIR, hat="cap", hat_c=tone("#D0683A", "#AE5730", "#924828"), sleeve_c=tone("#6E5E44", "#5A4D38", "#4C412F"))),
    # Wives, neighbors, birders and hikers who are women: a rain jacket, jeans and boots.
    "woman": ("woman", Outfit(
        "jacket", tone("#4E7A7A", "#416565", "#375656"), "trousers", tone("#4E5C78", "#424E66", "#384258"),
        "boots", tone("#5A4230", "#4A3628", "#3C2C20"), "shoulder", tone("#4A3226", "#3C291F", "#32221A"),
        SKIN_FAIR, inner_c="#C9BFAE")),
    # Grandmothers: grey hair in a bun, glasses, a cardigan over a blouse, a long skirt.
    "grandma": ("grandma", Outfit(
        "cardigan", tone("#8A5A62", "#724A51", "#623F45"), "skirt", tone("#4E4A5C", "#423E4E", "#383444"),
        "boots", tone("#3E3630", "#342D28", "#2A2420"), "bun", tone("#BDB8B0", "#A29D96", "#8C8882"),
        SKIN_FAIR, glasses=True, inner_c="#CFC6B2")),
    # Grandfathers and old-timers: a flat cap, white hair, a cardigan, slacks and a cane.
    "grandpa": ("elder", Outfit(
        "cardigan", tone("#6E6A58", "#5C5849", "#4E4B3E"), "trousers", tone("#4E4A44", "#423F3A", "#383530"),
        "boots", tone("#3E3630", "#342D28", "#2A2420"), "short", tone("#CFCAC2", "#B2ADA6", "#9A968F"),
        SKIN_TAN, hat="flat", hat_c=tone("#5A5448", "#4A453B", "#3E3A32"), glasses=True, cane=True, inner_c="#B8B2A2")),
    # Boys and kids: a ball cap, a t-shirt over a long-sleeved one, jeans and sneakers.
    "boy": ("child", Outfit(
        "tee", tone("#5E7A4E", "#4E6641", "#425837"), "trousers", tone("#55627A", "#475266", "#3C465A"),
        "sneakers", tone("#CFCAC0", "#ACA79E", "#7E7A72"), "short", tone("#7A5A3A", "#644A30", "#563F29"),
        SKIN_DEEP, hat="cap", hat_c=tone("#3E5A7E", "#334A68", "#2A3E58"), sleeve_c=tone("#B5AE9E", "#999284", "#837D71"))),
    # Hikers, campers, joggers and passers-by: a beanie, a fleece, a backpack.
    "hiker": ("man", Outfit(
        "fleece", tone("#5A6E8A", "#4B5C74", "#404E62"), "trousers", tone("#4E4A44", "#423F3A", "#383530"),
        "boots", tone("#5A4230", "#4A3628", "#3C2C20"), "short", tone("#3E3228", "#332A22", "#2A231C"),
        SKIN_BROWN, hat="knit", hat_c=tone("#9A4A3A", "#803E31", "#6C3429"), backpack=tone("#6E7A4A", "#5A653D", "#4C5534"))),
}


def ellipse(cx, cy, rx, ry):
    return (f"M{f(cx - rx)},{f(cy)}a{f(rx)},{f(ry)} 0,1 1,{f(2 * rx)},0a{f(rx)},{f(ry)} 0,1 1,{f(-2 * rx)},0")


def person_stand(phase, who):
    """Someone facing the player, weight on one leg, holding up a folded sketch, shifting a little."""
    b, o = BUILDS[who[0]], who[1]
    art = Art()
    s = math.sin(phase)
    sway = 0.6 * s
    tilt = -1.6 * math.sin(phase + 0.5) - 2.5 * b.stoop
    hip = (50.0 + sway, b.hip_y)
    torso = Frame(hip, -1.0 * s)
    neck = torso(0, b.chin + 1.6 - b.hip_y + b.stoop * 1.5)
    head = Frame(neck, -1.0 * s + tilt)
    hh, hw = b.head_h, b.head_hw
    top_y = b.sh_y - b.hip_y  # the shoulders, in the torso's frame

    # Legs, in trousers (or bare below a skirt): one planted under them, the other a little out.
    spread = 4.6 if not b.child else 4.2
    feet = [(50.0 - spread, 93.6), (50.0 + spread + 1.6, 93.4)]
    hips = [torso(-b.hip_hw * 0.5, 1.0), torso(b.hip_hw * 0.5, 1.0)]
    legs_main = o.legs_c[0] if o.legs == "trousers" else o.skin[1]
    shoe = o.shoes_c
    for (hx, hy), (fx, fy), out in zip(hips, feet, (-0.6, 1.4)):
        knee = ((hx + fx) / 2 + out * 0.4, (hy + fy) / 2)
        r_knee = b.thigh_r * 0.82
        art.fill(legs_main, capsule((hx, hy), knee, b.thigh_r, r_knee) + capsule(knee, (fx, fy - 2.6), r_knee, b.ankle_r + 0.3))
        if o.legs == "trousers":
            # The side away from the moon in shadow, a crease at the knee, and the cloth bunching at the shoe.
            inset = r_knee * 0.55
            art.fill(o.legs_c[2], poly([(hx + b.thigh_r * 0.5, hy), (hx + b.thigh_r * 0.97, hy), (knee[0] + r_knee * 0.97, knee[1]),
                                        (fx + b.ankle_r + 0.25, fy - 2.6), (fx + b.ankle_r * 0.4, fy - 2.6), (knee[0] + inset, knee[1])]), 0.45)
            art.stroke(o.legs_c[2], f"M{f(knee[0] - r_knee * 0.9)},{f(knee[1] - 0.6)}Q{f(knee[0] - 0.4)},{f(knee[1] + 0.8)} {f(knee[0] + r_knee * 0.4)},{f(knee[1] - 0.2)}"
                       f"M{f(fx - b.ankle_r)},{f(fy - 5.0)}Q{f(fx)},{f(fy - 3.8)} {f(fx + b.ankle_r * 0.7)},{f(fy - 4.8)}", 0.4, 0.75)
        if o.shoes == "rubber":
            art.fill(shoe[0], capsule(((knee[0] + fx) / 2, (knee[1] + fy) / 2 + 2), (fx, fy - 2.4), b.ankle_r + 1.1, b.ankle_r + 0.9))
        w = 3.0 if not b.child else 2.5
        art.fill(shoe[0], path([("M", fx - w * 0.8, fy - 2.7), ("L", fx + w * 0.8, fy - 2.7),
                                ("C", fx + w * 1.15 + out * 0.4, fy - 1.6, fx + w * 1.2 + out * 0.6, fy + 0.4, fx + w * 0.75 + out * 0.5, fy + 1.4),
                                ("L", fx - w * 0.75 + out * 0.3, fy + 1.4),
                                ("C", fx - w * 1.15 + out * 0.2, fy + 0.4, fx - w * 1.1, fy - 1.6, fx - w * 0.8, fy - 2.7), ("Z",)]))
        art.fill(PERSON_SOLE if o.shoes != "sneakers" else shoe[2],
                 path([("M", fx - w + out * 0.2, fy + 0.5), ("L", fx + w + out * 0.6, fy + 0.5),
                       ("L", fx + w * 0.8 + out * 0.5, fy + 1.6), ("L", fx - w * 0.8 + out * 0.3, fy + 1.6), ("Z",)]))

    # A skirt: from the waist, flaring a little, down to mid-calf, swinging with them.
    if o.legs == "skirt":
        swing = 0.5 * math.sin(phase - 0.6)
        hem = 80.0 - b.hip_y
        art.fill(o.legs_c[0], shape(torso, [("M", -b.waist_hw, -6), ("L", b.waist_hw, -6),
                                            ("C", b.hip_hw + 2, 2, b.hip_hw + 4 + swing, hem - 8, b.hip_hw + 4.4 + swing, hem),
                                            ("Q", 0, hem + 1.4, -b.hip_hw - 4.4 + swing, hem),
                                            ("C", -b.hip_hw - 4 + swing, hem - 8, -b.hip_hw - 2, 2, -b.waist_hw, -6), ("Z",)]))
        art.stroke(o.legs_c[2], shape(torso, [("M", -2, 0), ("Q", -3, hem * 0.6, -3.6 + swing, hem), ("M", 3, 0), ("Q", 3.6, hem * 0.6, 4.2 + swing, hem)]), 0.5, 0.6)

    # A backpack shows past the shoulders behind them.
    if o.backpack:
        art.fill(o.backpack[2], shape(torso, [("M", -b.sh_hw + 0.4, top_y + 3), ("L", b.sh_hw - 0.4, top_y + 3),
                                              ("L", b.sh_hw - 1, top_y + 22), ("L", -b.sh_hw + 1, top_y + 22), ("Z",)]))

    # Long hair falling behind the shoulders.
    lag = 0.8 * math.sin(phase - 0.9)
    if o.hair in ("long", "shoulder"):
        drop = hh * (1.05 if o.hair == "long" else 0.55)
        art.fill(o.hair_c[1], shape(head, [("M", -hw * 1.2, -hh * 0.62), ("C", -hw * 1.45, -hh * 0.2, -hw * 1.5 + lag, drop * 0.5, -hw * 1.45 + lag, drop),
                                           ("L", hw * 1.45 + lag, drop), ("C", hw * 1.5 + lag, drop * 0.5, hw * 1.45, -hh * 0.2, hw * 1.2, -hh * 0.62), ("Z",)]))

    # The top: shoulders to its hem, which depends on what it is.
    hem = {"coat": 11.0, "slicker": 17.0, "uniform": 1.5, "vest": 4.0, "fleece": 3.0, "cardigan": 6.0,
           "jacket": 6.0, "tee": 2.5}[o.top]
    flare = {"coat": 1.8, "slicker": 3.4, "uniform": 0.2, "vest": 0.6, "fleece": 0.6, "cardigan": 1.2,
             "jacket": 1.2, "tee": 0.4}[o.top]
    hem_hw = max(b.hip_hw + 1.2, b.waist_hw + 0.4) + flare
    belly = b.belly
    nw = hw * 0.75
    body = shape(torso, [
        ("M", -nw, top_y - 0.8), ("Q", 0, top_y + 2.2, nw, top_y - 0.8), ("Q", nw + 1.4, top_y + 0.2, b.sh_hw - 2.4, top_y + 0.8),
        ("C", b.sh_hw + 0.2, top_y + 6, b.waist_hw + belly, -14, hem_hw, hem),
        ("Q", 0, hem + 1.2, -hem_hw, hem),
        ("C", -b.waist_hw - belly, -14, -b.sh_hw - 0.2, top_y + 6, -b.sh_hw + 2.4, top_y + 0.8),
        ("Q", -nw - 1.4, top_y + 0.2, -nw, top_y - 0.8), ("Z",),
    ])
    main, far, dark = o.top_c
    torso_c = o.sleeve_c[0] if o.top == "vest" else main
    art.fill(torso_c, body)
    art.fill(dark if o.top != "vest" else o.sleeve_c[2],
             shape(torso, [("M", b.sh_hw - 2.4, top_y + 0.8), ("C", b.sh_hw + 0.2, top_y + 6, b.waist_hw + belly, -14, hem_hw, hem),
                           ("L", hem_hw - 2.6, hem + 0.5), ("C", b.waist_hw + belly - 2.4, -14, b.sh_hw - 2, top_y + 6, b.sh_hw - 2.4, top_y + 1), ("Z",)]), 0.6)
    if o.top in ("cardigan", "jacket") and o.inner_c:
        # Open down the front over a blouse or shirt.
        art.fill(o.inner_c, shape(torso, [("M", -nw * 0.8, top_y - 0.4), ("Q", 0, top_y + 2, nw * 0.8, top_y - 0.4),
                                          ("L", 1.6, hem - (6 if o.top == "jacket" else 0)), ("L", -1.6, hem - (6 if o.top == "jacket" else 0)), ("Z",)]))
        art.stroke(dark, shape(torso, [("M", -nw * 0.8, top_y), ("L", -1.6, hem), ("M", nw * 0.8, top_y), ("L", 1.6, hem)]), 0.6, 0.9)
        if o.top == "cardigan":
            art.fill(dark, "".join(circle(torso(-2.4, top_y + 6 + 7 * k), 0.45) for k in range(4)))
    if o.top in ("coat", "slicker"):
        # The inside of the collar, behind the neck.
        art.fill(dark, shape(torso, [("M", -nw - 1.2, top_y - 1.4), ("Q", 0, top_y - 2.6, nw + 1.2, top_y - 1.4), ("L", nw, top_y + 1.6), ("L", -nw, top_y + 1.6), ("Z",)]))
    if o.top == "coat":
        art.fill(o.inner_c, shape(torso, [("M", -nw - 1.2, top_y - 1.2), ("Q", 0, top_y + 3.6, nw + 1.2, top_y - 1.2),
                                          ("L", nw + 2.6, top_y + 2.6), ("Q", 0, top_y + 7, -nw - 2.6, top_y + 2.6), ("Z",)]))
        art.stroke(dark, shape(torso, [("M", 0.6, top_y + 4), ("L", 0.9, hem)]), 0.6, 0.9)
        art.stroke(dark, shape(torso, [("M", -7, -4), ("L", -2.5, -4), ("M", 3.5, -4), ("L", 8, -4)]), 0.6, 0.8)
        art.fill(dark, "".join(circle(torso(1.6, top_y + 7 + 7.5 * k), 0.5) for k in range(4)))
    if o.top == "slicker":
        art.fill(dark, shape(torso, [("M", -nw - 1.4, top_y - 1.6), ("Q", 0, top_y + 3, nw + 1.4, top_y - 1.6),
                                     ("L", nw + 2.2, top_y + 2), ("Q", 0, top_y + 6, -nw - 2.2, top_y + 2), ("Z",)]), 0.9)
        art.stroke(dark, shape(torso, [("M", 0, top_y + 4), ("L", 0, hem)]), 0.6, 0.9)
        art.stroke(PERSON_SOLE, "".join(shape(torso, [("M", -1.4, top_y + 8 + 9 * k), ("L", 1.4, top_y + 8 + 9 * k)]) for k in range(4)), 0.9, 0.8)
    if o.top == "uniform":
        art.fill(PERSON_SOLE, shape(torso, [("M", -hem_hw, -1.6), ("L", hem_hw, -1.6), ("L", hem_hw, 1.2), ("L", -hem_hw, 1.2), ("Z",)]))
        art.fill("#B59A52", shape(torso, [("M", -0.9, -1.4), ("L", 0.9, -1.4), ("L", 0.9, 1), ("L", -0.9, 1), ("Z",)]))
        art.stroke(dark, shape(torso, [("M", -6.4, top_y + 8), ("L", -2, top_y + 8), ("M", 2, top_y + 8), ("L", 6.4, top_y + 8)])
                   + shape(torso, [("M", 0, top_y + 3), ("L", 0, -1.6)]), 0.6, 0.9)
        art.fill("#C9B060", circle(torso(-4.2, top_y + 5.6), 0.9))
        art.fill(dark, shape(torso, [("M", -nw, top_y - 0.8), ("L", 0, top_y + 3.2), ("L", nw, top_y - 0.8), ("L", nw - 1, top_y - 1.4), ("L", 0, top_y + 1.6), ("L", -nw + 1, top_y - 1.4), ("Z",)]))
    if o.top == "vest":
        for side in (-1, 1):
            art.fill(main, shape(torso, [("M", side * (nw + 0.4), top_y - 0.6), ("L", side * (b.sh_hw - 2.2), top_y + 0.2),
                                         ("C", side * (b.sh_hw - 1.4), top_y + 8, side * (b.waist_hw + 0.2), -12, side * (hem_hw - 0.6), hem - 0.8),
                                         ("L", side * 1.2, hem), ("L", side * 1.2, top_y + 8), ("Z",)]))
        art.stroke(dark, shape(torso, [("M", -7, -6), ("L", -3, -6), ("M", 3, -6), ("L", 7, -6)]), 0.6, 0.8)
    if o.top == "fleece":
        art.fill(dark, shape(torso, [("M", -nw - 0.8, top_y - 2.4), ("L", nw + 0.8, top_y - 2.4), ("L", nw + 1.2, top_y + 1.2), ("Q", 0, top_y + 3, -nw - 1.2, top_y + 1.2), ("Z",)]))
        art.stroke(PERSON_SOLE, shape(torso, [("M", 0, top_y + 1.4), ("L", 0, hem)]), 0.5, 0.8)
        art.stroke(dark, shape(torso, [("M", -hem_hw, hem - 1.4), ("Q", 0, hem - 0.2, hem_hw, hem - 1.4)]), 0.6, 0.9)
    if o.top == "tee":
        art.stroke(dark, shape(torso, [("M", -nw, top_y - 0.6), ("Q", 0, top_y + 2.4, nw, top_y - 0.6)]), 0.7, 0.9)
    if o.backpack:
        art.fill(o.backpack[0], shape(torso, [("M", -nw - 1.6, top_y), ("L", -nw - 3.4, top_y), ("L", -nw - 3.0, top_y + 16), ("L", -nw - 1.4, top_y + 16), ("Z",)])
                 + shape(torso, [("M", nw + 1.6, top_y), ("L", nw + 3.4, top_y), ("L", nw + 3.0, top_y + 16), ("L", nw + 1.4, top_y + 16), ("Z",)]))

    # Arms in their sleeves: one hanging, or on a cane, and the other holding the sketch up in front.
    upper, lower, hand = b.arm()
    fidget = 0.6 * (1.0 + math.sin(2 * phase))
    # Set in from the ends of the shoulders and down by the sleeve's own depth, so the two run together.
    set_in = b.arm_r * 0.8
    shoulders = [torso(side * (b.sh_hw - set_in), top_y + b.arm_r + 0.5) for side in (-1, 1)]
    # The elbows clear whatever's round the middle.
    girth = max(b.waist_hw + belly, b.sh_hw - 1.0) + 0.4
    out = math.degrees(math.asin(min(0.45, max(0.1, (girth - (b.sh_hw - set_in)) / upper))))
    sleeve_c = o.sleeve_c
    radii = (b.arm_r, b.arm_r * 0.9, b.arm_r * 0.74)
    for side, sh in zip((-1, 1), shoulders):
        el = ray(sh, -side * out + 0.8 * s, upper)
        if side > 0:
            # The raised forearm comes towards the player, so it's drawn short.
            wr = ray(el, 98 + 2.0 * s, lower * 0.74)
            along = 104 + 2.0 * s
            held_sketch(art, wr, along, hand * 0.92, o.skin[0], o.skin[2], 9 + 2 * s, o.top_c[2])
        elif o.cane:
            grip = (50 - b.sh_hw - 1.8 + sway * 0.3, sh[1] + (upper + lower) * 0.95)
            el = reach(sh, grip, upper, lower, 1)
            wr = grip
            # Under the hand, with its crook showing in front of it.
            art.stroke(PERSON_CANE, path([("M", wr[0] - 3.2, wr[1] + 4.0), ("Q", wr[0] - 2.8, wr[1] + 1.6, wr[0] - 0.4, wr[1] + 2.0),
                                          ("L", wr[0] - 1.2, 94.6)]), 1.2)
            held = Frame(wr, 0)
            art.fill(o.skin[0], shape(held, [("M", -1.7, -0.8), ("C", -2.6, 1.2, -2.6, 3.8, -1.4, 4.4), ("L", 1.0, 4.4),
                                             ("C", 2.2, 3.8, 2.2, 1.0, 1.6, -0.8), ("Z",)]))
            art.stroke(o.skin[2], shape(held, [("M", -2.1, 2.0), ("L", 0.4, 2.2), ("M", -2.1, 3.1), ("L", 0.4, 3.3)]), 0.28, 0.75)
        else:
            wr = ray(el, -side * out * 0.1 + 3.0 * fidget, lower)
            open_hand(art, wr, 2.0 + 4.0 * fidget, hand, o.skin[0], o.skin[2], 1)
        sleeve_of(art, sh, el, wr, radii, sleeve_c[0], sleeve_c[2], side)
        if o.top == "tee":
            # The tee's own short sleeve, over the long-sleeved shirt under it.
            end = (sh[0] + (el[0] - sh[0]) * 0.55, sh[1] + (el[1] - sh[1]) * 0.55)
            r = b.arm_r + 0.7
            art.fill(main, circle(sh, r))
            dx, dy = (end[0] - sh[0]), (end[1] - sh[1])
            d = math.hypot(dx, dy)
            nx, ny = -dy / d * (r - 0.1), dx / d * (r - 0.1)
            art.fill(main, poly([(sh[0] + nx, sh[1] + ny), (end[0] + nx, end[1] + ny), (end[0] - nx, end[1] - ny), (sh[0] - nx, sh[1] - ny)]))
            art.stroke(dark, line_through([(end[0] + nx, end[1] + ny), (end[0] - nx, end[1] - ny)]), 0.6, 0.8)

    # Neck and face. Adults' features sit higher and smaller than a child's.
    skin, skin_far, skin_dark = o.skin
    art.fill(skin, capsule(torso(0, top_y - 1.2), neck, b.neck_r, b.neck_r))
    face = shape(head, [
        ("M", 0, -hh), ("C", hw * 0.75, -hh, hw, -hh * 0.75, hw, -hh * 0.5), ("C", hw, -hh * 0.16, hw * 0.6, 0.6, 0, 0.6),
        ("C", -hw * 0.6, 0.6, -hw, -hh * 0.16, -hw, -hh * 0.5), ("C", -hw, -hh * 0.75, -hw * 0.75, -hh, 0, -hh), ("Z",),
    ])
    if o.hair == "short" or o.hat:
        art.fill(skin, circle(head(-hw - 0.2, -hh * 0.45), hh * 0.09) + circle(head(hw + 0.2, -hh * 0.45), hh * 0.09))
    art.fill(skin, face)
    eye_y = -hh * (0.44 if b.child else 0.52)
    eye_x = hw * (0.4 if b.child else 0.38)
    eye_r = hh * (0.055 if b.child else 0.045)
    # The side of the face away from the moon, and under the chin, a shade darker.
    art.fill(skin_far, shape(head, [("M", hw * 0.55, -hh * 0.8), ("C", hw, -hh * 0.72, hw, -hh * 0.6, hw, -hh * 0.5),
                                    ("C", hw, -hh * 0.16, hw * 0.6, 0.6, 0, 0.6), ("C", hw * 0.5, -hh * 0.06, hw * 0.78, -hh * 0.3, hw * 0.55, -hh * 0.8), ("Z",)]), 0.5)
    for ex in (-eye_x, eye_x):
        # The white of the eye, the lid over it and the brow above.
        art.fill("#D9D2C4", shape(head, [("M", ex - eye_r * 1.9, eye_y), ("Q", ex, eye_y - eye_r * 1.9, ex + eye_r * 1.9, eye_y),
                                         ("Q", ex, eye_y + eye_r * 1.5, ex - eye_r * 1.9, eye_y), ("Z",)]))
        art.fill(PERSON_EYE, circle(head(ex, eye_y - eye_r * 0.1), eye_r))
        art.stroke(PERSON_EYE, shape(head, [("M", ex - eye_r * 1.9, eye_y), ("Q", ex, eye_y - eye_r * 1.9, ex + eye_r * 1.9, eye_y)]), 0.3, 0.7)
        art.stroke(o.hair_c[2], shape(head, [("M", ex - eye_r * 2.2, eye_y - eye_r * 2.6), ("Q", ex, eye_y - eye_r * 3.7, ex + eye_r * 2.2, eye_y - eye_r * 2.6)]),
                   0.36 if who[0] in ("woman", "grandma") else 0.55, 0.8)
    art.stroke(skin_dark, shape(head, [("M", -0.2, eye_y + 0.8), ("Q", 0.4, eye_y + hh * 0.17, -0.4, eye_y + hh * 0.2)]), 0.45, 0.8)
    art.stroke(skin_dark, shape(head, [("M", -hw * 0.28, -hh * 0.14), ("Q", 0, -hh * 0.09, hw * 0.28, -hh * 0.14)]), 0.5, 0.9)
    if o.glasses:
        art.stroke("#2E2A26", "".join(circle(head(x, eye_y), eye_r * 3.2) for x in (-eye_x, eye_x))
                   + shape(head, [("M", -eye_x + eye_r * 3.2, eye_y), ("L", eye_x - eye_r * 3.2, eye_y)]), 0.4, 0.8)
    if o.beard:
        art.fill(o.hair_c[0], shape(head, [("M", -hw, -hh * 0.42), ("C", -hw, -hh * 0.05, -hw * 0.6, hh * 0.12, 0, hh * 0.14),
                                           ("C", hw * 0.6, hh * 0.12, hw, -hh * 0.05, hw, -hh * 0.42),
                                           ("C", hw * 0.6, -hh * 0.22, hw * 0.5, -hh * 0.06, 0, -hh * 0.06),
                                           ("C", -hw * 0.5, -hh * 0.06, -hw * 0.6, -hh * 0.22, -hw, -hh * 0.42), ("Z",)]))
        art.stroke(o.hair_c[0], shape(head, [("M", -hw * 0.4, -hh * 0.2), ("Q", 0, -hh * 0.26, hw * 0.4, -hh * 0.2)]), 1.0)

    # Hair over the top, and any long locks in front of the shoulders.
    hair, hair_far, hair_dark = o.hair_c
    if o.hair in ("short", "bun", "long", "shoulder"):
        art.fill(hair, shape(head, [
            ("M", -hw - 0.3, -hh * 0.45), ("C", -hw - 0.6, -hh * 1.0, -hw * 0.4, -hh * 1.12, 0.4, -hh * 1.1),
            ("C", hw * 0.6, -hh * 1.1, hw + 0.6, -hh * 1.0, hw + 0.3, -hh * 0.45),
            ("C", hw * 0.9, -hh * 0.7, hw * 0.6, -hh * 0.82, 0.6, -hh * 0.84),
            ("C", -hw * 0.6, -hh * 0.82, -hw * 0.9, -hh * 0.72, -hw - 0.3, -hh * 0.45), ("Z",),
        ]))
    if o.hair == "bun":
        art.fill(hair, circle(head(0, -hh * 1.12), hh * 0.2))
        art.stroke(hair_dark, shape(head, [("M", -hw * 0.6, -hh * 0.9), ("Q", 0, -hh * 1.05, hw * 0.6, -hh * 0.9)]), 0.4, 0.7)
    if o.hair in ("long", "shoulder"):
        drop = hh * (1.0 if o.hair == "long" else 0.45)
        for side in (-1, 1):
            art.fill(hair, shape(head, [
                ("M", side * (hw + 0.3), -hh * 0.45), ("C", side * (hw + 1.2), -hh * 0.1, side * (hw + 1.6 + lag * 0.5), drop * 0.5, side * (hw + 1.2 + lag * 0.5), drop),
                ("L", side * (hw - 0.6 + lag * 0.5), drop - 0.8), ("C", side * (hw - 0.4), drop * 0.4, side * (hw - 0.8), -hh * 0.1, side * (hw - 0.8), -hh * 0.5),
                ("C", side * (hw - 0.6), -hh * 0.7, side * hw, -hh * 0.75, side * (hw + 0.3), -hh * 0.45), ("Z",)]))

    # Hats, seen from in front.
    if o.hat:
        hat, hat_far, hat_dark = o.hat_c
        if o.hat == "cap":
            art.fill(hat, shape(head, [("M", -hw - 0.5, -hh * 0.7), ("C", -hw - 0.6, -hh * 1.18, hw + 0.6, -hh * 1.18, hw + 0.5, -hh * 0.7), ("Z",)]))
            # The peak, seen from in front: a broad curved bill over the brow, clear of the eyes.
            art.fill(hat_dark, shape(head, [("M", -hw - 0.9, -hh * 0.7), ("C", -hw * 0.7, -hh * 0.56, hw * 0.7, -hh * 0.56, hw + 0.9, -hh * 0.7),
                                            ("C", hw * 0.6, -hh * 0.78, -hw * 0.6, -hh * 0.78, -hw - 0.9, -hh * 0.7), ("Z",)]))
            art.stroke(hat_dark, shape(head, [("M", 0, -hh * 1.1), ("L", 0, -hh * 0.78)]), 0.4, 0.8)
        elif o.hat == "campaign":
            art.fill(hat, ellipse(*head(0, -hh * 0.78), hw * 2.5, hh * 0.13))
            art.fill(hat, shape(head, [("M", -hw * 0.95, -hh * 0.8), ("L", -hw * 0.7, -hh * 1.12), ("L", 0, -hh * 1.32),
                                       ("L", hw * 0.7, -hh * 1.12), ("L", hw * 0.95, -hh * 0.8), ("Z",)]))
            art.stroke(hat_dark, shape(head, [("M", 0, -hh * 1.3), ("L", 0, -hh * 1.0)]), 0.5, 0.8)
            art.fill(hat_dark, shape(head, [("M", -hw * 0.95, -hh * 0.92), ("L", hw * 0.95, -hh * 0.92), ("L", hw * 0.95, -hh * 0.82), ("L", -hw * 0.95, -hh * 0.82), ("Z",)]))
        elif o.hat == "knit":
            art.fill(hat, shape(head, [("M", -hw - 0.6, -hh * 0.66), ("C", -hw - 0.8, -hh * 1.3, hw + 0.8, -hh * 1.3, hw + 0.6, -hh * 0.66), ("Z",)]))
            art.fill(hat_dark, shape(head, [("M", -hw - 0.7, -hh * 0.62), ("L", hw + 0.7, -hh * 0.62), ("L", hw + 0.6, -hh * 0.8), ("L", -hw - 0.6, -hh * 0.8), ("Z",)]))
            art.stroke(hat_dark, "".join(shape(head, [("M", x, -hh * 0.84), ("L", x * 0.8, -hh * 1.1)]) for x in (-hw * 0.6, -hw * 0.2, hw * 0.2, hw * 0.6)), 0.35, 0.6)
        elif o.hat == "flat":
            art.fill(hat, shape(head, [("M", -hw - 0.8, -hh * 0.7), ("C", -hw - 1.2, -hh * 1.12, hw + 1.2, -hh * 1.12, hw + 0.8, -hh * 0.7), ("Z",)]))
            art.fill(hat_dark, shape(head, [("M", -hw - 0.2, -hh * 0.72), ("Q", 0, -hh * 0.56, hw + 0.2, -hh * 0.72), ("Q", 0, -hh * 0.8, -hw - 0.2, -hh * 0.72), ("Z",)]))
    art.stroke(MOON, shape(head, [("M", -hw * 0.9, -hh * 0.75), ("C", -hw * 0.6, -hh * 1.05, -hw * 0.1, -hh * 1.12, hw * 0.2, -hh * 1.12)])
               + shape(torso, [("M", -b.sh_hw + 1.4, top_y + 1.8), ("Q", -b.sh_hw - 0.2, top_y + 3.4, -b.sh_hw - 0.5, top_y + 8)]), 0.7, 0.4)
    return art


def person_walk(phase, who):
    """The same person in profile, walking off to the left at an easy pace."""
    b, o = BUILDS[who[0]], who[1]
    leg_len = 95.0 - 3.0 - b.hip_y
    thigh, shin = leg_len * 0.52, leg_len * 0.48
    amp = 22 if not b.child else 26
    near_leg = biped_leg((0, 0), phase, thigh, shin, amp, 6, 46, lean=2)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, amp, 6, 46, lean=2)
    foot = 3.2 if not b.child else 2.6
    near_leg, far_leg, feet = plant_feet(near_leg, far_leg, thigh, shin, foot * 0.9, foot * 2.7, 3.0)
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (50.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    rock = 1.0 * math.sin(2 * phase)
    lean = 3 + b.stoop * 6
    torso = Frame(hip, lean + rock)
    top_y = b.sh_y - b.hip_y
    shoulder = torso(0.8, top_y + 1.5)
    neck = torso(-0.6 - b.stoop * 1.5, b.chin + 1.0 - b.hip_y)
    hh, hw = b.head_h, b.head_hw
    head = Frame(neck, 2 + b.stoop * 8 + 1.0 * math.sin(2 * phase + 0.8))
    upper, lower, hand = b.arm()

    def arm(ph, cane=False):
        fwd = max(0.0, -math.sin(ph))
        if cane:
            # Held forward on the cane, which swings only a little as it's set down step by step.
            a = 10 - 6 * math.sin(ph)
            elbow = ray(shoulder, a, upper)
            return elbow, ray(elbow, a + 30, lower)
        a = -2 - 18 * math.sin(ph)
        elbow = ray(shoulder, a, upper)
        wrist = ray(elbow, a + 4 + 14 * fwd, lower)
        return elbow, wrist

    near_arm = arm(phase + math.pi, o.cane)
    far_arm = arm(phase)
    art = Art()
    skin, skin_far, skin_dark = o.skin
    hair, hair_far, hair_dark = o.hair_c

    if o.hair in ("long", "shoulder"):
        bounce = 1.0 * math.sin(2 * phase - 1.2)
        drop_h = hh * (1.0 if o.hair == "long" else 0.45)
        art.fill(hair_dark, shape(head, [("M", -1, -hh), ("C", hw * 0.9, -hh, hw * 1.3, -hh * 0.7, hw * 1.25, -hh * 0.35),
                                         ("C", hw * 1.35 + bounce * 0.4, drop_h * 0.3, hw * 1.5 + bounce, drop_h * 0.7, hw * 1.6 + bounce, drop_h),
                                         ("L", hw * 0.4 + bounce * 0.6, drop_h), ("C", hw * 0.4, drop_h * 0.4, hw * 0.3, -hh * 0.1, 0, -hh * 0.4), ("Z",)]))

    def arm_parts(el_wr, near):
        el, wr = el_wr
        k = 0 if near else 1
        along = math.degrees(math.atan2(-(wr[0] - el[0]), wr[1] - el[1]))
        open_hand(art, wr, along + 6, hand, o.skin[k], o.skin[2], -1)
        sleeve_of(art, shoulder, el, wr, (b.arm_r, b.arm_r * 0.9, b.arm_r * 0.74), o.sleeve_c[k], o.sleeve_c[2], 1)
        if o.top == "tee":
            # The tee's own short sleeve over the long-sleeved shirt under it.
            mid = (shoulder[0] + (el[0] - shoulder[0]) * 0.45, shoulder[1] + (el[1] - shoulder[1]) * 0.45)
            art.fill(o.top_c[k], capsule(shoulder, mid, b.arm_r + 0.7, b.arm_r + 0.6))

    arm_parts(far_arm, False)

    def leg_parts(leg, foot_pts, legs_c, shoe_c):
        _, knee, _, ankle, _ = leg
        h, k, a = place((0, 0)), place(knee), place(ankle)
        art.fill(legs_c, capsule(h, k, b.thigh_r, b.thigh_r * 0.8) + capsule(k, a, b.thigh_r * 0.8, b.ankle_r + 0.3))
        if o.shoes == "rubber":
            art.fill(shoe_c, capsule(((k[0] + a[0]) / 2, (k[1] + a[1]) / 2), a, b.ankle_r + 1.0, b.ankle_r + 0.8))
        pts = [place(p) for p in foot_pts]
        art.fill(shoe_c, foot_path(pts))
        art.stroke(PERSON_SOLE if o.shoes != "sneakers" else o.shoes_c[2], segment(pts[1], pts[2], 0.0, 1.0), 1.0, 0.9)
        return h, k, a

    legs_far = o.legs_c[1] if o.legs == "trousers" else skin_far
    legs_near = o.legs_c[0] if o.legs == "trousers" else skin
    leg_parts(far_leg, feet[1], legs_far, o.shoes_c[1])
    _, nk, na = leg_parts(near_leg, feet[0], legs_near, o.shoes_c[0])
    if o.legs == "trousers":
        art.stroke(o.legs_c[2], side_stroke(nk, na, b.thigh_r * 0.8, 0.1, 0.9, 1), 0.5, 0.6)

    if o.backpack:
        art.fill(o.backpack[0], shape(torso, [("M", 4.5, top_y + 2), ("C", 11, top_y + 2, 11.5, top_y + 6, 11, top_y + 14),
                                              ("L", 10.4, top_y + 20), ("L", 4.5, top_y + 20), ("Z",)]))
        art.stroke(o.backpack[2], shape(torso, [("M", 6, top_y + 11), ("L", 10.6, top_y + 11)]), 0.6, 0.9)

    if o.legs == "skirt":
        knees = [place(near_leg[1]), place(far_leg[1])]
        hem_y = 80.0
        front = min(min(k[0] for k in knees) - 3.5, hip[0] - 7.5)
        back = max(max(k[0] for k in knees) + 3.0, hip[0] + 7.5)
        art.fill(o.legs_c[0], path([("M", *torso(-b.waist_hw * 0.8, -6)), ("L", *torso(b.waist_hw * 0.8, -6)),
                                    ("C", back - 1, hip[1] + 4, back, hem_y - 8, back + 0.6, hem_y),
                                    ("Q", (front + back) / 2, hem_y + 1.6, front, hem_y), ("C", front + 0.6, hem_y - 10, *torso(-b.waist_hw * 0.9, 2), *torso(-b.waist_hw * 0.8, -6)), ("Z",)]))

    hem = {"coat": 11.0, "slicker": 17.0, "uniform": 1.5, "vest": 4.0, "fleece": 3.0, "cardigan": 6.0,
           "jacket": 6.0, "tee": 2.5}[o.top]
    depth = b.waist_hw * 0.72
    chest = b.sh_hw * 0.56 + b.belly * 0.4
    main, far, dark = o.top_c
    body_c = o.sleeve_c[0] if o.top == "vest" else main
    body = path([
        ("M", *torso(-2.6, top_y - 0.6)), ("C", *torso(-chest, top_y + 3), *torso(-chest - b.belly, -16), *torso(-depth - b.belly, -8)),
        ("C", *torso(-depth - b.belly, -2), *torso(-depth - 0.6, hem - 4), *torso(-depth - 0.8, hem)),
        ("L", *torso(depth + 0.8, hem)), ("C", *torso(depth + 0.6, -6), *torso(depth + 0.8, -18), *torso(depth * 0.9, top_y + 4)),
        ("C", *torso(depth * 0.8, top_y + 0.4), *torso(3, top_y - 1), *torso(-2.6, top_y - 0.6)), ("Z",),
    ])
    art.fill(body_c, body)
    if o.top == "vest":
        art.fill(main, path([("M", *torso(-chest + 0.6, top_y + 2.4)), ("C", *torso(-chest - b.belly, -16), *torso(-depth - b.belly, -8), *torso(-depth - 0.4, hem - 0.6)),
                             ("L", *torso(depth + 0.4, hem - 0.6)), ("C", *torso(depth + 0.6, -8), *torso(depth + 0.6, -18), *torso(depth * 0.8, top_y + 2.4)),
                             ("L", *torso(2, top_y + 1)), ("Z",)]))
    if o.top == "uniform":
        art.fill(PERSON_SOLE, path([("M", *torso(-depth - 0.8, -1.6)), ("L", *torso(depth + 0.8, -1.6)), ("L", *torso(depth + 0.8, 1.2)), ("L", *torso(-depth - 0.8, 1.2)), ("Z",)]))
        art.fill("#C9B060", circle(torso(-chest + 1.4, top_y + 5.6), 0.8))
    art.stroke(dark, path([("M", *torso(-depth, hem - 1.2)), ("L", *torso(depth, hem - 1.2))]), 0.5, 0.8)
    if o.top in ("coat", "slicker", "cardigan", "jacket"):
        art.stroke(dark, path([("M", *torso(-chest + 0.4, top_y + 3)), ("Q", *torso(-depth - b.belly + 0.6, -10), *torso(-depth + 0.4, hem))]), 0.5, 0.7)
    if o.top in ("coat", "slicker", "fleece"):
        art.fill(o.inner_c if o.top == "coat" else dark, path([("M", *torso(-2.6, top_y - 0.8)), ("L", *torso(3.6, top_y - 1.8)), ("L", *torso(4.4, top_y + 2)), ("L", *torso(-1.6, top_y + 2.8)), ("Z",)]))

    # Head in profile: face to the left, ear, and hair and hat over it.
    art.fill(skin, capsule(torso(0, top_y - 1.0), neck, b.neck_r, b.neck_r))
    jaw = 0.6 if b.child else 0.0
    art.fill(skin, shape(head, [
        ("M", 0.4, -hh), ("C", -hw * 0.9, -hh, -hw * 1.2, -hh * 0.78, -hw * 1.15, -hh * 0.52),
        ("L", -hw * 1.32, -hh * 0.36), ("L", -hw * 1.12, -hh * 0.3),
        ("C", -hw * 1.12, -hh * 0.12, -hw * 0.95 - jaw, hh * 0.02, -hw * 0.55, hh * 0.04),
        ("C", -hw * 0.1, hh * 0.06, hw * 0.4, -hh * 0.1, hw * 0.8, -hh * 0.3), ("L", hw * 0.9, -hh * 0.75), ("Z",),
    ]))
    art.fill(skin_far, circle(head(hw * 0.25, -hh * 0.45), hh * 0.09))
    art.fill(PERSON_EYE, circle(head(-hw * 0.78, -hh * 0.5), hh * 0.045))
    art.stroke(skin_dark, shape(head, [("M", -hw * 0.98, -hh * 0.16), ("Q", -hw * 0.82, -hh * 0.12, -hw * 0.7, -hh * 0.16)]), 0.45, 0.9)
    if o.glasses:
        art.stroke("#2E2A26", circle(head(-hw * 0.78, -hh * 0.5), hh * 0.12) + shape(head, [("M", -hw * 0.66, -hh * 0.5), ("L", hw * 0.2, -hh * 0.48)]), 0.4, 0.8)
    if o.beard:
        art.fill(hair, shape(head, [("M", -hw * 1.05, -hh * 0.22), ("C", -hw * 1.1, hh * 0.02, -hw * 0.8, hh * 0.16, -hw * 0.3, hh * 0.14),
                                    ("C", hw * 0.2, hh * 0.1, hw * 0.5, -hh * 0.1, hw * 0.55, -hh * 0.4), ("L", hw * 0.1, -hh * 0.3),
                                    ("C", -hw * 0.3, -hh * 0.1, -hw * 0.6, -hh * 0.2, -hw * 1.05, -hh * 0.22), ("Z",)]))
    if o.hair in ("short", "bun", "long", "shoulder"):
        art.fill(hair, shape(head, [
            ("M", -hw * 1.0, -hh * 0.74), ("C", -hw * 0.9, -hh * 1.06, 0, -hh * 1.12, hw * 0.6, -hh * 1.0),
            ("C", hw * 1.15, -hh * 0.86, hw * 1.2, -hh * 0.5, hw * 0.95, -hh * 0.18), ("L", hw * 0.45, -hh * 0.2),
            ("C", hw * 0.5, -hh * 0.5, hw * 0.3, -hh * 0.62, -hw * 0.1, -hh * 0.76), ("C", -hw * 0.4, -hh * 0.8, -hw * 0.7, -hh * 0.78, -hw * 1.0, -hh * 0.74), ("Z",),
        ]))
    if o.hair == "bun":
        art.fill(hair, circle(head(hw * 0.95, -hh * 0.82), hh * 0.2))
    if o.hat:
        hat, hat_far, hat_dark = o.hat_c
        if o.hat == "cap":
            art.fill(hat, shape(head, [("M", -hw * 0.95, -hh * 0.66), ("C", -hw * 1.0, -hh * 1.14, hw * 1.1, -hh * 1.16, hw * 1.05, -hh * 0.6), ("Z",)]))
            art.fill(hat_dark, shape(head, [("M", -hw * 0.9, -hh * 0.66), ("L", -hw * 1.85, -hh * 0.6), ("L", -hw * 1.8, -hh * 0.7), ("L", -hw * 0.9, -hh * 0.78), ("Z",)]))
        elif o.hat == "campaign":
            art.fill(hat, shape(head, [("M", -hw * 2.0, -hh * 0.74), ("L", hw * 2.0, -hh * 0.76), ("L", hw * 2.0, -hh * 0.86), ("L", -hw * 2.0, -hh * 0.84), ("Z",)]))
            art.fill(hat, shape(head, [("M", -hw * 0.95, -hh * 0.82), ("L", -hw * 0.6, -hh * 1.2), ("L", hw * 0.1, -hh * 1.32), ("L", hw * 0.8, -hh * 1.18), ("L", hw * 1.0, -hh * 0.82), ("Z",)]))
            art.fill(hat_dark, shape(head, [("M", -hw * 0.95, -hh * 0.92), ("L", hw * 1.0, -hh * 0.92), ("L", hw * 1.0, -hh * 0.84), ("L", -hw * 0.95, -hh * 0.84), ("Z",)]))
        elif o.hat == "knit":
            art.fill(hat, shape(head, [("M", -hw * 1.05, -hh * 0.66), ("C", -hw * 1.1, -hh * 1.3, hw * 1.2, -hh * 1.32, hw * 1.15, -hh * 0.56), ("Z",)]))
            art.fill(hat_dark, shape(head, [("M", -hw * 1.08, -hh * 0.62), ("L", hw * 1.18, -hh * 0.52), ("L", hw * 1.15, -hh * 0.7), ("L", -hw * 1.06, -hh * 0.8), ("Z",)]))
        elif o.hat == "flat":
            art.fill(hat, shape(head, [("M", -hw * 1.0, -hh * 0.72), ("C", -hw * 0.6, -hh * 1.12, hw * 1.0, -hh * 1.14, hw * 1.15, -hh * 0.78), ("Z",)]))
            art.fill(hat_dark, shape(head, [("M", -hw * 0.95, -hh * 0.72), ("L", -hw * 1.6, -hh * 0.68), ("L", -hw * 1.5, -hh * 0.78), ("L", -hw * 0.9, -hh * 0.82), ("Z",)]))
    art.stroke(MOON, shape(head, [("M", -hw * 0.9, -hh * 0.8), ("C", -hw * 0.6, -hh * 1.05, 0, -hh * 1.12, hw * 0.4, -hh * 1.06)]), 0.8, 0.45)

    if o.cane:
        # In the middle of the hand, which is drawn over it.
        el, wr = near_arm
        gx, gy = ray(wr, math.degrees(math.atan2(-(wr[0] - el[0]), wr[1] - el[1])) + 6, hand * 0.5)
        art.stroke(PERSON_CANE, path([("M", gx - 2.6, gy + 0.4), ("Q", gx - 2.4, gy - 2.2, gx, gy - 1.6), ("L", gx - 1.6, 94.6)]), 1.2)
    arm_parts(near_arm, True)
    art.stroke(MOON, side_stroke(shoulder, near_arm[0], b.arm_r, 0.2, 0.8, -1), 0.6, 0.4)
    return art


def _person(name, pose):
    rig = person_stand if pose == "stand" else person_walk
    who = PEOPLE[name]

    def drawn(phase):
        return rig(phase, who)
    drawn.__name__ = f"{name}_{pose}"
    return drawn


# Witnesses, written as witness_<name>_<kind>_<NN>.xml. Each key already ends in its kind.
WITNESSES = {
    "child_stand": (child_stand, "stand", "A girl of about seven facing you: long fair hair, a lavender hoodie, jeans and sneakers, a folded sketch in her hand."),
    "child_walk": (child_walk, "walk", "The same girl in profile walking off: long fair hair bouncing, lavender hoodie, jeans and sneakers."),
    "farmer_stand": (_person("farmer", "stand"), "stand", "A farmer: canvas chore coat, feed cap, jeans and work boots, facing you, holding up a folded sketch."),
    "farmer_walk": (_person("farmer", "walk"), "walk", "A farmer: canvas chore coat, feed cap, jeans and work boots, walking off in profile."),
    "deckhand_stand": (_person("deckhand", "stand"), "stand", "A deckhand: heavyset and bearded, yellow slicker, knit cap, rubber boots, facing you, holding up a folded sketch."),
    "deckhand_walk": (_person("deckhand", "walk"), "walk", "A deckhand: heavyset and bearded, yellow slicker, knit cap, rubber boots, walking off in profile."),
    "ranger_stand": (_person("ranger", "stand"), "stand", "A ranger: uniform shirt and badge, campaign hat, green trousers, facing you, holding up a folded sketch."),
    "ranger_walk": (_person("ranger", "walk"), "walk", "A ranger: uniform shirt and badge, campaign hat, green trousers, walking off in profile."),
    "hunter_stand": (_person("hunter", "stand"), "stand", "A hunter: blaze-orange vest and cap over a brown canvas jacket, facing you, holding up a folded sketch."),
    "hunter_walk": (_person("hunter", "walk"), "walk", "A hunter: blaze-orange vest and cap over a brown canvas jacket, walking off in profile."),
    "woman_stand": (_person("woman", "stand"), "stand", "A woman: shoulder-length dark hair, teal rain jacket, jeans and boots, facing you, holding up a folded sketch."),
    "woman_walk": (_person("woman", "walk"), "walk", "A woman: shoulder-length dark hair, teal rain jacket, jeans and boots, walking off in profile."),
    "grandma_stand": (_person("grandma", "stand"), "stand", "A grandmother: grey hair in a bun, glasses, cardigan and long skirt, facing you, holding up a folded sketch."),
    "grandma_walk": (_person("grandma", "walk"), "walk", "A grandmother: grey hair in a bun, glasses, cardigan and long skirt, walking off in profile."),
    "grandpa_stand": (_person("grandpa", "stand"), "stand", "A grandfather: flat cap, white hair, glasses, cardigan, slacks and a cane, facing you, holding up a folded sketch."),
    "grandpa_walk": (_person("grandpa", "walk"), "walk", "A grandfather: flat cap, white hair, glasses, cardigan, slacks and a cane, walking off in profile."),
    "boy_stand": (_person("boy", "stand"), "stand", "A boy: ball cap, green t-shirt over a long-sleeved one, jeans and sneakers, facing you, holding up a folded sketch."),
    "boy_walk": (_person("boy", "walk"), "walk", "A boy: ball cap, green t-shirt over a long-sleeved one, jeans and sneakers, walking off in profile."),
    "hiker_stand": (_person("hiker", "stand"), "stand", "A hiker: beanie, blue fleece, a backpack and boots, facing you, holding up a folded sketch."),
    "hiker_walk": (_person("hiker", "walk"), "walk", "A hiker: beanie, blue fleece, a backpack and boots, walking off in profile."),
}


CREATURES = {
    "bigfoot": (bigfoot, "walk", "Bigfoot mid-stride, arms swinging."),
    "prairie_giant": (prairie_giant, "walk", "The Prairie Giant: very tall and thin, long fingers at its sides."),
    "ringdocus": (ringdocus, "walk", "The Ringdocus: a lean, shaggy, wolf-like beast, high at the shoulders and sloping to the rump like a hyena."),
    "gumberoo": (gumberoo, "walk", "The Gumberoo: a hairless bear, bare grey-pink skin blacked with soot, shiny-hided, with bristly brows and chin, ember eyes and smoke rising off it."),
    "billiwhack": (billiwhack, "walk", "The Billiwhack Monster: upright goat-ape, ram's horns, bearded goat face, shaggy grey-white hair, clawed hands, goat legs on cloven hooves."),
    "nightcrawler": (nightcrawler, "walk", "A pair of Fresno Nightcrawlers: small, white, all legs and a head."),
    "lake_chelan": (lake_chelan, "walk", "The Lake Chelan Monster: a bone-white alligator-bodied dragon, low on sprawling clawed legs, with a serpent's head on a lifted neck, plated back and long dragging tail."),
    "batsquatch": (batsquatch, "fly", "Batsquatch: a bluish-furred ape with a wolf's face, tufted ears and bird's feet, and great bat wings as well as arms."),
    "jackalope": (jackalope, "walk", "A Jackalope bounding: a jackrabbit with a small rack of antlers."),
    "wimpus": (wimpus, "walk", "The Wimpus: a lead-grey salamander with three feathery horns each side of its head."),
    "chupacabra": (chupacabra, "walk", "The Chupacabra: hairless, grey and hunched, head slung low, spines down its back, fangs and red eyes."),
    "red_ghost": (red_ghost, "walk", "The Red Ghost: a shaggy red camel, pacing, with a dead rider strapped to its hump."),
    "winged_monster": (winged_monster, "fly", "The Southwest's winged monster, side-on: an alligator-like body and long tail, toothed jaws, a huge eye and great membrane wings."),
    "dark_watchers": (dark_watcher, "stand", "A Dark Watcher: a still figure in a wide hat and long cloak, stirred by the wind."),
    "mothman": (mothman, "fly", "Headless Mothman gliding on great moth wings, red eyes in its shoulders."),
    "jersey_devil": (jersey_devil, "fly", "The Jersey Devil, side-on: a horse's head and mane on a long neck, leathery wings, crane legs with hooves and a forked tail."),
    "thunderbird": (thunderbird, "fly", "A Thunderbird with its wings spread wide, hooked beak and a pale ruff at the neck."),
    "black_panther": (black_panther, "walk", "A black panther padding along: a long, low black cat, head carried low, with a long heavy tail."),
    "dogman": (dogman, "walk", "Dogman: a wolf's head on a man's body, stooped and upright on a dog's hind legs."),
    "rougarou": (rougarou, "walk", "Rougarou: a burly man with a wolf's head, red eyes and a shaggy mane, in ragged trousers."),
    "van_meter_visitor": (van_meter_visitor, "fly", "The Van Meter Visitor: a gaunt, sinewy man's body, long arms and clawed fingers, great bat wings on its back, a huge hooked beak, a blunt horn shining a light from its forehead, and three-toed feet."),
    "flying_serpent": (flying_serpent, "fly", "The Flying Serpent, side-on: a great wingless snake writhing through the air, glistening bronze-green scales, a pale belly, bulging eyes and a flicking forked tongue."),
    "stansbury_monster": (stansbury_monster, "fly", "The Stansbury Island Monster, side-on: an alligator's head with saw-edged teeth and glowing eyes, great bat wings and a short, forked fish's tail, crusted in salt that glitters in rainbow colors."),
    "cactus_cat": (cactus_cat, "walk", "The Cactus Cat: a bobcat-sized, grey-green cat with thorns for hair, long stiff thorns on its ears, curved blades of bone on its forearms and a forked tail like a branch of cholla, rolling home a little drunk."),
    "northfield_pigman": (northfield_pigman, "walk", "The Northfield Pigman: a naked man's body covered in thin white hair, with a boar's head, beady eyes and small tusks, long claws on its hands and cloven trotters for feet, shambling along hunched."),
    "hoop_snake": (hoop_snake, "walk", "A hoop snake rolling along with its tail in its mouth."),
    "hidebehind": (hidebehind, "stand", "A Hidebehind leaning out from behind a dead snag, and drawing back."),
    "tommyknocker": (tommyknocker, "walk", "A Tommyknocker: a little bearded miner with a pick and a swinging lantern."),
    "caiman": (caiman, "walk", "A caiman: a small crocodilian on sprawling legs, with a long snout and heavy tail."),
    "kraken": (kraken, "stand", "A kraken: a giant squid's arms rising out of a dark swell, curling and uncurling."),
    "menehune": (menehune, "walk", "Two Menehune walking at night with stones for a wall, one on the shoulder and one hugged to the chest."),
    "flatwoods_monster": (flatwoods_monster, "stand", "The Flatwoods Monster: a spade-shaped hood, a glowing face, hovering just off the ground."),
    "grafton_monster": (grafton_monster, "stand", "The Grafton Monster: tall, smooth and white like a seal, with no head."),
    "sheepsquatch": (sheepsquatch, "walk", "Sheepsquatch on all fours: dirty white wool, ram's horns and clawed feet."),
    "ogua": (ogua, "walk", "The Ogua: a giant two-headed turtle with a ridged shell and a long tail, hauled out on the bank."),
    "lizard_man": (lizard_man, "walk", "The Lizard Man of Scape Ore Swamp: seven feet tall and upright, green-scaled, red-eyed, with three clawed fingers and three toes."),
    "loveland_frog": (loveland_frog, "walk", "The Loveland Frog: a man-sized frog waddling upright, wide flat head, bulging eyes and webbed feet."),
    "squonk": (squonk, "walk", "The Squonk: a small hunched beast in loose, warty skin, its head hung low, weeping as it shuffles."),
    "hodag": (hodag, "walk", "The Hodag: a low, bull-heavy, coal-dark beast, a frog's wide grinning head with horns and green eyes, short thick legs with huge claws, a row of spikes down its back and hooks on its tail."),
    "beast_of_busco": (beast_of_busco, "walk", "The Beast of Busco: a giant snapping turtle, a hook-beaked head on a thick neck, a table-sized shell hung with pond weed and a saw-toothed tail, walking with its shell hoisted off the ground."),
    "cumberland_creature": (cumberland_creature, "walk", "The Creature of the Cumberlands: four feet tall and nearly upright on two webbed feet, scales with a few ringed spots of black, brown and yellow, no arms or wings, a small head with a white tuft and big fiery red eyes."),
    "white_thang": (white_thang, "walk", "The White Thang: a shaggy white beast on all fours, between a dog and a big cat, with a heavy ruff, pointed ears, red eyes and a great bush of hair on the end of its tail."),
    "slide_rock_bolter": (slide_rock_bolter, "stand", "The Slide-Rock Bolter: a huge-headed, whale-shaped beast hanging head down on a crag by the hooks of its divided tail, small-eyed, its mouth running back past its ears and dripping skid grease."),
    "glawackus": (glawackus, "walk", "The Glawackus: a dark tawny bear of a thing with a great hump, thick legs and flat clawed feet, a cat's short face, matted dark fur over its neck and shoulders, and a long bushy tail."),
    "selbyville_swamp_monster": (selbyville_swamp_monster, "walk", "The Selbyville Swamp Monster: big, stooped and shaggy, in an old raccoon coat and hat with ringed tails and a slipped rubber mask, on big clawed feet, dragging a spiked cypress club behind it."),
    "enfield_monster": (enfield_monster, "hop", "The Enfield Monster: gray, hunched and four and a half feet tall, with no neck, two huge pink eyes, two little arms and three legs, going along in bounds."),
    "sinkhole_sam": (sinkhole_sam, "swim", "Sinkhole Sam swimming: a fat, ringed, mud-brown worm as thick as a tire, with a long fin down its back, a fluted tail and a very wide grin."),
    "lake_mazaska_serpent": (lake_mazaska_serpent, "walk", "The Lake Mazaska Serpent walking upright: a long, scaled serpent up on its hind feet, shimmering yellow, green and blue, with a huge toothy head, two straight horns, and its tail over its shoulder like a fan."),
    "momo": (momo, "walk", "Momo walking: seven feet of long black hair with a wide pumpkin of a head straight on its shoulders, no face to be seen, three-fingered hands and three-toed feet."),
    "chatawa_monster": (chatawa_monster, "walk", "The Chatawa Monster walking: a heavy-chested ape with a crested skull, bared fangs and clawed hands hanging nearly to the ground, in a broken iron collar and the rags of a circus bandsman's vest."),
    "boojum": (boojum, "walk", "The Boojum walking: eight feet of shaggy gray hair with a long, sad, human face, and a stoneware jug heaped with gemstones under its arm."),
    "devils_lake_monster": (devils_lake_monster, "swim", "The Devils Lake Monster swimming: slimy green, with an alligator's jaws set with horny growths, glaring red eyes and ragged fins along its sides, waves running down it to a lashing tail."),
    "derry_fairy": (derry_fairy, "walk", "The Derry Fairy waddling: two feet tall and bright green, its loose skin wrinkled like an elephant's, with a big domed head, a basset hound's ears and stumps for hands and feet."),
    "el_reno_chicken_man": (el_reno_chicken_man, "walk", "The El Reno Chicken Man: a dark, long-armed ape on all fours with its palms flat on the ground, a crooked thumb, and white hens' feathers stuck in its fur and its mouth."),
    "lake_kampeska_monster": (lake_kampeska_monster, "swim", "The Lake Kampeska Monster swimming: deep blue and scaly, a lizard's head with a tall orange crest thrown back in a laugh, humps running down its back and a tail with flukes like a whale's."),
    "devil_monkey": (devil_monkey, "walk", "The Devil Monkey stalking on all fours: taffy-colored, with a white blaze down its throat and belly, a dog's muzzle, pointed ears, great hind legs with long feet, and no tail."),
    "snarly_yow": (snarly_yow, "walk", "The Snarly Yow: a huge black dog loping with its head low, a snarling red mouth and a chain round its neck."),
    "snallygaster": (snallygaster, "fly", "The Snallygaster, side-on: great wings, a long pointed bill, steel hooks for claws and one eye in its forehead."),
    "barking_spider": (barking_spider, "walk", "The Barking Spider: a fist-sized, dark brown, furry tarantula, big round abdomen and eight hairy legs arching over it, walking low with its eyes catching the light."),
    "hopkinsville_goblin": (hopkinsville_goblin, "stand", "A Hopkinsville Goblin: small and silvery, a big round head with huge pointed ears and glowing yellow eyes, floating with its arms rising."),
    "skunk_ape": (skunk_ape, "walk", "The Skunk Ape: an orangutan-like swamp ape, stooped on short bowed legs, a high domed crown and dark face, very long arms, and ropes of shaggy rust-red hair, with a haze of stink over it."),
    "two_toed_tom": (two_toed_tom, "walk", "Two-Toed Tom: a huge old bull alligator in the high walk, a broad blunt snout with teeth showing, a plated back, and only two toes on its near forefoot."),
    "pinky": (pinky, "stand", "Pinky: a shrimp-pink river monster rearing out of the water on a long neck, a dinosaur's head with snail-like horns and slanting eyes, two humps rolling behind."),
    "pukwudgie": (pukwudgie, "walk", "A Pukwudgie: knee-high and grey, a big hooked nose and pointed ears, long fingers, a ridge of dark-tipped quills down its back, a small pale light drifting ahead."),
    "specter_moose": (specter_moose, "walk", "The Specter Moose: a huge, gaunt grey-white bull moose giving off a faint light, a ragged pale coat and bell, long heavy muzzle and big ears, broad palmate antlers set with points, pale shining eyes, walking through a low ground mist."),
    "dover_demon": (dover_demon, "walk", "The Dover Demon: a thin, hairless, peach-skinned little figure walking upright on spindly legs, a huge watermelon-shaped head with no nose, mouth or ears, great round glowing orange eyes, and long tendril fingers."),
    "flathead_lake_monster": (flathead_lake_monster, "swim", "The Flathead Lake Monster swimming: a long dark neck leaning over its bow wave, a reptile's head, and three humps rolling behind."),
    "champ": (champ, "swim", "Champ swimming: a slender neck held high with a small head, as in the Mansi photograph, and two humps rolling behind."),
    "caddy": (caddy, "swim", "Caddy swimming: a horse-like head with small pricked ears on a long neck, and three humps rolling behind."),
    "smetty": (smetty, "swim", "Smetty swimming: bay brown and as thick as a tree trunk, a bony ridge like a horse's mane down its neck and back, two big humps rolling behind."),
    "altamaha_ha": (altamaha_ha, "swim", "The Altamaha-ha swimming: low and eel-like, a porpoise's round head, two front flippers paddling, and three low humps rolling behind."),
    "white_river_monster": (white_river_monster, "stand", "The White River Monster: a crusty grey river monster rearing a short, thick neck out of the water, a blunt head with one horn on its forehead, a spiny ridge down its neck and two wide humps rolling behind."),
    "carbuncle": (carbuncle, "stand", "The Carbuncle: a long, dark, slender serpent rearing out of a pond, a red gem glowing in its forehead and lighting the water, three humps rolling behind."),
    "giant_penguin": (giant_penguin, "walk", "The giant penguin of Clearwater: a man-tall penguin waddling side-on, dark back and pale front, flippers swinging, broad three-toed feet."),
}

# Ordinary animals, written as animal_<name>_<kind>_<NN>.xml so they're never taken for a cryptid.
ANIMALS = {
    "deer": (deer, "run", "A white-tailed deer bounding away with its white tail up."),
    "raccoon": (raccoon, "run", "A raccoon scuttling off with its back humped and its ringed tail out behind."),
    "owl": (owl, "fly", "A great horned owl flying off, seen from behind: broad, rounded, barred wings."),
    "coyote": (coyote, "trot", "A coyote at an easy trot: lean and grizzled, its bushy tail carried low with a dark tip."),
    "mangy_coyote": (mangy_coyote, "trot", "A coyote with mange: thin, hunched and almost bald, wrinkled grey skin and a bare tail."),
    "red_fox": (red_fox, "trot", "A red fox trotting: rusty red, black stockings, a white chin and a white-tipped brush."),
    "black_bear": (black_bear, "walk", "A black bear ambling flat-footed, head low, a tan muzzle and short round ears."),
    "elk": (elk, "walk", "A bull elk walking: tan, with a dark shaggy neck, pale rump and a great swept-back rack."),
    "moose": (moose, "walk", "A bull moose walking: dark and humped, long pale legs, a drooping nose, a bell and palmate antlers."),
    "caribou": (caribou, "walk", "A caribou walking: brown-grey with a white neck and rump, big hooves and tall antlers."),
    "jackrabbit": (jackrabbit, "hop", "A black-tailed jackrabbit bounding: grey-buff, with very long black-tipped ears."),
    "armadillo": (armadillo, "walk", "A nine-banded armadillo trundling along: a banded shell, a long snout, upright ears and a ringed tail."),
    "mongoose": (mongoose, "trot", "A small Indian mongoose scuttling: long, low and grizzled brown, with a pointed face and long tail."),
    "wild_turkey": (wild_turkey, "walk", "A wild turkey gobbler walking: dark bronze, barred wings, a bare blue-and-red head and a beard."),
    "nene": (nene, "walk", "A nene walking: barred grey-brown, black face and crown, buff cheeks and a furrowed neck."),
    "heron": (heron, "fly", "A great blue heron flying past side-on, neck folded in an S, legs trailing."),
    "sandhill_crane": (sandhill_crane, "fly", "A sandhill crane flying past side-on, neck stretched out, a red crown, legs trailing."),
    "river_otters": (river_otters, "swim", "A family of river otters swimming in a line, arching up and diving one after another."),
    "pronghorn": (pronghorn, "walk", "A pronghorn walking: slim and tan, white belly, rump and throat bands, short black pronged horns."),
}

CYCLE = {"walk": "Walk frame", "fly": "Wingbeat frame", "stand": "Standing frame", "run": "Running frame", "trot": "Trotting frame",
         "hop": "Hopping frame", "swim": "Swimming frame"}


def main():
    preview = None
    if "--preview" in sys.argv:
        preview = sys.argv[sys.argv.index("--preview") + 1]
        os.makedirs(preview, exist_ok=True)
    for prefix, rigs in (("cryptid", CREATURES), ("animal", ANIMALS), ("witness", WITNESSES)):
        for name, (rig, kind, about) in rigs.items():
            for i in range(FRAMES):
                art = rig(2 * math.pi * i / FRAMES)
                comment = f"{about} {CYCLE[kind]} {i + 1} of {FRAMES}, drawn facing left in a 100-unit box."
                with open(os.path.join(OUT, drawable(prefix, name, kind, i) + ".xml"), "w") as out:
                    out.write(art.xml(comment))
                if preview:
                    with open(os.path.join(preview, f"{name}_{i:02d}.svg"), "w") as out:
                        out.write(art.svg())
    write_kotlin()
    print(f"Wrote {FRAMES} frames each for {', '.join(list(CREATURES) + list(ANIMALS) + list(WITNESSES))}, and CreatureFrames.kt")


def drawable(prefix, name, kind, i):
    """A frame's drawable name. A witness's key already ends in its kind, as they have more than one."""
    return f"{prefix}_{name}_{i:02d}" if prefix == "witness" else f"{prefix}_{name}_{kind}_{i:02d}"


def write_kotlin():
    """The frame lists for the app, so they always match the drawables written."""
    lines = [
        "// Generated by tools/cryptid_frames.py. Run it again after changing the rigs, rather than editing this file.",
        "package app.unconfirmed.game.ui",
        "",
        "import app.unconfirmed.game.R",
        "",
        f"/** Each animated cryptid's frames, and the ordinary animals' and witnesses': {FRAMES} over one full stride for walkers and runners, one wingbeat for fliers, or one loop for those that stand. */",
        "internal object CreatureFrames {",
    ]
    for prefix, rigs in (("cryptid", CREATURES), ("animal", ANIMALS), ("witness", WITNESSES)):
        for name, (_, kind, _) in rigs.items():
            camel = name.split("_")[0] + "".join(w.title() for w in name.split("_")[1:])
            lines.append(f"    val {camel} = listOf(")
            for i in range(FRAMES):
                lines.append(f"        R.drawable.{drawable(prefix, name, kind, i)},")
            lines.append("    )")
    lines.append("}")
    with open(KOTLIN, "w") as out:
        out.write("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()

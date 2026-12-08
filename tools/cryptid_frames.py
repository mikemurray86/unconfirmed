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


def in_swing(phase):
    return math.sin(phase - math.pi * 0.5) > 0  # from furthest back round to furthest forward


def biped_leg(hip, phase, thigh, shin, amp, stance_flex, swing_flex, lean=0.0):
    a = thigh_angle(phase, amp, lean)
    knee = ray(hip, a, thigh)
    sa = a - knee_flex(phase, stance_flex, swing_flex)
    ankle = ray(knee, sa, shin)
    # The foot rolls onto its toes as the leg trails behind, and hangs toes-down in the swing.
    roll = max(0.0, math.sin(phase)) ** 2 * 32 * (1 if math.cos(phase) < 0.3 else 0.6)
    if in_swing(phase):
        roll = max(roll, 18 * math.sin(phase - math.pi * 0.5) ** 0.7)
    return a, knee, sa, ankle, roll


def biped_foot(ankle, roll, heel, toe, depth):
    """Points of a flat foot under the ankle, pitched by `roll` degrees about the toes' line."""
    fr = Frame(ankle, -roll)
    return [fr(heel, depth * 0.3), fr(heel, depth), fr(-toe, depth), fr(-toe - 1.0, depth * 0.55), fr(-toe * 0.4, -0.5)]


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
    feet = [biped_foot(l[3], l[4], 4.0, 10.0, 5.0) for l in (near_leg, far_leg)]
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
    feet = [biped_foot(l[3], l[4], 2.2, 6.0, 2.6) for l in (near_leg, far_leg)]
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
# Upright and muscular, part goat, part ape, part man: twisted horns sweeping back off the skull, a
# goat's long face with a beard, coarse grey-white hair, and goat legs that bend back at the hock and
# walk on cloven hooves. A heavy, swaggering stride with the arms swinging.

BILLI_FUR = "#7D786F"
BILLI_FAR = "#625E57"
BILLI_DETAIL = "#56524B"
BILLI_MOON = "#D8D2C4"


def billiwhack(phase):
    thigh, shin, cannon = 18.0, 17.0, 8.0

    def leg(ph):
        a, knee, sa, ankle, roll = biped_leg((0, 0), ph, thigh, shin, 22, 14, 44, lean=2)
        # Goat legs: below the "ankle" (the hock) a long cannon bone runs forward-down to the hoof,
        # which stays flat in stance and tips toe-down in the swing.
        hoof_top = ray(ankle, sa + 28 - roll * 0.6, cannon)
        tip = ray(hoof_top, 90 - roll * 2.2, 4.0)
        return knee, ankle, hoof_top, tip, roll

    def hoof_points(ht, roll):
        fr = Frame(ht, roll * 2.2)
        return [fr(2.0, -0.5), fr(-2.4, -0.5), fr(-3.4, 3.2), fr(2.6, 3.2)]

    near_leg, far_leg = leg(phase), leg(phase + math.pi)
    # Set it down on whichever hoof is lowest as drawn, so one is always on the ground.
    low = lowest(hoof_points(near_leg[2], near_leg[4]) + hoof_points(far_leg[2], far_leg[4]))
    hip = (52.0, GROUND - low)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    rock = 1.5 * math.sin(2 * phase)
    torso = Frame(hip, 11 + rock)
    shoulder = torso(0, -25)
    neck = torso(-5, -28)
    nod = 3 * math.sin(2 * phase + 0.8)
    head = Frame(neck, 12 + nod)

    def arm(ph):
        fwd = max(0.0, -math.sin(ph))
        upper = -3 - 24 * math.sin(ph)
        elbow = ray(shoulder, upper, 15)
        lower = upper + 8 + 22 * fwd
        wrist = ray(elbow, lower, 14)
        hand = ray(wrist, lower + 6 + 10 * fwd, 5)
        return elbow, wrist, hand

    near_arm, far_arm = arm(phase + math.pi), arm(phase)
    art = Art()

    def leg_parts(l, color):
        knee, ankle, hoof_top, tip, roll = l
        h, k, a, ht = place((0, 0)), place(knee), place(ankle), place(hoof_top)
        art.fill(color, capsule(h, k, 8.0, 5.2) + capsule(k, a, 4.8, 2.8) + capsule(a, ht, 2.6, 2.1))
        # A cloven hoof: a dark wedge, split at the front.
        fr = Frame(ht, roll * 2.2)
        art.fill(INK, poly([place(q) for q in hoof_points(hoof_top, roll)]))
        art.stroke(color, shape(fr, [("M", -1.4, 1.0), ("L", -2.4, 3.3)]), 0.6)
        return k, a

    def arm_parts(a, color):
        e, w, hd = a
        art.fill(color, capsule(shoulder, e, 6.4, 4.8) + capsule(e, w, 4.6, 3.4) + capsule(w, hd, 3.6, 2.8))

    arm_parts(far_arm, BILLI_FAR)
    leg_parts(far_leg, BILLI_FAR)

    # Barrel-chested and broad at the shoulders, narrowing to the hips.
    body = shape(torso, [
        ("M", 7, 4), ("C", 11, -5, 13.5, -16, 10.5, -25), ("C", 7.5, -30.5, 0, -33, -6, -31.5),
        ("L", -11, -27.5), ("C", -16, -22, -15, -14, -10.5, -8), ("C", -8, -4, -7.5, 0, -7, 4), ("Z",),
    ])
    # A long goat's face, sloping down to the muzzle, with a beard under the chin.
    skull = shape(head, [
        ("M", 4, -2), ("C", 5, -8, 2, -12, -3, -12), ("C", -7, -12, -9, -9, -11, -5),
        ("L", -14, 1), ("C", -15, 3.5, -13.5, 5, -11, 4.5), ("C", -7, 4, -3, 3, 0, 2), ("C", 2, 1, 3.5, 0, 4, -2), ("Z",),
    ])
    beard = shape(head, [("M", -10, 4), ("L", -10.5, 10), ("L", -7.5, 4.5), ("L", -6, 8), ("L", -5, 3.5), ("Z",)])
    ear = shape(head, [("M", 1, -7), ("L", 7.5, -5), ("L", 1.5, -4), ("Z",)])
    art.fill(BILLI_FUR, body + skull + beard + ear)

    # Twisted horns: a tapering chain that sweeps back and curls down, ridged along its length.
    horn = [head(-2, -11)]
    angle = 160.0
    for i in range(8):
        angle += 24
        horn.append(ray(horn[-1], angle - 12 + nod, 2.6))
    hr = [2.0 - i * 0.2 for i in range(9)]
    art.fill(INK, "".join(capsule(horn[i], horn[i + 1], hr[i], hr[i + 1]) for i in range(8)))
    ridges = []
    for i in range(1, 7):
        p, q = horn[i], horn[i + 1]
        dx, dy = q[0] - p[0], q[1] - p[1]
        n = math.hypot(dx, dy) or 1e-6
        r = hr[i] * 0.9
        ridges.append(f"M{f(p[0] + dy / n * r)},{f(p[1] - dx / n * r)}L{f(p[0] - dy / n * r * 0.6 + dx * 0.3)},{f(p[1] + dx / n * r * 0.6 + dy * 0.3)}")
    art.stroke(BILLI_DETAIL, "".join(ridges), 0.6, 0.9)

    art.stroke(BILLI_DETAIL, "".join([
        shape(torso, [("M", 8, -8), ("L", 10.5, -5)]), shape(torso, [("M", 9, -15), ("L", 11.5, -12)]),
        shape(torso, [("M", 8, -22), ("L", 11, -20)]), shape(torso, [("M", -8.5, -21), ("C", -5, -17, -1, -17, 2, -21)]),
        shape(torso, [("M", -7.5, -11), ("C", -5, -8, -2, -8, 0, -11)]),
        shape(head, [("M", -13, 1.5), ("Q", -10, 2.5, -7, 2)]),
    ]), 0.8, 0.9)
    art.stroke(BILLI_MOON, "".join([
        shape(head, [("M", -3, -11.5), ("C", -7, -11.5, -9, -8.5, -10.8, -5)]),
        shape(torso, [("M", -9.5, -26), ("C", -13, -21, -12.5, -14, -9, -8.5)]),
    ]), 0.8, 0.5)
    k, a = leg_parts(near_leg, BILLI_FUR)
    art.stroke(BILLI_DETAIL, tufts(place((0, 0)), k, 6.5, 3, side=-1, t0=0.3, t1=0.8), 0.8, 0.9)
    art.stroke(BILLI_MOON, side_stroke(place((0, 0)), k, 7.0, 0.2, 0.85, 1), 0.8, 0.5)
    arm_parts(near_arm, BILLI_FUR)
    e, w, _ = near_arm
    art.stroke(BILLI_DETAIL, tufts(shoulder, e, 5.6, 2, side=-1, t0=0.5, t1=0.85), 0.8, 0.9)
    art.stroke(BILLI_MOON, side_stroke(shoulder, e, 5.6, 0.25, 0.8, 1), 0.8, 0.5)
    eyes(art, "#F2C14E", [head(-6, -6.5)], 2.0, 0.75)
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
# A winged ape, nine feet tall: a heavy, broad-chested body in bluish fur, with arms that hang and
# swing as well as great leathery bat wings, short bowed legs dangling, a heavy-browed face with a
# jutting muzzle, and yellow eyes. Its beats are slow and laboured for something so heavy.

BAT_FUR = "#1C2333"
BAT_FUR_DETAIL = "#3C4864"
BAT_WING_SHAPE = [(0, -2), (10, -4.5), (19, -7), (30, -5), (44, -3), (37, 3.5), (38, 12), (31.5, 11.5),
                  (27, 19), (19.5, 14), (11, 18), (5, 14.5), (0, 13)]
BAT_WING_FINGERS = [[(1, -1.5), (19, -6)], [(19, -6), (43, -3)], [(19, -6), (37.5, 11)], [(19, -6), (27, 17.5)]]


def batsquatch(phase):
    bob = 3.8 * math.sin(phase - 0.7)
    angle = wingbeat(phase, 14, 34, 44, 1.0, droop=9)
    chord = 0.84 - 0.16 * math.cos(phase)
    wl, wr = pair((41, 33 + bob), (59, 33 + bob), angle, chord, size=0.9)
    art = Art()
    art.fill(INK, wl.poly(BAT_WING_SHAPE) + wr.poly(BAT_WING_SHAPE))
    art.stroke(DETAIL, "".join(w.line(b) for w in (wl, wr) for b in BAT_WING_FINGERS), 0.9, 0.9)
    art.stroke(INK, "".join(w.line([(19, -6), (18, -10), (16.5, -11)], 3) for w in (wl, wr)), 1.2)
    art.stroke(MOON, wl.line([(1, -2), (10, -4.6), (19, -7.1), (30, -5.1), (43.5, -3.1)]), 0.8, 0.45)
    art.stroke(MOON, wr.line([(1, -2), (10, -4.6), (19, -7.1), (30, -5.1)]), 0.7, 0.25)

    # Short, heavy legs dangling a beat behind the body.
    swing = 4 * math.sin(phase - 1.6)
    for side in (-1, 1):
        hip = (50 + side * 6, 64 + bob)
        knee, ankle = dangle(hip, side * (6 + 2 * math.sin(phase - 2.0)) + swing * 0.4, 11, 11, 6 + swing)
        foot = (ankle[0] + side * 1.5, ankle[1] + 2.5)
        art.fill(BAT_FUR, capsule(hip, knee, 5.4, 4.0) + capsule(knee, ankle, 4.0, 3.0) + capsule(ankle, foot, 3.2, 2.8))
    # The arms hang below the wings and swing with the beat, big hands open.
    reach = 6 * math.sin(phase - 1.2)
    arms = []
    for side in (-1, 1):
        sh = (50 + side * 9.5, 38 + bob)
        el = (50 + side * (14 + reach * 0.3), 50 + bob)
        wr_ = (50 + side * (13 + reach * 0.5), 61 + bob - reach * 0.4)
        hand = (wr_[0] + side * 0.5, wr_[1] + 4.5)
        arms.append((sh, el, wr_, hand))
        art.fill(BAT_FUR, capsule(sh, el, 4.4, 3.6) + capsule(el, wr_, 3.6, 3.0) + capsule(wr_, hand, 3.0, 2.6))
    body = [("M", 50, 26), ("C", 55, 26, 58, 29, 60, 33), ("C", 63, 36, 63, 44, 61, 52), ("C", 60, 58, 58.5, 63, 57, 67),
            ("L", 43, 67), ("C", 41.5, 63, 40, 58, 39, 52), ("C", 37, 44, 37, 36, 40, 33), ("C", 42, 29, 45, 26, 50, 26), ("Z",)]
    head = [("M", 50, 16), ("C", 54.5, 16, 57, 19.5, 56.5, 24), ("C", 56, 28, 54, 31, 50, 31.5), ("C", 46, 31, 44, 28, 43.5, 24),
            ("C", 43, 19.5, 45.5, 16, 50, 16), ("Z",)]
    ear = [("M", 45, 19.5), ("L", 42, 13.5), ("L", 47, 17.5), ("Z",)]
    art.fill(BAT_FUR, path(body, 0, bob) + path(head, 0, bob) + path(ear, 0, bob) + path(mirror_x(ear), 0, bob))
    # A heavy brow, a jutting muzzle, fur on the chest, shoulders and arms.
    art.fill(INK, path([("M", 46.5, 25.5), ("C", 47, 29.5, 53, 29.5, 53.5, 25.5), ("C", 52, 26.5, 48, 26.5, 46.5, 25.5), ("Z",)], 0, bob))
    art.stroke(BAT_FUR_DETAIL, path([("M", 45.5, 21), ("Q", 50, 19.5, 54.5, 21), ("M", 44.5, 38), ("L", 46, 41.5), ("M", 50, 37.5),
                                     ("L", 50, 41.5), ("M", 55.5, 38), ("L", 54, 41.5), ("M", 43, 47), ("Q", 50, 50, 57, 47),
                                     ("M", 43.5, 55), ("Q", 50, 57.5, 56.5, 55)], 0, bob)
               + "".join(tufts(a[1], a[2], 3.6, 2, side=-1 if a[0][0] < 50 else 1, t0=0.2, t1=0.7) for a in arms), 0.8, 0.9)
    art.stroke(MOON, path([("M", 45, 18.5), ("C", 46.5, 16.5, 48, 16, 50, 16), ("M", 40, 34), ("C", 37.5, 40, 37.6, 47, 39, 52)], 0, bob),
               0.8, 0.45)
    eyes(art, "#F2C14E", [(47.4, 23 + bob), (52.6, 23 + bob)], 2.2, 0.85)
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
    art.fill(JACK_FAR, capsule((h[0] + far_shift[0], h[1] + far_shift[1]), (k[0] + far_shift[0], k[1] + far_shift[1]), 6.0, 3.0)
             + capsule((k[0] + far_shift[0], k[1] + far_shift[1]), (a[0] + far_shift[0], a[1] + far_shift[1]), 2.4, 1.4)
             + capsule((a[0] + far_shift[0], a[1] + far_shift[1]), (tp[0] + far_shift[0], tp[1] + far_shift[1]), 1.5, 1.2))
    s1, e1, p1, t1 = (place(p) for p in fores[1])
    art.fill(JACK_FAR, capsule(s1, e1, 2.2, 1.6) + capsule(e1, p1, 1.6, 1.2) + capsule(p1, t1, 1.3, 1.1))

    # Ears laid back along the neck in the air, raised when it's gathered.
    ear_a = 200 + 35 * (0.5 + 0.5 * s)
    ear_root = head(2, -3.5)
    ear_tip = ray(ear_root, ear_a, 14)
    ear2_root = head(3.5, -3)
    ear2_tip = ray(ear2_root, ear_a + 10, 13)
    art.fill(JACK_FAR, capsule(ear2_root, ear2_tip, 1.7, 1.3))

    torso = shape(Frame(body.o, math.degrees(body.a)), [
        ("M", -13 * stretch, 1), ("C", -13 * stretch, -5, -7, -8, 0, -8), ("C", 7, -8, 13 * stretch, -6, 13.5 * stretch, 0),
        ("C", 14 * stretch, 5, 9, 7, 2, 6.5), ("L", -8, 5.5), ("C", -12 * stretch, 5, -13 * stretch, 3.5, -13 * stretch, 1), ("Z",),
    ])
    skull = shape(head, [
        ("M", 4, -1), ("C", 4, -4.5, 0, -5.5, -3, -5), ("C", -6, -4.5, -8.5, -2.5, -9, 0),
        ("C", -9.2, 1.8, -7.5, 3, -5, 3), ("C", -1, 3.2, 4, 2.5, 4, -1), ("Z",),
    ])
    art.fill(JACK_FUR, torso + skull + capsule(ear_root, ear_tip, 2.0, 1.4))
    # Black ear tips and the white scut.
    art.fill(INK, capsule(ray(ear_root, ear_a, 12.2), ear_tip, 1.5, 1.4))
    art.fill("#E6E0D2", circle(body(13.5 * stretch, -2.5), 2.6))

    # Antlers: a small rack in pale old bone, rooted on the crown in front of the ears. Each beam
    # rises and curves forward, with two tines off its front. The far one sits a little behind.
    for dx, shade in ((1.4, "#9C907A"), (0.0, "#CDBF9F")):
        base = head(-1.5 + dx, -4.6)
        beam = [base]
        ang = 196.0
        for _ in range(5):
            ang -= 9
            beam.append(ray(beam[-1], ang, 2.6))
        art.fill(shade, "".join(capsule(beam[i], beam[i + 1], 1.05 - i * 0.12, 0.93 - i * 0.12) for i in range(5)))
        art.fill(shade, capsule(beam[1], ray(beam[1], 120, 3.0), 0.7, 0.4) + capsule(beam[3], ray(beam[3], 112, 3.4), 0.65, 0.35))
        art.stroke(JACK_DETAIL, "".join(segment(beam[i], beam[i + 1], 0, 1) for i in range(5)), 0.35, 0.6)

    hk = place(hind[1])
    art.fill(JACK_FUR, capsule(h, k, 6.6, 3.2) + capsule(k, a, 2.6, 1.5) + capsule(a, tp, 1.6, 1.3))
    s0, e0, p0, t0 = (place(p) for p in fores[0])
    art.fill(JACK_FUR, capsule(s0, e0, 2.4, 1.7) + capsule(e0, p0, 1.7, 1.3) + capsule(p0, t0, 1.4, 1.2))

    art.stroke(JACK_DETAIL, "".join([
        shape(head, [("M", -8.5, 0.8), ("L", -6, 1.4)]),
        shape(Frame(body.o, math.degrees(body.a)), [("M", -6, -2), ("Q", -4, 2, -6, 5)]),
        shape(Frame(body.o, math.degrees(body.a)), [("M", 5, -5), ("Q", 8, 0, 5, 6)]),
    ]) + tufts(h, hk, 4.5, 3, side=-1, length=1.6), 0.6, 0.9)
    art.stroke(JACK_MOON, "".join([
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
# The Southwest's goat-sucker: lean and hairless, blue-grey skin stretched over its ribs, high and
# hunched at the shoulders with its head carried low, a ridge of spines down its back, a long snout
# with fangs, a bare rat's tail, and red eyes. A slinking walk.

CHUPA = "#5C6268"
CHUPA_FAR = "#44494E"
CHUPA_DETAIL = "#363A3F"
CHUPA_MOON = "#C4CACF"


def chupacabra(phase):
    hind_near, fore_near = phase, phase + math.pi * 0.5
    hind_far, fore_far = phase + math.pi, phase + math.pi * 1.5

    def fore_leg(ph, shoulder):
        a = -22 * math.sin(ph)
        elbow = ray(shoulder, a, 15)
        bend = 6 + 55 * max(0.0, math.sin(ph - math.pi * 0.6)) ** 1.3
        wrist = ray(elbow, a - bend * 0.5, 14)
        toe = ray(wrist, a - bend * 1.5 + 90, 4.5)
        return elbow, wrist, toe

    def hind_leg(ph, hip):
        a = 8 - 20 * math.sin(ph)
        knee = ray(hip, a + 14, 12)
        bend = 30 + 28 * max(0.0, math.sin(ph - math.pi * 0.6)) ** 1.3
        hock = ray(knee, a - bend, 12)
        ankle = ray(hock, a + 4 - bend * 0.15, 8)
        toe = ray(ankle, 90 - 0.6 * bend + a, 4.5)
        return knee, hock, ankle, toe

    rise = 1.0 * math.sin(2 * phase + 0.5)
    pitch = 2.5 + 1.5 * math.sin(2 * phase)
    body = Frame((0, rise), pitch)
    sh, hp = body(-15, 3), body(17, 6)
    legs = {
        "fn": fore_leg(fore_near, sh), "ff": fore_leg(fore_far, sh),
        "hn": hind_leg(hind_near, hp), "hf": hind_leg(hind_far, hp),
    }
    low = lowest([p for l in legs.values() for p in l]) + 1.5
    off = (50.0, GROUND - low)

    def place(p):
        return (p[0] + off[0], p[1] + off[1])

    body = Frame(place((0, rise)), pitch)
    nod = 3 * math.sin(2 * phase - 0.4)
    head = Frame(body(-24, 1), -16 + nod)
    art = Art()

    def fore_parts(l, color):
        e, w, t = (place(p) for p in l)
        s = body(-15, 3)
        art.fill(color, capsule(s, e, 4.8, 2.8) + capsule(e, w, 2.6, 1.8) + capsule(w, t, 1.8, 1.5))
        art.stroke(color, "".join(f"M{f(t[0])},{f(t[1])}L{f(ray(t, 100 + d, 2.4)[0])},{f(ray(t, 100 + d, 2.4)[1])}"
                                  for d in (-20, 0, 20)), 0.6)

    def hind_parts(l, color):
        k, h, a, t = (place(p) for p in l)
        s = body(17, 6)
        art.fill(color, capsule(s, k, 6.0, 3.4) + capsule(k, h, 3.2, 1.9) + capsule(h, a, 1.9, 1.6) + capsule(a, t, 1.7, 1.4))
        art.stroke(color, "".join(f"M{f(t[0])},{f(t[1])}L{f(ray(t, 100 + d, 2.4)[0])},{f(ray(t, 100 + d, 2.4)[1])}"
                                  for d in (-20, 0, 20)), 0.6)
        return k, h

    fore_parts(legs["ff"], CHUPA_FAR)
    hind_parts(legs["hf"], CHUPA_FAR)

    # A bare, thin tail that hangs and sways.
    tail = [body(27, 0)]
    angle = -50.0
    for i in range(8):
        angle += 6 + 6 * math.sin(phase - i * 0.6)
        tail.append(ray(tail[-1], angle, 3.0))
    art.fill(CHUPA, "".join(capsule(tail[i], tail[i + 1], 1.8 - i * 0.18, 1.6 - i * 0.18) for i in range(8)))

    # Deep-chested and pinched at the waist, the shoulders high and the back sloping down.
    torso = shape(body, [
        ("M", -25, 3), ("C", -24, -6, -19, -12, -11, -13), ("C", -3, -13.5, 6, -9, 14, -7),
        ("C", 22, -5, 28, -3, 28.5, 2), ("C", 29, 7, 24, 9, 18, 8.5), ("C", 10, 7, 3, 5, -4, 9),
        ("C", -10, 12, -18, 11, -22, 8.5), ("C", -25, 7, -25.5, 5, -25, 3), ("Z",),
    ])
    skull = shape(head, [
        ("M", 4, -4), ("C", 1, -7, -5, -6.5, -8, -4.5), ("L", -17, -1.5), ("C", -19, -0.8, -19, 1.2, -17, 1.8),
        ("L", -7, 4), ("C", -2, 5, 3, 4, 5, 0.5), ("Z",),
    ])
    ears = shape(head, [("M", 0, -6), ("L", 2, -12.5), ("L", 4, -5.5), ("Z",)])
    art.fill(CHUPA, torso + skull + ears)
    fore_parts(legs["fn"], CHUPA)
    hk, hh = hind_parts(legs["hn"], CHUPA)

    # Spines down the back, longest over the shoulders.
    spines = []
    for x in range(-20, 16, 3):
        t = (x + 20) / 36
        base = body(x, -12.6 + 7 * t * t if x > -11 else -12.6 + (x + 11) ** 2 * 0.02)
        length = 5.5 - 3.5 * t
        tip = ray(base, 170 - 25 * t, length)
        spines.append(poly([(base[0] - 1.1, base[1] + 0.4), tip, (base[0] + 1.1, base[1] + 0.4)]))
    art.fill(INK, "".join(spines))
    # Ribs showing through the skin, the jaw line and fangs.
    art.stroke(CHUPA_DETAIL, "".join(
        shape(body, [("M", x, -6), ("Q", x + 1.5, 0, x - 0.5, 7)]) for x in (-14, -10.5, -7, -3.5)
    ) + shape(head, [("M", -16.5, 0.6), ("L", -7, 1.8)]), 0.7, 0.9)
    art.stroke("#ECE6D8", shape(head, [("M", -15, 1.2), ("L", -14.4, 3.4), ("M", -11, 1.6), ("L", -10.6, 3.2)]), 0.7, 0.9)
    art.stroke(CHUPA_MOON, "".join([
        shape(body, [("M", -23, -1), ("C", -21, -8, -16, -12, -9, -13)]),
        shape(head, [("M", -1, -6.5), ("C", -5, -6.4, -9, -4.5, -14, -2.5)]),
        side_stroke(hk, hh, 3.2, 0.1, 0.9, 1, inset=0.4),
    ]), 0.7, 0.5)
    eyes(art, "#D7262A", [head(-7, -3)], 2.0, 0.8)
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


# ---- Dogman -------------------------------------------------------------------------------------
# A wolf's head on a man's body, walking upright with a forward stoop, arms long and clawed.
# Amber eyeshine. Leaner than Bigfoot, with a ruff of fur at the neck and pointed ears.

DOG_FAR = "#352F2A"


@coat("#48413A", "#352F2A", "#625A50")
def dogman(phase):
    thigh, shin = 22.0, 21.0
    near_leg = biped_leg((0, 0), phase, thigh, shin, 26, 14, 52, lean=6)
    far_leg = biped_leg((0, 0), phase + math.pi, thigh, shin, 26, 14, 52, lean=6)
    feet = [biped_foot(l[3], l[4], 2.5, 8.0, 3.6) for l in (near_leg, far_leg)]
    drop = GROUND - lowest(feet[0] + feet[1])
    hip = (50.0, drop)

    def place(p):
        return (p[0] + hip[0], p[1] + hip[1])

    rock = 1.5 * math.sin(2 * phase)
    torso = Frame(hip, 20 + rock)
    shoulder = torso(0, -24)
    neck = torso(-5, -28)
    nod = 3 * math.sin(2 * phase + 0.8)
    head = Frame(neck, -14 + nod)

    def arm(ph):
        fwd = max(0.0, -math.sin(ph))
        upper = -2 - 26 * math.sin(ph)
        elbow = ray(shoulder, upper, 17)
        lower = upper + 10 + 24 * fwd
        wrist = ray(elbow, lower, 16)
        hand = ray(wrist, lower + 6 + 10 * fwd, 4.5)
        return elbow, wrist, hand

    near_arm = arm(phase + math.pi)
    far_arm = arm(phase)
    art = Art()

    def leg_parts(leg, foot, color):
        _, knee, _, ankle, _ = leg
        k, a = place(knee), place(ankle)
        h = place((0, 0))
        art.fill(color, capsule(h, k, 6.4, 4.2) + capsule(k, a, 4.0, 2.6) + foot_path([place(p) for p in foot]))
        return h, k, a

    def arm_parts(a, color):
        e, w, hd = a
        art.fill(color, capsule(shoulder, e, 4.6, 3.4) + capsule(e, w, 3.4, 2.6) + capsule(w, hd, 2.6, 2.0))
        d = math.degrees(math.atan2(hd[0] - w[0], -(hd[1] - w[1])))
        claws = "".join(segment(hd, ray(hd, -d + 180 + s, 3.6), 0, 1) for s in (-25, 0, 25))
        art.stroke(color, claws, 0.8)

    arm_parts(far_arm, DOG_FAR)
    leg_parts(far_leg, feet[1], DOG_FAR)

    body = shape(torso, [
        ("M", 6, 4), ("C", 9, -5, 10, -15, 8, -23), ("C", 6, -29, 1, -32, -4, -31),
        ("L", -9, -27), ("C", -11.5, -22, -10.5, -15, -8, -10), ("C", -6.5, -6, -6, -2, -5, 4), ("Z",),
    ])
    # A ruff of shaggy fur over the shoulders and down the throat.
    ruff = shape(torso, [
        ("M", 4, -27), ("L", 7.5, -22), ("L", 5, -21.5), ("L", 7, -17), ("L", 3, -19), ("L", -2, -17),
        ("L", -5, -20), ("L", -9.5, -18.5), ("L", -8.5, -23), ("L", -11, -25), ("L", -5, -31), ("Z",),
    ])
    skull = shape(head, [
        ("M", 4, -2), ("C", 4, -8, 0, -11, -4, -10.5), ("C", -7, -10, -8.5, -8, -10, -6.5),
        ("L", -18, -5), ("C", -19.5, -4.6, -19.5, -2.6, -18, -2.2), ("L", -10, -0.5),
        ("C", -7, 1.5, 0, 3, 4, -2), ("Z",),
    ])
    ears = shape(head, [("M", -2.5, -9.5), ("L", -1, -17.5), ("L", 2.5, -8.5), ("Z",),
                        ("M", 0.8, -8.5), ("L", 3.5, -15.5), ("L", 4.5, -6.5), ("Z",)])
    art.fill(INK, body + ruff + skull + ears)
    art.stroke(DETAIL, "".join([
        shape(torso, [("M", 8, -8), ("L", 10.5, -5)]), shape(torso, [("M", 9, -15), ("L", 11.5, -12)]),
        shape(torso, [("M", -7, -11), ("C", -4.5, -8, -2.5, -9, -0.5, -11)]),
        shape(head, [("M", -17.5, -3.4), ("L", -10, -2.2)]),
    ]), 0.7, 0.9)
    art.stroke("#E4DDCC", shape(head, [("M", -16, -3.2), ("L", -15.6, -1.6), ("M", -13, -2.8), ("L", -12.7, -1.4)]), 0.6, 0.85)
    art.stroke(MOON, "".join([
        shape(head, [("M", -3, -10.5), ("C", -6.5, -10, -8.5, -8, -10, -6.6), ("L", -17.5, -5.2)]),
        shape(torso, [("M", -9.5, -24), ("C", -11, -20, -10.5, -15, -8.2, -10.5)]),
        shape(head, [("M", -2.2, -10), ("L", -1.1, -16.5)]),
    ]), 0.7, 0.45)

    h, k, a = leg_parts(near_leg, feet[0], INK)
    art.stroke(DETAIL, tufts(h, k, 6.4, 3, side=-1, t0=0.2, t1=0.7), 0.7, 0.9)
    art.stroke(MOON, side_stroke(k, a, 4.0, 0.15, 0.85, 1), 0.7, 0.45)
    arm_parts(near_arm, INK)
    e, w, _ = near_arm
    art.stroke(DETAIL, tufts(shoulder, e, 4.6, 2, side=-1, t0=0.4, t1=0.85), 0.7, 0.9)
    art.stroke(MOON, side_stroke(shoulder, e, 4.6, 0.25, 0.8, 1), 0.7, 0.45)
    eyes(art, "#F0A030", [head(-8, -6.2)], 2.2, 0.85)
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
    feet = [biped_foot(l[3], l[4], 2.0, 5.0, 2.6) for l in (near_leg, far_leg)]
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
    feet = [biped_foot(l[3], l[4], 2.0 * s, 4.4 * s, 2.6 * s) for l in (near, far)]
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

    # A faint mist on the ground under it, thinner as it rises.
    art.fill("#9FB8A0", path([("M", 30, GROUND), ("C", 36, GROUND - 2.2, 64, GROUND - 2.2, 70, GROUND),
                              ("C", 64, GROUND + 0.8, 36, GROUND + 0.8, 30, GROUND), ("Z",)]), round(0.14 + 0.06 * (1 + bob / 2.6), 3))

    # The hood: the ace of spades, its point high above the head and its two lobes behind the shoulders.
    hood = path([("M", 50, 5), ("C", 47.5, 12, 36, 18, 34.5, 28), ("C", 33.8, 35, 38.5, 40.5, 44, 40),
                 ("C", 47, 39.6, 49, 38, 50, 36.5), ("C", 51, 38, 53, 39.6, 56, 40), ("C", 61.5, 40.5, 66.2, 35, 65.5, 28),
                 ("C", 64, 18, 52.5, 12, 50, 5), ("Z",)], 0, bob)
    art.fill(INK, hood)
    art.stroke(DETAIL, path([("M", 50, 9), ("C", 48, 15, 40, 20, 39, 28), ("M", 50, 9), ("C", 52, 15, 60, 20, 61, 28)], 0, bob), 0.8, 0.9)

    # The body, falling from narrow shoulders and flaring like a skirt to a stirring hem.
    left, right = [], []
    for k in range(12):
        y = 38 + 54 * k / 11
        t = k / 11
        half = 8.5 + 7 * t ** 1.2
        stir = 0.9 * t * t * math.sin(phase * 2 - t * 3)
        left.append((50 - half + stir, y + bob))
        right.append((50 + half + stir, y + bob))
    hem = [(left[-1][0] + (right[-1][0] - left[-1][0]) * k / 6, 92 + bob + 0.8 * math.sin(phase * 2 + k * 1.4) * (k % 2))
           for k in range(1, 6)]
    art.fill(FLATWOODS_BODY, poly(left + hem + list(reversed(right))))
    # The stiff pleats, fanning out to the hem.
    pleats = ""
    for k in (-2, -1, 0, 1, 2):
        top_ = (50 + k * 2.6, 42 + bob)
        foot = (50 + k * 5.6 + 0.9 * math.sin(phase * 2 - 3), 91 + bob)
        pleats += f"M{f(top_[0])},{f(top_[1])}L{f(foot[0])},{f(foot[1])}"
    art.stroke(FLATWOODS_PLEAT, pleats, 0.9, 0.9)
    art.stroke(MOON, "M" + "L".join(f"{f(x + 0.7)},{f(y)}" for x, y in left[:9]), 0.8, 0.4)

    # Small arms held out from the sides, long claws flexing.
    flex = math.sin(phase * 2 + 0.8)
    for side in (-1, 1):
        sh = (50 + side * 8, 44 + bob)
        el = (50 + side * 13, 52 + bob)
        wr = (50 + side * 15, 58 + bob + flex * 0.6)
        art.fill(FLATWOODS_BODY, capsule(sh, el, 2.4, 1.9) + capsule(el, wr, 1.9, 1.4))
        claws = ""
        for k in (-1, 0, 1):
            a = side * (-6 + k * 16) - 10 * side * flex
            mid = ray(wr, a, 3.2)
            tip = ray(mid, a + side * (14 + 8 * flex), 3.2)
            claws += f"M{f(wr[0])},{f(wr[1])}Q{f(mid[0])},{f(mid[1])} {f(tip[0])},{f(tip[1])}"
        art.stroke(INK, claws, 0.7)

    # The face in the opening of the hood: a pulsing orange-red glow, and two brighter eyes.
    art.fill(FLATWOODS_FACE, circle((50, 27 + bob), 10 + 2 * glow), round(0.12 + 0.1 * glow, 3))
    art.fill(FLATWOODS_FACE, path([("M", 50, 20.5), ("C", 54.5, 20.5, 56, 24, 55.5, 28), ("C", 55, 32, 53, 34.5, 50, 34.5),
                                   ("C", 47, 34.5, 45, 32, 44.5, 28), ("C", 44, 24, 45.5, 20.5, 50, 20.5), ("Z",)], 0, bob))
    art.stroke("#8E3A22", path([("M", 46, 31), ("Q", 50, 32.6, 54, 31)], 0, bob), 0.6, 0.8)
    eyes(art, FLATWOODS_EYES, [(47.6, 26.2 + bob), (52.4, 26.2 + bob)], 2.0 + 0.6 * glow, 1.1)
    art.stroke(MOON, path([("M", 49.5, 6.5), ("C", 47, 13, 37, 19, 35.5, 28)], 0, bob), 0.8, 0.45)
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


CREATURES = {
    "bigfoot": (bigfoot, "walk", "Bigfoot mid-stride, arms swinging."),
    "prairie_giant": (prairie_giant, "walk", "The Prairie Giant: very tall and thin, long fingers at its sides."),
    "ringdocus": (ringdocus, "walk", "The Ringdocus: a lean, shaggy, wolf-like beast, high at the shoulders and sloping to the rump like a hyena."),
    "gumberoo": (gumberoo, "walk", "The Gumberoo: a hairless bear, bare grey-pink skin blacked with soot, shiny-hided, with bristly brows and chin, ember eyes and smoke rising off it."),
    "billiwhack": (billiwhack, "walk", "The Billiwhack Monster: upright goat-ape, twisted horns, grey-white hair, cloven hooves."),
    "nightcrawler": (nightcrawler, "walk", "A pair of Fresno Nightcrawlers: small, white, all legs and a head."),
    "lake_chelan": (lake_chelan, "walk", "The Lake Chelan Monster: a bone-white alligator-bodied dragon, low on sprawling clawed legs, with a serpent's head on a lifted neck, plated back and long dragging tail."),
    "batsquatch": (batsquatch, "fly", "Batsquatch: a bluish-furred ape with bat wings as well as arms."),
    "jackalope": (jackalope, "walk", "A Jackalope bounding: a jackrabbit with a small rack of antlers."),
    "wimpus": (wimpus, "walk", "The Wimpus: a lead-grey salamander with three feathery horns each side of its head."),
    "chupacabra": (chupacabra, "walk", "The Chupacabra: hairless, grey and hunched, spines down its back, red eyes."),
    "red_ghost": (red_ghost, "walk", "The Red Ghost: a shaggy red camel, pacing, with a dead rider strapped to its hump."),
    "winged_monster": (winged_monster, "fly", "The Southwest's winged monster, side-on: an alligator-like body and long tail, toothed jaws, a huge eye and great membrane wings."),
    "dark_watchers": (dark_watcher, "stand", "A Dark Watcher: a still figure in a wide hat and long cloak, stirred by the wind."),
    "mothman": (mothman, "fly", "Headless Mothman gliding on great moth wings, red eyes in its shoulders."),
    "jersey_devil": (jersey_devil, "fly", "The Jersey Devil, side-on: a horse's head and mane on a long neck, leathery wings, crane legs with hooves and a forked tail."),
    "thunderbird": (thunderbird, "fly", "A Thunderbird with its wings spread wide, hooked beak and a pale ruff at the neck."),
    "black_panther": (black_panther, "walk", "A black panther padding along: a long, low black cat, head carried low, with a long heavy tail."),
    "dogman": (dogman, "walk", "Dogman: a wolf's head on a man's body, walking upright with a stoop."),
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
}

# Ordinary animals, written as animal_<name>_<kind>_<NN>.xml so they're never taken for a cryptid.
ANIMALS = {
    "deer": (deer, "run", "A white-tailed deer bounding away with its white tail up."),
    "raccoon": (raccoon, "run", "A raccoon scuttling off with its back humped and its ringed tail out behind."),
    "owl": (owl, "fly", "A great horned owl flying off, seen from behind: broad, rounded, barred wings."),
}

CYCLE = {"walk": "Walk frame", "fly": "Wingbeat frame", "stand": "Standing frame", "run": "Running frame"}


def main():
    preview = None
    if "--preview" in sys.argv:
        preview = sys.argv[sys.argv.index("--preview") + 1]
        os.makedirs(preview, exist_ok=True)
    for prefix, rigs in (("cryptid", CREATURES), ("animal", ANIMALS)):
        for name, (rig, kind, about) in rigs.items():
            for i in range(FRAMES):
                art = rig(2 * math.pi * i / FRAMES)
                comment = f"{about} {CYCLE[kind]} {i + 1} of {FRAMES}, drawn facing left in a 100-unit box."
                with open(os.path.join(OUT, f"{prefix}_{name}_{kind}_{i:02d}.xml"), "w") as out:
                    out.write(art.xml(comment))
                if preview:
                    with open(os.path.join(preview, f"{name}_{i:02d}.svg"), "w") as out:
                        out.write(art.svg())
    write_kotlin()
    print(f"Wrote {FRAMES} frames each for {', '.join(list(CREATURES) + list(ANIMALS))}, and CreatureFrames.kt")


def write_kotlin():
    """The frame lists for the app, so they always match the drawables written."""
    lines = [
        "// Generated by tools/cryptid_frames.py. Run it again after changing the rigs, rather than editing this file.",
        "package app.unconfirmed.game.ui",
        "",
        "import app.unconfirmed.game.R",
        "",
        f"/** Each animated cryptid's frames, and the ordinary animals': {FRAMES} over one full stride for walkers and runners, one wingbeat for fliers, or one loop for those that stand. */",
        "internal object CreatureFrames {",
    ]
    for prefix, rigs in (("cryptid", CREATURES), ("animal", ANIMALS)):
        for name, (_, kind, _) in rigs.items():
            camel = name.split("_")[0] + "".join(w.title() for w in name.split("_")[1:])
            lines.append(f"    val {camel} = listOf(")
            for i in range(FRAMES):
                lines.append(f"        R.drawable.{prefix}_{name}_{kind}_{i:02d},")
            lines.append("    )")
    lines.append("}")
    with open(KOTLIN, "w") as out:
        out.write("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()

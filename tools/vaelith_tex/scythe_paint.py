"""Paints the scythe regions (see scythe_geo.REGIONS) for each phase at 8 px per texel: albedo and glow.
P1 gold and white, P2 scorched bronze with an ember edge and worn engravings, P3 dark iron, cracked emblem, red-orange glowing edge and cracks.
The shapes are the same in all three: the same weapon, falling."""
import math
import numpy as np
from hd import hash2, line_mask, smooth
from scythe_geo import REGIONS

S = 8
ATLAS = (0, 100, 112, 42)  # x, y, w, h in texels: everything the regions use

PALETTE = {
    1: dict(blade=((206, 202, 190), (250, 248, 240), (116, 112, 100)), edge=((255, 250, 226), (255, 236, 170)), gold=((214, 162, 58), (255, 226, 140), (138, 92, 30)),
            rod=((236, 228, 206), (255, 252, 240), (176, 166, 140)), grip=((92, 60, 38), (132, 92, 56), (52, 34, 22)), gem=((176, 24, 40), (236, 86, 78), (96, 10, 22)),
            glow_edge=(255, 226, 140), glow_gem=(255, 120, 90), wear=0.0, crack=False),
    2: dict(blade=((130, 90, 38), (190, 138, 64), (62, 40, 18)), edge=((255, 128, 36), (255, 214, 120)), gold=((168, 116, 44), (226, 176, 90), (94, 60, 26)),
            rod=((150, 106, 48), (200, 148, 72), (92, 62, 28)), grip=((78, 52, 34), (110, 76, 48), (44, 30, 20)), gem=((160, 40, 24), (232, 110, 50), (84, 20, 12)),
            glow_edge=(255, 140, 50), glow_gem=(255, 110, 40), wear=0.5, crack=False),
    3: dict(blade=((74, 80, 84), (126, 140, 146), (38, 42, 45)), edge=((255, 96, 36), (255, 170, 70)), gold=((96, 72, 32), (156, 122, 58), (40, 30, 16)),
            rod=((60, 66, 70), (110, 124, 130), (30, 34, 37)), grip=((40, 32, 30), (70, 52, 44), (22, 18, 18)), gem=((150, 20, 20), (255, 90, 40), (70, 8, 10)),
            glow_edge=(255, 74, 28), glow_gem=(255, 80, 30), wear=0.8, crack=True),
}


def lerp(a, b, t):
    a, b = np.array(a, float), np.array(b, float)
    return a + (b - a) * np.asarray(t)[..., None]


def grid(w, h):
    ys, xs = np.mgrid[0:h, 0:w]
    return xs.astype(float), ys.astype(float)


def region_px(name):
    return REGIONS[name][2] * S, REGIONS[name][3] * S


def lift(rgb, a):
    return rgb + (255 - rgb) * np.asarray(a)[..., None]


def dim(rgb, a):
    return rgb * (1 - np.asarray(a))[..., None]


def rune(canvas_mask, x, y, kind, size=1.0):
    """One simple glyph made of a few strokes into a float mask; x, y is the centre."""
    h, w = canvas_mask.shape
    strokes = {
        0: [((0, -7), (0, 7)), ((-4, -3), (0, -7))],
        1: [((0, -7), (0, 7)), ((0, 0), (5, -5)), ((0, 0), (5, 5))],
        2: [((-4, -6), (4, -6)), ((0, -6), (0, 7)), ((-4, 2), (4, 2))],
        3: [((-4, -7), (4, 7)), ((4, -7), (-4, 7))],
        4: [((-4, 7), (0, -7)), ((0, -7), (4, 7)), ((-3, 2), (3, 2))],
    }[kind % 5]
    for a, b in strokes:
        sub = line_mask(h, w, (x + a[0] * size, y + a[1] * size), (x + b[0] * size, y + b[1] * size), 1.8)
        np.maximum(canvas_mask, sub, out=canvas_mask)


def worn(mask, phase, seed):
    """Engravings wear away in the later phases: some pieces of the pattern drop out."""
    keep = PALETTE[phase]["wear"]
    if keep == 0:
        return mask
    h, w = mask.shape
    xs, ys = grid(w, h)
    blotch = (np.sin(xs / 23.0 + seed) + np.sin(ys / 9.0 + xs / 41.0 + seed * 2)) * 0.5
    return mask * (blotch < 1 - 1.6 * keep)


def paint_blade(phase, mirror=False):
    P = PALETTE[phase]
    W, H = region_px("blade")
    xs, ys = grid(W, H)
    s, t = xs / W, ys / H
    mid, hi, lo = P["blade"]
    col = lerp(lo, mid, smooth(t / 0.7))                       # dark at the gold spine, lighter across
    col = col + (np.array(hi, float) - col) * smooth((t - 0.6) / 0.4)[..., None]  # bright toward the cutting edge
    col = lift(col, 0.38 * np.exp(-((t - 0.8) / 0.05) ** 2) * (0.75 + 0.25 * np.sin(s * 9)))  # specular band along the edge
    col = dim(col, 0.14 * np.exp(-((t - 0.92) / 0.04) ** 2))   # thin shadow under the bevel
    col = lift(col, 0.10 * np.exp(-((s * 0.9 + t * 0.2 - 0.30) / 0.025) ** 2))
    groove = np.exp(-((t - 0.36) / 0.06) ** 2) * smooth((s - 0.04) / 0.06) * (1 - smooth((s - 0.82) / 0.1))
    col = dim(col, 0.22 * groove)
    runes = np.zeros((H, W))
    for k in range(9):
        rune(runes, 36 + k * 17.0, H * 0.45, 2 + hash2(k, 7) % 3, 0.6)  # only left-right symmetric glyphs, so both faces read right
    runes = worn(runes, phase, 3.0)
    col = dim(col, 0.26 * runes)
    glow = np.zeros((H, W, 3))
    heat = np.array(P["glow_edge"], float)
    if phase >= 2:  # the edge runs hot: a band of heat along the cutting edge, stronger in phase 2 where it is the ember edge
        band = smooth((t - 0.6) / 0.4) * (1.0 if phase == 2 else 0.4)
        glow += band[..., None] * heat
        col = col + (heat * 0.9 - col) * (band * 0.8)[..., None]
    if P["crack"]:
        for k, (sx, depth) in enumerate(((0.12, 0.40), (0.31, 0.55), (0.47, 0.38), (0.63, 0.5), (0.77, 0.3))):
            x0 = sx * W
            prev = (x0, H)
            for j in range(1, 5):
                nxt = (x0 + ((hash2(k, j) % 21) - 10) * 1.4 + j * 3, H - j * (H * depth / 4))
                m = line_mask(H, W, prev, nxt, 2.6)
                glow = np.maximum(glow, m[..., None] * heat * (1 - 0.18 * j))
                col = dim(col, 0.5 * m)
                prev = nxt
        col = np.where(glow.sum(-1, keepdims=True) > 0, col * 0.5 + glow * 0.5, col)
        glow += (runes[..., None] * 0.4) * heat
    if mirror:
        col, glow = col[:, ::-1], glow[:, ::-1]
    return col, np.clip(glow, 0, 255)


def paint_edge(phase):
    P = PALETTE[phase]
    W, H = region_px("edge")
    xs, ys = grid(W, H)
    base, bright = P["edge"]
    col = lerp(base, bright, 1 - smooth(ys / H))
    col = lift(col, 0.12 * np.exp(-((xs / W - 0.45) / 0.05) ** 2))
    glow = np.zeros((H, W, 3))
    if phase == 1:
        glow += np.array(P["glow_edge"], float) * 0.30
    else:
        glow += np.array(P["glow_edge"], float) * (0.75 + 0.25 * np.sin(xs / 37.0))[..., None]
    return col, glow


def paint_spine(phase):
    P = PALETTE[phase]
    W, H = region_px("spine")
    xs, ys = grid(W, H)
    mid, hi, lo = P["gold"]
    col = lerp(lo, hi, np.exp(-((ys - H * 0.3) / (H * 0.3)) ** 2))   # round gold: highlight near the top, dark at the lower edge
    return col, np.zeros((H, W, 3))


def paint_side(phase):
    W, H = region_px("side")
    P = PALETTE[phase]
    return np.tile(np.array(P["blade"][0], float) * 0.85, (H, W, 1)), np.zeros((H, W, 3))


def paint_rod(phase):
    P = PALETTE[phase]
    W, H = region_px("rod")
    xs, ys = grid(W, H)
    base, hi, lo = P["rod"]
    col = lerp(lo, hi, np.clip(1.15 - xs / W * 1.4, 0, 1))      # round shading across
    col = lift(col, 0.05 * (1 - ys / H))
    gold, ghi, glo = P["gold"]
    # gold bands where a piece ends (collar side, grip rings, pommel side)
    for f in (0.0, 0.31, 0.38, 0.62, 0.69, 0.76, 0.98):
        y = f * H
        band = np.exp(-((ys - y) / 6.0) ** 2)
        band_col = np.array(gold, float) + (np.array(ghi, float) - gold) * (1 - xs / W)[..., None]
        col = col * (1 - band[..., None]) + band_col * band[..., None]
    runes = np.zeros((H, W))
    for k in range(9):
        rune(runes, W / 2, H * 0.06 + 26 + k * 21.0, hash2(k, 3), 0.55)
    runes[H * 4 // 10:, :] = 0
    runes = worn(runes, phase, 5.0)
    col = dim(col, 0.4 * runes)
    glow = np.zeros((H, W, 3))
    if P["crack"]:
        glow += runes[..., None] * np.array(P["glow_edge"], float) * 0.45
    return col, glow


def paint_grip(phase):
    P = PALETTE[phase]
    W, H = region_px("grip")
    xs, ys = grid(W, H)
    base, hi, lo = P["grip"]
    pitch = 26.0
    f = ((xs + ys) % pitch) / pitch
    bulge = np.sin(np.pi * f)
    col = lerp(lo, hi, 0.25 + 0.6 * bulge * (1 - xs / W * 0.5))
    gold, ghi, glo = P["gold"]
    wire = np.exp(-((f - 0.0) / 0.045) ** 2) + np.exp(-((f - 1.0) / 0.045) ** 2)
    col = col * (1 - 0.8 * np.clip(wire, 0, 1)[..., None]) + (np.array(gold, float) * 0.9) * (0.8 * np.clip(wire, 0, 1))[..., None]
    return col, np.zeros((H, W, 3))


def paint_gold(phase):
    P = PALETTE[phase]
    W, H = region_px("gold")
    xs, ys = grid(W, H)
    mid, hi, lo = P["gold"]
    col = lerp(mid, hi, np.clip(1.1 - (xs + ys) / (W + H) * 1.6, 0, 1))
    edge = np.minimum.reduce([xs, ys, W - 1 - xs, H - 1 - ys])
    top = (np.minimum(xs, ys) < 5)
    bot = (np.minimum(W - 1 - xs, H - 1 - ys) < 5)
    col = np.where(top[..., None], lift(col, 0.35), col)
    col = np.where(bot[..., None], dim(col, 0.35), col)
    line = np.exp(-((edge - 16) / 1.6) ** 2)
    col = dim(col, 0.22 * line)
    if phase == 3:  # rusted: gold only survives on the edges
        col = col * 0.55 + np.array(P["rod"][2], float) * 0.45
        col = np.where((edge < 9)[..., None], col * 0.7 + np.array(P["gold"][1], float) * 0.3, col)
    return col, np.zeros((H, W, 3))


def paint_gem(phase):
    P = PALETTE[phase]
    W, H = region_px("gem")
    xs, ys = grid(W, H)
    base, hi, lo = P["gem"]
    cx, cy = W / 2, H / 2
    dx, dy = (xs - cx) / cx, (ys - cy) / cy
    r = np.abs(dx) + np.abs(dy)  # diamond
    facet = (dx > dy).astype(float) * 0.5 + (dx > -dy).astype(float) * 0.5
    col = np.array(lo, float) + (np.array(base, float) - lo) * facet[..., None]
    col = col + (np.array(hi, float) - col) * (np.clip(1 - r * 1.6, 0, 1) ** 1.5)[..., None]
    col = np.where((r > 1.0)[..., None], np.array(P["gold"][2], float), col)
    glow = np.where((r <= 1.0)[..., None], np.array(P["glow_gem"], float) * (1 - 0.5 * r)[..., None], 0)
    return col, glow * (0.5 if phase == 1 else 1.0)


def paint_emblem(phase):
    P = PALETTE[phase]
    W, H = region_px("emblem")
    xs, ys = grid(W, H)
    cx, cy = W / 2, H / 2
    r = np.hypot(xs - cx, ys - cy)
    ang = np.arctan2(ys - cy, xs - cx)
    mid, hi, lo = P["gold"]
    plate = np.array(lo, float) * 1.2 if phase != 1 else np.array(P["rod"][0], float)
    col = np.tile(plate, (H, W, 1))
    ring = np.exp(-((r - 19) / 2.6) ** 2)
    rays = np.clip(np.cos(ang * 8) * 1.4, 0, 1) * ((r > 9) & (r < 21)) * (1 - (r - 9) / 14)
    sun = np.clip(ring + rays, 0, 1)
    col = col * (1 - sun[..., None]) + (np.array(mid, float) + (np.array(hi, float) - mid) * (1 - (ys / H))[..., None]) * sun[..., None]
    col = dim(col, 0.4 * np.exp(-((r - 12) / 1.2) ** 2))  # thin dark line inside the rays
    col = np.where((r < 9)[..., None], np.array(P["gem"][2], float), col)
    glow = np.zeros((H, W, 3))
    if phase >= 2:
        # a crack through the emblem; in phase 3 it glows
        pts = [(cx - 22, cy - 14), (cx - 8, cy - 4), (cx + 2, cy + 6), (cx + 10, cy + 2), (cx + 22, cy + 16)]
        m = np.zeros((H, W))
        for a, b in zip(pts, pts[1:]):
            m = np.maximum(m, line_mask(H, W, a, b, 2.4))
        col = np.where(m[..., None] > 0.3, np.array(PALETTE[phase]["grip"][2], float) * 0.7, col)
        if phase == 3:
            glow = m[..., None] * np.array(P["glow_edge"], float)
            col = np.where(m[..., None] > 0.3, glow * 0.8, col)
    if phase == 1:
        glow += np.clip(1.0 - r / 12, 0, 1)[..., None] * np.array((255, 226, 140), float) * 0.25
    return col, glow


def paint_wing(phase):
    P = PALETTE[phase]
    W, H = region_px("wing")
    xs, ys = grid(W, H)
    mid, hi, lo = P["gold"]
    u, v = xs / W, ys / H
    col = lerp(mid, hi, 1 - smooth(v * 1.4))
    col = lift(col, 0.12 * np.exp(-((v - 0.0) / 0.12) ** 2))               # rim light on the leading edge
    col = dim(col, 0.30 * smooth((u - 0.85) / 0.15))                      # darker tip band
    col = dim(col, 0.22 * np.exp(-((v - 0.52) / 0.05) ** 2))              # quill dark
    col = lift(col, 0.20 * np.exp(-((v - 0.42) / 0.04) ** 2))             # quill light
    for k in range(7):
        x0 = 8 + k * 13
        for side in (-1, 1):
            m = line_mask(H, W, (x0, H * 0.5 + side * 2), (x0 + 9, H * 0.5 + side * 10), 2.0)
            col = dim(col, 0.10 * m)
    return col, np.zeros((H, W, 3))


PAINTERS = {"blade": paint_blade, "blade_b": lambda phase: paint_blade(phase, mirror=True), "edge": paint_edge, "spine": paint_spine, "side": paint_side, "rod": paint_rod, "grip": paint_grip, "gold": paint_gold,
            "gem": paint_gem, "emblem": paint_emblem, "wing": paint_wing}


def paint(phase):
    """(albedo, glow): atlas-sized float arrays, origin at (ATLAS x, y) in texels * 8; and a bool mask of painted pixels."""
    ax, ay, aw, ah = ATLAS
    albedo = np.zeros((ah * S, aw * S, 3))
    glow = np.zeros_like(albedo)
    owned = np.zeros((ah * S, aw * S), bool)
    for name, fn in PAINTERS.items():
        x, y, w, h = REGIONS[name]
        c, g = fn(phase)
        px, py = (x - ax) * S, (y - ay) * S
        albedo[py:py + h * S, px:px + w * S] = np.clip(c, 13, 255)
        glow[py:py + h * S, px:px + w * S] = g
        owned[py:py + h * S, px:px + w * S] = True
    return albedo, glow, owned

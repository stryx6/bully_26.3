"""Old 256x384 Vaelith sheets -> 2048x3072: per-rect pixel-art upscale (Scale2x x3), then subtle refinement in the old hues.
Every refinement is a value multiply or a lift toward white, which keeps the hue of the source pixel.
Usage: python hd.py  (writes the three phase sheets and the glow sheets into src/main/resources/.../textures/entity)."""
import math, os, sys
import numpy as np
from PIL import Image
from geo import load_rects

SCALE = 8
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
TEX_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "bully", "textures", "entity")
OLD_DIR = os.path.join(HERE, "old_256")


# ---------- upscale ----------

def _eq(a, b):
    return (a == b).all(-1)


def scale2x(a):
    """EPX / Scale2x on an HxWx4 uint8 array: only ever copies existing colours."""
    p = np.pad(a, ((1, 1), (1, 1), (0, 0)), mode="edge")
    up, down, left, right = p[:-2, 1:-1], p[2:, 1:-1], p[1:-1, :-2], p[1:-1, 2:]
    out = np.repeat(np.repeat(a, 2, 0), 2, 1)
    e1 = _eq(left, up) & ~_eq(left, down) & ~_eq(up, right)
    e2 = _eq(up, right) & ~_eq(up, left) & ~_eq(right, down)
    e3 = _eq(down, left) & ~_eq(down, right) & ~_eq(left, up)
    e4 = _eq(right, down) & ~_eq(right, up) & ~_eq(down, left)
    out[0::2, 0::2][e1] = up[e1]
    out[0::2, 1::2][e2] = right[e2]
    out[1::2, 0::2][e3] = left[e3]
    out[1::2, 1::2][e4] = down[e4]
    return out


def upscale_rect(old, box):
    """The rect's pixels x8. Window padded by one texel (edge replicate) so neighbours never bleed in."""
    x0, y0, x1, y1 = box
    tx0, ty0 = x0 // SCALE, y0 // SCALE
    tx1, ty1 = -(-x1 // SCALE), -(-y1 // SCALE)
    win = old[ty0:ty1, tx0:tx1]
    if min(win.shape[:2]) <= 2:  # slivers: nearest is all the detail there is
        big = np.repeat(np.repeat(win, SCALE, 0), SCALE, 1)
    else:
        pad = np.pad(win, ((1, 1), (1, 1), (0, 0)), mode="edge")
        big = scale2x(scale2x(scale2x(pad)))[SCALE:-SCALE, SCALE:-SCALE]
    return big[y0 - ty0 * SCALE:y1 - ty0 * SCALE, x0 - tx0 * SCALE:x1 - tx0 * SCALE]


# ---------- helpers ----------

def smooth(t):
    t = np.clip(t, 0, 1)
    return t * t * (3 - 2 * t)


def bilateral(rgb, radius=4, sigma_r=22.0):
    """Edge-aware blur: only similar colours blend, so steps between close colours become short ramps and real edges stay."""
    h, w = rgb.shape[:2]
    if h < 3 or w < 3:
        return rgb
    pad = np.pad(rgb, ((radius, radius), (radius, radius), (0, 0)), mode="edge")
    acc = np.zeros_like(rgb)
    wsum = np.zeros(rgb.shape[:2] + (1,))
    for dy in range(-radius, radius + 1, 2):
        for dx in range(-radius, radius + 1, 2):
            n = pad[radius + dy:radius + dy + h, radius + dx:radius + dx + w]
            d2 = ((n - rgb) ** 2).sum(-1, keepdims=True)
            wgt = np.exp(-d2 / (2 * sigma_r ** 2)) * math.exp(-(dx * dx + dy * dy) / (2 * (radius / 1.6) ** 2))
            acc += n * wgt
            wsum += wgt
    return acc / wsum


def lift(rgb, amount):
    """Move toward white by `amount` (0..1, per pixel array ok): hue stays."""
    return rgb + (255 - rgb) * amount[..., None]


def dim(rgb, amount):
    """Multiply by 1 - amount: hue stays."""
    return rgb * (1 - amount)[..., None]


def hash2(*vals):
    h = 2166136261
    for v in vals:
        h = ((h ^ (int(v) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    return h


def line_mask(h, w, p0, p1, width):
    """Soft line, 1 on the centre, falling to 0 over one pixel at the edge."""
    ys, xs = np.mgrid[0:h, 0:w]
    dx, dy = p1[0] - p0[0], p1[1] - p0[1]
    ln2 = dx * dx + dy * dy
    t = np.clip(((xs - p0[0]) * dx + (ys - p0[1]) * dy) / ln2, 0, 1)
    dist = np.hypot(xs - (p0[0] + t * dx), ys - (p0[1] + t * dy))
    return np.clip(width / 2 + 0.5 - dist, 0, 1)


# ---------- roles ----------

FEATHER_DIM = {"outer": 0.10, "middle": 0.04, "upper": 0.0}
PHASE = 3  # set by build_phase; phase 1 (white wings) keeps the detail but with softer darkening and the old average brightness
FEATHER_DIM_P1 = {"outer": 0.04, "middle": 0.015, "upper": 0.0}
FEATHER_LIFT = {"outer": 0.0, "middle": 0.08, "upper": 0.16}


def role_of(face):
    bone = face["bone"]
    for row in FEATHER_DIM:
        if "_feather_" + row in bone:
            return "feather_" + row
    if "cloth" in bone or "skirt" in bone or "banner" in bone:
        return "cloth"
    if bone.startswith(("halo", "bow", "scythe")):
        return "metal"
    return "armor"


def refine_feather(rgb, alpha, rect, face, row):
    h, w = rgb.shape[:2]
    if face["face"] not in ("n", "s") or w < 16:
        return rgb, alpha
    k = 0.6 if PHASE == 1 else 1.0
    LUMA = np.array([0.299, 0.587, 0.114])
    target = (rgb[alpha > 0] @ LUMA).mean() if PHASE == 1 else None
    rgb = bilateral(rgb, 2, 12.0) if PHASE == 1 else bilateral(rgb, 4, 20.0)
    # rows read apart from far away: primaries darker, coverts lighter (dark feathers are lifted, white ones can only get darker)
    dark_gain = 1 - rgb.mean(-1) / 255
    rgb = dim(rgb, np.full((h, w), FEATHER_DIM_P1[row] if PHASE == 1 else FEATHER_DIM[row]))
    rgb = lift(rgb, FEATHER_LIFT[row] * dark_gain)
    ys = np.arange(h)[:, None] * np.ones((1, w))
    xs = np.arange(w)[None, :] * np.ones((h, 1))
    ys = h - 1 - ys if face["flip_v"] else ys  # ys: distance from the base (the quill root) in texture rows
    cx = w / 2
    # deep, long shadow where the next feather lies over this one at the base
    base = min(0.22 * h, 90)
    rgb = dim(rgb, 0.30 * k * (1 - smooth(ys / base)))
    # tip band: soft gradient into a clearly darker end
    tip = min(0.18 * h, 60)
    rgb = dim(rgb, 0.25 * k * smooth((ys - (h - tip)) / tip))
    # barbs: evenly spaced diagonal strokes from the quill toward the tip
    seed = hash2(rect.box[1], h)
    spacing = 24
    for side in (-1, 1):
        k0 = ((seed >> (4 if side < 0 else 8)) % spacing) + (spacing // 2 if side > 0 else 0)
        for y0 in range(k0 + 10, int(h * 0.9), spacing):
            reach = cx - 2.5
            p0, p1 = (cx + side * 3.5, y0), (cx + side * (cx - 0.5), y0 + reach * 0.62)
            m = line_mask(h, w, p0, p1, 3.5)
            lo = line_mask(h, w, (p0[0], p0[1] + 4.5), (p1[0], p1[1] + 4.5), 3.0)
            fade = 1 - 0.5 * smooth((ys - h * 0.75) / (h * 0.25))
            rgb = dim(rgb, 0.12 * k * m * fade)
            rgb = lift(rgb, 0.12 * lo * fade * np.maximum(dark_gain, 0.25))
    # quill: wide, light side and dark side, thinning out toward the tip
    q = 1 - smooth((ys - h * 0.82) / (h * 0.16))
    left = ((xs >= cx - 3.0) & (xs < cx - 0.5)).astype(float) * q
    right = ((xs >= cx - 0.5) & (xs < cx + 2.5)).astype(float) * q
    rgb = lift(rgb, 0.25 * left)
    rgb = dim(rgb, 0.25 * k * right)
    rgb = dim(rgb, 0.10 * k * np.clip(1 - np.abs(xs - cx - 4.2) / 2.0, 0, 1) * q)  # soft shadow beside the quill
    # bright rim on the leading edge, darker trailing edge
    rgb = lift(rgb, 0.20 * np.clip(1 - xs / 3.5, 0, 1))
    rgb = dim(rgb, 0.14 * k * np.clip(1 - (w - 1 - xs) / 3.5, 0, 1))
    # a few feathers carry a small notch in the vane tip
    key = hash2(rect.box[1], h, rect.box[0] - (4 * SCALE if face["face"] == "s" else 0))
    if (key >> 5) % 9 == 0:
        ncx = cx + ((key >> 3) % 7) - 3
        depth = min(0.09 * h, 26)
        yy = ys - (h - depth)
        cut = (yy > 0) & (np.abs(xs - ncx) < (yy / depth) * 3.5)
        alpha = np.where(cut, 0, alpha)
        # the split continues up the vane as a thin dark line
        split = line_mask(h, w, (ncx, h - depth), (ncx + 0.5, h - depth - min(0.1 * h, 34)), 1.8)
        rgb = dim(rgb, 0.22 * split * (1 - cut))
    if target is not None:  # phase 1: lift the base toward white until the rect has the old average brightness again
        vis = alpha > 0
        for _ in range(4):  # a few rounds, because the lift clips at 255
            now = (np.clip(rgb, 13, 255)[vis] @ LUMA).mean()
            if now >= target:
                break
            rgb = np.clip(lift(rgb, np.full((h, w), (target - now) / (255 - now))), 13, 255)
    return rgb, alpha


def refine_cloth(rgb, rect):
    h, w = rgb.shape[:2]
    rgb = bilateral(rgb, 4, 18.0)
    xs = np.arange(w)[None, :] * np.ones((h, 1))
    ys = np.arange(h)[:, None] * np.ones((1, w))
    phase = (hash2(rect.box[0]) % 100) / 100 * 6.28
    folds = np.sin(xs / 11.0 * 1.0 + phase) * 0.5 + 0.5  # soft vertical folds
    rgb = dim(rgb, 0.07 * folds * (0.4 + 0.6 * smooth(ys / max(h, 1))))
    rgb = lift(rgb, 0.03 * (1 - folds) * (1 - smooth(ys / max(h * 0.6, 1))))
    return rgb


def gold_mask(rgb):
    mx, mn = rgb.max(-1), rgb.min(-1)
    sat = (mx - mn) / np.maximum(mx, 1)
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    hue = np.where(mx == r, ((g - b) / np.maximum(mx - mn, 1)) % 6, 0) * 60
    return (sat > 0.35) & (hue > 20) & (hue < 65) & (mx > 120)


def refine_surface(rgb, rect, face, role):
    """Armour and metal: soft top light, gold specular streak, engraved inset line on big ivory panels."""
    h, w = rgb.shape[:2]
    gold = gold_mask(rgb)
    rgb = bilateral(rgb, 4, 20.0)
    xs = np.arange(w)[None, :] * np.ones((h, 1))
    ys = np.arange(h)[:, None] * np.ones((1, w))
    up = 1 - ys / max(h - 1, 1)
    rgb = rgb * (1 + 0.06 * (up - 0.5) * 2)[..., None]  # at most about +-6 %
    streak_pos = (xs * 0.7 + ys) / max(w * 0.7 + h, 1)
    streak = np.exp(-((streak_pos - 0.35) / 0.07) ** 2)
    rgb = lift(rgb, np.where(gold, 0.20 * streak, 0.0))
    rgb = dim(rgb, np.where(gold, 0.10 * smooth((ys - h * 0.75) / max(h * 0.25, 1)), 0.0))
    if role == "armor" and not gold.mean() > 0.4 and min(h, w) >= 24:
        inset = 11
        edge = np.minimum.reduce([xs, ys, w - 1 - xs, h - 1 - ys])
        line = np.clip(1.2 - np.abs(edge - inset) / 1.3, 0, 1)
        shade = np.clip(1.2 - np.abs(edge - inset - 2.4) / 1.3, 0, 1)
        lum = rgb.mean(-1)
        panel = (lum > 150)[..., None][..., 0]
        rgb = dim(rgb, 0.09 * line * panel)
        rgb = lift(rgb, 0.05 * shade * panel)
    return rgb


def scythe_part(rect):
    """The old scythe blade is 22 segments of three cubes each (body, spine, edge: cube index 32 + 3k, 33 + 3k, 34 + 3k); the rects of those cubes are tall flat strips."""
    for f in rect.faces:
        if f["bone"] == "scythe" and 32 <= f["idx"] <= 97:
            return ("blade", "spine", "edge")[(f["idx"] - 32) % 3]
    return None


def polish_blade(rgb, flip_v):
    """Steel across the blade width: darker toward the gold spine (top of the strip), brighter toward the cutting edge, with a soft specular band."""
    h = rgb.shape[0]
    v = np.arange(h)[:, None] / max(h - 1, 1) * np.ones((1, rgb.shape[1]))
    v = 1 - v if flip_v else v
    rgb = dim(rgb, 0.22 * (1 - smooth(v / 0.65)))
    rgb = lift(rgb, 0.30 * np.exp(-((v - 0.80) / 0.06) ** 2))
    return dim(rgb, 0.10 * np.exp(-((v - 0.94) / 0.03) ** 2))


def polish_gold(rgb, flip_v):
    """A polished highlight streak along the gold, a touch darker at the lower side."""
    h = rgb.shape[0]
    v = np.arange(h)[:, None] / max(h - 1, 1) * np.ones((1, rgb.shape[1]))
    v = 1 - v if flip_v else v
    rgb = lift(rgb, 0.28 * np.exp(-((v - 0.28) / 0.10) ** 2))
    return dim(rgb, 0.12 * smooth((v - 0.7) / 0.3))


def refine(rect, old):
    base = upscale_rect(old, rect.box)
    alpha = base[..., 3].copy()
    rgb = base[..., :3].astype(np.float64)
    face = rect.faces[0]
    role = role_of(face)
    if role.startswith("feather_"):
        rgb, alpha = refine_feather(rgb, alpha, rect, face, role.split("_")[1])
    elif role == "cloth":
        rgb = refine_cloth(rgb, rect)
    elif scythe_part(rect) == "blade":
        rgb = polish_blade(rgb, face["flip_v"])
    elif scythe_part(rect) == "spine" and gold_mask(rgb).mean() > 0.5:
        rgb = polish_gold(rgb, face["flip_v"])
    elif min(rgb.shape[:2]) > 16:
        rgb = refine_surface(rgb, rect, face, role)
    return np.clip(rgb, 13, 255), alpha


# ---------- sheet ----------

def neutralize_violet(rgb):
    """The old charcoal has a faint blue-violet tint (hue about 265, sat about 0.15-0.2). Pull it toward neutral so no violet is left."""
    from qa import hsv
    hue, sat, _ = hsv(rgb)
    violet = (hue >= 235) & (hue <= 330) & (sat > 0.06)
    mean = rgb.mean(-1, keepdims=True)
    return np.where(violet[..., None], rgb * 0.4 + mean * 0.6, rgb)


def dilate(rgb, alpha, owned, passes):
    """Copy neighbouring colour into pixels that no rect owns (gutters) and under alpha 0, for `passes` rings."""
    h, w = alpha.shape
    todo = ~owned | (alpha == 0)
    have = owned & (alpha > 0)
    rgb = rgb.copy()
    alpha = alpha.copy()
    for _ in range(passes):
        acc = np.zeros_like(rgb)
        cnt = np.zeros((h, w))
        aacc = np.zeros((h, w))
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                if dx == 0 and dy == 0:
                    continue
                sh = np.roll(np.roll(have, dy, 0), dx, 1)
                acc += np.roll(np.roll(rgb, dy, 0), dx, 1) * sh[..., None]
                aacc += np.roll(np.roll(alpha, dy, 0), dx, 1) * sh
                cnt += sh
        fill = todo & ~have & (cnt > 0)
        rgb[fill] = acc[fill] / cnt[fill][:, None]
        gut = fill & ~owned  # gutters get the neighbour's alpha, cut-outs keep 0
        alpha[gut] = aacc[gut] / cnt[gut]
        have = have | fill
    return rgb, alpha


def build_phase(phase, with_scythe=None):
    global PHASE
    PHASE = phase
    old = np.array(Image.open(os.path.join(OLD_DIR, f"phase_{phase}.png")).convert("RGBA"))
    rects = load_rects(phase)
    H, W = old.shape[0] * SCALE, old.shape[1] * SCALE
    rgb = np.zeros((H, W, 3))
    alpha = np.zeros((H, W), np.uint8)
    owned = np.zeros((H, W), bool)
    for rect in sorted(rects, key=lambda r: -(r.w * r.h)):  # small rects last so they stay crisp on top
        x0, y0, x1, y1 = rect.box
        c, a = refine(rect, old)
        rgb[y0:y1, x0:x1] = c
        alpha[y0:y1, x0:x1] = a
        owned[y0:y1, x0:x1] = True
    rgb = neutralize_violet(rgb)
    rgb, alpha = dilate(rgb, alpha, owned, 4)
    out = np.dstack([np.clip(rgb, 13, 255).round().astype(np.uint8), alpha])
    return out, owned, rects, old


if __name__ == "__main__":
    os.makedirs("hd_out", exist_ok=True)
    phases = [int(a) for a in sys.argv[1:]] or [1, 2, 3]
    for p in phases:
        sheet, owned, rects, old = build_phase(p)
        Image.fromarray(sheet, "RGBA").save(os.path.join("hd_out", f"phase_{p}.png"))
        print(p, sheet.shape, len(rects))

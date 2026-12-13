"""Checks on a finished sheet against the old one: hue stays near the source, no new violet, no pure black, same average colour per rect."""
import numpy as np


def hsv(rgb):
    rgb = rgb.astype(np.float64) / 255
    mx, mn = rgb.max(-1), rgb.min(-1)
    d = mx - mn
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    safe = np.where(d == 0, 1, d)
    h = np.where(mx == r, ((g - b) / safe) % 6, np.where(mx == g, (b - r) / safe + 2, (r - g) / safe + 4)) * 60
    return np.where(d == 0, 0, h), d / np.maximum(mx, 1e-9), mx


def hue_gap(a, b):
    d = np.abs(a - b) % 360
    return np.minimum(d, 360 - d)


def check(new, old, rects, skip_box=None, tol=14.0, rect_tol=55.0):
    """new: HxWx4 uint8 (8x), old: hxwx4 uint8. Returns a list of problems (empty = fine) and a few numbers."""
    problems = []
    h8, w8 = new.shape[:2]
    owned = np.zeros((h8, w8), bool)
    for r in rects:
        x0, y0, x1, y1 = r.box
        owned[y0:y1, x0:x1] = True
    if skip_box:
        owned[skip_box[1]:skip_box[3], skip_box[0]:skip_box[2]] = False
    op = owned & (new[..., 3] > 0)
    nh, ns, nv = hsv(new[..., :3])
    oh, os_, ov = hsv(old[..., :3])
    big = lambda a: np.repeat(np.repeat(a, 8, 0), 8, 1)
    oh8, os8 = big(oh), big(os_)
    # hue: some source texel in the 3x3 neighbourhood has a similar hue (only where the colour is clearly saturated)
    sat_new = ns > 0.15
    ok = np.zeros((h8, w8), bool)
    far = np.ones((h8, w8), bool)  # no saturated source texel nearby at all
    for dy in (-8, 0, 8):
        for dx in (-8, 0, 8):
            h_ = np.roll(np.roll(oh8, dy, 0), dx, 1)
            s_ = np.roll(np.roll(os8, dy, 0), dx, 1)
            sat = s_ > 0.10
            far &= ~sat
            ok |= sat & (hue_gap(nh, h_) <= tol)
    bad_hue = op & sat_new & ~ok
    if bad_hue.any():
        problems.append(f"{int(bad_hue.sum())} px with a hue that no nearby source texel has (tol {tol} deg)")
    low_sat = op & far & (ns > 0.2)
    if low_sat.any():
        problems.append(f"{int(low_sat.sum())} px more saturated than 0.2 where the source is neutral")
    violet = op & sat_new & (nh >= 260) & (nh <= 320)
    if violet.any():
        problems.append(f"{int(violet.sum())} violet px (hue 260-320)")
    black = op & (nv < 12 / 255)
    if black.any():
        problems.append(f"{int(black.sum())} near-black px")
    # mean colour per rect, 1/8 downscale against the old sheet
    worst, total = 0.0, []
    for r in rects:
        x0, y0, x1, y1 = r.box
        if skip_box and x0 >= skip_box[0] and y1 <= skip_box[3] and y0 >= skip_box[1]:
            continue
        sub = new[y0:y1, x0:x1]
        m = sub[..., 3] > 0
        tx0, ty0, tx1, ty1 = x0 // 8, y0 // 8, -(-x1 // 8), -(-y1 // 8)
        o = old[ty0:ty1, tx0:tx1]
        o8 = np.repeat(np.repeat(o, 8, 0), 8, 1)[y0 - ty0 * 8:y1 - ty0 * 8, x0 - tx0 * 8:x1 - tx0 * 8]
        mm = m & (o8[..., 3] > 0)
        if mm.sum() < 4:
            continue
        diff = abs(sub[..., :3][mm].astype(float).mean(0) - o8[..., :3][mm].astype(float).mean(0)).max()
        total.append(diff)
        if diff > rect_tol:
            problems.append(f"rect {r.box} mean colour differs by {diff:.1f}")
        worst = max(worst, diff)
    return problems, dict(worst_rect=worst, mean_rect=float(np.mean(total)) if total else 0.0)

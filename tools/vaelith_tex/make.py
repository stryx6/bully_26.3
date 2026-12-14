"""Builds the three HD sheets and their glow sheets, checks them and writes them into the mod resources.
Usage: python make.py [phase ...]   (run scythe_geo.py --write first when the scythe shape changed)"""
import os, sys
import numpy as np
from PIL import Image
import hd, qa
from hd import SCALE, TEX_DIR

GLOW_BONES = ("halo_seg", "halo_star", "head", "torso")


def glow_mask(rects, old):
    """Texel mask of what shines: the gold of the halo, the bright eyes and crest on the head, the red chest gem."""
    f = old[..., :3].astype(float) / 255
    mx, mn = f.max(-1), f.min(-1)
    sat = (mx - mn) / np.maximum(mx, 1e-9)
    red = (f[..., 0] >= f[..., 1]) & (f[..., 1] >= f[..., 2]) & (f[..., 1] < 0.5 * f[..., 0])
    mask = np.zeros(mx.shape, bool)
    for r in rects:
        bone = r.faces[0]["bone"]
        x0, y0, x1, y1 = r.box[0] // 8, r.box[1] // 8, max(r.box[2] // 8, r.box[0] // 8 + 1), max(r.box[3] // 8, r.box[1] // 8 + 1)
        sl = (slice(y0, y1), slice(x0, x1))
        if bone.startswith("halo_seg") or bone.startswith("halo_star"):
            mask[sl] |= (mx[sl] > 0.7) & (sat[sl] > 0.35)
        elif bone == "head":
            mask[sl] |= (mx[sl] > 0.9) & (sat[sl] > 0.5)
        elif bone == "torso":
            mask[sl] |= red[sl] & (sat[sl] > 0.6) & (mx[sl] > 0.55)
    return mask & (old[..., 3] > 0)


def box_blur(a, r):
    k = 2 * r + 1
    p = np.pad(a, r, mode="edge")
    c = np.cumsum(np.cumsum(p, 0), 1)
    c = np.pad(c, ((1, 0), (1, 0)))
    h, w = a.shape
    return (c[k:k + h, k:k + w] - c[:h, k:k + w] - c[k:k + h, :w] + c[:h, :w]) / (k * k)


EDGE_GLOW = {1: None, 2: (255, 140, 50), 3: (255, 74, 28)}  # the cutting edge of the scythe: ember in phase 2, red-orange in phase 3


def build(phase):
    sheet, owned, rects, old = hd.build_phase(phase)
    # glow sheet: the sheet colours where the old texel shone, black elsewhere
    m = np.repeat(np.repeat(glow_mask(rects, old), SCALE, 0), SCALE, 1).astype(float)
    m = box_blur(m, 3) * owned
    glow = np.zeros(sheet.shape, np.uint8)
    glow[..., :3] = np.clip(sheet[..., :3] * m[..., None], 0, 255).astype(np.uint8)
    if EDGE_GLOW[phase]:
        for r in rects:
            if hd.scythe_part(r) == "edge":
                x0, y0, x1, y1 = r.box
                glow[y0:y1, x0:x1, :3] = EDGE_GLOW[phase]
    glow[..., 3] = glow[..., :3].max(-1)  # the glow layer blends by alpha: nothing where nothing shines
    return sheet, glow, rects, old


if __name__ == "__main__":
    phases = [int(a) for a in sys.argv[1:]] or [1, 2, 3]
    for p in phases:
        sheet, glow, rects, old = build(p)
        problems, stats = qa.check(sheet, old, rects)
        print(f"phase {p}: {len(problems)} problems, rect colour difference worst {stats['worst_rect']:.1f} mean {stats['mean_rect']:.1f} (of 255)")
        for line in problems[:10]:
            print("   ", line)
        if p == 1:  # the white wings must keep the old average brightness
            lum = lambda a: (a[..., :3].astype(float) @ [0.299, 0.587, 0.114])
            diffs = []
            for r in rects:
                if "_feather_" in r.faces[0]["bone"] and r.faces[0]["face"] in ("n", "s"):
                    x0, y0, x1, y1 = r.box
                    sub = sheet[y0:y1, x0:x1]
                    o = np.repeat(np.repeat(old[y0 // 8:-(-y1 // 8), x0 // 8:-(-x1 // 8)], 8, 0), 8, 1)[y0 - y0 // 8 * 8:y1 - y0 // 8 * 8, x0 - x0 // 8 * 8:x1 - x0 // 8 * 8]
                    vis = (sub[..., 3] > 0) & (o[..., 3] > 0)
                    diffs.append((lum(sub)[vis].mean() - lum(o)[vis].mean()) / lum(o)[vis].mean())
            print(f"   phase 1 feather luma vs old: mean {np.mean(diffs) * 100:+.2f}%, worst {max(diffs, key=abs) * 100:+.2f}%")
            assert abs(np.mean(diffs)) < 0.03 and max(abs(d) for d in diffs) < 0.03, "phase 1 feathers drifted from the old brightness"
        assert not problems, "texture checks failed"
        assert stats["mean_rect"] < 9.0
        Image.fromarray(sheet, "RGBA").save(os.path.join(TEX_DIR, f"vaelith_phase_{p}.png"), optimize=True)
        Image.fromarray(glow, "RGBA").save(os.path.join(TEX_DIR, f"vaelith_phase_{p}_glow.png"), optimize=True)
        for suffix in ("", "_glow"):
            with open(os.path.join(TEX_DIR, f"vaelith_phase_{p}{suffix}.png.mcmeta"), "w", newline="\n") as f:
                f.write('{\n  "texture": {\n    "blur": true\n  }\n}\n')

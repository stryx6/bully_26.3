"""Contact sheets from the texShots screenshots. python contact.py <old_dir> <new_dir> <out_dir>
 contact_p<N>.png      new shots of one phase (every camera)
 compare_p<N>.png      old (left) against new (right) for the same cameras"""
import glob, os, re, sys
from PIL import Image, ImageDraw

OLD, NEW, OUT = sys.argv[1:4]
os.makedirs(OUT, exist_ok=True)
NAMES = ["front", "q34", "side", "back", "face", "scythe", "scythe_head", "scythe_back", "blade_a", "blade_b", "wing", "far"]
COMPARE = ["scythe", "scythe2", "scythe_head", "scythe_back", "wing", "far"]
W = 640


def load(folder):
    return {re.sub(r"^\d+_", "", os.path.basename(f))[:-4]: f for f in sorted(glob.glob(os.path.join(folder, "*.png")))}


def thumb(path, label, w=W):
    im = Image.open(path).convert("RGB")
    im = im.resize((w, round(im.height * w / im.width)), Image.LANCZOS)
    ImageDraw.Draw(im).text((6, 4), label, fill=(255, 255, 0))
    return im


old, new = load(OLD), load(NEW)
for ph in (1, 2, 3):
    ims = [thumb(new[f"tx_p{ph}_{n}"], n) for n in NAMES]
    h = ims[0].height
    sheet = Image.new("RGB", (W * 4, h * 3), (20, 20, 20))
    for i, im in enumerate(ims):
        sheet.paste(im, ((i % 4) * W, (i // 4) * h))
    sheet.save(os.path.join(OUT, f"contact_p{ph}.png"))
    rows = []
    for n in COMPARE:
        a, b = thumb(old[f"tx_p{ph}_{n}"], "old " + n, 800), thumb(new[f"tx_p{ph}_{n}"], "new " + n, 800)
        row = Image.new("RGB", (1600, a.height))
        row.paste(a, (0, 0)); row.paste(b, (800, 0))
        rows.append(row)
    for part in range(0, len(rows), 3):
        grp = rows[part:part + 3]
        sheet = Image.new("RGB", (1600, sum(r.height for r in grp)))
        y = 0
        for r in grp:
            sheet.paste(r, (0, y)); y += r.height
        sheet.save(os.path.join(OUT, f"compare_p{ph}_{part // 3 + 1}.png"))

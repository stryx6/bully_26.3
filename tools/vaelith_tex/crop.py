"""Side-by-side crop: old sheet nearest x8 (left) against the new sheet (right). python crop.py <sheet.png> <phase> x0 y0 x1 y1 <out.png>  (texel coordinates of the 256x384 grid)"""
import sys
import numpy as np
from PIL import Image

sheet, phase, x0, y0, x1, y1, out = sys.argv[1], sys.argv[2], *map(int, sys.argv[3:7]), sys.argv[7]
old = Image.open(f"old_256/phase_{phase}.png").convert("RGBA").crop((x0, y0, x1, y1))
old = old.resize((old.width * 8, old.height * 8), Image.NEAREST)
new = Image.open(sheet).convert("RGBA").crop((x0 * 8, y0 * 8, x1 * 8, y1 * 8))
canvas = Image.new("RGBA", (old.width * 2 + 8, old.height), (70, 90, 110, 255))
for i, im in enumerate((old, new)):
    bg = Image.new("RGBA", im.size, (70, 90, 110, 255))
    bg.alpha_composite(im)
    canvas.paste(bg, (i * (old.width + 8), 0))
import os
z = int(os.environ.get("Z", "1"))
canvas = canvas.convert("RGB")
canvas.resize((canvas.width * z, canvas.height * z), Image.NEAREST if z > 1 else Image.LANCZOS).save(out)

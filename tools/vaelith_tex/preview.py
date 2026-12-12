"""Side silhouette of the scythe cubes (x right, y down, scythe pixels) to judge the shape before a game run."""
import math, sys
from PIL import Image, ImageDraw
from scythe_geo import build
cubes, pts, total = build()
Z = 14
img = Image.new("RGB", (60 * Z, 56 * Z), (40, 44, 52))
d = ImageDraw.Draw(img)
def tr(x, y): return ((x + 32) * Z, (y + 30) * Z)
cols = {"blade": (225, 225, 215), "edge": (255, 240, 170), "spine": (212, 160, 58), "wing": (212, 160, 58), "grip": (150, 30, 40)}
for c in cubes:
    w, h, _ = c.size
    rz = c.rot[2]
    cs, sn = math.cos(rz), math.sin(rz)
    corners = [(-w / 2, -h / 2), (w / 2, -h / 2), (w / 2, h / 2), (-w / 2, h / 2)]
    poly = [tr(c.center[0] + x * cs - y * sn, c.center[1] + x * sn + y * cs) for x, y in corners]
    col = next((v for k, v in cols.items() if c.name.startswith(k)), (190, 150, 60))
    if c.name.startswith("emblem") or c.name.startswith("gem"):
        continue
    d.polygon(poly, fill=col, outline=(20, 20, 20))
d.ellipse([tr(-1.5, -1.5)[0], tr(-1.5, -1.5)[1], tr(1.5, 1.5)[0], tr(1.5, 1.5)[1]], outline=(120, 200, 255))
img.save(sys.argv[1])

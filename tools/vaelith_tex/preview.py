"""Side silhouette of the scythe in scythe pixels (x right, y down): old cubes in grey, new cubes in colour on top. python preview.py out.png"""
import json, math, os, sys
from PIL import Image, ImageDraw
from scythe_geo import build, HERE

cubes, pts, total = build()
old = json.load(open(os.path.join(HERE, "old_scythe.json")))
Z = 14
img = Image.new("RGB", (60 * Z, 56 * Z), (30, 34, 42))
d = ImageDraw.Draw(img)


def tr(x, y):
    return ((x + 32) * Z, (y + 30) * Z)


def poly(center, w, h, rz):
    cs, sn = math.cos(rz), math.sin(rz)
    return [tr(center[0] + x * cs - y * sn, center[1] + x * sn + y * cs) for x, y in ((-w / 2, -h / 2), (w / 2, -h / 2), (w / 2, h / 2), (-w / 2, h / 2))]


for c in old:  # old: x and y of the box are around the origin, so the pose is the centre
    b, p = c["box"], c["pose"]
    d.polygon(poly(p, b[3], b[4], p[5]), outline=(150, 150, 150), fill=(70, 70, 76))
cols = {"blade": (225, 225, 215), "edge": (255, 240, 170), "spine": (212, 160, 58), "grip": (120, 80, 50)}
for c in cubes:
    if c.name.startswith(("emblem", "gem", "pommel_gem")):
        continue
    col = next((v for k, v in cols.items() if c.name.startswith(k)), (190, 150, 60))
    d.polygon(poly(c.center, c.size[0], c.size[1], c.rot[2]), outline=(20, 20, 20), fill=col)
d.text((10, 10), "grey: old scythe (feature/vaelith-anim), colour: new", fill=(255, 255, 0))
img.save(sys.argv[1])

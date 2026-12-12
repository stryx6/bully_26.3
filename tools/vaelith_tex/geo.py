"""Reads a Vaelith geo file and lists every unique UV rect (in 2048x3072 sheet pixels) with the faces that use it."""
import json, math, os

SCALE = 8  # sheet px per geo texel: 2048 / 256
GEO_DIR = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "bully", "geckolib", "models")
FACES = {"north": "n", "south": "s", "east": "e", "west": "w", "up": "u", "down": "d"}


class Rect:
    def __init__(self, box):
        self.box = box  # x0, y0, x1, y1 in sheet px
        self.faces = []  # one dict per cube face that uses this rect

    @property
    def w(self):
        return self.box[2] - self.box[0]

    @property
    def h(self):
        return self.box[3] - self.box[1]


def load_rects(phase):
    path = os.path.join(GEO_DIR, f"vaelith_phase_{phase}.geo.json")
    geo = json.load(open(path))["minecraft:geometry"][0]
    rects = {}
    for bone in geo["bones"]:
        for idx, cube in enumerate(bone.get("cubes", [])):
            size = cube["size"]
            root_top = bone["pivot"][1] >= cube["origin"][1] + size[1] / 2
            for name, f in cube["uv"].items():
                u, v = f["uv"]
                w, h = f["uv_size"]
                x0, x1 = sorted((u * SCALE, (u + w) * SCALE))
                y0, y1 = sorted((v * SCALE, (v + h) * SCALE))
                box = (math.floor(x0 + 1e-6), math.floor(y0 + 1e-6), math.ceil(x1 - 1e-6), math.ceil(y1 - 1e-6))
                rect = rects.setdefault(box, Rect(box))
                rect.faces.append(dict(bone=bone["name"], idx=idx, face=FACES[name], size=size, flip_u=w < 0, flip_v=h < 0, root_top=root_top))
    return list(rects.values())


if __name__ == "__main__":
    for p in (1, 2, 3):
        r = load_rects(p)
        print(p, len(r), "rects; max x", max(x.box[2] for x in r), "max y", max(x.box[3] for x in r))

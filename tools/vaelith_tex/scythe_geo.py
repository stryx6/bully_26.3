"""Geometry of the new Fallen Seraph scythe: cubes in scythe pixels (x right, y down, z toward the camera in the rest pose), their UVs in the free band
of the 256x384 sheet, and the rewrite of VaelithModelData.java.
Usage: python scythe_geo.py            (print the numbers)
       python scythe_geo.py --write    (rewrite the scythe lines in VaelithModelData.java and the keep-out outline in the test)"""
import json, math, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
MODEL_DATA = os.path.join(ROOT, "src", "client", "java", "net", "kraftattacke", "bully", "client", "VaelithModelData.java")
KEEPOUT_TEST = os.path.join(ROOT, "src", "test", "java", "net", "kraftattacke", "bully", "client", "VaelithHeadKeepOutTest.java")

# Texture regions in texels of the 256x384 grid. Rows 96..255 of the old sheet are empty.
REGIONS = {
    "blade": (0, 100, 48, 6),     # u along the blade (1 texel per model pixel), v from the spine (0) to the cutting edge (6)
    "edge": (0, 107, 48, 1),
    "spine": (0, 109, 48, 2),
    "blade_b": (0, 112, 48, 6),   # the other face of the blade (runes mirrored so they read right from both sides)
    "side": (50, 100, 2, 2),      # thin faces of the blade body
    "rod": (60, 100, 4, 40),      # shaft, v along the shaft from the collar to the pommel
    "grip": (66, 100, 4, 16),
    "gold": (72, 100, 8, 8),
    "gem": (82, 100, 4, 4),
    "emblem": (88, 100, 6, 6),
}

SHAFT_W = 1.6
FACE_ORDER = "duwnes"  # the order of the 24 numbers in the UV strings (VaelithModel.FACE_ORDER)
OVERLAP = 0.5  # each segment reaches this much into its neighbours, no seams

# The blade follows the old scythe: its body cubes scythe_r32, r35 ... r95 (old_scythe.json, read from feature/vaelith-anim) give the centre line and the width.
_old = json.load(open(os.path.join(HERE, "old_scythe.json")))
_body = [_old[i] for i in range(32, 96, 3)]
TIP = (-26.273, -14.743)  # the old scythe_tip locator
PATH = [(3.9, -21.65)] + [(c["pose"][0], c["pose"][1]) for c in _body] + [TIP]
WIDTHS = [4.5] + [c["box"][4] for c in _body] + [0.2]  # blade width at each path point
SEGMENTS = len(PATH) - 1
SPINE_W = 1.0
SHAFT = (-18.5, 12.0)  # y range the rod texture is mapped over


def blade_path():
    total = sum(math.dist(a, b) for a, b in zip(PATH, PATH[1:]))
    return PATH, total


class Cube:
    def __init__(self, name, size, center, rot=(0, 0, 0), faces=None, z=0.0):
        self.name, self.size, self.center, self.rot, self.faces, self.z = name, size, center, rot, faces or {}, z


def full(region):
    return {f: (region, 0, 0, 1, 1) for f in FACE_ORDER}


def rod(y0, y1):
    """Vertical piece; its UV slice follows the y range so the runes and bands line up along the whole shaft."""
    f0, f1 = (y0 - SHAFT[0]) / (SHAFT[1] - SHAFT[0]), (y1 - SHAFT[0]) / (SHAFT[1] - SHAFT[0])
    return {f: ("rod", 0, f0, 1, f1) for f in "wnes"} | {"u": ("gold", 0, 0, 1, 0.25), "d": ("gold", 0, 0, 1, 0.25)}


def build():
    cubes = []
    pts, total = blade_path()
    # the cutting edge is the concave side (toward the centre of curvature)
    cross = (pts[2][0] - pts[0][0]) * (pts[-1][1] - pts[0][1]) - (pts[2][1] - pts[0][1]) * (pts[-1][0] - pts[0][0])
    sign = -1 if cross > 0 else 1
    s_run = 0.0
    for i in range(SEGMENTS):
        p0, p1 = pts[i], pts[i + 1]
        length = math.dist(p0, p1)
        dx, dy = (p1[0] - p0[0]) / length, (p1[1] - p0[1]) / length
        inner = (-dy * sign, dx * sign)  # unit normal toward the cutting edge
        theta = math.atan2(dy, dx)
        if (-math.sin(theta)) * inner[0] + math.cos(theta) * inner[1] < 0:
            theta += math.pi  # local y points to the cutting edge, so v=0 is the spine side
        w = 0.9 * (WIDTHS[i] + WIDTHS[i + 1]) / 2
        c = ((p0[0] + p1[0]) / 2, (p0[1] + p1[1]) / 2)
        run = length + OVERLAP
        u0, u1 = (s_run - OVERLAP / 2) / 48, (s_run + length + OVERLAP / 2) / 48
        side = ("side", 0, 0, 1, 1)
        cubes.append(Cube(f"blade{i}", (run, w, 0.8), c, (0, 0, theta), {
            "n": ("blade", u0, 0, u1, 1), "s": ("blade_b", u0, 0, u1, 1), "u": side, "d": side, "w": side, "e": side}))
        ew = 0.55
        ec = (c[0] + inner[0] * (w / 2 - ew / 2 + 0.05), c[1] + inner[1] * (w / 2 - ew / 2 + 0.05))
        cubes.append(Cube(f"edge{i}", (run, ew, 0.5), ec, (0, 0, theta), {f: ("edge", u0, 0, u1, 1) for f in FACE_ORDER}))
        sw = SPINE_W if i < SEGMENTS - 3 else SPINE_W * 0.5
        sc = (c[0] - inner[0] * (w / 2 + sw / 2 - 0.1), c[1] - inner[1] * (w / 2 + sw / 2 - 0.1))
        cubes.append(Cube(f"spine{i}", (run, sw, 0.95), sc, (0, 0, theta), {f: ("spine", u0, 0, u1, 1) for f in FACE_ORDER}))
        s_run += length
    # compact socket over the blade root: neck leaning into it, collar, sun emblem disc and gem on both faces, small crossguard
    cubes.append(Cube("neck", (1.6, 3.4, 1.6), (0.9, -19.7), (0, 0, 0.35), faces=full("gold")))
    cubes.append(Cube("collar", (3.0, 3.4, 1.7), (2.2, -22.3), (0, 0, -0.1), faces=full("gold")))
    cubes.append(Cube("guard", (0.9, 0.9, 4.6), (0, -18.3), faces=full("gold")))
    for sgn, nm in ((1, "f"), (-1, "b")):
        cubes.append(Cube(f"guard_end_{nm}", (1.2, 1.5, 0.7), (0, -18.3), z=sgn * 2.5, faces=full("gold")))
        cubes.append(Cube(f"emblem_{nm}", (2.7, 2.7, 0.3), (2.2, -22.3), (0, 0, -0.1), z=sgn * 1.05, faces=full("emblem")))
        cubes.append(Cube(f"gem_{nm}", (1.2, 1.3, 0.3), (2.2, -22.3), (0, 0, -0.1), z=sgn * 1.35, faces=full("gem")))
    # shaft: upper shaft, short wrapped grip with a gold ring at each end, lower shaft, gold pommel with a small gem
    cubes.append(Cube("shaft_top", (SHAFT_W, 14.5, SHAFT_W), (0, -11.25), faces=rod(-18.5, -4.0)))
    cubes.append(Cube("ring_top", (2.3, 1.0, 2.3), (0, -3.5), faces=full("gold")))
    cubes.append(Cube("grip", (2.0, 7.0, 2.0), (0, 0.5), faces=full("grip")))
    cubes.append(Cube("ring_bottom", (2.3, 1.0, 2.3), (0, 4.5), faces=full("gold")))
    cubes.append(Cube("shaft_low", (SHAFT_W, 7.0, SHAFT_W), (0, 8.5), faces=rod(5.0, 12.0)))
    cubes.append(Cube("pommel_ring", (2.6, 1.0, 2.6), (0, 12.5), faces=full("gold")))
    cubes.append(Cube("pommel", (3.0, 3.0, 3.0), (0, 14.5), faces=full("gold")))
    cubes.append(Cube("pommel_cap", (1.6, 0.9, 1.6), (0, 16.45), faces=full("gold")))
    for sgn, nm in ((1, "f"), (-1, "b")):
        cubes.append(Cube(f"pommel_gem_{nm}", (1.1, 1.1, 0.3), (0, 14.5), z=sgn * 1.65, faces=full("gem")))
    return cubes, pts, total


def fmt(v):
    s = f"{round(v, 5):.5f}".rstrip("0").rstrip(".")
    return ("0" if s in ("-0", "") else s) + "F"


def java_line(parent, i, c):
    w, h, d = c.size
    box = ", ".join(fmt(v) for v in (-w / 2, -h / 2, -d / 2, w, h, d))
    pose = ", ".join(fmt(v) for v in (c.center[0], c.center[1], c.z, *c.rot))
    return f'\t\t{parent}.addOrReplaceChild("scythe_r{i}", CubeListBuilder.create().addBox({box}), PartPose.offsetAndRotation({pose}));'


def uv_string(c):
    out = []
    for f in FACE_ORDER:
        region, fu0, fv0, fu1, fv1 = c.faces[f]
        x, y, w, h = REGIONS[region]
        u0, u1 = x + fu0 * w, x + fu1 * w
        v0, v1 = y + fv0 * h, y + fv1 * h
        out += [u0, v0, u1, v1]
    return " ".join(f"{v:.3f}".rstrip("0").rstrip(".") for v in out)


def rewrite_model_data(cubes, pts):
    tip = pts[-1]
    src = open(MODEL_DATA, encoding="utf-8").read()
    lines = src.split("\n")
    cube_re = re.compile(r'^\t\t(\w+)\.addOrReplaceChild\("scythe_r\d+"')
    uv_re = re.compile(r'^\t\tm\.put\("scythe_r\d+"')
    out, parent, put_cubes, put_uv = [], None, False, False
    for line in lines:
        m = cube_re.match(line)
        if m:
            if not put_cubes:
                parent = m.group(1)
                out += [java_line(parent, i, c) for i, c in enumerate(cubes)]
                put_cubes = True
            continue
        if uv_re.match(line):
            if not put_uv:
                out += [f'\t\tm.put("scythe_r{i}", "{uv_string(c)}");' for i, c in enumerate(cubes)]
                put_uv = True
            continue
        # next phase method: start over so each phase gets its own block
        if line.startswith("\tprivate static LayerDefinition phase") or line.startswith("\tprivate static Map<String, String> uvs"):
            put_cubes, put_uv = False, False
        out.append(line)
    text = "\n".join(out)
    text = re.sub(r"static final float\[\] SCYTHE_TIP = \{[^}]*\};", f"static final float[] SCYTHE_TIP = {{{fmt(tip[0])}, {fmt(tip[1])}, 0F}};", text)
    open(MODEL_DATA, "w", encoding="utf-8", newline="\n").write(text)
    test = open(KEEPOUT_TEST, encoding="utf-8").read()
    outline = ", ".join("{" + fmt(x) + ", " + fmt(y) + "}" for x, y in keepout_points(pts))
    test = re.sub(r"private static final float\[\]\[\] BLADE = \{.*?\};", "private static final float[][] BLADE = {" + outline + "};", test, flags=re.S)
    open(KEEPOUT_TEST, "w", encoding="utf-8", newline="\n").write(test)


def keepout_points(pts):
    """Centre line of the blade every second segment, like the old check used."""
    return [(round(p[0], 1), round(p[1], 1)) for i, p in enumerate(pts) if i % 2 == 0 or i == len(pts) - 1]


if __name__ == "__main__":
    cubes, pts, total = build()
    print(len(cubes), "cubes; blade arc length", round(total, 2), "tip", pts[-1])
    print("keep-out outline", keepout_points(pts))
    if "--write" in sys.argv:
        rewrite_model_data(cubes, pts)
        print("rewritten", MODEL_DATA)

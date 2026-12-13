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
    "wing": (96, 100, 12, 3),
}

SHAFT_W = 1.6
FACE_ORDER = "duwnes"  # the order of the 24 numbers in the UV strings (VaelithModel.FACE_ORDER)


def bezier(p, t):
    mt = 1 - t
    return tuple(mt ** 3 * p[0][i] + 3 * mt * mt * t * p[1][i] + 3 * mt * t * t * p[2][i] + t ** 3 * p[3][i] for i in range(2))


# centre line of the blade: root at the collar, tip hooking down like the old one (old tip -26.3, -14.7)
CURVE = [(1.0, -22.8), (-8.0, -28.2), (-22.0, -26.0), (-28.8, -12.6)]
SEGMENTS = 26
OVERLAP = 0.5  # each segment reaches this much into its neighbours, no seams
BLADE_W0 = 4.6  # width at the root


def width_at(t):
    return 0.3 + (BLADE_W0 - 0.3) * (1 - t) ** 1.05


def blade_path():
    """Points, arc length s and unit tangent along the centre line, SEGMENTS+1 of them, evenly spaced in arc length."""
    dense = [bezier(CURVE, i / 2000) for i in range(2001)]
    cum = [0.0]
    for a, b in zip(dense, dense[1:]):
        cum.append(cum[-1] + math.dist(a, b))
    total = cum[-1]
    pts = []
    for k in range(SEGMENTS + 1):
        want = total * k / SEGMENTS
        i = next(j for j, c in enumerate(cum) if c >= want)
        pts.append(dense[i])
    return pts, total


class Cube:
    def __init__(self, name, size, center, rot=(0, 0, 0), faces=None, z=0.0):
        self.name, self.size, self.center, self.rot, self.faces, self.z = name, size, center, rot, faces or {}, z


def full(region):
    return {f: (region, 0, 0, 1, 1) for f in FACE_ORDER}


def rod(y0, y1, region="rod", total=(-19.0, 15.0), w=SHAFT_W):
    """Vertical piece; its UV slice follows the y range so the runes and bands line up along the whole shaft."""
    f0, f1 = (y0 - total[0]) / (total[1] - total[0]), (y1 - total[0]) / (total[1] - total[0])
    return {f: (region, 0, f0, 1, f1) for f in "wnes"} | {"u": ("gold", 0, 0, 1, 0.25), "d": ("gold", 0, 0, 1, 0.25)}


def build():
    cubes = []
    pts, total = blade_path()
    # which side of the curve is the cutting edge: the concave one (the centre of curvature)
    mid = pts[SEGMENTS // 2]
    a, b = pts[SEGMENTS // 2 - 1], pts[SEGMENTS // 2 + 1]
    d = (b[0] - a[0], b[1] - a[1])
    cross = d[0] * (pts[-1][1] - pts[0][1]) - d[1] * (pts[-1][0] - pts[0][0])
    sign = -1 if cross > 0 else 1  # toward the concave side
    s_run = 0.0
    for i in range(SEGMENTS):
        p0, p1 = pts[i], pts[i + 1]
        t_mid = (i + 0.5) / SEGMENTS
        length = math.dist(p0, p1)
        dx, dy = (p1[0] - p0[0]) / length, (p1[1] - p0[1]) / length
        inner = (-dy * sign, dx * sign)  # unit normal toward the cutting edge
        # local y of the cube must point to the cutting edge, so v=0 is the spine side
        theta = math.atan2(dy, dx)
        if (-math.sin(theta)) * inner[0] + math.cos(theta) * inner[1] < 0:
            theta += math.pi
        w = width_at(t_mid)
        c = ((p0[0] + p1[0]) / 2, (p0[1] + p1[1]) / 2)
        thick = 0.9  # the overlap shows the same strip on both cubes, so equal depth does not flicker
        run = length + OVERLAP
        u0, u1 = (s_run - OVERLAP / 2) / 48, (s_run + length + OVERLAP / 2) / 48
        side = ("side", 0, 0, 1, 1)
        cubes.append(Cube(f"blade{i}", (run, w, thick), c, (0, 0, theta), {
            "n": ("blade", u0, 0, u1, 1), "s": ("blade_b", u0, 0, u1, 1), "u": side, "d": side, "w": side, "e": side}))
        ew = 1.0
        ec = (c[0] + inner[0] * (w / 2 - ew / 2 + 0.08), c[1] + inner[1] * (w / 2 - ew / 2 + 0.08))
        cubes.append(Cube(f"edge{i}", (run, ew, 0.55), ec, (0, 0, theta), {f: ("edge", u0, 0, u1, 1) for f in FACE_ORDER}))
        sw = 2.0 if t_mid < 0.85 else 2.0 - (t_mid - 0.85) / 0.15 * 1.4  # the gold back of the blade, unbroken to the tip
        sc = (c[0] - inner[0] * (w / 2 + sw / 2 - 0.2), c[1] - inner[1] * (w / 2 + sw / 2 - 0.2))
        cubes.append(Cube(f"spine{i}", (run, sw, 1.2), sc, (0, 0, theta), {f: ("spine", u0, 0, u1, 1) for f in FACE_ORDER}))
        s_run += length
    # collar: cap, body, base ring, crossguard bar, emblem discs and gems on both faces
    cubes.append(Cube("collar_cap", (2.2, 2.3, 2.2), (0, -26.35), faces=full("gold")))
    cubes.append(Cube("collar", (3.6, 5.2, 3.0), (0, -22.6), faces=full("gold")))
    cubes.append(Cube("collar_ring", (4.4, 1.0, 3.8), (0, -19.5), faces=full("gold")))
    cubes.append(Cube("guard", (1.0, 1.0, 7.4), (0, -18.5), faces=full("gold")))
    for sgn, nm in ((1, "f"), (-1, "b")):
        cubes.append(Cube(f"guard_end_{nm}", (1.7, 2.0, 0.8), (0, -18.5), z=sgn * 3.9, faces=full("gold")))
        cubes.append(Cube(f"emblem_{nm}", (3.2, 3.2, 0.35), (0, -22.6), z=sgn * 1.675, faces=full("emblem")))
        cubes.append(Cube(f"gem_{nm}", (1.5, 1.7, 0.4), (0, -22.6), z=sgn * 2.05, faces=full("gem")))
    # one closed wing swept back from the socket: layered feather plates that overlap, each with a narrower tip piece
    base = (1.8, -23.0)
    for k, (ang, ln) in enumerate(((60, 6.4), (45, 7.6), (30, 8.0), (15, 7.2))):
        r = math.radians(ang)
        ux, uy = math.cos(r), -math.sin(r)
        main, tip = ln * 0.7, ln * 0.3
        z = (k - 1.5) * 0.3
        cubes.append(Cube(f"wing{k}a", (main, 2.7, 0.5), (base[0] + ux * main / 2, base[1] + uy * main / 2), (0, 0, -r), faces=full("wing"), z=z))
        cubes.append(Cube(f"wing{k}b", (tip, 1.3, 0.5), (base[0] + ux * (main + tip / 2), base[1] + uy * (main + tip / 2)), (0, 0, -r), faces=full("wing"), z=z))
    # shaft: upper shaft, short wrapped grip with a gold ring at each end, lower shaft, gold pommel cap with a small gem
    cubes.append(Cube("shaft_top", (SHAFT_W, 14.0, SHAFT_W), (0, -11.0), faces=rod(-18.0, -4.0)))
    cubes.append(Cube("ring_top", (2.3, 1.0, 2.3), (0, -3.5), faces=full("gold")))
    cubes.append(Cube("grip", (2.0, 7.0, 2.0), (0, 0.5), faces=full("grip")))
    cubes.append(Cube("ring_bottom", (2.3, 1.0, 2.3), (0, 4.5), faces=full("gold")))
    cubes.append(Cube("shaft_low", (SHAFT_W, 10.0, SHAFT_W), (0, 10.0), faces=rod(5.0, 15.0)))
    cubes.append(Cube("pommel_ring", (2.6, 1.0, 2.6), (0, 15.5), faces=full("gold")))
    cubes.append(Cube("pommel", (3.0, 3.0, 3.0), (0, 17.5), faces=full("gold")))
    cubes.append(Cube("pommel_cap", (1.6, 0.9, 1.6), (0, 19.45), faces=full("gold")))
    for sgn, nm in ((1, "f"), (-1, "b")):
        cubes.append(Cube(f"pommel_gem_{nm}", (1.1, 1.1, 0.3), (0, 17.5), z=sgn * 1.65, faces=full("gem")))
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
    """Spine edge of the blade (the part that sticks out most), for the head keep-out test."""
    return [(round(p[0], 1), round(p[1] - width_at(i / SEGMENTS) / 2 - 2.2, 1)) for i, p in enumerate(pts) if i % 2 == 0 or i == SEGMENTS]


if __name__ == "__main__":
    cubes, pts, total = build()
    print(len(cubes), "cubes; blade arc length", round(total, 2), "tip", pts[-1])
    print("keep-out outline", keepout_points(pts))
    if "--write" in sys.argv:
        rewrite_model_data(cubes, pts)
        print("rewritten", MODEL_DATA)

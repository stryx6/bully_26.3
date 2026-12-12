"""Contact sheets from the texShots screenshots: one per phase (4 angles + face, wing, far) -> OUT dir."""
import glob, os, re, sys
import numpy as np
from PIL import Image, ImageDraw

SRC = sys.argv[1]
OUT = sys.argv[2]
os.makedirs(OUT, exist_ok=True)
files = {re.sub(r"^\d+_", "", os.path.basename(f))[:-4]: f for f in sorted(glob.glob(os.path.join(SRC, "*.png")))}
W = 640


def shimmer(ph):
    """Mean difference between two frames taken 5 cm apart, only inside the boss body (silhouette edges against the sky eroded away)."""
    a, b = [np.array(Image.open(files[f"tx_p{ph}_{n}"]).convert("RGB"), float)[380:466, 680:920] for n in ("far", "far2")]
    sky = a[2, 2]
    def body(img):
        m = np.abs(img - sky).sum(-1) > 45
        for _ in range(1):  # erode 1 px (feathers are only a few px wide)
            m = m & np.roll(m, 1, 0) & np.roll(m, -1, 0) & np.roll(m, 1, 1) & np.roll(m, -1, 1)
        return m
    m = body(a) & body(b)
    return np.abs(a - b).mean(-1)[m].mean(), int(m.sum())

for ph in (1, 2, 3):
    names = ["front", "q34", "side", "back", "face", "wing", "mid", "far"]
    ims = []
    for n in names:
        im = Image.open(files[f"tx_p{ph}_{n}"]).convert("RGB")
        h = round(im.height * W / im.width)
        ims.append(im.resize((W, h), Image.LANCZOS))
    h = ims[0].height
    sheet = Image.new("RGB", (W * 4, h * 2), (20, 20, 20))
    far, far2 = [np.array(Image.open(files[f"tx_p{ph}_{n}"]).convert("L"), float) for n in ("far", "far2")]
    print(f"phase {ph} shimmer (interior of the boss at 20 blocks, mean |far - far2|): {shimmer(ph)[0]:.2f} over {shimmer(ph)[1]} px")
    for i, im in enumerate(ims):
        sheet.paste(im, ((i % 4) * W, (i // 4) * h))
        ImageDraw.Draw(sheet).text(((i % 4) * W + 6, (i // 4) * h + 4), names[i], fill=(255, 255, 0))
    sheet.save(os.path.join(OUT, f"contact_p{ph}.png"))
    # full-size originals of face and far for detail checks
    for n in ("face", "far", "front", "far2"):
        Image.open(files[f"tx_p{ph}_{n}"]).save(os.path.join(OUT, f"p{ph}_{n}.png"))

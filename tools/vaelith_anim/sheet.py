"""python sheet.py out.png clip angle t0 t1 [step]: contact sheet of build/shots frames of one clip, cropped around the boss."""
import os
import sys
from PIL import Image, ImageDraw

out, clip, angle, t0, t1 = sys.argv[1], sys.argv[2], sys.argv[3], int(sys.argv[4]), int(sys.argv[5])
step = int(sys.argv[6]) if len(sys.argv) > 6 else 2
shots = os.path.join(os.path.dirname(__file__), '..', '..', 'build', 'shots')
box = (247, 60, 607, 380)
ticks = list(range(t0, t1 + 1, step))
cols = 6
rows = (len(ticks) + cols - 1) // cols
w, h = box[2] - box[0], box[3] - box[1]
sheet = Image.new('RGB', (cols * w // 2, rows * h // 2))
for i, t in enumerate(ticks):
    im = Image.open(os.path.join(shots, f'clip_{clip}_a{angle}_{t:03d}.png')).crop(box).resize((w // 2, h // 2))
    ImageDraw.Draw(im).text((4, 2), str(t), fill=(255, 255, 0))
    sheet.paste(im, ((i % cols) * w // 2, (i // cols) * h // 2))
sheet.save(out)

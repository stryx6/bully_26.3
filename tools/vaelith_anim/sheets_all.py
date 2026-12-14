"""python sheets_all.py outdir: one contact sheet per clip shot by shoot.sh (reads the same argument list from build/shoot_args.txt)."""
import os
import sys
from PIL import Image, ImageDraw

root = os.path.join(os.path.dirname(__file__), '..', '..')
out = sys.argv[1]
os.makedirs(out, exist_ok=True)
box = (247, 60, 607, 380)
w, h = box[2] - box[0], box[3] - box[1]
for arg in open(os.path.join(root, 'build', 'shoot_args.txt')).read().split():
    name, ticks, _, _, _, angle = arg.split(',')[:6]
    ticks = int(ticks)
    step = max(1, -(-ticks // 12))
    shown = list(range(0, ticks, step))
    cols = 6
    sheet = Image.new('RGB', (cols * w // 2, ((len(shown) + cols - 1) // cols) * h // 2))
    for i, t in enumerate(shown):
        path = os.path.join(root, 'build', 'shots', f'clip_{name}_a{angle}_{t:03d}.png')
        if not os.path.exists(path):
            continue
        im = Image.open(path).crop(box).resize((w // 2, h // 2))
        ImageDraw.Draw(im).text((4, 2), f'{name} {t}', fill=(255, 255, 0))
        sheet.paste(im, ((i % cols) * w // 2, (i // cols) * h // 2))
    sheet.save(os.path.join(out, f'sheet_{name}.png'))
print('sheets done')

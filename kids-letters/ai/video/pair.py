"""The two-shot, built from the two 4K heroes so both kids look exactly like their solo shots.

1. SAM (built into transformers) cuts each kid out of the hero image, from a box around the body.
2. A background plate of the same courtyard is generated without people and softened (depth of field).
3. The kids are placed side by side on the plate with soft contact shadows.

compose(noam_rgb, tamar_rgb) puts any version of the hero images (for example with a different
mouth shape) into the same layout, so the talking animation can reuse it frame by frame.

Usage: python3 pair.py   -> out/pair/{noam,tamar}_mask.png, plate.png, layout.json, preview.png"""
import os
import sys
import json

import numpy as np
import torch
from PIL import Image, ImageFilter, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
AI = os.path.dirname(HERE)
FINAL = os.path.join(AI, 'out', 'final')
OUT = os.path.join(HERE, 'out', 'pair')
W4, H4 = 2160, 3840

# body boxes in the 2160x3840 user portraits (sources.py), and the layout on the plate:
# center x, feet y, body height (px). Tamar on the left and Noam on the right, as in the user's picture.
HEROES = {'noam': 'user_noam_4k.png', 'tamar': 'user_tamar_4k.png'}
BOXES = {'tamar': (653, 72, 1764, 3746), 'noam': (444, 121, 1783, 3827)}
LAYOUT = {'tamar': dict(cx=690, feet=3600, height=2500), 'noam': dict(cx=1480, feet=3620, height=2380)}
PLATE_PROMPT = ('empty sunny Jerusalem stone courtyard, blue wooden door, pink bougainvillea, potted plants, '
                'stone paved ground, golden hour, no people')


@torch.inference_mode()
def sam_mask(img, box):
    from transformers import SamModel, SamProcessor
    proc = SamProcessor.from_pretrained('facebook/sam-vit-large')
    model = SamModel.from_pretrained('facebook/sam-vit-large')
    small = img.resize((1080, 1920), Image.LANCZOS)
    k = 1080 / img.width
    inputs = proc(small, input_boxes=[[[c * k for c in box]]], return_tensors='pt')
    out = model(**inputs, multimask_output=True)
    masks = proc.image_processor.post_process_masks(out.pred_masks, inputs['original_sizes'],
                                                    inputs['reshaped_input_sizes'])[0][0]
    best = int(out.iou_scores[0, 0].argmax())
    m = Image.fromarray((masks[best].numpy() * 255).astype(np.uint8)).resize(img.size, Image.LANCZOS)
    # soften the edge a little (hair) and keep it inside the box
    return m.filter(ImageFilter.GaussianBlur(2.5))


def make_plate():
    from generate import Generator
    from upscale import upscale4, to_4k, release
    from characters import STYLE, NEGATIVE
    gen = Generator()
    img, _ = gen(f'{STYLE}, {PLATE_PROMPT}', NEGATIVE + ', person, child, people', 101)
    big = to_4k(upscale4(img))
    release()
    # background sits far behind the kids: soften it like a long lens
    return big.filter(ImageFilter.GaussianBlur(6))


def layout_of(who, mask):
    """Scale/position so the kid's body (mask bbox) lands on the plate per LAYOUT."""
    bb = np.argwhere(np.array(mask) > 128)
    (y0, x0), (y1, x1) = bb.min(0), bb.max(0)
    L = LAYOUT[who]
    s = L['height'] / (y1 - y0)
    ox = L['cx'] - (x0 + x1) / 2 * s
    oy = L['feet'] - y1 * s
    return dict(scale=float(s), dx=float(ox), dy=float(oy), bbox=[int(x0), int(y0), int(x1), int(y1)])


def shadow(plate, lay, mask):
    x0, y0, x1, y1 = lay['bbox']
    s = lay['scale']
    cx = (x0 + x1) / 2 * s + lay['dx']
    fy = y1 * s + lay['dy']
    w = (x1 - x0) * s * 0.55
    sh = Image.new('L', plate.size, 0)
    ImageDraw.Draw(sh).ellipse((cx - w, fy - w * 0.12, cx + w, fy + w * 0.12), fill=150)
    sh = sh.filter(ImageFilter.GaussianBlur(w * 0.18))
    dark = Image.new('RGB', plate.size, (40, 25, 15))
    return Image.composite(dark, plate, sh)


def compose(plate, heroes, masks, lays):
    """heroes/masks: dict who -> PIL 4K image / L mask; returns the 2160x3840 two-shot."""
    out = plate.copy()
    for who in ('noam', 'tamar'):          # overlap order: Noam behind, Tamar in front
        lay = lays[who]
        s = lay['scale']
        size = (round(W4 * s), round(H4 * s))
        im = heroes[who].resize(size, Image.LANCZOS)
        m = masks[who].resize(size, Image.LANCZOS)
        out.paste(im, (round(lay['dx']), round(lay['dy'])), m)
    return out


def load():
    plate = Image.open(os.path.join(OUT, 'plate_shadowed.png')).convert('RGB')
    masks = {w: Image.open(os.path.join(OUT, f'{w}_mask.png')).convert('L') for w in BOXES}
    lays = json.load(open(os.path.join(OUT, 'layout.json')))
    return plate, masks, lays


def main():
    sys.path.insert(0, AI)
    os.makedirs(OUT, exist_ok=True)
    torch.set_num_threads(os.cpu_count() or 4)
    heroes = {w: Image.open(os.path.join(FINAL, HEROES[w])).convert('RGB') for w in BOXES}
    masks, lays = {}, {}
    for w in BOXES:
        masks[w] = sam_mask(heroes[w], BOXES[w])
        masks[w].save(os.path.join(OUT, f'{w}_mask.png'))
        lays[w] = layout_of(w, masks[w])
    plate_path = os.path.join(OUT, 'plate.png')
    plate = Image.open(plate_path).convert('RGB') if os.path.exists(plate_path) else make_plate()
    plate.save(plate_path)
    for w in ('tamar', 'noam'):
        plate = shadow(plate, lays[w], masks[w])
    plate.save(os.path.join(OUT, 'plate_shadowed.png'))
    json.dump(lays, open(os.path.join(OUT, 'layout.json'), 'w'), indent=1)
    comp = compose(plate, heroes, masks, lays)
    comp.save(os.path.join(OUT, 'preview.png'))
    print('pair preview written', lays)


if __name__ == '__main__':
    main()

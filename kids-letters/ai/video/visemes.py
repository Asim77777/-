"""Mouth shapes (visemes) and a blink for each kid, painted onto the sharp 4K hero image.

Only a soft ellipse around the mouth (or the eyes) is repainted, with the same model, style and
seed as the character; everything else stays the original pixels, so face, hair and clothes are
identical in every frame. The talking animation later cross-fades between these shapes.

Usage: python3 visemes.py [noam|tamar ...]  -> out/visemes/<who>_<shape>.png (1024 face crops) + faces.json"""
import os
import sys
import json
import time

import numpy as np
import torch
from PIL import Image, ImageDraw, ImageFilter
from diffusers import StableDiffusionXLInpaintPipeline

HERE = os.path.dirname(os.path.abspath(__file__))
AI = os.path.dirname(HERE)
sys.path.insert(0, AI)
from generate import Generator  # noqa: E402
from characters import STYLE, NEGATIVE  # noqa: E402

OUT = os.path.join(HERE, 'out', 'visemes')

# Face crops (1024 px squares in the 4K hero images) and feature positions inside the crop,
# read off the hero images.
FACES = {
    # the user's own picture of the two kids (source/user_characters.png), taken to 4K by sources.py
    'noam': dict(image='user_noam_4k.png', crop=(595, 208), mouth=(519, 638), mouth_w=165,
                 eyes=[(381, 425), (643, 425)], eye_w=100,
                 who='close-up face of a cheerful 4 year old boy with curly brown hair'),
    'tamar': dict(image='user_tamar_4k.png', crop=(710, 188), mouth=(515, 645), mouth_w=165,
                  eyes=[(394, 422), (629, 422)], eye_w=100,
                  who='close-up face of a cheerful 5 year old girl with light brown skin and curly pigtails'),
}
# shape -> (prompt, strength, extra negative). The blink and the round O need full strength and an
# explicit negative, otherwise the model just repaints open eyes or another open smile.
SHAPES = {
    'rest': ('mouth closed, lips gently together, soft smile', 0.85, ''),
    'small': ('mouth slightly open while talking, lips parted', 0.85, ''),
    'A': ('mouth wide open saying ah, happy, top teeth and tongue visible', 0.85, ''),
    'E': ('big smile with mouth open saying ee, teeth showing', 0.85, ''),
    'O': ('pursed rounded lips, small round o shaped mouth, saying ooh, no teeth', 1.0, 'teeth, smile, wide mouth'),
}
BLINK = ('eyes closed, eyelids shut, sleeping peacefully, eyelashes resting on the cheeks', 1.0,
         'open eyes, iris, pupils, eyeballs')


def ellipse_mask(size, centers, rx, ry, blur):
    m = Image.new('L', (size, size), 0)
    d = ImageDraw.Draw(m)
    for cx, cy in centers:
        d.ellipse((cx - rx, cy - ry, cx + rx, cy + ry), fill=255)
    return m, m.filter(ImageFilter.GaussianBlur(blur))


def masks_for(f):
    mx, my = f['mouth']
    w = f['mouth_w']
    # the jaw drops when the mouth opens, so the mouth area reaches further down than up
    mouth_hard, mouth_soft = ellipse_mask(1024, [(mx, my + w * 0.22)], w * 0.95, w * 0.78, w * 0.12)
    ew = f['eye_w']
    eye_hard, eye_soft = ellipse_mask(1024, f['eyes'], ew * 0.95, ew * 0.62, ew * 0.12)
    return (mouth_hard, mouth_soft), (eye_hard, eye_soft)


@torch.inference_mode()
def inpaint(pipe, gen, crop, mask, prompt, seed, strength, neg=''):
    vae = gen.pipe.vae
    extra = {}
    lat = pipe(prompt=prompt, negative_prompt=NEGATIVE + (', ' + neg if neg else ''), image=crop, mask_image=mask, width=1024, height=1024,
               strength=strength, num_inference_steps=8, guidance_scale=2.0,
               generator=torch.Generator('cpu').manual_seed(seed), output_type='latent', **extra).images
    vae.to(torch.float32)  # the inpaint pipeline may cast the VAE to bf16 while encoding
    dec = vae.decode(lat.float() / vae.config.scaling_factor).sample
    return pipe.image_processor.postprocess(dec, output_type='pil')[0]


def main():
    args = sys.argv[1:]
    only = None
    if '--only' in args:
        i = args.index('--only')
        only = set(args[i + 1].split(','))
        del args[i:i + 2]
    who_list = args or list(FACES)
    os.makedirs(OUT, exist_ok=True)
    torch.set_num_threads(os.cpu_count() or 4)
    gen = Generator()
    pipe = StableDiffusionXLInpaintPipeline(**gen.pipe.components)  # shares the loaded modules
    pipe.set_progress_bar_config(disable=True)
    meta = {}
    for who in who_list:
        f = FACES[who]
        x0, y0 = f['crop']
        hero = Image.open(os.path.join(AI, 'out', 'final', f['image'])).convert('RGB')
        crop = hero.crop((x0, y0, x0 + 1024, y0 + 1024))
        crop.save(os.path.join(OUT, f'{who}_base.png'))
        (m_hard, m_soft), (e_hard, e_soft) = masks_for(f)
        m_soft.save(os.path.join(OUT, f'{who}_mouth_mask.png'))
        e_soft.save(os.path.join(OUT, f'{who}_eyes_mask.png'))
        jobs = [(k, f"{STYLE}, {f['who']}, {v[0]}", m_hard, m_soft, v[1], v[2]) for k, v in SHAPES.items()]
        jobs.append(('blink', f"{STYLE}, {f['who']}, {BLINK[0]}", e_hard, e_soft, BLINK[1], BLINK[2]))
        if only:
            jobs = [j for j in jobs if j[0] in only]
        for name, prompt, hard, soft, strength, neg in jobs:
            t = time.time()
            out = inpaint(pipe, gen, crop, hard, prompt, 77, strength, neg)
            # keep the original everywhere except the feathered mask
            final = Image.composite(out, crop, soft)
            final.save(os.path.join(OUT, f'{who}_{name}.png'))
            print(f'{who}_{name} in {time.time() - t:.0f}s', flush=True)
        meta[who] = {k: v for k, v in f.items()}
        meta[who]['shapes'] = list(SHAPES) + ['blink']
    path = os.path.join(OUT, 'faces.json')
    old = json.load(open(path)) if os.path.exists(path) else {}
    old.update(meta)
    json.dump(old, open(path, 'w'), indent=1)


if __name__ == '__main__':
    main()

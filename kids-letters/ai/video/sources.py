"""Take the user's side-by-side character image (source/user_characters.png: Tamar left, Noam right,
white divider at columns 662-668) and make one 2160x3840 portrait per kid with the 4K detail pass.

Usage: python3 sources.py  -> out/final/user_{tamar,noam}_base.png and user_{tamar,noam}_4k.png"""
import os
import sys
import time

import torch
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
AI = os.path.dirname(HERE)
sys.path.insert(0, AI)
from generate import Generator  # noqa: E402
from refine import make_4k  # noqa: E402

SRC = os.path.join(AI, 'source', 'user_characters.png')
FINAL = os.path.join(AI, 'out', 'final')
HALVES = {'tamar': (0, 0, 662, 1182), 'noam': (669, 0, 1330, 1182)}


def main():
    torch.set_num_threads(os.cpu_count() or 4)
    img = Image.open(SRC).convert('RGB')
    gen = None
    for who, box in HALVES.items():
        out = os.path.join(FINAL, f'user_{who}_4k.png')
        if os.path.exists(out):
            continue
        half = img.crop(box)
        half.save(os.path.join(FINAL, f'user_{who}_base.png'))
        gen = gen or Generator()
        t = time.time()
        big = make_4k(gen, half, strength=0.25)   # a little lighter than before: keep the user's image as is
        big.save(out)
        print(f'{out} {big.size} in {time.time() - t:.0f}s', flush=True)


if __name__ == '__main__':
    main()

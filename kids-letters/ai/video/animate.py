"""Talking shots from the sharp 4K stills: audio-driven mouth shapes, blinks and a slow camera.

Faces, hair and clothes are the original 4K pixels in every frame; only the mouth (and the eyes
during a blink) swap between pre-painted shapes from visemes.py. The camera crop pushes in slowly
with a gentle hand-held sway and renders straight from 4K to 1080x1920.

Usage: python3 animate.py [noam] [tamar] [pair]   -> out/talk_<shot>.mp4"""
import os
import sys
import json
import math
import wave
import subprocess

import cv2
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
AI = os.path.dirname(HERE)
O = os.path.join(HERE, 'out')
V = os.path.join(O, 'visemes')
FPS, OW, OH = 24, 1080, 1920

# shot -> frames (same lengths as v1 so audio cues and subtitles keep their timing),
# voice line, delay of the voice inside the shot (s), blink times (s), camera rects (x0, y0, width) start -> end
SHOTS = {
    'noam': dict(frames=81, voice='noam', cue=0.45, blinks=[2.75], kids=['noam'],
                 cam=((257, 0, 1700), (532, 20, 1150))),
    'tamar': dict(frames=73, voice='tamar', cue=0.55, blinks=[0.25, 2.3], kids=['tamar'],
                  cam=((372, 0, 1700), (647, 0, 1150))),
    'pair': dict(frames=97, voice='both', cue=0.6, blinks=[3.25], kids=['noam', 'tamar'],
                 cam=None),  # set from the pair layout
}
VOWEL_SHAPE = {'a': 'A', 'e': 'E', 'i': 'E', 'o': 'O', 'u': 'O'}


# ---------------------------------------------------------------- lip-sync driver
def envelope(path, n_frames, offset):
    """Loudness per video frame (0..1) of a voice line placed `offset` seconds into the shot."""
    with wave.open(path) as w:
        sr = w.getframerate()
        a = np.frombuffer(w.readframes(w.getnframes()), np.int16).astype(np.float32) / 32768
    hop = sr / FPS
    env = np.zeros(n_frames, np.float32)
    for f in range(n_frames):
        t0 = int((f / FPS - offset) * sr + hop * 0.25)  # look slightly ahead: mouths lead the sound
        seg = a[max(0, t0):max(0, t0 + int(hop))]
        env[f] = math.sqrt(float((seg ** 2).mean())) if len(seg) else 0.0
    peak = np.percentile(env[env > 0], 95) if (env > 0).any() else 1.0
    return np.clip(env / max(peak, 1e-6), 0, 1)


def mouth_track(env, phonemes):
    """One mouth shape per frame: rest when quiet, else the shape of the vowel being spoken."""
    vowels = [c for c in phonemes if c in VOWEL_SHAPE]
    voiced = np.where(env > 0.14)[0]
    shapes = ['rest'] * len(env)
    if len(voiced) and vowels:
        span = voiced[-1] - voiced[0] + 1
        for f in voiced:
            v = vowels[min(len(vowels) - 1, int((f - voiced[0]) / span * len(vowels)))]
            shapes[f] = VOWEL_SHAPE[v] if env[f] > 0.45 else 'small'
    # drop single-frame flickers
    for f in range(1, len(shapes) - 1):
        if shapes[f - 1] == shapes[f + 1] != shapes[f]:
            shapes[f] = shapes[f - 1]
    return shapes


def blink_track(n, times):
    w = np.zeros(n, np.float32)
    for t in times:
        f = int(t * FPS)
        for k, v in zip(range(f - 1, f + 3), (0.5, 1.0, 1.0, 0.5)):
            if 0 <= k < n:
                w[k] = max(w[k], v)
    return w


# ---------------------------------------------------------------- face layers
class Kid:
    def __init__(self, who):
        meta = json.load(open(os.path.join(V, 'faces.json')))[who]
        self.x0, self.y0 = meta['crop']
        load = lambda n: np.asarray(Image.open(os.path.join(V, f'{who}_{n}.png')).convert('RGB'), np.float32)
        self.shapes = {k: load(k) for k in ('rest', 'small', 'A', 'E', 'O', 'blink')}
        self.base = load('base')
        mm = lambda n: np.asarray(Image.open(os.path.join(V, f'{who}_{n}_mask.png')).convert('L'), np.float32)[..., None] / 255
        self.mouth_mask, self.eye_mask = mm('mouth'), mm('eyes')

    def face(self, shape, prev_shape, blink):
        """1024 face crop for this frame (float32)."""
        mouth = self.shapes[shape]
        if prev_shape and prev_shape != shape:      # one-frame cross-fade on every change
            mouth = 0.5 * mouth + 0.5 * self.shapes[prev_shape]
        img = self.base * (1 - self.mouth_mask) + mouth * self.mouth_mask
        if blink > 0:
            em = self.eye_mask * blink
            img = img * (1 - em) + self.shapes['blink'] * em
        return img


# ---------------------------------------------------------------- camera
def camera_matrix(rect0, rect1, u, t):
    """Affine mapping output pixels -> source pixels for a push-in from rect0 to rect1 (u: 0..1)."""
    e = u * u * (3 - 2 * u)                                    # ease in/out
    x0, y0, w0 = (a + (b - a) * e for a, b in zip(rect0, rect1))
    s = w0 / OW                                                # source px per output px
    ang = math.radians(0.35 * math.sin(2 * math.pi * 0.23 * t))          # gentle hand-held sway
    dx = 5 * math.sin(2 * math.pi * 0.17 * t + 1.0) * s
    dy = 4 * math.sin(2 * math.pi * 0.21 * t + 2.0) * s
    cx, cy = x0 + w0 / 2 + dx, y0 + w0 * 16 / 9 / 2 + dy
    c, si = math.cos(ang) * s, math.sin(ang) * s
    # out (u, v) centered -> src
    return np.array([[c, -si, cx - c * OW / 2 + si * OH / 2],
                     [si, c, cy - si * OW / 2 - c * OH / 2]], np.float32)


def render_shot(name):
    shot = SHOTS[name]
    n = shot['frames']
    voices = json.load(open(os.path.join(O, 'voices.json')))['lines']
    phon_key = 'both_noam' if shot['voice'] == 'both' else shot['voice']
    env = envelope(os.path.join(O, f"voice_{shot['voice']}.wav"), n, shot['cue'])
    shapes = mouth_track(env, voices[phon_key]['phonemes'])
    blinks = blink_track(n, shot['blinks'])
    kids = {w: Kid(w) for w in shot['kids']}

    if name == 'pair':
        sys.path.insert(0, HERE)
        from pair import load
        plate, masks, lays = load()
        from pair import HEROES
        heroes = {w: Image.open(os.path.join(AI, 'out', 'final', HEROES[w])).convert('RGB') for w in kids}
        from pair import compose
        base = np.asarray(compose(plate, heroes, masks, lays), np.float32)
        # camera: both faces in the upper part of the frame
        faces_y = [(kids[w].y0 + 430) * lays[w]['scale'] + lays[w]['dy'] for w in kids]   # eye level
        fy = float(np.mean(faces_y))

        def rect(width, eye_frac):
            h = width * 16 / 9
            top = min(max(fy - eye_frac * h, 0), 3840 - h)     # stay inside the plate
            return ((2160 - width) / 2, top, width)
        shot['cam'] = (rect(1850, 0.32), rect(1400, 0.3))
    else:
        hero = json.load(open(os.path.join(V, 'faces.json')))[shot['kids'][0]]['image']
        base = np.asarray(Image.open(os.path.join(AI, 'out', 'final', hero)).convert('RGB'), np.float32)
        lays = None

    path = os.path.join(O, f'talk_{name}.mp4')
    ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{OW}x{OH}',
                           '-r', str(FPS), '-i', '-', '-c:v', 'libx264', '-crf', '12', '-preset', 'slow',
                           '-pix_fmt', 'yuv420p', path], stdin=subprocess.PIPE)
    prev = None
    for f in range(n):
        frame = base.copy()
        for w, kid in kids.items():
            face = kid.face(shapes[f], prev, float(blinks[f]))
            if lays is None:
                frame[kid.y0:kid.y0 + 1024, kid.x0:kid.x0 + 1024] = face
            else:   # place the face crop into the two-shot with the kid's scale; only the mouth/eye area changes
                L = lays[w]
                s = L['scale']
                size = round(1024 * s)
                fx, fy = round(kid.x0 * s + L['dx']), round(kid.y0 * s + L['dy'])
                small = cv2.resize(face, (size, size), interpolation=cv2.INTER_AREA)
                region = np.maximum(kid.mouth_mask, kid.eye_mask * float(blinks[f] > 0))
                m = cv2.resize(region, (size, size), interpolation=cv2.INTER_AREA)[..., None]
                sub = frame[fy:fy + size, fx:fx + size]
                frame[fy:fy + size, fx:fx + size] = sub * (1 - m) + small * m
        prev = shapes[f]
        M = camera_matrix(shot['cam'][0], shot['cam'][1], f / max(1, n - 1), f / FPS)
        src = cv2.GaussianBlur(frame, (0, 0), 0.6)          # anti-alias before the ~0.6x downscale
        out = cv2.warpAffine(src, M, (OW, OH), flags=cv2.INTER_CUBIC | cv2.WARP_INVERSE_MAP,
                             borderMode=cv2.BORDER_REFLECT)
        ff.stdin.write(np.clip(out, 0, 255).astype(np.uint8).tobytes())
    ff.stdin.close()
    ff.wait()
    used = sorted(set(shapes))
    print(f'{path}: {n} frames, mouth shapes used {used}, talking frames {sum(s != "rest" for s in shapes)}', flush=True)


if __name__ == '__main__':
    for name in sys.argv[1:] or list(SHOTS):
        render_shot(name)

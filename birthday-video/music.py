"""Synthesized 30s birthday score: emotional piano intro -> Happy Birthday (public domain) waltz."""
import numpy as np, wave, sys

SR = 44100
DUR = 30.0
N = int(SR * DUR)
L = np.zeros(N + SR * 4)
R = np.zeros(N + SR * 4)
rng = np.random.default_rng(7)


def mf(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def add(start, sig, pan=0.0, gain=1.0):
    i = int(start * SR)
    n = min(len(sig), len(L) - i)
    if n <= 0:
        return
    l = np.cos((pan + 1) * np.pi / 4)
    r = np.sin((pan + 1) * np.pi / 4)
    L[i:i + n] += sig[:n] * l * gain
    R[i:i + n] += sig[:n] * r * gain


def piano(m, vel=0.5, ring=2.5):
    f = mf(m)
    t = np.arange(int(ring * SR)) / SR
    decay = 1.2 + f / 500
    s = np.zeros_like(t)
    for k, a in enumerate([1, 0.45, 0.22, 0.12, 0.06, 0.03], start=1):
        fk = f * k * (1 + 0.0004 * k * k)
        s += a * np.sin(2 * np.pi * fk * t) * np.exp(-t * decay * (1 + 0.35 * k))
    att = np.minimum(t / 0.004, 1)
    tail = np.minimum((ring - t) / 0.3, 1)
    return s * att * tail * vel * 0.35


def musicbox(m, vel=0.4, ring=2.0):
    f = mf(m)
    t = np.arange(int(ring * SR)) / SR
    s = (np.sin(2 * np.pi * f * t) * np.exp(-t * 2.2)
         + 0.35 * np.sin(2 * np.pi * f * 2 * t) * np.exp(-t * 4)
         + 0.18 * np.sin(2 * np.pi * f * 4.17 * t) * np.exp(-t * 7))
    att = np.minimum(t / 0.002, 1)
    tail = np.minimum((ring - t) / 0.2, 1)
    return s * att * tail * vel * 0.3


def pad(ms, dur, vel=0.2, a=1.2, r=1.4):
    n = int((dur + r) * SR)
    t = np.arange(n) / SR
    s = np.zeros(n)
    for m in ms:
        f = mf(m)
        for det in (0.996, 1.0, 1.004):
            vib = 1 + 0.002 * np.sin(2 * np.pi * 5 * t + rng.random() * 6)
            ph = np.cumsum(2 * np.pi * f * det * vib / SR)
            s += np.sin(ph) + 0.25 * np.sin(2 * ph) + 0.1 * np.sin(3 * ph)
    env = np.minimum(t / a, 1) * np.clip((dur + r - t) / r, 0, 1)
    return s * env * vel * 0.05 / max(1, len(ms) / 3)


def bass(m, vel=0.5, ring=3.0):
    f = mf(m)
    t = np.arange(int(ring * SR)) / SR
    s = (np.sin(2 * np.pi * f * t) + 0.3 * np.sin(4 * np.pi * f * t)) * np.exp(-t * 0.9)
    return s * np.minimum(t / 0.01, 1) * np.minimum((ring - t) / 0.3, 1) * vel * 0.4


# ---------------- Section A: intro shimmer (0 - 3.2) ----------------
add(0.0, pad([60, 64, 67, 74], 3.4, vel=0.22, a=1.5), 0)
for st, m in [(0.4, 79), (1.2, 84), (2.0, 76), (2.8, 83)]:
    add(st, musicbox(m, 0.35), pan=rng.uniform(-0.5, 0.5))

# ---------------- Section B: emotional piano (3.2 - 19.2) ----------------
chords = [  # (start, bass root, chord root, minor?)
    (3.2, 36, 48, False),   # C
    (6.4, 35, 43, False),   # G/B
    (9.6, 33, 45, True),    # Am
    (12.8, 29, 41, False),  # F
    (16.0, 31, 43, False),  # G
]
for ci, (st, broot, r, minor) in enumerate(chords):
    third = 3 if minor else 4
    patt = [r, r + 7, r + 12, r + 12 + third, r + 19, r + 12 + third, r + 12, r + 7]
    vel = 0.32 + 0.05 * ci
    for k, m in enumerate(patt):
        add(st + 0.4 * k, piano(m, vel * (1.0 if k % 2 == 0 else 0.8)), pan=-0.25 + 0.06 * k)
    add(st, bass(broot, 0.45 + 0.04 * ci), 0)
    if ci >= 2:
        add(st, pad([r + 12, r + 12 + third, r + 19], 3.2, vel=0.12 + 0.05 * (ci - 2)), 0.2)

melody = [
    (6.4, 74, 1.2), (7.6, 71, 0.4), (8.0, 74, 0.8), (8.8, 79, 0.8),
    (9.6, 76, 1.6), (11.2, 72, 0.8), (12.0, 76, 0.8),
    (12.8, 77, 1.2), (14.0, 76, 0.4), (14.4, 72, 0.8), (15.2, 69, 0.8),
    (16.0, 71, 0.8), (16.8, 74, 0.8), (17.6, 79, 1.6),
]
for st, m, d in melody:
    add(st, piano(m + 12 - 12, 0.55, ring=d + 1.8), pan=0.15)
    add(st, musicbox(m + 12, 0.12), pan=0.4)

# ---------------- Section C: Happy Birthday waltz (19.2 - 30) ----------------
q = 0.4
hb = [(67, .75), (67, .25), (69, 1), (67, 1), (72, 1), (71, 2), (67, .75), (67, .25),
      (69, 1), (67, 1), (74, 1), (72, 2), (67, .75), (67, .25), (79, 1), (76, 1), (72, 1),
      (71, 1), (69, 1), (77, .75), (77, .25), (76, 1), (72, 1), (74, 1), (72, 3)]
t = 19.2
for i, (m, d) in enumerate(hb):
    last = i == len(hb) - 1
    add(t, musicbox(m + 12, 0.55, ring=3.0 if last else 2.0), pan=0.1)
    add(t, piano(m, 0.5, ring=(d * q + 2.5) if last else d * q + 1.2), pan=-0.05)
    t += d * q

bar0 = 19.6
bars = [  # (bass, chord tones)
    (36, [55, 60, 64]),   # C
    (31, [53, 59, 62]),   # G7
    (31, [53, 59, 62]),   # G7
    (36, [55, 60, 64]),   # C
    (36, [58, 60, 64]),   # C7
    (29, [57, 60, 65]),   # F
    (31, [55, 60, 64]),   # C/G -> G7 handled below
    (36, [55, 60, 64]),   # C
]
for b, (bs, ch) in enumerate(bars):
    st = bar0 + 1.2 * b
    add(st, bass(bs, 0.5), 0)
    beats = [1, 2] if b < 7 else []
    for k in beats:
        tones = ch if not (b == 6 and k == 2) else [53, 59, 62]
        for m in tones:
            add(st + q * k, piano(m, 0.22, ring=0.9), pan=-0.3)
    add(st, pad([m + 12 for m in ch], 1.25, vel=0.16, a=0.3, r=0.6), 0.25)

# final big chord + sparkle glissando
add(28.0, pad([48, 55, 60, 64, 67, 72], 2.2, vel=0.3, a=0.2, r=1.0), 0)
for k, m in enumerate([72, 76, 79, 84, 88, 91, 96]):
    add(23.6 + 0.06 * k, musicbox(m, 0.3), pan=-0.6 + 0.2 * k)
for k, m in enumerate([84, 88, 91, 96, 100]):
    add(28.0 + 0.07 * k, musicbox(m, 0.25), pan=0.6 - 0.25 * k)

# ---------------- Reverb + master ----------------
L = L[:N]; R = R[:N]
irn = int(2.4 * SR)
tt = np.arange(irn) / SR
def ir():
    x = rng.standard_normal(irn) * np.exp(-tt / 0.55)
    x[: int(0.015 * SR)] = 0
    return x / np.sqrt(np.sum(x ** 2))
def conv(x, h):
    n = len(x) + len(h)
    nf = 1 << (n - 1).bit_length()
    return np.fft.irfft(np.fft.rfft(x, nf) * np.fft.rfft(h, nf), nf)[: len(x)]
Lw = conv(L, ir()); Rw = conv(R, ir())
L = L + 0.32 * Lw
R = R + 0.32 * Rw
mix = np.stack([L, R], 1)
mix = np.tanh(mix / np.max(np.abs(mix)) * 1.15)
mix /= np.max(np.abs(mix))
mix *= 0.89
tm = np.arange(N) / SR
fade = np.minimum(tm / 0.3, 1) * np.clip((DUR - tm) / 0.9, 0, 1)
mix *= fade[:, None]
pcm = (mix * 32767).astype(np.int16)
with wave.open(sys.argv[1], "wb") as w:
    w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR)
    w.writeframes(pcm.tobytes())
print("ok", pcm.shape)

# Check that rendered frames only use colours on the segments between palette swatches.
import sys, numpy as np
from PIL import Image
P = np.array([[0x21,0x3A,0x58],[0x0C,0x64,0x78],[0x15,0x91,0x9B],[0x09,0xD1,0xC7],[0x46,0xDF,0xB1],[0x80,0xEE,0x98]], float)
segs = [(P[i], P[j]) for i in range(6) for j in range(i+1, 6)]
worst = []
for f in sys.argv[1:]:
    a = np.asarray(Image.open(f).convert('RGB').resize((480, 270)), float).reshape(-1, 3)
    d = np.full(len(a), 1e9)
    for p, q in segs:
        v = q - p; u = np.clip(((a - p) @ v) / (v @ v), 0, 1); d = np.minimum(d, np.linalg.norm(a - (p + u[:, None] * v), axis=1))
    worst.append((f.split('/')[-1], round(float(np.percentile(d, 99)), 1), round(float((d > 20).mean() * 100), 2)))
for w in worst: print(w)
print('max p99 distance', max(w[1] for w in worst))

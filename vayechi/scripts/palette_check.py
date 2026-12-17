# Check that rendered frames only use colours on the segments between palette swatches.
import sys, numpy as np
from PIL import Image
import os, json
PAL = (os.environ['PALETTE'].split(',') if os.environ.get('PALETTE') else None) or (json.load(open('data/project.json')).get('palette') if os.path.exists('data/project.json') else None) or ['#213A58','#0C6478','#15919B','#09D1C7','#46DFB1','#80EE98']
P = np.array([[int(h[i:i+2],16) for i in (1,3,5)] for h in PAL], float)
segs = [(P[i], P[j]) for i in range(len(P)) for j in range(i+1, len(P))]
worst = []
for f in sys.argv[1:]:
    a = np.asarray(Image.open(f).convert('RGB').resize((480, 270)), float).reshape(-1, 3)
    d = np.full(len(a), 1e9)
    for p, q in segs:
        v = q - p; u = np.clip(((a - p) @ v) / (v @ v), 0, 1); d = np.minimum(d, np.linalg.norm(a - (p + u[:, None] * v), axis=1))
    worst.append((f.split('/')[-1], round(float(np.percentile(d, 99)), 1), round(float((d > 20).mean() * 100), 2)))
for w in worst: print(w)
print('max p99 distance', max(w[1] for w in worst))

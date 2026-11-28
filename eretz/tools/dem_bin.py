#!/usr/bin/env python3
"""Emit the elevation grid as a raw Int16 little-endian binary.

A 16-bit greyscale PNG survives the network but not the browser: canvas
getImageData returns 8 bits per channel, which would quantise a 2,849 m
range into 11 m steps and band the mesh visibly. A raw Int16 array decodes
exactly with one fetch and no image pipeline.
"""
import base64
import gzip
import json
import os
import struct
import sys

src, out_dir = sys.argv[1], sys.argv[2]
os.makedirs(out_dir, exist_ok=True)

d = json.load(open(src, encoding="utf-8"))
grid = d["elevations"]
H, W = len(grid), len(grid[0])

# Mark open sea rather than flattening it into land. Without a mask the
# Mediterranean renders as a flat slab in the ramp's 0 m colour - coastal
# sand - and reads as a grey card floating beside the country.
SEA = -32768          # sentinel: draw at height 0, colour as water
SEA_FLOOR_CUT = -440
sea = 0
mask = [[False] * W for _ in range(H)]
for j in range(H):
    for i in range(W):
        if grid[j][i] < SEA_FLOOR_CUT:
            grid[j][i] = 0
            mask[j][i] = True
            sea += 1

# Downsample by simple box average to the target width, keeping aspect.
OW = 180
OH = int(round(OW * H / W))
sx, sy = W / OW, H / OH
rows = []
for j in range(OH):
    y0, y1 = int(j * sy), max(int((j + 1) * sy), int(j * sy) + 1)
    row = []
    for i in range(OW):
        x0, x1 = int(i * sx), max(int((i + 1) * sx), int(i * sx) + 1)
        n = s = wet = 0
        for yy in range(y0, min(y1, H)):
            for xx in range(x0, min(x1, W)):
                s += grid[yy][xx]
                wet += 1 if mask[yy][xx] else 0
                n += 1
        # A cell is sea only if it is mostly sea, so the coastline stays land.
        row.append(SEA if n and wet / n > 0.6 else (s / n if n else 0))
    rows.append(row)

land = [v for r in rows for v in r if v != SEA]
lo, hi = min(land), max(land)
wet_cells = sum(1 for r in rows for v in r if v == SEA)

buf = bytearray()
for r in rows:
    for v in r:
        n = SEA if v == SEA else max(-32767, min(32767, int(round(v))))
        buf += struct.pack("<h", n)

man = {
    "data": base64.b64encode(bytes(buf)).decode("ascii"),
    "dataEncoding": "base64 of Int16 little-endian, row-major",
    "seaSentinel": SEA,
    "format": "Int16 little-endian, row-major, metres above sea level",
    "width": OW,
    "height": OH,
    "count": OW * OH,
    "min": round(lo, 1),
    "max": round(hi, 1),
    "bbox": d["bbox"],
    "seaClampedBelow": SEA_FLOOR_CUT,
    "source": d["source"],
    "sourceUrl": d["url"],
    "sourceZoom": d["zoom"],
    "resolutionNote": "zoom 9 is about 76 m/px at this latitude; sharp summits "
                      "average down, so this describes shape, not point elevation",
}
mp = os.path.join(out_dir, "relief.json")
json.dump(man, open(mp, "w", encoding="utf-8"), ensure_ascii=False)

print(f"clamped {sea} source cells below {SEA_FLOOR_CUT} m ({sea/(W*H)*100:.1f}%)")
print(f"grid {OW} x {OH} = {OW*OH} values; {wet_cells} marked sea "
      f"({wet_cells/(OW*OH)*100:.1f}%), land {lo:.0f} .. {hi:.0f} m")
print(f"{mp}  {os.path.getsize(mp)/1024:.0f} KB")
print(f"gzipped over the wire: "
      f"{len(gzip.compress(open(mp,'rb').read(), 9))/1024:.0f} KB")

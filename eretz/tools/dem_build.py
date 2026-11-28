#!/usr/bin/env python3
"""Fetch AWS Terrain Tiles (terrarium) over Israel, decode to a heightmap,
verify against published elevations, and write a compact asset for the web.

Terrarium encoding: elevation_m = (R * 256 + G + B / 256) - 32768
Data: SRTM / NED / other public sources, via the AWS Terrain Tiles public
dataset. Public domain / open licence.
"""
import json
import math
import os
import sys
import urllib.request

Z = 9
X0, X1 = 304, 307          # lon 33.75 .. 36.56 E
Y0, Y1 = 205, 212          # lat ~33.9 .. 29.2 N
TS = 256
BASE = "https://s3.amazonaws.com/elevation-tiles-prod/terrarium"

tiles_dir = sys.argv[1]
out_dir = sys.argv[2]
os.makedirs(tiles_dir, exist_ok=True)
os.makedirs(out_dir, exist_ok=True)


def tile_path(x, y):
    return os.path.join(tiles_dir, f"{Z}_{x}_{y}.png")


def fetch_all():
    got = 0
    for x in range(X0, X1 + 1):
        for y in range(Y0, Y1 + 1):
            p = tile_path(x, y)
            if os.path.exists(p) and os.path.getsize(p) > 1000:
                got += 1
                continue
            url = f"{BASE}/{Z}/{x}/{y}.png"
            try:
                req = urllib.request.Request(url, headers={"User-Agent": "terrain-fetch"})
                with urllib.request.urlopen(req, timeout=60) as r, open(p, "wb") as f:
                    f.write(r.read())
                got += 1
            except Exception as e:                      # noqa: BLE001
                print(f"  miss {x}/{y}: {e}", file=sys.stderr)
    print(f"tiles on disk: {got} / {(X1-X0+1)*(Y1-Y0+1)}")
    return got


def lon2px(lon):
    return (lon + 180.0) / 360.0 * (2 ** Z) * TS


def lat2px(lat):
    s = math.sin(math.radians(lat))
    return (0.5 - math.log((1 + s) / (1 - s)) / (4 * math.pi)) * (2 ** Z) * TS


def build():
    from PIL import Image
    W = (X1 - X0 + 1) * TS
    H = (Y1 - Y0 + 1) * TS
    canvas = Image.new("RGB", (W, H))
    for x in range(X0, X1 + 1):
        for y in range(Y0, Y1 + 1):
            p = tile_path(x, y)
            if not os.path.exists(p):
                continue
            canvas.paste(Image.open(p).convert("RGB"), ((x - X0) * TS, (y - Y0) * TS))
    px = canvas.load()

    ox, oy = X0 * TS, Y0 * TS

    def elev(lon, lat):
        i = int(round(lon2px(lon) - ox))
        j = int(round(lat2px(lat) - oy))
        if not (0 <= i < W and 0 <= j < H):
            return None
        r, g, b = px[i, j]
        return (r * 256 + g + b / 256.0) - 32768.0

    checks = [
        ("Dead Sea surface", 31.500, 35.470, -430, 60),
        ("Mt Meron summit", 32.9950, 35.4040, 1204, 90),
        ("Mt Hermon (IL slope)", 33.3100, 35.7800, 2100, 500),
        ("Jerusalem centre", 31.7800, 35.2200, 760, 120),
        ("Tel Aviv shore", 32.0800, 34.7680, 10, 40),
        ("Mt Ramon, Negev", 30.4900, 34.6300, 1030, 120),
        ("Eilat shore", 29.5500, 34.9500, 10, 40),
        ("Sea of Galilee", 32.8200, 35.5900, -210, 50),
        ("Mediterranean", 32.0000, 34.5000, 0, 30),
    ]
    print("\nverification against published elevations (m):")
    print(f"  {'point':24s} {'expected':>9s} {'tile data':>10s}  {'ok':>4s}")
    bad = 0
    for name, lat, lon, expect, tol in checks:
        got = elev(lon, lat)
        if got is None:
            print(f"  {name:24s} {expect:9d} {'out of range':>10s}")
            bad += 1
            continue
        ok = abs(got - expect) <= tol
        bad += 0 if ok else 1
        print(f"  {name:24s} {expect:9d} {got:10.0f}  {'yes' if ok else 'NO':>4s}")

    # Crop to the land bbox and downsample for the web.
    LON_MIN, LON_MAX = 34.15, 35.95
    LAT_MIN, LAT_MAX = 29.40, 33.40
    l = int(lon2px(LON_MIN) - ox)
    r = int(lon2px(LON_MAX) - ox)
    t = int(lat2px(LAT_MAX) - oy)
    b = int(lat2px(LAT_MIN) - oy)
    crop = canvas.crop((l, t, r, b))
    print(f"\ncrop: {crop.width} x {crop.height} px  "
          f"({LON_MIN}..{LON_MAX} E, {LAT_MIN}..{LAT_MAX} N)")

    OW = 320
    OH = int(round(OW * crop.height / crop.width))
    small = crop.resize((OW, OH), Image.Resampling.LANCZOS)
    sp = small.load()

    grid, lo, hi = [], 1e9, -1e9
    for j in range(OH):
        row = []
        for i in range(OW):
            rr, gg, bb = sp[i, j]
            e = (rr * 256 + gg + bb / 256.0) - 32768.0
            e = round(e)
            lo, hi = min(lo, e), max(hi, e)
            row.append(e)
        grid.append(row)

    out = {
        "source": "AWS Terrain Tiles (terrarium), SRTM-derived. Public domain.",
        "url": BASE,
        "zoom": Z,
        "bbox": {"lonMin": LON_MIN, "lonMax": LON_MAX,
                 "latMin": LAT_MIN, "latMax": LAT_MAX},
        "width": OW, "height": OH,
        "minElevation": lo, "maxElevation": hi,
        "units": "metres",
        "note": "Lanczos-downsampled from zoom 9 (~76 m/px) to a web-sized grid.",
        "elevations": grid,
    }
    dest = os.path.join(out_dir, "terrain.json")
    with open(dest, "w", encoding="utf-8") as f:
        json.dump(out, f, separators=(",", ":"))
    print(f"grid: {OW} x {OH}, elevation {lo} .. {hi} m")
    print(f"wrote {dest} ({os.path.getsize(dest)/1024:.0f} KB)")
    return bad


if __name__ == "__main__":
    if fetch_all() == 0:
        sys.exit("no tiles fetched")
    sys.exit(0 if build() == 0 else 1)

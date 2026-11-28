# tools — rebuilding the relief data and re-checking the palette

Three scripts. Only the first two touch the network, and only to fetch public
elevation tiles. Run them with `python3 -I` so nothing is picked up from the
working directory.

## Rebuilding `data/relief.bin`

Two stages, because the first is slow and worth caching.

```bash
cd eretz

# 1. fetch 32 elevation tiles and verify them against published figures.
#    Writes tiles to tools/.tiles/ and a full-resolution grid to tools/.out/
python3 -I tools/dem_build.py tools/.tiles tools/.out

# 2. clamp the sea, downsample, and emit the binary the page loads
python3 -I tools/dem_bin.py tools/.out/terrain.json data
```

`dem_build.py` prints a verification table comparing the tiles against
published elevations for nine known points. Mount Meron reads low on purpose —
at zoom 9 (~76 m/px) a sharp summit averages down, which is why no figure on
the page comes from this data.

`dem_bin.py` prints how many cells were marked as open sea. Expect about 12.7%.

Output: `data/relief.bin` (165 KB, Int16 little-endian, 180 × 469) and
`data/relief.json` describing it.

**Source:** AWS Terrain Tiles, terrarium encoding, SRTM-derived, public domain.
`registry.opendata.aws/terrain-tiles`

### Changing the resolution

`OW` in `dem_bin.py` sets the output width; the height follows the aspect.
Measured trade-off at the sizes tried:

| grid | vertices | binary | note |
|---|---|---|---|
| 128 × 334 | 43k | 60 KB gz | soft, loses the smaller wadis |
| **180 × 469** | **84k** | **103 KB gz** | shipped |
| 320 × 834 | 267k | 294 KB gz | no visible gain at this canvas size |

The page halves the mesh again at runtime on narrow screens and on software
rasterisers, so this is the ceiling, not the fixed cost.

## Re-checking the palette

```bash
python3 -I tools/contrast.py
```

Exits non-zero if any pair fails WCAG 2.1 AA. It checks every band's ink on
its ground, the muted variants, the interpolated quarter-points **between**
adjacent bands, and both accents on all five grounds.

Run it after changing any colour in `DESIGN.md`. The interpolated mid-points
are the part people forget: an earlier palette passed on all five anchors and
produced 1.08:1 — invisible text — halfway between two of them.

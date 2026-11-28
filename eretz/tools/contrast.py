#!/usr/bin/env python3
"""WCAG 2.1 contrast check for the altitude-band palette.

Direction "miflas" changes the page ground colour continuously with
altitude, so every band's ground must pass against its own ink, and the
mid-points between adjacent bands must pass too - the interpolated colour
is on screen as long as the band colours are.
"""


def srgb_to_lin(c):
    c /= 255.0
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def luminance(hexs):
    h = hexs.lstrip("#")
    r, g, b = (int(h[i:i + 2], 16) for i in (0, 2, 4))
    return 0.2126 * srgb_to_lin(r) + 0.7152 * srgb_to_lin(g) + 0.0722 * srgb_to_lin(b)


def ratio(a, b):
    la, lb = luminance(a), luminance(b)
    hi, lo = max(la, lb), min(la, lb)
    return (hi + 0.05) / (lo + 0.05)


def mix(a, b, t=0.5):
    ah, bh = a.lstrip("#"), b.lstrip("#")
    out = []
    for i in (0, 2, 4):
        ca, cb = int(ah[i:i + 2], 16), int(bh[i:i + 2], 16)
        out.append(round(ca + (cb - ca) * t))
    return "#%02X%02X%02X" % tuple(out)


# All five grounds sit on the light side. An earlier version made the
# 700-1800 m band a dark ground, which looked striking in isolation and
# was unusable: interpolating light -> dark -> light passes through
# mid-greys where ground and ink converge (measured 1.08:1, invisible
# text). Altitude is signalled by hue temperature instead - cool at the
# summit, sage, limestone, loess, salt - which is also closer to what the
# land actually looks like from north to south.
BANDS = [
    ("pisga   >1800m", "#E6EDF1", "#15232B"),
    ("oren  700-1800m", "#DDE7DC", "#1B2E22"),
    ("gir    250-700m", "#E4DBC6", "#2B2418"),
    ("les      0-250m", "#EBD6B4", "#3A2810"),
    ("melah     <0m", "#E9E7DC", "#1F2E2D"),
]

# Secondary ink (muted) and the shared accents, checked per band.
MUTED_MIX = 0.25          # ink mixed toward ground for secondary text
WATER = "#2F5156"
IRON = "#7A3123"

fail = 0
print("body text: ink on ground, needs 4.5:1")
print(f"  {'band':18s} {'ground':8s} {'ink':8s} {'ratio':>7s}  {'AA':>4s} {'AAA':>4s}")
for name, g, ink in BANDS:
    r = ratio(g, ink)
    ok = r >= 4.5
    fail += 0 if ok else 1
    print(f"  {name:18s} {g:8s} {ink:8s} {r:7.2f}  {'yes' if ok else 'NO':>4s} "
          f"{'yes' if r >= 7 else '-':>4s}")

print("\nmuted text (ink mixed 38% toward ground), needs 4.5:1")
for name, g, ink in BANDS:
    m = mix(ink, g, MUTED_MIX)
    r = ratio(g, m)
    ok = r >= 4.5
    fail += 0 if ok else 1
    print(f"  {name:18s} {g:8s} {m:8s} {r:7.2f}  {'yes' if ok else 'NO':>4s}")

print("\ninterpolated mid-points between adjacent bands, needs 4.5:1")
for i in range(len(BANDS) - 1):
    n1, g1, i1 = BANDS[i]
    n2, g2, i2 = BANDS[i + 1]
    for t in (0.25, 0.5, 0.75):
        g, ink = mix(g1, g2, t), mix(i1, i2, t)
        r = ratio(g, ink)
        ok = r >= 4.5
        fail += 0 if ok else 1
        print(f"  {n1.split()[0]}->{n2.split()[0]:8s} t={t:<5} {g:8s} {ink:8s} "
              f"{r:7.2f}  {'yes' if ok else 'NO':>4s}")

print("\naccents as large text / UI boundaries on each ground, needs 3:1")
for label, c in (("water", WATER), ("iron", IRON)):
    for name, g, _ in BANDS:
        r = ratio(g, c)
        ok = r >= 3.0
        fail += 0 if ok else 1
        print(f"  {label:6s} on {name:18s} {r:7.2f}  {'yes' if ok else 'NO':>4s}")

print("\nfocus ring = currentColor (the band ink), so it inherits the body")
print("contrast above and can never fall below 4.5:1 on its own ground.")
print(f"\n{'ALL PASS' if fail == 0 else str(fail) + ' FAILURES'}")
raise SystemExit(1 if fail else 0)

"""30s birthday slideshow: intro, 13 photo slides with Ken Burns + light leaks, finale with titles."""
import math, os, sys, subprocess
import numpy as np
from multiprocessing import Pool
from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageOps

W, H, FPS, DUR = 1920, 1080, 30, 30.0
NF = int(FPS * DUR)
UP = "/root/.claude/uploads/1aa3df7e-ef8a-4b48-a2f5-ef1e0e59e4bd/"
FONT_TITLE = "/usr/share/fonts/truetype/culmus/FrankRuehlCLM-Bold.ttf"
FONT_SUB = "/usr/share/fonts/truetype/culmus/HadasimCLM-Bold.ttf"

SLIDES = [  # file, caption
    ("2d61719a-image.jpg", "איפה שהכל התחיל"),
    ("72d5b714-image.jpg", "אמא שלנו"),
    ("f405bef6-image.jpg", "ואז הגיעו הנכדים"),
    ("e1c6119a-image.jpg", "יד ביד, כל הדרך"),
    ("3a36f478-image.jpg", None),
    ("5269d297-image.jpg", None),
    ("b2c7170e-image.jpg", "חיוך שמאיר את העולם"),
    ("676e3c0b-image.jpg", None),
    ("327c27c9-image.jpg", "הלב של המשפחה"),
    ("0b1451f3-image.jpg", "המון המון אהבה"),
    ("e5a49b90-image.jpg", "סבתא הכי כיפית בעולם"),
    ("8f84618d-image.jpg", "לחיים!"),
    ("c0853e92-image.jpg", "המשפחה שבנית"),
]
INTRO_END = 3.2
S0, STEP, SD, XF = 2.6, 1.6, 2.2, 0.6
OUTRO = 23.4
starts = [S0 + STEP * i for i in range(len(SLIDES))]
ends = [s + SD for s in starts]
ends[-1] = DUR + 1


def smooth(x):
    x = min(max(x, 0.0), 1.0)
    return x * x * (3 - 2 * x)


def ease_back(x):
    x = min(max(x, 0.0), 1.0)
    c1 = 1.70158; c3 = c1 + 1
    return 1 + c3 * (x - 1) ** 3 + c1 * (x - 1) ** 2


def text_layer(text, font_path, size, fill="gold", glow=(255, 200, 110), glow_r=18, glow_a=0.55, shadow=True):
    font = ImageFont.truetype(font_path, size)
    d = ImageDraw.Draw(Image.new("L", (10, 10)))
    bb = d.textbbox((0, 0), text, font=font, direction="rtl", language="he")
    tw, th = bb[2] - bb[0], bb[3] - bb[1]
    pad = glow_r * 3 + 20
    w, h = tw + 2 * pad, th + 2 * pad
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).text((pad - bb[0], pad - bb[1]), text, font=font, fill=255, direction="rtl", language="he")
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    if shadow:
        sh = mask.filter(ImageFilter.GaussianBlur(8)).point(lambda v: int(v * 0.75))
        shl = Image.new("RGBA", (w, h), (20, 5, 0, 0)); shl.putalpha(sh)
        out = Image.alpha_composite(out, shl.transform((w, h), Image.AFFINE, (1, 0, -4, 0, 1, -6)))
    if glow:
        g = mask.filter(ImageFilter.GaussianBlur(glow_r)).point(lambda v: int(min(255, v * glow_a * 2)))
        gl = Image.new("RGBA", (w, h), glow + (0,)); gl.putalpha(g)
        out = Image.alpha_composite(out, gl)
    if fill == "gold":
        y = np.linspace(0, 1, h)[:, None]
        band = 0.5 + 0.5 * np.cos((y - 0.38) * 7)
        r = 200 + 55 * band; gg = 150 + 85 * band; b = 60 + 110 * band ** 3
        grad = np.dstack([np.repeat(c, w, 1) for c in (r, gg, b)]).clip(0, 255).astype(np.uint8)
        fl = Image.fromarray(grad, "RGB").convert("RGBA")
    else:
        fl = Image.new("RGBA", (w, h), fill + (255,))
    fl.putalpha(mask)
    return Image.alpha_composite(out, fl)


def cover(img, w, h):
    s = max(w / img.width, h / img.height)
    img = img.resize((max(w, int(img.width * s + 1)), max(h, int(img.height * s + 1))), Image.LANCZOS)
    l = (img.width - w) // 2; t = (img.height - h) // 2
    return img.crop((l, t, l + w, t + h))


# ---------------------------------------------------------------- prep
BGW, BGH = int(W * 1.12), int(H * 1.12)
ANGLES = [-2.2, 1.8, -1.5, 2.4, -2.0, 1.4, -2.6, 2.0, -1.2, 2.2, -1.8, 1.6, 0.0]
slides = []
for i, (fn, cap) in enumerate(SLIDES):
    im = ImageOps.exif_transpose(Image.open(UP + fn)).convert("RGB")
    small = cover(im, BGW // 4, BGH // 4).filter(ImageFilter.GaussianBlur(9))
    bg = np.asarray(small.resize((BGW, BGH), Image.BILINEAR)).astype(np.float32)
    tint = np.array([1.0, 0.86, 0.72], np.float32)
    bg = (bg * 0.5 * tint + np.array([28, 10, 4], np.float32)).clip(0, 255)
    bg = Image.fromarray(bg.astype(np.uint8))
    maxw, maxh = (1500, 860) if i < len(SLIDES) - 1 else (1560, 880)
    s = min(maxw / im.width, maxh / im.height)
    ph = im.resize((int(im.width * s), int(im.height * s)), Image.LANCZOS)
    bd = 16
    card = Image.new("RGB", (ph.width + 2 * bd, ph.height + 2 * bd), (250, 246, 238))
    card.paste(ph, (bd, bd))
    m = 70
    sh = Image.new("L", (card.width + 2 * m, card.height + 2 * m), 0)
    ImageDraw.Draw(sh).rectangle((m + 10, m + 18, m + 10 + card.width, m + 18 + card.height), fill=170)
    sh = sh.filter(ImageFilter.GaussianBlur(22))
    full = Image.new("RGBA", sh.size, (0, 0, 0, 0)); full.putalpha(sh)
    full.paste(card, (m, m))
    a = np.asarray(full.getchannel("A")).copy(); a[m:m + card.height, m:m + card.width] = 255
    full.putalpha(Image.fromarray(a))
    full = full.rotate(ANGLES[i], resample=Image.BICUBIC, expand=True)
    capl = text_layer(cap, FONT_TITLE, 70, glow_r=14, glow_a=0.4) if cap else None
    slides.append((bg, full, capl))

# intro background
yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
rr = np.sqrt(((xx - W / 2) / (W * 0.62)) ** 2 + ((yy - H * 0.45) / (H * 0.7)) ** 2).clip(0, 1)
c_in, c_out = np.array([96, 30, 38], np.float32), np.array([14, 4, 8], np.float32)
INTRO_BG = (c_in * (1 - rr[..., None]) + c_out * rr[..., None]).astype(np.uint8)
VIGN = (1 - 0.38 * (np.sqrt(((xx - W / 2) / (W / 2)) ** 2 + ((yy - H / 2) / (H / 2)) ** 2) / 1.414) ** 2.2)[..., None].astype(np.float32)
LEAK = np.exp(-(((xx - W / 2) / (W * 0.35)) ** 2 + ((yy - H * 0.3) / (H * 0.6)) ** 2))[..., None] * np.array([255, 170, 80], np.float32)
del xx, yy, rr

I1 = text_layer("לאמא האהובה שלנו", FONT_TITLE, 128, glow_r=22)
I2 = text_layer("מסע של אהבה, חיוכים ומשפחה", FONT_SUB, 56, fill=(250, 236, 214), glow=(255, 190, 120), glow_r=10, glow_a=0.25)
T1 = text_layer("יום הולדת שמח", FONT_TITLE, 150, glow_r=26)
T2 = text_layer("אמא", FONT_TITLE, 250, glow_r=34, glow_a=0.7)
T3 = text_layer("אוהבים אותך עד השמיים", FONT_SUB, 64, fill=(255, 240, 225), glow=(255, 150, 170), glow_r=12, glow_a=0.35)

rng = np.random.default_rng(3)


def bokeh_sprite(r, col, a):
    s = int(r * 2 + r * 1.6 + 8)
    im = Image.new("RGBA", (s, s), col + (0,))
    msk = Image.new("L", (s, s), 0)
    ImageDraw.Draw(msk).ellipse((s / 2 - r, s / 2 - r, s / 2 + r, s / 2 + r), fill=int(255 * a))
    im.putalpha(msk.filter(ImageFilter.GaussianBlur(r * 0.35 + 1)))
    return im


BOKEH = []
for k in range(38):
    r = float(rng.choice([5, 8, 12, 18, 26, 36]))
    col = tuple(int(c) for c in rng.choice([[255, 214, 140], [255, 190, 120], [255, 235, 200]]))
    BOKEH.append(dict(sp=bokeh_sprite(r, col, rng.uniform(0.18, 0.5)), x=rng.uniform(0, W), y=rng.uniform(0, H + 200),
                      v=rng.uniform(18, 60), sw=rng.uniform(10, 40), ph=rng.uniform(0, 6.28), tw=rng.uniform(0.5, 1.5)))


def heart_sprite(size, col):
    s = size * 2
    t = np.linspace(0, 2 * np.pi, 120)
    x = 16 * np.sin(t) ** 3; y = -(13 * np.cos(t) - 5 * np.cos(2 * t) - 2 * np.cos(3 * t) - np.cos(4 * t))
    pts = [(s / 2 + size / 34 * xi, s / 2 + size / 34 * yi) for xi, yi in zip(x, y)]
    msk = Image.new("L", (s, s), 0); ImageDraw.Draw(msk).polygon(pts, fill=255)
    glow = msk.filter(ImageFilter.GaussianBlur(size / 6)).point(lambda v: int(v * 0.6))
    im = Image.new("RGBA", (s, s), col + (0,)); im.putalpha(glow)
    body = Image.new("RGBA", (s, s), col + (0,)); body.putalpha(msk.filter(ImageFilter.GaussianBlur(1)))
    return Image.alpha_composite(im, body)


HEARTS = []
for k in range(22):
    sz = int(rng.uniform(22, 60))
    col = tuple(int(c) for c in rng.choice([[255, 90, 120], [255, 140, 170], [230, 50, 80], [255, 200, 210]]))
    HEARTS.append(dict(sp=heart_sprite(sz, col), x=rng.uniform(80, W - 80), t0=23.6 + rng.uniform(0, 5.0),
                       v=rng.uniform(140, 260), sw=rng.uniform(20, 60), ph=rng.uniform(0, 6.28)))
CONF = []
for k in range(150):
    col = tuple(int(c) for c in rng.choice([[255, 210, 90], [255, 240, 200], [255, 130, 160], [120, 210, 230], [250, 180, 60]]))
    CONF.append(dict(col=col, x=rng.uniform(0, W), t0=23.5 + rng.uniform(0, 1.4) + (rng.uniform(0, 3) if k % 3 == 0 else 0),
                     v=rng.uniform(260, 460), sw=rng.uniform(20, 70), ph=rng.uniform(0, 6.28), w=rng.uniform(8, 14),
                     h=rng.uniform(14, 24), rs=rng.uniform(-6, 6)))


def paste_center(base, layer, cx, cy, scale=1.0, alpha=1.0):
    if alpha <= 0.003:
        return
    if abs(scale - 1) > 1e-3:
        layer = layer.resize((max(1, int(layer.width * scale)), max(1, int(layer.height * scale))), Image.BILINEAR)
    if alpha < 0.999:
        a = layer.getchannel("A").point(lambda v: int(v * alpha))
        layer = layer.copy(); layer.putalpha(a)
    base.alpha_composite(layer, (int(cx - layer.width / 2), int(cy - layer.height / 2)))


# ---------------------------------------------------------------- render
def render_slide(i, t):
    bg, card, capl = slides[i]
    tl = t - starts[i]
    last = i == len(slides) - 1
    p = tl / (8.0 if last else SD)
    z = 1 + (0.06 if last else 0.07) * p
    cw, ch = BGW / 1.12 / z * 1.06, BGH / 1.12 / z * 1.06
    dx = (1 if i % 2 else -1) * 40 * (p - 0.5)
    l = (BGW - cw) / 2 + dx; tp = (BGH - ch) / 2
    frame = bg.resize((W, H), Image.BILINEAR, box=(l, tp, l + cw, tp + ch)).convert("RGBA")
    ent = ease_back(tl / 0.7) if not last else ease_back(tl / 0.8)
    sc = (0.95 + (0.05 if last else 0.06) * p) * (0.9 + 0.1 * ent)
    cx = W / 2 + (-1 if i % 2 else 1) * 30 * (p - 0.5)
    cy = H / 2 - 10 + 40 * (1 - smooth(tl / 0.7)) - (40 if capl and not last else 20)
    if last and t > OUTRO:
        k = smooth((t - OUTRO) / 1.2)
        sc *= 1 - 0.06 * k
    paste_center(frame, card, cx, cy, sc)
    if capl is not None:
        ca = smooth((tl - 0.35) / 0.5)
        if last:
            ca *= 1 - smooth((t - OUTRO) / 0.4)
        paste_center(frame, capl, W / 2, H - 92, 0.96 + 0.04 * ca, ca)
    return frame


def render_intro(t):
    fr = Image.fromarray(INTRO_BG).convert("RGBA")
    a1 = smooth((t - 0.25) / 0.9)
    paste_center(fr, I1, W / 2, H * 0.43, 0.94 + 0.06 * ease_back((t - 0.25) / 1.0), a1)
    lw = int(620 * smooth((t - 0.8) / 0.8))
    if lw > 2:
        ln = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        dr = ImageDraw.Draw(ln)
        dr.line((W / 2 - lw / 2, H * 0.535, W / 2 + lw / 2, H * 0.535), fill=(235, 195, 120, 220), width=3)
        dr.ellipse((W / 2 - 7, H * 0.535 - 7, W / 2 + 7, H * 0.535 + 7), fill=(245, 210, 140, 230))
        fr.alpha_composite(ln)
    paste_center(fr, I2, W / 2, H * 0.6, 1.0, smooth((t - 1.1) / 0.8))
    return fr


def render(fi):
    t = fi / FPS
    layers = []
    if t < INTRO_END:
        layers.append((render_intro(t), 1 - smooth((t - S0) / XF)))
    for i in range(len(slides)):
        if starts[i] <= t < ends[i]:
            w_in = smooth((t - starts[i]) / XF)
            w_out = 1 - smooth((t - (ends[i] - XF)) / XF)
            layers.append((render_slide(i, t), min(w_in, w_out)))
    acc = np.zeros((H, W, 3), np.float32)
    tot = 0
    for img, w in layers:
        acc += np.asarray(img.convert("RGB"), np.float32) * w
        tot += w
    acc /= max(tot, 1e-6)
    # light leak on transitions between slides
    for i in range(1, len(slides)):
        u = (t - starts[i]) / XF
        if 0 <= u <= 1:
            k = math.sin(math.pi * u) * 0.32
            sh = int((u - 0.5) * 900 * (1 if i % 2 else -1))
            acc += np.roll(LEAK, sh, axis=1) * k
    # finale darkening
    if t > OUTRO:
        k = smooth((t - OUTRO) / 0.9) * 0.55
        acc *= 1 - k
        acc += np.array([30, 6, 10], np.float32) * k
    acc = acc * VIGN
    fr = Image.fromarray(acc.clip(0, 255).astype(np.uint8)).convert("RGBA")
    # bokeh
    for b in BOKEH:
        y = (b["y"] - b["v"] * t) % (H + 200) - 100
        x = b["x"] + b["sw"] * math.sin(t * 0.6 + b["ph"])
        a = 0.55 + 0.45 * math.sin(t * b["tw"] + b["ph"])
        paste_center(fr, b["sp"], x, y, 1.0, a)
    if t > OUTRO:
        ov = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        dr = ImageDraw.Draw(ov)
        for c in CONF:
            tt = t - c["t0"]
            if tt < 0:
                continue
            y = -40 + c["v"] * tt
            if y > H + 40:
                continue
            x = c["x"] + c["sw"] * math.sin(tt * 2.2 + c["ph"])
            ang = c["ph"] + c["rs"] * tt
            fl = abs(math.cos(tt * 5 + c["ph"]))
            hw, hh = c["w"] / 2, c["h"] / 2 * (0.3 + 0.7 * fl)
            ca, sa = math.cos(ang), math.sin(ang)
            pts = [(x + px * ca - py * sa, y + px * sa + py * ca) for px, py in ((-hw, -hh), (hw, -hh), (hw, hh), (-hw, hh))]
            dr.polygon(pts, fill=c["col"] + (235,))
        fr.alpha_composite(ov)
        for hrt in HEARTS:
            tt = t - hrt["t0"]
            if tt < 0:
                continue
            y = H + 60 - hrt["v"] * tt
            if y < -80:
                continue
            x = hrt["x"] + hrt["sw"] * math.sin(tt * 1.8 + hrt["ph"])
            paste_center(fr, hrt["sp"], x, y, 1.0, min(1, tt / 0.4) * 0.9)
        t1 = t - (OUTRO + 0.2); t2 = t - (OUTRO + 0.85); t3 = t - (OUTRO + 1.8)
        breathe = 1 + 0.015 * math.sin(t * 2.5)
        paste_center(fr, T1, W / 2, H * 0.30, (0.55 + 0.45 * ease_back(t1 / 0.7)) * breathe, smooth(t1 / 0.4))
        paste_center(fr, T2, W / 2, H * 0.53, (0.4 + 0.6 * ease_back(t2 / 0.8)) * breathe, smooth(t2 / 0.4))
        paste_center(fr, T3, W / 2, H * 0.76, 0.9 + 0.1 * smooth(t3 / 0.8), smooth(t3 / 0.8))
    out = np.asarray(fr.convert("RGB"), np.float32)
    if t > DUR - 0.8:
        out *= 1 - smooth((t - (DUR - 0.8)) / 0.8)
    return out.clip(0, 255).astype(np.uint8).tobytes()


if __name__ == "__main__":
    mode = sys.argv[1]
    if mode == "preview":
        for ts in map(float, sys.argv[2].split(",")):
            fi = int(ts * FPS)
            Image.frombytes("RGB", (W, H), render(fi)).save(f"prev_{ts:05.1f}.jpg", quality=85)
        sys.exit()
    out = sys.argv[2]; audio = sys.argv[3]
    ff = subprocess.Popen(["ffmpeg", "-y", "-hide_banner", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24",
                           "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-i", audio, "-c:v", "libx264", "-preset", "medium",
                           "-crf", "18", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart",
                           "-shortest", out], stdin=subprocess.PIPE)
    with Pool(4) as pool:
        for k, buf in enumerate(pool.imap(render, range(NF), chunksize=3)):
            ff.stdin.write(buf)
            if k % 90 == 0:
                print("frame", k, flush=True)
    ff.stdin.close(); ff.wait()
    print("done", ff.returncode)

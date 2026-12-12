"""Generates the PS1-style texture atlas, HUD sheet and TV block textures for the Moonlight Park mod."""
import numpy as np
from PIL import Image, ImageDraw, ImageFont
import os, sys

OUT = sys.argv[1]
rng = np.random.default_rng(1337)
T = 64            # tile size in the atlas
N = 8             # tiles per row
atlas = np.zeros((T * N, T * N, 4), np.uint8)

FONT_B = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
FONT_C = "/usr/share/fonts/truetype/dejavu/DejaVuSansCondensed-Bold.ttf"


def vnoise(w, h, cell, seed):
    r = np.random.default_rng(seed)
    gw, gh = w // cell + 2, h // cell + 2
    g = r.random((gh, gw))
    ys, xs = np.mgrid[0:h, 0:w] / cell
    x0, y0 = xs.astype(int), ys.astype(int)
    fx, fy = xs - x0, ys - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a = g[y0, x0] * (1 - fx) + g[y0, x0 + 1] * fx
    b = g[y0 + 1, x0] * (1 - fx) + g[y0 + 1, x0 + 1] * fx
    return a * (1 - fy) + b * fy


def fbm(w, h, seed, cells=(16, 8, 4, 2)):
    out = np.zeros((h, w))
    amp, tot = 1.0, 0
    for i, c in enumerate(cells):
        out += vnoise(w, h, c, seed + i * 17) * amp
        tot += amp
        amp *= 0.55
    return out / tot


def tileable(img):
    """Cheap wrap: blend the tile with its half-shifted copy near edges."""
    h, w = img.shape[:2]
    sh = np.roll(np.roll(img, h // 2, 0), w // 2, 1)
    yy, xx = np.mgrid[0:h, 0:w]
    m = np.minimum(np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)) / (w * 0.25)
    m = np.clip(m, 0, 1)[..., None] if img.ndim == 3 else np.clip(m, 0, 1)
    return img * m + sh * (1 - m)


def ramp(t, cols):
    cols = np.array(cols, float)
    t = np.clip(t, 0, 0.9999) * (len(cols) - 1)
    i = t.astype(int)
    f = (t - i)[..., None]
    return cols[i] * (1 - f) + cols[i + 1] * f


BAYER = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) / 16.0 - 0.5


def ps1(rgb, levels=24):
    """Quantize with ordered dither (PS1 15-bit-ish look)."""
    h, w = rgb.shape[:2]
    d = np.tile(BAYER, (h // 4 + 1, w // 4 + 1))[:h, :w][..., None]
    q = np.floor(np.clip(rgb, 0, 255) / 255 * levels + d + 0.5) / levels * 255
    return np.clip(q, 0, 255)


def put(idx, rgb, alpha=None, size=None, low=True):
    """Place a tile. low=True: author at 32px then upscale x2 (chunky texels)."""
    if rgb.shape[0] != T:
        rgb = np.kron(rgb, np.ones((T // rgb.shape[0], T // rgb.shape[1], 1)))
        if alpha is not None:
            alpha = np.kron(alpha, np.ones((T // alpha.shape[0], T // alpha.shape[1])))
    tx, ty = idx % N, idx // N
    a = np.full((T, T), 255.0) if alpha is None else alpha
    atlas[ty * T:(ty + 1) * T, tx * T:(tx + 1) * T, :3] = np.clip(rgb, 0, 255).astype(np.uint8)
    atlas[ty * T:(ty + 1) * T, tx * T:(tx + 1) * T, 3] = np.clip(a, 0, 255).astype(np.uint8)


def put_wide(idx, rgb):
    tx, ty = idx % N, idx // N
    h, w = rgb.shape[:2]
    atlas[ty * T:ty * T + h, tx * T:tx * T + w, :3] = np.clip(rgb, 0, 255).astype(np.uint8)
    atlas[ty * T:ty * T + h, tx * T:tx * T + w, 3] = 255


S = 32  # authoring size for chunky tiles


def noise_tile(seed, cols, cells=(8, 4, 2), contrast=1.0, size=S):
    n = tileable(fbm(size, size, seed, cells))
    n = (n - n.mean()) * contrast + 0.5
    return ramp(n, cols)


# ---------------------------------------------------------------- ground
grass = noise_tile(1, [(28, 34, 22), (44, 56, 30), (62, 74, 38), (86, 92, 52)], contrast=1.6)
blades = rng.random((S, S)) > 0.86
grass[blades] *= 1.25
put(0, ps1(grass))

pav = noise_tile(2, [(70, 66, 60), (96, 92, 84), (116, 110, 100)], contrast=1.2)
for i in range(0, S, 8):  # 8px slabs, staggered
    pav[i, :] *= 0.55
for j in range(S // 8):
    for k in range(0, S, 16):
        off = 8 if (j % 2) else 0
        pav[j * 8:(j + 1) * 8, (k + off) % S] *= 0.55
pav *= (0.85 + 0.3 * tileable(fbm(S, S, 22, (16, 8))))[..., None]
put(1, ps1(pav))

asph = noise_tile(3, [(30, 30, 32), (46, 46, 48), (60, 60, 62)], cells=(4, 2, 1), contrast=1.4)
put(2, ps1(asph))
sand = noise_tile(4, [(120, 104, 76), (146, 128, 92), (168, 150, 110)], cells=(4, 2, 1), contrast=1.3)
put(3, ps1(sand))
dirt = noise_tile(5, [(50, 40, 30), (72, 58, 42), (92, 76, 56)], cells=(8, 4, 2), contrast=1.5)
put(4, ps1(dirt))

# ---------------------------------------------------------------- walls
plaster = noise_tile(6, [(112, 104, 92), (138, 128, 112), (152, 144, 126)], contrast=1.1)
stain = tileable(fbm(S, S, 66, (16, 8)))
plaster *= (0.75 + 0.35 * stain)[..., None]
plaster[S - 4:, :] *= 0.7  # grime at the bottom
put(5, ps1(plaster))

brick = np.zeros((S, S, 3))
bn = fbm(S, S, 7, (4, 2))
for y in range(S):
    row = y // 4
    for x in range(S):
        mortar = (y % 4 == 3) or ((x + (4 if row % 2 else 0)) % 8 == 7)
        brick[y, x] = (90, 86, 78) if mortar else np.array((120, 58, 44)) * (0.75 + 0.5 * bn[y, x])
put(6, ps1(brick))

wood = np.zeros((S, S, 3))
wn = fbm(S, S, 8, (8, 4, 2))
for y in range(S):
    plank = y // 8
    base = np.array((118, 82, 50)) * (0.85 + 0.1 * ((plank * 7) % 3))
    for x in range(S):
        g = 0.75 + 0.5 * wn[y, (x * 3 + plank * 5) % S]
        wood[y, x] = base * g * (0.6 if y % 8 == 7 else 1)
put(7, ps1(wood))

bark = np.zeros((S, S, 3))
bk = fbm(S, S, 9, (2, 1))
for x in range(S):
    col = 0.7 + 0.5 * np.sin(x * 1.3) ** 2
    bark[:, x] = np.array((58, 44, 32)) * col
bark *= (0.7 + 0.6 * tileable(fbm(S, S, 90, (8, 4))))[..., None]
put(8, ps1(bark))

leaves = noise_tile(10, [(18, 28, 18), (30, 46, 26), (46, 64, 34), (64, 84, 44)], cells=(4, 2, 1), contrast=1.8)
put(9, ps1(leaves))
hedge = noise_tile(11, [(14, 24, 16), (24, 38, 22), (36, 54, 30)], cells=(4, 2, 1), contrast=1.8)
put(10, ps1(hedge))

metal = noise_tile(12, [(34, 44, 40), (46, 58, 52), (58, 70, 64)], cells=(8, 4), contrast=0.8)
put(11, ps1(metal))
rust = noise_tile(13, [(70, 40, 26), (104, 60, 34), (130, 82, 46)], cells=(4, 2, 1), contrast=1.6)
put(12, ps1(rust))

# lit window with silhouettes of chairs
win = np.zeros((S, S, 3))
yy, xx = np.mgrid[0:S, 0:S]
win[:] = ramp(1 - yy / S * 0.6, [(150, 110, 60), (230, 190, 120)])
win[(xx % 16 < 2) | (yy % 16 < 2)] = (40, 36, 34)          # frame
win[(yy > 22) & (yy < 28) & ((xx % 16) > 5) & ((xx % 16) < 11)] *= 0.45  # tables
win[0:2, :] = win[-2:, :] = (40, 36, 34)
win[:, 0:2] = win[:, -2:] = (40, 36, 34)
put(13, ps1(win))

door = np.zeros((S, S, 3))
door[:] = (52, 40, 32)
dn = fbm(S, S, 14, (4, 2))
door *= (0.8 + 0.4 * dn)[..., None]
door[3:14, 6:26] = (70, 56, 40)
door[17:29, 6:26] = (70, 56, 40)
door[15:17, 22:25] = (170, 150, 90)  # handle
door[:, 0:2] = door[:, -2:] = (30, 26, 22)
put(14, ps1(door))

roof = np.zeros((S, S, 3))
rn = fbm(S, S, 15, (4, 2, 1))
for y in range(S):
    for x in range(S):
        edge = (y % 6 == 5) or ((x + (3 if (y // 6) % 2 else 0)) % 6 == 0)
        roof[y, x] = np.array((54, 46, 46)) * (0.6 if edge else (0.8 + 0.5 * rn[y, x]))
put(15, ps1(roof))

# ---------------------------------------------------------------- poster (64 native)
p = Image.new("RGB", (T, T), (196, 182, 150))
d = ImageDraw.Draw(p)
d.rectangle([0, 0, 63, 63], outline=(90, 70, 60), width=3)
# bunny face
d.ellipse([18, 20, 46, 46], fill=(236, 226, 210))
d.rectangle([22, 4, 28, 24], fill=(236, 226, 210)); d.rectangle([36, 4, 42, 24], fill=(236, 226, 210))
d.rectangle([24, 7, 26, 21], fill=(220, 150, 160)); d.rectangle([38, 7, 40, 21], fill=(220, 150, 160))
d.rectangle([25, 30, 28, 33], fill=(30, 24, 24)); d.rectangle([36, 30, 39, 33], fill=(30, 24, 24))
d.rectangle([30, 36, 34, 38], fill=(200, 110, 120))
d.line([27, 41, 32, 43, 37, 41], fill=(60, 40, 40), width=1)
for i in range(8):  # checker strip
    d.rectangle([4 + i * 7, 50, 7 + i * 7, 53], fill=(40, 34, 30))
    d.rectangle([7 + i * 7, 54, 10 + i * 7, 57], fill=(40, 34, 30))
pa = np.array(p, float)
pa *= (0.7 + 0.45 * fbm(T, T, 16, (16, 8, 4)))[..., None]   # aged paper
put(16, ps1(pa), low=False)

st = np.zeros((S, S, 3))
st[:] = (200, 190, 176)
st[(xx // 4) % 2 == 0] = (150, 30, 36)
st *= (0.8 + 0.3 * fbm(S, S, 17, (8, 4)))[..., None]
st[S - 5:, :] = st[S - 5:, :] * 0.8
st[S - 3:, (xx[0] // 4) % 2 == 0] = 0
put(17, ps1(st))
sb = st.copy()
sb[(xx // 4) % 2 == 0] = (40, 70, 130)
sb *= (0.8 + 0.3 * fbm(S, S, 18, (8, 4)))[..., None]
put(18, ps1(sb))

# ---------------------------------------------------------------- the bear
fur = noise_tile(19, [(50, 34, 24), (74, 52, 36), (96, 70, 48), (110, 82, 58)], cells=(2, 1), contrast=1.8)
put(19, ps1(fur))

face = Image.new("RGB", (T, T), (0, 0, 0))
fa = (ramp(fbm(T, T, 20, (4, 2)) * 1.3 - 0.15, [(54, 38, 26), (84, 60, 42), (104, 76, 54)])).astype(np.uint8)
face = Image.fromarray(fa)
d = ImageDraw.Draw(face)
d.rectangle([20, 36, 44, 56], fill=(150, 120, 92))            # muzzle
d.rectangle([28, 37, 36, 43], fill=(24, 16, 14))              # nose
d.line([22, 50, 26, 53, 30, 50, 34, 53, 38, 50, 42, 53], fill=(26, 14, 12), width=2)  # stitched grin
d.line([32, 43, 32, 48], fill=(26, 14, 12), width=1)
for ex in (14, 40):                                           # button eyes
    d.ellipse([ex, 18, ex + 10, 28], fill=(18, 14, 16))
    d.rectangle([ex + 3, 21, ex + 5, 23], fill=(255, 240, 220))
d.line([12, 14, 24, 18], fill=(30, 20, 16), width=2); d.line([40, 18, 52, 13], fill=(30, 20, 16), width=2)
d.line([46, 30, 54, 40], fill=(120, 20, 20), width=2)          # tear in the fabric
d.line([48, 32, 52, 31], fill=(200, 190, 170), width=1); d.line([50, 36, 54, 35], fill=(200, 190, 170), width=1)
put(20, ps1(np.array(face, float)), low=False)

belly = np.array(Image.fromarray(fa), float)
belly = ramp(fbm(T, T, 21, (4, 2)), [(120, 96, 72), (150, 124, 96), (168, 140, 108)])
bl = Image.fromarray(belly.astype(np.uint8)); d = ImageDraw.Draw(bl)
blood = (fbm(T, T, 210, (8, 4, 2)) > 0.52) & (np.hypot(*(np.mgrid[0:T, 0:T] - np.array([30, 34])[:, None, None])) < 22)
bla = np.array(bl, float)
bla[blood] = bla[blood] * 0.25 + np.array([110, 8, 10]) * 0.75
for i in range(5):  # drips
    x = 20 + i * 6 + rng.integers(-2, 3)
    bla[34:34 + rng.integers(10, 26), x:x + 2] = (100, 6, 8)
put(21, ps1(bla), low=False)

# ---------------------------------------------------------------- kids
shirt = np.full((S, S, 3), (210, 204, 196.0))
shirt *= (0.85 + 0.2 * fbm(S, S, 22, (8, 4)))[..., None]
shirt[0:3, 10:22] = (170, 164, 156)
shirt[:, 15:17] *= 0.85
put(22, ps1(shirt))
pants = noise_tile(23, [(36, 50, 84), (50, 68, 110), (62, 82, 128)], cells=(4, 2), contrast=1.0)
pants[S - 3:, :] *= 0.7
put(23, ps1(pants))
bp = noise_tile(24, [(104, 24, 28), (136, 36, 38), (158, 50, 48)], cells=(4, 2), contrast=1.0)
bp[10:13, :] = (70, 16, 18)
bp[14:22, 11:21] = bp[14:22, 11:21] * 0.75
bp[17, 14:18] = (200, 190, 120)
put(24, ps1(bp))


def kid_face(base, accent, kind):
    im = Image.new("RGB", (T, T), base)
    d = ImageDraw.Draw(im)
    eye = (22, 18, 20)
    if kind == "frog":
        d.ellipse([10, 22, 24, 34], fill=(240, 240, 220)); d.ellipse([40, 22, 54, 34], fill=(240, 240, 220))
        d.rectangle([15, 26, 19, 31], fill=eye); d.rectangle([45, 26, 49, 31], fill=eye)
        d.line([18, 46, 32, 50, 46, 46], fill=(40, 60, 30), width=2)
        d.ellipse([12, 38, 18, 42], fill=(220, 130, 130)); d.ellipse([46, 38, 52, 42], fill=(220, 130, 130))
    else:
        d.rectangle([18, 28, 23, 35], fill=eye); d.rectangle([41, 28, 46, 35], fill=eye)
        d.rectangle([19, 29, 20, 30], fill=(250, 250, 250)); d.rectangle([42, 29, 43, 30], fill=(250, 250, 250))
        d.rectangle([28, 40, 36, 44], fill=accent)
        d.line([26, 48, 32, 50, 38, 48], fill=(70, 40, 40), width=1)
        d.ellipse([10, 40, 17, 45], fill=(230, 150, 150)); d.ellipse([47, 40, 54, 45], fill=(230, 150, 150))
        if kind in ("cat", "fox"):
            for s in (-1, 1):
                for k in range(3):
                    d.line([32 + s * 10, 42 + k * 2, 32 + s * 22, 40 + k * 3], fill=(60, 50, 50), width=1)
        if kind == "fox":
            d.polygon([(0, 64), (0, 40), (24, 56), (32, 64)], fill=(236, 226, 210))
            d.polygon([(64, 64), (64, 40), (40, 56), (32, 64)], fill=(236, 226, 210))
            d.rectangle([28, 40, 36, 44], fill=accent)
    a = np.array(im, float) * (0.9 + 0.15 * fbm(T, T, 25, (8, 4)))[..., None]
    return ps1(a)


put(25, kid_face((226, 214, 196), (210, 120, 130), "bunny"), low=False)
put(26, kid_face((206, 110, 50), (40, 30, 30), "fox"), low=False)
put(27, kid_face((130, 130, 138), (220, 140, 150), "cat"), low=False)
put(28, kid_face((96, 150, 70), (40, 60, 30), "frog"), low=False)
put(29, ps1(noise_tile(29, [(200, 188, 170), (222, 212, 194), (236, 228, 212)], cells=(2, 1), contrast=0.9)))
put(30, ps1(noise_tile(30, [(170, 84, 34), (200, 108, 50), (220, 128, 62)], cells=(2, 1), contrast=0.9)))
put(31, ps1(noise_tile(31, [(100, 100, 108), (124, 124, 132), (144, 144, 150)], cells=(2, 1), contrast=0.9)))
put(32, ps1(noise_tile(32, [(70, 120, 50), (90, 146, 64), (108, 164, 78)], cells=(2, 1), contrast=0.9)))

# ---------------------------------------------------------------- rides
gold = np.zeros((S, S, 3)); gold[:] = (160, 120, 40)
gold[(yy % 8) < 2] = (220, 180, 80)
gold[((xx + yy) % 8) == 0] = (100, 70, 20)
put(33, ps1(gold * (0.85 + 0.25 * fbm(S, S, 33, (8, 4)))[..., None]))
horse = noise_tile(34, [(190, 184, 172), (216, 210, 198), (230, 226, 216)], cells=(4, 2), contrast=0.8)
horse[6:10, :] = (150, 40, 50)  # saddle band
horse[20:24, 20:24] = (30, 26, 30)
put(34, ps1(horse))
fr = noise_tile(35, [(90, 20, 24), (124, 34, 36), (146, 48, 46)], cells=(4, 2), contrast=1.2)
fr[(fbm(S, S, 350, (4, 2)) > 0.62)] = (98, 64, 40)   # rust patches
put(35, ps1(fr))
cab = np.zeros((S, S, 3)); cab[:] = (40, 90, 120)
cab[(yy // 8) % 2 == 0] = (200, 180, 70)
cab[4:14, 4:28] = (20, 22, 30)
cab *= (0.8 + 0.3 * fbm(S, S, 36, (8, 4)))[..., None]
put(36, ps1(cab))

fuse = np.zeros((S, S, 3)); fuse[:] = (120, 120, 120)
fuse[:, 6:26] = (230, 200, 80)
fuse[:, 6:8] = fuse[:, 24:26] = (170, 140, 50)
fuse[12:20, 10:22] = (255, 250, 200)
fuse[0:4, :] = fuse[-4:, :] = (180, 180, 186)
put(37, ps1(fuse))
bat = np.zeros((S, S, 3)); bat[:] = (40, 120, 60)
bat[0:6, :] = (200, 200, 200); bat[0:3, 12:20] = (230, 230, 230)
bat[10:24, 6:26] = (30, 90, 44)
bat[14:20, 10:22] = (120, 240, 150)
put(38, ps1(bat))

panel = noise_tile(39, [(54, 60, 56), (70, 78, 72), (84, 92, 86)], cells=(4, 2), contrast=1.0)
panel[2:4, :] = panel[-4:-2, :] = (30, 34, 32)
for i in range(4):
    panel[18:28, 3 + i * 7:8 + i * 7] = (22, 26, 24)  # fuse sockets
panel[6:12, 4:14] = (190, 170, 60)   # warning sticker
panel[8:10, 8:10] = (20, 20, 20)
put(39, ps1(panel))


def text_sign(w, h, text, fg, bg, font, size, border=None):
    im = Image.new("RGB", (w, h), bg)
    d = ImageDraw.Draw(im)
    d.fontmode = "1"
    f = ImageFont.truetype(font, size)
    bb = d.textbbox((0, 0), text, font=f)
    while bb[2] - bb[0] > w - 10 and size > 6:
        size -= 1
        f = ImageFont.truetype(font, size)
        bb = d.textbbox((0, 0), text, font=f)
    d.text(((w - (bb[2] - bb[0])) / 2 - bb[0], (h - (bb[3] - bb[1])) / 2 - bb[1]), text, fill=fg, font=f)
    if border:
        d.rectangle([0, 0, w - 1, h - 1], outline=border, width=2)
    a = np.array(im, float) * (0.8 + 0.3 * fbm(w, h, 40, (16, 8, 4)))[..., None]
    return ps1(a)


# ЛУННЫЙ ПАРК spans tiles 40 and 41 (128 x 64): two text rows with bulbs
sign = text_sign(128, 64, "ЛУННЫЙ ПАРК", (240, 214, 140), (46, 24, 40), FONT_C, 19, border=(150, 110, 60))
for i in range(12):
    cx = 6 + i * 10.6
    for cy in (4, 59):
        sign[int(cy) - 1:int(cy) + 2, int(cx) - 1:int(cx) + 2] = (255, 236, 170) if (i % 3) else (90, 70, 50)
put_wide(40, sign)

glass = np.zeros((S, S, 3)); glass[:] = ramp(1 - np.hypot(xx - 16, yy - 16) / 22, [(200, 150, 80), (255, 236, 190), (255, 250, 230)])
put(42, glass)
halo = np.zeros((T, T, 3))
yy6, xx6 = np.mgrid[0:T, 0:T]
r = np.hypot(xx6 - 31.5, yy6 - 31.5) / 32
hv = np.clip(1 - r, 0, 1) ** 2.2
halo[:] = (hv * 255)[..., None]
put(43, halo, low=False)
trash = noise_tile(44, [(30, 52, 38), (44, 70, 50), (56, 86, 62)], cells=(4, 2), contrast=1.0)
trash[:, ::6] *= 0.7
trash[0:3, :] = (70, 76, 74)
put(44, ps1(trash))
put(45, np.full((S, S, 3), 255.0))
put(46, ps1(noise_tile(46, [(84, 84, 80), (104, 102, 98), (120, 118, 112)], cells=(4, 2, 1), contrast=1.2)))

# cutout fence/gate tiles
fence = np.zeros((S, S, 3)); fence[:] = (44, 50, 46)
fa = np.zeros((S, S))
fa[:, (xx[0] % 8) < 2] = 255
fa[3:5, :] = 255; fa[24:26, :] = 255
put(47, ps1(fence * (0.8 + 0.3 * fbm(S, S, 47, (4, 2)))[..., None]), alpha=fa)
gate = np.zeros((S, S, 3)); gate[:] = (40, 40, 44)
ga = np.zeros((S, S))
ga[:, (xx[0] % 6) < 2] = 255
ga[0:3, :] = 255; ga[14:16, :] = 255; ga[29:32, :] = 255
for i in range(0, S, 6):
    ga[0:2, max(0, i - 1):i + 3] = 255
put(48, ps1(gate * (0.8 + 0.4 * fbm(S, S, 48, (4, 2)))[..., None]), alpha=ga)

put(49, text_sign(64, 64, "КАССА", (240, 230, 200), (30, 60, 90), FONT_C, 15, border=(200, 190, 160)), low=False)
put(50, text_sign(64, 64, "КАФЕ", (255, 210, 120), (70, 30, 24), FONT_B, 17, border=(160, 120, 60)), low=False)
put(51, ps1(noise_tile(51, [(34, 24, 18), (46, 34, 24), (58, 42, 30)], cells=(4, 2, 1), contrast=1.3)))
stone = noise_tile(52, [(76, 78, 80), (98, 100, 100), (120, 120, 118)], cells=(4, 2, 1), contrast=1.3)
stone[(fbm(S, S, 520, (4, 2)) > 0.6)] *= 0.6  # moss/dirt
put(52, ps1(stone))
sf = ramp(fbm(T, T, 530, (8, 4)), [(88, 90, 92), (108, 110, 110), (126, 126, 124)])
sfi = Image.fromarray(sf.astype(np.uint8)); d = ImageDraw.Draw(sfi)
d.ellipse([14, 18, 24, 28], fill=(40, 40, 44)); d.ellipse([40, 18, 50, 28], fill=(40, 40, 44))
d.rectangle([20, 36, 44, 56], fill=(138, 138, 134)); d.rectangle([28, 37, 36, 43], fill=(46, 46, 50))
d.line([22, 50, 26, 53, 30, 50, 34, 53, 38, 50, 42, 53], fill=(46, 46, 50), width=2)
d.line([30, 2, 36, 14, 33, 22], fill=(60, 60, 62), width=1)
put(53, ps1(np.array(sfi, float)), low=False)

# flashlight beam: bright at v=0 fading to v=1, soft across u
beam = np.zeros((T, T, 3))
u = np.abs(xx6 - 31.5) / 32
v = yy6 / 63
bv = np.clip(1 - u, 0, 1) ** 1.5 * (1 - v) ** 1.6
beam[:] = (bv * 255)[..., None]
put(54, beam, low=False)

ct = np.zeros((S, S, 3)); ct[:] = (190, 180, 160)
ct[(xx // 8) % 2 == 0] = (140, 30, 40)
ct[S - 4:, :] = (160, 120, 40)
put(55, ps1(ct * (0.85 + 0.2 * fbm(S, S, 55, (8, 4)))[..., None]))
put(56, ps1(noise_tile(56, [(30, 26, 26), (42, 36, 34), (52, 46, 42)], cells=(4, 2), contrast=1.0)))
bb = fur.copy()
bb[:, 15:17] = (30, 20, 14)
bb[(yy % 4 == 0) & (xx > 13) & (xx < 19)] = (180, 170, 150)  # stitches
put(57, ps1(bb))
put(58, ps1(noise_tile(58, [(10, 12, 14), (16, 18, 20), (22, 24, 26)], cells=(4, 2, 1), contrast=1.4)))
put(59, text_sign(64, 64, "ВЫХОД", (230, 240, 230), (30, 90, 50), FONT_C, 15, border=(200, 220, 200)), low=False)

os.makedirs(OUT + "/textures/game", exist_ok=True)
Image.fromarray(atlas, "RGBA").save(OUT + "/textures/game/atlas.png")

# ---------------------------------------------------------------- HUD sheet (256 x 64)
hud = Image.new("RGBA", (256, 64), (0, 0, 0, 0))
d = ImageDraw.Draw(hud)
heart = ["..XX...XX..", ".XXXX.XXXX.", "XXXXXXXXXXX", "XXXXXXXXXXX", "XXXXXXXXXXX", ".XXXXXXXXX.",
         "..XXXXXXX..", "...XXXXX...", "....XXX....", ".....X....."]
for idx, (fill, edge) in enumerate([((200, 40, 50), (90, 10, 20)), ((0, 0, 0, 0), (200, 190, 190))]):
    ox = idx * 24
    for y, row in enumerate(heart):
        for x, c in enumerate(row):
            if c != "X":
                continue
            px = [(ox + 1 + x * 2, 2 + y * 2)]
            edgey = (y == 0 or heart[y - 1][x] != "X" or y == len(heart) - 1 or heart[y + 1][x] != "X"
                     or x == 0 or row[x - 1] != "X" or x == len(row) - 1 or row[x + 1] != "X")
            col = edge if edgey else fill
            if len(col) == 3:
                col = col + (255,)
            if col[3] == 0:
                continue
            d.rectangle([px[0][0], px[0][1], px[0][0] + 1, px[0][1] + 1], fill=col)
    if idx == 0:
        d.rectangle([ox + 5, 5, ox + 7, 7], fill=(240, 140, 140, 255))
# slot frame 48x48 at (48,0)
d.rectangle([48, 0, 95, 47], outline=(200, 196, 190, 220), width=2)
d.rectangle([51, 3, 92, 44], outline=(90, 88, 86, 160), width=1)
# flashlight icon 32x32 at (96,0)
fl = [(104, 20, 116, 28), (116, 18, 124, 30)]
d.rectangle(fl[0], fill=(80, 80, 86, 255)); d.rectangle(fl[1], fill=(200, 170, 70, 255))
d.rectangle([124, 20, 126, 28], fill=(255, 250, 200, 255))
d.rectangle([107, 22, 110, 23], fill=(140, 140, 150, 255))
# fuse icon at (128,0)
d.rectangle([138, 6, 150, 26], fill=(230, 200, 80, 255)); d.rectangle([136, 4, 152, 7], fill=(180, 180, 186, 255))
d.rectangle([136, 25, 152, 28], fill=(180, 180, 186, 255)); d.rectangle([141, 12, 147, 19], fill=(255, 250, 200, 255))
# battery icon at (160,0)
d.rectangle([166, 8, 186, 26], fill=(40, 120, 60, 255)); d.rectangle([186, 13, 189, 21], fill=(200, 200, 200, 255))
d.rectangle([169, 11, 177, 23], fill=(120, 240, 150, 255))
# REC dot at (192,0)
d.ellipse([194, 2, 206, 14], fill=(220, 30, 30, 255))
os.makedirs(OUT + "/textures/gui", exist_ok=True)
hud.save(OUT + "/textures/gui/hud.png")

# ---------------------------------------------------------------- TV block textures (32 x 32)
def save32(name, arr):
    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB").save(OUT + "/textures/block/" + name + ".png")


os.makedirs(OUT + "/textures/block", exist_ok=True)
yy, xx = np.mgrid[0:32, 0:32]
wood_case = np.zeros((32, 32, 3))
wcn = fbm(32, 32, 300, (8, 4, 2))
for y in range(32):
    for x in range(32):
        wood_case[y, x] = np.array((92, 58, 34)) * (0.75 + 0.45 * wcn[y, (x * 2 + y // 3) % 32])
wood_case[(yy * 3 + xx // 4) % 9 == 0] *= 0.82
save32("crt_tv_side", ps1(wood_case))
front = np.zeros((32, 32, 3)); front[:] = (50, 48, 46)
front *= (0.85 + 0.2 * fbm(32, 32, 301, (8, 4)))[..., None]
front[0:2, :] = front[-2:, :] = front[:, 0:2] = front[:, -2:] = (34, 32, 30)
front[2:26, 1:25] = (26, 25, 24)    # bezel
front[3:25, 2:24] = (14, 16, 18)    # screen glass area (covered by the live picture)
for i, ky in enumerate((5, 11)):
    front[ky:ky + 4, 26:30] = (150, 146, 136); front[ky + 1:ky + 3, 27:29] = (90, 88, 84)
front[17:19, 26:30] = (40, 200, 60)  # power LED
front[21:29, 25:31] = (64, 62, 58)
for gy in (22, 24, 26, 28):
    front[gy, 26:30] = (30, 28, 26)   # speaker grill
save32("crt_tv_front", ps1(front))
top = wood_case.copy(); top *= 0.92
save32("crt_tv_top", ps1(top))
cons = np.zeros((32, 32, 3)); cons[:] = (176, 172, 166)
cons *= (0.9 + 0.15 * fbm(32, 32, 302, (8, 4)))[..., None]
cons[12:20, 4:12] = (80, 80, 86); cons[14:18, 6:10] = (110, 110, 120)
cons[13:16, 20:23] = (40, 40, 44); cons[17:20, 24:27] = (40, 40, 44)
cons[4:6, 4:28] = (120, 116, 110)
cons[26:28, 6:10] = (200, 30, 40)
save32("crt_console", ps1(cons))
dark = np.zeros((32, 32, 3)); dark[:] = (28, 26, 26)
dark *= (0.85 + 0.25 * fbm(32, 32, 303, (8, 4)))[..., None]
save32("crt_tv_back", ps1(dark))
ant = np.zeros((32, 32, 3)); ant[:] = (150, 150, 156)
ant[::4, :] = (110, 110, 116)
save32("crt_antenna", ps1(ant))
print("textures written to", OUT)

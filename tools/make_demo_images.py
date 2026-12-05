#!/usr/bin/env python3
"""Draws synthetic demo photos (no real people) for the README screenshot tests.

Writes JPEGs plus faces.json (normalized face boxes) into
app/src/test/resources/demo/.
"""
import json
import math
import os
import random

from PIL import Image, ImageDraw, ImageFilter

W, H = 1600, 1200
SS = 2  # supersampling factor for smooth edges
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "test", "resources", "demo")


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def sky(d, top, bottom):
    for y in range(H * SS):
        d.line([(0, y), (W * SS, y)], fill=lerp(top, bottom, y / (H * SS)))


def mountains(d, color, base, peaks, rnd, dx=0):
    pts = [(0, H * SS)]
    for i in range(peaks + 1):
        x = (i / peaks) * W * SS + dx
        y = base * SS - rnd.uniform(80, 320) * SS * (1 if i % 2 else 0.4)
        pts.append((x, y))
    pts.append((W * SS, H * SS))
    d.polygon(pts, fill=color)


def person(d, cx, ground, s, jacket, hair, eyes_open=True, smile=True, hat=None, glasses=False):
    """Draws a flat-style person; returns the face box in pixels (unscaled)."""
    S = SS
    cx, ground, s = cx * S, ground * S, s * S
    shoulders = ground - 1.15 * s
    d.rounded_rectangle([cx - 0.5 * s, shoulders, cx + 0.5 * s, ground + 40 * S], radius=0.28 * s, fill=jacket)
    d.rectangle([cx - 0.07 * s, shoulders - 0.06 * s, cx + 0.07 * s, shoulders + 0.05 * s], fill=(224, 172, 140))
    r = 0.3 * s
    hy = shoulders - r * 0.95
    d.ellipse([cx - r, hy - r, cx + r, hy + r], fill=(241, 194, 160))
    # hair
    d.chord([cx - r * 1.05, hy - r * 1.1, cx + r * 1.05, hy + r * 0.6], 180, 360, fill=hair)
    if hat:
        d.chord([cx - r * 1.08, hy - r * 1.35, cx + r * 1.08, hy + r * 0.2], 180, 360, fill=hat)
        d.rounded_rectangle([cx - r * 1.1, hy - r * 0.62, cx + r * 1.1, hy - r * 0.38], radius=r * 0.1, fill=lerp(hat, (255, 255, 255), 0.35))
    ey = hy + r * 0.05
    for side in (-1, 1):
        ex = cx + side * r * 0.38
        if eyes_open:
            d.ellipse([ex - r * 0.08, ey - r * 0.1, ex + r * 0.08, ey + r * 0.1], fill=(45, 35, 30))
        else:
            d.arc([ex - r * 0.13, ey - r * 0.1, ex + r * 0.13, ey + r * 0.08], 20, 160, fill=(45, 35, 30), width=int(r * 0.05))
        if glasses:
            d.ellipse([ex - r * 0.22, ey - r * 0.2, ex + r * 0.22, ey + r * 0.2], outline=(60, 70, 60), width=int(r * 0.05))
    if glasses:
        d.line([cx - r * 0.16, ey, cx + r * 0.16, ey], fill=(60, 70, 60), width=int(r * 0.05))
    for side in (-1, 1):
        d.ellipse([cx + side * r * 0.55 - r * 0.1, hy + r * 0.3, cx + side * r * 0.55 + r * 0.1, hy + r * 0.45], fill=(240, 160, 150))
    my = hy + r * 0.45
    if smile:
        d.arc([cx - r * 0.3, my - r * 0.25, cx + r * 0.3, my + r * 0.2], 10, 170, fill=(150, 60, 55), width=int(r * 0.07))
    else:
        d.line([cx - r * 0.15, my, cx + r * 0.15, my], fill=(150, 60, 55), width=int(r * 0.06))
    return [(cx - r) / S, (hy - r * 1.1) / S, (cx + r) / S, (hy + r) / S]


def finish(img, name, faces, meta):
    img = img.resize((W, H), Image.LANCZOS).filter(ImageFilter.GaussianBlur(0.4))
    img.save(os.path.join(OUT, name), quality=88)
    meta[name] = [[round(f[0] / W, 4), round(f[1] / H, 4), round(f[2] / W, 4), round(f[3] / H, 4)] for f in faces]


def trip_photo(name, meta, dx, child_eyes, adult_eyes, smile):
    img = Image.new("RGB", (W * SS, H * SS))
    d = ImageDraw.Draw(img)
    sky(d, (126, 180, 230), (232, 222, 210))
    d.ellipse([(1250 + dx) * SS, 140 * SS, (1390 + dx) * SS, 280 * SS], fill=(255, 236, 190))
    rnd = random.Random(7)
    mountains(d, (138, 160, 186), 640, 6, rnd, dx * SS)
    mountains(d, (98, 128, 112), 820, 9, rnd, dx * SS * 1.3)
    d.rectangle([0, 900 * SS, W * SS, H * SS], fill=(122, 150, 92))
    faces = [
        person(d, 640 + dx * 1.6, 1240, 560, (52, 72, 92), (92, 62, 40), adult_eyes, smile),
        person(d, 1010 + dx * 1.6, 1240, 400, (232, 92, 52), (210, 170, 100), child_eyes, smile, hat=(70, 110, 160), glasses=True),
    ]
    finish(img, name, faces, meta)


def lake_photo(name, meta, dx, rnd_seed):
    img = Image.new("RGB", (W * SS, H * SS))
    d = ImageDraw.Draw(img)
    sky(d, (250, 180, 120), (250, 226, 196))
    d.ellipse([(700 + dx) * SS, 420 * SS, (900 + dx) * SS, 620 * SS], fill=(255, 210, 150))
    rnd = random.Random(rnd_seed)
    mountains(d, (120, 100, 120), 640, 7, rnd, dx * SS)
    d.rectangle([0, 640 * SS, W * SS, H * SS], fill=(90, 110, 150))
    for i in range(14):
        y = (680 + i * 36) * SS
        d.line([(200 + i * 30) * SS + dx * SS, y, (1400 - i * 25) * SS + dx * SS, y], fill=(250, 200, 150), width=3 * SS)
    finish(img, name, [], meta)


def simple_scene(name, meta, top, bottom, ground, seed, extra=None):
    img = Image.new("RGB", (W * SS, H * SS))
    d = ImageDraw.Draw(img)
    sky(d, top, bottom)
    rnd = random.Random(seed)
    if extra == "beach":
        d.rectangle([0, 620 * SS, W * SS, 860 * SS], fill=(70, 150, 190))
        d.rectangle([0, 860 * SS, W * SS, H * SS], fill=ground)
        d.ellipse([1100 * SS, 150 * SS, 1300 * SS, 350 * SS], fill=(255, 240, 180))
    elif extra == "forest":
        d.rectangle([0, 900 * SS, W * SS, H * SS], fill=ground)
        for i in range(12):
            x = rnd.uniform(0, W) * SS
            h = rnd.uniform(400, 800) * SS
            d.polygon([(x, 950 * SS - h), (x - 120 * SS, 950 * SS), (x + 120 * SS, 950 * SS)], fill=(40 + i * 3, 90 + i * 4, 60))
    elif extra == "city":
        for i in range(16):
            x = i * 100 * SS
            h = rnd.uniform(300, 800) * SS
            d.rectangle([x, H * SS - h, x + 90 * SS, H * SS], fill=(40, 44, 70))
            for wy in range(int(H * SS - h + 30 * SS), H * SS, 60 * SS):
                for wx in (x + 15 * SS, x + 50 * SS):
                    if rnd.random() < 0.5:
                        d.rectangle([wx, wy, wx + 22 * SS, wy + 28 * SS], fill=(250, 210, 120))
    finish(img, name, [], meta)


def main():
    os.makedirs(OUT, exist_ok=True)
    meta = {}
    trip_photo("trip_1.jpg", meta, 0, child_eyes=False, adult_eyes=True, smile=False)
    trip_photo("trip_2.jpg", meta, 18, child_eyes=True, adult_eyes=True, smile=True)
    trip_photo("trip_3.jpg", meta, 34, child_eyes=True, adult_eyes=False, smile=True)
    trip_photo("trip_4.jpg", meta, -22, child_eyes=True, adult_eyes=True, smile=False)
    trip_photo("trip_5.jpg", meta, 50, child_eyes=True, adult_eyes=True, smile=True)
    lake_photo("lake_1.jpg", meta, 0, 3)
    lake_photo("lake_2.jpg", meta, 40, 3)
    simple_scene("beach.jpg", meta, (140, 200, 240), (220, 236, 245), (236, 214, 170), 1, "beach")
    simple_scene("forest.jpg", meta, (190, 214, 200), (236, 240, 226), (86, 110, 70), 2, "forest")
    simple_scene("city.jpg", meta, (30, 30, 60), (90, 70, 110), (20, 20, 30), 4, "city")
    with open(os.path.join(OUT, "faces.json"), "w") as f:
        json.dump(meta, f, indent=1)


if __name__ == "__main__":
    main()

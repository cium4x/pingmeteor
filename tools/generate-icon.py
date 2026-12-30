#!/usr/bin/env python3
"""Render ikon PingMeteor (legacy mipmap + pratinjau) dari geometri yang
sama dengan drawable/ic_launcher_background.xml & ic_launcher_foreground.xml.

Motif: kepala meteor emas berekor garis toska/emas + busur sinyal ping
toska, di atas gradien diagonal hijau zamrud gelap. Kanvas acuan 108x108 (adaptive
icon); area yang tampil di launcher adalah potongan tengah 72x72,
jadi ikon legacy/pratinjau memakai potongan tengah itu agar tampilan
sama dengan adaptive icon.
"""
import math
import os

import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
PREVIEW = os.path.join(ROOT, "..", "your_files", "Ikon-PingMeteor.png")

BG_A = (0x06, 0x3B, 0x2E)   # #063B2E
BG_B = (0x0B, 0x6B, 0x4F)   # #0B6B4F
GOLD = (0xE7, 0xC4, 0x6A)   # #E7C46A
TEAL = (0x35, 0xD0, 0xBA)   # #35D0BA
CREAM = (0xFF, 0xF7, 0xE0)  # #FFF7E0

SS = 8  # supersampling terhadap koordinat 108


def render_full():
    """Gambar ikon penuh 108x108 (diskala SS) tanpa mask."""
    n = 108 * SS
    yy, xx = np.mgrid[0:n, 0:n]
    t = (xx + yy) / (2 * (n - 1))
    img = np.zeros((n, n, 3), dtype=np.uint8)
    for c in range(3):
        img[:, :, c] = (BG_A[c] + (BG_B[c] - BG_A[c]) * t).astype(np.uint8)
    im = Image.fromarray(img, "RGB").convert("RGBA")
    d = ImageDraw.Draw(im)

    def P(x, y):
        return (x * SS, y * SS)

    def arc(cx, cy, r, width, color):
        # Celah di bawah: dari sudut 130 derajat searah jarum jam ke 50.
        # Lebar garis PIL tumbuh ke dalam dari kotak batas, jadi kotak
        # diperbesar setengah lebar agar garis terpusat di radius r
        # seperti stroke vektor Android.
        R = r + width / 2
        d.arc([P(cx - R, cy - R), P(cx + R, cy + R)], 130, 50,
              fill=color + (255,), width=int(width * SS))
        for ang in (130, 50):  # ujung membulat
            ex = cx + r * math.cos(math.radians(ang))
            ey = cy + r * math.sin(math.radians(ang))
            d.ellipse([P(ex - width / 2, ey - width / 2),
                       P(ex + width / 2, ey + width / 2)],
                      fill=color + (255,))

    def dot(cx, cy, r, color):
        d.ellipse([P(cx - r, cy - r), P(cx + r, cy + r)],
                  fill=color + (255,))

    def line(pts, width, color):
        d.line([P(*q) for q in pts], fill=color + (255,),
               width=int(width * SS), joint="curve")
        for q in (pts[0], pts[-1]):
            dot(q[0], q[1], width / 2, color)

    def bump(x0, y0, x1, y1, width, color):
        # Garis atas + setengah lingkaran kanan + garis bawah (lengkung B).
        r = (y1 - y0) / 2
        cx = x1
        cy = (y0 + y1) / 2
        line([(x0, y0), (cx, y0)], width, color)
        R = r + width / 2
        d.arc([P(cx - R, cy - R), P(cx + R, cy + R)], -90, 90,
              fill=color + (255,), width=int(width * SS))
        line([(cx, y1), (x0, y1)], width, color)

    # Ekor meteor: tiga garis memudar ke kiri atas.
    line([(60, 36), (35, 22.5)], 6, TEAL)
    line([(57, 45), (30, 34)], 4.5, TEAL)
    line([(61, 53), (38, 45)], 3.5, GOLD)

    # Kepala meteor emas + inti krem terang.
    dot(68, 44, 10, GOLD)
    dot(68, 44, 5, CREAM)

    # Busur sinyal ping kiri bawah: seperempat lingkaran dari titik (34,74).
    for r in (13.5, 7):
        R = r + 5 / 2
        d.arc([P(34 - R, 74 - R), P(34 + R, 74 + R)], -90, 0,
              fill=TEAL + (255,), width=int(5 * SS))
        for ang in (-90, 0):
            ex = 34 + r * math.cos(math.radians(ang))
            ey = 74 + r * math.sin(math.radians(ang))
            dot(ex, ey, 5 / 2, TEAL)
    dot(34, 74, 3, TEAL)

    # Bintang kecil krem.
    dot(82, 26, 2, CREAM)
    dot(78, 67.5, 1.5, CREAM)
    return im


def visible(im):
    """Potongan tengah 72x72 dari kanvas 108 (area tampil launcher)."""
    lo, hi = 18 * SS, 90 * SS
    return im.crop((lo, lo, hi, hi))


def squircle_mask(size, exponent=4.5):
    yy, xx = np.mgrid[0:size, 0:size]
    x = (xx - (size - 1) / 2) / (size / 2)
    y = (yy - (size - 1) / 2) / (size / 2)
    inside = (np.abs(x) ** exponent + np.abs(y) ** exponent) <= 1.0
    return Image.fromarray((inside * 255).astype(np.uint8), "L")


def main():
    vis = visible(render_full())

    # Ikon legacy per densitas (48dp dasar).
    for folder, px in [("mipmap-mdpi", 48), ("mipmap-hdpi", 72),
                       ("mipmap-xhdpi", 96), ("mipmap-xxhdpi", 144),
                       ("mipmap-xxxhdpi", 192)]:
        out_dir = os.path.join(RES, folder)
        os.makedirs(out_dir, exist_ok=True)
        out = os.path.join(out_dir, "ic_launcher.png")
        # Palet 256 warna: jauh lebih kecil, cukup untuk ikon legacy.
        vis.resize((px, px), Image.LANCZOS).convert("RGB") \
            .quantize(colors=256).save(out, optimize=True)
        print(out, px)

    # Pratinjau 512x512 bermask squircle, latar transparan.
    big = vis.resize((512 * 4, 512 * 4), Image.LANCZOS)
    big.putalpha(squircle_mask(512 * 4))
    preview = big.resize((512, 512), Image.LANCZOS)
    os.makedirs(os.path.dirname(PREVIEW), exist_ok=True)
    preview.save(os.path.normpath(PREVIEW), optimize=True)
    print(os.path.normpath(PREVIEW), 512)


if __name__ == "__main__":
    main()

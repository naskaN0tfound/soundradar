#!/usr/bin/env python3
"""Draws the original SoundRadar icons.

Every icon is described on a 48x48 grid, drawn 8x larger, then downsampled for smooth edges.
Icons are white with a dark rim so the game can tint them with any category color.

Run from the project root:  python3 tools/generate_icons.py   (needs Pillow)
"""
import math
import os
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter

SIZE = 48
SCALE = 8
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "soundradar", "textures")


class Pen:
    def __init__(self):
        self.mask = Image.new("L", (SIZE * SCALE, SIZE * SCALE), 0)
        self.draw = ImageDraw.Draw(self.mask)

    @staticmethod
    def _pts(points):
        return [(x * SCALE, y * SCALE) for x, y in points]

    def poly(self, points, fill=255):
        self.draw.polygon(self._pts(points), fill=fill)

    def ellipse(self, cx, cy, rx, ry, fill=255):
        self.draw.ellipse([(cx - rx) * SCALE, (cy - ry) * SCALE, (cx + rx) * SCALE, (cy + ry) * SCALE], fill=fill)

    def rect(self, x0, y0, x1, y1, radius=0.0, fill=255):
        self.draw.rounded_rectangle([x0 * SCALE, y0 * SCALE, x1 * SCALE, y1 * SCALE], radius=radius * SCALE, fill=fill)

    def line(self, points, width, fill=255):
        """A polyline with round caps and joints."""
        self.draw.line(self._pts(points), fill=fill, width=int(width * SCALE), joint="curve")
        for x, y in points:
            self.ellipse(x, y, width / 2, width / 2, fill)

    def arc(self, cx, cy, radius, start, end, width, fill=255):
        steps = 40
        pts = []
        for i in range(steps + 1):
            a = math.radians(start + (end - start) * i / steps)
            pts.append((cx + radius * math.cos(a), cy + radius * math.sin(a)))
        self.line(pts, width, fill)

    def rotated_ellipse(self, cx, cy, rx, ry, degrees, fill=255):
        a = math.radians(degrees)
        pts = []
        for i in range(48):
            t = math.tau * i / 48
            x, y = rx * math.cos(t), ry * math.sin(t)
            pts.append((cx + x * math.cos(a) - y * math.sin(a), cy + x * math.sin(a) + y * math.cos(a)))
        self.poly(pts, fill)


def footsteps(p):
    for cx, cy, tilt in ((15.5, 17, -10), (32.5, 26, 10)):
        p.rotated_ellipse(cx, cy, 6.2, 9.2, tilt)
        dx = -math.sin(math.radians(tilt)) * 14
        dy = math.cos(math.radians(tilt)) * 14
        p.rotated_ellipse(cx + dx, cy + dy, 4.6, 3.8, tilt)


def hostile(p):
    p.poly([(5, 4), (17, 13), (12, 21)])
    p.poly([(43, 4), (31, 13), (36, 21)])
    p.ellipse(24, 24, 15, 14)
    p.rect(15, 30, 33, 42, radius=4)
    p.poly([(13, 19), (22, 24), (21, 28), (15, 27)], fill=0)
    p.poly([(35, 19), (26, 24), (27, 28), (33, 27)], fill=0)
    for x in (19.5, 24, 28.5):
        p.line([(x, 36), (x, 43)], 1.8, fill=0)


def passive(p):
    p.ellipse(24, 33, 11, 9)
    p.ellipse(15, 31, 4.5, 6)
    p.ellipse(33, 31, 4.5, 6)
    p.rotated_ellipse(9, 20, 4.4, 5.8, -25)
    p.rotated_ellipse(18.5, 11.5, 4.6, 6.2, -8)
    p.rotated_ellipse(29.5, 11.5, 4.6, 6.2, 8)
    p.rotated_ellipse(39, 20, 4.4, 5.8, 25)


def player(p):
    p.ellipse(24, 14, 9, 9)
    p.ellipse(24, 40, 17, 15)
    p.rect(0, 43, 48, 48, fill=0)


def combat(p):
    for flip in (False, True):
        def m(x, y):
            return (48 - x, y) if flip else (x, y)
        p.poly([m(5, 5), m(13, 7), m(34, 30), m(30, 34), m(7, 13)])
        p.line([m(25, 37), m(37, 25)], 4.5)
        p.line([m(32, 32), m(40, 40)], 5)
        p.ellipse(*m(41, 41), 3.6, 3.6)


def projectile(p):
    p.line([(9, 39), (34, 14)], 4.5)
    p.poly([(44, 4), (40, 22), (26, 8)])
    for offset in (0, 7):
        p.line([(9 + offset, 39 - offset), (4 + offset, 36 - offset)], 3.4)
        p.line([(9 + offset, 39 - offset), (12 + offset, 44 - offset)], 3.4)


def explosion(p):
    points = []
    radii = [23, 11, 19, 10, 22, 11, 18, 10, 23, 11, 19, 10, 21, 11, 18, 10]
    for i, radius in enumerate(radii):
        a = math.tau * i / len(radii) - math.pi / 2
        points.append((24 + radius * math.cos(a), 24 + radius * math.sin(a)))
    p.poly(points)
    p.ellipse(24, 24, 5.5, 5.5, fill=0)


def block_break(p):
    p.line([(10, 40), (30, 20)], 5.5)
    head = [(12, 8), (22, 5.5), (31, 8), (37, 13), (41, 20), (43, 31), (37, 23), (31, 18), (25, 13), (19, 10)]
    p.poly(head)
    p.line([(36, 37), (41, 42)], 3.2)
    p.line([(28, 39), (29, 45)], 3.2)
    p.line([(39, 33), (45, 34)], 3.2)


def block_place(p):
    top = [(20, 9), (35, 16.5), (20, 24), (5, 16.5)]
    left = [(5, 20), (18.5, 27), (18.5, 43), (5, 36)]
    right = [(21.5, 27), (35, 20), (35, 36), (21.5, 43)]
    for face in (top, left, right):
        p.poly(face)
    p.ellipse(37, 36, 10, 10, fill=0)
    p.line([(37, 30), (37, 42)], 4)
    p.line([(31, 36), (43, 36)], 4)


def chest(p):
    p.rect(6, 9, 42, 26, radius=9)
    p.rect(6, 18, 42, 40, radius=3)
    p.line([(6, 22), (42, 22)], 2.6, fill=0)
    p.rect(19, 17, 29, 30, radius=2, fill=0)
    p.rect(21.5, 19.5, 26.5, 27.5, radius=1.5)
    p.line([(13, 27), (13, 37)], 2.2, fill=0)
    p.line([(35, 27), (35, 37)], 2.2, fill=0)


def door(p):
    p.line([(9, 43), (9, 7), (38, 7), (38, 43)], 3.6)
    p.poly([(12, 10), (31, 14), (31, 45), (12, 41)])
    p.ellipse(27, 29, 2.3, 2.3, fill=0)


def mechanism(p):
    teeth = 8
    points = []
    for i in range(teeth):
        base = math.tau * i / teeth
        for offset, radius in ((-0.30, 15), (-0.17, 21.5), (0.17, 21.5), (0.30, 15)):
            a = base + offset * (math.tau / teeth) * 1.6
            points.append((24 + radius * math.cos(a), 24 + radius * math.sin(a)))
    p.poly(points)
    p.ellipse(24, 24, 16, 16)
    p.ellipse(24, 24, 7, 7, fill=0)


def water(p):
    p.poly([(24, 3), (37, 24), (11, 24)])
    p.ellipse(24, 30, 14.5, 14.5)
    p.arc(24, 30, 8.5, 100, 170, 3.2, fill=0)


def lava_fire(p):
    p.poly([(25, 3), (31, 13), (35, 19), (38, 14), (41, 25), (41, 32), (36, 41), (29, 45), (19, 45), (11, 40),
            (7, 31), (9, 22), (15, 15), (16, 23), (21, 17), (24, 10)])
    p.poly([(24, 24), (30, 33), (30, 38), (27, 42), (21, 42), (18, 38), (18, 33)], fill=0)


def vehicle(p):
    p.poly([(4, 13), (44, 13), (38, 33), (10, 33)])
    p.line([(4, 13), (44, 13)], 4)
    p.line([(13, 19), (35, 19)], 3, fill=0)
    for x in (15, 33):
        p.ellipse(x, 38, 6.4, 6.4, fill=0)
        p.ellipse(x, 38, 5, 5)
        p.ellipse(x, 38, 1.8, 1.8, fill=0)


def elytra(p):
    for flip in (False, True):
        def m(x, y):
            return (48 - x, y) if flip else (x, y)
        p.poly([m(22.5, 9), m(14, 8), m(7, 14), m(3, 26), m(3, 43), m(9, 35), m(12, 40), m(16, 32), m(20, 36),
                m(22.5, 24)])
        p.line([m(19, 14), m(10, 24)], 2.2, fill=0)


def pickup(p):
    def sparkle(cx, cy, r, waist):
        p.poly([(cx, cy - r), (cx + waist, cy - waist), (cx + r, cy), (cx + waist, cy + waist), (cx, cy + r),
                (cx - waist, cy + waist), (cx - r, cy), (cx - waist, cy - waist)])
    sparkle(19, 28, 17, 4.6)
    sparkle(36, 12, 10, 2.8)
    sparkle(39, 37, 6, 1.8)


def consume(p):
    p.ellipse(17.5, 28, 12.5, 14)
    p.ellipse(29, 28, 12.5, 14)
    p.ellipse(23.5, 13, 4, 4, fill=0)
    p.line([(23.5, 17), (25, 6)], 3.2)
    p.rotated_ellipse(33, 8, 7.5, 3.8, -28)
    for x, y, r in ((42, 22, 5), (43, 30, 4.6)):
        p.ellipse(x, y, r, r, fill=0)


def music(p):
    p.ellipse(13, 37, 7.5, 6)
    p.ellipse(35, 33, 7.5, 6)
    p.line([(19, 36), (19, 11)], 3.6)
    p.line([(41, 32), (41, 7)], 3.6)
    p.poly([(17.2, 8), (42.8, 4), (42.8, 13), (17.2, 17)])


def environment(p):
    outline = []
    for i in range(33):
        t = i / 32
        outline.append((8 + 34 * t - 13 * math.sin(math.pi * t), 40 - 34 * t - 13 * math.sin(math.pi * t)))
    for i in range(32, -1, -1):
        t = i / 32
        outline.append((8 + 34 * t + 13 * math.sin(math.pi * t), 40 - 34 * t + 13 * math.sin(math.pi * t)))
    p.poly(outline)
    p.line([(11, 37), (34, 14)], 2.4, fill=0)
    p.line([(5, 43), (12, 36)], 3.4)


def other(p):
    p.poly([(4, 17), (12, 17), (24, 6), (24, 42), (12, 31), (4, 31)])
    p.arc(23, 24, 9, -48, 48, 3.8)
    p.arc(23, 24, 17, -52, 52, 3.8)


def chevron_up(p):
    p.line([(10, 31), (24, 17), (38, 31)], 8)


def chevron_down(p):
    p.line([(10, 17), (24, 31), (38, 17)], 8)


ICONS = [footsteps, hostile, passive, player, combat, projectile, explosion, block_break, block_place, chest, door,
         mechanism, water, lava_fire, vehicle, elytra, pickup, consume, music, environment, other]


def render(shape):
    pen = Pen()
    shape(pen)
    mask = pen.mask
    # Dark rim: the shape grown by 2.25 grid units, so light tints stay readable on a bright sky.
    rim = mask.filter(ImageFilter.MaxFilter(int(2.25 * SCALE) * 2 + 1)).filter(ImageFilter.GaussianBlur(SCALE * 0.5))
    rim = rim.point(lambda v: v * 190 // 255)
    alpha = ImageChops.lighter(mask, rim)
    # Color is white inside the shape and black in the rim.
    value = mask
    image = Image.merge("RGBA", (value, value, value, alpha))
    return image.resize((SIZE, SIZE), Image.LANCZOS)


def write(image, *parts):
    path = os.path.join(*parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    image.save(path, optimize=True)
    # Linear filtering, so scaled icons stay smooth.
    with open(path + ".mcmeta", "w", encoding="utf-8") as fh:
        fh.write('{"texture": {"blur": true, "clamp": true}}\n')


def mod_icon():
    size = 512
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle([0, 0, size - 1, size - 1], radius=96, fill=(20, 24, 36, 255))
    box = [96, 96, 416, 416]
    draw.arc(box, 0, 360, fill=(255, 255, 255, 40), width=10)
    draw.arc(box, 245, 295, fill=(255, 255, 255, 255), width=30)
    draw.arc(box, 5, 55, fill=(255, 70, 85, 255), width=30)
    draw.arc(box, 150, 200, fill=(255, 210, 63, 255), width=30)
    for dx in (-1, 1):
        draw.line([256 + dx * 18, 256, 256 + dx * 52, 256], fill=(255, 255, 255, 255), width=14)
        draw.line([256, 256 + dx * 18, 256, 256 + dx * 52], fill=(255, 255, 255, 255), width=14)
    return image.resize((128, 128), Image.LANCZOS)


def main():
    images = []
    for shape in ICONS + [chevron_up, chevron_down]:
        image = render(shape)
        write(image, OUT, "icon", shape.__name__ + ".png")
        images.append(image)
    assets = os.path.dirname(OUT)
    mod_icon().save(os.path.join(assets, "icon.png"), optimize=True)

    if len(sys.argv) > 1:  # Optional contact sheet for review: pass an output path.
        columns, cell = 6, 56
        rows = (len(images) + columns - 1) // columns
        sheet = Image.new("RGBA", (columns * cell, rows * cell), (88, 116, 150, 255))
        for i, image in enumerate(images):
            sheet.alpha_composite(image, (i % columns * cell + 4, i // columns * cell + 4))
        sheet.resize((sheet.width * 3, sheet.height * 3), Image.LANCZOS).save(sys.argv[1])
    print(f"wrote {len(images)} icons to {OUT}")


if __name__ == "__main__":
    main()

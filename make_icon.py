# -*- coding: utf-8 -*-
"""
统一隧道启动器 —— 图标（v5.0.0 系统风）

白底 + 蓝色圆角方块 + 两条白色隧道线，无渐变、无光晕、无刻度环、无星芒。
输出文件名与目录结构保持与旧版完全一致：5 密度 × 4 PNG + 2 个 adaptive XML + 预览图。
"""
from PIL import Image, ImageDraw
import os

BASE = 1536
OUT = os.environ.get('ICON_OUT', '.')
PREVIEW = '/data/workspace/UnifiedLauncher-icon.png'

BG = (244, 245, 247, 255)      # 浅灰白
BLUE = (47, 107, 237, 255)     # 标准蓝
WHITE = (255, 255, 255, 255)


def W(size, ratio):
    return int(size * ratio)


def tunnel(d, size, cx, cy, scale):
    """两条白色隧道线 + 右端箭头：一条线代表一条隧道。"""
    half = W(size, 0.20) * scale
    gap = W(size, 0.105) * scale
    thick = int(max(2, W(size, 0.030) * scale))
    for dy in (-gap, gap):
        y = int(cy + dy)
        x0, x1, x2 = int(cx - half), int(cx + half * 0.55), int(cx + half * 1.15)
        ah = int(thick * 1.8)
        d.line((x0, y, x1, y), fill=WHITE, width=thick)
        d.polygon([(x1, y - ah), (x2, y), (x1, y + ah)], fill=WHITE)


def art(size, square, adaptive):
    im = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    if square and not adaptive:
        # 方形启动器图标：浅底 + 蓝色圆角方块
        im.paste(Image.new('RGBA', (size, size), BG), (0, 0))
        d = ImageDraw.Draw(im)
        m = W(size, 0.105)
        r = W(size, 0.225)
        d.rounded_rectangle((m, m, size - m, size - m), radius=r, fill=BLUE)
    if adaptive:
        m = W(size, 0.20)
        r = W(size, 0.20)
        d.rounded_rectangle((m, m, size - m, size - m), radius=r, fill=BLUE)
    elif not square:
        # 圆形图标：浅底 + 蓝色圆盘
        im.paste(Image.new('RGBA', (size, size), BG), (0, 0))
        d = ImageDraw.Draw(im)
        m = W(size, 0.105)
        d.ellipse((m, m, size - m, size - m), fill=BLUE)
    cx = cy = size / 2.0
    tunnel(d, size, cx, cy, 0.72 if adaptive else 1.0)
    return im


def mask_round(size):
    m = Image.new('L', (size, size), 0)
    ImageDraw.Draw(m).ellipse((0, 0, size - 1, size - 1), fill=255)
    return m


def main():
    square = art(BASE, True, False)
    round_full = square.copy()
    round_full.putalpha(mask_round(BASE))
    fg = art(BASE, False, True)
    bgimg = Image.new('RGBA', (BASE, BASE), BG)

    for prefix, n in [('mdpi', 48), ('hdpi', 72), ('xhdpi', 96),
                      ('xxhdpi', 144), ('xxxhdpi', 192)]:
        d = os.path.join(OUT, 'res', 'mipmap-' + prefix)
        os.makedirs(d, exist_ok=True)
        square.resize((n, n), Image.LANCZOS).save(os.path.join(d, 'ic_launcher.png'))
        round_full.resize((n, n), Image.LANCZOS).save(os.path.join(d, 'ic_launcher_round.png'))
        fg.resize((n, n), Image.LANCZOS).save(os.path.join(d, 'ic_launcher_foreground.png'))
        bgimg.resize((n, n), Image.LANCZOS).save(os.path.join(d, 'ic_launcher_background.png'))

    v26 = os.path.join(OUT, 'res', 'mipmap-anydpi-v26')
    os.makedirs(v26, exist_ok=True)
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
           '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
           '    <background android:drawable="@mipmap/ic_launcher_background" />\n'
           '    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n'
           '</adaptive-icon>\n')
    for name in ('ic_launcher.xml', 'ic_launcher_round.xml'):
        open(os.path.join(v26, name), 'w', encoding='utf-8').write(xml)

    square.resize((512, 512), Image.LANCZOS).save(PREVIEW)
    print('icon written ->', os.path.join(OUT, 'res'), '| preview', PREVIEW)


if __name__ == '__main__':
    main()

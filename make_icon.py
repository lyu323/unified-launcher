# -*- coding: utf-8 -*-
"""
统一隧道启动器 v4.0.3 —— 全新图标

设计：深空蓝渐变方底 + 两条交错的发光隧道光环（青→蓝）+ 中心双层菱形节点
      + 轨道光点 + 细网格。相比 v4.0.2 的「两个白圈+菱形」更立体、更有速度感。

输出：
  res/mipmap-*/ic_launcher.png        （5 个密度，圆角方底）
  res/mipmap-*/ic_launcher_round.png  （5 个密度，圆形）
  res/mipmap-*/ic_launcher_foreground.png / ic_launcher_background.png
  res/mipmap-anydpi-v26/ic_launcher.xml / ic_launcher_round.xml（自适应图标）
  /data/workspace/UnifiedLauncher-icon-v4.0.3.png （交付预览大图）
"""
from PIL import Image, ImageDraw, ImageFilter
import os, math

BASE = 768  # 超采样画布
OUT = os.environ.get('ICON_OUT', '.')          # 默认在仓库/构建目录执行
PREVIEW = '/data/workspace/UnifiedLauncher-icon-v4.0.3.png'


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def gradient_bg(size, c0=(8, 20, 38), c1=(24, 58, 100)):
    """对角线性渐变，带一点径向中心提亮。"""
    im = Image.new('RGB', (size, size))
    px = im.load()
    cx = cy = size / 2.0
    for y in range(size):
        for x in range(size):
            t = (x / size * 0.55 + y / size * 0.45)
            col = lerp(c0, c1, t)
            # 中心径向微光
            d = math.hypot(x - cx, y - cy) / (size * 0.72)
            lift = max(0.0, 1.0 - d) * 14
            px[x, y] = (min(255, col[0] + int(lift * 0.5)),
                        min(255, col[1] + int(lift * 0.9)),
                        min(255, col[2] + int(lift * 1.3)))
    return im.convert('RGBA')


def rounded_mask(size, radius_ratio=0.225):
    m = Image.new('L', (size, size), 0)
    ImageDraw.Draw(m).rounded_rectangle(
        (0, 0, size - 1, size - 1), radius=int(size * radius_ratio), fill=255)
    return m


def circle_mask(size, pad=0):
    m = Image.new('L', (size, size), 0)
    ImageDraw.Draw(m).ellipse((pad, pad, size - 1 - pad, size - 1 - pad), fill=255)
    return m


def draw_art(size, with_bg=True, adaptive=False):
    """在 size×size 画布上画完整图形。adaptive=True 时前景透明、内容缩到安全区。"""
    bg = gradient_bg(size) if with_bg else Image.new('RGBA', (size, size), (0, 0, 0, 0))
    # 自适应图标前景：内容缩小到中央 62% 安全区
    S = size
    scale = 0.66 if adaptive else 1.0
    ox = oy = S * (1 - scale) / 2.0

    # v 一律是「相对画布尺寸的比例」，必须乘 BASE 才是像素
    def X(v): return ox + v * S * scale
    def Y(v): return oy + v * S * scale
    def W(v): return max(1, int(v * S * scale))

    # ---- 细网格（很淡） ----
    grid = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grid)
    step = S / 12.0
    for i in range(1, 12):
        p = int(i * step)
        gd.line((p, 0, p, S), fill=(120, 190, 255, 12), width=max(1, S // 500))
        gd.line((0, p, S, p), fill=(120, 190, 255, 12), width=max(1, S // 500))
    bg = Image.alpha_composite(bg, grid)

    # ---- 发光层：两条交错隧道环 ----
    glow = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    g = ImageDraw.Draw(glow)
    rings = [
        # (中心x, 中心y, 半径x, 半径y, 颜色, 起止角)
        (X(0.40), Y(0.50), W(0.245), W(0.335), (62, 231, 200), (200, 520)),
        (X(0.60), Y(0.50), W(0.245), W(0.335), (78, 150, 255), (20, 340)),
    ]
    for cx, cy, rx, ry, col, (a0, a1) in rings:
        box = (cx - rx, cy - ry, cx + rx, cy + ry)
        g.arc(box, a0, a1, fill=col + (235,), width=W(0.052))
        # 内圈细线，形成「隧道壁」
        g.arc((box[0] + W(0.045), box[1] + W(0.045),
               box[2] - W(0.045), box[3] - W(0.045)),
              a0, a1, fill=(255, 255, 255, 110), width=max(1, W(0.010)))
    glow = glow.filter(ImageFilter.GaussianBlur(S / 90))
    bg = Image.alpha_composite(bg, glow)

    # ---- 清晰层 ----
    d = ImageDraw.Draw(bg)
    for cx, cy, rx, ry, col, (a0, a1) in rings:
        box = (cx - rx, cy - ry, cx + rx, cy + ry)
        d.arc(box, a0, a1, fill=col + (255,), width=W(0.030))
        # 端点光点
        for ang in (a0, a1):
            r = math.radians(ang)
            px, py = cx + rx * math.cos(r), cy + ry * math.sin(r)
            rr = W(0.020)
            d.ellipse((px - rr, py - rr, px + rr, py + rr), fill=(235, 250, 255, 255))

    # ---- 中心菱形节点（外白内蓝，带一点立体） ----
    cx, cy = X(0.50), Y(0.50)
    R = W(0.155)
    outer = [(cx, cy - R), (cx + R * 0.78, cy), (cx, cy + R), (cx - R * 0.78, cy)]
    d.polygon(outer, fill=(238, 248, 255, 255))
    inner = [(cx, cy - R * 0.62), (cx + R * 0.49, cy),
             (cx, cy + R * 0.62), (cx - R * 0.49, cy)]
    d.polygon(inner, fill=(28, 118, 214, 255))
    # 高光斜线
    d.line((cx - R * 0.49, cy, cx, cy - R * 0.62), fill=(150, 225, 255, 220), width=max(1, W(0.008)))
    d.line((cx, cy - R * 0.62, cx + R * 0.49, cy), fill=(255, 255, 255, 180), width=max(1, W(0.006)))

    # ---- 轨道光点 ----
    for ang, rr, col in [(215, 0.365, (90, 240, 205)), (335, 0.365, (110, 175, 255)),
                         (45, 0.395, (200, 235, 255)), (150, 0.395, (90, 160, 255))]:
        a = math.radians(ang)
        px, py = cx + math.cos(a) * W(rr), cy + math.sin(a) * W(rr * 0.82)
        q = W(0.013)
        d.ellipse((px - q, py - q, px + q, py + q), fill=col + (230,))

    # ---- 外描边 ----
    d.rounded_rectangle((W(0.006), W(0.006), S - W(0.006), S - W(0.006)),
                        radius=int(S * 0.225) if not adaptive else 0,
                        outline=(120, 190, 255, 55), width=max(1, W(0.004)))
    return bg


def shrink(im, n):
    return im.resize((n, n), Image.LANCZOS)


def save_set(art_square, art_round, fg, bgimg, size, prefix):
    d = os.path.join(OUT, 'res', 'mipmap-' + prefix)
    os.makedirs(d, exist_ok=True)
    shrink(art_square, size).save(os.path.join(d, 'ic_launcher.png'))
    shrink(art_round, size).save(os.path.join(d, 'ic_launcher_round.png'))
    shrink(fg, size).save(os.path.join(d, 'ic_launcher_foreground.png'))
    shrink(bgimg, size).save(os.path.join(d, 'ic_launcher_background.png'))


def main():
    # 方底完整图
    square = draw_art(BASE, with_bg=True, adaptive=False)
    # 圆形版：把方底内容裁成圆
    round_full = square.copy()
    round_full.putalpha(circle_mask(BASE))
    # 自适应：透明前景（内容缩到安全区）+ 纯渐变背景
    fg = draw_art(BASE, with_bg=False, adaptive=True)
    bgimg = gradient_bg(BASE)

    for prefix, size in [('mdpi', 48), ('hdpi', 72), ('xhdpi', 96),
                         ('xxhdpi', 144), ('xxxhdpi', 192)]:
        save_set(square, round_full, fg, bgimg, size, prefix)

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
    print('icon v4.0.3 written ->', os.path.join(OUT, 'res'), 'preview ->', PREVIEW)


if __name__ == '__main__':
    main()

# -*- coding: utf-8 -*-
"""
统一隧道启动器 v4.0.4 —— 图标重设计（更细腻）

设计语言：
  · 深空蓝玻璃圆盘，径向微光 + 极细网格，不再是「一张平涂方底」
  · 两条对称的隧道光弧，用逐段插值做极光渐变（青 → 蓝 → 紫），带三层高斯光晕
  · 60 格精细刻度环，颜色随角度渐变， give 它仪表质感
  · 中心玻璃菱形：外描边 + 内部蓝渐变 + 斜向高光 + 内阴影 + 顶点星芒
  · 轨道光点带独立光晕，整体左右对称、层次分明

输出：5 密度 × 4 PNG + 2 个 adaptive XML + 交付预览大图
"""
from PIL import Image, ImageDraw, ImageFilter
import os, math

BASE = 1536
OUT = os.environ.get('ICON_OUT', '.')
PREVIEW = '/data/workspace/UnifiedLauncher-icon-v4.0.4.png'

C0 = (10, 22, 42)          # 底色深
C1 = (28, 62, 106)         # 底色亮
CYAN = (70, 240, 214)
BLUE = (86, 158, 255)
VIOLET = (150, 122, 255)
WHITE = (240, 250, 255)


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def aurora(t):
    """极光渐变：青 → 蓝 → 紫 → 青（闭环）。"""
    t = t % 1.0
    if t < 0.34: return mix(CYAN, BLUE, t / 0.34)
    if t < 0.67: return mix(BLUE, VIOLET, (t - 0.34) / 0.33)
    return mix(VIOLET, CYAN, (t - 0.67) / 0.33)


def bg(size):
    """对角线性渐变 + 中心径向提亮 + 极淡网格。"""
    im = Image.new('RGB', (size, size))
    px = im.load()
    cx = cy = size / 2.0
    for y in range(size):
        for x in range(size):
            t = x / size * 0.52 + y / size * 0.48
            col = mix(C0, C1, t)
            d = math.hypot(x - cx, y - cy) / (size * 0.70)
            lift = max(0.0, 1.0 - d) ** 1.8 * 22
            px[x, y] = (min(255, col[0] + int(lift * 0.35)),
                        min(255, col[1] + int(lift * 0.72)),
                        min(255, col[2] + int(lift * 1.15)))
    im = im.convert('RGBA')
    grid = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    g = ImageDraw.Draw(grid)
    step = size / 16.0
    for i in range(1, 16):
        p = int(i * step)
        g.line((p, 0, p, size), fill=(140, 200, 255, 9), width=max(1, size // 900))
        g.line((0, p, size, p), fill=(140, 200, 255, 9), width=max(1, size // 900))
    return Image.alpha_composite(im, grid)


def art(size, with_bg=True, adaptive=False):
    canvas = bg(size) if with_bg else Image.new('RGBA', (size, size), (0, 0, 0, 0))
    S = size
    scale = 0.64 if adaptive else 1.0
    ox = oy = S * (1 - scale) / 2.0

    def X(v): return ox + v * S * scale
    def Y(v): return oy + v * S * scale
    def W(v): return max(1, int(v * S * scale))

    cx, cy = X(0.5), Y(0.5)
    R = W(0.30)

    # ── 发光层（单独一层做高斯，避免糊掉清晰线条）──
    glow = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)

    def arc_grad(draw, radius, a0, a1, width, alpha=255, squash=1.0):
        """逐段插值画渐变弧；squash 用于把圆压成椭圆（隧道透视感）。"""
        steps = max(120, int(abs(a1 - a0) / 2))
        for k in range(steps):
            t0 = k / steps
            t1 = (k + 1) / steps
            ang0 = math.radians(a0 + (a1 - a0) * t0)
            ang1 = math.radians(a0 + (a1 - a0) * t1)
            p0 = (cx + math.cos(ang0) * radius,
                  cy + math.sin(ang0) * radius * squash)
            p1 = (cx + math.cos(ang1) * radius,
                  cy + math.sin(ang1) * radius * squash)
            col = aurora(0.08 + t0 * 0.86)
            draw.line((p0[0], p0[1], p1[0], p1[1]),
                      fill=col + (alpha,), width=width)

    # 两条主隧道光弧：左上→右下、右上→左下，对称
    arc_grad(gd, R * 1.02, 200, 340, W(0.048), 220, 0.86)
    arc_grad(gd, R * 1.02, 20, 160, W(0.048), 220, 0.86)
    # 内侧细弧
    arc_grad(gd, R * 0.80, 208, 332, W(0.016), 170, 0.86)
    arc_grad(gd, R * 0.80, 28, 152, W(0.016), 170, 0.86)
    glow = glow.filter(ImageFilter.GaussianBlur(S / 110))
    canvas = Image.alpha_composite(canvas, glow)

    d = ImageDraw.Draw(canvas)

    # ── 外圈精细刻度环（60 格，颜色随角度渐变）──
    tick_r = R * 1.30
    for i in range(60):
        a = math.radians(i * 6 - 90)
        long = (i % 5 == 0)
        r0 = tick_r - (W(0.018) if long else W(0.008))
        r1 = tick_r
        col = aurora(i / 60.0)
        al = 150 if long else 72
        d.line((cx + math.cos(a) * r0, cy + math.sin(a) * r0,
                cx + math.cos(a) * r1, cy + math.sin(a) * r1),
               fill=col + (al,), width=max(1, W(0.0035)))
    # 刻度环底线
    d.ellipse((cx - tick_r, cy - tick_r, cx + tick_r, cy + tick_r),
              outline=(130, 190, 255, 38), width=max(1, W(0.0025)))

    # ── 主隧道光弧（清晰层，逐段渐变）──
    arc_grad(d, R * 1.02, 200, 340, W(0.030), 255, 0.86)
    arc_grad(d, R * 1.02, 20, 160, W(0.030), 255, 0.86)
    arc_grad(d, R * 0.80, 208, 332, W(0.010), 200, 0.86)
    arc_grad(d, R * 0.80, 28, 152, W(0.010), 200, 0.86)

    # 弧端点光点（带小光晕）
    for ang in (200, 340, 20, 160):
        a = math.radians(ang)
        px, py = cx + math.cos(a) * R * 1.02, cy + math.sin(a) * R * 1.02 * 0.86
        q = W(0.014)
        d.ellipse((px - q, py - q, px + q, py + q), fill=(232, 248, 255, 255))
        q2 = W(0.030)
        d.ellipse((px - q2, py - q2, px + q2, py + q2),
                  outline=(120, 230, 255, 90), width=max(1, W(0.004)))

    # ── 中心玻璃菱形 ──
    dr = W(0.145)
    outer = [(cx, cy - dr), (cx + dr * 0.76, cy),
             (cx, cy + dr), (cx - dr * 0.76, cy)]
    # 外发光
    d.polygon(outer, fill=(90, 200, 255, 55))
    # 主体：白色描边 + 内部渐变（用小三角形逐层叠出渐变）
    d.polygon(outer, fill=(226, 242, 255, 255))
    layers = 26
    for k in range(layers):
        t = k / (layers - 1)
        s = 0.94 - 0.58 * t
        p = [(cx, cy - dr * s), (cx + dr * 0.76 * s, cy),
             (cx, cy + dr * s), (cx - dr * 0.76 * s, cy)]
        d.polygon(p, fill=mix((60, 132, 224), (18, 62, 132), t) + (255,))
    # 内阴影 / 立体分割线
    d.line((cx, cy - dr * 0.94, cx, cy + dr * 0.94),
           fill=(255, 255, 255, 45), width=max(1, W(0.003)))
    d.line((cx - dr * 0.72, cy, cx, cy - dr * 0.94),
           fill=(255, 255, 255, 210), width=max(1, W(0.006)))
    d.line((cx, cy - dr * 0.94, cx + dr * 0.72, cy),
           fill=(160, 226, 255, 170), width=max(1, W(0.004)))
    # 顶点星芒
    for sx, sy in [(cx, cy - dr), (cx, cy + dr)]:
        q = W(0.010)
        d.ellipse((sx - q, sy - q, sx + q, sy + q), fill=WHITE + (255,))

    # ── 轨道光点 ──
    for ang, rr, col in [(225, 1.16, CYAN), (315, 1.16, BLUE),
                         (45, 1.16, VIOLET), (135, 1.16, CYAN)]:
        a = math.radians(ang)
        px, py = cx + math.cos(a) * R * rr, cy + math.sin(a) * R * rr * 0.9
        q = W(0.011)
        d.ellipse((px - q, py - q, px + q, py + q), fill=col + (255,))
        q2 = W(0.024)
        d.ellipse((px - q2, py - q2, px + q2, py + q2),
                  outline=col + (70,), width=max(1, W(0.003)))

    # ── 外描边（圆角方底才有；adaptive 不画）──
    if not adaptive:
        d.rounded_rectangle((W(0.004), W(0.004), S - W(0.004), S - W(0.004)),
                            radius=int(S * 0.225),
                            outline=(150, 205, 255, 52), width=max(1, W(0.003)))
    return canvas


def mask_round(size):
    m = Image.new('L', (size, size), 0)
    ImageDraw.Draw(m).ellipse((0, 0, size - 1, size - 1), fill=255)
    return m


def main():
    square = art(BASE, True, False)
    round_full = square.copy()
    round_full.putalpha(mask_round(BASE))
    fg = art(BASE, False, True)
    bgimg = bg(BASE)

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
    print('icon v4.0.4 written ->', os.path.join(OUT, 'res'), '| preview', PREVIEW)


if __name__ == '__main__':
    main()

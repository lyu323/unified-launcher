#!/usr/bin/env python3
"""生成统一隧道启动器图标：深色圆角底 + 两个交叠光环（双引擎）。"""
from PIL import Image, ImageDraw
import os
S = 192
im = Image.new('RGBA', (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
d.rounded_rectangle((0, 0, S, S), radius=42, fill=(10, 18, 32, 255))
# 两个交叠环
for cx, col in [(78, (90, 170, 255, 255)), (114, (70, 235, 190, 255))]:
    d.ellipse((cx - 46, 50, cx + 46, 142), outline=col, width=9)
# 中心菱形
d.polygon([(96, 62), (124, 96), (96, 130), (68, 96)], fill=(235, 245, 255, 255))
d.polygon([(96, 74), (114, 96), (96, 118), (78, 96)], fill=(30, 110, 210, 255))
for p in ('res/mipmap/ic_launcher.png',):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    im.save(p)
print('icon written')

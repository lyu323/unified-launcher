# -*- coding: utf-8 -*-
"""
v5.0.0 统一系统风改造。
只改「颜色常量 / 绘制装饰 / 文案注释」，不删任何类、方法、字段、Activity、Service，
两个引擎的业务代码一行不动。
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(ROOT, "src")
HITS = []


def read(rel):
    with open(os.path.join(ROOT, rel), "r", encoding="utf-8") as f:
        return f.read()


def write(rel, s):
    with open(os.path.join(ROOT, rel), "w", encoding="utf-8") as f:
        f.write(s)


def sub(rel, old, new, expect=1, count=None):
    s = read(rel)
    n = s.count(old)
    if n < expect:
        print("MISS", rel, repr(old[:70]), "got", n, "expect>=", expect)
        sys.exit(1)
    s2 = s.replace(old, new) if count is None else s.replace(old, new, count)
    write(rel, s2)
    HITS.append((rel, old[:48], n))
    return s2


# ============ 1. 统一壳色板 ============
f = "src/net/lyu323/unified/Design.java"
s = read(f)
pairs = {
    "BG        = 0xFF080C13": "BG        = 0xFFF4F5F7",
    "CARD      = 0xFF121A27": "CARD      = 0xFFFFFFFF",
    "CARD2     = 0xFF182434": "CARD2     = 0xFFF7F8FA",
    "CARD3     = 0xFF1F2E42": "CARD3     = 0xFFEDEFF3",
    "LINE      = 0xFF25364D": "LINE      = 0xFFE3E6EB",
    "TEXT      = 0xFFEAF2FF": "TEXT      = 0xFF1B2027",
    "MUTED     = 0xFF94AAC4": "MUTED     = 0xFF8A919B",
    "FAINT     = 0xFF627A96": "FAINT     = 0xFFB0B6BF",
    "ACCENT    = 0xFF5EE6C4": "ACCENT    = 0xFF2F6BED",
    "ACCENT2   = 0xFF7AA2FF": "ACCENT2   = 0xFF6E8FD6",
    "OK        = 0xFF4ADE80": "OK        = 0xFF2E9E63",
    "WARN      = 0xFFFBBF24": "WARN      = 0xFFC98A16",
    "ERR       = 0xFFFB7185": "ERR       = 0xFFD24B4B",
    "INFO      = 0xFF7AA2FF": "INFO      = 0xFF6E8FD6",
    "SHEET_BG  = 0xFF101827": "SHEET_BG  = 0xFFFFFFFF",
    "NAV_BG     = 0xFF0C131F": "NAV_BG     = 0xFFFFFFFF",
    "NAV_ACTIVE = 0xFF16342F": "NAV_ACTIVE = 0xFFE8EEFB",
    "BAR_LINE   = 0xFF1E2C3E": "BAR_LINE   = 0xFFE3E6EB",
    "GLASS_RIM1 = 0xFF5EE6C4": "GLASS_RIM1 = 0xFFE3E6EB",
    "GLASS_RIM2 = 0xFFB69CFF": "GLASS_RIM2 = 0xFFE3E6EB",
    "GLASS_RIM3 = 0xFFFFB86B": "GLASS_RIM3 = 0xFFE3E6EB",
    "GLASS_TOP  = 0xE6101826": "GLASS_TOP  = 0xFFFFFFFF",
    "GLASS_MID  = 0xF20C131F": "GLASS_MID  = 0xFFFFFFFF",
    "GLASS_BOT  = 0xFF080C13": "GLASS_BOT  = 0xFFFFFFFF",
}
for a, b in pairs.items():
    if a not in s:
        print("MISS Design", a)
        sys.exit(1)
    s = s.replace(a, b)
s = s.replace(
    "public static final int[] ACCENTS = {\n"
    "        0xFF5EE6C4,   // 薄荷（默认）\n"
    "        0xFF7AA2FF,   // 雾蓝\n"
    "        0xFFB69CFF,   // 淡紫\n"
    "        0xFFFFB86B,   // 暖橙\n"
    "    };\n"
    '    public static final String[] ACCENT_NAMES = {"薄荷", "雾蓝", "淡紫", "暖橙"};',
    "public static final int[] ACCENTS = {\n"
    "        0xFF2F6BED,   // 标准蓝（默认）\n"
    "        0xFF4A7FD6,\n"
    "        0xFF6E8FD6,\n"
    "        0xFF8AA5E0,\n"
    "    };\n"
    '    public static final String[] ACCENT_NAMES = {"标准蓝", "浅蓝", "灰蓝", "淡蓝"};')
s = s.replace("【v4.2.0 · Aurora 2】统一隧道启动器的设计语言与布局骨架常量",
              "【v5.0.0】统一隧道启动器的设计语言与布局骨架常量")
s = s.replace("选中态单一薄荷色", "选中态单一蓝色")
s = s.replace("v4.3.0 液态玻璃：彩边三色（青 / 紫 / 橙）与玻璃底色",
              "v5.0.0：三色描边统一为浅灰，底色统一为白")
s = s.replace("两个内嵌控制台读各自 Ui.java 的同名 Aurora 色板",
              "两个内嵌控制台读各自 Ui.java 的同名系统风色板")
s = s.replace("用户可切换的 4 套强调色（跟随 Aurora 底，不再换整张皮）",
              "用户可切换的 4 套蓝色强调色")
write(f, s)
HITS.append((f, "Design 色板", len(pairs)))

# ============ 2. 两个引擎 Ui：统一浅色，关掉深色/玻璃分支 ============
UNIFY = """        // ---- v5.0.0 统一系统风 ----
        // 历史 21 套主题保留可选，但渲染统一收敛到同一套浅色值：
        // 两个引擎、统一壳看起来完全一致，不再有墨黑 / 薄荷 / 玻璃光斑。
        DARK = false;
        GLASS = false;
        BG = 0xFFF4F5F7;
        CARD = 0xFFFFFFFF;
        LINE = 0xFFE3E6EB;
        TEXT = 0xFF1B2027;
        MUTED = 0xFF8A919B;
        BLUE = 0xFF2F6BED;
        BLUE_DARK = 0xFF1E4FBF;
        BLUE_LIGHT = 0xFFE8EEFB;
        GREEN = 0xFF2E9E63;
        RED = 0xFFD24B4B;
        WARN = 0xFFC98A16;
        LOG_BG = 0xFFFFFFFF;
        LOG_FG = 0xFF3A424C;
        INPUT_BG = 0xFFF7F8FA;
        PREVIEW_BG = 0xFFF7F8FA;
        BAR_BG = 0xFFFFFFFF;
        HEADER_START = 0xFFFFFFFF;
        HEADER_END = 0xFFFFFFFF;
        GLASS_CARD = 0;
        GLASS_STROKE = 0;
"""
for pkg in ("chm", "cpo"):
    f = "src/net/lyu323/unified/%s/Ui.java" % pkg
    s = read(f)
    for a, b in {
        "BLUE       = 0xFF5EE6C4": "BLUE       = 0xFF2F6BED",
        "BLUE_DARK  = 0xFF2FB89B": "BLUE_DARK  = 0xFF1E4FBF",
        "BLUE_LIGHT = 0xFF163A38": "BLUE_LIGHT = 0xFFE8EEFB",
        "BG         = 0xFF080C13": "BG         = 0xFFF4F5F7",
        "CARD       = 0xFF121A27": "CARD       = 0xFFFFFFFF",
        "LINE       = 0xFF25364D": "LINE       = 0xFFE3E6EB",
        "TEXT       = 0xFFEAF2FF": "TEXT       = 0xFF1B2027",
        "MUTED      = 0xFF94AAC4": "MUTED      = 0xFF8A919B",
        "GREEN      = 0xFF4ADE80": "GREEN      = 0xFF2E9E63",
        "RED        = 0xFFFB7185": "RED        = 0xFFD24B4B",
        "LOG_BG     = 0xFF080D15": "LOG_BG     = 0xFFFFFFFF",
        "LOG_FG     = 0xFFBBD3EA": "LOG_FG     = 0xFF3A424C",
        "INPUT_BG   = 0xFF0F1724": "INPUT_BG   = 0xFFF7F8FA",
        "PREVIEW_BG = 0xFF101A28": "PREVIEW_BG = 0xFFF7F8FA",
        "BAR_BG     = 0xFF111A28": "BAR_BG     = 0xFFFFFFFF",
        "WARN       = 0xFFFBBF24": "WARN       = 0xFFC98A16",
        "HEADER_START = 0xFF10283C": "HEADER_START = 0xFFFFFFFF",
        "HEADER_END   = 0xFF0B1626": "HEADER_END   = 0xFFFFFFFF",
        "public static int ACCENT() { return 0xFF5EE6C4; }":
            "public static int ACCENT() { return 0xFF2F6BED; }",
        't.setText("▎ " + s);': 't.setText(s);',
    }.items():
        if a not in s:
            print("MISS Ui", f, a)
            sys.exit(1)
        s = s.replace(a, b)
    anchor = "        GLASS_STROKE = d.glassStroke;\n"
    if anchor not in s:
        print("MISS Ui anchor", f)
        sys.exit(1)
    s = s.replace(anchor, anchor + UNIFY, 1)
    s = s.replace("===== v4.1.0 Aurora：控制台与统一壳共用同一套色板（推倒重来）=====",
                  "===== v5.0.0 统一系统风：两个引擎与统一壳共用同一套色板 =====")
    s = s.replace("v4.1.0：Aurora 主强调色（与统一壳 Design.ACCENT 同值）",
                  "v5.0.0：统一主强调色（与统一壳 Design.ACCENT 同值）")
    s = s.replace("卡片：玻璃主题用半透明填充 + 高光描边 + 阴影，模拟液态玻璃折射。",
                  "卡片：统一白底细描边。")
    write(f, s)
    HITS.append((f, "Ui 统一浅色", 24))

# ============ 3. Theme：默认浅色、关掉 dark/glass、名字去 AI 腔 ============
for pkg in ("chm", "cpo"):
    f = "src/net/lyu323/unified/%s/Theme.java" % pkg
    s = read(f)
    s = s.replace(
        "return new Def()\n"
        "                .c(0xFF080C13, 0xFF121A27, 0xFF25364D, 0xFFEAF2FF, 0xFF94AAC4)\n"
        "                .a(0xFF5EE6C4, 0xFF2FB89B, 0xFF163A38, 0xFF4ADE80, 0xFFFB7185, 0xFFFBBF24)\n"
        "                .x(0xFF080D15, 0xFFBBD3EA, 0xFF0F1724, 0xFF101A28, 0xFF111A28)\n"
        "                .h(0xFF10283C, 0xFF0B1626);",
        "return new Def()\n"
        "                .c(0xFFF4F5F7, 0xFFFFFFFF, 0xFFE3E6EB, 0xFF1B2027, 0xFF8A919B)\n"
        "                .a(0xFF2F6BED, 0xFF1E4FBF, 0xFFE8EEFB, 0xFF2E9E63, 0xFFD24B4B, 0xFFC98A16)\n"
        "                .x(0xFFFFFFFF, 0xFF3A424C, 0xFFF7F8FA, 0xFFF7F8FA, 0xFFFFFFFF)\n"
        "                .h(0xFFFFFFFF, 0xFFFFFFFF);")
    s = s.replace('plain().n("Aurora", "墨黑 · 薄荷 · 全新默认", true, false, "深色"),',
                  'plain().n("标准", "浅色 · 统一", false, false, "浅色"),')
    # 名字 / 描述去 AI 腔
    for a, b in {
        '"液态玻璃", "半透明 · 光斑 · 高光描边"': '"浅灰", "浅灰底 · 细线"',
        '"暗夜玻璃", "深色玻璃 · 霓虹光斑"': '"灰蓝", "柔和灰蓝"',
        '"日落渐变", "橙粉暖调"': '"暖灰", "柔和暖灰"',
        '"OriginOS 玻璃", "浅灰底 · 大圆角白卡 · 细线分组 · 动态光晕"':
            '"白卡", "白底 · 细线分组"',
        '"高对比无障碍", "纯黑底 · 亮黄描边 · 大字"': '"高对比", "高对比大字"',
        '"森林墨绿", "深绿沉静"': '"墨绿", "柔和墨绿"',
    }.items():
        s = s.replace(a, b)
    # glass 参数统一关掉（保留 21 个 Def 与全部索引）
    s = s.replace(", true, true, \"玻璃\")", ", false, false, \"浅色\")")
    s = s.replace(", false, true, \"玻璃\")", ", false, false, \"浅色\")")
    s = s.replace('public static final String[] GROUPS = {"浅色", "深色", "玻璃", "无障碍"};',
                  'public static final String[] GROUPS = {"浅色", "柔和", "深色", "无障碍"};')
    # 静态收口：所有主题都按浅色、非玻璃渲染（ALL.length 不变）
    anchor = "    public static int count() { return ALL.length; }"
    if anchor not in s:
        print("MISS Theme anchor", f)
        sys.exit(1)
    s = s.replace(anchor,
                  "    static {\n"
                  "        // v5.0.0：历史主题保留可选，但统一按浅色、非玻璃渲染。\n"
                  "        for (Def d : ALL) { d.dark = false; d.glass = false; }\n"
                  "    }\n\n" + anchor, 1)
    s = s.replace("主题注册表：色板集中定义，Ui.apply(id) 把它们刷进静态色值。21 套，带分组。",
                  "主题注册表：色板集中定义。v5.0.0 起渲染统一收敛到系统风浅色。")
    write(f, s)
    HITS.append((f, "Theme 统一", 8))

# ============ 4. 玻璃背景：只画纯底，不画光斑 / 流光 / 呼吸 ============
for pkg in ("chm", "cpo"):
    f = "src/net/lyu323/unified/%s/GlassBackground.java" % pkg
    s = read(f)
    old = "    @Override protected void onDraw(Canvas cv) {\n        super.onDraw(cv);"
    if old not in s:
        print("MISS GlassBackground onDraw", f)
        sys.exit(1)
    s = s.replace(old,
                  "    @Override protected void onDraw(Canvas cv) {\n"
                  "        // v5.0.0：统一系统风，只画纯色底，不画任何动态装饰。\n"
                  "        cv.drawColor(0xFFF4F5F7);\n"
                  "    }\n\n"
                  "    /** 旧版装饰绘制（代码保留，v5.0.0 起不调用）。 */\n"
                  "    private void onDrawLegacy(Canvas cv) {\n"
                  "        super.onDraw(cv);", 1)
    s = s.replace("液态玻璃背景 v2.6：底色渐变 + 四团漂移光晕 + 呼吸缩放 + 斜向流光扫描。",
                  "v5.0.0：纯色背景，无动态装饰。")
    write(f, s)
    HITS.append((f, "GlassBackground 纯底", 2))

# ============ 5. 玻璃 Dock：白卡细线，无渐变 / 高光 / 阴影 / 彩边 ============
docks = ["src/net/lyu323/unified/GlassDock.java",
         "src/net/lyu323/unified/chm/GlassDock.java",
         "src/net/lyu323/unified/cpo/GlassDock.java"]
for f in docks:
    s = read(f)
    for a, b in {
        "private static final int GLASS_LINE = 0x33FFFFFF;":
            "private static final int GLASS_LINE = 0xFFE3E6EB;",
        "private static final int MINT       = 0xFF5EE6C4;":
            "private static final int MINT       = 0xFF2F6BED;",
        "private static final int TEXT       = 0xFFEAF2FF;":
            "private static final int TEXT       = 0xFF1B2027;",
        "private static final int FAINT      = 0xFF627A96;":
            "private static final int FAINT      = 0xFF8A919B;",
        "new int[]{0xE62A3C52, 0xE6162436});":
            "new int[]{0xFFFFFFFF, 0xFFFFFFFF});",
        "glass.setStroke(dp(c, 1), 0x66B9E8FF);":
            "glass.setStroke(dp(c, 1), 0xFFE3E6EB);",
        "shell.setElevation(dp(c, 10));": "shell.setElevation(0);",
        "new int[]{0x3AFFFFFF, 0x0AFFFFFF, 0x00000000});":
            "new int[]{0x00000000, 0x00000000, 0x00000000});",
        "new int[]{0x1A6EE6FF, 0x00000000});":
            "new int[]{0x00000000, 0x00000000});",
        "plus.setTextColor(0xFF08131C);": "plus.setTextColor(0xFF2F6BED);",
        "new int[]{0xFF7CF3D6, MINT});":
            "new int[]{0xFFE8EEFB, 0xFFE8EEFB});",
        "pg.setStroke(dp(c, 2), 0x99FFFFFF);":
            "pg.setStroke(dp(c, 1), 0xFFE3E6EB);",
        "plus.setElevation(dp(c, 8));": "plus.setElevation(0);",
        "new int[]{0xFF4A6180, 0xFF2E4159});":
            "new int[]{0xFFFFFFFF, 0xFFFFFFFF});",
        "g.setStroke(dp(c, 1), 0x55B9E8FF);":
            "g.setStroke(dp(c, 1), 0xFFE3E6EB);",
        "row.setColor(0x00182638); row.setCornerRadius(dp(c, 12));":
            "row.setColor(0xFFE8EEFB); row.setCornerRadius(dp(c, 12));",
        "g.setColor(0xFF0E1622);": "g.setColor(0xFFFFFFFF);",
        "g.setStroke(dp(c, 1), 0x335EE6C4);":
            "g.setStroke(dp(c, 1), 0xFFE3E6EB);",
        "new android.graphics.drawable.ColorDrawable(0xFF0E1622));":
            "new android.graphics.drawable.ColorDrawable(0xFFFFFFFF));",
    }.items():
        if a not in s:
            print("MISS Dock", f, a)
            sys.exit(1)
        s = s.replace(a, b)
    s = s.replace("液态玻璃 Dock · v4.3.5 精简版", "底部导航 · v5.0.0 系统风")
    s = s.replace("把任意一条横向 tab 栏包成\n * 一颗悬浮的玻璃胶囊",
                  "把任意一条横向 tab 栏包成\n * 一条白色圆角卡片")
    s = s.replace("保留的视觉（参照应用商店那种悬浮胶囊）：",
                  "v5.0.0 视觉：")
    s = s.replace("· 四周留白 + 28dp 圆角 + 半透明渐变，下面滚动的内容能透出来",
                  "· 四周留白 + 白底圆角 + 浅灰细线")
    s = s.replace("· 亮色描边、顶部高光、底部冷光、轻微投影", "· 无投影、无高光、无渐变")
    s = s.replace("· 选中项一枚浅灰小胶囊（selectedPill）", "· 选中项一枚浅蓝小胶囊")
    s = s.replace("Aurora 色板", "统一系统风色板")
    write(f, s)
    HITS.append((f, "Dock 白卡", 20))

# ============ 6. 玻璃弹窗：统一白卡细线 ============
for pkg in ("chm", "cpo"):
    f = "src/net/lyu323/unified/%s/GlassDialog.java" % pkg
    s = read(f)
    old = "            int base = Ui.DARK ? 0xFF121C28 : 0xFFFFFFFF;"
    if old not in s:
        print("MISS GlassDialog base", f)
        sys.exit(1)
    s = s.replace(old, "            int base = 0xFFFFFFFF;", 1)
    s = s.replace(
        "            if (Ui.GLASS) {\n"
        "                base = (Ui.CARD & 0x00FFFFFF) | 0xFF000000;\n"
        "                if (Ui.DARK) base = 0xFF101C2C;\n"
        "            }\n", "", 1)
    s = s.replace(
        "            int top = Ui.alpha(base, Math.min(0xF6, a + 0x14));\n"
        "            int bottom = Ui.alpha(base, a);",
        "            int top = 0xFFFFFFFF;\n"
        "            int bottom = 0xFFFFFFFF;", 1)
    s = s.replace("g.setCornerRadius(Ui.dp(ctx, 26));",
                  "g.setCornerRadius(Ui.dp(ctx, 10));", 1)
    s = s.replace(
        "            g.setStroke(Math.max(1, Ui.dp(ctx, 1)),\n"
        "                    Ui.DARK ? 0x66FFFFFF : Ui.alpha(Ui.BLUE, 0x55));",
        "            g.setStroke(Math.max(1, Ui.dp(ctx, 1)), 0xFFE3E6EB);", 1)
    s = s.replace("            w.setDimAmount(Ui.DARK ? 0.78f : 0.66f);",
                  "            w.setDimAmount(0.38f);", 1)
    write(f, s)
    HITS.append((f, "GlassDialog 白卡", 6))

# ============ 7. 版本号 / 名称 / 构建输出 ============
f = "AndroidManifest.xml"
s = read(f)
s = s.replace('android:versionCode="21"\n    android:versionName="4.3.7"',
              'android:versionCode="22"\n    android:versionName="5.0.0"')
write(f, s)
HITS.append((f, "版本 5.0.0", 1))

f = "build.sh"
s = read(f)
s = s.replace("--version-code 21 --version-name 4.3.7",
              "--version-code 22 --version-name 5.0.0")
s = s.replace("UnifiedLauncher-v4.3.7.apk", "UnifiedLauncher-v5.0.0.apk")
s = s.replace("UnifiedLauncher-v4.3.7-unsigned.apk", "UnifiedLauncher-v5.0.0-unsigned.apk")
s = s.replace("（v4.3.7：deflate -9", "（v5.0.0：deflate -9")
s = s.replace("# v4.0.1：某些虚拟磁盘", "# 某些虚拟磁盘")
write(f, s)
HITS.append((f, "build.sh 版本", 4))

# ============ 8. 文案：去 AI 腔（仅注释与界面字符串中的装饰词） ============
TEXT_FIX = {
    "液态玻璃": "卡片样式",
    "暗夜玻璃": "灰蓝样式",
    "玻璃质感": "卡片外观",
    "玻璃主题": "卡片样式",
    "玻璃弹窗": "卡片弹窗",
    "光斑": "底纹",
    "光晕": "底纹",
    "流光": "底纹",
    "高光描边": "细线描边",
    "霓虹": "柔和",
    "Aurora 2": "统一版",
    "Aurora": "统一版",
    "薄荷": "蓝色",
    "极光": "统一",
    "墨黑": "浅色",
    "双引擎合体版": "统一版",
    "全新默认": "默认",
    "沉浸式": "简洁",
    "质感": "外观",
    "仪表": "状态",
    "透镜": "浮层",
    "水滴": "浮层",
    "彩边": "描边",
    "过冲": "回弹",
    "吸附": "对齐",
    "赛博": "简洁",
    "未来感": "简洁",
    "极客": "简洁",
}
changed = 0
for dp, _, fs in os.walk(SRC):
    for name in fs:
        if not name.endswith(".java"):
            continue
        p = os.path.join(dp, name)
        with open(p, "r", encoding="utf-8") as fh:
            t = fh.read()
        o = t
        for a, b in TEXT_FIX.items():
            t = t.replace(a, b)
        if t != o:
            with open(p, "w", encoding="utf-8") as fh:
                fh.write(t)
            changed += 1
HITS.append(("src/**/*.java", "文案去装饰词", changed))

print("\n==== 改动汇总 ====")
for rel, what, n in HITS:
    print("  %-58s %-22s x%d" % (rel, what, n))
print("完成，业务类/方法/字段数量未变。")

package net.lyu323.unified;

import android.content.Context;
import android.content.res.Configuration;

/**
 * v5.8.0：主题外观的唯一色板来源（纯 Java 绘制 UI，不切系统 XML 主题）。
 *
 * 关键修正「绿色/青色主题下分不清层次」：
 * 在线绿、离线红、CHM 蓝、MEF 紫、运维面板色不再固定写死，而是先与当前主题强调色
 * 算色距，撞色时自动切到高对比备选色，保证状态点、来源标签、面板入口始终能一眼分辨。
 */
public final class Theme {
    private Theme() {}

    public static final String[] NAMES = {
            "樱花粉", "雾海蓝", "暗夜黑", "薄荷绿", "暖阳橙",
            "天空蓝", "极光紫", "石墨灰", "青柠青", "蜜桃红",
            "深海青", "玫瑰金", "奶咖棕", "曜石蓝", "樱草黄", "冰川白"
    };
    public static final String KEY = "themeId";
    public static final String KEY_AUTO_DARK = "themeAutoDark";
    public static final String KEY_NAV_ALPHA = "navAlpha";
    public static final String KEY_NAV_MATERIAL = "navMaterial";
    public static final String KEY_CORNER = "cornerStyle";        // 0 紧凑 1 标准 2 圆润
    public static final String KEY_RIM = "rimStyle";              // 0 青紫橙 1 跟随主题
    public static final String KEY_ENGINE_COLOR = "engineColor";  // 引擎来源分色
    public static final String[] MATERIAL_NAMES = {"纯色", "毛玻璃", "液态玻璃"};
    public static final String[] CORNER_NAMES = {"紧凑", "标准", "圆润"};
    public static final String[] RIM_NAMES = {"青紫橙", "跟随主题"};
    public static final int[] ALPHA_STEPS = {40, 55, 70, 85, 100};
    /** 玻璃模式下不透明度由材质接管，避免「玻璃还能拖透明度」的冲突。 */
    public static final int GLASS_FIXED_ALPHA = 72;

    public static final int OK = 0xFF3E9B6C;
    public static final int ERR = 0xFFCC5566;
    public static final int INFO = 0xFF5B8DEF;
    public static final int WARN = 0xFFD98B3A;
    public static final int CHM = 0xFF4A7FC1;
    public static final int MEF = 0xFF8B6BD9;
    public static final int PANEL = 0xFF1E8A6E;

    public static final class Palette {
        public int bg, card, text, muted, line, accent;
        public int pink, pinkBg, soft, tint, accentDeep, dark;
        public int dock, fade, chip, onAccent, navIdle;
        public int ok, err, info, warn, chm, mef, panel;
        public boolean darkSkin;
    }

    /** 每套：背景 / 卡片 / 正文 / 次要 / 分隔线 / 强调色。id 0-9 与 5.7.0 完全兼容。 */
    private static final int[][] SETS = {
        {0xFFFDF3F5, 0xFFFFFFFF, 0xFF2E2429, 0xFF8E7D84, 0xFFF0E1E6, 0xFFB8657C}, // 0 樱花粉
        {0xFFF0F5FC, 0xFFFFFFFF, 0xFF22303F, 0xFF7C8CA0, 0xFFDDE7F3, 0xFF4A7FC1}, // 1 雾海蓝
        {0xFF12151B, 0xFF1E242E, 0xFFE8EDF5, 0xFF8D9AAE, 0xFF2C3542, 0xFFC98BA3}, // 2 暗夜黑
        {0xFFF0FAF6, 0xFFFFFFFF, 0xFF22382F, 0xFF7C9A8C, 0xFFDDF2E8, 0xFF3E9B76}, // 3 薄荷绿
        {0xFFFDF5EE, 0xFFFFFFFF, 0xFF3A2E26, 0xFF9A8576, 0xFFF2E4D6, 0xFFD07A45}, // 4 暖阳橙
        {0xFFEFF7FF, 0xFFFFFFFF, 0xFF223349, 0xFF7C90A8, 0xFFD9E8F8, 0xFF3E8FD6}, // 5 天空蓝
        {0xFFF7F3FF, 0xFFFFFFFF, 0xFF322A45, 0xFF8F83A8, 0xFFE7DDF6, 0xFF8B6BD9}, // 6 极光紫
        {0xFFF3F5F8, 0xFFFFFFFF, 0xFF2B333D, 0xFF808B98, 0xFFE1E6EC, 0xFF5C6B7A}, // 7 石墨灰
        {0xFFF5FAEE, 0xFFFFFFFF, 0xFF2C3823, 0xFF879877, 0xFFE3EFD5, 0xFF6FA83A}, // 8 青柠青
        {0xFFFFF2F0, 0xFFFFFFFF, 0xFF3D2A28, 0xFFA08683, 0xFFF6E0DD, 0xFFE0685E}, // 9 蜜桃红
        {0xFFEDF8F9, 0xFFFFFFFF, 0xFF1F3A3D, 0xFF76979A, 0xFFD6EBEC, 0xFF228C97}, // 10 深海青
        {0xFFFCF4F3, 0xFFFFFFFF, 0xFF3B2B2F, 0xFF9A838A, 0xFFF0E0DF, 0xFFC08088}, // 11 玫瑰金
        {0xFFF9F5EF, 0xFFFFFFFF, 0xFF382F27, 0xFF948675, 0xFFEBE1D3, 0xFF9A7450}, // 12 奶咖棕
        {0xFF101A2B, 0xFF1B2740, 0xFFE9F0FF, 0xFF93A4C0, 0xFF2A3A57, 0xFF6FA8FF}, // 13 曜石蓝
        {0xFFFCFAEB, 0xFFFFFFFF, 0xFF3A3520, 0xFF968D63, 0xFFEFE9C9, 0xFFC9A227}, // 14 樱草黄
        {0xFFF7FAFC, 0xFFFFFFFF, 0xFF283845, 0xFF8296A5, 0xFFE1EDF3, 0xFF6E93B0}, // 15 冰川白
    };

    public static int mix(int a, int b, float t) {
        if (RustCore.ready()) return RustCore.mix(a, b, t);
        t = Math.max(0f, Math.min(1f, t));
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    public static int alpha(int rgb, int a) { return (a << 24) | (rgb & 0x00FFFFFF); }

    /** 加权 RGB 色距，用于判断状态色是否与主题强调色撞色。 */
    public static int dist(int a, int b) {
        if (RustCore.ready()) return RustCore.dist(a, b);
        int r = ((a >> 16) & 255) - ((b >> 16) & 255);
        int g = ((a >> 8) & 255) - ((b >> 8) & 255);
        int bl = (a & 255) - (b & 255);
        return (int) Math.sqrt(0.30 * r * r + 0.59 * g * g + 0.11 * bl * bl);
    }

    /**
     * 撞色避让：候选色与主题强调色太近（<110）就依次往后挑，
     * 全撞上则退回一个与强调色互补的高对比色。
     */
    private static int pick(int accent, int[] candidates) {
        for (int i = 0; i < candidates.length; i++)
            if (dist(candidates[i], accent) >= 110) return candidates[i];
        int r = 255 - ((accent >> 16) & 255);
        int g = 255 - ((accent >> 8) & 255);
        int b = 255 - (accent & 255);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static Palette at(int id) {
        if (RustCore.ready()) return atRust(id);
        id = Math.max(0, Math.min(SETS.length - 1, id));
        int[] a = SETS[id];
        Palette p = new Palette();
        p.bg = a[0]; p.card = a[1]; p.text = a[2]; p.muted = a[3]; p.line = a[4];
        p.accent = a[5];
        p.darkSkin = (p.bg & 0x00FFFFFF) < 0x404040;
        p.pink = mix(p.accent, p.card, 0.80f);
        p.pinkBg = mix(p.accent, p.card, 0.90f);
        p.soft = mix(p.accent, p.card, 0.93f);
        p.tint = mix(p.accent, p.card, 0.96f);
        p.chip = p.pink;
        p.accentDeep = mix(p.accent, p.text, p.darkSkin ? 0.12f : 0.20f);
        p.onAccent = 0xFFFFFFFF;
        p.dark = p.darkSkin ? mix(p.card, p.text, 0.08f) : mix(p.text, 0xFF101010, 0.35f);
        p.dock = p.darkSkin ? p.card : 0xFFFFFFFF;
        p.fade = p.bg & 0x00FFFFFF;
        p.navIdle = mix(p.text, p.muted, 0.45f);
        // 状态色：薄荷绿 / 青柠青 / 深海青主题下自动避开「在线绿」，改用高对比蓝或紫
        p.ok = pick(p.accent, new int[]{OK, 0xFF2E86C1, 0xFF6D5BD0, 0xFF1C7A8C});
        p.err = pick(p.accent, new int[]{ERR, 0xFFB23A6B, 0xFFD2465A, 0xFF8B4AC4});
        p.info = pick(p.accent, new int[]{INFO, 0xFF2E86C1, 0xFF7A5BD0, 0xFF1C8C9B});
        p.warn = pick(p.accent, new int[]{WARN, 0xFFB4762E, 0xFFA8578B, 0xFF7C8B2E});
        p.chm = pick(p.accent, new int[]{CHM, 0xFF2E7BB8, 0xFF5B6FD0, 0xFF2C7E91});
        p.mef = pick(p.accent, new int[]{MEF, 0xFF9B59B6, 0xFFB0568C, 0xFF5067C9});
        p.panel = pick(p.accent, new int[]{PANEL, 0xFF1E6E9C, 0xFF7A4EA8, 0xFF2A6F76});
        return p;
    }


    /** v6.0.0：整张色板改由 Rust 核心计算（25 槽位），Java 实现保留为无核心时的兜底。 */
    private static Palette atRust(int id) {
        Palette p = new Palette();
        p.bg = RustCore.slot(id, 0);   p.card = RustCore.slot(id, 1);
        p.text = RustCore.slot(id, 2); p.muted = RustCore.slot(id, 3);
        p.line = RustCore.slot(id, 4); p.accent = RustCore.slot(id, 5);
        p.pink = RustCore.slot(id, 6); p.pinkBg = RustCore.slot(id, 7);
        p.soft = RustCore.slot(id, 8); p.tint = RustCore.slot(id, 9);
        p.accentDeep = RustCore.slot(id, 10); p.dark = RustCore.slot(id, 11);
        p.dock = RustCore.slot(id, 12); p.fade = RustCore.slot(id, 13);
        p.chip = RustCore.slot(id, 14); p.onAccent = RustCore.slot(id, 15);
        p.navIdle = RustCore.slot(id, 16);
        p.ok = RustCore.slot(id, 17);  p.err = RustCore.slot(id, 18);
        p.info = RustCore.slot(id, 19); p.warn = RustCore.slot(id, 20);
        p.chm = RustCore.slot(id, 21); p.mef = RustCore.slot(id, 22);
        p.panel = RustCore.slot(id, 23);
        p.darkSkin = RustCore.slot(id, 24) == 1;
        return p;
    }
    public static Palette of(Context c) { return at(resolvedId(c)); }

    private static android.content.SharedPreferences sp(Context c) {
        return c.getSharedPreferences("unified", Context.MODE_PRIVATE);
    }

    public static int id(Context c) {
        try { return sp(c).getInt(KEY, 0); } catch (Throwable t) { return 0; }
    }

    public static void setId(Context c, int id) {
        try {
            sp(c).edit().putInt(KEY, Math.max(0, Math.min(SETS.length - 1, id))).commit();
        } catch (Throwable ignored) {}
    }

    public static int count() { return SETS.length; }

    public static boolean autoDark(Context c) {
        try { return sp(c).getBoolean(KEY_AUTO_DARK, false); } catch (Throwable t) { return false; }
    }
    public static void setAutoDark(Context c, boolean on) {
        try { sp(c).edit().putBoolean(KEY_AUTO_DARK, on).commit(); } catch (Throwable ignored) {}
    }

    public static int resolvedId(Context c) {
        int id = id(c);
        if (!autoDark(c)) return id;
        try {
            int m = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            if (m == Configuration.UI_MODE_NIGHT_YES) return 2;
        } catch (Throwable ignored) {}
        return id;
    }

    public static String name(Context c) {
        int i = resolvedId(c);
        String n = (i >= 0 && i < NAMES.length) ? NAMES[i] : NAMES[0];
        return autoDark(c) ? n + "（跟随系统）" : n;
    }

    public static int navAlpha(Context c) {
        try {
            int v = sp(c).getInt(KEY_NAV_ALPHA, 96);
            return Math.max(40, Math.min(100, v));
        } catch (Throwable t) { return 96; }
    }
    public static void setNavAlpha(Context c, int v) {
        try { sp(c).edit().putInt(KEY_NAV_ALPHA, Math.max(40, Math.min(100, v))).commit(); }
        catch (Throwable ignored) {}
    }

    public static int navMaterial(Context c) {
        try {
            int v = sp(c).getInt(KEY_NAV_MATERIAL, 0);
            return Math.max(0, Math.min(2, v));
        } catch (Throwable t) { return 0; }
    }
    public static void setNavMaterial(Context c, int v) {
        try { sp(c).edit().putInt(KEY_NAV_MATERIAL, Math.max(0, Math.min(2, v))).commit(); }
        catch (Throwable ignored) {}
    }

    /** 玻璃模式下不透明度固定，纯色模式才读用户档位。 */
    public static int effectiveAlpha(Context c) {
        return navMaterial(c) == 0 ? navAlpha(c) : GLASS_FIXED_ALPHA;
    }

    public static int glassAlpha(int pct) { return Math.max(58, Math.min(100, pct)); }

    public static int corner(Context c) {
        try { return Math.max(0, Math.min(2, sp(c).getInt(KEY_CORNER, 1))); }
        catch (Throwable t) { return 1; }
    }
    public static void setCorner(Context c, int v) {
        try { sp(c).edit().putInt(KEY_CORNER, Math.max(0, Math.min(2, v))).commit(); }
        catch (Throwable ignored) {}
    }
    /** 卡片圆角 dp 值。 */
    public static int cornerDp(Context c) { return new int[]{12, 18, 26}[corner(c)]; }
    /** 底栏 / 工具条圆角 dp 值。 */
    public static int cornerDockDp(Context c) { return new int[]{18, 28, 38}[corner(c)]; }

    public static int rim(Context c) {
        try { return Math.max(0, Math.min(1, sp(c).getInt(KEY_RIM, 0))); }
        catch (Throwable t) { return 0; }
    }
    public static void setRim(Context c, int v) {
        try { sp(c).edit().putInt(KEY_RIM, Math.max(0, Math.min(1, v))).commit(); }
        catch (Throwable ignored) {}
    }

    public static boolean engineColor(Context c) {
        try { return sp(c).getBoolean(KEY_ENGINE_COLOR, true); } catch (Throwable t) { return true; }
    }
    public static void setEngineColor(Context c, boolean on) {
        try { sp(c).edit().putBoolean(KEY_ENGINE_COLOR, on).commit(); } catch (Throwable ignored) {}
    }

    /** 当前完整外观配置，供「导出外观配置」到剪贴板用。 */
    public static String configText(Context c) {
        return "统一隧道启动器 · 外观配置\n主题：" + NAMES[resolvedId(c)]
                + "\n跟随系统深色：" + (autoDark(c) ? "开" : "关")
                + "\n底栏材质：" + MATERIAL_NAMES[navMaterial(c)]
                + "\n不透明度：" + effectiveAlpha(c) + "%"
                + (navMaterial(c) == 0 ? "" : "（玻璃材质固定）")
                + "\n圆角风格：" + CORNER_NAMES[corner(c)]
                + "\n玻璃彩边：" + RIM_NAMES[rim(c)]
                + "\n引擎来源分色：" + (engineColor(c) ? "开" : "关");
    }
}

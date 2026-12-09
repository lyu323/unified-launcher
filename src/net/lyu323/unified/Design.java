package net.lyu323.unified;

/**
 * 【v5.0.0】统一隧道启动器的设计语言与布局骨架常量。
 *
 * v4.1.0 把颜色统一了，但内容还是堆在一个长 ScrollView 里 —— 真机截图
 * 显示首屏要滑很久、按钮太密。v4.2.0 在色板之上再补一层「架构」：
 *   · 顶部 AppBar（标题 + 版本 chip + 状态点）
 *   · 四个页面容器（首页 / 站点 / 工具 / 关于）
 *   · 底部 NavBar（4 个 Tab，选中态单一蓝色）
 *   · 8pt 间距网格 + 三级圆角 + 明确的层级表面色
 *
 * 这里是**唯一色板与唯一间距源**：统一壳所有页面、Sheet、卡片都读它；
 * 两个内嵌控制台读各自 Ui.java 的同名系统风色板。
 */
public final class Design {
    private Design() {}

    // ---- 表面 / 文字 ----
    public static final int BG        = 0xFFF4F5F7;
    public static final int CARD      = 0xFFFFFFFF;
    public static final int CARD2     = 0xFFF7F8FA;
    public static final int CARD3     = 0xFFEDEFF3;
    public static final int LINE      = 0xFFE3E6EB;
    public static final int TEXT      = 0xFF1B2027;
    public static final int MUTED     = 0xFF8A919B;
    public static final int FAINT     = 0xFFB0B6BF;
    public static final int ACCENT    = 0xFF2F6BED;
    public static final int ACCENT2   = 0xFF6E8FD6;
    public static final int OK        = 0xFF2E9E63;
    public static final int WARN      = 0xFFC98A16;
    public static final int ERR       = 0xFFD24B4B;
    public static final int INFO      = 0xFF6E8FD6;
    public static final int SHEET_BG  = 0xFFFFFFFF;

    // ---- v4.2.0 导航层 ----
    public static final int NAV_BG     = 0xFFFFFFFF;   // 底部栏，比内容区更沉
    public static final int NAV_ACTIVE = 0xFFE8EEFB;   // 选中胶囊（蓝色暗底）
    public static final int NAV_IDLE   = 0x00000000;   // 未选中透明
    public static final int BAR_LINE   = 0xFFE3E6EB;   // 顶栏与底栏的分隔线
    // v5.0.0：三色描边统一为浅灰，底色统一为白
    public static final int GLASS_RIM1 = 0xFFE3E6EB;
    public static final int GLASS_RIM2 = 0xFFE3E6EB;
    public static final int GLASS_RIM3 = 0xFFE3E6EB;
    public static final int GLASS_TOP  = 0xFFFFFFFF;
    public static final int GLASS_MID  = 0xFFFFFFFF;
    public static final int GLASS_BOT  = 0xFFFFFFFF;

    // ---- 8pt 网格 / 圆角（dp 值，由调用方 dp() 转换）----
    public static final int S4 = 4, S8 = 8, S12 = 12, S16 = 16, S20 = 20, S24 = 24;
    public static final int R_SM = 12, R_MD = 18, R_LG = 24, R_PILL = 999;

    /** 用户可切换的 4 套蓝色强调色。 */
    public static final int[] ACCENTS = {
        0xFF2F6BED,   // 标准蓝（默认）
        0xFF4A7FD6,
        0xFF6E8FD6,
        0xFF8AA5E0,
    };
    public static final String[] ACCENT_NAMES = {"标准蓝", "浅蓝", "灰蓝", "淡蓝"};

    public static int shade(int c, float k) {
        int r = (int) (((c >> 16) & 255) * k);
        int g = (int) (((c >> 8) & 255) * k);
        int b = (int) ((c & 255) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** 把任意颜色改成指定 alpha（保留 RGB）。 */
    public static int alpha(int c, int a) { return (a << 24) | (c & 0x00FFFFFF); }
}

package net.lyu323.unified;

/**
 * 【v4.2.0 · Aurora 2】统一隧道启动器的设计语言与布局骨架常量。
 *
 * v4.1.0 把颜色统一了，但内容还是堆在一个长 ScrollView 里 —— 真机截图
 * 显示首屏要滑很久、按钮太密。v4.2.0 在色板之上再补一层「架构」：
 *   · 顶部 AppBar（标题 + 版本 chip + 状态点）
 *   · 四个页面容器（首页 / 站点 / 工具 / 关于）
 *   · 底部 NavBar（4 个 Tab，选中态单一薄荷色）
 *   · 8pt 间距网格 + 三级圆角 + 明确的层级表面色
 *
 * 这里是**唯一色板与唯一间距源**：统一壳所有页面、Sheet、卡片都读它；
 * 两个内嵌控制台读各自 Ui.java 的同名 Aurora 色板。
 */
public final class Design {
    private Design() {}

    // ---- 表面 / 文字 ----
    public static final int BG        = 0xFF080C13;
    public static final int CARD      = 0xFF121A27;
    public static final int CARD2     = 0xFF182434;
    public static final int CARD3     = 0xFF1F2E42;
    public static final int LINE      = 0xFF25364D;
    public static final int TEXT      = 0xFFEAF2FF;
    public static final int MUTED     = 0xFF94AAC4;
    public static final int FAINT     = 0xFF627A96;
    public static final int ACCENT    = 0xFF5EE6C4;
    public static final int ACCENT2   = 0xFF7AA2FF;
    public static final int OK        = 0xFF4ADE80;
    public static final int WARN      = 0xFFFBBF24;
    public static final int ERR       = 0xFFFB7185;
    public static final int INFO      = 0xFF7AA2FF;
    public static final int SHEET_BG  = 0xFF101827;

    // ---- v4.2.0 导航层 ----
    public static final int NAV_BG     = 0xFF0C131F;   // 底部栏，比内容区更沉
    public static final int NAV_ACTIVE = 0xFF16342F;   // 选中胶囊（薄荷暗底）
    public static final int NAV_IDLE   = 0x00000000;   // 未选中透明
    public static final int BAR_LINE   = 0xFF1E2C3E;   // 顶栏与底栏的分隔线
    // v4.3.0 液态玻璃：彩边三色（青 / 紫 / 橙）与玻璃底色
    public static final int GLASS_RIM1 = 0xFF5EE6C4;
    public static final int GLASS_RIM2 = 0xFFB69CFF;
    public static final int GLASS_RIM3 = 0xFFFFB86B;
    public static final int GLASS_TOP  = 0xE6101826;
    public static final int GLASS_MID  = 0xF20C131F;
    public static final int GLASS_BOT  = 0xFF080C13;

    // ---- 8pt 网格 / 圆角（dp 值，由调用方 dp() 转换）----
    public static final int S4 = 4, S8 = 8, S12 = 12, S16 = 16, S20 = 20, S24 = 24;
    public static final int R_SM = 12, R_MD = 18, R_LG = 24, R_PILL = 999;

    /** 用户可切换的 4 套强调色（跟随 Aurora 底，不再换整张皮）。 */
    public static final int[] ACCENTS = {
        0xFF5EE6C4,   // 薄荷（默认）
        0xFF7AA2FF,   // 雾蓝
        0xFFB69CFF,   // 淡紫
        0xFFFFB86B,   // 暖橙
    };
    public static final String[] ACCENT_NAMES = {"薄荷", "雾蓝", "淡紫", "暖橙"};

    public static int shade(int c, float k) {
        int r = (int) (((c >> 16) & 255) * k);
        int g = (int) (((c >> 8) & 255) * k);
        int b = (int) ((c & 255) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** 把任意颜色改成指定 alpha（保留 RGB）。 */
    public static int alpha(int c, int a) { return (a << 24) | (c & 0x00FFFFFF); }
}

package net.lyu323.unified;

/**
 * 【v4.1.0 · Aurora】统一隧道启动器的设计语言。
 *
 * 用户反馈 v4.0.x「还是不好看」，这一版把观感**推倒重来**：
 *   · 去掉满屏青绿渐变、四宫格大色块、层层描边
 *   · 改成「墨黑底 + 单层卡片 + 单一薄荷强调 + 语义状态色」
 *   · 8pt 间距网格、20dp 圆角、清晰的三档字重与字号阶梯
 *
 * 这里是**唯一色板**：UnifiedActivity 的 card / btn / tip / section / Sheet /
 * input 全部读它；两个内嵌控制台读各自 Ui.java 的同名 Aurora 色板。
 * 改一处，全 App（含两个控制台）同步。
 */
public final class Design {
    private Design() {}

    public static final int BG       = 0xFF080C13;
    public static final int CARD     = 0xFF121A27;
    public static final int CARD2    = 0xFF182434;
    public static final int LINE     = 0xFF25364D;
    public static final int TEXT     = 0xFFEAF2FF;
    public static final int MUTED    = 0xFF94AAC4;
    public static final int FAINT    = 0xFF627A96;
    public static final int ACCENT   = 0xFF5EE6C4;
    public static final int ACCENT2  = 0xFF7AA2FF;
    public static final int OK       = 0xFF4ADE80;
    public static final int WARN     = 0xFFFBBF24;
    public static final int ERR      = 0xFFFB7185;
    public static final int INFO     = 0xFF7AA2FF;
    public static final int SHEET_BG = 0xFF101827;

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
}

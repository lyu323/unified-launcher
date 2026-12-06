package net.lyu323.unified;

import android.content.SharedPreferences;

/**
 * 【v4.0.10 UI-①】全局观感开关：一处设置，全 App 生效。
 *
 * 以前每个页面的字号、间距都是写死的，想给长辈调大字号得改几十处。
 * 现在 {@link #scale()} / {@link #density()} 由 UnifiedActivity 的 text() /
 * mono() / dp() / btn() 统一读取，改一次偏好，所有页面（含弹窗）同步变化。
 *
 * 另附四个语义色，避免「成功用蓝、警告也用蓝」这种新手看不懂的状态表达。
 */
public final class UiPrefs {
    private UiPrefs() {}

    public static final int OK    = 0xFF4ADE80;
    public static final int WARN  = 0xFFFBBF24;
    public static final int ERR   = 0xFFF87171;
    public static final int INFO  = 0xFF6CC4FF;
    public static final int MUTED = 0xFF8FA9C4;

    private static float scale = 1.0f;      // 字号倍率
    private static float density = 1.0f;    // 间距倍率
    private static boolean motion = true;   // 动效开关

    public static void load(SharedPreferences sp) {
        if (sp == null) return;
        int fs = clamp(sp.getInt("fontScale", 0), 0, 2);
        int ds = clamp(sp.getInt("density", 0), 0, 1);
        scale = fs == 0 ? 1.0f : (fs == 1 ? 1.16f : 1.32f);
        density = ds == 0 ? 1.0f : 0.82f;
        motion = sp.getBoolean("motion", true);
    }

    private static int clamp(int v, int lo, int hi) { return v < lo ? lo : (v > hi ? hi : v); }

    public static float scale() { return scale; }
    public static float density() { return density; }
    public static boolean motion() { return motion; }

    /** 给 TextView.setTextSize(float) 用，单位是 sp。 */
    public static float sp(float base) { return base * scale; }
    /** 给 dp() 用：紧凑模式整体收紧间距，但不影响屏幕像素密度换算。 */
    public static float pad(float base) { return base * density; }

    public static String fontLabel(int v) {
        return v == 0 ? "标准" : (v == 1 ? "大字号" : "超大字号");
    }
    public static String densityLabel(int v) { return v == 0 ? "舒适" : "紧凑"; }

    /** 状态灯：把布尔状态映射成语义色，弹窗里一眼看懂。 */
    public static int stateColor(boolean ok) { return ok ? OK : ERR; }
}

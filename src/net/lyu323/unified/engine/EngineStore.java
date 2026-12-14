package net.lyu323.unified.engine;

import android.content.Context;
import android.content.SharedPreferences;

/** 扩展引擎的凭据、目标与用户中心折叠偏好。密钥只落本机。 */
public final class EngineStore {
    private EngineStore() {}
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("engine_extra", Context.MODE_PRIVATE); }
    private static SharedPreferences ui(Context c) { return c.getSharedPreferences("unified", Context.MODE_PRIVATE); }

    public static String get(Context c, String eng, String key) {
        String v = sp(c).getString(eng + "_" + key, "");
        return v == null ? "" : v;
    }
    public static void put(Context c, String eng, String key, String v) {
        sp(c).edit().putString(eng + "_" + key, v == null ? "" : v.trim()).commit();
    }
    public static boolean logged(Context c, String eng) {
        if ("CFD".equals(eng)) return true;          // Quick Tunnel 无需账号
        if ("SELF".equals(eng)) return get(c, eng, "addr").length() > 0;
        return get(c, eng, "auth").length() >= 8 || get(c, eng, "token").length() >= 8;
    }
    private static boolean extra(String eng) {
        for (String x : EngineRegistry.extraIds()) if (x.equals(eng)) return true;
        return false;
    }
    public static boolean folded(Context c, String eng) {
        if (!extra(eng)) return net.lyu323.unified.sakura.SakuraStore.folded(c, eng);
        return ui(c).getBoolean("userFold_" + eng, true);   // 扩展引擎默认收起
    }
    public static void setFolded(Context c, String eng, boolean on) {
        if (!extra(eng)) { net.lyu323.unified.sakura.SakuraStore.setFolded(c, eng, on); return; }
        ui(c).edit().putBoolean("userFold_" + eng, on).commit();
    }
}

package net.lyu323.unified.mef;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.LinkedHashSet;

/** MEF 凭据与官方响应缓存，和 CHM 完全隔离（不同的 SharedPreferences 名）。 */
public final class MefStore {
    private MefStore() {}
    private static final String P = "mef";

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(P, Context.MODE_PRIVATE);
    }
    public static String token(Context c) { return sp(c).getString("token", ""); }
    public static void saveToken(Context c, String t) {
        sp(c).edit().putString("token", t == null ? "" : t.trim())
                .putLong("token_at", System.currentTimeMillis()).commit();
    }
    public static void clearToken(Context c) { sp(c).edit().remove("token").commit(); }
    /** 一键授权完成后打时间戳，主界面据此自动刷新账号与隧道。 */
    public static void markLogin(Context c) {
        sp(c).edit().putLong("login_at", System.currentTimeMillis()).commit();
    }
    public static long loginAt(Context c) { return sp(c).getLong("login_at", 0L); }
    public static boolean logged(Context c) { return token(c).length() >= 8; }

    public static String cache(Context c, String key) { return sp(c).getString(key, ""); }
    public static void save(Context c, String key, String body) {
        if (body != null && body.length() > 0) sp(c).edit().putString(key, body).commit();
    }
    public static final String K_PROXIES = "mef_proxies_raw";
    public static final String K_USER    = "mef_user_raw";
    public static final String K_NODES   = "mef_nodes_raw";
    public static final String K_STATUS  = "mef_status_raw";
    public static final String K_CREATE  = "mef_create_raw";
    public static final String K_NODELIST = "mef_nodelist_raw";
    public static final String K_STATS   = "mef_stats_raw";
    public static final String K_TRAFFIC = "mef_traffic_raw";
    public static final String K_NAMELIST = "mef_namelist_raw";

    /** 本机「已启动集合」，按 proxyId 存，重启后仍能恢复状态。 */
    public static LinkedHashSet<Integer> active(Context c) {
        LinkedHashSet<Integer> out = new LinkedHashSet<Integer>();
        try {
            org.json.JSONArray a = new org.json.JSONArray(sp(c).getString("active", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.optInt(i, -1));
        } catch (Throwable ignored) {}
        out.remove(-1);
        return out;
    }
    public static void saveActive(Context c, LinkedHashSet<Integer> set) {
        org.json.JSONArray a = new org.json.JSONArray();
        for (Integer i : set) a.put(i);
        sp(c).edit().putString("active", a.toString()).commit();
    }
    public static void clearAll(Context c) {
        sp(c).edit().clear().commit();
    }
}

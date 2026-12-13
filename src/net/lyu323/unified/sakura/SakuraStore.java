package net.lyu323.unified.sakura;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/** 樱花 Frp 引擎的凭据、目标隧道与用户中心折叠偏好。密钥只落本机。 */
public final class SakuraStore {
    private SakuraStore() {}

    public static final String ENGINE = "SAK";
    private static final String P = "sakura";

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(P, Context.MODE_PRIVATE);
    }
    private static SharedPreferences ui(Context c) {
        return c.getSharedPreferences("unified", Context.MODE_PRIVATE);
    }

    public static String token(Context c) {
        String t = sp(c).getString("token", "");
        return t == null ? "" : t.trim();
    }
    public static void setToken(Context c, String t) {
        sp(c).edit().putString("token", t == null ? "" : t.trim()).commit();
    }
    public static boolean logged(Context c) { return token(c).length() >= 8; }

    /** 逗号分隔的隧道 ID；留空表示启动 /tunnels 返回的全部隧道。 */
    public static String targets(Context c) {
        String t = sp(c).getString("targets", "");
        return t == null ? "" : t.trim();
    }
    public static void setTargets(Context c, String s) {
        sp(c).edit().putString("targets", s == null ? "" : s.trim()).commit();
    }

    public static boolean running(Context c) { return sp(c).getBoolean("running", false); }
    public static void setRunning(Context c, boolean on) {
        sp(c).edit().putBoolean("running", on).commit();
    }

    public static String userTitle(Context c) { return sp(c).getString("userTitle", ""); }
    public static String userMail(Context c) { return sp(c).getString("userMail", ""); }
    public static String quota(Context c) { return sp(c).getString("quota", ""); }
    public static String lastSync(Context c) { return sp(c).getString("lastSync", ""); }

    public static void saveUser(Context c, JSONObject o) {
        if (o == null) return;
        JSONObject d = o.optJSONObject("data") != null ? o.optJSONObject("data") : o;
        SharedPreferences.Editor e = sp(c).edit();
        e.putString("userTitle", first(d, "name", "username", "nickname", "user"));
        e.putString("userMail", first(d, "email", "mail"));
        String quota = "";
        if (d.has("traffic") || d.has("bandwidth"))
            quota = "流量 " + first(d, "traffic") + "  ·  带宽 " + first(d, "bandwidth");
        e.putString("quota", quota);
        e.putString("lastSync", new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.CHINA)
                .format(new java.util.Date()));
        e.commit();
    }
    private static String first(JSONObject o, String... keys) {
        for (String k : keys) {
            String v = o.optString(k, "");
            if (v != null && v.length() > 0 && !"null".equals(v)) return v;
        }
        return "";
    }

    /** 用户中心三张卡的折叠状态：由用户自己决定展开哪个。 */
    public static boolean folded(Context c, String engine) {
        return ui(c).getBoolean("userFold_" + engine, false);
    }
    public static void setFolded(Context c, String engine, boolean on) {
        ui(c).edit().putBoolean("userFold_" + engine, on).commit();
    }
}

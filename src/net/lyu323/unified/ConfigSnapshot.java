package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * v4.0.4 创意功能：**配置快照 / 一键回滚**。
 *
 * 改 YAML、换节点、导入配置之前自动留一份，最多存 5 份，随时能回到上一个
 * 能跑的状态。只存本机 SharedPreferences，卸载即清除；展示与复制时脱敏，
 * 恢复时用的是原文（否则 token 会丢）。
 */
public final class ConfigSnapshot {
    private ConfigSnapshot() {}
    private static final String SP = "snapshots";
    private static final String KEY = "list";
    private static final int MAX = 5;

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(SP, Context.MODE_PRIVATE);
    }

    public static final class Item {
        public String id, engine, label, content, time;
    }

    /** 保存一份快照；content 相同则不重复存。 */
    public static synchronized void save(Context c, String engine,
                                         String label, String content) {
        try {
            if (content == null) content = "";
            JSONArray a = read(c);
            if (a.length() > 0) {
                JSONObject last = a.optJSONObject(a.length() - 1);
                if (last != null && content.equals(last.optString("content", ""))
                        && engine.equals(last.optString("engine", ""))) return;
            }
            JSONObject o = new JSONObject();
            o.put("id", Long.toString(System.currentTimeMillis()));
            o.put("engine", engine);
            o.put("label", label == null ? "手动保存" : label);
            o.put("content", content);
            o.put("time", new java.text.SimpleDateFormat("MM-dd HH:mm:ss",
                    java.util.Locale.CHINA).format(new java.util.Date()));
            a.put(o);
            while (a.length() > MAX) a.remove(0);
            sp(c).edit().putString(KEY, a.toString()).commit();
        } catch (Throwable ignored) {}
    }

    public static JSONArray read(Context c) {
        try { return new JSONArray(sp(c).getString(KEY, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    public static java.util.List<Item> list(Context c) {
        java.util.ArrayList<Item> out = new java.util.ArrayList<Item>();
        JSONArray a = read(c);
        for (int i = a.length() - 1; i >= 0; i--) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Item it = new Item();
            it.id = o.optString("id", "");
            it.engine = o.optString("engine", "");
            it.label = o.optString("label", "");
            it.content = o.optString("content", "");
            it.time = o.optString("time", "");
            out.add(it);
        }
        return out;
    }

    public static String contentOf(Context c, String id) {
        JSONArray a = read(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && id.equals(o.optString("id", "")))
                return o.optString("content", "");
        }
        return "";
    }

    public static void delete(Context c, String id) {
        try {
            JSONArray a = read(c), b = new JSONArray();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null && !id.equals(o.optString("id", ""))) b.put(o);
            }
            sp(c).edit().putString(KEY, b.toString()).commit();
        } catch (Throwable ignored) {}
    }

    /** 展示/复制用：把 token / authtoken / 公网域名打码。 */
    public static String redact(String s) {
        if (s == null) return "";
        return s.replaceAll("(?i)(authtoken\\s*[:=]\\s*)\\S+", "$1[TOKEN]")
                .replaceAll("(?i)(token\\s*[:=]\\s*)\\S+", "$1[TOKEN]")
                .replaceAll("(?i)([a-z0-9-]+\\.(cpolar\\.(top|cn|io)|chmlfrp\\.net))",
                            "[DOMAIN]");
    }
}

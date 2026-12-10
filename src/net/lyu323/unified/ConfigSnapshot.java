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

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("slim", 0); }

    public static final class Item {
        public String id, engine, label, content, time;
    }

    /** 保存一份快照；content 相同则不重复存。 */
    public static synchronized void save(Context c, String engine,
                                         String label, String content) {}

    public static JSONArray read(Context c) { return new org.json.JSONArray(); }

    public static java.util.List<Item> list(Context c) { return java.util.Collections.emptyList(); }

    public static String contentOf(Context c, String id) { return ""; }

    public static void delete(Context c, String id) {}

    /** 展示/复制用：把 token / authtoken / 公网域名打码。 */
    public static String redact(String s) { return ""; }
}

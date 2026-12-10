package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 【v4.0.10 功能-③】本机使用记录（时间线）。
 *
 * 新手最常问「我刚才到底点了什么、哪一步没成功」。这里按时间记 60 条本地事件，
 * 只记动作与结论，不记令牌、配置内容、日志正文、站点文件。
 * 数据只在本机 SharedPreferences，不联网、不上传、可一键清空。
 */
public final class UsageStore {
    private UsageStore() {}

    private static final String KEY = "usage_v410";
    private static final int MAX = 60;

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("unified", Context.MODE_PRIVATE);
    }

    public static void add(Context c, String kind, String text) {
        try {
            JSONArray a = new JSONArray(sp(c).getString(KEY, "[]"));
            JSONObject o = new JSONObject();
            o.put("t", System.currentTimeMillis());
            o.put("k", kind == null ? "操作" : kind);
            o.put("v", text == null ? "" : (text.length() > 120 ? text.substring(0, 120) : text));
            a.put(o);
            while (a.length() > MAX) a.remove(0);
            sp(c).edit().putString(KEY, a.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static int count(Context c) {
        try { return new JSONArray(sp(c).getString(KEY, "[]")).length(); }
        catch (Throwable t) { return 0; }
    }

    public static String text(Context c) {
        StringBuilder b = new StringBuilder();
        try {
            JSONArray a = new JSONArray(sp(c).getString(KEY, "[]"));
            if (a.length() == 0) return "还没有记录。\n\n用一下「一键启动 / 探测端口 / 下载 / 外观设置」，"
                    + "这里就会按时间记下来，方便回看哪一步卡住了。";
            SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
            for (int i = a.length() - 1; i >= 0; i--) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                b.append("  ").append(f.format(new Date(o.optLong("t", 0L))))
                 .append("  [").append(o.optString("k", "操作")).append("]\n")
                 .append("    ").append(o.optString("v", "")).append("\n\n");
            }
            b.append("共 ").append(a.length()).append(" 条（最多保留 ").append(MAX)
             .append(" 条）· 只记动作与结论，不含令牌 / 配置 / 日志正文。\n")
             .append("数据只在本机，不联网、不上传。");
        } catch (Throwable t) { b.append("读取记录失败"); }
        return b.toString();
    }

    public static void clear(Context c) { sp(c).edit().remove(KEY).apply(); }
}

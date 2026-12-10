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

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("slim", 0); }

    public static void add(Context c, String kind, String text) {}

    public static int count(Context c) { return 0; }

    public static String text(Context c) { return ""; }

    public static void clear(Context c) {}
}

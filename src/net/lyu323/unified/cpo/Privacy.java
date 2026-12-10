package net.lyu323.unified.cpo;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.List;

/** 隐藏后台 / 隐私显示，沿用历史版本四项开关，默认全关、随时可恢复。 */
public final class Privacy {
    private Privacy() {}

    public static final String K_RECENTS = "hideRecents";
    public static final String K_SILENT = "silentNotify";
    public static final String K_LOCK = "lockPrivate";
    public static final String K_MASK = "maskUrl";

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("slim", 0); }
    public static boolean recents(Context c) { return false; }
    public static boolean silent(Context c) { return false; }
    public static boolean lock(Context c) { return false; }
    public static boolean mask(Context c) { return false; }
    public static void set(Context c, String k, boolean v) {}
    public static boolean any(Context c) { return false; }
    public static String summary(Context c) { return ""; }
    public static boolean applyRecents(Activity a) { return false; }
    /** 通知里打码公网域名。 */
    public static String url(Context c, String real) { return ""; }
}

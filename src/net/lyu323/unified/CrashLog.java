package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * v4.0.1：全局崩溃/异常记录。
 *
 * 之前一崩就是黑屏退出、什么线索都没有。这里做两件事：
 *  ① 把未捕获异常写进 filesDir/crash.log（含版本 / ABI / 线程 / 完整栈，脱敏）；
 *  ② 记录后交回系统默认 handler：不篡改系统行为、不留僵尸线程，
 *     但保证「下次打开能看到完整原因」，不再是没有任何线索的黑屏。
 *     v4.0.1 已修掉真正会触发主线程异常的同步网络调用，正常不会再走到这里。
 *
 * 下次打开统一壳会显示「上次异常」红色条目，可查看、复制、清空。
 */
public final class CrashLog {
    private CrashLog() {}

    public static final String FILE = "crash.log";
    private static final String PREF = "unified";
    private static final String KEY = "lastCrashAt";
    private static boolean installed = false;

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static synchronized void install(final Context c) {
        if (installed) return;
        final Thread.UncaughtExceptionHandler def = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread t, Throwable e) {
                try { write(c, "UNCAUGHT [" + t.getName() + "]", e); } catch (Throwable ignored) {}
                if (def != null) {
                    try { def.uncaughtException(t, e); } catch (Throwable ignored) {}
                } else {
                    try { android.os.Process.killProcess(android.os.Process.myPid()); }
                    catch (Throwable ignored) {}
                }
            }
        });
        installed = true;
    }

    /** 记录非致命异常（通知构建失败、前台服务受限等），不中断流程。 */
    public static synchronized void record(Context c, String tag, Throwable e) {
        try { write(c, "CAUGHT [" + tag + "]", e); } catch (Throwable ignored) {}
    }

    private static void write(Context c, String tag, Throwable e) {
        StringWriter sw = new StringWriter();
        e.printStackTrace(new PrintWriter(sw));
        StringBuilder b = new StringBuilder();
        b.append("===== ").append(stamp()).append(" ").append(tag).append(" =====\n");
        b.append("version   v4.0.1 · net.lyu323.unified\n");
        b.append("device    ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
         .append(" · Android ").append(Build.VERSION.RELEASE)
         .append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n");
        b.append("abi       ").append(Build.SUPPORTED_ABIS.length > 0
                ? Build.SUPPORTED_ABIS[0] : "未知").append('\n');
        b.append("type      ").append(e == null ? "?" : e.getClass().getName()).append('\n');
        b.append("message   ").append(redact(e == null ? "" : String.valueOf(e.getMessage()))).append('\n');
        b.append("stack\n").append(redact(sw.toString())).append('\n');
        try {
            File f = new File(c.getFilesDir(), FILE);
            // 只保留最近 64 KB，避免日志无限膨胀
            if (f.exists() && f.length() > 65536) f.delete();
            FileOutputStream os = new FileOutputStream(f, true);
            os.write(b.toString().getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}
        try { sp(c).edit().putLong(KEY, System.currentTimeMillis()).commit(); }
        catch (Throwable ignored) {}
    }

    /** 栈里可能带 URL / 令牌，统一打码，复制出去不含敏感信息。 */
    public static String redact(String s) {
        if (s == null) return "";
        String x = s;
        x = x.replaceAll("(?i)(authtoken|access_token|token|password|passwd)\\s*[=:]\\s*\\S+",
                         "$1=[已脱敏]");
        x = x.replaceAll("https?://[^\\s\"']+\\.(?:top|cn|com|net)/[^\\s\"']*", "[域名已脱敏]");
        return x;
    }

    public static boolean hasCrash(Context c) {
        return sp(c).getLong(KEY, 0L) > 0L;
    }
    public static long lastAt(Context c) { return sp(c).getLong(KEY, 0L); }

    public static String read(Context c) {
        try {
            File f = new File(c.getFilesDir(), FILE);
            if (!f.exists()) return "（暂无崩溃记录）";
            java.io.FileInputStream is = new java.io.FileInputStream(f);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            return redact(new String(bos.toByteArray(), "UTF-8"));
        } catch (Throwable t) { return "读取失败：" + t.getMessage(); }
    }

    public static void clear(Context c) {
        try { new File(c.getFilesDir(), FILE).delete(); } catch (Throwable ignored) {}
        sp(c).edit().remove(KEY).commit();
    }

    private static String stamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(new Date());
    }

}

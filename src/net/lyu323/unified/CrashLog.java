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

    /**
     * 记录非致命异常（通知构建失败、前台服务受限等），不中断流程。
     *
     * v4.0.2：60 秒内「同 tag + 同异常类 + 同栈顶行」只写第一条。
     * v4.0.1 的守护循环每轮都调 refreshNotify → 同一个越界异常被反复写栈，
     * 几分钟就能把 crash.log 刷满；这里合并成一条并记重复次数。
     */
    private static String lastSig = "";
    private static long lastSigAt = 0L;
    private static int lastSigCount = 0;

    public static synchronized void record(Context c, String tag, Throwable e) {
        try {
            String sig = tag + "|" + (e == null ? "?" : e.getClass().getName())
                    + "|" + topFrame(e);
            long now = System.currentTimeMillis();
            if (sig.equals(lastSig) && now - lastSigAt < 60_000L) {
                lastSigCount++;
                try { sp(c).edit().putInt("lastCrashRepeats", lastSigCount).commit(); }
                catch (Throwable ignored) {}
                return;
            }
            if (lastSigCount > 0) {
                appendNote(c, "↑ 上一条同类异常在 60 秒内重复 " + lastSigCount
                        + " 次（已合并，不再重复写完整栈）");
            }
            lastSig = sig;
            lastSigAt = now;
            lastSigCount = 0;
            try { sp(c).edit().putInt("lastCrashRepeats", 0).commit(); }
            catch (Throwable ignored) {}
            write(c, "CAUGHT [" + tag + "]", e);
        } catch (Throwable ignored) {}
    }

    /** 最近一段同类异常的重复次数，供 UI 显示。 */
    public static int repeats(Context c) {
        try { return sp(c).getInt("lastCrashRepeats", 0); }
        catch (Throwable t) { return 0; }
    }

    private static String topFrame(Throwable e) {
        try {
            StackTraceElement[] st = e.getStackTrace();
            return st.length > 0 ? st[0].toString() : "(no stack)";
        } catch (Throwable t) { return "(no stack)"; }
    }

    private static void appendNote(Context c, String note) {
        try {
            java.io.FileOutputStream os = new java.io.FileOutputStream(
                    new java.io.File(c.getFilesDir(), FILE), true);
            os.write((note + "\n").getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}
    }

    private static void write(Context c, String tag, Throwable e) {
        StringWriter sw = new StringWriter();
        e.printStackTrace(new PrintWriter(sw));
        StringBuilder b = new StringBuilder();
        b.append("===== ").append(stamp()).append(" ").append(tag).append(" =====\n");
        b.append("version   v" + BuildInfo.VERSION + " · net.lyu323.unified\n");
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

    public static synchronized void clear(Context c) {
        try { new File(c.getFilesDir(), FILE).delete(); } catch (Throwable ignored) {}
        lastSig = ""; lastSigAt = 0L; lastSigCount = 0;
        sp(c).edit().remove(KEY).remove("lastCrashRepeats").commit();
    }

    private static String stamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(new Date());
    }

}

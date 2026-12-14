package net.lyu323.unified.sakura;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;

/**
 * 樱花官方 frpc 内核：随 APK 放进 lib/&lt;abi&gt;/libsakurafrpc.so，
 * 从 nativeLibraryDir 直接执行（Android 10+ 只允许 APK 装进来的目录可执行）。
 * 启动参数为官方快速启动模式： frpc -f &lt;访问密钥&gt;:&lt;隧道ID1,ID2...&gt;
 * 配置由服务端下发，无需本地生成配置文件。
 */
public final class SakuraKernel {
    private SakuraKernel() {}

    public static final String NAME = "libsakurafrpc.so";
    private static final long RETRY_MS = 30000L;

    private static volatile Process proc;
    private static volatile Thread guard;
    private static volatile boolean want;
    private static volatile String lastReason = "";
    private static final ArrayList<String> logBuf = new ArrayList<String>();
    private static volatile Context appCtx;
    /** v6.5.4：内核输出同步落盘，运行日志页才能看到全部隧道级明细。 */
    public static final String LOG_FILE = "runtime_sak.log";

    /** 前台服务自检用：守护线程是否还活着。 */
    public static boolean guardAlive() {
        Thread g = guard;
        return g != null && g.isAlive() && want;
    }
    public static boolean isWanted() { return want; }

    public static File file(Context c) {
        return new File(c.getApplicationInfo().nativeLibraryDir, NAME);
    }
    public static boolean exists(Context c) {
        File f = file(c);
        return f.isFile() && f.length() > 1000000L;
    }
    public static boolean isRunning() {
        Process p = proc;
        if (p == null) return false;
        try { p.exitValue(); return false; } catch (IllegalThreadStateException e) { return want; }
    }
    public static String reason() { return lastReason; }

    public static synchronized void start(final Context c, final String token, final String ids) {
        if (!exists(c)) { lastReason = "本机 ABI 未内置樱花内核（当前仅 arm64-v8a）"; return; }
        if (token.length() < 8) { lastReason = "访问密钥为空或过短"; return; }
        if (ids.length() == 0) { lastReason = "没有可启动的隧道 ID"; return; }
        if (isRunning()) { lastReason = "樱花内核已在运行中"; return; }
        want = true;
        appCtx = c.getApplicationContext();
        lastReason = "";
        SakuraStore.setRunning(c, true);
        append("启动请求 · -f 密钥:" + ids);
        final String path = file(c).getAbsolutePath();
        guard = new Thread(new Runnable() {
            @Override public void run() {
                while (want) {
                    Process p = null;
                    try {
                        java.lang.ProcessBuilder pb = new java.lang.ProcessBuilder(
                                path, "-f", token + ":" + ids, "--disable_log_color");
                        pb.redirectErrorStream(true);
                        p = pb.start();
                        proc = p;
                        readLog(p.getInputStream());
                        try { p.waitFor(); } catch (InterruptedException ignored) {}
                    } catch (Throwable t) {
                        append("内核启动失败：" + cn(t.getMessage()));
                    } finally {
                        if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
                        proc = null;
                    }
                    if (!want) break;
                    append("内核退出，30 秒后按相同参数重连");
                    try { Thread.sleep(RETRY_MS); } catch (InterruptedException e) { break; }
                }
                SakuraStore.setRunning(c, false);
            }
        }, "sakura-guard");
        guard.setDaemon(true);
        guard.start();
    }

    public static synchronized void stop(Context c) {
        want = false;
        SakuraStore.setRunning(c, false);
        Process p = proc;
        if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
        proc = null;
        Thread g = guard;
        if (g != null) try { g.interrupt(); } catch (Throwable ignored) {}
        guard = null;
        append("已请求停止樱花内核");
    }

    private static void readLog(InputStream in) {
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) append(cn(line));
        } catch (Throwable ignored) {
        } finally { if (r != null) try { r.close(); } catch (Throwable ignored) {} }
    }

    /** 内核输出的中文归因 + 去 ANSI 颜色码。 */
    private static String cn(String s) {
        if (s == null) return "";
        String t = s.replaceAll("\u001B\\[[0-9;]*[A-Za-z]", "").trim();
        if (t.length() == 0) return "";
        if (t.contains("访问密钥无效")) return "访问密钥无效：到官网用户信息页重新复制";
        if (t.contains("Token length error")) return "访问密钥长度不正确，请复制完整密钥";
        if (t.contains("隧道启动成功") || t.toLowerCase().contains("start proxy success"))
            return "隧道启动成功 · 官方已建立代理";
        if (t.toLowerCase().contains("try to reconnect to server"))
            return "与节点断开，内核正在自动重连（不需手动重启）";
        if (t.toLowerCase().contains("login to server success")) return "已连接节点 · 鉴权通过";
        if (t.toLowerCase().contains("proxy added") || t.contains("代理已添加"))
            return "官方已下发隧道配置";
        if (t.contains("连接节点成功")) return "已连接节点";
        if (t.contains("检查更新")) return "正在检查内核更新";
        if (t.contains("无法连接") || t.contains("connection refused"))
            return "节点连接失败，稍后自动重连";
        lastReason = t.length() > 90 ? t.substring(0, 90) : t;
        return t;
    }

    public static synchronized void append(String s) {
        if (s == null || s.length() == 0) return;
        logBuf.add(s);
        while (logBuf.size() > 200) logBuf.remove(0);
        writeDisk(s);
    }

    private static void writeDisk(String line) {
        Context c = appCtx;
        if (c == null) return;
        try {
            String ts = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss", java.util.Locale.getDefault())
                    .format(new java.util.Date());
            java.io.FileOutputStream os = new java.io.FileOutputStream(
                    new java.io.File(c.getFilesDir(), LOG_FILE), true);
            os.write((ts + "  I  樱花内核  " + line + "\n").getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}
    }

    /** 日志页打开前把落盘文件裁到最近 800 行，避免无限增长。 */
    public static synchronized void trimDisk(Context c) {
        try {
            java.io.File f = new java.io.File(c.getFilesDir(), LOG_FILE);
            if (!f.isFile() || f.length() < 400000L) return;
            java.util.ArrayList<String> ls = new java.util.ArrayList<String>();
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f));
            String l;
            while ((l = r.readLine()) != null) ls.add(l);
            r.close();
            int from = Math.max(0, ls.size() - 800);
            java.io.FileOutputStream os = new java.io.FileOutputStream(f, false);
            for (int i = from; i < ls.size(); i++)
                os.write((ls.get(i) + "\n").getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}
    }
    public static synchronized String log() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < logBuf.size(); i++) b.append(logBuf.get(i)).append('\n');
        return b.toString().trim();
    }
    public static String diag(Context c) {
        File f = file(c);
        return "内核 " + (exists(c) ? "已内置" : "未内置（仅 arm64-v8a）")
                + "  ·  " + (f.isFile() ? f.length() / 1024 / 1024 + " MB" : "—")
                + "  ·  " + (isRunning() ? "运行中" : "未运行")
                + (lastReason.length() > 0 ? "  ·  " + lastReason : "");
    }
}

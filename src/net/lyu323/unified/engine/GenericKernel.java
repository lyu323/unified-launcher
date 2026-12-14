package net.lyu323.unified.engine;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/**
 * v6.6.0 扩展引擎的通用内核运行器。
 *
 * 与 SakuraKernel 同套约束：只从 nativeLibraryDir 执行（Android 10+ W^X）、
 * 幂等启动 + 代际隔离、三态、中文归因、输出落盘，按参数拼 argv 而非复制实现。
 */
public final class GenericKernel {
    private GenericKernel() {}

    private static final long FAST_RETRY = 3000L, RETRY = 30000L;

    private static final class S {
        volatile Process proc;
        volatile Thread guard;
        volatile boolean want;
        volatile int generation;
        volatile int fails;
        volatile String last = "";
        final ArrayList<String> log = new ArrayList<String>();
        String[] argv = new String[0];
        String eng = "", kernel = "", cwd = "";
        String[] env = new String[0];
        Context ctx;
    }
    private static final LinkedHashMap<String, S> MAP = new LinkedHashMap<String, S>();

    private static synchronized S of(String eng) {
        S s = MAP.get(eng);
        if (s == null) { s = new S(); s.eng = eng; MAP.put(eng, s); }
        return s;
    }
    public static File kernelFile(Context c, String so) {
        return new File(c.getApplicationInfo().nativeLibraryDir, so);
    }
    public static boolean exists(Context c, String eng) {
        File f = kernelFile(c, EngineRegistry.of(eng).kernelSo);
        return f.isFile() && f.length() > EngineRegistry.MIN_KERNEL_BYTES;
    }
    public static boolean isRunning(String eng) {
        S s = of(eng);
        Process p = s.proc;
        if (p == null) return false;
        try { p.exitValue(); return false; } catch (IllegalThreadStateException e) { return s.want; }
    }
    public static String state(String eng) {
        S s = of(eng);
        if (!s.want) return "未运行";
        if (isRunning(eng)) return "运行中";
        if (s.fails >= 3) return "启动失败";
        return "重连中";
    }
    public static String lastLine(String eng) { return of(eng).last; }
    public static String log(String eng) {
        S s = of(eng);
        StringBuilder b = new StringBuilder();
        synchronized (s.log) { for (int i = 0; i < s.log.size(); i++) b.append(s.log.get(i)).append('\n'); }
        return b.toString().trim();
    }
    public static void clearLog(String eng) { synchronized (of(eng).log) { of(eng).log.clear(); } }
    public static boolean guardAlive(String eng) {
        S s = of(eng);
        return s.guard != null && s.guard.isAlive() && s.want;
    }

    /** 幂等启动：同参数已在守护中直接返回；换参数先停旧会话。 */
    public static synchronized void start(final Context c, final String eng,
                                          final String kernelSo, final String[] argv,
                                          final String cwd, final String[] env) {
        S s = of(eng);
        if (!exists(c, eng)) {
            s.last = "本机 ABI 未内置 " + EngineRegistry.label(eng) + " 内核"; return;
        }
        if (argv == null || argv.length == 0) { s.last = "启动参数为空"; return; }
        String sig = sig(argv);
        if (guardAlive(eng) && sig.equals(sig(s.argv))) { s.last = "内核已在守护中"; return; }
        s.want = false;
        Thread stale = s.guard;
        Process old = s.proc;
        try { if (old != null) old.destroy(); } catch (Throwable ignored) {}
        if (stale != null) try { stale.interrupt(); } catch (Throwable ignored) {}
        s.generation++;
        final int gen = s.generation;
        s.ctx = c.getApplicationContext();
        s.kernel = kernelSo; s.argv = argv; s.cwd = cwd == null ? "" : cwd;
        s.env = env == null ? new String[0] : env;
        s.want = true; s.fails = 0;
        append(s, "启动请求 · " + EngineRegistry.label(eng) + " · 内核 " + kernelSo
                + " · 参数 " + safeArgs(argv));
        Thread t = new Thread(new Runnable() {
            @Override public void run() { loop(s, gen); }
        }, "kernel-" + eng);
        t.setDaemon(true); s.guard = t; t.start();
    }

    public static synchronized void stop(String eng) {
        S s = of(eng);
        s.want = false; s.fails = 0;
        Thread g = s.guard;
        Process p = s.proc;
        try { if (p != null) p.destroy(); } catch (Throwable ignored) {}
        if (g != null) try { g.interrupt(); } catch (Throwable ignored) {}
        s.proc = null; s.guard = null;
        append(s, "已请求停止 " + EngineRegistry.label(eng) + " 内核");
    }

    private static void loop(final S s, final int gen) {
        while (s.want && s.generation == gen) {
            Process p = null;
            try {
                ArrayList<String> cmd = new ArrayList<String>();
                cmd.add(kernelFile(s.ctx, s.kernel).getAbsolutePath());
                for (int i = 0; i < s.argv.length; i++) cmd.add(s.argv[i]);
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.redirectErrorStream(true);
                File dir = s.cwd.length() > 0 ? new File(s.cwd) : s.ctx.getFilesDir();
                if (!dir.isDirectory()) dir.mkdirs();
                pb.directory(dir);
                for (int i = 0; i + 1 < s.env.length; i += 2) pb.environment().put(s.env[i], s.env[i + 1]);
                p = pb.start();
                s.proc = p;
                append(s, "内核已启动 · 工作目录 " + dir.getAbsolutePath());
                BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
                String line;
                String lastRaw = "";
                while ((line = r.readLine()) != null) {
                    if (!s.want || s.generation != gen) break;
                    String cl = clean(line);
                    append(s, cl);
                    lastRaw = cl;
                    s.last = explain(cl);
                    // 内核确实在吐日志就说明这次启动是成功的，失败计数必须清掉，
                    // 否则「运行中」之后一次抖动退出会被 state() 直接判成启动失败
                    s.fails = 0;
                    if ("CFD".equals(s.eng)) net.lyu323.unified.engine.QuickTunnel.observe(s.ctx, line);
                }
                try { r.close(); } catch (Throwable ignored) {}
                int code = -999;
                try { code = p.waitFor(); } catch (InterruptedException e) { break; }
                s.fails++;
                long wait = s.fails < 3 ? FAST_RETRY : RETRY;
                // v6.6.3 掉线原因链：退出码 / 最后一行内核原文 / 中文归因 / 失败次数 / 代际 / 下一步动作，全部落盘
                append(s, "内核退出 · 引擎 " + EngineRegistry.label(s.eng)
                        + " · 退出码 " + code + " · 连续失败 " + s.fails + " 次 · 代际 " + gen
                        + " · " + (s.want ? "用户未请求停止，" + (wait / 1000) + " 秒后按相同参数重连" : "已收到停止请求，不再重连")
                        + '\u001f' + "原因：" + (s.last.length() > 0 ? s.last : "内核无输出直接退出")
                        + (lastRaw.length() > 0 ? " · 最后原文 " + lastRaw : "")
                        + '\u001f' + "建议：" + (s.want ? "查看上方内核原文与官方节点状态；若为凭据或节点拒绝，先停用本条隧道" : "无需处理"),
                        s.want ? "W" : "I");
            } catch (Throwable e) {
                s.fails++;
                String em = e.getClass().getSimpleName() + "：" + e.getMessage();
                append(s, "内核启动失败 · 引擎 " + EngineRegistry.label(s.eng) + " · 连续失败 " + s.fails + " 次"
                        + '\u001f' + "原因：" + em
                        + '\u001f' + "建议：检查内核是否内置、ABI 是否匹配、工作目录可写与参数是否合法", "E");
                s.last = "内核启动失败：" + em;
            } finally {
                try { if (p != null) p.destroy(); } catch (Throwable ignored) {}
                if (s.generation == gen) s.proc = null;
            }
            if (!s.want || s.generation != gen) break;
            long wait = s.fails < 3 ? FAST_RETRY : RETRY;
            try { Thread.sleep(wait); } catch (InterruptedException e) { break; }
        }
        if (s.generation == gen) { s.want = false; s.guard = null; s.proc = null; }
        append(s, "守护线程退出");
    }

    private static void append(S s, String line) {
        if (line == null || line.length() == 0) return;
        String lv = "I";
        String low = line.toLowerCase();
        if (low.contains("error") || low.contains("fatal") || line.contains("失败") || line.contains("拒绝")) lv = "E";
        else if (line.contains("退出") || line.contains("重连") || low.contains("warn") || line.contains("离线")) lv = "W";
        append(s, line, lv);
    }

    /** v6.6.3：每条内核输出都带秒级时间、真实级别、引擎模块，落盘后日志页按时间线还原全过程。 */
    private static void append(S s, String line, String level) {
        if (line == null || line.length() == 0) return;
        String ts = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss", java.util.Locale.getDefault())
                .format(new java.util.Date());
        synchronized (s.log) {
            s.log.add(line);
            while (s.log.size() > 1000) s.log.remove(0);
        }
        // 统一落盘到各引擎日志，供日志页「全部」读取
        try {
            java.io.FileOutputStream out = s.ctx.openFileOutput(logFile(s), Context.MODE_APPEND);
            out.write((ts + "  " + level + "  " + EngineRegistry.label(s.eng) + "内核  " + line + "\n")
                    .getBytes("UTF-8"));
            out.close();
        } catch (Throwable ignored) {}
    }
    private static String logFile(S s) {
        return logFileName(s.eng.length() > 0 ? s.eng : "extra");
    }
    public static String logFileName(String eng) { return "runtime_" + eng.toLowerCase() + ".log"; }
    public static String readLog(Context c, String eng) {
        try {
            java.io.FileInputStream in = c.openFileInput(logFileName(eng));
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            in.close();
            return new String(o.toByteArray(), "UTF-8").trim();
        } catch (Throwable ignored) { return ""; }
    }

    private static String sig(String[] a) {
        StringBuilder s = new StringBuilder();
        if (a != null) for (int i = 0; i < a.length; i++) s.append(a[i]).append('\u0001');
        return s.toString();
    }
    /** 日志不落密钥：含 token/密钥/Authorization 的参数统一打码。 */
    private static String safeArgs(String[] a) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < a.length; i++) {
            String v = a[i];
            boolean secret = v.length() > 12 && (i > 0 && ("-u".equals(a[i - 1]) || "-f".equals(a[i - 1])));
            s.append(secret ? "***" : v).append(' ');
        }
        return s.toString().trim();
    }
    private static String clean(String s) {
        return s.replaceAll("\u001b\\[[0-9;]*[A-Za-z]", "").trim();
    }
    private static String explain(String s) {
        String l = s.toLowerCase();
        if (l.contains("start proxy success") || l.contains("proxy added")) return "隧道启动成功";
        if (l.contains("login to server success")) return "已连接节点";
        if (l.contains("try to reconnect") || l.contains("reconnect")) return "正在自动重连";
        if (l.contains("dial tcp") || l.contains("connect: ")) return "节点连接失败，稍后自动重连";
        if (l.contains("token") && (l.contains("invalid") || l.contains("error"))) return "凭据被拒绝，请检查密钥";
        if (l.contains("config") && l.contains("error")) return "配置文件有误，请检查参数";
        if (l.contains("your quick tunnel") || l.contains("trycloudflare.com")) return "已获得公网地址";
        return s.length() > 70 ? s.substring(0, 70) + "…" : s;
    }
}

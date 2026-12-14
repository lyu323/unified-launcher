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
    private static final long FAST_RETRY_MS = 3000L;

    private static volatile Process proc;
    private static volatile Thread guard;
    private static volatile boolean want;
    private static volatile String lastReason = "";
    private static volatile String lastLine = "";
    private static volatile int failCount = 0;
    /** 每次 start 递增；旧守护线程退出时不得把新的登录态写回 false。 */
    private static volatile int generation = 0;
    private static volatile String currentIds = "";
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
    public static int generation() { return generation; }
    public static String currentIds() { return currentIds; }
    public static int failCount() { return failCount; }
    /** 最近一条内核输出（已中文归因），卡片与通知用它说真话。 */
    public static String lastLine() { return lastLine; }

    /**
     * 三态：运行中（进程活着）/ 重连中（用户未停止但进程暂退）/ 启动失败（连续崩溃）。
     * 旧版只有「运行中 / 连接中」二态，崩溃循环会永远显示连接中，看起来就像启动不了。
     */
    public static String state() {
        if (!want) return "未运行";
        if (isRunning()) return "运行中";
        if (failCount >= 3) return "启动失败";
        return "重连中";
    }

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

    /**
     * v6.5.5：幂等启动。旧版用 isRunning() 判断能否再起守护线程，而 30 秒重连窗口里
     * proc 为 null，于是每次前台服务自检 / START_STICKY 都会再开一根 guard，
     * 多个 frpc 抢同一条隧道被服务端互踢，表现就是「try to reconnect to server」死循环。
     */
    public static synchronized void start(final Context c, final String tok0, final String ids0) {
        if (!exists(c)) { lastReason = "本机 ABI 未内置樱花内核（当前仅 arm64-v8a）"; return; }
        if (tok0 == null || tok0.length() < 8) { lastReason = "访问密钥为空或过短"; return; }
        final String token = tok0.trim();
        // 官方 -f 格式必须纯「数字[,数字...]」，混入名称/空格会让内核直接退出
        String clean = ids0 == null ? "" : ids0.trim();
        final String ids = SakuraApi.sameNodeIds(c, clean);
        if (ids.length() == 0) { lastReason = "没有可启动的隧道 ID"; return; }
        if (!ids.matches("[0-9]+(,[0-9]+)*")) {
            lastReason = "隧道 ID 格式异常：" + ids;
            append("目标 ID 不是官方要求的数字列表：" + ids);
            return;
        }
        if (guardAlive() && ids.equals(currentIds)) { lastReason = "樱花内核已在守护中"; return; }
        if (!clean.equals(ids))
            append("已按同一节点收敛目标：" + clean + " → " + ids
                    + "（官方旧版 frpc 一个进程只能连一个节点）");
        // 目标隧道变了（单条 → 全部 / 换一条）：先停旧会话再按新参数起，杜绝双进程
        // 清掉可能残留的旧守护线程，避免双进程
        want = false;
        Thread stale = guard;
        if (stale != null) try { stale.interrupt(); } catch (Throwable ignored) {}
        Process old = proc;
        if (old != null) try { old.destroy(); } catch (Throwable ignored) {}
        proc = null;

        final int gen = ++generation;
        currentIds = ids;
        want = true;
        appCtx = c.getApplicationContext();
        lastReason = "";
        failCount = 0;
        SakuraStore.setRunning(c, true);
        append("启动请求 · -f <访问密钥>:<隧道ID> · 目标 " + ids.split(",").length
                + " 条 · ID " + ids);
        final String path = file(c).getAbsolutePath();
        // v6.5.10：官方 openapi.yaml 的 POST /tunnel/config 由 Java 层先拉配置，
        // 落盘后 frpc -c 直接加载，绕开子进程内自拉配置（Android 子进程 DNS/证书环境
        // 不受控，日志里反复「节点连接失败」多数出在这一步）。拉取失败再回落 -f。
        final String cfgPath = fetchOfficialConfig(c, token, ids, path);
        Thread g = new Thread(new Runnable() {
            @Override public void run() {
                int fails = 0;
                while (want && generation == gen) {
                    Process p = null;
                    long started = System.currentTimeMillis();
                    try {
                        // v6.5.8：Android 上子进程默认 cwd 是根目录（不可写），
                        // frpc 拉配置/写缓存会失败；改到私有目录并注入官方等价环境变量。
                        java.lang.ProcessBuilder pb;
                        if (cfgPath != null) {
                            pb = new java.lang.ProcessBuilder(path, "-c", cfgPath,
                                    "-n", "--disable_log_color");
                            append("内核启动 · 官方 /tunnel/config 已下发并落盘 · -c 加载"
                                    + " · 目标 " + ids.split(",").length + " 条");
                        } else {
                            pb = new java.lang.ProcessBuilder(path, "-f", token + ":" + ids,
                                    "-n", "--disable_log_color");
                            append("内核启动 · 回落官方快速启动 -f <密钥>:<ID>"
                                    + " · 目标 " + ids.split(",").length + " 条（密钥已隐藏）");
                        }
                        pb.directory(c.getFilesDir());
                        pb.environment().put("NATFRP_TOKEN", token);
                        pb.environment().put("NATFRP_TARGET", ids);
                        pb.environment().put("HOME", c.getFilesDir().getAbsolutePath());
                        pb.redirectErrorStream(true);
                        p = pb.start();
                        proc = p;
                        readLog(p.getInputStream());
                        try { p.waitFor(); } catch (InterruptedException ignored) {}
                    } catch (Throwable t) {
                        append("内核启动失败：" + cn(t.getMessage()));
                    } finally {
                        if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
                        if (generation == gen) proc = null;
                    }
                    if (!want || generation != gen) break;
                    // 运行超过 20 秒算一次正常会话，清零崩溃计数；否则快速退避 3 秒重试
                    long alive = System.currentTimeMillis() - started;
                    fails = alive > 20000L ? 0 : fails + 1;
                    failCount = fails;
                    long wait = fails >= 3 ? FAST_RETRY_MS : RETRY_MS;
                    append(fails >= 3
                            ? "内核连续 " + fails + " 次快速退出，" + (wait / 1000) + " 秒后重试（可在日志页看内核输出）"
                            : "内核退出，" + (wait / 1000) + " 秒后按相同参数重连");
                    try { Thread.sleep(wait); } catch (InterruptedException e) { break; }
                }
                // 只有仍是当前代际才有权写回运行状态，杜绝旧线程把新会话清成 false
                if (generation == gen && !want) SakuraStore.setRunning(c, false);
            }
        }, "sakura-guard");
        g.setDaemon(true);
        guard = g;
        g.start();
    }

    /**
     * v6.5.10：用官方 POST /tunnel/config 拉可被 frpc 加载的配置文本并落盘。
     * query 支持隧道 ID 与 n 前缀节点 ID；frpc 取内核自报版本，探测不到用官方示例版本。
     * 返回落盘路径；任何失败都返回 null，由调用方回落 -f，不阻断启动。
     */
    private static String fetchOfficialConfig(Context c, String token, String ids, String bin) {
        try {
            String ver = probeVersion(bin, c);
            String cfg = SakuraApi.config(token, ids, ver);
            if (cfg == null || cfg.trim().length() < 20) { append("官方配置为空，回落 -f"); return null; }
            String low = cfg.trim().toLowerCase();
            if (low.startsWith("<!doctype") || low.startsWith("<html")
                    || low.startsWith("{\"code\"") && low.contains("\"msg\"")) {
                append("官方返回的不是配置文件，回落 -f"); return null;
            }
            // 新版 frpc 下发 TOML（[[proxies]] / serverAddr），老版下发 INI（[common]）
            boolean toml = cfg.contains("[[") || cfg.contains("serverAddr")
                    || cfg.contains("serverPort");
            java.io.File f = new java.io.File(c.getFilesDir(), toml ? "sakura.toml" : "sakura.ini");
            java.io.FileOutputStream os = new java.io.FileOutputStream(f);
            os.write(cfg.getBytes("UTF-8")); os.close();
            append("官方配置已落盘 · " + f.getName() + " · " + cfg.length() + " 字符 · frpc=" + ver);
            return f.getAbsolutePath();
        } catch (Throwable t) {
            append("官方 /tunnel/config 拉取失败（回落 -f）：" + cn(String.valueOf(t.getMessage())));
            return null;
        }
    }

    /** 用官方 -V/--version_full 读内核实际版本，避免给 config 接口填错目标版本。 */
    private static String probeVersion(String bin, Context c) {
        try {
            java.lang.ProcessBuilder pb = new java.lang.ProcessBuilder(bin, "-V");
            pb.directory(c.getFilesDir());
            pb.redirectErrorStream(true);
            java.lang.Process p = pb.start();
            java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(p.getInputStream(), "UTF-8"));
            String line, out = "";
            while ((line = r.readLine()) != null) if (line.trim().length() > 0) out = line.trim();
            try { r.close(); } catch (Throwable ignored) {}
            try { p.waitFor(); } catch (Throwable ignored) {}
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("[0-9]+\\.[0-9]+\\.[0-9]+(?:-sakura-[0-9.]+)?").matcher(out);
            if (m.find()) return m.group();
        } catch (Throwable ignored) {}
        return "0.51.0-sakura-7.2";
    }

    public static synchronized void stop(Context c) {
        want = false;
        generation++;
        SakuraStore.setRunning(c, false);
        Process p = proc;
        if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
        proc = null;
        Thread g = guard;
        if (g != null) try { g.interrupt(); } catch (Throwable ignored) {}
        guard = null;
        failCount = 0;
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
        if (t.contains("无法连接") || t.contains("connection refused")
                || t.toLowerCase().contains("no such host") || t.contains("dial tcp"))
            return "节点/网络连接失败 · 原文：" + brief(t);
        if (t.contains("unknown flag") || t.contains("flag provided but not defined"))
            return "内核参数不被当前版本支持（unknown flag）";
        if (t.toLowerCase().contains("api request failed") || t.contains("API 请求失败")
                || t.contains("failed to fetch") || t.contains("拉取配置"))
            return "从官方拉取配置失败 · 原文：" + brief(t);
        if (t.toLowerCase().contains("login to server failed") || t.contains("登录节点失败"))
            return "登录节点失败（节点维护 / 防火墙）· 原文：" + brief(t);
        if (t.contains("write_config") || t.contains("frpc.ini"))
            return "配置文件写入失败：已改用私有目录作为工作目录";
        lastReason = t.length() > 90 ? t.substring(0, 90) : t;
        return t;
    }

    private static String brief(String t) {
        return t.length() > 110 ? t.substring(0, 110) + "…" : t;
    }

    public static synchronized void append(String s) {
        if (s == null || s.length() == 0) return;
        logBuf.add(s);
        while (logBuf.size() > 200) logBuf.remove(0);
        lastLine = s.length() > 90 ? s.substring(0, 90) : s;
        writeDisk(s);
    }

    private static void writeDisk(String line) {
        Context c = appCtx;
        if (c == null) return;
        try {
            String ts = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss", java.util.Locale.getDefault())
                    .format(new java.util.Date());
            String lv = "I";
            String low = line.toLowerCase();
            if (low.contains("error") || low.contains("fatal") || line.contains("失败") || line.contains("拒绝")) lv = "E";
            else if (line.contains("退出") || line.contains("重连") || low.contains("warn") || line.contains("离线")) lv = "W";
            java.io.FileOutputStream os = new java.io.FileOutputStream(
                    new java.io.File(c.getFilesDir(), LOG_FILE), true);
            os.write((ts + "  " + lv + "  樱花内核  " + line + "\n").getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}
    }

    /** v6.6.3 全量：放宽到 8MB / 5 万行，掉线原因链与内核原文不再被裁掉。 */
    public static synchronized void trimDisk(Context c) {
        try {
            java.io.File f = new java.io.File(c.getFilesDir(), LOG_FILE);
            if (!f.isFile() || f.length() < 8000000L) return;
            java.util.ArrayList<String> ls = new java.util.ArrayList<String>();
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f));
            String l;
            while ((l = r.readLine()) != null) ls.add(l);
            r.close();
            int from = Math.max(0, ls.size() - 50000);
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
                + "  ·  " + state()
                + (lastReason.length() > 0 ? "  ·  " + lastReason : "");
    }
}

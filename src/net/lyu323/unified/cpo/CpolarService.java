package net.lyu323.unified.cpo;

import net.lyu323.unified.LatencyWorker;
import net.lyu323.unified.NetProbe;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Cpolar 启动器前台服务 · v1.4.0
 *
 * 沿用历史工程里验证过的做法：把官方客户端打包成 lib/<abi>/libcpolar.so，
 * 由系统解压到 nativeLibraryDir，再用 ProcessBuilder 直接执行
 * （Android 10+ 禁止从 filesDir 执行二进制，放 nativeLibraryDir 才能跑）。
 *
 * 启动命令（官方文档）：
 *   cpolar start-all -config=<cpolar.yml> -log=stdout [-dashboard=on]
 * 一个进程带多条隧道；不用 -daemon=on，否则进程脱离控制无法停止。
 *
 * v1.4.0 从 ChmlFrp 版对齐过来的能力：
 *  ① 守护自动重连：单循环 + 代次 epoch + 可配上限（0/3/5/10）+ 不可重连错误判定，
 *     修掉「进程退出后不重连」以及「网络恢复 → 重复拉起 → SIGTERM(143) 自杀循环」；
 *  ② 网络恢复广播 8 秒去抖，仅当 proc==null 且未在运行/启动时才重连；
 *  ③ 通知栏 15 字段多选、三档密度、5 组动作组合、每 3 秒刷新实时速度；
 *  ④ 事件通知渠道（掉线 / 重连成功 / 网络恢复）；
 *  ⑤ 日志折叠重复行、正常收尾不再误报异常。
 */
public class CpolarService extends Service {

    public static final String ACTION_START = "net.lyu323.unified.cpo.SVC_START";
    public static final String ACTION_STOP = "net.lyu323.unified.cpo.SVC_STOP";
    public static final String ACTION_RESTART = "net.lyu323.unified.cpo.SVC_RESTART";
    public static final String ACTION_REFRESH = "net.lyu323.unified.cpo.SVC_REFRESH";
    public static final String EXTRA_FORCE_RESTART = "forceRestart";

    public static final String CH_MAIN = "cpolar";
    public static final String CH_EVENT = "cpolar_event";
    public static final int NOTIFY_ID = 11;
    public static final int EVENT_ID = 12;

    public static final int DEFAULT_MAX_RESTART = 5;

    private static volatile boolean running = false;
    private static volatile boolean starting = false;
    private static volatile boolean waiting = false;
    private static volatile boolean userStopped = false;
    private static volatile boolean wantTunnel = false;
    private static volatile Process proc = null;
    private static volatile long startAt = 0L;
    private static volatile long epoch = 0L;
    private static volatile long lastNetReconnectAt = 0L;
    private static volatile Thread guardThread = null;
    private static volatile String lastFatal = "";
    private static int restartAttempt = 0;

    private Thread readerThread, pollThread, notifierThread;
    private volatile boolean polling = false;
    private final Handler h = new Handler(Looper.getMainLooper());
    private BroadcastReceiver netReceiver;

    // 日志折叠重复行（与 ChmlFrp 版一致：连续相同行只写一次 + ×N）
    private static String lastLogLine = "";
    private static int lastLogCount = 0;

    public static boolean isRunning() { return running; }
    public static long startAt() { return startAt; }
    /** 第十七步：给客户端与通知读的真实阶段，不再让「重连中」被当成运行中。 */
    public static String phase() {
        if (running) return "● 运行中";
        if (waiting) return "◌ 重连中";
        if (starting) return "◌ 连接中";
        if (lastFatal.length() > 0) return "✕ 启动失败";
        return "○ 未运行";
    }
    public static boolean isBusy() { return running || waiting || starting; }
    public static boolean isFailed() { return !isBusy() && lastFatal.length() > 0; }
    public static String lastError() { return lastFatal; }
    /** 守护本次运行时长：重连期间也走字，不再显示「—」。 */
    public static long guardStartedAt = 0L;
    public static String guardUptime() {
        long at = startAt > 0 ? startAt : guardStartedAt;
        if (at <= 0) return "";
        long s = (System.currentTimeMillis() - at) / 1000;
        long hh = s / 3600, mm = (s % 3600) / 60, ss = s % 60;
        return hh > 0 ? String.format("%d:%02d:%02d", hh, mm, ss)
                : String.format("%02d:%02d", mm, ss);
    }
    public static String guardStartShort() {
        long at = startAt > 0 ? startAt : guardStartedAt;
        if (at <= 0) return "—";
        return new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                .format(new java.util.Date(at));
    }
    public static String guardStartText() {
        long at = startAt > 0 ? startAt : guardStartedAt;
        if (at <= 0) return "—";
        return new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss", java.util.Locale.getDefault())
                .format(new java.util.Date(at));
    }

    /** 第十六步：本次运行的绝对开始时刻，给通知栏「什么时候开始运行」用。 */
    public static String startedAtText(long at) {
        if (at <= 0) return "—";
        return new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss",
                java.util.Locale.getDefault()).format(new java.util.Date(at));
    }
    public static String startedAtShort(long at) {
        if (at <= 0) return "—";
        return new java.text.SimpleDateFormat("HH:mm:ss",
                java.util.Locale.getDefault()).format(new java.util.Date(at));
    }
    public static CharSequence styledBig(String text) {
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(text);
        int p = 0;
        while (p < text.length()) {
            int e = text.indexOf('\n', p);
            if (e < 0) e = text.length();
            int k = 0;
            while (k < e - p) {
                char ch = text.charAt(p + k);
                if (ch == ' ' || ch == '\u3000' || ch == '\u00b7') break;
                k++;
            }
            if (k > 0 && k <= 4 && p + k < e) {
                sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                        p, p + k, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new android.text.style.ForegroundColorSpan(0xFFB8657C),
                        p, p + k, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            p = e + 1;
        }
        return sb;
    }

    public static boolean isStarting() { return starting; }
    public static boolean isWaiting() { return waiting; }
    public static String lastFatal() { return lastFatal; }
    public static int restartAttempt() { return restartAttempt; }

    public static String stateLabel() {
        if (running) return "● 运行中";
        if (starting) return "◌ 正在启动";
        if (waiting) return "◌ 等待重连";
        return "○ 未运行";
    }

    public static String guardLabel(Context c) {
        SharedPreferences p = prefs(c);
        boolean on = p.getBoolean("watchdog", true);
        int max = p.getInt("maxRestart", DEFAULT_MAX_RESTART);
        return on ? "开启 · 上限 " + max + " 次" : "关闭";
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("cpolar", Context.MODE_PRIVATE);
    }

    private SharedPreferences sp() { return prefs(this); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        net.lyu323.unified.CrashLog.install(this);
        try { Ui.apply(Theme.resolve(this, sp().getInt("themeId", 0))); }
        catch (Throwable ignored) {}
        try { createChannels(); } catch (Throwable ignored) {}
        try { startForeground(NOTIFY_ID, frontNotification()); }
        catch (Throwable t) {
            net.lyu323.unified.CrashLog.record(this, "cpo.onCreate.startForeground", t);
            try { startForeground(NOTIFY_ID, minimalNotification()); } catch (Throwable ignored) {}
        }
        netReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                if (!ConnectivityManager.CONNECTIVITY_ACTION.equals(i.getAction())) return;
                if (!sp().getBoolean("watchdog", true) || !wantTunnel || userStopped
                        || running || starting || waiting || proc != null) return;
                long now = System.currentTimeMillis();
                if (now - lastNetReconnectAt < 8000L) return;   // 8 秒去抖
                try {
                    ConnectivityManager cm = (ConnectivityManager)
                            c.getSystemService(Context.CONNECTIVITY_SERVICE);
                    NetworkInfo n = cm.getActiveNetworkInfo();
                    if (n == null || !n.isConnected()) return;
                } catch (Exception ignored) { return; }
                lastNetReconnectAt = now;
                append(c, "[守护] 网络已恢复，请求重新连接");
                postEvent("网络已恢复", "正在重新连接 Cpolar 节点…");
                Intent s = new Intent(c, CpolarService.class).setAction(ACTION_START);
                try {
                    try {
                        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(s);
                        else c.startService(s);
                    } catch (Throwable t) {
                        net.lyu323.unified.CrashLog.record(c, "cpo.network.startFGS", t);
                        append(c, "[守护] 系统未允许后台启动前台服务，请打开 App 手动启动");
                    }
                } catch (Exception e) { append(c, "[守护] 重连失败：" + e); }
            }
        };
        try {
            registerReceiver(netReceiver,
                    new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
        } catch (Exception ignored) {}
    }

    @Override public void onDestroy() {
        if (netReceiver != null) {
            try { unregisterReceiver(netReceiver); } catch (Exception ignored) {}
        }
        stopTunnel();
        super.onDestroy();
    }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        String a = i == null ? "" : i.getAction();
        if (ACTION_STOP.equals(a)) {
            epoch++;
            userStopped = true;
            cancelTunnelNotifications();
            guardStartedAt = 0;
            lastFatal = "";
            wantTunnel = false;
            stopTunnel();
            Traffic.finish(this);
            notifyTunnels();
            return START_NOT_STICKY;
        }
        if (ACTION_REFRESH.equals(a)) {
            notifyTunnels();
            return START_NOT_STICKY;
        }
        if (ACTION_RESTART.equals(a)
                || (i != null && i.getBooleanExtra(EXTRA_FORCE_RESTART, false))) {
            // 先让旧代次失效，避免旧 reader 收尾时把新进程引用清掉
            if (running || waiting || starting) {
                epoch++;
                stopTunnel();
                append(this, "[启动器] 通知栏请求重启，已先停止旧进程");
            }
        }
        guardStart();
        return START_NOT_STICKY;
    }

    // ------------------------------------------------------------ 守护

    private void guardStart() {
        epoch++;
        userStopped = false;
        wantTunnel = true;
        lastFatal = "";
        restartAttempt = 0;
        guardStartedAt = System.currentTimeMillis();
        if (running || starting) {
            append(this, "[启动器] " + (starting ? "正在启动中" : "已在运行中")
                    + "，忽略重复启动请求");
            return;
        }
        starting = true;
        final Thread prev = guardThread;
        if (prev != null && prev.isAlive()) prev.interrupt();
        final long my = epoch;
        guardThread = new Thread(new Runnable() {
            @Override public void run() { guardLoop(my, prev); }
        }, "cpolar-guard");
        guardThread.setDaemon(true);
        guardThread.start();
        startNotifier(my);
    }

    private void guardLoop(final long my, Thread prev) {
        if (prev != null && prev != Thread.currentThread() && prev.isAlive()) {
            for (int k = 0; k < 10 && prev.isAlive(); k++) {
                try { Thread.sleep(100); } catch (Exception ignored) { break; }
            }
        }
        int max = sp().getInt("maxRestart", DEFAULT_MAX_RESTART);
        try {
            while (alive(my)) {
                Exit e = runOnce(my);
                if (!alive(my)) break;
                if (e.fatal) {
                    lastFatal = e.reason;
                    append(this, "[守护] 判定为不可重连错误，已停止：" + e.reason);
                    append(this, "[诊断] " + Diagnose.reason(e.output));
                    wantTunnel = false;
                    postEvent("启动已中止", e.reason);
                    break;
                }
                if (max <= 0 || restartAttempt >= max) {
                    append(this, "[守护] 已达重连上限 " + max + " 次，停止自动重试");
                    wantTunnel = false;
                    break;
                }
                restartAttempt++;
                long delay = 2000L + Math.min(restartAttempt, 5) * 1500L;
                append(this, "[守护] " + (delay / 1000) + " 秒后第 "
                        + restartAttempt + " / " + max + " 次重连…");
                waiting = true;
                if (!sleepInterruptible(delay, my)) break;
                waiting = false;
                append(this, "[守护] 第 " + restartAttempt + " 次自动重连…");
            }
        } finally {
            waiting = false;
            if (my == epoch) {
                starting = false;
                Traffic.finish(this);
                running = false;
                net.lyu323.unified.LiveState.broadcast(CpolarService.this, "cpo", false, "unified");
                proc = null;
                startAt = 0;
                notifyTunnels();
            }
        }
    }

    private boolean alive(long my) {
        return my == epoch && !userStopped && wantTunnel;
    }

    private boolean sleepInterruptible(long ms, long my) {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) {
            if (!alive(my)) return false;
            try { Thread.sleep(200); } catch (Exception ignored) { return false; }
        }
        return alive(my);
    }

    private static final class Exit {
        boolean fatal;
        String reason = "";
        String output = "";
        int code;
    }

    /** 跑一次 cpolar 客户端，收集输出并判断错误类型。 */
    private Exit runOnce(final long my) {
        final Exit e = new Exit();
        final StringBuilder all = new StringBuilder();
        final CountDownLatch done = new CountDownLatch(1);
        final Process[] mine = new Process[1];

        String yml = CpolarConfig.read(this);
        String err = CpolarConfig.validate(yml);
        if (err.length() > 0) {
            String token = sp().getString("token", "").trim();
            List<CpolarTunnel> list = CpolarConfig.deserialize(sp().getString("tunnels", ""));
            if (token.length() == 0 || list.isEmpty()) {
                e.fatal = true;
                e.reason = "配置不完整：" + err + "（请填写 Token 并添加隧道）";
                append(this, "[启动] 中止：" + e.reason);
                return e;
            }
            yml = CpolarConfig.build(token, list);
            try { CpolarConfig.write(this, yml); } catch (Exception ignored) {}
        }
        final File bin = binary(this);
        if (!bin.exists()) {
            e.fatal = true;
            e.reason = "本机 ABI 未内置 cpolar 客户端：请在设置页「导入自定义内核」"
                    + "放入与设备架构匹配的官方客户端，或改用 ChmlFrp 引擎";
            append(this, "[启动] 中止：" + e.reason);
            return e;
        }
        try { bin.setExecutable(true, false); } catch (Exception ignored) {}

        final File cfg = CpolarConfig.file(this);
        final List<String> cmd = new ArrayList<String>();
        cmd.add(bin.getAbsolutePath());
        cmd.add("start-all");
        cmd.add("-config=" + cfg.getAbsolutePath());
        cmd.add("-log=stdout");
        if (sp().getBoolean("webui", true)) cmd.add("-dashboard=on");

        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.directory(getFilesDir());
            pb.redirectErrorStream(true);
            pb.environment().put("HOME", getFilesDir().getAbsolutePath());
            pb.environment().put("TMPDIR", getCacheDir().getAbsolutePath());
            pb.environment().put("SSL_CERT_DIR", "/system/etc/security/cacerts");
            pb.environment().put("SSL_CERT_FILE", "/system/etc/security/cacerts");
            pb.environment().put("CPOLAR_CHILD", "1");
            mine[0] = pb.start();
            proc = mine[0];
            running = true;
            net.lyu323.unified.LiveState.broadcast(CpolarService.this, "cpo", true, "unified");
            startAt = System.currentTimeMillis();
            sp().edit().putBoolean("running", true).putLong("startAt", startAt)
                    .putString("exit", "").commit();
            append(this, "[启动] " + CpolarConfig.count(yml) + " 条隧道 · 命令 "
                    + cmd.toString().replace(sp().getString("token", ""), "[TOKEN]"));
            append(this, "[启动] 内核：" + binaryInfo(this));
            notifyTunnels();
            Traffic.begin(this);
        } catch (Exception ex) {
            e.fatal = true;
            e.reason = "进程启动失败：" + ex.getMessage();
            append(this, "[启动] 失败：" + ex);
            return e;
        }

        final Process p = mine[0];
        readerThread = new Thread(new Runnable() {
            @Override public void run() {
                BufferedReader br = null;
                try {
                    br = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (all.length() < 20000) all.append(line).append('\n');
                        append(CpolarService.this, line);
                        CpolarUrls.U u = CpolarUrls.parseForwarding(line);
                        if (u != null) {
                            List<CpolarUrls.U> l = CpolarUrls.deserialize(sp().getString("urls", ""));
                            l.add(u);
                            saveUrls(CpolarUrls.merge(l, new ArrayList<CpolarUrls.U>()));
                            notifyTunnels();
                        }
                    }
                } catch (Exception ignored) {
                    // 主动停止时 readLine 被关闭线程打断，属正常收尾
                } finally {
                    if (br != null) try { br.close(); } catch (Exception ignored) {}
                }
                int code = -1;
                try { code = p.waitFor(); } catch (Exception ignored) {}
                e.code = code;
                e.output = all.toString();
                // 参数/认证/配置类错误判定为不可重连，避免空转
                String low = e.output.toLowerCase();
                if (low.contains("authentication failed") || low.contains("invalid token")
                        || low.contains("unknown flag") || low.contains("invalid authtoken")
                        || low.contains("yaml:") || low.contains("config file")
                        || low.contains("permission denied")) {
                    e.fatal = true;
                    e.reason = Diagnose.reason(e.output);
                }
                if (my == epoch && proc == p) {
                    running = false;
                    net.lyu323.unified.LiveState.broadcast(CpolarService.this, "cpo", false, "unified");
                    proc = null;
                    sp().edit().putBoolean("running", false)
                            .putString("exit", String.valueOf(code)).commit();
                }
                append(CpolarService.this, userStopped
                        ? "[进程] 客户端已正常关闭（读取线程中断，非故障）"
                        : "[进程] 客户端已退出，code=" + code);
                done.countDown();
            }
        }, "cpolar-reader");
        readerThread.setDaemon(true);
        readerThread.start();

        startPolling();
        try { done.await(); } catch (InterruptedException ignored) {}
        polling = false;
        if (pollThread != null) { try { pollThread.interrupt(); } catch (Exception ignored) {} }
        if (my == epoch) {
            running = false;
            proc = null;
            notifyTunnels();
        }
        if (!userStopped && !e.fatal) {
            postEvent("隧道已断开", "cpolar 客户端退出（code=" + e.code
                    + "），守护将自动重连");
        }
        return e;
    }

    private void stopTunnel() {
        polling = false;
        Process p = proc;
        proc = null;
        if (p != null) { try { p.destroy(); } catch (Exception ignored) {} }
        if (readerThread != null) { try { readerThread.interrupt(); } catch (Exception ignored) {} }
        if (pollThread != null) { try { pollThread.interrupt(); } catch (Exception ignored) {} }
        if (guardThread != null && guardThread != Thread.currentThread()) {
            try { guardThread.interrupt(); } catch (Exception ignored) {}
        }
        running = false;
        starting = false;
        waiting = false;
        startAt = 0;
        sp().edit().putBoolean("running", false).putString("exit", "user").commit();
        append(this, "[停止] 已请求停止（不会自动重连）");
        notifyTunnels();
    }

    /** 通知栏每 3 秒刷新实时速度（可在设置页关闭）。 */
    private void startNotifier(final long my) {
        notifierThread = new Thread(new Runnable() {
            @Override public void run() {
                while (my == epoch && !userStopped) {
                    try { Thread.sleep(1000); } catch (Exception e) { break; }
                    if (my != epoch || userStopped) break;
                    try { notifyTunnels(); } catch (Exception ignored) {}
                }
            }
        }, "cpolar-notify");
        notifierThread.setDaemon(true);
        notifierThread.start();
    }

    // ------------------------------------------------------------ 内核与轮询

    public static File binary(Context c) {
        File custom = new File(c.getFilesDir(), "bin/cpolar");
        if (custom.exists() && custom.length() > 100000) return custom;
        return new File(c.getApplicationInfo().nativeLibraryDir, "libcpolar.so");
    }

    public static String binaryInfo(Context c) {
        File f = binary(c);
        if (!f.exists()) return "本机 ABI 未内置内核 · 请导入自定义内核";
        boolean custom = f.getPath().contains("/bin/cpolar");
        return (custom ? "已导入自定义内核" : "内置官方 ARM 客户端 (2022)")
                + "  ·  " + (f.length() / 1024 / 1024) + " MB";
    }

    private void startPolling() {
        polling = true;
        // v4.0.3：后台定时测延迟（独立 daemon 线程，只写缓存，不碰主线程）
        String hp = CpolarApi.TEST_TARGETS[0];
        int ci = hp.lastIndexOf(':');
        String lh = ci > 0 ? hp.substring(0, ci) : hp;
        int lp = 443;
        if (ci > 0) try { lp = Integer.parseInt(hp.substring(ci + 1)); }
                catch (Exception ignored) {}
        LatencyWorker.start(this, "cpolar", lh, lp,
                new Runnable() { @Override public void run() { notifyTunnels(); } });
        pollThread = new Thread(new Runnable() {
            @Override public void run() {
                while (polling && running) {
                    String json = get(CpolarUrls.API_4040);
                    // v4.0.1：面板摘要只在这里（子线程）算好写缓存，
                    // 通知构建一律读缓存，杜绝主线程 NetworkOnMainThreadException
                    sp().edit()
                            .putString("panelCache", json.length() > 0
                                    ? CpolarUrls.parseApi(json).size() + " 条在线 · 本机 4040（非服务端统计）"
                                    : "隧道未启动 · 本地接口不可用")
                            .putString("panelRawCache", json).commit();
                    if (json.length() > 0) {
                        List<CpolarUrls.U> api = CpolarUrls.parseApi(json);
                        if (!api.isEmpty()) {
                            List<CpolarUrls.U> old = CpolarUrls.deserialize(sp().getString("urls", ""));
                            saveUrls(CpolarUrls.merge(old, api));
                            notifyTunnels();
                        }
                    }
                    try { Thread.sleep(6000); } catch (Exception e) { break; }
                }
                LatencyWorker.stop();
            }
        }, "cpolar-poll");
        pollThread.setDaemon(true);
        pollThread.start();
    }

    private void saveUrls(List<CpolarUrls.U> l) {
        sp().edit().putString("urls", CpolarUrls.serialize(l))
                .putLong("urlsAt", System.currentTimeMillis()).commit();
    }

    private String get(String urlStr) {
        HttpURLConnection c = null;
        try {
            URL u = new URL(urlStr);
            c = (HttpURLConnection) u.openConnection();
            c.setConnectTimeout(1500);
            c.setReadTimeout(1500);
            c.setRequestMethod("GET");
            if (c.getResponseCode() != 200) return "";
            InputStream is = c.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n, total = 0;
            while ((n = is.read(b)) > 0) {
                bos.write(b, 0, n);
                total += n;
                if (total > 65536) break;
            }
            is.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Exception e) { return ""; }
        finally { if (c != null) c.disconnect(); }
    }

    // ------------------------------------------------------------ 通知

    private void createChannels() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel m = new NotificationChannel(CH_MAIN, "Cpolar 隧道",
                NotificationManager.IMPORTANCE_LOW);
        m.setDescription("常驻运行状态与公网地址");
        nm.createNotificationChannel(m);
        NotificationChannel e = new NotificationChannel(CH_EVENT, "隧道事件",
                NotificationManager.IMPORTANCE_DEFAULT);
        e.setDescription("掉线 / 重连 / 网络恢复等可清除提醒");
        nm.createNotificationChannel(e);
    }

    /** v4.0.1：通知构建永不抛异常，任何失败都降级成极简通知，
     *  否则 startForeground() 里的异常会直接把进程带崩（原闪退主因）。 */

    // ============================================================ 第十八步：一条隧道一条通知 + 真实探活
    private static final int NOTIFY_TUNNEL_BASE = 3101;
    private static volatile long lastLocalProbeAt = 0L, lastPublicProbeAt = 0L;

    private java.util.List<CpolarTunnel> cpoTunnels() {
        try { return CpolarConfig.parse(CpolarConfig.read(this)); }
        catch (Throwable t) { return new java.util.ArrayList<CpolarTunnel>(); }
    }
    private String cpoDomain(CpolarTunnel t, int idx) {
        try {
            java.util.List<CpolarUrls.U> us =
                    CpolarUrls.deserialize(sp().getString("urls", ""));
            for (int i = 0; i < us.size(); i++) {
                CpolarUrls.U u = us.get(i);
                if (u.name != null && u.name.equals(t.name)) return shortUrl(u.url);
            }
            if (idx < us.size()) return shortUrl(us.get(idx).url);
        } catch (Throwable ignored) {}
        if (t.hostname.length() > 0) return t.hostname;
        if (t.subdomain.length() > 0) return t.subdomain;
        return t.remoteAddr.length() > 0 ? t.remoteAddr : "";
    }
    private static String shortUrl(String u) {
        if (u == null) return "";
        try {
            android.net.Uri x = android.net.Uri.parse(u);
            String h = x.getHost();
            if (h == null) return u;
            return (x.getPort() > 0 ? h + ":" + x.getPort() : h);
        } catch (Throwable t) { return u; }
    }

    private Notification frontNotification() {
        java.util.List<CpolarTunnel> ts = cpoTunnels();
        if (!ts.isEmpty()) {
            try { return buildTunnelNotification(ts.get(0), 0); }
            catch (Throwable ignored) {}
        }
        return buildNotification();
    }
    private void notifyTunnels() {
        try { probeWeb(); } catch (Throwable ignored) {}
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            java.util.List<CpolarTunnel> ts = cpoTunnels();
            if (ts.isEmpty()) { nm.notify(NOTIFY_ID, buildNotification()); }
            else {
                for (int i = 0; i < ts.size(); i++) {
                    try {
                        nm.notify(i == 0 ? NOTIFY_ID : NOTIFY_TUNNEL_BASE + i,
                                buildTunnelNotification(ts.get(i), i));
                    } catch (Throwable ignored) {}
                }
                for (int j = ts.size(); j < ts.size() + 8; j++) nm.cancel(NOTIFY_TUNNEL_BASE + j);
            }
        } catch (Throwable ignored) {}
    }
    private void cancelTunnelNotifications() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            for (int j = 0; j < 16; j++) nm.cancel(NOTIFY_TUNNEL_BASE + j);
        } catch (Throwable ignored) {}
    }

    private Notification buildTunnelNotification(CpolarTunnel t, int idx) {
        SharedPreferences p = sp();
        String name = t.name.length() > 0 ? t.name : "隧道 " + (idx + 1);
        String dom = cpoDomain(t, idx);
        String local = "127.0.0.1:" + t.addr;
        String[] tv = net.lyu323.unified.LinkTruth.read(this, "cpolar");
        String ph = phase();
        String badge = tv[1].length() > 0 ? tv[1] : ph;
        String diag = tv[2];
        if (tv[3].length() > 0) diag = diag + (diag.length() > 0 ? "  ·  " : "") + tv[3];

        String ttl = name + "  ·  CPO";
        String line = (badge.length() > 0 ? badge : ph)
                + (isBusy() ? "  ·  已运行 " + guardUptime() : "");
        if (diag.length() == 0 && dom.length() > 0) line = line + "  ·  " + dom;

        StringBuilder big = new StringBuilder();
        big.append("状态  ").append(badge.length() > 0 ? badge : ph);
        if (isBusy()) big.append("  ·  已运行 ").append(guardUptime());
        big.append('\n');
        big.append("节点  地区 ").append(t.region.length() > 0 ? t.region : "—")
           .append("  ·  ").append(t.proto.toUpperCase()).append('\n');
        big.append("本地  ").append(local).append('\n');
        big.append("公网  ").append(dom.length() > 0 ? dom : "—").append('\n');
        big.append("守护  ").append(guardLabel(this)).append('\n');
        if (guardStartedAt > 0 || startAt > 0)
            big.append("开始  ").append(guardStartText()).append('\n');
        if (diag.length() > 0) big.append("诊断  ").append(diag).append('\n');

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(this, CH_MAIN);
        else b = new Notification.Builder(this);
        Icon ic = NotifyIcon.create(this);
        b.setSmallIcon(ic != null ? ic : Icon.createWithResource(this, android.R.drawable.stat_sys_upload));
        Intent back = new Intent(this, MainActivity.class).putExtra("fromNotify", true);
        PendingIntent pi = PendingIntent.getActivity(this, 500 + idx, back,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        b.setContentTitle(ttl).setContentText(line).setContentIntent(pi)
                .setOngoing(!isFailed()).setOnlyAlertOnce(true);
        if (guardStartedAt > 0 || startAt > 0) {
            b.setWhen(startAt > 0 ? startAt : guardStartedAt).setShowWhen(true);
            b.setSubText("开始 " + guardStartShort() + "  ·  已运行 " + guardUptime());
        }
        b.setStyle(new Notification.BigTextStyle()
                .setBigContentTitle(ttl)
                .setSummaryText(dom.length() > 0 ? dom : name)
                .bigText(styledBig(big.toString().trim())));
        if (dom.length() > 0) {
            try {
                Intent v = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(
                        dom.contains(".") ? "http://" + dom : dom));
                v.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                b.addAction(android.R.drawable.ic_menu_view, "打开地址",
                        PendingIntent.getActivity(this, 600 + idx, v,
                                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            } catch (Throwable ignored) {}
        }
        b.addAction(android.R.drawable.ic_media_pause, "停止",
                PendingIntent.getService(this, 700 + idx,
                        new Intent(this, CpolarService.class).setAction(ACTION_STOP),
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return b.build();
    }

    private void probeWeb() {
        long now = System.currentTimeMillis();
        SharedPreferences p = sp();
        if (now - lastLocalProbeAt > 3000) {
            lastLocalProbeAt = now;
            boolean webOn = net.lyu323.unified.BuiltinWeb.isRunning();
            String v = webOn
                    ? rawPing("127.0.0.1", net.lyu323.unified.BuiltinWeb.port(), false, "/__launcher_ping", 1500)
                    : "STOPPED";
            String pl = v.contains(net.lyu323.unified.BuiltinWeb.PING_BODY) ? "ok" : (webOn ? "fail" : "stopped");
            p.edit().putString("probeLocal", pl).putLong("probeAt", now).commit();
            maybeRestartWeb(p, pl);
        }
        if (now - lastPublicProbeAt > 8000) {
            lastPublicProbeAt = now;
            String dom = "";
            try {
                java.util.List<CpolarUrls.U> us = CpolarUrls.deserialize(p.getString("urls", ""));
                for (int i = 0; i < us.size(); i++) {
                    String d = cleanDom(shortUrl(us.get(i).url));
                    if (d.contains(".")) { dom = d; break; }
                }
            } catch (Throwable ignored) {}
            String rawSt = "skip", rawMsg = "";
            if (!isBusy()) { rawMsg = "隧道未运行，跳过公网探活"; }
            else if (dom.length() == 0 || !dom.contains(".")) {
                rawMsg = "该隧道没有公网域名（端口型或未返回 dorp）";
            } else if (!net.lyu323.unified.BuiltinWeb.isRunning()) {
                rawMsg = "内置网站未启动，跳过公网探活";
            } else {
                // 候选 Host：连接地址 + 官方配置里所有 custom_domains / subdomain。
                // 节点靠 Host 头选 HTTP vhost，只试连接地址容易误判成「页面不存在」。
                java.util.ArrayList<String> hosts = new java.util.ArrayList<String>();
                hosts.add(dom);
                                try {
                    java.util.List<CpolarUrls.U> us = CpolarUrls.deserialize(p.getString("urls", ""));
                    for (int q = 0; q < us.size() && hosts.size() < 4; q++) {
                        String h = cleanDom(shortUrl(us.get(q).url));
                        if (h.contains(".") && !hosts.contains(h)) hosts.add(h);
                    }
                } catch (Throwable ignored) {}
                String hit = "", anyReply = "", err = "";
                for (int q = 0; q < hosts.size(); q++) {
                    String h = hosts.get(q);
                    String[] hp = splitHostPort(h, 80);
                    String hh = hp[0];
                    int pt = 80;
                    try { pt = Integer.parseInt(hp[1]); } catch (Throwable ignored) {}
                    String v = rawPing(hh, pt, false, "/__launcher_ping", 2500, h);
                    if (v.contains(net.lyu323.unified.BuiltinWeb.PING_BODY)) { hit = h; break; }
                    if (!v.startsWith("ERR:") && v.length() > 0 && anyReply.length() == 0) anyReply = v;
                    if (v.startsWith("ERR:") && err.length() == 0) err = v;
                    // 80 连不上才试 443，避免每轮多一次 TLS 握手
                    if (v.startsWith("ERR:")) {
                        String v2 = rawPing(hh, 443, true, "/__launcher_ping", 2500, h);
                        if (v2.contains(net.lyu323.unified.BuiltinWeb.PING_BODY)) { hit = h; break; }
                        if (!v2.startsWith("ERR:") && v2.length() > 0 && anyReply.length() == 0) anyReply = v2;
                    }
                }
                if (hit.length() > 0) {
                    rawSt = "ok"; rawMsg = "公网可访问 · " + hit;
                } else if (anyReply.contains("页面不存在") || anyReply.contains("Powered by ChmlFrp")) {
                    rawSt = "404"; rawMsg = "节点返回「页面不存在」· HTTP Host 未匹配到隧道 vhost";
                } else if (anyReply.length() > 0) {
                    rawSt = "404"; rawMsg = "节点返回了其它页面 · 请求未转发到内置网站";
                } else {
                    rawSt = "fail"; rawMsg = "探测超时或被拒 · " + shortPingErr(err);
                }
            }
            // 去抖：连续 2 次一致才切换，避免 404 / fail 来回横跳
            String committed = p.getString("probePublic", "");
            String pending = p.getString("probePending", "");
            int pc = rawSt.equals(pending) ? p.getInt("probePendingCnt", 0) + 1 : 1;
            p.edit().putString("probePending", rawSt).putInt("probePendingCnt", pc).commit();
            String useSt = committed, useMsg = p.getString("probeMsg", "");
            if (pc >= 2 || "ok".equals(rawSt) || committed.length() == 0 || "skip".equals(committed)) {
                useSt = rawSt; useMsg = rawMsg;
                p.edit().putString("probePublic", rawSt).putString("probeMsg", rawMsg).commit();
            }
            String pl = p.getString("probeLocal", "");
            double flow = Traffic.rxSpeed + Traffic.txSpeed;
            commitTruth(p, isBusy(), isFailed(), useSt, pl, dom, net.lyu323.unified.BuiltinWeb.port(), flow, p.getString("tunnelState", ""));
        }
    }

    /** 把守护/官方/本地/公网/流量合成一句话，所有 UI 只认这一份。 */
    private static void commitTruth(SharedPreferences p, boolean busy, boolean failed,
                                    String st, String pl, String dom, int webPort,
                                    double flow, String official) {
        boolean hasTraffic = flow > 2048;
        boolean officialUp = official.contains("在线") || official.contains("online")
                || official.equalsIgnoreCase("true") || official.trim().equals("1");
        String state, title, msg, hint, note;
        if (failed) {
            state = net.lyu323.unified.LinkTruth.NOREPLY; title = "✕ 启动失败";
            msg = "frpc 启动失败"; hint = "查看日志页错误详情"; note = "";
        } else if (!busy) {
            state = net.lyu323.unified.LinkTruth.IDLE; title = "隧道未运行";
            msg = ""; hint = ""; note = "";
        } else if ("ok".equals(st)) {
            state = net.lyu323.unified.LinkTruth.OK; title = "✓ 本地与公网均可访问";
            msg = "公网 /__launcher_ping 已拿到内置网站响应 · " + dom;
            hint = ""; note = "";
        } else if ("stopped".equals(pl) || "fail".equals(pl)) {
            state = net.lyu323.unified.LinkTruth.LOCAL; title = "⚠ 本机服务未响应";
            msg = "内置网站端口 " + webPort + " 未响应 /__launcher_ping";
            hint = "去功能页点「重新拉起网站」，或确认端口与隧道本地地址一致";
            note = "";
        } else if (hasTraffic || officialUp || "404".equals(st)) {
            // 官网在线 / 有实时流量 → 隧道是通的，只是 HTTP 请求没转发到本机。
            // 不再武断写「隧道未注册」「公网未连通」。
            state = net.lyu323.unified.LinkTruth.VHOST;
            title = "⚠ 隧道已连通 · HTTP 请求未命中本机";
            msg = "节点返回「页面不存在」或探活未拿到内置网站响应；"
                    + (hasTraffic ? "但链路有实时流量，隧道并非未注册。" : "官方显示在线，链路并非不通。");
            hint = "检查隧道类型是否为 http、custom_domains / subdomain 是否与 "
                    + dom + " 一致、本地端口是否 " + webPort + "；也可试 https 访问";
            note = hasTraffic ? "实时 " + flowText(flow) + "/s，链路在传数据"
                              : "官网状态可能延迟 1-2 分钟，以实时流量为准";
        } else {
            state = net.lyu323.unified.LinkTruth.NOREPLY; title = "⚠ 公网探测无响应";
            msg = "公网 " + dom + " 连接超时或被拒，且当前无实时流量";
            hint = "确认节点可用、域名 DNS 已生效，或点「重新校准」重拉官方配置";
            note = "";
        }
        net.lyu323.unified.LinkTruth.commit(p, state, title, msg, hint, note);
    }
    private static String flowText(double b) {
        if (b < 1024) return String.format(java.util.Locale.getDefault(), "%.0f B", b);
        if (b < 1048576) return String.format(java.util.Locale.getDefault(), "%.1f KB", b / 1024);
        return String.format(java.util.Locale.getDefault(), "%.1f MB", b / 1048576);
    }

    /** 本地连续 2 次探不到、但落盘状态是「应运行」→ 自动把网站拉回来。 */
        private void maybeRestartWeb(SharedPreferences p, String pl) {
        if ("fail".equals(pl) && net.lyu323.unified.BuiltinWeb.shouldRun(this)) {
            int n = p.getInt("probeLocalFail", 0) + 1;
            p.edit().putInt("probeLocalFail", n).commit();
            if (n >= 2) {
                boolean ok = net.lyu323.unified.BuiltinWeb.restart(this);
                p.edit().putInt("probeLocalFail", 0)
                        .putInt("autoRecover", p.getInt("autoRecover", 0) + 1)
                        .putString("autoRecoverAt", new java.text.SimpleDateFormat("HH:mm:ss",
                                java.util.Locale.getDefault()).format(new java.util.Date()))
                        .commit();
                append(this, "[网站] 本地探活连续 2 次无响应，已自动重启内置网站 · "
                        + (ok ? "成功" : "失败"));
            }
        } else {
            p.edit().putInt("probeLocalFail", 0).commit();
        }
    }

    /** 去掉 http(s):// 与路径，只留 host[:port]。 */
    private static String cleanDom(String d) {
        if (d == null) return "";
        d = d.trim();
        int i = d.indexOf("://");
        if (i >= 0) d = d.substring(i + 3);
        i = d.indexOf('/');
        if (i >= 0) d = d.substring(0, i);
        return d.trim();
    }
    private static String[] splitHostPort(String d, int defPort) {
        String h = d;
        int p = defPort;
        int c = d.lastIndexOf(':');
        if (c > 0) {
            try { p = Integer.parseInt(d.substring(c + 1)); h = d.substring(0, c); }
            catch (Throwable ignored) {}
        }
        return new String[]{h, String.valueOf(p)};
    }
    /** 简短错误原因，不把几十行堆栈塞进通知。 */
    private static String shortPingErr(String v) {
        if (v == null) return "无响应";
        String x = v.replace('\n', ' ').replace('\r', ' ').trim();
        if (x.startsWith("ERR:")) x = x.substring(4);
        if (x.contains("Cleartext")) return "系统明文限制（已改用裸 Socket 重试）";
        if (x.contains("timeout") || x.contains("timed out")) return "连接超时";
        return x.length() > 62 ? x.substring(0, 62) + "…" : (x.length() > 0 ? x : "无响应");
    }

    /**
     * 第十九步：裸 Socket 发 HTTP/1.1，不经过 HttpURLConnection。
     * targetSdk 35 默认禁止明文 HTTP，HttpURLConnection 会抛
     * "Cleartext HTTP traffic to xxx not permitted"，把「能连上」误报成「公网无响应」。
     * 原生 Socket 不受 NetworkSecurityPolicy 的明文检查，能真实探到节点返回的页面。
     */
    private static String rawPing(String host, int port, boolean tls,
                                  String path, int timeout) {
        return rawPing(host, port, tls, path, timeout, host);
    }
    /** hostHeader 与连的 host 可以不同：HTTP 隧道靠 Host 头选 vhost。 */
    private static String rawPing(String host, int port, boolean tls,
                                  String path, int timeout, String hostHeader) {
        java.net.Socket sk = null;
        try {
            if (tls) {
                javax.net.ssl.SSLSocket s = (javax.net.ssl.SSLSocket)
                        javax.net.ssl.SSLSocketFactory.getDefault().createSocket();
                s.connect(new java.net.InetSocketAddress(host, port), timeout);
                s.setSoTimeout(timeout);
                s.startHandshake();
                sk = s;
            } else {
                sk = new java.net.Socket();
                sk.connect(new java.net.InetSocketAddress(host, port), timeout);
                sk.setSoTimeout(timeout);
            }
            String req = "GET " + path + " HTTP/1.1\r\n"
                    + "Host: " + hostHeader + "\r\n"
                    + "User-Agent: LauncherProbe/1.0\r\n"
                    + "Accept: */*\r\nConnection: close\r\n\r\n";
            sk.getOutputStream().write(req.getBytes("UTF-8"));
            sk.getOutputStream().flush();
            java.io.InputStream is = sk.getInputStream();
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n, total = 0;
            while (total < 4096 && (n = is.read(buf)) > 0) {
                bos.write(buf, 0, n); total += n;
            }
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            String m = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            return "ERR:" + m;
        } finally {
            if (sk != null) try { sk.close(); } catch (Throwable ignored) {}
        }
    }
    // ============================================================ 第十八步结束

    private Notification buildNotification() {
        try { return buildNotificationInner(); }
        catch (Throwable t) {
            net.lyu323.unified.CrashLog.record(this, "cpo.buildNotification", t);
            return minimalNotification();
        }
    }

    private Notification minimalNotification() {
        try {
            createChannels();
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, CH_MAIN) : new Notification.Builder(this);
            return b.setSmallIcon(android.R.drawable.stat_sys_upload)
                    .setContentTitle("Cpolar · 隧道服务")
                    .setContentText("正在启动…").setOngoing(true)
                    .setOnlyAlertOnce(true).build();
        } catch (Throwable t) {
            return new Notification.Builder(this)
                    .setSmallIcon(android.R.drawable.stat_sys_upload)
                    .setContentTitle("Cpolar").setContentText("隧道服务").build();
        }
    }

    /**
     * v4.0.2：通知正文纯构建函数。
     *
     * 不碰 NotificationManager、不发通知、不读网络，只做本机取值与字符串拼接，
     * 因此可以在 App 内「通知体检」里穷举所有字段组合跑一遍，把越界提前暴露。
     * 所有速度一律走 Traffic.latest() / Traffic.peaks()，禁止下标 history()。
     */
    public static String composeBig(Context c, long fields, int density, String fold,
                                    boolean running, long startAt,
                                    java.util.List<CpolarUrls.U> urls,
                                    int tunnels, String state) {
        StringBuilder big = new StringBuilder();
        if (running && startAt > 0) {
            big.append("开始  ").append(startedAtText(startAt)).append('\n');
            big.append("\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500").append('\n');
        }
        big.append(state);
        if (guardUptime().length() > 0)
            big.append("  ·  已运行 ").append(guardUptime());
        if (waiting) big.append("  ·  正在重连");
        big.append('\n');
        if (density == 0) {
            // 紧凑 5 行：OriginOS 等 ROM 对 BigTextStyle 行数有硬上限
            big.append("隧道  ").append(tunnels).append(" 条 · 地址 ").append(urls.size()).append(" 个\n");
            if (!urls.isEmpty()) big.append("").append('\n');
            big.append("↑↓  ").append(Units.fmt(c, Traffic.latest()[0])).append("/s\n");
            big.append(NetProbe.cached(c, "cpolar")).append('\n');
            big.append("守护  ").append(guardLabel(c));
        } else {
            if (NotifyFields.has(fields, 0)) big.append("状态  ").append(state).append('\n');
            if (NotifyFields.has(fields, 1)) big.append("隧道  ").append(tunnels).append(" 条\n");
            if (NotifyFields.has(fields, 2)) big.append("内核  ").append(CpolarKernel.typeLabel()).append('\n');
            if (NotifyFields.has(fields, 3)) big.append("节点  ").append(CpolarKernel.node()).append('\n');
            if (NotifyFields.has(fields, 4))
                big.append("地址  ").append(urls.isEmpty() ? "—"
                        : net.lyu323.unified.cpo.Privacy.url(c, urls.get(0).url)).append('\n');
            if (NotifyFields.has(fields, 5)) big.append("地址数  ").append(urls.size()).append(" 个\n");
            if (NotifyFields.has(fields, 6)) big.append("守护  ").append(guardLabel(c)).append('\n');
            if (NotifyFields.has(fields, 7)) big.append("网络  ").append(netType(c)).append('\n');
            SharedPreferences sp2 = prefs(c);
            if (NotifyFields.has(fields, 8)) big.append("主题  ")
                    .append(Theme.of(sp2.getInt("themeId", 0)).name).append('\n');
            if (NotifyFields.has(fields, 9) && running) {
                double[] sp3 = Traffic.latest();
                big.append("速度  ↑").append(Units.fmt(c, sp3[0])).append("/s  ↓")
                   .append(Units.fmt(c, sp3[1])).append("/s\n");
            }
            long[] tot = Traffic.grandTotal();          // 只取一次，原来是两次重复调用
            if (NotifyFields.has(fields, 10)) big.append("本次  ")
                    .append(Units.fmt(c, tot[0])).append('\n');
            if (NotifyFields.has(fields, 11)) big.append("累计  ")
                    .append(Units.fmt(c, tot[1])).append('\n');
            // v4.0.1 这里取的是 history 最后一个下行采样，根本不是峰值
            if (NotifyFields.has(fields, 12)) big.append("峰值  ")
                    .append(Units.fmt(c, Traffic.peaks()[1])).append("/s\n");
            if (NotifyFields.has(fields, 13)) big.append("面板  ")
                    .append(sp2.getString("panelCache", "隧道未启动 · 本地接口不可用")).append('\n');
            if (NotifyFields.has(fields, 14)) big.append("口径  ")
                    .append(Units.modeLabel(c)).append('\n');
            // v4.0.3：延迟只读缓存，绝不在通知构建里发网络请求
            if (NotifyFields.has(fields, 15)) big.append(NetProbe.cached(c, "cpolar")).append('\n');
            if (density == 2 && urls.size() > 1) {
                big.append("── 全部地址 ──\n");
                for (CpolarUrls.U u : urls) {
                    String uv = "";
                    try { uv = u.url; } catch (Throwable ignored) {}
                    big.append(u.proto).append("  ").append(uv.length() > 0 ? uv : "—").append('\n');
                }
            }
        }
        return big.toString();
    }

    private Notification buildNotificationInner() {
        Ui.apply(Theme.resolve(this, sp().getInt("themeId", 0)));
        List<CpolarUrls.U> urls = CpolarUrls.deserialize(sp().getString("urls", ""));
        int tunnels = CpolarConfig.count(CpolarConfig.read(this));
        String state = stateLabel();
        String title = "Cpolar · " + state + (tunnels > 1 ? " · " + tunnels + " 条隧道" : "");

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(this, CH_MAIN);
        else b = new Notification.Builder(this);
        Icon icon = NotifyIcon.create(this);
        b.setSmallIcon(icon != null ? icon
                : Icon.createWithResource(this, android.R.drawable.stat_sys_upload));
        Intent back = new Intent(this, MainActivity.class).putExtra("fromNotify", true);
        PendingIntent pi = PendingIntent.getActivity(this, 0, back,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        String first = urls.isEmpty() ? (running ? "正在获取公网地址…" : "点「启动隧道」即可连接")
                : "";
        // 折叠行可显示速度 / 地址 / 隧道 / 节点（对齐 ChmlFrp 的「折叠行内容」设置）
        String fold = sp().getString("foldLine", "speed");
        if ("speed".equals(fold) && running) {
            // v4.0.2：用户日志 CpolarService.java:599 的崩溃点。
            // history() 是 {上行序列, 下行序列}，不能当下标时间序列用；
            // 空序列时 hist[1][0] 会抛 length=0; index=0。一律走 latest()。
            double[] sp2 = Traffic.latest();
            first = "↑" + Units.fmt(this, sp2[0]) + "/s  ↓" + Units.fmt(this, sp2[1]) + "/s";
        } else if ("tunnel".equals(fold)) {
            first = tunnels + " 条隧道 · " + CpolarKernel.typeLabel();
        } else if ("node".equals(fold)) {
            first = CpolarKernel.node();
        }
        if (guardUptime().length() > 0) {
            first = first + "  ·  已运行 " + guardUptime()
                    + (waiting ? "  ·  重连中" : "");
            b.setSubText("开始 " + guardStartShort() + "  ·  已运行 " + guardUptime()
                    + (waiting ? "  ·  重连中" : ""));
            b.setWhen(startAt > 0 ? startAt : guardStartedAt).setShowWhen(true);
        }
        b.setContentTitle(title).setContentText(first).setContentIntent(pi)
                .setOngoing(running).setOnlyAlertOnce(true);

        // v4.0.2：正文构建抽成纯静态 composeBig()，自检可直接复用同一份逻辑，
        // 避免「通知里一套、自检里一套」再次出现契约漂移。
        long fields = NotifyFields.read(sp());
        int density = sp().getInt("notifyDensity", 1); // 0 紧凑 1 标准 2 全量
        String big = composeBig(this, fields, density, fold, running, startAt,
                urls, tunnels, state);
        String bigAll = big + (running ? "" : "\n\n点此返回启动器，或点下方「▶ 启动隧道」");
        b.setStyle(new Notification.BigTextStyle()
                .setBigContentTitle(title).bigText(styledBig(bigAll.trim())));

        if (sp().getBoolean("notifyThemeColor", true)) {
            b.setColor(Ui.BLUE);
            if (Build.VERSION.SDK_INT >= 26 && !Ui.DARK && !Ui.GLASS && !Privacy.silent(this))
                b.setColorized(true);
        }
        if (Build.VERSION.SDK_INT < 26 && Privacy.silent(this))
            b.setPriority(Notification.PRIORITY_MIN);
        b.setVisibility(Privacy.lock(this) ? Notification.VISIBILITY_PRIVATE
                : Notification.VISIBILITY_PUBLIC);

        // 5 组动作组合（对齐 ChmlFrp）；ROM 最多稳定显示 3 个
        if (Build.VERSION.SDK_INT >= 20) {
            int combo = sp().getInt("notifyActions", 0);
            String[] primary = {"A_STOP", "A_START", "A_RESTART", "A_COPY", "A_LOG", "A_URLS"};
            int[][] sets = {
                {0, 1, 2},   // 启停 / 重启 / 复制
                {0, 3, 4},   // 启停 / 打开地址 / 看日志
                {0, 2, 5},   // 启停 / 重启 / 隧道列表
                {1, 3, 4},   // 复制 / 打开 / 日志
                {0, 1, 3},   // 启停 / 复制
            };
            int[] use = sets[Math.max(0, Math.min(combo, sets.length - 1))];
            String[] labels = {"停止", "▶ 启动隧道", "⟳ 重启", "复制地址", "看日志", "隧道列表"};
            int[] icons = {android.R.drawable.ic_media_pause, android.R.drawable.ic_media_play,
                    android.R.drawable.ic_media_ff, android.R.drawable.ic_menu_save,
                    android.R.drawable.ic_menu_view, android.R.drawable.ic_menu_sort_alphabetically};
            String[] acts = {ActionReceiver.A_STOP, ActionReceiver.A_START,
                    ActionReceiver.A_RESTART, ActionReceiver.A_COPY,
                    ActionReceiver.A_LOG, ActionReceiver.A_URLS};
            for (int k = 0; k < use.length; k++) {
                int idx = use[k];
                String label = labels[idx];
                int ic = icons[idx];
                String action = acts[idx];
                if (idx == 0 && !running) { label = "▶ 启动隧道"; ic = android.R.drawable.ic_media_play; action = ActionReceiver.A_START; }
                if (idx == 1 && running) { label = "■ 停止"; ic = android.R.drawable.ic_media_pause; action = ActionReceiver.A_STOP; }
                if (idx == 2 && !running) { label = "看日志"; ic = android.R.drawable.ic_menu_view; action = ActionReceiver.A_LOG; }
                b.addAction(new Notification.Action.Builder(ic, label,
                        act(action, 110 + k)).build());
            }
        }
        return b.build();
    }

    private static String netType(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo n = cm.getActiveNetworkInfo();
            if (n == null) return "无网络";
            if (n.getType() == ConnectivityManager.TYPE_WIFI) return "WiFi";
            if (n.getType() == ConnectivityManager.TYPE_MOBILE) return "蜂窝数据";
            return n.getTypeName();
        } catch (Exception e) { return "未知"; }
    }

    private PendingIntent act(String a, int req) {
        return PendingIntent.getBroadcast(this, req,
                new Intent(this, ActionReceiver.class).setAction(a),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** 供设置页改完通知字段后立刻刷新，不碰隧道进程。 */
    public static void refresh(Context c) {
        try {
            Intent i = new Intent(c, CpolarService.class).setAction(ACTION_REFRESH);
            try {
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
                else c.startService(i);
            } catch (Throwable t) {
                net.lyu323.unified.CrashLog.record(c, "cpo.refresh.startFGS", t);
                try { c.startService(i); } catch (Throwable ignored) {}
            }
        } catch (Exception ignored) {}
    }

    private void refreshNotify() {
        try {
            NotificationManager nm = (NotificationManager)
                    getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(NOTIFY_ID, frontNotification());
        } catch (Exception ignored) {}
    }

    private void postEvent(String t, String x) {
        if (!sp().getBoolean("notifyEvents", true)) return;
        try {
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(this, CH_EVENT);
            else b = new Notification.Builder(this);
            Icon icon = NotifyIcon.create(this);
            b.setSmallIcon(icon != null ? icon
                    : Icon.createWithResource(this, android.R.drawable.stat_sys_upload));
            b.setContentTitle(t).setContentText(x).setAutoCancel(true)
                    .setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setContentIntent(PendingIntent.getActivity(this, 104,
                            new Intent(this, MainActivity.class).putExtra("page", 2),
                            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            NotificationManager nm = (NotificationManager)
                    getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(EVENT_ID, b.build());
        } catch (Exception ignored) {}
    }

    private static String fmt(long ms) {
        long s = ms / 1000;
        return String.format("%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
    }

    // ------------------------------------------------------------ 日志

    /** 折叠连续重复行：重复时改成 ×N，不再刷屏（对齐 ChmlFrp v2.7）。 */
    public static synchronized void append(Context c, String s) {
        if (s == null) return;
        if (s.equals(lastLogLine)) {
            lastLogCount++;
            return;
        }
        if (lastLogCount > 0) {
            writeLine(c, lastLogLine + "  ×" + (lastLogCount + 1));
            lastLogCount = 0;
        }
        lastLogLine = s;
        writeLine(c, s);
    }

    private static void writeLine(Context c, String s) {
        try {
            File f = new File(c.getFilesDir(), "runtime_cpo.log");
            FileOutputStream os = new FileOutputStream(f, true);
            os.write((new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.CHINA)
                    .format(new java.util.Date()) + "  " + s + "\n").getBytes("UTF-8"));
            os.close();
        } catch (Exception ignored) {}
    }

    public static synchronized String readLog(Context c) {
        if (lastLogCount > 0) {
            writeLine(c, lastLogLine + "  ×" + (lastLogCount + 1));
            lastLogCount = 0;
            lastLogLine = "";
        }
        File f = new File(c.getFilesDir(), "runtime_cpo.log");
        if (!f.exists()) return "";
        try {
            FileInputStream is = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = is.read(b)) > 0) bos.write(b, 0, n);
            is.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Exception e) { return ""; }
    }
}

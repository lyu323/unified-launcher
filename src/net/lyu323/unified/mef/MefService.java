package net.lyu323.unified.mef;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * MEF 引擎前台服务：一条隧道一个进程、一条隧道一条通知，与 CHM 的 FrpService 完全独立。
 * 内核 = lib/&lt;abi&gt;/libmefrpc.so -c &lt;官方配置&gt;，配置来自 /auth/proxy/config。
 */
public class MefService extends Service {
    public static final String ACTION_START = "net.lyu323.unified.mef.START";
    public static final String ACTION_STOP  = "net.lyu323.unified.mef.STOP";
    public static final String EXTRA_CONFIGS = "configs";   // 换行分隔的配置文件绝对路径
    public static final String EXTRA_META    = "meta";      // JSON 数组：{id,name,node,type,domain,local}
    private static final String CHANNEL = "mef_tunnel";
    private static final int FG_ID = 9001;

    private static volatile boolean running = false, starting = false, failed = false;
    private static volatile String lastError = "";
    private static volatile long startedAt = 0;
    private static volatile int generation = 0;
    private static final List<Process> PROCS = new ArrayList<Process>();
    private static final List<String> PATHS = new ArrayList<String>();
    private static volatile String metaJson = "[]";
    private static volatile int notifyCount = 0;

    public static boolean isBusy() { return running || starting; }
    public static boolean isFailed() { return failed || (lastError.length() > 0 && !isBusy()); }
    public static String lastError() { return lastError; }
    public static long startedAt() { return startedAt; }
    public static int notifyCount() { return notifyCount; }
    public static String stateLabel() {
        if (failed || (lastError.length() > 0 && !isBusy())) return "✕ 启动失败";
        if (starting) return "◌ 连接中";
        if (running) return "● 运行中";
        return "○ 未运行";
    }
    public static String uptime() {
        if (startedAt <= 0) return "—";
        long s = (System.currentTimeMillis() - startedAt) / 1000;
        return String.format(Locale.getDefault(), "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
    }
    /** 全部配置里的 [段名] 集合，用于给卡片标「本机运行中」。 */
    public static HashSet<String> loadedNames() {
        HashSet<String> out = new HashSet<String>();
        synchronized (PATHS) {
            for (String p : PATHS) out.addAll(MefConfig.loadedNames(appRef, p));
        }
        return out;
    }
    private static Context appRef;

    @Override public void onCreate() {
        super.onCreate();
        appRef = getApplicationContext();
        makeChannel();
    }
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? "" : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopAll(true);
            return START_NOT_STICKY;
        }
        if (!ACTION_START.equals(action)) return START_NOT_STICKY;
        String cfg = intent.getStringExtra(EXTRA_CONFIGS);
        metaJson = intent.getStringExtra(EXTRA_META) == null ? "[]" : intent.getStringExtra(EXTRA_META);
        if (cfg == null || cfg.trim().length() == 0) {
            lastError = "配置为空"; failed = true;
            log("E", "MEF服务", "启动失败：没有可用配置");
            return START_NOT_STICKY;
        }
        generation++;
        failed = false; lastError = ""; starting = true;
        startedAt = System.currentTimeMillis();
        killProcesses();
        synchronized (PATHS) {
            PATHS.clear();
            for (String p : cfg.split("\\n")) if (p.trim().length() > 0) PATHS.add(p.trim());
        }
        startForeground(FG_ID, buildFg());
        final int gen = generation;
        new Thread(new Runnable() {
            @Override public void run() { launchAll(gen); }
        }, "mef-launch").start();
        return START_STICKY;
    }

    private void launchAll(final int gen) {
        List<String> paths;
        synchronized (PATHS) { paths = new ArrayList<String>(PATHS); }
        if (gen != generation) return;
        try {
            MefKernel.commandPath(this);
        } catch (Throwable t) {
            fail("没有可执行的内核：" + t.getMessage()); return;
        }
        int ok = 0;
        log("I", "MEF配置", "内核选择 · " + MefKernel.modeNote()
                + " · 版本 " + MefKernel.version(this).split("\n")[0]);
        for (int i = 0; i < paths.size(); i++) {
            if (gen != generation) return;
            String p = paths.get(i);
            try {
                String[] cmd = MefKernel.command(this, p);
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.redirectErrorStream(true);
                pb.directory(getFilesDir());
                String cfgText = readFile(p);
                boolean toml = MefConfig.looksToml(cfgText);
                String check = MefConfig.validate(cfgText, toml);
                log("I", "MEF配置", "配置 " + new File(p).getName()
                        + " · 格式 " + (toml ? "TOML" : "INI")
                        + " · 命令行 " + cmd[0] + " -c " + cmd[2]
                        + "\u001f" + MefConfig.describe(this, cfgText, cfgText)
                        + (check.length() > 0 ? "\u001f校验：" + check : ""));
                Process pr = pb.start();
                synchronized (PROCS) { PROCS.add(pr); }
                ok++;
                log("I", "MEF内核", "进程已拉起 · " + new File(p).getName()
                        + " · " + MefKernel.version(this).split("\n")[0]);
                watch(pr, gen, p);
            } catch (Throwable t) {
                logStructured("E", "MEF服务", "进程启动失败 · " + new File(p).getName(),
                        String.valueOf(t.getMessage()),
                        "检查内核文件是否可执行、配置路径是否存在；可在日志页导出完整日志");
                lastError = String.valueOf(t.getMessage());
            }
        }
        if (ok == 0) { fail(lastError.length() > 0 ? lastError : "内核无法执行"); return; }
        starting = false; running = true;
        notifyTunnels();
        log("I", "MEF服务", "ME Frp 已启动 " + ok + " 个进程 · " + paths.size() + " 份官方配置"
                + " · 等待内核登录节点（出现 login to server success 才算真正连上）");
    }

    private void watch(final Process pr, final int gen, final String path) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    BufferedReader r = new BufferedReader(new InputStreamReader(pr.getInputStream(), "UTF-8"));
                    String line;
                    String tail = "";
                    while ((line = r.readLine()) != null) {
                        String clean = line.replaceAll("\u001b\\[[0-9;]*m", "").trim();
                        if (clean.length() == 0) continue;
                        String lv = clean.contains("[E]") || clean.toLowerCase().contains("error")
                                || clean.toLowerCase().contains("login to server failed")
                                || clean.toLowerCase().contains("timeout") ? "E" : "I";
                        log(lv, "MEF内核", clean);
                        String why = MefKernel.explain(clean);
                        if (lv.equals("E") && why.length() > 0)
                            log("W", "MEF诊断", "内核报错归因\u001f原因：" + why
                                    + "\u001f原文：" + clip(clean));
                        if (lv.equals("E") && lastError.length() == 0)
                            lastError = why.length() > 0
                                    ? why + "（原文：" + clip(clean) + "）" : clip(clean);
                        tail = clean;
                        if (tail.length() > 200) tail = tail.substring(tail.length() - 200);
                    }
                    r.close();
                    int exit = pr.waitFor();
                    if (gen != generation) return;
                    String why = lastError.length() > 0 ? MefKernel.explain(lastError) : "";
                    if (why.length() == 0) why = "内核主动退出，未拿到明确错误码；常见原因是节点不可达或登录鉴权失败";
                    logStructured("W", "MEF服务", "内核进程退出 · " + new File(path).getName()
                            + " · 退出码 " + exit,
                            why + " · 最后一行内核输出：" + (tail.length() > 0 ? clip(tail) : "无"),
                            "先看上方「MEF内核 / MEF诊断」条目；若持续 connection write timeout，多为内核与官方 frps 协议不兼容或节点出站被拦");
                } catch (Throwable ignored) {}
                if (gen != generation) return;
                synchronized (PROCS) { PROCS.remove(pr); }
                if (gen == generation && aliveCount() == 0) {
                    running = false;
                    if (lastError.length() == 0) lastError = "内核进程已退出";
                    failed = true;
                    MefStore.saveActive(getApplicationContext(), new LinkedHashSet<Integer>());
                    cancelTunnels();
                    logStructured("E", "MEF服务", "全部 MEF 内核已退出 · 隧道启动失败",
                            lastError, "已复位本机启动状态，可直接重试；也可到 ME Frp 面板确认隧道是否被禁用");
                } else notifyTunnels();
            }
        }, "mef-watch").start();
    }
    private int aliveCount() {
        int n = 0;
        synchronized (PROCS) {
            for (Process p : PROCS) {
                try { p.exitValue(); } catch (IllegalThreadStateException e) { n++; }
            }
        }
        return n;
    }
    private String clip(String s) {
        String q = s.replaceAll("\u001b\\[[0-9;]*m", "").trim();
        return q.length() > 160 ? q.substring(0, 160) + "…" : q;
    }
    private String readFile(String path) {
        try {
            java.io.FileInputStream in = new java.io.FileInputStream(path);
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[4096]; int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            in.close();
            return new String(o.toByteArray(), "UTF-8");
        } catch (Throwable t) { return ""; }
    }
    /** 结构化日志：摘要 / 原因 / 建议，日志页会分色展开。 */
    private static void logStructured(String level, String tag, String summary,
                                      String reason, String advice) {
        log(level, tag, summary + "\u001f原因：" + reason + "\u001f建议：" + advice);
    }
    private void fail(String msg) {
        starting = false; running = false; failed = true; lastError = msg;
        MefStore.saveActive(getApplicationContext(), new LinkedHashSet<Integer>());
        log("E", "MEF服务", "启动失败：" + msg);
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(FG_ID, buildFg());
        } catch (Throwable ignored) {}
    }

    private void stopAll(boolean self) {
        generation++;
        killProcesses();
        synchronized (PATHS) { PATHS.clear(); }
        running = false; starting = false; failed = false; lastError = ""; startedAt = 0; metaJson = "[]";
        cancelTunnels();
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
        else stopForeground(true);
        if (self) stopSelf();
    }
    private void killProcesses() {
        synchronized (PROCS) {
            for (Process p : PROCS) try { p.destroy(); } catch (Throwable ignored) {}
            PROCS.clear();
        }
    }

    // ------------------------------------------------------------ 通知
    private void makeChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "ME Frp 隧道",
                NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("ME Frp 每条隧道的运行状态");
        nm.createNotificationChannel(ch);
    }
    private Notification buildFg() {
        Intent open = new Intent(this, net.lyu323.unified.UnifiedActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 3, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop = new Intent(this, MefService.class).setAction(ACTION_STOP);
        PendingIntent ps = PendingIntent.getService(this, 4, stop,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_sys_upload)
                .setContentTitle("ME Frp · " + stateLabel())
                .setContentText("开始 " + hms(startedAt) + " · 已运行 " + uptime())
                .setContentIntent(pi).setOngoing(!failed).setOnlyAlertOnce(true)
                .addAction(android.R.drawable.ic_media_pause, "全部停止", ps);
        return b.build();
    }
    /** 一条隧道一条通知；meta 全部来自官方 /auth/proxy/list 的真实字段。 */
    private void notifyTunnels() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        org.json.JSONArray a;
        try { a = new org.json.JSONArray(metaJson); } catch (Throwable t) { a = new org.json.JSONArray(); }
        notifyCount = a.length();
        for (int i = 0; i < a.length(); i++) {
            org.json.JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            int id = o.optInt("id", 0);
            String name = o.optString("name", "");
            StringBuilder big = new StringBuilder();
            big.append("状态 ").append(stateLabel()).append(" · 已运行 ").append(uptime()).append('\n');
            big.append("开始 ").append(hms(startedAt)).append('\n');
            if (o.optString("node", "").length() > 0) big.append("节点 ").append(o.optString("node", "")).append('\n');
            if (o.optString("type", "").length() > 0) big.append("协议 ").append(o.optString("type", "").toUpperCase()).append('\n');
            if (o.optString("local", "").length() > 0) big.append("本地 ").append(o.optString("local", "")).append('\n');
            if (o.optString("domain", "").length() > 0) big.append("地址 ").append(o.optString("domain", ""));
            Intent st = new Intent(this, MefService.class).setAction(ACTION_STOP);
            PendingIntent pstop = PendingIntent.getService(this, 30000 + id, st,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Intent op = new Intent(this, net.lyu323.unified.UnifiedActivity.class);
            PendingIntent pop = PendingIntent.getActivity(this, 40000 + id, op,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
            b.setSmallIcon(android.R.drawable.stat_sys_upload)
                    .setContentTitle("#" + id + " " + name + " · MEF")
                    .setContentText(stateLabel() + " · 已运行 " + uptime())
                    .setStyle(new Notification.BigTextStyle().bigText(big.toString()))
                    .setContentIntent(pop).setOngoing(true).setOnlyAlertOnce(true)
                    .addAction(android.R.drawable.ic_media_pause, "停止", pstop);
            try { nm.notify(20000 + id, b.build()); } catch (Throwable ignored) {}
        }
        try { nm.notify(FG_ID, buildFg()); } catch (Throwable ignored) {}
    }
    private void cancelTunnels() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        try {
            org.json.JSONArray a = new org.json.JSONArray(metaJson);
            for (int i = 0; i < a.length(); i++) nm.cancel(20000 + a.optJSONObject(i).optInt("id", 0));
        } catch (Throwable ignored) {}
        notifyCount = 0;
    }
    private static String hms(long t) {
        if (t <= 0) return "—";
        return new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date(t));
    }

    // ------------------------------------------------------------ 日志
    /** 与统一壳日志页同一格式，写到独立文件，由日志页合并展示。 */
    public static void log(String level, String tag, String msg) {
        if (appRef == null || msg == null) return;
        try {
            File f = new File(appRef.getFilesDir(), "runtime_mef.log");
            if (f.length() > 512 * 1024) f.delete();
            FileOutputStream os = new FileOutputStream(f, true);
            String body = msg.replace("\r", " ").replace("\n", " ");
            String line = new SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault())
                    .format(new Date()) + "  " + level + "  " + tag + " " + body + "\n";
            os.write(line.getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}
    }

    @Override public void onDestroy() {
        killProcesses();
        running = false; starting = false;
        super.onDestroy();
    }
}

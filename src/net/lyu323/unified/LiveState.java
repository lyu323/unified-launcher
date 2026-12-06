package net.lyu323.unified;

import android.content.Context;
import android.content.Intent;

import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * 【v4.1.0 · 问题 1】「明明运行了却不显示」的统一状态源。
 *
 * 根因有三层，这一层全解决：
 *   ① 首屏状态总览原来是 buildUi 时的一次性快照，之后永远不刷新；
 *   ② 统一壳只能读自己进程里的 FrpService.isRunning()，独立控制台 APK
 *      在别的进程启动隧道时，这里一直是 false；
 *   ③ 部署弹窗也是一次性文本，站点起来后不更新。
 *
 * 方案：
 *   · 跨进程：独立控制台（chmlfrp-launcher / cpolar-launcher）在 Service
 *     启停时发 {@link #ACTION} 广播，本 App 动态注册 RECEIVER_EXPORTED 接收；
 *     统一壳自己的 Service 也发，保证两个来源一致。
 *   · 兜底：每 3 秒异步探测本机 9200 / 4040 管理端口，即使没收到广播，
 *     也能显示「外部控制台可能在运行」。
 *   · 实时：refresher 每 2 秒调 {@link #tick()} + refreshOverview()。
 *
 * 只在本机内存里缓存，不写文件、不联网上传、不读对方私有数据。
 */
public final class LiveState {
    private LiveState() {}

    public static final String ACTION = "net.lyu323.unified.STATE";
    public static final String EXTRA_ENGINE = "engine";   // "chm" / "cpo"
    public static final String EXTRA_RUNNING = "running";
    public static final String EXTRA_FROM = "from";

    private static volatile boolean peerChm = false, peerCpo = false;
    private static volatile long peerChmAt = 0L, peerCpoAt = 0L;
    private static volatile String peerFrom = "";
    private static volatile boolean portChm = false, portCpo = false;
    private static volatile long lastProbe = 0L;
    private static volatile boolean probing = false;

    /** Service 启停时调用；同时更新本进程缓存并广播给其它安装包。 */
    public static void broadcast(Context c, String engine, boolean running, String from) {
        onState(engine, running, from);
        try {
            Intent i = new Intent(ACTION)
                    .putExtra(EXTRA_ENGINE, engine)
                    .putExtra(EXTRA_RUNNING, running)
                    .putExtra(EXTRA_FROM, from == null ? "" : from)
                    // 显式指定本包：Android 8+ 对隐式后台广播有限制，
                    // 指定包名后动态注册的 RECEIVER_EXPORTED 一定能收到
                    .setPackage(c.getPackageName());
            c.sendBroadcast(i);
        } catch (Throwable ignored) {}
    }

    /** BroadcastReceiver 收到后调用。 */
    public static void onState(String engine, boolean running, String from) {
        long now = System.currentTimeMillis();
        if ("chm".equals(engine)) { peerChm = running; peerChmAt = now; }
        else if ("cpo".equals(engine)) { peerCpo = running; peerCpoAt = now; }
        if (from != null && from.length() > 0) peerFrom = from;
    }

    private static boolean fresh(long t) { return t > 0L && System.currentTimeMillis() - t < 20000L; }

    /** 综合判定：本进程 Service > 20 秒内的跨进程广播 > 本机端口探测。 */
    public static boolean chmRunning(Context c) {
        try {
            if (net.lyu323.unified.chm.FrpService.isRunning()) return true;
        } catch (Throwable ignored) {}
        return (fresh(peerChmAt) && peerChm) || portChm;
    }

    public static boolean cpoRunning(Context c) {
        try {
            if (net.lyu323.unified.cpo.CpolarService.isRunning()) return true;
        } catch (Throwable ignored) {}
        return (fresh(peerCpoAt) && peerCpo) || portCpo;
    }

    /** 状态来源说明，给用户看清楚「为什么这里说在运行」。 */
    public static String source(Context c, boolean chm) {
        try {
            if (chm && net.lyu323.unified.chm.FrpService.isRunning()) return "本 App 引擎";
            if (!chm && net.lyu323.unified.cpo.CpolarService.isRunning()) return "本 App 引擎";
        } catch (Throwable ignored) {}
        boolean p = chm ? (fresh(peerChmAt) && peerChm) : (fresh(peerCpoAt) && peerCpo);
        if (p) return "外部控制台" + (peerFrom.length() > 0 ? "（" + peerFrom + "）" : "");
        boolean port = chm ? portChm : portCpo;
        if (port) return "本机管理端口探测";
        return "";
    }

    /** 每 2 秒由 refresher 调；真正探测每 3 秒一次、后台线程、不阻塞 UI。 */
    public static void tick() {
        long now = System.currentTimeMillis();
        if (now - lastProbe < 3000L || probing) return;
        lastProbe = now; probing = true;
        new Thread(new Runnable() {
            @Override public void run() {
                try { portChm = open(9200); } catch (Throwable ignored) {}
                try { portCpo = open(4040); } catch (Throwable ignored) {}
                probing = false;
            }
        }, "live-state-probe").start();
    }

    private static boolean open(int port) {
        Socket s = null;
        try {
            s = new Socket();
            s.connect(new InetSocketAddress("127.0.0.1", port), 260);
            return true;
        } catch (Throwable t) { return false; }
        finally { if (s != null) try { s.close(); } catch (Throwable ignored) {} }
    }

    public static String peerInfo() {
        return "广播缓存 chm=" + peerChm + " cpo=" + peerCpo
                + " · 端口 9200=" + portChm + " 4040=" + portCpo
                + (peerFrom.length() > 0 ? " · 来源 " + peerFrom : "");
    }
}

package net.lyu323.unified;

import android.content.Context;

/**
 * v4.0.3：隧道运行时在后台定时测延迟，写缓存后刷新通知栏。
 *
 * 设计约束（延续 v4.0.1/v4.0.2 的血泪教训）：
 *  - 独立 daemon 线程，绝不碰主线程；
 *  - 只写 SharedPreferences 缓存，通知构建读缓存，主线程零网络；
 *  - 20 秒一次、失败不重试轰炸、stop() 后自然退出；
 *  - 任何异常都吞掉，绝不影响隧道进程。
 */
public final class LatencyWorker {
    private LatencyWorker() {}

    private static volatile Thread thread;
    private static volatile boolean alive;
    private static final long INTERVAL = 20_000L;

    /** 启动定时测速。重复调用会先停掉旧的。 */
    public static synchronized void start(final Context c, final String spName,
                                          final String host, final int port,
                                          final Runnable onUpdated) {
        stop();
        if (host == null || host.length() == 0) return;
        alive = true;
        thread = new Thread(new Runnable() {
            @Override public void run() {
                while (alive) {
                    try {
                        NetProbe.Result r = NetProbe.measure(host, port);
                        NetProbe.save(c.getApplicationContext(), spName, r);
                        if (onUpdated != null) {
                            try { onUpdated.run(); } catch (Throwable ignored) {}
                        }
                    } catch (Throwable ignored) {}
                    try { Thread.sleep(INTERVAL); }
                    catch (Exception e) { return; }
                }
            }
        }, "latency-probe");
        thread.setDaemon(true);
        thread.start();
    }

    /** 手动测一次（调用方在子线程里用），返回详细结果。 */
    public static NetProbe.Result once(Context c, String spName, String host, int port) {
        NetProbe.Result r = NetProbe.measure(host, port);
        NetProbe.save(c.getApplicationContext(), spName, r);
        return r;
    }

    public static synchronized void stop() {
        alive = false;
        Thread t = thread;
        if (t != null && t.isAlive()) t.interrupt();
        thread = null;
    }

    public static boolean running() {
        Thread t = thread;
        return alive && t != null && t.isAlive();
    }
}

package net.lyu323.unified.sakura;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;

/**
 * v6.5.4：把樱花内核收进前台服务，和 CHM / MEF 一样由「启动隧道」隐式拉起。
 * 之前 SakuraKernel 只是一根 daemon 线程 + 一个 Java 子进程，App 退后台后
 * 进程与守护线程会被系统一起回收，表现就是「过一会就停止运行」。
 */
public class SakuraService extends Service {
    public static final String ACTION_START = "net.lyu323.unified.sakura.START";
    public static final String ACTION_STOP  = "net.lyu323.unified.sakura.STOP";
    private static final String CHANNEL = "sakura_tunnel";
    private static final int FG_ID = 9003;

    private final Handler h = new Handler();
    private static Context appRef;
    private volatile boolean watching = false;

    private final Runnable watch = new Runnable() {
        @Override public void run() {
            if (!watching) return;
            try {
                boolean wanted = SakuraStore.running(SakuraService.this);
                if (wanted) {
                    String tok = SakuraStore.token(SakuraService.this);
                    String ids = SakuraStore.targets(SakuraService.this);
                    if (!SakuraKernel.guardAlive()) {
                        // 守护线程被系统回收：按原凭据与原目标重新拉起，不打扰用户
                        SakuraKernel.start(SakuraService.this, tok, ids);
                        SakuraKernel.append("前台服务自检：守护线程已回收，按原参数重新拉起");
                    } else if ("启动失败".equals(SakuraKernel.state())) {
                        // 连续快速退出：作废旧代际再重开，避免死循环里一直显示连接中
                        SakuraKernel.stop(SakuraService.this);
                        SakuraKernel.start(SakuraService.this, tok, ids);
                        SakuraKernel.append("前台服务自检：内核连续快速退出，已重开一代守护");
                    }
                }
                notifyState();
            } catch (Throwable ignored) {}
            h.postDelayed(this, 10000);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        appRef = getApplicationContext();
        makeChannel();
    }
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? "" : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            SakuraKernel.stop(this);
            watching = false;
            h.removeCallbacks(watch);
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        // 系统粘性强拉起（intent 为空）时，按上次用户意图恢复
        if (!ACTION_START.equals(action) && !SakuraStore.running(this))
            return START_NOT_STICKY;
        String tok = SakuraStore.token(this);
        String ids = intent == null ? SakuraStore.targets(this) : intent.getStringExtra("ids");
        if (ids == null || ids.length() == 0) ids = SakuraStore.targets(this);
        if (ids.length() == 0) ids = allIds();
        // v6.5.8：粘性恢复 / 自检同样按节点收敛，避免旧版 frpc 跨节点拉配置失败
        ids = SakuraApi.sameNodeIds(this, ids);
        SakuraStore.setTargets(this, ids);
        startForeground(FG_ID, buildNotification());
        SakuraKernel.start(this, tok, ids);
        if (!watching) {
            watching = true;
            h.postDelayed(watch, 10000);
        }
        return START_STICKY;
    }

    private String allIds() {
        StringBuilder b = new StringBuilder();
        try {
            org.json.JSONArray a = new org.json.JSONArray(SakuraStore.sp(this).getString("tunnels_cache", "[]"));
            for (int i = 0; i < a.length(); i++) {
                org.json.JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                String id = SakuraApi.tunnelRow(o)[0];
                if (id.length() == 0) continue;
                if (b.length() > 0) b.append(',');
                b.append(id);
            }
        } catch (Throwable ignored) {}
        return SakuraApi.sameNodeIds(this, b.toString());
    }

    public static void startTunnels(Context c, String ids) {
        Intent i = new Intent(c, SakuraService.class).setAction(ACTION_START);
        if (ids != null) i.putExtra("ids", ids);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) { c.startService(i); }
    }
    public static void stopTunnels(Context c) {
        try { c.startService(new Intent(c, SakuraService.class).setAction(ACTION_STOP)); }
        catch (Throwable ignored) {}
    }

    private Notification buildNotification() {
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                getPackageManager().getLaunchIntentForPackage(getPackageName()),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, SakuraService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.stat_sys_upload)
                .setContentTitle("樱花隧道 · 前台保活")
                .setContentText("连接 " + SakuraKernel.state()
                        + (SakuraKernel.lastLine().length() > 0 ? "  ·  " + SakuraKernel.lastLine() : ""))
                .setContentIntent(pi)
                .addAction(android.R.drawable.ic_media_pause, "停止", stop)
                .setOngoing(true)
                .build();
    }
    private void notifyState() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(FG_ID, buildNotification());
        } catch (Throwable ignored) {}
    }

    private void makeChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CHANNEL, "樱花隧道",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("樱花 frpc 内核前台保活");
            nm.createNotificationChannel(ch);
        } catch (Throwable ignored) {}
    }

    @Override public void onDestroy() {
        watching = false;
        h.removeCallbacks(watch);
        super.onDestroy();
    }
}

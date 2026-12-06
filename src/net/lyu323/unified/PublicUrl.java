package net.lyu323.unified;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * 【v4.2.0 · 需求 2】把「内网穿透之后的公网网址」聚合成一个数据源。
 *
 * 之前状态卡只有本地站点 / 隧道进程 / 本地端口 / 访问协议，用户看不到
 * 自己到底该把哪个网址发给别人。这里三路汇总，全部只读本机、不联网上传：
 *
 *  ① Cpolar：本机 127.0.0.1:4040/api/tunnels → public_url（最准，隧道起来就有）
 *  ② ChmlFrp：当前 frpc 配置里的 custom_domains / subdomain / remote_port
 *             → {@link net.lyu323.unified.chm.Config#endpoints}
 *  ③ ChmlFrp：面板拉取后缓存的隧道列表 domain 字段（配置没写域名时兜底）
 *
 * 过滤掉 127.0.0.1 / localhost / 内网段，避免把本地地址当公网地址显示。
 * 结果在内存里缓存，{@link #refreshAsync} 每 10 秒由 refresher 调一次，
 * 回调永远走主线程；没有地址时返回空列表，UI 显示「尚未获取到」而不是编造。
 */
public final class PublicUrl {
    private PublicUrl() {}

    public static final class Entry {
        public String url = "", engine = "", name = "", proto = "", local = "";
        public Entry(String u, String e, String n, String p, String l) {
            url = u; engine = e; name = n; proto = p; local = l;
        }
        public boolean web() { return url.startsWith("http://") || url.startsWith("https://"); }
        public String oneLine() {
            return "[" + engine + "] " + url
                    + (name.length() > 0 ? "  · " + name : "")
                    + (local.length() > 0 ? "  → " + local : "");
        }
    }

    private static volatile List<Entry> cache = new ArrayList<Entry>();
    private static volatile long lastAt = 0L;
    private static volatile boolean refreshing = false;
    private static final Handler H = new Handler(Looper.getMainLooper());

    public static List<Entry> cached() { return cache; }

    public static String firstUrl() {
        List<Entry> l = cache;
        return l.isEmpty() ? "" : l.get(0).url;
    }

    /** 主线程安全地触发一次刷新；完成回调也走主线程。 */
    public static void refreshAsync(final Context c, final Runnable onDone) {
        if (refreshing) return;
        refreshing = true;
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Entry> r = resolve(c.getApplicationContext());
                cache = r; lastAt = System.currentTimeMillis();
                refreshing = false;
                H.post(new Runnable() {
                    @Override public void run() { if (onDone != null) onDone.run(); }
                });
            }
        }, "public-url").start();
    }

    /** 同步解析（调用方负责丢子线程）。 */
    public static List<Entry> resolve(Context c) {
        List<Entry> out = new ArrayList<Entry>();
        HashSet<String> seen = new HashSet<String>();

        // ① Cpolar 4040
        try {
            String json = net.lyu323.unified.cpo.CpolarApi.fetchLocal(c);
            for (net.lyu323.unified.cpo.CpolarUrls.U u
                    : net.lyu323.unified.cpo.CpolarUrls.parseApi(json)) {
                add(out, seen, u.url, "Cpolar", u.name, u.proto, u.local);
            }
        } catch (Throwable ignored) {}

        // ② ChmlFrp 当前配置
        try {
            String cfg = net.lyu323.unified.chm.Config.readCurrent(c);
            for (String e : net.lyu323.unified.chm.Config.endpoints(cfg)) {
                add(out, seen, net.lyu323.unified.chm.Config.urlOf(e),
                        "ChmlFrp", "", proto(cfg), localAddr(cfg));
            }
        } catch (Throwable ignored) {}

        // ③ ChmlFrp 面板缓存的隧道域名
        try {
            for (net.lyu323.unified.chm.TunnelStore.T t
                    : net.lyu323.unified.chm.TunnelStore.load(c)) {
                if (t.domain == null) continue;
                String d = t.domain.trim();
                if (!d.startsWith("http")) d = "http://" + d;
                add(out, seen, d, "ChmlFrp", t.name, t.type, t.localIp + ":" + t.localPort);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private static String proto(String cfg) {
        try { return net.lyu323.unified.chm.Config.proxyType(cfg); }
        catch (Throwable t) { return "http"; }
    }
    private static String localAddr(String cfg) {
        try {
            String[] a = net.lyu323.unified.chm.Config.localAddr(cfg);
            return a[0] + ":" + a[1];
        } catch (Throwable t) { return ""; }
    }

    private static void add(List<Entry> out, HashSet<String> seen,
                            String raw, String engine, String name, String proto, String local) {
        if (raw == null) return;
        String u = raw.trim();
        if (u.length() == 0 || u.endsWith("/")) u = u.substring(0, Math.max(0, u.length() - 1));
        if (!isPublic(u)) return;
        String key = u.toLowerCase();
        if (!seen.add(key)) return;
        String p = proto == null ? "" : proto;
        if (p.length() == 0) p = u.startsWith("https") ? "https"
                : u.startsWith("tcp") ? "tcp" : u.startsWith("udp") ? "udp" : "http";
        out.add(new Entry(u, engine, name == null ? "" : name, p, local == null ? "" : local));
    }

    /** 排除本机 / 内网 / 明显不是公网的地址。 */
    public static boolean isPublic(String u) {
        if (u == null) return false;
        String s = u.toLowerCase();
        if (!(s.startsWith("http://") || s.startsWith("https://")
                || s.startsWith("tcp://") || s.startsWith("udp://"))) return false;
        if (s.contains("127.0.0.1") || s.contains("localhost") || s.contains("0.0.0.0")
                || s.contains("192.168.") || s.contains("10.") || s.contains("172.16.")
                || s.contains("172.17.") || s.contains("172.18.") || s.contains("172.19.")
                || s.contains("172.2") || s.contains("169.254")) return false;
        // 纯 IP:端口（没有域名）也可能是节点地址，但配置里 remote_port 拼出来的确实算公网
        return s.length() > 10;
    }

    /** 状态卡用的一行摘要。 */
    public static String summary() {
        List<Entry> l = cache;
        if (l.isEmpty()) return "尚未获取到公网地址";
        return l.size() + " 条 · 首选 " + l.get(0).url;
    }

    /** 分享文本（复制 / ACTION_SEND 用）。 */
    public static String shareText() {
        List<Entry> l = cache;
        if (l.isEmpty()) return "";
        StringBuilder b = new StringBuilder("统一隧道 · 当前公网地址\n\n");
        for (Entry e : l) b.append("· ").append(e.oneLine()).append('\n');
        b.append("\n本地服务由 ChmlFrp / Cpolar 隧道转发，本 App 不提供服务器。");
        return b.toString();
    }

    /** 来源说明，避免把「配置里写的域名」说成「已经连上了」。 */
    public static String note() {
        return "Cpolar 地址来自本机 4040 接口（隧道在线才有）；\n"
             + "ChmlFrp 地址来自当前配置与面板缓存，配置里写了域名不等于已连接，\n"
             + "请以控制台日志的 login / proxy 成功为准。";
    }
}

package net.lyu323.unified;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.PowerManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Enumeration;
import java.util.Locale;

/**
 * 第十八步：内置网站
 * - 模板：默认页 / 文件下载站 / 公告页 / 名片页
 * - 文件下载站：机主在本机放文件，访客「只读下载」，服务端不接受任何写方法
 * - /__launcher_ping：给前台服务做本地/公网真实探活，避免「显示运行中但浏览器 404」
 */
public final class BuiltinWeb {
    private BuiltinWeb() {}

    private static final Object LOCK = new Object();
    /** v5.0.0 站点池：同一时刻可以跑多个端口，每个端口有自己的标题与绑定信息。 */
    private static final class Site {
        ServerSocket sock;
        Thread acceptThread;
        int port;
        String title, bound;
    }
    private static final java.util.LinkedHashMap<Integer, Site> SITES =
            new java.util.LinkedHashMap<Integer, Site>();
    private static volatile boolean running;
    private static volatile int port = 8080;
    private static final java.util.concurrent.atomic.AtomicInteger HITS =
            new java.util.concurrent.atomic.AtomicInteger(0);
    private static volatile String lastPath = "", lastTime = "";
    private static volatile String title = "我的内置网站", bound = "未绑定";
    private static volatile String lastStartError = "";
    private static volatile PowerManager.WakeLock wake;
    private static volatile WifiManager.WifiLock wifi;
    private static volatile Context APP;
    private static volatile long startedAt = System.currentTimeMillis();

    public static final String PING_BODY = "UNIFIED_WEB_OK";
    public static final int TPL_DEFAULT = 0, TPL_DOWNLOAD = 1, TPL_NOTICE = 2, TPL_CARD = 3,
            TPL_COMMUNITY = 4;

    /** 前台服务绑定 Context：网站跑在服务进程里，读模板 / 文件 / 写日志都要用。 */
    public static void attach(Context c) { APP = c.getApplicationContext(); }

    public static boolean isRunning() { return running && !SITES.isEmpty(); }
    public static int port() { return port; }
    /** 站点池为空时读 UI 保存的配置端口，避免探活/通知还写死 8080。 */
    public static int port(Context c) {
        if (!SITES.isEmpty()) return SITES.keySet().iterator().next();
        return configuredPort(c);
    }
    public static int configuredPort(Context c) {
        try {
            int p = c.getSharedPreferences("unified", Context.MODE_PRIVATE).getInt("webPort", 0);
            if (p >= 1 && p <= 65535) return p;
            p = c.getSharedPreferences("chmlfrp", Context.MODE_PRIVATE).getInt("webPort", 0);
            if (p >= 1 && p <= 65535) return p;
        } catch (Throwable ignored) {}
        return 8080;
    }
    public static String lastStartError() { return lastStartError; }
    /** 运行中全部端口（按启动顺序）。 */
    public static int[] ports() {
        int[] out = new int[SITES.size()];
        int i = 0;
        for (Site s : SITES.values()) out[i++] = s.port;
        return out;
    }
    public static int siteCount() { return SITES.size(); }
    public static boolean portRunning(int p) { return SITES.containsKey(p); }
    public static String boundOf(int p) {
        Site s = SITES.get(p);
        return s == null ? "未绑定" : s.bound;
    }
    /** 面板用：单个站点的标题与绑定信息。 */
    public static String titleOf(int p) {
        Site s = SITES.get(p);
        return s == null ? "我的内置网站" : s.title;
    }
    public static long startedAt() { return startedAt; }
    public static int hits() { return HITS.get(); }
    public static String lastPath() { return lastPath; }
    public static String lastTime() { return lastTime; }
    public static String title() { return title; }
    public static String bound() { return bound; }

    private static SharedPreferences wp(Context c) {
        return c.getSharedPreferences("web", Context.MODE_PRIVATE);
    }
    public static File customFile(Context c) { return new File(c.getFilesDir(), "web_custom.html"); }
    private static File stateFile(Context c) { return new File(c.getFilesDir(), "web_state"); }

    // ------------------------------------------------------------ 模板
    public static String[] templateNames() {
        return new String[]{"默认信息页", "文件下载站（只读）", "公告 / 通知页",
                "个人名片页", "社区留言板"};
    }
    public static int template(Context c) {
        int t = wp(c).getInt("webTemplate", TPL_DEFAULT);
        return t < 0 || t > TPL_COMMUNITY ? TPL_DEFAULT : t;
    }
    public static void setTemplate(Context c, int t) {
        if (t < 0 || t > TPL_COMMUNITY) t = TPL_DEFAULT;
        wp(c).edit().putInt("webTemplate", t).commit();
        // 切模板即放弃自定义 HTML，避免用户以为没生效
        if (customFile(c).exists()) customFile(c).delete();
        appendLog(c, "网站模板已切换 · " + templateNames()[t]);
    }
    public static String templateLabel(Context c) { return templateNames()[template(c)]; }

    // ------------------------------------------------------------ 只读文件库
    public static File filesDir(Context c) {
        File d = new File(c.getFilesDir(), "web_files");
        if (!d.exists()) d.mkdirs();
        return d;
    }
    public static File[] files(Context c) {
        File[] fs = filesDir(c).listFiles();
        if (fs == null) return new File[0];
        Arrays.sort(fs, new Comparator<File>() {
            @Override public int compare(File a, File b) { return a.getName().compareToIgnoreCase(b.getName()); }
        });
        return fs;
    }
    /** 机主放文件：文件名安全化，拒绝路径穿越。 */
    public static String addFile(Context c, String rawName, byte[] data) {
        if (rawName == null || data == null) return "";
        String n = new File(rawName).getName().replace("/", "_").replace("\\", "_")
                .replace("\n", "_").replace("\r", "_").trim();
        if (n.length() == 0 || n.equals(".") || n.equals("..")) n = "未命名文件";
        if (n.length() > 90) n = n.substring(0, 90);
        try {
            FileOutputStream os = new FileOutputStream(new File(filesDir(c), n));
            os.write(data); os.close();
            appendLog(c, "已放入可下载文件 · " + n + " · " + data.length + " 字节");
            return n;
        } catch (Throwable t) { return ""; }
    }
    public static boolean removeFile(Context c, String name) {
        try {
            File f = new File(filesDir(c), new File(name).getName());
            if (!f.getCanonicalPath().startsWith(filesDir(c).getCanonicalPath())) return false;
            boolean ok = !f.exists() || f.delete();
            if (ok) appendLog(c, "已移除可下载文件 · " + name);
            return ok;
        } catch (Throwable t) { return false; }
    }
    public static int clearFiles(Context c) {
        int n = 0;
        File[] fs = files(c);
        for (int i = 0; i < fs.length; i++) if (fs[i].delete()) n++;
        appendLog(c, "已清空可下载文件 · " + n + " 个");
        return n;
    }
    public static String fileSize(long n) {
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return String.format(Locale.getDefault(), "%.1f KB", n / 1024.0);
        return String.format(Locale.getDefault(), "%.1f MB", n / 1048576.0);
    }

    // ------------------------------------------------------------ 生命周期
    /** 兼容旧调用：停掉所有站点，只启动指定端口。 */
    public static synchronized boolean start(Context c, int p, String t, String b) {
        stop(c);
        return addSite(c, p, t, b);
    }

    /** v5.0.0：追加一个站点，不打断已经在跑的其他端口；端口已跑则视为成功。 */
    public static synchronized boolean addSite(Context c, int p, String t, String b) {
        attach(c);
        if (p < 1 || p > 65535) return false;
        if (SITES.containsKey(p)) return true;
        try {
            lastStartError = "";
            final Site s = new Site();
            s.sock = new ServerSocket(p, 50, java.net.InetAddress.getByName("0.0.0.0"));
            s.port = p;
            s.title = (t == null || t.trim().length() == 0) ? "我的内置网站" : t.trim();
            s.bound = (b == null || b.trim().length() == 0) ? "未绑定" : b.trim();
            boolean firstSite = SITES.isEmpty();
            if (firstSite) { HITS.set(0); lastPath = ""; lastTime = "";
                startedAt = System.currentTimeMillis(); }
            SITES.put(p, s);
            port = SITES.keySet().iterator().next();
            title = SITES.get(port).title; bound = SITES.get(port).bound;
            running = true;
            if (firstSite) acquire(c);   // 只在站点池从空到非空时申请锁
            s.acceptThread = new Thread(new Runnable() {
                @Override public void run() { loop(s); }
            }, "builtin-web-" + p);
            s.acceptThread.setDaemon(true);
            s.acceptThread.start();
            saveState(c, true);
            appendLog(c, "已启动内置网站（前台服务） · 端口 " + p + " · 标题 " + s.title
                    + " · 站点池 " + SITES.size() + " 个 · 模板 " + templateLabel(c)
                    + " · 可下载文件 " + files(c).length + " 个"
                    + " · 本机 http://127.0.0.1:" + p + " · 局域网 " + lanLine(c, p)
                    + " · 绑定 " + s.bound);
            return true;
        } catch (Throwable e) {
            String m = String.valueOf(e.getMessage());
            lastStartError = (m.contains("Address already in use") || m.contains("EADDRINUSE"))
                    ? "端口 " + p + " 已被本机其它程序占用（Address already in use），请换一个端口再启动"
                    : "端口 " + p + " 绑定失败：" + e;
            appendLog(c, "启动失败 · 端口 " + p + " · " + e);
            return false;
        }
    }

    /** 只停一个端口，其余站点照常运行。 */
    public static synchronized void stopPort(Context c, int p) {
        Site s = SITES.remove(p);
        if (s != null) {
            try { if (s.sock != null) s.sock.close(); } catch (Throwable ignored) {}
            try { if (s.acceptThread != null) s.acceptThread.interrupt(); } catch (Throwable ignored) {}
            appendLog(c, "已停止站点 · 端口 " + p + " · 剩余 " + SITES.size() + " 个");
        }
        if (SITES.isEmpty()) { running = false; release(); }
        else {
            port = SITES.keySet().iterator().next();
            title = SITES.get(port).title; bound = SITES.get(port).bound;
        }
        saveState(c, !SITES.isEmpty());
    }

    public static synchronized void stop(Context c) {
        running = false;
        for (Site s : SITES.values()) {
            try { if (s.sock != null) s.sock.close(); } catch (Throwable ignored) {}
            try { if (s.acceptThread != null) s.acceptThread.interrupt(); } catch (Throwable ignored) {}
        }
        SITES.clear();
        release();
        saveState(c, false);
    }

    /** 第十九步：落盘状态里「本应运行」但进程里已不在跑 → 前台服务自动拉回。 */
    public static boolean shouldRun(Context c) {
        return !readStates(c).isEmpty();
    }
    public static synchronized boolean restart(Context c) {
        java.util.ArrayList<String[]> st = readStates(c);
        if (st.isEmpty()) return false;
        appendLog(c, "检测到网站端口无响应，自动按上次状态重启 · " + st.size() + " 个站点");
        stop(c);
        boolean ok = false;
        for (int i = 0; i < st.size(); i++) ok |= addSite(c, parseInt(st.get(i)[1]),
                st.get(i)[2], st.get(i)[3]);
        // addSite 成功后 saveState 只写当前站点池；这里统一写回完整集合，
        // 保证启动失败的端口仍然保留「本应运行」，下次探活继续拉。
        writeStates(c, st);
        return ok;
    }
    public static boolean wakeHeld() { return wake != null && wake.isHeld(); }
    public static boolean wifiHeld() { return wifi != null && wifi.isHeld(); }
    public static String lockLine() {
        return "唤醒锁 " + (wakeHeld() ? "已持有" : "未持有（靠电池白名单）")
                + "  ·  Wi-Fi 锁 " + (wifiHeld() ? "已持有" : "未持有");
    }

    public static synchronized boolean restore(Context c) {
        java.util.ArrayList<String[]> st = readStates(c);
        if (st.isEmpty() || running) return false;
        boolean ok = false;
        for (int i = 0; i < st.size(); i++) ok |= addSite(c, parseInt(st.get(i)[1]),
                st.get(i)[2], st.get(i)[3]);
        return ok;
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return 8080; }
    }
    private static boolean isPort(String s) {
        try {
            int p = Integer.parseInt(s.trim());
            return p >= 1 && p <= 65535;
        } catch (Throwable t) { return false; }
    }
    /** 仅本机回环地址，运维面板的读与写都以此为准。 */
    public static boolean isLoopback(String from) {
        if (from == null) return false;
        return "127.0.0.1".equals(from) || "::1".equals(from)
                || "0:0:0:0:0:0:0:1".equals(from) || from.startsWith("127.");
    }
    /**
     * 按 Content-Length 的 UTF-8 字节数精确消费请求体，不多读也不少读。
     * 老实现直接用 char[len] 读 len 个字节，中文/emoji 留言会一直等到 5s 超时或截尾。
     */
    static String readBody(BufferedReader r, int byteLen) {
        StringBuilder sb = new StringBuilder();
        int left = byteLen;
        while (left > 0) {
            int ch;
            try { ch = r.read(); } catch (Throwable t) { break; }
            if (ch < 0) break;
            char c = (char) ch;
            int n = c < 0x80 ? 1 : (c < 0x800 ? 2 : (Character.isHighSurrogate(c) ? 4 : 3));
            left -= n;
            sb.append(c);
            if (Character.isHighSurrogate(c)) {
                try {
                    int lo = r.read();
                    if (lo >= 0) sb.append((char) lo);
                } catch (Throwable ignored) {}
            }
        }
        return sb.toString();
    }
    /** 落盘：首行 on/off，其后每个站点一行 port \t title \t bound。 */
    private static void saveState(Context c, boolean on) {
        try {
            StringBuilder b = new StringBuilder();
            b.append(on ? "1" : "0").append('\n');
            if (on) for (Site s : SITES.values())
                b.append(s.port).append('\t').append(s.title.replace('\t', ' ').replace('\n', ' '))
                 .append('\t').append(s.bound.replace('\t', ' ').replace('\n', ' ')).append('\n');
            FileOutputStream os = new FileOutputStream(stateFile(c));
            os.write(b.toString().getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}
    }
    /** 按当前格式重写落盘状态（restart 失败时保住原状态）。 */
    private static void writeStates(Context c, java.util.ArrayList<String[]> st) {
        try {
            StringBuilder b = new StringBuilder("1\n");
            for (int i = 0; i < st.size(); i++) {
                String[] s = st.get(i);
                b.append(s[1]).append('\t').append(s[2]).append('\t').append(s[3]).append('\n');
            }
            FileOutputStream os = new FileOutputStream(stateFile(c));
            os.write(b.toString().getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}
    }
    private static java.util.ArrayList<String[]> readStates(Context c) {
        java.util.ArrayList<String[]> out = new java.util.ArrayList<String[]>();
        try {
            String[] lines = readAll(stateFile(c)).split("\n");
            if (lines.length < 2 || !"1".equals(lines[0].trim())) return out;
            // 旧版 4 行格式（每行一个字段、无制表符）必须优先识别；
            // 否则会被下面的循环当成 3 个「端口」解析出三个 8080 站点。
            if (lines.length >= 4 && lines[1].indexOf('\t') < 0
                    && lines[2].indexOf('\t') < 0 && lines[3].indexOf('\t') < 0
                    && isPort(lines[1])) {
                out.add(new String[]{"1", lines[1].trim(), lines[2].trim(), lines[3].trim()});
                return out;
            }
            for (int i = 1; i < lines.length; i++) {
                String[] f = lines[i].split("\t", 3);
                if (f.length >= 3) out.add(new String[]{"1", f[0], f[1], f[2]});
                else if (f.length == 1 && f[0].trim().length() > 0)
                    out.add(new String[]{"1", f[0], "我的内置网站", "未绑定"});
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static synchronized void reacquireLocks(Context c) { acquire(c); }

    private static void acquire(Context c) {
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BuiltinWeb:server");
            wake.setReferenceCounted(false); wake.acquire();
        } catch (Throwable ignored) {}
        try {
            WifiManager wm = (WifiManager) c.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            wifi = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "BuiltinWeb:wifi");
            wifi.setReferenceCounted(false); wifi.acquire();
        } catch (Throwable ignored) {}
    }
    private static void release() {
        try { if (wake != null && wake.isHeld()) wake.release(); } catch (Throwable ignored) {}
        try { if (wifi != null && wifi.isHeld()) wifi.release(); } catch (Throwable ignored) {}
        wake = null; wifi = null;
    }

    // ------------------------------------------------------------ HTTP（只读）
    private static void loop(final Site site) {
        while (running && site.sock != null && SITES.get(site.port) == site) {
            try {
                final Socket so = site.sock.accept();
                Thread t = new Thread(new Runnable() {
                    @Override public void run() { handle(so, site.port, site.title, site.bound); }
                }, "web-req");
                t.setDaemon(true); t.start();
            } catch (Throwable t) {
                if (!running) break;
                try { Thread.sleep(200); } catch (Exception ignored) {}
            }
        }
    }

    private static void handle(Socket so, final int port, final String title, final String bound) {
        OutputStream os = null;
        try {
            so.setSoTimeout(5000);
            BufferedReader r = new BufferedReader(
                    new InputStreamReader(so.getInputStream(), "UTF-8"));
            String line = r.readLine();
            String method = "GET", path = "/", query = "";
            int contentLen = 0;
            if (line != null && line.length() > 0) {
                String[] parts = line.split(" ");
                if (parts.length > 0) method = parts[0].toUpperCase(Locale.US);
                if (parts.length > 1) path = parts[1];
            }
            String hh;
            while ((hh = r.readLine()) != null && hh.length() > 0) {
                if (hh.toLowerCase(Locale.US).startsWith("content-length:")) {
                    try { contentLen = Integer.parseInt(hh.substring(15).trim()); }
                    catch (Throwable ignored) {}
                }
            }
            int q0 = path.indexOf('?');
            if (q0 >= 0) { query = path.substring(q0 + 1); path = path.substring(0, q0); }
            Context c = APP;
            String from = so.getInetAddress() == null ? "?" : so.getInetAddress().getHostAddress();
            boolean loopback = isLoopback(from);
            os = so.getOutputStream();
            // BUG2：探活 / 内部 API / 面板接口不算访客访问，否则「最近访问」永远是 /__launcher_ping
            boolean internal = path.startsWith("/__")
                    || path.endsWith(".ico") || path.endsWith(".png")
                    || path.endsWith(".css") || path.endsWith(".js");
            if (!internal) {
                HITS.incrementAndGet();
                lastPath = path;
                lastTime = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
            }

            // 运维面板：仅本机 127.0.0.1 可见，写动作也只接受本机 POST
            if (path.startsWith("/__bt") && !loopback) {
                byte[] e = "404 Not Found".getBytes("UTF-8");
                os.write(("HTTP/1.1 404 Not Found\r\nContent-Type: text/plain; charset=utf-8\r\n"
                        + "Content-Length: " + e.length + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                if (!"HEAD".equals(method)) os.write(e);
                os.flush(); return;
            }
            if (path.equals("/__bt/act") && "POST".equals(method) && loopback) {
                BtPanel.handleAct(c, os, readBody(r, contentLen), query, from);
                return;
            }
            if (path.equals("/__bt/") || path.equals("/__bt") || path.startsWith("/__bt/")) {
                byte[] data;
                String mime;
                if (path.startsWith("/__bt/api")) {
                    data = BtPanel.api(c, query, from, port).getBytes("UTF-8");
                    mime = "application/json; charset=utf-8";
                } else {
                    data = BtPanel.page().getBytes("UTF-8");
                    mime = "text/html; charset=utf-8";
                }
                os.write(("HTTP/1.1 200 OK\r\nContent-Type: " + mime + "\r\n"
                        + "Content-Length: " + data.length
                        + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                if (!"HEAD".equals(method)) os.write(data);
                os.flush(); return;
            }
            // 访客只读：除「社区留言」受控 POST 外，任何写方法一律 405；
            // 文件下载站依旧没有任何上传接口。
            if (!"GET".equals(method) && !"HEAD".equals(method)) {
                if ("POST".equals(method) && ("/community/post".equals(path) || "/community/reply".equals(path))
                        && c != null && net.lyu323.unified.CommunityStore.guestWrite(c)) {
                    handleCommunityPost(c, r, contentLen, path, query, os, from);
                    return;
                }
                byte[] e = "405 Method Not Allowed · 本站只提供下载".getBytes("UTF-8");
                os.write(("HTTP/1.1 405 Method Not Allowed\r\nAllow: GET, HEAD\r\n"
                        + "Content-Type: text/plain; charset=utf-8\r\nContent-Length: "
                        + e.length + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                if (!"HEAD".equals(method)) os.write(e);
                os.flush();
                appendLog(c, "拒绝写方法 " + method + " " + path + " · 来自 " + from);
                return;
            }
            if ("/__launcher_ping".equals(path)) {
                byte[] data = PING_BODY.getBytes("UTF-8");
                os.write(("HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\n"
                        + "Content-Length: " + data.length
                        + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                if ("GET".equals(method)) os.write(data);
                os.flush(); return;
            }
            if ("/__api/info".equals(path)) {
                String body = "{\"port\":" + port + ",\"hits\":" + HITS.get()
                        + ",\"title\":\"" + escJson(title) + "\",\"bound\":\"" + escJson(bound)
                        + "\",\"custom\":" + (c != null && hasCustom(c))
                        + ",\"template\":" + (c == null ? 0 : template(c))
                        + ",\"templateName\":\"" + (c == null ? "" : escJson(templateLabel(c))) + "\""
                        + ",\"files\":" + (c == null ? 0 : files(c).length)
                        + ",\"community\":" + (c == null ? 0 : net.lyu323.unified.CommunityStore.stats(c)[0])
                        + ",\"guestWrite\":" + (c != null && net.lyu323.unified.CommunityStore.guestWrite(c))
                        + ",\"readonly\":true,\"foreground\":true}";
                byte[] data = body.getBytes("UTF-8");
                os.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json; charset=utf-8\r\n"
                        + "Content-Length: " + data.length
                        + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                if ("GET".equals(method)) os.write(data);
                os.flush(); return;
            }
            if ("/community".equals(path)) {
                String pid = "";
                try {
                    for (String kv : query.split("&")) {
                        int eq = kv.indexOf('=');
                        if (eq > 0 && "id".equals(kv.substring(0, eq)))
                            pid = URLDecoder.decode(kv.substring(eq + 1), "UTF-8");
                    }
                } catch (Throwable ignored) {}
                byte[] data = net.lyu323.unified.CommunityStore.webPage(c, pid).getBytes("UTF-8");
                os.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n"
                        + "Content-Length: " + data.length
                        + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                if ("GET".equals(method)) os.write(data);
                os.flush();
                appendLog(c, "社区页 " + (pid.length() > 0 ? "详情 " + pid : "广场") + " · 来自 " + from);
                return;
            }
            if (path.startsWith("/file/")) {
                serveFile(c, os, path.substring(6), "GET".equals(method));
                return;
            }
            if (path.endsWith(".ico") || path.endsWith(".png")) {
                os.write("HTTP/1.1 204 No Content\r\nConnection: close\r\n\r\n".getBytes("UTF-8"));
                os.flush(); return;
            }
            String body = render(c, path, port, title, bound);
            byte[] data = body.getBytes("UTF-8");
            os.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n"
                    + "Content-Length: " + data.length
                    + "\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n").getBytes("UTF-8"));
            if ("GET".equals(method)) os.write(data);
            os.flush();
            appendLog(c, "访问 " + path + " · 第 " + HITS.get() + " 次 · 来自 " + from
                    + " · 端口 " + port + " · 模板 " + (c == null ? "?" : templateLabel(c)));
        } catch (Throwable ignored) {
        } finally {
            if (os != null) try { os.flush(); } catch (Throwable ignored) {}
            try { so.close(); } catch (Throwable ignored) {}
        }
    }

    /** 第二十二步：受控访客留言。只有开关开启 + 指定路径 + POST 才走到这里。 */
    private static void handleCommunityPost(Context c, BufferedReader r, int len,
                                            String path, String query,
                                            OutputStream os, String from) {
        String title = "", body = "", author = "", cat = "", pid = "";
        try {
            if (len > 0 && len <= 16384) {
                String raw = readBody(r, len);
                for (String kv : raw.split("&")) {
                    int eq = kv.indexOf('=');
                    if (eq <= 0) continue;
                    String k = URLDecoder.decode(kv.substring(0, eq), "UTF-8");
                    String v = URLDecoder.decode(kv.substring(eq + 1), "UTF-8");
                    if ("title".equals(k)) title = v;
                    else if ("body".equals(k)) body = v;
                    else if ("author".equals(k)) author = v;
                    else if ("cat".equals(k)) cat = v;
                    else if ("pid".equals(k)) pid = v;
                }
            }
            String err = net.lyu323.unified.CommunityStore.submitGuest(c, "/community/reply".equals(path) ? "reply" : "post",
                    title, body, author, cat, pid);
            String loc = "/community" + ("/community/reply".equals(path) && pid.length() > 0
                    ? "?id=" + URLEncoder.encode(pid, "UTF-8").replace("+", "%20") : "");
            if (err.length() == 0) {
                os.write(("HTTP/1.1 303 See Other\r\nLocation: " + loc
                        + "\r\nContent-Length: 0\r\nCache-Control: no-store\r\n"
                        + "Connection: close\r\n\r\n").getBytes("UTF-8"));
                appendLog(c, "访客留言成功 · " + path + " · 来自 " + from);
            } else {
                String h = "<!DOCTYPE html><meta charset=\"utf-8\"><body style=\"font-family:system-ui;padding:24px\">"
                        + "<h2 style=\"color:#B8657C\">提交未成功</h2><p>" + net.lyu323.unified.CommunityStore.esc(err)
                        + "</p><a href=\"" + loc + "\">返回社区</a></body>";
                byte[] d = h.getBytes("UTF-8");
                os.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n"
                        + "Content-Length: " + d.length + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                os.write(d);
                appendLog(c, "访客留言被拒 · " + err + " · 来自 " + from);
            }
            os.flush();
        } catch (Throwable ignored) {}
    }

    private static void serveFile(Context c, OutputStream os, String enc, boolean withBody) {
        try {
            String name = URLDecoder.decode(enc, "UTF-8");
            File dir = filesDir(c);
            File f = new File(dir, new File(name).getName());
            if (!name.equals(f.getName())
                    || !f.getCanonicalPath().startsWith(dir.getCanonicalPath() + File.separator)
                    || !f.exists() || !f.isFile()) {
                byte[] e = "文件不存在".getBytes("UTF-8");
                os.write(("HTTP/1.1 404 Not Found\r\nContent-Type: text/plain; charset=utf-8\r\n"
                        + "Content-Length: " + e.length + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                if (withBody) os.write(e);
                os.flush(); return;
            }
            String dl = URLEncoder.encode(f.getName(), "UTF-8").replace("+", "%20");
            String head = "HTTP/1.1 200 OK\r\nContent-Type: " + mime(f.getName()) + "\r\n"
                    + "Content-Length: " + f.length() + "\r\n"
                    + "Content-Disposition: attachment; filename*=UTF-8''" + dl + "\r\n"
                    + "Cache-Control: no-store\r\nConnection: close\r\n\r\n";
            os.write(head.getBytes("UTF-8"));
            if (withBody) {
                FileInputStream is = new FileInputStream(f);
                byte[] buf = new byte[8192]; int n;
                while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
                is.close();
                appendLog(c, "下载 " + f.getName() + " · " + f.length() + " 字节");
            }
            os.flush();
        } catch (Throwable ignored) {}
    }
    private static String mime(String n) {
        String x = n.toLowerCase(Locale.US);
        if (x.endsWith(".png") || x.endsWith(".jpg") || x.endsWith(".jpeg")
                || x.endsWith(".gif") || x.endsWith(".webp")) return "image/" + (x.endsWith(".jpg") ? "jpeg" : x.substring(x.lastIndexOf('.') + 1));
        if (x.endsWith(".pdf")) return "application/pdf";
        if (x.endsWith(".txt") || x.endsWith(".log") || x.endsWith(".md")) return "text/plain; charset=utf-8";
        if (x.endsWith(".html") || x.endsWith(".htm")) return "text/html; charset=utf-8";
        if (x.endsWith(".zip") || x.endsWith(".apk") || x.endsWith(".rar") || x.endsWith(".7z"))
            return "application/octet-stream";
        return "application/octet-stream";
    }

    // ------------------------------------------------------------ 内容
    public static String loadHtml(Context c) {
        File f = customFile(c);
        if (f.exists() && f.length() > 0) {
            String s = readAll(f);
            if (s.trim().length() > 0) return s;
        }
        return templateHtml(c, template(c));
    }
    public static boolean saveHtml(Context c, String html) {
        if (html == null || html.trim().length() == 0) return false;
        try {
            FileOutputStream os = new FileOutputStream(customFile(c));
            os.write(html.getBytes("UTF-8")); os.close();
            appendLog(c, "网站内容已保存 · " + html.length() + " 字符（自定义优先于模板）");
            return true;
        } catch (Throwable t) { return false; }
    }
    public static void resetHtml(Context c) {
        if (customFile(c).exists()) customFile(c).delete();
        appendLog(c, "网站内容已恢复为当前模板 · " + templateLabel(c));
    }
    public static boolean hasCustom(Context c) {
        return customFile(c).exists() && customFile(c).length() > 0;
    }

    private static String shell(String css, String inner) {
        return "<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
            + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
            + "<title>{{TITLE}}</title><style>" + css + "</style></head><body>" + inner + "</body></html>";
    }
    private static String baseCss() {
        return "body{margin:0;background:#FDF3F5;color:#2E2429;font-family:system-ui,-apple-system,sans-serif;padding:22px;}"
            + ".card{background:#fff;border:1px solid #F0E1E6;border-radius:18px;padding:22px;max-width:660px;margin:0 auto;box-shadow:0 6px 20px rgba(184,101,124,.08);}"
            + "h1{color:#B8657C;font-size:21px;margin:0 0 12px;}p{font-size:14px;line-height:1.85;margin:8px 0;}"
            + ".k{color:#8E7D84;} .v{font-weight:600;} a{color:#B8657C;text-decoration:none;}"
            + ".row{display:flex;justify-content:space-between;border-bottom:1px solid #F7E6EB;padding:8px 0;gap:12px;}"
            + ".row:last-child{border-bottom:0;} .tag{display:inline-block;background:#FBE4EC;color:#B8657C;border-radius:999px;padding:3px 10px;font-size:12px;}"
            + ".foot{text-align:center;color:#B9A8AF;font-size:12px;margin-top:16px;}"
            + ".f{display:flex;align-items:center;gap:10px;border-bottom:1px solid #F7E6EB;padding:11px 0;}"
            + ".f:last-child{border-bottom:0;} .fn{flex:1;word-break:break-all;font-size:14px;}"
            + ".fs{color:#8E7D84;font-size:12px;} .dl{background:#B8657C;color:#fff;border-radius:999px;padding:7px 15px;font-size:13px;white-space:nowrap;}"
            + ".empty{color:#8E7D84;font-size:14px;padding:18px 0;text-align:center;}";
    }
    /** {{FILES}} 是下载模板专用占位：真实文件列表，访客只有下载链接。 */
    public static String fileRows(Context c) {
        File[] fs = files(c);
        if (fs.length == 0) return "<div class=\"empty\">机主还没有放入文件</div>";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < fs.length; i++) {
            File f = fs[i];
            String enc;
            try { enc = URLEncoder.encode(f.getName(), "UTF-8").replace("+", "%20"); }
            catch (Throwable t) { enc = f.getName(); }
            b.append("<div class=\"f\"><span class=\"fn\">").append(escHtml(f.getName()))
             .append("</span><span class=\"fs\">").append(fileSize(f.length()))
             .append("</span><a class=\"dl\" href=\"/file/").append(enc)
             .append("\" download>下载</a></div>");
        }
        return b.toString();
    }

    public static String templateHtml(Context c, int t) {
        if (t == TPL_DOWNLOAD) {
            return shell(baseCss(),
                "<div class=\"card\"><h1>{{TITLE}}</h1>"
                + "<p><span class=\"tag\">只读下载</span> 文件由机主在本机放入，访客可以下载，不能上传或修改。</p>"
                + "{{FILES}}"
                + "<div class=\"row\"><span class=\"k\">访问次数</span><span class=\"v\">{{HITS}}</span></div>"
                + "<div class=\"row\"><span class=\"k\">绑定隧道</span><span class=\"v\">{{BOUND}}</span></div>"
                + "<div class=\"foot\">Powered by 启动器内置网站 · {{PORT}}</div></div>");
        }
        if (t == TPL_NOTICE) {
            return shell(baseCss(),
                "<div class=\"card\"><h1>{{TITLE}}</h1>"
                + "<p class=\"k\">发布于 {{TIME}} · 端口 {{PORT}}</p>"
                + "<p>这里是公告页模板。站点的文字由机主在「功能 → 编辑内容」里自行修改，"
                + "也可以上传自己的 HTML 页面。</p>"
                + "<div class=\"row\"><span class=\"k\">局域网</span><span class=\"v\">{{LAN}}</span></div>"
                + "<div class=\"row\"><span class=\"k\">绑定隧道</span><span class=\"v\">{{BOUND}}</span></div>"
                + "<div class=\"row\"><span class=\"k\">累计访问</span><span class=\"v\">{{HITS}}</span></div>"
                + "<div class=\"foot\">Powered by 启动器内置网站</div></div>");
        }
        if (t == TPL_COMMUNITY) {
            return shell(baseCss() + net.lyu323.unified.CommunityStore.css(),
                "<div class=\"card\"><h1>{{TITLE}} · 社区</h1>"
                + "<p><span class=\"tag\">社区留言板</span> 帖子由机主与访客共同书写，内容只保存在本机。</p>"
                + "<p><a href=\"/community\">进入完整社区（发帖 / 回复）</a></p>"
                + "{{POSTS}}"
                + "<div class=\"row\"><span class=\"k\">访问次数</span><span class=\"v\">{{HITS}}</span></div>"
                + "<div class=\"foot\">Powered by 启动器内置社区 · {{PORT}}</div></div>");
        }
        if (t == TPL_CARD) {
            return shell(baseCss(),
                "<div class=\"card\" style=\"text-align:center\"><h1>{{TITLE}}</h1>"
                + "<p class=\"k\">一张极简名片页</p>"
                + "<p>本机 http://127.0.0.1:{{PORT}}</p>"
                + "<p>{{LAN}}</p>"
                + "<p><a href=\"/__api/info\">查看站点状态 JSON</a></p>"
                + "<div class=\"row\"><span class=\"k\">绑定隧道</span><span class=\"v\">{{BOUND}}</span></div>"
                + "<div class=\"row\"><span class=\"k\">访问次数</span><span class=\"v\">{{HITS}}</span></div>"
                + "<div class=\"foot\">Powered by 启动器内置网站</div></div>");
        }
        return shell(baseCss(),
            "<div class=\"card\"><h1>{{TITLE}}</h1>"
            + "<p>这是启动器内置的本地网站，由前台服务提供，退到后台也能访问。</p>"
            + "<div class=\"row\"><span class=\"k\">监听端口</span><span class=\"v\">{{PORT}}</span></div>"
            + "<div class=\"row\"><span class=\"k\">访问次数</span><span class=\"v\">{{HITS}}</span></div>"
            + "<div class=\"row\"><span class=\"k\">最近访问</span><span class=\"v\">{{LASTPATH}} {{TIME}}</span></div>"
            + "<div class=\"row\"><span class=\"k\">本机地址</span><span class=\"v\">http://127.0.0.1:{{PORT}}</span></div>"
            + "<div class=\"row\"><span class=\"k\">局域网地址</span><span class=\"v\">{{LAN}}</span></div>"
            + "<div class=\"row\"><span class=\"k\">绑定隧道</span><span class=\"v\">{{BOUND}}</span></div>"
            + "<p style=\"margin-top:16px;\"><a href=\"/__api/info\">/__api/info（JSON 状态）</a></p>"
            + "</div>");
    }

    private static String render(Context c, String path, int port, String title, String bound) {
        Context x = c == null ? APP : c;
        if (x == null) return "<!DOCTYPE html><meta charset=\"utf-8\">"
                + "<body style=\"font-family:system-ui;padding:24px\">"
                + "<h2>服务尚未就绪</h2><p>前台服务还在启动，请稍后刷新。</p></body>";
        String h = loadHtml(x);
        String lan = lanIp();
        return h.replace("{{TITLE}}", escHtml(title))
                .replace("{{PORT}}", String.valueOf(port))
                .replace("{{HITS}}", String.valueOf(HITS.get()))
                .replace("{{LASTPATH}}", escHtml(lastPath.length() > 0 ? lastPath : path))
                .replace("{{TIME}}", lastTime)
                .replace("{{LAN}}", escHtml(lan.length() > 0 ? "http://" + lan + ":" + port : "未连接局域网"))
                .replace("{{BOUND}}", escHtml(bound))
                .replace("{{FILES}}", x == null ? "" : fileRows(x))
                .replace("{{POSTS}}", x == null ? "" : net.lyu323.unified.CommunityStore.webRows(x))
                .replace("</body>", (x == null ? "" : net.lyu323.unified.CommunityStore.linkHtml(x)) + "</body>");
    }
    private static String lanLine(Context c, int p) {
        String ip = lanIp();
        return ip.length() > 0 ? "http://" + ip + ":" + p : "未连接局域网";
    }
    public static String lanIp() {
        try {
            Enumeration<NetworkInterface> ns = NetworkInterface.getNetworkInterfaces();
            while (ns.hasMoreElements()) {
                NetworkInterface ni = ns.nextElement();
                Enumeration<InetAddress> as = ni.getInetAddresses();
                while (as.hasMoreElements()) {
                    InetAddress a = as.nextElement();
                    if (!a.isLoopbackAddress() && a instanceof Inet4Address)
                        return a.getHostAddress();
                }
            }
        } catch (Throwable ignored) {}
        return "";
    }

    private static String readAll(File f) {
        try {
            FileInputStream is = new FileInputStream(f);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Throwable t) { return ""; }
    }
    private static String escJson(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", " ").replace("\r", " ");
    }
    private static String escHtml(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }
    private static void appendLog(Context c, String msg) {
        if (c == null) return;
        try {
            String ts = new SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault())
                    .format(new Date());
            String out = LogPulse.feed(ts, "I", "网站", msg, System.currentTimeMillis());
            if (out.length() == 0) return;
            FileOutputStream os = new FileOutputStream(
                    new File(c.getFilesDir(), "runtime.log"), true);
            os.write(out.getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}
    }
}

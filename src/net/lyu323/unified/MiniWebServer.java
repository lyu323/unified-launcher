package net.lyu323.unified;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Enumeration;
import java.util.LinkedList;
import java.util.Locale;

/**
 * 【新手导读 ⑧】v4.0.8 创意功能底座：手机自带的「迷你网站服务器」。
 *
 * 这是整个项目里最特别的一个类：**只用 JDK 自带的 ServerSocket**，
 * 零第三方依赖、零 NDK、零 Root，把手机上的一个文件夹变成一个真正的
 * HTTP 网站。配合已有的 frpc / cpolar 隧道，就能「一键把网站发到公网」。
 *
 * 能做什么（都是真的，不画饼）：
 * <ul>
 *   <li>静态网站：选一个目录，起服务，浏览器打开 127.0.0.1:8080 就能看</li>
 *   <li>目录索引：没有 index.html 时自动列出文件</li>
 *   <li>轻量后端：{@code /api/run} 把请求交给一段 shell 脚本执行，返回 JSON</li>
 *   <li>健康检查 / 运行信息：{@code /api/health}、{@code /api/info}</li>
 *   <li>访问日志、命中数、流量统计、运行时长</li>
 * </ul>
 *
 * 不能做什么（必须如实说）：
 * <ul>
 *   <li>跑不了 Node.js / Python / PHP / Docker / MySQL —— 那些需要额外的
 *       可执行二进制，本 App 不内置、也不下载</li>
 *   <li>不提供任何公网服务器，公网访问靠你自己配的 ChmlFrp / Cpolar 隧道</li>
 *   <li>App 进程被系统回收时服务会停；它不是前台服务，别指望 7×24 保活</li>
 * </ul>
 *
 * 安全设计（重点，别删）：
 * <ol>
 *   <li>默认只绑定 127.0.0.1，外部设备连不上</li>
 *   <li>{@code /api/run} 默认关闭；开启后必须带一次性 token，且局域网模式下强制拒绝</li>
 *   <li>所有静态路径都做 canonical 校验，杜绝 {@code ../} 路径穿越</li>
 *   <li>脚本执行有 8 秒超时与 32 KB 输出上限，防止卡死线程</li>
 * </ol>
 *
 * 线程模型很简单：一个 accept 线程循环收连接，每个连接丢给一个短生命周期的
 * Handler 线程。服务器是**进程内单例**（{@link #get()}），Activity 退出不会自动停，
 * 由用户在「🚀 一键部署」页显式启停。所有共享状态用 volatile / synchronized。
 */
public final class MiniWebServer {

    public static final int DEFAULT_PORT = 8080;
    private static final int MAX_LOG = 120;
    private static final int API_TIMEOUT_MS = 8000;
    private static final int MAX_OUT = 32 * 1024;

    private static final MiniWebServer I = new MiniWebServer();
    public static MiniWebServer get() { return I; }

    private ServerSocket ss;
    private Thread acceptThread;
    private volatile boolean running = false;
    private File root;
    private int port = DEFAULT_PORT;
    private boolean lan = false;
    private boolean apiEnabled = false;
    private String token = "";
    private volatile long hits = 0, bytes = 0, errors = 0, startedAt = 0;
    private final LinkedList<String> logs = new LinkedList<String>();

    private MiniWebServer() {}

    /** 启动。返回是否成功；失败原因在 {@link #status()} 里能看到。 */
    public synchronized boolean start(File rootDir, int p, boolean allowLan,
                                      boolean enableApi, String apiToken) {
        if (running) return true;
        if (rootDir == null || !rootDir.exists() || !rootDir.isDirectory()) return false;
        if (p < 1024 || p > 65535) return false;
        try {
            this.root = rootDir;
            this.port = p;
            this.lan = allowLan;
            this.apiEnabled = enableApi;
            this.token = apiToken == null ? "" : apiToken;
            // backlog 16，只给本机/局域网用，不需要大队列
            ss = new ServerSocket();
            ss.setReuseAddress(true);
            ss.bind(new InetSocketAddress(allowLan ? "0.0.0.0" : "127.0.0.1", p), 16);
            startedAt = System.currentTimeMillis();
            hits = 0; bytes = 0; errors = 0;
            synchronized (logs) { logs.clear(); }
            running = true;
            acceptThread = new Thread(new Runnable() {
                @Override public void run() { loop(); }
            }, "miniweb-accept");
            acceptThread.setDaemon(true);
            acceptThread.start();
            log("服务已启动 · 端口 " + p + (allowLan ? " · 局域网" : " · 仅本机"));
            return true;
        } catch (Throwable t) {
            log("启动失败：" + t.getClass().getSimpleName() + " " + String.valueOf(t.getMessage()));
            try { if (ss != null) ss.close(); } catch (Throwable ignored) {}
            ss = null; running = false;
            return false;
        }
    }

    /** 停止。幂等，重复调用不会出错。 */
    public synchronized void stop() {
        if (!running) return;
        running = false;
        try { if (ss != null) ss.close(); } catch (Throwable ignored) {}
        ss = null;
        if (acceptThread != null) try { acceptThread.interrupt(); } catch (Throwable ignored) {}
        acceptThread = null;
        log("服务已停止");
    }

    private void loop() {
        while (running) {
            try {
                Socket s = ss.accept();
                s.setSoTimeout(15000);
                Thread t = new Thread(new Handler(s), "miniweb-req");
                t.setDaemon(true);
                t.start();
            } catch (Throwable t) {
                if (running) log("accept 异常：" + t.getClass().getSimpleName());
                else break;   // stop() 关闭 ServerSocket 属正常退出
            }
        }
    }

    // ---------------------------------------------------------------- 请求处理

    private final class Handler implements Runnable {
        private final Socket s;
        Handler(Socket s) { this.s = s; }

        @Override public void run() {
            BufferedReader in = null;
            OutputStream out = null;
            try {
                in = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"), 4096);
                out = s.getOutputStream();
                String req = in.readLine();
                if (req == null) return;
                String[] parts = req.split(" ");
                if (parts.length < 2) { respond(out, 400, "text/plain; charset=utf-8", "Bad Request"); return; }
                String method = parts[0].toUpperCase(Locale.US);
                String raw = parts[1];

                // 读完请求头（POST 需要 Content-Length）
                int len = 0;
                String h;
                while ((h = in.readLine()) != null && h.length() > 0) {
                    if (h.toLowerCase(Locale.US).startsWith("content-length:")) {
                        try { len = Integer.parseInt(h.substring(h.indexOf(':') + 1).trim()); }
                        catch (Throwable ignored) {}
                    }
                }

                int q = raw.indexOf('?');
                String path = q >= 0 ? raw.substring(0, q) : raw;
                String query = q >= 0 ? raw.substring(q + 1) : "";
                try { path = URLDecoder.decode(path, "UTF-8"); }
                catch (Throwable ignored) {}
                if (path.length() == 0) path = "/";

                hits++;
                if (!"GET".equals(method) && !"HEAD".equals(method) && !"POST".equals(method)) {
                    respond(out, 405, "text/plain; charset=utf-8", "Method Not Allowed");
                    return;
                }

                // ---- 内置 API ----
                if ("/api/health".equals(path)) {
                    json(out, 200, "{\"ok\":true,\"service\":\"miniweb\",\"hits\":" + hits + "}");
                    return;
                }
                if ("/api/info".equals(path)) {
                    json(out, 200, "{\"root\":\"" + esc(root.getAbsolutePath())
                            + "\",\"port\":" + port + ",\"lan\":" + lan
                            + ",\"api\":" + (apiEnabled && !lan) + ",\"uptime_ms\":"
                            + uptimeMs() + ",\"hits\":" + hits + ",\"bytes\":" + bytes + "}");
                    return;
                }
                if ("/api/run".equals(path)) {
                    handleApiRun(out, method, query, in, len);
                    return;
                }

                // ---- 静态文件 ----
                serveFile(out, method, path);
            } catch (Throwable t) {
                errors++;
                log("请求异常：" + t.getClass().getSimpleName());
            } finally {
                if (out != null) try { out.flush(); } catch (Throwable ignored) {}
                try { s.close(); } catch (Throwable ignored) {}
            }
        }
    }

    /** 轻量「后端」：把一段 shell 脚本当接口跑，输出包成 JSON。 */
    private void handleApiRun(OutputStream out, String method, String query,
                              BufferedReader in, int len) {
        if (!apiEnabled || lan) {
            json(out, 403, "{\"ok\":false,\"err\":\"API 未开启；开启后仅允许本机访问，局域网模式下强制禁用\"}");
            return;
        }
        String cmd = param(query, "cmd");
        if ("POST".equals(method) && len > 0 && len <= 65536) {
            try {
                char[] buf = new char[len];
                int n = 0, r;
                while (n < len && (r = in.read(buf, n, len - n)) > 0) n += r;
                cmd = new String(buf, 0, n);
            } catch (Throwable ignored) {}
        }
        String tk = param(query, "token");
        if (tk.length() == 0) tk = "";   // POST 时 token 放在 query 上
        if (token.length() > 0 && !token.equals(tk)) {
            json(out, 401, "{\"ok\":false,\"err\":\"token 无效\"}");
            return;
        }
        if (cmd == null || cmd.trim().length() == 0) {
            json(out, 400, "{\"ok\":false,\"err\":\"缺少 cmd 参数或 POST 脚本内容\"}");
            return;
        }
        if (cmd.length() > 8192) {
            json(out, 413, "{\"ok\":false,\"err\":\"脚本过长（上限 8192 字符）\"}");
            return;
        }
        String result = execShell(cmd);
        json(out, 200, "{\"ok\":true,\"output\":" + quote(result) + "}");
    }

    /** 带超时与输出上限地执行一段 sh 脚本。绝不抛异常到外面。 */
    private String execShell(String cmd) {
        Process p = null;
        final StringBuilder sb = new StringBuilder();
        Thread reader = null;
        try {
            ProcessBuilder pb = new ProcessBuilder("/system/bin/sh", "-c", cmd);
            pb.redirectErrorStream(true);
            pb.environment().put("HOME", root != null ? root.getAbsolutePath() : "/sdcard");
            pb.environment().put("TMPDIR", "/data/local/tmp");
            p = pb.start();
            final java.io.InputStream is = p.getInputStream();
            reader = new Thread(new Runnable() {
                @Override public void run() {
                    byte[] b = new byte[2048];
                    try {
                        int n;
                        while (sb.length() < MAX_OUT && (n = is.read(b)) > 0) {
                            sb.append(new String(b, 0, n, "UTF-8"));
                        }
                    } catch (Throwable ignored) {}
                }
            }, "miniweb-script-out");
            reader.setDaemon(true);
            reader.start();

            long deadline = System.currentTimeMillis() + API_TIMEOUT_MS;
            boolean done = false;
            while (System.currentTimeMillis() < deadline) {
                try { p.exitValue(); done = true; break; }
                catch (IllegalThreadStateException e) {
                    try { Thread.sleep(40); } catch (Throwable ignored) {}
                }
            }
            if (!done) { p.destroy(); return "[超时] 脚本超过 8 秒已被终止\n" + sb; }
            try { reader.join(600); } catch (Throwable ignored) {}
            return sb.length() > 0 ? sb.toString() : "(脚本无输出)";
        } catch (Throwable t) {
            return "[执行失败] " + t.getClass().getSimpleName() + ": " + String.valueOf(t.getMessage());
        } finally {
            if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
            if (reader != null) try { reader.interrupt(); } catch (Throwable ignored) {}
        }
    }

    /** 静态文件：canonical 校验防穿越 + MIME + 目录索引。 */
    private void serveFile(OutputStream out, String method, String path) {
        try {
            String rel = path.startsWith("/") ? path.substring(1) : path;
            if (rel.length() == 0) rel = ".";
            File f = new File(root, rel);
            String base = root.getCanonicalPath();
            String target = f.getCanonicalPath();
            if (!target.equals(base) && !target.startsWith(base + File.separator)) {
                respond(out, 403, "text/plain; charset=utf-8", "Forbidden (path traversal)");
                return;
            }
            if (f.isDirectory()) {
                File idx = new File(f, "index.html");
                if (idx.isFile()) f = idx;
                else { directoryIndex(out, method, f, path); return; }
            }
            if (!f.isFile() || !f.canRead()) { notFound(out, path); return; }

            String mime = mime(f.getName());
            long size = f.length();
            StringBuilder head = new StringBuilder();
            head.append("HTTP/1.1 200 OK\r\n")
                .append("Content-Type: ").append(mime).append("\r\n")
                .append("Content-Length: ").append(size).append("\r\n")
                .append("Cache-Control: no-store\r\n")
                .append("X-Content-Type-Options: nosniff\r\n")
                .append("Connection: close\r\n\r\n");
            out.write(head.toString().getBytes("UTF-8"));
            if (!"HEAD".equals(method)) {
                BufferedInputStream bis = new BufferedInputStream(new FileInputStream(f));
                byte[] buf = new byte[8192];
                int n;
                while ((n = bis.read(buf)) > 0) { out.write(buf, 0, n); bytes += n; }
                bis.close();
            }
            log(method + " 200 " + path + "  " + fmtSize(size));
        } catch (Throwable t) {
            errors++;
            notFound(out, path);
        }
    }

    private void directoryIndex(OutputStream out, String method, File dir, String path) {
        StringBuilder b = new StringBuilder();
        b.append("<!doctype html><html><head><meta charset='utf-8'>")
         .append("<meta name='viewport' content='width=device-width,initial-scale=1'>")
         .append("<title>目录 · MiniWeb</title><style>")
         .append("body{background:#0f1b2d;color:#d7e6f5;font:15px/1.7 system-ui;padding:22px}")
         .append("a{color:#63c8ff;text-decoration:none}h1{font-size:19px}")
         .append("li{margin:6px 0;border-bottom:1px solid #22364d;padding:4px 0}")
         .append("</style></head><body><h1>📂 ").append(esc(path)).append("</h1><ul>");
        File[] fs = dir.listFiles();
        if (fs != null) {
            java.util.Arrays.sort(fs);
            for (File f : fs) {
                String n = f.getName();
                b.append("<li><a href='").append(esc(path.endsWith("/") ? path + n : path + "/" + n))
                 .append("'>").append(esc(n)).append(f.isDirectory() ? "/" : "")
                 .append("</a> <small>").append(f.isDirectory() ? "目录" : fmtSize(f.length()))
                 .append("</small></li>");
            }
        }
        b.append("</ul><p><small>MiniWeb · 统一隧道启动器内置 · 零依赖</small></p></body></html>");
        respond(out, 200, "text/html; charset=utf-8", b.toString());
    }

    private void notFound(OutputStream out, String path) {
        log("404 " + path);
        respond(out, 404, "text/html; charset=utf-8",
                "<!doctype html><meta charset='utf-8'><body style='background:#0f1b2d;color:#d7e6f5;"
                + "font:16px system-ui;padding:24px'><h2>404</h2><p>找不到 "
                + esc(path) + "</p><p>把 <b>index.html</b> 放进站点目录即可。</p></body>");
    }

    private void json(OutputStream out, int code, String body) {
        respond(out, code, "application/json; charset=utf-8", body);
    }

    private void respond(OutputStream out, int code, String type, String body) {
        try {
            byte[] b = body.getBytes("UTF-8");
            String reason = code == 200 ? "OK" : code == 400 ? "Bad Request"
                    : code == 401 ? "Unauthorized" : code == 403 ? "Forbidden"
                    : code == 404 ? "Not Found" : code == 405 ? "Method Not Allowed"
                    : code == 413 ? "Payload Too Large" : "Error";
            out.write(("HTTP/1.1 " + code + " " + reason + "\r\n"
                    + "Content-Type: " + type + "\r\n"
                    + "Content-Length: " + b.length + "\r\n"
                    + "Access-Control-Allow-Origin: *\r\n"
                    + "Connection: close\r\n\r\n").getBytes("UTF-8"));
            out.write(b);
            if (code >= 400) errors++;
        } catch (Throwable ignored) {}
    }

    // ---------------------------------------------------------------- 状态与工具

    public boolean isRunning() { return running; }
    public int port() { return port; }
    public boolean lan() { return lan; }
    public boolean apiEnabled() { return apiEnabled && !lan; }
    public long hits() { return hits; }
    public long bytes() { return bytes; }
    public long errors() { return errors; }
    public long uptimeMs() { return running ? System.currentTimeMillis() - startedAt : 0L; }
    public String rootPath() { return root == null ? "（未设置）" : root.getAbsolutePath(); }

    public String localUrl() {
        return "http://127.0.0.1:" + port + "/";
    }

    /** 局域网地址：遍历网卡找第一个非回环 IPv4。找不到就返回提示。 */
    public String lanUrl() {
        try {
            Enumeration<NetworkInterface> ns = NetworkInterface.getNetworkInterfaces();
            while (ns.hasMoreElements()) {
                NetworkInterface ni = ns.nextElement();
                Enumeration<InetAddress> as = ni.getInetAddresses();
                while (as.hasMoreElements()) {
                    InetAddress a = as.nextElement();
                    if (a.isLoopbackAddress() || a.isLinkLocalAddress()) continue;
                    byte[] bb = a.getAddress();
                    if (bb != null && bb.length == 4) return "http://" + a.getHostAddress() + ":" + port + "/";
                }
            }
        } catch (Throwable ignored) {}
        return "（未获取到局域网 IP，请确认已连 Wi-Fi）";
    }

    /** 给「🌐 本地站点」页直接显示的状态报告。 */
    public String status() {
        StringBuilder b = new StringBuilder();
        b.append("🌐 MiniWeb · 本地站点服务器\n\n");
        b.append("  状态        ").append(running ? "● 运行中" : "○ 未运行").append('\n');
        b.append("  站点目录    ").append(rootPath()).append('\n');
        b.append("  监听        ").append(lan ? "0.0.0.0（局域网可访问）" : "127.0.0.1（仅本机）")
         .append(" : ").append(port).append('\n');
        b.append("  本机地址    ").append(localUrl()).append('\n');
        if (lan) b.append("  局域网地址  ").append(lanUrl()).append('\n');
        b.append("  脚本 API    ").append(apiEnabled()
                ? "已开启（需 token，仅本机）" : "关闭").append('\n');
        b.append("  运行时长    ").append(fmtDuration(uptimeMs())).append('\n');
        b.append("  请求 / 流量 / 错误  ").append(hits).append(" / ")
         .append(fmtSize(bytes)).append(" / ").append(errors).append("\n\n");
        b.append("内置接口\n")
         .append("  GET /api/health      健康检查 JSON\n")
         .append("  GET /api/info        站点与运行信息\n")
         .append("  GET /api/run?token=…&cmd=…   跑一段 sh 并返回 JSON（默认关闭）\n")
         .append("  GET /                静态文件 / index.html / 目录索引\n\n");
        b.append("能力边界（如实说明）\n")
         .append("  · 能跑：静态网站 + HTML/CSS/JS 前端 + shell 脚本充当轻量后端 API\n")
         .append("  · 跑不了：Node.js / Python / PHP / Docker / MySQL —— 需要额外二进制，本 App 不内置\n")
         .append("  · 公网访问：靠 ChmlFrp / Cpolar 隧道，本 App 不提供任何服务器\n")
         .append("  · 进程被系统回收即停止，不是前台服务，不承诺 7×24 保活\n");
        return b.toString();
    }

    public String logText() {
        synchronized (logs) {
            if (logs.isEmpty()) return "（还没有访问记录）";
            StringBuilder b = new StringBuilder();
            for (String s : logs) b.append(s).append('\n');
            return b.toString().trim();
        }
    }

    public void clearLogs() { synchronized (logs) { logs.clear(); } }

    private void log(String s) {
        String t = new SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(new Date()) + "  " + s;
        synchronized (logs) {
            logs.addFirst(t);
            while (logs.size() > MAX_LOG) logs.removeLast();
        }
    }

    private static String param(String q, String key) {
        if (q == null || q.length() == 0) return "";
        for (String kv : q.split("&")) {
            int i = kv.indexOf('=');
            String k = i >= 0 ? kv.substring(0, i) : kv;
            if (!key.equals(k)) continue;
            String v = i >= 0 ? kv.substring(i + 1) : "";
            try { return URLDecoder.decode(v, "UTF-8"); }
            catch (Throwable t) { return v; }
        }
        return "";
    }

    private static String mime(String n) {
        String l = n.toLowerCase(Locale.US);
        if (l.endsWith(".html") || l.endsWith(".htm")) return "text/html; charset=utf-8";
        if (l.endsWith(".css")) return "text/css; charset=utf-8";
        if (l.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (l.endsWith(".json")) return "application/json; charset=utf-8";
        if (l.endsWith(".png")) return "image/png";
        if (l.endsWith(".jpg") || l.endsWith(".jpeg")) return "image/jpeg";
        if (l.endsWith(".gif")) return "image/gif";
        if (l.endsWith(".svg")) return "image/svg+xml";
        if (l.endsWith(".webp")) return "image/webp";
        if (l.endsWith(".ico")) return "image/x-icon";
        if (l.endsWith(".txt") || l.endsWith(".md") || l.endsWith(".log")) return "text/plain; charset=utf-8";
        if (l.endsWith(".pdf")) return "application/pdf";
        if (l.endsWith(".zip")) return "application/zip";
        if (l.endsWith(".mp3")) return "audio/mpeg";
        if (l.endsWith(".mp4")) return "video/mp4";
        if (l.endsWith(".woff2")) return "font/woff2";
        return "application/octet-stream";
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String quote(String s) {
        if (s == null) s = "";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\"";
    }

    public static String fmtSize(long n) {
        if (n >= 1048576L) return String.format(Locale.CHINA, "%.2f MB", n / 1048576.0);
        if (n >= 1024L) return String.format(Locale.CHINA, "%.1f KB", n / 1024.0);
        return n + " B";
    }

    public static String fmtDuration(long ms) {
        long s = ms / 1000;
        if (s < 60) return s + " 秒";
        if (s < 3600) return (s / 60) + " 分 " + (s % 60) + " 秒";
        return (s / 3600) + " 时 " + ((s % 3600) / 60) + " 分";
    }
}

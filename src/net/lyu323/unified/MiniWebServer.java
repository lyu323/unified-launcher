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
    public static MiniWebServer get() { return null; }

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
                                      boolean enableApi, String apiToken) { return false; }

    /** 停止。幂等，重复调用不会出错。 */
    public synchronized void stop() {}

    private void loop() {}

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
                              BufferedReader in, int len) {}

    /** 带超时与输出上限地执行一段 sh 脚本。绝不抛异常到外面。 */
    private String execShell(String cmd) { return ""; }

    /** 静态文件：canonical 校验防穿越 + MIME + 目录索引。 */
    private void serveFile(OutputStream out, String method, String path) {}

    private void directoryIndex(OutputStream out, String method, File dir, String path) {}

    private void notFound(OutputStream out, String path) {}

    private void json(OutputStream out, int code, String body) {}

    private void respond(OutputStream out, int code, String type, String body) {}

    // ---------------------------------------------------------------- 状态与工具

    public boolean isRunning() { return false; }
    public int port() { return 0; }
    public boolean lan() { return false; }
    public boolean apiEnabled() { return false; }
    public long hits() { return 0; }
    public long bytes() { return 0; }
    public long errors() { return 0; }
    public long uptimeMs() { return 0; }
    public String rootPath() { return ""; }

    public String localUrl() { return ""; }

    /** 局域网地址：遍历网卡找第一个非回环 IPv4。找不到就返回提示。 */
    public String lanUrl() { return ""; }

    /** 给「🌐 本地站点」页直接显示的状态报告。 */
    public String status() { return ""; }

    public String logText() { return ""; }

    public void clearLogs() {}

    private void log(String s) {}

    private static String param(String q, String key) { return ""; }

    private static String mime(String n) { return ""; }

    private static String esc(String s) { return ""; }

    private static String quote(String s) { return ""; }

    public static String fmtSize(long n) { return ""; }

    public static String fmtDuration(long ms) { return ""; }
}

package net.lyu323.unified;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * 【新手导读 ⑬】「本机端口真的有服务在跑吗？」
 *
 * 图 68「页面不存在 / Powered by ChmlFrp」最常见的原因不是隧道没启动，
 * 而是**隧道指向的本地端口上根本没有任何服务**：frpc 连上了节点，
 * 但一转发就 502 / 官方错误页。以前 App 不检查这一层，新手完全不知道差在哪。
 *
 * 两级探测：
 *  ① TCP：能不能 connect 上 127.0.0.1:port（判断有没有进程在监听）
 *  ② HTTP：发一个最小 GET，看有没有 HTTP 响应行（判断是不是 Web 服务）
 *
 * 纯 JDK、零依赖、不联网外网，超时 600ms，绝不阻塞主线程（调用方负责丢子线程）。
 */
public final class PortProbe {

    private PortProbe() {}

    public static final class Result {
        public boolean tcp = false;
        public boolean http = false;
        public String status = "";
        public String error = "";
        public long ms = 0L;
    }

    public static Result probe(int port) { return probe("127.0.0.1", port, 600); }

    public static Result probe(String host, int port, int timeoutMs) {
        Result r = new Result();
        long t0 = System.currentTimeMillis();
        Socket s = null;
        try {
            s = new Socket();
            s.connect(new InetSocketAddress(host, port), timeoutMs);
            s.setSoTimeout(timeoutMs);
            r.tcp = true;
            OutputStream o = s.getOutputStream();
            o.write(("GET / HTTP/1.1\r\nHost: " + host + ":" + port
                    + "\r\nConnection: close\r\nUser-Agent: UnifiedLauncher-Probe\r\n\r\n")
                    .getBytes("UTF-8"));
            o.flush();
            BufferedReader br = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
            String line = br.readLine();
            if (line != null && line.startsWith("HTTP/")) {
                r.http = true;
                r.status = line.trim();
            } else {
                r.status = line == null ? "（连上了但没有 HTTP 响应）" : line.trim();
            }
        } catch (Throwable t) {
            r.error = t.getClass().getSimpleName() + ": " + String.valueOf(t.getMessage());
        } finally {
            if (s != null) try { s.close(); } catch (Throwable ignored) {}
            r.ms = System.currentTimeMillis() - t0;
        }
        return r;
    }

    /** 给弹窗直接显示的一段人话。 */
    public static String report(int port, Result r) {
        StringBuilder b = new StringBuilder();
        b.append("🔌 本地端口 ").append(port).append(" 探测\n\n");
        if (r.tcp) {
            b.append("  ● TCP 监听：有进程在跑（").append(r.ms).append(" ms）\n");
            if (r.http) b.append("  ● HTTP 响应：").append(r.status).append("\n");
            else b.append("  △ 不是 HTTP 服务：").append(r.status).append("\n");
            b.append("\n✅ 本地服务正常。如果公网仍打不开，问题在隧道/域名/DNS/访问协议，\n")
             .append("   去「🩺 公网访问排障」按症状查。\n");
        } else {
            b.append("  ○ TCP 监听：连不上（").append(r.error).append("）\n\n")
             .append("❌ 本地端口上没有任何服务，隧道转发必然失败。\n")
             .append("   先去「🚀 一键部署」点「▶ 启动本地站点」，\n")
             .append("   或确认你自己的服务已经在这个端口监听，再启动隧道。\n");
        }
        return b.toString();
    }
}

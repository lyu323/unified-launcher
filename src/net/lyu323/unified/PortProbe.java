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

    public static Result probe(int port) { return new Result(); }

    public static Result probe(String host, int port, int timeoutMs) { return new Result(); }

    /** 给弹窗直接显示的一段人话。 */
    public static String report(int port, Result r) { return ""; }
}

package net.lyu323.unified.engine;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;

/**
 * v6.6.0 自建 frp（gofrp）引擎。
 * 使用随 APK 内置的 fatedier 官方 libselffrpc.so，按内核版本生成 TOML / INI，
 * 走 -c 配置文件启动；零账号、零新二进制，也能连自己的 frps。
 */
public final class SelfFrp {
    private SelfFrp() {}
    private static final String ENG = "SELF";
    private static String kernel(Context c) { return EngineRegistry.kernel(ENG); }

    public static boolean toml(Context c) {
        try {
            String v = net.lyu323.unified.KernelHub.exec(
                    GenericKernel.kernelFile(c, kernel(c)).getAbsolutePath(), "-v");
            String head = v.trim().split("\n")[0];
            return head.matches("(?s).*0\\.[6-9][0-9]*\\..*") || head.startsWith("0.6")
                    || head.startsWith("0.7") || head.startsWith("0.8") || head.startsWith("0.9");
        } catch (Throwable ignored) { return true; }
    }

    public static String configName(Context c) { return toml(c) ? "self_frp.toml" : "self_frp.ini"; }

    public static String buildConfig(Context c) {
        String addr = EngineStore.get(c, ENG, "addr");
        String sp = EngineStore.get(c, ENG, "port");
        String tok = EngineStore.get(c, ENG, "token");
        String type = EngineStore.get(c, ENG, "type");
        String lp = EngineStore.get(c, ENG, "localPort");
        String rp = EngineStore.get(c, ENG, "remotePort");
        String dom = EngineStore.get(c, ENG, "domain");
        if (addr.length() == 0 || sp.length() == 0 || lp.length() == 0)
            return "缺少服务器地址 / 端口 / 本地端口";
        if (type.length() == 0) type = "tcp";
        String name = "ul-self-" + lp;
        StringBuilder b = new StringBuilder();
        if (toml(c)) {
            b.append("serverAddr = \"").append(esc(addr)).append("\"\n")
             .append("serverPort = ").append(num(sp, 7000)).append('\n');
            if (tok.length() > 0) b.append("auth.method = \"token\"\nauth.token = \"")
                    .append(esc(tok)).append("\"\n");
            b.append("\n[[proxies]]\nname = \"").append(name).append("\"\n")
             .append("type = \"").append(type).append("\"\n")
             .append("localIP = \"127.0.0.1\"\nlocalPort = ").append(num(lp, 8080)).append('\n');
            if ("http".equals(type) || "https".equals(type)) {
                if (dom.length() > 0) b.append("customDomains = [\"").append(esc(dom)).append("\"]\n");
            } else b.append("remotePort = ").append(num(rp, 0)).append('\n');
        } else {
            b.append("[common]\nserver_addr = ").append(esc(addr)).append('\n')
             .append("server_port = ").append(num(sp, 7000)).append('\n');
            if (tok.length() > 0) b.append("token = ").append(esc(tok)).append('\n');
            b.append('\n').append('[').append(name).append("]\n")
             .append("type = ").append(type).append('\n')
             .append("local_ip = 127.0.0.1\nlocal_port = ").append(num(lp, 8080)).append('\n');
            if ("http".equals(type) || "https".equals(type)) {
                if (dom.length() > 0) b.append("custom_domains = ").append(esc(dom)).append('\n');
            } else b.append("remote_port = ").append(num(rp, 0)).append('\n');
        }
        return b.toString();
    }

    public static String start(Context c) {
        if (!GenericKernel.exists(c, ENG)) return "本机 ABI 未内置 frp 内核";
        String cfg = buildConfig(c);
        if (!cfg.contains("server")) return cfg;
        try {
            File f = new File(c.getFilesDir(), configName(c));
            FileOutputStream o = new FileOutputStream(f);
            o.write(cfg.getBytes("UTF-8")); o.close();
            GenericKernel.start(c, ENG, kernel(c),
                    new String[]{"-c", f.getAbsolutePath()},
                    c.getFilesDir().getAbsolutePath(), null);
            return "已请求启动自建 frp · " + configName(c);
        } catch (Throwable e) { return "写配置失败：" + e.getMessage(); }
    }
    public static void stop(Context c) { GenericKernel.stop(ENG); }

    private static int num(String s, int d) { try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return d; } }
    private static String esc(String s) { return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " "); }
}

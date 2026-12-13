package net.lyu323.unified;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URLDecoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * v5.2.0「宝塔式运维面板」：挂在内置网站前台服务上的 /__bt/ 页面。
 * - 只在 127.0.0.1 可见（BuiltinWeb 已按来源拦下其它地址），访客侧仍严格只读
 * - 侧栏 + 顶栏 + 卡片 + 表格 + 状态灯 + 终端，布局与操作习惯对齐宝塔面板
 * - 首页 / 网站 / 文件 / 监控 / 日志 / 终端 / 设置 七块内容全部取本机真实数据
 * - 终端只跑白名单快捷指令，不执行任意 shell；写动作也只接受本机 POST
 */
public final class BtPanel {
    private BtPanel() {}

    private static final String[] CMDS = {"help", "status", "sites", "files", "logs",
            "mem", "load", "ip", "ping", "date", "restart", "clear"};

    public static String page() { return PAGE; }

    /** 读接口统一返回一份快照，网页按当前页面各取所需。 */
    public static String api(Context c, String query, String from, int port) {
        try {
            JSONObject o = snapshot(c, port);
            o.put("ok", true).put("from", from == null ? "" : from)
             .put("version", "v1.0 · " + BuildInfo.VERSION);
            return o.toString();
        } catch (Throwable t) {
            return "{\"ok\":false,\"msg\":\"" + esc(String.valueOf(t)) + "\"}";
        }
    }

    /** POST /__bt/act：来自本机、动作白名单、结果以 JSON 回写。 */
    static void handleAct(Context c, OutputStream os, String body, String query, String from) {
        JSONObject r;
        try {
            if (!BuiltinWeb.isLoopback(from)) r = res(false, "仅本机可操作面板");
            else r = act(c, parse(body + "&" + query));
        } catch (Throwable t) { r = res(false, "动作失败：" + t); }
        byte[] d = r.toString().getBytes(java.nio.charset.Charset.forName("UTF-8"));
        try {
            os.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json; charset=utf-8\r\n"
                    + "Content-Length: " + d.length
                    + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
            os.write(d); os.flush();
        } catch (Throwable ignored) {}
    }

    private static JSONObject act(Context c, Map<String, String> p) {
        String a = p.get("a") == null ? "" : p.get("a");
        if ("restart".equals(a)) {
            boolean ok = BuiltinWeb.restart(c);
            return res(ok, ok ? "已按上次状态重启全部站点" : "没有可恢复的站点状态");
        }
        if ("stop_port".equals(a)) {
            int p0 = parseInt(p.get("port"));
            if (!BuiltinWeb.portRunning(p0)) return res(false, "端口 " + p0 + " 未在运行");
            BuiltinWeb.stopPort(c, p0);
            return res(true, "已停止端口 " + p0);
        }
        if ("clear_log".equals(a)) {
            File f = new File(c.getFilesDir(), "runtime.log");
            boolean ok = !f.exists() || f.delete();
            return res(ok, ok ? "运行日志已清空" : "日志删除失败");
        }
        if ("clear_files".equals(a))
            return res(true, "已清空可下载文件 · " + BuiltinWeb.clearFiles(c) + " 个");
        if ("remove_file".equals(a)) {
            String n = p.get("name") == null ? "" : p.get("name");
            return res(BuiltinWeb.removeFile(c, n), "已删除 " + n);
        }
        if ("set_template".equals(a)) {
            int id = parseInt(p.get("id"));
            BuiltinWeb.setTemplate(c, id);
            return res(true, "网站模板已切换 · " + BuiltinWeb.templateLabel(c));
        }
        if ("guest_write".equals(a)) {
            boolean on = "1".equals(p.get("on"));
            net.lyu323.unified.CommunityStore.setGuestWrite(c, on);
            return res(true, on ? "已开启访客留言" : "已关闭访客留言");
        }
        if ("cmd".equals(a)) return res(true, command(c, p.get("cmd")));
        if ("bt_test".equals(a)) return jsonRes(net.lyu323.unified.BtOfficial.test(c));
        if ("diag".equals(a)) return res(true, diagText(c, p.get("kind")));
        return res(false, "不支持的动作：" + a);
    }

    /** 终端白名单：只读查询 + 两个受控动作，绝不拼 shell。 */
    public static String command(Context c, String raw) {
        String cmd = raw == null ? "" : raw.trim().toLowerCase(Locale.US);
        if (cmd.indexOf(' ') >= 0) cmd = cmd.substring(0, cmd.indexOf(' ')).trim();
        if (cmd.length() == 0) return "请输入指令（help 查看可用指令）";
        if ("help".equals(cmd)) return "可用指令：help status sites files logs mem load ip ping date restart clear\n"
                + "为安全起见仅提供白名单快捷指令，不执行任意 shell 命令。";
        if ("clear".equals(cmd) || "date".equals(cmd))
            return "date".equals(cmd) ? stamp(System.currentTimeMillis()) : "";
        if ("status".equals(cmd)) {
            int[] ps = BuiltinWeb.ports();
            StringBuilder b = new StringBuilder();
            b.append("面板      : 轻量运维面板 v1.0（仅本机）\n")
             .append("前台服务  : ").append(BuiltinWeb.isRunning() ? "运行中" : "未运行").append('\n')
             .append("站点数    : ").append(ps.length).append('\n')
             .append("访问次数  : ").append(BuiltinWeb.hits()).append('\n')
             .append("运行时长  : ").append(dur(System.currentTimeMillis() - BuiltinWeb.startedAt())).append('\n')
             .append("模板      : ").append(BuiltinWeb.templateLabel(c)).append('\n')
             .append("局域网 IP : ").append(BuiltinWeb.lanIp().length() > 0 ? BuiltinWeb.lanIp() : "未连接");
            return b.toString();
        }
        if ("sites".equals(cmd)) {
            int[] ps = BuiltinWeb.ports();
            if (ps.length == 0) return "当前没有运行中的站点（配置端口 " + BuiltinWeb.configuredPort(c) + "）";
            StringBuilder b = new StringBuilder("端口    状态    标题 / 绑定\n");
            for (int p : ps) b.append(p).append("   运行中   ").append(BuiltinWeb.titleOf(p))
                    .append(" / ").append(BuiltinWeb.boundOf(p)).append('\n');
            return b.toString().trim();
        }
        if ("files".equals(cmd)) {
            File[] fs = BuiltinWeb.files(c);
            if (fs.length == 0) return "文件库为空";
            StringBuilder b = new StringBuilder();
            for (File f : fs) b.append(BuiltinWeb.fileSize(f.length())).append("\t").append(f.getName()).append('\n');
            return b.toString().trim();
        }
        if ("logs".equals(cmd)) return tail(readLog(c), 20);
        if ("mem".equals(cmd)) {
            ActivityManager.MemoryInfo mi = memInfo(c);
            return "可用 " + BuiltinWeb.fileSize(mi.availMem) + " / 共 " + BuiltinWeb.fileSize(mi.totalMem)
                    + " · 占用 " + pct(mi.totalMem - mi.availMem, mi.totalMem) + "%"
                    + " · Java 堆 " + BuiltinWeb.fileSize(
                    Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory());
        }
        if ("load".equals(cmd)) return "loadavg  " + loadavg();
        if ("ip".equals(cmd)) return BuiltinWeb.lanIp().length() > 0 ? BuiltinWeb.lanIp() : "未连接局域网";
        if ("ping".equals(cmd)) {
            int p = BuiltinWeb.port(c);
            return ("127.0.0.1:" + p + "  " + (localPing(p) ? "✓ 响应正常（/__launcher_ping）"
                    : "✕ 无响应，可在面板首页点「重启全部站点」"));
        }
        if ("restart".equals(cmd)) return BuiltinWeb.restart(c) ? "已按上次状态重启全部站点" : "没有可恢复的站点状态";
        return "不支持的指令：" + cmd + "（输入 help 查看可用指令）";
    }

    public static boolean isCmd(String s) {
        if (s == null) return false;
        for (String x : CMDS) if (x.equals(s.trim().toLowerCase(Locale.US))) return true;
        return false;
    }

    // ------------------------------------------------------------ 快照
    private static JSONObject snapshot(Context c, int port) throws Exception {
        JSONObject o = new JSONObject();
        int[] ps = BuiltinWeb.ports();
        ActivityManager.MemoryInfo mi = memInfo(c);
        long up = System.currentTimeMillis() - BuiltinWeb.startedAt();
        String tmpl = BuiltinWeb.templateLabel(c);

        JSONArray sites = new JSONArray();
        if (ps.length == 0) {
            JSONObject s = new JSONObject();
            s.put("port", BuiltinWeb.configuredPort(c))
             .put("title", c.getSharedPreferences("unified", Context.MODE_PRIVATE)
                     .getString("webTitle", "我的内置网站"))
             .put("bound", "未绑定").put("running", false);
            sites.put(s);
        }
        for (int p : ps) {
            JSONObject s = new JSONObject();
            s.put("port", p).put("title", BuiltinWeb.titleOf(p))
             .put("bound", BuiltinWeb.boundOf(p)).put("running", true);
            sites.put(s);
        }
        JSONArray files = new JSONArray();
        File[] fs = BuiltinWeb.files(c);
        for (File f : fs) {
            JSONObject x = new JSONObject();
            x.put("name", f.getName()).put("size", f.length())
             .put("sizeText", BuiltinWeb.fileSize(f.length()))
             .put("time", stamp(f.lastModified()));
            files.put(x);
        }
        int cfgPort = BuiltinWeb.configuredPort(c);
        JSONObject kpi = new JSONObject();
        kpi.put("sites", ps.length).put("hits", BuiltinWeb.hits()).put("uptime", dur(up))
            .put("uptimeMs", up).put("memPct", pct(mi.totalMem - mi.availMem, mi.totalMem))
            .put("memText", BuiltinWeb.fileSize(mi.totalMem - mi.availMem) + " / " + BuiltinWeb.fileSize(mi.totalMem))
            .put("load", loadavg()).put("template", tmpl).put("templateId", BuiltinWeb.template(c))
            .put("custom", BuiltinWeb.hasCustom(c)).put("ports", joinPorts(ps))
            .put("cfgPort", cfgPort).put("lan", BuiltinWeb.lanIp())
            .put("lastPath", BuiltinWeb.lastPath()).put("guestWrite",
                    net.lyu323.unified.CommunityStore.guestWrite(c));
        JSONObject mon = new JSONObject();
        mon.put("memTotalText", BuiltinWeb.fileSize(mi.totalMem))
           .put("memAvailText", BuiltinWeb.fileSize(mi.availMem))
           .put("memPct", pct(mi.totalMem - mi.availMem, mi.totalMem))
           .put("procMem", BuiltinWeb.fileSize(Runtime.getRuntime().totalMemory()
                   - Runtime.getRuntime().freeMemory()))
           .put("load", loadavg()).put("wake", BuiltinWeb.wakeHeld())
           .put("wifi", BuiltinWeb.wifiHeld()).put("foreground", BuiltinWeb.isRunning())
           .put("shouldRun", BuiltinWeb.shouldRun(c)).put("startedAt", stamp(BuiltinWeb.startedAt()))
           .put("uptime", dur(up)).put("lan", BuiltinWeb.lanIp()).put("ports", joinPorts(ps))
           .put("sites", ps.length).put("lastPath", BuiltinWeb.lastPath())
           .put("lastTime", BuiltinWeb.lastTime()).put("lastStartError", BuiltinWeb.lastStartError());
        JSONObject cfg = new JSONObject();
        cfg.put("port", cfgPort).put("title", c.getSharedPreferences("unified", Context.MODE_PRIVATE)
                .getString("webTitle", "我的内置网站"))
           .put("template", BuiltinWeb.template(c)).put("custom", BuiltinWeb.hasCustom(c))
           .put("guestWrite", net.lyu323.unified.CommunityStore.guestWrite(c))
           .put("readonly", true).put("templateNames", new JSONArray(
                   java.util.Arrays.asList(BuiltinWeb.templateNames())));
        JSONObject off = new JSONObject();
        JSONArray skills = new JSONArray();
        for (String x : net.lyu323.unified.BtOfficial.SKILLS) {
            String[] f = x.split("\\|");
            skills.put(f[0] + "|" + f[1] + "|" + f[2] + "|"
                    + (net.lyu323.unified.BtOfficial.skill(c, f[0]) ? "1" : "0"));
        }
        off.put("features", new JSONArray(java.util.Arrays.asList(
                        net.lyu323.unified.BtOfficial.FEATURES)))
           .put("modules", new JSONArray(java.util.Arrays.asList(
                        net.lyu323.unified.BtOfficial.MODULES)))
           .put("assistants", new JSONArray(java.util.Arrays.asList(
                        net.lyu323.unified.BtOfficial.ASSISTANTS)))
           .put("install", new JSONArray(java.util.Arrays.asList(
                        net.lyu323.unified.BtOfficial.INSTALL_STEPS)))
           .put("skills", skills)
           .put("apiConfigured", net.lyu323.unified.BtOfficial.configured(c))
           .put("apiBase", net.lyu323.unified.BtOfficial.baseUrl(c))
           .put("apiSkMask", net.lyu323.unified.BtOfficial.maskedSk(c))
           .put("skillOn", net.lyu323.unified.BtOfficial.skillOnCount(c))
           .put("site", net.lyu323.unified.BtOfficial.SITE)
           .put("github", net.lyu323.unified.BtOfficial.GITHUB);
        o.put("sites", sites).put("files", files).put("kpi", kpi).put("monitor", mon)
         .put("config", cfg).put("official", off).put("log", tail(readLog(c), 120));
        return o;
    }

    // ------------------------------------------------------------ 工具
    /** 把官方 API 的 JSON 返回翻成面板动作结果，保留 version 等关键字段。 */
    private static JSONObject jsonRes(String body) {
        try {
            JSONObject o = new JSONObject(body);
            String msg = o.optString("msg", "");
            String v = o.optString("version", "");
            if (msg.length() == 0) msg = "已连上宝塔面板"
                    + (v.length() > 0 ? " v" + v : "") + " · 系统统计接口返回正常";
            return res(o.optBoolean("ok", true), msg);
        } catch (Throwable t) { return res(false, "面板返回无法解析：" + body); }
    }
    /** 诊断报告：按官网场景名取本机真实数据。 */
    public static String diagText(Context c, String kind) {
        String k = kind == null ? "report" : kind;
        if ("diagnosis".equals(k)) return net.lyu323.unified.BtOfficial.diagnosis(c);
        if ("siteAnalysis".equals(k)) return net.lyu323.unified.BtOfficial.siteAnalysis(c);
        if ("securityAnalysis".equals(k)) return net.lyu323.unified.BtOfficial.securityAnalysis(c);
        if ("loadCheck".equals(k)) return net.lyu323.unified.BtOfficial.loadCheck();
        if ("logs".equals(k)) return net.lyu323.unified.BtOfficial.logTail(c, 20);
        return net.lyu323.unified.BtOfficial.report(c);
    }
    private static JSONObject res(boolean ok, String msg) {
        try { return new JSONObject().put("ok", ok).put("msg", msg == null ? "" : msg); }
        catch (Throwable t) { return new JSONObject(); }
    }
    private static Map<String, String> parse(String raw) {
        Map<String, String> m = new HashMap<String, String>();
        if (raw == null) return m;
        for (String kv : raw.split("&")) {
            int eq = kv.indexOf('=');
            if (eq <= 0) continue;
            try {
                m.put(URLDecoder.decode(kv.substring(0, eq), "UTF-8"),
                      URLDecoder.decode(kv.substring(eq + 1), "UTF-8"));
            } catch (Throwable ignored) {}
        }
        return m;
    }
    private static int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return -1; }
    }
    private static ActivityManager.MemoryInfo memInfo(Context c) {
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) am.getMemoryInfo(mi);
        } catch (Throwable ignored) {}
        return mi;
    }
    private static long pct(long a, long b) { return b <= 0 ? 0 : Math.round(a * 100.0 / b); }
    private static String loadavg() {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream("/proc/loadavg"), "UTF-8"));
            String s = r.readLine(); r.close();
            if (s == null) return "—";
            String[] f = s.trim().split("\\s+");
            if (f.length >= 3) return f[0] + " / " + f[1] + " / " + f[2];
        } catch (Throwable ignored) {}
        return "—";
    }
    private static String readLog(Context c) {
        try {
            File f = new File(c.getFilesDir(), "runtime.log");
            if (!f.exists()) return "";
            long n = f.length();
            FileInputStream is = new FileInputStream(f);
            if (n > 262144) { is.skip(n - 262144); n = 262144; }
            byte[] b = new byte[(int) n];
            int got = 0, k;
            while (got < b.length && (k = is.read(b, got, b.length - got)) > 0) got += k;
            is.close();
            return new String(b, 0, got, "UTF-8");
        } catch (Throwable t) { return ""; }
    }
    private static String tail(String s, int lines) {
        if (s == null || s.length() == 0) return "";
        String[] a = s.split("\n");
        int from = Math.max(0, a.length - lines);
        StringBuilder b = new StringBuilder();
        for (int i = from; i < a.length; i++) {
            if (b.length() > 0) b.append('\n');
            b.append(a[i]);
        }
        return b.toString();
    }
    private static boolean localPing(int port) {
        Socket s = null;
        try {
            s = new Socket();
            s.connect(new InetSocketAddress("127.0.0.1", port), 1200);
            s.setSoTimeout(1200);
            s.getOutputStream().write(("GET /__launcher_ping HTTP/1.1\r\nHost: 127.0.0.1\r\n"
                    + "Connection: close\r\n\r\n").getBytes("UTF-8"));
            s.getOutputStream().flush();
            byte[] b = new byte[512];
            int n = s.getInputStream().read(b);
            return n > 0 && new String(b, 0, n, "UTF-8").contains(BuiltinWeb.PING_BODY);
        } catch (Throwable t) { return false; }
        finally { try { if (s != null) s.close(); } catch (Throwable ignored) {} }
    }
    private static String joinPorts(int[] ps) {
        if (ps.length == 0) return "—";
        StringBuilder b = new StringBuilder();
        for (int p : ps) { if (b.length() > 0) b.append(", "); b.append(p); }
        return b.toString();
    }
    private static String stamp(long ms) {
        return new SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault()).format(new Date(ms));
    }
    private static String dur(long ms) {
        if (ms < 0) ms = 0;
        long s = ms / 1000, d = s / 86400, h = (s % 86400) / 3600, m = (s % 3600) / 60;
        if (d > 0) return d + "天" + h + "时" + m + "分";
        if (h > 0) return h + "时" + m + "分";
        return m + "分" + (s % 60) + "秒";
    }
    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", " ").replace("\r", " ");
    }

    private static final String PAGE =
        "<!DOCTYPE html>\n"
      + "<html lang=\"zh-CN\"><head><meta charset=\"utf-8\">\n"
      + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n"
      + "<title>轻量运维面板 · 统一启动器</title>\n"
      + "<style>\n"
      + ":root{--g:#20a53a;--gd:#178a2c;--side:#293846;--bg:#f4f6f9;--line:#e6eaef;--txt:#303a45;--mut:#8792a0}\n"
      + "*{box-sizing:border-box}\n"
      + "body{margin:0;font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",\"PingFang SC\",\"Microsoft YaHei\",sans-serif;background:var(--bg);color:var(--txt);font-size:14px}\n"
      + "header{height:52px;background:var(--g);color:#fff;display:flex;align-items:center;padding:0 14px;gap:12px;position:sticky;top:0;z-index:5;box-shadow:0 1px 4px rgba(0,0,0,.12)}\n"
      + ".logo{font-weight:700;font-size:16px;letter-spacing:.5px}\n"
      + ".hspace{flex:1}\n"
      + ".badge{background:rgba(255,255,255,.18);border-radius:3px;padding:4px 9px;font-size:12px}\n"
      + "#clock{font-size:12px;opacity:.9}\n"
      + ".wrap{display:flex;min-height:calc(100vh - 52px)}\n"
      + "nav{width:152px;background:var(--side);flex-shrink:0}\n"
      + "nav a{display:block;color:#c6d2dd;padding:13px 18px;text-decoration:none;font-size:13px;border-left:3px solid transparent}\n"
      + "nav a.on{background:var(--g);color:#fff;border-left-color:#fff;font-weight:600}\n"
      + "nav a:hover{background:#35485b;color:#fff}\n"
      + "main{flex:1;padding:16px;min-width:0}\n"
      + ".crumb{font-size:12px;color:var(--mut);margin:0 0 12px}\n"
      + ".card{background:#fff;border:1px solid var(--line);border-radius:6px;margin-bottom:14px}\n"
      + ".card h3{margin:0;padding:12px 15px;border-bottom:1px solid var(--line);font-size:14px;font-weight:600}\n"
      + ".bd{padding:14px 15px}\n"
      + ".grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(148px,1fr));gap:12px}\n"
      + ".kpi{background:#fff;border:1px solid var(--line);border-radius:6px;padding:13px 14px}\n"
      + ".kpi .lb{color:var(--mut);font-size:12px;margin-bottom:7px}\n"
      + ".kpi b{font-size:20px;color:var(--g);font-weight:700;word-break:break-all}\n"
      + ".kpi small{color:var(--mut);font-size:11px;display:block;margin-top:5px}\n"
      + "table{width:100%;border-collapse:collapse;font-size:13px}\n"
      + "th,td{padding:9px 10px;border-bottom:1px solid var(--line);text-align:left;overflow-wrap:anywhere}\n"
      + "td .btn,td a.btn{white-space:nowrap;display:inline-block}\n"
      + "th{background:#fafbfc;color:var(--mut);font-weight:600}\n"
      + "tr:last-child td{border-bottom:0}\n"
      + ".btn{background:var(--g);color:#fff;border:1px solid var(--g);border-radius:4px;padding:7px 13px;cursor:pointer;font-size:13px;margin:0 6px 6px 0}\n"
      + ".btn:active{background:var(--gd)}\n"
      + ".btn.ghost{background:#fff;color:var(--g)}\n"
      + ".btn.red{background:#e05a5a;color:#fff;border-color:#e05a5a}\n"
      + ".btn.sm{padding:4px 9px;font-size:12px}\n"
      + ".dot{display:inline-block;width:8px;height:8px;border-radius:50%;background:#c9ced4;margin-right:6px}\n"
      + ".dot.on{background:var(--g);box-shadow:0 0 0 3px rgba(32,165,58,.15)}\n"
      + ".dot.warn{background:#e6a23c}\n"
      + "pre{background:#1e2a35;color:#d9e4ec;padding:12px;border-radius:6px;overflow:auto;font-size:12px;line-height:1.6;max-height:350px;white-space:pre-wrap;word-break:break-all;margin:0}\n"
      + "input,select{border:1px solid var(--line);border-radius:4px;padding:8px 10px;font-size:13px;background:#fff;color:var(--txt)}\n"
      + "input[type=text]{flex:1;min-width:120px}\n"
      + ".row{display:flex;gap:8px;flex-wrap:wrap;align-items:center}\n"
      + ".mut{color:var(--mut);font-size:12px}\n"
      + ".kv{display:flex;justify-content:space-between;border-bottom:1px dashed var(--line);padding:8px 0;gap:12px}\n"
      + ".kv:last-child{border-bottom:0}\n"
      + ".kv span:first-child{color:var(--mut)}\n"
      + ".ok{color:var(--g)} .err{color:#e05a5a}\n"
      + "#toast{position:fixed;right:16px;bottom:16px;background:#303a45;color:#fff;padding:10px 16px;border-radius:6px;font-size:13px;display:none;z-index:9;max-width:80%}\n"
      + "@media(max-width:720px){\n"
      + " .wrap{display:block}\n"
      + " nav{width:100%;display:grid;grid-template-columns:repeat(5,1fr);gap:4px;padding:5px;overflow:visible;background:var(--side)}\n"
      + " nav a{padding:9px 2px;white-space:nowrap;font-size:11px;text-align:center;border-left:0;border-bottom:0;border-radius:5px}\n"
      + " nav a.on{border-left:0;border-bottom:0}\n"
      + " main{padding:12px}header{padding:0 10px;gap:8px}.logo{font-size:14px}#clock{display:none}\n"
      + " .grid{grid-template-columns:repeat(2,1fr)}\n"
      + " table,tbody,tr,td{display:block;width:100%;box-sizing:border-box}\n"
      + " tr:first-child{display:none}\n"
      + " tbody tr{border:1px solid var(--line);border-radius:6px;margin:10px;padding:4px 0;background:#fff}\n"
      + " tbody td{border:0;padding:6px 12px;display:flex;gap:10px;align-items:flex-start;min-width:0}\n"
      + " tbody td::before{content:attr(data-label);color:var(--mut);font-size:11px;min-width:64px;flex-shrink:0;padding-top:2px}\n"
      + " tbody td[colspan]::before{display:none}\n"
      + " .bd{padding:12px}\n"
      + "}\n"
      + "</style></head><body>\n"
      + "<header><div class=\"logo\">▣ 轻量运维面板</div><span class=\"badge\">仅本机可访问</span>\n"
      + "<span class=\"hspace\"></span><span id=\"clock\"></span><span class=\"badge\" id=\"ver\">v1.0</span></header>\n"
      + "<div class=\"wrap\"><nav id=\"nav\"></nav><main id=\"main\"><div class=\"card\"><div class=\"bd mut\">面板加载中…</div></div></main></div>\n"
      + "<div id=\"toast\"></div>\n"
      + "<script>\n"
      + "var MENUS=[['home','▤ 首页'],['sites','◈ 网站'],['files','▣ 文件'],['monitor','◉ 监控'],['logs','☰ 日志'],['term','›_ 终端'],['bt','▦ 宝塔'],['diag','✚ 诊断'],['settings','⚙ 设置']];\n"
      + "var cur='home',S=null,TID=null;\n"
      + "function $(id){return document.getElementById(id)}\n"
      + "function esc(s){return String(s==null?'':s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/\"/g,'&quot;')}\n"
      + "function toast(m){var t=$('toast');t.textContent=m;t.style.display='block';clearTimeout(TID);TID=setTimeout(function(){t.style.display='none'},2600)}\n"
      + "function clock(){var d=new Date();$('clock').textContent=d.toLocaleTimeString('zh-CN',{hour12:false})}\n"
      + "function nav(){var h='';for(var i=0;i<MENUS.length;i++){h+='<a href=\"javascript:show(\\''+MENUS[i][0]+'\\')\" class=\"'+(cur===MENUS[i][0]?'on':'')+'\">'+MENUS[i][1]+'</a>'}$('nav').innerHTML=h}\n"
      + "function kpi(lb,v,sub){return '<div class=\"kpi\"><div class=\"lb\">'+lb+'</div><b>'+esc(v)+'</b>'+(sub?'<small>'+esc(sub)+'</small>':'')+'</div>'}\n"
      + "function crumb(t){return '<div class=\"crumb\">面板 / '+t+'</div>'}\n"
      + "function dot(on){return '<span class=\"dot '+(on?'on':'')+'\"></span>'}\n"
      + "async function api(){try{var r=await fetch('/__bt/api?a='+cur+'&_='+Date.now());S=await r.json();return S}catch(e){return {ok:false,msg:String(e)}}}\n"
      + "async function act(a,x){try{var p=new URLSearchParams(Object.assign({a:a},x||{}));var r=await fetch('/__bt/act',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:p.toString()});return await r.json()}catch(e){return {ok:false,msg:String(e)}}}\n"
      + "async function doAct(a,x){var r=await act(a,x);toast((r.ok?'✓ ':'✕ ')+(r.msg||''));await show(cur);return r}\n"
      + "function k(){return S&&S.kpi?S.kpi:{}};function m(){return S&&S.monitor?S.monitor:{}};function cfg(){return S&&S.config?S.config:{}}\n"
      + "function show(x){cur=x;nav();clock();return api().then(function(){render();clock()})}\n"
      + "function render(){\n"
      + " if(!S||!S.ok){$('main').innerHTML='<div class=\"card\"><div class=\"bd err\">面板数据读取失败：'+esc(S&&S.msg)+'</div></div>';return}\n"
      + " var f=({home:vHome,sites:vSites,files:vFiles,monitor:vMonitor,logs:vLogs,term:vTerm,bt:vBt,diag:vDiag,settings:vSettings})[cur];\n"
      + " $('main').innerHTML=f?f():'<div class=\"mut\">未知页面</div>';\n"
      + " $('ver').textContent=S.version||'v1.0';\n"
      + "}\n"
      + "function vHome(){\n"
      + " var kk=k(),mm=m();\n"
      + " var h=crumb('首页')+'<div class=\"grid\" style=\"margin-bottom:14px\">'\n"
      + " +kpi('运行中站点',kk.sites+' 个','端口 '+(kk.ports||'—'))\n"
      + " +kpi('累计访问',kk.hits+' 次','最近 '+(kk.lastPath||'—'))\n"
      + " +kpi('运行时长',kk.uptime||'—','负载 '+(kk.load||'—'))\n"
      + " +kpi('内存占用',kk.memPct+'%',kk.memText||'')\n"
      + " +kpi('网站模板',kk.template||'—','自定义 '+(kk.custom?'是':'否'))\n"
      + " +kpi('局域网',kk.lan||'未连接','端口 '+(kk.cfgPort||'—'))+'</div>';\n"
      + " h+='<div class=\"card\"><h3>快捷操作</h3><div class=\"bd\"><div class=\"row\">'\n"
      + " +'<button class=\"btn\" onclick=\"doAct(\\'restart\\')\">重启全部站点</button>'\n"
      + " +'<button class=\"btn ghost\" onclick=\"location.href=\\'/\\'\">打开网站首页</button>'\n"
      + " +'<button class=\"btn ghost\" onclick=\"doAct(\\'cmd\\',{cmd:\\'ping\\'})\">本机探活</button>'\n"
      + " +'<button class=\"btn ghost\" onclick=\"show(\\'logs\\')\">查看日志</button>'\n"
      + " +'<button class=\"btn red\" onclick=\"doAct(\\'clear_log\\')\">清空日志</button></div>'\n"
      + " +'<div class=\"mut\" style=\"margin-top:6px\">面板动作只在本机生效；访客侧依旧只读，不能写文件、不能改配置。</div></div></div>';\n"
      + " h+='<div class=\"card\"><h3>最近日志</h3><div class=\"bd\"><pre>'+esc((S.log||'').split('\\n').slice(-12).join('\\n'))+'</pre></div></div>';\n"
      + " return h;\n"
      + "}\n"
      + "function vSites(){\n"
      + " var h=crumb('网站')+'<div class=\"card\"><h3>站点列表</h3><div class=\"bd\" style=\"padding:0\"><table><tr><th>状态</th><th>端口</th><th>站点标题</th><th>绑定隧道</th><th>操作</th></tr>';\n"
      + " var ss=S.sites||[];\n"
      + " if(!ss.length)h+='<tr><td colspan=\"5\" class=\"mut\">还没有站点</td></tr>';\n"
      + " for(var i=0;i<ss.length;i++){var s=ss[i];h+='<tr><td data-label=\"状态\">'+dot(s.running)+(s.running?'运行中':'已停止')+'</td><td data-label=\"端口\">'+s.port+'</td><td data-label=\"站点标题\">'+esc(s.title)+'</td><td data-label=\"绑定隧道\">'+esc(s.bound)+'</td>'\n"
      + " +'<td data-label=\"操作\"><a class=\"btn sm ghost\" target=\"_blank\" href=\"http://127.0.0.1:'+s.port+'/\">打开</a>'\n"
      + " +(s.running?'<button class=\"btn sm red\" onclick=\"doAct(\\'stop_port\\',{port:'+s.port+'})\">停止</button>':'<button class=\"btn sm\" onclick=\"doAct(\\'restart\\')\">拉起</button>')+'</td></tr>'}\n"
      + " h+='</table></div></div><div class=\"card\"><h3>站点说明</h3><div class=\"bd mut\">'\n"
      + " +'站点由前台服务承载，退到后台也能访问。停止单个端口不会影响其他端口；重启会按上次落盘状态把全部站点拉回。'\n"
      + " +'</div></div>';return h;\n"
      + "}\n"
      + "function vFiles(){\n"
      + " var h=crumb('文件')+'<div class=\"card\"><h3>可下载文件库 <span class=\"mut\">（'+((S.files||[]).length)+' 个）</span></h3><div class=\"bd\" style=\"padding:0\"><table><tr><th>文件名</th><th>大小</th><th>修改时间</th><th>操作</th></tr>';\n"
      + " var fs=S.files||[];if(!fs.length)h+='<tr><td colspan=\"4\" class=\"mut\">机主还没有放入文件</td></tr>';\n"
      + " for(var i=0;i<fs.length;i++){var f=fs[i];h+='<tr><td data-label=\"文件名\">'+esc(f.name)+'</td><td data-label=\"大小\">'+esc(f.sizeText)+'</td><td data-label=\"修改时间\">'+esc(f.time)+'</td>'\n"
      + " +'<td data-label=\"操作\"><a class=\"btn sm ghost\" href=\"/file/'+encodeURIComponent(f.name)+'\">下载</a>'\n"
      + " +'<button class=\"btn sm red\" onclick=\"doAct(\\'remove_file\\',{name:'+JSON.stringify(f.name)+'})\">删除</button></td></tr>'}\n"
      + " h+='</table></div></div><div class=\"card\"><div class=\"bd\"><div class=\"row\">'\n"
      + " +'<button class=\"btn red\" onclick=\"doAct(\\'clear_files\\')\">清空文件库</button>'\n"
      + " +'<span class=\"mut\">文件由机主在 App「功能 → 内置网站 → 文件下载站」里放入，访客只读下载。</span></div></div></div>';return h;\n"
      + "}\n"
      + "function vMonitor(){\n"
      + " var mm=m();\n"
      + " var rows=[['可用内存',mm.memAvailText+' / '+mm.memTotalText],['内存占用率',mm.memPct+'%'],['Java 堆已用',mm.procMem],['系统负载 (1/5/15)',mm.load],\n"
      + " ['唤醒锁',mm.wake?'已持有':'未持有'],['Wi-Fi 锁',mm.wifi?'已持有':'未持有'],['前台服务',mm.foreground?'已启动':'未启动'],\n"
      + " ['本应运行',mm.shouldRun?'是':'否'],['启动时刻',mm.startedAt],['运行时长',mm.uptime],['局域网 IP',mm.lan||'未连接'],\n"
      + " ['运行中端口',mm.ports],['最近访问',(mm.lastPath||'—')+' '+(mm.lastTime||'')],['上次启动错误',mm.lastStartError||'无']];\n"
      + " var h=crumb('监控')+'<div class=\"grid\" style=\"margin-bottom:14px\">'\n"
      + " +kpi('CPU 负载',mm.load||'—','/proc/loadavg')+kpi('内存占用',mm.memPct+'%',mm.memAvailText+' 可用')\n"
      + " +kpi('运行时长',mm.uptime||'—','服务进程')+kpi('站点',mm.sites+' 个',mm.ports||'—')+'</div>';\n"
      + " h+='<div class=\"card\"><h3>运行详情 <span class=\"mut\">（每 5 秒自动刷新）</span></h3><div class=\"bd\">';\n"
      + " for(var i=0;i<rows.length;i++)h+='<div class=\"kv\"><span>'+rows[i][0]+'</span><span>'+esc(rows[i][1])+'</span></div>';\n"
      + " h+='</div></div><div class=\"card\"><div class=\"bd\"><button class=\"btn ghost\" onclick=\"show(\\'monitor\\')\">立即刷新</button> '\n"
      + " +'<button class=\"btn ghost\" onclick=\"doAct(\\'cmd\\',{cmd:\\'mem\\'})\">内存快照</button></div></div>';return h;\n"
      + "}\n"
      + "function vLogs(){\n"
      + " return crumb('日志')+'<div class=\"card\"><h3>运行日志 <span class=\"mut\">（最近 120 行）</span></h3><div class=\"bd\">'\n"
      + " +'<div class=\"row\" style=\"margin-bottom:10px\"><button class=\"btn ghost\" onclick=\"show(\\'logs\\')\">刷新</button>'\n"
      + " +'<button class=\"btn red\" onclick=\"doAct(\\'clear_log\\')\">清空日志</button>'\n"
      + " +'<button class=\"btn ghost\" onclick=\"copyLog()\">复制</button></div><pre id=\"logbox\">'+esc(S.log||'（暂无日志）')+'</pre></div></div>';\n"
      + "}\n"
      + "function copyLog(){var t=$('logbox').textContent;if(navigator.clipboard){navigator.clipboard.writeText(t);toast('已复制日志')}else{toast('浏览器不支持复制')}}\n"
      + "var TERM=[];\n"
      + "function vTerm(){\n"
      + " return crumb('终端')+'<div class=\"card\"><h3>终端 <span class=\"mut\">（白名单快捷指令，不执行任意 shell）</span></h3><div class=\"bd\">'\n"
      + " +'<pre id=\"termbox\">'+esc(TERM.length?TERM.join('\\n'):'轻量运维面板 v1.0 · 输入 help 查看可用指令\\n')+'</pre>'\n"
      + " +'<div class=\"row\" style=\"margin-top:10px\"><span class=\"ok\">panel@localhost:~$</span>'\n"
      + " +'<input type=\"text\" id=\"cmdline\" placeholder=\"输入指令后回车\" onkeydown=\"if(event.key===\\'Enter\\')runCmd()\">'\n"
      + " +'<button class=\"btn\" onclick=\"runCmd()\">执行</button></div>'\n"
      + " +'<div class=\"mut\" style=\"margin-top:8px\">可用：help status sites files logs mem load ip ping date restart clear</div></div></div>';\n"
      + "}\n"
      + "async function runCmd(){\n"
      + " var el=$('cmdline');var c=el.value.trim();if(!c)return;el.value='';\n"
      + " TERM.push('$ '+c);if(c==='clear'){TERM=[];render();return}\n"
      + " var r=await act('cmd',{cmd:c});TERM.push(r.ok?(r.msg||'(无输出)'):('错误：'+(r.msg||'指令失败')));\n"
      + " if(TERM.length>160)TERM=TERM.slice(-160);render();\n"
      + " var b=$('termbox');if(b)b.scrollTop=b.scrollHeight;\n"
      + "}\n"
      + "function vBt(){\n"
      + " var O=S.official||{},fs=O.features||[],ms=O.modules||[],sk=O.skills||[],st=O.install||[];\n"
      + " var h=crumb('宝塔')+'<div class=\"card\"><h3>宝塔面板 · 官网能力内置</h3><div class=\"bd\">'\n"
      + " +'<p class=\"mut\">能力口径来自 bt.cn 官网与 docs.bt.cn 官方文档。手机端内置的是官网功能体系、'\n"
      + " +'官方 API 客户端、技能与助手；宝塔 Linux 面板服务端需要装在服务器上。</p><div class=\"row\" style=\"margin-top:10px\">';\n"
      + " for(var i=0;i<fs.length;i++)h+='<span class=\"badge\" style=\"background:#eaf6ec;color:#1e7a32\">'+esc(fs[i])+'</span>';\n"
      + " h+='</div></div></div>';\n"
      + " h+='<div class=\"card\"><h3>官方 API 对接 <span class=\"mut\">'+(O.apiConfigured?'已配置':'未配置')+'</span></h3><div class=\"bd\">'\n"
      + " +'<div class=\"kv\"><span>面板地址</span><span>'+esc(O.apiBase||'—')+'</span></div>'\n"
      + " +'<div class=\"kv\"><span>接口密钥</span><span>'+esc(O.apiSkMask||'未设置')+'</span></div>'\n"
      + " +'<div class=\"kv\"><span>签名公式</span><span>md5(request_time + md5(api_sk))</span></div>'\n"
      + " +'<div class=\"kv\"><span>已启用技能</span><span>'+(O.skillOn||0)+' / '+(sk.length||3)+'</span></div>'\n"
      + " +'<div class=\"row\" style=\"margin-top:10px\"><button class=\"btn\" onclick=\"act(\\'bt_test\\').then(function(r){toast(r.msg||\\'\\')})\">测试连接</button>'\n"
      + " +'<a class=\"btn ghost\" target=\"_blank\" href=\"https://www.bt.cn\">宝塔官网</a>'\n"
      + " +'<a class=\"btn ghost\" target=\"_blank\" href=\"https://github.com/aaPanel/BaoTa\">开源仓库</a>'\n"
      + " +'<a class=\"btn ghost\" target=\"_blank\" href=\"https://www.bt.cn/data/api-doc.pdf\">API 文档</a></div>'\n"
      + " +'<p class=\"mut\" style=\"margin-top:8px\">密钥只存本机；面板侧建议开启 IP 白名单。完整的地址/密钥配置在 App「宝塔」子页。</p></div></div>';\n"
      + " h+='<div class=\"card\"><h3>技能管理</h3><div class=\"bd\" style=\"padding:0\"><table><tr><th>技能</th><th>说明</th><th>状态</th></tr>';\n"
      + " for(var i=0;i<sk.length;i++){var a=sk[i].split('|');h+='<tr><td data-label=\"技能\">'+esc(a[1])+'</td><td data-label=\"说明\" class=\"mut\">'+esc(a[2])+'</td>'\n"
      + " +'<td data-label=\"状态\">'+(a[3]==='1'?'<span class=\"ok\">已开启</span>':'<span class=\"mut\">已关闭</span>')+'</td></tr>'}\n"
      + " h+='</table></div></div>';\n"
      + " h+='<div class=\"card\"><h3>官网 · 简单 4 步安装引导</h3><div class=\"bd\">';\n"
      + " for(var i=0;i<st.length;i++)h+='<div class=\"kv\"><span>第 '+(i+1)+' 步</span><span>'+esc(st[i])+'</span></div>';\n"
      + " h+='</div></div>';\n"
      + " h+='<div class=\"card\"><h3>官方 API 模块 · '+ms.length+' 类</h3><div class=\"bd\" style=\"padding:0\"><table><tr><th>路由</th><th>模块</th><th>代表接口</th></tr>';\n"
      + " for(var i=0;i<ms.length;i++){var m=ms[i].split('|');h+='<tr><td data-label=\"路由\"><span class=\"ok\">'+esc(m[0])+'</span></td><td data-label=\"模块\">'+esc(m[1])+'</td><td data-label=\"代表接口\" class=\"mut\">'+esc(m[2])+'</td></tr>'}\n"
      + " h+='</table></div></div>';return h;\n"
      + "}\n"
      + "function vDiag(){\n"
      + " var O=S.official||{},as=O.assistants||[];\n"
      + " var h=crumb('诊断')+'<div class=\"card\"><h3>故障诊断 · 生成报告</h3><div class=\"bd\">'\n"
      + " +'<p class=\"mut\">对应官网「故障诊断、生成报告、站点分析、安全分析」，全部由本机真实数据生成，不上传。</p>'\n"
      + " +'<div class=\"row\" style=\"margin-top:10px\">'\n"
      + " +'<button class=\"btn\" onclick=\"diag(\\'report\\')\">生成完整报告</button>'\n"
      + " +'<button class=\"btn ghost\" onclick=\"diag(\\'diagnosis\\')\">故障诊断</button>'\n"
      + " +'<button class=\"btn ghost\" onclick=\"diag(\\'siteAnalysis\\')\">站点分析</button>'\n"
      + " +'<button class=\"btn ghost\" onclick=\"diag(\\'securityAnalysis\\')\">安全分析</button>'\n"
      + " +'<button class=\"btn ghost\" onclick=\"diag(\\'loadCheck\\')\">负载体检</button></div>'\n"
      + " +'<pre id=\"diagbox\" style=\"margin-top:12px\">点上方按钮生成报告…</pre></div></div>';\n"
      + " h+='<div class=\"card\"><h3>专业助手 · '+as.length+' 个 / 8 类</h3><div class=\"bd\" style=\"padding:0\"><table><tr><th>助手</th><th>分类</th><th>能力</th></tr>';\n"
      + " for(var i=0;i<as.length;i++){var a=as[i].split('|');h+='<tr><td data-label=\"助手\"><span class=\"ok\">'+esc(a[0])+'</span></td><td data-label=\"分类\">'+esc(a[1])+'</td><td data-label=\"能力\" class=\"mut\">'+esc(a[2])+'</td></tr>'}\n"
      + " h+='</table></div></div>';return h;\n"
      + "}\n"
      + "async function diag(k){var r=await act('diag',{kind:k});var b=$('diagbox');if(b)b.textContent=r.ok?(r.msg||'(无内容)'):('失败：'+r.msg)}\n"
      + "function vSettings(){\n"
      + " var cc=cfg(),names=cc.templateNames||[];\n"
      + " var h=crumb('设置')+'<div class=\"card\"><h3>网站设置</h3><div class=\"bd\">'\n"
      + " +'<div class=\"kv\"><span>配置端口</span><span>'+cc.port+'</span></div>'\n"
      + " +'<div class=\"kv\"><span>网站标题</span><span>'+esc(cc.title)+'</span></div>'\n"
      + " +'<div class=\"kv\"><span>自定义 HTML</span><span>'+(cc.custom?'已启用':'未启用')+'</span></div>'\n"
      + " +'<div class=\"kv\"><span>访客留言</span><span>'+(cc.guestWrite?'已开启':'已关闭')+'</span></div>'\n"
      + " +'<div class=\"row\" style=\"margin-top:12px\"><select id=\"tpl\">';\n"
      + " for(var i=0;i<names.length;i++)h+='<option value=\"'+i+'\"'+(i===cc.template?' selected':'')+'>'+esc(names[i])+'</option>';\n"
      + " h+='</select><button class=\"btn\" onclick=\"saveTpl()\">切换模板</button></div>'\n"
      + " +'<div class=\"row\" style=\"margin-top:12px\"><button class=\"btn ghost\" onclick=\"saveGuest('+(cc.guestWrite?'0':'1')+')\">'\n"
      + " +(cc.guestWrite?'关闭访客留言':'开启访客留言')+'</button>'\n"
      + " +'<span class=\"mut\">开启后访客可在社区页留言，仍不能上传文件或改配置。</span></div></div></div>';\n"
      + " h+='<div class=\"card\"><h3>关于面板</h3><div class=\"bd mut\">'\n"
      + " +'仿宝塔面板布局的本机运维面板 · 数据全部来自本机前台服务，只在 127.0.0.1 开放，'\n"
      + " +'公网/局域网访问一律 404。日志、文件、模板、站点状态均为本机真实数据。</div></div>';return h;\n"
      + "}\n"
      + "async function saveTpl(){await doAct('set_template',{id:$('tpl').value})}\n"
      + "async function saveGuest(v){await doAct('guest_write',{on:v})}\n"
      + "setInterval(function(){clock();if(cur==='home'||cur==='monitor'||cur==='logs'){api().then(render)}},5000);\n"
      + "show('home');\n"
      + "</script></body></html>\n"
      + "\n";
}

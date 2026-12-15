package net.lyu323.unified.ai;

/*
 * AI 能力统一引擎 · v6.7.2
 * ============================================================================
 * 四种形态共用一套 ask / Callback 接口，UI 层不关心后端是本地、云端还是本机模型。
 *
 *  本地排障   纯本地规则诊断：读 filesDir 下 runtime*.log 的尾部，归纳中文归因与下一步
 *  云端对话   OpenAI 兼容 /chat/completions，Bearer 密钥只存私有 SharedPreferences
 *  本机模型   127.0.0.1 的 ollama /api/chat（失败回退 /v1/chat/completions）
 *  智能选节点 读官方节点真值缓存，按在线 / 负载 / 地域给推荐与配置草稿，不自动执行
 *
 * 安全边界：密钥与 Base URL 不写日志、不进 argv、不进 APK；错误消息统一脱敏；
 * 云端只在用户主动点「提问」时发起，本地排障与选节点完全不联网。
 */

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public final class AiEngine {
    private AiEngine() {}

    public static final int MODE_LOCAL = 0, MODE_CLOUD = 1, MODE_OLLAMA = 2, MODE_NODE = 3;
    public static final String[] MODE_NAMES = {"本地排障", "云端对话", "本机模型", "智能选节点"};
    public static final String SP = "ai_store";

    public interface Callback { void onResult(String text); }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(SP, Context.MODE_PRIVATE);
    }
    public static String cfg(Context c, String k, String dft) {
        try { return sp(c).getString(k, dft); } catch (Throwable t) { return dft; }
    }
    public static void setCfg(Context c, String k, String v) {
        try { sp(c).edit().putString(k, v == null ? "" : v).commit(); } catch (Throwable ignored) {}
    }

    /** 统一入口：网络类在调用方后台线程执行，本地类同步返回。 */
    public static void ask(Context c, int mode, String prompt, Callback cb) {
        if (cb == null) return;
        String q = prompt == null ? "" : prompt.trim();
        try {
            switch (mode) {
                case MODE_CLOUD:  cb.onResult(cloud(c, q)); break;
                case MODE_OLLAMA: cb.onResult(ollama(c, q)); break;
                case MODE_NODE:   cb.onResult(recommend(c, q)); break;
                default:          cb.onResult(diagnose(c, q));
            }
        } catch (Throwable t) {
            cb.onResult("执行失败 · " + safe(t.getMessage()));
        }
    }

    // ------------------------------------------------------------------ ① 本地排障
    /** 只读日志尾部，不联网、不要密钥；给中文归因与可执行下一步。 */
    public static String diagnose(Context c, String q) {
        List<String> lines = tailLogs(c, 360);
        StringBuilder out = new StringBuilder();
        out.append("本地排障 · 不联网 · 依据最近 ").append(lines.size()).append(" 行日志\n\n");
        if (lines.isEmpty()) {
            out.append("本机还没有运行日志。先去「隧道」点一次启动或「功能」刷新数据，再回来看诊断。");
            return out.toString();
        }
        int[] hit = new int[RULES.length];
        String[] last = new String[RULES.length];
        for (String l : lines) {
            for (int i = 0; i < RULES.length; i++) {
                for (String k : RULES[i][0].split("\\|")) {
                    if (k.length() > 0 && l.contains(k)) {
                        hit[i]++; last[i] = clip(l, 150); break;
                    }
                }
            }
        }
        int found = 0;
        for (int i = 0; i < RULES.length; i++) {
            if (hit[i] == 0) continue;
            found++;
            out.append("● ").append(RULES[i][1]).append("（出现 ").append(hit[i]).append(" 次）\n");
            if (last[i] != null) out.append("  最近原文：").append(last[i]).append('\n');
            out.append("  建议：").append(RULES[i][2]).append("\n\n");
        }
        if (found == 0) {
            out.append("没有匹配到已知故障特征，近期日志以正常事件为主。\n");
            out.append("最近 3 条：\n");
            for (int i = Math.max(0, lines.size() - 3); i < lines.size(); i++)
                out.append("  ").append(clip(lines.get(i), 150)).append('\n');
        }
        if (q.length() > 0)
            out.append("\n你补充的问题：").append(clip(q, 200))
               .append("\n（本地排障是规则诊断，不会把日志发到任何服务器）");
        return out.toString().trim();
    }

    /** {关键词(用 | 分隔), 中文归因, 下一步} */
    private static final String[][] RULES = {
        {"凭据已失效|需要本人重新登录|401|token 无效|登录已过期", "登录态失效", "到「我的」重新登录对应引擎；CHM 用轻爪 OAuth 永久登录，恢复后静默续期"},
        {"节点连接失败|login to server failed|dial tcp|连接节点失败", "连不上节点", "换节点或换引擎；检查网络与节点是否维护，别反复点启动"},
        {"退出码|内核退出|启动失败|exited", "内核异常退出", "展开该隧道卡看内核日志最后原文，按中文归因修参数，再启动"},
        {"重连|reconnect|try to reconnect", "在自动重连", "属于前台服务守护行为；连续失败会转为「启动失败」并给出原因，不用手动反复拉起"},
        {"官方离线|未在线|官网可能延迟|online=false", "官方状态未确认", "官方在线状态有延迟，以本机内核日志与公网链路探活为准"},
        {"配置|config 失败|500|未返回配置内容|拉取失败", "官方配置没拉到", "核对访问密钥与隧道 ID、确认节点允许该类型，再点「刷新数据」"},
        {"端口|8080|address already in use|bind", "端口相关", "到「功能 → 内置网站」改端口或停止占用 8080 的服务；隧道本地地址要与端口一致"},
        {"未内置|缺少内核|上游未发布", "内核未内置", "到「设置 → 内核矩阵」核对 ABI；未内置的格子不假装有，等官方发布该 ABI"},
        {"公网链路|探活|Host|vhost|页面不存在", "公网链路探活", "确认官方配置里的域名与隧道绑定一致；探活连续 2 次一致才切状态"},
        {"被系统回收|自启动|电池|白名单|强制停止", "进程被系统回收", "到「设置 → 必要权限」一键引导通知、电池白名单与厂商自启动"},
    };

    private static List<String> tailLogs(Context c, int cap) {
        List<String> all = new ArrayList<>();
        try {
            File[] fs = c.getFilesDir().listFiles();
            if (fs == null) return all;
            List<File> logs = new ArrayList<>();
            for (File f : fs) {
                String n = f.getName();
                if (n.startsWith("runtime") && n.endsWith(".log")) logs.add(f);
            }
            Collections.sort(logs, new Comparator<File>() {
                @Override public int compare(File a, File b) {
                    return Long.compare(a.lastModified(), b.lastModified());
                }
            });
            for (File f : logs) {
                BufferedReader r = null;
                try {
                    r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
                    String s;
                    while ((s = r.readLine()) != null) if (s.trim().length() > 0) all.add(s);
                } catch (Throwable ignored) {
                } finally { try { if (r != null) r.close(); } catch (Throwable ignored) {} }
            }
        } catch (Throwable ignored) {}
        if (all.size() > cap) return new ArrayList<>(all.subList(all.size() - cap, all.size()));
        return all;
    }

    // ------------------------------------------------------------------ ② 云端对话
    private static String cloud(Context c, String q) throws Exception {
        String base = cfg(c, "cloud_base", "").trim();
        String key = cfg(c, "cloud_key", "").trim();
        String model = cfg(c, "cloud_model", "").trim();
        if (base.length() == 0 || key.length() == 0)
            return "还没配置云端连接。到「功能 → AI 助手 → 连接配置」填 Base URL、API Key 与模型名。\n密钥只存本机私有存储，不会写进日志或 APK。";
        if (model.length() == 0) model = "gpt-4o-mini";
        if (q.length() == 0) q = "用一句话说明你能帮我做什么。";
        String url = base.replaceAll("/+$", "");
        // v6.7.3：系统只允许回环地址走明文 HTTP，其余一律 TLS。
        // 用户填了 http:// 外部地址时在这里升成 https://，避免「Cleartext HTTP traffic not permitted」。
        boolean upgraded = false;
        if (url.toLowerCase().startsWith("http://")
                && !url.toLowerCase().startsWith("http://127.0.0.1")
                && !url.toLowerCase().startsWith("http://localhost")) {
            url = "https://" + url.substring("http://".length());
            upgraded = true;
        }
        if (!url.endsWith("/chat/completions")) url += "/chat/completions";
        String body = "{\"model\":" + js(model) + ",\"stream\":false,\"messages\":["
                + "{\"role\":\"system\",\"content\":" + js(SYSTEM_PROMPT) + "},"
                + "{\"role\":\"user\",\"content\":" + js(q) + "}]}";
        HttpURLConnection cn = null;
        try {
            cn = (HttpURLConnection) new URL(url).openConnection();
            cn.setRequestMethod("POST");
            cn.setConnectTimeout(15000); cn.setReadTimeout(60000);
            cn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            cn.setRequestProperty("Authorization", "Bearer " + key);
            cn.setRequestProperty("User-Agent", "UnifiedLauncher/6.7.3");
            cn.setDoOutput(true);
            OutputStream os = cn.getOutputStream();
            os.write(body.getBytes("UTF-8")); os.close();
            int code = cn.getResponseCode();
            String s = read(code >= 200 && code < 300 ? cn.getInputStream()
                    : cn.getErrorStream());
            if (code < 200 || code >= 300) return "云端返回 HTTP " + code + " · " + errMsg(s);
            JSONObject d = new JSONObject(s);
            org.json.JSONArray choices = d.optJSONArray("choices");
            String text = choices != null && choices.length() > 0
                    && choices.optJSONObject(0) != null
                    && choices.optJSONObject(0).optJSONObject("message") != null
                    ? choices.optJSONObject(0).optJSONObject("message").optString("content", "")
                    : "";
            String out = text.length() > 0 ? text.trim() : "云端返回了空内容 · " + clip(s, 200);
            return upgraded ? out + "\n（已自动把明文 http 地址改用 HTTPS；系统只允许 127.0.0.1 走明文）" : out;
        } catch (java.net.UnknownHostException e) {
            return "连不上云端地址（域名解析失败）" + (upgraded ? " · 已尝试 HTTPS：" + hostOf(url) : "")
                    + "\n到「AI 助手 → 连接配置」换成可用的 https Base URL。";
        } catch (javax.net.ssl.SSLException e) {
            return "HTTPS 握手失败" + (upgraded ? " · " + hostOf(url) + " 可能只提供明文 HTTP" : "")
                    + "\n本项目不允许外部明文 HTTP，请填支持 TLS 的 https 地址。";
        } finally { if (cn != null) cn.disconnect(); }
    }

    private static String hostOf(String url) {
        try { return new URL(url).getHost(); } catch (Throwable t) { return "该地址"; }
    }

    // ------------------------------------------------------------------ ③ 本机 ollama
    private static String ollama(Context c, String q) throws Exception {
        String port = cfg(c, "ollama_port", "11434").trim();
        if (port.length() == 0) port = "11434";
        String model = cfg(c, "ollama_model", "qwen2.5:0.5b").trim();
        if (model.length() == 0) model = "qwen2.5:0.5b";
        if (q.length() == 0) q = "用一句话说明你能帮我做什么。";
        String host = "http://127.0.0.1:" + port;
        String body = "{\"model\":" + js(model) + ",\"stream\":false,\"messages\":["
                + "{\"role\":\"system\",\"content\":" + js(SYSTEM_PROMPT) + "},"
                + "{\"role\":\"user\",\"content\":" + js(q) + "}]}";
        String r = post(host + "/api/chat", body, null);
        if (r.startsWith("__HTTP__")) {
            // 兼容 OpenAI 兼容端点：ollama 新版也提供 /v1/chat/completions
            String r2 = post(host + "/v1/chat/completions", body, null);
            if (r2.startsWith("__HTTP__"))
                return "本机模型没连上 · " + host + "\n/api/chat：" + r.replace("__HTTP__", "")
                        + "\n/v1/chat/completions：" + r2.replace("__HTTP__", "")
                        + "\n确认 ollama / llama-server 已在该端口运行，模型 " + model + " 已拉取。";
            r = r2;
        }
        JSONObject d = new JSONObject(r);
        org.json.JSONArray choices = d.optJSONArray("choices");
        String text = d.optJSONObject("message") != null
                ? d.optJSONObject("message").optString("content", "")
                : (choices != null && choices.length() > 0
                        && choices.optJSONObject(0) != null
                        && choices.optJSONObject(0).optJSONObject("message") != null
                        ? choices.optJSONObject(0).optJSONObject("message").optString("content", "")
                        : "");
        return text.length() > 0 ? text.trim() : "本机模型返回了空内容 · " + clip(r, 200);
    }

    // ------------------------------------------------------------------ ④ 智能选节点
    /** 只读官方节点真值缓存；草稿是文本，不落盘、不执行。 */
    public static String recommend(Context c, String q) {
        StringBuilder out = new StringBuilder("智能选节点 · 只读本机缓存 · 不自动改配置\n\n");
        JSONObject cache;
        try {
            cache = new JSONObject(c.getSharedPreferences("unified", Context.MODE_PRIVATE)
                    .getString("nodeinfo_cache", "{}"));
        } catch (Throwable t) { cache = new JSONObject(); }
        List<Node> ns = new ArrayList<>();
        java.util.Iterator<String> it = cache.keys();
        while (it.hasNext()) {
            String name = it.next();
            JSONObject o = cache.optJSONObject(name);
            if (o == null) continue;
            Node n = new Node();
            n.name = name;
            n.state = o.optString("state", "");
            n.load = num(o.optString("load", ""));
            n.area = o.optString("area", "");
            n.bw = num(o.optString("bwPct", ""));
            ns.add(n);
        }
        if (ns.isEmpty()) {
            out.append("本机还没有节点真值缓存。先去「节点」页刷新数据，再回来要推荐。\n\n");
        } else {
            Collections.sort(ns, new Comparator<Node>() {
                @Override public int compare(Node a, Node b) {
                    if (a.online() != b.online()) return a.online() ? -1 : 1;
                    return Float.compare(a.score(), b.score());
                }
            });
            int k = 1;
            for (Node n : ns) {
                if (k > 3) break;
                out.append(k).append(". ").append(n.name)
                   .append(" · ").append(n.online() ? "在线" : "状态待确认")
                   .append(" · 负载 ").append(n.load >= 0 ? (int) n.load + "%" : "未知");
                if (n.area.length() > 0) out.append(" · ").append(n.area);
                out.append("\n   理由：").append(n.reason()).append('\n');
                k++;
            }
            out.append('\n');
        }
        // v6.7.3：只认已收拢的引擎名，用户随手写一句话不再变成奇怪的草稿标题
        String eng = "SELF";
        String[] known = {"SELF", "CHM", "MEF", "SAK", "OFR", "CFD"};
        for (String k : known) if (k.equalsIgnoreCase(q.trim())) { eng = k; break; }
        out.append("配置草稿（").append(eng).append("，仅参考、不落盘、不执行）：\n");
        out.append(draft(eng));
        return out.toString().trim();
    }

    private static final class Node {
        String name = "", state = "", area = "";
        float load = -1, bw = -1;
        boolean online() {
            return !("离线".equals(state) || "offline".equalsIgnoreCase(state)
                    || state.contains("超时") || "0".equals(state));
        }
        float score() { return (load >= 0 ? load : 80f) + (bw >= 0 ? bw * 0.3f : 0f); }
        String reason() {
            if (!online()) return "状态未确认，排在后位，先去节点页刷新真值";
            if (load < 0) return "在线但暂无负载数据，按在线优先排位";
            return load < 35 ? "负载低、余量充足" : load < 70 ? "负载中等、可用" : "负载偏高，建议避开高峰";
        }
    }

    private static String draft(String eng) {
        if ("SAK".equals(eng)) return "frpc -f <访问密钥>:<隧道ID>\n配置由官方下发，App 已改为按 /tunnel/config 拉配置后用 -c 加载；同节点隧道才可一个进程覆盖。";
        if ("CHM".equals(eng) || "MEF".equals(eng))
            return "官方魔改 frpc：按隧道 ID / ProxyID 由 App 自动拼 argv，无需手写配置；先到「我的」确认登录态与令牌。";
        if ("CFD".equals(eng)) return "cloudflared tunnel --url http://127.0.0.1:8080\nQuick Tunnel 每次重启换地址，官方不保证 uptime。";
        if ("OFR".equals(eng)) return "OpenFrp 自发行 frpc -u <访问密钥> -p <隧道ID>\n专用内核仅 arm64，其余 ABI 在内核矩阵里如实标未内置。";
        return "serverAddr = \"你的服务端\"\nserverPort = 7000\nauth.token = \"你的令牌\"\n\n[[proxies]]\nname = \"web\"\ntype = \"http\"\nlocalIP = \"127.0.0.1\"\nlocalPort = 8080\ncustomDomains = [\"你的域名\"]";
    }

    // ------------------------------------------------------------------ 工具
    private static final String SYSTEM_PROMPT =
            "你是「统一隧道启动器」的内置助手，一个把 CHM/MEF/SAK 与多家自托管 frp 客户端收拢进安卓的 App。"
            + "回答要简短、具体、中文，优先给可执行下一步；涉及登录态、内核启动、节点负载、公网链路探活时按项目实际行为说明，不编造接口，不索要密钥。";

    private static String post(String url, String body, String auth) throws Exception {
        HttpURLConnection cn = null;
        try {
            cn = (HttpURLConnection) new URL(url).openConnection();
            cn.setRequestMethod("POST");
            cn.setConnectTimeout(8000); cn.setReadTimeout(60000);
            cn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            if (auth != null) cn.setRequestProperty("Authorization", auth);
            cn.setDoOutput(true);
            OutputStream os = cn.getOutputStream();
            os.write(body.getBytes("UTF-8")); os.close();
            int code = cn.getResponseCode();
            String s = read(code >= 200 && code < 300 ? cn.getInputStream() : cn.getErrorStream());
            if (code < 200 || code >= 300) return "__HTTP__HTTP " + code + " · " + errMsg(s);
            return s;
        } finally { if (cn != null) cn.disconnect(); }
    }

    private static String read(java.io.InputStream in) throws Exception {
        if (in == null) return "";
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder b = new StringBuilder();
        String s;
        while ((s = r.readLine()) != null) b.append(s).append('\n');
        r.close();
        return b.toString();
    }

    private static String errMsg(String s) {
        try {
            JSONObject d = new JSONObject(s);
            Object m = d.opt("msg"); if (m == null) m = d.opt("message");
            if (m == null) m = d.optJSONObject("error");
            if (m != null) return clip(String.valueOf(m), 200);
        } catch (Throwable ignored) {}
        return clip(s.replace('\n', ' '), 200);
    }

    /** JSON 字符串转义，避免用户输入破坏请求体。 */
    private static String js(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (ch < 0x20) b.append(String.format("\\u%04x", (int) ch));
                    else b.append(ch);
            }
        }
        return b.append('"').toString();
    }

    private static float num(String s) {
        try { return Float.parseFloat(s.replace("%", "").trim()); }
        catch (Throwable t) { return -1f; }
    }
    private static String clip(String s, int n) {
        if (s == null) return "";
        s = s.replace('\n', ' ').trim();
        return s.length() > n ? s.substring(0, n) + "…" : s;
    }
    private static String safe(String s) { return clip(s, 200); }
}

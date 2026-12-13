package net.lyu323.unified.mef;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 启动配置：官方 /auth/proxy/config 与 /auth/proxy/config/multiple。
 *
 * 官方返回 {code,data:{config,type:"TOML"}}，当前仅支持 TOML。
 * 取回后按内核能力分流：
 *  - 官方原版 frp 0.61.x 内核：直接吃 TOML，不转换
 *  - ChmlFrp-0.51.2 魔改内核（只认 INI）：按真实字段名转 INI
 * 转换不编造字段；缺 serverAddr / serverPort 等必需项时直接给出明确原因。
 */
public final class MefConfig {
    private MefConfig() {}

    private static final String[] FORMATS = {"toml", "ini"};

    /** 返回官方原始配置文本；不做转换，由 forKernel 决定格式。 */
    public static String fetch(Context c, String token, int proxyId) throws Exception {
        Throwable last = null, first = null;
        for (String fmt : FORMATS) {
            try {
                String body = MefApi.proxyConfig(token, proxyId, fmt);
                String text = extract(body);
                if (text.length() >= 10) return text;
                last = new IllegalStateException("官方未返回 " + fmt + " 配置内容");
            } catch (Throwable e) {
                if (first == null) first = e;
                last = e;
            }
        }
        throw new IllegalStateException("官方未返回启动配置（#" + proxyId + "）"
                + (first != null && first.getMessage() != null ? " · " + first.getMessage()
                        : last != null && last.getMessage() != null ? " · " + last.getMessage() : ""));
    }

    public static String fetchMulti(Context c, String token, int[] ids) throws Exception {
        Throwable last = null, first = null;
        for (String fmt : FORMATS) {
            try {
                String body = MefApi.proxyConfigMulti(token, ids, fmt);
                String text = extract(body);
                if (text.length() >= 10) return text;
                last = new IllegalStateException("官方未返回 " + fmt + " 多隧道配置");
            } catch (Throwable e) {
                if (first == null) first = e;
                last = e;
            }
        }
        throw new IllegalStateException("官方未返回多隧道配置"
                + (first != null && first.getMessage() != null ? " · " + first.getMessage()
                        : last != null && last.getMessage() != null ? " · " + last.getMessage() : ""));
    }

    /** data 可能是字符串，也可能是 {config,type} 对象；兼容裸 INI/TOML 文本。 */
    public static String extract(String body) {
        if (body == null) return "";
        try {
            JSONObject o = new JSONObject(body);
            int code = o.optInt("code", 200);
            if (code != 200 && code != 0) return "";
            Object d = o.opt("data");
            if (d instanceof String) return (String) d;
            if (d instanceof JSONObject) {
                JSONObject j = (JSONObject) d;
                String[] keys = {"config", "ini", "text", "content", "data"};
                for (String k : keys) {
                    String s = j.optString(k, "");
                    if (s.length() > 10) return s;
                }
            }
            for (String k : new String[]{"config", "ini", "text", "content"}) {
                Object v = o.opt(k);
                if (v instanceof String && ((String) v).length() > 10) return (String) v;
            }
        } catch (Throwable ignored) {}
        String s = body.trim();
        if (s.contains("[common]") || s.contains("serverAddr") || s.contains("server_addr")
                || s.contains("[[proxies]]") || s.contains("auth.token")
                || (s.startsWith("[") && s.contains("="))) return body;
        return "";
    }

    public static boolean looksToml(String text) {
        return text.contains("[[proxies]]") || text.contains("serverAddr")
                || text.contains("auth.token") || text.contains("[transport")
                || (text.contains("localIP") && !text.contains("[common]"));
    }

    /** 按当前内核把官方配置变成能直接 -c 加载的文本。 */
    public static String forKernel(Context c, String raw) throws Exception {
        return forKernel(c, raw, new java.util.HashMap<String, String>());
    }
    /**
     * hints：隧道名 → 官方 /auth/proxy/list 里的 localPort。
     * 官方 App 改过配置后，配置接口偶尔返回带引号/数组/空的 localPort，
     * frpc 会报 "failed to parse proxy X, err: error local_port"。这里先按官方列表校正，
     * 实在取不到就给出能直接照做的中文原因，不把脏配置喂给内核。
     */
    public static String forKernel(Context c, String raw, java.util.Map<String, String> hints) throws Exception {
        if (!looksToml(raw)) {
            String ini = normalizeIni(raw, hints);
            String err = validate(ini, false);
            if (err.length() > 0) throw new IllegalStateException("配置不完整：" + err);
            return ini;
        }
        String toml = normalizeToml(raw, hints);
        if (MefKernel.tomlCapable(c)) {
            String err = validate(toml, true);
            if (err.length() > 0) throw new IllegalStateException("配置不完整：" + err);
            return toml;
        }
        String ini = normalizeIni(tomlToIni(toml), hints);
        String err = validate(ini, false);
        if (err.length() > 0) throw new IllegalStateException("配置转换后不完整：" + err);
        return ini;
    }

    /** 校验配置里连节点必需的字段，返回空串表示通过。 */
    public static String validate(String text, boolean toml) {
        String addr = field(text, toml ? "serverAddr" : "server_addr");
        String port = field(text, toml ? "serverPort" : "server_port");
        String token = field(text, toml ? "auth.token" : "token");
        if (addr.length() == 0) return "缺少节点地址 " + (toml ? "serverAddr" : "server_addr");
        if (port.length() == 0) return "缺少节点端口 " + (toml ? "serverPort" : "server_port");
        if (token.length() == 0) return "缺少启动密钥 " + (toml ? "auth.token" : "token");
        String pk = toml ? "localPort" : "local_port";
        String nk = toml ? "name" : "name";
        java.util.ArrayList<String> bad = new java.util.ArrayList<String>();
        String cur = "";
        boolean has = false;
        for (String raw : text.split("\r?\n")) {
            String line = raw.trim();
            if (line.equals("[[proxies]]")) {
                if (cur.length() > 0 && !has && !"common".equals(cur)) bad.add(cur);
                cur = ""; has = false; continue;
            }
            if (line.startsWith("[") && line.endsWith("]") && !line.startsWith("[[")) {
                if (cur.length() > 0 && !has && !"common".equals(cur)) bad.add(cur);
                cur = line.substring(1, line.length() - 1).trim(); has = false;
                if ("common".equalsIgnoreCase(cur)) cur = "common";
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq).trim();
            if (k.equals(nk) && toml) { cur = unquote(line.substring(eq + 1).trim()); continue; }
            if (k.equals(pk)) has = validPort(unquote(line.substring(eq + 1).trim()));
        }
        if (cur.length() > 0 && !has && !"common".equals(cur)) bad.add(cur);
        if (!bad.isEmpty()) {
            StringBuilder b = new StringBuilder("隧道 ");
            for (int i = 0; i < bad.size() && i < 3; i++) {
                if (i > 0) b.append("、");
                b.append(bad.get(i).length() > 0 ? bad.get(i) : "未命名");
            }
            b.append(" 缺少有效的本地端口 ").append(pk)
             .append("（请到 ME Frp 面板或本 App 的「编辑隧道配置」里修正）");
            return b.toString();
        }
        return "";
    }

    /** 取单行标量字段值（支持 = 两边空格）。 */
    public static String field(String text, String key) {
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.startsWith("#") || line.startsWith("[") || line.startsWith("//")) continue;
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            if (!line.substring(0, eq).trim().equals(key)) continue;
            String v = line.substring(eq + 1).trim();
            int hash = v.indexOf(" #");
            if (hash > 0) v = v.substring(0, hash).trim();
            if (v.length() >= 2 && ((v.startsWith("\"") && v.endsWith("\""))
                    || (v.startsWith("'") && v.endsWith("'"))))
                v = v.substring(1, v.length() - 1);
            return v;
        }
        return "";
    }

    /** 给详细日志用：不含密钥原文，只给能定位问题的上下文。 */
    public static String describe(Context c, String raw, String finalText) {
        boolean toml = looksToml(finalText);
        StringBuilder b = new StringBuilder();
        b.append("官方返回 ").append(looksToml(raw) ? "TOML" : "INI")
                .append(" · ").append(raw.length()).append(" 字符")
                .append(" · 交给内核 ").append(toml ? "TOML" : "INI")
                .append(" · ").append(finalText.length()).append(" 字符");
        b.append("\n内核：").append(MefKernel.modeNote());
        String addr = field(finalText, toml ? "serverAddr" : "server_addr");
        String port = field(finalText, toml ? "serverPort" : "server_port");
        String tok = field(finalText, toml ? "auth.token" : "token");
        b.append("\n节点：").append(addr.length() > 0 ? addr : "未给出")
                .append(":").append(port.length() > 0 ? port : "未给出")
                .append(" · 启动密钥 ").append(tok.length() > 0 ? "已给出(" + tok.length() + "位,已隐藏)" : "缺失");
        b.append("\n隧道段：").append(sectionNames(finalText));
        String err = validate(finalText, toml);
        if (err.length() > 0) b.append("\n校验：").append(err);
        return b.toString();
    }

    private static String sectionNames(String text) {
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.equals("[[proxies]]")) {
                String nm = "";
                // 名字在紧随其后的行里，下面统一扫 name 字段
                continue;
            }
            if (line.startsWith("[") && line.endsWith("]") && !line.startsWith("[[")) {
                String nm = line.substring(1, line.length() - 1).trim();
                if ("common".equalsIgnoreCase(nm)) continue;
                if (b.length() > 0) b.append(", ");
                b.append(nm); if (++n >= 8) { b.append("…"); break; }
            }
        }
        if (text.contains("[[proxies]]")) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^\\s*name\\s*=\\s*\"?([^\"\\s]+)\"?")
                    .matcher(text);
            while (m.find()) {
                if (b.length() > 0) b.append(", ");
                b.append(m.group(1)); if (++n >= 8) { b.append("…"); break; }
            }
        }
        return n == 0 ? "未识别" : b.toString();
    }

    private static String unquote(String v) {
        String q = v.trim();
        int hash = q.indexOf(" #");
        if (hash > 0) q = q.substring(0, hash).trim();
        if (q.length() >= 2 && ((q.startsWith("\"") && q.endsWith("\""))
                || (q.startsWith("'") && q.endsWith("'"))))
            q = q.substring(1, q.length() - 1).trim();
        return q;
    }
    private static boolean validPort(String v) {
        try {
            int n = Integer.parseInt(v.trim());
            return n >= 1 && n <= 65535;
        } catch (Throwable t) { return false; }
    }
    /** 端口值可能是 "8089" / 8089 / [8089] / "8089,80"；统一成纯整数，失败用官方列表 hint。 */
    private static String fixPort(String v, String hint) {
        String q = unquote(v).replace("[", "").replace("]", "").trim();
        if (q.contains(",")) q = q.split(",")[0].trim();
        if (validPort(q)) return String.valueOf(Integer.parseInt(q.trim()));
        if (validPort(hint == null ? "" : hint)) return String.valueOf(Integer.parseInt(hint.trim()));
        return "";
    }
    /** "["a.com"]" / '["a.com","b.com"]' / a.com → TOML/INI 都能吃的规范形式。 */
    private static String fixDomains(String v) {
        String q = unquote(v).replace("\\\"", "\"").replace("\\'", "'");
        if (!q.startsWith("[") || !q.endsWith("]")) return q.length() > 0 ? q.replace("\\", "") : "";
        String inner = q.substring(1, q.length() - 1).trim();
        if (inner.length() == 0) return "";
        StringBuilder b = new StringBuilder();
        for (String p : inner.split(",")) {
            String x = unquote(p).replace("\\", "");
            if (x.length() == 0) continue;
            if (b.length() > 0) b.append(',');
            b.append(x);
        }
        return b.length() == 0 ? "" : b.toString();
    }
    private static String joinLines(java.util.List<String> ls) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < ls.size(); i++) {
            if (i > 0) b.append('\n');
            b.append(ls.get(i));
        }
        return b.toString();
    }
    /** 段结束前补一个从官方列表拿到的本地端口。 */
    private static void ensureTomlPort(java.util.List<String> out, int start,
                                       String name, boolean has, java.util.Map<String, String> hints) {
        if (start >= 0 && !has) {
            String hint = hints.get(name);
            if (validPort(hint == null ? "" : hint))
                out.add(start, "localPort = " + Integer.parseInt(hint.trim()));
        }
    }

    /** TOML 规范化：数字字段去引号/数组、域名数组拆解、proxy 段补端口。 */
    public static String normalizeToml(String text, java.util.Map<String, String> hints) throws Exception {
        String[] ls = text.split("\r?\n", -1);
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        int start = -1;
        String name = "";
        boolean hasPort = false;
        for (String raw : ls) {
            String trim = raw.trim();
            if (trim.equals("[[proxies]]")) {
                ensureTomlPort(out, start, name, hasPort, hints);
                out.add(raw); start = out.size(); name = ""; hasPort = false;
                continue;
            }
            if (trim.startsWith("[") && trim.endsWith("]") && !trim.startsWith("[[")) {
                ensureTomlPort(out, start, name, hasPort, hints);
                start = -1; name = ""; hasPort = false;
                out.add(raw); continue;
            }
            int eq = trim.indexOf('=');
            if (eq > 0) {
                String k = trim.substring(0, eq).trim();
                String v = trim.substring(eq + 1).trim();
                if ("name".equals(k)) name = unquote(v);
                if ("localPort".equals(k) || "local_port".equals(k) || "serverPort".equals(k)
                        || "server_port".equals(k)) {
                    String fixed = fixPort(v, hints.get(name));
                    if (fixed.length() == 0)
                        throw new IllegalStateException("隧道 " + (name.length() > 0 ? name : "未命名")
                                + " 的 " + k + " 无效（官方返回 " + unquote(v)
                                + "，官方隧道列表也未提供有效本地端口）。请到 ME Frp 面板或本 App「编辑隧道配置」修正本地端口后再启动。");
                    out.add(k + " = " + fixed);
                    if (k.startsWith("local")) hasPort = true;
                    continue;
                }
                if ("remotePort".equals(k) || "remote_port".equals(k)) {
                    String fixed = fixPort(v, "");
                    if (fixed.length() > 0) out.add(k + " = " + fixed);
                    continue;   // 0 / 非法值直接丢弃，HTTP 隧道本来就不需要
                }
                if ("customDomains".equals(k) || "custom_domains".equals(k)) {
                    String d = fixDomains(v);
                    if (d.length() > 0) {
                        StringBuilder arr = new StringBuilder("[");
                        for (String one : d.split(",")) {
                            if (arr.length() > 1) arr.append(", ");
                            arr.append('"').append(one.replace("\"", "").replace("\\", "")).append('"');
                        }
                        out.add(k + " = " + arr.append(']'));
                    }
                    continue;
                }
            }
            out.add(raw);
        }
        ensureTomlPort(out, start, name, hasPort, hints);
        return joinLines(out);
    }

    /** INI 规范化：每段必须有合法 local_port，域名数组拆成逗号列表。 */
    public static String normalizeIni(String text, java.util.Map<String, String> hints) throws Exception {
        String[] ls = text.split("\r?\n", -1);
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        String section = "";
        boolean hasPort = false;
        for (String raw : ls) {
            String trim = raw.trim();
            if (trim.startsWith("[") && trim.endsWith("]") && !trim.startsWith("[[")) {
                if (section.length() > 0 && !"common".equalsIgnoreCase(section) && !hasPort) {
                    String hint = hints.get(section);
                    if (!validPort(hint == null ? "" : hint))
                        throw new IllegalStateException("隧道 " + section
                                + " 缺少有效的 local_port（官方隧道列表也未提供）。请到 ME Frp 面板或本 App「编辑隧道配置」修正本地端口后再启动。");
                    out.add("local_port = " + Integer.parseInt(hint.trim()));
                }
                section = trim.substring(1, trim.length() - 1).trim();
                hasPort = false;
                out.add(raw); continue;
            }
            int eq = trim.indexOf('=');
            if (eq > 0) {
                String k = trim.substring(0, eq).trim();
                String v = trim.substring(eq + 1).trim();
                if ("local_port".equals(k)) {
                    String fixed = fixPort(v, hints.get(section));
                    if (fixed.length() == 0)
                        throw new IllegalStateException("隧道 " + section
                                + " 的 local_port 无效（官方返回 " + unquote(v)
                                + "）。请到 ME Frp 面板或本 App「编辑隧道配置」修正本地端口后再启动。");
                    out.add("local_port = " + fixed); hasPort = true; continue;
                }
                if ("custom_domains".equals(k) || "subdomain".equals(k)) {
                    String d = fixDomains(v);
                    if (d.length() > 0) out.add(k + " = " + d);
                    continue;
                }
            }
            out.add(raw);
        }
        if (section.length() > 0 && !"common".equalsIgnoreCase(section) && !hasPort) {
            String hint = hints.get(section);
            if (!validPort(hint == null ? "" : hint))
                throw new IllegalStateException("隧道 " + section
                        + " 缺少有效的 local_port。请到 ME Frp 面板或本 App「编辑隧道配置」修正本地端口后再启动。");
            out.add("local_port = " + Integer.parseInt(hint.trim()));
        }
        return joinLines(out);
    }

    private static String tomlToIni(String toml) {
        LinkedHashMap<String, LinkedHashMap<String, String>> sections =
                new LinkedHashMap<String, LinkedHashMap<String, String>>();
        LinkedHashMap<String, String> common = new LinkedHashMap<String, String>();
        sections.put("common", common);
        LinkedHashMap<String, String> cur = common;
        String prefix = "";
        for (String rawLine : toml.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.length() == 0 || line.startsWith("#")) continue;
            if (line.equals("[[proxies]]")) {
                cur = new LinkedHashMap<String, String>();
                sections.put("__proxy_" + sections.size(), cur);
                prefix = "";
                continue;
            }
            if (line.startsWith("[") && line.endsWith("]") && !line.startsWith("[[[")) {
                String n = line.substring(1, line.length() - 1).trim();
                if ("common".equalsIgnoreCase(n)) { cur = common; prefix = ""; continue; }
                if (n.startsWith("proxies.")) {
                    prefix = camelToSnake(n.substring(8).replace('.', '_')) + "_";
                    continue;
                }
                cur = common;
                prefix = "auth".equalsIgnoreCase(n) || "transport".equalsIgnoreCase(n)
                        || "transport.tls".equalsIgnoreCase(n)
                        ? camelToSnake(n.replace('.', '_')) + "_" : "";
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq).trim();
            String v = line.substring(eq + 1).trim();
            int hash = v.indexOf(" #");
            if (hash > 0) v = v.substring(0, hash).trim();
            if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\""))
                v = v.substring(1, v.length() - 1);
            else if (v.length() >= 2 && v.startsWith("'") && v.endsWith("'"))
                v = v.substring(1, v.length() - 1);
            v = iniValue(v);
            if (v.length() == 0) continue;
            String key = iniKey(prefix + k);
            if (key.length() == 0) continue;
            if (!cur.containsKey(key)) cur.put(key, v);
        }
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, LinkedHashMap<String, String>> e : sections.entrySet()) {
            String name = e.getKey();
            LinkedHashMap<String, String> kv = e.getValue();
            if (name.startsWith("__proxy_")) {
                String n = kv.containsKey("name") ? kv.get("name") : ("proxy" + name.substring(8));
                name = n;
            }
            if (kv.isEmpty()) continue;
            out.append('[').append(name).append("]\n");
            for (Map.Entry<String, String> x : kv.entrySet()) {
                if ("name".equals(x.getKey()) && !"common".equals(name)) continue;
                out.append(x.getKey()).append(" = ").append(x.getValue()).append('\n');
            }
            out.append('\n');
        }
        return out.toString();
    }

    private static String iniValue(String v) {
        String q = v.trim();
        if (!q.startsWith("[") || !q.endsWith("]")) return q;
        String inner = q.substring(1, q.length() - 1).trim();
        if (inner.length() == 0) return "";
        StringBuilder b = new StringBuilder();
        for (String p : inner.split(",")) {
            String x = p.trim();
            if (x.length() >= 2 && ((x.startsWith("\"") && x.endsWith("\""))
                    || (x.startsWith("'") && x.endsWith("'"))))
                x = x.substring(1, x.length() - 1);
            if (x.length() == 0) continue;
            if (b.length() > 0) b.append(',');
            b.append(x);
        }
        return b.toString();
    }

    private static String iniKey(String raw) {
        String k = raw.replace('.', '_');
        if ("auth_token".equals(k)) return "token";
        if ("auth_method".equals(k) || "auth_additionalScopes".equals(k)) return "";
        if ("transport_protocol".equals(k)) return "protocol";
        if ("transport_tls_enable".equals(k)) return "tls_enable";
        if ("sub_domain".equals(k)) return "subdomain";
        if ("name".equals(k)) return "name";
        if ("type".equals(k)) return "type";
        if (k.startsWith("metadatas_") || k.startsWith("load_balancer_")
                || k.startsWith("health_check_") || k.startsWith("transport_heartbeat")
                || k.startsWith("transport_max_pool") || k.startsWith("transport_tcp_mux")
                || k.startsWith("web_server_") || k.startsWith("log_")) return "";
        return camelToSnake(k);
    }

    private static String camelToSnake(String k) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < k.length(); i++) {
            char c = k.charAt(i);
            if (Character.isUpperCase(c)) {
                boolean prevLower = i > 0 && Character.isLowerCase(k.charAt(i - 1));
                boolean nextLower = i + 1 < k.length() && Character.isLowerCase(k.charAt(i + 1));
                if (b.length() > 0 && b.charAt(b.length() - 1) != '_'
                        && (prevLower || nextLower)) b.append('_');
                b.append(Character.toLowerCase(c));
            } else b.append(c);
        }
        return b.toString();
    }

    public static String write(Context c, String key, String text) throws Exception {
        File dir = new File(c.getFilesDir(), "mef");
        if (!dir.isDirectory()) dir.mkdirs();
        File f = new File(dir, "mef_" + key + ".conf");
        FileOutputStream os = new FileOutputStream(f);
        os.write(text.getBytes("UTF-8"));
        os.close();
        return f.getAbsolutePath();
    }
    public static List<String> clearExcept(Context c, List<String> keep) {
        List<String> removed = new ArrayList<String>();
        File dir = new File(c.getFilesDir(), "mef");
        File[] fs = dir.listFiles();
        if (fs == null) return removed;
        for (File f : fs) {
            if (f.getName().startsWith("mef_") && f.getName().endsWith(".conf")
                    && !keep.contains(f.getAbsolutePath())) {
                if (f.delete()) removed.add(f.getName());
            }
        }
        return removed;
    }
    /** 配置里的 [段名] 或 TOML 的 name 就是内核真正加载的隧道集合，用于状态判定。 */
    public static java.util.HashSet<String> loadedNames(Context c, String path) {
        java.util.HashSet<String> out = new java.util.HashSet<String>();
        try {
            java.io.FileInputStream in = new java.io.FileInputStream(path);
            ByteArrayOutputStreamWrap w = new ByteArrayOutputStreamWrap();
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) > 0) w.write(b, 0, n);
            in.close();
            String text = w.text();
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(?m)^\\s*\\[([^\\]]+)\\]").matcher(text);
            while (m.find()) {
                String s = m.group(1).trim();
                if (s.length() > 0 && !"common".equalsIgnoreCase(s)
                        && !s.toLowerCase().startsWith("plugin")) out.add(s);
            }
            if (text.contains("[[proxies]]")) {
                m = java.util.regex.Pattern.compile("(?m)^\\s*name\\s*=\\s*\"?([^\"\\s]+)\"?").matcher(text);
                while (m.find()) out.add(m.group(1));
            }
        } catch (Throwable ignored) {}
        return out;
    }
    private static final class ByteArrayOutputStreamWrap extends java.io.ByteArrayOutputStream {
        String text() throws Exception { return new String(toByteArray(), "UTF-8"); }
    }
}

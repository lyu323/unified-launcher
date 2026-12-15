package net.lyu323.unified.engine;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * v6.6.0 OpenFrp OPENAPI 接入。
 * 依据官方文档 https://github.com/ZGIT-Network/OPENFRP-APIDOC ：
 * - 基址 https://api.openfrp.net ，请求须带应用程序 UA
 * - 会话类接口用 Authorization 头（第三方客户端安全登录，最长 30 天，响应可能返回新值需保存）
 * - /api?action=getallproxies&user=<用户密钥> 为 TUI 用的简易列表接口，按节点分组
 * - 官方启动参数 frpc -u <用户密钥> -p <隧道ID,隧道ID>
 */
public final class OpenFrpApi {
    private OpenFrpApi() {}

    public static final String BASE = "https://api.openfrp.net";
    public static final String UA = "UnifiedLauncher/6.7.3 community-client contact@lyu323.local";
    /** 官方 OPENAPI 使用条款要求在项目明显位置标注。 */
    public static final String ATTRIBUTION =
            "此项目由社区开发，OpenFrp 官方不负责除节点问题以外的技术支持 · 使用 OpenFrp OPENAPI";
    private static final int TIMEOUT = 15000;

    public static String getUserInfo(String auth) throws Exception { return call("/frp/api/getUserInfo", "POST", auth, null); }
    public static String getUserProxies(String auth) throws Exception { return call("/frp/api/getUserProxies", "POST", auth, null); }
    public static String getNodeList(String auth) throws Exception { return call("/frp/api/getNodeList", "GET", auth, null); }
    public static String getAllProxies(String token) throws Exception {
        return call("/api?action=getallproxies&user=" + java.net.URLEncoder.encode(token, "UTF-8"), "GET", "", null);
    }

    public static String call(String path, String method, String auth, String body) throws Exception {
        String url = path.startsWith("http") ? path : BASE + (path.startsWith("/") ? path : "/" + path);
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(TIMEOUT); c.setReadTimeout(TIMEOUT);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "application/json");
            if (auth != null && auth.length() > 0) c.setRequestProperty("Authorization", auth);
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                java.io.OutputStream os = c.getOutputStream();
                os.write(body.getBytes("UTF-8")); os.close();
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = readAll(in);
            if (text.length() > 0 && text.charAt(0) == '<')
                throw new IllegalStateException("被 CDN / WAF 拦截（HTTP " + code + "）");
            JSONObject o = null;
            try { o = new JSONObject(text); } catch (Throwable ignored) {}
            if (o != null && o.has("flag") && !o.optBoolean("flag", true))
                throw new IllegalStateException(o.optString("msg", "官方拒绝请求"));
            if (code >= 400)
                throw new IllegalStateException("官方返回 HTTP " + code
                        + (o != null && o.optString("msg", "").length() > 0 ? "：" + o.optString("msg") : ""));
            return text;
        } finally { if (c != null) try { c.disconnect(); } catch (Throwable ignored) {} }
    }

    /** /frp/api/getUserProxies：字段按官方文档，返回 [id,name,type,node,local,remote,online]。 */
    public static ArrayList<String[]> proxyRows(String body) {
        ArrayList<String[]> out = new ArrayList<String[]>();
        if (body == null || body.length() == 0) return out;
        try {
            JSONObject o = new JSONObject(body);
            JSONArray a = o.optJSONArray("data");
            if (a == null) {
                JSONObject d = o.optJSONObject("data");
                if (d != null) a = d.optJSONArray("list");
            }
            if (a == null) return out;
            for (int i = 0; i < a.length(); i++) {
                JSONObject p = a.optJSONObject(i);
                if (p == null) continue;
                String remote = first(p, "connectAddress", "domain");
                if (remote.length() == 0) {
                    int rp = p.optInt("remotePort", 0);
                    if (rp > 0) remote = first(p, "friendlyNode") + ":" + rp;
                }
                String local = first(p, "localIp") + ":" + p.optInt("localPort", 0);
                out.add(new String[]{
                    String.valueOf(p.optInt("id", 0)), first(p, "proxyName", "name"),
                    first(p, "proxyType", "type"), first(p, "friendlyNode"),
                    local, remote, p.optBoolean("online", false) ? "在线" : "离线",
                    String.valueOf(p.optInt("nid", 0))
                });
            }
        } catch (Throwable ignored) {}
        return out;
    }

    /** /api?action=getallproxies：按节点分组的简易列表，字段少但无需会话。 */
    public static ArrayList<String[]> simpleRows(String body) {
        ArrayList<String[]> out = new ArrayList<String[]>();
        if (body == null || body.length() == 0) return out;
        try {
            JSONArray a = new JSONObject(body).optJSONArray("data");
            if (a == null) return out;
            for (int i = 0; i < a.length(); i++) {
                JSONObject g = a.optJSONObject(i);
                if (g == null) continue;
                String node = g.optString("node", "");
                JSONArray ps = g.optJSONArray("proxies");
                if (ps == null) continue;
                for (int j = 0; j < ps.length(); j++) {
                    JSONObject p = ps.optJSONObject(j);
                    if (p == null) continue;
                    out.add(new String[]{
                        String.valueOf(p.optInt("id", 0)), p.optString("name", ""),
                        p.optString("type", ""), node, p.optString("local", ""),
                        p.optString("remote", ""), "未知", ""
                    });
                }
            }
        } catch (Throwable ignored) {}
        return out;
    }

    /** /frp/api/getNodeList：宽容解析节点 id / 名称 / 状态。 */
    public static ArrayList<String[]> nodeRows(String body) {
        ArrayList<String[]> out = new ArrayList<String[]>();
        if (body == null || body.length() == 0) return out;
        try {
            JSONObject o = new JSONObject(body);
            JSONArray a = o.optJSONArray("data");
            if (a == null) {
                JSONObject d = o.optJSONObject("data");
                if (d != null) a = d.optJSONArray("list");
            }
            if (a == null) return out;
            for (int i = 0; i < a.length(); i++) {
                JSONObject n = a.optJSONObject(i);
                if (n == null) continue;
                out.add(new String[]{
                    String.valueOf(n.optInt("id", n.optInt("nid", 0))),
                    first(n, "name", "friendlyNode", "nodeName"),
                    n.optBoolean("status", true) ? "在线" : "离线",
                    first(n, "hostname", "host", "ip")
                });
            }
        } catch (Throwable ignored) {}
        return out;
    }

    /** /frp/api/getUserInfo：中文标签 → 值，用于用户中心字段网格。 */
    public static String userFields(String body) {
        try {
            JSONObject o = new JSONObject(body);
            JSONObject d = o.optJSONObject("data") != null ? o.optJSONObject("data") : o;
            JSONObject out = new JSONObject();
            String[][] map = {
                {"username", "用户名"}, {"nickname", "昵称"}, {"id", "用户 ID"}, {"uid", "用户 ID"},
                {"email", "邮箱"}, {"group", "用户组"}, {"groupName", "用户组"},
                {"traffic", "剩余流量"}, {"bandwidth", "带宽"}, {"level", "等级"},
                {"realname", "实名认证"}, {"regTime", "注册时间"}, {"expire", "会员到期"}
            };
            for (int i = 0; i < map.length; i++) {
                Object v = d.opt(map[i][0]);
                if (v == null || JSONObject.NULL.equals(v)) continue;
                String s = String.valueOf(v);
                if (s.length() == 0 || "null".equals(s)) continue;
                if (out.has(map[i][1])) continue;
                out.put(map[i][1], "true".equals(s) ? "是" : s);
            }
            return out.toString();
        } catch (Throwable ignored) { return ""; }
    }

    private static String first(JSONObject o, String... keys) {
        for (int i = 0; i < keys.length; i++) {
            String v = o.optString(keys[i], "");
            if (v.length() > 0 && !"null".equals(v)) return v;
        }
        return "";
    }
    private static String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[8192]; int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        try { in.close(); } catch (Throwable ignored) {}
        return new String(o.toByteArray(), "UTF-8");
    }
}

package net.lyu323.unified.mef;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * ME Frp 官方开放 API 的 HTTP 层。
 *
 * 基址 https://api.mefrp.com/api ，统一 {code,data,message}，
 * 鉴权 Header Authorization: Bearer &lt;账户访问密钥&gt;。
 *
 * 官方文档要求：每个请求都要带合适的 User-Agent（格式「客户端名称/版本 联系信息」），
 * 不能以 MEFrp-Client 开头；直接用 curl 默认 UA 会被 CDN/WAF 拦。
 * 响应首字符是 '&lt;' 时说明被 WAF/HTML 拦下，不能直接当 JSON 解析。
 */
public final class MefNet {
    private MefNet() {}

    public static final String BASE = "https://api.mefrp.com/api";
    public static final String UA = "UnifiedLauncher/6.5.11 contact@lyu323.local";
    private static final int TIMEOUT = 15000;

    public static String get(String path, String token) throws Exception {
        return request("GET", path, token, null);
    }

    public static String post(String path, String token, String json) throws Exception {
        return request("POST", path, token, json);
    }

    public static String request(String method, String path, String token, String json) throws Exception {
        String url = path.startsWith("http") ? path : BASE + (path.startsWith("/") ? path : "/" + path);
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(TIMEOUT);
            c.setReadTimeout(TIMEOUT);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "application/json");
            if (token != null && token.length() > 0)
                c.setRequestProperty("Authorization", "Bearer " + token);
            if (json != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                OutputStream os = c.getOutputStream();
                os.write(json.getBytes("UTF-8"));
                os.close();
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String body = readAll(in);
            if (body.length() > 0 && body.charAt(0) == '<')
                throw new IllegalStateException("被 CDN / WAF 拦截（HTTP " + code
                        + "），请检查 User-Agent 与网络环境");
            if (code >= 400) {
                String hint;
                if (code == 401) hint = "访问密钥无效或已失效，请到 ME Frp 面板重新生成";
                else {
                    String m = jsonMessage(body);
                    hint = m.length() > 0 ? m : clip(body);
                }
                throw new IllegalStateException("HTTP " + code + " · " + hint);
            }
            org.json.JSONObject o = null;
            try { o = new org.json.JSONObject(body); } catch (Throwable ignored) {}
            if (o != null) {
                int biz = o.optInt("code", 200);
                String msg = o.optString("message", "");
                // 官方 Response{code,data,message}：有 data 就按真实数据继续，
                // 只有 code 异常且没有数据时才判失败，避免误伤成功的非 200 码。
                boolean hasData = o.opt("data") != null && !"null".equals(String.valueOf(o.opt("data")));
                if (biz != 200 && biz != 0 && !hasData)
                    throw new IllegalStateException("官方返回 " + biz
                            + (msg.length() > 0 ? " · " + msg : "") + " · " + clip(body));
            }
            return body;
        } finally {
            if (c != null) try { c.disconnect(); } catch (Throwable ignored) {}
        }
    }

    /** 官方 {code,data,message} 里的中文原因，比整包 JSON 更适合直接给人看。 */
    private static String jsonMessage(String body) {
        if (body == null || body.length() == 0) return "";
        try {
            String m = new org.json.JSONObject(body).optString("message", "").trim();
            return m.length() > 160 ? m.substring(0, 160) + "…" : m;
        } catch (Throwable ignored) { return ""; }
    }

    private static String clip(String s) {
        if (s == null) return "";
        String q = s.replace('\n', ' ').replace('\r', ' ').trim();
        return q.length() > 180 ? q.substring(0, 180) + "…" : q;
    }

    private static String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        try { in.close(); } catch (Throwable ignored) {}
        return new String(o.toByteArray(), "UTF-8");
    }
}
